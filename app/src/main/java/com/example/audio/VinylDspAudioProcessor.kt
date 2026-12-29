package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Custom zero-allocation 32-bit floating-point DSP AudioProcessor for ExoPlayer.
 *
 * Sequential signal chain:
 *   Input -> Balance -> Tone (1kHz Tilt) -> 12-Band EQ (+ Preamp)
 *         -> Bass (80Hz LS) / Mids (1kHz Peak Q=1.0) / Treble (8kHz HS)
 *         -> Soft-Knee Compressor (10ms/120ms + Auto Makeup)
 *         -> Transparent Peak Limiter (1ms/80ms, 0.98f/0.99f) -> Output
 *
 * Key properties:
 * - Strict unity gain (`1.0f`) when neutral (no forced baseline boost, no static waveshaper).
 * - True bit-transparent bypass when EQ is OFF, or when all EQ & Effect controls are neutral.
 * - Exact Double-precision RBJ biquad math normalized by `a0` before Float conversion.
 * - Direct Form II Transposed processing with strictly independent Left/Right delay states.
 * - Smooth ~5ms parameter interpolation across all EQ and Effects controls (zero clicks/pops).
 */
@OptIn(UnstableApi::class)
class VinylDspAudioProcessor : BaseAudioProcessor() {

    companion object {
        const val BAND_COUNT = 12
        private const val MAX_CHANNELS = 2
        private const val BYPASS_GAIN_THRESHOLD_DB = 0.05f
        private const val BYPASS_NORM_THRESHOLD = 0.005f
        private const val BYPASS_COMP_THRESHOLD = 0.05f
        private const val SNAP_GAIN_EPSILON_DB = 0.001f
        private const val SNAP_NORM_EPSILON = 0.0005f
        private const val SNAP_PREAMP_EPSILON = 0.0001f

        private const val LOW_SHELF_SLOPE = 0.85
        private const val TILT_SHELF_SLOPE = 0.70
        private const val HIGH_SHELF_Q = 0.7071
        private const val NYQUIST_SAFETY_RATIO = 0.44

        // Effects & DSP filter specs
        private const val TONE_TILT_FREQ_HZ = 1000.0
        private const val TONE_TILT_MAX_DB = 4.0f
        private const val BASS_SHELF_FREQ_HZ = 80.0
        private const val MIDS_PEAK_FREQ_HZ = 1000.0
        private const val MIDS_PEAK_Q = 1.0
        private const val TREBLE_SHELF_FREQ_HZ = 8000.0

        // Soft-knee stereo-linked compressor specs
        private const val COMP_MAX_THRESHOLD_DB = -24.0
        private const val COMP_MAX_RATIO = 6.0
        private const val COMP_KNEE_DB = 6.0
        private const val COMP_ATTACK_MS = 10.0
        private const val COMP_RELEASE_MS = 120.0
        private const val COMP_MAKEUP_FACTOR = 0.45

        // Transparent peak limiter specs (LIMITS OFF)
        private const val LIMITER_THRESHOLD = 0.98f
        private const val LIMITER_CEILING = 0.99f
        private const val LIMITER_ATTACK_MS = 1.0
        private const val LIMITER_RELEASE_MS = 80.0

        // Strict ear & headphone protection brickwall limiter specs (LIMITS ON: -1.0 dBFS)
        private const val SAFETY_LIMITER_THRESHOLD = 0.89f
        private const val SAFETY_LIMITER_CEILING = 0.89f
        private const val SAFETY_LIMITER_ATTACK_MS = 0.5
        private const val SAFETY_LIMITER_RELEASE_MS = 100.0

        private const val PARAM_SMOOTH_TIME_MS = 5.0
        private const val SMOOTH_BLOCK_FRAMES = 16
        private const val DENORMAL_EPSILON = 1e-18
        private const val DB_FLOOR_LINEAR = 1e-6f
        private const val LN10_OVER_20 = 0.11512925464970229 // ln(10) / 20 for fast dB->linear exp()

        // Indices for extra effects biquad stages
        private const val FX_TONE_LOW = 0
        private const val FX_TONE_HIGH = 1
        private const val FX_BASS = 2
        private const val FX_MIDS = 3
        private const val FX_TREBLE = 4
        private const val FX_BIQUAD_COUNT = 5

        val BAND_FREQUENCIES = floatArrayOf(
            32f, 64f, 125f, 250f, 500f, 1000f,
            2000f, 4000f, 8000f, 12000f, 14000f, 16000f
        )

        // Proportional Q factors preventing tightly spaced upper bands (8k-16k) from stacking harshly
        private val BAND_Q_FACTORS = doubleArrayOf(
            0.7071, // 32Hz  (Low-Shelf, S = 0.85)
            1.41,   // 64Hz  (Peaking, 1-octave)
            1.41,   // 125Hz (Peaking, 1-octave)
            1.41,   // 250Hz (Peaking, 1-octave)
            1.41,   // 500Hz (Peaking, 1-octave)
            1.41,   // 1kHz  (Peaking, 1-octave)
            1.41,   // 2kHz  (Peaking, 1-octave)
            1.41,   // 4kHz  (Peaking, 1-octave)
            2.1,    // 8kHz  (Peaking, controlled upper presence)
            3.2,    // 12kHz (Peaking, prevents stacking with 14kHz)
            3.2,    // 14kHz (Peaking, prevents stacking with 12kHz/16kHz)
            HIGH_SHELF_Q // 16kHz (High-Shelf, Q ≈ 0.71)
        )
    }

    private val lock = Any()

    // Shared UI-written targets (copied to audio-thread fields under lock only when configDirty)
    @Volatile
    private var sharedEqEnabled: Boolean = true
    private var sharedTargetPreampDb: Float = 0f
    private val sharedTargetBandGainsDb = FloatArray(BAND_COUNT)

    // Shared Effects targets
    private var sharedTargetBalance: Float = 0f         // -1.0 (L) .. 0.0 (C) .. +1.0 (R)
    private var sharedTargetTone: Float = 0f            // -1.0 (Warm) .. 0.0 (Flat) .. +1.0 (Bright)
    private var sharedTargetBassDb: Float = 0f          // -12.0 .. +12.0 dB (80Hz LS)
    private var sharedTargetMidsDb: Float = 0f          // -12.0 .. +12.0 dB (1kHz Peak Q=1.0)
    private var sharedTargetTrebleDb: Float = 0f        // -12.0 .. +12.0 dB (8kHz HS)
    private var sharedTargetCompressor: Float = 0f      // 0.0 (OFF) .. 10.0 (MAX)
    @Volatile
    private var sharedLimitsEnabled: Boolean = false    // -1.0 dBFS brickwall ear protection limiter
    @Volatile
    private var sharedEffectsBypass: Boolean = false    // Bypasses only Effects & DSP (B/M/T/Comp/Bal)
    @Volatile
    private var sharedMonoEnabled: Boolean = false      // Stereo-to-mono L/R average downmix

    @Volatile
    private var configDirty: Boolean = true

