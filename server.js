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

const DERBY_BALLOTS = new Map();
const MAX_DERBY_BALLOTS = 24;
const BALLOT_TTL_MS = 18 * 60 * 60 * 1000;

function getOrCreateDerbyBallotRoom(code) {
  const now = Date.now();
  for (const [k, rm] of DERBY_BALLOTS.entries()) {
    if (now - rm.updatedAtMs > BALLOT_TTL_MS) DERBY_BALLOTS.delete(k);
  }
  while (DERBY_BALLOTS.size >= MAX_DERBY_BALLOTS && !DERBY_BALLOTS.has(code)) {
    const oldest = DERBY_BALLOTS.keys().next().value;
    if (!oldest) break;
    DERBY_BALLOTS.delete(oldest);
  }
  let rm = DERBY_BALLOTS.get(code);
  if (!rm) {
    rm = {
      ballotCode: code,
      eventTitle: 'Frontier District Pinewood Derby',
      isOpen: true,
      eligibleCars: [],
      votesByKey: new Map(),
      updatedAtMs: now,
    };
    DERBY_BALLOTS.set(code, rm);
  }
  return rm;
}

function serializeDerbyBallotRoom(rm) {
  const counts = { CRAFTSMANSHIP: {}, SCOUT_SPIRIT: {}, DESIGN: {} };
  for (const v of rm.votesByKey.values()) {
    const cat = counts[v.category] ? v.category : 'CRAFTSMANSHIP';
    counts[cat][v.carNumber] = (counts[cat][v.carNumber] || 0) + 1;
  }
  const rankCat = (obj) =>
    Object.entries(obj)
      .map(([carNumber, votes]) => ({ carNumber, votes }))
      .sort((a, b) => b.votes - a.votes || a.carNumber.localeCompare(b.carNumber, undefined, { numeric: true }));
  return {
    ballotCode: rm.ballotCode,
    eventTitle: rm.eventTitle,
    isOpen: rm.isOpen,
    totalVotes: rm.votesByKey.size,
    eligibleCars: rm.eligibleCars,
    tallies: {
      CRAFTSMANSHIP: rankCat(counts.CRAFTSMANSHIP),
      SCOUT_SPIRIT: rankCat(counts.SCOUT_SPIRIT),
      DESIGN: rankCat(counts.DESIGN),
    },
  };
}

const PUBLIC_EVENT_PORTALS = new Map();
const MAX_PUBLIC_PORTALS = 32;
const PORTAL_TTL_MS = 30 * 24 * 60 * 60 * 1000;

