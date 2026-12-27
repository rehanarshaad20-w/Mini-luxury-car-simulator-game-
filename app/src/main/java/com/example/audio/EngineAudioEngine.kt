package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.EngineSoundType
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency procedural PCM synthesizer for authentic luxury supercar audio:
 *  - Multi-harmonic engine note adapting to V8 / V10 / V12 / W16 / Hybrid character
 *  - Turbocharger high-pitched spool whistle
 *  - Filtered tire screech noise during drifting
 *  - Dual-tone luxury horn
 *  - Crisp coin chimes, gearshift pops, collision thuds, and race countdown beeps
 */
class EngineAudioEngine {
    private val sampleRate = 22050
    private var thread: Thread? = null
    @Volatile private var running = false

    @Volatile private var rpmRatio = 0.14f
    @Volatile private var throttle = 0f
    @Volatile private var isDrifting = false
    @Volatile private var isNitro = false
    @Volatile private var hornActive = false
    @Volatile private var soundType = EngineSoundType.I6_HYBRID
    @Volatile private var masterVol = 0.85f
    @Volatile private var engineVol = 0.80f
    @Volatile private var active = false

    // One-shot SFX triggers
    @Volatile private var chimeTimer = 0f
    @Volatile private var chimeFreq = 880f
    @Volatile private var shiftPopTimer = 0f
    @Volatile private var hitTimer = 0f
    @Volatile private var hitStrength = 0f
    @Volatile private var beepTimer = 0f
    @Volatile private var beepFreq = 520f

    fun updateState(
        rpmRatio: Float,
        throttle: Float,
        isDrifting: Boolean,
        isNitro: Boolean,
        hornActive: Boolean,
        soundType: EngineSoundType,
        masterVolume: Float,
        engineVolume: Float,
        isPlaying: Boolean
    ) {
        this.rpmRatio = rpmRatio.coerceIn(0.1f, 1.0f)
        this.throttle = throttle.coerceIn(0f, 1f)
        this.isDrifting = isDrifting
        this.isNitro = isNitro
        this.hornActive = hornActive
        this.soundType = soundType
        this.masterVol = masterVolume.coerceIn(0f, 1f)
        this.engineVol = engineVolume.coerceIn(0f, 1f)
        this.active = isPlaying
    }

    fun playCoinChime() {
        chimeFreq = 1046f
        chimeTimer = 0.18f
    }

    fun playGearShiftPop() {
        shiftPopTimer = 0.08f
    }

    fun playCollision(intensity: Float) {
        hitStrength = intensity.coerceIn(0.2f, 1f)
        hitTimer = 0.16f
    }

    fun playCountdownBeep(isGo: Boolean) {
        beepFreq = if (isGo) 980f else 480f
        beepTimer = if (isGo) 0.28f else 0.14f
    }

    fun start() {
        if (running) return
        running = true
        thread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                running = false
                return@Thread
            }

