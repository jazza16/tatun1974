package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pola akustik sirine darurat kebencanaan (InaTEWS / BNPB / Civil Defense).
 */
enum class EmergencySirenPattern {
    /** Sirine bahaya / tsunami naik-turun (wail sweep 420 Hz -> 1.280 Hz -> 420 Hz) dengan harmonik horn penuh. */
    CIVIL_DEFENSE_WAIL,

    /** Sirine evakuasi mendesak berirama cepat (yelp sweep 580 Hz <-> 1.420 Hz). */
    EMERGENCY_YELP,

    /** Sirine dua nada tegas (hi-lo 660 Hz / 990 Hz) berharmonik penuh. */
    EMERGENCY_HI_LO
}

/**
 * Pemutar nada darurat & synthesizer sirine kebencanaan berbasis PCM [AudioTrack].
 *
 * Menggantikan [android.media.ToneGenerator] yang sering mengalami native deadlock
 * (`E/ToneGenerator: --- Stop timed out`) atau kebocoran handle audio saat dipanggil
 * berulang kali pada siklus alarm maupun saat dilepas dari main thread.
 */
object EmergencyTonePlayer {
    private const val TAG = "EmergencyTonePlayer"
    private const val SAMPLE_RATE = 22_050

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    private val playGeneration = AtomicLong(0L)

    /**
     * Memutar satu pulsa nada darurat (single/dual-tone) secara non-blocking pada background thread.
     * Otomatis membatalkan dan melepas nada sebelumnya agar tidak pernah terjadi kebocoran AudioTrack.
     */
    fun playToneAsync(
        freqHz1: Double = 880.0,
        freqHz2: Double = 1100.0,
        durationMs: Int = 750,
        usage: Int = AudioAttributes.USAGE_ALARM,
        volume: Float = 0.85f
    ) {
        val job = scope.launch {
            playToneSuspend(
                freqHz1 = freqHz1,
                freqHz2 = freqHz2,
                durationMs = durationMs,
                usage = usage,
                volume = volume
            )
        }
        synchronized(lock) {
            activeJob?.cancel()
            activeJob = job
        }
    }

