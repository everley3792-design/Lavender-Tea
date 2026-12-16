package com.springrain.wintergreen.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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

/** 頂部快速控制列：身份切換（Everley ⇄ Rainne）＋ 雙模式切換（本地 ⇄ AI）。 */
@Composable
fun ModeControlBar(
    identity: Identity,
    mode: AppMode,
    onIdentity: (Identity) -> Unit,
    onMode: (AppMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        SegmentedPill(
            left = "冬青 Everley", right = "霖蘅 Rainne",
            leftSelected = identity == Identity.EVERLEY,
            leftColor = Palette.Holly, rightColor = Palette.Lake,
            onLeft = { onIdentity(Identity.EVERLEY) }, onRight = { onIdentity(Identity.RAINNE) },
            modifier = Modifier.weight(1.25f)
        )
        Spacer(Modifier.width(8.dp))
        SegmentedPill(
            left = "本地手帳", right = "AI 互動",
            leftSelected = mode == AppMode.LOCAL,
            leftColor = Palette.Wood, rightColor = Palette.Lavender,
            onLeft = { onMode(AppMode.LOCAL) }, onRight = { onMode(AppMode.AI) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun SegmentedPill(
    left: String, right: String, leftSelected: Boolean, leftColor: Color, rightColor: Color,
    onLeft: () -> Unit, onRight: () -> Unit, modifier: Modifier = Modifier
) {
    Row(modifier.height(36.dp).clip(RoundedCornerShape(50)).background(Palette.Linen).padding(3.dp)) {
        listOf(true, false).forEach { isLeft ->
            val selected = isLeft == leftSelected
            val bg by animateColorAsState(if (selected) (if (isLeft) leftColor else rightColor) else Color.Transparent, label = "seg")
            val elev by animateDpAsState(if (selected) 2.dp else 0.dp, spring(), label = "elev")
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50)).background(bg)
                    .clickable { if (isLeft) onLeft() else onRight() }.padding(horizontal = 4.dp, vertical = elev / 4),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isLeft) left else right, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    color = if (selected) Palette.Parchment else Palette.Wood, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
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
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(16.dp))
                .background(Palette.Mist).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.CloudOff, null, tint = Palette.Lavender, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("世界帷幕訊號微弱（後端未連線）", style = MaterialTheme.typography.labelLarge, color = Palette.WoodDeep)
                Text(reason, style = MaterialTheme.typography.bodySmall, color = Palette.Wood, maxLines = 2)
            }
            TextButton(onClick = onSwitchLocal) { Text("切回本地", color = Palette.Holly) }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Close, "關閉", tint = Palette.Wood) }
        }
    }
}
