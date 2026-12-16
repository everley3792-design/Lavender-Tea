package com.springrain.wintergreen.data.sync

import com.springrain.wintergreen.domain.repository.BackupRepository
import com.springrain.wintergreen.domain.repository.SettingsRepository
import com.springrain.wintergreen.domain.repository.SyncRepository
import com.springrain.wintergreen.domain.repository.SyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 選配雲端同步（Supabase PostgREST）。以「整包快照」方式同步：
 *   push：將完整 JSON 備份 upsert 到 sync_snapshots 資料表（以 space_id 為主鍵）。
 *   pull：讀回快照並覆蓋本地資料庫。
 * 資料表與 Row Level Security 設定見 docs/SETUP.md。未設定時回傳 NotConfigured，絕不假裝已同步。
 */
class SupabaseSyncRepository(
    private val settings: SettingsRepository,
    private val backup: BackupRepository,
    private val http: OkHttpClient
) : SyncRepository {

    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun config(): Triple<String, String, String>? {
        val s = settings.current()
        if (!s.cloudSyncEnabled || s.supabaseUrl.isBlank() || s.supabaseAnonKey.isBlank() || s.syncSpaceId.isBlank()) return null
        return Triple(s.supabaseUrl.trimEnd('/'), s.supabaseAnonKey, s.syncSpaceId)
    }

    override suspend fun push(): SyncResult = withContext(Dispatchers.IO) {
        val (url, key, space) = config() ?: return@withContext SyncResult.NotConfigured("尚未啟用或設定雲端同步")
        runCatching {
            val payload = backup.exportAll()
            val body = JsonArray(listOf(JsonObject(mapOf(
                "space_id" to JsonPrimitive(space),
                "payload" to JsonPrimitive(payload),
                "updated_at" to JsonPrimitive(java.time.Instant.now().toString())
            )))).toString()
            val req = Request.Builder()
                .url("$url/rest/v1/sync_snapshots?on_conflict=space_id")
                .header("apikey", key)
                .header("Authorization", "Bearer $key")
                .header("Prefer", "resolution=merge-duplicates")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext SyncResult.Failed("上傳失敗：HTTP ${r.code} ${r.body?.string()?.take(160)}")
            }
            settings.update { it.copy(lastSyncAt = System.currentTimeMillis()) }
            SyncResult.Ok("已上傳快照到雲端")
        }.getOrElse { SyncResult.Failed("無法連線雲端：${it.message}") }
    }

    override suspend fun pull(): SyncResult = withContext(Dispatchers.IO) {
        val (url, key, space) = config() ?: return@withContext SyncResult.NotConfigured("尚未啟用或設定雲端同步")
        runCatching {
            val req = Request.Builder()
                .url("$url/rest/v1/sync_snapshots?space_id=eq.$space&select=payload")
                .header("apikey", key)
                .header("Authorization", "Bearer $key")
                .get().build()
            val text = http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext SyncResult.Failed("下載失敗：HTTP ${r.code}")
                r.body?.string().orEmpty()
            }
            val arr = json.parseToJsonElement(text) as? JsonArray ?: return@withContext SyncResult.Failed("雲端回應格式錯誤")
            val payload = arr.firstOrNull()?.jsonObject?.get("payload")?.jsonPrimitive?.content
                ?: return@withContext SyncResult.Failed("雲端尚無此空間的快照")
            backup.importAll(payload)
            settings.update { it.copy(lastSyncAt = System.currentTimeMillis()) }
            SyncResult.Ok("已從雲端還原快照")
        }.getOrElse { SyncResult.Failed("同步失敗：${it.message}") }
    }
}
