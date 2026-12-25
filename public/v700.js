import {
  getFirestore,
  doc,
  getDoc,
  setDoc,
} from 'https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js';

// =========================================================================
// 1. DEFAULT v7.0.0 VOLUNTEER SHIFTS, KLONDIKE TOWNS & VENUE WGS84 GPS
// =========================================================================

export const DEFAULT_VOLUNTEER_SHIFTS = [
  { id: 'sh-checkin', roleTitle: 'Trailhead / Gym Check-In & Patch Table', stationLabel: 'HQ Check-In', timeWindow: '7:45 AM – 9:30 AM', focusTrack: 'CUB_SCOUTS', neededCount: 2, filledCount: 0 },
  { id: 'sh-scale', roleTitle: 'Pinewood 5.00 oz Scale & 6-Point Inspector', stationLabel: 'Inspection Impound', timeWindow: '8:00 AM – 9:45 AM', focusTrack: 'CUB_SCOUTS', neededCount: 2, filledCount: 0 },
  { id: 'sh-fa-judge', roleTitle: 'First Aid Meet Medical Judge (EMT / RN / WFA / Scouter)', stationLabel: 'Stations 1–5', timeWindow: '8:30 AM – 12:30 PM', focusTrack: 'SCOUTS_BSA', neededCount: 5, filledCount: 0 },
  { id: 'sh-range', roleTitle: 'Certified Archery / BB Shooting Sports Rangemaster', stationLabel: 'Range Bay', timeWindow: '9:00 AM – 2:00 PM', focusTrack: 'CUB_SCOUTS', neededCount: 2, filledCount: 0 },
  { id: 'sh-health', roleTitle: 'Designated Event Health Officer & First Aid Tent', stationLabel: 'Ch 3 Medical HQ', timeWindow: '7:45 AM – 2:30 PM', focusTrack: 'SCOUTS_BSA', neededCount: 1, filledCount: 0 },
  { id: 'sh-hosp', roleTitle: 'Hospitality, Coffee & Allergy-Safe Hydration Lead', stationLabel: 'Commissary / Pavilion', timeWindow: '8:00 AM – 1:00 PM', focusTrack: 'CUB_SCOUTS', neededCount: 2, filledCount: 0 },
];

export const DEFAULT_KLONDIKE_TOWNS = [
  'Town 1: Skagway First Aid',
  'Town 2: Chilkoot Knots & Lashings',
  'Town 3: Dawson Fire-Building',
  'Town 4: Yukon Compass & Bearings',
  'Town 5: Whitehorse Emergency Shelter',
  'Town 6: Nome Team Problem Solving',
];

export function generateVolunteerBoardCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const arr = new Uint8Array(8);
  window.crypto.getRandomValues(arr);
  return 'VB' + Array.from(arr, (b) => chars[b % chars.length]).join('');
}

export function lookupVenueGps(venueIdOrName = '') {
  const key = String(venueIdOrName).toLowerCase();
  if (key.includes('hmsr') || key.includes('hawk mountain scout reservation') || key.includes('blue mountain')) {
    return {
      venueId: 'ven-hmsr',
      hqLat: 40.5831,
      hqLon: -76.0964,
      parkingLat: 40.5818,
      parkingLon: -76.0945,
      erName: 'Lehigh Valley Hospital–Schuylkill (Pottsville)',
      erLat: 40.6815,
      erLon: -76.1916,
      spanLatDeg: 0.0036,
      spanLonDeg: 0.0048,
    };
  }
  if (key.includes('oley')) {
    return {
      venueId: 'ven-oley',
      hqLat: 40.3895,
      hqLon: -75.7924,
      parkingLat: 40.3887,
      parkingLon: -75.7912,
      erName: 'Reading Hospital – Tower Health (West Reading)',
      erLat: 40.3292,
      erLon: -75.9482,
      spanLatDeg: 0.0036,
      spanLonDeg: 0.0048,
    };
  }
  if (key.includes('beaver') || key.includes('ven-hmc') || key.includes('5027 pottsville') || key.includes('service center')) {
    return {
      venueId: 'ven-hmc',
      hqLat: 40.3982,
      hqLon: -75.9522,
      parkingLat: 40.3980,
      parkingLon: -75.9519,
      erName: 'Reading Hospital – Tower Health (West Reading)',
      erLat: 40.3292,
      erLon: -75.9482,
      spanLatDeg: 0.0024,
      spanLonDeg: 0.0032,
    };
  }
  return {
    venueId: 'ven-gym',
    hqLat: 40.3750,
    hqLon: -75.8350,
    parkingLat: 40.3745,
    parkingLon: -75.8342,
    erName: 'Reading Hospital – Tower Health',
    erLat: 40.3292,
    erLon: -75.9482,
    spanLatDeg: 0.0030,
    spanLonDeg: 0.0040,
  };
}

export function interpolatePinGps(meta, xPct = 0.5, yPct = 0.5) {
  const nx = xPct <= 1.05 && yPct <= 1.05 ? Math.max(0, Math.min(1, xPct)) : Math.max(0, Math.min(100, xPct)) / 100;
  const ny = xPct <= 1.05 && yPct <= 1.05 ? Math.max(0, Math.min(1, yPct)) : Math.max(0, Math.min(100, yPct)) / 100;
  return {
    lat: meta.hqLat + (0.5 - ny) * meta.spanLatDeg,
    lon: meta.hqLon + (nx - 0.5) * meta.spanLonDeg,
  };
}

export function buildSatelliteUrl(lat, lon, zoom = 18) {
  return `https://www.google.com/maps/@?api=1&map_action=map&center=${Number(lat).toFixed(6)},${Number(lon).toFixed(6)}&zoom=${zoom}&basemap=satellite`;
}

