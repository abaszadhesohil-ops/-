package com.vazhehchin.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import com.vazhehchin.game.domain.HolidayMusicTheme
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight global SFX bridge so every button/control in Compose can trigger crisp
 * wooden-gold tactile tap sounds automatically without threading callbacks everywhere.
 */
object GameAudioFeedback {
    @Volatile
    private var engineRef: GameSoundEngine? = null

    internal fun attach(engine: GameSoundEngine) {
        engineRef = engine
    }

    internal fun detach(engine: GameSoundEngine) {
        if (engineRef === engine) engineRef = null
    }

    fun playTap() {
        engineRef?.playButtonClick()
    }

    fun playSoftTap() {
        engineRef?.playSoftPop()
    }
}

/**
 * Low-latency, zero-jank Persian audio engine:
 * - SoundPool backed by compact cached PCM WAV files (zero GC/thread stalls on taps).
 * - Single reusable static looping AudioTrack playing a lush ~25.6-second seamless
 *   crossfaded Iranian modal melody (warm santoor plucks + ney-like flute pad +
 *   soft rhythmic pulse) in 4 holiday-aware Dastgah-inspired modes.
 * - Distinct tactile SFX for every button, combo streaks, wisdom scroll unfurl,
 *   spinning wheel tick/stop, level transition, chest sparkle, and signature whistle.
 */
class GameSoundEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    @Volatile
    private var soundEnabled = true

    @Volatile
    private var musicEnabled = true

    @Volatile
    private var released = false

    @Volatile
    private var sfxInitialized = false

    @Volatile
    private var currentMusicTheme: HolidayMusicTheme = HolidayMusicTheme.CLASSIC

    @Volatile
    private var musicTrack: AudioTrack? = null

    private var soundPool: SoundPool? = null
    private val sfxIds = mutableMapOf<String, Int>()
    private val letterNoteIds = IntArray(8)

    init {
        GameAudioFeedback.attach(this)
    }

    suspend fun warmUp() = withContext(Dispatchers.IO) {
        if (released || sfxInitialized) return@withContext
        runCatching { initSoundPool() }
        sfxInitialized = true
    }

    private fun initSoundPool() {
        if (released || soundPool != null) return
        val pool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        soundPool = pool

        val dir = File(context.cacheDir, "sfx_v3").apply { mkdirs() }

        // Ascending Persian-flavored scale notes (warm plucked santoor timbre)
        val scaleNotes = doubleArrayOf(392.0, 440.0, 466.16, 523.25, 587.33, 659.25, 739.99, 783.99)
        scaleNotes.forEachIndexed { idx, freq ->
            val file = writeWavIfMissing(dir, "plk_$idx.wav") { synthesizePluck(freq, 0.14, 0.28) }
            letterNoteIds[idx] = pool.load(file.absolutePath, 1)
        }

        // Tactile warm wooden-gold button tap
        sfxIds["click"] = pool.load(
            writeWavIfMissing(dir, "click.wav") { synthesizeButtonTap() }.absolutePath, 1
        )
        // Soft delicate pop for compact corner pills & toggles
        sfxIds["soft_pop"] = pool.load(
            writeWavIfMissing(dir, "soft_pop.wav") { synthesizePluck(587.33, 0.055, 0.14) }.absolutePath, 1
        )
        sfxIds["correct"] = pool.load(
            writeWavIfMissing(dir, "correct.wav") {
                synthesizeArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), 0.072, 0.28, shimmer = true)
            }.absolutePath, 1
        )
        sfxIds["combo"] = pool.load(
            writeWavIfMissing(dir, "combo.wav") {
                synthesizeArpeggio(doubleArrayOf(659.25, 783.99, 987.77, 1318.51, 1567.98), 0.058, 0.28, shimmer = true)
            }.absolutePath, 1
        )
        sfxIds["bonus"] = pool.load(
            writeWavIfMissing(dir, "bonus.wav") {
                synthesizeArpeggio(doubleArrayOf(587.33, 739.99, 880.0, 1174.66), 0.068, 0.26, shimmer = true)
            }.absolutePath, 1
        )
        sfxIds["wrong"] = pool.load(
            writeWavIfMissing(dir, "wrong.wav") {
                synthesizeSoftKnock(doubleArrayOf(196.0, 164.81), 0.095, 0.18)
            }.absolutePath, 1
        )
        sfxIds["coin"] = pool.load(
            writeWavIfMissing(dir, "coin.wav") {
                synthesizeArpeggio(doubleArrayOf(987.77, 1318.51), 0.065, 0.22, shimmer = true)
            }.absolutePath, 1
        )
        sfxIds["level_done"] = pool.load(
            writeWavIfMissing(dir, "level_done.wav") {
                synthesizeArpeggio(doubleArrayOf(392.0, 523.25, 659.25, 783.99, 1046.5, 1318.51), 0.09, 0.30, shimmer = true)
            }.absolutePath, 1
        )
        sfxIds["chest"] = pool.load(
            writeWavIfMissing(dir, "chest.wav") { synthesizeChestOpen() }.absolutePath, 1
        )
        sfxIds["scroll"] = pool.load(
            writeWavIfMissing(dir, "scroll.wav") { synthesizeScrollUnfurl() }.absolutePath, 1
        )
        sfxIds["achieve"] = pool.load(
            writeWavIfMissing(dir, "achieve.wav") {
                synthesizeArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), 0.09, 0.28, shimmer = true)
            }.absolutePath, 1
        )
        sfxIds["transition"] = pool.load(
            writeWavIfMissing(dir, "transition.wav") { synthesizeSoftWhoosh() }.absolutePath, 1
        )
        sfxIds["wheel_tick"] = pool.load(
            writeWavIfMissing(dir, "wheel_tick.wav") { synthesizeWoodTick() }.absolutePath, 1
        )
        sfxIds["wheel_stop"] = pool.load(
            writeWavIfMissing(dir, "wheel_stop.wav") {
                synthesizeArpeggio(doubleArrayOf(659.25, 987.77, 1318.51), 0.08, 0.28, shimmer = true)
            }.absolutePath, 1
        )
        sfxIds["whistle"] = pool.load(
            writeWavIfMissing(dir, "whistle.wav") { synthesizeSpecialWhistle() }.absolutePath, 1
        )
    }

    fun updateSettings(sound: Boolean, music: Boolean) {
        soundEnabled = sound
        if (musicEnabled != music) {
            musicEnabled = music
            if (musicEnabled) startMusicIfNeeded() else pauseMusic()
        }
    }

    fun updateMusicTheme(theme: HolidayMusicTheme) {
        if (currentMusicTheme == theme) return
        currentMusicTheme = theme
        if (released) return
        scope.launch {
            runCatching {
                musicTrack?.stop()
                musicTrack?.release()
                musicTrack = null
                if (musicEnabled) ensureAndPlayMusic()
            }
        }
    }

    fun startMusicIfNeeded() {
        if (!musicEnabled || released) return
        scope.launch {
            runCatching { ensureAndPlayMusic() }
        }
    }

    fun stopMusic() {
        pauseMusic()
    }

    private fun ensureAndPlayMusic() {
        if (!musicEnabled || released) return
        val existing = musicTrack
        if (existing != null && existing.state == AudioTrack.STATE_INITIALIZED) {
            if (existing.playState != AudioTrack.PLAYSTATE_PLAYING) {
                existing.play()
            }
            return
        }
        val pcm = synthesizePersianEndlessLoop(currentMusicTheme)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        // Infinite seamless loop (-1)
        track.setLoopPoints(0, pcm.size, -1)
        musicTrack = track
        if (musicEnabled && !released) {
            track.play()
        }
    }

    private fun pauseMusic() {
        runCatching {
            val t = musicTrack
            if (t != null && t.state == AudioTrack.STATE_INITIALIZED && t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                t.pause()
            }
        }
    }

    fun playLetterSelect(index: Int = 0) {
        if (!soundEnabled) return
        val id = letterNoteIds[index.coerceAtLeast(0) % letterNoteIds.size]
        if (id != 0) runCatching { soundPool?.play(id, 0.85f, 0.85f, 1, 0, 1f) }
    }

    fun playWordCorrect() = playSfx("correct", 0.95f)
    fun playComboChime(combo: Int) {
        if (!soundEnabled) return
        val id = sfxIds["combo"] ?: return
        val rate = (1.0f + ((combo - 2).coerceIn(0, 5) * 0.06f))
        if (id != 0) runCatching { soundPool?.play(id, 0.96f, 0.96f, 2, 0, rate) }
    }
    fun playBonusWord() = playSfx("bonus", 0.95f)
    fun playWordWrong() = playSfx("wrong", 0.82f)
    fun playCoin() = playSfx("coin", 0.90f)
    fun playLevelComplete() = playSfx("level_done", 1.0f)
    fun playChestOpen() = playSfx("chest", 1.0f)
    fun playScrollOpen() = playSfx("scroll", 0.92f)
    fun playAchievement() = playSfx("achieve", 0.95f)
    fun playButtonClick() = playSfx("click", 0.72f)
    fun playSoftPop() = playSfx("soft_pop", 0.65f)
    fun playLevelTransition() = playSfx("transition", 0.68f)
    fun playWheelTick() = playSfx("wheel_tick", 0.72f)
    fun playWheelStop() = playSfx("wheel_stop", 0.95f)
    fun playSpecialWhistle() = playSfx("whistle", 0.88f)

    private fun playSfx(key: String, volume: Float) {
        if (!soundEnabled) return
        val id = sfxIds[key] ?: return
        if (id != 0) runCatching { soundPool?.play(id, volume, volume, 2, 0, 1f) }
    }

    private fun writeWavIfMissing(dir: File, name: String, generator: () -> ShortArray): File {
        val file = File(dir, name)
        if (!file.exists() || file.length() <= 44L) {
            val pcm = generator()
            file.writeBytes(pcmToWavBytes(pcm, sampleRate))
        }
        return file
    }

    private fun pcmToWavBytes(pcm: ShortArray, sr: Int): ByteArray {
        val dataSize = pcm.size * 2
        val totalSize = 36 + dataSize
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(sr)
        header.putInt(sr * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) body.putShort(s)
        out.write(body.array())
        return out.toByteArray()
    }

    /** Warm tactile wooden-gold click for primary buttons. */
    private fun synthesizeButtonTap(): ShortArray {
        val count = (sampleRate * 0.068).toInt()
        return ShortArray(count) { n ->
            val t = n.toDouble() / sampleRate
            val env = exp(-t * 48.0) * (if (n < 40) n / 40.0 else 1.0)
            val body = 0.62 * sin(2.0 * PI * 420.0 * t) +
                0.28 * sin(2.0 * PI * 840.0 * t) +
                0.10 * sin(2.0 * PI * 1260.0 * t)
            (body * env * 0.24 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    /** Warm plucked santoor/harp tone with subtle harmonic shimmer. */
    private fun synthesizePluck(freq: Double, durationSec: Double, volume: Double): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (n in 0 until count) {
            val t = n.toDouble() / sampleRate
            val env = exp(-t * 16.0) * (if (n < 60) n / 60.0 else 1.0)
            val wave = 0.72 * sin(2.0 * PI * freq * t) +
                0.20 * sin(2.0 * PI * freq * 2.0 * t) +
                0.08 * sin(2.0 * PI * freq * 3.0 * t)
            out[n] = (wave * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeArpeggio(
        freqs: DoubleArray,
        noteStepSec: Double,
        volume: Double,
        shimmer: Boolean,
    ): ShortArray {
        val stepSamples = (sampleRate * noteStepSec).toInt()
        val tailSamples = (sampleRate * 0.24).toInt()
        val total = stepSamples * freqs.size + tailSamples
        val mix = DoubleArray(total)
        freqs.forEachIndexed { i, freq ->
            val start = i * stepSamples
            val noteLen = (sampleRate * 0.28).toInt()
            for (n in 0 until noteLen) {
                val idx = start + n
                if (idx >= total) break
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 8.2) * (if (n < 70) n / 70.0 else 1.0)
                var w = 0.74 * sin(2.0 * PI * freq * t) + 0.18 * sin(2.0 * PI * freq * 2.0 * t)
                if (shimmer) w += 0.08 * sin(2.0 * PI * freq * 3.0 * t)
                mix[idx] += w * env * volume * 0.80
            }
        }
        return ShortArray(total) { i ->
            (mix[i] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeSoftKnock(freqs: DoubleArray, noteDurationSec: Double, volume: Double): ShortArray {
        val noteSamples = (sampleRate * noteDurationSec).toInt()
        val out = ShortArray(noteSamples * freqs.size)
        freqs.forEachIndexed { i, freq ->
            val offset = i * noteSamples
            for (n in 0 until noteSamples) {
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 18.0) * (if (n < 90) n / 90.0 else 1.0)
                val wave = sin(2.0 * PI * freq * t) + 0.15 * sin(2.0 * PI * freq * 1.5 * t)
                out[offset + n] = (wave * env * volume * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    private fun synthesizeWoodTick(): ShortArray {
        val count = (sampleRate * 0.032).toInt()
        return ShortArray(count) { n ->
            val t = n.toDouble() / sampleRate
            val env = exp(-t * 95.0)
            val wave = sin(2.0 * PI * 920.0 * t) * 0.65 + sin(2.0 * PI * 1480.0 * t) * 0.35
            (wave * env * 0.24 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeSoftWhoosh(): ShortArray {
        val count = (sampleRate * 0.18).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (n in 0 until count) {
            val p = n.toDouble() / count
            val env = sin(p * PI) * sin(p * PI)
            val f = 260.0 + 480.0 * p
            phase += 2.0 * PI * f / sampleRate
            val wave = sin(phase) * 0.5 + sin(phase * 1.5) * 0.25
            out[n] = (wave * env * 0.14 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /** Silky parchment sweep + delicate harp chime for opening «فانوس حکمت». */
    private fun synthesizeScrollUnfurl(): ShortArray {
        val total = (sampleRate * 0.54).toInt()
        val mix = DoubleArray(total)
        val notes = doubleArrayOf(392.0, 466.16, 587.33, 783.99, 932.33)
        val step = (sampleRate * 0.07).toInt()
        notes.forEachIndexed { idx, f ->
            val start = idx * step
            val len = (sampleRate * 0.26).toInt()
            for (n in 0 until len) {
                val i = start + n
                if (i >= total) break
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 7.8) * (if (n < 80) n / 80.0 else 1.0)
                mix[i] += (0.76 * sin(2.0 * PI * f * t) + 0.24 * sin(2.0 * PI * f * 2.0 * t)) * env * 0.18
            }
        }
        return ShortArray(total) { i ->
            (mix[i] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeChestOpen(): ShortArray {
        val total = (sampleRate * 0.68).toInt()
        val mix = DoubleArray(total)
        val latchLen = (sampleRate * 0.12).toInt()
        for (n in 0 until latchLen) {
            val t = n.toDouble() / sampleRate
            val f = 180.0 + t * 500.0
            mix[n] += sin(2.0 * PI * f * t) * exp(-t * 24.0) * 0.18
        }
        val notes = doubleArrayOf(392.0, 493.88, 587.33, 783.99, 987.77, 1174.66)
        val step = (sampleRate * 0.065).toInt()
        val startBase = (sampleRate * 0.08).toInt()
        notes.forEachIndexed { idx, freq ->
            val start = startBase + idx * step
            val len = (sampleRate * 0.30).toInt()
            for (n in 0 until len) {
                val i = start + n
                if (i >= total) break
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 7.0) * (if (n < 70) n / 70.0 else 1.0)
                mix[i] += (0.7 * sin(2.0 * PI * freq * t) + 0.22 * sin(2.0 * PI * freq * 2.0 * t)) * env * 0.22
            }
        }
        return ShortArray(total) { i ->
            (mix[i] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeSpecialWhistle(): ShortArray {
        val total = (sampleRate * 0.36).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (n in 0 until total) {
            val t = n.toDouble() / sampleRate
            val p = n.toDouble() / total
            val freq = when {
                p < 0.35 -> 784.0 + (1046.5 - 784.0) * (p / 0.35)
                p < 0.50 -> 1046.5 + sin(t * 2.0 * PI * 18.0) * 12.0
                else -> 1046.5 + (1318.5 - 1046.5) * ((p - 0.50) / 0.50).coerceIn(0.0, 1.0) +
                    sin(t * 2.0 * PI * 16.0) * 10.0
            }
            phase += 2.0 * PI * freq / sampleRate
            val attack = (p / 0.08).coerceIn(0.0, 1.0)
            val decay = ((1.0 - p) / 0.24).coerceIn(0.0, 1.0)
            val env = attack * decay
            val wave = 0.88 * sin(phase) + 0.12 * sin(phase * 2.0)
            out[n] = (wave * env * 0.22 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /**
     * Lush, meditative, ~25.6-second seamless crossfaded Iranian modal ambient loop:
     * combines a warm breathing pad, gentle santoor double-string plucks, delicate soft
     * ney-flute long tones, and subtle warm tombak heartbeat pulse — zero audible seam!
     */
    private fun synthesizePersianEndlessLoop(theme: HolidayMusicTheme): ShortArray {
        val drones: DoubleArray
        val santoorMelody: DoubleArray
        val neyLine: DoubleArray
        when (theme) {
            HolidayMusicTheme.NOWRUZ -> {
                // Bright joyous spring Mahour
                drones = doubleArrayOf(261.63, 293.66, 329.63, 293.66, 261.63, 196.0, 220.0, 261.63)
                santoorMelody = doubleArrayOf(
                    523.25, 659.25, 783.99, 659.25, 587.33, 659.25, 523.25, 0.0,
                    587.33, 783.99, 880.0, 783.99, 659.25, 587.33, 523.25, 0.0,
                    659.25, 783.99, 987.77, 880.0, 783.99, 659.25, 587.33, 0.0,
                    523.25, 587.33, 659.25, 587.33, 523.25, 392.0, 440.0, 523.25,
                )
                neyLine = doubleArrayOf(523.25, 659.25, 587.33, 783.99, 659.25, 523.25, 440.0, 523.25)
            }
            HolidayMusicTheme.YALDA -> {
                // Cozy poetic twilight Bayat-e Esfahan
                drones = doubleArrayOf(196.0, 220.0, 233.08, 220.0, 196.0, 174.61, 196.0, 196.0)
                santoorMelody = doubleArrayOf(
                    392.0, 466.16, 440.0, 523.25, 466.16, 440.0, 392.0, 0.0,
                    440.0, 523.25, 587.33, 523.25, 466.16, 440.0, 349.23, 0.0,
                    392.0, 440.0, 466.16, 523.25, 466.16, 440.0, 392.0, 0.0,
                    349.23, 392.0, 440.0, 466.16, 440.0, 392.0, 349.23, 392.0,
                )
                neyLine = doubleArrayOf(392.0, 466.16, 523.25, 440.0, 466.16, 392.0, 349.23, 392.0)
            }
            HolidayMusicTheme.EID -> {
                // Luminous joyful Hijaz/Chahargah festive glow
                drones = doubleArrayOf(220.0, 261.63, 293.66, 261.63, 220.0, 196.0, 220.0, 220.0)
                santoorMelody = doubleArrayOf(
                    440.0, 554.37, 587.33, 659.25, 587.33, 554.37, 440.0, 0.0,
                    587.33, 659.25, 739.99, 659.25, 587.33, 554.37, 493.88, 0.0,
                    440.0, 554.37, 659.25, 739.99, 659.25, 587.33, 554.37, 0.0,
                    493.88, 554.37, 587.33, 554.37, 493.88, 440.0, 493.88, 440.0,
                )
                neyLine = doubleArrayOf(440.0, 587.33, 659.25, 554.37, 587.33, 493.88, 554.37, 440.0)
            }
            HolidayMusicTheme.CLASSIC -> {
                // Soothing, timeless Shur-inspired ambient groove (warm, meditative, endless!)
                drones = doubleArrayOf(196.0, 220.0, 246.94, 220.0, 196.0, 164.81, 196.0, 220.0)
                santoorMelody = doubleArrayOf(
                    392.0, 440.0, 523.25, 440.0, 466.16, 440.0, 392.0, 0.0,
                    440.0, 523.25, 587.33, 523.25, 466.16, 440.0, 392.0, 0.0,
                    392.0, 466.16, 523.25, 587.33, 523.25, 466.16, 440.0, 0.0,
                    349.23, 392.0, 440.0, 392.0, 329.63, 349.23, 392.0, 0.0,
                )
                neyLine = doubleArrayOf(392.0, 523.25, 466.16, 440.0, 523.25, 440.0, 349.23, 392.0)
            }
        }

        val segSec = 3.2
        val segSamples = (sampleRate * segSec).toInt()
        val total = segSamples * drones.size // ~25.6 seconds
        val mix = DoubleArray(total)

        // 1. Warm breathing harmonic drone pad
        drones.forEachIndexed { i, base ->
            val offset = i * segSamples
            for (n in 0 until segSamples) {
                val t = n.toDouble() / sampleRate
                val p = n.toDouble() / segSamples
                val env = 0.35 + 0.65 * sin(p * PI)
                val pad = 0.60 * sin(2.0 * PI * base * t) +
                    0.26 * sin(2.0 * PI * base * 1.5 * t) +
                    0.14 * sin(2.0 * PI * base * 0.5 * t)
                mix[offset + n] += pad * env * 0.032
            }
        }

        // 2. Gentle double-string plucked santoor arpeggio (authentic slightly detuned chorus!)
        val noteGap = total / santoorMelody.size
        val noteLen = (sampleRate * 0.96).toInt()
        santoorMelody.forEachIndexed { i, freq ->
            if (freq <= 0.0) return@forEachIndexed
            val start = i * noteGap
            for (n in 0 until noteLen) {
                val idx = (start + n) % total
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 3.8) * (if (n < 110) n / 110.0 else 1.0)
                val chorus = 0.5 * sin(2.0 * PI * freq * t) +
                    0.32 * sin(2.0 * PI * (freq * 1.003) * t) +
                    0.18 * sin(2.0 * PI * freq * 2.0 * t)
                mix[idx] += chorus * env * 0.044
            }
        }

        // 3. Soft airy ney-like flute melody weaving slowly behind the santoor
        val neyLen = (sampleRate * 2.5).toInt()
        val neyGap = total / neyLine.size
        neyLine.forEachIndexed { i, freq ->
            val start = (i * neyGap + (sampleRate * 0.45).toInt()) % total
            for (n in 0 until neyLen) {
                val idx = (start + n) % total
                val t = n.toDouble() / sampleRate
                val p = n.toDouble() / neyLen
                val vib = sin(t * 2.0 * PI * 4.6) * 0.004
                val env = sin(p * PI) * sin(p * PI)
                val flute = 0.80 * sin(2.0 * PI * freq * (1.0 + vib) * t) +
                    0.20 * sin(2.0 * PI * freq * 2.0 * (1.0 + vib) * t)
                mix[idx] += flute * env * 0.022
            }
        }

        // 4. Subtle warm low tombak heartbeat every 1.6s
        val pulseGap = (sampleRate * 1.6).toInt()
        val pulseLen = (sampleRate * 0.22).toInt()
        var pulsePos = 0
        while (pulsePos < total) {
            for (n in 0 until pulseLen) {
                val idx = (pulsePos + n) % total
                val t = n.toDouble() / sampleRate
                val f = 98.0 * exp(-t * 8.0) + 52.0
                val env = exp(-t * 16.0)
                mix[idx] += sin(2.0 * PI * f * t) * env * 0.036
            }
            pulsePos += pulseGap
        }

        // 5. Exact cosine crossfade over the loop seam (1.2s) for 100% invisible endless looping
        val fadeLen = (sampleRate * 1.2).toInt().coerceAtMost(total / 8)
        for (n in 0 until fadeLen) {
            val w = 0.5 * (1.0 - cos(PI * n / fadeLen))
            val tailIdx = total - fadeLen + n
            val blended = mix[n] * w + mix[tailIdx] * (1.0 - w)
            mix[n] = blended
        }

        return ShortArray(total) { i ->
            (mix[i] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun release() {
        released = true
        GameAudioFeedback.detach(this)
        runCatching {
            musicTrack?.stop()
            musicTrack?.release()
            musicTrack = null
        }
        runCatching {
            soundPool?.release()
            soundPool = null
        }
        scope.cancel()
    }
}
