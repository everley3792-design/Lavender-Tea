package com.springrain.wintergreen.presentation.audio

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 程式合成音效：所有提示音與環境音都在裝置上即時生成，不需要任何外部音檔。
 * 以簡單的加法合成、頻率滑音、指數衰減與濾波雜訊組成溫潤的療癒音色。
 */
object SoundSynth {
    const val SFX_RATE = 44_100
    const val AMBIENT_RATE = 22_050

    enum class Sfx { TAP, CRYSTAL, BUBBLE, CHIME, SHUTTER, POP, SEND }

    fun render(sfx: Sfx): ShortArray = when (sfx) {
        Sfx.TAP -> waterDrop()
        Sfx.CRYSTAL -> crystal()
        Sfx.BUBBLE -> bubble(320.0, 760.0, 0.14)
        Sfx.SEND -> bubble(520.0, 1040.0, 0.11)
        Sfx.CHIME -> windChime()
        Sfx.SHUTTER -> shutter()
        Sfx.POP -> pop()
    }

    private fun buffer(seconds: Double, rate: Int = SFX_RATE) = DoubleArray((seconds * rate).toInt())

    /** 水滴／木質點擊：快速上滑的正弦 + 指數衰減。 */
    private fun waterDrop(): ShortArray {
        val b = buffer(0.12)
        var phase = 0.0
        for (i in b.indices) {
            val t = i.toDouble() / SFX_RATE
            val f = 650 + 900 * (1 - exp(-t * 60))
            phase += 2 * PI * f / SFX_RATE
            b[i] = sin(phase) * exp(-t * 38) * 0.55 + sin(phase * 2.01) * exp(-t * 70) * 0.12
        }
        return toPcm(b)
    }

    /** 晶石共鳴：不協和泛音組 + 緩慢顫音。 */
    private fun crystal(): ShortArray {
        val b = buffer(1.4)
        val partials = doubleArrayOf(1318.5, 1975.5, 2637.0, 3951.0)
        val amps = doubleArrayOf(0.4, 0.25, 0.16, 0.08)
        for (i in b.indices) {
            val t = i.toDouble() / SFX_RATE
            val shimmer = 1 + 0.004 * sin(2 * PI * 5.5 * t)
            var v = 0.0
            for (p in partials.indices) v += sin(2 * PI * partials[p] * shimmer * t) * amps[p] * exp(-t * (2.2 + p * 1.1))
            b[i] = v * (1 - exp(-t * 400))
        }
        return toPcm(b)
    }

    /** 訊息氣泡：低頻向上滑音的圓潤泡泡聲。 */
    private fun bubble(from: Double, to: Double, len: Double): ShortArray {
        val b = buffer(len)
        var phase = 0.0
        for (i in b.indices) {
            val t = i.toDouble() / SFX_RATE
            val k = t / len
            phase += 2 * PI * (from + (to - from) * k * k) / SFX_RATE
            b[i] = sin(phase) * sin(PI * k) * 0.6
        }
        return toPcm(b)
    }

    /** 風鈴：三個錯開的鐘形音（非整數泛音）。 */
    private fun windChime(): ShortArray {
        val b = buffer(1.8)
        val notes = doubleArrayOf(1318.5, 1568.0, 1975.5)
        val offsets = doubleArrayOf(0.0, 0.11, 0.25)
        for (n in notes.indices) {
            val start = (offsets[n] * SFX_RATE).toInt()
            for (i in start until b.size) {
                val t = (i - start).toDouble() / SFX_RATE
                val env = exp(-t * 3.2) * (1 - exp(-t * 600))
                b[i] += (sin(2 * PI * notes[n] * t) * 0.3 + sin(2 * PI * notes[n] * 2.76 * t) * 0.1 * exp(-t * 6) +
                    sin(2 * PI * notes[n] * 5.4 * t) * 0.04 * exp(-t * 12)) * env
            }
        }
        return toPcm(b)
    }

    /** 相機快門：兩段帶通雜訊爆裂。 */
    private fun shutter(): ShortArray {
        val b = buffer(0.22)
        val rnd = Random(7)
        var lp = 0.0
        var hp = 0.0
        for (i in b.indices) {
            val t = i.toDouble() / SFX_RATE
            val n = rnd.nextDouble(-1.0, 1.0)
            lp += 0.35 * (n - lp)
            val band = lp - hp
            hp += 0.05 * (lp - hp)
            val env = exp(-t * 90) + if (t > 0.09) exp(-(t - 0.09) * 70) * 0.8 else 0.0
            b[i] = band * env * 1.6
        }
        return toPcm(b)
    }

    /** 按讚波普：向下滑的短促正弦。 */
    private fun pop(): ShortArray {
        val b = buffer(0.1)
        var phase = 0.0
        for (i in b.indices) {
            val t = i.toDouble() / SFX_RATE
            phase += 2 * PI * (900 - 600 * (t / 0.1)) / SFX_RATE
            b[i] = sin(phase) * exp(-t * 45) * 0.6
        }
        return toPcm(b)
    }