function sanitizePortalSlug(raw = '') {
  return String(raw || '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9-]/g, '-')
    .replace(/-+/g, '-')
    .replace(/^-|-$/g, '')
    .slice(0, 40);
}

function prunePublicPortals() {
  const now = Date.now();
  for (const [k, p] of PUBLIC_EVENT_PORTALS.entries()) {
    if (now - p.updatedAtMs > PORTAL_TTL_MS) PUBLIC_EVENT_PORTALS.delete(k);
  }
  while (PUBLIC_EVENT_PORTALS.size > MAX_PUBLIC_PORTALS) {
    const oldest = PUBLIC_EVENT_PORTALS.keys().next().value;
    if (!oldest) break;
    PUBLIC_EVENT_PORTALS.delete(oldest);
  }
}

const server = http.createServer((req, res) => {
  const reqUrl = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  let pathname = decodeURIComponent(reqUrl.pathname);

  if (pathname === '/api/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ status: 'ok', app: 'Frontier Activities Hub', version: '21.0.0' }));
    return;
  }

  // v20.0.0 Zero-PII Public Event Micro-Site Publisher (?portal=<EVENT_SLUG>)
  const portalMatch = pathname.match(/^\/api\/event-portal\/([A-Za-z0-9-]{3,40})(?:\/(publish))?$/);
  if (portalMatch) {
    const slug = sanitizePortalSlug(portalMatch[1]);
    const action = portalMatch[2] || 'get';
    prunePublicPortals();

    if (action === 'get' && req.method === 'GET') {
      const portal = PUBLIC_EVENT_PORTALS.get(slug);
      if (!portal || !portal.isPublished) {
        res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
        res.end(JSON.stringify({
          slug,
          isPublished: false,
          eventTitle: 'Frontier District Scouting Event Portal',
          districtBadge: 'Frontier District • Hawk Mountain Council',
          message: 'This public event micro-site is not currently published or has been closed by Event HQ.',
        }));
        return;
      }
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify(portal));
      return;
    }

    if (action === 'publish' && req.method === 'POST') {
      let bodyRaw = '';
      req.on('data', (chunk) => {
        bodyRaw += chunk;
        if (bodyRaw.length > 32768) req.destroy();
      });
      req.on('end', () => {
        try {
          const p = JSON.parse(bodyRaw || '{}');
          const cleanPortal = {
            slug,
            isPublished: p.isPublished !== false,
            eventTitle: scrubServerZeroPii(p.eventTitle || 'Frontier District Scouting Event').slice(0, 110),
            districtBadge: scrubServerZeroPii(p.districtBadge || 'Frontier District • Hawk Mountain Council').slice(0, 90),
            federationNote: scrubServerZeroPii(p.federationNote || '').slice(0, 160),
            targetDate: String(p.targetDate || '').replace(/[^0-9A-Za-z,\s/-]/g, '').slice(0, 32),
            venue: scrubServerZeroPii(p.venue || 'Hawk Mountain Scout Reservation').slice(0, 110),
            venueAddress: scrubServerZeroPii(p.venueAddress || '').slice(0, 140),
            weatherSummary: scrubServerZeroPii(p.weatherSummary || 'Field Weather Normal • Monitor Ch 1 HQ').slice(0, 140),
            weatherHoldActive: Boolean(p.weatherHoldActive),
            parkingStatus: scrubServerZeroPii(p.parkingStatus || 'Main Lot Open').slice(0, 60),
            packingChecklist: Array.isArray(p.packingChecklist)
              ? p.packingChecklist.slice(0, 14).map((x) => scrubServerZeroPii(x).slice(0, 120)).filter(Boolean)
              : [],
            runOfShow: Array.isArray(p.runOfShow)
              ? p.runOfShow.slice(0, 20).map((b) => ({
                  timeLabel: scrubServerZeroPii(b?.timeLabel || '').slice(0, 28),
                  title: scrubServerZeroPii(b?.title || '').slice(0, 90),
                  done: Boolean(b?.done),
                })).filter((b) => b.title)
              : [],
            adaptiveZones: Array.isArray(p.adaptiveZones)
              ? p.adaptiveZones.slice(0, 10).map((z) => ({
                  zoneName: scrubServerZeroPii(z?.zoneName || '').slice(0, 60),
                  wheelchairAccessible: z?.wheelchairAccessible !== false,
                  isSensoryQuietZone: Boolean(z?.isSensoryQuietZone),
                })).filter((z) => z.zoneName)
              : [],
            standingsTop5: Array.isArray(p.standingsTop5)
              ? p.standingsTop5.slice(0, 6).map((s) => scrubServerZeroPii(s).slice(0, 110)).filter(Boolean)
              : [],
            eventBoardCode: String(p.eventBoardCode || '').replace(/[^A-Za-z0-9-]/g, '').slice(0, 20),
            volunteerBoardCode: String(p.volunteerBoardCode || '').replace(/[^A-Za-z0-9-]/g, '').slice(0, 20),
            updatedAtIso: new Date().toISOString(),
            updatedAtMs: Date.now(),
          };
          PUBLIC_EVENT_PORTALS.set(slug, cleanPortal);
          res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify({ ok: true, portal: cleanPortal }));
        } catch {
          res.writeHead(400, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify({ error: 'Invalid public event portal JSON payload' }));
        }
      });
      return;
    }
  }

  // v19.4.0 Zero-PII Spectator QR "People's Choice" Craftsmanship Ballot (Car # Only, 1-Vote-Per-Device)
  const ballotMatch = pathname.match(/^\/api\/derby-ballot\/([A-Za-z0-9-]{4,20})(?:\/(sync|vote))?$/);
  if (ballotMatch) {
    const ballotCode = ballotMatch[1].toUpperCase();
    const ballotAction = ballotMatch[2] || 'get';
    const room = getOrCreateDerbyBallotRoom(ballotCode);

    if (ballotAction === 'get' && req.method === 'GET') {
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify(serializeDerbyBallotRoom(room)));
      return;
    }

    if ((ballotAction === 'sync' || ballotAction === 'vote') && req.method === 'POST') {
      let bodyRaw = '';
      req.on('data', (chunk) => {
        bodyRaw += chunk;
        if (bodyRaw.length > 16384) req.destroy();
      });
      req.on('end', () => {
        try {
          const parsed = JSON.parse(bodyRaw || '{}');
          if (ballotAction === 'sync') {
            if (Array.isArray(parsed.eligibleCars)) {
              room.eligibleCars = parsed.eligibleCars
                .slice(0, 200)
                .map((c) => ({
                  carNumber: String(c?.carNumber || '').replace(/[^A-Za-z0-9#-]/g, '').slice(0, 12),
                  unitLabel: scrubServerZeroPii(c?.unitLabel || 'Frontier Pack').slice(0, 28),
                  rankLabel: scrubServerZeroPii(c?.rankLabel || 'Cub Scout').slice(0, 24),
                }))
                .filter((c) => Boolean(c.carNumber));
            }
            if (typeof parsed.isOpen === 'boolean') room.isOpen = parsed.isOpen;
            if (parsed.eventTitle) room.eventTitle = scrubServerZeroPii(parsed.eventTitle).slice(0, 80);
            room.updatedAtMs = Date.now();
            res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
            res.end(JSON.stringify({ ok: true, ...serializeDerbyBallotRoom(room) }));
            return;
          }

          if (!room.isOpen) {
            res.writeHead(403, { 'Content-Type': 'application/json; charset=utf-8' });
            res.end(JSON.stringify({ error: 'Spectator ballot is currently closed by HQ.' }));
            return;
          }
          const voterToken = String(parsed.voterToken || '').replace(/[^A-Za-z0-9_-]/g, '').slice(0, 48);
          const category = ['CRAFTSMANSHIP', 'SCOUT_SPIRIT', 'DESIGN'].includes(parsed.category)
            ? parsed.category
            : 'CRAFTSMANSHIP';
          const carNumber = String(parsed.carNumber || '').replace(/^#/, '').replace(/[^A-Za-z0-9-]/g, '').slice(0, 12);
          if (!voterToken || voterToken.length < 6 || !carNumber) {
            res.writeHead(400, { 'Content-Type': 'application/json; charset=utf-8' });
            res.end(JSON.stringify({ error: 'Valid device voterToken and Car # required (Zero Youth PII).' }));
            return;
          }
          room.votesByKey.set(`${voterToken}::${category}`, {
            category,
            carNumber,
            castAtIso: new Date().toISOString(),
          });
          room.updatedAtMs = Date.now();
          res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify({ ok: true, category, carNumber, ...serializeDerbyBallotRoom(room) }));
        } catch {
          res.writeHead(400, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify({ error: 'Invalid ballot JSON payload' }));
        }
      });
      return;
    }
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
