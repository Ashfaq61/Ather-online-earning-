package com.aether.livetwin.runtime

import android.content.Context
import java.io.File
import java.io.InputStream

/**
 * Keeps optional GGUF weights in app-private storage, outside the APK.
 * This class never downloads a model or requests broad storage permission.
 */
class ModelFileStore(context: Context) {
    private val modelDirectory = File(context.filesDir, "live-twin-models")

    init {
        if (!modelDirectory.exists() && !modelDirectory.mkdirs()) {
            throw IllegalStateException("Unable to create private model directory")
        }
    }

    fun installedModel(): File? {
        val candidate = File(modelDirectory, MODEL_FILE_NAME)
        return candidate.takeIf(LiveTwinRuntimePolicy::validateModelFile)
    }

    /**
     * Copies a user-selected stream into private storage and validates it before
     * atomically replacing the active model. The caller must obtain the stream
     * through Android's document picker and close its original descriptor.
     */
    @Synchronized
    fun importModel(input: InputStream): Result<File> = runCatching {
        val temporary = File(modelDirectory, "live-twin.part.gguf")
        val destination = File(modelDirectory, MODEL_FILE_NAME)
        val backup = File(modelDirectory, "live-twin.previous.gguf")

        try {
            temporary.outputStream().buffered().use { output ->
                input.buffered().use { source ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= LiveTwinRuntimePolicy.MAX_MODEL_FILE_BYTES) {
                            "GGUF file exceeds the 550 MiB safety limit"
                        }
                        output.write(buffer, 0, count)
                    }
                }
            }

            require(LiveTwinRuntimePolicy.validateModelFile(temporary)) {
                "Selected file is not a valid-size GGUF model"
            }
            if (backup.exists() && !backup.delete()) {
                error("Unable to clear the previous model backup")
            }
            val hadPrevious = destination.exists()
            if (hadPrevious && !destination.renameTo(backup)) {
                error("Unable to preserve the previous model")
            }
            if (!temporary.renameTo(destination)) {
                if (hadPrevious) backup.renameTo(destination)
                error("Unable to finalize the imported model")
            }
            if (backup.exists()) backup.delete()
            destination
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    @Synchronized
    fun deleteModel(): Boolean {
        val model = File(modelDirectory, MODEL_FILE_NAME)
        return !model.exists() || model.delete()
    }

    companion object {
        const val MODEL_FILE_NAME = "live-twin.gguf"
    }
}
