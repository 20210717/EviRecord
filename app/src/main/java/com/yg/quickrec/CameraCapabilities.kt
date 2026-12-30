package com.yg.quickrec

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaCodecList
import android.media.MediaRecorder
import android.util.Size

data class EncoderInfo(val mime: String, val minBitrate: Int, val maxBitrate: Int)

data class CameraCaps(
    val sizes: List<Size>,
    val fpsBySize: Map<String, Int>,
    val h264: EncoderInfo?,
    val hevc: EncoderInfo?,
    val aeMax: Int
) {
    fun key(s: Size): String = "${s.width}x${s.height}"
    fun maxFps(s: Size): Int = fpsBySize[key(s)] ?: 30
    fun hasSize(w: Int, h: Int): Boolean = sizes.any { it.width == w && it.height == h }
    fun encoder(useHevc: Boolean): EncoderInfo? = if (useHevc) (hevc ?: h264) else h264
    fun bitrateRangeMbps(useHevc: Boolean): IntRange {
        val e = encoder(useHevc) ?: return 1..20
        val lo = (e.minBitrate / 1_000_000.0).coerceAtLeast(1.0).toInt()
        val hi = (e.maxBitrate / 1_000_000.0).coerceAtMost(60.0).toInt().coerceAtLeast(lo + 1)
        return lo..hi
    }
}

object CameraCapabilities {
    fun load(ctx: Context): CameraCaps? {
        return try {
            val mgr = ctx.getSystemService(CameraManager::class.java) ?: return null
            var backId: String? = null
            for (id in mgr.cameraIdList) {
                val c = mgr.getCameraCharacteristics(id)
                if (c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK) {
                    backId = id
                    break
                }
            }
            val id = backId ?: mgr.cameraIdList.firstOrNull() ?: return null
            val chars = mgr.getCameraCharacteristics(id)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return null
            val sizes = map.getOutputSizes(MediaRecorder::class.java)
                ?.filter { it.width >= 640 && it.height >= 480 && it.width <= 4096 && it.height <= 2160 }
                ?.distinctBy { it.width to it.height }
                ?.sortedByDescending { it.width.toLong() * it.height }
                ?: emptyList()
            val ranges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.toList().orEmpty()
            val aeMax = ranges.maxOfOrNull { it.upper } ?: 30
            val fpsMap = sizes.associate { s ->
                val minDur = map.getOutputMinFrameDuration(MediaRecorder::class.java, s)
                val cap = if (minDur > 0) (1_000_000_000L / minDur).toInt() else 30
                val f = minOf(cap, aeMax).coerceAtLeast(15)
                "${s.width}x${s.height}" to f
            }
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            fun info(mime: String): EncoderInfo? {
                return try {
                    val ci = list.codecInfos.firstOrNull { it.isEncoder && it.supportedTypes.any { t -> t.equals(mime, true) } } ?: return null
                    val vc = ci.getCapabilitiesForType(mime).videoCapabilities ?: return null
                    val r = vc.bitrateRange
                    EncoderInfo(mime, r.lower, r.upper)
                } catch (_: Exception) {
                    null
                }
            }
            CameraCaps(sizes, fpsMap, info("video/avc"), info("video/hevc"), aeMax)
        } catch (_: Exception) {
            null
        }
    }
}
