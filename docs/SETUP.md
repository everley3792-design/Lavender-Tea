# 設定、部署與驗證手冊

本手冊依序說明：本地模式、Claude 後端代理、WebRTC 語音通話、Supabase 雲端同步，以及上線前的驗證清單。每一項外部服務都是選配；未設定時 App 會明確顯示「未連線」並維持本地運作。

---

## 0. 建置 App

需求：JDK 17、Android SDK（platform 35、build-tools 35.0.0）。用 Android Studio 開啟專案根目錄即可；命令列則：

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties   # Android Studio 會自動產生
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

最低支援 Android 8.0（API 26）。首次啟動會寫入人物設定、初始貼文、限動、精選、Reels、開場私訊與 14 則長期記憶。

## 1. 本地手帳模式（不需設定）

預設就是本地模式，完全不連網。可以這樣驗證規則引擎：在私訊中輸入「胃痛」、「蛤蜊湯」、「下雨」、「電梯」、「苦瓜汁」、「Momo」、「Lingo」、「摩爾」等字，對方會依當下身份與時段回覆。傳送「小指輕勾衣袖」貼圖會觸發夜間安撫語氣。首頁上方的切換列可以在冬青／霖蘅兩個身份之間切換。

## 2. Claude 後端代理

### 2.1 為什麼需要後端

App 不持有 API Key。所有 Claude 呼叫都經過 `backend/`：它保管 `ANTHROPIC_API_KEY`，以 `APP_CLIENT_TOKEN` 驗證 App，在 App 組好的系統提示詞前面加上不可覆寫的世界觀護欄，並把回覆整理成固定的 JSON 格式。

後端使用的 Claude 設定：

- 模型 `claude-opus-5-5`（可用 `CLAUDE_MODEL` 更換）
- adaptive thinking，並依端點設定 effort：聊天 `low`、自主行為 `medium`、記憶摘要 `medium`
- JSON Schema 結構化輸出（`output_config.format`），App 一定拿到可解析的結果
- **伺服器端拒答備援已啟用**（`fallbacks: "default"`，beta `server-side-fallback-2026-07-01`）：若 Claude 的安全分類器拒答，API 會在同一次呼叫內交給合適的模型接手。要關閉請設 `CLAUDE_FALLBACKS=off`。整條鏈都拒答時，App 會收到空回覆並改用本地引擎。
- Opus 5.5 不接受 `temperature`，App 的「風格溫度」會轉成提示詞中的風格描述。

### 2.2 本機啟動

```bash
cd backend
cp .env.example .env
```

編輯 `.env`：

| 變數 | 說明 |
|---|---|
| `ANTHROPIC_API_KEY` | 在 console.anthropic.com → API Keys 建立 |
| `APP_CLIENT_TOKEN` | 至少 16 字元的隨機字串：`node -e "console.log(require('crypto').randomBytes(32).toString('base64url'))"` |
| 其餘 | 見 `.env.example` 註解，預設值即可 |

```bash
npm install
npm test        # 離線測試：權杖驗證、輸入驗證、未設定金鑰時的 503 降級、訊號轉送
npm start       # [ready] http://localhost:8787 ...
```

`APP_CLIENT_TOKEN` 未設定時伺服器拒絕啟動；`ANTHROPIC_API_KEY` 未設定時會啟動，但 `/api/health` 回報 `ok:false`，AI 端點回 503，App 會顯示帷幕訊號微弱並降級。

### 2.3 部署

任何支援 Node 20+ 與 WebSocket 的平台都可以。必須使用 HTTPS（App 只允許模擬器與 localhost 使用明文 HTTP）。

- **Docker**：`docker build -t spring-rain-backend backend && docker run -p 8787:8787 --env-file backend/.env spring-rain-backend`
- **Render / Railway / Fly.io**：根目錄設為 `backend`，啟動指令 `npm start`，在平台的環境變數頁填入 `.env` 的內容（不要上傳 `.env` 檔），並設 `TRUST_PROXY=1`。
- **自家電腦暫時對外**：`cloudflared tunnel --url http://localhost:8787` 會給你一個 https 網址。