export function buildErDirectionsUrl(meta) {
  return `https://www.google.com/maps/dir/?api=1&origin=${meta.hqLat.toFixed(6)},${meta.hqLon.toFixed(6)}&destination=${meta.erLat.toFixed(6)},${meta.erLon.toFixed(6)}&travelmode=driving`;
}

export function buildParkingPinUrl(meta) {
  return `https://www.google.com/maps/search/?api=1&query=${meta.parkingLat.toFixed(6)},${meta.parkingLon.toFixed(6)}`;
}

// =========================================================================
// 2. KLONDIKE DERBY & CUB SPRING REGATTA / ROCKET / FISHING ENGINES
// =========================================================================

export function formatMmSs(totalSec = 0) {
  const sec = Number(totalSec) || 0;
  if (sec <= 0) return '--:--';
  const m = Math.floor(sec / 60);
  const s = sec % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

export function computeKlondikeStandings(runs = []) {
  if (!Array.isArray(runs) || runs.length === 0) return [];
  const timed = runs.filter((r) => (Number(r.sledRaceElapsedSec) || 0) > 0)
    .sort((a, b) => Number(a.sledRaceElapsedSec) - Number(b.sledRaceElapsedSec));
  const bonusById = new Map();
  timed.forEach((r, idx) => {
    const b = idx === 0 ? 15 : idx === 1 ? 12 : idx === 2 ? 10 : idx === 3 ? 8 : 5;
    bonusById.set(r.id, b);
  });

  return runs.map((r) => {
    const sledPoints = Math.min(28, Math.max(0, Number(r.sledInspectionPoints) || 0));
    const townObj = r.townSkillPoints || {};
    const townPoints = Object.values(townObj).reduce((acc, v) => acc + Math.min(20, Math.max(0, Number(v) || 0)), 0);
    const nuggetsBonus = Math.min(25, Math.max(0, Number(r.goldNuggetsBonus) || 0));
    const sprintBonus = bonusById.get(r.id) || 0;
    const elapsed = Number(r.sledRaceElapsedSec) || 0;
    return {
      id: r.id,
      unitLabel: r.unitLabel || 'Troop',
      patrolName: r.patrolName || 'Patrol',
      sledPoints,
      townPoints,
      nuggetsBonus,
      sprintBonus,
      totalPoints: sledPoints + townPoints + nuggetsBonus + sprintBonus,
      sledRaceElapsedSec: elapsed,
      sledTime: formatMmSs(elapsed),
    };
  }).sort((a, b) =>
    b.totalPoints - a.totalPoints ||
    (b.townPoints + b.sledPoints) - (a.townPoints + a.sledPoints) ||
    ((a.sledRaceElapsedSec || 999999) - (b.sledRaceElapsedSec || 999999))
  ).map((st, idx) => ({ ...st, rank: idx + 1 }));
}

export function computeSpringStandings(cubSpring = {}) {
  const entries = Array.isArray(cubSpring.entries) ? [...cubSpring.entries] : [];
  const mode = cubSpring.eventMode || 'RAINGUTTER_REGATTA';
  if (mode === 'FISHING_DERBY' || mode === 'SPACE_ROCKET_DERBY') {
    return entries.sort((a, b) => (Number(b.bestMetric) || 0) - (Number(a.bestMetric) || 0) || (b.wins || 0) - (a.wins || 0));
  }
  return entries.sort((a, b) => (a.losses || 0) - (b.losses || 0) || (b.wins || 0) - (a.wins || 0));
}

export function generateNextSpringRound(cubSpring = {}) {
  const entries = Array.isArray(cubSpring.entries) ? cubSpring.entries : [];
  const matches = Array.isArray(cubSpring.matches) ? [...cubSpring.matches] : [];
  const active = entries.filter((e) => (Number(e.losses) || 0) < 2);
  if (active.length < 2) return cubSpring;
  if (matches.some((m) => !m.winnerCraft && m.craftB !== 'BYE')) return cubSpring;

  const nextRound = matches.reduce((mx, m) => Math.max(mx, Number(m.roundNumber) || 0), 0) + 1;
  let nextMatchNum = matches.reduce((mx, m) => Math.max(mx, Number(m.matchNumber) || 0), 0) + 1;
  const undefeated = active.filter((e) => (Number(e.losses) || 0) === 0);
  const oneLoss = active.filter((e) => (Number(e.losses) || 0) === 1);
  const added = [];

  if (undefeated.length === 1 && oneLoss.length === 1) {
    added.push({ matchNumber: nextMatchNum++, roundNumber: nextRound, bracketSide: 'CHAMPIONSHIP', craftA: undefeated[0].craftNumber, craftB: oneLoss[0].craftNumber, winnerCraft: '' });
  } else {
    const pairSide = (arr, side) => {
      for (let i = 0; i < arr.length; i += 2) {
        const a = arr[i];
        const b = arr[i + 1];
        if (b) {
          added.push({ matchNumber: nextMatchNum++, roundNumber: nextRound, bracketSide: side, craftA: a.craftNumber, craftB: b.craftNumber, winnerCraft: '' });
        } else if (arr.length > 1) {
          added.push({ matchNumber: nextMatchNum++, roundNumber: nextRound, bracketSide: side, craftA: a.craftNumber, craftB: 'BYE', winnerCraft: a.craftNumber });
        }
      }
    };
    if (undefeated.length >= 2) pairSide(undefeated, 'WINNERS');
    if (oneLoss.length >= 2) pairSide(oneLoss, 'CONSOLATION');
    if (added.length === 0 && active.length >= 2) pairSide(active, 'CHAMPIONSHIP');
  }
  return { ...cubSpring, matches: [...matches, ...added] };
}

export function recordSpringMatchWinner(cubSpring, matchNumber, winnerCraft) {
  const matches = (cubSpring.matches || []).map((m) =>
    Number(m.matchNumber) === Number(matchNumber) && !m.winnerCraft ? { ...m, winnerCraft } : m
  );
  const target = (cubSpring.matches || []).find((m) => Number(m.matchNumber) === Number(matchNumber));
  if (!target || target.winnerCraft) return cubSpring;
  const loserCraft = target.craftA === winnerCraft ? target.craftB : target.craftA;
  const entries = (cubSpring.entries || []).map((e) => {
    if (e.craftNumber === winnerCraft) return { ...e, wins: (Number(e.wins) || 0) + 1 };
    if (e.craftNumber === loserCraft) return { ...e, losses: (Number(e.losses) || 0) + 1 };
    return e;
  });
  return { ...cubSpring, entries, matches };
}

export function approveClaimIntoState(st, claim, targetActivityId) {
  st.teamMembers = st.teamMembers || [];
  const memberId = `tm-claim-${claim.id}`;
  const tags = String(claim.credentialTagsCsv || 'YPT')
    .split(/[,;\s]+/)
    .map((x) => x.trim().toUpperCase())
    .filter(Boolean);
  const contact = String(claim.contactNote || '').trim();
  const newMember = {
    id: memberId,
    name: claim.volunteerName || 'Frontier Volunteer',
    focusTrack: 'CUB_SCOUTS',
    assignedActivityId: targetActivityId || '',
    roleTitle: claim.shiftTitle || 'Event Station Volunteer',
    phone: contact && !contact.includes('@') ? contact : '',
    email: contact && contact.includes('@') ? contact : '',
    stage: 'CONFIRMED',
    radioChannel: /health|medical/i.test(claim.shiftTitle) ? 'Ch 3 Medical' : 'Ch 7 Stations',
    arrivalTime: '7:45 AM',
    stationGearNotes: claim.unitAffiliation ? `Unit: ${claim.unitAffiliation}` : 'Signed up via Volunteer QR',
    eventsServedCount: 0,
    serviceHours: 0,
    credentialTags: tags.length ? tags : ['YPT'],
    yptExpirationDate: claim.yptExpirationDate || '',
    specialtyCertExpirationDate: '',
  };
  const idx = st.teamMembers.findIndex((m) => m.id === memberId);
  if (idx >= 0) st.teamMembers[idx] = newMember;
  else st.teamMembers.push(newMember);

  st.volunteerShiftBoard = st.volunteerShiftBoard || { shifts: [...DEFAULT_VOLUNTEER_SHIFTS], pendingClaims: [] };
  st.volunteerShiftBoard.shifts = (st.volunteerShiftBoard.shifts || DEFAULT_VOLUNTEER_SHIFTS).map((s) =>
    s.id === claim.shiftId && !claim.approvedIntoTeam
      ? { ...s, filledCount: Math.min(Number(s.neededCount) || 1, (Number(s.filledCount) || 0) + 1) }
      : s
  );
  st.volunteerShiftBoard.pendingClaims = (st.volunteerShiftBoard.pendingClaims || []).map((c) =>
    c.id === claim.id ? { ...c, approvedIntoTeam: true } : c
  );
}

export function applyUnitSubmissionToState(st, sub, targetActivityId) {
  st.unitBoardSubmissions = st.unitBoardSubmissions || [];
  if (st.unitBoardSubmissions.some((x) => x.id === sub.id && x.appliedToActivity)) return false;

  const unitLabel = String(sub.unitLabel || 'Frontier Unit').trim();
  const unitId = `u-${unitLabel.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;
  st.frontierUnits = st.frontierUnits || [];
  let unitEntry = st.frontierUnits.find((u) => u.unitLabel.toLowerCase() === unitLabel.toLowerCase());
  if (!unitEntry) {
    unitEntry = { id: unitId, unitLabel, unitType: /^troop/i.test(unitLabel) ? 'TROOP' : 'PACK' };
    st.frontierUnits.push(unitEntry);
  }

  const act = (st.activities || []).find((a) => a.id === targetActivityId) || (st.activities || [])[0];
  if (act) {
    if (sub.submissionType === 'GATE_CHECKIN') {
      st.derbyAndCheckIn = st.derbyAndCheckIn || {};
      const rest = (st.derbyAndCheckIn.unitCheckIns || []).filter(
        (c) => !(c.activityId === act.id && String(c.unitLabel).toLowerCase() === unitLabel.toLowerCase())
      );
      rest.push({
        id: `uci-${sub.id}`,
        activityId: act.id,
        unitLabel,
        youthCount: Number(sub.youthCount) || 0,
        adultCount: Number(sub.adultCount) || 0,
        paidVerified: true,
        twoDeepVerified: (Number(sub.adultCount) || 0) >= 2,
      });
      st.derbyAndCheckIn.unitCheckIns = rest;
      const forAct = rest.filter((c) => c.activityId === act.id);
      act.checkedInUnits = forAct.length;
      act.checkedInYouth = forAct.reduce((s, x) => s + (Number(x.youthCount) || 0), 0);
      act.checkedInAdults = forAct.reduce((s, x) => s + (Number(x.adultCount) || 0), 0);
      act.unitParticipation = { ...(act.unitParticipation || {}), [unitEntry.id]: 'CHECKED_IN' };
      if (sub.dietarySummary && !String(act.promoNotes || '').includes(sub.dietarySummary)) {
        act.promoNotes = [act.promoNotes, `Gate Allergy (${unitLabel}): ${sub.dietarySummary}`].filter(Boolean).join('\n');
      }
    } else {
      const stars = '★'.repeat(Math.min(5, Math.max(1, Number(sub.ratingStars) || 5)));
      if (sub.aarKeep) {
        const line = `[${unitLabel} ${stars}] ${sub.aarKeep}`;
        if (!String(act.aarKeep || '').includes(line)) {
          act.aarKeep = [act.aarKeep, line].filter(Boolean).join('\n');
        }
      }
      if (sub.aarFix) {
        const fixLine = `${sub.aarFix} (${unitLabel})`;
        if (!String(act.aarFix || '').includes(fixLine)) {
          act.aarFix = [act.aarFix, fixLine].filter(Boolean).join('\n');
        }
      }
    }
  }
  st.unitBoardSubmissions = [...st.unitBoardSubmissions.filter((x) => x.id !== sub.id), { ...sub, appliedToActivity: true }];
  return true;
}

// =========================================================================
// 3. CLIENT-SIDE GOOGLE IDENTITY SERVICES (GSI) WORKSPACE BINDER PUBLISHER
//    (Strictly In-Memory Token Cache + Least-Privilege Scopes + Confirm Modal)
// =========================================================================

export const WORKSPACE_SCOPES = [
  'https://www.googleapis.com/auth/documents',
  'https://www.googleapis.com/auth/drive.file',
  'https://www.googleapis.com/auth/calendar.events.readonly',
  'https://www.googleapis.com/auth/calendar.calendarlist.readonly',
];

let gsiTokenClient = null;
let gsiInitializedForClientId = '';
let cachedWorkspaceAccessToken = null;
let workspaceTokenExpiryMs = 0;
let inFlightWorkspaceAuth = null;

export function clearWorkspaceAccessToken() {
  cachedWorkspaceAccessToken = null;
  workspaceTokenExpiryMs = 0;
  inFlightWorkspaceAuth = null;
}

export function hasValidWorkspaceToken() {
  return Boolean(cachedWorkspaceAccessToken && Date.now() < workspaceTokenExpiryMs);
}

export function getGoogleGButtonSvg() {
  return `<svg version="1.1" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 48 48" style="width:18px;height:18px;flex-shrink:0;" aria-hidden="true"><path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"/><path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"/><path fill="#FBBC05" d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"/><path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l7.98 6.19C6.51 42.62 14.62 48 24 48z"/></svg>`;
}

export async function getWorkspaceAccessToken(clientId, { interactive = true } = {}) {
  if (hasValidWorkspaceToken()) return cachedWorkspaceAccessToken;
  if (!interactive) throw new Error('Not authenticated');
  if (!clientId || clientId.startsWith('YOUR_CLIENT_ID')) {
    throw new Error('GOOGLE_CLIENT_ID_MISSING');
  }
  if (!window.google?.accounts?.oauth2) {
    throw new Error('Google Identity Services script still loading — try again in a second.');
  }
  if (inFlightWorkspaceAuth) return inFlightWorkspaceAuth;

  inFlightWorkspaceAuth = new Promise((resolve, reject) => {
    const tid = window.setTimeout(() => {
      inFlightWorkspaceAuth = null;
      reject(new Error('Google Workspace authorization timed out.'));
    }, 60000);

    if (!gsiTokenClient || gsiInitializedForClientId !== clientId) {
      gsiTokenClient = window.google.accounts.oauth2.initTokenClient({
        client_id: clientId,
        scope: WORKSPACE_SCOPES.join(' '),
        callback: (res) => {
          window.clearTimeout(tid);
          inFlightWorkspaceAuth = null;
          if (res.error || !res.access_token) {
            reject(new Error(res.error_description || res.error || 'Authorization cancelled'));
            return;
          }
          cachedWorkspaceAccessToken = res.access_token;
          workspaceTokenExpiryMs = Date.now() + ((res.expires_in || 3599) - 300) * 1000;
          resolve(res.access_token);
        },
        error_callback: (err) => {
          window.clearTimeout(tid);
          inFlightWorkspaceAuth = null;
          reject(new Error(err?.message || err?.type || 'popup_blocked'));
        },
      });
      gsiInitializedForClientId = clientId;
    }
    gsiTokenClient.requestAccessToken({});
  });
  return inFlightWorkspaceAuth;
}

async function fetchWorkspaceApi(url, clientId, init = {}) {
  const token = await getWorkspaceAccessToken(clientId, { interactive: true });
  const headers = new Headers(init.headers || {});
  headers.set('Authorization', `Bearer ${token}`);
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  const res = await fetch(url, { ...init, headers });
  if (res.status === 401) {
    clearWorkspaceAccessToken();
    throw new Error('401 Unauthorized: Google Workspace session expired — please authorize again.');
  }
  if (!res.ok) {
    throw new Error(`Google Workspace API (${res.status}): ${(await res.text()) || res.statusText}`);
  }
  return res.status === 204 ? null : await res.json();
}

export async function createMasterBinderGoogleDoc(clientId, docTitle, binderBodyText) {
  const created = await fetchWorkspaceApi('https://docs.googleapis.com/v1/documents', clientId, {
    method: 'POST',
    body: JSON.stringify({ title: docTitle }),
  });
  const docId = created?.documentId;
  if (!docId) throw new Error('Google Docs API did not return a documentId.');

  await fetchWorkspaceApi(`https://docs.googleapis.com/v1/documents/${encodeURIComponent(docId)}:batchUpdate`, clientId, {
    method: 'POST',
    body: JSON.stringify({
      requests: [
        {
          insertText: {
            location: { index: 1 },
            text: binderBodyText,
          },
        },
      ],
    }),
  });
  return `https://docs.google.com/document/d/${encodeURIComponent(docId)}/edit`;
}

// =========================================================================
// 3B. v7.2.0 GOOGLE CALENDAR REST SYNC, .ICS PARSER & USER-ONLY V6 MIGRATION
// =========================================================================

export function inferTrackFromCalendarText(title = '', details = '', fallbackTrack = 'CUB_SCOUTS') {
  const hay = `${title} ${details}`.toLowerCase();
  if (hay.includes('day camp') || hay.includes('twilight camp')) return 'DAY_CAMP';
  if (
    hay.includes('pinewood') ||
    hay.includes('cub') ||
    hay.includes('pack ') ||
    hay.includes('regatta') ||
    hay.includes('raingutter') ||
    hay.includes('rocket') ||
    hay.includes('webelos') ||
    hay.includes('arrow of light') ||
    hay.includes('spook')
  ) {
    return 'CUB_SCOUTS';
  }
  if (
    hay.includes('first aid') ||
    hay.includes('klondike') ||
    hay.includes('camporee') ||
    hay.includes('scouts bsa') ||
    hay.includes('troop') ||
    hay.includes('patrol') ||
    hay.includes('merit badge') ||
    hay.includes('order of the arrow')
  ) {
    return 'SCOUTS_BSA';
  }
  return ['CUB_SCOUTS', 'SCOUTS_BSA', 'DAY_CAMP'].includes(fallbackTrack) ? fallbackTrack : 'CUB_SCOUTS';
}

export function inferSeasonFromIsoDate(isoDate = '') {
  const m = Number(String(isoDate).slice(5, 7));
  if (m >= 3 && m <= 5) return 'Spring';
  if (m >= 6 && m <= 8) return 'Summer';
  if (m >= 9 && m <= 11) return 'Fall';
  return 'Winter';
}

function inferCategoryKey(title = '', track = 'CUB_SCOUTS') {
  const low = String(title).toLowerCase();
  if (low.includes('pinewood')) return 'PINEWOOD_DERBY';
  if (low.includes('first aid')) return 'FIRST_AID_MEET';
  if (track === 'DAY_CAMP') return 'DAY_CAMP_OPS';
  if (track === 'CUB_SCOUTS' && (low.includes('spring') || low.includes('regatta') || low.includes('rocket'))) return 'CUB_SPRING';
  if (track === 'CUB_SCOUTS' && low.includes('fall')) return 'CUB_FALL';
  return 'GCAL_SYNC';
}

function hashStableCalendarId(uid = '') {
  let h1 = 0x811c9dc5;
  let h2 = 0x01000193;
  const s = String(uid).trim();
  for (let i = 0; i < s.length; i += 1) {
    const c = s.charCodeAt(i);
    h1 = Math.imul(h1 ^ c, 0x01000193) >>> 0;
    h2 = Math.imul(h2 ^ (c + i), 0x85ebca6b) >>> 0;
  }
  return `gcal-${h1.toString(16).padStart(8, '0')}${h2.toString(16).padStart(8, '0')}`;
}

export async function listUserGoogleCalendars(clientId) {
  const data = await fetchWorkspaceApi(
    'https://www.googleapis.com/calendar/v3/users/me/calendarList?minAccessRole=reader',
    clientId
  );
  const items = Array.isArray(data?.items) ? data.items : [];
  return items
    .map((c) => ({
      id: c.id || 'primary',
      summary: c.summaryOverride || c.summary || c.id || 'Google Calendar',
      primary: Boolean(c.primary),
    }))
    .sort((a, b) => Number(b.primary) - Number(a.primary) || a.summary.localeCompare(b.summary));
}

export async function fetchGoogleCalendarEvents(clientId, calendarId = 'primary', fallbackTrack = 'CUB_SCOUTS') {
  const minDate = new Date(Date.now() - 30 * 86400000).toISOString();
  const maxDate = new Date(Date.now() + 730 * 86400000).toISOString();
  const url =
    `https://www.googleapis.com/calendar/v3/calendars/${encodeURIComponent(calendarId)}/events` +
    `?singleEvents=true&orderBy=startTime&maxResults=250` +
    `&timeMin=${encodeURIComponent(minDate)}&timeMax=${encodeURIComponent(maxDate)}`;
  const data = await fetchWorkspaceApi(url, clientId);
  const items = Array.isArray(data?.items) ? data.items : [];
  const results = [];
  items.forEach((ev) => {
    if (ev.status === 'cancelled') return;
    const title = String(ev.summary || '').trim();
    if (!title) return;
    const rawStart = ev.start?.date || ev.start?.dateTime || '';
    const startIsoDate = String(rawStart).slice(0, 10);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(startIsoDate)) return;
    const location = String(ev.location || '').trim();
    const description = String(ev.description || '').trim();
    const baseUid = ev.iCalUID || ev.id || `${calendarId}-${title}`;
    const uid = `${baseUid}::${startIsoDate}`;
    results.push({
      uid,
      title,
      startIsoDate,
      location,
      description,
      suggestedTrack: inferTrackFromCalendarText(title, description, fallbackTrack),
    });
  });
  return results;
}

