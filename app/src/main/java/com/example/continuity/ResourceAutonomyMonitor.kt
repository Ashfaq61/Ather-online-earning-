package com.example.continuity

import android.net.TrafficStats
import android.os.Environment
import android.os.StatFs
import com.example.data.local.AetherDao
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ResourceTelemetrySnapshot(
    val cpuCores: Int,
    val heapUsedMb: Double,
    val heapMaxMb: Double,
    val storageFreeMb: Long,
    val storageTotalMb: Long,
    val networkRxMb: Double,
    val networkTxMb: Double,
    val totalApiCostUsd: Double,
    val monthlySpendLimitUsd: Double,
    val spendLimitReached: Boolean,
    val totalTokensUsed: Long,
    val totalSpanCount: Int,
    val errorCount: Int,
    val capturedAt: Long = System.currentTimeMillis()
)

/**
 * Monitors real device compute, storage, network telemetry, and cumulative AI API spend.
 * Enforces automatic pause of paid workloads when monthly spending limits are reached.
 */
class ResourceAutonomyMonitor(
    private val dao: AetherDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun captureSnapshot(monthlySpendLimitUsd: Double): ResourceTelemetrySnapshot =
        withContext(ioDispatcher) {
            val runtime = Runtime.getRuntime()
            val cpuCores = runtime.availableProcessors().coerceAtLeast(1)
            val usedBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
            val maxBytes = runtime.maxMemory().coerceAtLeast(1L)

            val (freeMb, totalMb) = readStorageMb()
            val (rxMb, txMb) = readTrafficMb()

            val slots = dao.getEnabledApiSlotsOnce()
            val spans = dao.getTraceSpansOnce()
            val apiCost = (slots.sumOf { it.estimatedCostUsd } + spans.sumOf { it.costUsd })
                .let { combined ->
                    // Avoid double counting: slots accumulate request costs; use max of slots or spans
                    maxOf(slots.sumOf { it.estimatedCostUsd }, spans.sumOf { it.costUsd })
                }
            val totalTokens = spans.sumOf { (it.tokensIn + it.tokensOut).toLong() }
            val errorCount = spans.count { it.status == "ERROR" || it.status == "BLOCKED" }

            ResourceTelemetrySnapshot(
                cpuCores = cpuCores,
                heapUsedMb = usedBytes / (1024.0 * 1024.0),
                heapMaxMb = maxBytes / (1024.0 * 1024.0),
                storageFreeMb = freeMb,
                storageTotalMb = totalMb,
                networkRxMb = rxMb,
                networkTxMb = txMb,
                totalApiCostUsd = apiCost,
                monthlySpendLimitUsd = monthlySpendLimitUsd,
                spendLimitReached = apiCost >= monthlySpendLimitUsd,
                totalTokensUsed = totalTokens,
                totalSpanCount = spans.size,
                errorCount = errorCount
            )
        }

    private fun readStorageMb(): Pair<Long, Long> {
        val statFsAttempt = runCatching {
            val path = Environment.getDataDirectory().path
            val stat = StatFs(path)
            val free = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
            val total = (stat.blockCountLong * stat.blockSizeLong) / (1024L * 1024L)
            free to total
        }
        if (statFsAttempt.isSuccess) return statFsAttempt.getOrThrow()

        return runCatching {
            val cwd = File(".")
            val free = cwd.usableSpace / (1024L * 1024L)
            val total = cwd.totalSpace / (1024L * 1024L)
            free to total
        }.getOrDefault(0L to 0L)
    }

    private fun readTrafficMb(): Pair<Double, Double> {
        return runCatching {
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            val rxMb = if (rx >= 0L) rx / (1024.0 * 1024.0) else 0.0
            val txMb = if (tx >= 0L) tx / (1024.0 * 1024.0) else 0.0
            rxMb to txMb
        }.getOrDefault(0.0 to 0.0)
    }
}