    // Audio-thread EQ state (zero allocations in queueInput)
    private var eqEnabledLocal: Boolean = true
    private var targetPreampDb: Float = 0f
    private var targetPreampLinear: Float = 1.0f
    private var activePreampLinear: Float = 1.0f
    private val targetBandGainsDb = FloatArray(BAND_COUNT)
    private val currentBandGainsDb = FloatArray(BAND_COUNT)
    private val bandActive = BooleanArray(BAND_COUNT)
    private var anyBandActive: Boolean = false
    private var anyBandSmoothing: Boolean = false

    // Audio-thread Effects state
    private var targetBalance: Float = 0f
    private var currentBalance: Float = 0f
    private var activeLeftPanGain: Float = 1.0f
    private var activeRightPanGain: Float = 1.0f

    private var targetTone: Float = 0f
    private var currentTone: Float = 0f

    private var targetBassDb: Float = 0f
    private var currentBassDb: Float = 0f

    private var targetMidsDb: Float = 0f
    private var currentMidsDb: Float = 0f

    private var targetTrebleDb: Float = 0f
    private var currentTrebleDb: Float = 0f

    private var targetCompressor: Float = 0f
    private var currentCompressor: Float = 0f
    private var compThresholdDb: Double = 0.0
    private var compRatio: Double = 1.0
    private var compMakeupLinear: Float = 1.0f
    private var compEnvelopeDb: Double = -96.0
    private var compAttackCoeff: Double = 0.9977
    private var compReleaseCoeff: Double = 0.9998

    private var anyFxBiquadSmoothing: Boolean = false
    private var anyToneActive: Boolean = false
    private var anyBmtActive: Boolean = false
    private var isCompActive: Boolean = false

    // Normalized RBJ biquad coefficients for 12-band EQ (flat state arrays allocated in onConfigure)
    private var b0 = FloatArray(0)
    private var b1 = FloatArray(0)
    private var b2 = FloatArray(0)
    private var a1 = FloatArray(0)
    private var a2 = FloatArray(0)
    private var z1 = DoubleArray(0)
    private var z2 = DoubleArray(0)

    // Normalized RBJ biquad coefficients for Effects stages:
    // [0] Tone Low-Shelf 1kHz, [1] Tone High-Shelf 1kHz, [2] Bass 80Hz LS, [3] Mids 1kHz Peak, [4] Treble 8kHz HS
    private var fxActive = BooleanArray(0)
    private var fxB0 = FloatArray(0)
    private var fxB1 = FloatArray(0)
    private var fxB2 = FloatArray(0)
    private var fxA1 = FloatArray(0)
    private var fxA2 = FloatArray(0)
    private var fxZ1 = DoubleArray(0)
    private var fxZ2 = DoubleArray(0)

    private var allocatedChannelCount: Int = 0
    private var allocatedSampleRate: Int = 0
    private var buffersAllocated: Boolean = false

    // Smoothing & transparent peak limiter coefficients (recomputed on configure)
    private var blockSmoothStep: Float = 0.2f
    private var sampleSmoothStep: Float = 0.015f
    private var limiterAttackCoeff: Float = 0.9776f
    private var limiterReleaseCoeff: Float = 0.9997f
    private var safetyLimiterAttackCoeff: Float = 0.9556f
    private var safetyLimiterReleaseCoeff: Float = 0.9998f
    private var limitsEnabledLocal: Boolean = false
    private var effectsBypassLocal: Boolean = false
    private var monoEnabledLocal: Boolean = false
    private var limiterGain: Float = 1.0f
    private var framesUntilSmoothStep: Int = 0

    private var currentSampleRate: Int = 44100
    private var currentChannelCount: Int = 2
    private var currentEncoding: Int = C.ENCODING_INVALID

    /**
     * Thread-safe update for 12-band EQ + preamp + master enabled flag.
     */
    fun updateDspConfig(enabled: Boolean, preampDb: Float, bandLevelsDb: List<Float>) {
        synchronized(lock) {
            sharedEqEnabled = enabled
            sharedTargetPreampDb = preampDb.coerceIn(-12f, 12f)
            for (i in 0 until BAND_COUNT) {
                sharedTargetBandGainsDb[i] = if (i < bandLevelsDb.size) {
                    bandLevelsDb[i].coerceIn(-12f, 12f)
                } else {
                    0f
                }
            }
            configDirty = true
        }
    }

    /**
     * Thread-safe update for Effects & DSP parameters.
     * Signal chain:
     *   Input -> 12-Band EQ (respects EQ ON/OFF)
     *         -> [if NOT Bypassed: Bass/Mids/Treble -> Compressor -> Balance]
     *         -> [if MONO: L/R average downmix]
     *         -> Safety Peak Limiter -> Output
     */
    fun updateEffectsConfig(
        balance: Float,
        tone: Float,
        bassDb: Float,
        midsDb: Float,
        trebleDb: Float,
        compressorAmount: Float,
        limitsEnabled: Boolean = false,
        effectsBypass: Boolean = false,
        monoEnabled: Boolean = false
    ) {
        synchronized(lock) {
            sharedTargetBalance = balance.coerceIn(-1f, 1f)
            sharedTargetTone = tone.coerceIn(-1f, 1f)
            sharedTargetBassDb = bassDb.coerceIn(-12f, 12f)
            sharedTargetMidsDb = midsDb.coerceIn(-12f, 12f)
            sharedTargetTrebleDb = trebleDb.coerceIn(-12f, 12f)
            sharedTargetCompressor = compressorAmount.coerceIn(0f, 10f)
            sharedLimitsEnabled = limitsEnabled
            sharedEffectsBypass = effectsBypass
            sharedMonoEnabled = monoEnabled
            configDirty = true
        }
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_FLOAT && encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        val channels = inputAudioFormat.channelCount
        if (channels < 1 || channels > MAX_CHANNELS || inputAudioFormat.sampleRate <= 0) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        currentSampleRate = inputAudioFormat.sampleRate
        currentChannelCount = channels
        currentEncoding = encoding
        ensureBuffersAllocated(channels, currentSampleRate)
        updateTimingConstants(currentSampleRate)
        pullSharedConfig(snapImmediately = true)
        clearDelayStates()
        limiterGain = 1.0f
        compEnvelopeDb = -96.0
        framesUntilSmoothStep = 0
        return inputAudioFormat
    }

