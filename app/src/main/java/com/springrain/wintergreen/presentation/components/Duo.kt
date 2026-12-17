package com.springrain.wintergreen.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.springrain.wintergreen.presentation.LocalContainer
import com.springrain.wintergreen.presentation.theme.LocalActiveColors
import com.springrain.wintergreen.presentation.theme.Palette

/* ───────────────────────── 按壓手感 ───────────────────────── */

/**
 * 實體按鍵手感：按下時回彈縮放、輕觸震動並播放點擊音效。
 * 取代 clickable 的預設水波紋，讓所有可點元素有一致的「喀」一聲回饋。
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.duoPress(
    enabled: Boolean = true,
    sound: Boolean = true,
    pressedScale: Float = 0.94f,
    role: Role = Role.Button,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "press")
    val haptic = LocalHapticFeedback.current
    val sfx = LocalContainer.current.sound
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = source, indication = null, enabled = enabled, role = role,
            onLongClick = onLongClick?.let { { haptic.performHapticFeedback(HapticFeedbackType.LongPress); it() } },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (sound) sfx.tap()
                onClick()
            }
        )
}

/* ───────────────────────── 卡片與按鈕 ───────────────────────── */

/**
 * 立體卡片：白底、墨藍描線、底部實心「厚度」。可點擊時按下會往下沉，像按下一顆鍵帽。
 */
@Composable
fun DuoCard(
    modifier: Modifier = Modifier,
    color: Color = Palette.Parchment,
    borderColor: Color = Palette.Ink,
    corner: Dp = 24.dp,
    depth: Dp = 4.dp,
    borderWidth: Dp = 2.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink by animateDpAsState(if (pressed && onClick != null) depth else 0.dp, spring(stiffness = 900f), label = "sink")
    val haptic = LocalHapticFeedback.current
    val sfx = LocalContainer.current.sound
    val shape = RoundedCornerShape(corner)
    @OptIn(ExperimentalFoundationApi::class)
    val clickMod = if (onClick != null) Modifier.combinedClickable(
        interactionSource = source, indication = null,
        onLongClick = onLongClick?.let { { haptic.performHapticFeedback(HapticFeedbackType.LongPress); it() } },
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); sfx.tap(); onClick() }
    ) else Modifier
    Box(modifier.padding(bottom = depth), propagateMinConstraints = true) {
        // 厚度層
        Box(Modifier.matchParentSize().offset(y = depth).clip(shape).background(borderColor))
        Column(
            Modifier
                .offset(y = sink)
                .clip(shape)
                .background(color)
                .border(borderWidth, borderColor, shape)
                .then(clickMod),
            content = content
        )
    }
}

/** 主要膠囊按鈕（實心、帶厚度）。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DuoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalActiveColors.current.primary,
    contentColor: Color = Color.White,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
    borderColor: Color = Palette.Ink
) {
    val bg = if (enabled) color else Palette.Stitch
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth = if (compact) 3.dp else 4.dp
    val sink by animateDpAsState(if (pressed && enabled) depth else 0.dp, spring(stiffness = 900f), label = "sink")
    val haptic = LocalHapticFeedback.current
    val sfx = LocalContainer.current.sound
    Box(modifier.padding(bottom = depth), propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().offset(y = depth).clip(CircleShape).background(borderColor))
        Row(
            Modifier.offset(y = sink).clip(CircleShape).background(bg).border(2.dp, borderColor, CircleShape)
                .combinedClickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); sfx.pop(); onClick()
                })
                .padding(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 8.dp else 13.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) { Icon(icon, null, tint = if (enabled) contentColor else Palette.Wood, modifier = Modifier.size(if (compact) 16.dp else 20.dp)); Spacer(Modifier.width(6.dp)) }
            Text(text, color = if (enabled) contentColor else Palette.Wood, style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** 次要膠囊按鈕（白底描線）。 */
@Composable
fun DuoOutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, compact: Boolean = false) =
    DuoButton(text, onClick, modifier, color = Palette.Parchment, contentColor = Palette.Ink, icon = icon, enabled = enabled, compact = compact)

