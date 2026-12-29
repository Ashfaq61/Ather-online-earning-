package com.aether.livetwin.runtime

import android.app.ActivityManager
import android.content.Context
import java.io.File

/**
 * Conservative preflight policy for a 4 GB Android handset.
 *
 * This is not an inference engine. The app must keep template replies enabled
 * unless a separately built and device-tested native backend is available.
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

    /** Conservative single-request profile; intentionally small for 4 GB devices. */
    data class GenerationProfile(
        val contextTokens: Int = 1024,
        val maxNewTokens: Int = 96,
        val cpuThreads: Int = 2,
        val parallelRequests: Int = 1
    )

    fun assess(context: Context): Assessment {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        val available = memory.availMem

        return when {
            available >= MIN_FREE_RAM_FOR_500M_BYTES ->
                Assessment(ModelTier.STANDARD_500M, available,
                    "RAM gate passed for a cautious 0.5B 4-bit trial; device benchmark still required.")
            available >= MIN_FREE_RAM_FOR_360M_BYTES ->
                Assessment(ModelTier.SMALL_360M, available,
                    "Only the small 360M 4-bit trial is permitted by this preflight.")
            else ->
                Assessment(ModelTier.BLOCKED, available,
                    "Insufficient available RAM. Keep canned replies and do not load model weights.")
        }
    }

    fun profileFor(tier: ModelTier): GenerationProfile? = when (tier) {
        ModelTier.SMALL_360M -> GenerationProfile(contextTokens = 768, maxNewTokens = 64, cpuThreads = 2)
        ModelTier.STANDARD_500M -> GenerationProfile(contextTokens = 1024, maxNewTokens = 96, cpuThreads = 2)
        ModelTier.BLOCKED -> null
    }

    fun validateModelFile(file: File): Boolean {
        if (!file.isFile || !file.extension.equals("gguf", ignoreCase = true) ||
            file.length() !in 4..MAX_MODEL_FILE_BYTES) return false
        return runCatching {
            file.inputStream().use { input ->
                val magic = ByteArray(4)
                input.read(magic) == 4 && magic.contentEquals(
                    byteArrayOf(0x47.toByte(), 0x47.toByte(), 0x55.toByte(), 0x46.toByte())
                )
            }
        }.getOrDefault(false)
    }
}

/** Adapter contract only. A tested llama.cpp/JNI implementation is still required. */
interface LiveTwinInferenceBackend {
    suspend fun load(modelFile: File, profile: LiveTwinRuntimePolicy.GenerationProfile): Result<Unit>
    suspend fun generate(prompt: String, maxNewTokens: Int): Result<String>
    fun cancel()
    fun release()
}
