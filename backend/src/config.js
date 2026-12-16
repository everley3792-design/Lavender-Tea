import 'dotenv/config';

const effortLevels = new Set(['low', 'medium', 'high', 'xhigh', 'max']);
const effort = (name, fallback) => {
  const v = (process.env[name] ?? '').trim();
  return effortLevels.has(v) ? v : fallback;
};

export const config = {
  port: Number(process.env.PORT) || 8787,
  appToken: (process.env.APP_CLIENT_TOKEN ?? '').trim(),
  hasAnthropicCredentials: Boolean((process.env.ANTHROPIC_API_KEY ?? '').trim() || (process.env.ANTHROPIC_AUTH_TOKEN ?? '').trim()),
  model: (process.env.CLAUDE_MODEL ?? '').trim() || 'claude-opus-5-5',
  fallbacks: (process.env.CLAUDE_FALLBACKS ?? 'default').trim().toLowerCase() !== 'off',
  effort: {
    chat: effort('CLAUDE_EFFORT_CHAT', 'low'),
    autonomous: effort('CLAUDE_EFFORT_AUTONOMOUS', 'medium'),
    summary: effort('CLAUDE_EFFORT_SUMMARY', 'medium'),
  },
  rateLimitPerMinute: Math.max(1, Number(process.env.RATE_LIMIT_PER_MINUTE) || 30),
  trustProxy: process.env.TRUST_PROXY === '1',
  signalingPath: (process.env.SIGNALING_PATH ?? '').trim() || '/signal',
  version: '1.0.0',
};

export function assertConfig() {
  if (config.appToken.length < 16) {
    throw new Error('APP_CLIENT_TOKEN 未設定或少於 16 個字元。請在 .env 設定長隨機字串（見 .env.example）。');
  }
  if (!config.hasAnthropicCredentials) {
    console.warn('[warn] 未設定 ANTHROPIC_API_KEY：/api/health 會回報 ok=false，AI 端點回傳 503，App 會自動降級為本地模式。');
  }
}
