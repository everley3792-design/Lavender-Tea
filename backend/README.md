# 春霖與冬青：後端代理

Claude 安全代理與 WebRTC 訊號伺服器。Anthropic API Key 只存在這裡，App 以 `APP_CLIENT_TOKEN` 驗證。

```bash
cp .env.example .env   # 填入 ANTHROPIC_API_KEY、APP_CLIENT_TOKEN
npm install
npm test               # 離線測試
npm start              # http://localhost:8787，訊號伺服器在 /signal
npm run smoke          # 部署後端對端檢查（會呼叫 Claude）
```

| 端點 | 用途 |
|---|---|
| `GET /api/health` | 連線與金鑰狀態 |
| `POST /api/chat` | 私訊回覆（結構化輸出：回覆＋可選貼圖） |
| `POST /api/autonomous-post` | 自主發文、限動、留言、私訊 |
| `POST /api/summarize-memory` | 對話摘要與長期記憶萃取 |
| `WS /signal` | WebRTC SDP／ICE 轉送（兩人一房） |

模型 `claude-opus-5-5`，使用 adaptive thinking、各端點獨立 effort，並預設啟用伺服器端拒答備援（`CLAUDE_FALLBACKS=default`，設 `off` 可關閉）。部署方式與完整說明見 [../docs/SETUP.md](../docs/SETUP.md)。
