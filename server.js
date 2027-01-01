import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
try {
  process.loadEnvFile?.(path.join(__dirname, '.env'));
} catch (err) {
  if (err?.code !== 'ENOENT') throw err;
}

const port = Number(process.env.PORT || 8080);
const host = process.env.K_SERVICE ? '0.0.0.0' : '127.0.0.1';
const publicPath = path.join(__dirname, 'public');
const firebaseConfigPath = path.join(__dirname, 'firebase-applet-config.json');

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.mjs': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.webmanifest': 'application/manifest+json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.ico': 'image/x-icon',
};

// v19.0.0 Wave 5 Major Upgrade: Real-Time Multi-Device HQ Command Room (<300ms SSE Relay, Zero Youth PII)
const HQ_ROOMS = new Map();
const MAX_HQ_ROOMS = 24;
const MAX_ROOM_PULSES = 100;
const HQ_ROOM_TTL_MS = 18 * 60 * 60 * 1000;

function scrubServerZeroPii(raw = '') {
  return String(raw ?? '')
    .replace(/[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}/gi, '[REDACTED-EMAIL]')
    .replace(/\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b/g, '[REDACTED-PHONE]')
    .slice(0, 280);
}

function pruneHqRooms() {
  const now = Date.now();
  for (const [code, rm] of HQ_ROOMS.entries()) {
    if (rm.clients.size === 0 && now - rm.updatedAtMs > HQ_ROOM_TTL_MS) {
      HQ_ROOMS.delete(code);
    }
  }
  while (HQ_ROOMS.size > MAX_HQ_ROOMS) {
    const oldestKey = HQ_ROOMS.keys().next().value;
    if (!oldestKey) break;
    HQ_ROOMS.delete(oldestKey);
  }
}

function getOrCreateHqRoom(code, pin = '') {
  pruneHqRooms();
  let rm = HQ_ROOMS.get(code);
  if (!rm) {
    rm = {
      roomCode: code,
      pin: String(pin || '').trim().slice(0, 12),
      pulses: [],
      clients: new Map(),
      updatedAtMs: Date.now(),
    };
    HQ_ROOMS.set(code, rm);
  } else if (!rm.pin && pin) {
    rm.pin = String(pin).trim().slice(0, 12);
  }
  rm.updatedAtMs = Date.now();
  return rm;
}

function buildRoomPresenceList(rm) {
  return Array.from(rm.clients.values()).map((c) => ({
    clientId: c.clientId,
    role: c.role,
    deviceLabel: c.deviceLabel,
    joinedAtIso: c.joinedAtIso,
  }));
}

function broadcastHqRoomEvent(rm, eventName, payloadObj) {
  const frame = `event: ${eventName}\ndata: ${JSON.stringify(payloadObj)}\n\n`;
  for (const [cid, client] of rm.clients.entries()) {
    try {
      client.res.write(frame);
    } catch {
      rm.clients.delete(cid);
    }
  }
}