            try {
                track.play()
                val chunk = ShortArray(512)
                var phase1 = 0.0
                var phase2 = 0.0
                var phase3 = 0.0
                var turboPhase = 0.0
                var hornPhaseA = 0.0
                var hornPhaseB = 0.0
                var chimePhase = 0.0
                var beepPhase = 0.0
                var smoothRpm = 0.14f
                var lastNoise = 0f
                val rand = Random(42)
                val dt = 1f / sampleRate

                while (running) {
                    val mVol = masterVol
                    val eVol = engineVol
                    val playing = active
                    val type = soundType
                    val targetRpm = rpmRatio
                    val thr = throttle
                    val drift = isDrifting
                    val nitro = isNitro
                    val horn = hornActive

                    for (i in chunk.indices) {
                        smoothRpm += (targetRpm - smoothRpm) * 0.0028f
                        var sample = 0f

                        if (playing && mVol > 0.01f && eVol > 0.01f) {
                            val freq = type.baseHz * (0.9f + smoothRpm * 3.15f)
                            val inc = (2.0 * PI * freq) / sampleRate
                            phase1 += inc
                            phase2 += inc * 2.0
                            phase3 += inc * 3.01 // Slight detuned growl!
                            if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                            if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI
                            if (phase3 > 2.0 * PI) phase3 -= 2.0 * PI

                            val hMix = type.harmonicMix
                            val loadGain = 0.45f + thr * 0.45f + smoothRpm * 0.15f
                            var eng = (
                                sin(phase1).toFloat() * 0.48f +
                                sin(phase2).toFloat() * 0.34f * hMix +
                                sin(phase3).toFloat() * 0.22f * hMix
                            )
                            // Soft luxury exhaust saturation
                            eng = (eng * (1.2f + thr * 0.8f)).coerceIn(-1f, 1f) * loadGain * 0.34f

                            // Turbo whistle & nitro jet rush
                            val tFreq = 1800.0 + smoothRpm * 2400.0 + (if (nitro) 900.0 else 0.0)
                            turboPhase += (2.0 * PI * tFreq) / sampleRate
                            if (turboPhase > 2.0 * PI) turboPhase -= 2.0 * PI
                            val turboAmt = type.turboWhistle * (smoothRpm * smoothRpm) * (0.04f + if (nitro) 0.09f else 0f)
                            eng += sin(turboPhase).toFloat() * turboAmt

                            if (nitro) {
                                val rawN = rand.nextFloat() * 2f - 1f
                                lastNoise = lastNoise * 0.72f + rawN * 0.28f
                                eng += lastNoise * 0.16f
                            }

                            sample += eng * eVol
                        }

                        // Tire screech during drift
                        if (playing && drift) {
                            val rawN = rand.nextFloat() * 2f - 1f
                            val band = rawN - lastNoise
                            lastNoise = rawN * 0.6f + lastNoise * 0.4f
                            sample += band * 0.11f
                        }

                        // Luxury dual-tone horn (F4 + A4 chord)
                        if (horn) {
                            hornPhaseA += (2.0 * PI * 349.23) / sampleRate
                            hornPhaseB += (2.0 * PI * 440.0) / sampleRate
                            sample += ((sin(hornPhaseA) + sin(hornPhaseB)) * 0.16).toFloat()
                        }

                        // Gearshift exhaust pop
                        if (shiftPopTimer > 0f) {
                            shiftPopTimer -= dt
                            sample += (rand.nextFloat() * 2f - 1f) * 0.22f * (shiftPopTimer / 0.08f)
                        }

                        // Collision thud
                        if (hitTimer > 0f) {
                            hitTimer -= dt
                            sample += (rand.nextFloat() * 2f - 1f) * 0.34f * hitStrength * (hitTimer / 0.16f)
                        }

                        // Coin chime
                        if (chimeTimer > 0f) {
                            chimeTimer -= dt
                            val f = if (chimeTimer < 0.09f) chimeFreq * 1.25 else chimeFreq.toDouble()
                            chimePhase += (2.0 * PI * f) / sampleRate
                            sample += sin(chimePhase).toFloat() * 0.24f * (chimeTimer / 0.18f)
                        }

                        // Race countdown beep
                        if (beepTimer > 0f) {
                            beepTimer -= dt
                            beepPhase += (2.0 * PI * beepFreq) / sampleRate
                            sample += sin(beepPhase).toFloat() * 0.24f * (beepTimer / 0.28f).coerceAtMost(1f)
                        }

                        val finalVal = (sample * mVol).coerceIn(-0.98f, 0.98f)
                        chunk[i] = (finalVal * 32767f).toInt().toShort()
                    }
                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Throwable) {
                // Swallow unexpected audio teardown errors cleanly
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }, "LuxuryEngineAudio").apply {
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    fun release() {
        running = false
        thread?.let {
            runCatching { it.join(350) }
        }
        thread = null
    }
}
