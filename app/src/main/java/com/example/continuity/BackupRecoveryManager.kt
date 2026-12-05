package com.example.continuity

import com.example.data.local.AetherDao
import com.example.data.local.AgentEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.BackupRecordEntity
import com.example.data.local.DigitalProductEntity
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.PlatformEntity
import com.example.data.local.TaskEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

interface BackupPayloadCipher {
    fun encryptString(plaintext: String): String
    fun decryptString(encoded: String): String?
}

data class BackupSnapshotBundle(
    val schemaVersion: Int,
    val exportedAt: Long,
    val agents: List<AgentEntity>,
    val tasks: List<TaskEntity>,
    val platforms: List<PlatformEntity>,
    val products: List<DigitalProductEntity>,
    val finance: List<FinanceEntryEntity>,
    val memory: List<MemoryEntryEntity>
)

data class EncryptedBackupEnvelope(
    val sha256: String,
    val encryptedPayload: String
)

data class BackupOperationResult(
    val success: Boolean,
    val record: BackupRecordEntity?,
    val exportedJsonPreview: String,
    val message: String
)

/**
 * Business Continuity & Disaster Recovery Manager (Part 28).
 * Serializes company memory, agents, tasks, platforms, products, and financial ledger
 * (excluding raw secrets), verifies integrity via SHA-256 checksum, encrypts using Android Keystore,
 * and supports verified restore + non-destructive restore self-tests.
 */
class BackupRecoveryManager(
    private val dao: AetherDao,
    private val backupDir: File,
    private val cipher: BackupPayloadCipher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val moshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val bundleAdapter = moshi.adapter(BackupSnapshotBundle::class.java)
    private val envelopeAdapter = moshi.adapter(EncryptedBackupEnvelope::class.java)

    suspend fun createEncryptedBackup(verifyAfterWrite: Boolean = true): BackupOperationResult =
        withContext(ioDispatcher) {
            runCatching {
                if (!backupDir.exists()) backupDir.mkdirs()

                val agents = dao.getAgentsOnce()
                val tasks = dao.getAllTasksOnce()
                val platforms = dao.getPlatformsOnce()
                val products = dao.getProductsOnce()
                val finance = dao.getFinanceEntriesOnce()
                val memory = dao.getRecentMemoryOnce(200)

                val bundle = BackupSnapshotBundle(
                    schemaVersion = 2,
                    exportedAt = System.currentTimeMillis(),
                    agents = agents,
                    tasks = tasks,
                    platforms = platforms,
                    products = products,
                    finance = finance,
                    memory = memory
                )

                val jsonPayload = bundleAdapter.toJson(bundle)
                val sha256 = sha256Hex(jsonPayload)
                val encryptedEnvelope = envelopeAdapter.toJson(
                    EncryptedBackupEnvelope(
                        sha256 = sha256,
                        encryptedPayload = cipher.encryptString(jsonPayload)
                    )
                )

                val fileName = "aether_backup_${System.currentTimeMillis()}.enc.json"
                val file = File(backupDir, fileName)
                file.writeText(encryptedEnvelope, Charsets.UTF_8)

                val verified = if (verifyAfterWrite) verifyBackupFile(file).first else false
                val totalRecords = agents.size + tasks.size + platforms.size + products.size + finance.size + memory.size

                val record = BackupRecordEntity(
                    id = "bkp_${UUID.randomUUID().toString().take(8)}",
                    fileName = fileName,
                    sha256Checksum = sha256,
                    recordCount = totalRecords,
                    encrypted = true,
                    verifiedRestore = verified
                )
                dao.insertBackupRecord(record)
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        actor = "Backup & Continuity Engine",
                        action = "BACKUP_CREATED",
                        target = fileName,
                        policyResult = if (verified) "ALLOWED" else "BLOCKED",
                        details = "Encrypted $totalRecords records (SHA-256 ${sha256.take(12)}..., verified=$verified)."
                    )
                )

                BackupOperationResult(
                    success = verified || !verifyAfterWrite,
                    record = record,
                    exportedJsonPreview = jsonPayload.take(600),
                    message = "Encrypted backup '$fileName' created ($totalRecords records, SHA-256 verified=$verified)."
                )
            }.getOrElse { err ->
                BackupOperationResult(
                    success = false,
                    record = null,
                    exportedJsonPreview = "",
                    message = "Backup failed: ${err.message}"
                )
            }
        }

    suspend fun verifyBackupFile(file: File): Pair<Boolean, String> = withContext(ioDispatcher) {
        if (!file.exists()) return@withContext false to "Backup file does not exist."
        runCatching {
            val envelope = envelopeAdapter.fromJson(file.readText(Charsets.UTF_8))
                ?: return@withContext false to "Invalid encrypted backup envelope."
            val decrypted = cipher.decryptString(envelope.encryptedPayload)
                ?: return@withContext false to "Decryption failed (key mismatch or corrupted cipher)."
            val actualHash = sha256Hex(decrypted)
            if (envelope.sha256 != actualHash) {
                return@withContext false to "Checksum mismatch (expected ${envelope.sha256.take(10)}, got ${actualHash.take(10)})."
            }
            val parsed = bundleAdapter.fromJson(decrypted)
                ?: return@withContext false to "Corrupted backup payload JSON."
            true to "Integrity verified (schema v${parsed.schemaVersion}, SHA-256 ${actualHash.take(12)}...)."
        }.getOrElse { e ->
            false to "Backup verification error: ${e.message}"
        }
    }

    suspend fun restoreFromBackup(record: BackupRecordEntity): BackupOperationResult =
        withContext(ioDispatcher) {
            val file = File(backupDir, record.fileName)
            val (ok, verifyMsg) = verifyBackupFile(file)
            if (!ok) {
                return@withContext BackupOperationResult(false, record, "", verifyMsg)
            }

            runCatching {
                val envelope = envelopeAdapter.fromJson(file.readText(Charsets.UTF_8))!!
                val decrypted = cipher.decryptString(envelope.encryptedPayload)!!
                val bundle = bundleAdapter.fromJson(decrypted)!!

                if (bundle.agents.isNotEmpty()) dao.upsertAgents(bundle.agents)
                bundle.tasks.forEach { dao.upsertTask(it) }
                if (bundle.platforms.isNotEmpty()) dao.upsertPlatforms(bundle.platforms)
                bundle.products.forEach { dao.upsertProduct(it) }
                bundle.finance.forEach { dao.upsertFinanceEntry(it) }
                bundle.memory.forEach { dao.insertMemory(it) }

                val updatedRecord = record.copy(verifiedRestore = true)
                dao.insertBackupRecord(updatedRecord)
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        actor = "Backup & Continuity Engine",
                        action = "BACKUP_RESTORED",
                        target = record.fileName,
                        policyResult = "ALLOWED",
                        details = "Restored ${bundle.agents.size} agents, ${bundle.tasks.size} tasks, ${bundle.memory.size} memory records."
                    )
                )

                BackupOperationResult(
                    success = true,
                    record = updatedRecord,
                    exportedJsonPreview = decrypted.take(600),
                    message = "Restored backup '${record.fileName}' (${bundle.agents.size} agents, ${bundle.tasks.size} tasks)."
                )
            }.getOrElse { err ->
                BackupOperationResult(false, record, "", "Restore failed: ${err.message}")
            }
        }

    suspend fun runRecoverySelfTest(): BackupOperationResult {
        val created = createEncryptedBackup(verifyAfterWrite = true)
        if (!created.success || created.record == null) return created
        return restoreFromBackup(created.record)
    }

    private fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
