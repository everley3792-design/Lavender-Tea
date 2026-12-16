import http from 'node:http';
import express from 'express';
import { assertConfig, config } from './config.js';
import { rateLimit, requireAppToken } from './auth.js';
import { api } from './routes.js';
import { attachSignaling } from './signaling.js';

export function createServer() {
  const app = express();
  app.disable('x-powered-by');
  if (config.trustProxy) app.set('trust proxy', 1);
  app.use(express.json({ limit: '512kb' }));

  app.get('/', (_req, res) => res.type('text/plain').send('Spring Rain & Wintergreen backend is running.'));
  app.use('/api', requireAppToken, rateLimit(config.rateLimitPerMinute), api);
  app.use((err, _req, res, _next) => {
    if (err?.type === 'entity.parse.failed') return res.status(400).json({ error: 'invalid_json' });
    if (err?.type === 'entity.too.large') return res.status(413).json({ error: 'payload_too_large' });
    console.error('[internal]', err);
    res.status(500).json({ error: 'internal_error' });
  });
  app.use((_req, res) => res.status(404).json({ error: 'not_found' }));

  const server = http.createServer(app);
  attachSignaling(server, config.signalingPath);
  return server;
}

if (import.meta.url === `file://${process.argv[1]}`) {
  try {
    assertConfig();
  } catch (e) {
    console.error(`[fatal] ${e.message}`);
    process.exit(1);
  }
  const server = createServer();
  server.listen(config.port, () => {
    console.log(`[ready] http://localhost:${config.port}  model=${config.model}  fallbacks=${config.fallbacks ? 'default' : 'off'}  signaling=${config.signalingPath}`);
  });
  const shutdown = () => server.close(() => process.exit(0));
  process.on('SIGTERM', shutdown);
  process.on('SIGINT', shutdown);
}