export function parseIcsCalendarEvents(rawIcs = '', fallbackTrack = 'CUB_SCOUTS') {
  if (!String(rawIcs || '').trim()) return [];
  const unfolded = [];
  String(rawIcs).replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n').forEach((line) => {
    if ((line.startsWith(' ') || line.startsWith('\t')) && unfolded.length) {
      unfolded[unfolded.length - 1] += line.slice(1);
    } else {
      unfolded.push(line);
    }
  });
  const unescapeIcs = (v) =>
    String(v || '')
      .replace(/\\n/gi, '\n')
      .replace(/\\,/g, ',')
      .replace(/\\;/g, ';')
      .replace(/\\\\/g, '\\')
      .trim();

  const out = [];
  let inEv = false;
  let uid = '';
  let summary = '';
  let dtStart = '';
  let location = '';
  let description = '';

  unfolded.forEach((line) => {
    const t = line.trim();
    if (/^BEGIN:VEVENT$/i.test(t)) {
      inEv = true;
      uid = '';
      summary = '';
      dtStart = '';
      location = '';
      description = '';
    } else if (/^END:VEVENT$/i.test(t)) {
      if (inEv && summary) {
        const m = dtStart.match(/^(\d{4})(\d{2})(\d{2})/);
        if (m) {
          const iso = `${m[1]}-${m[2]}-${m[3]}`;
          const effUid = `${uid || `ics-${summary.toLowerCase()}`}::${iso}`;
          out.push({
            uid: effUid,
            title: summary,
            startIsoDate: iso,
            location,
            description,
            suggestedTrack: inferTrackFromCalendarText(summary, description, fallbackTrack),
          });
        }
      }
      inEv = false;
    } else if (inEv) {
      const idx = line.indexOf(':');
      if (idx > 0) {
        const key = line.slice(0, idx).split(';')[0].toUpperCase();
        const val = line.slice(idx + 1);
        if (key === 'UID') uid = unescapeIcs(val);
        else if (key === 'SUMMARY') summary = unescapeIcs(val);
        else if (key === 'DTSTART') dtStart = val.trim();
        else if (key === 'LOCATION') location = unescapeIcs(val);
        else if (key === 'DESCRIPTION') description = unescapeIcs(val);
      }
    }
  });
  const seen = new Set();
  return out
    .filter((e) => {
      if (seen.has(e.uid)) return false;
      seen.add(e.uid);
      return true;
    })
    .sort((a, b) => a.startIsoDate.localeCompare(b.startIsoDate));
}

