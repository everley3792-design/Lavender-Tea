// 部署後的端對端檢查：會真的呼叫 Claude（產生少量費用）。
// 用法：BASE_URL=https://your-proxy.example.com APP_CLIENT_TOKEN=xxx npm run smoke
import 'dotenv/config';

const base = (process.env.BASE_URL ?? `http://localhost:${process.env.PORT ?? 8787}`).replace(/\/$/, '');
const token = process.env.APP_CLIENT_TOKEN;
if (!token) { console.error('請設定 APP_CLIENT_TOKEN'); process.exit(1); }
const headers = { authorization: `Bearer ${token}`, 'content-type': 'application/json' };

const step = async (name, path, body) => {
  const t = Date.now();
  const r = await fetch(base + path, body ? { method: 'POST', headers, body: JSON.stringify(body) } : { headers });
  const text = await r.text();
  console.log(`${r.ok ? '✔' : '✘'} ${name}  HTTP ${r.status}  ${Date.now() - t} ms\n  ${text.slice(0, 400)}\n`);
  if (!r.ok) process.exitCode = 1;
  return r.ok;
};

if (await step('health', '/api/health')) {
  await step('chat', '/api/chat', {
    systemPrompt: '你是霖蘅（Rainne），裡世界絕冬靈區的靈脈守護者，說話溫柔沉穩。對方是冬青（Everley），住在台中。',
    messages: [{ role: 'user', content: '欸……我今天胃有點痛，晚餐只喝了蛤蜊湯。' }],
    temperature: 0.7, modeKey: 'daily',
  });
  await step('autonomous-post', '/api/autonomous-post', {
    systemPrompt: '你是霖蘅（Rainne），裡世界絕冬靈區的靈脈守護者。',
    action: 'STORY', localTime: '2026/12/16 21:30', hour: 21,
    recentOwnPosts: [], recentChat: [], allowedIllustrations: ['moon_lake', 'oolong_tea', 'rain_window'], temperature: 0.8,
  });
  await step('summarize-memory', '/api/summarize-memory', {
    actorName: '霖蘅', partnerName: '冬青',
    transcript: [
      { role: 'user', content: '我真的很討厭苦瓜汁，上次喝完整個下午都不舒服。' },
      { role: 'assistant', content: '記住了，以後不推薦你苦瓜。' },
      { role: 'user', content: '對了，Momo 今天又把 Lingo 的草吃光了 XD' },
    ],
    existingMemoryTitles: [],
  });
}
