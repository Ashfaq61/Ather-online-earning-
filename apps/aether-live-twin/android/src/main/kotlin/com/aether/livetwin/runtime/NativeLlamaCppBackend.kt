package com.aether.livetwin.runtime

import java.io.File

/**
 * JNI adapter for the llama.cpp arm64 runtime packaged with this library.
 * Call load/generate from a background dispatcher; inference is CPU intensive.
 */
class NativeLlamaCppBackend : LiveTwinInferenceBackend {
    @Volatile private var loaded = false

    override suspend fun load(
        modelFile: File,
        profile: LiveTwinRuntimePolicy.GenerationProfile
    ): Result<Unit> = runCatching {
        require(LiveTwinRuntimePolicy.validateModelFile(modelFile)) {
            "Choose a valid GGUF model no larger than 550 MiB."
        }
        require(profile.parallelRequests == 1) { "Only one inference request is supported." }
        System.loadLibrary("aether_llama_jni")
        val error = nativeLoad(
            modelFile.absolutePath,
            profile.contextTokens,
            profile.cpuThreads
        )
        check(error == null) { error ?: "Unable to load local model." }
        loaded = true
    }

    override suspend fun generate(prompt: String, maxNewTokens: Int): Result<String> = runCatching {
        check(loaded) { "Load a model before generating a reply." }
        require(prompt.isNotBlank()) { "Prompt cannot be empty." }
        require(maxNewTokens in 1..96) { "Output limit must be between 1 and 96 tokens." }
        nativeGenerate(prompt, maxNewTokens)
            ?: error("Local model generation failed.")
    }

    override fun cancel() {
        if (loaded) nativeCancel()
    }

    override fun release() {
        if (loaded) {
            nativeRelease()
            loaded = false
        }
    }

    private external fun nativeLoad(modelPath: String, contextTokens: Int, threads: Int): String?
    private external fun nativeGenerate(prompt: String, maxNewTokens: Int): String?
    private external fun nativeCancel()
    private external fun nativeRelease()
}
