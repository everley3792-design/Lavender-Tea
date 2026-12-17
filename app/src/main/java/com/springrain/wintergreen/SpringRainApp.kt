package com.springrain.wintergreen

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.AppMode
import com.springrain.wintergreen.worker.AutonomousBehaviorWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SpringRainApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch { container.seeder.seedIfEmpty() }

        // 音效設定即時套用
        appScope.launch { container.settings.settings.collect { container.sound.apply(it) } }

        // AI 模式 + 自主互動開啟時才排程 WorkManager
        appScope.launch {
            container.settings.settings
                .map { it.mode == AppMode.AI && it.autonomousEnabled }
                .distinctUntilChanged()
                .collect { on ->
                    // WorkManager 未初始化（例如測試環境）時不應讓整個 App 崩潰
                    runCatching { if (on) AutonomousBehaviorWorker.schedule(this@SpringRainApp) else AutonomousBehaviorWorker.cancel(this@SpringRainApp) }
                        .onFailure { android.util.Log.w("SpringRainApp", "排程自主互動失敗", it) }
                }
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = container.sound.setForeground(true)
            override fun onStop(owner: LifecycleOwner) = container.sound.setForeground(false)
        })
    }
}
