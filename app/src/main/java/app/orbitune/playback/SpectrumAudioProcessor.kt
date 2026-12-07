package app.orbitune.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.min

/**
 * Extracts real-time 16-band audio energy levels from decoded PCM audio without
 * needing RECORD_AUDIO permission, feeding the Dynamic Island spectrum visualizer.
 */
@UnstableApi
class SpectrumAudioProcessor : BaseAudioProcessor() {

    private val bandCount = 16
    private val smoothedBands = FloatArray(bandCount)
    private val _spectrumFlow = MutableStateFlow(List(bandCount) { 0f })
    val spectrumFlow: StateFlow<List<Float>> = _spectrumFlow.asStateFlow()

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        // Read a quick pass of PCM 16-bit samples to compute real-time band magnitudes
        // without altering the audio passed through to outputBuffer.
        val readCopy = inputBuffer.asReadOnlyBuffer().order(inputBuffer.order())
        val sampleCount = remaining / 2
        if (sampleCount >= bandCount) {
            val step = (sampleCount / (bandCount * 4)).coerceAtLeast(1)
            val bands = FloatArray(bandCount)
            val counts = IntArray(bandCount)
            var idx = 0
            while (readCopy.remaining() >= 2) {
                val sample = readCopy.short
                if (idx % step == 0) {
                    val band = ((idx / step) % bandCount)
                    bands[band] += abs(sample.toInt()) / 32768f
                    counts[band]++
                }
                idx++
            }
            for (b in 0 until bandCount) {
                val raw = if (counts[b] > 0) (bands[b] / counts[b]) * 2.4f else 0f
                val clamped = min(1f, raw.coerceAtLeast(0f))
                smoothedBands[b] = smoothedBands[b] * 0.55f + clamped * 0.45f
            }
            _spectrumFlow.value = smoothedBands.toList()
        }

        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onReset() {
        smoothedBands.fill(0f)
        _spectrumFlow.value = List(bandCount) { 0f }
    }

    fun clearLevels() {
        smoothedBands.fill(0f)
        _spectrumFlow.value = List(bandCount) { 0f }
    }
}
