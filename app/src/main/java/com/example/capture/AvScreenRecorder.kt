package com.example.capture

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.core.content.ContextCompat
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hardware-accelerated H.264 + AAC screen recorder using Android 10+ AudioPlaybackCaptureConfiguration.
 * Captures internal game sound and WebView GeForce NOW / Xbox Cloud audio alongside the VirtualDisplay
 * video surface, with automatic graceful fallback to video-only if audio permission is denied or API < 29.
 */
class AvScreenRecorder(
    private val context: Context,
    private val mediaProjection: MediaProjection,
    private val outputFile: File,
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private val videoBitrate: Int,
    private val captureInternalAudio: Boolean = true,
    private val maxDurationMs: Long = 0L,
    private val onMaxDurationReached: (() -> Unit)? = null
) {
    companion object {
        private const val VIDEO_MIME = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val AUDIO_MIME = MediaFormat.MIMETYPE_AUDIO_AAC
        private const val AUDIO_SAMPLE_RATE = 44100
        private const val AUDIO_CHANNEL_COUNT = 2
        private const val AUDIO_BITRATE = 128_000
        private const val TIMEOUT_US = 10_000L
    }

    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var audioRecord: AudioRecord? = null
    private var muxer: MediaMuxer? = null

    var inputSurface: Surface? = null
        private set

    var hasAudioTrack: Boolean = false
        private set

    private val muxerLock = Any()
    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var muxerStarted = false
    private var wroteVideoFrame = false
    private var wroteAudioFrame = false

    private val isRunning = AtomicBoolean(false)
    private val maxDurationSignaled = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var videoDrainThread: Thread? = null
    private var audioCaptureThread: Thread? = null
    private var audioDrainThread: Thread? = null
    private var recordStartMs = 0L

    fun prepare(): Boolean {
        return try {
            // 1. Configure H.264 video encoder with Surface input
            val videoFormat = MediaFormat.createVideoFormat(VIDEO_MIME, width, height).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, videoBitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                setInteger(
                    MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER,
                    (1_000_000L / fps.coerceAtLeast(15)).toInt()
                )
            }
            val vCodec = MediaCodec.createEncoderByType(VIDEO_MIME)
            vCodec.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = vCodec.createInputSurface()
            videoEncoder = vCodec

            // 2. Configure Android 10+ Internal Audio Playback Capture (game + GeForce NOW / xCloud audio)
            hasAudioTrack = setupInternalAudioCapture()

            // 3. Prepare MP4 MediaMuxer
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            true
        } catch (_: Exception) {
            release()
            false
        }
    }

    private fun setupInternalAudioCapture(): Boolean {
        if (!captureInternalAudio) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return false

        return try {
            val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()

            val audioFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(AUDIO_SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                .build()

            val minBuf = AudioRecord.getMinBufferSize(
                AUDIO_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val record = AudioRecord.Builder()
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(minBuf * 2)
                .setAudioPlaybackCaptureConfig(playbackConfig)
                .build()

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { record.release() }
                return false
            }

            val aacFormat = MediaFormat.createAudioFormat(
                AUDIO_MIME,
                AUDIO_SAMPLE_RATE,
                AUDIO_CHANNEL_COUNT
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 2)
            }
            val aCodec = MediaCodec.createEncoderByType(AUDIO_MIME)
            aCodec.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)

            audioRecord = record
            audioEncoder = aCodec
            true
        } catch (_: Exception) {
            runCatching { audioRecord?.release() }
            runCatching { audioEncoder?.release() }
            audioRecord = null
            audioEncoder = null
            false
        }
    }

    fun start(): Boolean {
        val vCodec = videoEncoder ?: return false
        return try {
            isRunning.set(true)
            recordStartMs = System.currentTimeMillis()
            vCodec.start()

            if (hasAudioTrack) {
                val aCodec = audioEncoder
                val aRec = audioRecord
                if (aCodec != null && aRec != null) {
                    aCodec.start()
                    aRec.startRecording()
                    audioCaptureThread = Thread({ runAudioCaptureLoop(aRec, aCodec) }, "XenosAvAudioCap").apply {
                        priority = Thread.MAX_PRIORITY
                        start()
                    }
                    audioDrainThread = Thread({ runAudioDrainLoop(aCodec) }, "XenosAvAudioDrain").apply {
                        start()
                    }
                } else {
                    hasAudioTrack = false
                }
            }

            videoDrainThread = Thread({ runVideoDrainLoop(vCodec) }, "XenosAvVideoDrain").apply {
                start()
            }
            true
        } catch (_: Exception) {
            stopAndRelease()
            false
        }
    }

    private fun runVideoDrainLoop(codec: MediaCodec) {
        val bufferInfo = MediaCodec.BufferInfo()
        var firstPtsUs = -1L
        var lastPtsUs = -1L
        var eosSeen = false

        while (!eosSeen) {
            val outIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
            } catch (_: Exception) {
                break
            }

            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!isRunning.get()) {
                        // Allow brief drain after stop signal
                        if (System.currentTimeMillis() - recordStartMs > 200L && !muxerStarted) {
                            break
                        }
                    }
                    checkMaxDuration()
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        val m = muxer
                        if (m != null && videoTrackIndex < 0) {
                            videoTrackIndex = m.addTrack(codec.outputFormat)
                            tryStartMuxerLocked()
                        }
                    }
                }
                outIndex >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outIndex)
                    if (encodedData != null) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0) {
                            val rawPts = bufferInfo.presentationTimeUs.coerceAtLeast(0L)
                            if (firstPtsUs < 0L) firstPtsUs = rawPts
                            val normalizedPts = (rawPts - firstPtsUs).coerceAtLeast(lastPtsUs + 1L)
                            lastPtsUs = normalizedPts
                            bufferInfo.presentationTimeUs = normalizedPts

                            // Wait briefly if audio track is still negotiating its MediaFormat
                            waitForMuxerStartIfNeeded()
                            synchronized(muxerLock) {
                                val m = muxer
                                if (m != null && muxerStarted && videoTrackIndex >= 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    runCatching {
                                        m.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                        wroteVideoFrame = true
                                    }
                                }
                            }
                        }
                    }
                    runCatching { codec.releaseOutputBuffer(outIndex, false) }
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        eosSeen = true
                    }
                    checkMaxDuration()
                }
            }
        }
    }

    private fun runAudioCaptureLoop(record: AudioRecord, codec: MediaCodec) {
        val pcmChunk = ByteArray(4096)
        var totalSamplesEncoded = 0L

        while (isRunning.get()) {
            val bytesRead = try {
                record.read(pcmChunk, 0, pcmChunk.size)
            } catch (_: Exception) {
                break
            }
            if (bytesRead <= 0) continue

            val inIndex = try {
                codec.dequeueInputBuffer(TIMEOUT_US)
            } catch (_: Exception) {
                break
            }
            if (inIndex >= 0) {
                val inputBuf = codec.getInputBuffer(inIndex)
                if (inputBuf != null) {
                    inputBuf.clear()
                    val toCopy = minOf(bytesRead, inputBuf.remaining())
                    inputBuf.put(pcmChunk, 0, toCopy)
                    val ptsUs = (totalSamplesEncoded * 1_000_000L) / AUDIO_SAMPLE_RATE
                    val framesRead = toCopy / (AUDIO_CHANNEL_COUNT * 2) // 16-bit stereo = 4 bytes/frame
                    totalSamplesEncoded += framesRead
                    runCatching {
                        codec.queueInputBuffer(inIndex, 0, toCopy, ptsUs, 0)
                    }
                }
            }
        }

        // Send EOS to audio encoder so audio drain loop finishes cleanly
        runCatching {
            val inIndex = codec.dequeueInputBuffer(50_000L)
            if (inIndex >= 0) {
                val ptsUs = (totalSamplesEncoded * 1_000_000L) / AUDIO_SAMPLE_RATE
                codec.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
        }
    }

    private fun runAudioDrainLoop(codec: MediaCodec) {
        val bufferInfo = MediaCodec.BufferInfo()
        var lastAudioPtsUs = -1L
        var eosSeen = false

        while (!eosSeen) {
            val outIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
            } catch (_: Exception) {
                break
            }

            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!isRunning.get()) {
                        // Will exit once EOS arrives or timeout
                    }
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        val m = muxer
                        if (m != null && audioTrackIndex < 0) {
                            audioTrackIndex = m.addTrack(codec.outputFormat)
                            tryStartMuxerLocked()
                        }
                    }
                }
                outIndex >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outIndex)
                    if (encodedData != null) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0) {
                            val pts = bufferInfo.presentationTimeUs.coerceAtLeast(lastAudioPtsUs + 1L)
                            lastAudioPtsUs = pts
                            bufferInfo.presentationTimeUs = pts

                            synchronized(muxerLock) {
                                val m = muxer
                                if (m != null && muxerStarted && audioTrackIndex >= 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    runCatching {
                                        m.writeSampleData(audioTrackIndex, encodedData, bufferInfo)
                                        wroteAudioFrame = true
                                    }
                                }
                            }
                        }
                    }
                    runCatching { codec.releaseOutputBuffer(outIndex, false) }
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        eosSeen = true
                    }
                }
            }
        }
    }

    private fun tryStartMuxerLocked() {
        if (muxerStarted) return
        val m = muxer ?: return
        val ready = if (hasAudioTrack) {
            videoTrackIndex >= 0 && audioTrackIndex >= 0
        } else {
            videoTrackIndex >= 0
        }
        if (ready) {
            m.start()
            muxerStarted = true
            (muxerLock as Object).notifyAll()
        }
    }

    private fun waitForMuxerStartIfNeeded() {
        if (muxerStarted) return
        val deadline = System.currentTimeMillis() + 800L
        synchronized(muxerLock) {
            while (!muxerStarted && isRunning.get()) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0L) {
                    // Fallback: if audio format stalled, start muxer with video-only so recording succeeds
                    if (videoTrackIndex >= 0 && !muxerStarted) {
                        hasAudioTrack = false
                        muxer?.start()
                        muxerStarted = true
                    }
                    break
                }
                runCatching { (muxerLock as Object).wait(remaining.coerceAtMost(100L)) }
            }
        }
    }

    private fun checkMaxDuration() {
        if (maxDurationMs <= 0L || !isRunning.get()) return
        if (System.currentTimeMillis() - recordStartMs >= maxDurationMs) {
            if (maxDurationSignaled.compareAndSet(false, true)) {
                onMaxDurationReached?.let { cb -> mainHandler.post(cb) }
            }
        }
    }

    fun stopAndRelease(): Boolean {
        isRunning.set(false)
        runCatching { videoEncoder?.signalEndOfInputStream() }
        runCatching { audioRecord?.stop() }

        runCatching { audioCaptureThread?.join(600L) }
        runCatching { videoDrainThread?.join(1200L) }
        runCatching { audioDrainThread?.join(800L) }

        val saved = synchronized(muxerLock) {
            val ok = muxerStarted && wroteVideoFrame
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            ok
        }
        release()
        return saved
    }

    fun release() {
        isRunning.set(false)
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        audioEncoder = null

        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null

        runCatching { inputSurface?.release() }
        inputSurface = null

        synchronized(muxerLock) {
            runCatching { muxer?.release() }
            muxer = null
            muxerStarted = false
        }
    }
}
