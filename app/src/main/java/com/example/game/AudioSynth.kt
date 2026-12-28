package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * AudioSynth — Real-time procedural PCM audio engine using AudioTrack.
 * Generates zero-asset dynamic engine RPM pitch, turbo nitro roar,
 * near-miss whoosh, rival knockdown crash, drift tire screech,
 * pickup chimes, mission complete fanfare, and UI clicks.
 */
class AudioSynth {

    private val sampleRate = 22050
    private val bufferSamples = 512

    @Volatile private var running = false
    @Volatile private var muted = false
    @Volatile private var engineActive = false
    @Volatile private var rpmNormalized = 0.2f // 0..1
    @Volatile private var nitroActive = false
    @Volatile private var drifting = false
    @Volatile private var slowMoScale = 1f

    // One-shot effect timers/phases
    @Volatile private var whooshTimer = 0f
    @Volatile private var crashTimer = 0f
    @Volatile private var pickupTimer = 0f
    @Volatile private var fanfareTimer = 0f
    @Volatile private var clickTimer = 0f
    @Volatile private var sirenActive = false

    private var worker: Thread? = null
    private var track: AudioTrack? = null

    fun setMuted(value: Boolean) {
        muted = value
    }

    fun updateDrivingState(
        active: Boolean,
        rpm01: Float,
        nitro: Boolean,
        drift: Boolean,
        policeSiren: Boolean,
        timeScale: Float
    ) {
        engineActive = active
        rpmNormalized = rpm01.coerceIn(0f, 1.25f)
        nitroActive = nitro
        drifting = drift
        sirenActive = policeSiren
        slowMoScale = timeScale.coerceIn(0.25f, 1f)
    }

    fun playNearMiss() {
        whooshTimer = 0.34f
    }

    fun playCrash() {
        crashTimer = 0.65f
    }

    fun playPickup() {
        pickupTimer = 0.24f
    }

    fun playMissionComplete() {
        fanfareTimer = 0.72f
    }

    fun playClick() {
        clickTimer = 0.06f
    }

    fun start() {
        if (running) return
        running = true
        worker = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferSamples * 4)

