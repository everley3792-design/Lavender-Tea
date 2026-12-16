package com.springrain.wintergreen.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate as rotateDraw
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.springrain.wintergreen.domain.model.UserProfile
import com.springrain.wintergreen.presentation.theme.Palette
import com.springrain.wintergreen.presentation.theme.characterColors

/** 羊皮紙卡片：柔和擴散陰影 + 手工縫線內框。 */
@Composable
fun ParchmentCard(modifier: Modifier = Modifier, corner: Dp = 20.dp, stitched: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.shadow(6.dp, RoundedCornerShape(corner), ambientColor = Palette.Wood.copy(alpha = 0.25f), spotColor = Palette.Wood.copy(alpha = 0.2f)),
        shape = RoundedCornerShape(corner),
        color = Palette.Parchment
    ) {
        Column(
            Modifier.then(
                if (stitched) Modifier.drawBehind {
                    val inset = 6.dp.toPx()
                    drawRoundRect(
                        Palette.Stitch, topLeft = Offset(inset, inset),
                        size = size.copy(width = size.width - inset * 2, height = size.height - inset * 2),
                        cornerRadius = CornerRadius((corner - 4.dp).toPx()),
                        style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                    )
                } else Modifier
            ),
            content = content
        )
    }
}

/** 手工縫線分隔線，中間點綴一片杜蘅葉。 */
@Composable
fun StitchDivider(modifier: Modifier = Modifier, color: Color = Palette.Stitch) {
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val y = size.height / 2
        drawLine(color, Offset(0f, y), Offset(size.width * 0.44f, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
        drawLine(color, Offset(size.width * 0.56f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
        val cx = size.width / 2
        val leaf = Path().apply {
            moveTo(cx - 14f, y); quadraticTo(cx, y - 14f, cx + 14f, y); quadraticTo(cx, y + 14f, cx - 14f, y); close()
        }
        drawPath(leaf, Palette.Duheng)
        drawLine(Palette.Holly.copy(alpha = 0.5f), Offset(cx - 12f, y), Offset(cx + 12f, y), 1.5f)
    }
}

/** 植物葉脈裝飾（卡片角落用）。 */
@Composable
fun LeafVein(modifier: Modifier = Modifier, color: Color = Palette.Duheng.copy(alpha = 0.5f)) {
    val tr = rememberInfiniteTransition(label = "leaf")
    val sway by tr.animateFloat(-4f, 4f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
    Canvas(modifier.size(36.dp).rotate(sway)) {
        val p = Path().apply {
            moveTo(size.width * 0.1f, size.height * 0.9f)
            quadraticTo(size.width * 0.1f, size.height * 0.1f, size.width * 0.9f, size.height * 0.1f)
            quadraticTo(size.width * 0.9f, size.height * 0.9f, size.width * 0.1f, size.height * 0.9f)
        }
        drawPath(p, color)
        drawLine(Palette.Holly.copy(alpha = 0.4f), Offset(size.width * 0.12f, size.height * 0.88f), Offset(size.width * 0.85f, size.height * 0.15f), 2f, StrokeCap.Round)
        for (i in 1..3) {
            val k = i / 4f
            val bx = size.width * (0.12f + 0.73f * k); val by = size.height * (0.88f - 0.73f * k)
            drawLine(Palette.Holly.copy(alpha = 0.3f), Offset(bx, by), Offset(bx + size.width * 0.12f, by + size.height * 0.02f), 1.5f)
            drawLine(Palette.Holly.copy(alpha = 0.3f), Offset(bx, by), Offset(bx - size.width * 0.02f, by - size.height * 0.12f), 1.5f)
        }
    }
}

/** 晶石微光閃爍指示器：用於連線狀態、未讀與 AI 模式。 */
@Composable
fun CrystalGlow(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp, pulsing: Boolean = true) {
    val tr = rememberInfiniteTransition(label = "glow")
    val a by tr.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
    val alpha = if (pulsing) a else 1f
    Canvas(modifier.size(size * 2)) {
        val c = center
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.5f * alpha), Color.Transparent), c, this.size.minDimension / 2), this.size.minDimension / 2, c)
        val r = this.size.minDimension / 4
        val gem = Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r * 0.75f, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r * 0.75f, c.y); close() }
        drawPath(gem, color.copy(alpha = 0.6f + 0.4f * alpha))
        drawPath(gem, Color.White.copy(alpha = 0.5f), style = Stroke(1f))
    }
}

/** 頭像：有照片就顯示照片，否則以角色代表色 + 首字呈現；可加「跨界靈脈呼吸漸層」限動圓環。 */
@Composable
fun Avatar(
    user: UserProfile?,
    size: Dp = 40.dp,
    ring: Boolean = false,
    unseen: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = characterColors(user?.id ?: "everley")
    val tr = rememberInfiniteTransition(label = "ring")
    val rot by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "rot")
    val breathe by tr.animateFloat(0.92f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    Box(modifier.size(size + if (ring) 8.dp else 0.dp), contentAlignment = Alignment.Center) {
        if (ring) {
            Canvas(Modifier.matchParentSize()) {
                val stroke = 3.dp.toPx() * (if (unseen) breathe else 0.7f)
                if (unseen) {
                    rotateDraw(rot) {
                        drawCircle(Brush.sweepGradient(Palette.veilRing), radius = this.size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
                    }
                } else drawCircle(Palette.Stitch, radius = this.size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            }
        }
        Box(
            Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(colors.primary, colors.secondary)))
                .border(2.dp, Palette.Parchment, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (user?.avatarUri != null) {
                AsyncImage(user.avatarUri, contentDescription = user.displayName, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            } else {
                Text(
                    text = if (user?.id == "rainne") "霖" else "冬",
                    color = Palette.Parchment, fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.42f).sp, style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

/** 位面座標標籤。 */
@Composable
fun RealmTag(text: String, modifier: Modifier = Modifier) {
    val inner = text.startsWith("裡")
    Row(
        modifier.clip(RoundedCornerShape(50)).background(if (inner) Palette.MoonWhite else Color(0xFFF6E7D6)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CrystalGlow(if (inner) Palette.Lake else Palette.Sunset, size = 5.dp, pulsing = false)
        Spacer(Modifier.width(2.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = if (inner) Palette.Lake else Palette.Wood)
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LeafVein(Modifier.size(48.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.WoodDeep)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = Palette.Wood)
    }
}

fun relativeTime(ts: Long, now: Long = System.currentTimeMillis()): String {
    val d = (now - ts).coerceAtLeast(0) / 1000
    return when {
        d < 60 -> "剛剛"
        d < 3600 -> "${d / 60} 分鐘前"
        d < 86400 -> "${d / 3600} 小時前"
        d < 7 * 86400 -> "${d / 86400} 天前"
        else -> java.text.SimpleDateFormat("M月d日", java.util.Locale.TRADITIONAL_CHINESE).format(java.util.Date(ts))
    }
}

fun clockTime(ts: Long): String = java.text.SimpleDateFormat("HH:mm", java.util.Locale.TRADITIONAL_CHINESE).format(java.util.Date(ts))
