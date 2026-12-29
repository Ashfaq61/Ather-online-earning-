package com.aether.livetwin.runtime

import android.app.ActivityManager
import android.content.Context
import java.io.File

/**
 * Memory gate for the optional on-device Live Twin language model.
 *
 * This is a safety/preflight layer only. It does not download, load, or run a model.
 * A llama.cpp/JNI backend must implement LiveTwinInferenceBackend separately.
 */
object LiveTwinRuntimePolicy {
    const val MAX_MODEL_FILE_BYTES: Long = 550L * 1024L * 1024L
    const val MIN_FREE_RAM_FOR_360M_BYTES: Long = 800L * 1024L * 1024L
    const val MIN_FREE_RAM_FOR_500M_BYTES: Long = 1_200L * 1024L * 1024L

    enum class ModelTier { SMALL_360M, STANDARD_500M, BLOCKED }

    data class Assessment(
        val tier: ModelTier,
        val availableRamBytes: Long,
        val reason: String
    )

    fun assess(context: Context): Assessment {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)

        val available = memory.availMem
        return when {
            available >= MIN_FREE_RAM_FOR_500M_BYTES ->
                Assessment(ModelTier.STANDARD_500M, available,
                    "Enough currently available RAM for a cautious 0.5B 4-bit trial.")
            available >= MIN_FREE_RAM_FOR_360M_BYTES ->
                Assessment(ModelTier.SMALL_360M, available,
                    "Use only a small 360M 4-bit trial; close background apps first.")
            else ->
                Assessment(ModelTier.BLOCKED, available,
                    "Not enough currently available RAM. Keep template replies; do not load a model.")
        }
    }

    fun validateModelFile(file: File): Boolean =
        file.isFile && file.length() in 1..MAX_MODEL_FILE_BYTES
}

/** Runtime adapter contract. A native backend must be added and tested before use. */
interface LiveTwinInferenceBackend {
    suspend fun load(modelFile: File): Result<Unit>
    suspend fun generate(prompt: String, maxNewTokens: Int): Result<String>
    fun cancel()
    fun release()
}