部署後做端對端檢查（會真的呼叫 Claude，產生少量費用）：

```bash
cd backend
BASE_URL=https://your-proxy.example.com APP_CLIENT_TOKEN=你的權杖 npm run smoke
```

### 2.4 App 端設定

設定 → Claude 後端代理：

- 後端網址：`https://your-proxy.example.com`（Android 模擬器連本機請填 `http://10.0.2.2:8787`）
- App 存取權杖：與 `APP_CLIENT_TOKEN` 相同

按「測試後端連線」，應顯示「帷幕訊號穩定：後端已連線」。然後在首頁切換列或設定頁切到「AI 互動模式」。

### 2.5 API 參考

所有端點都需要 `Authorization: Bearer <APP_CLIENT_TOKEN>`，每個 IP 每分鐘預設 30 次。

| 端點 | 請求重點 | 回應 |
|---|---|---|
| `GET /api/health` | — | `{ ok, model, version }` |
| `POST /api/chat` | `systemPrompt`、`messages[{role,content}]`（user = 使用者本人，最後一則必須是 user）、`temperature`、`modeKey` | `{ reply, sticker, model, stopReason }` |
| `POST /api/autonomous-post` | `systemPrompt`、`action`（POST/STORY/REEL/NOTE/LIKE/SAVE/COMMENT/MESSAGE）、`localTime`、`hour`、`recentOwnPosts`、`recentChat`、`targetCaption?`、`allowedIllustrations` | `{ text, illustrationKey, locationTag, hashtags }` |
| `POST /api/summarize-memory` | `actorName`、`partnerName`、`transcript`、`existingMemoryTitles` | `{ summary, memories[{category,title,content,factType}] }` |

錯誤碼：400 輸入錯誤、401 權杖錯誤、429 限流、502 上游回應異常、503 未設定金鑰或無法連線 Claude。App 對所有錯誤都會降級為本地引擎，不會崩潰。

## 3. 靈脈語音通話（WebRTC）

### 3.1 單機測試（不需伺服器）

私訊列表右上角的試管圖示，或設定 →「本地離線語音測試」。App 會在同一台裝置建立兩條 PeerConnection 直接交換 SDP／ICE，驗證麥克風與音訊管線；通話紀錄會標示為「本地離線語音測試」。

### 3.2 兩台裝置通話

1. 訊號伺服器已內建在 `backend/`，路徑 `/signal`，與 API 共用 `APP_CLIENT_TOKEN`。
2. 兩台手機都到設定填入：
   - 訊號伺服器：`wss://your-proxy.example.com/signal`（模擬器：`ws://10.0.2.2:8787/signal`）
   - App 存取權杖：同上
   - 同步空間 ID：兩台填相同值（留空則使用預設空間 `spring-rain-wintergreen`）。這個值也是通話房間名稱。
3. 一台的身份設為冬青、另一台設為霖蘅。App 在前景時會自動連上訊號伺服器並等待來電；進入背景時會斷開。
4. 從私訊頁右上角的電話圖示撥出。對方畫面會跳到來電頁。計時器在 ICE 真正連線後才開始。

未填訊號伺服器時，撥號畫面會顯示：「帷幕訊號未連接（請於設定配置訊號伺服器或切換本地離線語音測試）」。

### 3.3 STUN 與 TURN

預設 STUN 是 `stun:stun.l.google.com:19302`，同一個 Wi-Fi 或一般家用網路通常就夠用。若兩邊都在行動網路或嚴格 NAT 後面，需要 TURN 伺服器轉送音訊。用 coturn 自架的最小設定：

```
# /etc/turnserver.conf
listening-port=3478
fingerprint
lt-cred-mech
user=springrain:請改成長密碼
realm=your-domain.example.com
total-quota=20
no-cli
```

