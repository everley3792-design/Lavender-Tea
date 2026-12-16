import { Router } from 'express';
import { config } from './config.js';
import { structuredCall, UpstreamError } from './claude.js';
import { BadRequest, num, str, strList, turns } from './validate.js';
import { ACTION_GUIDE, GUARDRAIL, autonomousSchema, chatSchema, styleHint, summarySchema, STICKER_KEYS } from './prompts.js';

export const api = Router();

const wrap = (fn) => async (req, res) => {
  try {
    res.json(await fn(req.body ?? {}));
  } catch (err) {
    if (err instanceof BadRequest) return res.status(400).json({ error: err.message });
    if (err instanceof UpstreamError) {
      console.warn(`[upstream] ${err.status} ${err.message}`);
      return res.status(err.status).json({ error: err.message });
    }
    console.error('[internal]', err);
    res.status(500).json({ error: 'internal_error' });
  }
};

api.get('/health', (_req, res) => {
  res.json({ ok: config.hasAnthropicCredentials, model: config.model, version: config.version });
});

/** 私訊回覆：messages 中 user = 使用者本人，assistant = App 扮演的角色。 */
api.post('/chat', wrap(async (body) => {
  const systemPrompt = str(body.systemPrompt, 'systemPrompt', { max: 60_000 });
  const messages = turns(body.messages, 'messages');
  if (!messages.length || messages.at(-1).role !== 'user') throw new BadRequest('messages 最後一則必須是 user');
  const maxTokens = Math.min(8_000, Math.max(2_000, num(body.maxTokens, 'maxTokens', 1_024) * 3));

  const system = [
    GUARDRAIL,
    systemPrompt,
    styleHint(num(body.temperature, 'temperature', 0.8)),
    `輸出格式：reply 是你這一輪要傳的私訊（1–4 句，口語、像真人打字，不要加引號或角色名前綴）。sticker 只在情緒非常適合時才附上（${STICKER_KEYS.join('、')}），多數時候為 null。`,
  ].join('\n\n');

  const { data, stopReason, model } = await structuredCall({ system, messages, schema: chatSchema, effort: config.effort.chat, maxTokens });
  return {
    reply: typeof data?.reply === 'string' ? data.reply.trim() : '',
    sticker: STICKER_KEYS.includes(data?.sticker) ? data.sticker : null,
    model,
    stopReason,
  };
}));

/** 自主社群行為：由角色主動發文、限動、留言、私訊等。 */
api.post('/autonomous-post', wrap(async (body) => {
  const systemPrompt = str(body.systemPrompt, 'systemPrompt', { max: 60_000 });
  const action = str(body.action, 'action', { max: 20 });
  if (!ACTION_GUIDE[action]) throw new BadRequest(`未知的 action：${action}`);
  const allowed = strList(body.allowedIllustrations, 'allowedIllustrations', { maxItems: 40, maxLen: 40 });
  if (!allowed.length) throw new BadRequest('allowedIllustrations 不可為空');
  const recentOwnPosts = strList(body.recentOwnPosts, 'recentOwnPosts', { maxItems: 12 });
  const recentChat = turns(body.recentChat, 'recentChat', { maxItems: 30 });
  const targetCaption = str(body.targetCaption, 'targetCaption', { max: 4_000, optional: true });
  const localTime = str(body.localTime, 'localTime', { max: 60 });

  const chatLog = recentChat.map((t) => `${t.role === 'user' ? '對方' : '你'}：${t.content}`).join('\n') || '（最近沒有對話）';
  const userTurn = [
    `現在是台北時間 ${localTime}（${num(body.hour, 'hour', 12)} 點）。`,
    `任務：${ACTION_GUIDE[action]}`,
    targetCaption ? `對方的貼文內容：「${targetCaption}」` : null,
    `你最近發過的內容（避免重複題材與句型）：\n${recentOwnPosts.map((p) => `- ${p}`).join('\n') || '- （無）'}`,
    `最近的私訊：\n${chatLog}`,
    '請依角色當下時段的作息與心情產出內容。',
  ].filter(Boolean).join('\n\n');

  const system = [GUARDRAIL, systemPrompt, styleHint(num(body.temperature, 'temperature', 0.8))].join('\n\n');
  const { data, stopReason } = await structuredCall({
    system, messages: [{ role: 'user', content: userTurn }], schema: autonomousSchema(allowed), effort: config.effort.autonomous, maxTokens: 6_000,
  });
  if (!data?.text) throw new UpstreamError(502, `Claude 沒有產生內容（${stopReason}）`);
  return {
    text: data.text.trim(),
    illustrationKey: allowed.includes(data.illustrationKey) ? data.illustrationKey : null,
    locationTag: typeof data.locationTag === 'string' && data.locationTag.trim() ? data.locationTag.trim() : null,
    hashtags: Array.isArray(data.hashtags) ? data.hashtags.filter((h) => typeof h === 'string').map((h) => h.replace(/^#/, '').trim()).filter(Boolean).slice(0, 5) : [],
  };
}));

/** 對話摘要 → 長期記憶草稿。 */
api.post('/summarize-memory', wrap(async (body) => {
  const actorName = str(body.actorName, 'actorName', { max: 100 });
  const partnerName = str(body.partnerName, 'partnerName', { max: 100 });
  const transcript = turns(body.transcript, 'transcript', { maxItems: 120 });
  if (!transcript.length) return { summary: '最近沒有可摘要的對話。', memories: [] };
  const existing = strList(body.existingMemoryTitles, 'existingMemoryTitles', { maxItems: 300, maxLen: 200 });

  const log = transcript.map((t) => `${t.role === 'user' ? partnerName : actorName}：${t.content}`).join('\n');
  const system = [
    GUARDRAIL,
    `你是 ${actorName} 的記憶整理者。請從 ${actorName} 與 ${partnerName} 的私訊中整理摘要，並萃取值得長期記住、關於 ${partnerName} 或兩人關係的新資訊。`,
    '分類：PROFILE 人物與跨界設定、MILESTONE 共同回憶與里程碑、FOOD 飲食喜好與禁區、PETS 寵物日常、SUMMARY 近期對話摘要、MOOD 情緒與作息脈絡。',
    '事實類型：對方親口說的才是 CONFIRMED；從語氣或上下文推得的是 INFERRED；提到但尚未確定的是 UNKNOWN。不要捏造對話中沒有的細節。',
  ].join('\n\n');
  const userTurn = `既有記憶標題（不要重複）：\n${existing.map((t) => `- ${t}`).join('\n') || '- （無）'}\n\n對話紀錄：\n${log}`;

  const { data, stopReason } = await structuredCall({
    system, messages: [{ role: 'user', content: userTurn }], schema: summarySchema, effort: config.effort.summary, maxTokens: 8_000,
  });
  if (!data?.summary) throw new UpstreamError(502, `Claude 沒有產生摘要（${stopReason}）`);
  const known = new Set(existing.map((t) => t.trim()));
  return {
    summary: data.summary.trim(),
    memories: (data.memories ?? []).filter((m) => m?.title && m?.content && !known.has(m.title.trim())).slice(0, 6),
  };
}));