    /**
     * Mensintesis 1 siklus gelombang PCM 16-bit mono sirine darurat autentik
     * dengan integrasi fase kontinu (bebas klik/pop) dan harmonik horn penuh agar
     * terdengar lantang serta tegas layaknya sirine peringatan dini bencana.
     */
    fun synthesizeEmergencySirenCyclePcm(
        pattern: EmergencySirenPattern = EmergencySirenPattern.CIVIL_DEFENSE_WAIL,
        cycleDurationMs: Int = when (pattern) {
            EmergencySirenPattern.CIVIL_DEFENSE_WAIL -> 3_400
            EmergencySirenPattern.EMERGENCY_YELP -> 1_650
            EmergencySirenPattern.EMERGENCY_HI_LO -> 1_600
        },
        volume: Float = 0.95f
    ): ShortArray {
        val clampedDurationMs = cycleDurationMs.coerceIn(600, 6_000)
        val numSamples = ((SAMPLE_RATE.toLong() * clampedDurationMs) / 1_000L).toInt().coerceAtLeast(1)
        val pcm = ShortArray(numSamples)
        val fadeInSamples = min(numSamples / 12, (SAMPLE_RATE * 0.020).toInt()).coerceAtLeast(1)
        val fadeOutSamples = min(numSamples / 12, (SAMPLE_RATE * 0.025).toInt()).coerceAtLeast(1)
        val amp = (Short.MAX_VALUE * volume.coerceIn(0.10f, 0.98f)).toDouble()

        var phaseMain = 0.0
        var phaseRotor2 = 0.0

        for (i in 0 until numSamples) {
            val u = i.toDouble() / numSamples.toDouble()
            val t = i.toDouble() / SAMPLE_RATE.toDouble()

            val instantFreq = when (pattern) {
                EmergencySirenPattern.CIVIL_DEFENSE_WAIL -> {
                    // Naik halus S-curve (0.00..0.52), puncak intens bergetar (0.52..0.64), turun dramatis (0.64..1.00)
                    val baseLow = 420.0
                    val baseHigh = 1_280.0
                    when {
                        u < 0.52 -> {
                            val progress = u / 0.52
                            val curve = 0.5 * (1.0 - cos(PI * progress))
                            baseLow + (baseHigh - baseLow) * curve
                        }
                        u < 0.64 -> {
                            baseHigh + 20.0 * sin(2.0 * PI * 6.5 * t)
                        }
                        else -> {
                            val progress = (u - 0.64) / 0.36
                            val curve = 0.5 * (1.0 + cos(PI * progress))
                            baseLow + (baseHigh - baseLow) * curve
                        }
                    }
                }

                EmergencySirenPattern.EMERGENCY_YELP -> {
                    // 3 sapuan darurat cepat per siklus (580 Hz <-> 1.420 Hz)
                    val sweepPhase = (u * 3.0) % 1.0
                    val curve = 0.5 * (1.0 - cos(2.0 * PI * sweepPhase))
                    580.0 + (1_420.0 - 580.0) * curve
                }

                EmergencySirenPattern.EMERGENCY_HI_LO -> {
                    // 2 siklus Hi-Lo horn resmi (990 Hz / 660 Hz)
                    val step = ((u * 4.0).toInt()) % 2
                    if (step == 0) 990.0 else 660.0
                }
            }

            phaseMain += (2.0 * PI * instantFreq) / SAMPLE_RATE.toDouble()
            // Detune ringan 0.7% menciptakan efek resonansi dual-rotor khas sirine darurat luar ruang
            phaseRotor2 += (2.0 * PI * (instantFreq * 1.007)) / SAMPLE_RATE.toDouble()
            if (phaseMain > 2.0 * PI * 1_000.0) phaseMain -= 2.0 * PI * 1_000.0
            if (phaseRotor2 > 2.0 * PI * 1_000.0) phaseRotor2 -= 2.0 * PI * 1_000.0

            // Timbre horn sirine penuh (fundamental + harmonik 2..5 + dual-rotor) + soft saturation tanh
            val rawWave = sin(phaseMain) +
                0.48 * sin(2.0 * phaseMain) +
                0.30 * sin(3.0 * phaseMain) +
                0.16 * sin(4.0 * phaseMain) +
                0.08 * sin(5.0 * phaseMain) +
                0.24 * sin(phaseRotor2)
            val shapedWave = tanh(1.45 * (rawWave / 1.95))

            val env = when {
                i < fadeInSamples -> i.toDouble() / fadeInSamples.toDouble()
                i >= numSamples - fadeOutSamples -> (numSamples - 1 - i).toDouble() / fadeOutSamples.toDouble()
                else -> 1.0
            }.coerceIn(0.0, 1.0)

            pcm[i] = (shapedWave * env * amp)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        return pcm
    }

    /**
     * Memutar siklus sirine darurat autentik berbasis PCM [AudioTrack.MODE_STREAM] secara suspend.
     *
     * Menggunakan streaming potongan kecil (~90 ms) agar suara segera berbunyi dan berhenti
     * seketika saat pengguna menekan "Hentikan Tes Sirene", serta otomatis memilih stream
     * audio yang aktif (`USAGE_MEDIA` default untuk tes interaktif, atau fallback ke `USAGE_MEDIA`
     * apabila `USAGE_ALARM` sedang disetel 0/senyap).
     */
    suspend fun playEmergencySirenCycleSuspend(
        context: Context? = null,
        pattern: EmergencySirenPattern = EmergencySirenPattern.CIVIL_DEFENSE_WAIL,
        cycles: Int = 1,
        usage: Int = AudioAttributes.USAGE_MEDIA,
        volume: Float = 0.95f
    ) = withContext(Dispatchers.IO) {
        val safeCycles = cycles.coerceIn(1, 10)
        val pcm = synthesizeEmergencySirenCyclePcm(pattern = pattern, volume = volume)
        val effectiveUsage = resolveAudibleUsage(context = context, preferredUsage = usage)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(effectiveUsage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val audioManager = context?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val focusRequest = requestTransientAudioFocus(audioManager, audioAttributes)

        val myGeneration = playGeneration.incrementAndGet()
        var track: AudioTrack? = null
        try {
            stopCurrentTrackPlaybackLocked()
            val minBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4_096)
            val streamBufferBytes = maxOf(minBuffer * 2, 8_192)
            val audioFormat = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val builtTrack = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(audioFormat)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(streamBufferBytes)
                .build()

            if (builtTrack.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { builtTrack.release() }
                return@withContext
            }

            track = builtTrack
            synchronized(lock) {
                activeTrack = builtTrack
            }

            builtTrack.play()
            val chunkSize = 1_024
            repeat(safeCycles) {
                var offset = 0
                while (offset < pcm.size && isActive && playGeneration.get() == myGeneration) {
                    val count = min(chunkSize, pcm.size - offset)
                    val written = builtTrack.write(pcm, offset, count, AudioTrack.WRITE_BLOCKING)
                    if (written <= 0) break
                    offset += written
                }
            }
            if (isActive && playGeneration.get() == myGeneration) {
                delay(100L)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.d(TAG, "AudioTrack sirine darurat tidak tersedia pada lingkungan ini: ${t.message}")
        } finally {
            releaseTrackSafely(track)
            abandonTransientAudioFocus(audioManager, focusRequest)
        }
    }

    /**
     * Memicu getaran ritmis darurat singkat yang menyertai sirine (aman pada semua API Android).
     */
    fun triggerEmergencySirenVibration(context: Context?) {
        val appContext = context?.applicationContext ?: return
        runCatching {
            val vibrator = resolveVibrator(appContext) ?: return
            if (!vibrator.hasVibrator()) return
            val pattern = longArrayOf(0L, 450L, 180L, 450L, 180L, 650L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitudes = intArrayOf(0, 220, 0, 220, 0, 255)
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }

    /**
     * Menghentikan getaran darurat segera saat tombol hentikan ditekan.
     */
    fun stopEmergencySirenVibration(context: Context?) {
        val appContext = context?.applicationContext ?: return
        runCatching {
            resolveVibrator(appContext)?.cancel()
        }
    }

    /**
     * Memutar satu pulsa nada darurat berbasis PCM [AudioTrack.MODE_STATIC] secara suspend pada [Dispatchers.IO].
     */
    suspend fun playToneSuspend(
        freqHz1: Double = 880.0,
        freqHz2: Double = 0.0,
        durationMs: Int = 400,
        usage: Int = AudioAttributes.USAGE_ALARM,
        volume: Float = 0.85f
    ) = withContext(Dispatchers.IO) {
        val clampedDurationMs = durationMs.coerceIn(80, 2_500)
        val numSamples = ((SAMPLE_RATE.toLong() * clampedDurationMs) / 1_000L).toInt().coerceAtLeast(1)
        val pcm = ShortArray(numSamples)
        val fadeSamples = min(numSamples / 10, (SAMPLE_RATE * 0.012).toInt()).coerceAtLeast(1)
        val amp = (Short.MAX_VALUE * volume.coerceIn(0.05f, 0.95f)).toDouble()
        val hasSecondFreq = freqHz2 > 0.0

        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val wave = if (hasSecondFreq) {
                0.5 * (sin(2.0 * PI * freqHz1 * t) + sin(2.0 * PI * freqHz2 * t))
            } else {
                sin(2.0 * PI * freqHz1 * t)
            }
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples.toDouble()
                i >= numSamples - fadeSamples -> (numSamples - 1 - i).toDouble() / fadeSamples.toDouble()
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            pcm[i] = (wave * env * amp).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        var track: AudioTrack? = null
        try {
            releaseCurrentTrackLocked()
            val bufferBytes = pcm.size * 2
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val audioFormat = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val builtTrack = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(audioFormat)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            if (builtTrack.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { builtTrack.release() }
                return@withContext
            }

            track = builtTrack
            synchronized(lock) {
                activeTrack = builtTrack
            }

            builtTrack.write(pcm, 0, pcm.size)
            builtTrack.play()
            delay(clampedDurationMs.toLong() + 40L)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.d(TAG, "AudioTrack darurat tidak tersedia pada lingkungan ini: ${t.message}")
        } finally {
            releaseTrackSafely(track)
        }
    }

    /**
     * Menghentikan nada darurat yang sedang diputar dan melepas resource AudioTrack segera.
     */
    fun stop() {
        playGeneration.incrementAndGet()
        synchronized(lock) {
            activeJob?.cancel()
            activeJob = null
        }
        stopCurrentTrackPlaybackLocked()
    }

    private fun resolveAudibleUsage(context: Context?, preferredUsage: Int): Int {
        if (preferredUsage != AudioAttributes.USAGE_ALARM || context == null) {
            return preferredUsage
        }
        return runCatching {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return@runCatching preferredUsage
            val alarmVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val mediaVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (alarmVol <= 0 && mediaVol > 0) AudioAttributes.USAGE_MEDIA else preferredUsage
        }.getOrDefault(preferredUsage)
    }

    private fun requestTransientAudioFocus(
        audioManager: AudioManager?,
        audioAttributes: AudioAttributes
    ): AudioFocusRequest? {
        if (audioManager == null) return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(audioAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioManager.requestAudioFocus(request)
                request
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
                null
            }
        }.getOrNull()
    }

    private fun abandonTransientAudioFocus(
        audioManager: AudioManager?,
        focusRequest: AudioFocusRequest?
    ) {
        if (audioManager == null) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager.abandonAudioFocusRequest(focusRequest)
            }
        }
    }

    private fun resolveVibrator(appContext: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun stopCurrentTrackPlaybackLocked() {
        val current = synchronized(lock) { activeTrack } ?: return
        try {
            if (current.playState == AudioTrack.PLAYSTATE_PLAYING) {
                current.pause()
            }
        } catch (_: Throwable) {
        }
        try {
            current.flush()
        } catch (_: Throwable) {
        }
        try {
            current.stop()
        } catch (_: Throwable) {
        }
    }

    private fun releaseCurrentTrackLocked() {
        val old = synchronized(lock) {
            val current = activeTrack
            activeTrack = null
            current
        }
        releaseTrackSafely(old)
    }

    private fun releaseTrackSafely(track: AudioTrack?) {
        if (track == null) return
        synchronized(lock) {
            if (activeTrack === track) {
                activeTrack = null
            }
        }
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
            }
        } catch (_: Throwable) {
        }
        try {
            track.flush()
        } catch (_: Throwable) {
        }
        try {
            track.stop()
        } catch (_: Throwable) {
        }
        try {
            track.release()
        } catch (_: Throwable) {
        }
    }
}