App 設定：TURN `turn:your-domain.example.com:3478`、帳號 `springrain`、密碼同上。也可以使用 Twilio、Metered 等託管 TURN 服務，把對方提供的網址與帳密填入即可。

## 4. Supabase 雲端同步（選配）

同步是「整份快照」模式：上傳時把完整 JSON 備份 upsert 到一列資料，下載時以該快照取代本機資料。適合兩台裝置輪流使用，不適合同時編輯。

### 4.1 建立資料表

在 Supabase 專案的 SQL Editor 執行：

```sql
create table if not exists public.sync_snapshots (
  space_id   text primary key,
  payload    text not null,
  updated_at timestamptz not null default now()
);

alter table public.sync_snapshots enable row level security;

-- 只允許存取 space_id 長度 ≥ 24 的列，避免被猜到短名稱
create policy "snapshot read"   on public.sync_snapshots for select to anon using (length(space_id) >= 24);
create policy "snapshot insert" on public.sync_snapshots for insert to anon with check (length(space_id) >= 24);
create policy "snapshot update" on public.sync_snapshots for update to anon using (length(space_id) >= 24) with check (length(space_id) >= 24);
```

### 4.2 App 端設定

設定 → 雲端同步：啟用，填入 Project URL（`https://xxxx.supabase.co`）、anon key、同步空間 ID（至少 24 字元的隨機字串，兩台裝置相同）。按「上傳到雲端」與「從雲端還原」。

### 4.3 安全性說明

anon key 與同步空間 ID 只存在你自己裝置的設定裡，不在 APK 中。但這個方案的保護力等同「知道 anon key 與空間 ID 就能讀寫該快照」，而快照包含私訊內容。請：使用夠長的隨機空間 ID；不要分享 anon key；若需要更強的保護，請改用 Supabase Auth 搭配以使用者 ID 為條件的 RLS（本專案未內建）。不需要同步時請保持關閉，App 會完全離線運作。

## 5. 備份

設定 → 備份與通知 →「匯出完整備份」會用系統檔案選擇器存成 JSON；「匯入備份」會以檔案內容取代目前所有資料。長期記憶也可以在記憶頁單獨匯出匯入（合併或取代）。

## 6. 驗證清單

| # | 項目 | 預期結果 |
|---|---|---|
| 1 | 首次啟動 | 出現初始貼文、限動列、私訊開場、14 則記憶 |
| 2 | 本地模式私訊「胃痛」 | 對方延遲數秒後依身份回覆關心內容，私訊頁顯示「正在輸入」 |
| 3 | 切換身份 | 主題色改變，私訊方向、未讀數與個人頁跟著切換，資料不遺失 |
| 4 | 雙擊貼文 | 出現設定中選的粒子特效並按讚 |
| 5 | 錄製語音 | 首次要求麥克風權限；送出後顯示波形，可播放 |
| 6 | 傳送「小指輕勾衣袖」貼圖 | 對方以安撫語氣回覆 |
| 7 | AI 模式、未設定後端 | 顯示「世界帷幕訊號微弱（後端未連線）」，按「切回本地模式」後恢復 |
| 8 | AI 模式、後端已設定 | 測試連線成功，私訊由 Claude 回覆 |
| 9 | 設定 → 立即觸發自主行為 | 對方發出貼文、限動、留言或私訊之一，並記錄在 AI 模式頁的排程紀錄 |
| 10 | 記憶頁 → 立即摘要（AI 模式） | 產生摘要並新增標記好事實類型的記憶 |
| 11 | 本地離線語音測試 | 進入通話中並開始計時，可靜音、擴音、掛斷 |
| 12 | 兩台裝置通話 | 對方收到來電，接聽後計時開始；任一方掛斷兩邊都結束 |
| 13 | 未設定訊號伺服器撥號 | 顯示「帷幕訊號未連接…」，不會出現假計時 |
| 14 | 匯出後匯入備份 | 資料完全還原 |
| 15 | 背景時收到訊息 | 跳出通知，點擊後直接進入聊天 |
