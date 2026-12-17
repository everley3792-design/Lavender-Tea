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

/** 一般內容卡片：沿用「雙子手把」立體卡片（白底、墨藍描線、底部厚度）。 */
@Composable
fun ParchmentCard(modifier: Modifier = Modifier, corner: Dp = 24.dp, stitched: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    DuoCard(modifier, color = if (stitched) Palette.Peach else Palette.Parchment, corner = corner, depth = 4.dp, content = content)
}

/** 分隔線：圓頭粗線，中間一顆角色色圓點。 */
@Composable
fun StitchDivider(modifier: Modifier = Modifier, color: Color = Palette.Stitch) {
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val y = size.height / 2
        val w = 2.dp.toPx()
        drawLine(color, Offset(w, y), Offset(size.width / 2 - 10.dp.toPx(), y), w, StrokeCap.Round)
        drawLine(color, Offset(size.width / 2 + 10.dp.toPx(), y), Offset(size.width - w, y), w, StrokeCap.Round)
        drawCircle(Palette.Amber, 3.5.dp.toPx(), Offset(size.width / 2, y))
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

/** 頭像：照片或角色色底＋首字；ring = 有限動時的雙色旋轉外框，墨藍描線維持一致的插畫感。 */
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
    val rot by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "rot")
    val outer = size + if (ring) 10.dp else 0.dp
    Box(modifier.size(outer), contentAlignment = Alignment.Center) {
        if (ring) {
            Canvas(Modifier.matchParentSize()) {
                val stroke = 3.5.dp.toPx()
                val r = this.size.minDimension / 2 - stroke / 2
                if (unseen) rotateDraw(rot) { drawCircle(Brush.sweepGradient(Palette.veilRing), radius = r, style = Stroke(stroke)) }
                else drawCircle(Palette.Stitch, radius = r, style = Stroke(stroke))
            }
        }
        Box(
            Modifier.size(size).clip(CircleShape).background(colors.soft).border(if (size > 32.dp) 2.dp else 1.5.dp, Palette.Ink, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (user?.avatarUri != null) {
                AsyncImage(user.avatarUri, contentDescription = user.displayName, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            } else {
                // 雙色半圓：角色色在下，像手把握把
                Canvas(Modifier.matchParentSize()) {
                    drawArc(colors.primary, 20f, 140f, useCenter = false, topLeft = Offset(0f, this.size.height * 0.05f), size = this.size)
                }
                Text(
                    text = if (user?.id == "rainne") "霖" else "冬",
                    color = Palette.Ink, fontWeight = FontWeight.Black,
                    fontSize = (size.value * 0.4f).sp, style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

/** 位面座標標籤：表層界用珊瑚、裡世界用湖光藍的小膠囊。 */
@Composable
fun RealmTag(text: String, modifier: Modifier = Modifier) {
    val inner = text.startsWith("裡")
    val c = if (inner) Palette.Lake else Palette.Sunset
    Row(
        modifier.clip(CircleShape).background(if (inner) Palette.MoonWhite else Palette.Peach).border(1.5.dp, c, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(7.dp)) { drawCircle(c) }
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = Palette.Ink, maxLines = 1)
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(Palette.Peach).border(2.dp, Palette.Ink, CircleShape), contentAlignment = Alignment.Center) {
            LeafVein(Modifier.size(36.dp), Palette.Bamboo)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.WoodDeep, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = Palette.Wood, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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
