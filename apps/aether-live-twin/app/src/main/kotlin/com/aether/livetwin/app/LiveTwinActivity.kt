package com.aether.livetwin.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.media.MediaMetadataRetriever
import android.os.Build
import android.content.pm.PackageManager
import java.io.File
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.VideoView
import com.aether.livetwin.runtime.LiveTwinRuntimePolicy
import com.aether.livetwin.runtime.ModelFileStore
import com.aether.livetwin.runtime.NativeLlamaCppBackend
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Standalone Android Live Twin starter. It offers local GGUF chat, system TTS,
 * speech-to-text via Android's installed recognizer, and a private video preview.
 * It does not impersonate a human or connect to TikTok LIVE.
 */
class LiveTwinActivity : Activity(), TextToSpeech.OnInitListener {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var store: ModelFileStore
    private val backend = NativeLlamaCppBackend()
    private var tts: TextToSpeech? = null
    private var modelStatus: TextView? = null
    private var responseView: TextView? = null
    private var promptInput: EditText? = null
    private var profileInput: EditText? = null
    private var videoView: VideoView? = null
    private var currentVideo: Uri? = null
    private var modelLoaded = false
    private var voiceRecorder: MediaRecorder? = null
    private var voicePlayer: MediaPlayer? = null
    private var voiceSampleFile: File? = null
    private var languageSpinner: Spinner? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ModelFileStore(this)
        tts = TextToSpeech(this, this)
        buildScreen()
        refreshRamStatus()
    }

    private fun buildScreen() {
        val bg = android.graphics.Color.rgb(8, 13, 29)
        val panel = android.graphics.Color.rgb(19, 28, 50)
        val muted = android.graphics.Color.rgb(165, 180, 205)
        val accent = android.graphics.Color.rgb(55, 220, 190)
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(22), dp(18), dp(34)) }
        scroll.addView(root); setContentView(scroll)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(22), dp(20), dp(22))
            background = rounded(android.graphics.Color.rgb(25, 55, 83), 24, accent)
        }
        hero.addView(text("AETHER AI", 13f, true).apply { setTextColor(accent) })
        hero.addView(text("LIVE TWIN", 30f, true).apply { setTextColor(android.graphics.Color.WHITE) })
        hero.addView(text("Your personal AI studio", 15f, false).apply { setTextColor(android.graphics.Color.WHITE) })
        hero.addView(text("ANDROID  •  ON-DEVICE  •  FREE-FIRST", 11f, true).apply { setTextColor(muted) })
        root.addView(hero, marginParams(bottom = 14))
        modelStatus = text("Checking available RAM…", 13f, true).apply {
            setTextColor(accent); setPadding(dp(14), dp(12), dp(14), dp(12)); background = rounded(panel, 14)
        }.also { root.addView(it, marginParams(bottom = 14)) }

        root.addView(sectionTitle("01  ·  AI BRAIN"))
        root.addView(text("Import a compact GGUF model, then load it for private on-device replies.", 13f, false).apply { setTextColor(muted) })
        root.addView(button("↓   Import GGUF model (up to 550 MiB)") { chooseModel() })
        root.addView(button("✦   Load local AI model", primary = true) { loadModel() })
        profileInput = EditText(this).apply {
            hint = "Your approved bio, style, services and FAQs"; minLines = 3
            setText(getSharedPreferences("live_twin_profile", MODE_PRIVATE).getString("profile", ""))
            setTextColor(android.graphics.Color.WHITE); setHintTextColor(muted); background = rounded(panel, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        root.addView(profileInput, marginParams(top = 8, bottom = 12))

        root.addView(sectionTitle("02  ·  VOICE & LANGUAGE"))
        root.addView(text("Choose the reply language. Speech currently uses your Android system voice.", 13f, false).apply { setTextColor(muted) })
        languageSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@LiveTwinActivity, android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Urdu (Pakistan)", "English (US)", "Punjabi", "Hindi", "Arabic"))
            background = rounded(panel, 12)
        }
        root.addView(languageSpinner, marginParams(top = 8, bottom = 8))
        root.addView(button("🎙   Speak a comment with microphone") { startSpeechInput() })
        root.addView(text("VOICE REFERENCE", 12f, true).apply { setTextColor(accent) })
        root.addView(text("Record in a quiet room, 15–20 cm from the phone. Use natural Urdu, Punjabi or English. Up to 5 minutes. Stored privately; this is not yet a cloned voice.", 13f, false).apply { setTextColor(muted) })
        root.addView(button("＋   Import my existing voice audio") { chooseVoiceAudio() })
        root.addView(button("●   Record my voice sample (max 5 minutes)") { startVoiceSample() })
        root.addView(button("■   Stop voice recording") { stopVoiceSample() })
        root.addView(button("▶   Play saved voice sample") { playVoiceSample() })
        root.addView(button("⇧   Export voice sample") { exportVoiceSample() })
        root.addView(button("Delete private voice sample", danger = true) {
            stopVoiceSampleIfActive(); stopVoicePlayback()
            val deleted = voiceSampleFile?.delete() ?: File(filesDir, "live-twin-voice-sample.m4a").delete()
            File(filesDir, "live-twin-voice-reference.audio").delete()
            voiceSampleFile = null
            modelStatus?.text = if (deleted) "Private voice sample deleted from this app." else "No saved voice sample was found."
        })

        root.addView(sectionTitle("03  ·  LIVE REPLY STUDIO"))
        promptInput = EditText(this).apply {
            hint = "Type a viewer comment or question…"; minLines = 3
            setText("Assalam-o-alaikum! Apna ta'aruf karwa dein.")
            setTextColor(android.graphics.Color.WHITE); setHintTextColor(muted); background = rounded(panel, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        root.addView(promptInput, marginParams(top = 8, bottom = 8))
        root.addView(button("✦   Generate local AI reply", primary = true) { generateReply() })
        responseView = text("Your AI reply will appear here.", 16f, false).apply {
            setTextColor(android.graphics.Color.WHITE); setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(panel, 16, android.graphics.Color.rgb(45, 65, 94))
        }.also { root.addView(it, marginParams(top = 10, bottom = 8)) }
        root.addView(button("▶   Speak reply (system TTS)") {
            val reply = responseView?.text?.toString().orEmpty()
            val languageResult = tts?.setLanguage(selectedLocale())
            if (reply.isNotBlank() && languageResult != TextToSpeech.LANG_MISSING_DATA && languageResult != TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "live-twin-reply")
            } else if (reply.isNotBlank()) modelStatus?.text = "This language is not installed in Android TTS."
        })

        root.addView(sectionTitle("04  ·  YOUR VIDEO REFERENCE"))
        root.addView(text("Choose a personal reference video. This previews the file; it does not animate a talking face yet.", 13f, false).apply { setTextColor(muted) })
        root.addView(button("▣   Choose your reference video") { chooseVideo() })
        videoView = VideoView(this).apply { setBackgroundColor(android.graphics.Color.BLACK) }
        root.addView(videoView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(210)).apply {
            topMargin = dp(8); bottomMargin = dp(12)
        })
        root.addView(button("Delete imported local model", danger = true) {
            worker.execute {
                backend.release(); modelLoaded = false
                val deleted = store.deleteModel()
                runOnUiThread { modelStatus?.text = if (deleted) "Local model deleted." else "Could not delete local model." }
            }
        })
        root.addView(button("⏹   EMERGENCY STOP", danger = true) {
            backend.cancel(); tts?.stop(); stopVoiceSampleIfActive(); stopVoicePlayback(); videoView?.stopPlayback()
            modelStatus?.text = "Emergency stop active."
        })
        root.addView(text("AI digital twin prototype • System TTS, not cloned voice. Face animation, voice cloning and TikTok LIVE are not enabled yet. Disclose AI use to viewers.", 12f, false).apply {
            setTextColor(muted); gravity = android.view.Gravity.CENTER; setPadding(dp(8), dp(18), dp(8), dp(8))
        })
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int, stroke: Int? = null): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }
    private fun marginParams(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top); bottomMargin = dp(bottom)
        }
    private fun sectionTitle(value: String): TextView = text(value, 17f, true).apply {
        setTextColor(android.graphics.Color.WHITE); setPadding(0, dp(16), 0, dp(6))
    }
    private fun text(value: String, size: Float, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, dp(8), 0, dp(8))
    }
    private fun button(label: String, primary: Boolean = false, danger: Boolean = false, action: () -> Unit) =
        Button(this).apply {
            text = label; isAllCaps = false; textSize = 14f
            setTextColor(if (danger) android.graphics.Color.rgb(255, 190, 190) else android.graphics.Color.WHITE)
            background = rounded(when {
                primary -> android.graphics.Color.rgb(15, 130, 124)
                danger -> android.graphics.Color.rgb(75, 34, 49)
                else -> android.graphics.Color.rgb(35, 49, 76)
            }, 14, if (primary) android.graphics.Color.rgb(55, 220, 190) else null)
            minHeight = dp(50); setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = marginParams(top = 5, bottom = 5)
            setOnClickListener { action() }
        }

    private fun refreshRamStatus() {
        val assessment = LiveTwinRuntimePolicy.assess(this)
        modelStatus?.text = "RAM gate: ${assessment.tier} · ${assessment.reason}"
    }

    private fun chooseModel() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, REQUEST_MODEL)
    }

    private fun chooseVideo() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
        }
        startActivityForResult(intent, REQUEST_VIDEO)
    }

    private fun loadModel() {
        val file = store.installedModel()
        if (file == null) {
            modelStatus?.text = "Import a .gguf model first."
            return
        }
        val assessment = LiveTwinRuntimePolicy.assess(this)
        val profile = LiveTwinRuntimePolicy.profileFor(assessment.tier)
        if (profile == null) {
            modelStatus?.text = assessment.reason
            return
        }
        modelStatus?.text = "Loading local model… keep the app open."
        worker.execute {
            val result = backend.loadBlocking(file, profile)
            runOnUiThread {
                modelLoaded = result.isSuccess
                modelStatus?.text = result.fold(
                    { "Model loaded. One request at a time; short replies recommended." },
                    { "Model load failed: ${it.message}" }
                )
            }
        }
    }

    private fun generateReply() {
        if (!modelLoaded) {
            modelStatus?.text = "Load a GGUF model before generating."
            return
        }
        val prompt = promptInput?.text?.toString()?.trim().orEmpty()
        if (prompt.isBlank()) return
        val profile = profileInput?.text?.toString()?.trim().orEmpty()
        getSharedPreferences("live_twin_profile", MODE_PRIVATE).edit().putString("profile", profile).apply()
        val language = selectedLanguageTag()
        val safePrompt = "You are an AI digital twin assistant. Always disclose that you are AI when relevant. Reply briefly and respectfully in language $language. Never claim to be the real person. Use only these user-approved profile facts and do not invent personal details: $profile. Viewer message: $prompt\nAI reply:"
        modelStatus?.text = "Generating on this phone…"
        worker.execute {
            val result = backend.generateBlocking(safePrompt, 64)
            runOnUiThread {
                responseView?.text = result.getOrElse { "Generation failed: ${it.message}" }
                modelStatus?.text = if (result.isSuccess) "Draft ready. Review before speaking." else "Local inference failed."
            }
        }
    }

    private fun playVoiceSample() {
        val file = voiceSampleFile ?: File(filesDir, "live-twin-voice-sample.m4a")
        if (!file.exists() || file.length() == 0L) {
            modelStatus?.text = "Record a voice sample first."
            return
        }
        stopVoicePlayback()
        voicePlayer = runCatching {
            MediaPlayer.create(this, Uri.fromFile(file))?.apply {
                setOnCompletionListener { stopVoicePlayback() }
                start()
            }
        }.getOrNull()
        modelStatus?.text = if (voicePlayer != null) "Playing your private reference recording. This is not voice cloning." else "Could not play the saved recording."
    }

    private fun stopVoicePlayback() {
        runCatching {
            voicePlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        voicePlayer = null
    }

    private fun exportVoiceSample() {
        val file = voiceSampleFile ?: File(filesDir, "live-twin-voice-sample.m4a")
        if (!file.exists() || file.length() == 0L) {
            modelStatus?.text = "Record a voice sample first."
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            putExtra(Intent.EXTRA_TITLE, "aether-live-twin-voice-reference")
        }
        startActivityForResult(intent, REQUEST_EXPORT_VOICE)
    }

    private fun chooseVoiceAudio() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
        }
        startActivityForResult(intent, REQUEST_IMPORT_VOICE)
    }

    private fun importVoiceAudio(uri: Uri) {
        modelStatus?.text = "Checking and importing your audio privately…"
        worker.execute {
            val result = runCatching {
                val target = File(filesDir, "live-twin-voice-reference.audio")
                contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Unable to read selected audio.")
                require(target.length() in 1..100L * 1024L * 1024L) {
                    "Audio file is empty or larger than 100 MiB."
                }
                val metadata = MediaMetadataRetriever()
                val durationMs = try {
                    metadata.setDataSource(target.absolutePath)
                    metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                } finally {
                    metadata.release()
                }
                require(durationMs in 10_000L..(5 * 60 * 1000L)) {
                    "Choose an audio recording between 10 seconds and 5 minutes."
                }
                target
            }
            runOnUiThread {
                result.fold(
                    { file ->
                        voiceSampleFile = file
                        modelStatus?.text = "Audio reference imported privately (${file.length() / 1024} KB). Ready for playback/export; no voice model has been trained."
                    },
                    { error ->
                        File(filesDir, "live-twin-voice-reference.audio").delete()
                        modelStatus?.text = "Audio import failed: ${error.message}"
                    }
                )
            }
        }
    }

    private fun startVoiceSample() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO_PERMISSION)
            return
        }
        if (voiceRecorder != null) {
            modelStatus?.text = "Voice recording is already running."
            return
        }
        try {
            val output = File(filesDir, "live-twin-voice-sample.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else MediaRecorder()
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioSamplingRate(44100)
            recorder.setAudioEncodingBitRate(128000)
            recorder.setMaxDuration(5 * 60 * 1000)
            recorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    runOnUiThread { stopVoiceSample() }
                }
            }
            recorder.setOutputFile(output.absolutePath)
            recorder.prepare()
            recorder.start()
            voiceRecorder = recorder
            voiceSampleFile = output
            modelStatus?.text = "Recording your voice locally. Speak naturally, then press Stop voice recording."
        } catch (error: Exception) {
            voiceRecorder?.release()
            voiceRecorder = null
            modelStatus?.text = "Could not start recording: ${error.message}"
        }
    }

    private fun stopVoiceSampleIfActive() {
        if (voiceRecorder != null) stopVoiceSample()
    }

    private fun stopVoiceSample() {
        val recorder = voiceRecorder ?: run {
            modelStatus?.text = "No voice recording is active."
            return
        }
        try {
            recorder.stop()
            modelStatus?.text = "Voice sample saved privately on this phone (${voiceSampleFile?.length()?.div(1024) ?: 0} KB). This is a reference recording, not a cloned voice."
        } catch (error: Exception) {
            modelStatus?.text = "Recording was too short or failed: ${error.message}"
            voiceSampleFile?.delete()
        } finally {
            recorder.reset()
            recorder.release()
            voiceRecorder = null
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_AUDIO_PERMISSION) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startVoiceSample()
            else modelStatus?.text = "Microphone permission was not granted."
        }
    }

    private fun startSpeechInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a viewer comment")
        }
        try {
            startActivityForResult(intent, REQUEST_SPEECH)
        } catch (_: Exception) {
            modelStatus?.text = "No compatible speech recognizer is installed."
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            REQUEST_IMPORT_VOICE -> {
                data.data?.let { uri -> importVoiceAudio(uri) }
            }
            REQUEST_MODEL -> {
                val uri = data.data ?: return
                modelStatus?.text = "Importing model into private app storage…"
                worker.execute {
                    val result = runCatching {
                        contentResolver.openInputStream(uri)?.use { input ->
                            store.importModel(input).getOrThrow()
                        } ?: error("Unable to read selected file.")
                    }
                    runOnUiThread {
                        modelStatus?.text = result.fold(
                            { file -> "Model imported privately: \${file.length() / (1024 * 1024)} MiB. Now load it." },
                            { error -> "Import failed: \${error.message}" }
                        )
                    }
                }
            }
            REQUEST_EXPORT_VOICE -> {
                val destination = data.data ?: return
                val source = voiceSampleFile ?: File(filesDir, "live-twin-voice-sample.m4a")
                modelStatus?.text = "Exporting voice sample to the selected location…"
                worker.execute {
                    val result = runCatching {
                        contentResolver.openOutputStream(destination, "wt")?.use { output ->
                            source.inputStream().use { input -> input.copyTo(output) }
                        } ?: error("Could not open destination.")
                    }
                    runOnUiThread {
                        modelStatus?.text = if (result.isSuccess) "Voice sample exported. Keep it private and only use it with a service/model you trust." else "Export failed: ${result.exceptionOrNull()?.message}"
                    }
                }
            }
            REQUEST_VIDEO -> {
                val uri = data.data ?: return
                currentVideo = uri
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                videoView?.setVideoURI(uri)
                videoView?.start()
            }
            REQUEST_SPEECH -> {
                val spoken = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spoken.isNullOrBlank()) promptInput?.setText(spoken)
            }
        }
    }

    private fun selectedLanguageTag(): String = when (languageSpinner?.selectedItemPosition ?: 0) {
        1 -> "en-US"
        2 -> "pa-PK"
        3 -> "hi-IN"
        4 -> "ar"
        else -> "ur-PK"
    }

    private fun selectedLocale(): Locale = when (languageSpinner?.selectedItemPosition ?: 0) {
        1 -> Locale.US
        2 -> Locale("pa", "PK")
        3 -> Locale("hi", "IN")
        4 -> Locale("ar")
        else -> Locale("ur", "PK")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(selectedLocale())
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
                modelStatus?.text = "Selected device TTS language is unavailable; using English fallback."
            }
        }
    }

    override fun onDestroy() {
        if (voiceRecorder != null) stopVoiceSample()
        backend.release()
        stopVoicePlayback()
        tts?.stop()
        tts?.shutdown()
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_MODEL = 101
        private const val REQUEST_VIDEO = 102
        private const val REQUEST_SPEECH = 103
        private const val REQUEST_AUDIO_PERMISSION = 104
        private const val REQUEST_EXPORT_VOICE = 105
        private const val REQUEST_IMPORT_VOICE = 106
    }
}
