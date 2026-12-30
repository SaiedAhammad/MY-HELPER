package com.myhelper.app.feature.tools

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

data class DecodedPcmAudio(
    val samples: ShortArray,
    val sampleRate: Int
)

data class VoiceEnhancementParams(
    val noiseReduction: Float = 0.65f, // 0..1
    val voiceClarity: Float = 0.45f,   // 0..1
    val gain: Float = 1.25f,           // 0.5..2.5
    val trimStartFrac: Float = 0f,     // 0..1
    val trimEndFrac: Float = 1f        // 0..1
)

object VoiceAudioProcessor {

    fun decodeToMonoPcm(file: File): DecodedPcmAudio? {
        if (!file.exists()) return null
        if (file.extension.equals("wav", ignoreCase = true)) {
            return decodeWav(file)
        }
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return runCatching {
            extractor.setDataSource(file.absolutePath)
            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) return@runCatching null
            extractor.selectTrack(trackIndex)

            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(trackFormat, null, null, 0)
                start()
            }

            val pcmOut = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec!!.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val buf = codec!!.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            codec!!.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec!!.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec!!.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec!!.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec!!.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val chunk = ByteArray(info.size)
                            outBuf.get(chunk)
                            pcmOut.write(chunk)
                        }
                        codec!!.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val rawBytes = pcmOut.toByteArray()
            val totalFrames = (rawBytes.size / 2) / channels
            val mono = ShortArray(totalFrames)
            val bb = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until totalFrames) {
                var sum = 0
                for (c in 0 until channels) {
                    if (bb.remaining() >= 2) sum += bb.short.toInt()
                }
                mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            DecodedPcmAudio(mono, sampleRate)
        }.also {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }.getOrNull()
    }

    private fun decodeWav(file: File): DecodedPcmAudio? {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.size < 44) return null
        val header = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        val channels = header.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = header.getInt(24).coerceAtLeast(8000)
        val dataLen = bytes.size - 44
        val totalFrames = (dataLen / 2) / channels
        val mono = ShortArray(totalFrames)
        val bb = ByteBuffer.wrap(bytes, 44, dataLen).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalFrames) {
            var sum = 0
            for (c in 0 until channels) {
                if (bb.remaining() >= 2) sum += bb.short.toInt()
            }
            mono[i] = (sum / channels).coerceIn(-32768, 32767).toShort()
        }
        return DecodedPcmAudio(mono, sampleRate)
    }

    fun processSamples(
        source: ShortArray,
        sampleRate: Int,
        params: VoiceEnhancementParams,
        applyTrim: Boolean = true
    ): ShortArray {
        if (source.isEmpty()) return source
        val startIdx = if (applyTrim) {
            (params.trimStartFrac.coerceIn(0f, 0.95f) * source.size).toInt()
        } else 0
        val endIdx = if (applyTrim) {
            (params.trimEndFrac.coerceIn(0.05f, 1f) * source.size).toInt().coerceAtLeast(startIdx + 1)
        } else source.size
        val len = (endIdx - startIdx).coerceAtLeast(1)

        // Estimate ambient noise floor from quietest 20% of 20ms frames
        val frameSize = (sampleRate / 50).coerceAtLeast(160)
        val frameRmsList = ArrayList<Float>()
        var pos = startIdx
        while (pos + frameSize <= endIdx) {
            var sumSq = 0.0
            for (k in pos until pos + frameSize) {
                val s = source[k] / 32768.0
                sumSq += s * s
            }
            frameRmsList.add(sqrt(sumSq / frameSize).toFloat())
            pos += frameSize
        }
        val noiseFloor = if (frameRmsList.isNotEmpty()) {
            frameRmsList.sorted()[min(frameRmsList.size - 1, (frameRmsList.size * 0.18f).toInt())]
        } else 0.01f

        val gateThreshold = (noiseFloor * (1.3f + params.noiseReduction * 2.4f)).coerceIn(0.004f, 0.12f)
        val nrStrength = params.noiseReduction.coerceIn(0f, 1f)
        val clarity = params.voiceClarity.coerceIn(0f, 1f)
        val gain = params.gain.coerceIn(0.4f, 3f)

        // 1-pole High-pass filter (~105 Hz) to remove fan/wind/room rumble
        val rc = 1.0f / (2.0f * PI.toFloat() * (70f + nrStrength * 60f))
        val dt = 1.0f / sampleRate.toFloat()
        val hpAlpha = rc / (rc + dt)

        val out = ShortArray(len)
        var prevX = 0f
        var prevHpY = 0f
        var prevPreEmph = 0f
        var env = 0f
        var gateGain = 1f

        for (i in 0 until len) {
            val raw = source[startIdx + i] / 32768f

            // High-pass rumble filter
            val hp = if (nrStrength > 0.02f) {
                hpAlpha * (prevHpY + raw - prevX)
            } else raw
            prevX = raw
            prevHpY = hp

            // Smooth RMS/peak envelope detector
            val absHp = abs(hp)
            val envCoeff = if (absHp > env) 0.08f else 0.004f
            env += envCoeff * (absHp - env)

            // Soft noise gate (preserves speech onset & prevents choppy cutoff)
            val targetGate = if (nrStrength <= 0.02f || env >= gateThreshold) {
                1f
            } else {
                val ratio = (env / gateThreshold).coerceIn(0f, 1f)
                val floorGain = (1f - nrStrength * 0.90f).coerceIn(0.08f, 1f)
                floorGain + (1f - floorGain) * (ratio * ratio)
            }
            val gateCoeff = if (targetGate > gateGain) 0.04f else 0.008f
            gateGain += gateCoeff * (targetGate - gateGain)

            var clean = hp * gateGain

            // Voice presence/clarity boost (subtle high-shelf crispness + mid presence)
            if (clarity > 0.02f) {
                val high = clean - 0.65f * prevPreEmph
                prevPreEmph = clean
                clean += high * (clarity * 0.55f)
            }

            // Apply user gain + soft saturation limiter (tanh) so loud peaks don't distort
            val amplified = clean * gain
            val limited = if (abs(amplified) > 0.78f) {
                tanh((amplified * 0.95).toDouble()).toFloat()
            } else {
                amplified
            }
            out[i] = (limited * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    fun buildAudioTrack(sampleRate: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    fun saveProcessedClip(samples: ShortArray, sampleRate: Int, destM4a: File): File {
        val aacSaved = runCatching { encodeToM4a(samples, sampleRate, destM4a) }.getOrDefault(false)
        if (aacSaved && destM4a.exists() && destM4a.length() > 256L) {
            return destM4a
        }
        // Guaranteed fallback to standard WAV file if device AAC encoder fails
        destM4a.delete()
        val wavFile = File(destM4a.parentFile, "${destM4a.nameWithoutExtension}.wav")
        writeWavFile(samples, sampleRate, wavFile)
        return wavFile
    }

    private fun encodeToM4a(samples: ShortArray, sampleRate: Int, outFile: File): Boolean {
        val mime = MediaFormat.MIMETYPE_AUDIO_AAC
        val format = MediaFormat.createAudioFormat(mime, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        val encoder = MediaCodec.createEncoderByType(mime)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            val info = MediaCodec.BufferInfo()
            var trackIndex = -1
            var muxerStarted = false
            var sampleOffset = 0
            var inputDone = false
            var outputDone = false
            val totalSamples = samples.size

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        if (sampleOffset >= totalSamples) {
                            val pts = (sampleOffset.toLong() * 1_000_000L) / sampleRate
                            encoder.queueInputBuffer(inIdx, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val maxShorts = min(inBuf.capacity() / 2, totalSamples - sampleOffset)
                            val bb = ByteBuffer.allocate(maxShorts * 2).order(ByteOrder.LITTLE_ENDIAN)
                            for (i in 0 until maxShorts) bb.putShort(samples[sampleOffset + i])
                            inBuf.put(bb.array())
                            val pts = (sampleOffset.toLong() * 1_000_000L) / sampleRate
                            encoder.queueInputBuffer(inIdx, 0, maxShorts * 2, pts, 0)
                            sampleOffset += maxShorts
                        }
                    }
                }
                val outIdx = encoder.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxerStarted) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            muxer.writeSampleData(trackIndex, outBuf, info)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            return true
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun writeWavFile(samples: ShortArray, sampleRate: Int, outFile: File) {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            val pcmBytes = ByteArray(dataSize)
            val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) bb.putShort(s)
            fos.write(pcmBytes)
        }
    }
}
