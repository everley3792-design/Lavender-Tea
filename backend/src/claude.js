import Anthropic from '@anthropic-ai/sdk';
import { config } from './config.js';

/** 由環境變數 ANTHROPIC_API_KEY 取得憑證；金鑰只存在伺服器上。 */
const client = new Anthropic({ timeout: 65_000, maxRetries: 1 });

export class UpstreamError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}

/**
 * 呼叫 Claude 並以 JSON Schema 結構化輸出。
 * - adaptive thinking：由模型自行決定思考深度，effort 控制整體投入。
 * - 伺服器端拒答備援（fallbacks: "default"）：若安全分類器拒答，API 會在同一次呼叫內改由合適模型接手。
 * 回傳 { data, stopReason, model }；整條備援鏈都拒答時 data 為 null、stopReason 為 "refusal"。
 */
export async function structuredCall({ system, messages, schema, effort, maxTokens }) {
  if (!config.hasAnthropicCredentials) throw new UpstreamError(503, '後端未設定 ANTHROPIC_API_KEY');

  const params = {
    model: config.model,
    max_tokens: maxTokens,
    system,
    messages,
    thinking: { type: 'adaptive' },
    output_config: { effort, format: { type: 'json_schema', schema } },
  };
  if (config.fallbacks) {
    params.betas = ['server-side-fallback-2026-07-01'];
    params.fallbacks = 'default';
  }

  let response;
  try {
    response = config.fallbacks ? await client.beta.messages.create(params) : await client.messages.create(params);
  } catch (err) {
    if (err instanceof Anthropic.APIError) {
      const status = err.status === 429 ? 429 : err.status && err.status < 500 && err.status !== 401 ? 502 : 503;
      throw new UpstreamError(status, `Claude API 錯誤 ${err.status ?? ''}：${err.message}`);
    }
    throw new UpstreamError(503, `無法連線 Claude API：${err.message}`);
  }

  const stopReason = response.stop_reason;
  if (stopReason === 'refusal') return { data: null, stopReason, model: response.model };

  const text = response.content.filter((b) => b.type === 'text').map((b) => b.text).join('');
  if (!text) return { data: null, stopReason, model: response.model };
  try {
    return { data: JSON.parse(text), stopReason, model: response.model };
  } catch {
    // max_tokens 截斷時 JSON 會不完整
    return { data: null, stopReason: stopReason === 'max_tokens' ? 'max_tokens' : 'invalid_json', model: response.model };
  }
}
