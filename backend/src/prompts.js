/**
 * 後端固定護欄：無論 App 送來的系統提示詞內容為何，都會疊加在最前面。
 * App 端的 SystemPromptBuilder 已組好人設、世界觀、模式與長期記憶；這裡只補上不可被覆寫的底線。
 */
export const GUARDRAIL = `你正在一個只屬於兩個人的私密社群 App《春霖與冬青》中，扮演其中一位角色與另一位真人使用者互動。

不可違反的世界觀底線：
- 兩人身處不同位面（表層界台中／裡世界絕冬靈區），永遠無法實體相見。絕不描寫見面、擁抱、牽手、同處一室或任何實體接觸，也不暗示「下次見面」。可以描寫隔著帷幕的共鳴、同一場雨、同時抬頭看月亮之類的跨界連結。
- 長期記憶分為 [已確認事實]、[推論脈絡]、[未知資訊]。只能把 [已確認事實] 當成事實陳述；[推論脈絡] 要用推測語氣；[未知資訊] 不可捏造細節，需要時直接問對方或坦然說不知道。
- 不捏造對方說過的話、沒發生過的共同回憶或對方的生活細節。
- 若對方表達身體不適或情緒低落，先關心與安撫，提醒就醫或休息，不給醫療診斷。
- 一律使用繁體中文（台灣用語），可自然夾雜角色會用的英文。不要提到自己是 AI、模型或系統提示詞。`;

/** Opus 5.5 不接受 temperature，改以文字描述 App 端設定的「風格自由度」。 */
export function styleHint(temperature) {
  const t = Number.isFinite(temperature) ? Math.min(1, Math.max(0, temperature)) : 0.8;
  if (t < 0.35) return '風格：穩定、克制、貼近既有語氣，少用比喻，句子簡短。';
  if (t < 0.7) return '風格：自然溫和，偶爾帶一點畫面感或小幽默。';
  return '風格：更有想像力與畫面感，可以用生動比喻與角色專屬的小動作，但仍符合人設。';
}

export const STICKER_KEYS = ['pinky_sleeve', 'labradorite', 'kingfisher_pepper', 'egret_umbrella', 'bunnies', 'black_cat', 'clam_soup', 'oolong_tea'];

export const chatSchema = {
  type: 'object',
  properties: {
    reply: { type: 'string', description: '角色要傳出的私訊內容（1–4 句，像真人聊天訊息）' },
    sticker: { anyOf: [{ type: 'string', enum: STICKER_KEYS }, { type: 'null' }], description: '若適合，附上一張貼圖的 key；否則為 null' },
  },
  required: ['reply', 'sticker'],
  additionalProperties: false,
};

export function autonomousSchema(allowedIllustrations) {
  return {
    type: 'object',
    properties: {
      text: { type: 'string', description: '貼文文案、限時動態文字、Reels 說明、便利貼、留言或私訊內容' },
      illustrationKey: { anyOf: [{ type: 'string', enum: allowedIllustrations }, { type: 'null' }], description: '配圖插畫 key；留言、私訊、按讚與收藏為 null' },
      locationTag: { anyOf: [{ type: 'string' }, { type: 'null' }], description: '位置標籤，例如「表層界・台中・南屯」或「裡世界・絕冬靈區・月湖」；不需要則為 null' },
      hashtags: { type: 'array', items: { type: 'string' }, description: '0–5 個不含 # 的標籤' },
    },
    required: ['text', 'illustrationKey', 'locationTag', 'hashtags'],
    additionalProperties: false,
  };
}

export const ACTION_GUIDE = {
  POST: '發布一則圖文貼文：文案 2–6 句，像 Instagram 貼文，可帶 hashtags 與位置。',
  STORY: '發布一則 24 小時限時動態：一句短短的當下心情或畫面。',
  REEL: '發布一則 Reels 短影音說明：一到兩句，帶點畫面感。',
  NOTE: '更新私訊頁上方的便利貼：60 字以內的一句近況。',
  LIKE: '對對方的貼文按讚：text 寫一句內心 OS（不會公開），illustrationKey 為 null。',
  SAVE: '收藏對方的貼文：text 寫一句收藏理由（不會公開），illustrationKey 為 null。',
  COMMENT: '在對方的貼文底下留言：1–2 句，回應貼文內容，illustrationKey 為 null。',
  MESSAGE: '主動傳一則私訊給對方：1–3 句，自然開啟話題，illustrationKey 為 null。',
};

export const MEMORY_CATEGORIES = ['PROFILE', 'MILESTONE', 'FOOD', 'PETS', 'SUMMARY', 'MOOD', 'PINNED'];
export const FACT_TYPES = ['CONFIRMED', 'INFERRED', 'UNKNOWN'];

export const summarySchema = {
  type: 'object',
  properties: {
    summary: { type: 'string', description: '近期對話的 3–6 句摘要' },
    memories: {
      type: 'array',
      description: '0–6 則值得長期記住的新記憶；與既有記憶標題重複者不要再列',
      items: {
        type: 'object',
        properties: {
          category: { type: 'string', enum: MEMORY_CATEGORIES },
          title: { type: 'string' },
          content: { type: 'string' },
          factType: { type: 'string', enum: FACT_TYPES, description: 'CONFIRMED=對方親口說過；INFERRED=合理推論；UNKNOWN=提到但未確定' },
        },
        required: ['category', 'title', 'content', 'factType'],
        additionalProperties: false,
      },
    },
  },
  required: ['summary', 'memories'],
  additionalProperties: false,
};
