package com.bd4search.ffliveevidencemonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID

/**
 * User-consented, local-only screen evidence sampler.
 * A fresh consent result is required for every service start.
 */
class ScreenEvidenceService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var worker: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var sessionId: String? = null
    private var savedFrames = 0
    private var savedBytes = 0L
    private var nextSampleAtMs = 0L
    private var stopping = false
    private var runtimePlan: AdaptiveRuntimePlan? = null
    private var nextPlanRefreshAtMs = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        worker = HandlerThread("ScreenEvidenceSampler").also { it.start() }
        workerHandler = Handler(worker!!.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            return START_NOT_STICKY
        }
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val resultData = intent?.getParcelableExtraCompat(EXTRA_RESULT_DATA)
        if (projection != null) return START_NOT_STICKY
        // A stopped Service instance can receive a new start before Android finishes destroying it.
        // Reset the stop guard only when accepting a fresh, separately-consented projection token.
        stopping = false
        sessionId = intent?.getStringExtra(EXTRA_SESSION_ID)
        val validSessionId = try { sessionId?.let { UUID.fromString(it); true } ?: false } catch (_: IllegalArgumentException) { false }
        if (resultCode != android.app.Activity.RESULT_OK || resultData == null || !validSessionId) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            restoreStorageBudget()
            startForegroundCompat()
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            val mediaProjection = projection ?: throw IllegalStateException("Media projection unavailable")
            mediaProjection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopCapture()
                }
            }, Handler(mainLooper))
            startVirtualDisplay(mediaProjection)
        } catch (_: Exception) {
            stopCapture()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val stopIntent = Intent(this, ScreenEvidenceService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 702, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Screen evidence capture active")
            .setContentText("Capturing sampled frames locally. Tap Stop to end.")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_pause, "Stop", stopPending).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startVirtualDisplay(mediaProjection: MediaProjection) {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val initialPlan = readRuntimePlan()
        runtimePlan = initialPlan
        nextPlanRefreshAtMs = SystemClock.elapsedRealtime() + PLAN_REFRESH_INTERVAL_MS
        val sourceWidth = metrics.widthPixels.coerceAtLeast(1)
        val sourceHeight = metrics.heightPixels.coerceAtLeast(1)
        val maxDimension = initialPlan.maxFrameDimensionPx.coerceIn(320, MAX_DIMENSION)
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(sourceWidth, sourceHeight).toFloat())
        val width = (sourceWidth * scale).toInt().coerceAtLeast(1)
        val height = (sourceHeight * scale).toInt().coerceAtLeast(1)
        val density = metrics.densityDpi.coerceAtLeast(1)
        val initialCaptureDecision = CaptureSamplingPolicy.decide(initialPlan)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, initialCaptureDecision.readerCapacity)
        imageReader?.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            image.use {
                val now = SystemClock.elapsedRealtime()
                if (savedFrames >= MAX_FRAMES) return@use
                // Refresh resource signals at the sampler boundary. Severe thermal
                // pressure pauses frame persistence; the user can stop capture normally.
                if (now >= nextPlanRefreshAtMs) {
                    runtimePlan = readRuntimePlan()
                    nextPlanRefreshAtMs = now + PLAN_REFRESH_INTERVAL_MS
                }
                val currentPlan = runtimePlan ?: readRuntimePlan().also { runtimePlan = it }
                val captureDecision = CaptureSamplingPolicy.decide(currentPlan)
                if (!captureDecision.shouldPersistFrame || now < nextSampleAtMs) return@use
                nextSampleAtMs = now + captureDecision.minimumFrameIntervalMs
                saveSample(it)
            }
        }, workerHandler)
        virtualDisplay = mediaProjection.createVirtualDisplay(
            "FFLiveEvidenceMonitor",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            workerHandler
        )
    }

    private fun readRuntimePlan(): AdaptiveRuntimePlan = try {
        DevicePerformanceReader(applicationContext).captureAdaptiveRuntime().plan
    } catch (_: Exception) {
        // Fail closed to the smallest bounded capture profile if OS diagnostics fail.
        AdaptiveRuntimePlan(
            RuntimeTier.CONSERVATIVE, 480, 1_500L, 1, 1, false,
            "Resource diagnostics unavailable; using conservative capture limits.",
            allowCaptureSampling = true
        )
    }

    private fun saveSample(image: android.media.Image) {
        val plane = image.planes.firstOrNull() ?: return
        val buffer: ByteBuffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        try {
            buffer.rewind()
            padded.copyPixelsFromBuffer(buffer)
            val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
            try {
                val folder = File(filesDir, "screen_evidence/${sessionId}").apply { mkdirs() }
                val outputBitmap = cropped
                val file = File(folder, "frame_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")
                try {
                    val compressed = FileOutputStream(file).use { out ->
                        outputBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    }
                    if (!compressed) file.delete()
                } finally {
                    if (outputBitmap !== cropped) outputBitmap.recycle()
                }
                val fileSize = file.length()
                if (fileSize > 0L && savedBytes + fileSize <= MAX_TOTAL_BYTES &&
                    EvidenceFrameIntegrity.isInsidePrivateRoot(filesDir, file)
                ) {
                    try {
                        // Persist a content fingerprint beside the private relative path.
                        // This detects later file changes; it is not a claim of source authenticity.
                        val digest = EvidenceFrameIntegrity.sha256(file)
                        EvidenceDatabase(this).use { db ->
                            db.insert(EvidenceRecord(
                                evidenceId = UUID.randomUUID().toString(),
                                sessionId = sessionId ?: throw IllegalStateException("Missing session id"),
                                timestampUtcMs = System.currentTimeMillis(),
                                elapsedRealtimeMs = SystemClock.elapsedRealtime(),
                                source = EvidenceSource.APP_DIAGNOSTIC,
                                metric = "screen.sample.frame",
                                value = file.relativeTo(filesDir).path,
                                unit = "private_jpeg",
                                status = EvidenceStatus.OK,
                                method = "MediaProjection + ImageReader; JPEG; sha256=$digest; bytes=$fileSize; width=undefined; height=undefined"
                            ))
                        }
                        savedFrames++
                        savedBytes += fileSize
                    } catch (_: Exception) {
                        file.delete()
                    }
                } else {
                    file.delete()
                    if (fileSize > 0L && savedBytes + fileSize > MAX_TOTAL_BYTES) savedFrames = MAX_FRAMES
                }
            } finally {
                if (cropped !== padded) cropped.recycle()
            }
        } finally {
            padded.recycle()
        }
    }

    private fun restoreStorageBudget() {
        val id = sessionId ?: return
        val folder = File(filesDir, "screen_evidence/$id")
        val existing = folder.listFiles()?.filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }.orEmpty()
        savedFrames = existing.size
        savedBytes = existing.sumOf { it.length() }
        if (savedFrames >= MAX_FRAMES || savedBytes >= MAX_TOTAL_BYTES) savedFrames = MAX_FRAMES
    }

    private fun stopCapture() {
        if (stopping) return
        stopping = true
        val activeProjection = projection
        projection = null
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { imageReader?.setOnImageAvailableListener(null, null) } catch (_: Exception) {}
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        try { activeProjection?.stop() } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Screen evidence capture", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Visible status and stop control for user-started screen capture." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        try { virtualDisplay?.release() } catch (_: Exception) {}
        try { imageReader?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        worker?.quitSafely()
        worker = null
        workerHandler = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    private fun Intent.getParcelableExtraCompat(key: String): Intent? =
        if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(key, Intent::class.java)
        else getParcelableExtra(key) as? Intent

    companion object {
        const val ACTION_STOP = "com.bd4search.ffliveevidencemonitor.STOP_SCREEN_CAPTURE"
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_RESULT_DATA = "projection_result_data"
        const val EXTRA_SESSION_ID = "session_id"
        private const val CHANNEL_ID = "screen_evidence_capture"
        private const val NOTIFICATION_ID = 702
        private const val MAX_FRAMES = 120
        private const val PLAN_REFRESH_INTERVAL_MS = 5_000L
        private const val MAX_DIMENSION = 1280
        private const val MAX_TOTAL_BYTES = 32L * 1024L * 1024L
        private const val JPEG_QUALITY = 75
    }
}
