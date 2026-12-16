import { WebSocketServer } from 'ws';
import { tokenMatches } from './auth.js';

const RELAYED = new Set(['offer', 'answer', 'candidate', 'hangup', 'decline', 'busy']);
const MAX_PEERS_PER_ROOM = 2;
const ID_PATTERN = /^[A-Za-z0-9_.-]{1,64}$/;

/**
 * WebRTC 訊號伺服器：只轉送 SDP 與 ICE candidate，不經手任何音訊。
 * 連線：wss://host/signal?room=<同步空間>&peer=<everley|rainne>&token=<APP_CLIENT_TOKEN>
 * 訊息：{ type, from, to, sdp?, sdpMid?, sdpMLineIndex?, candidate?, reason? }
 */
export function attachSignaling(server, path) {
  const wss = new WebSocketServer({ noServer: true, maxPayload: 64 * 1024 });
  /** @type {Map<string, Map<string, import('ws').WebSocket>>} */
  const rooms = new Map();

  server.on('upgrade', (req, socket, head) => {
    const url = new URL(req.url, 'http://localhost');
    if (url.pathname !== path) return socket.destroy();
    const room = url.searchParams.get('room') ?? '';
    const peer = url.searchParams.get('peer') ?? '';
    if (!tokenMatches(url.searchParams.get('token'))) {
      socket.write('HTTP/1.1 401 Unauthorized\r\nConnection: close\r\n\r\n');
      return socket.destroy();
    }
    if (!ID_PATTERN.test(room) || !ID_PATTERN.test(peer)) {
      socket.write('HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n');
      return socket.destroy();
    }
    wss.handleUpgrade(req, socket, head, (ws) => join(ws, room, peer));
  });

  function send(ws, msg) {
    if (ws.readyState === ws.OPEN) ws.send(JSON.stringify(msg));
  }

  function join(ws, room, peer) {
    let members = rooms.get(room);
    if (!members) rooms.set(room, (members = new Map()));
    const previous = members.get(peer);
    if (previous) previous.close(4000, 'replaced'); // 同一身份重新連線：取代舊連線
    else if (members.size >= MAX_PEERS_PER_ROOM) {
      send(ws, { type: 'error', reason: '此通話空間已滿（僅限兩人）' });
      return ws.close(4001, 'room_full');
    }
    members.set(peer, ws);
    ws.isAlive = true;
    console.log(`[signal] ${peer} joined ${room}（${members.size} 人）`);

    ws.on('pong', () => { ws.isAlive = true; });
    ws.on('message', (raw) => {
      let msg;
      try { msg = JSON.parse(raw.toString()); } catch { return send(ws, { type: 'error', reason: '訊息格式錯誤' }); }
      if (!msg || !RELAYED.has(msg.type)) return;
      const target = typeof msg.to === 'string' ? members.get(msg.to) : null;
      if (!target) {
        if (msg.type === 'offer') send(ws, { type: 'error', reason: '對方目前不在線上（未開啟 App 或未設定訊號伺服器）' });
        return;
      }
      send(target, { ...msg, from: peer }); // from 一律以伺服器驗證過的身份覆寫，避免偽造
    });
    ws.on('close', () => {
      if (members.get(peer) !== ws) return;
      members.delete(peer);
      for (const other of members.values()) send(other, { type: 'peer-left', from: peer });
      if (members.size === 0) rooms.delete(room);
      console.log(`[signal] ${peer} left ${room}`);
    });
  }

  const heartbeat = setInterval(() => {
    for (const ws of wss.clients) {
      if (!ws.isAlive) { ws.terminate(); continue; }
      ws.isAlive = false;
      ws.ping();
    }
  }, 30_000);
  heartbeat.unref();
  return wss;
}
