import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import WebSocket from 'ws';

const TOKEN = 'test-token-0123456789abcdef';
process.env.APP_CLIENT_TOKEN = TOKEN;
process.env.ANTHROPIC_API_KEY = '';
process.env.ANTHROPIC_AUTH_TOKEN = '';
process.env.RATE_LIMIT_PER_MINUTE = '1000';

const { createServer } = await import('../src/server.js');
let server, base, wsBase;

before(async () => {
  server = createServer();
  server.listen(0);
  await once(server, 'listening');
  const { port } = server.address();
  base = `http://127.0.0.1:${port}`;
  wsBase = `ws://127.0.0.1:${port}/signal`;
});
after(() => server.close());

const call = (path, { method = 'GET', body, token = TOKEN } = {}) =>
  fetch(base + path, {
    method,
    headers: { 'content-type': 'application/json', ...(token ? { authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });

test('API 需要正確的 App 權杖', async () => {
  assert.equal((await call('/api/health', { token: null })).status, 401);
  assert.equal((await call('/api/health', { token: 'wrong-token-wrong-token' })).status, 401);
});

test('未設定 API Key 時 health 回報 ok=false', async () => {
  const r = await call('/api/health');
  assert.equal(r.status, 200);
  const j = await r.json();
  assert.equal(j.ok, false);
  assert.equal(j.model, 'claude-opus-5-5');
});

test('未設定 API Key 時 AI 端點回 503（App 會降級為本地模式）', async () => {
  const r = await call('/api/chat', { method: 'POST', body: { systemPrompt: 's', messages: [{ role: 'user', content: '胃痛' }], temperature: 0.5, modeKey: 'daily' } });
  assert.equal(r.status, 503);
});

test('請求驗證：缺欄位、角色順序錯誤、未知 action、壞 JSON', async () => {
  assert.equal((await call('/api/chat', { method: 'POST', body: { messages: [] } })).status, 400);
  assert.equal((await call('/api/chat', { method: 'POST', body: { systemPrompt: 's', messages: [{ role: 'assistant', content: 'hi' }] } })).status, 400);
  assert.equal((await call('/api/autonomous-post', { method: 'POST', body: { systemPrompt: 's', action: 'HACK', localTime: 'x', allowedIllustrations: ['tarot'] } })).status, 400);
  const bad = await fetch(base + '/api/chat', { method: 'POST', headers: { authorization: `Bearer ${TOKEN}`, 'content-type': 'application/json' }, body: '{nope' });
  assert.equal(bad.status, 400);
});

test('摘要端點：空對話直接回覆，不呼叫上游', async () => {
  const r = await call('/api/summarize-memory', { method: 'POST', body: { actorName: 'A', partnerName: 'B', transcript: [], existingMemoryTitles: [] } });
  assert.equal(r.status, 200);
  assert.deepEqual((await r.json()).memories, []);
});

const connect = async (peer, token = TOKEN) => {
  const ws = new WebSocket(`${wsBase}?room=test-room&peer=${peer}&token=${token}`);
  const inbox = [];
  ws.on('message', (d) => inbox.push(JSON.parse(d.toString())));
  await once(ws, 'open');
  return { ws, inbox, next: async () => { while (!inbox.length) await new Promise((r) => setTimeout(r, 10)); return inbox.shift(); } };
};

test('訊號伺服器：錯誤權杖被拒', async () => {
  const ws = new WebSocket(`${wsBase}?room=test-room&peer=everley&token=nope`);
  const [err] = await once(ws, 'error');
  assert.match(String(err.message), /401/);
});

test('訊號伺服器：轉送 offer、覆寫 from、對方離線通知', async () => {
  const a = await connect('everley');
  const b = await connect('rainne');
  a.ws.send(JSON.stringify({ type: 'offer', from: 'spoofed', to: 'rainne', sdp: 'v=0' }));
  const got = await b.next();
  assert.equal(got.type, 'offer');
  assert.equal(got.from, 'everley');
  assert.equal(got.sdp, 'v=0');
  b.ws.close();
  const left = await a.next();
  assert.equal(left.type, 'peer-left');
  a.ws.send(JSON.stringify({ type: 'offer', to: 'rainne', sdp: 'v=0' }));
  const offline = await a.next();
  assert.equal(offline.type, 'error');
  a.ws.close();
});
