package com.springrain.wintergreen.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")

/**
 * Preferences DataStore：目前身份、運作模式、音效、自主互動排程、後端與訊號伺服器、雲端同步設定。
 * 注意：這裡只存放「使用者自架後端」核發給 App 的客戶端驗證 Token，Claude API Key 永遠只存在後端 .env。
 */
class AppPreferencesDataStore(private val context: Context) : SettingsRepository {

    private object K {
        val identity = stringPreferencesKey("active_identity")
        val mode = stringPreferencesKey("app_mode")
        val soundEnabled = booleanPreferencesKey("sound_enabled")
        val soundVolume = floatPreferencesKey("sound_volume")
        val ambient = stringPreferencesKey("ambient")
        val ambientVolume = floatPreferencesKey("ambient_volume")
        val heart = stringPreferencesKey("heart_particle")
        val offlineAuto = booleanPreferencesKey("offline_auto_reply")
        val autoEnabled = booleanPreferencesKey("autonomous_enabled")
        val dailyLimit = intPreferencesKey("daily_limit")
        val quietStart = intPreferencesKey("quiet_start")
        val quietEnd = intPreferencesKey("quiet_end")
        val cooldown = intPreferencesKey("cooldown_minutes")
        val backendUrl = stringPreferencesKey("backend_url")
        val backendToken = stringPreferencesKey("backend_token")
        val signalingUrl = stringPreferencesKey("signaling_url")
        val stunUrl = stringPreferencesKey("stun_url")
        val turnUrl = stringPreferencesKey("turn_url")
        val turnUser = stringPreferencesKey("turn_user")
        val turnPass = stringPreferencesKey("turn_pass")
        val cloudSync = booleanPreferencesKey("cloud_sync")
        val supabaseUrl = stringPreferencesKey("supabase_url")
        val supabaseKey = stringPreferencesKey("supabase_anon_key")
        val syncSpace = stringPreferencesKey("sync_space_id")
        val lastSync = longPreferencesKey("last_sync_at")
    }

    override val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val s = transform(prefs.toSettings())
            prefs[K.identity] = s.identity.name
            prefs[K.mode] = s.mode.name
            prefs[K.soundEnabled] = s.soundEnabled
            prefs[K.soundVolume] = s.soundVolume.coerceIn(0f, 1f)
            prefs[K.ambient] = s.ambient.name
            prefs[K.ambientVolume] = s.ambientVolume.coerceIn(0f, 1f)
            prefs[K.heart] = s.heartParticle.name
            prefs[K.offlineAuto] = s.offlineAutoReply
            prefs[K.autoEnabled] = s.autonomousEnabled
            prefs[K.dailyLimit] = s.dailyLimit.coerceIn(0, 50)
            prefs[K.quietStart] = s.quietStartHour.coerceIn(0, 23)
            prefs[K.quietEnd] = s.quietEndHour.coerceIn(0, 23)
            prefs[K.cooldown] = s.cooldownMinutes.coerceIn(15, 24 * 60)
            prefs[K.backendUrl] = s.backendUrl.trim()
            prefs[K.backendToken] = s.backendToken.trim()
            prefs[K.signalingUrl] = s.signalingUrl.trim()
            prefs[K.stunUrl] = s.stunUrl.trim()
            prefs[K.turnUrl] = s.turnUrl.trim()
            prefs[K.turnUser] = s.turnUsername
            prefs[K.turnPass] = s.turnPassword
            prefs[K.cloudSync] = s.cloudSyncEnabled
            prefs[K.supabaseUrl] = s.supabaseUrl.trim()
            prefs[K.supabaseKey] = s.supabaseAnonKey.trim()
            prefs[K.syncSpace] = s.syncSpaceId.trim()
            prefs[K.lastSync] = s.lastSyncAt
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            identity = enumOr(this[K.identity], d.identity),
            mode = enumOr(this[K.mode], d.mode),
            soundEnabled = this[K.soundEnabled] ?: d.soundEnabled,
            soundVolume = this[K.soundVolume] ?: d.soundVolume,
            ambient = enumOr(this[K.ambient], d.ambient),
            ambientVolume = this[K.ambientVolume] ?: d.ambientVolume,
            heartParticle = enumOr(this[K.heart], d.heartParticle),
            offlineAutoReply = this[K.offlineAuto] ?: d.offlineAutoReply,
            autonomousEnabled = this[K.autoEnabled] ?: d.autonomousEnabled,
            dailyLimit = this[K.dailyLimit] ?: d.dailyLimit,
            quietStartHour = this[K.quietStart] ?: d.quietStartHour,
            quietEndHour = this[K.quietEnd] ?: d.quietEndHour,
            cooldownMinutes = this[K.cooldown] ?: d.cooldownMinutes,
            backendUrl = this[K.backendUrl] ?: d.backendUrl,
            backendToken = this[K.backendToken] ?: d.backendToken,
            signalingUrl = this[K.signalingUrl] ?: d.signalingUrl,
            stunUrl = this[K.stunUrl] ?: d.stunUrl,
            turnUrl = this[K.turnUrl] ?: d.turnUrl,
            turnUsername = this[K.turnUser] ?: d.turnUsername,
            turnPassword = this[K.turnPass] ?: d.turnPassword,
            cloudSyncEnabled = this[K.cloudSync] ?: d.cloudSyncEnabled,
            supabaseUrl = this[K.supabaseUrl] ?: d.supabaseUrl,
            supabaseAnonKey = this[K.supabaseKey] ?: d.supabaseAnonKey,
            syncSpaceId = this[K.syncSpace] ?: d.syncSpaceId,
            lastSyncAt = this[K.lastSync] ?: d.lastSyncAt
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(raw: String?, default: E): E =
        raw?.let { r -> enumValues<E>().firstOrNull { it.name == r } } ?: default
}
