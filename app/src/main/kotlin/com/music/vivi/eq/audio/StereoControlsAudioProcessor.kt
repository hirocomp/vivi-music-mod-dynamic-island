package com.music.vivi.eq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
class StereoControlsAudioProcessor : AudioProcessor {
    @Volatile
    private var enabled = false
    @Volatile
    private var mono = false
    @Volatile
    private var balance = 0f

    private var channelCount = 0
    private var buffer: ByteBuffer = EMPTY_BUFFER
    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    fun update(enabled: Boolean, mono: Boolean, balance: Float) {
        this.enabled = enabled
        this.mono = mono
        this.balance = balance.coerceIn(-1f, 1f)
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount > 2) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        channelCount = inputAudioFormat.channelCount
        return inputAudioFormat
    }

    override fun isActive(): Boolean = true

    override fun queueInput(inputBuffer: ByteBuffer) {
        val activeMono = mono
        val activeBalance = balance
        if (!enabled || channelCount != 2 || (!activeMono && activeBalance == 0f)) {
            outputBuffer = inputBuffer
            return
        }

        val size = inputBuffer.remaining()
        if (buffer.capacity() < size) {
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }
        repeat(size / 4) {
            val left = inputBuffer.getShort().toFloat() / 32768f
            val right = inputBuffer.getShort().toFloat() / 32768f
            val outputLeft: Float
            val outputRight: Float
            if (activeMono) {
                val mixed = (left + right) * 0.5f
                outputLeft = mixed
                outputRight = mixed
            } else {
                outputLeft = left * if (activeBalance > 0f) 1f - activeBalance else 1f
                outputRight = right * if (activeBalance < 0f) 1f + activeBalance else 1f
            }
            buffer.putShort(toPcm16(outputLeft))
            buffer.putShort(toPcm16(outputRight))
        }
        buffer.flip()
        outputBuffer = buffer
    }

    override fun getOutput(): ByteBuffer {
        val output = outputBuffer
        outputBuffer = EMPTY_BUFFER
        return output
    }

    override fun isEnded(): Boolean = inputEnded && !outputBuffer.hasRemaining()

    @Deprecated("Deprecated in Java")
    override fun flush() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
    }

    override fun reset() {
        @Suppress("DEPRECATION")
        flush()
        buffer = EMPTY_BUFFER
        channelCount = 0
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    private fun toPcm16(sample: Float): Short =
        (sample.coerceIn(-1f, 32767f / 32768f) * 32768f).toInt().toShort()

    companion object {
        private val EMPTY_BUFFER = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