export function upsertCalendarEventsIntoState(st, selectedEvents = []) {
  if (!Array.isArray(selectedEvents) || !selectedEvents.length) return 0;
  st.activities = Array.isArray(st.activities) ? st.activities : [];
  const tombstones = new Set(Array.isArray(st.deletedActivityIds) ? st.deletedActivityIds : []);
  const wasEmpty = st.activities.length === 0;
  let count = 0;

  selectedEvents.forEach((ev) => {
    const title = String(ev.title || '').trim();
    if (!title) return;
    const iso = String(ev.startIsoDate || '').trim();
    const yr = /^\d{4}-\d{2}-\d{2}$/.test(iso) ? Number(iso.slice(0, 4)) : (st.selectedCycleYear || 2027);
    const season = inferSeasonFromIsoDate(iso);
    const track = ['CUB_SCOUTS', 'SCOUTS_BSA', 'DAY_CAMP'].includes(ev.suggestedTrack) ? ev.suggestedTrack : 'CUB_SCOUTS';
    const stableId = hashStableCalendarId(ev.uid);
    tombstones.delete(stableId);

    const existingIdx = st.activities.findIndex(
      (a) =>
        a.id === stableId ||
        (a.googleCalendarEventId && a.googleCalendarEventId === ev.uid) ||
        (!a.googleCalendarEventId && String(a.title || '').toLowerCase() === title.toLowerCase() && a.targetDate === iso)
    );

    if (existingIdx >= 0) {
      const prev = st.activities[existingIdx];
      tombstones.delete(prev.id);
      st.activities[existingIdx] = {
        ...prev,
        title,
        targetDate: iso || prev.targetDate || '',
        cycleYear: yr,
        seasonLabel: season,
        venue: ev.location || prev.venue || '',
        promoNotes: prev.promoNotes || String(ev.description || '').slice(0, 400),
        googleCalendarEventId: ev.uid,
      };
      count += 1;
    } else {
      st.activities.push({
        id: stableId,
        title,
        track,
        categoryKey: inferCategoryKey(title, track),
        cycleYear: yr,
        seasonLabel: season,
        targetDate: iso,
        dateLockStatus: track === 'DAY_CAMP' ? 'DAY_CAMP_COUNCIL' : 'NEEDS_DATE',
        venue: ev.location || '',
        registrationUrl: '',
        feePerYouth: 0,
        fixedCostEstimate: 0,
        perScoutVariableCost: 0,
        expectedYouthForBudget: 40,
        promoStage: 'NOT_STARTED',
        promoNotes: String(ev.description || '').slice(0, 400),
        checkedInUnits: 0,
        checkedInYouth: 0,
        checkedInAdults: 0,
        budgetIncome: 0,
        budgetExpenses: 0,
        budgetNotes: '',
        aarKeep: '',
        aarFix: '',
        aarNotes: '',
        googleCalendarEventId: ev.uid,
        unitParticipation: {},
        runOfShow: [],
        checklist: [
          { id: `g1-${Date.now()}-${count}`, title: 'Confirm 18-month date lock w/ Council Activities Committee', done: false },
          { id: `g2-${Date.now()}-${count}`, title: 'Verify venue reservation, COI & SAFE pre-flight', done: false },
        ],
      });
      count += 1;
    }
  });

  st.activities.sort((a, b) =>
    String(a.targetDate || '9999-99-99').localeCompare(String(b.targetDate || '9999-99-99')) ||
    String(a.title || '').localeCompare(String(b.title || ''))
  );
  st.deletedActivityIds = Array.from(tombstones);
  if (wasEmpty && st.activities.length > 0) {
    const yrs = st.activities.map((a) => a.cycleYear);
    if (!yrs.includes(st.selectedCycleYear)) {
      st.selectedCycleYear = yrs[0];
    }
  }
  return count;
}

