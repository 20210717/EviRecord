package com.yg.quickrec

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.media.MediaCodecList
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Range
import android.util.Size
import android.view.Surface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class QuickRecService : Service() {

    companion object {
        const val ACTION_START = "com.yg.quickrec.action.START"
        const val ACTION_STOP = "com.yg.quickrec.action.STOP"
        private const val CHANNEL_ID = "quickrec_recording"
        private const val NOTIF_ID = 1001
        private const val SEGMENT_MAX_BYTES = 4L * 1024 * 1024 * 1024
        private const val SEGMENT_MAX_MS = 60 * 60 * 1000
        private const val MIN_FREE_BYTES = 200L * 1024 * 1024
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var cameraManager: CameraManager? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var recorder: MediaRecorder? = null
    private var recorderSurface: Surface? = null
    private var dummyReader: ImageReader? = null
    private var dummySurface: Surface? = null
    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var tickerJob: Job? = null
    private var storageJob: Job? = null

    private var outputDir: File? = null
    private var baseName: String = ""
    private var segmentIndex: Int = 1
    private var currentFile: File? = null
    private var nextFile: File? = null
    @Volatile private var active = false
    private var actualFps: Int = 30
    private var aeRange: Range<Int> = Range(30, 30)
    private var useHevc: Boolean = false
    private var cfg: RecorderConfig? = null
    private var orientationHint: Int = 90

    private fun loc(): Context = LocaleHelper.wrap(this)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val c = SettingsStore(this).recorderConfig()
                cfg = c
                startForegroundCompat(c.recordAudio)
                startRecording(c)
            }
            ACTION_STOP -> stopRecording(loc().getString(R.string.msg_stopped))
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(withMic: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL_ID, loc().getString(R.string.channel_name), NotificationManager.IMPORTANCE_MIN).apply {
            description = loc().getString(R.string.channel_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(ch)
        val notif: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_record)
            .setContentTitle(loc().getString(R.string.app_name))
            .setContentText(loc().getString(R.string.notif_text))
            .setOngoing(true)
            .build()
        val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or (if (withMic) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, notif, type) else startForeground(NOTIF_ID, notif)
    }

    private fun startRecording(c: RecorderConfig) {
        if (active) return
        active = true
        RecorderState.status.value = RecStatus.STARTING
        RecorderState.message.value = null
        RecorderState.elapsedSeconds.value = 0
        RecorderState.currentFile.value = null
        RecorderState.segmentFallback.value = false
        try {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "QuickRec:recording").apply { acquire(6 * 60 * 60 * 1000L) }
            handlerThread = HandlerThread("QuickRecCamera").also { it.start() }
            handler = Handler(handlerThread!!.looper)
            cameraManager = getSystemService(CameraManager::class.java)
            val id = findBackCameraId() ?: throw IllegalStateException(loc().getString(R.string.msg_no_back_camera))
            val chars = cameraManager!!.getCameraCharacteristics(id)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: throw IllegalStateException(loc().getString(R.string.msg_camera_config_unavailable))
            val sizes = map.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
            var size = Size(c.width, c.height)
            if (sizes.none { it.width == size.width && it.height == size.height }) {
                size = sizes.filter { it.width <= c.width && it.height <= c.height }.maxByOrNull { it.width.toLong() * it.height }
                    ?: sizes.maxByOrNull { it.width.toLong() * it.height }
                    ?: throw IllegalStateException(loc().getString(R.string.msg_no_output_size))
                RecorderState.log(loc().getString(R.string.msg_res_fallback, c.width, c.height, size.width, size.height))
            }
            val ranges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.toList().orEmpty()
            val minDur = map.getOutputMinFrameDuration(MediaRecorder::class.java, size)
            val maxFps = if (minDur > 0) (1_000_000_000L / minDur).toInt() else 30
            actualFps = if (c.fps <= maxFps && ranges.any { it.upper >= c.fps }) c.fps else 30
            if (c.fps > actualFps) RecorderState.log(loc().getString(R.string.msg_fps_fallback, c.fps, actualFps))
            aeRange = ranges.filter { it.lower <= actualFps && it.upper >= actualFps }.minByOrNull { it.upper - it.lower } ?: Range(actualFps, actualFps)
            useHevc = c.hevc && hasHevcEncoder()
            if (c.hevc && !useHevc) RecorderState.log(loc().getString(R.string.msg_hevc_fallback))
            orientationHint = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            val dir = File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "QuickRec").apply { mkdirs() }
            outputDir = dir
            baseName = "QR_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            segmentIndex = 1
            currentFile = File(dir, segmentName(1))
            nextFile = if (c.segment) File(dir, segmentName(2)) else null
            val mr: MediaRecorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else {
                @Suppress("DEPRECATION")
                val legacy = MediaRecorder()
                legacy
            }
            if (c.recordAudio) mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setOutputFile(currentFile!!.absolutePath)
            mr.setVideoEncoder(if (useHevc) MediaRecorder.VideoEncoder.HEVC else MediaRecorder.VideoEncoder.H264)
            mr.setVideoSize(size.width, size.height)
            mr.setVideoFrameRate(actualFps)
            mr.setVideoEncodingBitRate(c.bitrateMbps * 1_000_000)
            mr.setOrientationHint(orientationHint)
            if (c.recordAudio) {
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mr.setAudioEncodingBitRate(128_000)
                mr.setAudioSamplingRate(48_000)
                mr.setAudioChannels(1)
            }
            if (c.segment) {
                try {
                    mr.setNextOutputFile(nextFile!!)
                    mr.setMaxFileSize(SEGMENT_MAX_BYTES)
                    mr.setMaxDuration(SEGMENT_MAX_MS)
                } catch (e: Exception) {
                    try { nextFile?.delete() } catch (_: Exception) {}
                    nextFile = null
                    RecorderState.segmentFallback.value = true
                    RecorderState.log(loc().getString(R.string.msg_segment_fallback))
                }
            }
            mr.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_NEXT_OUTPUT_FILE_STARTED) onSegmentSwitched()
            }
            mr.prepare()
            recorder = mr
            recorderSurface = mr.surface
            cameraManager!!.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    createSession(camera, false)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    fail(loc().getString(R.string.msg_camera_disconnected))
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    fail(loc().getString(R.string.msg_camera_error, error))
                }
            }, handler)
        } catch (e: Exception) {
            fail(loc().getString(R.string.msg_start_failed, e.message ?: e.javaClass.simpleName))
        }
    }

    private fun findBackCameraId(): String? {
        val mgr = cameraManager ?: return null
        return try {
            mgr.cameraIdList.firstOrNull { id ->
                mgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun hasHevcEncoder(): Boolean {
        return try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun segmentName(index: Int): String = if (index <= 1) "$baseName.mp4" else String.format(Locale.US, "%s_%02d.mp4", baseName, index)

    private fun onSegmentSwitched() {
        val dir = outputDir ?: return
        val switched = nextFile ?: return
        currentFile = switched
        RecorderState.currentFile.value = switched.absolutePath
        RecorderState.log(loc().getString(R.string.log_segment_switched, switched.name))
        segmentIndex += 1
        if (cfg?.segment == true) {
            val nf = File(dir, segmentName(segmentIndex + 1))
            nextFile = nf
            try {
                recorder?.setNextOutputFile(nf)
            } catch (e: Exception) {
                RecorderState.log(loc().getString(R.string.msg_segment_failed, e.message ?: ""))
            }
        }
    }

    private fun createSession(camera: CameraDevice, withDummy: Boolean) {
        val rs = recorderSurface ?: return
        val surfaces = ArrayList<Surface>()
        surfaces.add(rs)
        if (withDummy) {
            try {
                val reader = ImageReader.newInstance(640, 480, ImageFormat.YUV_420_888, 2)
                dummyReader = reader
                dummySurface = reader.surface
                surfaces.add(reader.surface)
            } catch (_: Exception) {
            }
        }
        try {
            camera.createCaptureSession(surfaces, object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (!active) {
                        session.close()
                        return
                    }
                    captureSession = session
                    try {
                        recorder?.start()
                        val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD)
                        req.addTarget(rs)
                        if (withDummy) dummySurface?.let { req.addTarget(it) }
                        req.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                        req.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, aeRange)
                        session.setRepeatingRequest(req.build(), null, handler)
                        RecorderState.status.value = RecStatus.RECORDING
                        RecorderState.log(loc().getString(R.string.log_started))
                        RecorderState.currentFile.value = currentFile?.absolutePath
                        vibrate()
                        startTicker()
                        startStorageWatch()
                    } catch (e: Exception) {
                        fail(loc().getString(R.string.msg_record_start_failed, e.message ?: ""))
                    }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    if (!withDummy) createSession(camera, true) else fail(loc().getString(R.string.msg_session_failed))
                }
            }, handler)
        } catch (e: Exception) {
            fail(loc().getString(R.string.msg_session_create_failed, e.message ?: ""))
        }
    }

    private fun startTicker() {
        RecorderState.elapsedSeconds.value = 0
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000)
                RecorderState.elapsedSeconds.value = RecorderState.elapsedSeconds.value + 1
            }
        }
    }

    private fun startStorageWatch() {
        storageJob?.cancel()
        storageJob = scope.launch {
            while (isActive) {
                delay(2000)
                val dir = outputDir ?: continue
                val free = dir.usableSpace
                if (free in 1L until MIN_FREE_BYTES) {
                    stopRecording(loc().getString(R.string.msg_storage_low))
                    break
                }
            }
        }
    }

    @Synchronized
    private fun stopRecording(reason: String?) {
        val wasActive = active
        active = false
        tickerJob?.cancel()
        storageJob?.cancel()
        val st = RecorderState.status.value
        if (wasActive || st == RecStatus.RECORDING || st == RecStatus.STARTING) {
            RecorderState.status.value = RecStatus.STOPPING
            try {
                captureSession?.stopRepeating()
            } catch (_: Exception) {
            }
            try {
                recorder?.stop()
            } catch (e: Exception) {
                try {
                    currentFile?.delete()
                } catch (_: Exception) {
                }
            }
            try {
                outputDir?.listFiles { f -> f.length() == 0L && f.name.startsWith(baseName) }?.forEach { it.delete() }
            } catch (_: Exception) {
            }
            cleanup()
            vibrate()
        } else {
            cleanup()
        }
        SilenceHelper.restore(this)
        if (reason != null) RecorderState.log(reason)
        RecorderState.status.value = RecStatus.IDLE
        RecorderState.currentFile.value = null
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    private fun fail(msg: String) {
        if (!active && RecorderState.status.value != RecStatus.STARTING) return
        active = false
        tickerJob?.cancel()
        storageJob?.cancel()
        cleanup()
        vibrate()
        SilenceHelper.restore(this)
        RecorderState.status.value = RecStatus.ERROR
        RecorderState.log(msg)
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    private fun cleanup() {
        try {
            recorder?.reset()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        try {
            recorderSurface?.release()
        } catch (_: Exception) {
        }
        recorderSurface = null
        try {
            captureSession?.close()
        } catch (_: Exception) {
        }
        captureSession = null
        try {
            cameraDevice?.close()
        } catch (_: Exception) {
        }
        cameraDevice = null
        try {
            dummyReader?.close()
        } catch (_: Exception) {
        }
        dummyReader = null
        try {
            dummySurface?.release()
        } catch (_: Exception) {
        }
        dummySurface = null
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
        try {
            handlerThread?.quitSafely()
        } catch (_: Exception) {
        }
        handlerThread = null
        handler = null
        cameraManager = null
    }

    private fun vibrate() {
        if (!SettingsStore(this).snapshot().vibration) return
        try {
            val vib: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Vibrator::class.java)
                v
            }
            vib.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        active = false
        tickerJob?.cancel()
        storageJob?.cancel()
        cleanup()
        SilenceHelper.restore(this)
        scope.cancel()
        super.onDestroy()
    }
}
