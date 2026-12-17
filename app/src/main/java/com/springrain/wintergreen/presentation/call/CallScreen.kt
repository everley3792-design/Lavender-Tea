package com.springrain.wintergreen.presentation.call

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.presentation.LocalContainer
import com.springrain.wintergreen.presentation.components.Avatar
import com.springrain.wintergreen.presentation.components.DuoButton
import com.springrain.wintergreen.presentation.components.InkDripShape
import com.springrain.wintergreen.presentation.components.RoundIconButton
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import com.springrain.wintergreen.presentation.theme.characterColors
import kotlinx.coroutines.delay

/**
 * 靈脈語音通話畫面。mode：out = 撥出、in = 接聽來電、test = 本機迴路測試。
 * 通話秒數僅以 CallManager 回報的 connectedAt（ICE 真正連線時間）計算。
 */
@Composable
fun CallScreen(nav: AppNavigator, mode: String) {
    val c = LocalContainer.current
    val ctx = LocalContext.current
    val state by c.callManager.state.collectAsStateWithLifecycle()
    val users by remember { c.users.observeUsers() }.collectAsStateWithLifecycle(emptyMap())
    val peer = users[state.peerId]
    var permissionDenied by remember { mutableStateOf(false) }
    var started by rememberSaveable(mode) { mutableStateOf(false) }

    fun begin() {
        if (started) return
        started = true
        when (mode) {
            "test" -> c.callManager.startLoopbackTest()
            "in" -> Unit
            else -> if (state.phase == CallPhase.IDLE || state.phase == CallPhase.ENDED || state.phase == CallPhase.FAILED || state.phase == CallPhase.UNCONFIGURED) c.callManager.startOutgoing()
        }
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { if (mode == "in") c.callManager.accept() else begin() } else permissionDenied = true
    }
    fun hasMic() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    LaunchedEffect(mode) {
        if (mode != "in") { if (hasMic()) begin() else perm.launch(Manifest.permission.RECORD_AUDIO) }
    }
    LaunchedEffect(state.phase) {
        if (state.phase == CallPhase.ENDED) { delay(1400); c.callManager.reset(); nav.back() }
        if (state.phase == CallPhase.IDLE && mode == "in" && started) nav.back()
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.connectedAt) { while (state.connectedAt != null) { now = System.currentTimeMillis(); delay(500) } }
    val elapsed = state.connectedAt?.let { ((now - it) / 1000).coerceAtLeast(0) }

    val colors = characterColors(state.peerId)
    Box(Modifier.fillMaxSize().background(Palette.Ink), contentAlignment = Alignment.TopCenter) {
        // 角色色的墨滴頂部：通話對象是誰，一眼可辨
        Box(Modifier.fillMaxWidth().height(380.dp).clip(InkDripShape(44.dp)).background(Brush.verticalGradient(listOf(colors.primary, colors.secondary))))
        Box(Modifier.offset(x = (-60).dp, y = 70.dp).size(140.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)).align(Alignment.TopStart))
        Box(Modifier.offset(x = 40.dp, y = 220.dp).size(90.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)).align(Alignment.TopEnd))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(48.dp))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(240.dp)) {
                Ripple(active = state.phase in setOf(CallPhase.CALLING, CallPhase.RINGING, CallPhase.CONNECTING_MEDIA, CallPhase.CONNECTING_SIGNAL, CallPhase.CONNECTED),
                    color = if (state.phase == CallPhase.CONNECTED) Palette.Bamboo else Palette.Sunset)
                Box(Modifier.size(144.dp).clip(CircleShape).background(Color.White).border(4.dp, Palette.Ink, CircleShape), contentAlignment = Alignment.Center) {
                    Avatar(if (state.isLoopback) users["everley"] else peer, 120.dp)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(if (state.isLoopback) "本機迴路測試" else peer?.displayName.orEmpty(), style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                when (state.phase) {
                    CallPhase.IDLE -> if (mode == "in") "等待來電…" else "準備穿過帷幕…"
                    CallPhase.UNCONFIGURED -> "帷幕訊號未連接（請於設定配置訊號伺服器或切換本地離線語音測試）"
                    CallPhase.CONNECTING_SIGNAL -> "連線訊號伺服器中…"
                    CallPhase.CALLING -> "撥號中，等待對方接聽…"
                    CallPhase.RINGING -> "來電：穿過帷幕的靈脈通話"
                    CallPhase.CONNECTING_MEDIA -> "交換 ICE 候選、建立音訊通道…"
                    CallPhase.CONNECTED -> elapsed?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "已連線"
                    CallPhase.ENDED -> "通話結束"
                    CallPhase.FAILED -> "帷幕訊號中斷"
                },
                color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge
            )
            if (state.message.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(state.message, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(6.dp))
            Text("訊號：${state.signalStatus.name}・ICE：${state.iceState}", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
            if (permissionDenied) {
                Spacer(Modifier.height(10.dp))
                Text("未取得麥克風權限，無法建立語音通話。", color = Palette.Sunset, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.weight(1f))

            when (state.phase) {
                CallPhase.RINGING -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RoundAction(Icons.Filled.CallEnd, "拒接", Palette.Danger) { c.callManager.decline() }
                    RoundAction(Icons.Filled.Call, "接聽", Palette.Bamboo) {
                        started = true
                        if (hasMic()) c.callManager.accept() else perm.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
                CallPhase.UNCONFIGURED, CallPhase.FAILED, CallPhase.IDLE -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (mode != "in") DuoButton("切換本地離線語音測試", {
                        c.callManager.reset(); started = false
                        if (hasMic()) { started = true; c.callManager.startLoopbackTest() } else perm.launch(Manifest.permission.RECORD_AUDIO)
                    }, color = Palette.Lake, icon = Icons.Filled.Hearing, borderColor = Color.White)
                    Spacer(Modifier.height(12.dp))
                    DuoButton("前往設定訊號伺服器", { c.callManager.reset(); nav.settings() }, color = Palette.TeaGrey, compact = true, icon = Icons.Filled.Settings, borderColor = Color.White)
                    Spacer(Modifier.height(16.dp))
                    RoundAction(Icons.Filled.Close, "關閉", Palette.WoodDeep) { c.callManager.reset(); nav.back() }
                }
                CallPhase.ENDED -> Unit
                else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RoundAction(if (state.muted) Icons.Filled.MicOff else Icons.Filled.Mic, if (state.muted) "取消靜音" else "靜音",
                        if (state.muted) Palette.Sunset else Palette.TeaGrey) { c.callManager.toggleMute() }
                    RoundAction(Icons.Filled.CallEnd, "掛斷", Palette.Danger) { c.callManager.hangUp() }
                    RoundAction(if (state.speaker) Icons.Filled.VolumeUp else Icons.Filled.Hearing, if (state.speaker) "擴音中" else "聽筒",
                        if (state.speaker) Palette.Lake else Palette.TeaGrey) { c.callManager.toggleSpeaker() }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Ripple(active: Boolean, color: Color) {
    val tr = rememberInfiniteTransition(label = "ripple")
    val p by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "p")
    Canvas(Modifier.fillMaxSize()) {
        if (!active) return@Canvas
        repeat(3) { i ->
            val t = (p + i / 3f) % 1f
            drawCircle(color.copy(alpha = (1f - t) * 0.5f), radius = size.minDimension / 4 + t * size.minDimension / 4, style = Stroke(3.dp.toPx()))
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, bg: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIconButton(icon, label, onClick, size = 70.dp, tint = Color.White, background = bg, borderColor = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}
