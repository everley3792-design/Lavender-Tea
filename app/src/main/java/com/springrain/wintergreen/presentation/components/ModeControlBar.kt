package com.springrain.wintergreen.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.springrain.wintergreen.domain.model.AppMode
import com.springrain.wintergreen.domain.model.Identity
import com.springrain.wintergreen.domain.usecase.VeilSignal
import com.springrain.wintergreen.presentation.theme.Palette

/**
 * 頂部快速控制列：左右兩半手把組成的身份切換（冬青＝左、霖蘅＝右），旁邊是本地／AI 模式撥桿。
 * 被選中的那半會「浮起」並填滿角色色，另一半退成淺色。
 */
@Composable
fun ModeControlBar(
    identity: Identity,
    mode: AppMode,
    onIdentity: (Identity) -> Unit,
    onMode: (AppMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        DuoSwitcher(identity, onIdentity, Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        ModeToggle(mode, onMode)
    }
}

/** 左右手把身份切換。 */
@Composable
fun DuoSwitcher(identity: Identity, onIdentity: (Identity) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.height(48.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ControllerHalf("冬青", "Everley", Palette.Sunset, Palette.Peach, left = true, selected = identity == Identity.EVERLEY,
            onClick = { onIdentity(Identity.EVERLEY) }, modifier = Modifier.weight(1f))
        ControllerHalf("霖蘅", "Rainne", Palette.Lake, Palette.MoonWhite, left = false, selected = identity == Identity.RAINNE,
            onClick = { onIdentity(Identity.RAINNE) }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ControllerHalf(title: String, sub: String, color: Color, soft: Color, left: Boolean, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val outer = 24.dp; val inner = 8.dp
    val shape = if (left) RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner)
    else RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer)
    val bg by animateColorAsState(if (selected) color else soft, label = "half")
    val lift by animateDpAsState(if (selected) 0.dp else 3.dp, spring(dampingRatio = 0.5f), label = "lift")
    Box(modifier.fillMaxHeight()) {
        Box(Modifier.matchParentSize().padding(top = 3.dp).clip(shape).background(Palette.Ink))
        Row(
            Modifier.fillMaxWidth().fillMaxHeight().padding(bottom = 3.dp).offset(y = lift).duoPress(pressedScale = 0.96f, onClick = onClick)
                .clip(shape).background(bg).border(2.dp, Palette.Ink, shape).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (left) Arrangement.Start else Arrangement.End
        ) {
            // 類比搖桿／按鍵裝飾：左半在左、右半在右
            if (left) { Stick(selected); Spacer(Modifier.width(8.dp)) }
            Column(horizontalAlignment = if (left) Alignment.Start else Alignment.End) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else Palette.Ink, maxLines = 1)
                Text(sub, style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White.copy(alpha = 0.85f) else Palette.Wood, maxLines = 1)
            }
            if (!left) { Spacer(Modifier.width(8.dp)); Stick(selected) }
        }
    }
}

@Composable
private fun Stick(selected: Boolean) {
    Box(
        Modifier.size(18.dp).clip(CircleShape).background(if (selected) Palette.Ink else Palette.Parchment).border(2.dp, Palette.Ink, CircleShape),
        contentAlignment = Alignment.Center
    ) { Box(Modifier.size(6.dp).clip(CircleShape).background(if (selected) Color.White else Palette.Stitch)) }
}

/** 本地／AI 模式撥桿。 */
@Composable
fun ModeToggle(mode: AppMode, onMode: (AppMode) -> Unit, modifier: Modifier = Modifier) {
    val ai = mode == AppMode.AI
    val knob by animateDpAsState(if (ai) 40.dp else 0.dp, spring(dampingRatio = 0.55f, stiffness = 500f), label = "knob")
    val track by animateColorAsState(if (ai) Palette.Lavender else Palette.Parchment, label = "track")
    Column(modifier.duoPress(role = Role.Switch) { onMode(if (ai) AppMode.LOCAL else AppMode.AI) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(width = 80.dp, height = 40.dp).clip(CircleShape).background(track).border(2.dp, Palette.Ink, CircleShape).padding(4.dp)) {
            Box(
                Modifier.offset(x = knob).size(width = 32.dp, height = 32.dp).clip(CircleShape).background(if (ai) Color.White else Palette.Ink),
                contentAlignment = Alignment.Center
            ) {
                Icon(if (ai) Icons.Outlined.AutoAwesome else Icons.Outlined.Book, null, tint = if (ai) Palette.Lavender else Color.White, modifier = Modifier.size(18.dp))
            }
            Text(if (ai) "AI" else "手帳", style = MaterialTheme.typography.labelSmall, color = if (ai) Color.White else Palette.Ink,
                modifier = Modifier.align(if (ai) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 6.dp))
        }
    }
}

/** 二選一膠囊（設定頁用）：墨藍描線外框，選中段填色。 */
@Composable
fun SegmentedPill(
    left: String, right: String, leftSelected: Boolean, leftColor: Color, rightColor: Color,
    onLeft: () -> Unit, onRight: () -> Unit, modifier: Modifier = Modifier
) {
    Row(modifier.height(44.dp).clip(CircleShape).background(Palette.Parchment).border(2.dp, Palette.Ink, CircleShape).padding(4.dp)) {
        listOf(true, false).forEach { isLeft ->
            val selected = isLeft == leftSelected
            val bg by animateColorAsState(if (selected) (if (isLeft) leftColor else rightColor) else Color.Transparent, label = "seg")
            Box(
                Modifier.weight(1f).fillMaxHeight().duoPress(pressedScale = 0.96f, role = Role.Tab) { if (isLeft) onLeft() else onRight() }
                    .clip(CircleShape).background(bg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isLeft) left else right, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    color = if (selected) Color.White else Palette.Wood
                )
            }
        }
    }
}

/** 「世界帷幕訊號微弱」溫和提示，附一鍵切回本地模式。 */
@Composable
fun VeilSignalBanner(signal: VeilSignal, onSwitchLocal: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(signal is VeilSignal.Weak, enter = expandVertically(), exit = shrinkVertically(), modifier = modifier) {
        val reason = (signal as? VeilSignal.Weak)?.reason.orEmpty()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(20.dp))
                .background(Palette.Mist).border(2.dp, Palette.Ink, RoundedCornerShape(20.dp)).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.CloudOff, null, tint = Palette.Lavender, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("世界帷幕訊號微弱（後端未連線）", style = MaterialTheme.typography.labelLarge, color = Palette.WoodDeep)
                Text(reason, style = MaterialTheme.typography.bodySmall, color = Palette.Wood, maxLines = 2)
            }
            DuoButton("切回本地", onSwitchLocal, compact = true, color = Palette.Lavender)
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Close, "關閉", tint = Palette.Wood) }
        }
    }
}