    // ---------------- 環境音（可無縫循環） ----------------

    fun ambient(kind: com.springrain.wintergreen.domain.model.AmbientSound): ShortArray? = when (kind) {
        com.springrain.wintergreen.domain.model.AmbientSound.NONE -> null
        com.springrain.wintergreen.domain.model.AmbientSound.TAICHUNG_RAIN -> rain()
        com.springrain.wintergreen.domain.model.AmbientSound.OOLONG_BOIL -> boil()
        com.springrain.wintergreen.domain.model.AmbientSound.DESK_NIGHT -> desk()
    }

    private fun pinkNoise(n: Int, rnd: Random): DoubleArray {
        val out = DoubleArray(n)
        var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
        for (i in 0 until n) {
            val w = rnd.nextDouble(-1.0, 1.0)
            b0 = 0.99765 * b0 + w * 0.0990460
            b1 = 0.96300 * b1 + w * 0.2965164
            b2 = 0.57000 * b2 + w * 1.0526913
            out[i] = (b0 + b1 + b2 + w * 0.1848) * 0.11
        }
        return out
    }

    /** 台中微雨屋簷：粉紅雜訊底噪 + 隨機雨滴敲擊。 */
    private fun rain(): ShortArray {
        val n = AMBIENT_RATE * 10
        val rnd = Random(42)
        val b = pinkNoise(n, rnd)
        var lp = 0.0
        for (i in b.indices) { lp += 0.25 * (b[i] - lp); b[i] = lp * 1.8 }
        repeat(260) {
            val start = rnd.nextInt(n)
            val f = rnd.nextDouble(1800.0, 4200.0)
            val amp = rnd.nextDouble(0.03, 0.12)
            val len = (0.03 * AMBIENT_RATE).toInt()
            for (j in 0 until len) {
                val idx = (start + j) % n
                val t = j.toDouble() / AMBIENT_RATE
                b[idx] += sin(2 * PI * f * t) * exp(-t * 160) * amp
            }
        }
        return toPcm(seamless(b), 0.9)
    }

    /** 煮烏龍茶水沸聲：低頻滾動雜訊 + 上升氣泡。 */
    private fun boil(): ShortArray {
        val n = AMBIENT_RATE * 8
        val rnd = Random(11)
        val b = pinkNoise(n, rnd)
        var lp = 0.0
        for (i in b.indices) { lp += 0.06 * (b[i] - lp); b[i] = lp * 3.5 }
        repeat(420) {
            val start = rnd.nextInt(n)
            val f0 = rnd.nextDouble(180.0, 520.0)
            val len = (rnd.nextDouble(0.02, 0.06) * AMBIENT_RATE).toInt()
            val amp = rnd.nextDouble(0.04, 0.14)
            var phase = 0.0
            for (j in 0 until len) {
                val idx = (start + j) % n
                val k = j.toDouble() / len
                phase += 2 * PI * f0 * (1 + 1.6 * k) / AMBIENT_RATE
                b[idx] += sin(phase) * sin(PI * k) * amp
            }
        }
        return toPcm(seamless(b), 0.85)
    }

    /** 深夜書桌白噪音：柔和粉紅雜訊 + 極低頻空調嗡聲。 */
    private fun desk(): ShortArray {
        val n = AMBIENT_RATE * 8
        val rnd = Random(3)
        val b = pinkNoise(n, rnd)
        for (i in b.indices) {
            val t = i.toDouble() / AMBIENT_RATE
            b[i] = b[i] * 0.9 + sin(2 * PI * 60.0 * t) * 0.015 + sin(2 * PI * 120.0 * t) * 0.006
        }
        return toPcm(seamless(b), 0.8)
    }

    /** 尾端 0.5 秒與開頭交叉淡化，讓循環播放無接縫。 */
    private fun seamless(src: DoubleArray): DoubleArray {
        val fade = AMBIENT_RATE / 2
        val out = src.copyOfRange(0, src.size - fade)
        for (i in 0 until fade) {
            val k = i.toDouble() / fade
            out[i] = src[i] * k + src[src.size - fade + i] * (1 - k)
        }
        return out
    }

    private fun toPcm(src: DoubleArray, gain: Double = 1.0): ShortArray {
        val peak = src.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6)
        val norm = (0.85 / peak).coerceAtMost(4.0) * gain
        return ShortArray(src.size) { (src[it] * norm * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort() }
    }

    fun toWav(pcm: ShortArray, rate: Int = SFX_RATE): ByteArray {
        val dataLen = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataLen); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1); putInt(rate); putInt(rate * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(dataLen)
        }.array()
        val data = ByteBuffer.allocate(dataLen).order(ByteOrder.LITTLE_ENDIAN).apply { pcm.forEach { putShort(it) } }.array()
        return ByteArrayOutputStream(44 + dataLen).apply { write(header); write(data) }.toByteArray()
    }
}