/** 篩選膠囊：選取時墨藍實心，未選時白底描線。 */
@Composable
fun DuoChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val bg by animateColorAsState(if (selected) Palette.Ink else Palette.Parchment, label = "chip")
    val fg = if (selected) Color.White else Palette.Ink
    Row(
        modifier.duoPress(role = Role.Tab, onClick = onClick).clip(CircleShape).background(bg).border(2.dp, Palette.Ink, CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** 圓形捷徑鍵（首頁底部一排）：白底描線，圖示用角色色，可帶未讀數。 */
@Composable
fun RoundShortcut(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier, badge: Int = 0) {
    Column(modifier.width(68.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(
                Modifier.size(56.dp).duoPress(onClick = onClick).clip(CircleShape).background(Palette.Parchment).border(2.dp, Palette.Ink, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(icon, label, tint = tint, modifier = Modifier.size(26.dp)) }
            if (badge > 0) CountBadge(badge, Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.Ink, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).clip(CircleShape).background(Palette.Heart).border(2.dp, Palette.Parchment, CircleShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) { Text(if (count > 99) "99+" else "$count", color = Color.White, style = MaterialTheme.typography.labelSmall) }
}

/** 圓形圖示鍵（頂列用）：描線圓框。 */
@Composable
fun RoundIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                    tint: Color = Palette.Ink, background: Color = Palette.Parchment, size: Dp = 42.dp, badge: Int = 0,
                    borderColor: Color = Palette.Ink) {
    Box(modifier) {
        Box(
            Modifier.size(size).duoPress(onClick = onClick).clip(CircleShape).background(background).border(if (size > 56.dp) 3.dp else 2.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f)) }
        if (badge > 0) CountBadge(badge, Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp))
    }
}

/* ───────────────────────── 焦點磚塊 ───────────────────────── */

/**
 * 主畫面磚塊：方形大圓角，被選中時外圍出現呼吸脈動的角色色焦點框（像遊戲主選單的游標）。
 */
@Composable
fun FocusTile(
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    corner: Dp = 22.dp,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = LocalActiveColors.current.primary
    val tr = rememberInfiniteTransition(label = "focus")
    val pulse by tr.animateFloat(0.45f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val ring by animateDpAsState(if (focused) 4.dp else 0.dp, spring(dampingRatio = 0.5f), label = "ring")
    Box(
        modifier
            .drawBehind {
                if (ring > 0.dp) {
                    val pad = 5.dp.toPx()
                    drawRoundRect(
                        accent.copy(alpha = pulse), topLeft = Offset(-pad, -pad), size = Size(size.width + pad * 2, size.height + pad * 2),
                        cornerRadius = CornerRadius((corner + 5.dp).toPx()), style = Stroke(ring.toPx())
                    )
                }
            }
            .duoPress(pressedScale = 0.95f, onLongClick = onLongClick, onClick = onClick)
            .clip(RoundedCornerShape(corner))
            .border(2.dp, Palette.Ink, RoundedCornerShape(corner)),
        content = content
    )
}

/* ───────────────────────── 標題與外形 ───────────────────────── */

/** 區段標題：粗體 + 角色色小膠囊，右側可放「查看全部」。 */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    val accent = LocalActiveColors.current.primary
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 6.dp, height = 18.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, style = MaterialTheme.typography.labelMedium, color = Palette.Wood, modifier = Modifier.duoPress(onClick = onAction).padding(4.dp))
        }
    }
}

/**
 * 墨水滴落外形：底邊有數個圓潤水滴，用於個人頁與通話頁的深色頁首（參考墨跡插畫風）。
 */
class InkDripShape(private val dripHeight: Dp = 28.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val d = with(density) { dripHeight.toPx() }
        val base = size.height - d
        val w = size.width
        val p = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, base)
            // 由右至左：大滴、波、小滴、波、長滴
            cubicTo(w * 0.95f, base, w * 0.93f, base + d * 0.9f, w * 0.86f, base + d * 0.9f)
            cubicTo(w * 0.80f, base + d * 0.9f, w * 0.80f, base, w * 0.74f, base)
            cubicTo(w * 0.66f, base, w * 0.62f, base + d * 0.35f, w * 0.55f, base + d * 0.35f)
            cubicTo(w * 0.48f, base + d * 0.35f, w * 0.46f, base, w * 0.40f, base)
            cubicTo(w * 0.33f, base, w * 0.33f, base + d, w * 0.26f, base + d)
            cubicTo(w * 0.19f, base + d, w * 0.20f, base, w * 0.12f, base)
            cubicTo(w * 0.06f, base, w * 0.05f, base + d * 0.5f, 0f, base + d * 0.5f)
            close()
        }
        return Outline.Generic(p)
    }
}

/** 頂列右側狀態：目前時間 + 帷幕訊號強度（本地模式時顯示手帳圖示）。 */
@Composable
fun StatusCluster(aiMode: Boolean, signalWeak: Boolean, modifier: Modifier = Modifier, color: Color = Palette.Ink) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(15_000) } }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(clockTime(now), style = MaterialTheme.typography.labelLarge, color = color)
        Spacer(Modifier.width(8.dp))
        SignalBars(level = if (!aiMode) 0 else if (signalWeak) 1 else 3, color = color)
    }
}

/** 三格訊號：0 = 離線手帳模式（顯示空心圓點）。 */
@Composable
fun SignalBars(level: Int, color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(width = 20.dp, height = 14.dp)) {
        val bw = size.width / 4.5f
        if (level == 0) {
            drawCircle(color, radius = size.height / 3.2f, center = Offset(size.width / 2, size.height / 2), style = Stroke(2.dp.toPx()))
            return@Canvas
        }
        for (i in 0 until 3) {
            val h = size.height * (0.45f + 0.275f * i)
            drawRoundRect(
                if (i < level) color else color.copy(alpha = 0.25f),
                topLeft = Offset(i * bw * 1.6f, size.height - h), size = Size(bw, h), cornerRadius = CornerRadius(bw / 2)
            )
        }
    }
}

/** 粗體標籤小膠囊（例如「AI」「本地」「置頂」）。 */
@Composable
fun TagPill(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = true) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold,
        color = if (filled) Color.White else color,
        modifier = modifier.clip(CircleShape).background(if (filled) color else Color.Transparent).border(1.5.dp, if (filled) Palette.Ink else color, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}
