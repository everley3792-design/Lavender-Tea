package com.springrain.wintergreen.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.springrain.wintergreen.domain.model.HeartParticle
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** 雙擊愛心彈跳 + 粒子特效（愛心／拉長石／杜蘅葉／小蘑菇）。trigger 每次改變就播放一次。 */
@Composable
fun HeartBurst(trigger: Int, particle: HeartParticle, modifier: Modifier = Modifier) {
    if (trigger == 0) return
    val scale = remember(trigger) { Animatable(0f) }
    val burst = remember(trigger) { Animatable(0f) }
    val seeds = remember(trigger) { List(10) { Random.nextFloat() } }
    LaunchedEffect(trigger) {
        launch { scale.animateTo(1.25f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)); scale.animateTo(0f, tween(260, delayMillis = 380)) }
        launch { burst.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    }
    Canvas(modifier.fillMaxSize()) {
        val c = center
        val base = size.minDimension * 0.16f
        seeds.forEachIndexed { i, s ->
            val a = (i / seeds.size.toFloat()) * 2 * PI + s
            val d = base * (0.6f + 2.4f * burst.value) * (0.7f + s * 0.6f)
            val p = Offset(c.x + cos(a).toFloat() * d, c.y + sin(a).toFloat() * d - burst.value * base * 0.8f)
            val alpha = (1f - burst.value).coerceIn(0f, 1f)
            drawParticle(particle, p, base * 0.28f * (0.6f + s), alpha, s * 360f)
        }
        scale(scale.value, c) { drawParticle(particle, c, base, 0.95f, 0f) }
    }
}

fun DrawScope.drawParticle(type: HeartParticle, c: Offset, r: Float, alpha: Float, rotation: Float) {
    rotate(rotation, c) {
        when (type) {
            HeartParticle.HEART -> drawPath(heartPath(c, r), Palette.Heart.copy(alpha = alpha))
            HeartParticle.LABRADORITE -> {
                val p = Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r * 0.8f, c.y - r * 0.1f); lineTo(c.x, c.y + r); lineTo(c.x - r * 0.8f, c.y - r * 0.1f); close() }
                drawPath(p, Palette.Sunset.copy(alpha = alpha))
                drawPath(Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r * 0.8f, c.y - r * 0.1f); lineTo(c.x, c.y); close() }, Palette.Lake.copy(alpha = alpha * 0.8f))
            }
            HeartParticle.DUHENG_LEAF -> {
                val p = Path().apply { moveTo(c.x - r, c.y); quadraticTo(c.x, c.y - r, c.x + r, c.y); quadraticTo(c.x, c.y + r, c.x - r, c.y); close() }
                drawPath(p, Palette.Duheng.copy(alpha = alpha))
                drawLine(Palette.Holly.copy(alpha = alpha * 0.6f), Offset(c.x - r, c.y), Offset(c.x + r * 0.9f, c.y), r * 0.08f)
            }
            HeartParticle.MUSHROOM -> {
                drawRect(Color(0xFFF1E9DA).copy(alpha = alpha), Offset(c.x - r * 0.25f, c.y - r * 0.1f), androidx.compose.ui.geometry.Size(r * 0.5f, r * 0.9f))
                drawArc(Color(0xFFC0563F).copy(alpha = alpha), 180f, 180f, true, Offset(c.x - r, c.y - r * 0.8f), androidx.compose.ui.geometry.Size(r * 2, r * 1.4f))
                drawCircle(Color.White.copy(alpha = alpha), r * 0.15f, Offset(c.x - r * 0.4f, c.y - r * 0.4f))
                drawCircle(Color.White.copy(alpha = alpha), r * 0.12f, Offset(c.x + r * 0.35f, c.y - r * 0.5f))
            }
        }
    }
}

fun heartPath(c: Offset, r: Float) = Path().apply {
    moveTo(c.x, c.y + r * 0.9f)
    cubicTo(c.x - r * 1.6f, c.y - r * 0.1f, c.x - r * 0.7f, c.y - r * 1.3f, c.x, c.y - r * 0.45f)
    cubicTo(c.x + r * 0.7f, c.y - r * 1.3f, c.x + r * 1.6f, c.y - r * 0.1f, c.x, c.y + r * 0.9f)
    close()
}
