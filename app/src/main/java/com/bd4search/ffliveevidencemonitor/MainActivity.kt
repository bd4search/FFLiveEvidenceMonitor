package com.bd4search.ffliveevidencemonitor

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.IntentFilter
import android.media.projection.MediaProjectionManager
import android.content.Context
import android.view.Choreographer
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.os.SystemClock
import android.widget.Toast
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ImageView
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private data class SessionRuntime(
    val sessionClock: SessionClock,
    val frameTimingTracker: FrameTimingTracker,
    val evidenceDatabase: EvidenceDatabase,
    val evidenceStore: EvidenceSessionStore
)

class MainActivity : ComponentActivity() {
    private val hudScreenshotPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scanSensitivityScreenshot(uri)
    }
    private val hudAnnotationPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) openHudAnnotation(uri)
    }

    private lateinit var sessionClock: SessionClock
    private lateinit var frameTimingTracker: FrameTimingTracker
    private val frameCallback: Choreographer.FrameCallback =
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (sessionClock.isRunning) {
                    frameTimingTracker.onFrame(frameTimeNanos)
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
        }
    private lateinit var evidenceStore: EvidenceSessionStore
    private lateinit var evidenceDatabase: EvidenceDatabase
    private val performanceReader by lazy { DevicePerformanceReader(this) }
    private lateinit var sessionStatus: TextView
    private lateinit var evidenceStatus: TextView
    private lateinit var performanceStatus: TextView
    private lateinit var sessionButton: Button
    private lateinit var checkpointButton: Button
    private lateinit var captureButton: Button
    private lateinit var screenCaptureStatus: TextView
    private var pendingSessionExportId: String? = null
    private var pendingProfileExport: FreeFireSettingsProfile? = null
    private var pendingBundleExportId: String? = null
    private var pendingOverlayPermissionRequest = false
    private var coachTts: TextToSpeech? = null
    private var coachTtsReady = false

    override fun onResume() {
        super.onResume()
        if (pendingOverlayPermissionRequest) {
            pendingOverlayPermissionRequest = false
            if (AssistantOverlayPermission.isGranted(this)) {
                if (!AssistantOverlayPermission.start(this)) {
                    Toast.makeText(this, "Floating assistant could not start. Open AI4FFbd and try again.", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(this, "Floating assistant permission was not enabled.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val retained = lastCustomNonConfigurationInstance as? SessionRuntime
        if (retained != null) {
            sessionClock = retained.sessionClock
            frameTimingTracker = retained.frameTimingTracker
            evidenceDatabase = retained.evidenceDatabase
            evidenceStore = retained.evidenceStore
        } else {
            evidenceDatabase = EvidenceDatabase(applicationContext)
            // A process restart cannot safely resume a monotonic session clock.
            // Recover persisted ACTIVE rows before presenting a fresh IDLE session.
            val recoveredSessions = evidenceDatabase.recoverActiveSessions(System.currentTimeMillis())
            evidenceStore = EvidenceSessionStore(evidenceDatabase)
            sessionClock = SessionClock()
            frameTimingTracker = FrameTimingTracker()
            if (recoveredSessions > 0) {
                Toast.makeText(
                    this,
                    "$recoveredSessions interrupted session(s) marked incomplete",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        setContent {
            AI4FFbdAssistantScreen(
                onTrain = {
                    AlertDialog.Builder(this)
                        .setTitle("Start AI evidence session")
                        .setMessage("This build does not train or fine-tune an AI model yet. Continue starts a local diagnostic session; screen capture is a separate optional Android consent step. No microphone or game-control access is used.")
                        .setPositiveButton("Continue") { _, _ ->
                            if (!sessionClock.isRunning) toggleSession()
                            requestScreenCaptureConsent()
                        }
                        .setNegativeButton("Not now", null)
                        .show()
                },
                onEnableFloating = {
                    if (AssistantOverlayPermission.isGranted(this)) {
                        if (!AssistantOverlayPermission.start(this)) {
                            Toast.makeText(this, "Could not start floating assistant", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        pendingOverlayPermissionRequest = true
                        startActivity(AssistantOverlayPermission.settingsIntent(this))
                    }
                },
                onOpenEvidence = { showEvidenceReports() },
                onAsk = { question -> answerAssistantQuestion(question) },
                onSpeak = { text -> speakCoachReply(text) }
            )
        }
        if (sessionClock.isRunning) {
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    override fun onRetainCustomNonConfigurationInstance(): Any =
        SessionRuntime(sessionClock, frameTimingTracker, evidenceDatabase, evidenceStore)

    override fun onDestroy() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        coachTts?.stop()
        coachTts?.shutdown()
        coachTts = null
        super.onDestroy()
    }

    /**
     * Optional user-triggered speech output. Uses the Android TTS engine;
     * offline availability depends on the voice data installed on the device.
     * No microphone permission or audio recording is requested.
     */
    private fun speakCoachReply(text: String) {
        if (text.isBlank()) return
        val engine = coachTts
        if (engine != null && coachTtsReady) {
            engine.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "ai4ffbd-coach")
            return
        }
        if (engine != null) {
            Toast.makeText(this, "Bengali voice is still initializing. Try again shortly.", Toast.LENGTH_SHORT).show()
            return
        }
        coachTts = TextToSpeech(this) { status ->
            val tts = coachTts ?: return@TextToSpeech
            if (status != TextToSpeech.SUCCESS) {
                Toast.makeText(this, "Android speech engine is unavailable.", Toast.LENGTH_LONG).show()
                return@TextToSpeech
            }
            val bangla = Locale("bn", "BD")
            val result = tts.setLanguage(bangla)
            coachTtsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            if (!coachTtsReady) {
                val fallback = tts.setLanguage(Locale("bn"))
                coachTtsReady = fallback != TextToSpeech.LANG_MISSING_DATA &&
                    fallback != TextToSpeech.LANG_NOT_SUPPORTED
            }
            if (coachTtsReady) tts.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "ai4ffbd-coach")
            else Toast.makeText(this, "Bengali voice data is not installed in the Android speech engine.", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Offline chat bridge. It interprets only explicit user-reported symptoms and
     * routes them through the evidence-grounded coach; unknown questions abstain.
     */
    private fun answerAssistantQuestion(question: String): String {
        val observation = CoachQuestionInterpreter.classify(question)
        val evidence = mutableListOf<CoachEvidence>()
        if (observation != CoachObservation.NO_SPECIFIC_ISSUE) {
            evidence += CoachEvidence(
                evidenceId = "chat-note-" + java.util.UUID.randomUUID().toString(),
                kind = CoachEvidenceKind.USER_NOTE,
                summary = question,
                status = EvidenceStatus.OK
            )
        }

        // Reuse only persisted, app-owned diagnostic records. These are not game FPS
        // or hidden gameplay measurements; the metric names retain their app scope.
        val recentSessions = evidenceDatabase.sessionSummaries().take(5)
        val recentRecords = recentSessions.flatMap { summary ->
            evidenceDatabase.recordsForSession(summary.sessionId).takeLast(40)
        }.takeLast(80)
        recentRecords.forEach { record ->
            when {
                record.metric == "app.frame.average_ms" || record.metric == "app.frame.p95_ms" -> {
                    val numeric = record.value?.toDoubleOrNull()
                    if (numeric != null && numeric.isFinite() && numeric >= 0.0) {
                        evidence += CoachEvidence(
                            evidenceId = record.evidenceId,
                            kind = CoachEvidenceKind.APP_FRAME_TIMING,
                            summary = record.metric + " = " + numeric + " " + (record.unit ?: ""),
                            metric = record.metric,
                            value = numeric,
                            unit = record.unit,
                            status = record.status
                        )
                    }
                }
                record.metric == "device.thermal.status" -> {
                    evidence += CoachEvidence(
                        evidenceId = record.evidenceId,
                        kind = CoachEvidenceKind.APP_THERMAL_STATUS,
                        summary = "Android thermal status: " + (record.value ?: "unavailable"),
                        metric = record.metric,
                        status = record.status
                    )
                }
            }
        }

        val device = collectDeviceProfile()
        val profile = FreeFireSettingsProfileStore(evidenceDatabase).all()
            .firstOrNull { it.deviceModel.equals(device.model, ignoreCase = true) }
        val report = EvidenceGroundedCoach.analyze(
            CoachInput(
                observation = observation,
                evidence = evidence,
                deviceModel = device.model,
                gameEdition = profile?.edition,
                gameVersion = profile?.gameVersion
            )
        )
        return buildString {
            appendLine(report.summary)
            report.recommendations.forEach { item ->
                appendLine()
                appendLine(item.title)
                appendLine(item.explanation)
                appendLine("পরীক্ষার প্রস্তাব: " + item.reversibleAction)
                appendLine("Confidence: " + item.confidence)
                appendLine("Evidence IDs: " + item.evidenceIds.joinToString())
            }
            if (recentSessions.isNotEmpty()) {
                appendLine()
                appendLine("সাম্প্রতিক local diagnostic sessions:")
                recentSessions.forEach { session ->
                    appendLine(
                        "• " + session.state + " | " + session.recordCount +
                            " records | " + java.text.DateFormat.getDateTimeInstance().format(
                                java.util.Date(session.startedAtUtcMs)
                            )
                    )
                }
            } else {
                appendLine()
                appendLine("এখনো কোনো saved diagnostic session পাওয়া যায়নি।")
            }
            if (profile != null) {
                appendLine()
                appendLine("Saved settings context: " + profile.edition + " / " + (profile.gameVersion ?: "version unknown"))
            }
            if (report.recommendations.isEmpty()) {
                appendLine()
                appendLine("এই প্রশ্নে নির্ভরযোগ্য পরামর্শ দেওয়ার মতো নির্দিষ্ট evidence পাওয়া যায়নি।")
                appendLine("আরও নির্দিষ্টভাবে কী দেখেছেন তা লিখুন, অথবা একটি consented diagnostic session নিন।")
            }
            appendLine()
            appendLine("সীমাবদ্ধতা: session metrics companion app-এর Android diagnostics; এগুলো game FPS, aim, hitbox বা server hit registration মাপে না।")
        }.trim()
    }

    private fun renderDashboard() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 28)
            setBackgroundColor(0xFFF4F6FA.toInt())
        }
        root.addView(TextView(this).apply {
            text = "FF Live Evidence Monitor"
            textSize = 24f
            setTextColor(0xFF152238.toInt())
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = "Device diagnostics • Local session evidence"
            textSize = 14f
            setTextColor(0xFF526176.toInt())
            setPadding(0, 6, 0, 20)
        }, matchWrap())
        root.addView(sectionTitle("DEVICE PROFILE"), matchWrap())
        root.addView(infoCard(collectDeviceProfile().toDisplayText()), matchWrap())
        root.addView(sectionTitle("DEVICE COMPATIBILITY").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        root.addView(infoCard(collectCapabilityProfile().toDisplayText()), matchWrap())
        root.addView(sectionTitle("BATTERY").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        root.addView(infoCard(readBatteryStatus()), matchWrap())
        root.addView(sectionTitle("FREE FIRE SETTINGS PROFILES").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        root.addView(infoCard("Save settings exactly as shown in your own game UI. Numeric ranges are entered by you; this app does not assume a universal sensitivity scale."), matchWrap())
        root.addView(Button(this).apply {
            text = "Create settings profile"
            setOnClickListener { showSettingsProfileEditor() }
        }, matchWrap().apply { topMargin = 8 })
        root.addView(Button(this).apply {
            text = "View saved profiles"
            setOnClickListener { showSettingsProfileList() }
        }, matchWrap().apply { topMargin = 8 })
        root.addView(Button(this).apply {
            text = "Import settings profile JSON"
            setOnClickListener { openSettingsProfileImport() }
        }, matchWrap().apply { topMargin = 8 })
        root.addView(Button(this).apply {
            text = "Compare saved profiles"
            setOnClickListener { chooseProfilesForComparison() }
        }, matchWrap().apply { topMargin = 8 })
        root.addView(Button(this).apply {
            text = "Open Expert AI Coach"
            setOnClickListener { showExpertCoachWorkspace() }
        }, matchWrap().apply { topMargin = 12 })

        root.addView(sectionTitle("SESSION").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        sessionStatus = infoCard("No active session")
        root.addView(sessionStatus, matchWrap())
        sessionButton = Button(this).apply {
            text = "Start local session"
            setOnClickListener { toggleSession() }
        }
        root.addView(sessionButton, matchWrap().apply { topMargin = 10 })

        root.addView(sectionTitle("DEVICE PERFORMANCE").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        performanceStatus = infoCard("No diagnostic sample captured")
        root.addView(performanceStatus, matchWrap())
        captureButton = Button(this).apply {
            text = "Capture device diagnostics"
            isEnabled = false
            setOnClickListener { capturePerformanceSnapshot() }
        }
        root.addView(captureButton, matchWrap().apply { topMargin = 8 })
        screenCaptureStatus = infoCard("Screen capture is off. Nothing is recorded until you start it and approve Android's capture prompt.")
        root.addView(screenCaptureStatus, matchWrap().apply { topMargin = 8 })
        val screenCaptureButton = Button(this).apply {
            text = "Start consent-based screen evidence"
            isEnabled = false
            setOnClickListener { requestScreenCaptureConsent() }
        }
        root.addView(screenCaptureButton, matchWrap().apply { topMargin = 8 })
        captureButton.tag = screenCaptureButton

        root.addView(sectionTitle("LOCAL EVIDENCE").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        evidenceStatus = infoCard("0 records • Stored in memory for this app session")
        root.addView(evidenceStatus, matchWrap())
        checkpointButton = Button(this).apply {
            text = "Add manual checkpoint"
            isEnabled = false
            setOnClickListener {
                val nowElapsed = SystemClock.elapsedRealtime()
                val added = evidenceStore.addCheckpoint(System.currentTimeMillis(), nowElapsed)
                if (added) updateEvidenceStatus()
            }
        }
        root.addView(checkpointButton, matchWrap().apply { topMargin = 8 })
        val exportButton = Button(this).apply {
            text = "Export evidence metadata (JSON)"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, "ff-evidence-export.json")
                }
                startActivityForResult(intent, REQUEST_EXPORT_JSON)
            }
        }
        root.addView(exportButton, matchWrap().apply { topMargin = 8 })
        root.addView(TextView(this).apply {
            text = "JSON contains session and evidence metadata, not the JPEG image bytes. To export actual captured frames, open Session history → select a session → Export session bundle (ZIP)."
            textSize = 12f
            setTextColor(0xFF65748A.toInt())
            setPadding(2, 6, 2, 0)
        }, matchWrap())
        val historyButton = Button(this).apply {
            text = "Session history & timeline"
            setOnClickListener { showSessionHistory() }
        }
        root.addView(historyButton, matchWrap().apply { topMargin = 8 })
        root.addView(Button(this).apply { text = "Compare two sessions"; setOnClickListener { showSessionComparison() } }, matchWrap().apply { topMargin = 8 })
        root.addView(Button(this).apply {
            text = "Check for app updates"
            setOnClickListener { checkForUpdates() }
        }, matchWrap().apply { topMargin = 8 })

        root.addView(TextView(this).apply {
            text = "Diagnostics read public Android APIs. App CPU time is cumulative for this app process, not a CPU percentage. Thermal and battery temperature readings may be unavailable on some devices. No game process, hidden touch data or server-side game state is measured. Evidence records are stored locally in SQLite. JSON export is user-initiated through Android document picker."
            textSize = 12f
            setTextColor(0xFF65748A.toInt())
            setPadding(2, 20, 2, 0)
        }, matchWrap())
        scroll.addView(root)
        // Keep the legacy controls initialized for the existing session/evidence workflows.
        // The user-facing presentation is now the Compose AI4FFbd coach UI.
        setContent {
            AI4FFbdHomeScreen(
                sessionActive = sessionClock.isRunning,
                evidenceCount = evidenceStore.recordCount,
                deviceLabel = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
                captureStatus = screenCaptureStatus.text.toString(),
                revision = uiRevision,
                onToggleSession = { toggleSession(); refreshCoachUi() },
                onStartCapture = { requestScreenCaptureConsent() },
                onCaptureDiagnostics = { capturePerformanceSnapshot(); refreshCoachUi() },
                onCheckpoint = { evidenceStore.addCheckpoint(System.currentTimeMillis(), SystemClock.elapsedRealtime()); updateEvidenceStatus(); refreshCoachUi() },
                onProfiles = { showSettingsProfileList() },
                onCreateProfile = { showSettingsProfileEditor() },
                onScanScreenshots = { hudScreenshotPicker.launch("image/*") },
                onAnnotateHud = { hudAnnotationPicker.launch("image/*") },
                onImportProfile = { openSettingsProfileImport() },
                onCompareProfiles = { chooseProfilesForComparison() },
                onCoach = { showExpertCoachWorkspace() },
                onHistory = { showSessionHistory() },
                onCompareSessions = { showSessionComparison() },
                onUpdates = { checkForUpdates() }
            )
        }
    }

    private fun openHudAnnotation(uri: android.net.Uri) {
        var sourceWidth = 0
        var sourceHeight = 0
        val bitmap = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                ?: throw IllegalArgumentException("Unable to inspect screenshot")
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported or invalid screenshot" }
            sourceWidth = bounds.outWidth
            sourceHeight = bounds.outHeight
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600 && sample <= (1 shl 29)) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: throw IllegalArgumentException("Unable to decode screenshot")
        } catch (error: Exception) {
            Toast.makeText(this, "Could not open HUD screenshot: ${error.localizedMessage ?: "invalid image"}", Toast.LENGTH_LONG).show()
            return
        }
        if (bitmap == null) {
            Toast.makeText(this, "Unsupported or invalid screenshot", Toast.LENGTH_LONG).show()
            return
        }
        val digest = try {
            fingerprintScreenshot(uri)
        } catch (error: Exception) {
            bitmap.recycle()
            Toast.makeText(this, "Screenshot fingerprint failed: ${error.localizedMessage ?: "read error"}", Toast.LENGTH_LONG).show()
            return
        }
        val annotationView = HudAnnotationView(this, bitmap)
        val controlLabels = listOf("Fire Button", "Joystick", "Scope Button", "Jump Button", "Crouch Button", "Prone Button", "Other")
        val controlPicker = android.widget.Spinner(this).apply {
            adapter = android.widget.ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, controlLabels)
        }
        val savedRegions = mutableListOf<Pair<String, NormalizedHudRect>>()
        val status = TextView(this).apply { text = "No regions added yet."; textSize = 12f }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 8, 16, 8)
            addView(TextView(this@MainActivity).apply { text = "Select a visible control, draw its region, then tap Add region."; textSize = 13f })
            addView(controlPicker, matchWrap())
            addView(annotationView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (resources.displayMetrics.heightPixels * 0.40f).toInt()
            ))
            addView(status, matchWrap())
            addView(TextView(this@MainActivity).apply {
                text = "Geometry is stored only as screenshot annotations. It does not read or control gameplay touches."
                textSize = 12f
            }, matchWrap())
        }
        val dialog = AlertDialog.Builder(this).setTitle("Review HUD screenshot")
            .setView(ScrollView(this).apply { addView(content) })
            .setNegativeButton("Cancel") { _, _ -> bitmap.recycle() }
            .setNeutralButton("Add region", null)
            .setPositiveButton("Save all regions", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val rect = annotationView.normalizedSelection()
                if (rect == null) {
                    Toast.makeText(this, "Draw a valid region first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val label = controlLabels[controlPicker.selectedItemPosition]
                if (savedRegions.any { it.first == label }) {
                    Toast.makeText(this, "This control already has a region. Choose another control.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                savedRegions += label to rect
                status.text = savedRegions.joinToString("\n") { (name, box) ->
                    "$name: %.3f, %.3f – %.3f, %.3f".format(Locale.US, box.left, box.top, box.right, box.bottom)
                }
                annotationView.clearSelection()
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val validation = HudAnnotationBatchValidator.validate(
                    savedRegions.map { (label, bounds) -> HudControlRegion(label, bounds) }
                )
                if (validation.isNotEmpty()) {
                    Toast.makeText(this, validation.joinToString(" "), Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val payload = org.json.JSONObject().apply {
                    put("schema_version", 2)
                    put("kind", "user_annotated_hud_control_bounds")
                    put("source_sha256", digest)
                    // Store original source dimensions, not the downsampled preview size.
                    put("image_width_px", sourceWidth)
                    put("image_height_px", sourceHeight)
                    put("saved_at_utc_ms", System.currentTimeMillis())
                    put("review_required", true)
                    put("regions", org.json.JSONArray().apply {
                        savedRegions.forEach { (label, rect) ->
                            put(org.json.JSONObject().apply {
                                put("control_label", label)
                                put("left", rect.left); put("top", rect.top)
                                put("right", rect.right); put("bottom", rect.bottom)
                            })
                        }
                    })
                }
                val preferences = getSharedPreferences("ai4ffbd_hud_annotations", Context.MODE_PRIVATE)
                val current = preferences.getString("annotations", "[]") ?: "[]"
                val updated = runCatching {
                    HudAnnotationArchive.append(current, payload.toString())
                }.getOrElse { error ->
                    Toast.makeText(this, "Could not save annotations: ${error.localizedMessage ?: "invalid archive"}", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                if (!preferences.edit().putString("annotations", updated).commit()) {
                    Toast.makeText(this, "Storage write failed. No annotation was saved.", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                Toast.makeText(this, "Saved ${savedRegions.size} HUD control region(s) locally", Toast.LENGTH_LONG).show()
                dialog.dismiss()
            }
        }
        dialog.setOnDismissListener { if (!bitmap.isRecycled) bitmap.recycle() }
        dialog.show()
    }

    /**
     * Fingerprints a user-selected image with a strict compressed-input bound.
     * This prevents a provider from streaming an unexpectedly large file forever.
     */
    private fun fingerprintScreenshot(uri: android.net.Uri): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val input = contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Unable to read selected screenshot")
        var totalBytes = 0L
        input.use { stream ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                totalBytes += count
                require(totalBytes <= MAX_SCREENSHOT_IMPORT_BYTES) {
                    "Screenshot exceeds the 20 MiB import limit"
                }
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        require(totalBytes > 0L) { "Selected screenshot is empty" }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun scanSensitivityScreenshot(uri: android.net.Uri) {
        val screenshotSha256 = runCatching {
            fingerprintScreenshot(uri)
        }.getOrElse { error ->
            if (!isFinishing && !isDestroyed) {
                Toast.makeText(this, "Unable to fingerprint screenshot: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
            }
            return
        }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromFilePath(this, uri)
            Toast.makeText(this, "Reading screenshot on this device…", Toast.LENGTH_SHORT).show()
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (isFinishing || isDestroyed) return@addOnSuccessListener
                    val candidates = SensitivityOcrParser.parse(result.text)
                    if (candidates.isEmpty()) {
                        AlertDialog.Builder(this).setTitle("Sensitivity scan")
                            .setMessage("No supported sensitivity labels were matched. You can enter settings manually.\n\nRecognized text:\n" + result.text.take(1800))
                            .setPositiveButton("OK", null).show()
                    } else {
                        showOcrCandidateReview(candidates, result.text, screenshotSha256, uri)
                    }
                }
                .addOnFailureListener { error ->
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Screenshot OCR failed: " + (error.localizedMessage ?: "unknown error"), Toast.LENGTH_LONG).show()
                    }
                }
                .addOnCompleteListener { recognizer.close() }
        } catch (error: Exception) {
            recognizer.close()
            if (!isFinishing && !isDestroyed) {
                Toast.makeText(this, "Unable to read selected image: " + (error.localizedMessage ?: "invalid image"), Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Lets the user correct every OCR candidate and explicitly confirm its range
     * before it is written to the existing local SQLite settings-profile store.
     */
    private fun showOcrCandidateReview(
        candidates: List<OcrSettingCandidate>,
        recognizedText: String,
        screenshotSha256: String,
        screenshotUri: android.net.Uri
    ) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 8, 20, 8)
        }
        val previewBitmap = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(screenshotUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            contentResolver.openInputStream(screenshotUri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull()
        previewBitmap?.let { preview ->
            form.addView(ImageView(this).apply {
                setImageBitmap(preview)
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = "Selected screenshot preview"
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (resources.displayMetrics.heightPixels * 0.22f).toInt()))
        }
        fun addLabel(text: String) {
            form.addView(TextView(this).apply {
                this.text = text
                textSize = 13f
                setTextColor(0xFF526176.toInt())
                setPadding(0, 10, 0, 2)
            }, matchWrap())
        }
        fun addField(hint: String, value: String): android.widget.EditText {
            val field = android.widget.EditText(this).apply {
                this.hint = hint
                setText(value)
                textSize = 14f
                isSingleLine = true
            }
            form.addView(field, matchWrap())
            return field
        }
        addLabel("Game edition")
        val editionSpinner = android.widget.Spinner(this)
        val editionValues = listOf(FreeFireEdition.FREE_FIRE, FreeFireEdition.FREE_FIRE_MAX)
        editionSpinner.adapter = android.widget.ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Free Fire", "Free Fire MAX")
        )
        form.addView(editionSpinner, matchWrap())
        addLabel("Check every OCR value against the screenshot. Enter the minimum and maximum exactly as shown in your own game UI; no universal range is assumed. Nothing is saved until you press Save.")
        val rows = candidates.map { candidate ->
            addLabel(candidate.key.replace('_', ' ').uppercase(Locale.ROOT))
            val value = addField("Value", candidate.value.toString())
            val minimum = addField("Minimum shown by game (enter from your game UI)", "")
            val maximum = addField("Maximum shown by game (enter from your game UI)", "")
            Triple(candidate, value, Pair(minimum, maximum))
        }
        addLabel("Optional notes")
        val notes = addField("e.g. screenshot date / game version", "")
        val scroll = ScrollView(this).apply {
            addView(form)
            isFillViewport = true
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Review OCR candidates")
            .setView(scroll)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save reviewed profile", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                try {
                    val settings = rows.map { (candidate, valueField, rangeFields) ->
                        val value = valueField.text.toString().trim().toInt()
                        val minimum = rangeFields.first.text.toString().trim().toInt()
                        val maximum = rangeFields.second.text.toString().trim().toInt()
                        NumericGameSetting(candidate.key, value, minimum, maximum, candidate.sourceLine, candidate.confidence.name)
                    }
                    val device = collectDeviceProfile()
                    val profile = FreeFireSettingsProfile(
                        profileId = java.util.UUID.randomUUID().toString(),
                        edition = editionValues[editionSpinner.selectedItemPosition],
                        gameVersion = null,
                        deviceManufacturer = device.manufacturer,
                        deviceModel = device.model,
                        androidApiLevel = device.apiLevel,
                        displayWidthPx = device.displayWidthPx,
                        displayHeightPx = device.displayHeightPx,
                        refreshRateHz = device.refreshRateHz,
                        captureSource = SettingsCaptureSource.USER_SCREENSHOT_REVIEW,
                        capturedAtUtcMs = System.currentTimeMillis(),
                        settings = settings,
                        notes = buildString {
                            append("OCR screenshot reviewed and confirmed by user.")
                            append("\\nScreenshot SHA-256: ").append(screenshotSha256)
                            append("\\nOCR engine: Google ML Kit bundled Latin recognizer")
                            append("\\nOCR candidate count: ").append(candidates.size)
                            append("\\nOCR review: user-edited/confirmed before local save")
                            notes.text.toString().trim().takeIf { it.isNotEmpty() }?.let { append("\n").append(it) }
                            append("\nOCR source text (truncated): ")
                            append(recognizedText.take(1200))
                        }
                    )
                    val issues = FreeFireSettingsProfileValidator.validate(profile)
                    require(issues.isEmpty()) { issues.joinToString("\n") { it.message } }
                    FreeFireSettingsProfileStore(evidenceDatabase).save(profile)
                    dialog.dismiss()
                    Toast.makeText(this, "Reviewed settings saved locally", Toast.LENGTH_LONG).show()
                } catch (error: Exception) {
                    AlertDialog.Builder(this).setTitle("Review values")
                        .setMessage(error.message ?: "Please correct the values and ranges.")
                        .setPositiveButton("OK", null).show()
                }
            }
        }
        dialog.setOnDismissListener { previewBitmap?.takeIf { !it.isRecycled }?.recycle() }
        dialog.show()
    }
    private var uiRevision by mutableIntStateOf(0)

    private fun refreshCoachUi() {
        uiRevision++
    }

    /**
     * Displays reports from saved local sessions. Sharing is user-triggered and
     * uses Android's chooser; no evidence is uploaded automatically.
     */
    private fun showEvidenceReports() {
        val sessions = evidenceDatabase.sessionSummaries()
        if (sessions.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Evidence & Reports")
                .setMessage("এখনো কোনো saved diagnostic session নেই। Train AI থেকে session শুরু করলে এখানে report পাওয়া যাবে।")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val labels = sessions.map { session ->
            val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .format(Date(session.startedAtUtcMs))
            "$date • ${session.state} • ${session.recordCount} records"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Evidence history")
            .setItems(labels) { _, index ->
                val session = sessions[index]
                val report = EvidenceReportBuilder.build(
                    session,
                    evidenceDatabase.recordsForSession(session.sessionId)
                ).toMarkdown()
                val content = TextView(this).apply {
                    text = report
                    textSize = 13f
                    setPadding(24, 16, 24, 16)
                    setTextIsSelectable(true)
                }
                val scroll = ScrollView(this).apply { addView(content) }
                AlertDialog.Builder(this)
                    .setTitle("Diagnostic report")
                    .setView(scroll)
                    .setNeutralButton("Copy") { _, _ ->
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("AI4FFbd diagnostic report", report))
                        Toast.makeText(this, "Report copied", Toast.LENGTH_SHORT).show()
                    }
                    .setPositiveButton("Share") { _, _ ->
                        startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/markdown"
                                putExtra(Intent.EXTRA_TEXT, report)
                                putExtra(Intent.EXTRA_SUBJECT, "AI4FFbd Diagnostic Report")
                            },
                            "Share diagnostic report"
                        ))
                    }
                    .setNegativeButton("Close", null)
                    .show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    /**
     * Coach workspace preview. Automatic gameplay vision is not enabled in this build.
     * Never present user-entered observations as machine-detected facts.
     */
    private fun showExpertCoachWorkspace() {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 8, 12, 8)
        }
        form.addView(TextView(this).apply {
            text = "Ask about your gameplay. This preview reasons from your description and saved settings context. Automatic bullet, target and hitbox detection is not enabled yet."
            textSize = 14f
        }, matchWrap())
        val question = android.widget.EditText(this).apply {
            hint = "Example: Why does my aim go above the target with this gun?"
            minLines = 3
            setSingleLine(false)
        }
        form.addView(question, matchWrap())
        form.addView(TextView(this).apply {
            text = "What are you observing?"
            setPadding(0, 12, 0, 4)
        }, matchWrap())
        val choices = listOf(
            "Aim goes above target" to CoachObservation.AIM_OVERSHOOTS_REPORTED,
            "Aim stays below target" to CoachObservation.AIM_STAYS_LOW_REPORTED,
            "Performance feels unstable" to CoachObservation.PERFORMANCE_FEELS_UNSTABLE,
            "Not sure / other" to CoachObservation.NO_SPECIFIC_ISSUE
        )
        val selector = android.widget.Spinner(this).apply {
            adapter = android.widget.ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                choices.map { it.first }
            )
        }
        form.addView(selector, matchWrap())
        val dialog = AlertDialog.Builder(this)
            .setTitle("Expert Coach • Preview")
            .setView(ScrollView(this).apply { addView(form) })
            .setNegativeButton("Close", null)
            .setPositiveButton("Analyze", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val prompt = question.text.toString().trim()
                if (prompt.isBlank()) {
                    question.error = "Describe what happened first"
                    return@setOnClickListener
                }
                val observation = choices[selector.selectedItemPosition].second
                val evidence = if (observation != CoachObservation.NO_SPECIFIC_ISSUE) {
                    listOf(CoachEvidence(
                        evidenceId = "user-note-" + java.util.UUID.randomUUID().toString(),
                        kind = CoachEvidenceKind.USER_NOTE,
                        summary = prompt,
                        status = EvidenceStatus.OK
                    ))
                } else emptyList()
                val profile = FreeFireSettingsProfileStore(evidenceDatabase).all()
                    .firstOrNull { it.deviceModel == collectDeviceProfile().model }
                val report = EvidenceGroundedCoach.analyze(
                    CoachInput(
                        observation = observation,
                        evidence = evidence,
                        deviceModel = collectDeviceProfile().model,
                        gameEdition = profile?.edition,
                        gameVersion = profile?.gameVersion
                    )
                )
                val response = buildString {
                    appendLine(report.summary)
                    appendLine()
                    report.recommendations.forEach { recommendation ->
                        appendLine(recommendation.title)
                        appendLine(recommendation.explanation)
                        appendLine("Suggested test: " + recommendation.reversibleAction)
                        appendLine("Confidence: " + recommendation.confidence)
                        appendLine("Evidence: " + recommendation.evidenceIds.joinToString())
                        appendLine()
                    }
                    if (report.recommendations.isEmpty()) {
                        appendLine("I cannot identify the cause from this description alone.")
                        appendLine("Capture a consented session and collect more specific evidence before drawing a conclusion.")
                    }
                    appendLine("Not measured: bullet trajectory, opponent hitbox, aim-assist and server hit registration.")
                    if (report.limitations.isNotEmpty()) {
                        appendLine()
                        appendLine("Limitations:")
                        report.limitations.forEach { appendLine("• " + it) }
                    }
                }
                dialog.dismiss()
                AlertDialog.Builder(this)
                    .setTitle("Coach analysis • " + report.status)
                    .setMessage(response)
                    .setPositiveButton("Close", null)
                    .show()
            }
        }
        dialog.show()
    }

    private fun collectDeviceProfile(): DeviceProfile {
        val metrics = resources.displayMetrics
        val refreshRate = if (android.os.Build.VERSION.SDK_INT >= 30) {
            display?.refreshRate
        } else {
            legacyRefreshRate()
        }
        return DeviceProfile(
            manufacturer = android.os.Build.MANUFACTURER.orUnknown(),
            model = android.os.Build.MODEL.orUnknown(),
            androidRelease = android.os.Build.VERSION.RELEASE.orUnknown(),
            apiLevel = android.os.Build.VERSION.SDK_INT,
            displayWidthPx = metrics.widthPixels,
            displayHeightPx = metrics.heightPixels,
            densityDpi = metrics.densityDpi,
            refreshRateHz = refreshRate
        )
    }

    private fun collectCapabilityProfile(): DeviceCapabilityProfile {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val memory = android.app.ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memory)
        return DeviceCapabilityProfile.from(
            apiLevel = android.os.Build.VERSION.SDK_INT,
            totalRamBytes = memory.totalMem,
            availableRamBytes = memory.availMem,
            processorCount = Runtime.getRuntime().availableProcessors(),
            isLowRamDevice = activityManager.isLowRamDevice
        )
    }

    @Suppress("DEPRECATION")
    private fun legacyRefreshRate(): Float = windowManager.defaultDisplay.refreshRate

    private fun readBatteryStatus(): String {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return "Battery status unavailable"
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (level < 0 || scale <= 0) return "Battery level unavailable"
        val percent = (level * 100) / scale
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return "${percent}% • ${if (charging) "Charging or full" else "Not charging"}"
    }

    private fun toggleSession() {
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        if (sessionClock.start(nowElapsed)) {
            evidenceStore.startSession(nowWall, nowElapsed, collectDeviceProfile())
            if (::sessionStatus.isInitialized) sessionStatus.text = "Session active • Local timer running"
            if (::sessionButton.isInitialized) sessionButton.text = "Stop session"
            if (::checkpointButton.isInitialized) checkpointButton.isEnabled = true
            if (::captureButton.isInitialized) {
                captureButton.isEnabled = true
                (captureButton.tag as? Button)?.isEnabled = true
            }
            frameTimingTracker.reset()
            Choreographer.getInstance().postFrameCallback(frameCallback)
            updateEvidenceStatus()
        } else {
            stopScreenEvidenceService()
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            val frameSummary = frameTimingTracker.summary(collectDeviceProfile().refreshRateHz ?: 60f)
            if (frameSummary != null) {
                evidenceStore.addSystemReading("app.frame.average_ms", frameSummary.averageFrameMs.toString(), "ms", EvidenceStatus.OK, "Choreographer.FrameCallback", nowWall, nowElapsed)
                evidenceStore.addSystemReading("app.frame.p95_ms", frameSummary.p95FrameMs.toString(), "ms", EvidenceStatus.OK, "Choreographer.FrameCallback", nowWall, nowElapsed)
                evidenceStore.addSystemReading("app.frame.slow_count", frameSummary.slowFrameCount.toString(), "frames", EvidenceStatus.OK, "1.5x target interval threshold", nowWall, nowElapsed)
                evidenceStore.addSystemReading("app.frame.sample_count", frameSummary.sampleCount.toString(), "frames", EvidenceStatus.OK, "Choreographer.FrameCallback", nowWall, nowElapsed)
            }
            val duration = sessionClock.stop(nowElapsed) ?: 0L
            evidenceStore.stopSession(nowWall, nowElapsed)
            if (::sessionStatus.isInitialized) sessionStatus.text = "Session stopped • Duration: ${duration / 1000}s"
            if (::sessionButton.isInitialized) sessionButton.text = "Start local session"
            if (::checkpointButton.isInitialized) checkpointButton.isEnabled = false
            if (::captureButton.isInitialized) {
                captureButton.isEnabled = false
                (captureButton.tag as? Button)?.isEnabled = false
            }
            updateEvidenceStatus()
        }
    }

    private fun requestScreenCaptureConsent() {
        if (!sessionClock.isRunning || evidenceStore.activeSessionIdentifier == null) {
            Toast.makeText(this, "Start a diagnostic session first", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Screen evidence permission")
            .setMessage("Android will ask what you want to share. Choose only the app window when available. While active, this app samples up to 120 frames (about one per second), stores JPEG files privately on this device, and shows an ongoing notification with a Stop control. No upload occurs.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE)
            }
            .show()
    }

    private fun startScreenEvidenceService(resultCode: Int, resultData: Intent) {
        val sessionId = evidenceStore.activeSessionIdentifier ?: return
        val serviceIntent = Intent(this, ScreenEvidenceService::class.java).apply {
            putExtra(ScreenEvidenceService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenEvidenceService.EXTRA_RESULT_DATA, resultData)
            putExtra(ScreenEvidenceService.EXTRA_SESSION_ID, sessionId)
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent)
            else startService(serviceIntent)
            if (::screenCaptureStatus.isInitialized) screenCaptureStatus.text = "Screen capture permission approved. The foreground notification provides a Stop control. Samples are stored locally."
            refreshCoachUi()
        } catch (error: Exception) {
            if (::screenCaptureStatus.isInitialized) screenCaptureStatus.text = "Unable to start screen capture: ${error.javaClass.simpleName}"
            refreshCoachUi()
            Toast.makeText(this, "Screen capture could not start", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopScreenEvidenceService() {
        val stopIntent = Intent(this, ScreenEvidenceService::class.java).setAction(ScreenEvidenceService.ACTION_STOP)
        try {
            startService(stopIntent)
            if (::screenCaptureStatus.isInitialized) screenCaptureStatus.text = "Screen capture stop requested. Saved samples remain in this session's private storage."
        } catch (_: Exception) {
            stopService(Intent(this, ScreenEvidenceService::class.java))
            if (::screenCaptureStatus.isInitialized) screenCaptureStatus.text = "Screen capture service stopped."
        }
    }


    private fun checkForUpdates() {
        Toast.makeText(this, "Checking GitHub Releases…", Toast.LENGTH_SHORT).show()
        ReleaseUpdateChecker.check(this) { result ->
            if (isFinishing || isDestroyed) return@check
            when (result) {
                is UpdateCheckResult.Available -> AlertDialog.Builder(this)
                    .setTitle("Update available: ${result.version}")
                    .setMessage("A newer APK release is available. Open the official GitHub Release page to review the notes and download it. Android will ask you to approve installation.\\n\\n${result.notes.take(1200)}")
                    .setNegativeButton("Later", null)
                    .setPositiveButton("Open release") { _, _ ->
                        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(result.releaseUrl)))
                    }
                    .show()
                is UpdateCheckResult.UpToDate -> AlertDialog.Builder(this)
                    .setTitle("You're up to date")
                    .setMessage("Installed version: ${result.currentVersion}")
                    .setPositiveButton("OK", null).show()
                is UpdateCheckResult.Failed -> AlertDialog.Builder(this)
                    .setTitle("Update check unavailable")
                    .setMessage(result.reason)
                    .setPositiveButton("OK", null).show()
            }
        }
    }

    private fun capturePerformanceSnapshot() {
        if (!sessionClock.isRunning) return
        val sample = performanceReader.capture()
        val adaptive = performanceReader.captureAdaptiveRuntime()
        fun add(metric: String, value: String?, unit: String?, method: String) {
            evidenceStore.addSystemReading(
                metric = metric,
                value = value,
                unit = unit,
                status = if (value == null) EvidenceStatus.UNAVAILABLE else EvidenceStatus.OK,
                method = method,
                wallTimeMs = sample.capturedAtUtcMs,
                elapsedRealtimeMs = sample.elapsedRealtimeMs
            )
        }
        add("device.battery.level", sample.batteryPercent?.toString(), "percent", "BatteryManager")
        add("device.battery.temperature", sample.batteryTemperatureC?.toString(), "celsius", "ACTION_BATTERY_CHANGED")
        add("device.thermal.status", sample.thermalStatus, null, "PowerManager.currentThermalStatus")
        add("app.process.cpu_time", sample.appProcessCpuTimeMs.toString(), "ms", "Process.getElapsedCpuTime")
        add("runtime.available_ram", adaptive.signals.availableRamBytes.toString(), "bytes", "ActivityManager.MemoryInfo")
        add("runtime.tier", adaptive.plan.tier.name, null, "AdaptiveRuntimePlanner")
        add("runtime.frame_dimension_limit", adaptive.plan.maxFrameDimensionPx.toString(), "px", "AdaptiveRuntimePlanner")
        add("runtime.frame_interval", adaptive.plan.minimumFrameIntervalMs.toString(), "ms", "AdaptiveRuntimePlanner")
        add("runtime.analysis_concurrency", adaptive.plan.maxConcurrentAnalysisTasks.toString(), "tasks", "AdaptiveRuntimePlanner")
        add("runtime.on_device_vision_allowed", adaptive.plan.allowOnDeviceVision.toString(), "boolean", "AdaptiveRuntimePlanner")
        if (::performanceStatus.isInitialized) {
            performanceStatus.text = buildString {
                appendLine("Captured at UTC ms: ${sample.capturedAtUtcMs}")
                appendLine("Battery: ${sample.batteryPercent?.let { "${it}%" } ?: "Unavailable"}")
                appendLine("Battery temperature: ${sample.batteryTemperatureC?.let { "${it}°C" } ?: "Unavailable"}")
                appendLine("Thermal status: ${sample.thermalStatus ?: "Unavailable"}")
                appendLine("Adaptive runtime tier: ${adaptive.plan.tier}")
                appendLine("Frame limit: ${adaptive.plan.maxFrameDimensionPx}px • Interval: ${adaptive.plan.minimumFrameIntervalMs}ms")
                appendLine("Analysis concurrency: ${adaptive.plan.maxConcurrentAnalysisTasks}")
                appendLine("On-device vision allowed: ${adaptive.plan.allowOnDeviceVision}")
                appendLine("Policy: ${adaptive.plan.explanation}")
                append("App process CPU time: ${sample.appProcessCpuTimeMs} ms (cumulative)")
            }
        }
        updateEvidenceStatus()
    }

    private fun updateEvidenceStatus() {
        if (::evidenceStatus.isInitialized) {
            evidenceStatus.text = "${evidenceStore.recordCount} records • Persistent local SQLite"
        }
        refreshCoachUi()
    }

    private fun showSessionComparison() {
        val sessions = evidenceDatabase.sessionSummaries()
        if (sessions.size < 2) {
            AlertDialog.Builder(this).setTitle("Session comparison").setMessage("At least two saved sessions are required.").setPositiveButton("OK", null).show()
            return
        }
        val labels = sessions.map { it.sessionId.take(8) + " • " + it.state + " • " + it.recordCount + " records" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose earlier session").setItems(labels) { _, first ->
            val remaining = sessions.indices.filter { it != first }
            AlertDialog.Builder(this).setTitle("Choose later session").setItems(remaining.map { labels[it] }.toTypedArray()) { _, selected ->
                val second = remaining[selected]
                val deltas = SessionComparison.compare(
                    evidenceDatabase.recordsForSession(sessions[first].sessionId),
                    evidenceDatabase.recordsForSession(sessions[second].sessionId)
                )
                val report = if (deltas.isEmpty()) "No directly comparable numeric metrics with matching units were found." else
                    deltas.joinToString("\n\n") { item ->
                        val percent = item.percentDelta?.let { String.format(Locale.US, "%.1f%%", it) } ?: "N/A (zero baseline)"
                        item.metric + ": " + item.earlierValue + " → " + item.laterValue +
                            (item.unit?.let { " " + it } ?: "") + "\nDelta: " + item.absoluteDelta + "\nChange: " + percent
                    }
                AlertDialog.Builder(this).setTitle("Session comparison")
                    .setMessage(report + "\n\nDescriptive comparison only; it does not prove that a setting caused the change or predict game outcomes.")
                    .setPositiveButton("Close", null).show()
            }.setNegativeButton("Cancel", null).show()
        }.setNegativeButton("Cancel", null).show()
    }

    private fun showSessionHistory() {
        val sessions = evidenceDatabase.sessionSummaries()
        if (sessions.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Session history")
                .setMessage("No saved sessions yet. Start and stop a diagnostic session to create history.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val labels = sessions.map { session ->
            val started = formatter.format(Date(session.startedAtUtcMs))
            "$started • ${session.state} • ${session.recordCount} records"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Session history")
            .setItems(labels) { _, index -> showSessionActions(sessions[index].sessionId) }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showSessionActions(sessionId: String) {
        val session = evidenceDatabase.sessions().firstOrNull { it.sessionId == sessionId } ?: return
        val summary = evidenceDatabase.sessionSummaries().firstOrNull { it.sessionId == sessionId } ?: return
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val started = formatter.format(Date(session.startedAtUtcMs))
        val ended = session.endedAtUtcMs?.let { formatter.format(Date(it)) } ?: "Not recorded"
        AlertDialog.Builder(this)
            .setTitle("Session details")
            .setMessage("State: ${session.state}\nStarted: $started\nEnded: $ended\nEvidence records: ${summary.recordCount}")
            .setItems(arrayOf("View evidence timeline", "View captured frames", "Export session bundle (ZIP)", "Export this session JSON", "Delete this session")) { _, choice ->
                when (choice) {
                    0 -> showSessionTimeline(sessionId)
                    1 -> showFrameGallery(sessionId)
                    2 -> exportSessionBundle(sessionId)
                    3 -> exportSession(sessionId)
                    4 -> confirmDeleteSession(sessionId)
                }
            }
            .setNegativeButton("Back") { _, _ -> showSessionHistory() }
            .show()
    }

    private fun showSessionTimeline(sessionId: String) {
        val records = evidenceDatabase.recordsForSession(sessionId)
        val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        val timeline = if (records.isEmpty()) {
            "No evidence records in this session."
        } else {
            records.joinToString("\n\n") { record ->
                val time = formatter.format(Date(record.timestampUtcMs))
                val value = record.value ?: "Unavailable"
                val unit = record.unit?.let { " $it" } ?: ""
                "$time  •  ${record.metric}\n$value$unit\nSource: ${record.source} • Status: ${record.status}\nMethod: ${record.method}"
            }
        }
        val body = TextView(this).apply {
            text = timeline
            textSize = 13f
            setTextColor(0xFF202B3C.toInt())
            setPadding(28, 16, 28, 16)
        }
        val scroll = ScrollView(this).apply { addView(body) }
        AlertDialog.Builder(this)
            .setTitle("Evidence timeline (${records.size})")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .setNeutralButton("Session actions") { _, _ -> showSessionActions(sessionId) }
            .show()
    }

    private fun showFrameGallery(sessionId: String) {
        val root = filesDir.canonicalFile
        val frames = evidenceDatabase.recordsForSession(sessionId)
            .filter { it.metric == "screen.sample.frame" && it.value != null }
            .mapNotNull { record ->
                runCatching { File(filesDir, record.value!!).canonicalFile }
                    .getOrNull()?.takeIf { it.path.startsWith(root.path + File.separator) && it.isFile }
            }
        if (frames.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Captured frames").setMessage("No saved frames are available for this session.").setPositiveButton("OK", null).show()
            return
        }
        val labels = frames.mapIndexed { index, file -> "Frame " + (index + 1) + " • " + (file.length() / 1024) + " KB" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Captured frames (" + frames.size + ")").setItems(labels) { _, index ->
            val bitmap = BitmapFactory.decodeFile(frames[index].absolutePath)
            if (bitmap == null) Toast.makeText(this, "Frame could not be decoded", Toast.LENGTH_SHORT).show()
            else {
                val image = ImageView(this).apply { setImageBitmap(bitmap); adjustViewBounds = true; setPadding(12, 12, 12, 12) }
                AlertDialog.Builder(this).setTitle(labels[index]).setView(ScrollView(this).apply { addView(image) })
                    .setPositiveButton("Close") { _, _ -> bitmap.recycle() }.setOnCancelListener { bitmap.recycle() }.show()
            }
        }.setNegativeButton("Close", null).show()
    }

    private fun exportSessionBundle(sessionId: String) {
        pendingBundleExportId = sessionId
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/zip"
            putExtra(Intent.EXTRA_TITLE, "ff-session-" + sessionId.take(8) + "-evidence.zip")
        }
        startActivityForResult(intent, REQUEST_EXPORT_SESSION_BUNDLE)
    }

    private fun writeSessionBundle(sessionId: String, destination: android.net.Uri) {
        val records = evidenceDatabase.recordsForSession(sessionId)
        val root = filesDir.canonicalFile
        val stream = contentResolver.openOutputStream(destination) ?: throw IllegalStateException("Unable to open destination")
        stream.use { raw -> ZipOutputStream(raw).use { zip ->
            zip.putNextEntry(ZipEntry("session-evidence.json"))
            zip.write(evidenceDatabase.exportSessionJson(sessionId).toByteArray(Charsets.UTF_8)); zip.closeEntry()
            records.filter { it.metric == "screen.sample.frame" && it.value != null }.forEachIndexed { index, record ->
                val candidate = File(filesDir, record.value!!).canonicalFile
                require(candidate.path.startsWith(root.path + File.separator) && candidate.isFile) { "Evidence frame path is invalid" }
                zip.putNextEntry(ZipEntry("frames/frame-" + (index + 1) + ".jpg"))
                FileInputStream(candidate).use { input -> input.copyTo(zip) }; zip.closeEntry()
            }
        } }
    }
    private fun exportSession(sessionId: String) {
        pendingSessionExportId = sessionId
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "ff-session-${sessionId.take(8)}.json")
        }
        startActivityForResult(intent, REQUEST_EXPORT_SESSION_JSON)
    }

    private fun confirmDeleteSession(sessionId: String) {
        AlertDialog.Builder(this)
            .setTitle("Delete session?")
            .setMessage("This permanently deletes this session's metadata and evidence records from this device. Export a copy first if you need one.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                val deleted = evidenceDatabase.deleteSession(sessionId)
                Toast.makeText(this, if (deleted) "Session deleted" else "Session not found", Toast.LENGTH_SHORT).show()
                updateEvidenceStatus()
                showSessionHistory()
            }
            .show()
    }

    @Deprecated("Use Activity Result API in a future cleanup")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMPORT_PROFILE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val json = contentResolver.openInputStream(uri)?.use { input ->
                    java.io.InputStreamReader(input, Charsets.UTF_8).use { reader ->
                        val output = StringBuilder()
                        val buffer = CharArray(4096)
                        while (true) {
                            val remainingWithSentinel = MAX_PROFILE_IMPORT_CHARS + 1 - output.length
                            if (remainingWithSentinel <= 0) break
                            val count = reader.read(buffer, 0, minOf(buffer.size, remainingWithSentinel))
                            if (count == -1) break
                            output.append(buffer, 0, count)
                        }
                        require(output.length <= MAX_PROFILE_IMPORT_CHARS) { "Profile file is too large" }
                        output.toString()
                    }
                } ?: throw IllegalStateException("Unable to read selected file")
                val imported = FreeFireSettingsProfileCodec.import(json, java.util.UUID.randomUUID().toString())
                    .copy(captureSource = SettingsCaptureSource.IMPORTED, capturedAtUtcMs = System.currentTimeMillis())
                FreeFireSettingsProfileStore(evidenceDatabase).save(imported)
                Toast.makeText(this, "Profile imported as a new local profile", Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                AlertDialog.Builder(this).setTitle("Import failed")
                    .setMessage(error.message ?: "The selected profile could not be imported.")
                    .setPositiveButton("OK", null).show()
            }
            return
        }
        if (requestCode == REQUEST_EXPORT_PROFILE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val profile = pendingProfileExport ?: return
            try {
                contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(FreeFireSettingsProfileCodec.export(profile))
                } ?: throw IllegalStateException("Unable to open selected file")
                Toast.makeText(this, "Settings profile exported", Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                Toast.makeText(this, "Profile export failed", Toast.LENGTH_LONG).show()
            } finally { pendingProfileExport = null }
            return
        }
        if (requestCode == REQUEST_SCREEN_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                startScreenEvidenceService(resultCode, data)
            } else {
                screenCaptureStatus.text = "Screen capture was not approved. No screen content was recorded."
            }
            return
        }
        if (requestCode == REQUEST_EXPORT_SESSION_BUNDLE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val sessionId = pendingBundleExportId ?: return
            try { writeSessionBundle(sessionId, uri); Toast.makeText(this, "Session bundle exported", Toast.LENGTH_LONG).show() }
            catch (error: Exception) { Toast.makeText(this, "Bundle export failed: " + error.javaClass.simpleName, Toast.LENGTH_LONG).show() }
            finally { pendingBundleExportId = null }
            return
        }
        if ((requestCode == REQUEST_EXPORT_JSON || requestCode == REQUEST_EXPORT_SESSION_JSON) && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val output = contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Unable to open selected destination")
                val sessionId = if (requestCode == REQUEST_EXPORT_SESSION_JSON) pendingSessionExportId else null
                val json = if (sessionId == null) evidenceDatabase.exportJson() else evidenceDatabase.exportSessionJson(sessionId)
                output.bufferedWriter().use { it.write(json) }
                pendingSessionExportId = null
                Toast.makeText(this, "Evidence JSON exported", Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                Toast.makeText(this, "Export failed", Toast.LENGTH_LONG).show()
            }
        }
    }


    private fun showSettingsProfileList() {
        val store = FreeFireSettingsProfileStore(evidenceDatabase)
        val profiles = store.all()
        if (profiles.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Settings profiles")
                .setMessage("No profiles saved yet. Create one and enter values from your own in-game settings screen.")
                .setPositiveButton("OK", null).show()
            return
        }
        val labels = profiles.map { profile ->
            "${profile.edition.name.replace('_', ' ')} • ${profile.deviceManufacturer} ${profile.deviceModel} • ${profile.settings.size} settings"
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Saved settings profiles")
            .setItems(labels) { _, index -> showSettingsProfileActions(profiles[index]) }
            .setNegativeButton("Close", null).show()
    }

    private fun showSettingsProfileActions(profile: FreeFireSettingsProfile) {
        val details = buildString {
            appendLine("Game: ${profile.edition.name.replace('_', ' ')}")
            appendLine("Game version: ${profile.gameVersion ?: "Not supplied"}")
            appendLine("Device: ${profile.deviceManufacturer} ${profile.deviceModel}")
            appendLine("Android API: ${profile.androidApiLevel}")
            appendLine("Capture source: ${profile.captureSource}")
            appendLine()
            profile.settings.forEach { appendLine("${it.key}: ${it.value} (range ${it.minimum}–${it.maximum})") }
            profile.notes?.takeIf { it.isNotBlank() }?.let { appendLine("\\nNotes: $it") }
        }
        AlertDialog.Builder(this).setTitle("Settings profile")
            .setMessage(details)
            .setItems(arrayOf("Edit profile", "View revision history", "Link to a session", "Export profile JSON", "Delete profile")) { _, choice ->
                when (choice) {
                    0 -> showSettingsProfileEditor(profile)
                    1 -> showSettingsProfileHistory(profile)
                    2 -> linkSettingsProfileToSession(profile)
                    3 -> exportSettingsProfile(profile)
                    4 -> AlertDialog.Builder(this).setTitle("Delete profile?")
                        .setMessage("This removes the profile, its revision history and session links from local app storage.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete") { _, _ ->
                            FreeFireSettingsProfileStore(evidenceDatabase).delete(profile.profileId)
                            Toast.makeText(this, "Profile deleted", Toast.LENGTH_SHORT).show()
                        }.show()
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun chooseProfilesForComparison() {
        val profiles = FreeFireSettingsProfileStore(evidenceDatabase).all()
        if (profiles.size < 2) {
            AlertDialog.Builder(this).setTitle("Compare profiles")
                .setMessage("Save at least two settings profiles to compare them.")
                .setPositiveButton("OK", null).show()
            return
        }
        val labels = profiles.map { "${it.edition.name.replace('_', ' ')} • ${it.deviceModel} • ${it.profileId.take(8)}" }.toTypedArray()
        var firstIndex = -1
        AlertDialog.Builder(this).setTitle("Choose first profile")
            .setItems(labels) { _, index ->
                firstIndex = index
                AlertDialog.Builder(this).setTitle("Choose second profile")
                    .setItems(labels.filterIndexed { i, _ -> i != firstIndex }.toTypedArray()) { _, secondChoice ->
                        val secondIndex = if (secondChoice >= firstIndex) secondChoice + 1 else secondChoice
                        showProfileComparison(profiles[firstIndex], profiles[secondIndex])
                    }.setNegativeButton("Cancel", null).show()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showProfileComparison(first: FreeFireSettingsProfile, second: FreeFireSettingsProfile) {
        val result = FreeFireSettingsProfileComparator.compare(first, second)
        val body = buildString {
            appendLine("FIRST: ${first.deviceManufacturer} ${first.deviceModel} • ${first.edition}")
            appendLine("SECOND: ${second.deviceManufacturer} ${second.deviceModel} • ${second.edition}")
            if (!result.compatibleContext) {
                appendLine("\\nContext differs:")
                result.contextNotes.forEach { appendLine("• $it") }
                appendLine("Values are shown as entered; they are not normalized across devices or game editions.")
            }
            appendLine("\\nSETTING COMPARISON")
            result.differences.forEach { row ->
                appendLine("${row.key}: ${row.firstValue?.toString() ?: "—"} → ${row.secondValue?.toString() ?: "—"} [${row.status}]")
                if (row.firstRange != null || row.secondRange != null) {
                    appendLine("  Range: ${row.firstRange ?: "—"} → ${row.secondRange ?: "—"}")
                }
            }
            appendLine("\\nThis is a descriptive comparison, not an aim or headshot prediction.")
        }
        AlertDialog.Builder(this).setTitle("Settings profile comparison")
            .setMessage(body).setPositiveButton("Close", null).show()
    }

    private fun exportSettingsProfile(profile: FreeFireSettingsProfile) {
        pendingProfileExport = profile
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "freefire-profile-${profile.profileId.take(8)}.json")
        }
        startActivityForResult(intent, REQUEST_EXPORT_PROFILE)
    }

    private fun openSettingsProfileImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, REQUEST_IMPORT_PROFILE)
    }

    private fun showSettingsProfileHistory(profile: FreeFireSettingsProfile) {
        val snapshots = FreeFireSettingsProfileStore(evidenceDatabase).history(profile.profileId)
        if (snapshots.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Profile history")
                .setMessage("No saved revisions are available.")
                .setPositiveButton("OK", null).show()
            return
        }
        val labels = snapshots.mapIndexed { index, json ->
            val item = org.json.JSONObject(json)
            val count = item.optJSONArray("settings")?.length() ?: 0
            "Revision ${snapshots.size - index} • $count settings • ${item.optString("game_version", "version unknown")}"
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Profile revision history")
            .setItems(labels) { _, index ->
                val item = org.json.JSONObject(snapshots[index])
                val settings = item.optJSONArray("settings")
                val body = buildString {
                    appendLine("Saved revision: ${labels[index]}")
                    appendLine("Edition: ${item.optString("edition")}")
                    appendLine("Device: ${item.optString("device_manufacturer")} ${item.optString("device_model")}")
                    if (settings != null) for (i in 0 until settings.length()) {
                        val setting = settings.getJSONObject(i)
                        appendLine("${setting.optString("key")}: ${setting.optInt("value")} (${setting.optInt("minimum")}–${setting.optInt("maximum")})")
                    }
                }
                AlertDialog.Builder(this).setTitle("Revision details").setMessage(body)
                    .setPositiveButton("Close", null).show()
            }.setNegativeButton("Close", null).show()
    }

    private fun linkSettingsProfileToSession(profile: FreeFireSettingsProfile) {
        val sessions = evidenceDatabase.sessions()
        if (sessions.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Link to session")
                .setMessage("No saved diagnostic sessions are available yet.")
                .setPositiveButton("OK", null).show()
            return
        }
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val labels = sessions.map { "${formatter.format(Date(it.startedAtUtcMs))} • ${it.state} • ${it.sessionId.take(8)}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose a session")
            .setItems(labels) { _, index ->
                try {
                    FreeFireSettingsProfileStore(evidenceDatabase).linkToSession(profile.profileId, sessions[index].sessionId)
                    Toast.makeText(this, "Profile linked to session", Toast.LENGTH_SHORT).show()
                } catch (error: Exception) {
                    Toast.makeText(this, error.message ?: "Unable to link profile", Toast.LENGTH_LONG).show()
                }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showSettingsProfileEditor(existing: FreeFireSettingsProfile? = null) {
        val device = collectDeviceProfile()
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 8)
        }
        fun field(hint: String, value: String = "", multiline: Boolean = false): android.widget.EditText {
            val input = android.widget.EditText(this).apply {
                this.hint = hint
                setText(value)
                textSize = 15f
                if (multiline) {
                    minLines = 3
                    maxLines = 6
                    gravity = android.view.Gravity.TOP
                }
            }
            form.addView(input, matchWrap().apply { topMargin = 4; bottomMargin = 4 })
            return input
        }
        fun label(text: String) {
            form.addView(TextView(this).apply {
                this.text = text
                textSize = 13f
                setTextColor(0xFF526176.toInt())
                setPadding(0, 10, 0, 2)
            }, matchWrap())
        }
        label("Game edition")
        val editionSpinner = android.widget.Spinner(this)
        val editionValues = listOf(FreeFireEdition.FREE_FIRE, FreeFireEdition.FREE_FIRE_MAX)
        editionSpinner.adapter = android.widget.ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Free Fire", "Free Fire MAX")
        )
        editionSpinner.setSelection(editionValues.indexOf(existing?.edition).takeIf { it >= 0 } ?: 0)
        form.addView(editionSpinner, matchWrap())
        val gameVersion = field("Game version (optional)", existing?.gameVersion.orEmpty())
        val manufacturer = field("Device manufacturer", existing?.deviceManufacturer ?: device.manufacturer)
        val model = field("Device model", existing?.deviceModel ?: device.model)
        val api = field("Android API level", (existing?.androidApiLevel ?: device.apiLevel).toString())
        val width = field("Display width in px (optional)", (existing?.displayWidthPx ?: device.displayWidthPx).toString())
        val height = field("Display height in px (optional)", (existing?.displayHeightPx ?: device.displayHeightPx).toString())
        val refresh = field("Current refresh rate in Hz (optional)", (existing?.refreshRateHz ?: device.refreshRateHz)?.toString().orEmpty())
        label("Settings rows: one per line, format key,value,minimum,maximum")
        val settingsText = existing?.settings?.joinToString("\n") {
            "${it.key},${it.value},${it.minimum},${it.maximum}"
        }.orEmpty()
        val settings = field("Example: General,90,0,200", settingsText, multiline = true)
        label("Capture source")
        val sourceSpinner = android.widget.Spinner(this)
        val sourceValues = listOf(SettingsCaptureSource.MANUAL_ENTRY, SettingsCaptureSource.USER_SCREENSHOT_REVIEW, SettingsCaptureSource.IMPORTED)
        sourceSpinner.adapter = android.widget.ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Manual entry", "Reviewed from my screenshot", "Imported")
        )
        sourceSpinner.setSelection(sourceValues.indexOf(existing?.captureSource).takeIf { it >= 0 } ?: 0)
        form.addView(sourceSpinner, matchWrap())
        val notes = field("Notes (optional)", existing?.notes.orEmpty(), multiline = true)
        val scroll = ScrollView(this).apply {
            addView(form)
            isFillViewport = true
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Create settings profile" else "Edit settings profile")
            .setView(scroll)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                try {
                    val parsedSettings = settings.text.toString().lineSequence()
                        .map { it.trim() }.filter { it.isNotEmpty() }.mapIndexed { index, line ->
                            val parts = line.split(',').map { it.trim() }
                            require(parts.size == 4) { "Line ${index + 1}: use key,value,minimum,maximum" }
                            NumericGameSetting(parts[0], parts[1].toInt(), parts[2].toInt(), parts[3].toInt())
                        }.toList()
                    fun optionalInt(value: String): Int? = value.trim().takeIf { it.isNotEmpty() }?.toInt()
                    val profile = FreeFireSettingsProfile(
                        profileId = existing?.profileId ?: java.util.UUID.randomUUID().toString(),
                        edition = editionValues[editionSpinner.selectedItemPosition],
                        gameVersion = gameVersion.text.toString().trim().takeIf { it.isNotEmpty() },
                        deviceManufacturer = manufacturer.text.toString().trim(),
                        deviceModel = model.text.toString().trim(),
                        androidApiLevel = api.text.toString().trim().toInt(),
                        displayWidthPx = optionalInt(width.text.toString()),
                        displayHeightPx = optionalInt(height.text.toString()),
                        refreshRateHz = refresh.text.toString().trim().takeIf { it.isNotEmpty() }?.toFloat(),
                        captureSource = sourceValues[sourceSpinner.selectedItemPosition],
                        capturedAtUtcMs = existing?.capturedAtUtcMs ?: System.currentTimeMillis(),
                        settings = parsedSettings,
                        notes = notes.text.toString().trim().takeIf { it.isNotEmpty() }
                    )
                    val issues = FreeFireSettingsProfileValidator.validate(profile)
                    if (issues.isNotEmpty()) {
                        throw IllegalArgumentException(issues.joinToString("\n") { it.message })
                    }
                    FreeFireSettingsProfileStore(evidenceDatabase).save(profile)
                    Toast.makeText(this, if (existing == null) "Profile saved locally" else "Profile updated", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                } catch (error: Exception) {
                    AlertDialog.Builder(this).setTitle("Check profile details")
                        .setMessage(error.message ?: "Some values are invalid.")
                        .setPositiveButton("OK", null).show()
                }
            }
        }
        dialog.show()
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        letterSpacing = 0.08f
        setTextColor(0xFF526176.toInt())
    }

    private fun infoCard(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        setTextColor(0xFF202B3C.toInt())
        setPadding(16, 16, 16, 16)
        setBackgroundColor(0xFFFFFFFF.toInt())
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    companion object {
        private const val REQUEST_SCREEN_CAPTURE = 4101
        private const val REQUEST_EXPORT_JSON = 4102
        private const val REQUEST_EXPORT_SESSION_JSON = 4103
        private const val REQUEST_EXPORT_SESSION_BUNDLE = 4104
        private const val REQUEST_IMPORT_PROFILE = 4105
        private const val REQUEST_EXPORT_PROFILE = 4106
        private const val MAX_PROFILE_IMPORT_CHARS = 262144
        private const val MAX_SCREENSHOT_IMPORT_BYTES = 20L * 1024L * 1024L
    }

    private fun String?.orUnknown(): String =
        this?.takeIf { it.isNotBlank() } ?: "Unknown"
}
