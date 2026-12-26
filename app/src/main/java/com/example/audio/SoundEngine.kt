package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.WeaponCategory
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency procedural PCM sound synthesizer using SoundPool.
 * Generates punchy gunshots, crisp metallic CAPA (headshot) chime, gloo ice snap,
 * reload clicks, buy chime, and victory fanfare with zero external audio files.
 */
class SoundEngine(private val context: Context) {

    @Volatile var sfxEnabled: Boolean = true
    @Volatile var vibrationEnabled: Boolean = true

    private val sampleRate = 22050
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(12)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    private val sndPistol: Int
    private val sndSmg: Int
    private val sndShotgun: Int
    private val sndAr: Int
    private val sndSniper: Int
    private val sndHeadshot: Int
    private val sndBodyHit: Int
    private val sndGloo: Int
    private val sndReload: Int
    private val sndBuy: Int
    private val sndKill: Int
    private val sndVictory: Int
    private val sndDefeat: Int
    private val sndButton: Int
    private val sndExplosion: Int
    private val sndBounce: Int
    private val sndBeep: Int
    private val sndHeal: Int
    private val sndRevive: Int

    init {
        sndPistol = loadPcm("pistol", makeGunshot(0.11f, 340f, 120f, 0.7f, 0.45f))
        sndSmg = loadPcm("smg", makeGunshot(0.08f, 440f, 160f, 0.85f, 0.35f))
        sndShotgun = loadPcm("shotgun", makeGunshot(0.24f, 150f, 50f, 0.95f, 0.90f))
        sndAr = loadPcm("ar", makeGunshot(0.13f, 260f, 95f, 0.8f, 0.60f))
        sndSniper = loadPcm("sniper", makeGunshot(0.32f, 190f, 42f, 1.0f, 0.95f))
        sndHeadshot = loadPcm("headshot", makeHeadshotChime())
        sndBodyHit = loadPcm("bodyhit", makeBodyHit())
        sndGloo = loadPcm("gloo", makeGlooSnap())
        sndReload = loadPcm("reload", makeReloadClick())
        sndBuy = loadPcm("buy", makeBuyChime())
        sndKill = loadPcm("kill", makeKillChord())
        sndVictory = loadPcm("victory", makeFanfare(true))
        sndDefeat = loadPcm("defeat", makeFanfare(false))
        sndButton = loadPcm("btn", makeTone(0.045f, 760f, 0.25f))
        sndExplosion = loadPcm("explosion", makeExplosion())
        sndBounce = loadPcm("bounce", makeTone(0.055f, 310f, 0.42f))
        sndBeep = loadPcm("beep", makeTone(0.06f, 1680f, 0.28f))
        sndHeal = loadPcm("heal", makeHealPulse())
        sndRevive = loadPcm("revive", makeFanfare(true).copyOfRange(0, (0.28f * sampleRate).toInt()))
    }

    fun playShot(category: WeaponCategory, volumeScale: Float = 1f) {
        if (!sfxEnabled) return
        val id = when (category) {
            WeaponCategory.PISTOL -> sndPistol
            WeaponCategory.SMG -> sndSmg
            WeaponCategory.SHOTGUN -> sndShotgun
            WeaponCategory.AR -> sndAr
            WeaponCategory.SNIPER -> sndSniper
        }
        val pitch = 0.94f + Random.nextFloat() * 0.12f
        val vol = (0.55f * volumeScale).coerceIn(0.05f, 0.85f)
        soundPool.play(id, vol, vol, 1, 0, pitch)
    }

    fun playHeadshot() {
        if (sfxEnabled) {
            soundPool.play(sndHeadshot, 0.95f, 0.95f, 3, 0, 1.0f)
        }
        vibrate(28)
    }

    fun playBodyHit() {
        if (sfxEnabled) {
            soundPool.play(sndBodyHit, 0.45f, 0.45f, 2, 0, 0.95f + Random.nextFloat() * 0.1f)
        }
    }

    fun playGloo() {
        if (sfxEnabled) {
            soundPool.play(sndGloo, 0.72f, 0.72f, 2, 0, 1.0f)
        }
        vibrate(18)
    }

    fun playReload() {
        if (sfxEnabled) soundPool.play(sndReload, 0.55f, 0.55f, 1, 0, 1.0f)
    }

    fun playBuy() {
        if (sfxEnabled) soundPool.play(sndBuy, 0.65f, 0.65f, 2, 0, 1.0f)
    }

    fun playKill(headshot: Boolean) {
        if (sfxEnabled) {
            soundPool.play(if (headshot) sndHeadshot else sndKill, 0.9f, 0.9f, 3, 0, 1.04f)
            if (headshot) soundPool.play(sndKill, 0.7f, 0.7f, 3, 0, 1.15f)
        }
        vibrate(if (headshot) 45 else 24)
    }

    fun playVictory() {
        if (sfxEnabled) soundPool.play(sndVictory, 0.8f, 0.8f, 4, 0, 1.0f)
    }

    fun playDefeat() {
        if (sfxEnabled) soundPool.play(sndDefeat, 0.7f, 0.7f, 4, 0, 1.0f)
    }

    fun playClick() {
        if (sfxEnabled) soundPool.play(sndButton, 0.35f, 0.35f, 0, 0, 1.0f)
    }

    fun playExplosion() {
        if (sfxEnabled) soundPool.play(sndExplosion, 0.98f, 0.98f, 4, 0, 1.0f)
        vibrate(65)
    }

    fun playBounce() {
        if (sfxEnabled) soundPool.play(sndBounce, 0.42f, 0.42f, 1, 0, 0.9f + Random.nextFloat() * 0.25f)
    }

