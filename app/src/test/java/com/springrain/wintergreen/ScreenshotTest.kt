package com.springrain.wintergreen

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * 以真實資料庫內容渲染主要畫面，輸出 PNG 供設計檢視。
 * 執行：./gradlew :app:testDebugUnitTest --tests '*ScreenshotTest*'
 * 輸出：app/build/screenshots/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun shot(name: String, route: String?, rainne: Boolean = false) {
        val app = ApplicationProvider.getApplicationContext<SpringRainApp>()
        runBlocking {
            app.container.seeder.seedIfEmpty()
            app.container.settings.update {
                it.copy(identity = if (rainne) com.springrain.wintergreen.domain.model.Identity.RAINNE else com.springrain.wintergreen.domain.model.Identity.EVERLEY)
            }
            app.container.users.observeUsers().first { it.size >= 2 }
        }
        val intent = Intent(app, MainActivity::class.java).apply { route?.let { putExtra(MainActivity.EXTRA_ROUTE, it) } }
        ActivityScenario.launch<MainActivity>(intent).use {
            repeat(40) {
                Thread.sleep(40)
                ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS)
                compose.mainClock.advanceTimeBy(100)
            }
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/screenshots/$name.png")
        }
    }

    @Test fun home() = shot("01_home", null)
    @Test fun homeRainne() = shot("02_home_rainne", null, rainne = true)
    @Test fun profile() = shot("03_profile", "me")
    @Test fun inbox() = shot("04_inbox", "inbox")
    @Test fun chat() = shot("05_chat", "chat?focus=-1")
    @Test fun explore() = shot("06_explore", "explore?q=")
    @Test fun settings() = shot("07_settings", "settings")
    @Test fun memory() = shot("08_memory", "memory")
    @Test fun activity() = shot("09_activity", "activity")
    @Test fun post() = shot("10_post", "post/1")
    @Test fun call() = shot("11_call", "call?mode=out")
    @Test fun create() = shot("12_create", "create?kind=post&editId=-1")
}