const SEEDED_ACT_RE = /^(cub-fall|cub-pinewood|cub-spring|bsa-first-aid|day-camp-ops)-\d{4}$/;
const LEGACY_UNIT_IDS = new Set(['pack-307', 'pack-333', 'pack-358', 'pack-585', 'troop-358', 'troop-585', 'troop-377']);
const LEGACY_TOTE_IDS = new Set(['tote-track', 'tote-scale', 'tote-fa-1', 'tote-hq', 'tote-radios', 'tote-awards']);
const LEGACY_PROC_IDS = new Set(['proc-fall-patch', 'proc-derby-trophies', 'proc-fa-ribbons', 'proc-first-aid-awards', 'proc-spring-patch']);
const LEGACY_DC_IDS = new Set(['dc-sup-1', 'dc-sup-2']);
const LEGACY_ACTION_IDS = new Set(['act-init-1', 'act-init-2', 'act-init-3']);

export function isUntouchedSeededActivity(act = {}) {
  if (!SEEDED_ACT_RE.test(String(act.id || ''))) return false;
  if (act.googleCalendarEventId) return false;
  if (act.targetDate || act.councilSubmittedDate || act.venue || act.registrationUrl) return false;
  if (Number(act.feePerYouth) || Number(act.fixedCostEstimate) || Number(act.perScoutVariableCost)) return false;
  if (act.leadMemberId) return false;
  if ((act.promoStage && act.promoStage !== 'NOT_STARTED') || act.promoNotes) return false;
  if (Number(act.expectedUnits) || Number(act.checkedInUnits) || Number(act.checkedInYouth) || Number(act.checkedInAdults)) return false;
  if (Number(act.budgetIncome) || Number(act.budgetExpenses) || act.budgetNotes) return false;
  if (Object.values(act.unitParticipation || {}).some((v) => v && v !== 'NONE' && v !== 'NOT_CONTACTED')) return false;
  if (Array.isArray(act.safePreflightChecks) && act.safePreflightChecks.length > 0) return false;
  if ((act.checklist || []).some((c) => c?.done) || (act.runOfShow || []).some((r) => r?.done)) return false;
  if (act.aarKeep || act.aarFix || act.aarNotes) return false;
  if (act.dateLockStatus && act.dateLockStatus !== 'NEEDS_DATE' && act.dateLockStatus !== 'DAY_CAMP_COUNCIL') return false;
  return true;
}