            val audioTrack = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            } catch (_: Throwable) {
                running = false
                return@Thread
            }

            track = audioTrack
            try {
                audioTrack.play()
            } catch (_: Throwable) {
                running = false
                audioTrack.release()
                return@Thread
            }

            val pcm = ShortArray(bufferSamples)
            val dt = 1f / sampleRate
            var phase1 = 0.0
            var phase2 = 0.0
            var subPhase = 0.0
            var sirenPhase = 0.0
            var sirenLfo = 0.0
            var noiseFilter = 0f
            val twoPi = 2.0 * PI

            while (running) {
                if (muted) {
                    pcm.fill(0)
                    try {
                        audioTrack.write(pcm, 0, pcm.size)
                    } catch (_: Throwable) {
                        break
                    }
                    continue
                }

                val scale = slowMoScale
                val rpm = rpmNormalized

                for (i in 0 until bufferSamples) {
                    var sample = 0f

                    // --- Dynamic Super-Car Engine Synth ---
                    if (engineActive) {
                        val baseFreq = (58.0 + rpm * 155.0 + if (nitroActive) 34.0 else 0.0) * scale
                        phase1 += twoPi * baseFreq * dt
                        phase2 += twoPi * (baseFreq * 1.995) * dt
                        subPhase += twoPi * (baseFreq * 0.5) * dt
                        if (phase1 > twoPi) phase1 -= twoPi
                        if (phase2 > twoPi) phase2 -= twoPi
                        if (subPhase > twoPi) subPhase -= twoPi

                        // Warm saw/triangle blend for aggressive V10/V12 rasp
                        val osc1 = sin(phase1).toFloat()
                        val osc2 = ((phase2 / twoPi) * 2.0 - 1.0).toFloat() * 0.42f
                        val sub = sin(subPhase).toFloat() * 0.48f
                        val engineSample = (osc1 * 0.55f + osc2 + sub) * (0.14f + rpm * 0.08f)
                        sample += engineSample
                    }

                    // --- Turbo Nitro Jet Roar ---
                    if (engineActive && nitroActive) {
                        val white = (Random.nextFloat() * 2f - 1f)
                        noiseFilter = noiseFilter * 0.82f + white * 0.18f
                        sample += noiseFilter * 0.34f
                    }

                    // --- Drift Tire Screech ---
                    if (engineActive && drifting) {
                        val white = (Random.nextFloat() * 2f - 1f)
                        val screech = white * sin(phase2 * 4.2).toFloat()
                        sample += screech * 0.09f
                    }

                    // --- Distant Police Siren ---
                    if (engineActive && sirenActive) {
                        sirenLfo += twoPi * 1.65 * dt * scale
                        if (sirenLfo > twoPi) sirenLfo -= twoPi
                        val sirenFreq = 640.0 + sin(sirenLfo) * 210.0
                        sirenPhase += twoPi * sirenFreq * dt * scale
                        if (sirenPhase > twoPi) sirenPhase -= twoPi
                        sample += sin(sirenPhase).toFloat() * 0.032f
                    }

                    // --- Near-Miss Whoosh ---
                    if (whooshTimer > 0f) {
                        val env = (whooshTimer / 0.34f)
                        val white = (Random.nextFloat() * 2f - 1f)
                        noiseFilter = noiseFilter * 0.7f + white * 0.3f
                        sample += noiseFilter * env * 0.42f * sin((1f - env) * PI).toFloat()
                        whooshTimer = (whooshTimer - dt).coerceAtLeast(0f)
                    }

                    // --- Takedown / Collision Crash ---
                    if (crashTimer > 0f) {
                        val env = (crashTimer / 0.65f)
                        val white = (Random.nextFloat() * 2f - 1f)
                        val thump = sin(crashTimer * 180.0).toFloat() * env
                        sample += (white * 0.55f + thump * 0.45f) * env * 0.55f
                        crashTimer = (crashTimer - dt).coerceAtLeast(0f)
                    }

                    // --- Pickup Chime ---
                    if (pickupTimer > 0f) {
                        val env = (pickupTimer / 0.24f)
                        val freq = if (pickupTimer > 0.12f) 660f else 990f
                        sample += sin((0.24f - pickupTimer) * freq * twoPi).toFloat() * env * 0.22f
                        pickupTimer = (pickupTimer - dt).coerceAtLeast(0f)
                    }

                    // --- Mission Complete Fanfare ---
                    if (fanfareTimer > 0f) {
                        val elapsed = 0.72f - fanfareTimer
                        val freq = when {
                            elapsed < 0.14f -> 523.25f // C5
                            elapsed < 0.28f -> 659.25f // E5
                            elapsed < 0.42f -> 783.99f // G5
                            else -> 1046.50f           // C6
                        }
                        val env = (fanfareTimer / 0.72f).coerceIn(0f, 1f)
                        sample += sin(elapsed * freq * twoPi).toFloat() * env * 0.24f
                        fanfareTimer = (fanfareTimer - dt).coerceAtLeast(0f)
                    }

                    // --- Crisp UI Click ---
                    if (clickTimer > 0f) {
                        val env = (clickTimer / 0.06f)
                        sample += sin((0.06f - clickTimer) * 1400f * twoPi).toFloat() * env * 0.18f
                        clickTimer = (clickTimer - dt).coerceAtLeast(0f)
                    }

                    // Soft clip limiter
                    val clamped = sample.coerceIn(-0.95f, 0.95f)
                    val s = if (abs(clamped) < 0.0002f) 0 else (clamped * 32767f).toInt()
                    pcm[i] = s.toShort()
                }

                try {
                    audioTrack.write(pcm, 0, pcm.size)
                } catch (_: Throwable) {
                    break
                }
            }

            try {
                audioTrack.stop()
                audioTrack.release()
            } catch (_: Throwable) {
                // ignore teardown exceptions
            }
            track = null
        }, "AudioSynthThread").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        worker?.interrupt()
        worker = null
    }
}