    fun playBeep() {
        if (sfxEnabled) soundPool.play(sndBeep, 0.38f, 0.38f, 1, 0, 1.0f)
    }

    fun playHeal() {
        if (sfxEnabled) soundPool.play(sndHeal, 0.65f, 0.65f, 2, 0, 1.0f)
    }

    fun playRevive() {
        if (sfxEnabled) soundPool.play(sndRevive, 0.78f, 0.78f, 3, 0, 1.15f)
        vibrate(32)
    }

    private fun vibrate(ms: Long) {
        if (!vibrationEnabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        soundPool.release()
    }

    private fun loadPcm(name: String, samples: ShortArray): Int {
        val file = File(context.cacheDir, "sfx_$name.wav")
        writeWav(file, samples)
        return soundPool.load(file.absolutePath, 1)
    }

    private fun writeWav(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(1) // Mono
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(dataSize)

        val pcmBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { pcmBuf.putShort(it) }

        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(pcmBuf.array())
        }
    }

    private fun makeGunshot(
        duration: Float,
        startFreq: Float,
        endFreq: Float,
        noiseMix: Float,
        punch: Float
    ): ShortArray {
        val count = (duration * sampleRate).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = exp((-p * 6.2f).toDouble()).toFloat()
            val freq = startFreq + (endFreq - startFreq) * p
            phase += 2.0 * PI * freq / sampleRate
            val tone = sin(phase).toFloat() * punch
            val noise = (Random.nextFloat() * 2f - 1f) * noiseMix * exp((-p * 9f).toDouble()).toFloat()
            val sample = (tone * 0.65f + noise * 0.7f) * env
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeHeadshotChime(): ShortArray {
        // Signature bright metallic crack + high ringing ping ("CAPA!")
        val duration = 0.22f
        val count = (duration * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 18.0).toDouble()).toFloat()
            val ping1 = sin(2.0 * PI * 1980.0 * t).toFloat() * 0.50f
            val ping2 = sin(2.0 * PI * 2960.0 * t).toFloat() * 0.35f
            val crack = if (t < 0.02f) (Random.nextFloat() * 2f - 1f) * 0.75f else 0f
            val sample = (ping1 + ping2) * env + crack * (1f - t / 0.02f).coerceAtLeast(0f)
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeBodyHit(): ShortArray {
        val count = (0.06f * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 45.0).toDouble()).toFloat()
            val sample = (sin(2.0 * PI * 520.0 * t).toFloat() * 0.6f + (Random.nextFloat() * 2f - 1f) * 0.4f) * env
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeGlooSnap(): ShortArray {
        val count = (0.20f * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 14.0).toDouble()).toFloat()
            val crystal = sin(2.0 * PI * (880.0 + t * 2400.0) * t).toFloat() * 0.45f
            val thump = sin(2.0 * PI * 130.0 * t).toFloat() * 0.55f * exp((-t * 25.0).toDouble()).toFloat()
            val sample = crystal * env + thump
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeReloadClick(): ShortArray {
        val count = (0.16f * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val click1 = if (t < 0.04f) sin(2.0 * PI * 900.0 * t).toFloat() * exp((-t * 70.0)).toFloat() else 0f
            val click2 = if (t in 0.09f..0.15f) sin(2.0 * PI * 1240.0 * (t - 0.09f)).toFloat() * exp((-(t - 0.09f) * 65.0)).toFloat() else 0f
            out[i] = ((click1 + click2).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeBuyChime(): ShortArray {
        val count = (0.18f * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val freq = if (t < 0.07f) 784.0 else 1046.5
            val env = exp((-(if (t < 0.07f) t else t - 0.07f) * 18.0)).toFloat()
            out[i] = (sin(2.0 * PI * freq * t).toFloat() * 0.45f * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeKillChord(): ShortArray {
        val count = (0.25f * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 10.0)).toFloat()
            val sample = (sin(2.0 * PI * 659.25 * t) + sin(2.0 * PI * 987.77 * t)).toFloat() * 0.35f * env
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeTone(duration: Float, freq: Float, amp: Float): ShortArray {
        val count = (duration * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t * 50.0)).toFloat()
            out[i] = (sin(2.0 * PI * freq * t).toFloat() * amp * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeFanfare(victory: Boolean): ShortArray {
        val notes = if (victory) floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f)
        else floatArrayOf(392.0f, 349.23f, 293.66f, 261.63f)
        val seg = (0.14f * sampleRate).toInt()
        val out = ShortArray(notes.size * seg)
        notes.forEachIndexed { idx, freq ->
            for (i in 0 until seg) {
                val t = i.toFloat() / sampleRate
                val env = exp((-t * 6.5)).toFloat()
                out[idx * seg + i] = (sin(2.0 * PI * freq * t).toFloat() * 0.42f * env * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }

    private fun makeExplosion(): ShortArray {
        val duration = 0.62f
        val count = (duration * sampleRate).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val env = exp((-p * 4.2f).toDouble()).toFloat()
            val freq = 95f - p * 68f
            phase += 2.0 * PI * freq / sampleRate
            val boom = sin(phase).toFloat() * 0.85f
            val rumble = (Random.nextFloat() * 2f - 1f) * 0.90f * exp((-p * 3.1f).toDouble()).toFloat()
            val sample = (boom * 0.65f + rumble * 0.65f) * env
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun makeHealPulse(): ShortArray {
        val duration = 0.35f
        val count = (duration * sampleRate).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val p = t / duration
            val freq = 520.0 + p * 420.0
            val env = sin(PI * p).toFloat()
            out[i] = (sin(2.0 * PI * freq * t).toFloat() * 0.38f * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