export function migrateToUserOnlyV6(rawState = {}) {
  const st = { ...rawState };
  const rawVer = Number(st.schemaVersion) || 5;
  const tombstones = new Set(Array.isArray(st.deletedActivityIds) ? st.deletedActivityIds.filter(Boolean) : []);

  if (rawVer >= 6) {
    const filtered = (st.activities || []).filter((a) => !tombstones.has(a.id));
    st.activities = filtered;
    st.deletedActivityIds = Array.from(tombstones);
    st.schemaVersion = 6;
    return { state: st, didMigrate: false };
  }

  const survivingActs = [];
  (st.activities || []).forEach((a) => {
    if (!a || tombstones.has(a.id)) return;
    if (isUntouchedSeededActivity(a)) {
      tombstones.add(a.id);
    } else {
      survivingActs.push(a);
    }
  });

  const refUnitIds = new Set();
  survivingActs.forEach((a) => {
    Object.entries(a.unitParticipation || {}).forEach(([uid, stage]) => {
      if (stage && stage !== 'NONE' && stage !== 'NOT_CONTACTED') refUnitIds.add(uid);
    });
  });
  const refUnitLabels = new Set();
  const collectLbl = (arr) => (arr || []).forEach((x) => { if (x?.unitLabel) refUnitLabels.add(String(x.unitLabel).trim().toLowerCase()); });
  collectLbl(st.derbyAndCheckIn?.unitCheckIns);
  collectLbl(st.derbyAndCheckIn?.derbyCars);
  collectLbl(st.firstAidMeet?.patrolScores);
  collectLbl(st.klondikeDerby?.patrolRuns);
  collectLbl(st.cubSpringDerby?.entries);
  collectLbl(st.unitBoardSubmissions);

  st.frontierUnits = (st.frontierUnits || []).filter(
    (u) => !LEGACY_UNIT_IDS.has(u.id) || refUnitIds.has(u.id) || refUnitLabels.has(String(u.unitLabel || '').trim().toLowerCase())
  );
  st.gearTotes = (st.gearTotes || []).filter(
    (t) => !(LEGACY_TOTE_IDS.has(t.id) && (!t.status || t.status === 'Stored Ready') && !t.holderOrLocation)
  );
  st.procurementItems = (st.procurementItems || []).filter(
    (p) => !(LEGACY_PROC_IDS.has(p.id) && !Number(p.neededQuantity) && !Number(p.onHandCarryover) && !Number(p.unitCost) && (!p.status || p.status === 'SPEC_DRAFT'))
  );
  st.dayCampSupport = (st.dayCampSupport || []).filter(
    (d) => !(LEGACY_DC_IDS.has(d.id) && !Number(d.filledCount) && !d.assignedSummary)
  );
  st.actionItems = (st.actionItems || []).filter(
    (a) => !(LEGACY_ACTION_IDS.has(a.id) && !a.done && !a.dueDate)
  );
  if (
    Array.isArray(st.rotationConfig?.groupLabels) &&
    st.rotationConfig.groupLabels.join('|') === 'Pack 307|Pack 333|Pack 358|Pack 585|Den Group E|Den Group F'
  ) {
    st.rotationConfig = {
      ...st.rotationConfig,
      groupLabels: ['Group A', 'Group B', 'Group C', 'Group D', 'Group E', 'Group F'],
    };
  }

  st.activities = survivingActs;
  st.deletedActivityIds = Array.from(tombstones);
  st.schemaVersion = 6;
  return { state: st, didMigrate: true };
}