    /**
     * Allocates all biquad coefficient and flat delay-state arrays once inside [onConfigure],
     * re-allocating strictly when channelCount or sampleRate changes.
     */
    private fun ensureBuffersAllocated(channels: Int, sampleRate: Int) {
        if (buffersAllocated &&
            allocatedChannelCount == channels &&
            allocatedSampleRate == sampleRate
        ) {
            return
        }
        b0 = FloatArray(BAND_COUNT) { 1f }
        b1 = FloatArray(BAND_COUNT)
        b2 = FloatArray(BAND_COUNT)
        a1 = FloatArray(BAND_COUNT)
        a2 = FloatArray(BAND_COUNT)
        z1 = DoubleArray(BAND_COUNT * channels)
        z2 = DoubleArray(BAND_COUNT * channels)

        fxActive = BooleanArray(FX_BIQUAD_COUNT)
        fxB0 = FloatArray(FX_BIQUAD_COUNT) { 1f }
        fxB1 = FloatArray(FX_BIQUAD_COUNT)
        fxB2 = FloatArray(FX_BIQUAD_COUNT)
        fxA1 = FloatArray(FX_BIQUAD_COUNT)
        fxA2 = FloatArray(FX_BIQUAD_COUNT)
        fxZ1 = DoubleArray(FX_BIQUAD_COUNT * channels)
        fxZ2 = DoubleArray(FX_BIQUAD_COUNT * channels)

        allocatedChannelCount = channels
        allocatedSampleRate = sampleRate
        buffersAllocated = true
    }

