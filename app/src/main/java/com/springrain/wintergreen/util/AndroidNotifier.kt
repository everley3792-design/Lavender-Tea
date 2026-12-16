package com.springrain.wintergreen.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.springrain.wintergreen.MainActivity
import com.springrain.wintergreen.R
import com.springrain.wintergreen.domain.engine.InteractionNotifier
import com.springrain.wintergreen.presentation.audio.SoundEffectsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/** 前景時播放音效提示；背景時發送系統通知（需 POST_NOTIFICATIONS 授權），點擊直接跳轉到對應頁面。 */
class AndroidNotifier(private val context: Context, private val sound: SoundEffectsManager) : InteractionNotifier {

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, context.getString(R.string.channel_veil_name), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.channel_veil_desc) }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun isForeground(): Boolean = runBlocking {
        withContext(Dispatchers.Main) { ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
    }

    override fun cue(cue: InteractionNotifier.Cue) {
        when (cue) {
            InteractionNotifier.Cue.MESSAGE -> sound.bubble()
            InteractionNotifier.Cue.LIKE -> sound.pop()
            InteractionNotifier.Cue.NOTIFY -> sound.chime()
            InteractionNotifier.Cue.CRYSTAL -> sound.crystal()
        }
    }

    override fun notifyFromVeil(title: String, body: String, route: String?) {
        if (isForeground()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_ROUTE, route)
        }
        val pi = PendingIntent.getActivity(context, (route ?: "").hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), n) }
    }

    companion object { const val CHANNEL = "veil_messages" }
}