// =========================================================================
// 4. TWO-WAY FRONTIER FIELDHOUSE CROSS-DATABASE CLOUD BRIDGE
//    (`frontier-activities-db` <-> `frontier-fieldhouse-db` on `single-complex-h3x0l`)
// =========================================================================

export async function syncTwoWayWithFrontierFieldhouse(firebaseApp, user, appState) {
  if (!firebaseApp || !user) {
    throw new Error('Sign in with Google first to sync with Frontier Fieldhouse.');
  }
  const fhDb = getFirestore(firebaseApp, 'frontier-fieldhouse-db');
  const fhRef = doc(fhDb, 'fieldhouseWorkspaces', user.uid);
  const fhSnap = await getDoc(fhRef);
  let fhPayload = { schemaVersion: 3, frontierOnlyFilter: true, units: [], districtActivities: [], milestones: [] };
  let schemaVer = 3;
  const existsRemote = fhSnap.exists();

  if (existsRemote) {
    const data = fhSnap.data();
    schemaVer = Number(data?.schemaVersion) || 3;
    try {
      fhPayload = { ...fhPayload, ...JSON.parse(data?.payloadJson || '{}') };
    } catch {
      // keep clean baseline
    }
  }

  // 1. Pull new Packs / Troops from Frontier Fieldhouse
  const existingLabels = new Set((appState.frontierUnits || []).map((u) => String(u.unitLabel || '').toLowerCase()));
  let unitsAdded = 0;
  (fhPayload.units || []).forEach((u) => {
    const lbl = String(u?.name || '').trim();
    if (lbl && !existingLabels.has(lbl.toLowerCase())) {
      appState.frontierUnits = appState.frontierUnits || [];
      appState.frontierUnits.push({
        id: u.id || `u-${lbl.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`,
        unitLabel: lbl,
        unitType: /^troop/i.test(lbl) || String(u.unitType).toLowerCase() === 'troop' ? 'TROOP' : 'PACK',
      });
      existingLabels.add(lbl.toLowerCase());
      unitsAdded += 1;
    }
  });

  // 2. Push current-cycle Frontier District Activities into Fieldhouse `districtActivities` & `milestones`
  const yr = appState.selectedCycleYear || 2027;
  const yrActs = (appState.activities || []).filter((a) => a.cycleYear === yr);
  const fhCardsById = new Map((fhPayload.districtActivities || []).map((c) => [c.id, c]));
  const fhMilestonesById = new Map((fhPayload.milestones || []).map((m) => [m.id, m]));

  yrActs.forEach((act) => {
    const cardId = `fah-sync-${String(act.categoryKey || act.id).toLowerCase()}-${yr}`;
    const lead = (appState.teamMembers || []).find((m) => m.id === act.leadMemberId)?.name || appState.profile?.name || 'Chad D. Geist';
    const stage = act.aarKeep || act.aarFix ? 'Retrospective' : act.dateLockStatus === 'COUNCIL_LOCKED' ? 'Ready / Active' : 'Planning';
    fhCardsById.set(cardId, {
      id: cardId,
      title: act.title,
      dateLabel: act.targetDate || `${act.seasonLabel} ${yr} (TBD)`,
      stage,
      isFrontier: true,
      volunteerLeads: lead,
      gearBins: (appState.gearTotes || []).map((t) => `${t.label || t.title} (${t.status})`).join(', ').slice(0, 240),
      facilityNotes: act.venue || 'Frontier District Venue TBD',
      patrolCount: Math.max(Number(act.checkedInUnits) || 0, Number(act.expectedUnits) || 0),
      retrospectiveNotes: [act.aarKeep ? `Keep: ${act.aarKeep}` : '', act.aarFix ? `Improve: ${act.aarFix}` : '', act.aarNotes || ''].filter(Boolean).join(' | ').slice(0, 500),
      checklist: (act.checklist || []).slice(0, 12).map((ck) => ({ id: ck.id, label: ck.title, completed: Boolean(ck.done) })),
    });
    if (/^\d{4}-\d{2}-\d{2}$/.test(act.targetDate || '')) {
      const msId = `fah-ms-${act.id}`;
      fhMilestonesById.set(msId, {
        id: msId,
        title: `Frontier Activity: ${act.title}`,
        date: act.targetDate,
        category: 'Roundtable',
        isFrontier: true,
        location: act.venue || '',
      });
    }
  });

  fhPayload.districtActivities = Array.from(fhCardsById.values());
  fhPayload.milestones = Array.from(fhMilestonesById.values());
  fhPayload.updatedAt = new Date().toISOString();
  const serializedFh = JSON.stringify(fhPayload);

  if (existsRemote && serializedFh.length <= 248000) {
    await setDoc(fhRef, {
      ownerId: user.uid,
      payloadJson: serializedFh,
      schemaVersion: schemaVer,
      updatedAt: new Date().toISOString(),
    });
  }
  appState.lastFieldhouseSyncIso = new Date().toISOString();
  return `Synced ${yrActs.length} Frontier activities & ${(appState.frontierUnits || []).length} units with Frontier Fieldhouse${unitsAdded ? ` (+${unitsAdded} new unit)` : ''} ✓`;
}
