package com.springrain.wintergreen.di

import android.content.Context
import com.springrain.wintergreen.BuildConfig
import com.springrain.wintergreen.data.backup.BackupRepositoryImpl
import com.springrain.wintergreen.data.engine.ClaudeRemoteEngine
import com.springrain.wintergreen.data.engine.LocalOfflineEngine
import com.springrain.wintergreen.data.local.AppDatabase
import com.springrain.wintergreen.data.local.seed.DatabaseSeeder
import com.springrain.wintergreen.data.media.MediaStorage
import com.springrain.wintergreen.data.prefs.AppPreferencesDataStore
import com.springrain.wintergreen.data.remote.NetworkModule
import com.springrain.wintergreen.data.repository.*
import com.springrain.wintergreen.data.sync.SupabaseSyncRepository
import com.springrain.wintergreen.domain.engine.SystemPromptBuilder
import com.springrain.wintergreen.domain.repository.*
import com.springrain.wintergreen.domain.usecase.InteractionOrchestrator
import com.springrain.wintergreen.domain.usecase.SearchUseCase
import com.springrain.wintergreen.presentation.audio.SoundEffectsManager
import com.springrain.wintergreen.presentation.call.CallManager
import com.springrain.wintergreen.util.AndroidNotifier

/** 手動依賴注入容器（避免額外的註解處理器，讓專案更容易在任何 Android Studio 版本建置）。 */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val appContext: Context get() = app

    /** App 生命週期範圍：對方的回覆、發布後的反應不會因為離開畫面而中斷。 */
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    val database: AppDatabase = AppDatabase.build(app)
    val seeder = DatabaseSeeder(database)
    val settings: SettingsRepository = AppPreferencesDataStore(app)

    val users: UserRepository = UserRepositoryImpl(database.userDao())
    val social: SocialRepository = SocialRepositoryImpl(database.postDao(), database.interactionDao(), database.userDao(), database.activityDao())
    val stories: StoryRepository = StoryRepositoryImpl(database.storyDao(), database.reelDao(), database.userDao(), database.interactionDao())
    val messages: MessageRepository = MessageRepositoryImpl(database.messageDao())
    val memory: MemoryRepository = MemoryRepositoryImpl(database.memoryDao(), seeder)
    val backup: BackupRepository = BackupRepositoryImpl(database)

    val http = NetworkModule.okHttp(BuildConfig.DEBUG)
    val sync: SyncRepository = SupabaseSyncRepository(settings, backup, http)

    val sound = SoundEffectsManager(app)
    val notifier = AndroidNotifier(app, sound)
    val media = MediaStorage(app)

    val localEngine = LocalOfflineEngine()
    val remoteEngine = ClaudeRemoteEngine(NetworkModule.claudeProxy(http), settings)
    val promptBuilder = SystemPromptBuilder()

    val orchestrator = InteractionOrchestrator(
        settings, users, social, stories, messages, memory, localEngine, remoteEngine, promptBuilder, notifier
    )
    val search = SearchUseCase(social, memory, messages)

    val callManager = CallManager(app, settings, messages, http)
}
