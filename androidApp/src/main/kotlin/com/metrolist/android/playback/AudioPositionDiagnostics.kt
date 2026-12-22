package com.metrolist.android.playback

import android.annotation.SuppressLint
import android.media.AudioRouting
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioTrackAudioOutput
import androidx.media3.exoplayer.audio.ForwardingAudioOutput
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal class AudioPositionDiagnostics {
    @Volatile private var activeOutput: ActiveOutput? = null

    @Volatile var lastOutputOffloaded: Boolean = false
        private set

    private class ActiveOutput(
        val track: AudioTrack,
        val handler: Handler,
    ) {
        @Volatile var details: Map<String, String> = emptyMap()

        @Volatile var sampleRequested = true
        val headPending = AtomicBoolean()
        val head = AtomicReference<PlaybackHeadSample?>()
    }

    val details: Map<String, String>
        get() {
            val current = activeOutput ?: return emptyMap()
            current.sampleRequested = true
            return current.details
        }

    fun pollPlaybackHead(): PlaybackHeadSample? {
        val current = activeOutput ?: return null
        if (current.handler.looper === Looper.getMainLooper()) return null
        val head = current.head.getAndSet(null)
        if (current.headPending.compareAndSet(false, true)) {
            current.handler.post {
                if (activeOutput === current) {
                    try {
                        val frames = Integer.toUnsignedLong(current.track.playbackHeadPosition)
                        current.head.set(PlaybackHeadSample(frames, SystemClock.elapsedRealtime()))
                    } catch (_: RuntimeException) {
                    } finally {
                        current.headPending.set(false)
                    }
                }
            }
        }
        return head
    }

    private val latencyMethod by lazy {
        @SuppressLint("PrivateApi")
        runCatching { AudioTrack::class.java.getMethod("getLatency") }.getOrNull()
    }

    fun wrap(
        provider: AudioOutputProvider,
        onOutputEvent: ((String, Map<String, String>) -> Unit)? = null,
        onOutputSignal: (AudioOutputSignal) -> Unit = {},
    ): AudioOutputProvider =
        object : ForwardingAudioOutputProvider(provider) {
            override fun getAudioOutput(config: AudioOutputProvider.OutputConfig): AudioOutput {
                lastOutputOffloaded = config.isOffload
                val platformOutput = super.getAudioOutput(config)
                val track = (platformOutput as? AudioTrackAudioOutput)?.audioTrack ?: return platformOutput
                val diagnosticOutput =
                    onOutputEvent?.let { DiagnosticAudioOutput(platformOutput, config, it, onOutputSignal = onOutputSignal) }
                        ?: platformOutput
                val timestampOutput =
                    if (Util.isEncodingLinearPcm(config.encoding) && !config.isOffload && !config.isTunneling) {
                        TimestampAudioOutput(
                            diagnosticOutput,
                            Util.getPcmFrameSize(config.encoding, track.channelCount),
                            track::getTimestamp,
                        )
                    } else {
                        null
                    }
                val output = timestampOutput ?: diagnosticOutput
                val active = ActiveOutput(track, Handler(Util.getCurrentOrMainLooper()))
                activeOutput = active
                return object : ForwardingAudioOutput(output) {
                    @Volatile private var released = false
                    private val routingListener =
                        AudioRouting.OnRoutingChangedListener {
                            if (!released) {
                                timestampOutput?.onRoutingChanged()
                                if (Looper.myLooper() === Looper.getMainLooper()) return@OnRoutingChangedListener
                                try {
                                    onOutputSignal(track.routedDevice.outputSignal())
                                } catch (_: RuntimeException) {
                                }
                            }
                        }

                    init {
                        track.addOnRoutingChangedListener(routingListener, active.handler)
                    }

                    override fun getPositionUs(): Long {
                        val positionUs = super.getPositionUs()
                        if (active.sampleRequested) {
                            active.sampleRequested = false
                            active.details =
                                try {
                                    snapshot(
                                        track = track,
                                        config = config,
                                        timestamp = timestampOutput?.lastTimestamp,
                                        positionUs = positionUs,
                                        nowNs = System.nanoTime(),
                                        outputSpeed = output.playbackParameters.speed,
                                    )
                                } catch (error: RuntimeException) {
                                    mapOf("audioPositionDiagnosticError" to error.javaClass.simpleName)
                                }
                        }
                        return positionUs
                    }

                    override fun flush() {
                        super.flush()
                        active.details = emptyMap()
                        active.sampleRequested = true
                        active.head.set(null)
                    }

                    override fun release() {
                        released = true
                        track.removeOnRoutingChangedListener(routingListener)
                        if (activeOutput === active) activeOutput = null
                        super.release()
                    }
                }
            }
        }

    private fun snapshot(
        track: AudioTrack,
        config: AudioOutputProvider.OutputConfig,
        timestamp: AudioTimestamp?,
        positionUs: Long,
        nowNs: Long,
        outputSpeed: Float,
    ): Map<String, String> {
        val route = track.routedDevice
        val latencyMs = runCatching { latencyMethod?.invoke(track) as? Int }.getOrNull()
        val pcm = Util.isEncodingLinearPcm(config.encoding)
        val bufferDurationUs =
            if (pcm) {
                val frameSize = Util.getPcmFrameSize(config.encoding, track.channelCount)
                config.bufferSize.toLong() / frameSize * C.MICROS_PER_SECOND / config.sampleRate
            } else {
                null
            }
        return buildMap {
            put("audioPositionSampleNs", nowNs.toString())
            put("audioOutputPositionUs", positionUs.toString())
            put("audioOutputSpeed", outputSpeed.toString())
            put("audioPlaybackHeadFrames", Integer.toUnsignedLong(track.playbackHeadPosition).toString())
            put("audioSampleRate", config.sampleRate.toString())
            put("audioRouteType", route?.type.toString())
            put("audioRouteId", route?.id.toString())
            put("audioOutputOffload", config.isOffload.toString())
            put("audioBufferDurationUs", bufferDurationUs.toString())
            put("audioTrackLatencyMs", latencyMs.toString())
            put("audioPcmFallbackLatencyUs", pcmFallbackLatencyUs(latencyMs, bufferDurationUs).toString())
            put("audioTimestampAvailable", (timestamp != null).toString())
            if (timestamp != null) {
                val timestampPositionUs =
                    timestamp.framePosition * C.MICROS_PER_SECOND / config.sampleRate +
                        ((nowNs - timestamp.nanoTime) / 1_000L * outputSpeed).toLong()
                put("audioTimestampFrames", timestamp.framePosition.toString())
                put("audioTimestampNs", timestamp.nanoTime.toString())
                put("audioTimestampAgeUs", ((nowNs - timestamp.nanoTime) / 1_000L).toString())
                put("audioTimestampPositionUs", timestampPositionUs.toString())
                put("audioOutputMinusTimestampUs", (positionUs - timestampPositionUs).toString())
            }
        }
    }
}

internal fun pcmFallbackLatencyUs(
    latencyMs: Int?,
    bufferDurationUs: Long?,
): Long? {
    if (latencyMs == null || bufferDurationUs == null) return null
    val latencyUs = (latencyMs * 1_000L - bufferDurationUs).coerceAtLeast(0L)
    return if (latencyUs > 10_000_000L) 0L else latencyUs
}
