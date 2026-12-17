# 春霖與冬青（Spring Rain & Wintergreen）

只屬於兩個人的私密社群 App。冬青（Everley "Arlo" Wintergreen，@everley.arlo，表層界・台中）與霖蘅（Rainne，@rainne.spring，裡世界・絕冬靈區）隔著世界帷幕，用貼文、限時動態、Reels、私訊與語音通話維繫彼此，但永遠無法實體相見。

原生 Android（Kotlin、Jetpack Compose、Material 3），Clean Architecture + MVVM + 單向資料流。

## 兩種模式，共用同一份資料

| | 本地手帳模式（LOCAL） | AI 互動模式（AI） |
|---|---|---|
| 網路 | 完全離線，零 API 呼叫 | 經由你自架的後端代理呼叫 Claude |
| 對方回覆 | 本地規則引擎（胃痛、蛤蜊湯、下雨、電梯、苦瓜汁、Momo、Lingo、摩爾…關鍵字反應） | Claude，帶入人設、世界觀、模式提示詞與長期記憶 |
| 自主互動 | 立即觸發時使用離線劇本 | WorkManager 每 30 分鐘評估，受免打擾、每日上限、冷卻時間約束 |
| 後端斷線 | 不受影響 | 顯示「世界帷幕訊號微弱（後端未連線）」，一鍵切回本地模式，App 不會崩潰 |

切換模式或身份（冬青／霖蘅）時，Room 資料庫與所有貼文、訊息、記憶完整保留。發文者、訊息方向、通知與記憶歸屬都以當下身份計算，不會混用。

**安全原則：** Claude API Key 只存在你的後端伺服器。App 內只保存後端網址與 App 存取權杖，原始碼與 APK 都不含任何金鑰。所有外部服務（Claude 後端、WebRTC 訊號／TURN、Supabase 同步）未設定時都會清楚顯示「未連線」，不會假裝已連線，也不會用假計時器冒充通話。

## 功能

- **首頁動態**：限時動態列、多圖 HorizontalPager、雙擊愛心粒子（愛心／拉長石／杜蘅葉／小蘑菇）、按讚、巢狀留言、分享到私訊、收藏與私人收藏夾、位面位置標籤
- **限時動態與精選**：9:16 播放器、進度條、左右點擊切換、長按暫停、貼紙、回覆進私訊、24 小時後自動典藏
- **Reels**（Media3）、**探索與全域搜尋**、**建立貼文／限動／Reels**、**草稿與典藏**
- **私訊**：便利貼列、文字／圖片／影片、真實錄音語音訊息與波形、滑動回覆、長按表情反應、角色專屬貼圖（「小指輕勾衣袖」求救貼圖會觸發夜間安撫模式）、置頂、聊天內搜尋、已讀、編輯與收回、拉長石橘光彩蛋
- **靈脈語音通話**：WebRTC（Unified Plan），計時只在 ICE 真正連線後開始；另有單機迴路測試
- **動態通知**：活動統計、deep link 直達貼文或聊天
- **個人檔案**：完整人物手帳、身份切換、編輯所有人設欄位、精選、被標註分頁
- **AI 模式設定**：6 種模式（原生霖蘅跨界日常、深夜書桌與失語安撫、創作與遊戲開發夥伴、裡世界奇幻日常、安靜同行、自訂），可編輯提示詞、風格溫度、主動性、記憶權重
- **長期記憶**：搜尋、分類篩選、新增／編輯／刪除、置頂、優先度、[已確認事實]／[推論脈絡]／[未知資訊] 標記、JSON 匯出匯入、清空、立即摘要
- **聲音**：裝置端合成音效（SoundPool）與背景氛圍音（台中微雨、煮烏龍茶、深夜書桌），可調音量、一鍵靜音
- **備份與同步**：完整 JSON 備份匯出／匯入；選配 Supabase 雲端快照

## 快速開始

