package com.springrain.wintergreen.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.springrain.wintergreen.presentation.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 程序化手作插畫：以 Canvas 即時繪製，取代外部圖片素材。
 * animated = true 時（Reels／限動）雨、蒸氣、光點等元素會循環流動。
 */
@Composable
fun IllustrationArt(key: String?, modifier: Modifier = Modifier, animated: Boolean = false) {
    val phase = if (animated) {
        val tr = rememberInfiniteTransition(label = "art")
        val p by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "phase")
        p
    } else 0.3f
    Canvas(modifier) { drawIllustration(key ?: "labradorite", phase) }
}

fun DrawScope.drawIllustration(key: String, t: Float) {
    when (key) {
        "clam_soup" -> clamSoup(t)
        "rain_window" -> rainWindow(t)
        "teahouse" -> teahouse(t)
        "oolong_tea" -> oolongTea(t)
        "bunnies" -> bunnies(t)
        "black_cat" -> blackCat(t)
        "kingfisher_pepper" -> kingfisher(t)
        "egret_umbrella" -> egretUmbrella(t)
        "mushroom_lord" -> mushroomLord(t)
        "night_desk" -> nightDesk(t)
        "tarot" -> tarot(t)
        "crystals" -> crystals(t)
        "sketchbook" -> sketchbook(t)
        "sukiyaki" -> sukiyaki(t)
        "moon_lake" -> moonLake(t)
        "pinky_sleeve" -> pinkySleeve(t)
        else -> labradorite(t)
    }
}

private fun DrawScope.bg(top: Color, bottom: Color) =
    drawRect(Brush.verticalGradient(listOf(top, bottom)))

