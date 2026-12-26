package com.vazhehchin.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Low-latency, zero-jank audio engine:
 * - Uses SoundPool backed by tiny cached PCM WAV files for instant SFX with zero thread stalls.
 * - Uses ONE reusable static looping AudioTrack for gentle ambient fantasy music.
 */
class GameSoundEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    private var soundEnabled = true
    private var musicEnabled = true
    private var released = false

    private var soundPool: SoundPool? = null
    private val sfxIds = mutableMapOf<String, Int>()
    private val letterNoteIds = IntArray(7)

    @Volatile
    private var musicTrack: AudioTrack? = null

    init {
        scope.launch {
            runCatching { initSoundPool() }
            if (musicEnabled && !released) {
                runCatching { ensureAndPlayMusic() }
            }
        }
    }

    private fun initSoundPool() {
        if (released) return
        val pool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        soundPool = pool

        val dir = File(context.cacheDir, "sfx_v1").apply { mkdirs() }

        val notes = doubleArrayOf(392.0, 440.0, 493.88, 523.25, 587.33, 659.25, 739.99)
        notes.forEachIndexed { idx, freq ->
            val file = writeWavIfMissing(dir, "note_$idx.wav") { synthesizeChord(doubleArrayOf(freq), 0.08, 0.24) }
            letterNoteIds[idx] = pool.load(file.absolutePath, 1)
        }

        sfxIds["click"] = pool.load(
            writeWavIfMissing(dir, "click.wav") { synthesizeChord(doubleArrayOf(340.0), 0.045, 0.16) }.absolutePath, 1
        )
        sfxIds["correct"] = pool.load(
            writeWavIfMissing(dir, "correct.wav") { synthesizeSequence(doubleArrayOf(523.25, 659.25, 783.99), 0.085, 0.26) }.absolutePath, 1
        )
        sfxIds["bonus"] = pool.load(
            writeWavIfMissing(dir, "bonus.wav") { synthesizeSequence(doubleArrayOf(587.33, 739.99, 880.0, 1174.66), 0.07, 0.24) }.absolutePath, 1
        )
        sfxIds["wrong"] = pool.load(
            writeWavIfMissing(dir, "wrong.wav") { synthesizeSequence(doubleArrayOf(220.0, 174.61), 0.10, 0.22) }.absolutePath, 1
        )
        sfxIds["coin"] = pool.load(
            writeWavIfMissing(dir, "coin.wav") { synthesizeSequence(doubleArrayOf(880.0, 1174.66), 0.065, 0.20) }.absolutePath, 1
        )
        sfxIds["level_done"] = pool.load(
            writeWavIfMissing(dir, "level_done.wav") { synthesizeSequence(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), 0.11, 0.28) }.absolutePath, 1
        )
        sfxIds["chest"] = pool.load(
            writeWavIfMissing(dir, "chest.wav") { synthesizeSequence(doubleArrayOf(392.0, 523.25, 659.25, 783.99, 1046.5), 0.10, 0.28) }.absolutePath, 1
        )
        sfxIds["achieve"] = pool.load(
            writeWavIfMissing(dir, "achieve.wav") { synthesizeSequence(doubleArrayOf(659.25, 880.0, 1046.5), 0.10, 0.25) }.absolutePath, 1
        )
    }

    fun updateSettings(sound: Boolean, music: Boolean) {
        soundEnabled = sound
        if (musicEnabled != music) {
            musicEnabled = music
            if (musicEnabled) startMusicIfNeeded() else pauseMusic()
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
        val pcm = synthesizeAmbientLoop()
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

    fun playWordCorrect() = playSfx("correct", 1f)
    fun playBonusWord() = playSfx("bonus", 1f)
    fun playWordWrong() = playSfx("wrong", 0.9f)
    fun playCoin() = playSfx("coin", 0.9f)
    fun playLevelComplete() = playSfx("level_done", 1f)
    fun playChestOpen() = playSfx("chest", 1f)
    fun playAchievement() = playSfx("achieve", 0.95f)
    fun playButtonClick() = playSfx("click", 0.7f)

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
        header.putInt(16) // PCM chunk size
        header.putShort(1) // PCM format
        header.putShort(1) // mono
        header.putInt(sr)
        header.putInt(sr * 2) // byte rate
        header.putShort(2) // block align
        header.putShort(16) // bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) body.putShort(s)
        out.write(body.array())
        return out.toByteArray()
    }

    private fun synthesizeChord(freqs: DoubleArray, durationSec: Double, volume: Double): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (n in 0 until count) {
            val t = n.toDouble() / sampleRate
            val env = exp(-t * 14.0) * (if (n < 80) n / 80.0 else 1.0)
            var sum = 0.0
            for (f in freqs) sum += sin(2.0 * PI * f * t)
            val s = ((sum / freqs.size) * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[n] = s.toShort()
        }
        return out
    }

    private fun synthesizeSequence(freqs: DoubleArray, noteDurationSec: Double, volume: Double): ShortArray {
        val noteSamples = (sampleRate * noteDurationSec).toInt()
        val out = ShortArray(noteSamples * freqs.size)
        freqs.forEachIndexed { i, freq ->
            val offset = i * noteSamples
            for (n in 0 until noteSamples) {
                val t = n.toDouble() / sampleRate
                val env = exp(-t * 9.0) * (if (n < 100) n / 100.0 else 1.0)
                val wave = sin(2.0 * PI * freq * t) + 0.22 * sin(2.0 * PI * freq * 2.0 * t)
                val s = (wave * env * volume * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out[offset + n] = s.toShort()
            }
        }
        return out
    }

    private fun synthesizeAmbientLoop(): ShortArray {
        val segSec = 2.4
        val roots = doubleArrayOf(196.0, 220.0, 246.94, 220.0)
        val segSamples = (sampleRate * segSec).toInt()
        val out = ShortArray(segSamples * roots.size)
        roots.forEachIndexed { i, base ->
            val offset = i * segSamples
            for (n in 0 until segSamples) {
                val t = n.toDouble() / sampleRate
                val p = n.toDouble() / segSamples
                val env = sin(p * PI)
                val wave = 0.65 * sin(2.0 * PI * base * t) + 0.35 * sin(2.0 * PI * base * 1.5 * t)
                val s = (wave * env * 0.04 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out[offset + n] = s.toShort()
            }
        }
        return out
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
