package app.orbitune.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import app.orbitune.data.model.EqBandUi
import app.orbitune.data.model.EqualizerState
import app.orbitune.data.prefs.OrbiTunePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OrbiTuneAudioEffects(
    private val prefs: OrbiTunePreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null
    private var normalizationEnabled: Boolean = false
    private var reverbEnabled: Boolean = false
    private var currentSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        release()
        currentSessionId = audioSessionId

        scope.launch {
            val saved = prefs.eqSavedSettings.first()
            val audioCfg = prefs.audioPlaybackConfig.first()
            normalizationEnabled = audioCfg.volumeNormalization
            reverbEnabled = audioCfg.reverbEnabled
            initEffects(
                sessionId = audioSessionId,
                savedEnabled = saved.first,
                savedBass = saved.second,
                savedBands = saved.third,
                normalize = audioCfg.volumeNormalization,
                reverb = audioCfg.reverbEnabled,
            )
        }
    }

    private fun initEffects(
        sessionId: Int,
        savedEnabled: Boolean,
        savedBass: Int,
        savedBands: List<Short>,
        normalize: Boolean,
        reverb: Boolean,
    ) {
        runCatching {
            val eq = Equalizer(0, sessionId).apply { enabled = savedEnabled }
            val bb = runCatching {
                BassBoost(0, sessionId).apply {
                    enabled = savedEnabled
                    if (strengthSupported) {
                        setStrength(savedBass.coerceIn(0, 1000).toShort())
                    }
                }
            }.getOrNull()
            val le = runCatching {
                LoudnessEnhancer(sessionId).apply {
                    setTargetGain(if (normalize) 280 else 0)
                    enabled = normalize
                }
            }.getOrNull()
            val rv = runCatching {
                PresetReverb(0, sessionId).apply {
                    preset = PresetReverb.PRESET_LARGEHALL
                    enabled = reverb
                }
            }.getOrNull()

            equalizer = eq
            bassBoost = bb
            loudnessEnhancer = le
            presetReverb = rv

            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0) ?: -1500
            val maxMb = range.getOrNull(1) ?: 1500
            val numBands = eq.numberOfBands.toInt()
            for (i in 0 until numBands) {
                val target = savedBands.getOrNull(i)?.coerceIn(minMb, maxMb)
                if (target != null) {
                    eq.setBandLevel(i.toShort(), target)
                }
            }
            refreshState(enabled = savedEnabled, bass = savedBass, presetIdx = -1)
        }.onFailure {
            _state.value = EqualizerState(isAvailable = false)
        }
    }

    fun setNormalizationEnabled(enabled: Boolean) {
        normalizationEnabled = enabled
        val le = loudnessEnhancer
        if (le == null && currentSessionId > 0) {
            loudnessEnhancer = runCatching {
                LoudnessEnhancer(currentSessionId).apply {
                    setTargetGain(if (enabled) 280 else 0)
                    this.enabled = enabled
                }
            }.getOrNull()
        } else {
            runCatching {
                le?.setTargetGain(if (enabled) 280 else 0)
                le?.enabled = enabled
            }
        }
    }

    fun setReverbEnabled(enabled: Boolean) {
        reverbEnabled = enabled
        val rv = presetReverb
        if (rv == null && currentSessionId > 0 && enabled) {
            presetReverb = runCatching {
                PresetReverb(0, currentSessionId).apply {
                    preset = PresetReverb.PRESET_LARGEHALL
                    this.enabled = true
                }
            }.getOrNull()
        } else {
            runCatching {
                rv?.preset = PresetReverb.PRESET_LARGEHALL
                rv?.enabled = enabled
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        runCatching {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled
        }
        refreshState(enabled = enabled, bass = _state.value.bassBoostStrength, presetIdx = _state.value.currentPresetIndex)
        persist()
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short) {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        val minMb = range.getOrNull(0) ?: -1500
        val maxMb = range.getOrNull(1) ?: 1500
        val clamped = levelMb.coerceIn(minMb, maxMb)
        runCatching { eq.setBandLevel(bandIndex, clamped) }
        refreshState(enabled = _state.value.enabled, bass = _state.value.bassBoostStrength, presetIdx = -1)
        persist()
    }

    fun applyPreset(presetIndex: Int) {
        val eq = equalizer ?: return
        if (presetIndex < 0 || presetIndex >= eq.numberOfPresets) return
        runCatching {
            eq.usePreset(presetIndex.toShort())
            eq.enabled = true
            bassBoost?.enabled = true
        }
        refreshState(enabled = true, bass = _state.value.bassBoostStrength, presetIdx = presetIndex)
        persist()
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.let {
                if (it.strengthSupported) it.setStrength(clamped.toShort())
            }
        }
        refreshState(enabled = _state.value.enabled, bass = clamped, presetIdx = _state.value.currentPresetIndex)
        persist()
    }

    fun setTrebleBoost(levelMb: Int) {
        val eq = equalizer ?: return
        val numBands = eq.numberOfBands.toInt()
        if (numBands == 0) return
        val lastBand = (numBands - 1).toShort()
        setBandLevel(lastBand, levelMb.toShort())
    }

    fun resetFlat() {
        val eq = equalizer ?: return
        for (i in 0 until eq.numberOfBands.toInt()) {
            runCatching { eq.setBandLevel(i.toShort(), 0) }
        }
        runCatching {
            bassBoost?.let { if (it.strengthSupported) it.setStrength(0) }
        }
        refreshState(enabled = _state.value.enabled, bass = 0, presetIdx = -1)
        persist()
    }

    private fun refreshState(enabled: Boolean, bass: Int, presetIdx: Int) {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        val minMb = range.getOrNull(0) ?: -1500
        val maxMb = range.getOrNull(1) ?: 1500
        val bands = (0 until eq.numberOfBands.toInt()).map { idx ->
            val shortIdx = idx.toShort()
            EqBandUi(
                index = shortIdx,
                centerFreqHz = eq.getCenterFreq(shortIdx) / 1000,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                levelMb = eq.getBandLevel(shortIdx),
            )
        }
        val presets = (0 until eq.numberOfPresets.toInt()).map { idx ->
            eq.getPresetName(idx.toShort())
        }
        val trebleMb = bands.lastOrNull()?.levelMb?.toInt() ?: 0
        _state.value = EqualizerState(
            enabled = enabled,
            isAvailable = true,
            bands = bands,
            presets = presets,
            currentPresetIndex = presetIdx,
            bassBoostStrength = bass,
            trebleBoostMb = trebleMb,
        )
    }

    private fun persist() {
        val st = _state.value
        scope.launch {
            prefs.saveEqualizer(
                enabled = st.enabled,
                bassStrength = st.bassBoostStrength,
                bandLevels = st.bands.map { it.levelMb },
            )
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        presetReverb = null
        currentSessionId = 0
    }
}