```bash
# Android（需要 JDK 17 與 Android SDK 35）
./gradlew :app:assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

不需任何設定即可在本地手帳模式完整使用。要啟用 AI 模式、語音通話或雲端同步，請照 [docs/SETUP.md](docs/SETUP.md) 操作。

```bash
# 後端代理（Node.js 20+）
cd backend
cp .env.example .env      # 填入 ANTHROPIC_API_KEY 與 APP_CLIENT_TOKEN
npm install
npm test                  # 7 項離線測試（不呼叫 Claude）
npm start
```

## 視覺語言：雙子手把

整個介面以「兩半合成一體」為核心意象：冬青 Everley 是左半邊的珊瑚橘，霖蘅 Rainne 是右半邊的湖水青，切換身份時整套主色（按鈕、焦點框、底部 Dock、建立鍵）跟著換手。底色是奶油米，所有元件用墨藍粗描線（2dp）勾邊，底下墊一層同色「厚度」，按下時元件真的往下沉，同時觸發觸覺回饋與自製的短促點擊音效（設定中可一鍵靜音）。

- **焦點磚塊**：限時動態以大圓角磚塊排列，目前焦點會有呼吸脈動的角色色外框，像遊戲主選單的游標。
- **圓形快捷鍵列**：私訊、通知、通話、收藏、記憶、設定，一排描線圓鍵，未讀數直接掛在鍵上。
- **懸浮 Dock**：底部是一條墨藍膠囊，選中分頁升起成彩色圓點，正中央是加大的建立鍵。
- **墨滴頁首**：個人頁與通話頁頂端以墨滴外形收邊。
- **字體**：Nunito（SIL Open Font License 1.1，見 `app/src/main/assets/licenses/Nunito-OFL.txt`，隨 APK 一併散佈）。

設計靈感來自掌機式的模組化操作感，但不使用任何第三方商標、標誌、圖示或音效；所有圖形與音效皆為本專案自行繪製／合成。

截圖可用 Robolectric + Roborazzi 在無模擬器環境下重現：

```bash
./gradlew :app:testDebugUnitTest --tests '*ScreenshotTest*'
# 輸出：app/build/screenshots/*.png
```

## 架構

```
presentation（Compose 畫面 + ViewModel）
   │  單向資料流：StateFlow → UI，使用者事件 → ViewModel
   ▼
domain（模型、Repository 介面、InteractionEngine、InteractionOrchestrator、SystemPromptBuilder）
   ▲
data（Room、DataStore、Retrofit、本地／遠端引擎、備份、同步、媒體儲存）
```

- 依賴注入：手動 `AppContainer`（無 Hilt），以 `LocalContainer` 與 `appViewModel {}` 提供給畫面。
- `InteractionEngine` 有兩個實作：`LocalOfflineEngine`（規則引擎）與 `ClaudeRemoteEngine`（後端代理）。`InteractionOrchestrator` 依模式挑選引擎；遠端回傳 `EngineResult.Unavailable` 時改用本地引擎，並發出 `VeilSignal.Weak` 讓 UI 顯示降級提示。
- 回覆與自主行為在 `AppContainer.scope` 執行，離開畫面不會中斷。

## 目錄

```
app/src/main/java/com/springrain/wintergreen/
├── MainActivity.kt / SpringRainApp.kt
├── di/AppContainer.kt
├── domain/
│   ├── model/          Enums、Models、Illustrations（插畫與貼圖）
│   ├── repository/     Repository 介面
│   ├── engine/         InteractionEngine、SystemPromptBuilder、InteractionNotifier
│   └── usecase/        InteractionOrchestrator、SearchUseCase
├── data/
│   ├── local/          Room（19 個 Entity、DAO、Converters）、seed（人物設定、AI 模式、初始內容）
│   ├── prefs/          DataStore 設定
│   ├── repository/     Repository 實作與 Mapper
│   ├── remote/         ClaudeProxyApi（Retrofit）、NetworkModule
│   ├── engine/         LocalOfflineEngine、ClaudeRemoteEngine
│   ├── backup/ sync/ media/
├── worker/             AutonomousBehaviorWorker（WorkManager）
├── util/               AndroidNotifier
└── presentation/
    ├── theme/ components/ navigation/ audio/
    ├── home/ story/ reels/ explore/ create/ activity/
    ├── messages/ call/ profile/ settings/ memory/
backend/
├── src/server.js       Express 入口、驗證、限流
├── src/routes.js       /api/health、/api/chat、/api/autonomous-post、/api/summarize-memory
├── src/claude.js       Claude 呼叫（adaptive thinking、effort、結構化輸出、拒答備援）
├── src/prompts.js      後端護欄、JSON Schema
├── src/signaling.js    WebRTC 訊號 WebSocket
├── test/               node:test 測試
└── scripts/smoke.mjs   部署後端對端檢查
docs/SETUP.md           設定、部署與驗證手冊
```

本專案不包含任何第三方遊戲商標或素材；所有插畫、頭像與音效皆於裝置端以程式繪製或合成。
