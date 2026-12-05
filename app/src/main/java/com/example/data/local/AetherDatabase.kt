package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AgentEntity::class,
        TaskEntity::class,
        PlatformEntity::class,
        DigitalProductEntity::class,
        ClientLeadEntity::class,
        FinanceEntryEntity::class,
        MemoryEntryEntity::class,
        ApprovalRequestEntity::class,
        AuditLogEntity::class,
        ApiSlotEntity::class,
        ToolRegistryEntity::class,
        BrowserHistoryEntity::class,
        ChatMessageEntity::class,
        AgentMessageEntity::class,
        TraceSpanEntity::class,
        ResearchCitationEntity::class,
        SandboxProjectEntity::class,
        BenchmarkRunEntity::class,
        BackupRecordEntity::class,
        SupportTicketEntity::class,
        CycleRunEntity::class,
        PaymentAccountEntity::class,
        EarningRecordEntity::class,
        WithdrawalRequestEntity::class,
        PaymentReceiptEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AetherDatabase : RoomDatabase() {
    abstract fun dao(): AetherDao

    companion object {
        @Volatile
        private var INSTANCE: AetherDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS agent_messages (
                        id TEXT NOT NULL PRIMARY KEY,
                        fromAgent TEXT NOT NULL,
                        toAgent TEXT NOT NULL,
                        protocol TEXT NOT NULL,
                        messageType TEXT NOT NULL,
                        payload TEXT NOT NULL,
                        permissionChecked INTEGER NOT NULL,
                        allowed INTEGER NOT NULL,
                        supervisedByCeo INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS trace_spans (
                        id TEXT NOT NULL PRIMARY KEY,
                        traceId TEXT NOT NULL,
                        parentSpanId TEXT NOT NULL,
                        agentName TEXT NOT NULL,
                        stage TEXT NOT NULL,
                        modelUsed TEXT NOT NULL,
                        tokensIn INTEGER NOT NULL,
                        tokensOut INTEGER NOT NULL,
                        costUsd REAL NOT NULL,
                        durationMs INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        errorDetail TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS research_citations (
                        id TEXT NOT NULL PRIMARY KEY,
                        query TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        title TEXT NOT NULL,
                        licenseName TEXT NOT NULL,
                        isVerifiedFact INTEGER NOT NULL,
                        evidenceNote TEXT NOT NULL,
                        outdatedDepsNote TEXT NOT NULL,
                        researchedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS sandbox_projects (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        branchName TEXT NOT NULL,
                        codeSummary TEXT NOT NULL,
                        testResult TEXT NOT NULL,
                        staticCheckResult TEXT NOT NULL,
                        vulnerabilityCheck TEXT NOT NULL,
                        status TEXT NOT NULL,
                        rollbackSnapshot TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS benchmark_runs (
                        id TEXT NOT NULL PRIMARY KEY,
                        agentId TEXT NOT NULL,
                        agentVersion TEXT NOT NULL,
                        accuracyScore REAL NOT NULL,
                        securityScore REAL NOT NULL,
                        hallucinationRate REAL NOT NULL,
                        costEfficiencyScore REAL NOT NULL,
                        passed INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS backup_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        fileName TEXT NOT NULL,
                        sha256Checksum TEXT NOT NULL,
                        recordCount INTEGER NOT NULL,
                        encrypted INTEGER NOT NULL,
                        verifiedRestore INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS support_tickets (
                        id TEXT NOT NULL PRIMARY KEY,
                        customerName TEXT NOT NULL,
                        productOrProject TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        status TEXT NOT NULL,
                        draftReply TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS cycle_runs (
                        id TEXT NOT NULL PRIMARY KEY,
                        stepNumber INTEGER NOT NULL,
                        stepName TEXT NOT NULL,
                        status TEXT NOT NULL,
                        evidence TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE api_slots ADD COLUMN lastSuccessAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN lastErrorDetail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN successCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN errorCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN discoveredModelsSummary TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS payment_accounts (
                        id TEXT NOT NULL PRIMARY KEY,
                        providerType TEXT NOT NULL,
                        accountLabel TEXT NOT NULL,
                        encryptedAccountNumber TEXT NOT NULL,
                        maskedIdentifier TEXT NOT NULL,
                        bankOrProviderName TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        isVerified INTEGER NOT NULL,
                        verificationNotes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS earning_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        platformAccount TEXT NOT NULL,
                        taskId TEXT NOT NULL,
                        transactionId TEXT NOT NULL,
                        grossAmount REAL NOT NULL,
                        platformFees REAL NOT NULL,
                        netAmount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        exchangeRateToPkr REAL NOT NULL,
                        amountUsd REAL NOT NULL,
                        amountPkr REAL NOT NULL,
                        status TEXT NOT NULL,
                        dateReceived INTEGER,
                        paymentReference TEXT NOT NULL,
                        receiptOrEvidence TEXT NOT NULL,
                        verificationStatus TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS withdrawal_requests (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        receivingAccountId TEXT NOT NULL,
                        receivingAccountMasked TEXT NOT NULL,
                        receivingProvider TEXT NOT NULL,
                        grossAmountUsd REAL NOT NULL,
                        feeAmountUsd REAL NOT NULL,
                        netAmountUsd REAL NOT NULL,
                        exchangeRateToPkr REAL NOT NULL,
                        netAmountPkr REAL NOT NULL,
                        status TEXT NOT NULL,
                        requestReference TEXT NOT NULL,
                        processingTimeEst TEXT NOT NULL,
                        minRequirementUsd REAL NOT NULL,
                        receiptRef TEXT NOT NULL,
                        failureReason TEXT NOT NULL,
                        requestedAt INTEGER NOT NULL,
                        confirmedAt INTEGER,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS payment_receipts (
                        id TEXT NOT NULL PRIMARY KEY,
                        earningId TEXT,
                        withdrawalId TEXT,
                        transactionRef TEXT NOT NULL,
                        receiptType TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        fileUriOrPath TEXT NOT NULL,
                        sha256Hash TEXT NOT NULL,
                        confirmedDate INTEGER NOT NULL,
                        actualNetReceived REAL NOT NULL,
                        currency TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        fun getInstance(context: Context): AetherDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AetherDatabase::class.java,
                    "aether_ai_empire.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun resetInstanceForTests() {
            synchronized(this) {
                runCatching { INSTANCE?.close() }
                INSTANCE = null
            }
        }
    }
}