    override fun isActive(): Boolean {
        return currentEncoding == C.ENCODING_PCM_FLOAT || currentEncoding == C.ENCODING_PCM_16BIT
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        inputBuffer.order(ByteOrder.nativeOrder())
        val outputBuffer = replaceOutputBuffer(remaining).order(ByteOrder.nativeOrder())

        if (configDirty) {
            pullSharedConfig(snapImmediately = false)
        }

        val isUnityPreamp = abs(targetPreampDb) < BYPASS_GAIN_THRESHOLD_DB &&
            abs(activePreampLinear - 1.0f) < SNAP_PREAMP_EPSILON
        val isNeutralBalance = abs(targetBalance) < BYPASS_NORM_THRESHOLD &&
            abs(currentBalance) < SNAP_NORM_EPSILON
        val isNeutralTone = abs(targetTone) < BYPASS_NORM_THRESHOLD && !anyToneActive
        val isNeutralBmt = !anyBmtActive &&
            abs(targetBassDb) < BYPASS_GAIN_THRESHOLD_DB &&
            abs(targetMidsDb) < BYPASS_GAIN_THRESHOLD_DB &&
            abs(targetTrebleDb) < BYPASS_GAIN_THRESHOLD_DB
        val isNeutralComp = !isCompActive && targetCompressor < BYPASS_COMP_THRESHOLD

        val isEqBypassedOrFlat = !eqEnabledLocal ||
            (!anyBandActive && !anyBandSmoothing && isUnityPreamp)
        val isEffectsBypassedOrFlat = effectsBypassLocal || (
            !anyFxBiquadSmoothing &&
                isNeutralBalance &&
                isNeutralTone &&
                isNeutralBmt &&
                isNeutralComp
            )
        val isMonoActive = monoEnabledLocal && currentChannelCount == 2
        val isExplicitFullOff = !eqEnabledLocal && effectsBypassLocal && !isMonoActive && !limitsEnabledLocal

        val isFlatBypass = isExplicitFullOff || (
            !limitsEnabledLocal &&
                isEqBypassedOrFlat &&
                isEffectsBypassedOrFlat &&
                !isMonoActive &&
                limiterGain >= 0.9999f
            )

        if (isFlatBypass) {
            // True full bit-transparent bypass: skip all biquad, compressor, smoothing, and limiter loops
            limiterGain = 1.0f
            compEnvelopeDb = -96.0
            outputBuffer.put(inputBuffer)
            inputBuffer.position(inputBuffer.limit())
            outputBuffer.flip()
            return
        }

        val runEq = eqEnabledLocal && !isEqBypassedOrFlat
        val runEffects = !effectsBypassLocal && !isEffectsBypassedOrFlat
        val channels = currentChannelCount
        val activeCeiling = if (limitsEnabledLocal) SAFETY_LIMITER_CEILING else LIMITER_CEILING

        if (currentEncoding == C.ENCODING_PCM_FLOAT) {
            val frameSize = 4 * channels
            val frameCount = remaining / frameSize
            if (channels == 2) {
                for (f in 0 until frameCount) {
                    stepSmoothingIfDue()
                    var left = sanitizeSample(inputBuffer.getFloat())
                    var right = sanitizeSample(inputBuffer.getFloat())

                    // 1. 12-Band EQ + Preamp (skipped when EQ OFF or completely flat at 0 dB)
                    if (runEq) {
                        val gain = activePreampLinear
                        left = processSampleThroughBands(left, 0) * gain
                        right = processSampleThroughBands(right, 1) * gain
                    }

                    // 2. Effects & DSP chain (skipped when BYPASS is ON or all effects neutral)
                    if (runEffects) {
                        if (anyToneActive) {
                            left = processFxStage(left, FX_TONE_LOW, 0)
                            left = processFxStage(left, FX_TONE_HIGH, 0)
                            right = processFxStage(right, FX_TONE_LOW, 1)
                            right = processFxStage(right, FX_TONE_HIGH, 1)
                        }

                        // Bass (80Hz LS) / Mids (1kHz Peak Q=1.0) / Treble (8kHz HS)
                        if (anyBmtActive) {
                            if (fxActive[FX_BASS]) {
                                left = processFxStage(left, FX_BASS, 0)
                                right = processFxStage(right, FX_BASS, 1)
                            }
                            if (fxActive[FX_MIDS]) {
                                left = processFxStage(left, FX_MIDS, 0)
                                right = processFxStage(right, FX_MIDS, 1)
                            }
                            if (fxActive[FX_TREBLE]) {
                                left = processFxStage(left, FX_TREBLE, 0)
                                right = processFxStage(right, FX_TREBLE, 1)
                            }
                        }

                        // Soft-knee stereo-linked compressor
                        if (isCompActive) {
                            val compGain = stepCompressorGain(max(abs(left), abs(right)))
                            left *= compGain
                            right *= compGain
                        }

                        // Constant-power stereo balance (unity 1.0f/1.0f at center)
                        left *= activeLeftPanGain
                        right *= activeRightPanGain
                    }

                    // 3. Stereo-to-Mono downmix (if MONO is ON)
                    if (monoEnabledLocal) {
                        val mono = (left + right) * 0.5f
                        left = mono
                        right = mono
                    }

                    // 4. Safety Peak Limiter
                    val peak = max(abs(left), abs(right))
                    val limGain = stepPeakLimiterGain(peak)
                    left = (left * limGain).coerceIn(-activeCeiling, activeCeiling)
                    right = (right * limGain).coerceIn(-activeCeiling, activeCeiling)

                    outputBuffer.putFloat(left)
                    outputBuffer.putFloat(right)
                }
            } else {
                for (f in 0 until frameCount) {
                    stepSmoothingIfDue()
                    var outSample = sanitizeSample(inputBuffer.getFloat())

                    if (runEq) {
                        outSample = processSampleThroughBands(outSample, 0) * activePreampLinear
                    }

                    if (runEffects) {
                        if (anyToneActive) {
                            outSample = processFxStage(outSample, FX_TONE_LOW, 0)
                            outSample = processFxStage(outSample, FX_TONE_HIGH, 0)
                        }
                        if (anyBmtActive) {
                            if (fxActive[FX_BASS]) outSample = processFxStage(outSample, FX_BASS, 0)
                            if (fxActive[FX_MIDS]) outSample = processFxStage(outSample, FX_MIDS, 0)
                            if (fxActive[FX_TREBLE]) outSample = processFxStage(outSample, FX_TREBLE, 0)
                        }
                        if (isCompActive) {
                            outSample *= stepCompressorGain(abs(outSample))
                        }
                    }

                    val limGain = stepPeakLimiterGain(abs(outSample))
                    outSample = (outSample * limGain).coerceIn(-activeCeiling, activeCeiling)
                    outputBuffer.putFloat(outSample)
                }
            }
            if (inputBuffer.hasRemaining()) {
                outputBuffer.put(inputBuffer)
            }
        } else {
            val frameSize = 2 * channels
            val frameCount = remaining / frameSize
            if (channels == 2) {
                for (f in 0 until frameCount) {
                    stepSmoothingIfDue()
                    var left = inputBuffer.getShort().toFloat() * (1f / 32768f)
                    var right = inputBuffer.getShort().toFloat() * (1f / 32768f)

                    if (runEq) {
                        val gain = activePreampLinear
                        left = processSampleThroughBands(left, 0) * gain
                        right = processSampleThroughBands(right, 1) * gain
                    }

                    if (runEffects) {
                        if (anyToneActive) {
                            left = processFxStage(left, FX_TONE_LOW, 0)
                            left = processFxStage(left, FX_TONE_HIGH, 0)
                            right = processFxStage(right, FX_TONE_LOW, 1)
                            right = processFxStage(right, FX_TONE_HIGH, 1)
                        }
                        if (anyBmtActive) {
                            if (fxActive[FX_BASS]) {
                                left = processFxStage(left, FX_BASS, 0)
                                right = processFxStage(right, FX_BASS, 1)
                            }
                            if (fxActive[FX_MIDS]) {
                                left = processFxStage(left, FX_MIDS, 0)
                                right = processFxStage(right, FX_MIDS, 1)
                            }
                            if (fxActive[FX_TREBLE]) {
                                left = processFxStage(left, FX_TREBLE, 0)
                                right = processFxStage(right, FX_TREBLE, 1)
                            }
                        }
                        if (isCompActive) {
                            val compGain = stepCompressorGain(max(abs(left), abs(right)))
                            left *= compGain
                            right *= compGain
                        }
                        left *= activeLeftPanGain
                        right *= activeRightPanGain
                    }

                    if (monoEnabledLocal) {
                        val mono = (left + right) * 0.5f
                        left = mono
                        right = mono
                    }

                    val peak = max(abs(left), abs(right))
                    val limGain = stepPeakLimiterGain(peak)
                    left = (left * limGain).coerceIn(-activeCeiling, activeCeiling)
                    right = (right * limGain).coerceIn(-activeCeiling, activeCeiling)

                    outputBuffer.putShort((left * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                    outputBuffer.putShort((right * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                }
            } else {
                for (f in 0 until frameCount) {
                    stepSmoothingIfDue()
                    var outSample = inputBuffer.getShort().toFloat() * (1f / 32768f)

                    if (runEq) {
                        outSample = processSampleThroughBands(outSample, 0) * activePreampLinear
                    }

                    if (runEffects) {
                        if (anyToneActive) {
                            outSample = processFxStage(outSample, FX_TONE_LOW, 0)
                            outSample = processFxStage(outSample, FX_TONE_HIGH, 0)
                        }

                        if (anyBmtActive) {
                            if (fxActive[FX_BASS]) outSample = processFxStage(outSample, FX_BASS, 0)
                            if (fxActive[FX_MIDS]) outSample = processFxStage(outSample, FX_MIDS, 0)
                            if (fxActive[FX_TREBLE]) outSample = processFxStage(outSample, FX_TREBLE, 0)
                        }

                        if (isCompActive) {
                            outSample *= stepCompressorGain(abs(outSample))
                        }
                    }

                    val limGain = stepPeakLimiterGain(abs(outSample))
                    outSample = (outSample * limGain).coerceIn(-activeCeiling, activeCeiling)
                    outputBuffer.putShort((outSample * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                }
            }
            if (inputBuffer.hasRemaining()) {
                outputBuffer.put(inputBuffer)
            }
        }

        inputBuffer.position(inputBuffer.limit())
        outputBuffer.flip()
    }

    private fun sanitizeSample(s: Float): Float = if (s.isFinite()) s else 0f

    private fun processSampleThroughBands(inputSample: Float, ch: Int): Float {
        var x = if (inputSample.isFinite()) inputSample else 0f
        if (!anyBandActive) return x
        val stride = currentChannelCount
        for (band in 0 until BAND_COUNT) {
            if (bandActive[band]) {
                val stateIdx = band * stride + ch
                val xD = x.toDouble()
                val out = b0[band] * xD + z1[stateIdx]
                val nextZ1 = b1[band] * xD - a1[band] * out + z2[stateIdx]
                val nextZ2 = b2[band] * xD - a2[band] * out
                z1[stateIdx] = if (abs(nextZ1) < DENORMAL_EPSILON) 0.0 else nextZ1
                z2[stateIdx] = if (abs(nextZ2) < DENORMAL_EPSILON) 0.0 else nextZ2
                x = out.toFloat()
            }
        }
        return x
    }

    private fun processFxStage(inputSample: Float, stageIndex: Int, ch: Int): Float {
        if (!fxActive[stageIndex]) return inputSample
        val xD = if (inputSample.isFinite()) inputSample.toDouble() else 0.0
        val stateIdx = stageIndex * currentChannelCount + ch
        val out = fxB0[stageIndex] * xD + fxZ1[stateIdx]
        val nextZ1 = fxB1[stageIndex] * xD - fxA1[stageIndex] * out + fxZ2[stateIdx]
        val nextZ2 = fxB2[stageIndex] * xD - fxA2[stageIndex] * out
        fxZ1[stateIdx] = if (abs(nextZ1) < DENORMAL_EPSILON) 0.0 else nextZ1
        fxZ2[stateIdx] = if (abs(nextZ2) < DENORMAL_EPSILON) 0.0 else nextZ2
        return out.toFloat()
    }

    /**
     * Soft-knee stereo-linked compressor in dB domain:
     * - Amount `0.0` (OFF) -> bypassed cleanly
     * - Amount `10.0` (MAX) -> threshold `-24 dB`, ratio `6:1`, knee `6 dB`, attack `10ms`, release `120ms`
     * - Includes gentle auto makeup gain proportional to amount & threshold
     */
    private fun stepCompressorGain(peak: Float): Float {
        val safePeak = max(if (peak.isFinite()) peak else 0f, DB_FLOOR_LINEAR)
        val peakDb = 20.0 * log10(safePeak.toDouble())
        val coeff = if (peakDb > compEnvelopeDb) compAttackCoeff else compReleaseCoeff
        compEnvelopeDb = coeff * compEnvelopeDb + (1.0 - coeff) * peakDb

        val halfKnee = COMP_KNEE_DB * 0.5
        val overDb = compEnvelopeDb - compThresholdDb
        val slope = 1.0 - (1.0 / compRatio)
        val gainReductionDb = when {
            overDb <= -halfKnee -> 0.0
            overDb >= halfKnee -> overDb * slope
            else -> {
                val t = overDb + halfKnee
                slope * t * t / (2.0 * COMP_KNEE_DB)
            }
        }
        val grLinear = exp(-gainReductionDb * LN10_OVER_20).toFloat()
        return compMakeupLinear * grLinear
    }

    private fun stepPeakLimiterGain(peak: Float): Float {
        val safePeak = if (peak.isFinite()) peak else 0f
        val threshold = if (limitsEnabledLocal) SAFETY_LIMITER_THRESHOLD else LIMITER_THRESHOLD
        val attackCoeff = if (limitsEnabledLocal) safetyLimiterAttackCoeff else limiterAttackCoeff
        val releaseCoeff = if (limitsEnabledLocal) safetyLimiterReleaseCoeff else limiterReleaseCoeff
        val requiredGain = if (safePeak > threshold) {
            threshold / safePeak
        } else {
            1.0f
        }
        if (requiredGain < limiterGain) {
            limiterGain = attackCoeff * limiterGain + (1f - attackCoeff) * requiredGain
        } else if (limiterGain < 1.0f) {
            limiterGain = releaseCoeff * limiterGain + (1f - releaseCoeff) * 1.0f
            if (limiterGain > 0.9999f) {
                limiterGain = 1.0f
            }
        }
        return limiterGain
    }

    private fun stepSmoothingIfDue() {
        // Per-sample smooth interpolation for preamp and stereo balance
        val preampDiff = targetPreampLinear - activePreampLinear
        if (abs(preampDiff) > SNAP_PREAMP_EPSILON) {
            activePreampLinear += preampDiff * sampleSmoothStep
        } else {
            activePreampLinear = targetPreampLinear
        }

        val balDiff = targetBalance - currentBalance
        if (abs(balDiff) > SNAP_NORM_EPSILON) {
            currentBalance += balDiff * sampleSmoothStep
            if (abs(targetBalance - currentBalance) <= SNAP_NORM_EPSILON) {
                currentBalance = targetBalance
            }
            updateBalanceGains(currentBalance)
        } else if (currentBalance != targetBalance) {
            currentBalance = targetBalance
            updateBalanceGains(currentBalance)
        }

        if (!anyBandSmoothing && !anyFxBiquadSmoothing) return

        if (framesUntilSmoothStep > 0) {
            framesUntilSmoothStep--
            return
        }
        framesUntilSmoothStep = SMOOTH_BLOCK_FRAMES - 1

        // Smooth 12-band EQ gains every SMOOTH_BLOCK_FRAMES
        if (anyBandSmoothing) {
            var stillSmoothing = false
            var activeFound = false
            for (i in 0 until BAND_COUNT) {
                val target = targetBandGainsDb[i]
                val current = currentBandGainsDb[i]
                val diff = target - current
                if (abs(diff) > SNAP_GAIN_EPSILON_DB) {
                    val next = current + diff * blockSmoothStep
                    currentBandGainsDb[i] = if (abs(target - next) <= SNAP_GAIN_EPSILON_DB) {
                        target
                    } else {
                        stillSmoothing = true
                        next
                    }
                    computeBandCoefficients(i, currentBandGainsDb[i])
                } else if (current != target) {
                    currentBandGainsDb[i] = target
                    computeBandCoefficients(i, target)
                }
                if (bandActive[i]) activeFound = true
            }
            anyBandSmoothing = stillSmoothing
            anyBandActive = activeFound
        }

        // Smooth Effects parameters (Tone, Bass, Mids, Treble, Compressor)
        if (anyFxBiquadSmoothing) {
            var fxStillSmoothing = false

            val toneDiff = targetTone - currentTone
            if (abs(toneDiff) > SNAP_NORM_EPSILON) {
                val next = currentTone + toneDiff * blockSmoothStep
                currentTone = if (abs(targetTone - next) <= SNAP_NORM_EPSILON) {
                    targetTone
                } else {
                    fxStillSmoothing = true
                    next
                }
                computeToneTiltCoefficients(currentTone)
            } else if (currentTone != targetTone) {
                currentTone = targetTone
                computeToneTiltCoefficients(currentTone)
            }

            val bassDiff = targetBassDb - currentBassDb
            if (abs(bassDiff) > SNAP_GAIN_EPSILON_DB) {
                val next = currentBassDb + bassDiff * blockSmoothStep
                currentBassDb = if (abs(targetBassDb - next) <= SNAP_GAIN_EPSILON_DB) {
                    targetBassDb
                } else {
                    fxStillSmoothing = true
                    next
                }
                computeFxShelfOrPeak(FX_BASS, BASS_SHELF_FREQ_HZ, currentBassDb, LOW_SHELF_SLOPE, isLowShelf = true, isHighShelf = false, q = 0.7071)
            } else if (currentBassDb != targetBassDb) {
                currentBassDb = targetBassDb
                computeFxShelfOrPeak(FX_BASS, BASS_SHELF_FREQ_HZ, currentBassDb, LOW_SHELF_SLOPE, isLowShelf = true, isHighShelf = false, q = 0.7071)
            }

            val midsDiff = targetMidsDb - currentMidsDb
            if (abs(midsDiff) > SNAP_GAIN_EPSILON_DB) {
                val next = currentMidsDb + midsDiff * blockSmoothStep
                currentMidsDb = if (abs(targetMidsDb - next) <= SNAP_GAIN_EPSILON_DB) {
                    targetMidsDb
                } else {
                    fxStillSmoothing = true
                    next
                }
                computeFxShelfOrPeak(FX_MIDS, MIDS_PEAK_FREQ_HZ, currentMidsDb, 0.0, isLowShelf = false, isHighShelf = false, q = MIDS_PEAK_Q)
            } else if (currentMidsDb != targetMidsDb) {
                currentMidsDb = targetMidsDb
                computeFxShelfOrPeak(FX_MIDS, MIDS_PEAK_FREQ_HZ, currentMidsDb, 0.0, isLowShelf = false, isHighShelf = false, q = MIDS_PEAK_Q)
            }

            val trebleDiff = targetTrebleDb - currentTrebleDb
            if (abs(trebleDiff) > SNAP_GAIN_EPSILON_DB) {
                val next = currentTrebleDb + trebleDiff * blockSmoothStep
                currentTrebleDb = if (abs(targetTrebleDb - next) <= SNAP_GAIN_EPSILON_DB) {
                    targetTrebleDb
                } else {
                    fxStillSmoothing = true
                    next
                }
                computeFxShelfOrPeak(FX_TREBLE, TREBLE_SHELF_FREQ_HZ, currentTrebleDb, 0.0, isLowShelf = false, isHighShelf = true, q = HIGH_SHELF_Q)
            } else if (currentTrebleDb != targetTrebleDb) {
                currentTrebleDb = targetTrebleDb
                computeFxShelfOrPeak(FX_TREBLE, TREBLE_SHELF_FREQ_HZ, currentTrebleDb, 0.0, isLowShelf = false, isHighShelf = true, q = HIGH_SHELF_Q)
            }

            val compDiff = targetCompressor - currentCompressor
            if (abs(compDiff) > 0.01f) {
                val next = currentCompressor + compDiff * blockSmoothStep
                currentCompressor = if (abs(targetCompressor - next) <= 0.01f) {
                    targetCompressor
                } else {
                    fxStillSmoothing = true
                    next
                }
                updateCompressorParams(currentCompressor)
            } else if (currentCompressor != targetCompressor) {
                currentCompressor = targetCompressor
                updateCompressorParams(currentCompressor)
            }

            anyToneActive = fxActive[FX_TONE_LOW] || fxActive[FX_TONE_HIGH]
            anyBmtActive = fxActive[FX_BASS] || fxActive[FX_MIDS] || fxActive[FX_TREBLE]
            anyFxBiquadSmoothing = fxStillSmoothing
        }
    }

    private fun updateBalanceGains(balance: Float) {
        if (abs(balance) < BYPASS_NORM_THRESHOLD) {
            // Strictly unity 1.0f / 1.0f at center
            activeLeftPanGain = 1.0f
            activeRightPanGain = 1.0f
        } else {
            // Normalized constant-power law: sqrt(0.5 * (1 ± b)) * sqrt(2) = sqrt(1 ± b), clamped <= 1.0f
            // so center is strictly 1.0f and hard L/R cleanly attenuates the opposite channel without +3dB clipping.
            val b = balance.toDouble().coerceIn(-1.0, 1.0)
            activeLeftPanGain = min(1.0, sqrt(0.5 * (1.0 - b)) * sqrt(2.0)).toFloat()
            activeRightPanGain = min(1.0, sqrt(0.5 * (1.0 + b)) * sqrt(2.0)).toFloat()
        }
    }

    private fun updateCompressorParams(amount: Float) {
        if (amount < BYPASS_COMP_THRESHOLD) {
            isCompActive = false
            compThresholdDb = 0.0
            compRatio = 1.0
            compMakeupLinear = 1.0f
            compEnvelopeDb = -96.0
        } else {
            isCompActive = true
            val amt = (amount / 10f).coerceIn(0f, 1f).toDouble()
            compThresholdDb = COMP_MAX_THRESHOLD_DB * amt
            compRatio = 1.0 + (COMP_MAX_RATIO - 1.0) * amt
            val makeupDb = (-compThresholdDb * (1.0 - (1.0 / compRatio))) * COMP_MAKEUP_FACTOR
            compMakeupLinear = 10.0.pow(makeupDb / 20.0).toFloat()
        }
    }

    private fun pullSharedConfig(snapImmediately: Boolean) {
        val prevEnabled = eqEnabledLocal
        val prevBypass = effectsBypassLocal
        synchronized(lock) {
            eqEnabledLocal = sharedEqEnabled
            targetPreampDb = sharedTargetPreampDb
            System.arraycopy(sharedTargetBandGainsDb, 0, targetBandGainsDb, 0, BAND_COUNT)
            targetBalance = sharedTargetBalance
            targetTone = sharedTargetTone
            targetBassDb = sharedTargetBassDb
            targetMidsDb = sharedTargetMidsDb
            targetTrebleDb = sharedTargetTrebleDb
            targetCompressor = sharedTargetCompressor
            limitsEnabledLocal = sharedLimitsEnabled
            effectsBypassLocal = sharedEffectsBypass
            monoEnabledLocal = sharedMonoEnabled
            configDirty = false
        }

        if (prevBypass && !effectsBypassLocal && buffersAllocated) {
            // Clear stale Effects delay lines and compressor envelope on re-engage
            for (i in fxZ1.indices) {
                fxZ1[i] = 0.0
                fxZ2[i] = 0.0
            }
            compEnvelopeDb = -96.0
        }

        targetPreampLinear = if (abs(targetPreampDb) < BYPASS_GAIN_THRESHOLD_DB) {
            1.0f
        } else {
            10.0.pow(targetPreampDb.toDouble() / 20.0).toFloat()
        }

        if (snapImmediately || (prevEnabled != eqEnabledLocal && eqEnabledLocal)) {
            if (prevEnabled != eqEnabledLocal) {
                clearDelayStates()
                limiterGain = 1.0f
                compEnvelopeDb = -96.0
            }
            activePreampLinear = targetPreampLinear
            var activeFound = false
            for (i in 0 until BAND_COUNT) {
                currentBandGainsDb[i] = targetBandGainsDb[i]
                computeBandCoefficients(i, currentBandGainsDb[i])
                if (bandActive[i]) activeFound = true
            }
            anyBandActive = activeFound
            anyBandSmoothing = false

            currentBalance = targetBalance
            updateBalanceGains(currentBalance)

            currentTone = targetTone
            computeToneTiltCoefficients(currentTone)

            currentBassDb = targetBassDb
            computeFxShelfOrPeak(FX_BASS, BASS_SHELF_FREQ_HZ, currentBassDb, LOW_SHELF_SLOPE, isLowShelf = true, isHighShelf = false, q = 0.7071)

            currentMidsDb = targetMidsDb
            computeFxShelfOrPeak(FX_MIDS, MIDS_PEAK_FREQ_HZ, currentMidsDb, 0.0, isLowShelf = false, isHighShelf = false, q = MIDS_PEAK_Q)

            currentTrebleDb = targetTrebleDb
            computeFxShelfOrPeak(FX_TREBLE, TREBLE_SHELF_FREQ_HZ, currentTrebleDb, 0.0, isLowShelf = false, isHighShelf = true, q = HIGH_SHELF_Q)

            currentCompressor = targetCompressor
            updateCompressorParams(currentCompressor)

            anyToneActive = fxActive[FX_TONE_LOW] || fxActive[FX_TONE_HIGH]
            anyBmtActive = fxActive[FX_BASS] || fxActive[FX_MIDS] || fxActive[FX_TREBLE]
            anyFxBiquadSmoothing = false
            framesUntilSmoothStep = 0
        } else {
            var bandSmoothNeeded = false
            var bandActiveFound = false
            for (i in 0 until BAND_COUNT) {
                if (abs(targetBandGainsDb[i] - currentBandGainsDb[i]) > SNAP_GAIN_EPSILON_DB) {
                    bandSmoothNeeded = true
                }
                if (bandActive[i] || abs(targetBandGainsDb[i]) >= BYPASS_GAIN_THRESHOLD_DB) {
                    bandActiveFound = true
                }
            }
            anyBandSmoothing = bandSmoothNeeded
            anyBandActive = bandActiveFound

            val fxSmoothNeeded = abs(targetTone - currentTone) > SNAP_NORM_EPSILON ||
                abs(targetBassDb - currentBassDb) > SNAP_GAIN_EPSILON_DB ||
                abs(targetMidsDb - currentMidsDb) > SNAP_GAIN_EPSILON_DB ||
                abs(targetTrebleDb - currentTrebleDb) > SNAP_GAIN_EPSILON_DB ||
                abs(targetCompressor - currentCompressor) > 0.01f
            anyFxBiquadSmoothing = fxSmoothNeeded

            anyToneActive = fxActive[FX_TONE_LOW] || fxActive[FX_TONE_HIGH] || abs(targetTone) >= BYPASS_NORM_THRESHOLD
            anyBmtActive = fxActive[FX_BASS] || fxActive[FX_MIDS] || fxActive[FX_TREBLE] ||
                abs(targetBassDb) >= BYPASS_GAIN_THRESHOLD_DB ||
                abs(targetMidsDb) >= BYPASS_GAIN_THRESHOLD_DB ||
                abs(targetTrebleDb) >= BYPASS_GAIN_THRESHOLD_DB
            if (targetCompressor >= BYPASS_COMP_THRESHOLD) {
                isCompActive = true
            }

            if (bandSmoothNeeded || fxSmoothNeeded) {
                framesUntilSmoothStep = 0
            }
        }
    }

    private fun computeToneTiltCoefficients(tone: Float) {
        if (abs(tone) < BYPASS_NORM_THRESHOLD) {
            clearFxStage(FX_TONE_LOW)
            clearFxStage(FX_TONE_HIGH)
            return
        }
        // Complementary tilt shelves centered at 1.0 kHz:
        // WARM (-1.0) -> +4dB lows / -4dB highs; BRIGHT (+1.0) -> -4dB lows / +4dB highs
        val tiltDb = tone * TONE_TILT_MAX_DB
        computeFxShelfOrPeak(
            stageIndex = FX_TONE_LOW,
            freqHz = TONE_TILT_FREQ_HZ,
            gainDb = -tiltDb,
            slope = TILT_SHELF_SLOPE,
            isLowShelf = true,
            isHighShelf = false,
            q = 0.7071
        )
        computeFxShelfOrPeak(
            stageIndex = FX_TONE_HIGH,
            freqHz = TONE_TILT_FREQ_HZ,
            gainDb = tiltDb,
            slope = TILT_SHELF_SLOPE,
            isLowShelf = false,
            isHighShelf = true,
            q = 0.7071
        )
    }

    private fun computeFxShelfOrPeak(
        stageIndex: Int,
        freqHz: Double,
        gainDb: Float,
        slope: Double,
        isLowShelf: Boolean,
        isHighShelf: Boolean,
        q: Double
    ) {
        if (abs(gainDb) < BYPASS_GAIN_THRESHOLD_DB) {
            clearFxStage(stageIndex)
            return
        }

        fxActive[stageIndex] = true
        val fs = currentSampleRate.coerceAtLeast(8000).toDouble()
        val freq = freqHz.coerceAtMost(fs * NYQUIST_SAFETY_RATIO)
        val aAmp = 10.0.pow(gainDb.toDouble() / 40.0)
        val omega = 2.0 * PI * freq / fs
        val sinW0 = sin(omega)
        val cosW0 = cos(omega)

        var rawB0: Double
        var rawB1: Double
        var rawB2: Double
        val rawA0: Double
        var rawA1: Double
        var rawA2: Double

        when {
            isLowShelf -> {
                val alpha = (sinW0 / 2.0) * sqrt(
                    (aAmp + 1.0 / aAmp) * (1.0 / slope.coerceAtLeast(0.1) - 1.0) + 2.0
                )
                val twoSqrtAAlpha = 2.0 * sqrt(aAmp) * alpha
                rawB0 = aAmp * ((aAmp + 1.0) - (aAmp - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = 2.0 * aAmp * ((aAmp - 1.0) - (aAmp + 1.0) * cosW0)
                rawB2 = aAmp * ((aAmp + 1.0) - (aAmp - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (aAmp + 1.0) + (aAmp - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = -2.0 * ((aAmp - 1.0) + (aAmp + 1.0) * cosW0)
                rawA2 = (aAmp + 1.0) + (aAmp - 1.0) * cosW0 - twoSqrtAAlpha
            }
            isHighShelf -> {
                val alpha = if (slope > 0.0) {
                    (sinW0 / 2.0) * sqrt(
                        (aAmp + 1.0 / aAmp) * (1.0 / slope.coerceAtLeast(0.1) - 1.0) + 2.0
                    )
                } else {
                    sinW0 / (2.0 * q)
                }
                val twoSqrtAAlpha = 2.0 * sqrt(aAmp) * alpha
                rawB0 = aAmp * ((aAmp + 1.0) + (aAmp - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = -2.0 * aAmp * ((aAmp - 1.0) + (aAmp + 1.0) * cosW0)
                rawB2 = aAmp * ((aAmp + 1.0) + (aAmp - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (aAmp + 1.0) - (aAmp - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = 2.0 * ((aAmp - 1.0) - (aAmp + 1.0) * cosW0)
                rawA2 = (aAmp + 1.0) - (aAmp - 1.0) * cosW0 - twoSqrtAAlpha
            }
            else -> {
                val alpha = sinW0 / (2.0 * q)
                rawB0 = 1.0 + alpha * aAmp
                rawB1 = -2.0 * cosW0
                rawB2 = 1.0 - alpha * aAmp
                rawA0 = 1.0 + alpha / aAmp
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha / aAmp
            }
        }

        fxB0[stageIndex] = (rawB0 / rawA0).toFloat()
        fxB1[stageIndex] = (rawB1 / rawA0).toFloat()
        fxB2[stageIndex] = (rawB2 / rawA0).toFloat()
        fxA1[stageIndex] = (rawA1 / rawA0).toFloat()
        fxA2[stageIndex] = (rawA2 / rawA0).toFloat()
    }

    private fun clearFxStage(stageIndex: Int) {
        if (!buffersAllocated) return
        fxActive[stageIndex] = false
        fxB0[stageIndex] = 1f
        fxB1[stageIndex] = 0f
        fxB2[stageIndex] = 0f
        fxA1[stageIndex] = 0f
        fxA2[stageIndex] = 0f
        val base = stageIndex * currentChannelCount
        for (ch in 0 until currentChannelCount) {
            fxZ1[base + ch] = 0.0
            fxZ2[base + ch] = 0.0
        }
    }

    private fun computeBandCoefficients(bandIndex: Int, gainDb: Float) {
        if (!buffersAllocated) return
        if (abs(gainDb) < BYPASS_GAIN_THRESHOLD_DB) {
            bandActive[bandIndex] = false
            b0[bandIndex] = 1f
            b1[bandIndex] = 0f
            b2[bandIndex] = 0f
            a1[bandIndex] = 0f
            a2[bandIndex] = 0f
            val base = bandIndex * currentChannelCount
            for (ch in 0 until currentChannelCount) {
                z1[base + ch] = 0.0
                z2[base + ch] = 0.0
            }
            return
        }

        bandActive[bandIndex] = true
        val fs = currentSampleRate.coerceAtLeast(8000).toDouble()
        val nyquistLimit = fs * NYQUIST_SAFETY_RATIO
        val freq = BAND_FREQUENCIES[bandIndex].toDouble().coerceAtMost(nyquistLimit)

        val aAmp = 10.0.pow(gainDb.toDouble() / 40.0)
        val omega = 2.0 * PI * freq / fs
        val sinW0 = sin(omega)
        val cosW0 = cos(omega)

        var rawB0: Double
        var rawB1: Double
        var rawB2: Double
        val rawA0: Double
        var rawA1: Double
        var rawA2: Double

        when (bandIndex) {
            0 -> {
                val alpha = (sinW0 / 2.0) * sqrt(
                    (aAmp + 1.0 / aAmp) * (1.0 / LOW_SHELF_SLOPE - 1.0) + 2.0
                )
                val twoSqrtAAlpha = 2.0 * sqrt(aAmp) * alpha
                rawB0 = aAmp * ((aAmp + 1.0) - (aAmp - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = 2.0 * aAmp * ((aAmp - 1.0) - (aAmp + 1.0) * cosW0)
                rawB2 = aAmp * ((aAmp + 1.0) - (aAmp - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (aAmp + 1.0) + (aAmp - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = -2.0 * ((aAmp - 1.0) + (aAmp + 1.0) * cosW0)
                rawA2 = (aAmp + 1.0) + (aAmp - 1.0) * cosW0 - twoSqrtAAlpha
            }
            BAND_COUNT - 1 -> {
                val alpha = sinW0 / (2.0 * HIGH_SHELF_Q)
                val twoSqrtAAlpha = 2.0 * sqrt(aAmp) * alpha
                rawB0 = aAmp * ((aAmp + 1.0) + (aAmp - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = -2.0 * aAmp * ((aAmp - 1.0) + (aAmp + 1.0) * cosW0)
                rawB2 = aAmp * ((aAmp + 1.0) + (aAmp - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (aAmp + 1.0) - (aAmp - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = 2.0 * ((aAmp - 1.0) - (aAmp + 1.0) * cosW0)
                rawA2 = (aAmp + 1.0) - (aAmp - 1.0) * cosW0 - twoSqrtAAlpha
            }
            else -> {
                val q = BAND_Q_FACTORS[bandIndex]
                val alpha = sinW0 / (2.0 * q)
                rawB0 = 1.0 + alpha * aAmp
                rawB1 = -2.0 * cosW0
                rawB2 = 1.0 - alpha * aAmp
                rawA0 = 1.0 + alpha / aAmp
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha / aAmp
            }
        }

        b0[bandIndex] = (rawB0 / rawA0).toFloat()
        b1[bandIndex] = (rawB1 / rawA0).toFloat()
        b2[bandIndex] = (rawB2 / rawA0).toFloat()
        a1[bandIndex] = (rawA1 / rawA0).toFloat()
        a2[bandIndex] = (rawA2 / rawA0).toFloat()
    }

    private fun updateTimingConstants(sampleRate: Int) {
        val fs = sampleRate.coerceAtLeast(8000).toDouble()
        val smoothTauSamples = fs * (PARAM_SMOOTH_TIME_MS / 1000.0) / 3.0
        blockSmoothStep = (1.0 - exp(-SMOOTH_BLOCK_FRAMES.toDouble() / smoothTauSamples))
            .toFloat()
            .coerceIn(0.05f, 1.0f)
        sampleSmoothStep = (1.0 - exp(-1.0 / smoothTauSamples))
            .toFloat()
            .coerceIn(0.0001f, 1.0f)

        compAttackCoeff = exp(-1.0 / (fs * (COMP_ATTACK_MS / 1000.0)))
        compReleaseCoeff = exp(-1.0 / (fs * (COMP_RELEASE_MS / 1000.0)))

        limiterAttackCoeff = exp(-1.0 / (fs * (LIMITER_ATTACK_MS / 1000.0))).toFloat()
        limiterReleaseCoeff = exp(-1.0 / (fs * (LIMITER_RELEASE_MS / 1000.0))).toFloat()
        safetyLimiterAttackCoeff = exp(-1.0 / (fs * (SAFETY_LIMITER_ATTACK_MS / 1000.0))).toFloat()
        safetyLimiterReleaseCoeff = exp(-1.0 / (fs * (SAFETY_LIMITER_RELEASE_MS / 1000.0))).toFloat()
    }

    private fun clearDelayStates() {
        for (i in z1.indices) {
            z1[i] = 0.0
            z2[i] = 0.0
        }
        for (i in fxZ1.indices) {
            fxZ1[i] = 0.0
            fxZ2[i] = 0.0
        }
    }

    override fun onFlush() {
        clearDelayStates()
        limiterGain = 1.0f
        compEnvelopeDb = -96.0
        framesUntilSmoothStep = 0
        activePreampLinear = targetPreampLinear
        var activeFound = false
        for (i in 0 until BAND_COUNT) {
            currentBandGainsDb[i] = targetBandGainsDb[i]
            computeBandCoefficients(i, currentBandGainsDb[i])
            if (bandActive[i]) activeFound = true
        }
        anyBandActive = activeFound
        anyBandSmoothing = false

        currentBalance = targetBalance
        updateBalanceGains(currentBalance)

        currentTone = targetTone
        computeToneTiltCoefficients(currentTone)

        currentBassDb = targetBassDb
        computeFxShelfOrPeak(FX_BASS, BASS_SHELF_FREQ_HZ, currentBassDb, LOW_SHELF_SLOPE, isLowShelf = true, isHighShelf = false, q = 0.7071)

        currentMidsDb = targetMidsDb
        computeFxShelfOrPeak(FX_MIDS, MIDS_PEAK_FREQ_HZ, currentMidsDb, 0.0, isLowShelf = false, isHighShelf = false, q = MIDS_PEAK_Q)

        currentTrebleDb = targetTrebleDb
        computeFxShelfOrPeak(FX_TREBLE, TREBLE_SHELF_FREQ_HZ, currentTrebleDb, 0.0, isLowShelf = false, isHighShelf = true, q = HIGH_SHELF_Q)

        currentCompressor = targetCompressor
        updateCompressorParams(currentCompressor)

        anyToneActive = fxActive[FX_TONE_LOW] || fxActive[FX_TONE_HIGH]
        anyBmtActive = fxActive[FX_BASS] || fxActive[FX_MIDS] || fxActive[FX_TREBLE]
        anyFxBiquadSmoothing = false
    }

    override fun onReset() {
        clearDelayStates()
        limiterGain = 1.0f
        compEnvelopeDb = -96.0
        framesUntilSmoothStep = 0
        currentEncoding = C.ENCODING_INVALID
    }
}
