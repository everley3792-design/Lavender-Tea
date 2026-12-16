package com.springrain.wintergreen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.presentation.LocalContainer
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.navigation.AppNavGraph
import com.springrain.wintergreen.presentation.navigation.MainViewModel
import com.springrain.wintergreen.presentation.theme.Palette
import com.springrain.wintergreen.presentation.theme.SpringRainTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** 從通知點進來時要前往的路由（deep link）。 */
    private val pendingRoute = MutableStateFlow<String?>(null)

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as SpringRainApp).container
        if (savedInstanceState == null) pendingRoute.value = intent?.getStringExtra(EXTRA_ROUTE)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            CompositionLocalProvider(LocalContainer provides container) {
                val main = appViewModel { MainViewModel(it) }
                val settings by main.settings.collectAsStateWithLifecycle()
                val route by pendingRoute.collectAsStateWithLifecycle()
                val s = settings
                SpringRainTheme(activeUserId = s?.identity?.userId ?: "everley") {
                    if (s == null) {
                        Box(Modifier.fillMaxSize().background(Palette.Cream), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Holly) }
                    } else {
                        AppNavGraph(main, s, route) { pendingRoute.value = null }
                    }
                }
                androidx.compose.runtime.DisposableEffect(main) {
                    val observer = object : DefaultLifecycleObserver {
                        override fun onStart(owner: LifecycleOwner) { main.onForeground() }
                        override fun onStop(owner: LifecycleOwner) { main.onBackground() }
                    }
                    lifecycle.addObserver(observer)
                    onDispose { lifecycle.removeObserver(observer) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }

    companion object { const val EXTRA_ROUTE = "route" }
}