const server = http.createServer((req, res) => {
  const reqUrl = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  let pathname = decodeURIComponent(reqUrl.pathname);

  if (pathname === '/api/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ status: 'ok', app: 'Frontier Activities Hub', version: '19.0.0' }));
    return;
  }

  const hqMatch = pathname.match(/^\/api\/hq-room\/([A-Za-z0-9-]{4,20})\/(stream|snapshot|events)$/);
  if (hqMatch) {
    const roomCode = hqMatch[1].toUpperCase();
    const action = hqMatch[2];
    const suppliedPin = String(req.headers['x-hq-pin'] || reqUrl.searchParams.get('pin') || '').trim().slice(0, 12);
    const existing = HQ_ROOMS.get(roomCode);
    if (existing && existing.pin && suppliedPin && existing.pin !== suppliedPin) {
      res.writeHead(403, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ error: 'HQ Room PIN mismatch' }));
      return;
    }

    if (action === 'snapshot' && req.method === 'GET') {
      const rm = getOrCreateHqRoom(roomCode, suppliedPin);
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify({
        roomCode: rm.roomCode,
        connectedDevices: buildRoomPresenceList(rm),
        pulses: rm.pulses,
      }));
      return;
    }

    if (action === 'stream' && req.method === 'GET') {
      const rm = getOrCreateHqRoom(roomCode, suppliedPin);
      const clientId = `dev-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      const role = scrubServerZeroPii(reqUrl.searchParams.get('role') || 'CHAIR_HQ').slice(0, 32);
      const deviceLabel = scrubServerZeroPii(reqUrl.searchParams.get('device') || 'Support Device').slice(0, 40);

      res.writeHead(200, {
        'Content-Type': 'text/event-stream; charset=utf-8',
        'Cache-Control': 'no-cache, no-transform',
        Connection: 'keep-alive',
        'X-Accel-Buffering': 'no',
      });
      rm.clients.set(clientId, {
        clientId,
        role,
        deviceLabel,
        joinedAtIso: new Date().toISOString(),
        res,
      });

      res.write(`event: snapshot\ndata: ${JSON.stringify({
        roomCode: rm.roomCode,
        connectedDevices: buildRoomPresenceList(rm),
        pulses: rm.pulses,
      })}\n\n`);
      broadcastHqRoomEvent(rm, 'presence', { connectedDevices: buildRoomPresenceList(rm) });

      const hb = setInterval(() => {
        try {
          res.write(': hq-heartbeat\n\n');
        } catch {
          clearInterval(hb);
        }
      }, 20000);

      req.on('close', () => {
        clearInterval(hb);
        rm.clients.delete(clientId);
        rm.updatedAtMs = Date.now();
        broadcastHqRoomEvent(rm, 'presence', { connectedDevices: buildRoomPresenceList(rm) });
      });
      return;
    }

    if (action === 'events' && req.method === 'POST') {
      let bodyRaw = '';
      req.on('data', (chunk) => {
        bodyRaw += chunk;
        if (bodyRaw.length > 16384) req.destroy();
      });
      req.on('end', () => {
        try {
          const parsed = JSON.parse(bodyRaw || '{}');
          const rm = getOrCreateHqRoom(roomCode, suppliedPin || parsed.pin || '');
          if (rm.pin && parsed.pin && String(parsed.pin).trim() !== rm.pin) {
            res.writeHead(403, { 'Content-Type': 'application/json; charset=utf-8' });
            res.end(JSON.stringify({ error: 'HQ Room PIN mismatch' }));
            return;
          }
          const pulse = {
            id: String(parsed.id || `hq-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`).slice(0, 48),
            kind: scrubServerZeroPii(parsed.kind || 'FIELD_PULSE').slice(0, 32),
            role: scrubServerZeroPii(parsed.role || 'CHAIR_HQ').slice(0, 32),
            deviceLabel: scrubServerZeroPii(parsed.deviceLabel || 'HQ Device').slice(0, 40),
            unitOrCraft: scrubServerZeroPii(parsed.unitOrCraft || '').slice(0, 48),
            numericVal: Number(parsed.numericVal) || 0,
            summary: scrubServerZeroPii(parsed.summary || 'HQ Command Update'),
            createdAtIso: new Date().toISOString(),
          };
          if (!rm.pulses.some((p) => p.id === pulse.id)) {
            rm.pulses.unshift(pulse);
            if (rm.pulses.length > MAX_ROOM_PULSES) rm.pulses.length = MAX_ROOM_PULSES;
          }
          rm.updatedAtMs = Date.now();
          broadcastHqRoomEvent(rm, 'pulse', { pulse, connectedCount: rm.clients.size });
          res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify({ ok: true, pulse, connectedCount: rm.clients.size }));
        } catch {
          res.writeHead(400, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify({ error: 'Invalid HQ Room pulse JSON' }));
        }
      });
      return;
    }
  }

  if (pathname === '/api/maps-config') {
    const rawClientId = process.env.GOOGLE_CLIENT_ID || process.env.VITE_GOOGLE_CLIENT_ID || '';
    const googleClientId = rawClientId.startsWith('YOUR_CLIENT_ID') ? '' : rawClientId;
    res.writeHead(200, {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'no-store',
    });
    res.end(JSON.stringify({
      apiKey: process.env.GOOGLE_MAPS_CLIENT_KEY || '',
      mapId: process.env.GOOGLE_MAPS_MAP_ID || 'DEMO_MAP_ID',
      googleClientId,
    }));
    return;
  }

  if (pathname === '/firebase-applet-config.json') {
    if (fs.existsSync(firebaseConfigPath)) {
      res.writeHead(200, {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'no-cache',
        'X-Content-Type-Options': 'nosniff',
      });
      fs.createReadStream(firebaseConfigPath).pipe(res);
      return;
    }
    res.writeHead(404, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ error: 'Firebase configuration missing' }));
    return;
  }

  if (pathname === '/') {
    pathname = '/index.html';
  }

  const candidate = path.normalize(path.join(publicPath, pathname));
  if (!candidate.startsWith(publicPath)) {
    res.writeHead(403);
    res.end('Forbidden');
    return;
  }

  let targetFile = candidate;
  if (!fs.existsSync(targetFile) || fs.statSync(targetFile).isDirectory()) {
    targetFile = path.join(publicPath, 'index.html');
  }

  if (!fs.existsSync(targetFile)) {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Not Found');
    return;
  }

  const ext = path.extname(targetFile).toLowerCase();
  const headers = {
    'Content-Type': MIME_TYPES[ext] || 'application/octet-stream',
    'X-Content-Type-Options': 'nosniff',
  };

  if (targetFile.endsWith('sw.js') || targetFile.endsWith('manifest.webmanifest') || targetFile.endsWith('index.html')) {
    headers['Cache-Control'] = 'no-cache';
  } else {
    headers['Cache-Control'] = 'public, max-age=86400';
  }

  res.writeHead(200, headers);
  fs.createReadStream(targetFile).pipe(res);
});

server.listen(port, host, () => {
  console.log(`Frontier Activities Hub listening at http://localhost:${port}`);
});
