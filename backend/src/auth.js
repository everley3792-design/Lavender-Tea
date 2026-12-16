import { timingSafeEqual, createHash } from 'node:crypto';
import { config } from './config.js';

const digest = (s) => createHash('sha256').update(String(s)).digest();

/** 常數時間比對，避免以回應時間猜測權杖。 */
export function tokenMatches(candidate) {
  if (!candidate || !config.appToken) return false;
  return timingSafeEqual(digest(candidate), digest(config.appToken));
}

export function requireAppToken(req, res, next) {
  const header = req.get('authorization') ?? '';
  const token = header.startsWith('Bearer ') ? header.slice(7).trim() : '';
  if (!tokenMatches(token)) return res.status(401).json({ error: 'unauthorized' });
  next();
}

/** 極簡固定視窗限流（單一執行個體適用；多執行個體請改用共享儲存）。 */
export function rateLimit(perMinute) {
  const hits = new Map();
  setInterval(() => hits.clear(), 60_000).unref();
  return (req, res, next) => {
    const key = req.ip ?? 'unknown';
    const n = (hits.get(key) ?? 0) + 1;
    hits.set(key, n);
    if (n > perMinute) {
      res.set('Retry-After', '60');
      return res.status(429).json({ error: 'rate_limited' });
    }
    next();
  };
}