private fun DrawScope.steam(cx: Float, top: Float, t: Float, color: Color = Color.White.copy(alpha = 0.55f)) {
    for (i in 0..2) {
        val x = cx + (i - 1) * size.minDimension * 0.08f
        val p = Path()
        val h = size.minDimension * 0.22f
        p.moveTo(x, top)
        for (k in 1..12) {
            val yy = top - h * k / 12f
            val xx = x + sin((k / 12f * 2 * PI + t * 2 * PI + i).toFloat()) * size.minDimension * 0.02f
            p.lineTo(xx, yy)
        }
        drawPath(p, color, style = Stroke(width = size.minDimension * 0.012f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.rainLines(t: Float, color: Color, count: Int = 40, seed: Int = 1) {
    val rnd = Random(seed)
    repeat(count) {
        val x = rnd.nextFloat() * size.width
        val speed = 0.6f + rnd.nextFloat()
        val y = ((rnd.nextFloat() + t * speed) % 1f) * size.height
        val len = size.height * 0.05f
        drawLine(color, Offset(x, y), Offset(x - len * 0.15f, y + len), strokeWidth = size.minDimension * 0.004f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.clamSoup(t: Float) {
    bg(Color(0xFFEFE6D6), Color(0xFFD8C7AC))
    val c = center
    val r = size.minDimension * 0.34f
    drawOval(Color(0x33000000), Offset(c.x - r * 1.05f, c.y - r * 0.32f + r * 0.18f), Size(r * 2.1f, r * 1.0f))
    drawOval(Color(0xFFFFFDF9), Offset(c.x - r, c.y - r * 0.45f), Size(r * 2, r * 0.95f))
    drawOval(Color(0xFFF3E3B8), Offset(c.x - r * 0.86f, c.y - r * 0.36f), Size(r * 1.72f, r * 0.74f))
    val rnd = Random(4)
    repeat(7) {
        val a = rnd.nextFloat() * 2 * PI.toFloat()
        val d = rnd.nextFloat() * r * 0.55f
        val p = Offset(c.x + cos(a) * d, c.y + sin(a) * d * 0.35f)
        drawArc(Color(0xFFB9A58C), 180f, 180f, true, Offset(p.x - r * 0.12f, p.y - r * 0.07f), Size(r * 0.24f, r * 0.16f))
        drawArc(Color(0xFF8C6D53), 180f, 180f, false, Offset(p.x - r * 0.12f, p.y - r * 0.07f), Size(r * 0.24f, r * 0.16f), style = Stroke(r * 0.015f))
    }
    drawRoundRect(Palette.Holly.copy(alpha = 0.7f), Offset(c.x - r * 0.5f, c.y - r * 0.05f), Size(r * 0.38f, r * 0.08f), CornerRadius(r * 0.04f))
    drawCircle(Color(0xFFE9DCC3), r * 0.07f, Offset(c.x + r * 0.35f, c.y - r * 0.12f))
    drawCircle(Color(0xFFE9DCC3), r * 0.06f, Offset(c.x + r * 0.15f, c.y + r * 0.1f))
    steam(c.x, c.y - r * 0.5f, t)
}

private fun DrawScope.rainWindow(t: Float) {
    bg(Color(0xFF2F3F48), Color(0xFF4F6A6F))
    val w = size.width; val h = size.height
    drawCircle(Palette.Amber.copy(alpha = 0.35f), w * 0.18f, Offset(w * 0.3f, h * 0.35f))
    drawCircle(Palette.Lavender.copy(alpha = 0.25f), w * 0.14f, Offset(w * 0.72f, h * 0.55f))
    rainLines(t, Color.White.copy(alpha = 0.45f), 60, 3)
    val frame = Palette.WoodDeep
    drawRect(frame, Offset.Zero, Size(w, h * 0.06f))
    drawRect(frame, Offset(0f, h * 0.94f), Size(w, h * 0.06f))
    drawRect(frame, Offset(w * 0.485f, 0f), Size(w * 0.03f, h))
    drawRect(frame, Offset(0f, h * 0.485f), Size(w, h * 0.03f))
    drawRoundRect(Color(0xFF6B4F3B), Offset(w * 0.08f, h * 0.82f), Size(w * 0.84f, h * 0.06f), CornerRadius(8f))
    drawCircle(Color(0xFF2B2B2B), w * 0.06f, Offset(w * 0.78f, h * 0.78f))
    drawCircle(Color(0xFF2B2B2B), w * 0.045f, Offset(w * 0.78f, h * 0.71f))
}

private fun DrawScope.teahouse(t: Float) {
    bg(Color(0xFF253836), Color(0xFF3E5B55))
    val w = size.width; val h = size.height
    rainLines(t, Palette.Bamboo.copy(alpha = 0.35f), 40, 5)
    drawRect(Color(0xFF4A3628), Offset(w * 0.1f, h * 0.45f), Size(w * 0.8f, h * 0.55f))
    val roof = Path().apply { moveTo(w * 0.02f, h * 0.48f); lineTo(w * 0.5f, h * 0.28f); lineTo(w * 0.98f, h * 0.48f); close() }
    drawPath(roof, Color(0xFF2E4F4F))
    for (i in 0..2) {
        val x = w * (0.28f + i * 0.22f)
        val swing = sin((t * 2 * PI + i).toFloat()) * 4f
        drawLine(Color(0xFF2B2B2B), Offset(x, h * 0.48f), Offset(x + swing, h * 0.55f), 3f)
        drawOval(Palette.Sunset.copy(alpha = 0.9f), Offset(x - w * 0.05f + swing, h * 0.55f), Size(w * 0.1f, h * 0.13f))
        drawCircle(Palette.Amber.copy(alpha = 0.25f), w * 0.11f, Offset(x + swing, h * 0.615f))
    }
    drawRect(Palette.Amber.copy(alpha = 0.55f), Offset(w * 0.4f, h * 0.72f), Size(w * 0.2f, h * 0.28f))
}

private fun DrawScope.oolongTea(t: Float) {
    bg(Palette.MoonWhite, Color(0xFFCFE1D9))
    val w = size.width; val h = size.height
    drawRoundRect(Color(0xFF8C6D53), Offset(w * 0.05f, h * 0.7f), Size(w * 0.9f, h * 0.08f), CornerRadius(10f))
    drawOval(Color.White, Offset(w * 0.18f, h * 0.38f), Size(w * 0.34f, h * 0.32f))
    drawOval(Palette.Lake.copy(alpha = 0.25f), Offset(w * 0.18f, h * 0.38f), Size(w * 0.34f, h * 0.32f), style = Stroke(4f))
    drawArc(Color.White, -40f, 80f, false, Offset(w * 0.46f, h * 0.42f), Size(w * 0.12f, h * 0.16f), style = Stroke(w * 0.025f))
    drawLine(Color.White, Offset(w * 0.2f, h * 0.48f), Offset(w * 0.08f, h * 0.4f), w * 0.025f, StrokeCap.Round)
    drawOval(Color.White, Offset(w * 0.62f, h * 0.55f), Size(w * 0.2f, h * 0.14f))
    drawOval(Color(0xFFC79A4A), Offset(w * 0.645f, h * 0.565f), Size(w * 0.15f, h * 0.05f))
    steam(w * 0.72f, h * 0.55f, t)
    drawCircle(Palette.Duheng, w * 0.03f, Offset(w * 0.85f, h * 0.3f))
    drawCircle(Palette.Duheng.copy(alpha = 0.7f), w * 0.022f, Offset(w * 0.9f, h * 0.24f))
}

private fun DrawScope.bunny(x: Float, y: Float, s: Float, fur: Color, ear: Color, t: Float, flip: Boolean) {
    translate(x, y) {
        val wob = sin((t * 2 * PI).toFloat()) * s * 0.03f
        drawOval(fur, Offset(-s * 0.5f, -s * 0.25f), Size(s, s * 0.7f))
        drawCircle(fur, s * 0.28f, Offset(if (flip) -s * 0.35f else s * 0.35f, -s * 0.25f + wob))
        val ex = if (flip) -s * 0.45f else s * 0.25f
        drawOval(ear, Offset(ex, -s * 0.38f), Size(s * 0.18f, s * 0.48f))
        drawCircle(Color(0xFF2B2B2B), s * 0.035f, Offset(if (flip) -s * 0.45f else s * 0.45f, -s * 0.3f + wob))
        drawCircle(Color(0xFFE8A3A3), s * 0.025f, Offset(if (flip) -s * 0.58f else s * 0.58f, -s * 0.22f + wob))
        drawCircle(Color.White, s * 0.1f, Offset(if (flip) s * 0.45f else -s * 0.45f, -s * 0.05f))
    }
}

private fun DrawScope.bunnies(t: Float) {
    bg(Color(0xFFF6EBDD), Color(0xFFE5D4BB))
    val w = size.width; val h = size.height
    drawRoundRect(Color(0xFFCDB58E), Offset(0f, h * 0.72f), Size(w, h * 0.28f), CornerRadius(0f))
    val rnd = Random(9)
    repeat(30) {
        val x = rnd.nextFloat() * w; val y = h * 0.72f + rnd.nextFloat() * h * 0.2f
        drawLine(Color(0xFF9DB26A), Offset(x, y), Offset(x + w * 0.05f, y - h * 0.03f), 3f)
    }
    bunny(w * 0.32f, h * 0.62f, w * 0.32f, Color(0xFFF7F1E8), Color(0xFFE7D7C3), t, false)
    bunny(w * 0.7f, h * 0.64f, w * 0.28f, Color(0xFF9C8068), Color(0xFF7D624C), t + 0.5f, true)
}

private fun DrawScope.blackCat(t: Float) {
    bg(Color(0xFFF2E6D3), Color(0xFFD7C3A5))
    val w = size.width; val h = size.height
    drawRect(Color(0xFF8C6D53), Offset(0f, h * 0.75f), Size(w, h * 0.25f))
    val c = Offset(w * 0.5f, h * 0.58f)
    drawOval(Color(0xFF1F1F22), Offset(c.x - w * 0.22f, c.y - h * 0.05f), Size(w * 0.44f, h * 0.24f))
    drawCircle(Color(0xFF1F1F22), w * 0.16f, Offset(c.x, c.y - h * 0.1f))
    val ear = Path().apply {
        moveTo(c.x - w * 0.15f, c.y - h * 0.15f); lineTo(c.x - w * 0.12f, c.y - h * 0.32f); lineTo(c.x - w * 0.03f, c.y - h * 0.22f); close()
        moveTo(c.x + w * 0.15f, c.y - h * 0.15f); lineTo(c.x + w * 0.12f, c.y - h * 0.32f); lineTo(c.x + w * 0.03f, c.y - h * 0.22f); close()
    }
    drawPath(ear, Color(0xFF1F1F22))
    val blink = if (((t * 4) % 1f) > 0.92f) 0.2f else 1f
    drawOval(Palette.Amber, Offset(c.x - w * 0.09f, c.y - h * 0.13f), Size(w * 0.06f, h * 0.05f * blink))
    drawOval(Palette.Amber, Offset(c.x + w * 0.03f, c.y - h * 0.13f), Size(w * 0.06f, h * 0.05f * blink))
    val tail = Path().apply { moveTo(c.x + w * 0.2f, c.y + h * 0.1f); quadraticTo(c.x + w * 0.42f, c.y + h * (0.05f + 0.04f * sin((t * 2 * PI).toFloat())), c.x + w * 0.33f, c.y - h * 0.12f) }
    drawPath(tail, Color(0xFF1F1F22), style = Stroke(w * 0.04f, cap = StrokeCap.Round))
}

private fun DrawScope.kingfisher(t: Float) {
    bg(Color(0xFFEAF2EF), Color(0xFFCFE3DA))
    val w = size.width; val h = size.height
    drawLine(Color(0xFF8C6D53), Offset(w * 0.05f, h * 0.75f), Offset(w * 0.95f, h * 0.68f), w * 0.025f, StrokeCap.Round)
    val bob = sin((t * 2 * PI).toFloat()) * h * 0.01f
    // 青椒身體（三瓣圓）
    val body = Color(0xFF4E9A4C)
    drawOval(body, Offset(w * 0.32f, h * 0.36f + bob), Size(w * 0.3f, h * 0.36f))
    drawOval(body.copy(red = 0.36f), Offset(w * 0.42f, h * 0.34f + bob), Size(w * 0.24f, h * 0.36f))
    drawOval(Color(0xFF6BB565), Offset(w * 0.36f, h * 0.4f + bob), Size(w * 0.08f, h * 0.2f))
    drawRoundRect(Color(0xFF3B6E2E), Offset(w * 0.45f, h * 0.29f + bob), Size(w * 0.05f, h * 0.08f), CornerRadius(6f))
    // 長嘴
    val beak = Path().apply { moveTo(w * 0.6f, h * 0.45f + bob); lineTo(w * 0.86f, h * 0.48f + bob); lineTo(w * 0.6f, h * 0.51f + bob); close() }
    drawPath(beak, Color(0xFF2B2B2B))
    drawCircle(Color.White, w * 0.03f, Offset(w * 0.56f, h * 0.44f + bob))
    drawCircle(Color.Black, w * 0.014f, Offset(w * 0.565f, h * 0.44f + bob))
    drawOval(Palette.Sunset, Offset(w * 0.4f, h * 0.6f + bob), Size(w * 0.16f, h * 0.08f))
    drawLine(Color(0xFFE88D4F), Offset(w * 0.46f, h * 0.7f), Offset(w * 0.45f, h * 0.74f), 4f)
    drawLine(Color(0xFFE88D4F), Offset(w * 0.52f, h * 0.7f), Offset(w * 0.53f, h * 0.73f), 4f)
}

private fun DrawScope.egretUmbrella(t: Float) {
    bg(Color(0xFFDDE9E5), Color(0xFFB7CFC8))
    val w = size.width; val h = size.height
    rainLines(t, Color.White.copy(alpha = 0.6f), 45, 8)
    val tilt = sin((t * 2 * PI).toFloat()) * 3f
    rotate(tilt, Offset(w * 0.5f, h * 0.75f)) {
        drawArc(Color(0xFFF7F3EA), 180f, 180f, true, Offset(w * 0.15f, h * 0.2f), Size(w * 0.7f, h * 0.4f))
        for (i in 0..6) {
            val a = (180 + i * 30) * PI / 180
            drawLine(Color(0xFFB59A73), Offset(w * 0.5f, h * 0.4f), Offset(w * 0.5f + cos(a).toFloat() * w * 0.35f, h * 0.4f + sin(a).toFloat() * h * 0.2f), 2f)
        }
        drawLine(Color(0xFF6B4F3B), Offset(w * 0.5f, h * 0.2f), Offset(w * 0.5f, h * 0.78f), w * 0.015f)
        val egret = Path().apply {
            moveTo(w * 0.3f, h * 0.33f); quadraticTo(w * 0.38f, h * 0.26f, w * 0.44f, h * 0.31f)
            quadraticTo(w * 0.4f, h * 0.36f, w * 0.3f, h * 0.33f)
        }
        drawPath(egret, Palette.Lake, style = Stroke(3f))
        drawArc(Color(0xFF6B4F3B), 0f, 180f, false, Offset(w * 0.5f, h * 0.74f), Size(w * 0.08f, h * 0.06f), style = Stroke(w * 0.015f))
    }
}

private fun DrawScope.mushroomLord(t: Float) {
    bg(Color(0xFF3A2E26), Color(0xFF5C4433))
    val w = size.width; val h = size.height
    val rnd = Random(2)
    repeat(30) {
        val p = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
        val a = (0.3f + 0.7f * ((sin(((t + rnd.nextFloat()) * 2 * PI).toFloat()) + 1) / 2))
        drawCircle(Palette.Duheng.copy(alpha = 0.35f * a), w * 0.01f, p)
    }
    drawRoundRect(Color(0xFFF1E9DA), Offset(w * 0.4f, h * 0.45f), Size(w * 0.2f, h * 0.35f), CornerRadius(w * 0.05f))
    drawArc(Color(0xFFB0734A), 180f, 180f, true, Offset(w * 0.22f, h * 0.22f), Size(w * 0.56f, h * 0.48f))
    listOf(0.32f to 0.36f, 0.5f to 0.3f, 0.64f to 0.38f).forEach { (x, y) -> drawCircle(Color(0xFFF3E3C6), w * 0.04f, Offset(w * x, h * y)) }
    // 小王冠
    val crown = Path().apply {
        moveTo(w * 0.42f, h * 0.22f); lineTo(w * 0.44f, h * 0.14f); lineTo(w * 0.47f, h * 0.19f); lineTo(w * 0.5f, h * 0.12f)
        lineTo(w * 0.53f, h * 0.19f); lineTo(w * 0.56f, h * 0.14f); lineTo(w * 0.58f, h * 0.22f); close()
    }
    drawPath(crown, Palette.Amber)
    drawCircle(Color(0xFF2B2B2B), w * 0.015f, Offset(w * 0.46f, h * 0.58f))
    drawCircle(Color(0xFF2B2B2B), w * 0.015f, Offset(w * 0.54f, h * 0.58f))
    drawArc(Color(0xFF2B2B2B), 20f, 140f, false, Offset(w * 0.47f, h * 0.6f), Size(w * 0.06f, h * 0.03f), style = Stroke(2f))
    drawRoundRect(Color(0xFF6B8E7F), Offset(w * 0.62f, h * 0.6f), Size(w * 0.1f, h * 0.13f), CornerRadius(4f))
}

private fun DrawScope.nightDesk(t: Float) {
    bg(Color(0xFF1C2423), Color(0xFF2E3B3A))
    val w = size.width; val h = size.height
    val lamp = 0.85f + 0.15f * sin((t * 2 * PI).toFloat())
    drawCircle(Brush.radialGradient(listOf(Palette.Amber.copy(alpha = 0.55f * lamp), Color.Transparent), Offset(w * 0.75f, h * 0.3f), w * 0.5f), w * 0.5f, Offset(w * 0.75f, h * 0.3f))
    drawRect(Color(0xFF5C4433), Offset(0f, h * 0.62f), Size(w, h * 0.38f))
    drawRoundRect(Color(0xFF2B2B2B), Offset(w * 0.12f, h * 0.48f), Size(w * 0.46f, h * 0.18f), CornerRadius(10f))
    drawRoundRect(Palette.Holly.copy(alpha = 0.8f), Offset(w * 0.15f, h * 0.5f), Size(w * 0.4f, h * 0.14f), CornerRadius(6f))
    drawLine(Palette.Sunset, Offset(w * 0.2f, h * 0.6f), Offset(w * 0.45f, h * 0.53f), 3f)
    drawRoundRect(Color(0xFFDDE9E5), Offset(w * 0.64f, h * 0.52f), Size(w * 0.1f, h * 0.12f), CornerRadius(6f))
    drawRect(Color(0xFFB7CFA0), Offset(w * 0.65f, h * 0.56f), Size(w * 0.08f, h * 0.07f))
    drawLine(Color(0xFF8C6D53), Offset(w * 0.82f, h * 0.62f), Offset(w * 0.82f, h * 0.3f), 5f)
    drawArc(Palette.Amber, 200f, 140f, true, Offset(w * 0.7f, h * 0.22f), Size(w * 0.24f, h * 0.16f))
    labradoriteGem(Offset(w * 0.36f, h * 0.8f), w * 0.06f, t)
}

private fun DrawScope.tarot(t: Float) {
    bg(Color(0xFF2B2440), Color(0xFF4A3F6B))
    val w = size.width; val h = size.height
    val card = Size(w * 0.46f, h * 0.7f)
    val o = Offset((w - card.width) / 2, (h - card.height) / 2)
    drawRoundRect(Color(0xFFF7F0E1), o, card, CornerRadius(w * 0.03f))
    drawRoundRect(Palette.Amber, o + Offset(8f, 8f), Size(card.width - 16f, card.height - 16f), CornerRadius(w * 0.025f), style = Stroke(3f))
    star(Offset(w / 2, h * 0.42f), w * 0.12f, Palette.Amber, t)
    val rnd = Random(12)
    repeat(7) { star(Offset(o.x + card.width * (0.15f + rnd.nextFloat() * 0.7f), o.y + card.height * (0.12f + rnd.nextFloat() * 0.3f)), w * 0.025f, Palette.Lavender, t + it * 0.1f) }
    drawLine(Palette.Lake, Offset(o.x + card.width * 0.2f, h * 0.68f), Offset(o.x + card.width * 0.8f, h * 0.68f), 3f)
    drawCircle(Palette.Lake.copy(alpha = 0.5f), w * 0.05f, Offset(w / 2, h * 0.68f))
}

private fun DrawScope.star(c: Offset, r: Float, color: Color, t: Float) {
    val tw = 0.75f + 0.25f * sin((t * 2 * PI).toFloat())
    val p = Path()
    for (i in 0 until 8) {
        val a = i * PI / 4 - PI / 2
        val rr = if (i % 2 == 0) r * tw else r * 0.28f
        val pt = Offset(c.x + cos(a).toFloat() * rr, c.y + sin(a).toFloat() * rr)
        if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
    }
    p.close()
    drawPath(p, color)
}

private fun DrawScope.labradoriteGem(c: Offset, r: Float, t: Float) {
    val glow = 0.5f + 0.5f * sin((t * 2 * PI).toFloat())
    drawCircle(Brush.radialGradient(listOf(Palette.Sunset.copy(alpha = 0.6f * glow), Color.Transparent), c, r * 3), r * 3, c)
    val gem = Path().apply {
        moveTo(c.x, c.y - r); lineTo(c.x + r * 0.8f, c.y - r * 0.2f); lineTo(c.x + r * 0.5f, c.y + r)
        lineTo(c.x - r * 0.5f, c.y + r); lineTo(c.x - r * 0.8f, c.y - r * 0.2f); close()
    }
    drawPath(gem, Brush.linearGradient(listOf(Color(0xFF3E6F73), Palette.Lake, Palette.Sunset.copy(alpha = 0.5f + glow * 0.5f), Color(0xFF3B4C6B)), c - Offset(r, r), c + Offset(r, r)))
    drawPath(gem, Color.White.copy(alpha = 0.4f), style = Stroke(2f))
}

private fun DrawScope.labradorite(t: Float) {
    bg(Color(0xFF233130), Color(0xFF3A4E4D))
    labradoriteGem(center, size.minDimension * 0.22f, t)
    val rnd = Random(21)
    repeat(18) { star(Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height), size.minDimension * 0.015f, Palette.Amber.copy(alpha = 0.7f), t + it * 0.07f) }
}

private fun DrawScope.crystals(t: Float) {
    bg(Color(0xFFF3EEE6), Color(0xFFDCCFBF))
    val w = size.width; val h = size.height
    drawRoundRect(Color(0xFF8C6D53), Offset(w * 0.05f, h * 0.72f), Size(w * 0.9f, h * 0.1f), CornerRadius(10f))
    fun shard(x: Float, hh: Float, ww: Float, col: Color) {
        val p = Path().apply { moveTo(x, h * 0.72f); lineTo(x + ww * 0.15f, h * 0.72f - hh); lineTo(x + ww * 0.5f, h * 0.72f - hh * 1.15f); lineTo(x + ww * 0.85f, h * 0.72f - hh); lineTo(x + ww, h * 0.72f); close() }
        drawPath(p, col)
        drawPath(p, Color.White.copy(alpha = 0.5f), style = Stroke(2f))
    }
    shard(w * 0.1f, h * 0.22f, w * 0.14f, Color(0xFF2B2B2B))          // 黑碧璽
    shard(w * 0.26f, h * 0.32f, w * 0.16f, Color(0xCCB9E0C9))          // 綠幽靈
    shard(w * 0.44f, h * 0.18f, w * 0.14f, Color(0xFF6FC1BE))          // 天河石
    shard(w * 0.6f, h * 0.36f, w * 0.13f, Color(0xDDF4F4F4))           // 白水晶
    shard(w * 0.75f, h * 0.24f, w * 0.15f, Palette.Lavender)           // 紫水晶骨幹
    drawCircle(Color(0xFFEDEDF7), w * 0.05f, Offset(w * 0.86f, h * 0.68f)) // 月光石
    labradoriteGem(Offset(w * 0.5f, h * 0.85f), w * 0.045f, t)
}

private fun DrawScope.sketchbook(t: Float) {
    bg(Color(0xFFEDE3D1), Color(0xFFDCCBAF))
    val w = size.width; val h = size.height
    drawRoundRect(Color(0xFFFFFDF9), Offset(w * 0.1f, h * 0.12f), Size(w * 0.8f, h * 0.76f), CornerRadius(12f))
    for (i in 0..8) drawCircle(Color(0xFF8C6D53), w * 0.012f, Offset(w * 0.1f, h * (0.18f + i * 0.08f)))
    val pencil = Path().apply {
        moveTo(w * 0.3f, h * 0.6f); cubicTo(w * 0.35f, h * 0.3f, w * 0.6f, h * 0.25f, w * 0.65f, h * 0.45f)
        cubicTo(w * 0.7f, h * 0.65f, w * 0.45f, h * 0.75f, w * 0.38f, h * 0.62f)
    }
    drawPath(pencil, Palette.TeaGrey, style = Stroke(3f, cap = StrokeCap.Round))
    drawCircle(Palette.Lake.copy(alpha = 0.25f), w * 0.14f, Offset(w * 0.5f, h * 0.48f))
    drawCircle(Palette.Sunset.copy(alpha = 0.25f), w * 0.08f, Offset(w * 0.6f, h * 0.38f))
    val p = (t % 1f)
    drawLine(Palette.Amber, Offset(w * (0.65f + p * 0.05f), h * 0.7f), Offset(w * (0.85f + p * 0.05f), h * 0.85f), w * 0.02f, StrokeCap.Round)
}

private fun DrawScope.sukiyaki(t: Float) {
    bg(Color(0xFF3B2A22), Color(0xFF5C4433))
    val c = center; val r = size.minDimension * 0.38f
    drawCircle(Color(0xFF2B2B2B), r, c)
    drawCircle(Color(0xFF7A4A2A), r * 0.88f, c)
    drawRoundRect(Color(0xFFF6F1E7), Offset(c.x - r * 0.6f, c.y - r * 0.45f), Size(r * 0.4f, r * 0.3f), CornerRadius(6f))
    drawOval(Color(0xFFE5C9A0), Offset(c.x + r * 0.05f, c.y - r * 0.5f), Size(r * 0.5f, r * 0.22f))
    drawOval(Color(0xFFE5C9A0), Offset(c.x + r * 0.1f, c.y + r * 0.1f), Size(r * 0.45f, r * 0.2f))
    drawCircle(Color(0xFFF5D06B), r * 0.13f, Offset(c.x - r * 0.3f, c.y + r * 0.3f))
    drawRoundRect(Palette.Duheng, Offset(c.x - r * 0.1f, c.y + r * 0.45f), Size(r * 0.5f, r * 0.08f), CornerRadius(4f))
    steam(c.x, c.y - r * 0.9f, t)
}

private fun DrawScope.moonLake(t: Float) {
    bg(Color(0xFF1B2A3A), Color(0xFF2E4F4F))
    val w = size.width; val h = size.height
    drawCircle(Color(0xFFF7F3E3), w * 0.12f, Offset(w * 0.7f, h * 0.25f))
    drawCircle(Color(0x33F7F3E3), w * 0.2f, Offset(w * 0.7f, h * 0.25f))
    drawRect(Color(0xFF2A4A55), Offset(0f, h * 0.6f), Size(w, h * 0.4f))
    for (i in 0..6) {
        val y = h * (0.65f + i * 0.05f)
        val off = sin(((t + i * 0.13f) * 2 * PI).toFloat()) * w * 0.03f
        drawLine(Color(0x66F7F3E3), Offset(w * 0.6f + off, y), Offset(w * 0.8f + off, y), 2f)
    }
    val m = Path().apply { moveTo(0f, h * 0.6f); lineTo(w * 0.2f, h * 0.38f); lineTo(w * 0.38f, h * 0.6f); close(); moveTo(w * 0.25f, h * 0.6f); lineTo(w * 0.45f, h * 0.45f); lineTo(w * 0.62f, h * 0.6f); close() }
    drawPath(m, Color(0xFF16232B))
}

private fun DrawScope.pinkySleeve(t: Float) {
    bg(Palette.Mist, Color(0xFFD6CDEA))
    val w = size.width; val h = size.height
    drawRoundRect(Palette.Holly, Offset(w * 0.05f, h * 0.35f), Size(w * 0.45f, h * 0.3f), CornerRadius(w * 0.08f))
    drawRoundRect(Palette.Lake, Offset(w * 0.55f, h * 0.38f), Size(w * 0.42f, h * 0.28f), CornerRadius(w * 0.08f))
    val tug = sin((t * 2 * PI).toFloat()) * w * 0.01f
    drawOval(Color(0xFFF6E3D3), Offset(w * 0.44f + tug, h * 0.46f), Size(w * 0.16f, h * 0.08f))
    drawArc(Color(0xFFF6E3D3), 180f, 200f, false, Offset(w * 0.55f + tug, h * 0.42f), Size(w * 0.08f, h * 0.08f), style = Stroke(w * 0.025f, cap = StrokeCap.Round))
    star(Offset(w * 0.5f, h * 0.25f), w * 0.04f, Palette.Sunset, t)
}
