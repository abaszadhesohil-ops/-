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
import kotlin.math.exp
import kotlin.math.sin

/**
 * Low-latency, zero-jank Persian audio engine:
 * - SoundPool backed by compact cached PCM WAV files (zero GC/thread stalls on taps).
 * - Single reusable static looping AudioTrack with Iranian modal melodies
 *   (Classic Shur, Nowruz Mahour, Yalda Esfahan, Eid radiant Chahargah-inspired).
 * - Dedicated SFX including spinning wheel tick/stop, level transition swoosh, chest sparkle,
 *   and a short celebratory special whistle chime («سوت کوتاه و ویژه»).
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

    /**
     * Pre-warms cached WAV SFX files and SoundPool on Dispatchers.IO.
     * Safe to call multiple times (idempotent). Used by the real-progress LoadingScreen.
     */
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

        val dir = File(context.cacheDir, "sfx_v2").apply { mkdirs() }

        // Ascending Persian-flavored scale notes (warm plucked santoor envelope)
        val scaleNotes = doubleArrayOf(392.0, 440.0, 466.16, 523.25, 587.33, 659.25, 739.99, 783.99)
        scaleNotes.forEachIndexed { idx, freq ->
            val file = writeWavIfMissing(dir, "plk_$idx.wav") { synthesizePluck(freq, 0.14, 0.28) }
            letterNoteIds[idx] = pool.load(file.absolutePath, 1)
        }

        sfxIds["click"] = pool.load(
            writeWavIfMissing(dir, "click.wav") { synthesizePluck(370.0, 0.055, 0.16) }.absolutePath, 1
        )
        sfxIds["correct"] = pool.load(
            writeWavIfMissing(dir, "correct.wav") {
                synthesizeArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), 0.072, 0.28, shimmer = true)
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
        // Signature short joyful melodic whistle/chime («سوت کوتاه و ویژه»)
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
        val pcm = synthesizePersianAmbientLoop(currentMusicTheme)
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
    fun playBonusWord() = playSfx("bonus", 0.95f)
    fun playWordWrong() = playSfx("wrong", 0.82f)
    fun playCoin() = playSfx("coin", 0.90f)
    fun playLevelComplete() = playSfx("level_done", 1.0f)
    fun playChestOpen() = playSfx("chest", 1.0f)
    fun playAchievement() = playSfx("achieve", 0.95f)
    fun playButtonClick() = playSfx("click", 0.65f)
    fun playLevelTransition() = playSfx("transition", 0.68f)
    fun playWheelTick() = playSfx("wheel_tick", 0.72f)
    fun playWheelStop() = playSfx("wheel_stop", 0.95f)
    fun playSpecialWhistle() = playSfx("whistle", 0.85f)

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
            val noteLen = (sampleRate * 0.26).toInt()
            for (n in 0 until noteLen) {
                val idx = start + n
                if (idx >= total) break
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 8.5) * (if (n < 70) n / 70.0 else 1.0)
                var w = 0.74 * sin(2.0 * PI * freq * t) + 0.18 * sin(2.0 * PI * freq * 2.0 * t)
                if (shimmer) w += 0.08 * sin(2.0 * PI * freq * 3.0 * t)
                mix[idx] += w * env * volume * 0.82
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

    /** Crisp wooden chest latch lift + glowing golden treasure chord. */
    private fun synthesizeChestOpen(): ShortArray {
        val total = (sampleRate * 0.68).toInt()
        val mix = DoubleArray(total)
        // Subtle warm latch click
        val latchLen = (sampleRate * 0.12).toInt()
        for (n in 0 until latchLen) {
            val t = n.toDouble() / sampleRate
            val f = 180.0 + t * 500.0
            mix[n] += sin(2.0 * PI * f * t) * exp(-t * 24.0) * 0.18
        }
        // Sparkling upward chord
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

    /**
     * Short, charming, unmistakable melodic whistle-chime («سوت کوتاه و ویژه»)
     * played on milestone achievements, wheel grand prizes, and big victories.
     */
    private fun synthesizeSpecialWhistle(): ShortArray {
        val total = (sampleRate * 0.36).toInt()
        val out = ShortArray(total)
        var phase = 0.0
        for (n in 0 until total) {
            val t = n.toDouble() / sampleRate
            val p = n.toDouble() / total
            // Smooth dual-glide melodic bird-like whistle (G5 -> C6 -> E6)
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
     * Lightweight, warm, non-fatiguing Iranian modal ambient loop:
     * combines a gentle drone pad with soft santoor-like plucked notes in the holiday's mode.
     */
    private fun synthesizePersianAmbientLoop(theme: HolidayMusicTheme): ShortArray {
        val drones: DoubleArray
        val melody: DoubleArray
        val segSec = 1.6
        when (theme) {
            HolidayMusicTheme.NOWRUZ -> {
                // Bright Mahour-inspired spring feel
                drones = doubleArrayOf(261.63, 293.66, 329.63, 261.63)
                melody = doubleArrayOf(523.25, 659.25, 587.33, 783.99, 659.25, 523.25, 587.33, 659.25)
            }
            HolidayMusicTheme.YALDA -> {
                // Warm contemplative Esfahan-inspired twilight
                drones = doubleArrayOf(196.0, 220.0, 233.08, 196.0)
                melody = doubleArrayOf(392.0, 466.16, 440.0, 523.25, 466.16, 440.0, 392.0, 349.23)
            }
            HolidayMusicTheme.EID -> {
                // Luminous joyful Hijaz/Chahargah-inspired festive glow
                drones = doubleArrayOf(220.0, 261.63, 293.66, 220.0)
                melody = doubleArrayOf(440.0, 554.37, 587.33, 659.25, 587.33, 554.37, 493.88, 440.0)
            }
            HolidayMusicTheme.CLASSIC -> {
                // Serene fantasy Shur-inspired Iranian mountain castle feel
                drones = doubleArrayOf(196.0, 220.0, 246.94, 196.0)
                melody = doubleArrayOf(392.0, 440.0, 523.25, 440.0, 466.16, 440.0, 392.0, 329.63)
            }
        }

        val segSamples = (sampleRate * segSec).toInt()
        val total = segSamples * drones.size
        val mix = DoubleArray(total)

        // Warm soft drone pad
        drones.forEachIndexed { i, base ->
            val offset = i * segSamples
            for (n in 0 until segSamples) {
                val t = n.toDouble() / sampleRate
                val p = n.toDouble() / segSamples
                val env = sin(p * PI)
                val pad = 0.65 * sin(2.0 * PI * base * t) + 0.35 * sin(2.0 * PI * base * 1.5 * t)
                mix[offset + n] += pad * env * 0.032
            }
        }

        // Delicate plucked santoor motif
        val noteGap = total / melody.size
        val noteLen = (sampleRate * 0.72).toInt()
        melody.forEachIndexed { i, freq ->
            val start = i * noteGap + (sampleRate * 0.12).toInt()
            for (n in 0 until noteLen) {
                val idx = start + n
                if (idx >= total) break
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 4.5) * (if (n < 120) n / 120.0 else 1.0)
                val pluck = 0.75 * sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * freq * 2.0 * t)
                mix[idx] += pluck * env * 0.036
            }
        }

        return ShortArray(total) { i ->
            (mix[i] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun release() {
        released = true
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
