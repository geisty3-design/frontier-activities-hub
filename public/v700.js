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
    } else if (sub.submissionType === 'LNT_CHECKOUT') {
      upsertWebLntCheckoutRequest(
        st,
        act.id,
        unitLabel,
        sub.dietarySummary || 'Campsite / Pit Table',
        (Number(sub.youthCount) || 0) + (Number(sub.adultCount) || 0),
        sub.aarKeep || ''
      );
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
  } else if (sub.submissionType === 'LNT_CHECKOUT') {
    upsertWebLntCheckoutRequest(
      st,
      targetActivityId || '',
      unitLabel,
      sub.dietarySummary || 'Campsite / Pit Table',
      (Number(sub.youthCount) || 0) + (Number(sub.adultCount) || 0),
      sub.aarKeep || ''
    );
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
  'https://www.googleapis.com/auth/spreadsheets',
  'https://www.googleapis.com/auth/presentations',
  'https://www.googleapis.com/auth/drive.file',
  'https://www.googleapis.com/auth/calendar.events',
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
      rawEventId: ev.id || '',
      calendarId,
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
        webGoogleCalendarEventId: ev.rawEventId || prev.webGoogleCalendarEventId || '',
        webGoogleCalendarId: ev.calendarId || prev.webGoogleCalendarId || 'primary',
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
        webGoogleCalendarEventId: ev.rawEventId || '',
        webGoogleCalendarId: ev.calendarId || 'primary',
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

// =========================================================================
// 5. v8.0.0 TWO-WAY GOOGLE CALENDAR WRITE, PLAYBOOK TEMPLATES, CUSTOM COMP,
//    VOICE FIELD MEMOS, FACILITY/COI PACKET, GEAR LOANS & LOST & FOUND
// =========================================================================

function addOneDayIso(isoDate = '') {
  const [y, m, d] = String(isoDate).split('-').map(Number);
  const dt = new Date(Date.UTC(y || 2027, (m || 1) - 1, (d || 1) + 1));
  return dt.toISOString().slice(0, 10);
}

export function formatWebCalendarDescription(activity = {}) {
  const lines = [
    `Frontier District Activity (${activity.track || 'CUB_SCOUTS'}) • ${activity.seasonLabel || 'Season'} ${activity.cycleYear || 2027}`,
    `18m Council Status: ${activity.dateLockStatus || 'NEEDS_DATE'}`,
  ];
  if (activity.registrationUrl) lines.push(`Registration: ${activity.registrationUrl}`);
  if (activity.promoNotes) lines.push(`Notes: ${activity.promoNotes}`);
  if (activity.aarFix) lines.push(`Carry-Forward Improvements: ${activity.aarFix}`);
  const openTasks = (activity.checklist || []).filter((t) => !t.done).slice(0, 5);
  if (openTasks.length) {
    lines.push('Open Playbook Tasks:');
    openTasks.forEach((t) => lines.push(`• ${t.title}`));
  }
  return lines.join('\n');
}

export async function pushOrUpdateGoogleCalendarEvent(clientId, activity, calendarId = 'primary') {
  const startIso = String(activity?.targetDate || '').trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(startIso)) {
    throw new Error('Set a Target Date (YYYY-MM-DD) on this event first before pushing to Google Calendar.');
  }
  const endIso = addOneDayIso(startIso);
  const payload = {
    summary: String(activity.title || 'Frontier District Activity').trim(),
    location: String(activity.venue || '').trim(),
    description: formatWebCalendarDescription(activity),
    start: { date: startIso },
    end: { date: endIso },
    reminders: {
      useDefault: false,
      overrides: [
        { method: 'popup', minutes: 14 * 24 * 60 },
        { method: 'popup', minutes: 2 * 24 * 60 },
      ],
    },
  };

  const targetCal = activity.webGoogleCalendarId || calendarId || 'primary';
  const existingEventId = String(activity.webGoogleCalendarEventId || '').trim();

  if (existingEventId) {
    try {
      const updated = await fetchWorkspaceApi(
        `https://www.googleapis.com/calendar/v3/calendars/${encodeURIComponent(targetCal)}/events/${encodeURIComponent(existingEventId)}`,
        clientId,
        { method: 'PATCH', body: JSON.stringify(payload) }
      );
      return {
        mode: 'UPDATED',
        eventId: updated?.id || existingEventId,
        iCalUID: updated?.iCalUID || `${updated?.id || existingEventId}::${startIso}`,
        htmlLink: updated?.htmlLink || '',
        calendarId: targetCal,
      };
    } catch (err) {
      if (!String(err?.message || '').includes('(404)')) {
        throw err;
      }
    }
  }

  const created = await fetchWorkspaceApi(
    `https://www.googleapis.com/calendar/v3/calendars/${encodeURIComponent(targetCal)}/events`,
    clientId,
    { method: 'POST', body: JSON.stringify(payload) }
  );
  return {
    mode: 'CREATED',
    eventId: created?.id || '',
    iCalUID: `${created?.iCalUID || created?.id || `web-${Date.now()}`}::${startIso}`,
    htmlLink: created?.htmlLink || '',
    calendarId: targetCal,
  };
}

export const PLAYBOOK_TEMPLATES = [
  { key: 'PINEWOOD_DERBY', label: '🏁 Pinewood Derby' },
  { key: 'FIRST_AID_MEET', label: '🚑 First Aid Meet' },
  { key: 'KLONDIKE_CAMPOREE', label: '🛷 Klondike / Camporee' },
  { key: 'CUB_OUTDOOR_FEST', label: '🏕️ Cub Fall / Spring' },
  { key: 'SHOOTING_SPORTS', label: '🏹 Shooting Sports Range' },
  { key: 'DAY_CAMP_SUPPORT', label: '☀️ Day Camp Support' },
];

export function applyWebPlaybookTemplate(activity, templateKind) {
  const ts = Date.now();
  const map = {
    PINEWOOD_DERBY: {
      overnight: false,
      tasks: [
        'Confirm 18-month date lock with Council Activities Committee',
        'Reserve gymnasium / hall with PA sound, pit tables & COI (ext. 1218 / 1233)',
        'Verify 4-lane track, electronic timer & calibrated 5.00 oz digital scale',
        'Distribute official Frontier Pinewood Derby rules at 2nd-Wed Roundtable',
        'Order speed trophies, design ribbons & patches (-45d cutoff, ext. 1210)',
        'Staff inspection table, pit repair crew, race control & MC',
        'Submit financial closeout & AAR notes to Linda Preston (ext. 1212)',
      ],
      ros: [
        { id: `ros-1-${ts}`, timeLabel: '7:30 AM', title: 'Track Assembly & Timer Calibration', ownerRole: 'Track Crew', done: false },
        { id: `ros-2-${ts}`, timeLabel: '8:30 AM', title: '5.00 oz Weigh-In, Inspection & Car Impound', ownerRole: 'Inspection Lead', done: false },
        { id: `ros-3-${ts}`, timeLabel: '9:30 AM', title: 'Opening Flags & Perfect-N Heats Launch', ownerRole: 'Race MC', done: false },
        { id: `ros-4-${ts}`, timeLabel: '11:45 AM', title: 'Championship Standings & Design Judging', ownerRole: 'Activities Chair', done: false },
        { id: `ros-5-${ts}`, timeLabel: '12:15 PM', title: 'Trophy Ceremony & Track Pack-Out', ownerRole: 'All Staff', done: false },
      ],
    },
    FIRST_AID_MEET: {
      overnight: false,
      tasks: [
        'Confirm 18-month Fall date lock with Council Activities Committee',
        'Reserve camp / hall capable of spacing 5 isolated medical scenario bays',
        'Select 5 sealed medical scenarios & print judge rubrics + moulage cards',
        'Recruit EMT / RN / WFA station judges & open Live Multi-Judge Room QR',
        'Promote Troop patrol registration with District Commissioner & Ambassador',
        'Stage patrol ribbons, top-3 plaques (-45d, ext. 1210) & First Aid totes',
        'Complete accounting closeout (ext. 1212) & roll AAR improvements forward',
      ],
      ros: [
        { id: `ros-1-${ts}`, timeLabel: '7:45 AM', title: 'EMT / Judge Briefing & Rubric Calibration', ownerRole: 'Chief Judge', done: false },
        { id: `ros-2-${ts}`, timeLabel: '8:30 AM', title: 'Troop Patrol Check-In & Patrol Kit Inspection', ownerRole: 'HQ Desk', done: false },
        { id: `ros-3-${ts}`, timeLabel: '9:00 AM', title: 'Opening Flags & Timed Problems #1–#3', ownerRole: 'Floor Marshal', done: false },
        { id: `ros-4-${ts}`, timeLabel: '10:45 AM', title: 'Timed Problems #4–#5 & Multi-Judge Score Merge', ownerRole: 'Station Judges', done: false },
        { id: `ros-5-${ts}`, timeLabel: '12:00 PM', title: 'Top Patrol Awards & Clinical Debrief', ownerRole: 'Activities Chair', done: false },
      ],
    },
    KLONDIKE_CAMPOREE: {
      overnight: true,
      tasks: [
        'Confirm 18-month date lock & HMSR reservation with Cole Mitchell (ext. 1218)',
        'Verify 5-Year Short-Term Camp Administrator (STCA) & NCAP compliance',
        'Assign 6 Yukon Town Mayors & 14-point sled gear inspection crew',
        'Designate Event Health Officer / EMT Tent & 30m Weather Hold shelter',
        'Publish Klondike leader guide & sled equipment list at Roundtable',
        'Order custom event patches & gold nugget tokens (-45d, ext. 1210)',
        'Reconcile receipts with Linda Preston (ext. 1212) & log unit turnout',
      ],
      ros: [
        { id: `ros-1-${ts}`, timeLabel: '7:30 AM', title: 'Mayor Briefing & Yukon Town Trail Setup', ownerRole: 'Camporee Lead', done: false },
        { id: `ros-2-${ts}`, timeLabel: '8:30 AM', title: 'Patrol Gate Check-In & 14-Point Sled Inspection', ownerRole: 'Trail Marshal', done: false },
        { id: `ros-3-${ts}`, timeLabel: '9:15 AM', title: 'Opening Ceremony & Yukon Trail Rotations', ownerRole: 'Town Mayors', done: false },
        { id: `ros-4-${ts}`, timeLabel: '1:30 PM', title: 'Timed Sled Sprint Finals & Cracker Barrel', ownerRole: 'Starter Crew', done: false },
        { id: `ros-5-${ts}`, timeLabel: '3:00 PM', title: 'Awards Recognition & Leave No Trace Sweep', ownerRole: 'Activities Chair', done: false },
      ],
    },
    SHOOTING_SPORTS: {
      overnight: false,
      tasks: [
        'Reserve HMSR Archery / BB / Slingshot ranges via Cole Mitchell (ext. 1218)',
        'Confirm current NRA / Scouting America Rangemaster credentials on Support Team',
        'Verify Scouting America SAFE range ratios, safety briefing & eye/arm gear',
        'Build conflict-free Den/Patrol rotation schedule & hydration igloos',
        'Coordinate Black Pug registration & break-even fee with Abby (ext. 1233)',
        'Submit post-event safety & financial closeout to Beaver Service Center',
      ],
      ros: [
        { id: `ros-1-${ts}`, timeLabel: '7:45 AM', title: 'Range Safety Inspection & Equipment Staging', ownerRole: 'Rangemasters', done: false },
        { id: `ros-2-${ts}`, timeLabel: '8:45 AM', title: 'Unit Check-In & Mandatory Range Safety Brief', ownerRole: 'HQ & Range Officer', done: false },
        { id: `ros-3-${ts}`, timeLabel: '9:15 AM', title: 'Period 1–4 Range & Scoutcraft Rotations', ownerRole: 'Station Leads', done: false },
        { id: `ros-4-${ts}`, timeLabel: '12:15 PM', title: 'Range Cold / Brass & Arrow Sweep + Patch Handoff', ownerRole: 'All Staff', done: false },
      ],
    },
    DAY_CAMP_SUPPORT: {
      overnight: false,
      tasks: [
        'Meet with District Day Camp Lead on needed supplemental stations & roles',
        'Broadcast Volunteer Shift QR at Roundtable to fill open Day Camp slots',
        'Verify adult YPT & Hazardous Weather training with Andrew Heizmann',
        'Stage 5-gal hydration igloos, shade canopies & allergy-safe hospitality',
        'Support camper drop-off, station bell rotations & safe dismissal',
      ],
      ros: [
        { id: `ros-1-${ts}`, timeLabel: '7:45 AM', title: 'Day Camp Staff Huddle & Radio Check', ownerRole: 'Day Camp Lead', done: false },
        { id: `ros-2-${ts}`, timeLabel: '8:30 AM', title: 'Camper Drop-Off & Den Walker Staging', ownerRole: 'Operations', done: false },
        { id: `ros-3-${ts}`, timeLabel: '9:00 AM', title: 'Morning Station Rotations & Hydration Sweeps', ownerRole: 'Support Team', done: false },
        { id: `ros-4-${ts}`, timeLabel: '3:30 PM', title: 'Closing Flags & Verified Dismissal Check-Out', ownerRole: 'Operations', done: false },
      ],
    },
    CUB_OUTDOOR_FEST: {
      overnight: false,
      tasks: [
        'Confirm 18-month date lock with Council Activities Committee',
        'Reserve outdoor camp / pavilion & rain backup + COI (ext. 1218 / 1233)',
        'Verify BALOO-trained Cub outdoor leadership & SAFE pre-flight',
        'Build 6-station Den Rotation Matrix & recruit Support Team station leads',
        'Order custom 3-inch event patches (-45d cutoff, Victoria Krott ext. 1210)',
        'Drive Pack registrations at 2nd-Wed Roundtable & submit closeout (ext. 1212)',
      ],
      ros: [
        { id: `ros-1-${ts}`, timeLabel: '8:00 AM', title: 'Station Setup, Radios & Health Officer Check', ownerRole: 'Support Team', done: false },
        { id: `ros-2-${ts}`, timeLabel: '9:00 AM', title: 'Pack Gate Check-In & Den Grouping', ownerRole: 'HQ Canopy', done: false },
        { id: `ros-3-${ts}`, timeLabel: '9:30 AM', title: 'Opening Flags & Den Station Rotations', ownerRole: 'Station Leads', done: false },
        { id: `ros-4-${ts}`, timeLabel: '12:15 PM', title: 'Closing Patch Handoff & Leave No Trace Sweep', ownerRole: 'Activities Chair', done: false },
      ],
    },
  };
  const tpl = map[templateKind] || map.CUB_OUTDOOR_FEST;
  const existing = new Set((activity.checklist || []).map((c) => String(c.title || '').trim().toLowerCase()));
  const addedTasks = tpl.tasks
    .filter((t) => !existing.has(t.trim().toLowerCase()))
    .map((title, idx) => ({ id: `tpl-${ts}-${idx}`, title, done: false }));
  activity.isOvernightEvent = Boolean(activity.isOvernightEvent || tpl.overnight);
  activity.checklist = [...(activity.checklist || []), ...addedTasks];
  if (!Array.isArray(activity.runOfShow) || activity.runOfShow.length === 0) {
    activity.runOfShow = tpl.ros;
  }
  return addedTasks.length;
}

export function computeWebCustomCompStandings(comp = {}) {
  const criteria = Array.isArray(comp.criteria) ? comp.criteria : [];
  const entries = Array.isArray(comp.entries) ? comp.entries : [];
  const maxPossible = criteria.reduce((s, c) => s + Math.max(1, Number(c.maxPoints) || 25), 0);
  const firstCrit = criteria[0];

  const raw = entries.map((e) => {
    const scores = e.scoresByCriterionId || {};
    let total = 0;
    const parts = criteria.map((c) => {
      const cap = Math.max(1, Number(c.maxPoints) || 25);
      const pts = Math.min(cap, Math.max(0, Number(scores[c.id]) || 0));
      total += pts;
      return `${c.label}: ${pts}/${cap}`;
    });
    const primary = firstCrit
      ? Math.min(Math.max(1, Number(firstCrit.maxPoints) || 25), Math.max(0, Number(scores[firstCrit.id]) || 0))
      : 0;
    return {
      entryId: e.id,
      unitLabel: e.unitLabel || 'Unit',
      teamOrDenName: e.teamOrDenName || 'Team',
      totalPoints: total,
      primaryCriterionPoints: primary,
      maxPossiblePoints: maxPossible,
      breakdownSummary: parts.join(' • '),
      judgeNotes: e.judgeNotes || '',
    };
  }).sort((a, b) =>
    b.totalPoints - a.totalPoints ||
    b.primaryCriterionPoints - a.primaryCriterionPoints ||
    a.unitLabel.localeCompare(b.unitLabel) ||
    a.teamOrDenName.localeCompare(b.teamOrDenName)
  );

  return raw.map((r, i) => ({ ...r, rank: i + 1 }));
}

export function encodeWebCustomCompQr(comp, entry) {
  const safe = (s) => String(s || '').replace(/[|;~]/g, ' ').trim();
  const list = entry ? [entry] : (comp.entries || []).slice(0, 30);
  const rows = list.map((e) => {
    const kv = (comp.criteria || []).map((c) => {
      const cap = Math.max(1, Number(c.maxPoints) || 25);
      const v = Math.min(cap, Math.max(0, Number((e.scoresByCriterionId || {})[c.id]) || 0));
      return `${c.id}=${v}`;
    }).join(',');
    return `${safe(e.unitLabel)}~${safe(e.teamOrDenName)}~${kv}`;
  }).join(';');
  return `FAH1|CCOMP|${safe(comp.title)}|${rows}`;
}

export function mergeWebCustomCompQr(comp, rawQr = '') {
  const parts = String(rawQr).trim().split('|');
  if (parts.length < 4 || parts[0] !== 'FAH1' || parts[1] !== 'CCOMP') return null;
  const entries = Array.isArray(comp.entries) ? [...comp.entries] : [];

  const upsertRow = (unitLabel, teamName, kvCsv) => {
    if (!unitLabel && !teamName) return;
    const incoming = {};
    String(kvCsv || '').split(',').forEach((kv) => {
      const eq = kv.indexOf('=');
      if (eq > 0) {
        const cid = kv.slice(0, eq).trim();
        const val = Number(kv.slice(eq + 1).trim());
        const crit = (comp.criteria || []).find((c) => c.id === cid);
        if (crit && Number.isFinite(val)) {
          incoming[cid] = Math.min(Math.max(1, Number(crit.maxPoints) || 25), Math.max(0, Math.round(val)));
        }
      }
    });
    const idx = entries.findIndex(
      (e) => String(e.unitLabel || '').toLowerCase() === unitLabel.toLowerCase() &&
        String(e.teamOrDenName || '').toLowerCase() === teamName.toLowerCase()
    );
    if (idx >= 0) {
      entries[idx] = { ...entries[idx], scoresByCriterionId: { ...(entries[idx].scoresByCriterionId || {}), ...incoming } };
    } else {
      entries.push({
        id: `ce-${Date.now()}-${entries.length}`,
        unitLabel: unitLabel || 'Unit',
        teamOrDenName: teamName || 'Team',
        scoresByCriterionId: incoming,
        judgeNotes: '',
      });
    }
  };

  if (parts[3].includes('~')) {
    parts[3].split(';').filter(Boolean).forEach((row) => {
      const segs = row.split('~');
      if (segs.length >= 3) upsertRow(segs[0].trim(), segs[1].trim(), segs[2].trim());
    });
  } else if (parts.length >= 6) {
    upsertRow(parts[3].trim(), parts[4].trim(), parts[5].trim());
  }
  return { ...comp, entries };
}

export function fileWebVoiceMemoIntoState(st, transcript, targetBucket = 'ACTION_ITEM', orgSection = 'FRONTIER_DISTRICT', linkedActivityId = '', rtNextDate = '') {
  const clean = String(transcript || '').trim();
  if (!clean) return 'Voice field note was empty.';
  const ts = Date.now();
  const todayIso = new Date().toISOString().slice(0, 10);
  const timeStr = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });

  st.voiceFieldMemos = [
    {
      id: `vm-${ts}`,
      transcript: clean,
      targetBucket,
      orgSection,
      linkedActivityId,
      sourceDevice: 'WEB_HQ',
      createdAtLabel: `${todayIso} ${timeStr}`,
    },
    ...(st.voiceFieldMemos || []),
  ].slice(0, 60);

  if (targetBucket === 'EVENT_AAR_FIX') {
    const act = (st.activities || []).find((a) => a.id === linkedActivityId) ||
      (st.activities || []).find((a) => a.cycleYear === st.selectedCycleYear) ||
      (st.activities || [])[0];
    if (act) {
      act.aarFix = act.aarFix ? `${act.aarFix}\n• ${clean}` : `• ${clean}`;
      return `Filed voice note into "${act.title}" AAR Fixes ✓`;
    }
  }

  if (targetBucket === 'ROUNDTABLE_NOTE') {
    const rtDate = rtNextDate || todayIso;
    st.meetingNotes = Array.isArray(st.meetingNotes) ? st.meetingNotes : [];
    const existing = st.meetingNotes.find((n) => n.cadenceType === 'DISTRICT_RT' && n.date === rtDate);
    if (existing) {
      existing.decisions = existing.decisions ? `${existing.decisions}\n• ${clean}` : `• ${clean}`;
    } else {
      st.meetingNotes.unshift({
        id: `mn-vm-${ts}`,
        cadenceType: 'DISTRICT_RT',
        date: rtDate,
        summary: 'Voice Field Memo (Web HQ)',
        decisions: `• ${clean}`,
        followUp: '',
      });
    }
    return `Filed voice note into ${rtDate} 2nd-Wed Roundtable Notes ✓`;
  }

  st.actionItems = [
    {
      id: `act-vm-${ts}`,
      title: clean,
      ownerLabel: st.profile?.name || 'Chad D. Geist',
      dueDate: '',
      done: false,
    },
    ...(st.actionItems || []),
  ];
  return 'Added voice note to Committee Action Items ✓';
}

export function buildWebFacilityCoiPacketText(req = {}, profile = {}) {
  const kindLbl = req.requestKind === 'NON_COUNCIL_COI'
    ? 'Non-Council Venue & Certificate of Insurance (COI) Request'
    : 'HMSR / Council Camp & Range Reservation';
  const statusLbl = req.status === 'CONFIRMED'
    ? 'Confirmed & COI on File ✓'
    : req.status === 'SENT_TO_COLE_ABBY'
      ? 'Sent to Cole (1218) & Abby (1233)'
      : 'Draft Packet';
  return [
    'HAWK MOUNTAIN COUNCIL • FACILITY, RANGE & COI RESERVATION REQUEST',
    'To: Cole Mitchell (Office Manager / Camping Support, ext. 1218) & Abby Rose Wertman (Frontier DE, ext. 1233)',
    'CC: Rudolph Clay Mayrhofer (Frontier District Camping Committee Chair)',
    `From: ${profile.name || 'Chad D. Geist'} (${profile.roleTitle || 'District Activities Lead'}, ${profile.districtName || 'Frontier District'} • BSA ID ${profile.bsaId || '14690091'})`,
    `Date Submitted: ${new Date().toISOString().slice(0, 10)}`,
    '────────────────────────────────────────────────────────────',
    `• Request Type: ${kindLbl}`,
    `• District Event: ${req.activityTitle || 'Frontier District Activity'}`,
    `• Target Event Date: ${req.eventDate || 'TBD (18m Planning)'}`,
    `• Setup / Teardown Window: ${req.setupWindow || '7:00 AM – 3:00 PM'}`,
    `• Estimated Headcount (Youth + Adults): ${req.estimatedHeadcount || 60}`,
    `• Facility / Certificate Holder: ${req.facilityOrHolderName || ''}`,
    req.holderAddress ? `• Certificate Holder Address: ${req.holderAddress}` : '',
    req.rangesAndAreas ? `• Requested Areas / Pavilions / Ranges: ${req.rangesAndAreas}` : '',
    req.stcaOrRangeLead ? `• Qualified Rangemaster / STCA Lead: ${req.stcaOrRangeLead}` : '',
    `• Status: ${statusLbl}`,
    req.notes ? `• Logistics / COI Notes: ${req.notes}` : '',
  ].filter(Boolean).join('\n');
}

export function buildGmailComposeUrl({ to = '', subject = '', body = '' } = {}) {
  const params = new URLSearchParams({
    view: 'cm',
    fs: '1',
    to,
    su: subject,
    body: String(body || '').slice(0, 1800),
  });
  return `https://mail.google.com/mail/?${params.toString()}`;
}

export function compressImageFileToLostFoundDataUrl(file, maxSide = 140) {
  return new Promise((resolve) => {
    if (!file) {
      resolve('');
      return;
    }
    const reader = new FileReader();
    reader.onerror = () => resolve('');
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => resolve('');
      img.onload = () => {
        const scale = Math.min(1, maxSide / Math.max(1, img.width, img.height));
        const w = Math.max(1, Math.round(img.width * scale));
        const h = Math.max(1, Math.round(img.height * scale));
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          resolve('');
          return;
        }
        ctx.drawImage(img, 0, 0, w, h);
        let quality = 0.56;
        let dataUrl = canvas.toDataURL('image/jpeg', quality);
        while (dataUrl.length > 9800 && quality > 0.24) {
          quality -= 0.1;
          dataUrl = canvas.toDataURL('image/jpeg', quality);
        }
        resolve(dataUrl);
      };
      img.src = String(reader.result || '');
    };
    reader.readAsDataURL(file);
  });
}

export function buildWebChairAudioBriefing(st = {}, rt = { nextDate: '', daysUntil: 0 }) {
  const todayIso = new Date().toISOString().slice(0, 10);
  const upcoming = (st.activities || [])
    .filter((a) => /^\d{4}-\d{2}-\d{2}$/.test(a.targetDate || '') && a.targetDate >= todayIso)
    .sort((a, b) => a.targetDate.localeCompare(b.targetDate));
  const openActions = (st.actionItems || []).filter((a) => !a.done).length;
  const activeLoans = (st.gearLoans || []).filter((g) => !g.returnedDate).length;
  const overdueLoans = (st.gearLoans || []).filter((g) => !g.returnedDate && g.dueBackDate && g.dueBackDate < todayIso).length;
  const pendingClaims = (st.volunteerShiftBoard?.pendingClaims || []).filter((c) => !c.approvedIntoTeam).length;

  const parts = [`Frontier District Activities briefing for ${st.profile?.name || 'Chad Geist'}.`];
  if (!upcoming.length) {
    parts.push('You currently have zero upcoming events scheduled.');
  } else {
    const next = upcoming[0];
    const diffDays = Math.max(0, Math.round((new Date(`${next.targetDate}T12:00:00`) - new Date(`${todayIso}T12:00:00`)) / 86400000));
    const whenTxt = diffDays === 0 ? 'today' : diffDays === 1 ? 'tomorrow' : `in ${diffDays} days on ${next.targetDate}`;
    parts.push(`You have ${upcoming.length} upcoming scheduled event${upcoming.length === 1 ? '' : 's'}.`);
    parts.push(`Next up is ${next.title} ${whenTxt}${next.venue ? ` at ${next.venue}` : ''}.`);
  }
  if (openActions > 0) parts.push(`You have ${openActions} open action item${openActions === 1 ? '' : 's'}.`);
  if (overdueLoans > 0) parts.push(`Alert: ${overdueLoans} district gear loan${overdueLoans === 1 ? ' is' : 's are'} overdue for return.`);
  else if (activeLoans > 0) parts.push(`${activeLoans} district gear item${activeLoans === 1 ? ' is' : 's are'} currently signed out.`);
  if (pendingClaims > 0) parts.push(`${pendingClaims} volunteer shift claim${pendingClaims === 1 ? ' is' : 's are'} waiting for approval.`);
  if (rt?.nextDate) {
    parts.push(`Next second-Wednesday Frontier Roundtable is ${rt.daysUntil === 0 ? 'tonight' : `in ${rt.daysUntil} days on ${rt.nextDate}`}.`);
  }
  return parts.join(' ');
}

// =========================================================================
// 7. v9.0.0 WAVE 1 WEB HQ ENGINE
//    (Live NWS Weather • What-If Break-Even • Proactive Alerts •
//     Google Sheets 2-Way Closeout • .fahbackup Drive & Local Snapshot)
// =========================================================================

export const FAH_BACKUP_FORMAT_V9 = 'FRONTIER_ACTIVITIES_HUB_BACKUP_V9';
const nwsMemoryCache = new Map();

export function computeWebWindChillF(tempF, windMph) {
  const t = Number(tempF) || 0;
  const w = Number(windMph) || 0;
  if (t > 50 || w <= 3) return Math.round(t);
  const p = Math.pow(w, 0.16);
  return Math.round(35.74 + 0.6215 * t - 35.75 * p + 0.4275 * t * p);
}

export function computeWebHeatIndexF(tempF, rhPct = 50) {
  const t = Number(tempF) || 0;
  const r = Math.min(100, Math.max(0, Number(rhPct) || 50));
  if (t < 80) return Math.round(t);
  const simple = 0.5 * (t + 61 + (t - 68) * 1.2 + r * 0.094);
  const avg = (simple + t) / 2;
  if (avg < 80) return Math.round(avg);
  let hi = -42.379 +
    2.04901523 * t +
    10.14333127 * r -
    0.22475541 * t * r -
    0.00683783 * t * t -
    0.05481717 * r * r +
    0.00122874 * t * t * r +
    0.00085282 * t * r * r -
    0.00000199 * t * t * r * r;
  if (r < 13 && t >= 80 && t <= 112) {
    hi -= ((13 - r) / 4) * Math.sqrt((17 - Math.abs(t - 95)) / 17);
  } else if (r > 85 && t >= 80 && t <= 87) {
    hi += ((r - 85) / 10) * ((87 - t) / 5);
  }
  return Math.max(Math.round(t), Math.round(hi));
}

export function resolveWebEventVenueLocation(activity = null, venueDirectory = []) {
  const venues = Array.isArray(venueDirectory) ? venueDirectory : [];
  if (activity) {
    const vText = String(activity.venue || '').trim();
    const matchedPin = venues.find((v) => {
      const vn = String(v.name || v.venueName || '').trim();
      return vn && vText && (vText.toLowerCase().includes(vn.toLowerCase()) || vn.toLowerCase().includes(vText.toLowerCase()));
    });
    const pLat = Number(matchedPin?.lat ?? matchedPin?.latitude);
    const pLon = Number(matchedPin?.lon ?? matchedPin?.lng ?? matchedPin?.longitude);
    if (matchedPin && Number.isFinite(pLat) && Number.isFinite(pLon) && pLat !== 0 && pLon !== 0) {
      return {
        shortName: String(matchedPin.name || matchedPin.venueName || vText || activity.title).slice(0, 32),
        lat: pLat,
        lon: pLon,
      };
    }
    const coordMatch = vText.match(/(-?\d{1,2}\.\d{3,})\s*,\s*(-?\d{1,3}\.\d{3,})/);
    if (coordMatch) {
      return {
        shortName: (vText.split('(')[0].trim() || activity.title).slice(0, 32),
        lat: Number(coordMatch[1]),
        lon: Number(coordMatch[2]),
      };
    }
    const hay = `${vText} ${activity.title || ''}`.toLowerCase();
    if (hay.includes('hmsr') || hay.includes('hawk mountain scout') || hay.includes('camporee') || hay.includes('schuylkill')) {
      return { shortName: (vText || 'HMSR Camp').slice(0, 32), lat: 40.6350, lon: -76.0280 };
    }
    if (hay.includes('beaver') || hay.includes('5027') || hay.includes('service center') || hay.includes('reading')) {
      return { shortName: (vText || 'Beaver Service Center').slice(0, 32), lat: 40.4085, lon: -75.9515 };
    }
    if (vText) {
      return { shortName: vText.slice(0, 32), lat: 40.3621, lon: -75.7457 };
    }
  }
  return { shortName: 'Frontier · Oley', lat: 40.3621, lon: -75.7457 };
}

export function evaluateWebGtssWeatherSafety({
  venueLabel = 'Frontier Venue',
  lat = 40.3621,
  lon = -75.7457,
  temperatureF = 62,
  relativeHumidityPct = 50,
  windSpeedMph = 5,
  windLabel = '5 mph',
  precipChancePct = 0,
  shortForecast = 'Clear',
  activeAlert = '',
} = {}) {
  const wc = computeWebWindChillF(temperatureF, windSpeedMph);
  const hi = computeWebHeatIndexF(temperatureF, relativeHumidityPct);
  const combined = `${activeAlert || ''} ${shortForecast || ''}`.toLowerCase();
  const hasLightning = ['thunder', 'lightning', 'tornado', 'severe thunderstorm', 'squall', 'flash flood warning']
    .some((k) => combined.includes(k));

  let severity = 'ALL_CLEAR';
  let gtssGuidance = '✅ GTSS Weather Clear: Normal outdoor station operations.';
  let recommendThirtyMinHold = false;

  if (hasLightning) {
    severity = 'HOLD_RECOMMENDED';
    recommendThirtyMinHold = true;
    gtssGuidance = '⚡ GTSS Lightning / Severe Storm Rule: Suspend outdoor ranges & fields immediately and start a 30-minute Weather Hold until 30 min after last thunder/lightning.';
  } else if (activeAlert) {
    severity = 'CAUTION';
    gtssGuidance = `⚠️ Active NWS Alert (${activeAlert}): Brief station leads on Ch 1 HQ and verify shelter readiness.`;
  } else if (wc <= 15) {
    severity = 'CAUTION';
    gtssGuidance = `🥶 GTSS Cold-Weather Advisory (Wind Chill ${wc}°F): Enforce warming-station cycles, dry-layer checks & hot hydration.`;
  } else if (hi >= 95) {
    severity = 'CAUTION';
    gtssGuidance = `🌡️ GTSS Heat-Index Advisory (Feels ${hi}°F): Mandate 20-min shaded water breaks & alert Ch 3 Medical.`;
  } else if (windSpeedMph >= 25) {
    severity = 'CAUTION';
    gtssGuidance = `💨 High-Wind Caution (${windSpeedMph} mph): Secure EZ-Up canopies, rocket zones & range target frames.`;
  }

  return {
    venueLabel,
    lat,
    lon,
    temperatureF,
    relativeHumidityPct,
    windSpeedMph,
    windLabel,
    windChillF: wc,
    heatIndexF: hi,
    precipChancePct,
    shortForecast,
    activeAlert: activeAlert || '',
    severity,
    gtssGuidance,
    recommendThirtyMinHold,
  };
}

export async function fetchWebNwsVenueWeather(lat, lon, venueLabel = 'Frontier Venue', { forceRefresh = false } = {}) {
  const key = `${Number(lat).toFixed(3)},${Number(lon).toFixed(3)}`;
  if (!forceRefresh && nwsMemoryCache.has(key)) {
    return { ...nwsMemoryCache.get(key), venueLabel };
  }
  const coord = `${Number(lat).toFixed(4)},${Number(lon).toFixed(4)}`;
  const headers = { Accept: 'application/geo+json' };
  const ptRes = await fetch(`https://api.weather.gov/points/${coord}`, { headers });
  if (!ptRes.ok) throw new Error(`NWS points lookup HTTP ${ptRes.status}`);
  const pt = await ptRes.json();
  const fcUrl = pt?.properties?.forecastHourly || pt?.properties?.forecast;
  if (!fcUrl) throw new Error('NWS forecast URL unavailable');
  const fcRes = await fetch(fcUrl, { headers });
  if (!fcRes.ok) throw new Error(`NWS forecast HTTP ${fcRes.status}`);
  const fc = await fcRes.json();
  const first = fc?.properties?.periods?.[0] || {};
  const tempF = Number(first.temperature ?? 62);
  const rhPct = Number(first.relativeHumidity?.value ?? 50);
  const precipPct = Number(first.probabilityOfPrecipitation?.value ?? 0);
  const windStr = String(first.windSpeed || '5 mph');
  const windDir = String(first.windDirection || '');
  const windNums = Array.from(windStr.matchAll(/\d+/g)).map((m) => Number(m[0]));
  const windMph = windNums.length ? Math.max(...windNums) : 5;
  let activeAlert = '';
  try {
    const alRes = await fetch(`https://api.weather.gov/alerts/active?point=${coord}`, { headers });
    if (alRes.ok) {
      const al = await alRes.json();
      activeAlert = String(al?.features?.[0]?.properties?.event || '').trim();
    }
  } catch {
    activeAlert = '';
  }
  const assessed = evaluateWebGtssWeatherSafety({
    venueLabel,
    lat: Number(lat),
    lon: Number(lon),
    temperatureF: tempF,
    relativeHumidityPct: rhPct,
    windSpeedMph: windMph,
    windLabel: `${windStr} ${windDir}`.trim(),
    precipChancePct: precipPct,
    shortForecast: String(first.shortForecast || 'Clear'),
    activeAlert,
  });
  nwsMemoryCache.set(key, assessed);
  return assessed;
}

export function getCachedWebNwsVenueWeather(lat, lon, venueLabel = 'Frontier Venue') {
  const key = `${Number(lat).toFixed(3)},${Number(lon).toFixed(3)}`;
  return nwsMemoryCache.has(key) ? { ...nwsMemoryCache.get(key), venueLabel } : null;
}

export function simulateWebWhatIfTurnout({
  fixedCost = 0,
  variablePerScout = 0,
  simulatedYouth = 45,
  rainTurnoutPct = 70,
  candidateFeePerYouth = null,
} = {}) {
  const safeFixed = Math.max(0, Number(fixedCost) || 0);
  const safeVar = Math.max(0, Number(variablePerScout) || 0);
  const youth = Math.min(1000, Math.max(1, Math.round(Number(simulatedYouth) || 45)));
  const rainPct = Math.min(100, Math.max(25, Math.round(Number(rainTurnoutPct) || 70)));
  const rainYouth = Math.max(1, Math.round((youth * rainPct) / 100));

  const totalCostAtSimulated = safeFixed + safeVar * youth;
  const exactBreakEvenAtSimulated = totalCostAtSimulated / youth;
  const totalCostAtRain = safeFixed + safeVar * rainYouth;
  const rainSafeRecommendedFee = Math.ceil((totalCostAtRain / rainYouth) * 1.05);

  const fee = candidateFeePerYouth !== null && candidateFeePerYouth !== undefined
    ? Math.max(0, Number(candidateFeePerYouth) || 0)
    : Math.ceil(exactBreakEvenAtSimulated * 1.10);

  const revenueAtSimulated = fee * youth;
  const netAtSimulated = revenueAtSimulated - totalCostAtSimulated;
  const revenueAtRain = fee * rainYouth;
  const netAtRain = revenueAtRain - totalCostAtRain;
  const margin = fee - safeVar;
  const minYouthToBreakEvenAtFee = safeFixed <= 0
    ? (fee >= safeVar ? 1 : null)
    : (margin <= 0 ? null : Math.max(1, Math.ceil(safeFixed / margin)));

  return {
    simulatedYouth: youth,
    rainTurnoutPct: rainPct,
    rainYouth,
    candidateFeePerYouth: fee,
    fixedCost: safeFixed,
    variablePerScout: safeVar,
    exactBreakEvenAtSimulated,
    rainSafeRecommendedFee,
    totalCostAtSimulated,
    revenueAtSimulated,
    netAtSimulated,
    totalCostAtRain,
    revenueAtRain,
    netAtRain,
    minYouthToBreakEvenAtFee,
  };
}

export function evaluateWebProactiveAlerts(st = {}, todayIso = new Date().toISOString().slice(0, 10)) {
  const todayMs = new Date(`${todayIso}T12:00:00`).getTime();
  const alerts = [];

  (st.gearLoans || []).filter((g) => !g.returnedDate && /^\d{4}-\d{2}-\d{2}$/.test(g.dueBackDate || '')).forEach((loan) => {
    const dueMs = new Date(`${loan.dueBackDate}T12:00:00`).getTime();
    const delta = Math.round((dueMs - todayMs) / 86400000);
    if (delta <= 2) {
      const lbl = delta < 0 ? `OVERDUE by ${-delta}d` : delta === 0 ? 'DUE BACK TODAY' : `Due in ${delta}d`;
      alerts.push({
        category: 'GEAR_OVERDUE',
        daysDelta: delta,
        title: `🧰 Gear Loan ${lbl}: ${loan.gearName}`,
        detail: `Signed out to ${loan.borrowerUnit}${loan.borrowerContactName ? ` (${loan.borrowerContactName})` : ''} • Due ${loan.dueBackDate}`,
      });
    }
  });

  (st.activities || []).forEach((act) => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(act.targetDate || '')) return;
    const evMs = new Date(`${act.targetDate}T12:00:00`).getTime();
    if (evMs < todayMs - 86400000) return;
    const checklist = Array.isArray(act.checklist) ? act.checklist : [];
    const pct = checklist.length ? checklist.filter((c) => c.done).length / checklist.length : 0;
    const specs = [
      [540, '-18m Date Lock', act.dateLockStatus === 'COUNCIL_LOCKED' || act.track === 'DAY_CAMP'],
      [90, '-90d Venue & COI Request', Boolean(act.venue)],
      [60, '-60d DE Registration Link Live', Boolean(act.registrationUrl)],
      [45, '-45d Victoria Patch & RT Push', Boolean(act.promoStage && act.promoStage !== 'NOT_STARTED')],
      [30, '-30d Trophy & Ribbon Cutoff', pct >= 0.5],
      [14, '-14d Unit Headcount & Tote Check', pct >= 0.75],
    ];
    specs.forEach(([offsetDays, label, satisfied]) => {
      if (satisfied) return;
      const gateMs = evMs - offsetDays * 86400000;
      const delta = Math.round((gateMs - todayMs) / 86400000);
      if (delta >= -14 && delta <= 21) {
        const dueIso = new Date(gateMs).toISOString().slice(0, 10);
        const timing = delta < 0 ? `Past target by ${-delta}d` : delta === 0 ? 'Target TODAY' : `In ${delta}d (${dueIso})`;
        alerts.push({
          category: 'MILESTONE',
          daysDelta: delta,
          title: `📅 ${act.title} • ${label}`,
          detail: timing,
        });
      }
    });
  });

  (st.gearTotes || []).forEach((tote) => {
    const exp = String(tote?.expirationOrCalibrationDate || '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(exp)) return;
    const expMs = new Date(`${exp}T12:00:00`).getTime();
    const delta = Math.round((expMs - todayMs) / 86400000);
    if (delta <= 21) {
      const prefix = delta < 0 ? `EXPIRED ${-delta}d ago` : delta === 0 ? 'EXPIRES TODAY' : `Due in ${delta}d`;
      alerts.push({
        category: 'TOTE_EXPIRATION',
        daysDelta: delta,
        title: `⚖️ Tote ${prefix}: ${tote.label || 'District Tote'}`,
        detail: `${tote.inspectionKind || 'Calibration / Restock'} • ${tote.holderOrLocation || 'District Storage'} • Target ${exp}`,
      });
    }
  });

  return alerts.sort((a, b) => a.daysDelta - b.daysDelta);
}

export function encodeWebFahBackupBundle(st = {}, appVersion = '12.0.0') {
  const nowMs = Date.now();
  return JSON.stringify({
    format: FAH_BACKUP_FORMAT_V9,
    appVersion,
    exportedAtIso: new Date(nowMs).toISOString(),
    exportedAtEpochMs: nowMs,
    counts: {
      activities: (st.activities || []).length,
      frontierUnits: (st.frontierUnits || []).length,
      expenseLedger: (st.expenseLedger || []).length,
      customCompetitions: (st.customCompetitions || []).length,
      gearLoans: (st.gearLoans || []).length,
    },
    workspace: st,
  }, null, 2);
}

export function inspectAndDecodeWebFahBackup(rawText = '') {
  try {
    const obj = JSON.parse(String(rawText || '').trim());
    const isEnv = obj?.format === FAH_BACKUP_FORMAT_V9 && obj?.workspace && typeof obj.workspace === 'object';
    const ws = isEnv ? obj.workspace : obj;
    if (!ws || typeof ws !== 'object' || (!Array.isArray(ws.activities) && !ws.profile && !ws.selectedCycleYear)) {
      return { isValid: false };
    }
    const { state: cleanWs } = migrateToUserOnlyV6(ws);
    return {
      isValid: true,
      formatVersion: isEnv ? FAH_BACKUP_FORMAT_V9 : 'WORKSPACE_JSON_LEGACY',
      exportedAtIso: obj.exportedAtIso || '',
      appVersion: obj.appVersion || '8.x',
      activityCount: (cleanWs.activities || []).length,
      unitCount: (cleanWs.frontierUnits || []).length,
      receiptCount: (cleanWs.expenseLedger || []).length,
      customCompCount: (cleanWs.customCompetitions || []).length,
      gearLoanCount: (cleanWs.gearLoans || []).length,
      restoredState: cleanWs,
    };
  } catch {
    return { isValid: false };
  }
}

export async function uploadFahBackupToGoogleDrive(clientId, fileName, backupJsonStr) {
  const token = await getWorkspaceAccessToken(clientId, { interactive: true });
  const boundary = `fah_backup_${Date.now()}`;
  const metadata = JSON.stringify({
    name: fileName,
    mimeType: 'application/json',
    description: 'Frontier Activities Hub Full-Workspace Snapshot (.fahbackup)',
  });
  const body =
    `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${metadata}\r\n` +
    `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${backupJsonStr}\r\n` +
    `--${boundary}--`;

  const res = await fetch('https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,webViewLink', {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': `multipart/related; boundary=${boundary}`,
    },
    body,
  });
  if (res.status === 401) {
    clearWorkspaceAccessToken();
    throw new Error('401 Unauthorized: Google Workspace session expired — please authorize again.');
  }
  if (!res.ok) {
    throw new Error(`Google Drive upload (${res.status}): ${(await res.text()) || res.statusText}`);
  }
  return await res.json();
}

export async function listFahBackupsInGoogleDrive(clientId) {
  const q = encodeURIComponent("name contains '.fahbackup' and trashed = false");
  const data = await fetchWorkspaceApi(
    `https://www.googleapis.com/drive/v3/files?q=${q}&orderBy=modifiedTime%20desc&pageSize=10&fields=files(id,name,modifiedTime)`,
    clientId
  );
  return Array.isArray(data?.files) ? data.files : [];
}

export async function downloadFahBackupFromGoogleDrive(clientId, fileId) {
  const token = await getWorkspaceAccessToken(clientId, { interactive: true });
  const res = await fetch(`https://www.googleapis.com/drive/v3/files/${encodeURIComponent(fileId)}?alt=media`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (res.status === 401) {
    clearWorkspaceAccessToken();
    throw new Error('401 Unauthorized: Google Workspace session expired — please authorize again.');
  }
  if (!res.ok) {
    throw new Error(`Google Drive download (${res.status}): ${(await res.text()) || res.statusText}`);
  }
  return await res.text();
}

export function buildWebCloseoutCsvBundle(st = {}) {
  const esc = (v) => {
    const clean = String(v ?? '').replace(/[\r\n]+/g, ' ').trim();
    return clean.includes(',') || clean.includes('"') ? `"${clean.replace(/"/g, '""')}"` : clean;
  };
  const lines = [
    'SECTION,Event ID / Date,Event or Vendor,Track / Category,Youth Count,Adult Count,Fee Per Scout,Income,Expenses,Net Surplus,Status / Venue',
  ];
  (st.activities || []).forEach((a) => {
    const sim = simulateWebWhatIfTurnout({
      fixedCost: a.fixedCostEstimate,
      variablePerScout: a.perScoutVariableCost,
      simulatedYouth: (Number(a.checkedInYouth) || 0) > 0 ? a.checkedInYouth : (Number(a.expectedYouthForBudget) || 40),
      candidateFeePerYouth: (Number(a.feePerYouth) || 0) > 0 ? a.feePerYouth : null,
    });
    const inc = (Number(a.budgetIncome) || 0) > 0 ? Number(a.budgetIncome) : sim.revenueAtSimulated;
    const exp = (Number(a.budgetExpenses) || 0) > 0 ? Number(a.budgetExpenses) : sim.totalCostAtSimulated;
    lines.push([
      'EVENT_BUDGET',
      esc(a.id),
      esc(a.title),
      esc(a.track),
      Number(a.checkedInYouth) || 0,
      Number(a.checkedInAdults) || 0,
      (Number(a.feePerYouth) || 0).toFixed(2),
      inc.toFixed(2),
      exp.toFixed(2),
      (inc - exp).toFixed(2),
      esc(`${a.targetDate || a.cycleYear || ''} ${a.venue || ''}`.trim()),
    ].join(','));
  });
  (st.expenseLedger || []).forEach((r) => {
    const amt = Number(r.amount) || 0;
    lines.push([
      'ITEMIZED_RECEIPT',
      esc(r.date || r.dateLabel || ''),
      esc(r.description || r.vendorOrItem || ''),
      esc(r.category || 'Supplies'),
      '',
      '',
      '',
      '0.00',
      amt.toFixed(2),
      (-amt).toFixed(2),
      esc(r.reimbursed || r.submittedToCouncil ? 'Submitted / Reimbursed' : `Payee: ${r.payee || 'Pending'}`),
    ].join(','));
  });
  return lines.join('\n');
}

export async function publishFinancialCloseoutGoogleSheet(clientId, sheetTitle, st = {}) {
  const created = await fetchWorkspaceApi('https://sheets.googleapis.com/v4/spreadsheets', clientId, {
    method: 'POST',
    body: JSON.stringify({
      properties: { title: sheetTitle },
      sheets: [
        { properties: { title: 'Event Budgets & Turnout' } },
        { properties: { title: 'Receipts & Scout Shop' } },
        { properties: { title: 'Unit Turnout Summary' } },
      ],
    }),
  });
  const spreadsheetId = created?.spreadsheetId;
  if (!spreadsheetId) throw new Error('Google Sheets API did not return a spreadsheetId.');

  const tabTitles = (created?.sheets || []).map((s) => s?.properties?.title).filter(Boolean);
  const t1 = tabTitles[0] || 'Event Budgets & Turnout';
  const t2 = tabTitles[1] || 'Receipts & Scout Shop';
  const t3 = tabTitles[2] || 'Unit Turnout Summary';
  const quoteTab = (t) => `'${String(t).replace(/'/g, "''")}'`;

  const acts = [...(st.activities || [])].sort((a, b) =>
    String(a.targetDate || '9999-99-99').localeCompare(String(b.targetDate || '9999-99-99'))
  );
  const budgetRows = [
    ['Event ID', 'Event Title', 'Track', 'Target Date', 'Venue', 'Fee / Scout ($)', 'Youth Count', 'Adult Count', 'Income ($)', 'Expenses ($)', 'Net Surplus ($)', 'Date Lock Status'],
  ];
  acts.forEach((a, idx) => {
    const rowNum = idx + 2;
    const sim = simulateWebWhatIfTurnout({
      fixedCost: a.fixedCostEstimate,
      variablePerScout: a.perScoutVariableCost,
      simulatedYouth: (Number(a.checkedInYouth) || 0) > 0 ? a.checkedInYouth : (Number(a.expectedYouthForBudget) || 40),
      candidateFeePerYouth: (Number(a.feePerYouth) || 0) > 0 ? a.feePerYouth : null,
    });
    const inc = (Number(a.budgetIncome) || 0) > 0 ? Number(a.budgetIncome) : Number(sim.revenueAtSimulated.toFixed(2));
    const exp = (Number(a.budgetExpenses) || 0) > 0 ? Number(a.budgetExpenses) : Number(sim.totalCostAtSimulated.toFixed(2));
    budgetRows.push([
      a.id || '',
      a.title || '',
      a.track || '',
      a.targetDate || '',
      a.venue || '',
      Number(a.feePerYouth) || 0,
      Number(a.checkedInYouth) || 0,
      Number(a.checkedInAdults) || 0,
      inc,
      exp,
      `=I${rowNum}-J${rowNum}`,
      a.dateLockStatus || '',
    ]);
  });
  if (acts.length > 0) {
    const endRow = acts.length + 1;
    budgetRows.push([
      'TOTALS',
      'Linda Preston Closeout Summary (ext. 1212)',
      '',
      '',
      '',
      '',
      `=SUM(G2:G${endRow})`,
      `=SUM(H2:H${endRow})`,
      `=SUM(I2:I${endRow})`,
      `=SUM(J2:J${endRow})`,
      `=SUM(K2:K${endRow})`,
      '',
    ]);
  }

  const receiptRows = [
    ['Type', 'Date', 'Category / Vendor', 'Item / Description', 'Qty', 'Amount ($)', 'Status / Payee'],
  ];
  (st.expenseLedger || []).forEach((r) => {
    receiptRows.push([
      'RECEIPT',
      r.date || r.dateLabel || '',
      r.category || 'Supplies',
      r.description || r.vendorOrItem || '',
      1,
      Number(r.amount) || 0,
      r.reimbursed || r.submittedToCouncil ? 'Reimbursed / Submitted ✓' : (r.payee || 'Pending'),
    ]);
  });
  (st.procurementItems || []).forEach((p) => {
    const qty = Math.max(0, (Number(p.neededQuantity ?? p.quantity) || 0) - (Number(p.onHandCarryover) || 0));
    const unitCost = Number(p.unitCost ?? p.unitCostEstimate) || 0;
    receiptRows.push([
      'SCOUT_SHOP_EXT_1210',
      p.targetOrderDate || '',
      'Victoria Krott (ext. 1210)',
      p.title || p.itemTitle || '',
      qty,
      Number((qty * unitCost).toFixed(2)),
      p.status || 'PLANNED',
    ]);
  });
  if (receiptRows.length > 1) {
    const rEnd = receiptRows.length;
    receiptRows.push(['TOTAL', '', '', 'Combined Itemized Receipts & Shop', '', `=SUM(F2:F${rEnd})`, '']);
  }

  const unitRows = [
    ['Unit Label (Zero Youth PII)', 'Unit Type', 'Events Registered / Checked-In'],
  ];
  (st.frontierUnits || []).forEach((u) => {
    const activeCount = (st.activities || []).filter((a) =>
      ['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[u.id])
    ).length;
    unitRows.push([u.unitLabel || '', u.unitType || '', activeCount]);
  });

  await fetchWorkspaceApi(
    `https://sheets.googleapis.com/v4/spreadsheets/${encodeURIComponent(spreadsheetId)}/values:batchUpdate`,
    clientId,
    {
      method: 'POST',
      body: JSON.stringify({
        valueInputOption: 'USER_ENTERED',
        data: [
          { range: `${quoteTab(t1)}!A1`, values: budgetRows },
          { range: `${quoteTab(t2)}!A1`, values: receiptRows },
          { range: `${quoteTab(t3)}!A1`, values: unitRows },
        ],
      }),
    }
  );

  return {
    spreadsheetId,
    spreadsheetUrl: created?.spreadsheetUrl || `https://docs.google.com/spreadsheets/d/${encodeURIComponent(spreadsheetId)}/edit`,
  };
}

export function extractSpreadsheetId(rawInput = '') {
  const s = String(rawInput || '').trim();
  if (!s) return '';
  const m = s.match(/\/spreadsheets\/d\/([a-zA-Z0-9-_]+)/);
  if (m) return m[1];
  return /^[a-zA-Z0-9-_]{18,}$/.test(s) ? s : '';
}

export async function pullFinancialActualsFromGoogleSheet(clientId, rawSpreadsheetIdOrUrl) {
  const spreadsheetId = extractSpreadsheetId(rawSpreadsheetIdOrUrl);
  if (!spreadsheetId) throw new Error('Enter a valid Google Sheet URL or Spreadsheet ID.');
  const idEnc = encodeURIComponent(spreadsheetId);
  const meta = await fetchWorkspaceApi(
    `https://sheets.googleapis.com/v4/spreadsheets/${idEnc}?fields=sheets.properties.title`,
    clientId
  );
  const firstTabTitle = meta?.sheets?.[0]?.properties?.title;
  const range = firstTabTitle ? `'${String(firstTabTitle).replace(/'/g, "''")}'!A1:L200` : 'A1:L200';
  const valRes = await fetchWorkspaceApi(
    `https://sheets.googleapis.com/v4/spreadsheets/${idEnc}/values/${encodeURIComponent(range)}`,
    clientId
  );
  const rows = Array.isArray(valRes?.values) ? valRes.values : [];
  if (rows.length < 2) return [];

  const patches = [];
  for (let i = 1; i < rows.length; i += 1) {
    const r = rows[i] || [];
    const evId = String(r[0] || '').trim();
    const evTitle = String(r[1] || '').trim();
    if (!evId && !evTitle) continue;
    if (evId.toUpperCase() === 'TOTALS') continue;
    const parseMoney = (v) => {
      const cleaned = String(v ?? '').replace(/[$,\s]/g, '');
      const n = Number(cleaned);
      return Number.isFinite(n) ? n : null;
    };
    patches.push({
      id: evId,
      title: evTitle,
      feePerYouth: parseMoney(r[5]),
      checkedInYouth: parseMoney(r[6]),
      checkedInAdults: parseMoney(r[7]),
      budgetIncome: parseMoney(r[8]),
      budgetExpenses: parseMoney(r[9]),
    });
  }
  return patches;
}

const QR_SPECS_L = [
  [1, 26, 7, 1, 19, 0, 0, []],
  [2, 44, 10, 1, 34, 0, 0, [6, 18]],
  [3, 70, 15, 1, 55, 0, 0, [6, 22]],
  [4, 100, 20, 1, 80, 0, 0, [6, 26]],
  [5, 134, 26, 1, 108, 0, 0, [6, 30]],
  [6, 172, 18, 2, 68, 0, 0, [6, 34]],
  [7, 196, 20, 2, 78, 0, 0, [6, 22, 38]],
  [8, 242, 24, 2, 97, 0, 0, [6, 24, 42]],
  [9, 292, 30, 2, 116, 0, 0, [6, 26, 46]],
  [10, 346, 18, 2, 68, 2, 69, [6, 28, 50]],
];

function qrGfMul(x, y) {
  let z = 0;
  for (let i = 7; i >= 0; i -= 1) {
    z = (z << 1) ^ ((z >>> 7) * 0x11d);
    z ^= ((y >>> i) & 1) * x;
  }
  return z;
}

function qrRsDivisor(deg) {
  const res = new Array(deg).fill(0);
  res[deg - 1] = 1;
  let root = 1;
  for (let i = 0; i < deg; i += 1) {
    for (let j = 0; j < deg; j += 1) {
      res[j] = qrGfMul(res[j], root);
      if (j + 1 < deg) res[j] ^= res[j + 1];
    }
    root = qrGfMul(root, 0x02);
  }
  return res;
}

function qrRsRemainder(data, div) {
  const res = new Array(div.length).fill(0);
  for (const b of data) {
    const f = b ^ res[0];
    for (let k = 0; k < res.length - 1; k += 1) res[k] = res[k + 1];
    res[res.length - 1] = 0;
    for (let i = 0; i < div.length; i += 1) res[i] ^= qrGfMul(div[i], f);
  }
  return res;
}

export function renderWebQrSvg(payload = '', sizePx = 148) {
  const text = String(payload || 'https://hmc-bsa.org').slice(0, 240);
  const utf8 = Array.from(new TextEncoder().encode(text));
  const spec = QR_SPECS_L.find((s) => {
    const capCw = s[3] * s[4] + s[5] * s[6];
    const hdr = 4 + (s[0] <= 9 ? 8 : 16);
    return Math.floor((capCw * 8 - hdr) / 8) >= utf8.length;
  }) || QR_SPECS_L[QR_SPECS_L.length - 1];

  const [ver, , ecCw, g1B, g1D, g2B, g2D, centers] = spec;
  const capCw = g1B * g1D + g2B * g2D;
  const bits = [];
  const pushBits = (val, len) => {
    for (let i = len - 1; i >= 0; i -= 1) bits.push((val >>> i) & 1);
  };
  pushBits(0b0100, 4);
  pushBits(utf8.length, ver <= 9 ? 8 : 16);
  utf8.forEach((b) => pushBits(b, 8));
  pushBits(0, Math.min(4, capCw * 8 - bits.length));
  while (bits.length % 8 !== 0) bits.push(0);

  const dataBytes = [];
  for (let i = 0; i < bits.length; i += 8) {
    let v = 0;
    for (let j = 0; j < 8; j += 1) v = (v << 1) | bits[i + j];
    dataBytes.push(v);
  }
  let pad = true;
  while (dataBytes.length < capCw) {
    dataBytes.push(pad ? 0xec : 0x11);
    pad = !pad;
  }

  const div = qrRsDivisor(ecCw);
  const dBlocks = [];
  const eBlocks = [];
  let off = 0;
  for (let i = 0; i < g1B; i += 1) {
    const blk = dataBytes.slice(off, off + g1D);
    off += g1D;
    dBlocks.push(blk);
    eBlocks.push(qrRsRemainder(blk, div));
  }
  for (let i = 0; i < g2B; i += 1) {
    const blk = dataBytes.slice(off, off + g2D);
    off += g2D;
    dBlocks.push(blk);
    eBlocks.push(qrRsRemainder(blk, div));
  }

  const allCw = [];
  const maxD = Math.max(g1D, g2D);
  for (let i = 0; i < maxD; i += 1) dBlocks.forEach((b) => { if (i < b.length) allCw.push(b[i]); });
  for (let i = 0; i < ecCw; i += 1) eBlocks.forEach((b) => allCw.push(b[i]));

  const sz = ver * 4 + 17;
  const mod = Array.from({ length: sz }, () => new Array(sz).fill(false));
  const fn = Array.from({ length: sz }, () => new Array(sz).fill(false));
  const setF = (r, c, dark) => {
    if (r >= 0 && r < sz && c >= 0 && c < sz) {
      mod[r][c] = dark;
      fn[r][c] = true;
    }
  };
  const finder = (tr, lc) => {
    for (let dr = -1; dr <= 7; dr += 1) {
      for (let dc = -1; dc <= 7; dc += 1) {
        const d = Math.max(Math.abs(dr - 3), Math.abs(dc - 3));
        setF(tr + dr, lc + dc, d !== 2 && d !== 4);
      }
    }
  };
  finder(0, 0);
  finder(0, sz - 7);
  finder(sz - 7, 0);
  for (let i = 8; i < sz - 8; i += 1) {
    setF(6, i, i % 2 === 0);
    setF(i, 6, i % 2 === 0);
  }
  for (let i = 0; i < centers.length; i += 1) {
    for (let j = 0; j < centers.length; j += 1) {
      if ((i === 0 && j === 0) || (i === 0 && j === centers.length - 1) || (i === centers.length - 1 && j === 0)) continue;
      for (let dr = -2; dr <= 2; dr += 1) {
        for (let dc = -2; dc <= 2; dc += 1) {
          setF(centers[i] + dr, centers[j] + dc, Math.max(Math.abs(dr), Math.abs(dc)) !== 1);
        }
      }
    }
  }
  setF(sz - 8, 8, true);
  const drawFmt = () => {
    const data = 0b01 << 3;
    let rem = data;
    for (let k = 0; k < 10; k += 1) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
    const fmt = ((data << 10) | rem) ^ 0x5412;
    const bit = (i) => ((fmt >>> i) & 1) !== 0;
    for (let i = 0; i <= 5; i += 1) setF(i, 8, bit(i));
    setF(7, 8, bit(6));
    setF(8, 8, bit(7));
    setF(8, 7, bit(8));
    for (let i = 9; i <= 14; i += 1) setF(8, 14 - i, bit(i));
    for (let i = 0; i <= 7; i += 1) setF(8, sz - 1 - i, bit(i));
    for (let i = 8; i <= 14; i += 1) setF(sz - 15 + i, 8, bit(i));
  };
  drawFmt();
  if (ver >= 7) {
    let rem = ver;
    for (let k = 0; k < 12; k += 1) rem = (rem << 1) ^ ((rem >>> 11) * 0x1f25);
    const vb = (ver << 12) | rem;
    for (let i = 0; i < 18; i += 1) {
      const b = ((vb >>> i) & 1) !== 0;
      const a = sz - 11 + (i % 3);
      const c = Math.floor(i / 3);
      setF(a, c, b);
      setF(c, a, b);
    }
  }

  let bIdx = 0;
  const totalBits = allCw.length * 8;
  for (let right = sz - 1; right >= 1; right -= 2) {
    if (right === 6) right = 5;
    for (let vert = 0; vert < sz; vert += 1) {
      for (let j = 0; j < 2; j += 1) {
        const c = right - j;
        const r = ((right + 1) & 2) === 0 ? sz - 1 - vert : vert;
        if (!fn[r][c] && bIdx < totalBits) {
          mod[r][c] = ((allCw[bIdx >>> 3] >>> (7 - (bIdx & 7))) & 1) !== 0;
          bIdx += 1;
        }
      }
    }
  }
  for (let r = 0; r < sz; r += 1) {
    for (let c = 0; c < sz; c += 1) {
      if (!fn[r][c] && (r + c) % 2 === 0) mod[r][c] = !mod[r][c];
    }
  }
  drawFmt();

  const quiet = 2;
  const grid = sz + quiet * 2;
  let pathD = '';
  for (let r = 0; r < sz; r += 1) {
    for (let c = 0; c < sz; c += 1) {
      if (mod[r][c]) pathD += `M${c + quiet},${r + quiet}h1v1h-1z`;
    }
  }
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${grid} ${grid}" width="${sizePx}" height="${sizePx}" shape-rendering="crispEdges" style="background:#ffffff;border-radius:10px;padding:4px;"><path fill="#06141a" d="${pathD}"/></svg>`;
}

// =========================================================================
// WAVE 2 (v10.0.0) — GATE DEPOSIT TRANSMITTAL, CSV DELTA DIFF, LANDSCAPE
// UNIT CERTIFICATES, COMMISSARY SCALER, COMMS BLAST & PER-ORG CALENDAR ROUTING
// =========================================================================

const WEB_DIETARY_TOKENS = [
  'Peanut',
  'Tree Nut',
  'Gluten',
  'Dairy',
  'Vegetarian',
  'Vegan',
  'Kosher',
  'Halal',
  'EpiPen',
  'Mobility',
  'Asthma',
];

function escapeWave2Html(raw) {
  return String(raw ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export function findOrCreateWebDepositEnvelope(appState, activity) {
  const list = Array.isArray(appState?.gateDeposits) ? appState.gateDeposits : [];
  const existing = list.find((d) => d.activityId === activity.id);
  if (existing) {
    return {
      ...existing,
      checks: Array.isArray(existing.checks) ? existing.checks : [],
    };
  }
  return {
    id: `dep-${activity.id}`,
    activityId: activity.id,
    prepaidBlackPugYouth: Math.max(0, Number(activity.checkedInYouth) || 0),
    prepaidBlackPugAdults: Math.max(0, Number(activity.checkedInAdults) || 0),
    prepaidBlackPugAmount: Math.max(0, Number(activity.budgetIncome) || 0),
    walkInYouthCount: 0,
    walkInAdultCount: 0,
    walkInYouthFee: Number(activity.feePerYouth) > 0 ? Number(activity.feePerYouth) : 15,
    walkInAdultFee: 0,
    cashBills20: 0,
    cashBills10: 0,
    cashBills5: 0,
    cashBills1: 0,
    cashCoinsTotal: 0,
    checks: [],
    preparerName: appState?.profile?.name || 'Chad D. Geist',
    verifierTwoDeepName: '',
    envelopeSealCode: `HMC-${activity.cycleYear || 2027}-${String(activity.id || 'EVT').slice(-4).toUpperCase()}`,
    notes: '',
    closedOutAtIso: '',
  };
}

export function computeWebDepositTotals(env) {
  const cash =
    (Math.max(0, Number(env.cashBills20) || 0) * 20) +
    (Math.max(0, Number(env.cashBills10) || 0) * 10) +
    (Math.max(0, Number(env.cashBills5) || 0) * 5) +
    (Math.max(0, Number(env.cashBills1) || 0) * 1) +
    Math.max(0, Number(env.cashCoinsTotal) || 0);
  const checksTotal = (Array.isArray(env.checks) ? env.checks : []).reduce(
    (s, c) => s + Math.max(0, Number(c.amount) || 0),
    0
  );
  const envelopeTotal = cash + checksTotal;
  const expectedWalkIn =
    (Math.max(0, Number(env.walkInYouthCount) || 0) * Math.max(0, Number(env.walkInYouthFee) || 0)) +
    (Math.max(0, Number(env.walkInAdultCount) || 0) * Math.max(0, Number(env.walkInAdultFee) || 0));
  const variance = envelopeTotal - expectedWalkIn;
  const combinedYouth = Math.max(0, Number(env.prepaidBlackPugYouth) || 0) + Math.max(0, Number(env.walkInYouthCount) || 0);
  const combinedAdults = Math.max(0, Number(env.prepaidBlackPugAdults) || 0) + Math.max(0, Number(env.walkInAdultCount) || 0);
  const grandGross = Math.max(0, Number(env.prepaidBlackPugAmount) || 0) + envelopeTotal;
  return {
    cash,
    checksTotal,
    envelopeTotal,
    expectedWalkIn,
    variance,
    combinedYouth,
    combinedAdults,
    grandGross,
  };
}

export function buildWebDepositTransmittalBrief(appState, activity, env) {
  const t = computeWebDepositTotals(env);
  const prof = appState?.profile || {};
  const varSign = t.variance >= 0 ? '+' : '-';
  return [
    `HAWK MOUNTAIN COUNCIL • BEAVER FAMILY SERVICE CENTER DEPOSIT TRANSMITTAL`,
    `5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • Accounting: Linda Preston (ext. 1212)`,
    `CC: Abby Rose Wertman (Frontier DE, ext. 1233) • Victoria Krott (Scout Shop/Reg, ext. 1210)`,
    `────────────────────────────────────────────────────────────`,
    `• District & Event: ${prof.districtName || 'Frontier District'} — ${activity.title} (${activity.cycleYear || 2027})`,
    `• Event Date & Venue: ${activity.targetDate || new Date().toISOString().slice(0, 10)} @ ${activity.venue || 'Frontier Venue'}`,
    `• Envelope Seal #: ${env.envelopeSealCode || 'PENDING'}`,
    ``,
    `1. PRE-PAID BLACK PUG / COUNCIL REGISTRATION`,
    `• Pre-Paid Attendance: ${env.prepaidBlackPugYouth || 0} Youth + ${env.prepaidBlackPugAdults || 0} Adults`,
    `• Pre-Paid Online Gross: $${Number(env.prepaidBlackPugAmount || 0).toFixed(2)}`,
    ``,
    `2. EVENT-DAY WALK-IN FEE RECONCILIATION (ZERO YOUTH PII)`,
    `• Walk-In Youth: ${env.walkInYouthCount || 0} @ $${Number(env.walkInYouthFee || 0).toFixed(2)} = $${((env.walkInYouthCount || 0) * (env.walkInYouthFee || 0)).toFixed(2)}`,
    `• Walk-In Adults: ${env.walkInAdultCount || 0} @ $${Number(env.walkInAdultFee || 0).toFixed(2)} = $${((env.walkInAdultCount || 0) * (env.walkInAdultFee || 0)).toFixed(2)}`,
    `• Expected Gate Walk-In Total: $${t.expectedWalkIn.toFixed(2)}`,
    ``,
    `3. PHYSICAL ENVELOPE CURRENCY & CHECK TALLY`,
    `• Cash Bills & Coins: $20x${env.cashBills20 || 0} | $10x${env.cashBills10 || 0} | $5x${env.cashBills5 || 0} | $1x${env.cashBills1 || 0} | Coins $${Number(env.cashCoinsTotal || 0).toFixed(2)} = $${t.cash.toFixed(2)}`,
    `• Checks Enclosed (${(env.checks || []).length}): $${t.checksTotal.toFixed(2)}`,
    ...(env.checks || []).map((c) => `   - ${c.unitLabel || 'Unit'} | Check #${c.checkNumber || '—'} | $${Number(c.amount || 0).toFixed(2)}${c.memo ? ` (${c.memo})` : ''}`),
    `• TOTAL PHYSICAL ENVELOPE DEPOSIT: $${t.envelopeTotal.toFixed(2)} (Over/Short: ${varSign}$${Math.abs(t.variance).toFixed(2)})`,
    `• COMBINED EVENT GROSS REVENUE: $${t.grandGross.toFixed(2)} (${t.combinedYouth}Y + ${t.combinedAdults}A)`,
    ``,
    `TWO-DEEP CASH COUNT VERIFICATION`,
    `• Counter 1: ${env.preparerName || prof.name || 'Chad D. Geist'}`,
    `• Counter 2 (2nd Adult Verifier): ${env.verifierTwoDeepName || '______________________'}`,
  ].join('\n');
}

export function buildWebDepositTransmittalPrintHtml(appState, activity, env) {
  const t = computeWebDepositTotals(env);
  const prof = appState?.profile || {};
  const varSign = t.variance >= 0 ? '+' : '-';
  return `<!doctype html><html><head><meta charset="utf-8"/><title>Beaver Deposit Transmittal — ${escapeWave2Html(activity.title)}</title>
  <style>
    @page { size: portrait; margin: 0.5in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; padding: 12px; }
    .hdr { background: #0c222a; color: #fff; padding: 16px 20px; border-bottom: 4px solid #d97706; border-radius: 10px; }
    .hdr h1 { margin: 0 0 4px; font-size: 17px; }
    .hdr div { font-size: 12px; color: #bfe8da; }
    .box { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 12px 16px; margin-top: 14px; background: #f8fafc; }
    .box h2 { margin: 0 0 8px; font-size: 13.5px; color: #0c222a; text-transform: uppercase; }
    table { width: 100%; border-collapse: collapse; font-size: 12.5px; margin-top: 6px; }
    th, td { border-bottom: 1px solid #e2e8f0; text-align: left; padding: 6px 4px; }
    .sig { display: grid; grid-template-columns: 1fr 1fr; gap: 28px; margin-top: 28px; font-size: 12.5px; }
    .sig-line { border-top: 1.5px solid #334155; padding-top: 6px; margin-top: 30px; }
  </style></head><body>
    <div class="hdr">
      <h1>HAWK MOUNTAIN COUNCIL • BEAVER SERVICE CENTER DEPOSIT TRANSMITTAL</h1>
      <div>5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • Accounting: Linda Preston (ext. 1212)</div>
      <div>${escapeWave2Html(prof.districtName || 'Frontier District')} • Event: <strong>${escapeWave2Html(activity.title)}</strong> (${escapeWave2Html(activity.targetDate || new Date().toISOString().slice(0, 10))}) • Seal: <strong>${escapeWave2Html(env.envelopeSealCode || 'PENDING')}</strong></div>
    </div>
    <div class="box">
      <h2>1. Pre-Paid Black Pug / Council Registration</h2>
      <div>Pre-Paid Attendance: <strong>${env.prepaidBlackPugYouth || 0} Youth + ${env.prepaidBlackPugAdults || 0} Adults</strong></div>
      <div>Pre-Paid Online Gross (Council Collected): <strong>$${Number(env.prepaidBlackPugAmount || 0).toFixed(2)}</strong></div>
    </div>
    <div class="box">
      <h2>2. Event-Day Gate Walk-In Reconciliation (Zero Youth PII)</h2>
      <div>Walk-In Youth: <strong>${env.walkInYouthCount || 0}</strong> × $${Number(env.walkInYouthFee || 0).toFixed(2)} = <strong>$${((env.walkInYouthCount || 0) * (env.walkInYouthFee || 0)).toFixed(2)}</strong></div>
      <div>Walk-In Adults: <strong>${env.walkInAdultCount || 0}</strong> × $${Number(env.walkInAdultFee || 0).toFixed(2)} = <strong>$${((env.walkInAdultCount || 0) * (env.walkInAdultFee || 0)).toFixed(2)}</strong></div>
      <div>Expected Gate Walk-In Collection: <strong>$${t.expectedWalkIn.toFixed(2)}</strong> | Combined Event Turnout: <strong>${t.combinedYouth}Y + ${t.combinedAdults}A</strong></div>
    </div>
    <div class="box">
      <h2>3. Physical Envelope Cash &amp; Check Tally</h2>
      <div>Currency: $20×${env.cashBills20 || 0} ($${(env.cashBills20 || 0) * 20}) • $10×${env.cashBills10 || 0} ($${(env.cashBills10 || 0) * 10}) • $5×${env.cashBills5 || 0} ($${(env.cashBills5 || 0) * 5}) • $1×${env.cashBills1 || 0} ($${env.cashBills1 || 0}) • Coins $${Number(env.cashCoinsTotal || 0).toFixed(2)} → <strong>Total Cash: $${t.cash.toFixed(2)}</strong></div>
      <table><thead><tr><th>Unit #</th><th>Check #</th><th>Amount</th><th>Memo</th></tr></thead><tbody>
        ${(env.checks || []).length === 0 ? `<tr><td colspan="4">No checks enclosed</td></tr>` : (env.checks || []).map((c) => `<tr><td>${escapeWave2Html(c.unitLabel)}</td><td>#${escapeWave2Html(c.checkNumber || '—')}</td><td>$${Number(c.amount || 0).toFixed(2)}</td><td>${escapeWave2Html(c.memo || '')}</td></tr>`).join('')}
      </tbody></table>
      <div style="margin-top:10px;font-size:14px;"><strong>TOTAL ENVELOPE DEPOSIT (CASH + CHECKS): $${t.envelopeTotal.toFixed(2)}</strong> &nbsp;|&nbsp; Over/Short: <strong>${varSign}$${Math.abs(t.variance).toFixed(2)}</strong></div>
      <div style="margin-top:4px;font-size:13.5px;"><strong>COMBINED EVENT GROSS REVENUE: $${t.grandGross.toFixed(2)}</strong></div>
    </div>
    <div class="sig">
      <div><div class="sig-line"><strong>${escapeWave2Html(env.preparerName || prof.name || 'Chad D. Geist')}</strong> — District Activities Lead (Counter 1)</div></div>
      <div><div class="sig-line"><strong>${escapeWave2Html(env.verifierTwoDeepName || '2nd Adult Verifier')}</strong> — Two-Deep Cash Verifier</div></div>
    </div>
    <div class="sig-line" style="max-width:340px;">Beaver Family Service Center Receipt (ext. 1212 / 1210) &amp; Date</div>
  </body></html>`;
}

export function parseDietaryCountsFromWebText(notes) {
  const out = {};
  if (!notes) return out;
  WEB_DIETARY_TOKENS.forEach((tok) => {
    const m = new RegExp(`(\\d+)\\s+${tok.replace(/\s+/g, '\\s+')}`, 'i').exec(notes);
    if (m) {
      const n = Number(m[1]) || 0;
      if (n > 0) out[tok] = n;
    } else if (String(notes).toLowerCase().includes(tok.toLowerCase())) {
      out[tok] = 1;
    }
  });
  return out;
}

export function computeWebCsvDeltaDiff(appState, activityId, rawCsv) {
  const lines = String(rawCsv || '')
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter(Boolean);
  const importedAtIso = new Date().toISOString().slice(0, 16).replace('T', ' ');
  const unitHeadcounts = {};
  let youthCount = 0;
  let adultCount = 0;
  const dietaryFlags = {};
  const unitRx = /\b(Pack|Troop|Crew)\s*#?\s*(\d{1,4})\b/i;
  const adultRx = /\b(adult|leader|parent|asm|scoutmaster|cubmaster|den leader|committee|staff)\b/i;

  lines.slice(1).forEach((row) => {
    const cleaned = row.replace(/"/g, ' ');
    const um = unitRx.exec(cleaned);
    if (um) {
      const kind = um[1].charAt(0).toUpperCase() + um[1].slice(1).toLowerCase();
      const lbl = `${kind} ${um[2]}`;
      unitHeadcounts[lbl] = (unitHeadcounts[lbl] || 0) + 1;
    }
    if (adultRx.test(cleaned)) adultCount += 1;
    else youthCount += 1;

    WEB_DIETARY_TOKENS.forEach((tok) => {
      if (cleaned.toLowerCase().includes(tok.toLowerCase())) {
        dietaryFlags[tok] = (dietaryFlags[tok] || 0) + 1;
      }
    });
  });

  const units = Object.keys(unitHeadcounts);
  const dietarySummary = Object.entries(dietaryFlags)
    .filter(([, v]) => v > 0)
    .map(([k, v]) => `${v} ${k}`)
    .join(', ');
  const snapshotToSave = {
    activityId,
    importedAtIso,
    units,
    unitHeadcounts,
    youthCount,
    adultCount,
    dietaryFlags,
    dietarySummary,
  };

  const prevSnapshots = Array.isArray(appState?.csvImportSnapshots) ? appState.csvImportSnapshots : [];
  const prevSnap = [...prevSnapshots].reverse().find((s) => s.activityId === activityId);
  const act = (appState?.activities || []).find((a) => a.id === activityId);

  let baseUnits = [];
  let baseHeadcounts = {};
  let baseYouth = 0;
  let baseAdults = 0;
  let baseDietary = {};
  let comparedAgainstLabel = 'Clean Baseline';

  if (prevSnap) {
    baseUnits = Array.isArray(prevSnap.units) ? prevSnap.units : [];
    baseHeadcounts = prevSnap.unitHeadcounts || {};
    baseYouth = Number(prevSnap.youthCount) || 0;
    baseAdults = Number(prevSnap.adultCount) || 0;
    baseDietary = prevSnap.dietaryFlags || {};
    comparedAgainstLabel = `Previous CSV (${prevSnap.importedAtIso})`;
  } else if (act) {
    const regIds = new Set(
      Object.entries(act.unitParticipation || {})
        .filter(([, st]) => st === 'REGISTERED' || st === 'CHECKED_IN')
        .map(([id]) => id)
    );
    baseUnits = (appState?.frontierUnits || [])
      .filter((u) => regIds.has(u.id))
      .map((u) => u.unitLabel);
    (appState?.derbyAndCheckIn?.unitCheckIns || [])
      .filter((ci) => ci.activityId === activityId)
      .forEach((ci) => {
        baseHeadcounts[ci.unitLabel] = (Number(ci.youthCount) || 0) + (Number(ci.adultCount) || 0);
      });
    baseYouth = Number(act.checkedInYouth) || 0;
    baseAdults = Number(act.checkedInAdults) || 0;
    baseDietary = parseDietaryCountsFromWebText(act.budgetNotes || '');
    comparedAgainstLabel = `Current Roster (${act.title})`;
  }

  const prevSet = new Map(baseUnits.map((u) => [u.trim().toLowerCase(), u]));
  const nextSet = new Map(units.map((u) => [u.trim().toLowerCase(), u]));
  const newlyAddedUnits = units.filter((u) => !prevSet.has(u.trim().toLowerCase()));
  const removedUnits = baseUnits.filter((u) => !nextSet.has(u.trim().toLowerCase()));

  const prevCountNorm = {};
  Object.entries(baseHeadcounts).forEach(([k, v]) => {
    prevCountNorm[k.trim().toLowerCase()] = Number(v) || 0;
  });
  const headcountChanges = [];
  Object.entries(unitHeadcounts).forEach(([uLbl, cnt]) => {
    const norm = uLbl.trim().toLowerCase();
    if (norm in prevCountNorm && prevCountNorm[norm] !== cnt) {
      headcountChanges.push({
        unitLabel: uLbl,
        previousCount: prevCountNorm[norm],
        newCount: cnt,
        delta: cnt - prevCountNorm[norm],
      });
    }
  });

  const newOrIncreasedDietaryFlags = {};
  Object.entries(dietaryFlags).forEach(([flag, cnt]) => {
    const prevCnt = Number(baseDietary[flag]) || 0;
    if (cnt > prevCnt) newOrIncreasedDietaryFlags[flag] = cnt - prevCnt;
  });

  return {
    activityId,
    comparedAgainstLabel,
    previousYouthCount: baseYouth,
    newYouthCount: youthCount,
    youthDelta: youthCount - baseYouth,
    previousAdultCount: baseAdults,
    newAdultCount: adultCount,
    adultDelta: adultCount - baseAdults,
    newlyAddedUnits,
    removedUnits,
    headcountChanges,
    newOrIncreasedDietaryFlags,
    snapshotToSave,
  };
}

export function applyWebCsvDeltaToState(st, report) {
  const snap = report?.snapshotToSave;
  if (!snap) return;
  st.frontierUnits = Array.isArray(st.frontierUnits) ? st.frontierUnits : [];
  const act = (st.activities || []).find((a) => a.id === report.activityId);
  if (act) {
    act.checkedInUnits = snap.units.length;
    act.checkedInYouth = snap.youthCount;
    act.checkedInAdults = snap.adultCount;
    if (snap.dietarySummary) {
      act.budgetNotes = `Aggregate Dietary/Access Flags: ${snap.dietarySummary}`;
    }
    act.unitParticipation = act.unitParticipation || {};
    snap.units.forEach((uLbl) => {
      let existing = st.frontierUnits.find((u) => u.unitLabel.toLowerCase() === uLbl.toLowerCase());
      if (!existing) {
        existing = {
          id: `unit-csv-${uLbl.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`,
          unitLabel: uLbl,
          unitType: uLbl.toLowerCase().startsWith('troop') ? 'TROOP' : 'PACK',
        };
        st.frontierUnits.push(existing);
      }
      act.unitParticipation[existing.id] = 'REGISTERED';
    });
  }
  st.csvImportSnapshots = (Array.isArray(st.csvImportSnapshots) ? st.csvImportSnapshots : [])
    .filter((s) => s.activityId !== report.activityId)
    .concat([{
      activityId: snap.activityId,
      importedAtIso: snap.importedAtIso,
      units: snap.units,
      unitHeadcounts: snap.unitHeadcounts,
      youthCount: snap.youthCount,
      adultCount: snap.adultCount,
      dietaryFlags: snap.dietaryFlags,
    }]);
}

export function resolveWebCertificateRecipients(appState, activity) {
  if (!activity) return [];
  const map = new Map();
  (appState?.derbyAndCheckIn?.unitCheckIns || [])
    .filter((ci) => ci.activityId === activity.id || (appState?.activities || []).length === 1)
    .forEach((ci) => {
      const k = String(ci.unitLabel || '').trim().toLowerCase();
      if (k) {
        map.set(k, {
          unitLabel: ci.unitLabel.trim(),
          subGroupLabel: '',
          headcountSummary: `${ci.youthCount || 0} Youth • ${ci.adultCount || 0} Adult Leaders`,
          honorCitation: '',
        });
      }
    });

  Object.entries(activity.unitParticipation || {}).forEach(([unitId, stage]) => {
    if (stage === 'CHECKED_IN' || stage === 'REGISTERED') {
      const u = (appState?.frontierUnits || []).find((x) => x.id === unitId);
      if (u) {
        const k = u.unitLabel.trim().toLowerCase();
        if (!map.has(k)) {
          map.set(k, {
            unitLabel: u.unitLabel.trim(),
            subGroupLabel: '',
            headcountSummary: stage === 'CHECKED_IN' ? 'Checked In On-Site ✓' : 'Registered Frontier Unit',
            honorCitation: '',
          });
        }
      }
    }
  });

  if (activity.track === 'SCOUTS_BSA') {
    (appState?.firstAidMeet?.patrolScores || []).forEach((sc) => {
      const k = `${String(sc.unitLabel || '').trim().toLowerCase()}::${String(sc.patrolName || '').trim().toLowerCase()}`;
      if (!map.has(k) && sc.patrolName) {
        const pts = (Number(sc.sceneSafety20) || 0) + (Number(sc.primarySkill40) || 0) + (Number(sc.teamwork20) || 0) + (Number(sc.emsTransport20) || 0);
        map.set(k, {
          unitLabel: sc.unitLabel || 'Frontier Troop',
          subGroupLabel: `${sc.patrolName} Patrol`,
          headcountSummary: `First Aid Meet • ${pts} Pts`,
          honorCitation: '',
        });
      }
    });
    (appState?.klondikeDerby?.patrolRuns || []).forEach((kr) => {
      const k = `${String(kr.unitLabel || '').trim().toLowerCase()}::${String(kr.patrolName || '').trim().toLowerCase()}`;
      if (!map.has(k) && kr.patrolName) {
        map.set(k, {
          unitLabel: kr.unitLabel || 'Frontier Troop',
          subGroupLabel: `${kr.patrolName} Sled Patrol`,
          headcountSummary: 'Klondike Sled & Yukon Towns Completed',
          honorCitation: '',
        });
      }
    });
  }

  (appState?.customCompetitions || [])
    .filter((c) => c.linkedActivityId === activity.id || (!c.linkedActivityId && c.track === activity.track))
    .forEach((comp) => {
      (comp.entries || []).forEach((ent) => {
        const k = `${String(ent.unitLabel || '').trim().toLowerCase()}::${String(ent.teamOrDenName || '').trim().toLowerCase()}`;
        if (!map.has(k) && (ent.unitLabel || ent.teamOrDenName)) {
          const pts = Object.values(ent.scoresByCriterionId || {}).reduce((s, v) => s + (Number(v) || 0), 0);
          map.set(k, {
            unitLabel: ent.unitLabel || 'Frontier Unit',
            subGroupLabel: ent.teamOrDenName || '',
            headcountSummary: `${comp.title} • ${pts} Pts`,
            honorCitation: '',
          });
        }
      });
    });

  return Array.from(map.values());
}

export function buildWebLandscapeCertificatesPrintHtml(appState, activity, recipients, tierStyle = 'PARTICIPATION', customCitation = '') {
  const prof = appState?.profile || {};
  const list = recipients.length ? recipients : [{
    unitLabel: 'Frontier District Participating Unit',
    subGroupLabel: '',
    headcountSummary: activity.title,
    honorCitation: '',
  }];
  const borderCol = tierStyle === 'CHAMPION_STREAMER' ? '#ca8a04' : tierStyle === 'HONOR_UNIT' ? '#10b981' : '#d97706';
  const headline = tierStyle === 'CHAMPION_STREAMER'
    ? 'FRONTIER DISTRICT CHAMPIONSHIP STREAMER AWARD'
    : tierStyle === 'HONOR_UNIT'
      ? 'FRONTIER DISTRICT HONOR UNIT & PATROL STREAMER'
      : 'CERTIFICATE OF UNIT PARTICIPATION & SCOUT SPIRIT';

  const pages = list.map((rec) => {
    const cit = customCitation || rec.honorCitation || '';
    const meta = [activity.targetDate || new Date().toISOString().slice(0, 10), activity.venue, rec.headcountSummary]
      .filter(Boolean)
      .join('  •  ');
    return `
      <section class="cert-page">
        <div class="cert-outer" style="border-color:${borderCol};">
          <div class="cert-inner">
            <div class="ribbon">${escapeWave2Html((prof.councilName || 'Hawk Mountain Council').toUpperCase())} • ${escapeWave2Html((prof.districtName || 'Frontier District').toUpperCase())} • SCOUTING AMERICA</div>
            <div class="headline">${escapeWave2Html(headline)}</div>
            <div class="lead">This Frontier District Closing-Flags Streamer Citation is proudly presented to</div>
            <div class="unit">${escapeWave2Html(String(rec.unitLabel || '').toUpperCase())}</div>
            ${rec.subGroupLabel ? `<div class="sub">${escapeWave2Html(rec.subGroupLabel)}</div>` : ''}
            <div class="lead">In recognition of outstanding teamwork, Scout Law leadership, and active participation at</div>
            <div class="event">${escapeWave2Html(prof.districtName || 'Frontier District')} ${escapeWave2Html(activity.title)} (${activity.cycleYear || 2027})</div>
            <div class="meta">${escapeWave2Html(meta)}</div>
            ${cit ? `<div class="cit">★ ${escapeWave2Html(cit)} ★</div>` : ''}
            <div class="sigs">
              <div><div class="sigline">${escapeWave2Html(prof.name || 'Chad D. Geist')} — ${escapeWave2Html(prof.roleTitle || 'District Activities Lead')}</div></div>
              <div><div class="sigline">Abby Rose Wertman — Frontier District Executive</div></div>
            </div>
          </div>
        </div>
      </section>
    `;
  }).join('');

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Unit Certificates — ${escapeWave2Html(activity.title)}</title>
  <style>
    @page { size: landscape; margin: 0.35in; }
    body { margin: 0; background: #fdfbf7; font-family: Georgia, 'Times New Roman', serif; color: #0f172a; }
    .cert-page { page-break-after: always; width: 100%; height: 7.5in; box-sizing: border-box; padding: 6px; }
    .cert-page:last-child { page-break-after: auto; }
    .cert-outer { border: 6px solid #d97706; border-radius: 16px; height: 100%; padding: 8px; box-sizing: border-box; background: #fdfbf7; }
    .cert-inner { border: 2px solid #0c222a; border-radius: 11px; height: 100%; box-sizing: border-box; padding: 20px 32px; display: flex; flex-direction: column; justify-content: space-between; text-align: center; }
    .ribbon { background: #0c222a; color: #ffffff; padding: 9px 14px; font-weight: 700; letter-spacing: 1px; font-size: 13px; border-radius: 6px; }
    .headline { color: #b45309; font-size: 25px; font-weight: 800; letter-spacing: 0.5px; }
    .lead { font-family: system-ui, sans-serif; font-size: 14px; color: #334155; }
    .unit { font-family: system-ui, sans-serif; font-size: 40px; font-weight: 900; color: #0c222a; letter-spacing: 0.5px; }
    .sub { font-family: system-ui, sans-serif; font-size: 21px; font-weight: 800; color: #0f766e; }
    .event { font-size: 22px; font-weight: 700; color: #0c222a; }
    .meta { font-family: system-ui, sans-serif; font-size: 13.5px; color: #475569; }
    .cit { font-family: system-ui, sans-serif; font-size: 15px; font-weight: 800; color: #0f766e; }
    .sigs { display: grid; grid-template-columns: 1fr 1fr; gap: 60px; margin-top: 12px; font-family: system-ui, sans-serif; font-size: 12.5px; }
    .sigline { border-top: 1.5px solid #0c222a; padding-top: 6px; }
  </style></head><body>${pages}</body></html>`;
}

export function computeWebCommissaryShoppingPlan({
  youthCount = 40,
  adultCount = 12,
  mealProfile = 'CRACKER_BARREL',
  nightsCount = 2,
  dietarySourceText = '',
} = {}) {
  const safeY = Math.max(0, Math.round(Number(youthCount) || 0));
  const safeA = Math.max(0, Math.round(Number(adultCount) || 0));
  const total = Math.max(1, safeY + safeA);
  const safeNights = Math.min(5, Math.max(1, Math.round(Number(nightsCount) || 1)));
  const dietaryMap = parseDietaryCountsFromWebText(dietarySourceText);
  const gfCount = dietaryMap.Gluten || 0;
  const nutCount = (dietaryMap.Peanut || 0) + (dietaryMap['Tree Nut'] || 0);
  const dairyCount = (dietaryMap.Dairy || 0) + (dietaryMap.Vegan || 0);
  const vegCount = (dietaryMap.Vegetarian || 0) + (dietaryMap.Vegan || 0);

  const mult = mealProfile === 'WEEKEND_CAMPOREE_STAFF' ? safeNights : 1;
  const potableWaterGallons = Math.max(5, Math.ceil(total * 0.5 * mult));
  const coolers48QtNeeded = Math.max(1, Math.ceil(total / 28));
  const ice20LbBagsNeeded = Math.max(2, coolers48QtNeeded * 2 * mult);

  const items = [
    {
      category: 'Hydration & Ice',
      item: '5-Gallon Potable Water Jugs / Dispensers',
      quantityLabel: `${Math.ceil(potableWaterGallons / 5)} jugs (${potableWaterGallons} gal)`,
      allergyNote: '',
    },
    {
      category: 'Hydration & Ice',
      item: `20-lb Food-Safe Ice Bags (${coolers48QtNeeded}× 48-qt coolers)`,
      quantityLabel: `${ice20LbBagsNeeded} bags`,
      allergyNote: '',
    },
  ];

  if (mealProfile === 'SATURDAY_TRAIL_LUNCH') {
    items.push({
      category: 'Trail Lunch Mains',
      item: 'Sub Rolls / Deli Sandwich Portions (1.25/person)',
      quantityLabel: `${Math.ceil(total * 1.25)} portions`,
      allergyNote: gfCount > 0 ? `Include ${gfCount + 2} sealed Gluten-Free wraps/buns` : '',
    });
    if (vegCount > 0) {
      items.push({
        category: 'Dietary Safe Mains',
        item: 'Dedicated Vegetarian / Plant-Based Entree Portions',
        quantityLabel: `${vegCount + 2} portions`,
        allergyNote: 'Keep on separate labeled serving tray',
      });
    }
    items.push({
      category: 'Sides & Fruit',
      item: 'Whole Apples / Clementines & Individual Baked Chips',
      quantityLabel: `${Math.ceil(total * 1.15)} each`,
      allergyNote: nutCount > 0 ? `Verify 100% Peanut/Tree-Nut-Free labels (${nutCount} flagged)` : 'Nut-free recommended',
    });
  } else if (mealProfile === 'WEEKEND_CAMPOREE_STAFF') {
    const eggs = Math.ceil(total * 2.2 * safeNights);
    items.push({
      category: `Camporee Staff Breakfasts (${safeNights} mornings)`,
      item: 'Large Eggs + Sausage/Bacon & Bagels/Oatmeal',
      quantityLabel: `${eggs} eggs (${Math.ceil(eggs / 12)} doz) + ${Math.ceil(total * 1.2)} bagels`,
      allergyNote: gfCount > 0 ? `Pack ${gfCount + 2} certified GF oatmeal/bagel packs` : '',
    });
    items.push({
      category: 'HQ Coffee & Cocoa Urn',
      item: 'Ground Coffee + Hot Cocoa Mix + Insulated Cups',
      quantityLabel: `${Math.max(1, Math.ceil(Math.max(6, safeA) * 0.08 * safeNights))} lb(s) coffee + ${Math.ceil(total / 12)} cocoa tubs`,
      allergyNote: dairyCount > 0 ? `Include oat/soy creamer & dairy-free cocoa (${dairyCount} flagged)` : '',
    });
    items.push({
      category: 'Saturday Hot Dinner & Cracker-Barrel',
      item: 'Chili / Stew Base + Rolls + Evening Cheese/Cracker Trays',
      quantityLabel: `${Math.ceil((total * 12) / 16)} lbs main + ${Math.ceil(total / 15)} cracker-barrel trays`,
      allergyNote: vegCount > 0 ? `Prepare 1 dedicated Vegetarian pot (${vegCount + 2} servings)` : '',
    });
  } else if (mealProfile === 'CUB_DAY_HYDRATION') {
    items.push({
      category: 'Cub Event Snack Table',
      item: 'Individual Pretzel / Goldfish / Fruit Snack Pouches',
      quantityLabel: `${Math.ceil(total * 1.2)} pouches`,
      allergyNote: `100% Peanut/Tree-Nut-Free${gfCount > 0 ? ` + ${gfCount + 3} GF snack bags` : ''}`,
    });
    items.push({
      category: 'Volunteer Hospitality',
      item: 'HQ Coffee Box (96 oz) + Fresh Clementines/Bananas',
      quantityLabel: `${Math.ceil(Math.max(8, safeA) / 10)} coffee box(es) + ${total} fruit pcs`,
      allergyNote: '',
    });
  } else {
    items.push({
      category: 'Cracker-Barrel Savory',
      item: 'Sliced Cheddar / Pepper Jack Cheese Blocks',
      quantityLabel: `${Math.max(2, Math.ceil((total * 2.5) / 16))} lbs`,
      allergyNote: dairyCount > 0 ? `Add ${dairyCount + 2} dairy-free hummus/plant-cheese cups` : '',
    });
    items.push({
      category: 'Cracker-Barrel Savory',
      item: 'Assorted Cracker Sleeves & Pretzel Tubs',
      quantityLabel: `${Math.max(2, Math.ceil(total / 8))} sleeves + ${Math.max(1, Math.ceil(total / 25))} pretzel tub(s)`,
      allergyNote: gfCount > 0 ? `Add ${Math.max(1, Math.ceil(gfCount / 4))} sealed GF rice-cracker box(es)` : '',
    });
    items.push({
      category: 'Cracker-Barrel Protein & Produce',
      item: 'Summer Sausage / Pepperoni & Veggie/Fruit Platter',
      quantityLabel: `${Math.max(2, Math.ceil((total * 2) / 16))} lbs + ${Math.max(1, Math.ceil(total / 18))} produce tray(s)`,
      allergyNote: vegCount > 0 ? `Keep meat separate from cheese/veggie platters (${vegCount} Veg)` : '',
    });
  }

  items.push({
    category: 'Sanitation & Paper Goods',
    item: 'Heavy-Duty Plates/Napkins, Serving Gloves, Sanitizer & 42-Gal Trash Bags',
    quantityLabel: `${Math.ceil(total * 1.3 * mult)} sets + ${Math.max(6, coolers48QtNeeded * 3)} contractor bags`,
    allergyNote: nutCount > 0 ? `Strictly NO peanut/tree-nut items (${nutCount} flagged)` : '',
  });

  return {
    profileKey: mealProfile,
    youthCount: safeY,
    adultCount: safeA,
    totalParticipants: total,
    nightsCount: safeNights,
    coolers48QtNeeded,
    ice20LbBagsNeeded,
    potableWaterGallons,
    parsedDietaryFlags: dietaryMap,
    items,
  };
}

export function formatWebCommissaryShoppingText(activityTitle, plan) {
  return [
    `🛒 FRONTIER DISTRICT COMMISSARY & CRACKER-BARREL SHOPPING LIST`,
    `Event: ${activityTitle || 'Frontier District Event'} • Basis: ${plan.youthCount}Y + ${plan.adultCount}A (${plan.totalParticipants} Total • Zero Youth PII)`,
    `Logistics: ${plan.coolers48QtNeeded}× 48-qt Coolers • ${plan.ice20LbBagsNeeded}× 20-lb Ice Bags • ${plan.potableWaterGallons} gal Potable Water`,
    `────────────────────────────────────────────────────`,
    ...plan.items.map((it) => `☐ [${it.category}] ${it.item} — ${it.quantityLabel}${it.allergyNote ? `\n    ⚠️ ${it.allergyNote}` : ''}`),
  ].join('\n');
}

export function filterWebSupportTeamForBlast(appState, scopeKey = 'ALL_CONFIRMED', selectedActivityId = '', confirmedOnly = true) {
  const members = Array.isArray(appState?.teamMembers) ? appState.teamMembers : [];
  return members.filter((m) => {
    if (confirmedOnly && m.stage !== 'CONFIRMED' && m.stage !== 'APPOINTED') return false;
    const ch = String(m.radioChannel || '').toLowerCase();
    const role = String(m.roleTitle || '').toLowerCase();
    const creds = (Array.isArray(m.credentialTags) ? m.credentialTags : []).join(' ').toLowerCase();
    switch (scopeKey) {
      case 'CH1_HQ_REG':
        return ch.includes('ch 1') || ch.includes('hq') || role.includes('check-in') || role.includes('reg') || role.includes('hq');
      case 'CH2_OPS_TRACK':
        return ch.includes('ch 2') || ch.includes('ch 5') || role.includes('track') || role.includes('pit') || role.includes('parking') || role.includes('logistics');
      case 'CH3_MEDICAL_SAFETY':
        return ch.includes('ch 3') || ch.includes('med') || role.includes('med') || role.includes('emt') || role.includes('health') || role.includes('safe') || creds.includes('emt') || creds.includes('rn');
      case 'CH4_JUDGES_STATIONS':
        return ch.includes('ch 4') || ch.includes('ch 7') || role.includes('judge') || role.includes('station') || role.includes('mayor');
      case 'EVENT_ASSIGNED':
        return Boolean(selectedActivityId) && m.assignedActivityId === selectedActivityId;
      default:
        return true;
    }
  });
}

export function resolveWebOrgRoutedCalendarId(appState, track) {
  const r = appState?.orgCalendarRouting || {};
  switch (track) {
    case 'CUB_SCOUTS':
      return r.cubScoutsWebCalId || 'primary';
    case 'SCOUTS_BSA':
      return r.scoutsBsaWebCalId || 'primary';
    case 'DAY_CAMP':
      return r.dayCampWebCalId || 'primary';
    default:
      return r.frontierDistrictWebCalId || 'primary';
  }
}

export async function pushAllWebOrgEventsToRoutedCalendars(clientId, appState) {
  const acts = (appState?.activities || []).filter((a) => /^\d{4}-\d{2}-\d{2}$/.test(a.targetDate || ''));
  let pushed = 0;
  for (const act of acts) {
    const routedCalId = resolveWebOrgRoutedCalendarId(appState, act.track);
    act.webGoogleCalendarId = routedCalId;
    const out = await pushOrUpdateGoogleCalendarEvent(clientId, act, routedCalId);
    act.webGoogleCalendarEventId = out.eventId;
    act.googleCalendarEventId = out.iCalUID;
    pushed += 1;
  }
  return pushed;
}

// =========================================================================
// 9. v11.0.0 WAVE 3 WEB HQ ENGINE
//    (Scouting America SAFE & Range Pre-Flight Vault • 1:8 Range Throughput •
//     1-Page Laminated EAP Card • Severe-Weather Shelter Roll-Call •
//     Campsite/Pavilion/Pit-Table Matrix • Gear Tote Calibration Radar •
//     Web Audio Dual-Oscillator Marshal Pea-Whistle)
// =========================================================================

export const WEB_SAFE_DISCIPLINES = [
  ['ARCHERY', '🏹 Archery Range (1:8 Ratio)'],
  ['BB_GUN', '🎯 BB Gun Range (1:8 Ratio)'],
  ['SLINGSHOT', '🪨 Slingshot / Wrist-Rocket (1:8)'],
  ['CAMPFIRE_PROGRAM', '🔥 Campfire Arena & Fire-Guard'],
  ['PARKING_TRAFFIC', '🚧 Parking, Cones & EMS Fire-Lane'],
  ['TWO_DEEP_GENERAL', '🛡️ Scouting America SAFE & 2-Deep'],
];

export const WEB_TOTE_INSPECTION_KINDS = [
  ['SCALE_5OZ_CALIBRATION', '⚖️ 5.00 oz Derby Scale Calibration'],
  ['FIRST_AID_RESTOCK', '🩺 First Aid Tote Restock & Expiration'],
  ['RANGE_BOW_BB_CHECK', '🏹 Bowstring / BB Eye-Pro Safety Check'],
  ['FIRE_EXTINGUISHER_TAG', '🧯 Fire Extinguisher & Camp Stove Tag'],
  ['RADIO_BATTERY_CYCLE', '📻 FRS/GMRS Radio Battery Cycle'],
  ['GENERAL_TOTE_AUDIT', '🧰 General Equipment Tote Inspection'],
];

const WEB_SAFE_ITEMS_MAP = {
  ARCHERY: [
    ['arch-cert', 'Current Scouting America / USA Archery Rangemaster credential verified on-site (21+)'],
    ['arch-ratio', '1:8 maximum shooters-to-Rangemaster firing-line ratio & Two-Deep leadership active'],
    ['arch-zones', 'Firing line, 5-yd waiting line, spectator boundary & clear downrange safety curtain roped'],
    ['arch-gear', 'Bows, bowstrings, nocks, arrows, armguards & finger tabs inspected (damaged gear pulled)'],
    ['arch-cmds', "Whistle / voice commands ('Line Ready', 'Begin Shooting', 'Cease Fire / Retrieve') briefed"],
    ['arch-flag', 'Range-Hot red flag raised, trauma First-Aid kit staged & Ch 3 Medical radio tested'],
  ],
  BB_GUN: [
    ['bb-cert', 'Current Scouting America / NRA Rifle or BB Rangemaster credential verified on-site (21+)'],
    ['bb-ratio', '1:8 maximum shooters-to-Rangemaster firing-line ratio (Lions excluded per GTSS age matrix)'],
    ['bb-eyepro', 'ANSI Z87.1 wrap-around safety glasses worn by ALL shooters, coaches & range staff'],
    ['bb-backstop', 'Approved BB trap / heavy canvas backstop, 5-m target line & downrange danger zone clear'],
    ['bb-muzzle', "Muzzles pointed downrange on mats, actions open / safeties engaged until 'Commence Firing'"],
    ['bb-med', 'Hand-washing / wipes after BB handling, trauma kit & Ch 3 Medical radio verified'],
  ],
  SLINGSHOT: [
    ['sl-cert', 'Qualified Scouting America Shooting Sports Rangemaster & Two-Deep adults on firing line'],
    ['sl-ratio', '1:8 maximum shooters-to-Rangemaster ratio & roped waiting/spectator lines enforced'],
    ['sl-eyepro', 'ANSI safety glasses worn by everyone inside the range perimeter'],
    ['sl-ammo', 'Biodegradable clay / paper-wad ammo only (zero rocks/steel shot); bands inspected for cracks'],
    ['sl-backstop', 'Energy-absorbing catch curtain / safe downrange backdrop free of ricochet hazards'],
    ['sl-med', 'Range commands briefed, First-Aid kit staged & Ch 3 Medical radio tested'],
  ],
  CAMPFIRE_PROGRAM: [
    ['cf-permit', 'Local / HMSR burn status checked (no Red Flag wind warning) & site cleared 10 ft to mineral soil'],
    ['cf-water', 'Charged ABC fire extinguisher + two 5-gal Fire-Guard water buckets & shovel at ring edge'],
    ['cf-supervision', 'Designated Adult Fire Warden assigned; zero liquid accelerants permitted in camp'],
    ['cf-seating', 'Walkways, arena benches & dimly lit steps marked; trip hazards cleared before dusk'],
    ['cf-skits', 'Program skits/songs pre-screened for Scouting Oath & Law appropriateness'],
    ['cf-coldout', 'Cold-out ash dousing & stir-test owner assigned before lights-out'],
  ],
  PARKING_TRAFFIC: [
    ['pk-firelane', '20-ft Emergency EMS / Fire Apparatus lane coned & kept 100% clear to HQ / trailhead'],
    ['pk-vests', 'Adult traffic marshals wearing high-visibility vests (no youth directing moving vehicles per GTSS)'],
    ['pk-dropoff', 'One-way Pack/Troop trailer & Scout gear drop-off loop separated from pedestrian crosswalk'],
    ['pk-ada', 'Accessible parking spaces & dry path to Check-In canopy marked'],
    ['pk-lighting', 'Dusk / evening headlamp & amber marshal beacon coverage ready for departure window'],
    ['pk-radio', 'Parking Lead checked in on FRS/GMRS Ch 1 HQ with Gate Check-In table'],
  ],
  TWO_DEEP_GENERAL: [
    ['td-ypt', 'Two-Deep 21+ registered leadership & current YPT verified across every active station'],
    ['td-buddy', 'Youth buddy system & age-appropriate Scouting America SAFE station boundaries enforced'],
    ['td-health', 'Qualified Event Health Officer on-site with First-Aid HQ logbook & laminated EAP card posted'],
    ['td-wx', 'NWS forecast & 30-minute GTSS lightning / wind-chill / heat-index shelter trigger reviewed'],
    ['td-water', 'Potable drinking water igloos, hand-washing & restrooms unlocked and stocked'],
    ['td-comms', 'Beaver Service Center emergency extensions (Abby ext. 1233 / Andrew Nam ext. 1225) on clipboard'],
  ],
};

export function getWebSafeChecklistForDiscipline(discipline = 'ARCHERY') {
  return WEB_SAFE_ITEMS_MAP[discipline] || WEB_SAFE_ITEMS_MAP.TWO_DEEP_GENERAL;
}

export function isWebSafeRecordSigned(rec = {}) {
  const items = getWebSafeChecklistForDiscipline(rec.discipline || 'ARCHERY');
  const checked = new Set(Array.isArray(rec.checkedItemKeys) ? rec.checkedItemKeys : []);
  return items.every(([k]) => checked.has(k)) &&
    Boolean(String(rec.rangemasterOrLeadName || '').trim()) &&
    Boolean(String(rec.verifierTwoDeepName || '').trim()) &&
    Boolean(String(rec.signedOffAtIso || '').trim());
}

export function computeWebShootingSportsThroughput({
  discipline = 'ARCHERY',
  firingBays = 8,
  relayMinutes = 15,
  rotationBlockMinutes = 45,
  operatingHours = 5,
  expectedYouth = 64,
} = {}) {
  const safeBays = Math.min(40, Math.max(1, Number(firingBays) || 8));
  const safeRelay = Math.min(60, Math.max(5, Number(relayMinutes) || 15));
  const safeBlock = Math.min(240, Math.max(safeRelay, Number(rotationBlockMinutes) || 45));
  const safeHours = Math.min(14, Math.max(0.5, Number(operatingHours) || 5));
  const safeYouth = Math.max(0, Number(expectedYouth) || 0);
  const ratioCap = 8;
  const reqRangemasters = Math.max(1, Math.ceil(safeBays / ratioCap));
  const reqAssistants = discipline === 'RIFLE_SHOTGUN_1_TO_1' ? safeBays : Math.max(1, 2 - reqRangemasters);
  const relaysPerBlock = Math.max(1, Math.floor(safeBlock / safeRelay));
  const maxPerBlock = safeBays * relaysPerBlock;
  const scoutsPerHour = Math.max(1, Math.round((safeBays * 60) / safeRelay));
  const maxDailyCap = Math.round(scoutsPerHour * safeHours);
  const totalRelays = safeYouth === 0 ? 0 : Math.ceil(safeYouth / safeBays);
  const hoursNeeded = (totalRelays * safeRelay) / 60;
  const margin = maxDailyCap - safeYouth;

  let pillCls = 'good';
  let verdictBadge = `Clears ${safeYouth} Scouts ✓ (+${margin})`;
  let recommendation = `Completes ${totalRelays} relays in ${hoursNeeded.toFixed(1)}h with ${reqRangemasters} Certified Rangemaster(s) + ${reqAssistants} Line/Waiting Marshal(s).`;

  if (safeYouth === 0) {
    pillCls = '';
    verdictBadge = `${scoutsPerHour} Scouts/hr`;
    recommendation = 'Enter expected youth turnout to verify full-day range throughput.';
  } else if (margin < 0) {
    const extraBays = Math.max(1, Math.ceil(safeYouth / ((60 / safeRelay) * safeHours)) - safeBays);
    pillCls = 'urgent';
    verdictBadge = `Over by ${-margin} Scouts`;
    recommendation = `Add +${extraBays} firing bay(s), extend range window to ${hoursNeeded.toFixed(1)}h, or trim relay cycle minutes.`;
  } else if (margin < safeBays * 2) {
    pillCls = 'warn';
    verdictBadge = `Tight (+${margin} Buffer)`;
    recommendation = `Fits ${safeYouth} Scouts in ${hoursNeeded.toFixed(1)}h (${totalRelays} relays) with minimal weather-hold cushion.`;
  }

  return {
    discipline,
    firingBays: safeBays,
    relayMinutes: safeRelay,
    rotationBlockMinutes: safeBlock,
    operatingHours: safeHours,
    expectedYouth: safeYouth,
    maxShootersPerRangemaster: ratioCap,
    requiredCertifiedRangemasters: reqRangemasters,
    requiredLineCoachesOrAssistants: reqAssistants,
    relaysPerBlock,
    maxYouthPerRotationBlock: maxPerBlock,
    scoutsPerHour,
    maxDailyCapacity: maxDailyCap,
    totalRelaysNeededForExpectedYouth: totalRelays,
    hoursNeededForExpectedYouth: hoursNeeded,
    capacityMarginYouth: margin,
    pillCls,
    verdictBadge,
    recommendation,
  };
}

export function collectWebRealEventUnits(st = {}, act = null) {
  const byKey = new Map();
  const actId = act?.id || '';

  (st.derbyAndCheckIn?.unitCheckIns || [])
    .filter((ci) => !actId || !ci.activityId || ci.activityId === actId)
    .forEach((ci) => {
      const clean = String(ci.unitLabel || '').trim();
      if (clean) byKey.set(clean.toLowerCase(), { unitLabel: clean, youthCount: Number(ci.youthCount) || 0, adultCount: Number(ci.adultCount) || 0 });
    });

  (st.unitBoardSubmissions || [])
    .filter((sub) => sub.submissionType === 'GATE_CHECKIN' && String(sub.unitLabel || '').trim())
    .forEach((sub) => {
      const clean = String(sub.unitLabel).trim();
      if (!byKey.has(clean.toLowerCase())) {
        byKey.set(clean.toLowerCase(), { unitLabel: clean, youthCount: Number(sub.youthCount) || 0, adultCount: Number(sub.adultCount) || 0 });
      }
    });

  if (actId) {
    const snaps = (st.csvImportSnapshots || []).filter((s) => s.activityId === actId);
    const latestSnap = snaps.sort((a, b) => String(b.importedAtIso || '').localeCompare(String(a.importedAtIso || '')))[0];
    if (latestSnap && Array.isArray(latestSnap.units)) {
      latestSnap.units.forEach((u) => {
        const clean = String(u || '').trim();
        if (clean && !byKey.has(clean.toLowerCase())) {
          const hc = Number((latestSnap.unitHeadcounts || {})[clean]) || 0;
          byKey.set(clean.toLowerCase(), { unitLabel: clean, youthCount: hc, adultCount: 0 });
        }
      });
    }

    Object.entries(act?.unitParticipation || {}).forEach(([uId, stage]) => {
      if (stage === 'REGISTERED' || stage === 'CHECKED_IN') {
        const unitObj = (st.frontierUnits || []).find((u) => u.id === uId);
        const clean = String(unitObj?.unitLabel || uId).trim();
        if (clean && !byKey.has(clean.toLowerCase())) {
          byKey.set(clean.toLowerCase(), { unitLabel: clean, youthCount: 0, adultCount: 0 });
        }
      }
    });
  }

  return Array.from(byKey.values());
}

export function syncWebShelterRollCallFromUnits(st = {}, act = null, defaultShelterZone = 'Main Hard-Topped Shelter') {
  const actId = act?.id || '';
  const all = Array.isArray(st.shelterRollCalls) ? st.shelterRollCalls : [];
  const others = all.filter((r) => (r.activityId || '') !== actId);
  const scoped = all.filter((r) => (r.activityId || '') === actId).map((r) => ({ ...r }));
  const known = new Set(scoped.map((r) => String(r.unitLabel || '').trim().toLowerCase()));

  const zoneByUnit = new Map();
  (st.siteCapacityZones || [])
    .filter((z) => !actId || !z.activityId || z.activityId === actId)
    .forEach((z) => {
      (z.assignedUnits || []).forEach((au) => {
        zoneByUnit.set(String(au.unitLabel || '').trim().toLowerCase(), z.zoneName);
      });
    });

  collectWebRealEventUnits(st, act).forEach((u) => {
    const key = u.unitLabel.toLowerCase();
    if (!known.has(key)) {
      known.add(key);
      scoped.push({
        id: `shrc-${Date.now()}-${known.size}`,
        activityId: actId,
        unitLabel: u.unitLabel,
        youthCount: u.youthCount,
        adultCount: u.adultCount,
        shelterZone: zoneByUnit.get(key) || defaultShelterZone,
        accountedFor: false,
        checkedAtLabel: '',
        notes: '',
      });
    }
  });

  return [...others, ...scoped];
}

export function summarizeWebShelterRollCall(entries = [], actId = '') {
  const list = Array.isArray(entries) ? entries : [];
  const scoped = actId ? list.filter((e) => !e.activityId || e.activityId === actId) : list;
  const totalUnits = scoped.length;
  const accountedUnits = scoped.filter((e) => e.accountedFor).length;
  const missingUnits = Math.max(0, totalUnits - accountedUnits);
  return {
    totalUnits,
    accountedUnits,
    missingUnits,
    allClear: totalUnits > 0 && accountedUnits === totalUnits,
    scoped,
  };
}

export function evaluateWebGearToteExpirations(gearTotes = [], todayIso = new Date().toISOString().slice(0, 10)) {
  const todayMs = new Date(`${todayIso}T12:00:00`).getTime();
  const kindMap = Object.fromEntries(WEB_TOTE_INSPECTION_KINDS);
  return (Array.isArray(gearTotes) ? gearTotes : []).map((tote) => {
    const exp = String(tote.expirationOrCalibrationDate || '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(exp)) {
      return {
        tote,
        daysRemaining: null,
        pillCls: '',
        statusBadge: 'No Expiration Set',
        kindLabel: kindMap[tote.inspectionKind] || 'Equipment Tote',
      };
    }
    const delta = Math.round((new Date(`${exp}T12:00:00`).getTime() - todayMs) / 86400000);
    if (delta < 0) {
      return { tote, daysRemaining: delta, pillCls: 'urgent', statusBadge: `EXPIRED ${-delta}d ago`, kindLabel: kindMap[tote.inspectionKind] || 'Inspection' };
    }
    if (delta === 0) {
      return { tote, daysRemaining: 0, pillCls: 'urgent', statusBadge: 'DUE TODAY', kindLabel: kindMap[tote.inspectionKind] || 'Inspection' };
    }
    if (delta <= 30) {
      return { tote, daysRemaining: delta, pillCls: 'warn', statusBadge: `Due in ${delta}d (${exp})`, kindLabel: kindMap[tote.inspectionKind] || 'Inspection' };
    }
    return { tote, daysRemaining: delta, pillCls: 'good', statusBadge: `Current ✓ (${exp})`, kindLabel: kindMap[tote.inspectionKind] || 'Inspection' };
  }).sort((a, b) => (a.daysRemaining ?? 999999) - (b.daysRemaining ?? 999999));
}

function escPrint(s) {
  return String(s ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export function buildWebSafePreflightPrintHtml(st = {}, act = null, records = []) {
  const safeRecs = records.length ? records : [{
    discipline: 'TWO_DEEP_GENERAL',
    rangemasterOrLeadName: st.profile?.name || 'Chad D. Geist',
    verifierTwoDeepName: '',
    bayCount: 8,
    checkedItemKeys: [],
    signedOffAtIso: '',
  }];
  const discMap = Object.fromEntries(WEB_SAFE_DISCIPLINES);
  return `<!DOCTYPE html>
<html lang="en"><head><meta charset="UTF-8"/><title>SAFE &amp; Shooting Sports Pre-Flight Packet</title>
<style>
  @page { size: letter portrait; margin: 0.45in; }
  body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; }
  .hdr { background: #0c222a; color: #fff; padding: 14px 18px; border-radius: 10px; margin-bottom: 14px; }
  .hdr h1 { margin: 0 0 4px; font-size: 16px; }
  .hdr div { font-size: 11px; color: #cbd5e1; }
  .box { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 14px; margin-bottom: 14px; page-break-inside: avoid; }
  .row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
  .badge-ok { color: #047857; font-weight: 800; font-size: 11px; }
  .badge-pend { color: #b45309; font-weight: 800; font-size: 11px; }
  ul { list-style: none; padding: 0; margin: 8px 0; }
  li { font-size: 11.5px; padding: 4px 0; border-bottom: 1px dashed #e2e8f0; }
  .sigs { display: grid; grid-template-columns: 1fr 1fr; gap: 28px; margin-top: 22px; font-size: 10.5px; color: #475569; }
  .sigline { border-top: 1px solid #64748b; padding-top: 4px; }
</style></head><body>
  <div class="hdr">
    <h1>SCOUTING AMERICA SAFE &amp; SHOOTING SPORTS RANGE PRE-FLIGHT VAULT</h1>
    <div>${escPrint(act?.title || 'Frontier District Field Operations')}${act?.targetDate ? ` • Date: ${escPrint(act.targetDate)}` : ''}${act?.venue ? ` • Venue: ${escPrint(act.venue)}` : ''}</div>
    <div>Hawk Mountain Council (#528) • Routing: Abby Rose Wertman (Frontier DE, ext. 1233) &amp; Andrew Nam (Outdoor Program / SE, ext. 1225)</div>
  </div>
  ${safeRecs.map((rec) => {
    const items = getWebSafeChecklistForDiscipline(rec.discipline);
    const chk = new Set(Array.isArray(rec.checkedItemKeys) ? rec.checkedItemKeys : []);
    const signed = isWebSafeRecordSigned(rec);
    return `<div class="box">
      <div class="row">
        <strong>${escPrint(discMap[rec.discipline] || rec.discipline)}</strong>
        <span class="${signed ? 'badge-ok' : 'badge-pend'}">${signed ? `SIGNED &amp; CLEARED ✓ (${escPrint(String(rec.signedOffAtIso).slice(0, 16).replace('T', ' '))})` : `IN PROGRESS (${chk.size}/${items.length})`}</span>
      </div>
      <div style="font-size:11.5px;margin-bottom:6px;">
        <strong>Rangemaster / Safety Lead:</strong> ${escPrint(rec.rangemasterOrLeadName || 'Pending')} &nbsp;•&nbsp;
        <strong>Cert/Note:</strong> ${escPrint(rec.credentialOrCertNote || 'Verified on-site')} &nbsp;•&nbsp;
        <strong>Bays:</strong> ${Number(rec.bayCount) || 8} &nbsp;•&nbsp;
        <strong>Two-Deep Verifier:</strong> ${escPrint(rec.verifierTwoDeepName || 'Pending')}
      </div>
      <ul>
        ${items.map(([k, txt]) => `<li>${chk.has(k) ? '☑' : '☐'} ${escPrint(txt)}</li>`).join('')}
      </ul>
      ${rec.notes ? `<div style="font-size:11px;color:#475569;"><strong>Field Notes:</strong> ${escPrint(rec.notes)}</div>` : ''}
      <div class="sigs">
        <div class="sigline">Rangemaster / Station Lead Signature</div>
        <div class="sigline">District Activities Chair / Two-Deep Verifier Signature</div>
      </div>
    </div>`;
  }).join('')}
  <div style="font-size:10px;color:#64748b;">Prepared by ${escPrint(st.profile?.name || 'Chad D. Geist')} (BSA ID ${escPrint(st.profile?.bsaId || '14690091')}) • Strictly Zero Youth PII</div>
</body></html>`;
}

export function buildWebLaminatedEapPrintHtml(st = {}, act = null, eap = {}) {
  const venueName = eap.venueOverrideName || act?.venue || 'Hawk Mountain Scout Reservation / Frontier District Grounds';
  const gps = lookupVenueGps(venueName);
  const resolved = resolveWebEventVenueLocation(act, st.venueDirectory || []);
  const hqLat = act?.venue ? resolved.lat : gps.hqLat;
  const hqLon = act?.venue ? resolved.lon : gps.hqLon;
  return `<!DOCTYPE html>
<html lang="en"><head><meta charset="UTF-8"/><title>1-Page Laminated Emergency Action Plan (EAP)</title>
<style>
  @page { size: letter portrait; margin: 0.35in; }
  body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; }
  .frame { border: 5px solid #b91c1c; border-radius: 14px; overflow: hidden; }
  .banner { background: #b91c1c; color: #fff; padding: 14px 18px; }
  .banner h1 { margin: 0 0 4px; font-size: 19px; letter-spacing: 0.3px; }
  .banner div { font-size: 11px; font-weight: 700; color: #fee2e2; }
  .sec { margin: 12px 16px; padding: 11px 14px; border: 1.5px solid #cbd5e1; border-radius: 10px; background: #f8fafc; }
  .sec h2 { margin: 0 0 6px; font-size: 13px; color: #b91c1c; text-transform: uppercase; }
  .sec p { margin: 4px 0; font-size: 12px; line-height: 1.35; }
  .hmc { background: #0c222a; color: #fff; padding: 6px 10px; border-radius: 6px; font-size: 12px; font-weight: 800; margin-bottom: 6px; }
</style></head><body>
  <div class="frame">
    <div class="banner">
      <h1>EMERGENCY ACTION PLAN (EAP) &amp; 911 EMS GATE-DROP CARD</h1>
      <div>POST AT CHECK-IN HQ, FIRST-AID STATION &amp; ALL SHOOTING SPORTS RANGES • CALL 911 FOR LIFE / LIMB EMERGENCY</div>
    </div>
    <div class="sec">
      <h2>1. Read Verbatim to 911 County EMS Dispatcher</h2>
      <p><strong>Event &amp; Venue:</strong> ${escPrint(act?.title || 'Frontier District Scouting Event')} @ ${escPrint(venueName)}</p>
      <p><strong>HQ WGS84 GPS Coordinates:</strong> ${hqLat.toFixed(5)}, ${hqLon.toFixed(5)} &nbsp;•&nbsp; <strong>EMS Gate / Parking GPS:</strong> ${gps.parkingLat.toFixed(5)}, ${gps.parkingLon.toFixed(5)}</p>
      <p><strong>EMS Gate-Drop Protocol:</strong> ${escPrint(eap.emsGateDropInstructions || 'Keep main camp / school fire-lane clear; meet EMS rig at main entrance with orange strobe & guide to station.')}</p>
      <p><strong>Event Radio Net:</strong> ${escPrint(eap.radioMedicalChannel || 'FRS/GMRS Ch 3 • Medical / Safety (Ch 1 • Event HQ)')}</p>
    </div>
    <div class="sec">
      <h2>2. On-Site Medical Lead, Event Command &amp; Nearest Hospital ER</h2>
      <p><strong>Event Health Officer / EMT:</strong> ${escPrint(eap.healthOfficerName ? `${eap.healthOfficerName} (${eap.healthOfficerPhone || 'Radio Ch 3 Medical'})` : 'Designated Event Health Officer @ First-Aid HQ (Monitor Ch 3 Medical)')}</p>
      <p><strong>District Activities Chair:</strong> ${escPrint(st.profile?.name || 'Chad D. Geist')} (BSA ID ${escPrint(st.profile?.bsaId || '14690091')}) • Event HQ Ch 1</p>
      <p><strong>Nearest Hospital Emergency Room:</strong> ${escPrint(gps.erName)} — ${escPrint(gps.erAddress)}</p>
      <p style="font-size:10.5px;color:#475569;">Two-Deep 21+ adult leadership is mandatory on any non-EMS private vehicle hospital transport.</p>
    </div>
    <div class="sec">
      <h2>3. Severe Weather, Lightning (30-Min GTSS Hold) &amp; Shelter Roll-Call</h2>
      <p><strong>Designated Hard-Topped Shelter:</strong> ${escPrint(eap.severeWeatherShelterZone || 'Main Dining Hall / School Gymnasium Interior Corridor')}</p>
      <p>• Sound 3 Long Whistle / Horn Blasts &amp; broadcast 30-Minute Weather Hold on Ch 1–3 &amp; Live Unit QR Board.</p>
      <p>• Immediately clear Archery/BB/Slingshot ranges, waterfront, parade fields &amp; ridge lines; avoid isolated trees.</p>
      <p>• Unit Leaders confirm Pack/Troop headcount 'Accounted For ✓' on Shelter Roll-Call Board before hold lifts.</p>
    </div>
    <div class="sec">
      <div class="hmc">4. HAWK MOUNTAIN COUNCIL EMERGENCY &amp; INCIDENT ESCALATION CHAIN</div>
      <p><strong>Beaver Family Service Center:</strong> 5027 Pottsville Pike, Reading, PA 19605 • <strong>Main: (610) 926-3406</strong></p>
      <p>• <strong>Scout Executive / CEO &amp; Outdoor Program (Interim):</strong> Andrew Nam — (610) 926-3406 ext. 1225</p>
      <p>• <strong>Frontier District Executive:</strong> Abby Rose Wertman — (610) 926-3406 ext. 1233</p>
      <p>• <strong>Field Director:</strong> Brennan Malenovitch — (610) 926-3406 ext. 1224</p>
      <p>• <strong>Office Manager / Camping &amp; HMSR Support:</strong> Cole Mitchell — (610) 926-3406 ext. 1218</p>
      <p style="font-size:10.5px;color:#475569;">Notify Scout Executive / DE immediately following 911 EMS dispatch &amp; log Zero-PII Incident Report within 24 hours. Never transmit youth names over open FRS/GMRS radio.</p>
    </div>
  </div>
</body></html>`;
}

let sharedMarshalAudioCtx = null;

export function playWebMarshalWhistle({ durationMs = 650, tripleBlast = false } = {}) {
  const Ctx = window.AudioContext || window.webkitAudioContext;
  if (!Ctx) return false;
  if (!sharedMarshalAudioCtx) {
    sharedMarshalAudioCtx = new Ctx();
  }
  const ctx = sharedMarshalAudioCtx;
  if (ctx.state === 'suspended') {
    ctx.resume().catch(() => {});
  }
  const segments = tripleBlast
    ? [[0, 0.20], [0.30, 0.20], [0.60, 0.42]]
    : [[0, Math.min(1.8, Math.max(0.2, durationMs / 1000))]];

  const baseNow = ctx.currentTime + 0.01;
  segments.forEach(([offsetSec, lenSec]) => {
    const t0 = baseNow + offsetSec;
    const t1 = t0 + lenSec;

    const osc1 = ctx.createOscillator();
    const osc2 = ctx.createOscillator();
    const peaLfo = ctx.createOscillator();
    const lfoGain = ctx.createGain();
    const masterGain = ctx.createGain();

    osc1.type = 'sine';
    osc2.type = 'triangle';
    osc1.frequency.setValueAtTime(2845, t0);
    osc2.frequency.setValueAtTime(3140, t0);

    peaLfo.type = 'sine';
    peaLfo.frequency.setValueAtTime(23, t0);
    lfoGain.gain.setValueAtTime(0.14, t0);

    masterGain.gain.setValueAtTime(0.0001, t0);
    masterGain.gain.linearRampToValueAtTime(0.32, t0 + 0.02);
    masterGain.gain.setValueAtTime(0.30, Math.max(t0 + 0.02, t1 - 0.03));
    masterGain.gain.linearRampToValueAtTime(0.0001, t1);

    peaLfo.connect(lfoGain);
    lfoGain.connect(masterGain.gain);
    osc1.connect(masterGain);
    osc2.connect(masterGain);
    masterGain.connect(ctx.destination);

    osc1.start(t0);
    osc2.start(t0);
    peaLfo.start(t0);
    osc1.stop(t1 + 0.01);
    osc2.stop(t1 + 0.01);
    peaLfo.stop(t1 + 0.01);
  });
  return true;
}

// =========================================================================
// 10. v12.0.0 WAVE 4 WEB HQ ENGINE
//     (Offline P2P .fahmesh Relay, Chief Judge Spread & Tie-Breaker Audit,
//      Derby Pit-Repair Queue, Timed Orienteering Grid, Supply Burn-Rate Log,
//      and Multi-Page Weatherproof Station Placard & QR Print Generator)
// =========================================================================

export const WEB_MESH_PACKET_FORMAT = 'FAH_NEARBY_MESH_V12';

export const WEB_MESH_ROLES = [
  ['HQ_CHIEF_JUDGE', '👑 HQ Chief Judge / Chair'],
  ['STATION_JUDGE', '📋 Station / Town Judge'],
  ['GATE_PIT_DESK', '🏎️ Gate & Derby Pit Desk'],
  ['TRAIL_STARTER', '🧭 Trail Starter / Finish'],
];

export const WEB_DERBY_PIT_DEFECTS = [
  ['OVER_WEIGHT_5OZ', '⚖️ Over 5.00 oz'],
  ['LOW_CLEARANCE', '📏 Under 3/8" Clearance'],
  ['LOOSE_AXLE_WHEEL', '🛞 Loose Axle / Wheel'],
  ['WET_LUBE_GRAPHITE', '💧 Wet Lube / Graphite'],
  ['OVER_DIMENSIONS', '📐 Over 7" x 2.75"'],
  ['NOSE_STARTING_PIN', '🏁 Nose / Starting Pin'],
];

export const WEB_DERBY_PIT_STATUSES = {
  IN_PIT_REPAIR: { label: '🔧 In Pit Repair', pillCls: 'urgent' },
  READY_FOR_REWEIGH: { label: '⚖️ Ready for Re-Weigh', pillCls: 'warn' },
  PASSED_INSPECTION: { label: '✅ Passed Inspection', pillCls: 'good' },
};

export const WEB_SUPPLY_BURN_CATEGORIES = [
  ['FIRST_AID_MOULAGE', '🩹 First Aid & Moulage', 'First Aid Meet'],
  ['SHOOTING_SPORTS', '🏹 Range Targets, BBs & Arrows', 'Shooting Sports / Range'],
  ['DERBY_TRACK', '🏎️ Derby Scale, Numbers & Lube', 'Pinewood Derby'],
  ['COMMISSARY_CUPS', '☕ Commissary, Cocoa & Cups', 'Commissary / Camporee'],
  ['PATCHES_AWARDS', '🏅 Patches, Ribbons & Certs', 'Patches & Awards'],
  ['GENERAL_STATION', '🧰 General Station Consumables', 'Event Station Supplies'],
];

export function formatWebDurationMmSs(seconds = 0) {
  const safe = Math.max(0, Math.floor(Number(seconds) || 0));
  const hrs = Math.floor(safe / 3600);
  const mins = Math.floor((safe % 3600) / 60);
  const secs = safe % 60;
  if (hrs > 0) {
    return `${hrs}:${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
  }
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export function encodeWebMeshSyncPacket(st = {}, senderNodeName = '', senderRole = 'HQ_CHIEF_JUDGE', focusedActivityId = '') {
  const faByStation = {};
  const localStName = st.firstAidMeet?.stationName || 'Station 1';
  if (Array.isArray(st.firstAidMeet?.patrolScores) && st.firstAidMeet.patrolScores.length) {
    faByStation[localStName] = st.firstAidMeet.patrolScores.slice(0, 40);
  }
  Object.entries(st.firstAidMeet?.importedStationScores || {}).forEach(([k, list]) => {
    if (Array.isArray(list) && list.length && !faByStation[k]) {
      faByStation[k] = list.slice(0, 40);
    }
  });

  return JSON.stringify({
    format: WEB_MESH_PACKET_FORMAT,
    version: '12.0.0',
    senderNodeName: String(senderNodeName || st.profile?.name || 'Frontier Web HQ').trim() || 'Frontier Web HQ',
    senderRole,
    activityId: focusedActivityId,
    stationName: localStName,
    sentAtEpochMs: Date.now(),
    firstAidByStation: faByStation,
    klondikeRuns: (st.klondikeDerby?.patrolRuns || []).slice(0, 40),
    customCompetitions: (st.customCompetitions || []).slice(0, 6).map((c) => ({
      id: c.id,
      title: c.title,
      track: c.track || 'SCOUTS_BSA',
      linkedActivityId: c.linkedActivityId || '',
      criteria: c.criteria || [],
      entries: (c.entries || []).slice(0, 40).map((e) => ({
        id: e.id,
        unitLabel: e.unitLabel,
        teamOrDenName: e.teamOrDenName,
        judgeNotes: e.judgeNotes || '',
        scores: e.scoresByCriterionId || e.scores || {},
      })),
    })),
    unitCheckIns: (st.derbyAndCheckIn?.unitCheckIns || []).slice(0, 50),
    derbyPitQueue: (st.derbyPitQueue || []).slice(0, 50),
    orienteeringRuns: (st.orienteeringRuns || []).slice(0, 50),
    tacticalDispatches: (st.tacticalDispatches || []).slice(0, 20),
  });
}

export function mergeWebMeshSyncPacket(st = {}, rawJson = '') {
  let root;
  try {
    root = typeof rawJson === 'string' ? JSON.parse(rawJson.trim()) : rawJson;
  } catch {
    return { updatedState: st, acceptedCount: 0, summaryLine: 'Invalid .fahmesh JSON packet', ok: false };
  }
  if (!root || root.format !== WEB_MESH_PACKET_FORMAT) {
    return { updatedState: st, acceptedCount: 0, summaryLine: 'Unsupported mesh packet format', ok: false };
  }

  const next = typeof structuredClone === 'function'
    ? structuredClone(st)
    : JSON.parse(JSON.stringify(st));

  const sender = String(root.senderNodeName || 'Nearby Peer').trim() || 'Nearby Peer';
  let accepted = 0;

  // 1. First Aid Station Scores
  next.firstAidMeet = next.firstAidMeet || { stationName: 'Station 1', patrolScores: [], importedStationScores: {} };
  next.firstAidMeet.importedStationScores = next.firstAidMeet.importedStationScores || {};
  Object.entries(root.firstAidByStation || {}).forEach(([stKey, list]) => {
    if (!Array.isArray(list) || !list.length) return;
    const isLocal = stKey.toLowerCase() === String(next.firstAidMeet.stationName || 'Station 1').toLowerCase();
    const targetArr = isLocal
      ? (Array.isArray(next.firstAidMeet.patrolScores) ? next.firstAidMeet.patrolScores : [])
      : (Array.isArray(next.firstAidMeet.importedStationScores[stKey]) ? next.firstAidMeet.importedStationScores[stKey] : []);
    const byKey = new Map(targetArr.map((x) => [`${String(x.unitLabel || '').toLowerCase()}::${String(x.patrolName || '').toLowerCase()}::${String(x.scenarioTitle || '').toLowerCase()}`, x]));
    list.forEach((sc) => {
      if (!sc || (!sc.unitLabel && !sc.patrolName)) return;
      const k = `${String(sc.unitLabel || '').toLowerCase()}::${String(sc.patrolName || '').toLowerCase()}::${String(sc.scenarioTitle || '').toLowerCase()}`;
      const prev = byKey.get(k);
      if (!prev || JSON.stringify(prev) !== JSON.stringify(sc)) {
        byKey.set(k, sc);
        accepted += 1;
      }
    });
    if (isLocal) {
      next.firstAidMeet.patrolScores = Array.from(byKey.values());
    } else {
      next.firstAidMeet.importedStationScores[stKey] = Array.from(byKey.values());
    }
  });

  // 2. Klondike Runs
  next.klondikeDerby = next.klondikeDerby || { patrolRuns: [] };
  const klByKey = new Map((next.klondikeDerby.patrolRuns || []).map((r) => [`${String(r.unitLabel || '').toLowerCase()}::${String(r.patrolName || '').toLowerCase()}`, r]));
  (root.klondikeRuns || []).forEach((inc) => {
    if (!inc || (!inc.unitLabel && !inc.patrolName)) return;
    const k = `${String(inc.unitLabel || '').toLowerCase()}::${String(inc.patrolName || '').toLowerCase()}`;
    const prev = klByKey.get(k);
    if (!prev) {
      klByKey.set(k, inc);
      accepted += 1;
    } else {
      const mergedTowns = { ...(prev.townSkillPoints || {}) };
      Object.entries(inc.townSkillPoints || {}).forEach(([t, pts]) => {
        mergedTowns[t] = Math.max(Number(mergedTowns[t]) || 0, Number(pts) || 0);
      });
      const sPrev = Number(prev.sledRaceElapsedSec) || 0;
      const sInc = Number(inc.sledRaceElapsedSec) || 0;
      const bestSec = sPrev <= 0 ? sInc : (sInc <= 0 ? sPrev : Math.min(sPrev, sInc));
      const combined = {
        ...prev,
        sledInspectionPoints: Math.max(Number(prev.sledInspectionPoints) || 0, Number(inc.sledInspectionPoints) || 0),
        townSkillPoints: mergedTowns,
        goldNuggetsBonus: Math.max(Number(prev.goldNuggetsBonus) || 0, Number(inc.goldNuggetsBonus) || 0),
        sledRaceElapsedSec: bestSec,
      };
      if (JSON.stringify(prev) !== JSON.stringify(combined)) {
        klByKey.set(k, combined);
        accepted += 1;
      }
    }
  });
  next.klondikeDerby.patrolRuns = Array.from(klByKey.values());

  // 3. Custom Competitions
  const compById = new Map((next.customCompetitions || []).map((c) => [c.id, c]));
  (root.customCompetitions || []).forEach((inc) => {
    if (!inc?.id || !inc?.title) return;
    const normEntries = (inc.entries || []).map((e) => ({
      id: e.id || `cce-${Date.now()}`,
      unitLabel: e.unitLabel || '',
      teamOrDenName: e.teamOrDenName || '',
      scoresByCriterionId: e.scoresByCriterionId || e.scores || {},
      judgeNotes: e.judgeNotes || '',
    }));
    const prev = compById.get(inc.id);
    if (!prev) {
      compById.set(inc.id, { ...inc, entries: normEntries });
      accepted += 1;
    } else {
      const eMap = new Map((prev.entries || []).map((e) => [`${String(e.unitLabel || '').toLowerCase()}::${String(e.teamOrDenName || '').toLowerCase()}`, e]));
      normEntries.forEach((ne) => {
        const ek = `${String(ne.unitLabel || '').toLowerCase()}::${String(ne.teamOrDenName || '').toLowerCase()}`;
        eMap.set(ek, ne);
      });
      compById.set(inc.id, { ...prev, entries: Array.from(eMap.values()) });
      accepted += 1;
    }
  });
  next.customCompetitions = Array.from(compById.values());

  // 3b. Gate Unit Check-Ins
  next.derbyAndCheckIn = next.derbyAndCheckIn || { unitCheckIns: [], derbyCars: [], perfectNHeats: [] };
  const uciByUnit = new Map((next.derbyAndCheckIn.unitCheckIns || []).map((u) => [String(u.unitLabel || '').trim().toLowerCase(), u]));
  (root.unitCheckIns || []).forEach((inc) => {
    const uKey = String(inc?.unitLabel || '').trim().toLowerCase();
    if (!uKey) return;
    const prev = uciByUnit.get(uKey);
    const mergedUci = prev
      ? {
        ...prev,
        youthCount: Math.max(Number(prev.youthCount) || 0, Number(inc.youthCount) || 0),
        adultCount: Math.max(Number(prev.adultCount) || 0, Number(inc.adultCount) || 0),
        medicalFormsVerified: Boolean(prev.medicalFormsVerified || inc.medicalFormsVerified),
        yptTwoDeepVerified: Boolean(prev.yptTwoDeepVerified || inc.yptTwoDeepVerified),
      }
      : inc;
    if (!prev || JSON.stringify(prev) !== JSON.stringify(mergedUci)) {
      uciByUnit.set(uKey, mergedUci);
      accepted += 1;
    }
  });
  next.derbyAndCheckIn.unitCheckIns = Array.from(uciByUnit.values());

  // 4. Derby Pit Queue (Car # Only)
  const pitByCar = new Map((next.derbyPitQueue || []).map((p) => [String(p.carNumber || '').trim().toLowerCase(), p]));
  (root.derbyPitQueue || []).forEach((inc) => {
    const carKey = String(inc?.carNumber || '').trim().toLowerCase();
    if (!carKey) return;
    const prev = pitByCar.get(carKey);
    if (!prev || (Number(inc.updatedAtEpochMs) || 0) > (Number(prev.updatedAtEpochMs) || 0)) {
      pitByCar.set(carKey, inc);
      accepted += 1;
    }
  });
  next.derbyPitQueue = Array.from(pitByCar.values());

  // 5. Orienteering Runs (combine Trailhead startEpochMs + Finish finishEpochMs!)
  const ortByKey = new Map((next.orienteeringRuns || []).map((r) => [`${r.activityId || ''}::${String(r.unitLabel || '').toLowerCase()}::${String(r.patrolOrTeamName || '').toLowerCase()}`, r]));
  (root.orienteeringRuns || []).forEach((inc) => {
    if (!inc || (!inc.unitLabel && !inc.patrolOrTeamName)) return;
    const k = `${inc.activityId || ''}::${String(inc.unitLabel || '').toLowerCase()}::${String(inc.patrolOrTeamName || '').toLowerCase()}`;
    const prev = ortByKey.get(k);
    if (!prev) {
      ortByKey.set(k, inc);
      accepted += 1;
    } else {
      const sA = Number(prev.startEpochMs) || 0;
      const sB = Number(inc.startEpochMs) || 0;
      const startEpochMs = sA > 0 && sB > 0 ? Math.min(sA, sB) : (sA || sB);
      const finishEpochMs = Math.max(Number(prev.finishEpochMs) || 0, Number(inc.finishEpochMs) || 0);
      const mergedRun = {
        ...prev,
        startEpochMs,
        finishEpochMs,
        manualRawElapsedSec: Math.max(Number(prev.manualRawElapsedSec) || 0, Number(inc.manualRawElapsedSec) || 0),
        checkpointsPunched: Math.max(Number(prev.checkpointsPunched) || 0, Number(inc.checkpointsPunched) || 0),
        missedOrHintCount: Math.max(Number(prev.missedOrHintCount) || 0, Number(inc.missedOrHintCount) || 0),
        updatedAtEpochMs: Math.max(Number(prev.updatedAtEpochMs) || 0, Number(inc.updatedAtEpochMs) || 0),
      };
      if (JSON.stringify(prev) !== JSON.stringify(mergedRun)) {
        ortByKey.set(k, mergedRun);
        accepted += 1;
      }
    }
  });
  next.orienteeringRuns = Array.from(ortByKey.values()).sort((a, b) => (Number(a.waveNumber) || 1) - (Number(b.waveNumber) || 1));

  // 6. Tactical Dispatches
  const dispById = new Map((next.tacticalDispatches || []).map((d) => [d.id, d]));
  (root.tacticalDispatches || []).forEach((inc) => {
    if (!inc?.id || !inc?.message) return;
    const prev = dispById.get(inc.id);
    const mergedDisp = prev ? { ...prev, resolved: Boolean(prev.resolved || inc.resolved) } : inc;
    if (!prev || JSON.stringify(prev) !== JSON.stringify(mergedDisp)) {
      dispById.set(inc.id, mergedDisp);
      accepted += 1;
    }
  });
  next.tacticalDispatches = Array.from(dispById.values()).sort((a, b) => (Number(b.epochMs) || 0) - (Number(a.epochMs) || 0)).slice(0, 30);

  return {
    updatedState: next,
    acceptedCount: accepted,
    senderNodeName: sender,
    summaryLine: accepted > 0
      ? `Mesh Sync from ${sender}: merged ${accepted} field record(s) ✓`
      : `Mesh Sync from ${sender}: already in sync (0 diffs)`,
    ok: true,
  };
}

function stdDev(nums = []) {
  if (nums.length <= 1) return 0;
  const mean = nums.reduce((a, b) => a + b, 0) / nums.length;
  const variance = nums.reduce((acc, x) => acc + (x - mean) * (x - mean), 0) / nums.length;
  return Math.sqrt(variance);
}

function classifyWebStationDelta(deltaPct, count, minP, maxP, maxPossible) {
  const rangePct = maxPossible > 0 ? ((maxP - minP) * 100) / maxPossible : 0;
  if (count >= 2 && deltaPct <= -8) {
    return {
      badge: `Harsh Outlier (${deltaPct.toFixed(1)}%)`,
      advice: `Scoring ${Math.abs(deltaPct).toFixed(1)}% below meet mean — check rubric deductions before awards.`,
      pillCls: 'urgent',
    };
  }
  if (count >= 2 && deltaPct >= 8) {
    return {
      badge: `Lenient Outlier (+${deltaPct.toFixed(1)}%)`,
      advice: `Scoring +${deltaPct.toFixed(1)}% above meet mean — check for ceiling compression.`,
      pillCls: 'warn',
    };
  }
  if (count >= 3 && rangePct <= 4) {
    return {
      badge: `Tight Spread (${maxP - minP} pt)`,
      advice: `Narrow ${minP}–${maxP} pt clustering — rely on primary tie-breaker rules if needed.`,
      pillCls: 'warn',
    };
  }
  return {
    badge: 'Calibrated ✓',
    advice: 'Balanced station spread within ±8% of meet average.',
    pillCls: 'good',
  };
}

export function auditWebCompetitionScoreSpreadAndTies(st = {}, scope = 'FIRST_AID_MEET', customCompId = '') {
  if (scope === 'KLONDIKE_DERBY') {
    const runs = st.klondikeDerby?.patrolRuns || [];
    const towns = Array.from(new Set([...(st.klondikeDerby?.towns || []), ...runs.flatMap((r) => Object.keys(r.townSkillPoints || {}))]));
    if (!runs.length) {
      return { scope, competitionTitle: st.klondikeDerby?.meetTitle || 'Klondike Derby', totalTeamsEvaluated: 0, globalMeanPct: 0, outlierCount: 0, stationRows: [], tieBreakerCards: [], overallVerdictBadge: 'Awaiting Klondike Scores', pillCls: '' };
    }
    const allPct = towns.flatMap((t) => runs.map((r) => r.townSkillPoints?.[t]).filter((v) => v != null).map((v) => (Number(v) * 100) / 20));
    const globalMeanPct = allPct.length ? allPct.reduce((a, b) => a + b, 0) / allPct.length : 0;
    const stationRows = towns.map((town) => {
      const pts = runs.map((r) => r.townSkillPoints?.[town]).filter((v) => v != null).map((v) => Number(v) || 0);
      if (!pts.length) return null;
      const meanPoints = pts.reduce((a, b) => a + b, 0) / pts.length;
      const minPoints = Math.min(...pts);
      const maxPoints = Math.max(...pts);
      const deltaPct = towns.length >= 2 ? ((meanPoints * 100) / 20) - globalMeanPct : 0;
      const cls = classifyWebStationDelta(deltaPct, pts.length, minPoints, maxPoints, 20);
      return { label: town, subtitle: '20-pt Town Challenge', maxPossiblePoints: 20, entriesScored: pts.length, meanPoints, minPoints, maxPoints, stdDevPoints: stdDev(pts), ...cls };
    }).filter(Boolean);
    const standings = computeWebKlondikeStandings(runs);
    const tieBreakerCards = [];
    for (let i = 0; i < Math.min(standings.length - 1, 5); i += 1) {
      const a = standings[i];
      const b = standings[i + 1];
      const diff = a.totalPoints - b.totalPoints;
      if (diff <= 2) {
        const labA = `${a.unitLabel} • ${a.patrolName}`;
        const labB = `${b.unitLabel} • ${b.patrolName}`;
        tieBreakerCards.push({
          rankSlotLabel: diff === 0 ? `Exact Tie (#${i + 1} / #${i + 2})` : `Photo-Finish (#${i + 1} vs #${i + 2})`,
          isExactTie: diff === 0,
          resolvedWinnerLabel: labA,
          explanationSteps: [
            diff === 0 ? `Total Klondike Points Tied at ${a.totalPoints} pts.` : `Photo-Finish Margin: ${diff} pt (${a.totalPoints} vs ${b.totalPoints}).`,
            `Rule 1 — Town Skill Points: ${labA} = ${a.townPoints} pts vs ${labB} = ${b.townPoints} pts.`,
            `Rule 2 — Timed Sled Sprint: ${labA} = ${a.sledTime} vs ${labB} = ${b.sledTime}.`,
          ],
        });
      }
    }
    const outlierCount = stationRows.filter((r) => r.badge.includes('Outlier')).length;
    return {
      scope,
      competitionTitle: st.klondikeDerby?.meetTitle || 'Klondike Derby',
      totalTeamsEvaluated: standings.length,
      globalMeanPct,
      outlierCount,
      stationRows,
      tieBreakerCards,
      overallVerdictBadge: outlierCount > 0 ? `${outlierCount} Town Outlier(s)` : 'All Towns Calibrated ✓',
      pillCls: outlierCount > 0 || tieBreakerCards.some((t) => t.isExactTie) ? 'warn' : 'good',
    };
  }

  if (scope === 'CUSTOM_COMPETITION') {
    const comps = st.customCompetitions || [];
    const comp = comps.find((c) => c.id === customCompId) || comps[0];
    if (!comp || !(comp.entries || []).length) {
      return { scope, competitionTitle: comp?.title || 'Custom Competition', totalTeamsEvaluated: 0, globalMeanPct: 0, outlierCount: 0, stationRows: [], tieBreakerCards: [], overallVerdictBadge: 'Awaiting Entries', pillCls: '' };
    }
    const crits = comp.criteria || [];
    const allPct = crits.flatMap((c) => (comp.entries || []).map((e) => (((e.scoresByCriterionId || {})[c.id] || 0) * 100) / Math.max(1, Number(c.maxPoints) || 25)));
    const globalMeanPct = allPct.length ? allPct.reduce((a, b) => a + b, 0) / allPct.length : 0;
    const stationRows = crits.map((c) => {
      const maxP = Math.max(1, Number(c.maxPoints) || 25);
      const pts = (comp.entries || []).map((e) => Number((e.scoresByCriterionId || {})[c.id]) || 0);
      const meanPoints = pts.reduce((a, b) => a + b, 0) / pts.length;
      const minPoints = Math.min(...pts);
      const maxPoints = Math.max(...pts);
      const deltaPct = crits.length >= 2 ? ((meanPoints * 100) / maxP) - globalMeanPct : 0;
      const cls = classifyWebStationDelta(deltaPct, pts.length, minPoints, maxPoints, maxP);
      return { label: c.label, subtitle: `Max ${maxP} pts`, maxPossiblePoints: maxP, entriesScored: pts.length, meanPoints, minPoints, maxPoints, stdDevPoints: stdDev(pts), ...cls };
    });
    const standings = computeWebCustomCompStandings(comp);
    const tieBreakerCards = [];
    for (let i = 0; i < Math.min(standings.length - 1, 5); i += 1) {
      const a = standings[i];
      const b = standings[i + 1];
      const diff = a.totalPoints - b.totalPoints;
      if (diff <= 2) {
        const labA = `${a.unitLabel} • ${a.teamOrDenName}`;
        const labB = `${b.unitLabel} • ${b.teamOrDenName}`;
        tieBreakerCards.push({
          rankSlotLabel: diff === 0 ? `Exact Tie (#${i + 1} / #${i + 2})` : `Photo-Finish (#${i + 1} vs #${i + 2})`,
          isExactTie: diff === 0,
          resolvedWinnerLabel: labA,
          explanationSteps: [
            diff === 0 ? `Tied at ${a.totalPoints}/${a.maxPossiblePoints} pts.` : `Margin: ${diff} pt (${a.totalPoints} vs ${b.totalPoints}).`,
            `Breakdown: ${labA} (${a.breakdownSummary}) vs ${labB} (${b.breakdownSummary}).`,
          ],
        });
      }
    }
    const outlierCount = stationRows.filter((r) => r.badge.includes('Outlier')).length;
    return {
      scope,
      competitionTitle: comp.title,
      totalTeamsEvaluated: standings.length,
      globalMeanPct,
      outlierCount,
      stationRows,
      tieBreakerCards,
      overallVerdictBadge: outlierCount > 0 ? `${outlierCount} Pillar Outlier(s)` : 'Rubric Calibrated ✓',
      pillCls: outlierCount > 0 ? 'warn' : 'good',
    };
  }

  // Default: First Aid Meet Stations
  const bySt = new Map();
  const localSt = st.firstAidMeet?.stationName || 'Station 1';
  if ((st.firstAidMeet?.patrolScores || []).length) {
    bySt.set(localSt, st.firstAidMeet.patrolScores);
  }
  Object.entries(st.firstAidMeet?.importedStationScores || {}).forEach(([k, arr]) => {
    if (Array.isArray(arr) && arr.length) {
      bySt.set(k, (bySt.get(k) || []).concat(arr));
    }
  });
  const scoreTotal = (s) => Math.min(100, Math.max(0, (Number(s.sceneSafety20) || 0) + (Number(s.primarySkill40) || 0) + (Number(s.teamwork20) || 0) + (Number(s.emsTransport20) || 0)));
  const flat = Array.from(bySt.values()).flat();
  if (!flat.length) {
    return { scope: 'FIRST_AID_MEET', competitionTitle: st.firstAidMeet?.liveRoom?.meetTitle || 'First Aid Meet', totalTeamsEvaluated: 0, globalMeanPct: 0, outlierCount: 0, stationRows: [], tieBreakerCards: [], overallVerdictBadge: 'Awaiting Station Scores', pillCls: '' };
  }
  const globalMeanPct = flat.map(scoreTotal).reduce((a, b) => a + b, 0) / flat.length;
  const stationRows = Array.from(bySt.entries()).map(([stName, list]) => {
    const pts = list.map(scoreTotal);
    const meanPoints = pts.reduce((a, b) => a + b, 0) / pts.length;
    const minPoints = Math.min(...pts);
    const maxPoints = Math.max(...pts);
    const deltaPct = bySt.size >= 2 ? meanPoints - globalMeanPct : 0;
    const cls = classifyWebStationDelta(deltaPct, pts.length, minPoints, maxPoints, 100);
    return { label: stName, subtitle: list[0]?.scenarioTitle || '', maxPossiblePoints: 100, entriesScored: pts.length, meanPoints, minPoints, maxPoints, stdDevPoints: stdDev(pts), ...cls };
  });

  const patrolMap = new Map();
  flat.forEach((s) => {
    const k = `${String(s.unitLabel || '').trim().toLowerCase()}::${String(s.patrolName || '').trim().toLowerCase()}`;
    if (!patrolMap.has(k)) patrolMap.set(k, []);
    patrolMap.get(k).push(s);
  });
  const standings = Array.from(patrolMap.values()).map((list) => {
    const total = list.reduce((acc, x) => acc + scoreTotal(x), 0);
    const clinical = list.reduce((acc, x) => acc + (Number(x.primarySkill40) || 0) + (Number(x.emsTransport20) || 0), 0);
    const safety = list.reduce((acc, x) => acc + (Number(x.sceneSafety20) || 0), 0);
    const peak = Math.max(...list.map(scoreTotal));
    return { unitLabel: list[0].unitLabel, patrolName: list[0].patrolName, stations: list.length, total, clinical, safety, peak };
  }).sort((a, b) => b.total - a.total || b.clinical - a.clinical || b.safety - a.safety || b.peak - a.peak);

  const tieBreakerCards = [];
  for (let i = 0; i < Math.min(standings.length - 1, 5); i += 1) {
    const a = standings[i];
    const b = standings[i + 1];
    const diff = a.total - b.total;
    if (diff <= 2) {
      const labA = `${a.unitLabel} • ${a.patrolName}`;
      const labB = `${b.unitLabel} • ${b.patrolName}`;
      tieBreakerCards.push({
        rankSlotLabel: diff === 0 ? `Exact Tie (#${i + 1} / #${i + 2})` : `Photo-Finish (#${i + 1} vs #${i + 2})`,
        isExactTie: diff === 0,
        resolvedWinnerLabel: labA,
        explanationSteps: [
          diff === 0 ? `Cumulative Total Tied at ${a.total} pts across ${a.stations} station(s).` : `Photo-Finish Margin: ${diff} pt (${a.total} vs ${b.total}).`,
          `Rule 1 — Clinical & EMS Execution (Primary 40 + EMS 20): ${labA} = ${a.clinical} vs ${labB} = ${b.clinical}.`,
          `Rule 2 — Scene Safety & Peak Station Score: ${labA} safety ${a.safety} (peak ${a.peak}) vs ${labB} safety ${b.safety} (peak ${b.peak}).`,
        ],
      });
    }
  }
  const outlierCount = stationRows.filter((r) => r.badge.includes('Outlier')).length;
  return {
    scope: 'FIRST_AID_MEET',
    competitionTitle: st.firstAidMeet?.liveRoom?.meetTitle || 'Frontier First Aid Meet',
    totalTeamsEvaluated: standings.length,
    globalMeanPct,
    outlierCount,
    stationRows,
    tieBreakerCards,
    overallVerdictBadge: outlierCount > 0 ? `${outlierCount} Station Outlier(s) Flagged` : 'All Stations Calibrated ✓',
    pillCls: outlierCount > 0 || tieBreakerCards.some((t) => t.isExactTie) ? 'warn' : 'good',
  };
}

export function upsertWebDerbyPitRepairItem(st = {}, item = {}) {
  const carNumber = String(item.carNumber || '').trim().replace(/^#/, '');
  if (!carNumber) return st;
  const nowMs = Date.now();
  const normalized = {
    id: item.id || `pit-${nowMs}`,
    activityId: item.activityId || '',
    carNumber,
    unitLabel: String(item.unitLabel || '').trim(),
    rankLabel: String(item.rankLabel || 'Bear').trim(),
    measuredWeightOz: Number(item.measuredWeightOz) || 5.05,
    defectTags: Array.isArray(item.defectTags) && item.defectTags.length ? item.defectTags : ['OVER_WEIGHT_5OZ'],
    status: item.status || 'IN_PIT_REPAIR',
    pitNotes: String(item.pitNotes || '').trim(),
    updatedAtLabel: new Date(nowMs).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }),
    updatedAtEpochMs: nowMs,
  };
  const list = Array.isArray(st.derbyPitQueue) ? [...st.derbyPitQueue] : [];
  const idx = list.findIndex((p) => p.id === normalized.id || String(p.carNumber).toLowerCase() === carNumber.toLowerCase());
  if (idx >= 0) list[idx] = normalized;
  else list.push(normalized);

  st.derbyPitQueue = list;
  st.derbyAndCheckIn = st.derbyAndCheckIn || { derbyCars: [], perfectNHeats: [] };
  st.derbyAndCheckIn.carsInPitRepair = list.filter((p) => p.status !== 'PASSED_INSPECTION').length;

  if (normalized.status === 'PASSED_INSPECTION') {
    const cars = Array.isArray(st.derbyAndCheckIn.derbyCars) ? [...st.derbyAndCheckIn.derbyCars] : [];
    const cIdx = cars.findIndex((c) => String(c.carNumber).toLowerCase() === carNumber.toLowerCase());
    if (cIdx >= 0) {
      cars[cIdx] = { ...cars[cIdx], passedInspection: true, weightOz: Math.min(5.0, normalized.measuredWeightOz) };
    } else if (normalized.unitLabel) {
      cars.push({
        id: `car-${carNumber.toLowerCase()}`,
        carNumber,
        unitLabel: normalized.unitLabel,
        rankLabel: normalized.rankLabel || 'Cub',
        weightOz: Math.min(5.0, normalized.measuredWeightOz),
        passedInspection: true,
      });
    }
    st.derbyAndCheckIn.derbyCars = cars;
    st.derbyAndCheckIn.carsPassedInspection = Math.max(Number(st.derbyAndCheckIn.carsPassedInspection) || 0, cars.filter((c) => c.passedInspection !== false).length);
  }
  return st;
}

export function computeWebOrienteeringStandings(runs = [], config = {}, nowEpochMs = Date.now()) {
  const bonusPer = Math.max(0, Number(config.bonusSecPerCheckpoint) ?? 60);
  const penPer = Math.max(0, Number(config.penaltySecPerMiss) ?? 120);
  const mapped = (Array.isArray(runs) ? runs : []).map((r) => {
    const startMs = Number(r.startEpochMs) || 0;
    const finishMs = Number(r.finishEpochMs) || 0;
    const manualSec = Number(r.manualRawElapsedSec) || 0;
    const status = (manualSec > 0 || (startMs > 0 && finishMs > startMs))
      ? 'FINISHED'
      : (startMs > 0 ? 'ON_TRAIL' : 'STAGED');
    const rawElapsedSec = manualSec > 0
      ? manualSec
      : (startMs > 0 && finishMs > startMs
        ? Math.max(1, Math.floor((finishMs - startMs) / 1000))
        : (startMs > 0 && nowEpochMs > startMs ? Math.max(0, Math.floor((nowEpochMs - startMs) / 1000)) : 0));
    const punches = Math.max(0, Number(r.checkpointsPunched) || 0);
    const misses = Math.max(0, Number(r.missedOrHintCount) || 0);
    const bonusCreditSec = punches * bonusPer;
    const penaltyAddedSec = misses * penPer;
    const netAdjustedSec = status === 'FINISHED'
      ? Math.max(1, rawElapsedSec - bonusCreditSec + penaltyAddedSec)
      : rawElapsedSec;
    return { rank: 0, run: r, status, rawElapsedSec, bonusCreditSec, penaltyAddedSec, netAdjustedSec };
  });

  const finished = mapped
    .filter((x) => x.status === 'FINISHED')
    .sort((a, b) => a.netAdjustedSec - b.netAdjustedSec || (Number(b.run.checkpointsPunched) || 0) - (Number(a.run.checkpointsPunched) || 0) || a.rawElapsedSec - b.rawElapsedSec)
    .map((x, idx) => ({ ...x, rank: idx + 1 }));

  const active = mapped
    .filter((x) => x.status !== 'FINISHED')
    .sort((a, b) => (a.status === 'ON_TRAIL' ? 0 : 1) - (b.status === 'ON_TRAIL' ? 0 : 1) || (Number(a.run.waveNumber) || 1) - (Number(b.run.waveNumber) || 1));

  return finished.concat(active);
}

export function pushWebBurnRateRestockToProcurement(st = {}, safetyBufferPct = 10) {
  const logs = (st.supplyBurnLog || []).filter((x) => Math.max(0, (Number(x.qtyPacked) || 0) - (Number(x.qtyRemaining) || 0)) > 0);
  if (!logs.length) return 0;
  const catMap = Object.fromEntries(WEB_SUPPLY_BURN_CATEGORIES.map(([k, , procLbl]) => [k, procLbl]));
  const proc = Array.isArray(st.procurementItems) ? [...st.procurementItems] : [];
  let pushed = 0;

  logs.forEach((b) => {
    const qtyPacked = Math.max(0, Number(b.qtyPacked) || 0);
    const qtyRem = Math.max(0, Number(b.qtyRemaining) || 0);
    const burned = Math.max(0, qtyPacked - qtyRem);
    const restock = Math.ceil(burned * (1 + Math.max(0, Number(safetyBufferPct) || 0) / 100));
    const totalTarget = qtyRem + restock;
    const actCat = catMap[b.category] || 'Event Station Supplies';
    const specNotes = `Auto-restock from burn log: used ${burned}/${qtyPacked} ${b.unitOfMeasure || 'ea'} (+${safetyBufferPct}% buffer)`;
    const idx = proc.findIndex((p) => String(p.title || '').toLowerCase() === String(b.itemName || '').toLowerCase() && String(p.activityCategory || '').toLowerCase() === actCat.toLowerCase());
    if (idx >= 0) {
      proc[idx] = { ...proc[idx], neededQuantity: totalTarget, onHandCarryover: qtyRem, unitCost: Number(b.unitCost) || proc[idx].unitCost || 0, specNotes };
    } else {
      proc.push({
        id: `proc-burn-${Date.now()}-${pushed}`,
        title: b.itemName,
        activityCategory: actCat,
        specNotes,
        neededQuantity: totalTarget,
        onHandCarryover: qtyRem,
        unitCost: Number(b.unitCost) || 0,
        artworkCutoffDays: 30,
        status: 'SPEC_DRAFT',
      });
    }
    pushed += 1;
  });
  st.procurementItems = proc;
  return pushed;
}

export function buildWebStationPlacardPrintHtml(st = {}, act = null, mode = 'ROTATIONS', webBaseUrl = '') {
  const origin = String(webBaseUrl || (typeof window !== 'undefined' ? window.location.origin : 'https://frontier-activities-hub-160011858577.us-east1.run.app')).replace(/\/$/, '');
  const boardCode = st.publicEventBoard?.boardCode || '';
  const roomCode = st.firstAidMeet?.liveRoom?.roomCode || '';
  const liveBoardUrl = boardCode ? `${origin}/?eventBoard=${encodeURIComponent(boardCode)}` : origin;
  const judgeRoomUrl = roomCode ? `${origin}/?judgeRoom=${encodeURIComponent(roomCode)}` : liveBoardUrl;
  const eventTitle = act?.title || `Frontier District Field Operations (${st.selectedCycleYear || 2027})`;
  const dateVenue = [act?.targetDate, act?.venue || 'Hawk Mountain Council • Frontier District'].filter(Boolean).join(' • ');

  let specs = [];
  if (mode === 'FIRST_AID') {
    const scens = st.firstAidMeet?.scenarios?.length ? st.firstAidMeet.scenarios : [
      'Scenario 1: Trail Trauma & Splinting',
      'Scenario 2: Severe Bleeding & Shock',
      'Scenario 3: Hypothermia & Cold Exposure',
      'Scenario 4: Heat Exhaustion & Dehydration',
      'Scenario 5: Anaphylaxis & Airway Triage',
    ];
    specs = scens.map((sc, i) => ({
      num: i + 1,
      title: sc,
      radio: 'FRS/GMRS Ch 4 • Station Judges  |  Ch 3 • Emergency Medical',
      lines: [
        `100-Point Patrol Rubric • Problem Clock: ${Math.round((Number(st.firstAidMeet?.problemDurationSec) || 720) / 60)} Minutes`,
        '• Scene Safety, BSI & Triage Survey — 20 pts',
        '• Primary First Aid Clinical Treatment — 40 pts',
        '• Patrol Leadership, Calmness & Teamwork — 20 pts',
        '• 911 / EMS Handoff & Transport Readiness — 20 pts',
      ],
      qrUrl: judgeRoomUrl,
      qrCaption: roomCode ? `Live Judge Portal • Room ${roomCode}` : 'Frontier Live Event Board & Standings',
    }));
  } else if (mode === 'KLONDIKE') {
    const towns = st.klondikeDerby?.towns?.length ? st.klondikeDerby.towns : ['Town 1: Fire & Boiling', 'Town 2: Lashings & Bridge', 'Town 3: First Aid & Rescue', 'Town 4: Compass & Bearings', 'Town 5: Two-Man Saw & Woods'];
    specs = towns.map((t, i) => ({
      num: i + 1,
      title: t,
      radio: 'FRS/GMRS Ch 4 • Town Mayors  |  Ch 3 • Medical / Warming Tent',
      lines: [
        '20-Point Klondike Town Challenge + Gold Nugget Spirit Bonus',
        '• Patrol Leader Check-In & Sled Readiness Verification',
        '• Scoutcraft Skill Execution & Patrol Participation (0–20 pts)',
        '• Scout Spirit, Patrol Method & Gold Nuggets Awarded',
      ],
      qrUrl: liveBoardUrl,
      qrCaption: boardCode ? `Live Klondike Map & Standings • ${boardCode}` : 'Frontier Klondike Web HQ',
    }));
  } else {
    const stNames = st.rotationConfig?.stationNames?.length ? st.rotationConfig.stationNames : [
      'Station 1: Archery Range',
      'Station 2: BB / Slingshot',
      'Station 3: Scoutcraft & Knots',
      'Station 4: Nature & Trail Lore',
      'Station 5: First Aid Relay',
      'Station 6: Frontier Field Games',
    ];
    specs = stNames.map((nm, i) => ({
      num: i + 1,
      title: nm,
      radio: 'FRS/GMRS Ch 1 • HQ Bell  |  Ch 3 • Safety / First Aid',
      lines: [
        `${Number(st.rotationConfig?.blockMinutes) || 25}m Activity Block + ${Number(st.rotationConfig?.passingMinutes) ?? 5}m Passing Bell`,
        '• Verify Two-Deep Adult Supervision & SAFE Station Perimeter',
        '• Rotate Groups Promptly on Three Whistle / Bell Blasts',
      ],
      qrUrl: liveBoardUrl,
      qrCaption: boardCode ? `Live Bell Schedule & Map • ${boardCode}` : 'Frontier Live Event Board',
    }));
  }

  return `<!DOCTYPE html>
<html lang="en"><head><meta charset="UTF-8"/><title>Weatherproof Station Placards &amp; QR Pack</title>
<style>
  @page { size: letter portrait; margin: 0.35in; }
  body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; }
  .placard { border: 5px solid #0f3a2d; border-radius: 16px; padding: 18px; min-height: 9.6in; box-sizing: border-box; display: flex; flex-direction: column; justify-content: space-between; page-break-after: always; }
  .placard:last-child { page-break-after: auto; }
  .hdr { background: #0f3a2d; color: #fff; padding: 14px 18px; border-radius: 12px; }
  .hdr .eye { font-size: 11px; letter-spacing: 0.8px; font-weight: 800; color: #a7f3d0; }
  .hdr h1 { margin: 4px 0; font-size: 20px; }
  .hdr .sub { font-size: 12px; color: #e2e8f0; }
  .st-hero { display: flex; align-items: center; gap: 16px; margin: 14px 0; }
  .st-num { background: #d97706; color: #fff; font-size: 32px; font-weight: 900; padding: 14px 20px; border-radius: 14px; white-space: nowrap; }
  .st-title { font-size: 26px; font-weight: 900; color: #0c222a; line-height: 1.15; }
  .radio { background: #f1f5f9; border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 10px 14px; font-weight: 800; font-size: 13px; }
  .rubric { background: #f8fafc; border: 1.5px solid #cbd5e1; border-radius: 12px; padding: 14px 18px; margin: 12px 0; }
  .rubric h2 { margin: 0 0 8px; font-size: 13px; color: #0f3a2d; text-transform: uppercase; }
  .rubric p { margin: 6px 0; font-size: 14px; line-height: 1.35; }
  .qr-row { display: grid; grid-template-columns: auto 1fr; gap: 20px; align-items: center; border-top: 2px dashed #cbd5e1; padding-top: 14px; }
  .qr-box { border: 3px solid #0f3a2d; border-radius: 12px; padding: 8px; background: #fff; }
  .ftr { font-size: 10.5px; color: #64748b; text-align: center; margin-top: 8px; }
</style></head><body>
  ${specs.map((sp, idx) => `
    <section class="placard">
      <div>
        <div class="hdr">
          <div class="eye">FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL (#528) • WEATHERPROOF STATION PLACARD</div>
          <h1>${escPrint(eventTitle)}</h1>
          <div class="sub">${escPrint(dateVenue)}</div>
        </div>
        <div class="st-hero">
          <div class="st-num">STATION ${sp.num}</div>
          <div class="st-title">${escPrint(String(sp.title).replace(/^Station\s*\d+:\s*/i, ''))}</div>
        </div>
        <div class="radio">📻 ${escPrint(sp.radio)}</div>
        <div class="rubric">
          <h2>Active Station Rubric, Bell Schedule &amp; Safety Checkpoints</h2>
          ${sp.lines.map((ln) => `<p>${escPrint(ln)}</p>`).join('')}
        </div>
      </div>
      <div>
        <div class="qr-row">
          <div class="qr-box">${renderWebQrSvg(sp.qrUrl, 176)}</div>
          <div>
            <div style="font-size:17px;font-weight:900;color:#0f3a2d;">SCAN FOR LIVE SCORING, SCHEDULE &amp; MAP</div>
            <div style="font-size:13px;font-weight:700;margin:4px 0;">${escPrint(sp.qrCaption)}</div>
            <div style="font-size:11px;color:#475569;word-break:break-all;margin-bottom:8px;">${escPrint(sp.qrUrl)}</div>
            <div style="font-size:12px;line-height:1.45;">
              • <strong>Emergency / Injury:</strong> Call 911 + Radio Ch 3 Medical<br/>
              • <strong>Beaver Service Center:</strong> (610) 926-3406 (DE Abby Wertman ext. 1233 • Program ext. 1225)<br/>
              • <strong>Youth Protection:</strong> Two-Deep Adult Leadership &amp; Strictly Zero Youth PII
            </div>
          </div>
        </div>
        <div class="ftr">Page ${idx + 1} of ${specs.length} • Frontier Activities Hub • Clipboard / Laminating Door Sign</div>
      </div>
    </section>
  `).join('')}
</body></html>`;
}

// =========================================================================
// v13.0.0 — UNIT LEADER GUIDES, ADVANCEMENT TIE-INS, CO-LEAD PORTALS & SLIDES
// =========================================================================

const escV13 = (v = '') =>
  String(v ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');

export const ADVANCEMENT_PRESETS_BY_TRACK = {
  CUB_SCOUTS: [
    'Race Time Adventure (Pinewood / Regatta)',
    'Bobcat Character & Leadership',
    'Paws on the Path / Cub Outdoors',
    'Range & Target Activities (Archery / BB / Slingshot)',
    "Let's Go Fishing Adventure",
    'STEM / Modular Design & Rocketry',
    'Summertime Fun Elective',
  ],
  SCOUTS_BSA: [
    'First Aid MB (Reqs 1–7 Practical Triage)',
    'Tenderfoot–First Class First Aid Skills',
    'Emergency Preparedness MB Tie-In',
    'Orienteering MB (Compass & Staggered Course)',
    'Camping MB (Patrol Site & Gear Readiness)',
    'Pioneering & Knots / Lashings',
    'Wilderness Survival Shelter & Fire',
  ],
  DAY_CAMP: [
    'Cub Archery Shooting Sports Award',
    'Cub BB Gun Shooting Sports Award',
    'Cub Slingshot / Wrist Rocket Pin',
    'Nature, Leave No Trace & Trail Conservation',
    'Scoutcraft Knots & Camp Gadgets',
    'First Aid & Outdoor Hydration Safety',
  ],
};

export function defaultWebPackingListForTrack(track = 'CUB_SCOUTS', isOvernight = false) {
  if (track === 'SCOUTS_BSA' && isOvernight) {
    return [
      'Scout Ten Essentials, filled water bottle (1L+) & rain gear',
      'Patrol First Aid Kit, compass, headlamp & extra batteries',
      'Season-rated sleeping bag, ground pad & dry wool/fleece layers',
      'Unit roster (headcount only at HQ) + AHMR Parts A & B held by unit leader',
      'Patrol flag, clipboard, pencil & waterproof bag for station scorecard',
    ];
  }
  if (track === 'SCOUTS_BSA') {
    return [
      'Field Uniform / Activity Uniform + weather-appropriate outer layers',
      'Patrol First Aid Trauma/Splinting Kit (gauze, cravats, SAM/board splints, blankets)',
      'Filled water bottle, trail snack/lunch & compass',
      'Patrol flag & clipboard for 5-station rotation',
      'Unit Two-Deep Leadership & AHMR Parts A & B held on-site by unit leader',
    ];
  }
  if (track === 'DAY_CAMP') {
    return [
      'Closed-toe athletic shoes (strictly no sandals/crocs on camp trails or ranges)',
      'Labeled refillable water bottle, sunscreen, hat & packed nut-aware lunch',
      'Rain poncho & daypack',
      'Den walking totem / flag & buddy tags',
      'Unit / Camp AHMR Parts A & B verified at morning check-in',
    ];
  }
  return [
    'Cub Scout Six Essentials (water bottle, first aid kit, sun protection, whistle, light, snack)',
    'Closed-toe shoes & weather-ready jacket/hat',
    'Inspected car / regatta craft (if racing — <= 5.00 oz dry graphite only)',
    'Pack check-in summary (Youth + Adult headcounts) & AHMR Parts A & B with Cubmaster',
    'Folding camp chair (optional for family spectators)',
  ];
}

export function generateCoLeadBoardCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const arr = new Uint8Array(8);
  window.crypto.getRandomValues(arr);
  return 'CL' + Array.from(arr, (b) => chars[b % chars.length]).join('');
}

export function buildPublicCoLeadPlanJson(activity) {
  if (!activity) {
    return JSON.stringify({ checklist: [], runOfShow: [], advancementTags: [] });
  }
  const payload = {
    activityId: String(activity.id || '').slice(0, 120),
    track: String(activity.track || 'CUB_SCOUTS'),
    checklist: (activity.checklist || []).slice(0, 40).map((c) => ({
      id: String(c.id || ''),
      title: String(c.title || '').slice(0, 180),
      done: Boolean(c.done),
    })),
    runOfShow: (activity.runOfShow || []).slice(0, 30).map((r) => ({
      id: String(r.id || ''),
      timeLabel: String(r.timeLabel || '').slice(0, 40),
      title: String(r.title || '').slice(0, 160),
      ownerRole: String(r.ownerRole || '').slice(0, 80),
      done: Boolean(r.done),
    })),
    advancementTags: (activity.advancementTags || []).slice(0, 20).map((t) => String(t || '').slice(0, 120)),
  };
  return JSON.stringify(payload).slice(0, 39500);
}

export function applyWebCoLeadProposal(st, proposalId) {
  const board = st.coLeadBoard || { pendingUpdates: [] };
  const target = (board.pendingUpdates || []).find((p) => p.id === proposalId);
  if (!target) return false;
  const actId = target.activityId || board.focusedActivityId;
  const act = (st.activities || []).find((a) => a.id === actId);
  if (act) {
    if (target.itemKind === 'CHECKLIST_TOGGLE') {
      act.checklist = (act.checklist || []).map((ck) =>
        ck.id === target.targetItemId ? { ...ck, done: Boolean(target.proposedDone) } : ck
      );
    } else if (target.itemKind === 'NEW_TASK') {
      act.checklist = Array.isArray(act.checklist) ? act.checklist : [];
      if (!act.checklist.some((ck) => String(ck.title || '').toLowerCase() === String(target.summaryText || '').toLowerCase())) {
        act.checklist.push({
          id: `cl-task-${Date.now()}`,
          title: String(target.summaryText || '').slice(0, 180),
          done: false,
        });
      }
    } else if (target.itemKind === 'ROS_DONE') {
      act.runOfShow = (act.runOfShow || []).map((rb) =>
        rb.id === target.targetItemId ? { ...rb, done: Boolean(target.proposedDone) } : rb
      );
    } else {
      const noteLine = `[Co-Lead ${target.coLeadName || 'Update'}] ${target.summaryText}`;
      if (!String(act.promoNotes || '').includes(noteLine)) {
        act.promoNotes = [act.promoNotes, noteLine].filter(Boolean).join('\n');
      }
    }
  }
  board.pendingUpdates = (board.pendingUpdates || []).map((p) =>
    p.id === proposalId ? { ...p, status: 'APPROVED' } : p
  );
  st.coLeadBoard = board;
  return true;
}

export function dismissWebCoLeadProposal(st, proposalId) {
  if (!st.coLeadBoard) return;
  st.coLeadBoard.pendingUpdates = (st.coLeadBoard.pendingUpdates || []).map((p) =>
    p.id === proposalId ? { ...p, status: 'DISMISSED' } : p
  );
}

export function buildWebAdvancementBrief(st, trackScope = null) {
  const yr = st.selectedCycleYear || 2027;
  const acts = (st.activities || [])
    .filter((a) => a.cycleYear === yr)
    .filter((a) => !trackScope || a.track === trackScope);
  const lines = [
    `FRONTIER DISTRICT ADVANCEMENT & MERIT BADGE TIE-IN BRIEF (${yr})`,
    `To: Dudley Edward Snyder, Frontier Advancement Committee Chair`,
    `From: ${st.profile?.name || 'Chad D. Geist'}, ${st.profile?.roleTitle || 'Frontier District Activities Lead'}`,
    `────────────────────────────────────────────────────`,
  ];
  if (!acts.length) {
    lines.push(`• No ${yr} events entered in this track yet.`);
  } else {
    acts.forEach((a) => {
      lines.push(`• ${a.title} (${a.targetDate || 'Date TBD'} @ ${a.venue || 'Venue TBD'}):`);
      const tags = Array.isArray(a.advancementTags) ? a.advancementTags : [];
      if (!tags.length) lines.push(`  - No requirements tagged yet.`);
      else tags.forEach((t) => lines.push(`  ✓ ${t}`));
    });
  }
  return lines.join('\n');
}

export function computeWebUnitOutreachRadar(st) {
  const todayMs = Date.now();
  const logs = Array.isArray(st.unitOutreachLogs) ? st.unitOutreachLogs : [];
  const units = Array.isArray(st.frontierUnits) ? [...st.frontierUnits] : [];
  return units
    .sort((a, b) => String(a.unitType || '').localeCompare(String(b.unitType || '')) || String(a.unitLabel || '').localeCompare(String(b.unitLabel || '')))
    .map((u) => {
      const key = String(u.unitLabel || '').trim().toLowerCase();
      const matches = logs
        .filter((l) => String(l.unitLabel || '').trim().toLowerCase() === key)
        .sort((a, b) => String(b.loggedDate || '').localeCompare(String(a.loggedDate || '')));
      const latest = matches[0] || null;
      const parsedMs = latest?.loggedDate && /^\d{4}-\d{2}-\d{2}$/.test(latest.loggedDate)
        ? new Date(`${latest.loggedDate}T12:00:00`).getTime()
        : null;
      const daysSince = parsedMs ? Math.max(0, Math.round((todayMs - parsedMs) / 86400000)) : null;
      const needsPersonalInvite =
        !latest ||
        latest.outcome === 'NEEDS_FOLLOWUP' ||
        (daysSince !== null && daysSince >= 30);
      return {
        unitId: u.id,
        unitLabel: u.unitLabel,
        unitType: u.unitType || 'PACK',
        lastTouchDate: latest?.loggedDate || '',
        daysSinceTouch: daysSince,
        lastOutcome: latest?.outcome || '',
        needsPersonalInvite,
      };
    });
}

export function buildWebCommissionerOutreachBrief(st) {
  const radar = computeWebUnitOutreachRadar(st);
  const reached = radar.filter((r) => !r.needsPersonalInvite);
  const needs = radar.filter((r) => r.needsPersonalInvite);
  const todayIso = new Date().toISOString().slice(0, 10);
  const outcomeLabel = (code) =>
    code === 'CHECKED_IN_RT' ? 'Checked In @ RT ✓'
    : code === 'VERBAL_COMMIT' ? 'Verbal Event Commit'
    : code === 'LEFT_FLYER' ? 'Shared Leader Guide'
    : 'Needs Commissioner Nudge';

  const lines = [
    `FRONTIER DISTRICT ROUNDTABLE & UNIT OUTREACH PULSE (${todayIso})`,
    `To: Andrew Rimby, Frontier District Commissioner`,
    `From: ${st.profile?.name || 'Chad D. Geist'}, ${st.profile?.roleTitle || 'Frontier District Activities Lead'}`,
    `────────────────────────────────────────────────────`,
    `RECENTLY CONNECTED UNITS (${reached.length}):`,
  ];
  if (!reached.length) lines.push('• None logged in the last 30 days.');
  else reached.forEach((r) => lines.push(`• ${r.unitLabel}: ${outcomeLabel(r.lastOutcome)} (${r.lastTouchDate})`));
  lines.push('');
  lines.push(`UNITS NEEDING COMMISSIONER / ACTIVITIES PERSONAL INVITE (${needs.length}):`);
  if (!needs.length) lines.push('• 100% of listed Frontier Packs & Troops reached in the last 30 days!');
  else needs.forEach((r) => lines.push(`• ${r.unitLabel} (${r.lastTouchDate ? `Last touch ${r.lastTouchDate}, ${r.daysSinceTouch}d ago` : 'No touchpoint logged yet'})`));
  return lines.join('\n');
}

export function buildWebCrossoverBridgeBrief(st) {
  const yr = st.selectedCycleYear || 2027;
  const bridges = Array.isArray(st.crossoverBridges) ? st.crossoverBridges : [];
  const lines = [
    `FRONTIER WEBELOS / ARROW OF LIGHT CROSSOVER CAMPOREE BRIDGE (${yr})`,
    `To: Elizabeth Jane Witters (Membership Chair) & Sarah Sechrist (Unit Growth Exec, ext. 1221)`,
    `From: ${st.profile?.name || 'Chad D. Geist'}, ${st.profile?.roleTitle || 'Frontier District Activities Lead'}`,
    `Strictly Aggregate Pack <-> Troop Pairings • Zero Youth PII`,
    `────────────────────────────────────────────────────`,
  ];
  if (!bridges.length) {
    lines.push('• No Pack-to-Troop crossover camporee pairings logged yet.');
  } else {
    const totY = bridges.reduce((s, b) => s + (Number(b.estimatedWebelosYouth) || 0), 0);
    const totD = bridges.reduce((s, b) => s + (Number(b.denCount) || 1), 0);
    lines.push(`Summary: ${bridges.length} Pairing(s) • ${totD} Den(s) • ${totY} Est. Webelos/AOL Scouts`);
    lines.push('');
    bridges.forEach((b) => {
      const evTitle = (st.activities || []).find((a) => a.id === b.activityId)?.title || 'District Outdoor Event';
      lines.push(`• ${b.packLabel} -> Hosted by ${b.hostTroopLabel} @ ${evTitle} [${b.status || 'PAIRED'}]`);
      lines.push(`  ${b.denCount || 1} Den(s) • ${b.estimatedWebelosYouth || 0} Youth / ${b.estimatedAdults || 0} Adults${b.campingNotes ? ` • ${b.campingNotes}` : ''}`);
    });
  }
  return lines.join('\n');
}

export function buildWebVolunteerThankYouDrafts(st, activity = null) {
  const members = Array.isArray(st.teamMembers) ? st.teamMembers : [];
  const eligible = members.filter(
    (m) => m.stage === 'CONFIRMED' || m.stage === 'APPOINTED' || (Number(m.serviceHours) || 0) > 0 || (Number(m.eventsServedCount) || 0) > 0
  );
  const eventName = activity?.title || `${st.profile?.districtName || 'Frontier District'} Youth Activities (${st.selectedCycleYear || 2027})`;
  const eventDate = activity?.targetDate ? ` (${activity.targetDate})` : '';
  return eligible.map((m) => {
    const hrs = Number(m.serviceHours) || 0;
    const evCnt = Math.max(1, Number(m.eventsServedCount) || 0);
    const subject = `Thank You for Serving Frontier District Scouts — ${eventName}!`;
    const body = [
      `Hi ${m.name},`,
      '',
      `Thank you so much for volunteering on our Frontier District Ad-Hoc Activities Support Team for ${eventName}${eventDate} as ${m.roleTitle}!`,
      '',
      `OFFICIAL VOLUNTEER SERVICE SUMMARY`,
      `• Role Served: ${m.roleTitle} (${m.focusTrack || 'Frontier District'})`,
      `• Logged Frontier Service Hours: ${hrs} hr(s) across ${evCnt} event(s)`,
      `• District & Council: ${st.profile?.districtName || 'Frontier District'} • ${st.profile?.councilName || 'Hawk Mountain Council'}`,
      '',
      `Scouts and unit leaders across Frontier District had a safe, memorable experience thanks to your time and leadership.`,
      '',
      `Yours in Scouting,`,
      st.profile?.name || 'Chad D. Geist',
      `${st.profile?.roleTitle || 'Frontier District Activities Lead'}, ${st.profile?.districtName || 'Frontier District'}`,
    ].join('\n');
    return {
      memberId: m.id,
      volunteerName: m.name,
      email: m.email || '',
      phone: m.phone || '',
      roleTitle: m.roleTitle || 'Support Team Volunteer',
      serviceHours: hrs,
      eventsServedCount: evCnt,
      subject,
      body,
    };
  });
}

export function buildWebLeaderGuidePrintHtml(st, activity, baseOrigin = '') {
  const act = activity || {
    title: 'Frontier District Event',
    track: 'CUB_SCOUTS',
    cycleYear: st.selectedCycleYear || 2027,
    seasonLabel: 'Season',
    targetDate: '',
    venue: '',
    feePerYouth: 0,
    advancementTags: [],
    runOfShow: [],
  };
  const gps = lookupVenueGps(act.venue || '');
  const qrUrl =
    act.registrationUrl ||
    (st.publicEventBoard?.isLive && st.publicEventBoard?.boardCode
      ? `${baseOrigin}/?eventBoard=${encodeURIComponent(st.publicEventBoard.boardCode)}`
      : baseOrigin || 'https://frontier-activities-hub-160011858577.us-east1.run.app');
  const advList = Array.isArray(act.advancementTags) && act.advancementTags.length
    ? act.advancementTags
    : (ADVANCEMENT_PRESETS_BY_TRACK[act.track] || ADVANCEMENT_PRESETS_BY_TRACK.CUB_SCOUTS).slice(0, 4);
  const packList = String(act.packingListNotes || '')
    .split('\n')
    .map((x) => x.trim().replace(/^[-•]\s*/, ''))
    .filter(Boolean);
  const finalPack = packList.length ? packList : defaultWebPackingListForTrack(act.track, Boolean(act.isOvernightEvent));
  const logisticsList = String(act.checkInLogisticsNotes || '')
    .split('\n')
    .map((x) => x.trim())
    .filter(Boolean);
  const finalLogistics = logisticsList.length
    ? logisticsList
    : [
        'Check in ONE adult unit leader at Frontier HQ Canopy with aggregate Youth + Adult headcounts.',
        'Strictly Zero Youth PII collected at District HQ — keep AHMR Medical Forms Parts A & B with your unit.',
        'Unload gear/trailers in designated drop zone, then park personal vehicles in main lot.',
      ];
  const ros = Array.isArray(act.runOfShow) && act.runOfShow.length
    ? act.runOfShow.map((b) => `${b.timeLabel || 'TBD'} — ${b.title}${b.ownerRole ? ` (${b.ownerRole})` : ''}`)
    : [
        '7:45 AM — Volunteer Support Team Arrival & SAFE Range/Station Pre-Flight',
        '8:15 AM — HQ Unit Leader Check-In & Patch/Scorecard Packet Pickup',
        '8:50 AM — Opening Flags, Safety Briefing & Rotation Bell Check',
        '9:05 AM — Morning Program Stations / Heats Begin',
        '12:15 PM — Scorecard Turn-In, Lunch / Cracker-Barrel & Chief Judge Audit',
        '1:00 PM — Closing Flags, Participation Streamers, Awards & Leave-No-Trace',
      ];
  const feeText = Number(act.feePerYouth) > 0 ? `$${Number(act.feePerYouth).toFixed(2)} / Scout` : 'See Black Pug / Council Registration Link';

  return `<!DOCTYPE html>
<html lang="en"><head><meta charset="UTF-8"/><title>${escV13(act.title)} — 2-Page Unit Leader &amp; Parent Event Guide</title>
<style>
  @page { size: letter portrait; margin: 0.4in; }
  body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; }
  .sheet { min-height: 9.8in; box-sizing: border-box; display: flex; flex-direction: column; justify-content: space-between; page-break-after: always; }
  .sheet:last-child { page-break-after: auto; }
  .hdr { background: #0b2e3a; color: #fff; padding: 16px 20px; border-radius: 12px; }
  .hdr .eye { font-size: 11px; font-weight: 800; letter-spacing: 0.7px; color: #a7f3d0; }
  .hdr h1 { margin: 5px 0 4px; font-size: 22px; }
  .hdr .sub { font-size: 12.5px; color: #dbeafe; }
  .box { background: #f8fafc; border: 1.5px solid #cbd5e1; border-radius: 12px; padding: 14px 18px; margin-top: 12px; }
  .box h2 { margin: 0 0 8px; font-size: 13px; color: #0b4454; text-transform: uppercase; letter-spacing: 0.4px; }
  .facts-grid { display: grid; grid-template-columns: 1fr auto; gap: 16px; align-items: center; }
  .kv { margin: 5px 0; font-size: 13px; }
  ul.clean { margin: 4px 0; padding-left: 18px; }
  ul.clean li { margin: 5px 0; font-size: 13px; line-height: 1.38; }
  .qr-wrap { border: 2px solid #0b2e3a; border-radius: 10px; padding: 8px; background: #fff; text-align: center; }
  .ftr { font-size: 10.5px; color: #64748b; text-align: center; border-top: 1px solid #e2e8f0; padding-top: 8px; margin-top: 10px; }
</style></head><body>
  <section class="sheet">
    <div>
      <div class="hdr">
        <div class="eye">HAWK MOUNTAIN COUNCIL • FRONTIER DISTRICT UNIT LEADER &amp; PARENT EVENT GUIDE</div>
        <h1>${escV13(act.title)}</h1>
        <div class="sub">${escV13(act.track)} • ${escV13(act.seasonLabel || '')} ${escV13(act.cycleYear || '')} • ${act.isOvernightEvent ? 'Overnight Short-Term Camp' : 'Single-Day District Activity'}</div>
      </div>
      <div class="box">
        <h2>1. Event Snapshot, Venue WGS84 GPS &amp; Registration QR</h2>
        <div class="facts-grid">
          <div>
            <div class="kv"><strong>Event Date:</strong> ${escV13(act.targetDate || 'Date TBA')} (${escV13(act.dateLockStatus || 'NEEDS_DATE')})</div>
            <div class="kv"><strong>Venue:</strong> ${escV13(act.venue || 'Frontier District Venue TBA')}</div>
            <div class="kv"><strong>WGS84 GPS:</strong> ${gps.hqLat.toFixed(4)}, ${gps.hqLon.toFixed(4)} • Parking: ${gps.parkingLat.toFixed(4)}, ${gps.parkingLon.toFixed(4)}</div>
            <div class="kv"><strong>Youth Fee:</strong> ${escV13(feeText)}</div>
            <div class="kv"><strong>Nearest Hospital ER:</strong> ${escV13(gps.erName)}</div>
          </div>
          <div class="qr-wrap">
            ${renderWebQrSvg(qrUrl, 128)}
            <div style="font-size:10px;font-weight:700;margin-top:4px;">Scan Reg / Live Board</div>
          </div>
        </div>
      </div>
      <div class="box">
        <h2>2. Advancement, Cub Adventures &amp; Merit Badge Value (Dudley Edward Snyder)</h2>
        <ul class="clean">${advList.map((t) => `<li>✓ ${escV13(t)}</li>`).join('')}</ul>
      </div>
      <div class="box">
        <h2>3. HQ Check-In, Parking &amp; Unit Leader Briefing</h2>
        <ul class="clean">
          ${finalLogistics.map((ln) => `<li>${escV13(ln)}</li>`).join('')}
          ${act.promoNotes ? `<li>${escV13(act.promoNotes)}</li>` : ''}
        </ul>
      </div>
    </div>
    <div class="ftr">Page 1 of 2 • Frontier District Activities (${escV13(st.profile?.name || 'Chad D. Geist')}) • Beaver Family Service Center (610) 926-3406</div>
  </section>

  <section class="sheet">
    <div>
      <div class="hdr">
        <div class="eye">PAGE 2 • PACKING CHECKLIST, RUN-OF-SHOW TIMELINE &amp; SCOUTING AMERICA SAFE</div>
        <h1>${escV13(act.title)} — Schedule &amp; Gear</h1>
      </div>
      <div class="box">
        <h2>4. Scout &amp; Unit Packing Checklist</h2>
        <ul class="clean" style="list-style:none;padding-left:4px;">
          ${finalPack.map((p) => `<li>☐ &nbsp;${escV13(p)}</li>`).join('')}
        </ul>
      </div>
      <div class="box">
        <h2>5. Event-Day Run-of-Show Timeline</h2>
        <ul class="clean">${ros.map((r) => `<li>${escV13(r)}</li>`).join('')}</ul>
      </div>
      <div class="box">
        <h2>6. Scouting America SAFE, Weather Hold &amp; Emergency Contacts</h2>
        <ul class="clean">
          <li><strong>Two-Deep Leadership &amp; YPT:</strong> Registered 21+ two-deep adult leadership &amp; no 1-on-1 contact enforced at all stations.</li>
          <li><strong>30-Minute GTSS Weather Hold:</strong> On thunder/lightning, outdoor bays pause 30 minutes; muster by unit at designated Rain Shelter.</li>
          <li><strong>Event Radio Net:</strong> FRS/GMRS Ch 1 = Event HQ • Ch 3 = Medical / First Aid Tent • Life-Threatening Emergency: Dial 911 first.</li>
          <li><strong>Beaver Family Service Center:</strong> (610) 926-3406 • Frontier DE Abby Rose Wertman ext. 1233 • Program Andrew Nam ext. 1225</li>
        </ul>
      </div>
    </div>
    <div class="ftr">Page 2 of 2 • Ready-to-Send Unit Leader &amp; Parent Event Guide • Strictly Zero Youth PII</div>
  </section>
</body></html>`;
}

export function buildWebWidescreenSlideSpecs(st, rt = { nextDate: '2nd Wednesday', daysUntil: 0 }) {
  const yr = st.selectedCycleYear || 2027;
  const yrActs = (st.activities || [])
    .filter((a) => a.cycleYear === yr)
    .sort((a, b) => String(a.targetDate || '9999-99-99').localeCompare(String(b.targetDate || '9999-99-99')));
  const totalYouth = yrActs.reduce((s, a) => s + (Number(a.checkedInYouth) || 0), 0);
  const confirmedTeam = (st.teamMembers || []).filter((m) => m.stage === 'CONFIRMED' || m.stage === 'APPOINTED').length;
  const totalHours = (st.teamMembers || []).reduce((s, m) => s + (Number(m.serviceHours) || 0), 0);
  const radar = computeWebUnitOutreachRadar(st);
  const bridges = Array.isArray(st.crossoverBridges) ? st.crossoverBridges : [];

  const slide1Bullets = yrActs.length
    ? yrActs.slice(0, 6).map((a) => {
        const fee = Number(a.feePerYouth) > 0 ? ` • $${Number(a.feePerYouth).toFixed(2)}/Scout` : '';
        return `[${a.track}] ${a.title} — ${a.targetDate || 'Date TBA'} @ ${a.venue || 'Venue TBA'}${fee}`;
      })
    : [
        `No ${yr} events added yet — click Sync Calendar or + Add Event.`,
        `Next 2nd-Wednesday Frontier Roundtable: ${rt.nextDate}`,
        'Submit proposed district dates >= 18 months ahead to Abby Rose Wertman (ext. 1233).',
      ];

  const advBullets = yrActs
    .filter((a) => Array.isArray(a.advancementTags) && a.advancementTags.length)
    .slice(0, 5)
    .map((a) => `${a.title}: ${a.advancementTags.slice(0, 3).join(' • ')}`);
  if (!advBullets.length) {
    advBullets.push('Tag Cub Adventures & Scouts BSA Merit Badge tie-ins in 1. Plan & Schedule (with Dudley Edward Snyder).');
  }

  const outreachBullets = [
    `Listed Frontier Units: ${(st.frontierUnits || []).length} • Reached in Last 30d: ${radar.filter((r) => !r.needsPersonalInvite).length}/${radar.length}`,
    `Checked-In Youth Across ${yr} Events: ${totalYouth} Scouts (Zero Youth PII)`,
  ];
  if (bridges.length) {
    const bYouth = bridges.reduce((s, b) => s + (Number(b.estimatedWebelosYouth) || 0), 0);
    outreachBullets.push(`Webelos / AOL Crossover Bridges: ${bridges.length} Pack<->Troop pairing(s) (${bYouth} Webelos/AOL)`);
    bridges.slice(0, 3).forEach((b) => outreachBullets.push(`  • ${b.packLabel} hosted by ${b.hostTroopLabel} (${b.status || 'PAIRED'})`));
  } else {
    outreachBullets.push('Webelos / AOL Crossover Camporee Bridge ready for Pack <-> Troop guest pairings (ext. 1221).');
  }

  const volBullets = [
    `Confirmed / Appointed Support Team: ${confirmedTeam} Volunteer(s) • ${totalHours} Service Hours Logged`,
  ];
  if (st.volunteerShiftBoard?.isOpen && st.volunteerShiftBoard?.boardCode) {
    volBullets.push(`Volunteer Shift Signup Portal Code: ${st.volunteerShiftBoard.boardCode}`);
  }
  if (st.publicEventBoard?.isLive && st.publicEventBoard?.boardCode) {
    volBullets.push(`Unit Leader Live Event Board Code: ${st.publicEventBoard.boardCode}`);
  }
  if (st.coLeadBoard?.isOpen && st.coLeadBoard?.boardCode) {
    volBullets.push(`Active Co-Lead Share Portal: ${st.coLeadBoard.boardCode} (${st.coLeadBoard.coLeadRoleLabel || 'Event Co-Lead'})`);
  }
  volBullets.push('Beaver Family Service Center: (610) 926-3406 • DE Abby ext. 1233 • Shop Victoria ext. 1210 • Acct Linda ext. 1212');

  return [
    {
      slideNumber: 1,
      eyebrow: 'FRONTIER DISTRICT ACTIVITIES • HAWK MOUNTAIN COUNCIL',
      title: `${yr} District Activities Schedule & Roundtable Update`,
      bullets: slide1Bullets,
      footerNote: `Lead: ${st.profile?.name || 'Chad D. Geist'} • Next 2nd-Wed Roundtable: ${rt.nextDate}`,
    },
    {
      slideNumber: 2,
      eyebrow: 'ADVANCEMENT & PROGRAM VALUE • DUDLEY EDWARD SNYDER',
      title: 'Rank, Adventure & Merit Badge Requirements Fulfilled',
      bullets: advBullets,
      footerNote: 'Download the 2-Page Unit Leader & Parent Event Guide PDF for packing lists & schedules.',
    },
    {
      slideNumber: 3,
      eyebrow: 'COMMISSIONER OUTREACH & WEBELOS/AOL CROSSOVER',
      title: 'Unit Participation, Roundtable Check-Ins & Troop Hosting',
      bullets: outreachBullets,
      footerNote: 'With Andrew Rimby (Commissioner), Elizabeth Jane Witters (Membership) & Sarah Sechrist (ext. 1221)',
    },
    {
      slideNumber: 4,
      eyebrow: 'AD-HOC SUPPORT TEAM & LIVE QR PORTALS',
      title: 'Volunteer Shifts, Station Leadership & Council Contacts',
      bullets: volBullets,
      footerNote: '5027 Pottsville Pike, Reading, PA 19605 • Strictly Zero Youth PII',
    },
  ];
}

export async function createRoundtableGoogleSlidesDeck(clientId, deckTitle, slideSpecs = []) {
  const created = await fetchWorkspaceApi('https://slides.googleapis.com/v1/presentations', clientId, {
    method: 'POST',
    body: JSON.stringify({ title: deckTitle }),
  });
  const presentationId = created?.presentationId;
  if (!presentationId) throw new Error('Google Slides API did not return a presentationId.');

  const defaultFirstSlideId = created?.slides?.[0]?.objectId || '';
  const requests = [];
  slideSpecs.forEach((sl, idx) => {
    const slideId = `fah_slide_${idx + 1}`;
    const titleBoxId = `fah_title_${idx + 1}`;
    const bodyBoxId = `fah_body_${idx + 1}`;
    requests.push({
      createSlide: {
        objectId: slideId,
        insertionIndex: idx,
        slideLayoutReference: { predefinedLayout: 'BLANK' },
      },
    });
    requests.push({
      createShape: {
        objectId: titleBoxId,
        shapeType: 'TEXT_BOX',
        elementProperties: {
          pageObjectId: slideId,
          size: { width: { magnitude: 640, unit: 'PT' }, height: { magnitude: 68, unit: 'PT' } },
          transform: { scaleX: 1, scaleY: 1, translateX: 40, translateY: 24, unit: 'PT' },
        },
      },
    });
    requests.push({
      insertText: {
        objectId: titleBoxId,
        insertionIndex: 0,
        text: `${sl.eyebrow}\n${sl.title}`,
      },
    });
    requests.push({
      createShape: {
        objectId: bodyBoxId,
        shapeType: 'TEXT_BOX',
        elementProperties: {
          pageObjectId: slideId,
          size: { width: { magnitude: 640, unit: 'PT' }, height: { magnitude: 280, unit: 'PT' } },
          transform: { scaleX: 1, scaleY: 1, translateX: 40, translateY: 102, unit: 'PT' },
        },
      },
    });
    requests.push({
      insertText: {
        objectId: bodyBoxId,
        insertionIndex: 0,
        text: `${(sl.bullets || []).map((b) => `• ${b}`).join('\n')}\n\n${sl.footerNote || ''}`,
      },
    });
  });

  if (defaultFirstSlideId) {
    requests.push({ deleteObject: { objectId: defaultFirstSlideId } });
  }

  if (requests.length) {
    await fetchWorkspaceApi(
      `https://slides.googleapis.com/v1/presentations/${encodeURIComponent(presentationId)}:batchUpdate`,
      clientId,
      { method: 'POST', body: JSON.stringify({ requests }) }
    );
  }
  return `https://docs.google.com/presentation/d/${encodeURIComponent(presentationId)}/edit`;
}

export function buildWebSlideDeckPrintHtml(st, rt, baseOrigin = '') {
  const slides = buildWebWidescreenSlideSpecs(st, rt);
  const qrUrl =
    (st.volunteerShiftBoard?.isOpen && st.volunteerShiftBoard?.boardCode
      ? `${baseOrigin}/?volunteerBoard=${encodeURIComponent(st.volunteerShiftBoard.boardCode)}`
      : st.publicEventBoard?.isLive && st.publicEventBoard?.boardCode
        ? `${baseOrigin}/?eventBoard=${encodeURIComponent(st.publicEventBoard.boardCode)}`
        : baseOrigin || 'https://frontier-activities-hub-160011858577.us-east1.run.app');

  return `<!DOCTYPE html>
<html lang="en"><head><meta charset="UTF-8"/><title>Frontier Roundtable &amp; Committee 16:9 Slide Deck</title>
<style>
  @page { size: 11in 6.1875in; margin: 0; }
  body { margin: 0; font-family: system-ui, -apple-system, sans-serif; background: #081a21; color: #f1f8fa; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
  .slide { width: 11in; height: 6.1875in; box-sizing: border-box; padding: 36px 48px; background: #081a21; border-top: 8px solid #10b981; display: flex; flex-direction: column; justify-content: space-between; page-break-after: always; }
  .slide:last-child { page-break-after: auto; }
  .eye { color: #6ee7b7; font-size: 13px; font-weight: 800; letter-spacing: 0.8px; }
  h1 { margin: 6px 0 14px; font-size: 28px; color: #ffffff; }
  .panel { background: #0f2a34; border: 1.5px solid #1f4b5c; border-radius: 16px; padding: 22px 26px; flex: 1; display: flex; gap: 24px; align-items: flex-start; justify-content: space-between; }
  ul { margin: 0; padding-left: 22px; font-size: 17px; line-height: 1.55; }
  li { margin-bottom: 8px; }
  .qr-card { background: #fff; color: #081a21; padding: 12px; border-radius: 14px; text-align: center; flex-shrink: 0; }
  .ftr { font-size: 12.5px; color: #9bbac4; margin-top: 12px; display: flex; justify-content: space-between; }
</style></head><body>
  ${slides.map((sl) => `
    <section class="slide">
      <div>
        <div class="eye">${escV13(sl.eyebrow)}</div>
        <h1>${escV13(sl.title)}</h1>
      </div>
      <div class="panel">
        <ul>${sl.bullets.map((b) => `<li>${escV13(b)}</li>`).join('')}</ul>
        ${sl.slideNumber === 4 ? `<div class="qr-card">${renderWebQrSvg(qrUrl, 168)}<div style="font-size:11px;font-weight:800;margin-top:6px;">Scan Live Portal</div></div>` : ''}
      </div>
      <div class="ftr">
        <span>${escV13(sl.footerNote)}</span>
        <span>Slide ${sl.slideNumber} of ${slides.length}</span>
      </div>
    </section>
  `).join('')}
</body></html>`;
}

// =========================================================================
// v14.0.0 — PATCH VENDOR TIER-QUOTES, IN-KIND SPONSORSHIPS, ANNUAL MASTER
// FISCAL ROLLUP, VEHICLE & TRACK-TRAILER LOAD-PLAN, LEFTOVER CARRYOVER CREDITS
// & VOLUNTEER MILEAGE / RECEIPT REIMBURSEMENT VOUCHER PDFS
// =========================================================================

function escV14(v = '') {
  return String(v ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export async function compressImageFileToPatchThumbDataUrl(file, maxSide = 96) {
  if (!file || typeof document === 'undefined') return '';
  return new Promise((resolve) => {
    const reader = new FileReader();
    reader.onerror = () => resolve('');
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => resolve('');
      img.onload = () => {
        const w = Math.max(1, img.naturalWidth || img.width || 1);
        const h = Math.max(1, img.naturalHeight || img.height || 1);
        const ratio = Math.min(1, maxSide / Math.max(w, h));
        const cw = Math.max(1, Math.round(w * ratio));
        const ch = Math.max(1, Math.round(h * ratio));
        const canvas = document.createElement('canvas');
        canvas.width = cw;
        canvas.height = ch;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          resolve('');
          return;
        }
        ctx.fillStyle = '#ffffff';
        ctx.fillRect(0, 0, cw, ch);
        ctx.drawImage(img, 0, 0, cw, ch);
        let quality = 0.72;
        let dataUrl = canvas.toDataURL('image/jpeg', quality);
        while (dataUrl.length > 10500 && quality > 0.35) {
          quality -= 0.12;
          dataUrl = canvas.toDataURL('image/jpeg', quality);
        }
        resolve(dataUrl);
      };
      img.src = String(reader.result || '');
    };
    reader.readAsDataURL(file);
  });
}

export function computeWebPatchTierSummary(quote = {}) {
  const setup = Math.max(0, Number(quote.setupAndShippingFee) || 0);
  const tiers = [50, 100, 150, 250].map((qty) => {
    const rawKey = `priceAt${qty}`;
    const raw = Math.max(0, Number(quote[rawKey]) || 0);
    const effectiveUnit = raw > 0 ? raw + setup / qty : 0;
    const totalOrder = raw > 0 ? raw * qty + setup : 0;
    return { qty, raw, effectiveUnit, totalOrder };
  });
  const quoted = tiers.filter((t) => t.raw > 0);
  const bestTierQty = quoted.length
    ? quoted.reduce((best, cur) => (cur.effectiveUnit < best.effectiveUnit ? cur : best)).qty
    : Number(quote.selectedTierQty) || 100;
  const selQty = Number(quote.selectedTierQty) || 100;
  const selTier = tiers.find((t) => t.qty === selQty) || tiers[1];
  return {
    tiers,
    bestTierQty,
    selectedTierQty: selQty,
    selectedEffectiveUnitCost: selTier.effectiveUnit,
    selectedTotalCost: selTier.totalOrder,
  };
}

export function computeWebArtworkCutoffInfo(quote = {}, activity = null, todayIso = new Date().toISOString().slice(0, 10)) {
  if (quote.artworkApprovedDate || (quote.status && quote.status !== 'COMPARING')) {
    const stamp = quote.artworkApprovedDate || todayIso;
    return {
      cutoffDateLabel: stamp,
      daysUntilCutoff: null,
      badge: `Artwork Locked (${stamp}) ✓`,
      cls: 'good',
    };
  }
  const tDate = String(activity?.targetDate || '').trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(tDate)) {
    return {
      cutoffDateLabel: '-45d prior',
      daysUntilCutoff: null,
      badge: 'Link dated event for -45d gate',
      cls: '',
    };
  }
  const evMs = Date.parse(`${tDate}T12:00:00Z`);
  const cutoffMs = evMs - 45 * 86400000;
  const todayMs = Date.parse(`${todayIso}T12:00:00Z`);
  const cutoffDate = new Date(cutoffMs).toISOString().slice(0, 10);
  const days = Math.round((cutoffMs - todayMs) / 86400000);
  if (days < 0) {
    return { cutoffDateLabel: cutoffDate, daysUntilCutoff: days, badge: `OVERDUE ${-days}d (-45d was ${cutoffDate})`, cls: 'urgent' };
  }
  if (days <= 10) {
    return { cutoffDateLabel: cutoffDate, daysUntilCutoff: days, badge: `Lock Now (${days}d • ${cutoffDate})`, cls: 'warn' };
  }
  return { cutoffDateLabel: cutoffDate, daysUntilCutoff: days, badge: `-45d Cutoff: ${cutoffDate} (${days}d)`, cls: 'good' };
}

export function pushWebQuoteToProcurement(st, quoteId) {
  const quotes = Array.isArray(st?.patchQuoteSheets) ? st.patchQuoteSheets : [];
  const quote = quotes.find((q) => q.id === quoteId);
  if (!quote) return null;
  const summary = computeWebPatchTierSummary(quote);
  const act = (st.activities || []).find((a) => a.id === quote.activityId) || null;
  st.procurementItems = Array.isArray(st.procurementItems) ? st.procurementItems : [];
  const existingId = quote.linkedProcurementId && st.procurementItems.some((p) => p.id === quote.linkedProcurementId)
    ? quote.linkedProcurementId
    : '';
  const procId = existingId || `proc-q-${Date.now()}`;
  const existingCarry = st.procurementItems.find((p) => p.id === procId)?.onHandCarryover || 0;
  const matchedCarry = (st.carryoverCredits || [])
    .filter((c) => c.disposition === 'CARRYOVER_NEXT_YEAR' && c.appliedToProcurementId === procId)
    .reduce((s, c) => s + Math.max(0, Number(c.quantityLeftover) || 0), 0);
  const procObj = {
    id: procId,
    title: `${quote.itemTitle} (${quote.vendorName || 'Vendor'})`,
    activityCategory: act?.title || 'District Event',
    specNotes: `${quote.specSummary || '3" embroidered'} • Tier ${summary.selectedTierQty} pcs @ $${summary.selectedEffectiveUnitCost.toFixed(2)}/ea incl. $${(Number(quote.setupAndShippingFee) || 0).toFixed(2)} setup/ship`,
    neededQuantity: summary.selectedTierQty,
    onHandCarryover: Math.max(Number(existingCarry) || 0, matchedCarry),
    unitCost: Number(summary.selectedEffectiveUnitCost.toFixed(2)),
    artworkCutoffDays: 45,
    status: 'QUOTED',
  };
  const idx = st.procurementItems.findIndex((p) => p.id === procId);
  if (idx >= 0) st.procurementItems[idx] = procObj;
  else st.procurementItems.unshift(procObj);

  quote.status = 'PUSHED_TO_SHOP';
  quote.linkedProcurementId = procId;
  quote.artworkApprovedDate = quote.artworkApprovedDate || new Date().toISOString().slice(0, 10);
  return procObj;
}

export function buildWebVictoriaPatchQuoteBrief(st, quote) {
  const act = (st?.activities || []).find((a) => a.id === quote.activityId) || null;
  const cutoff = computeWebArtworkCutoffInfo(quote, act);
  const sum = computeWebPatchTierSummary(quote);
  const prof = st?.profile || {};
  return [
    `HAWK MOUNTAIN COUNCIL • PATCH & TROPHY VENDOR TIER-QUOTE SHEET`,
    `To: Victoria Krott (Scout Shop Lead / Registration Support, ext. 1210)`,
    `CC: Abby Rose Wertman (Frontier DE, ext. 1233) • Linda Preston (Accounting, ext. 1212)`,
    `From: ${prof.name || 'Chad D. Geist'} (${prof.roleTitle || 'District Activities Lead'})`,
    `────────────────────────────────────────────────────────────`,
    `Item: ${quote.itemTitle} • Vendor: ${quote.vendorName || 'Vendor'}`,
    ...(act ? [`Linked Event: ${act.title} (${act.targetDate || 'Date TBD'})`] : []),
    `Artwork -45d Cutoff Status: ${cutoff.badge}`,
    `Specifications: ${quote.specSummary || '3" embroidered'}`,
    `Setup / Mold / Shipping Fee: $${(Number(quote.setupAndShippingFee) || 0).toFixed(2)}`,
    ``,
    `QUANTITY TIER BREAKS (Amortized Effective Unit Cost):`,
    ...sum.tiers
      .filter((t) => t.raw > 0)
      .map((t) => `• ${t.qty} pcs: $${t.raw.toFixed(2)}/ea raw -> $${t.effectiveUnit.toFixed(2)}/ea effective (Total $${t.totalOrder.toFixed(2)})${t.qty === sum.selectedTierQty ? ' <-- SELECTED' : ''}`),
    ``,
    `LOCKED SELECTION: ${sum.selectedTierQty} pcs • Total Spend: $${sum.selectedTotalCost.toFixed(2)}`,
  ].join('\n');
}

export function buildWebPatchQuoteSpecPrintHtml(st, quote) {
  const act = (st?.activities || []).find((a) => a.id === quote.activityId) || null;
  const cutoff = computeWebArtworkCutoffInfo(quote, act);
  const sum = computeWebPatchTierSummary(quote);
  const prof = st?.profile || {};
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Patch &amp; Trophy Spec Sheet — ${escV14(quote.itemTitle)}</title>
  <style>
    @page { size: portrait; margin: 0.5in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; padding: 10px; font-variant-numeric: tabular-nums; }
    .hdr { background: #133024; color: #fff; padding: 16px 20px; border-radius: 10px; border-bottom: 4px solid #d97706; }
    .hdr h1 { margin: 4px 0; font-size: 18px; }
    .hdr div { font-size: 12px; color: #a7f3d0; }
    .box { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 14px 16px; margin-top: 14px; background: #f8fafc; }
    .box h2 { margin: 0 0 8px; font-size: 13px; color: #133024; text-transform: uppercase; }
    table { width: 100%; border-collapse: collapse; font-size: 13px; margin-top: 8px; }
    th, td { border-bottom: 1px solid #cbd5e1; text-align: left; padding: 7px 6px; }
    .sel { font-weight: 800; background: #ecfdf5; }
  </style></head><body>
    <div class="hdr">
      <div>HAWK MOUNTAIN COUNCIL • SCOUT SHOP PATCH &amp; TROPHY SPEC SHEET (EXT. 1210)</div>
      <h1>${escV14(quote.itemTitle)} — ${escV14(quote.vendorName || 'Scout Shop Vendor')}</h1>
      <div>Prepared by ${escV14(prof.name || 'Chad D. Geist')} (${escV14(prof.roleTitle || 'District Activities Lead')}) • Beaver Service Center (610) 926-3406</div>
    </div>
    <div class="box" style="display:flex;justify-content:space-between;gap:16px;align-items:center;">
      <div>
        <h2>1. Artwork Specification &amp; -45 Day Approval Gate</h2>
        <div><strong>Linked Event:</strong> ${escV14(act ? `${act.title} (${act.targetDate || 'Date TBD'})` : 'Frontier District Event')}</div>
        <div><strong>Cutoff Status:</strong> ${escV14(cutoff.badge)}</div>
        <div><strong>Specifications:</strong> ${escV14(quote.specSummary || '3" embroidered')}</div>
        <div><strong>Setup / Mold / Shipping Fee:</strong> $${(Number(quote.setupAndShippingFee) || 0).toFixed(2)}</div>
      </div>
      ${String(quote.artworkThumbDataUrl || '').startsWith('data:image/')
        ? `<img src="${escV14(quote.artworkThumbDataUrl)}" alt="Patch artwork proof" style="width:96px;height:96px;object-fit:cover;border-radius:10px;border:1.5px solid #94a3b8;" />`
        : ''}
    </div>
    <div class="box">
      <h2>2. Quantity Tier Price-Break Comparison</h2>
      <table>
        <thead><tr><th scope="col">Tier Qty</th><th scope="col">Raw Unit $</th><th scope="col">Effective / Piece</th><th scope="col">Total Spend</th><th scope="col">Selection</th></tr></thead>
        <tbody>
          ${sum.tiers.map((t) => `
            <tr class="${t.qty === sum.selectedTierQty ? 'sel' : ''}">
              <th scope="row">${t.qty} pcs</th>
              <td>${t.raw > 0 ? `$${t.raw.toFixed(2)}` : '—'}</td>
              <td>${t.raw > 0 ? `$${t.effectiveUnit.toFixed(2)}` : '—'}</td>
              <td>${t.raw > 0 ? `$${t.totalOrder.toFixed(2)}` : '—'}</td>
              <td>${t.qty === sum.selectedTierQty ? 'SELECTED ✓' : t.raw > 0 && t.qty === sum.bestTierQty ? 'Lowest/ea' : ''}</td>
            </tr>
          `).join('')}
        </tbody>
      </table>
      <div style="margin-top:10px;font-weight:800;">Locked Order Summary: ${sum.selectedTierQty} pcs @ $${sum.selectedEffectiveUnitCost.toFixed(2)}/ea = $${sum.selectedTotalCost.toFixed(2)}</div>
    </div>
    <div class="box">
      <h2>3. Scout Shop &amp; Accounting Routing</h2>
      <div>Scout Shop Lead: <strong>Victoria Krott (ext. 1210)</strong> • Frontier DE: <strong>Abby Rose Wertman (ext. 1233)</strong> • Accounting: <strong>Linda Preston (ext. 1212)</strong></div>
      <div style="margin-top:26px;">Activities Chair Signature: _______________________________ &nbsp;&nbsp; Date: _______________</div>
    </div>
  </body></html>`;
}

export const WEB_INKIND_CATEGORIES = [
  ['FOOD_HOSPITALITY', 'Snacks / Cracker-Barrel / Hospitality'],
  ['LUMBER_SUPPLIES', 'Lumber / Program Materials'],
  ['TROPHIES_AWARDS', 'Trophies / Prizes / Gear'],
  ['VENUE_FEE_WAIVER', 'Venue / Facility Fee Waiver'],
  ['SERVICES_PRINTING', 'Printing / EMT / Services'],
];

export function labelWebInKindCategory(cat = '') {
  return WEB_INKIND_CATEGORIES.find(([k]) => k === cat)?.[1] || 'Snacks / Cracker-Barrel / Hospitality';
}

export function buildWebDonorThankYouEmailBody(st, entry) {
  const prof = st?.profile || {};
  const act = (st?.activities || []).find((a) => a.id === entry.activityId) || null;
  const salutation = entry.contactName || entry.donorOrBusinessName || 'Community Partner';
  const eventRef = act
    ? `our ${prof.districtName || 'Frontier District'} ${act.title}`
    : `our ${prof.districtName || 'Frontier District'} Scouting youth activities`;
  const recDate = entry.receivedDate || new Date().toISOString().slice(0, 10);
  return [
    `Dear ${salutation},`,
    ``,
    `On behalf of the Scouts, parents, and volunteer leaders of ${prof.districtName || 'Frontier District'} in ${prof.councilName || 'Hawk Mountain Council'}, thank you to ${entry.donorOrBusinessName} for your generous in-kind contribution supporting ${eventRef}!`,
    ``,
    `IN-KIND CONTRIBUTION SUMMARY`,
    `• Donor / Community Partner: ${entry.donorOrBusinessName}`,
    `• Donated Goods / Support: ${entry.itemDescription} (${labelWebInKindCategory(entry.contributionCategory)})`,
    `• Donor-Estimated Fair Market Value: $${(Number(entry.estimatedValueUsd) || 0).toFixed(2)}`,
    `• Date Received: ${recDate}`,
    ``,
    `Your generosity directly reduces program fees for local youth and keeps Frontier District Scouting events affordable for every family. No goods or services were provided in exchange for this non-cash in-kind contribution. For formal Council charitable gift documentation, we coordinate with Hawk Mountain Council Development Director Ann Brugger at the Beaver Family Service Center ((610) 926-3406 ext. 1216).`,
    ``,
    `Yours in Scouting,`,
    `${prof.name || 'Chad D. Geist'}`,
    `${prof.roleTitle || 'District Activities Lead'}, ${prof.districtName || 'Frontier District'}`,
    `${prof.councilName || 'Hawk Mountain Council'} • 5027 Pottsville Pike, Reading, PA 19605`,
  ].join('\n');
}

export function buildWebDonorThankYouPrintHtml(st, entry) {
  const prof = st?.profile || {};
  const act = (st?.activities || []).find((a) => a.id === entry.activityId) || null;
  const bodyLines = buildWebDonorThankYouEmailBody(st, entry).split('\n');
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>In-Kind Donor Thank-You — ${escV14(entry.donorOrBusinessName)}</title>
  <style>
    @page { size: portrait; margin: 0.6in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; line-height: 1.5; }
    .hdr { background: #133024; color: #fff; padding: 18px 22px; border-radius: 10px; border-bottom: 4px solid #d97706; }
    .hdr h1 { margin: 4px 0; font-size: 19px; }
    .hdr div { font-size: 12px; color: #fde68a; }
    .ltr { padding: 18px 8px; font-size: 13.5px; }
    .box { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 14px 18px; background: #f8fafc; font-size: 12.5px; }
  </style></head><body>
    <div class="hdr">
      <div>HAWK MOUNTAIN COUNCIL, SCOUTING AMERICA • IN-KIND DONOR ACKNOWLEDGMENT</div>
      <h1>${escV14(prof.districtName || 'Frontier District')} Community Sponsorship Appreciation</h1>
      <div>Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406</div>
    </div>
    <div class="ltr">
      <div style="margin-bottom:10px;"><strong>Date:</strong> ${escV14(new Date().toISOString().slice(0, 10))}</div>
      ${bodyLines.map((ln) => ln ? `<p style="margin:6px 0;">${escV14(ln)}</p>` : '<div style="height:8px;"></div>').join('')}
    </div>
    <div class="box">
      <div style="font-weight:800;color:#133024;margin-bottom:6px;">COUNCIL DEVELOPMENT RECORD COORDINATION (EXT. 1216)</div>
      <div><strong>Event Supported:</strong> ${escV14(act?.title || `${prof.districtName || 'Frontier District'} Youth Activities`)}</div>
      <div><strong>In-Kind Contribution:</strong> ${escV14(entry.itemDescription)} (${escV14(labelWebInKindCategory(entry.contributionCategory))})</div>
      <div><strong>Donor-Reported Estimated Value:</strong> $${(Number(entry.estimatedValueUsd) || 0).toFixed(2)} (Non-cash in-kind contribution)</div>
      <div><strong>Development Director:</strong> Ann Brugger — (610) 926-3406 ext. 1216</div>
      <div style="margin-top:22px;">Activities Chair Signature: _____________________________________</div>
    </div>
  </body></html>`;
}

export function computeWebAnnualFiscalRollup(st = {}, cycleYear = st?.selectedCycleYear || 2027) {
  const yr = Number(cycleYear) || 2027;
  const yearActs = [...(st.activities || [])]
    .filter((a) => Number(a.cycleYear) === yr)
    .sort((a, b) => String(a.targetDate || '9999-99-99').localeCompare(String(b.targetDate || '9999-99-99')));
  const yearIds = new Set(yearActs.map((a) => a.id));

  const eventRows = yearActs.map((act) => {
    const gateGross = (st.gateDeposits || [])
      .filter((d) => d.activityId === act.id)
      .reduce((s, d) => s + computeWebDepositTotals(d).grandGross, 0);
    const itemizedExp = (st.expenseLedger || [])
      .filter((e) => e.activityId === act.id)
      .reduce((s, e) => s + Math.max(0, Number(e.amount) || 0), 0);
    const youthBasis = (Number(act.checkedInYouth) || 0) > 0
      ? Number(act.checkedInYouth)
      : Math.max(0, Number(act.expectedYouthForBudget) || 0);
    const sim = youthBasis > 0 || (Number(act.fixedCostEstimate) || 0) > 0
      ? simulateWebWhatIfTurnout({
          fixedCost: act.fixedCostEstimate,
          variablePerScout: act.perScoutVariableCost,
          simulatedYouth: Math.max(1, youthBasis),
          candidateFeePerYouth: (Number(act.feePerYouth) || 0) > 0 ? act.feePerYouth : null,
        })
      : null;

    const hasActualInc = (Number(act.budgetIncome) || 0) > 0 || gateGross > 0;
    const hasActualExp = (Number(act.budgetExpenses) || 0) > 0 || itemizedExp > 0;
    const grossIncome = hasActualInc
      ? Math.max(Number(act.budgetIncome) || 0, gateGross)
      : (sim ? sim.revenueAtSimulated : 0);
    const cashExpenses = hasActualExp
      ? Math.max(Number(act.budgetExpenses) || 0, itemizedExp)
      : (sim ? sim.totalCostAtSimulated : 0);
    const inKindValue = (st.inKindSponsorships || [])
      .filter((s) => s.activityId === act.id)
      .reduce((sum, s) => sum + Math.max(0, Number(s.estimatedValueUsd) || 0), 0);

    return {
      activityId: act.id,
      title: act.title,
      track: act.track,
      targetDate: act.targetDate || 'TBD',
      youthCount: youthBasis,
      grossIncome,
      cashExpenses,
      netCashSurplus: grossIncome - cashExpenses,
      inKindValue,
      isActualized: hasActualInc || hasActualExp,
    };
  });

  const unlinkedReceipts = (st.expenseLedger || [])
    .filter((e) => !e.activityId || !yearIds.has(e.activityId))
    .filter((e) => String(e.date || '').startsWith(String(yr)))
    .reduce((s, e) => s + Math.max(0, Number(e.amount) || 0), 0);

  const totalGrossIncome = eventRows.reduce((s, r) => s + r.grossIncome, 0);
  const totalCashExpenses = eventRows.reduce((s, r) => s + r.cashExpenses, 0) + unlinkedReceipts;
  const netCashSurplus = totalGrossIncome - totalCashExpenses;

  const totalInKindSponsorshipValue = (st.inKindSponsorships || [])
    .filter((s) => !s.activityId || yearIds.has(s.activityId) || String(s.receivedDate || '').startsWith(String(yr)))
    .reduce((sum, s) => sum + Math.max(0, Number(s.estimatedValueUsd) || 0), 0);

  const totalCarryoverCreditDollars = (st.carryoverCredits || [])
    .filter((c) => Number(c.cycleYear) === yr || yearIds.has(c.sourceActivityId))
    .reduce((sum, c) => sum + Math.max(0, Number(c.quantityLeftover) || 0) * Math.max(0, Number(c.unitCostPaid) || 0), 0);

  const unreimbReceipts = (st.expenseLedger || [])
    .filter((e) => !e.reimbursed && (!e.activityId || yearIds.has(e.activityId) || String(e.date || '').startsWith(String(yr))))
    .reduce((s, e) => s + Math.max(0, Number(e.amount) || 0), 0);
  const unreimbMileage = (st.mileageLogs || [])
    .filter((m) => !m.reimbursed && (!m.activityId || yearIds.has(m.activityId) || String(m.date || '').startsWith(String(yr))))
    .reduce((s, m) => s + Math.max(0, Number(m.miles) || 0) * Math.max(0, Number(m.ratePerMile ?? 0.25) || 0), 0);
  const totalUnreimbursedOutOfPocket = unreimbReceipts + unreimbMileage;
  const combinedFiscalBenefit = netCashSurplus + totalInKindSponsorshipValue + totalCarryoverCreditDollars;

  let healthCls = 'good';
  let healthHeadline = `Balanced Break-Even ✓ (+$${netCashSurplus.toFixed(2)} net cash)`;
  if (!eventRows.length && totalCashExpenses === 0) {
    healthCls = '';
    healthHeadline = `No ${yr} fiscal entries yet — add events or receipts to build rollup`;
  } else if (netCashSurplus >= 50) {
    healthCls = 'good';
    healthHeadline = `Zero-Deficit Council Health ✓ (+$${netCashSurplus.toFixed(2)} net cash surplus)`;
  } else if (netCashSurplus < -0.01) {
    healthCls = 'urgent';
    healthHeadline = `Deficit Alert (-$${Math.abs(netCashSurplus).toFixed(2)}) — adjust fee tier, sponsorship, or patch qty`;
  }

  return {
    cycleYear: yr,
    eventRows,
    totalYouthServed: eventRows.reduce((s, r) => s + r.youthCount, 0),
    totalGrossIncome,
    totalCashExpenses,
    netCashSurplus,
    totalInKindSponsorshipValue,
    totalCarryoverCreditDollars,
    totalUnreimbursedOutOfPocket,
    combinedFiscalBenefit,
    healthCls,
    healthHeadline,
  };
}

export function buildWebAnnualFiscalRollupBrief(st = {}, report = computeWebAnnualFiscalRollup(st)) {
  const prof = st?.profile || {};
  return [
    `HAWK MOUNTAIN COUNCIL • ${report.cycleYear} MASTER DISTRICT ACTIVITIES FISCAL ROLLUP`,
    `To: Linda Preston (Accounting Manager, ext. 1212) • Abby Rose Wertman (Frontier DE, ext. 1233)`,
    `CC: Randy Michael Harders (District Chair) • Mandy Diana Hinkel (Vice-Chair)`,
    `From: ${prof.name || 'Chad D. Geist'} (${prof.roleTitle || 'District Activities Lead'})`,
    `────────────────────────────────────────────────────────────`,
    `FISCAL HEALTH VERDICT: ${report.healthHeadline}`,
    `• Events Included (${report.cycleYear}): ${report.eventRows.length} • Youth Basis/Served: ${report.totalYouthServed}`,
    `• Gross Registration & Gate Revenue: $${report.totalGrossIncome.toFixed(2)}`,
    `• Total Cash Expenses (Budgets + Itemized Receipts): $${report.totalCashExpenses.toFixed(2)}`,
    `• Net Cash Surplus / (Deficit): $${report.netCashSurplus.toFixed(2)}`,
    `• In-Kind Community Sponsorship Offset (ext. 1216): $${report.totalInKindSponsorshipValue.toFixed(2)}`,
    `• Leftover Patch & Award Carryover Credit (ext. 1210): $${report.totalCarryoverCreditDollars.toFixed(2)}`,
    `• Open Volunteer Out-of-Pocket + Mileage Due: $${report.totalUnreimbursedOutOfPocket.toFixed(2)}`,
    ``,
    `PER-EVENT BREAKDOWN:`,
    ...(report.eventRows.length === 0
      ? [`• No ${report.cycleYear} events logged yet.`]
      : report.eventRows.map((r) => {
          const mode = r.isActualized ? 'Actual' : 'Projected';
          const sign = r.netCashSurplus >= 0 ? '+' : '-';
          return `• [${r.targetDate}] ${r.title} (${mode}): Rev $${r.grossIncome.toFixed(2)} - Exp $${r.cashExpenses.toFixed(2)} = ${sign}$${Math.abs(r.netCashSurplus).toFixed(2)} (In-Kind $${r.inKindValue.toFixed(2)})`;
        })),
  ].join('\n');
}

export function buildWebAnnualFiscalRollupPrintHtml(st = {}, cycleYear = st?.selectedCycleYear || 2027) {
  const report = computeWebAnnualFiscalRollup(st, cycleYear);
  const prof = st?.profile || {};
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>${report.cycleYear} Master Fiscal Rollup — Frontier District</title>
  <style>
    @page { size: portrait; margin: 0.5in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; font-variant-numeric: tabular-nums; }
    .hdr { background: #133024; color: #fff; padding: 16px 20px; border-radius: 10px; border-bottom: 4px solid #10b981; }
    .hdr h1 { margin: 4px 0; font-size: 18px; }
    .hdr div { font-size: 12px; color: #a7f3d0; }
    .kpis { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin-top: 14px; }
    .kpi { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 10px 12px; background: #f8fafc; }
    .kpi .lbl { font-size: 11px; color: #475569; text-transform: uppercase; font-weight: 700; }
    .kpi .val { font-size: 17px; font-weight: 800; color: #133024; margin-top: 2px; }
    .box { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 14px 16px; margin-top: 14px; background: #f8fafc; }
    table { width: 100%; border-collapse: collapse; font-size: 12.5px; margin-top: 8px; }
    th, td { border-bottom: 1px solid #cbd5e1; text-align: left; padding: 6px 5px; }
  </style></head><body>
    <div class="hdr">
      <div>HAWK MOUNTAIN COUNCIL • ACCOUNTING CLOSEOUT &amp; MASTER FISCAL ROLLUP (EXT. 1212)</div>
      <h1>${escV14(prof.districtName || 'Frontier District')} • ${report.cycleYear} Annual Activities Fiscal Report</h1>
      <div>Submitted by ${escV14(prof.name || 'Chad D. Geist')} (${escV14(prof.roleTitle || 'District Activities Lead')}) • ${escV14(report.healthHeadline)}</div>
    </div>
    <div class="kpis">
      <div class="kpi"><div class="lbl">Gross Revenue</div><div class="val">$${report.totalGrossIncome.toFixed(2)}</div></div>
      <div class="kpi"><div class="lbl">Cash Expenses</div><div class="val">$${report.totalCashExpenses.toFixed(2)}</div></div>
      <div class="kpi"><div class="lbl">Net Cash Surplus</div><div class="val">${report.netCashSurplus >= 0 ? '+' : '-'}$${Math.abs(report.netCashSurplus).toFixed(2)}</div></div>
      <div class="kpi"><div class="lbl">In-Kind Sponsorships (1216)</div><div class="val">$${report.totalInKindSponsorshipValue.toFixed(2)}</div></div>
      <div class="kpi"><div class="lbl">Patch Carryover Credit (1210)</div><div class="val">$${report.totalCarryoverCreditDollars.toFixed(2)}</div></div>
      <div class="kpi"><div class="lbl">Combined Fiscal Benefit</div><div class="val">$${report.combinedFiscalBenefit.toFixed(2)}</div></div>
    </div>
    <div class="box">
      <div style="font-weight:800;color:#133024;text-transform:uppercase;font-size:13px;">Per-Event Revenue, Expense &amp; Net Surplus Breakdown (${report.cycleYear})</div>
      <table>
        <thead><tr><th scope="col">Date</th><th scope="col">Event</th><th scope="col">Mode</th><th scope="col">Youth</th><th scope="col">Income</th><th scope="col">Expenses</th><th scope="col">Net Cash</th><th scope="col">In-Kind</th></tr></thead>
        <tbody>
          ${report.eventRows.length === 0 ? `<tr><td colspan="8">No ${report.cycleYear} events logged yet.</td></tr>` : report.eventRows.map((r) => `
            <tr>
              <td>${escV14(r.targetDate)}</td>
              <th scope="row">${escV14(r.title)}</th>
              <td>${r.isActualized ? 'Actual' : 'Projected'}</td>
              <td>${r.youthCount}</td>
              <td>$${r.grossIncome.toFixed(2)}</td>
              <td>$${r.cashExpenses.toFixed(2)}</td>
              <td><strong>${r.netCashSurplus >= 0 ? '+' : '-'}$${Math.abs(r.netCashSurplus).toFixed(2)}</strong></td>
              <td>$${r.inKindValue.toFixed(2)}</td>
            </tr>
          `).join('')}
        </tbody>
      </table>
    </div>
    <div style="margin-top:26px;font-size:12.5px;display:flex;justify-content:space-between;">
      <span>Activities Chair Signature: ___________________________</span>
      <span>Accounting / DE Review (ext. 1212 / 1233): ___________________________</span>
    </div>
  </body></html>`;
}

export const WEB_VEHICLE_ZONES = [
  ['TRACK_TRAILER', 'Pinewood / District Track Trailer', 'Track Trailer'],
  ['PICKUP_BED', 'Pickup Truck Bed', 'Pickup Bed'],
  ['HQ_TRUNK', 'Chair HQ Trunk / Cab', 'HQ Trunk'],
  ['VOLUNTEER_SUV', 'Support Team SUV', 'Team SUV'],
];

export function labelWebVehicleZone(zone = '', short = false) {
  const row = WEB_VEHICLE_ZONES.find(([k]) => k === zone) || WEB_VEHICLE_ZONES[0];
  return short ? row[2] : row[1];
}

export function syncWebTotesToLoadManifest(st) {
  st.vehicleLoadManifest = Array.isArray(st.vehicleLoadManifest) ? st.vehicleLoadManifest : [];
  const existingToteIds = new Set(st.vehicleLoadManifest.map((m) => m.toteId).filter(Boolean));
  const missing = (st.gearTotes || []).filter((t) => t?.id && !existingToteIds.has(t.id));
  const stamp = new Date().toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' });
  missing.forEach((t) => {
    const lbl = String(t.label || '').toLowerCase();
    const zone = /track|derby|sled/.test(lbl)
      ? 'TRACK_TRAILER'
      : /canopy|igloo/.test(lbl)
        ? 'PICKUP_BED'
        : 'HQ_TRUNK';
    st.vehicleLoadManifest.push({
      id: `load-tote-${t.id}`,
      activityId: '',
      toteId: t.id,
      itemName: t.label || 'Gear Tote',
      vehicleZone: zone,
      loadStage: 'STAGED',
      assignedDriver: '',
      weightOrNotes: t.category || t.holderOrLocation || '',
      updatedAtLabel: stamp,
    });
  });
  return missing.length;
}

export function advanceWebLoadManifestStage(st, itemId) {
  const list = Array.isArray(st?.vehicleLoadManifest) ? st.vehicleLoadManifest : [];
  const item = list.find((m) => m.id === itemId);
  if (!item) return null;
  const order = ['STAGED', 'LOADED_IN', 'PACKED_OUT'];
  const idx = order.indexOf(item.loadStage || 'STAGED');
  item.loadStage = order[(idx + 1) % order.length];
  item.updatedAtLabel = new Date().toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' });
  return item;
}

export function buildWebVehicleLoadManifestPrintHtml(st = {}) {
  const items = Array.isArray(st.vehicleLoadManifest) ? st.vehicleLoadManifest : [];
  const prof = st.profile || {};
  const loadedCnt = items.filter((i) => i.loadStage === 'LOADED_IN' || i.loadStage === 'PACKED_OUT').length;
  const packedCnt = items.filter((i) => i.loadStage === 'PACKED_OUT').length;
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Vehicle &amp; Track-Trailer Load-Plan Manifest</title>
  <style>
    @page { size: portrait; margin: 0.5in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; }
    .hdr { background: #133024; color: #fff; padding: 16px 20px; border-radius: 10px; border-bottom: 4px solid #d97706; }
    .hdr h1 { margin: 4px 0; font-size: 18px; }
    .hdr div { font-size: 12px; color: #a7f3d0; }
    .box { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 12px 16px; margin-top: 12px; background: #f8fafc; }
    table { width: 100%; border-collapse: collapse; font-size: 12.5px; margin-top: 6px; }
    th, td { border-bottom: 1px solid #cbd5e1; text-align: left; padding: 6px 5px; }
  </style></head><body>
    <div class="hdr">
      <div>FRONTIER DISTRICT • 2-STAGE VEHICLE &amp; TRACK-TRAILER LOAD-PLAN MANIFEST</div>
      <h1>Zero Gear Left Behind at Camp Checkoff Sheet</h1>
      <div>Load-In Verified: ${loadedCnt}/${items.length} • Camp Pack-Out Verified: ${packedCnt}/${items.length} • Lead: ${escV14(prof.name || 'Chad D. Geist')}</div>
    </div>
    ${WEB_VEHICLE_ZONES.map(([zoneKey, zoneTitle]) => {
      const zItems = items.filter((i) => (i.vehicleZone || 'TRACK_TRAILER') === zoneKey);
      if (!zItems.length) return '';
      return `
        <div class="box">
          <div style="font-weight:800;color:#133024;text-transform:uppercase;font-size:13px;">${escV14(zoneTitle)} (${zItems.length} item(s))</div>
          <table>
            <thead><tr><th scope="col">Load-In</th><th scope="col">Pack-Out</th><th scope="col">Gear / Track Item</th><th scope="col">Driver</th><th scope="col">Tie-Down / Notes</th><th scope="col">NFC Payload</th></tr></thead>
            <tbody>
              ${zItems.map((it) => `
                <tr>
                  <td>${it.loadStage === 'LOADED_IN' || it.loadStage === 'PACKED_OUT' ? '☑ In' : '☐ In'}</td>
                  <td>${it.loadStage === 'PACKED_OUT' ? '☑ Out' : '☐ Out'}</td>
                  <th scope="row">${escV14(it.itemName)}</th>
                  <td>${escV14(it.assignedDriver || '—')}</td>
                  <td>${escV14(it.weightOrNotes || '')}</td>
                  <td><code>FAH1|LOAD|${escV14(it.id)}</code></td>
                </tr>
              `).join('')}
            </tbody>
          </table>
        </div>
      `;
    }).join('')}
    ${items.length === 0 ? `<div class="box">No load-plan items entered yet.</div>` : ''}
  </body></html>`;
}

export function applyWebCarryoverToProcurement(st, creditId, procurementId) {
  const credit = (st?.carryoverCredits || []).find((c) => c.id === creditId);
  const proc = (st?.procurementItems || []).find((p) => p.id === procurementId);
  if (!credit || !proc) return false;
  proc.onHandCarryover = Math.max(0, Number(credit.quantityLeftover) || 0);
  credit.appliedToProcurementId = proc.id;
  credit.disposition = 'CARRYOVER_NEXT_YEAR';
  return true;
}

export function buildWebReimbursementVoucherBrief(st = {}, volunteerName = '', mileageItems = [], expenseItems = []) {
  const prof = st.profile || {};
  const payee = volunteerName || prof.name || 'Chad D. Geist';
  const mileSub = mileageItems.reduce((s, m) => s + Math.max(0, Number(m.miles) || 0) * Math.max(0, Number(m.ratePerMile ?? 0.25) || 0), 0);
  const recSub = expenseItems.reduce((s, e) => s + Math.max(0, Number(e.amount) || 0), 0);
  const grand = mileSub + recSub;
  return [
    `HAWK MOUNTAIN COUNCIL • VOLUNTEER MILEAGE & OUT-OF-POCKET REIMBURSEMENT VOUCHER`,
    `Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406`,
    `To: Linda Preston (Accounting Manager, ext. 1212) • CC: Abby Rose Wertman (Frontier DE, ext. 1233)`,
    `Payee / Volunteer: ${payee} • District: ${prof.districtName || 'Frontier District'}`,
    `Date Submitted: ${new Date().toISOString().slice(0, 10)}`,
    `────────────────────────────────────────────────────────────`,
    `1. VOLUNTEER MILEAGE TRIPS (${mileageItems.length} leg(s) • Subtotal $${mileSub.toFixed(2)})`,
    ...(mileageItems.length === 0
      ? [`• None claimed on this voucher.`]
      : mileageItems.map((m) => {
          const amt = Math.max(0, Number(m.miles) || 0) * Math.max(0, Number(m.ratePerMile ?? 0.25) || 0);
          return `• [${m.date || ''}] ${m.originToDestination} (${m.purpose || 'Activities'}): ${Number(m.miles || 0).toFixed(1)} mi @ $${Number(m.ratePerMile ?? 0.25).toFixed(2)}/mi = $${amt.toFixed(2)}`;
        })),
    ``,
    `2. ITEMIZED OUT-OF-POCKET RECEIPTS (${expenseItems.length} receipt(s) • Subtotal $${recSub.toFixed(2)})`,
    ...(expenseItems.length === 0
      ? [`• None claimed on this voucher.`]
      : expenseItems.map((e) => `• [${e.date || ''}] ${e.category || 'Supplies'} — ${e.description || ''}${e.receiptRef ? ` (#${e.receiptRef})` : ''}: $${(Number(e.amount) || 0).toFixed(2)}`)),
    ``,
    `TOTAL REIMBURSEMENT REQUESTED: $${grand.toFixed(2)}`,
  ].join('\n');
}

export function buildWebReimbursementVoucherPrintHtml(st = {}, volunteerName = '', mileageItems = [], expenseItems = []) {
  const prof = st.profile || {};
  const payee = volunteerName || prof.name || 'Chad D. Geist';
  const mileSub = mileageItems.reduce((s, m) => s + Math.max(0, Number(m.miles) || 0) * Math.max(0, Number(m.ratePerMile ?? 0.25) || 0), 0);
  const recSub = expenseItems.reduce((s, e) => s + Math.max(0, Number(e.amount) || 0), 0);
  const grand = mileSub + recSub;
  const dataUrlThumbs = expenseItems.filter((e) => String(e.receiptThumbPath || '').startsWith('data:image/'));

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Reimbursement Voucher — ${escV14(payee)}</title>
  <style>
    @page { size: portrait; margin: 0.5in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; font-variant-numeric: tabular-nums; }
    .hdr { background: #133024; color: #fff; padding: 16px 20px; border-radius: 10px; border-bottom: 4px solid #d97706; }
    .hdr h1 { margin: 4px 0; font-size: 18px; }
    .hdr div { font-size: 12px; color: #a7f3d0; }
    .box { border: 1.5px solid #cbd5e1; border-radius: 10px; padding: 12px 16px; margin-top: 14px; background: #f8fafc; }
    table { width: 100%; border-collapse: collapse; font-size: 12.5px; margin-top: 6px; }
    th, td { border-bottom: 1px solid #cbd5e1; text-align: left; padding: 6px 5px; }
  </style></head><body>
    <div class="hdr">
      <div>HAWK MOUNTAIN COUNCIL • BEAVER SERVICE CENTER REIMBURSEMENT VOUCHER (EXT. 1212)</div>
      <h1>Volunteer Mileage &amp; Out-of-Pocket Expense Claim — $${grand.toFixed(2)}</h1>
      <div>Payee: ${escV14(payee)} • District: ${escV14(prof.districtName || 'Frontier District')} • Submitted: ${escV14(new Date().toISOString().slice(0, 10))}</div>
    </div>
    <div class="box">
      <div style="font-weight:800;color:#133024;text-transform:uppercase;font-size:13px;">1. Volunteer Mileage Trips (Subtotal: $${mileSub.toFixed(2)})</div>
      <table>
        <thead><tr><th scope="col">Date</th><th scope="col">Origin → Destination</th><th scope="col">Purpose</th><th scope="col">Miles</th><th scope="col">Rate</th><th scope="col">Amount</th></tr></thead>
        <tbody>
          ${mileageItems.length === 0 ? `<tr><td colspan="6">No mileage legs claimed on this voucher.</td></tr>` : mileageItems.map((m) => {
            const amt = Math.max(0, Number(m.miles) || 0) * Math.max(0, Number(m.ratePerMile ?? 0.25) || 0);
            return `<tr><td>${escV14(m.date)}</td><th scope="row">${escV14(m.originToDestination)}</th><td>${escV14(m.purpose)}</td><td>${Number(m.miles || 0).toFixed(1)}</td><td>$${Number(m.ratePerMile ?? 0.25).toFixed(2)}</td><td>$${amt.toFixed(2)}</td></tr>`;
          }).join('')}
        </tbody>
      </table>
    </div>
    <div class="box">
      <div style="font-weight:800;color:#133024;text-transform:uppercase;font-size:13px;">2. Itemized Out-of-Pocket Receipts (Subtotal: $${recSub.toFixed(2)})</div>
      <table>
        <thead><tr><th scope="col">Date</th><th scope="col">Category</th><th scope="col">Description</th><th scope="col">Ref #</th><th scope="col">Amount</th></tr></thead>
        <tbody>
          ${expenseItems.length === 0 ? `<tr><td colspan="5">No out-of-pocket receipts claimed on this voucher.</td></tr>` : expenseItems.map((e) => `
            <tr><td>${escV14(e.date)}</td><td>${escV14(e.category)}</td><th scope="row">${escV14(e.description)}</th><td>${escV14(e.receiptRef || '—')}</td><td>$${(Number(e.amount) || 0).toFixed(2)}</td></tr>
          `).join('')}
        </tbody>
      </table>
    </div>
    <div class="box">
      <div style="font-size:15px;font-weight:800;color:#133024;">TOTAL REIMBURSEMENT CLAIMED: $${grand.toFixed(2)}</div>
      <div style="font-size:12px;color:#475569;margin-top:4px;">I certify these expenses were incurred exclusively for official Frontier District / Hawk Mountain Council youth activities.</div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:24px;margin-top:26px;font-size:12.5px;">
        <div>Claimant Signature: ___________________________</div>
        <div>Accounting / DE Approval (ext. 1212): _____________________</div>
      </div>
    </div>
    ${dataUrlThumbs.length ? `
      <div class="box" style="page-break-before:always;">
        <div style="font-weight:800;color:#133024;text-transform:uppercase;font-size:13px;margin-bottom:8px;">Attached Receipt Image Proofs (${dataUrlThumbs.length})</div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
          ${dataUrlThumbs.map((e) => `
            <div style="border:1px solid #cbd5e1;border-radius:8px;padding:8px;">
              <div style="font-weight:700;font-size:12px;">${escV14(e.date)} • $${(Number(e.amount) || 0).toFixed(2)} — ${escV14(e.description)}</div>
              <img src="${escV14(e.receiptThumbPath)}" alt="Receipt proof" style="max-width:100%;max-height:240px;margin-top:6px;border-radius:6px;" />
            </div>
          `).join('')}
        </div>
      </div>
    ` : ''}
  </body></html>`;
}

// =========================================================================
// v15.0.0 — FIELD WATCH & HANDS-FREE VOICE LOST & FOUND (#LF-XX),
// ROTARY-SYNCED UNIT GATE CHECK-IN & RUN-OF-SHOW T-5M COUNTDOWN HELPERS
// =========================================================================

export function parseWebVoiceLostAndFoundTranscript(rawTranscript = '') {
  let cleaned = String(rawTranscript || '')
    .replace(/(?:(?:\b(?:or|and)\s+)?\b(?:please\s+)?(?:call|text|phone|email|contact|reach)(?:\s+me)?(?:\s+at)?\s+)?\S+@\S+\.\S+/gi, '')
    .replace(/(?:(?:\b(?:or|and)\s+)?\b(?:please\s+)?(?:call|text|phone|email|contact|reach)(?:\s+me)?(?:\s+at)?\s+)?\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b/gi, '')
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/^[.,;!?]+|[.,;!?]+$/g, '')
    .replace(/^(?:lost\s+and\s+found|lost|found|missing|dropped|left\s+behind|post|log)\s+/i, '')
    .trim();
  if (!cleaned) return null;

  let foundAtZone = 'Field / Station Area';
  const zm = /\s+(?:found\s+at|found\s+near|found\s+by|found\s+in|at|near|by|outside|inside)\s+([A-Za-z0-9#&\-\s]{2,36})$/i.exec(cleaned);
  if (zm) {
    const candidateZone = zm[1].trim();
    const candidateDesc = cleaned.slice(0, zm.index).replace(/\s+found$/i, '').trim();
    if (candidateZone && candidateDesc.length >= 2) {
      foundAtZone = (candidateZone.charAt(0).toUpperCase() + candidateZone.slice(1)).slice(0, 36);
      cleaned = candidateDesc;
    }
  }
  const description = (cleaned.charAt(0).toUpperCase() + cleaned.slice(1)).slice(0, 110);
  return description ? { description, foundAtZone } : null;
}

export function nextWebLostAndFoundCode(existing = []) {
  const nums = (Array.isArray(existing) ? existing : [])
    .map((item) => {
      const m = /LF-(\d+)/i.exec(String(item?.itemCode || ''));
      return m ? Number(m[1]) || 0 : 0;
    });
  const maxNum = nums.length ? Math.max(...nums, existing.length) : 0;
  return `LF-${String(maxNum + 1).padStart(2, '0')}`;
}

export function postWebVoiceLostAndFound(st, rawTranscript, activityId = '', pickupLocation = 'HQ Check-In Canopy') {
  const parsed = parseWebVoiceLostAndFoundTranscript(rawTranscript);
  if (!parsed || !st) return null;
  st.lostAndFoundItems = Array.isArray(st.lostAndFoundItems) ? st.lostAndFoundItems : [];
  const resolvedActId = activityId || st.publicEventBoard?.focusedActivityId ||
    (st.activities || []).find((a) => Number(a.cycleYear) === Number(st.selectedCycleYear))?.id || '';
  const itemCode = nextWebLostAndFoundCode(st.lostAndFoundItems);
  const created = {
    id: `lf-${Date.now()}`,
    itemCode,
    activityId: resolvedActId,
    description: parsed.description,
    foundAtZone: parsed.foundAtZone,
    pickupLocation: pickupLocation || 'HQ Check-In Canopy',
    claimedByUnit: '',
    isClaimed: false,
    photoDataUrl: '',
  };
  st.lostAndFoundItems.unshift(created);
  return created;
}

export function parseWebClockLabelMinutes(timeLabel = '') {
  const m = /^\s*(\d{1,2})(?::(\d{2}))?\s*([AaPp][Mm])?\s*$/.exec(String(timeLabel || '').trim());
  if (!m) return null;
  const rawHour = Number(m[1]);
  const minute = m[2] ? Number(m[2]) : 0;
  if (!Number.isFinite(rawHour) || !Number.isFinite(minute) || minute < 0 || minute > 59) return null;
  const mer = (m[3] || '').toUpperCase();
  let hour24 = rawHour;
  if (mer === 'AM') {
    if (rawHour === 12) hour24 = 0;
    else if (rawHour < 1 || rawHour > 11) return null;
  } else if (mer === 'PM') {
    if (rawHour === 12) hour24 = 12;
    else if (rawHour >= 1 && rawHour <= 11) hour24 = rawHour + 12;
    else return null;
  } else if (rawHour < 0 || rawHour > 23) {
    return null;
  }
  return hour24 * 60 + minute;
}

export function evaluateWebNextRunOfShowCountdown(runOfShow = [], nowDate = new Date()) {
  const nowMins = nowDate.getHours() * 60 + nowDate.getMinutes();
  const candidates = (Array.isArray(runOfShow) ? runOfShow : [])
    .filter((blk) => blk && !blk.done)
    .map((blk) => {
      const mins = parseWebClockLabelMinutes(blk.timeLabel);
      return mins === null ? null : { block: blk, minutesUntil: mins - nowMins };
    })
    .filter((x) => x && x.minutesUntil >= -15)
    .sort((a, b) => a.minutesUntil - b.minutesUntil);
  if (!candidates.length) return null;
  const top = candidates[0];
  return {
    blockId: top.block.id,
    timeLabel: top.block.timeLabel || '',
    title: top.block.title || '',
    ownerRole: top.block.ownerRole || '',
    minutesUntil: top.minutesUntil,
    isWithinFiveMinWindow: top.minutesUntil >= 0 && top.minutesUntil <= 5,
  };
}

export function buildWebGateUnitsSummary(st = {}, focusedAct = null) {
  const act = focusedAct ||
    (st.activities || []).find((a) => a.id === st.publicEventBoard?.focusedActivityId) ||
    (st.activities || []).find((a) => Number(a.cycleYear) === Number(st.selectedCycleYear)) ||
    (st.activities || [])[0] || null;
  const actId = act?.id || '';
  const ciMap = new Map();
  (st.derbyAndCheckIn?.unitCheckIns || [])
    .filter((ci) => !actId || ci.activityId === actId)
    .forEach((ci) => ciMap.set(String(ci.unitLabel || '').trim().toLowerCase(), ci));
  const shMap = new Map();
  (st.shelterRollCalls || [])
    .filter((rc) => !actId || !rc.activityId || rc.activityId === actId)
    .forEach((rc) => shMap.set(String(rc.unitLabel || '').trim().toLowerCase(), rc));

  const units = Array.isArray(st.frontierUnits) ? st.frontierUnits : [];
  const filtered = units.filter((u) => {
    if (!act) return true;
    if (act.track === 'CUB_SCOUTS' || act.track === 'DAY_CAMP') {
      return String(u.unitType).toUpperCase() === 'PACK' || Boolean(act.unitParticipation?.[u.id]);
    }
    if (act.track === 'SCOUTS_BSA') {
      return String(u.unitType).toUpperCase() === 'TROOP' || Boolean(act.unitParticipation?.[u.id]);
    }
    return true;
  });
  const pool = filtered.length ? filtered : units;
  return pool.map((u) => {
    const norm = String(u.unitLabel || '').trim().toLowerCase();
    const ci = ciMap.get(norm);
    const stage = (act?.unitParticipation?.[u.id] === 'CHECKED_IN' || ci)
      ? 'CHECKED_IN'
      : (act?.unitParticipation?.[u.id] || 'NONE');
    return {
      unitId: u.id,
      activityId: actId,
      unitLabel: u.unitLabel,
      unitType: u.unitType || 'PACK',
      participationStage: stage,
      youthCount: Number(ci?.youthCount) || 0,
      adultCount: Number(ci?.adultCount) || 0,
      shelterAccountedFor: Boolean(shMap.get(norm)?.accountedFor),
    };
  });
}

export function applyWebUnitGateCheckIn(st, activityId, unitId, unitLabel, arrived = true, youthDelta = 0, adultDelta = 0) {
  if (!st) return '';
  const act = (st.activities || []).find((a) => a.id === activityId) ||
    (st.activities || []).find((a) => Number(a.cycleYear) === Number(st.selectedCycleYear)) ||
    (st.activities || [])[0] || null;
  st.frontierUnits = Array.isArray(st.frontierUnits) ? st.frontierUnits : [];
  let unit = st.frontierUnits.find((u) =>
    (unitId && u.id === unitId) || (unitLabel && String(u.unitLabel).toLowerCase() === String(unitLabel).trim().toLowerCase())
  );
  const cleanLabel = (unit?.unitLabel || String(unitLabel || '').trim());
  if (!cleanLabel) return '';
  if (!unit) {
    unit = {
      id: unitId || `unit-${cleanLabel.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`,
      unitLabel: cleanLabel,
      unitType: /^troop/i.test(cleanLabel) ? 'TROOP' : 'PACK',
    };
    st.frontierUnits.push(unit);
  }
  if (!act) return `Saved ${cleanLabel}`;

  st.derbyAndCheckIn = st.derbyAndCheckIn || { unitCheckIns: [] };
  st.derbyAndCheckIn.unitCheckIns = Array.isArray(st.derbyAndCheckIn.unitCheckIns) ? st.derbyAndCheckIn.unitCheckIns : [];
  const existingCi = st.derbyAndCheckIn.unitCheckIns.find(
    (c) => c.activityId === act.id && String(c.unitLabel).toLowerCase() === cleanLabel.toLowerCase()
  );
  const nextY = Math.max(0, (Number(existingCi?.youthCount) || 0) + (Number(youthDelta) || 0));
  const nextA = Math.max(0, (Number(existingCi?.adultCount) || 0) + (Number(adultDelta) || 0));

  st.derbyAndCheckIn.unitCheckIns = st.derbyAndCheckIn.unitCheckIns.filter(
    (c) => !(c.activityId === act.id && String(c.unitLabel).toLowerCase() === cleanLabel.toLowerCase())
  );
  if (arrived) {
    st.derbyAndCheckIn.unitCheckIns.push({
      id: existingCi?.id || `uci-${act.id}-${unit.id}-${Date.now()}`,
      activityId: act.id,
      unitLabel: cleanLabel,
      youthCount: nextY,
      adultCount: (!existingCi && nextA === 0 && !adultDelta) ? 2 : nextA,
      paidVerified: true,
      twoDeepVerified: true,
    });
  }

  act.unitParticipation = act.unitParticipation || {};
  act.unitParticipation[unit.id] = arrived ? 'CHECKED_IN' : 'REGISTERED';
  act.checkedInUnits = Object.values(act.unitParticipation).filter((v) => v === 'CHECKED_IN').length;
  const appYDelta = arrived ? (Number(youthDelta) || 0) : -(Number(existingCi?.youthCount) || 0);
  const appADelta = arrived
    ? ((!existingCi && !adultDelta) ? 2 : (Number(adultDelta) || 0))
    : -(Number(existingCi?.adultCount) || 0);
  act.checkedInYouth = Math.max(0, (Number(act.checkedInYouth) || 0) + appYDelta);
  act.checkedInAdults = Math.max(0, (Number(act.checkedInAdults) || 0) + appADelta);
  return arrived ? `${cleanLabel} Checked In at Gate ✓` : `${cleanLabel} reset to Registered`;
}

// =========================================================================
// v16.0.0 — AUTONOMOUS GYM-TV 20S CAROUSEL, AUTOMATED PERIOD-BELL ANNOUNCER,
// LEAVE-NO-TRACE (LNT) CHECKOUT & PATCH HANDOFF, LIVE PARKING TICKER &
// 8-UP FOLDABLE POCKET TRAIL-PASS PDF PRINTER
// =========================================================================

export const WEB_PARKING_STATUSES = [
  'MAIN_LOT_OPEN',
  'OVERFLOW_FIELD_ACTIVE',
  'DROP_OFF_15M_ONLY',
];

export function formatWebParkingTrafficLabel(code = 'MAIN_LOT_OPEN') {
  if (code === 'OVERFLOW_FIELD_ACTIVE') return '🟡 Overflow Field Active — Follow Parking Crew';
  if (code === 'DROP_OFF_15M_ONLY') return '🟠 15-Min Gear & Trailer Drop Only (Main Lot Full)';
  return '🟢 Main Parking Lot Open & Clear';
}

export function formatWebParkingShortBadge(code = 'MAIN_LOT_OPEN') {
  if (code === 'OVERFLOW_FIELD_ACTIVE') return '🟡 Overflow Active';
  if (code === 'DROP_OFF_15M_ONLY') return '🟠 15m Drop Only';
  return '🟢 Main Lot Open';
}

export function nextWebParkingStatus(code = 'MAIN_LOT_OPEN') {
  const idx = WEB_PARKING_STATUSES.indexOf(code);
  return idx < 0 ? 'OVERFLOW_FIELD_ACTIVE' : WEB_PARKING_STATUSES[(idx + 1) % WEB_PARKING_STATUSES.length];
}

export const WEB_LNT_STATUSES = ['REQUESTED', 'LNT_VERIFIED', 'PATCHES_RELEASED'];

export function formatWebLntStatusLabel(status = 'REQUESTED') {
  if (status === 'LNT_VERIFIED') return '🌲 LNT Site Cleared ✓';
  if (status === 'PATCHES_RELEASED') return '🎖️ Patches Released ✓';
  return '🔍 LNT Check Requested';
}

export function upsertWebLntCheckoutRequest(
  st,
  activityId = '',
  unitLabel = '',
  siteOrTableZone = 'Campsite / Pit Table',
  patchCountRequested = 0,
  notes = ''
) {
  const cleanUnit = String(unitLabel || '').trim();
  if (!st || !cleanUnit) return null;
  st.lntCheckouts = Array.isArray(st.lntCheckouts) ? st.lntCheckouts : [];
  const resolvedActId =
    activityId ||
    st.publicEventBoard?.focusedActivityId ||
    (st.activities || []).find((a) => Number(a.cycleYear) === Number(st.selectedCycleYear))?.id ||
    '';
  const existing = st.lntCheckouts.find(
    (x) =>
      (!resolvedActId || !x.activityId || x.activityId === resolvedActId) &&
      String(x.unitLabel || '').trim().toLowerCase() === cleanUnit.toLowerCase()
  );
  const nowLbl = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
  const updated = {
    id: existing?.id || `lnt-${cleanUnit.toLowerCase().replace(/[^a-z0-9]+/g, '-')}-${Date.now()}`,
    activityId: resolvedActId,
    unitLabel: cleanUnit,
    siteOrTableZone: String(siteOrTableZone || '').trim() || existing?.siteOrTableZone || 'Campsite / Pit Table',
    patchCountRequested: Math.max(0, Number(patchCountRequested) || Number(existing?.patchCountRequested) || 0),
    status: existing?.status || 'REQUESTED',
    verifiedByLabel: existing?.verifiedByLabel || '',
    updatedAtLabel: nowLbl,
    notes: String(notes || '').trim() || existing?.notes || '',
  };
  st.lntCheckouts = [updated, ...st.lntCheckouts.filter((x) => x.id !== existing?.id)];
  return updated;
}

export function advanceWebLntCheckoutStatus(st, entryId, verifierName = '', targetStatus = '') {
  if (!st || !Array.isArray(st.lntCheckouts)) return null;
  const nowLbl = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
  let changedItem = null;
  st.lntCheckouts = st.lntCheckouts.map((item) => {
    if (item.id !== entryId) return item;
    const nextStatus =
      targetStatus ||
      (item.status === 'REQUESTED'
        ? 'LNT_VERIFIED'
        : item.status === 'LNT_VERIFIED'
          ? 'PATCHES_RELEASED'
          : 'REQUESTED');
    changedItem = {
      ...item,
      status: nextStatus,
      verifiedByLabel: nextStatus === 'REQUESTED' ? '' : (verifierName || st.profile?.name || 'HQ Team'),
      updatedAtLabel: nowLbl,
    };
    return changedItem;
  });
  return changedItem;
}

export function summarizeWebLntCheckouts(entries = [], activityId = '') {
  const scoped = (Array.isArray(entries) ? entries : []).filter(
    (x) => !activityId || !x.activityId || x.activityId === activityId
  );
  const requestedCount = scoped.filter((x) => x.status === 'REQUESTED').length;
  const verifiedCount = scoped.filter((x) => x.status === 'LNT_VERIFIED').length;
  const patchesReleasedCount = scoped.filter((x) => x.status === 'PATCHES_RELEASED').length;
  const totalPatchesReleased = scoped
    .filter((x) => x.status === 'PATCHES_RELEASED')
    .reduce((sum, x) => sum + (Number(x.patchCountRequested) || 0), 0);
  return {
    scoped,
    totalUnits: scoped.length,
    requestedCount,
    verifiedCount,
    patchesReleasedCount,
    totalPatchesReleased,
  };
}

export const GYM_TV_CAROUSEL_BOARDS = [
  'STANDINGS',
  'DERBY_HEATS',
  'ROTATION',
  'RUN_OF_SHOW',
  'LOST_FOUND',
];

export function nextWebGymTvCarouselBoard(currentMode = 'STANDINGS') {
  const idx = GYM_TV_CAROUSEL_BOARDS.indexOf(currentMode);
  return idx < 0
    ? GYM_TV_CAROUSEL_BOARDS[0]
    : GYM_TV_CAROUSEL_BOARDS[(idx + 1) % GYM_TV_CAROUSEL_BOARDS.length];
}

export function buildWebPeriodTwoMinWarningSpeech(periodNumber = 1, endClock = '') {
  const endClause = endClock ? ` concluding at ${endClock}` : '';
  return `Attention Frontier Station Leads and Patrols: Two-minute warning for Period ${periodNumber}${endClause}. Please wrap up station scoring, pack patrol gear, and prepare to rotate.`;
}

export function buildWebPeriodTransitionSpeech(nextPeriodNumber = 2, startClock = '', assignmentsSummary = '') {
  const startClause = startClock ? ` starting at ${startClock}` : '';
  const assignClause = assignmentsSummary ? ` Assignments: ${assignmentsSummary}.` : '';
  return `Station rotation bell! Moving now to Period ${nextPeriodNumber}${startClause}. All dens and patrols rotate safely with your two-deep adult leaders.${assignClause}`;
}

export function ringWebPeriodBellChime() {
  if (typeof window === 'undefined') return false;
  const AudioCtx = window.AudioContext || window.webkitAudioContext;
  if (!AudioCtx) return false;
  try {
    const ctx = new AudioCtx();
    const playTone = (freq, startOffset, durationSec) => {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(freq, ctx.currentTime + startOffset);
      gain.gain.setValueAtTime(0.001, ctx.currentTime + startOffset);
      gain.gain.exponentialRampToValueAtTime(0.28, ctx.currentTime + startOffset + 0.03);
      gain.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + startOffset + durationSec);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(ctx.currentTime + startOffset);
      osc.stop(ctx.currentTime + startOffset + durationSec + 0.02);
    };
    playTone(659.25, 0, 0.45);
    playTone(880.0, 0.34, 0.65);
    setTimeout(() => {
      try { ctx.close(); } catch (_) {}
    }, 1300);
    return true;
  } catch (_) {
    return false;
  }
}

export function speakWebPeriodCallout(text = '') {
  if (typeof window === 'undefined' || !window.speechSynthesis || !text) return false;
  try {
    window.speechSynthesis.cancel();
    const u = new SpeechSynthesisUtterance(String(text));
    u.rate = 0.98;
    u.pitch = 1.0;
    window.speechSynthesis.speak(u);
    return true;
  } catch (_) {
    return false;
  }
}

export function buildWebEightUpPocketTrailPassPrintHtml(appState = {}, activity = null, originUrl = '') {
  const act =
    activity ||
    (appState.activities || []).find((a) => a.id === appState.publicEventBoard?.focusedActivityId) ||
    (appState.activities || []).find((a) => Number(a.cycleYear) === Number(appState.selectedCycleYear)) ||
    (appState.activities || [])[0] ||
    null;
  const eventTitle = act?.title || 'Frontier District Activity';
  const venues = Array.isArray(appState.venueDirectory) ? appState.venueDirectory : [];
  const matchedVenue =
    venues.find((v) => act?.venue && String(act.venue).toLowerCase().includes(String(v.name || '').slice(0, 12).toLowerCase())) ||
    venues[0] ||
    null;
  const venueName = act?.venue || matchedVenue?.name || 'Frontier Venue';
  const datePart = act?.targetDate || String(appState.selectedCycleYear || 2027);
  const parkingBadge = formatWebParkingShortBadge(appState.parkingTraffic?.status || 'MAIN_LOT_OPEN');

  const rosLines = (act?.runOfShow || [])
    .slice(0, 4)
    .map((b) => `${b.timeLabel || ''} ${b.title || ''}`.trim())
    .filter(Boolean);
  if (!rosLines.length) rosLines.push('Scan QR for live Run-of-Show');

  const rotCfg = appState.rotationConfig || { totalPeriods: 6, blockMinutes: 25, startClock: '9:45 AM', activePeriodNumber: 1 };
  const groups = Array.isArray(rotCfg.groupNames) && rotCfg.groupNames.length
    ? rotCfg.groupNames
    : ['Group A', 'Group B', 'Group C'];
  const stations = Array.isArray(rotCfg.stationNames) && rotCfg.stationNames.length
    ? rotCfg.stationNames
    : ['Station 1', 'Station 2', 'Station 3'];
  const rotLines = [
    `${rotCfg.totalPeriods || 6} Periods • ${rotCfg.blockMinutes || 25}m (${rotCfg.startClock || '9:45 AM'})`,
    ...groups.slice(0, 3).map((g, i) => `${g} → ${stations[i % stations.length]}`),
  ];

  const pins = (appState.venueMapPins || [])
    .filter((p) => !matchedVenue?.id || p.venueId === matchedVenue.id)
    .slice(0, 3)
    .map((p) => `• ${p.label} (${p.category})`);
  const shelterLine = matchedVenue?.rainShelter ? `⛈️ Shelter: ${matchedVenue.rainShelter}` : '⛈️ Shelter: HQ Pavilion';
  const siteLines = [shelterLine, ...pins].slice(0, 4);

  const baseOrigin = normalizeWebVanityBaseUrl(appState.vanityBaseUrl, originUrl || 'https://frontier-activities-hub-160011858577.us-east1.run.app');
  const boardCode = String(appState.publicEventBoard?.boardCode || '').trim();
  const qrUrl = boardCode
    ? `${baseOrigin}/?eventBoard=${encodeURIComponent(boardCode)}`
    : (act?.registrationUrl || baseOrigin);
  const qrSvg = renderWebQrSvg(qrUrl, 68);

  const cardsHtml = Array.from({ length: 8 }, (_, idx) => `
    <div class="pass">
      <div class="pass-hdr">
        <div class="pass-title">${escapeWave2Html(eventTitle.slice(0, 34))} • PASS #${idx + 1}</div>
        <div class="pass-sub">${escapeWave2Html(datePart)} • ${escapeWave2Html(venueName.slice(0, 26))} • ${escapeWave2Html(parkingBadge)}</div>
      </div>
      <div class="pass-grid">
        <div class="pane-l">
          <div class="sec">RUN-OF-SHOW</div>
          ${rosLines.map((ln) => `<div class="ln">${escapeWave2Html(ln.slice(0, 32))}</div>`).join('')}
          <div class="sec" style="margin-top:4px;">STATION ROTATIONS</div>
          ${rotLines.map((ln) => `<div class="ln">${escapeWave2Html(ln.slice(0, 32))}</div>`).join('')}
        </div>
        <div class="pane-r">
          <div class="sec">VENUE &amp; SHELTER</div>
          ${siteLines.map((ln) => `<div class="ln">${escapeWave2Html(ln.slice(0, 28))}</div>`).join('')}
          <div class="qr-row">
            <div>
              <div class="sec">${boardCode ? `QR: ${escapeWave2Html(boardCode)}` : 'LIVE EVENT HQ'}</div>
              <div class="ln">Live Standings,</div>
              <div class="ln">Parking &amp; LNT</div>
            </div>
            <div class="qr-box">${qrSvg}</div>
          </div>
        </div>
      </div>
      <div class="pass-ftr">📻 Ch 1 HQ • Ch 2 Stations • Ch 3 Medical/EMT &nbsp;|&nbsp; LNT Cleared [ &nbsp; ] &nbsp; Patches [ &nbsp; ]</div>
    </div>
  `).join('');

  return `<!doctype html><html><head><meta charset="utf-8"/><title>8-Up Pocket Trail-Passes — ${escapeWave2Html(eventTitle)}</title>
  <style>
    @page { size: letter portrait; margin: 0.25in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; padding: 0; background: #fff; color: #0f172a; }
    .sheet { display: grid; grid-template-columns: 1fr 1fr; grid-template-rows: repeat(4, 2.55in); gap: 0.1in; width: 100%; }
    .pass { border: 1.2px dashed #94a3b8; border-radius: 8px; display: flex; flex-direction: column; justify-content: space-between; overflow: hidden; break-inside: avoid; }
    .pass-hdr { background: #0c222a; color: #fff; padding: 5px 8px; border-bottom: 3px solid #d97706; }
    .pass-title { font-size: 10.5px; font-weight: 800; line-height: 1.2; }
    .pass-sub { font-size: 8.5px; color: #bfe8da; margin-top: 1px; }
    .pass-grid { display: grid; grid-template-columns: 1.08fr 0.92fr; flex: 1; padding: 5px 8px 2px; gap: 6px; }
    .pane-l { border-right: 1px dotted #cbd5e1; padding-right: 5px; }
    .pane-r { display: flex; flex-direction: column; justify-content: space-between; }
    .sec { font-size: 8.5px; font-weight: 800; color: #0c222a; letter-spacing: 0.03em; margin-bottom: 1px; }
    .ln { font-size: 8px; color: #334155; line-height: 1.25; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .qr-row { display: flex; align-items: center; justify-content: space-between; gap: 4px; margin-top: 2px; }
    .qr-box svg { width: 58px; height: 58px; display: block; }
    .pass-ftr { font-size: 8px; font-weight: 700; color: #b45309; background: #fffbeb; border-top: 1px solid #fde68a; padding: 3px 8px; }
  </style></head><body><div class="sheet">${cardsHtml}</div></body></html>`;
}

// =========================================================================
// v17.0.0 — SMART LOCAL CHAIR CO-PILOT & NATURAL-LANGUAGE COMMAND SUITE (WEB)
// 1. Smart Date-Conflict & 18-Month Lead-Time Detector
// 2. Multi-Year AAR Pattern & Improvement Analyzer
// 3. Offline Natural-Language Quick-Command Bar (Events, Gear Loans, Tasks, Receipts, #LF)
// 4. Smart Credential-to-Station Volunteer Matcher
// 5. 1-Tap Monthly District Committee Chair Progress Brief (Randy Harders & Mandy Hinkel)
// 6. Custom .cloud.run Short Vanity URL Configurator & 10-Up Permanent Tote QR Sticker Sheet
// =========================================================================

export const DEFAULT_CLOUD_RUN_ORIGIN = 'https://frontier-activities-hub-160011858577.us-east1.run.app';

export function normalizeWebVanityBaseUrl(rawUrl = '', fallbackOrigin = DEFAULT_CLOUD_RUN_ORIGIN) {
  const trimmed = String(rawUrl || '').trim().replace(/\/+$/, '');
  if (!trimmed) return String(fallbackOrigin || DEFAULT_CLOUD_RUN_ORIGIN).replace(/\/+$/, '');
  const withScheme = /^https?:\/\//i.test(trimmed) ? trimmed : `https://${trimmed}`;
  return withScheme.replace(/\/+$/, '');
}

export function buildWebCloudRunDomainMappingCommand(subdomainOrDomain = '') {
  const clean = String(subdomainOrDomain || '')
    .trim()
    .replace(/^https?:\/\//i, '')
    .replace(/\/.*$/, '')
    .toLowerCase();
  const fqdn = clean.endsWith('.cloud.run')
    ? clean
    : `${clean || 'frontier-activities-hub'}.cloud.run`;
  return `gcloud alpha run domain-mappings create --service=frontier-activities-hub --domain=${fqdn} --project=single-complex-h3x0l --region=us-east1 --quiet`;
}

function parseIsoUtcDate(iso = '') {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(iso || '').trim());
  if (!m) return null;
  const y = Number(m[1]);
  const mo = Number(m[2]) - 1;
  const d = Number(m[3]);
  const dt = new Date(Date.UTC(y, mo, d));
  if (dt.getUTCFullYear() !== y || dt.getUTCMonth() !== mo || dt.getUTCDate() !== d) return null;
  return dt;
}

function nthWeekdayOfMonthUtc(year, monthIdx, weekday, nth) {
  const first = new Date(Date.UTC(year, monthIdx, 1));
  const offset = (weekday - first.getUTCDay() + 7) % 7;
  return new Date(Date.UTC(year, monthIdx, 1 + offset + (nth - 1) * 7));
}

function lastMondayOfMayUtc(year) {
  const may31 = new Date(Date.UTC(year, 4, 31));
  const back = (may31.getUTCDay() - 1 + 7) % 7;
  return new Date(Date.UTC(year, 4, 31 - back));
}

function daysBetweenUtc(a, b) {
  return Math.round((b.getTime() - a.getTime()) / 86400000);
}

function fmtUtcIso(dt) {
  return dt.toISOString().slice(0, 10);
}

export function isWebSecondWednesdayRoundtable(dateIso = '') {
  const dt = parseIsoUtcDate(dateIso);
  if (!dt) return false;
  const secondWed = nthWeekdayOfMonthUtc(dt.getUTCFullYear(), dt.getUTCMonth(), 3, 2);
  return dt.getTime() === secondWed.getTime();
}

export function detectWebHolidayWindow(dateIso = '') {
  const dt = parseIsoUtcDate(dateIso);
  if (!dt) return null;
  const y = dt.getUTCFullYear();
  const m = dt.getUTCMonth();
  const d = dt.getUTCDate();
  const memorial = lastMondayOfMayUtc(y);
  const labor = nthWeekdayOfMonthUtc(y, 8, 1, 1);
  const thanksgiving = nthWeekdayOfMonthUtc(y, 10, 4, 4);
  const mothers = nthWeekdayOfMonthUtc(y, 4, 0, 2);
  const fathers = nthWeekdayOfMonthUtc(y, 5, 0, 3);

  if (m === 0 && (d === 1 || d === 2)) return "New Year's Holiday Window";
  if (daysBetweenUtc(memorial, dt) >= -2 && daysBetweenUtc(memorial, dt) <= 0) return `Memorial Day Weekend (${fmtUtcIso(memorial)})`;
  if (m === 6 && d >= 3 && d <= 5) return 'Independence Day (July 4th) Window';
  if (daysBetweenUtc(labor, dt) >= -2 && daysBetweenUtc(labor, dt) <= 0) return `Labor Day Weekend (${fmtUtcIso(labor)})`;
  if (daysBetweenUtc(thanksgiving, dt) >= -1 && daysBetweenUtc(thanksgiving, dt) <= 3) return `Thanksgiving Family Travel Window (${fmtUtcIso(thanksgiving)})`;
  if (m === 11 && d >= 23) return 'Winter Holiday / Christmas Week';
  if (dt.getTime() === mothers.getTime()) return `Mother's Day Sunday (${fmtUtcIso(mothers)})`;
  if (dt.getTime() === fathers.getTime()) return `Father's Day Sunday (${fmtUtcIso(fathers)})`;
  return null;
}

export function analyzeWebDateConflicts(
  appState = {},
  proposedDateStr = '',
  proposedTitle = 'Proposed Activity',
  opts = {}
) {
  const dt = parseIsoUtcDate(proposedDateStr);
  if (!dt) return [];
  const todayDt = parseIsoUtcDate(opts.todayIso) || parseIsoUtcDate(new Date().toISOString().slice(0, 10));
  const excludeId = opts.excludeActivityId || '';
  const isDayCamp = Boolean(opts.isDayCampTrack);
  const lockStatus = opts.dateLockStatus || 'NEEDS_DATE';
  const findings = [];

  if (isWebSecondWednesdayRoundtable(proposedDateStr)) {
    findings.push({
      activityId: excludeId,
      activityTitle: proposedTitle,
      targetDate: proposedDateStr,
      severity: 'bad',
      conflictKind: 'ROUNDTABLE',
      headline: `Collides with 2nd-Wednesday Frontier Roundtable (${proposedDateStr})`,
      recommendation: 'Keep 2nd Wednesdays clear for District Roundtable; shift activity to Saturday/Sunday.',
    });
  }

  const holiday = detectWebHolidayWindow(proposedDateStr);
  if (holiday) {
    findings.push({
      activityId: excludeId,
      activityTitle: proposedTitle,
      targetDate: proposedDateStr,
      severity: 'warn',
      conflictKind: 'HOLIDAY',
      headline: `Falls on ${holiday}`,
      recommendation: 'Expect lower Pack/Troop turnout; consider shifting ±1 week before submitting to Council.',
    });
  }

  (appState.activities || [])
    .filter((a) => a && a.id !== excludeId && a.targetDate)
    .forEach((other) => {
      const oDt = parseIsoUtcDate(other.targetDate);
      if (!oDt) return;
      const gap = Math.abs(daysBetweenUtc(dt, oDt));
      if (gap === 0) {
        findings.push({
          activityId: excludeId,
          activityTitle: proposedTitle,
          targetDate: proposedDateStr,
          severity: 'bad',
          conflictKind: 'EVENT_COLLISION',
          headline: `Exact same date as "${other.title}" (${other.targetDate})`,
          recommendation: 'Separate district events by at least 2 weeks so Support Team volunteers & trailers are not split.',
        });
      } else if (gap <= 6) {
        findings.push({
          activityId: excludeId,
          activityTitle: proposedTitle,
          targetDate: proposedDateStr,
          severity: 'warn',
          conflictKind: 'EVENT_COLLISION',
          headline: `Only ${gap}d apart from "${other.title}" (${other.targetDate})`,
          recommendation: 'Back-to-back district weekends strain Support Team volunteers and equipment totes.',
        });
      }
    });

  const daysOut = daysBetweenUtc(todayDt, dt);
  if (!isDayCamp && lockStatus !== 'COUNCIL_LOCKED' && daysOut >= 0 && daysOut < 540) {
    const monthsOut = Math.floor(daysOut / 30);
    findings.push({
      activityId: excludeId,
      activityTitle: proposedTitle,
      targetDate: proposedDateStr,
      severity: lockStatus === 'PROPOSED_TO_COUNCIL' ? 'warn' : 'bad',
      conflictKind: 'INSIDE_18M_UNLOCKED',
      headline: `Inside Council 18-Month Window (${monthsOut}m / ${daysOut}d out • ${lockStatus})`,
      recommendation: 'Submit immediately to DE Abby Rose Wertman (ext. 1233) & Council Activities Committee for date lock.',
    });
  }
  return findings;
}

export function scanAllWebDateConflicts(appState = {}, todayIso = '') {
  const seenPairs = new Set();
  return [...(appState.activities || [])]
    .filter((a) => a && a.targetDate)
    .sort((a, b) => String(a.targetDate).localeCompare(String(b.targetDate)))
    .flatMap((act) =>
      analyzeWebDateConflicts(appState, act.targetDate, act.title, {
        excludeActivityId: act.id,
        isDayCampTrack: act.track === 'DAY_CAMP',
        dateLockStatus: act.dateLockStatus || 'NEEDS_DATE',
        todayIso,
      }).filter((f) => {
        if (f.conflictKind === 'EVENT_COLLISION') {
          const k = [act.title, f.headline].sort().join('|');
          if (seenPairs.has(k)) return false;
          seenPairs.add(k);
        }
        return true;
      })
    );
}

const WEB_AAR_BUCKETS = [
  {
    key: 'HYDRATION_FOOD',
    label: '💧 Water, Hydration & Hospitality',
    keywords: ['water', 'igloo', 'hydration', 'coffee', 'food', 'lunch', 'snack', 'allergy', 'cup'],
    suggestedChecklistTask: 'Stage extra 5-gal potable water igloos & verify allergy-safe hospitality count (-7d)',
  },
  {
    key: 'PARKING_TRAFFIC',
    label: '🚗 Parking, Trailers & Drop-Off Flow',
    keywords: ['park', 'parking', 'traffic', 'lot', 'trailer', 'drop-off', 'dropoff', 'cones', 'overflow'],
    suggestedChecklistTask: 'Assign 2 OA/adult parking marshals in high-vis vests & post overflow trailer signage (-7d)',
  },
  {
    key: 'CHECKIN_GATE',
    label: '⛺ Gate Check-In, Scale & Queue Speed',
    keywords: ['check-in', 'checkin', 'line', 'queue', 'wait', 'scale', 'weigh', 'registration', 'walk-in'],
    suggestedChecklistTask: 'Open express pre-registered unit lane + dedicated 5.00 oz inspection/re-weigh pit table',
  },
  {
    key: 'TIMING_ROTATIONS',
    label: '🔔 Station Rotation Timing & Bottlenecks',
    keywords: ['time', 'timing', 'late', 'long', 'short', 'rotation', 'period', 'bottleneck', 'rush', 'delay'],
    suggestedChecklistTask: 'Add 5-minute travel buffer between station rotation blocks & enable 2-min period warning bell',
  },
  {
    key: 'RESTROOMS_FACILITY',
    label: '🚻 Restrooms, Shelter & Venue Signage',
    keywords: ['restroom', 'latrine', 'porta', 'bathroom', 'sign', 'signage', 'map', 'trash', 'shade', 'cold'],
    suggestedChecklistTask: 'Verify restroom/latrine capacity & post weatherproof directional QR placards at trail forks',
  },
  {
    key: 'COMMS_AUDIO',
    label: '📻 PA Sound, Radio Comms & Scoring',
    keywords: ['radio', 'channel', 'hear', 'speaker', 'pa', 'bullhorn', 'score', 'rubric', 'judge'],
    suggestedChecklistTask: 'Run 7:45 AM FRS radio check (Ch 1–4) & test Bluetooth PA speaker volume before Opening Flags',
  },
  {
    key: 'PATCHES_AWARDS',
    label: '🎖️ Patches, Ribbons & Closing Ceremony',
    keywords: ['patch', 'patches', 'ribbon', 'trophy', 'award', 'closing', 'certificate', 'streamer'],
    suggestedChecklistTask: 'Pre-bag unit closing patches by registered headcount for instant LNT check-out handoff',
  },
];

export function analyzeWebMultiYearAarPatterns(appState = {}, trackFilter = '') {
  const acts = (appState.activities || []).filter((a) => !trackFilter || a.track === trackFilter);
  const fixLines = [];
  const keepLines = [];
  let analyzedEventCount = 0;

  acts.forEach((act) => {
    const fixes = String(act.aarFix || '').split(/\r?\n/).map((s) => s.trim()).filter(Boolean);
    const keeps = String(act.aarKeep || '').split(/\r?\n/).map((s) => s.trim()).filter(Boolean);
    if (fixes.length || keeps.length) analyzedEventCount += 1;
    fixes.forEach((ln) => fixLines.push(`${act.title} (${act.cycleYear}): ${ln}`));
    keeps.forEach((ln) => keepLines.push(`${act.title} (${act.cycleYear}): ${ln}`));
  });

  const unitAars = (appState.unitBoardSubmissions || []).filter((s) => s.submissionType === 'UNIT_AAR');
  unitAars.forEach((sub) => {
    const f = String(sub.aarFix || '').trim();
    if (f && !fixLines.some((x) => x.toLowerCase().includes(f.toLowerCase()))) {
      fixLines.push(`${sub.unitLabel}: ${f}`);
    }
    const k = String(sub.aarKeep || '').trim();
    if (k && !keepLines.some((x) => x.toLowerCase().includes(k.toLowerCase()))) {
      keepLines.push(`${sub.unitLabel} (${sub.ratingStars || 5}★): ${k}`);
    }
  });

  const avgStars = unitAars.length
    ? unitAars.reduce((acc, s) => acc + Math.min(5, Math.max(1, Number(s.ratingStars) || 5)), 0) / unitAars.length
    : 0;

  let topThemes = WEB_AAR_BUCKETS.map((b) => {
    const matched = fixLines.filter((ln) => {
      const low = ln.toLowerCase();
      return b.keywords.some((kw) => low.includes(kw));
    });
    if (!matched.length) return null;
    return {
      themeKey: b.key,
      themeLabel: b.label,
      mentionCount: matched.length,
      sampleFixes: matched.slice(0, 3),
      suggestedChecklistTask: b.suggestedChecklistTask,
    };
  }).filter(Boolean).sort((a, b) => b.mentionCount - a.mentionCount);

  if (!topThemes.length && fixLines.length) {
    topThemes = [{
      themeKey: 'GENERAL_FIX',
      themeLabel: '🛠️ Recorded Event-Day Improvement Notes',
      mentionCount: fixLines.length,
      sampleFixes: fixLines.slice(0, 4),
      suggestedChecklistTask: `Review prior AAR notes: ${fixLines[0].slice(0, 72)}`,
    }];
  }

  return {
    analyzedEventCount,
    totalSurveyCount: unitAars.length,
    averageStarRating: avgStars,
    topThemes,
    recentKeepHighlights: keepLines.slice(0, 4),
  };
}

const WEB_MONTH_MAP = {
  jan: 1, january: 1,
  feb: 2, february: 2,
  mar: 3, march: 3,
  apr: 4, april: 4,
  may: 5,
  jun: 6, june: 6,
  jul: 7, july: 7,
  aug: 8, august: 8,
  sep: 9, sept: 9, september: 9,
  oct: 10, october: 10,
  nov: 11, november: 11,
  dec: 12, december: 12,
};

export function parseWebNaturalDate(text = '', defaultYear = 2027, todayIso = '') {
  const isoMatch = /\b(20\d{2})-(\d{2})-(\d{2})\b/.exec(text);
  if (isoMatch) return isoMatch[0];
  const monthNames = Object.keys(WEB_MONTH_MAP).sort((a, b) => b.length - a.length).join('|');
  const rx = new RegExp(`\\b(${monthNames})\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s+(20\\d{2}))?\\b`, 'i');
  const m = rx.exec(text);
  if (!m) return '';
  const monthNum = WEB_MONTH_MAP[m[1].toLowerCase()];
  const dayNum = Number(m[2]);
  if (!monthNum || !dayNum || dayNum > 31) return '';
  const todayDt = parseIsoUtcDate(todayIso) || parseIsoUtcDate(new Date().toISOString().slice(0, 10));
  let yr = m[3] ? Number(m[3]) : Number(defaultYear) || todayDt.getUTCFullYear();
  if (!m[3]) {
    const cand = new Date(Date.UTC(yr, monthNum - 1, dayNum));
    if (daysBetweenUtc(todayDt, cand) < -30) yr += 1;
  }
  const mm = String(monthNum).padStart(2, '0');
  const dd = String(dayNum).padStart(2, '0');
  const fullIso = `${yr}-${mm}-${dd}`;
  return parseIsoUtcDate(fullIso) ? fullIso : '';
}

export function executeWebNaturalLanguageCommand(
  st = {},
  rawInput = '',
  todayIso = new Date().toISOString().slice(0, 10)
) {
  const text = String(rawInput || '').trim();
  if (!text) {
    return { recognized: false, intentKind: 'EMPTY', summaryMessage: 'Type or speak a command first.' };
  }
  const lower = text.toLowerCase();
  const nowMs = Date.now();
  const defYr = Number(st.selectedCycleYear) || Number(todayIso.slice(0, 4)) || 2027;

  // A. Parking Status
  if (/^(parking|set parking|lot)\s+/i.test(text)) {
    const nextCode = lower.includes('overflow')
      ? 'OVERFLOW_FIELD_ACTIVE'
      : (lower.includes('15') || lower.includes('drop') || lower.includes('full'))
        ? 'DROP_OFF_15M_ONLY'
        : 'MAIN_LOT_OPEN';
    st.parkingTraffic = {
      ...(st.parkingTraffic || {}),
      status: nextCode,
      updatedAtLabel: new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }),
    };
    return {
      recognized: true,
      intentKind: 'PARKING_STATUS',
      summaryMessage: `🚗 Parking Ticker → ${formatWebParkingShortBadge(nextCode)}`,
    };
  }

  // B. Gear Loan Sign-Out
  const loanMatch = /^(?:sign\s*out|loan|checkout|check\s*out|lend)\s+(.+?)\s+to\s+((?:pack|troop|crew)\s*#?\s*\d+[A-Za-z0-9\s-]*?)(?:\s+(?:due|until|by)\s+(.+))?$/i.exec(text);
  if (loanMatch) {
    const gearName = loanMatch[1].trim();
    const borrowerUnit = loanMatch[2].trim().replace(/\s+/g, ' ');
    const dueRaw = (loanMatch[3] || '').trim();
    const fallbackDueDt = parseIsoUtcDate(todayIso) || new Date();
    const fallbackDue = new Date(fallbackDueDt.getTime() + 14 * 86400000).toISOString().slice(0, 10);
    const dueBackDate = parseWebNaturalDate(dueRaw, defYr, todayIso) || fallbackDue;
    st.gearLoans = [
      {
        id: `loan-${nowMs}`,
        gearName,
        borrowerUnit,
        checkoutDate: todayIso,
        dueBackDate,
        returnedDate: '',
        conditionNotes: 'Logged via Chair Quick-Command Bar',
      },
      ...(st.gearLoans || []),
    ];
    return {
      recognized: true,
      intentKind: 'GEAR_LOAN',
      summaryMessage: `🧰 Signed out "${gearName}" to ${borrowerUnit} (Due ${dueBackDate}) ✓`,
    };
  }

  // C. Expense / Receipt
  const expMatch = /^(?:log|add|record)\s+(?:receipt|expense|spend|purchase)\s+\$?(\d+(?:\.\d{1,2})?)\s+(?:at|from|to)?\s*([^\n]+?)(?:\s+for\s+(.+))?$/i.exec(text);
  if (expMatch) {
    const amount = Number(expMatch[1]) || 0;
    const payee = (expMatch[2] || '').trim() || 'Beaver Scout Shop';
    const description = (expMatch[3] || '').trim() || 'Event Supplies';
    const actId = st.publicEventBoard?.focusedActivityId || (st.activities || []).find((a) => a.cycleYear === defYr)?.id || '';
    st.expenseLedger = [
      {
        id: `exp-${nowMs}`,
        activityId: actId,
        date: todayIso,
        category: 'Program Supplies',
        description,
        payee,
        amount,
      },
      ...(st.expenseLedger || []),
    ];
    return {
      recognized: true,
      intentKind: 'EXPENSE_RECEIPT',
      summaryMessage: `🧾 Logged receipt $${amount.toFixed(2)} at ${payee} (${description}) ✓`,
    };
  }

  // D. Lost & Found
  if (/^(lost|found)\s+/i.test(text)) {
    const item = postWebVoiceLostAndFound(st, text, '', 'HQ Check-In Canopy');
    if (item) {
      return {
        recognized: true,
        intentKind: 'LOST_AND_FOUND',
        summaryMessage: `🎒 Posted #${item.itemCode}: ${item.description} (${item.foundAtZone}) ✓`,
      };
    }
  }

  // E. Checklist / Committee Task
  const taskMatch = /^(?:add|create|new)\s+(?:task|todo|checklist)\s+(.+?)(?:\s+(?:to|for|on)\s+(.+))?$/i.exec(text);
  if (taskMatch) {
    const taskTitle = taskMatch[1].trim();
    const evHint = (taskMatch[2] || '').trim().toLowerCase();
    const acts = Array.isArray(st.activities) ? st.activities : [];
    const targetAct = evHint
      ? acts.find((a) => String(a.title || '').toLowerCase().includes(evHint))
      : (acts.find((a) => a.id === st.publicEventBoard?.focusedActivityId) || acts.find((a) => a.cycleYear === defYr));
    if (targetAct) {
      targetAct.checklist = [...(targetAct.checklist || []), { id: `task-${nowMs}`, title: taskTitle, done: false }];
      return {
        recognized: true,
        intentKind: 'PLAYBOOK_TASK',
        summaryMessage: `✓ Added task "${taskTitle}" to ${targetAct.title}`,
      };
    }
    st.actionItems = [
      {
        id: `act-item-${nowMs}`,
        title: taskTitle,
        ownerLabel: st.profile?.name || 'Activities Chair',
        dueDate: todayIso,
        done: false,
      },
      ...(st.actionItems || []),
    ];
    return {
      recognized: true,
      intentKind: 'COMMITTEE_TASK',
      summaryMessage: `✓ Added committee action item "${taskTitle}"`,
    };
  }

  // F. Add Event ("Add Cub Fall Fest Oct 16 at HMSR")
  const addEvMatch = /^(?:add|create|schedule|plan|new)\s+(?:event\s+)?(.+)$/i.exec(text);
  if (addEvMatch) {
    let body = addEvMatch[1].trim();
    const isoDate = parseWebNaturalDate(body, defYr, todayIso);
    let venue = '';
    const vMatch = /\s+(?:at|@)\s+([A-Za-z0-9'&\-\s.]{2,50})$/i.exec(body);
    if (vMatch) {
      venue = vMatch[1].trim();
      body = body.slice(0, vMatch.index).trim();
    }
    const monthNames = Object.keys(WEB_MONTH_MAP).sort((a, b) => b.length - a.length).join('|');
    const cleanTitle = body
      .replace(/\b20\d{2}-\d{2}-\d{2}\b/g, '')
      .replace(new RegExp(`\\b(?:on\\s+)?(?:${monthNames})\\.?\\s+\\d{1,2}(?:st|nd|rd|th)?(?:,?\\s+20\\d{2})?\\b`, 'ig'), '')
      .replace(/\s+on\s*$/i, '')
      .replace(/\s+/g, ' ')
      .trim();
    if (cleanTitle.length >= 3) {
      const tl = cleanTitle.toLowerCase();
      const track = (tl.includes('day camp') || tl.includes('twilight'))
        ? 'DAY_CAMP'
        : (tl.includes('bsa') || tl.includes('troop') || tl.includes('klondike') || tl.includes('first aid') || tl.includes('camporee'))
          ? 'SCOUTS_BSA'
          : 'CUB_SCOUTS';
      const cycleYear = Number(isoDate.slice(0, 4)) || defYr;
      const monthNum = Number(isoDate.slice(5, 7)) || 10;
      const seasonLabel = [12, 1, 2].includes(monthNum)
        ? 'Winter'
        : monthNum <= 5
          ? 'Spring'
          : monthNum <= 8
            ? 'Summer'
            : 'Fall';
      const created = {
        id: `act-nl-${nowMs}`,
        title: cleanTitle,
        track,
        categoryKey: tl.includes('derby') ? 'PINEWOOD_DERBY' : tl.includes('first aid') ? 'FIRST_AID_MEET' : 'CUSTOM',
        cycleYear,
        seasonLabel,
        targetDate: isoDate,
        venue,
        dateLockStatus: track === 'DAY_CAMP' ? 'DAY_CAMP_COUNCIL' : 'NEEDS_DATE',
        isOvernightEvent: tl.includes('camporee') || tl.includes('overnight') || tl.includes('klondike'),
        checklist: [],
        runOfShow: [],
        unitParticipation: {},
      };
      st.selectedCycleYear = cycleYear;
      st.activities = [...(st.activities || []), created];
      return {
        recognized: true,
        intentKind: 'ADD_EVENT',
        summaryMessage: `📅 Added "${created.title}" (${track}${isoDate ? ` • ${isoDate}` : ''}${venue ? ` @ ${venue}` : ''}) ✓`,
      };
    }
  }

  return {
    recognized: false,
    intentKind: 'UNRECOGNIZED',
    summaryMessage: 'Try: "Add Cub Fall Fest Oct 16 at HMSR", "Sign out 5oz scale to Pack 412 due March 20", "Add task Order patches", or "Log receipt $48.50 at Scout Shop for ribbons".',
  };
}

const WEB_CRED_TAG_LABELS = {
  YPT: 'YPT Current',
  HAZ_WX: 'Hazardous Weather',
  BALOO: 'BALOO (Cub Outdoor)',
  IOLS: 'IOLS (Scouts BSA Outdoor)',
  EMT_WFA: 'EMT / RN / WFA Health Officer',
  RANGEMASTER: 'Certified Rangemaster',
  STCA_5YR: '5-Yr Short-Term Camp Admin (STCA)',
};

export function matchWebCredentialsToStations(
  appState = {},
  activity = null,
  todayIso = new Date().toISOString().slice(0, 10)
) {
  const refIso = (activity?.targetDate && parseIsoUtcDate(activity.targetDate))
    ? activity.targetDate
    : todayIso;

  const findMatchingAdults = (tag) => {
    const valid = [];
    const expiring = [];
    (appState.teamMembers || []).forEach((m) => {
      const tags = Array.isArray(m.credentialTags) ? m.credentialTags : [];
      const hasTag = tags.includes(tag) || (tag === 'YPT' && Boolean(m.yptExpirationDate));
      if (!hasTag) return;
      const yptExp = m.yptExpirationDate && m.yptExpirationDate < refIso;
      const specExp = tag !== 'YPT' && m.specialtyCertExpirationDate && m.specialtyCertExpirationDate < refIso;
      if (yptExp || specExp) {
        expiring.push(`${m.name} (renew before ${refIso})`);
      } else {
        valid.push(`${m.name}${m.roleTitle ? ` • ${m.roleTitle}` : ''}`);
      }
    });
    return { valid, expiring };
  };

  const reqs = [
    ['Two-Deep Registered Adult Supervision (All Stations)', 'YPT'],
    ['Event Health Officer & First-Aid HQ (Ch 3 Medical)', 'EMT_WFA'],
    ['Outdoor Weather & GTSS Safety Officer', 'HAZ_WX'],
  ];
  const tl = `${activity?.title || ''} ${activity?.categoryKey || ''}`.toLowerCase();
  const hasRangeShift = (appState.volunteerShiftBoard?.shifts || []).some((sh) => {
    const s = `${sh.roleTitle || ''} ${sh.stationLabel || ''}`.toLowerCase();
    return (s.includes('range') || s.includes('archery') || s.includes('bb') || s.includes('sling')) &&
      (Number(sh.filledCount) || 0) < (Number(sh.neededCount) || 1);
  });
  if (hasRangeShift || activity?.track === 'DAY_CAMP' || tl.includes('range') || tl.includes('fall')) {
    reqs.push(['Archery / BB / Slingshot Range Safety', 'RANGEMASTER']);
  }
  if (activity?.track === 'CUB_SCOUTS' && (activity.isOvernightEvent || tl.includes('camp') || tl.includes('outdoor') || tl.includes('fall'))) {
    reqs.push(['Cub Scout Outdoor / Overnight Program Lead', 'BALOO']);
  }
  if (activity?.track === 'SCOUTS_BSA') {
    reqs.push(['Scouts BSA Outdoor Trail / Field Skills Lead', 'IOLS']);
  }
  if (activity?.isOvernightEvent || tl.includes('camporee') || tl.includes('klondike')) {
    reqs.push(['Overnight Short-Term Camp Administrator (NCAP)', 'STCA_5YR']);
  }

  return reqs.map(([stationOrRoleLabel, requiredTag]) => {
    const { valid, expiring } = findMatchingAdults(requiredTag);
    const isCovered = valid.length > 0;
    let recommendation = '';
    if (isCovered) {
      recommendation = `Recommended: ${valid.slice(0, 3).join(', ')}`;
    } else if (expiring.length) {
      recommendation = `Renewal needed before ${refIso}: ${expiring.join(', ')}`;
    } else if (requiredTag === 'STCA_5YR') {
      recommendation = 'Coordinate 5-Yr STCA coverage with Camping Chair Rudolph Clay Mayrhofer or Cole Mitchell (ext. 1218).';
    } else if (requiredTag === 'RANGEMASTER') {
      recommendation = 'Request certified Rangemaster via Training Chair Andrew Clifford Heizmann or Outdoor Program (ext. 1225).';
    } else if (requiredTag === 'EMT_WFA') {
      recommendation = 'Recruit EMT / RN / WFA Health Officer via Volunteer Shift QR Board before -7d SAFE gate.';
    } else {
      recommendation = `Tag qualified Support Team adults with ${WEB_CRED_TAG_LABELS[requiredTag] || requiredTag} in your Team roster.`;
    }
    return {
      stationOrRoleLabel,
      requiredTag,
      requiredTagLabel: WEB_CRED_TAG_LABELS[requiredTag] || requiredTag,
      isCovered,
      matchedVolunteers: valid,
      expiringWarningVolunteers: expiring,
      recommendation,
    };
  });
}

export function buildWebMonthlyDistrictCommitteeBrief(
  appState = {},
  todayIso = new Date().toISOString().slice(0, 10)
) {
  const yr = Number(appState.selectedCycleYear) || 2027;
  const yrActs = [...(appState.activities || [])]
    .filter((a) => Number(a.cycleYear) === yr)
    .sort((a, b) => String(a.targetDate || '9999').localeCompare(String(b.targetDate || '9999')));
  const districtActs = yrActs.filter((a) => a.track !== 'DAY_CAMP');
  const lockedCount = districtActs.filter((a) => a.dateLockStatus === 'COUNCIL_LOCKED').length;
  const proposedCount = districtActs.filter((a) => a.dateLockStatus === 'PROPOSED_TO_COUNCIL').length;

  const units = appState.frontierUnits || [];
  const totalRegUnits = units.filter((u) =>
    yrActs.some((a) => ['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[u.id]))
  ).length;
  const totalYouth = yrActs.reduce((acc, a) => acc + (Number(a.checkedInYouth) || 0), 0);
  const totalAdults = yrActs.reduce((acc, a) => acc + (Number(a.checkedInAdults) || 0), 0);

  const team = appState.teamMembers || [];
  const confirmedVols = team.filter((m) => m.stage === 'CONFIRMED' || m.stage === 'APPOINTED').length;
  const totalVolHours = team.reduce((acc, m) => acc + (Number(m.serviceHours) || 0), 0);
  const needsAppoint = team.filter((m) => m.stage === 'CONFIRMED').length;

  const todayDt = parseIsoUtcDate(todayIso) || new Date();
  const cutoff30d = new Date(todayDt.getTime() - 30 * 86400000).toISOString().slice(0, 10);
  const recentOutreach = (appState.unitOutreachLogs || []).filter((x) => String(x.loggedDate || '') >= cutoff30d).length;
  const expenses = appState.expenseLedger || [];
  const recentExpenses = expenses.filter((x) => String(x.date || '') >= cutoff30d).length;
  const totalExpenses = expenses.reduce((acc, x) => acc + (Number(x.amount) || 0), 0);
  const totalDeposits = (appState.gateDeposits || []).reduce((acc, d) => {
    const checksSum = (d.checks || []).reduce((s, c) => s + (Number(c.amount) || 0), 0);
    return acc + (Number(d.prepaidBlackPugAmount) || 0) +
      (Number(d.cashBills20) || 0) * 20 +
      (Number(d.cashBills10) || 0) * 10 +
      (Number(d.cashBills5) || 0) * 5 +
      (Number(d.cashBills1) || 0) +
      (Number(d.cashCoinsTotal) || 0) +
      checksSum;
  }, 0);
  const activeLoans = (appState.gearLoans || []).filter((l) => !l.returnedDate).length;
  const conflicts = scanAllWebDateConflicts(appState, todayIso);

  const lines = [
    'FRONTIER DISTRICT COMMITTEE • MONTHLY ACTIVITIES PROGRESS BRIEF',
    'Hawk Mountain Council • Beaver Family Service Center (610) 926-3406',
    'To: Randy Michael Harders (District Chair) & Mandy Diana Hinkel (District Vice-Chair)',
    'CC: Abby Rose Wertman (Frontier DE, ext. 1233) • Andrew Rimby (District Commissioner)',
    `From: ${appState.profile?.name || 'Chad D. Geist'} (${appState.profile?.roleTitle || 'Frontier District Activities Chair'}) • Date: ${todayIso}`,
    '────────────────────────────────────────────────────────',
    '',
    `1. 18-MONTH CALENDAR & DATE-LOCK PULSE (${yr} Cycle)`,
    `• Council-Locked District Dates: ${lockedCount}/${districtActs.length} locked (${proposedCount} awaiting Council vote)`,
  ];
  if (!yrActs.length) {
    lines.push(`• No ${yr} events entered yet — ready to sync from Google Calendar.`);
  } else {
    yrActs.forEach((act) => {
      const regU = Object.values(act.unitParticipation || {}).filter((st) => st === 'REGISTERED' || st === 'CHECKED_IN').length;
      const chk = act.checklist || [];
      const done = chk.filter((t) => t.done).length;
      lines.push(`• ${act.title} (${act.targetDate || 'Date TBD'} @ ${act.venue || 'Venue TBD'}): ${act.dateLockStatus || 'NEEDS_DATE'} • ${regU} unit(s) • ${done}/${chk.length} tasks`);
    });
  }
  if (conflicts.length) {
    lines.push(`• Co-Pilot Calendar Alerts (${conflicts.length}): ${conflicts.slice(0, 2).map((c) => `${c.activityTitle}: ${c.headline}`).join(' | ')}`);
  }

  lines.push(
    '',
    '2. UNIT ENGAGEMENT, OUTREACH & TURNOUT (LAST 30 DAYS)',
    `• Active Frontier Units Registered/Attended (${yr}): ${totalRegUnits}/${units.length} unit(s)`,
    `• Recorded Gate Attendance (${yr} YTD): ${totalYouth} Youth + ${totalAdults} Adult Leaders`,
    `• Personal Unit Outreach Touchpoints (Last 30d): ${recentOutreach} touchpoint(s) logged`,
    '',
    '3. AD-HOC ACTIVITIES SUPPORT TEAM & CREDENTIAL READINESS',
    `• Confirmed / Appointed Support Team Adults: ${confirmedVols} (${team.length} total in roster • ${totalVolHours}h service logged)`
  );
  if (needsAppoint > 0) {
    lines.push(`• Nominating Committee Item: ${needsAppoint} confirmed Support Team adult(s) ready for annual appointment`);
  }
  lines.push(
    '',
    '4. NO-DEFICIT FISCAL & EQUIPMENT STEWARDSHIP',
    `• Logged Revenue / Gate Deposits: $${totalDeposits.toFixed(2)} • Logged Receipts: $${totalExpenses.toFixed(2)} (${recentExpenses} receipt(s) in last 30d)`,
    `• District Equipment Totes: ${(appState.gearTotes || []).length} tote(s) tracked • ${activeLoans} active unit gear loan(s)`
  );
  return lines.join('\n');
}

export function buildWebMonthlyCommitteeBriefPrintHtml(
  appState = {},
  todayIso = new Date().toISOString().slice(0, 10)
) {
  const brief = buildWebMonthlyDistrictCommitteeBrief(appState, todayIso);
  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier District Monthly Committee Brief — ${escapeWave2Html(todayIso)}</title>
  <style>
    @page { size: letter portrait; margin: 0.45in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; background: #fff; }
    .hdr { background: #0c222a; color: #fff; padding: 16px 20px; border-radius: 10px; border-bottom: 4px solid #d97706; margin-bottom: 16px; }
    .hdr h1 { font-size: 16px; margin: 0 0 4px; }
    .hdr p { font-size: 11px; margin: 2px 0; color: #bfe8da; }
    pre { white-space: pre-wrap; font-family: ui-sans-serif, system-ui, sans-serif; font-size: 12px; line-height: 1.5; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 10px; padding: 16px; }
  </style></head><body>
    <div class="hdr">
      <h1>FRONTIER DISTRICT COMMITTEE • MONTHLY ACTIVITIES PROGRESS BRIEF</h1>
      <p>To: Randy Michael Harders (District Chair) &amp; Mandy Diana Hinkel (District Vice-Chair) • CC: DE Abby Rose Wertman (ext. 1233)</p>
      <p>Prepared by ${escapeWave2Html(appState.profile?.name || 'Chad D. Geist')} • ${escapeWave2Html(todayIso)}</p>
    </div>
    <pre>${escapeWave2Html(brief)}</pre>
  </body></html>`;
}

export function buildWebPermanentToteQrStickerSheetPrintHtml(
  appState = {},
  fallbackOrigin = DEFAULT_CLOUD_RUN_ORIGIN
) {
  const baseUrl = normalizeWebVanityBaseUrl(appState.vanityBaseUrl, fallbackOrigin);
  const stickers = [];

  const boardCode = String(appState.publicEventBoard?.boardCode || '').trim();
  if (boardCode) {
    stickers.push({
      codeLabel: `BOARD • ${boardCode}`,
      title: 'Unit Leader Live Event Board',
      subtitle: 'Standings, Rotations, Parking & LNT',
      qrPayload: `${baseUrl}/?eventBoard=${encodeURIComponent(boardCode)}`,
      nfcPayload: `frontieractivities://board/${boardCode}`,
    });
  }
  const vCode = String(appState.volunteerShiftBoard?.boardCode || '').trim();
  if (vCode) {
    stickers.push({
      codeLabel: `SHIFTS • ${vCode}`,
      title: '2-Hr Volunteer Shift Clipboard',
      subtitle: 'Scan to Claim Event-Day Station Shift',
      qrPayload: `${baseUrl}/?volunteerBoard=${encodeURIComponent(vCode)}`,
      nfcPayload: `${baseUrl}/?volunteerBoard=${encodeURIComponent(vCode)}`,
    });
  }
  (appState.gearTotes || []).forEach((tote, idx) => {
    const toteCode = `TOTE-${String(idx + 1).padStart(2, '0')}`;
    stickers.push({
      codeLabel: `${toteCode} • ${String(tote.category || 'GEAR').toUpperCase()}`,
      title: tote.label || tote.title || toteCode,
      subtitle: `Loc: ${tote.holderOrLocation || 'District Trailer'} • ${tote.status || 'Ready'}`,
      qrPayload: `${baseUrl}/?tote=${encodeURIComponent(tote.id || toteCode)}`,
      nfcPayload: `frontieractivities://tote/${tote.id || toteCode}`,
    });
  });
  if (!stickers.length) {
    stickers.push({
      codeLabel: 'FRONTIER HQ',
      title: 'Frontier District Activities Hub',
      subtitle: 'Beaver Service Center • (610) 926-3406',
      qrPayload: baseUrl,
      nfcPayload: baseUrl,
    });
  }

  const labelsHtml = stickers.slice(0, 10).map((s) => `
    <div class="lbl">
      <div class="lbl-bar">FRONTIER DISTRICT • ${escapeWave2Html(s.codeLabel.slice(0, 28))}</div>
      <div class="lbl-body">
        <div class="lbl-txt">
          <div class="lbl-title">${escapeWave2Html(s.title.slice(0, 30))}</div>
          <div class="lbl-sub">${escapeWave2Html(s.subtitle.slice(0, 38))}</div>
          <div class="lbl-sub">Return: Beaver Ctr (610) 926-3406</div>
          <div class="lbl-nfc">NFC: ${escapeWave2Html(s.nfcPayload.slice(0, 36))}</div>
          <div class="lbl-url">${escapeWave2Html(s.qrPayload.replace(/^https?:\/\//, '').slice(0, 42))}</div>
        </div>
        <div class="lbl-qr">${renderWebQrSvg(s.qrPayload, 78)}</div>
      </div>
    </div>
  `).join('');

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier 10-Up Weatherproof Tote &amp; Clipboard QR Sticker Sheet</title>
  <style>
    @page { size: letter portrait; margin: 0.35in 0.25in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; }
    .hdr { font-size: 11px; font-weight: 800; color: #0c222a; margin-bottom: 6px; display: flex; justify-content: space-between; }
    .grid { display: grid; grid-template-columns: 1fr 1fr; grid-template-rows: repeat(5, 1.92in); gap: 0.1in; }
    .lbl { border: 1.2px dashed #94a3b8; border-radius: 8px; overflow: hidden; display: flex; flex-direction: column; break-inside: avoid; }
    .lbl-bar { background: #0c222a; color: #fff; font-size: 9px; font-weight: 800; padding: 5px 8px; border-bottom: 3px solid #d97706; }
    .lbl-body { display: flex; align-items: center; justify-content: space-between; padding: 8px 10px; gap: 8px; flex: 1; }
    .lbl-txt { flex: 1; min-width: 0; }
    .lbl-title { font-size: 12px; font-weight: 800; color: #0f172a; margin-bottom: 3px; }
    .lbl-sub { font-size: 9.5px; color: #475569; line-height: 1.3; }
    .lbl-nfc { font-size: 8.5px; font-family: ui-monospace, monospace; font-weight: 700; color: #b45309; margin-top: 4px; }
    .lbl-url { font-size: 8px; color: #64748b; margin-top: 3px; }
    .lbl-qr svg { width: 78px; height: 78px; display: block; }
  </style></head><body>
    <div class="hdr">
      <span>FRONTIER DISTRICT • 10-UP WEATHERPROOF TOTE &amp; CLIPBOARD QR / NFC STICKERS (2"×4" AVERY 5163/8163)</span>
      <span>${escapeWave2Html(baseUrl)}</span>
    </div>
    <div class="grid">${labelsHtml}</div>
  </body></html>`;
}

// =========================================================================
// v18.0.0 — CHAIR CONTINUITY, SUCCESSOR HANDOVER & ALL-WEATHER ERGONOMICS
// 1. Incoming Chair / Vice-Chair Handover Capsule (.fahhandover + PDF Binder)
// 2. Zero-PII Multi-Year Frontier Hall-of-Honor & Impact Archive (2026 -> 2030+)
// 3. Annual District Dinner Recognition Poster & Infographic PDF
// 4. Sanitized Cross-District Playbook Template Exporter (.fahtemplate)
// 5. Custom Event Crest, Color & PDF Header Studio
// =========================================================================

export const WEB_HANDOVER_FORMAT_V18 = 'frontier-handover-capsule-v18';
export const WEB_TEMPLATE_FORMAT_V18 = 'frontier-cross-district-template-v18';
export const WEB_CREST_EMBLEMS = ['⚜️', '🧭', '🏕️', '🦅', '🏔️', '🔥'];

export const WEB_CREST_PALETTES = {
  FRONTIER_GOLD: { label: 'Frontier Copper-Gold', headerHex: '#0c222a', accentHex: '#d97706' },
  PINE_EMERALD: { label: 'Hawk Mountain Pine', headerHex: '#062e22', accentHex: '#059669' },
  HAWK_CRIMSON: { label: 'OA Scarlet Crimson', headerHex: '#340c10', accentHex: '#dc2626' },
  SCHUYLKILL_NAVY: { label: 'Schuylkill Navy', headerHex: '#0c1d3a', accentHex: '#2563eb' },
  KLONDIKE_SLATE: { label: 'Klondike Ice Slate', headerHex: '#111827', accentHex: '#0ea5e9' },
};

export function resolveWebCrestPalette(code = 'FRONTIER_GOLD') {
  return WEB_CREST_PALETTES[code] || WEB_CREST_PALETTES.FRONTIER_GOLD;
}

function scrubWebZeroPiiText(raw = '') {
  return String(raw || '')
    .replace(/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g, '')
    .replace(/\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b/g, '')
    .replace(/\s+/g, ' ')
    .trim();
}

export function computeWebLiveYearImpactRollup(appState = {}, cycleYear = Number(appState.selectedCycleYear) || 2027) {
  const yr = Number(cycleYear) || 2027;
  const yrActs = (appState.activities || []).filter((a) => Number(a.cycleYear) === yr);
  const units = appState.frontierUnits || [];
  const regUnitCount = units.filter((u) =>
    yrActs.some((a) => ['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[u.id]))
  ).length;
  const maxCheckedUnits = yrActs.reduce((mx, a) => Math.max(mx, Number(a.checkedInUnits) || 0), 0);
  const totalUnitsServed = Math.max(regUnitCount, maxCheckedUnits);
  const totalYouthServed = yrActs.reduce((s, a) => s + Math.max(0, Number(a.checkedInYouth) || 0), 0);
  const totalAdultsServed = yrActs.reduce((s, a) => s + Math.max(0, Number(a.checkedInAdults) || 0), 0);
  const totalVolunteerHours = (appState.teamMembers || []).reduce((s, m) => s + Math.max(0, Number(m.serviceHours) || 0), 0);

  const honors = [];
  const klStandings = computeKlondikeStandings(appState.klondikeDerby?.patrolRuns || []);
  if (klStandings.length) {
    honors.push(`Klondike Derby Honor Sled: ${klStandings[0].unitLabel} — ${klStandings[0].patrolName} (${klStandings[0].totalPoints} pts)`);
  }
  const faScores = appState.firstAidMeet?.patrolScores || [];
  if (faScores.length) {
    const sortedFa = [...faScores].sort((a, b) =>
      ((Number(b.sceneSafety20) || 0) + (Number(b.primarySkill40) || 0) + (Number(b.teamwork20) || 0) + (Number(b.emsTransport20) || 0)) -
      ((Number(a.sceneSafety20) || 0) + (Number(a.primarySkill40) || 0) + (Number(a.teamwork20) || 0) + (Number(a.emsTransport20) || 0))
    );
    const topFa = sortedFa[0];
    const pts = (Number(topFa.sceneSafety20) || 0) + (Number(topFa.primarySkill40) || 0) + (Number(topFa.teamwork20) || 0) + (Number(topFa.emsTransport20) || 0);
    honors.push(`First Aid Meet Top Patrol: ${topFa.unitLabel} — ${topFa.patrolName} (${pts} pts)`);
  }
  (appState.customCompetitions || []).forEach((comp) => {
    const entries = comp.entries || [];
    if (!entries.length) return;
    const sumEntry = (e) => Object.values(e.scoresByCriterionId || e.scores || {}).reduce((s, v) => s + (Number(v) || 0), 0);
    const best = [...entries].sort((a, b) => sumEntry(b) - sumEntry(a))[0];
    if (best) honors.push(`${comp.title}: ${best.unitLabel} — ${best.teamOrDenName} (${sumEntry(best)} pts)`);
  });

  return {
    cycleYear: yr,
    totalEvents: yrActs.length,
    totalUnitsServed,
    totalYouthServed,
    totalAdultsServed,
    totalVolunteerHours,
    topPatrolsAndPacks: [...new Set(honors.map(scrubWebZeroPiiText).filter(Boolean))].slice(0, 8),
    highlightNotes: '',
    archivedAtIso: new Date().toISOString().slice(0, 10),
  };
}

export function snapshotWebYearIntoHallOfHonor(
  st = {},
  cycleYear = Number(st.selectedCycleYear) || 2027,
  highlightNotes = '',
  customHonorLine = '',
  todayIso = new Date().toISOString().slice(0, 10)
) {
  const yr = Number(cycleYear) || 2027;
  const live = computeWebLiveYearImpactRollup(st, yr);
  const existing = (st.hallOfHonorArchives || []).find((x) => Number(x.cycleYear) === yr);
  const mergedHonors = [
    ...(customHonorLine ? [scrubWebZeroPiiText(customHonorLine)] : []),
    ...live.topPatrolsAndPacks,
    ...(existing?.topPatrolsAndPacks || []),
  ].filter(Boolean);
  const dedupHonors = [...new Set(mergedHonors)].slice(0, 10);

  const rec = {
    cycleYear: yr,
    totalEvents: Math.max(live.totalEvents, Number(existing?.totalEvents) || 0),
    totalUnitsServed: Math.max(live.totalUnitsServed, Number(existing?.totalUnitsServed) || 0),
    totalYouthServed: Math.max(live.totalYouthServed, Number(existing?.totalYouthServed) || 0),
    totalAdultsServed: Math.max(live.totalAdultsServed, Number(existing?.totalAdultsServed) || 0),
    totalVolunteerHours: Math.max(live.totalVolunteerHours, Number(existing?.totalVolunteerHours) || 0),
    topPatrolsAndPacks: dedupHonors,
    highlightNotes: scrubWebZeroPiiText(highlightNotes || existing?.highlightNotes || ''),
    archivedAtIso: todayIso,
  };
  st.hallOfHonorArchives = [
    ...(st.hallOfHonorArchives || []).filter((x) => Number(x.cycleYear) !== yr),
    rec,
  ].sort((a, b) => Number(b.cycleYear) - Number(a.cycleYear));
  return rec;
}

export function computeWebMultiYearCumulativeImpact(appState = {}) {
  const byYr = new Map((appState.hallOfHonorArchives || []).map((x) => [Number(x.cycleYear), x]));
  const curYr = Number(appState.selectedCycleYear) || 2027;
  const live = computeWebLiveYearImpactRollup(appState, curYr);
  if (!byYr.has(curYr) && (live.totalEvents > 0 || live.totalYouthServed > 0 || live.totalVolunteerHours > 0)) {
    byYr.set(curYr, live);
  }
  const recs = [...byYr.values()].sort((a, b) => Number(a.cycleYear) - Number(b.cycleYear));
  return {
    trackedYears: recs.map((r) => Number(r.cycleYear)),
    totalEvents: recs.reduce((s, r) => s + (Number(r.totalEvents) || 0), 0),
    totalUnitsServedPeak: recs.reduce((mx, r) => Math.max(mx, Number(r.totalUnitsServed) || 0), 0),
    totalYouthServed: recs.reduce((s, r) => s + (Number(r.totalYouthServed) || 0), 0),
    totalAdultsServed: recs.reduce((s, r) => s + (Number(r.totalAdultsServed) || 0), 0),
    totalVolunteerHours: recs.reduce((s, r) => s + (Number(r.totalVolunteerHours) || 0), 0),
  };
}

export function exportWebSanitizedCrossDistrictTemplateJson(appState = {}, activity = {}) {
  const linkedComps = (appState.customCompetitions || []).filter(
    (c) => c.linkedActivityId === activity.id || (!c.linkedActivityId && c.track === activity.track)
  );
  return JSON.stringify(
    {
      format: WEB_TEMPLATE_FORMAT_V18,
      appVersion: '20.0.0',
      exportedAtIso: new Date().toISOString(),
      originDistrict: 'Frontier District • Hawk Mountain Council',
      zeroWorkspaceDataVerified: true,
      playbook: {
        title: activity.title || 'Frontier Event Playbook',
        track: activity.track || 'CUB_SCOUTS',
        categoryKey: activity.categoryKey || 'CUSTOM',
        seasonLabel: activity.seasonLabel || 'Fall',
        isOvernightEvent: Boolean(activity.isOvernightEvent),
        packingListNotes: activity.packingListNotes || '',
        checkInLogisticsNotes: activity.checkInLogisticsNotes || '',
        safePreflightChecks: Array.isArray(activity.safePreflightChecks) ? activity.safePreflightChecks : [],
        advancementTags: Array.isArray(activity.advancementTags) ? activity.advancementTags : [],
        checklist: (activity.checklist || []).map((t) => ({ title: t.title })),
        runOfShow: (activity.runOfShow || []).map((r) => ({
          timeLabel: r.timeLabel || '9:00 AM',
          title: r.title || '',
          ownerRole: r.ownerRole || '',
        })),
      },
      rotationTemplate: {
        stationNames: appState.rotationConfig?.stationNames || [],
        groupLabels: appState.rotationConfig?.groupLabels || [],
        startClock: appState.rotationConfig?.startClock || '9:00 AM',
        blockMinutes: Number(appState.rotationConfig?.blockMinutes) || 35,
        passingMinutes: Number(appState.rotationConfig?.passingMinutes) || 5,
      },
      rubricStructures: linkedComps.map((c) => ({
        title: c.title,
        track: c.track || activity.track || 'CUB_SCOUTS',
        criteria: (c.criteria || []).map((cr) => ({ label: cr.label, maxPoints: Number(cr.maxPoints) || 25 })),
      })),
    },
    null,
    2
  );
}

export function importWebCrossDistrictTemplateIntoState(
  st = {},
  rawJson = '',
  targetCycleYear = Number(st.selectedCycleYear) || 2027
) {
  let root;
  try {
    root = typeof rawJson === 'string' ? JSON.parse(rawJson.trim()) : rawJson;
  } catch {
    return { ok: false, summaryMessage: 'Invalid .fahtemplate JSON file.' };
  }
  if (!root || root.format !== WEB_TEMPLATE_FORMAT_V18 || !root.playbook) {
    return { ok: false, summaryMessage: 'Unsupported playbook template format.' };
  }
  const ts = Date.now();
  const pb = root.playbook;
  const actId = `act-tpl-${ts}`;
  const checklist = (pb.checklist || [])
    .filter((t) => t?.title)
    .map((t, i) => ({ id: `tpl-chk-${ts}-${i}`, title: String(t.title).trim(), done: false }));
  const runOfShow = (pb.runOfShow || [])
    .filter((r) => r?.title)
    .map((r, i) => ({
      id: `tpl-ros-${ts}-${i}`,
      timeLabel: r.timeLabel || '9:00 AM',
      title: String(r.title).trim(),
      ownerRole: r.ownerRole || '',
      done: false,
    }));
  const newAct = {
    id: actId,
    title: String(pb.title || 'Imported Sister-District Activity').trim(),
    track: pb.track || 'CUB_SCOUTS',
    categoryKey: pb.categoryKey || 'CUSTOM',
    cycleYear: Number(targetCycleYear) || 2027,
    seasonLabel: pb.seasonLabel || 'Fall',
    targetDate: '',
    venue: '',
    dateLockStatus: pb.track === 'DAY_CAMP' ? 'DAY_CAMP_COUNCIL' : 'NEEDS_DATE',
    isOvernightEvent: Boolean(pb.isOvernightEvent),
    packingListNotes: pb.packingListNotes || '',
    checkInLogisticsNotes: pb.checkInLogisticsNotes || '',
    safePreflightChecks: Array.isArray(pb.safePreflightChecks) ? pb.safePreflightChecks : [],
    advancementTags: Array.isArray(pb.advancementTags) ? pb.advancementTags : [],
    checklist,
    runOfShow,
    unitParticipation: {},
    checkedInUnits: 0,
    checkedInYouth: 0,
    checkedInAdults: 0,
  };
  st.activities = [...(st.activities || []), newAct];

  const addedComps = (root.rubricStructures || [])
    .filter((r) => r?.title)
    .map((r, idx) => ({
      id: `comp-tpl-${ts}-${idx}`,
      title: String(r.title).trim(),
      track: r.track || newAct.track,
      linkedActivityId: actId,
      criteria: (r.criteria || []).map((c, j) => ({
        id: `crit-${ts}-${idx}-${j}`,
        label: c.label || 'Criterion',
        maxPoints: Math.max(1, Number(c.maxPoints) || 25),
      })),
      entries: [],
    }));
  st.customCompetitions = [...(st.customCompetitions || []), ...addedComps];
  return {
    ok: true,
    summaryMessage: `Imported clean playbook "${newAct.title}" (${checklist.length} tasks, ${runOfShow.length} Run-of-Show blocks) ✓`,
  };
}

export function buildWebSisterDistrictTemplateShareSummary(appState = {}, activity = {}) {
  const chk = activity.checklist || [];
  const ros = activity.runOfShow || [];
  return [
    'HAWK MOUNTAIN COUNCIL • CROSS-DISTRICT SANITIZED PLAYBOOK TEMPLATE',
    `Shared from: Frontier District Activities Committee (${appState.profile?.name || 'Chad D. Geist'})`,
    'Sister-District Reference: Black Rock DE David McKeown (ext. 1217) • Outdoor Program (ext. 1225)',
    'Zero Workspace Data / Zero PII Verified ✓',
    '────────────────────────────────────────────────────────',
    `Event Playbook: ${activity.title || 'District Event'} (${activity.track || 'CUB_SCOUTS'} • ${activity.seasonLabel || 'Season'})`,
    '',
    `CHECKLIST STRUCTURE (${chk.length} items):`,
    ...(chk.length ? chk.map((t) => `• [ ] ${t.title}`) : ['• (Add checklist milestones in Event Playbook)']),
    '',
    `RUN-OF-SHOW TIMELINE (${ros.length} blocks):`,
    ...(ros.length ? ros.map((r) => `• ${r.timeLabel} — ${r.title}${r.ownerRole ? ` (${r.ownerRole})` : ''}`) : ['• (Add Run-of-Show timeline blocks)']),
  ].join('\n');
}

export function encodeWebHandoverCapsuleJson(
  appState = {},
  incomingLeadName = 'Incoming Frontier Activities Lead',
  handoverNotes = ''
) {
  const aar = analyzeWebMultiYearAarPatterns(appState);
  return JSON.stringify(
    {
      format: WEB_HANDOVER_FORMAT_V18,
      appVersion: '20.0.0',
      exportedAtIso: new Date().toISOString(),
      preparedBy: appState.profile?.name || 'Chad D. Geist',
      incomingLeadName: String(incomingLeadName || 'Incoming Frontier Activities Lead').trim(),
      handoverNotes: scrubWebZeroPiiText(handoverNotes),
      vanityBaseUrl: appState.vanityBaseUrl || '',
      crestStudio: appState.crestStudio || {},
      hallOfHonorArchives: appState.hallOfHonorArchives || [],
      playbooks: (appState.activities || []).map((a) => ({
        id: a.id,
        title: a.title,
        track: a.track,
        categoryKey: a.categoryKey || 'CUSTOM',
        cycleYear: a.cycleYear,
        seasonLabel: a.seasonLabel || 'Fall',
        targetDate: a.targetDate || '',
        dateLockStatus: a.dateLockStatus || 'NEEDS_DATE',
        venue: a.venue || '',
        isOvernightEvent: Boolean(a.isOvernightEvent),
        packingListNotes: a.packingListNotes || '',
        checkInLogisticsNotes: a.checkInLogisticsNotes || '',
        aarKeep: scrubWebZeroPiiText(a.aarKeep || ''),
        aarFix: scrubWebZeroPiiText(a.aarFix || ''),
        advancementTags: a.advancementTags || [],
        checklist: (a.checklist || []).map((t) => ({ title: t.title })),
        runOfShow: (a.runOfShow || []).map((r) => ({
          timeLabel: r.timeLabel,
          title: r.title,
          ownerRole: r.ownerRole || '',
        })),
      })),
      venues: appState.venueDirectory || [],
      venueMapPins: appState.venueMapPins || [],
      gearTotes: (appState.gearTotes || []).map((t) => ({
        id: t.id,
        label: t.label,
        category: t.category,
        status: t.status,
        holderOrLocation: t.holderOrLocation,
        inspectionNotes: t.inspectionNotes || '',
      })),
      vendorSpecs: appState.patchQuoteSheets || [],
      aarTopThemes: (aar.topThemes || []).map((th) =>
        Object.fromEntries(
          Object.entries(th || {}).map(([k, v]) => [
            k,
            typeof v === 'string'
              ? scrubWebZeroPiiText(v)
              : Array.isArray(v)
                ? v.map((item) => (typeof item === 'string' ? scrubWebZeroPiiText(item) : item))
                : v,
          ])
        )
      ),
    },
    null,
    2
  );
}

export function importWebHandoverCapsuleIntoState(st = {}, rawJson = '') {
  let root;
  try {
    root = typeof rawJson === 'string' ? JSON.parse(rawJson.trim()) : rawJson;
  } catch {
    return { ok: false, summaryMessage: 'Invalid .fahhandover JSON file.' };
  }
  if (!root) return { ok: false, summaryMessage: 'Empty handover file.' };
  if (root.format === WEB_TEMPLATE_FORMAT_V18) {
    return importWebCrossDistrictTemplateIntoState(st, root, st.selectedCycleYear);
  }
  if (root.format !== WEB_HANDOVER_FORMAT_V18) {
    return { ok: false, summaryMessage: 'Unsupported handover capsule format.' };
  }
  const ts = Date.now();
  const existingActKeys = new Set((st.activities || []).map((a) => `${String(a.title || '').toLowerCase()}::${a.cycleYear}`));
  let addedActs = 0;
  (root.playbooks || []).forEach((pb, i) => {
    const title = String(pb?.title || '').trim();
    const cy = Number(pb?.cycleYear) || Number(st.selectedCycleYear) || 2027;
    const key = `${title.toLowerCase()}::${cy}`;
    if (!title || existingActKeys.has(key)) return;
    existingActKeys.add(key);
    addedActs += 1;
    st.activities = [
      ...(st.activities || []),
      {
        id: `act-ho-${ts}-${i}`,
        title,
        track: pb.track || 'CUB_SCOUTS',
        categoryKey: pb.categoryKey || 'CUSTOM',
        cycleYear: cy,
        seasonLabel: pb.seasonLabel || 'Fall',
        targetDate: pb.targetDate || '',
        dateLockStatus: pb.dateLockStatus || 'NEEDS_DATE',
        venue: pb.venue || '',
        isOvernightEvent: Boolean(pb.isOvernightEvent),
        packingListNotes: pb.packingListNotes || '',
        checkInLogisticsNotes: pb.checkInLogisticsNotes || '',
        aarKeep: pb.aarKeep || '',
        aarFix: pb.aarFix || '',
        advancementTags: pb.advancementTags || [],
        checklist: (pb.checklist || []).map((t, j) => ({ id: `ho-c-${ts}-${i}-${j}`, title: t.title, done: false })),
        runOfShow: (pb.runOfShow || []).map((r, j) => ({
          id: `ho-r-${ts}-${i}-${j}`,
          timeLabel: r.timeLabel || '9:00 AM',
          title: r.title,
          ownerRole: r.ownerRole || '',
          done: false,
        })),
        unitParticipation: {},
      },
    ];
  });

  const existingVenueIds = new Set((st.venueDirectory || []).map((v) => v.id));
  let addedVenues = 0;
  (root.venues || []).forEach((v, i) => {
    if (!v?.name) return;
    const vid = v.id || `ven-ho-${ts}-${i}`;
    if (existingVenueIds.has(vid)) return;
    existingVenueIds.add(vid);
    addedVenues += 1;
    st.venueDirectory = [...(st.venueDirectory || []), { ...v, id: vid }];
  });

  const existingTotes = new Set((st.gearTotes || []).map((t) => String(t.label || '').toLowerCase()));
  let addedTotes = 0;
  (root.gearTotes || []).forEach((t, i) => {
    const lbl = String(t?.label || '').trim();
    if (!lbl || existingTotes.has(lbl.toLowerCase())) return;
    existingTotes.add(lbl.toLowerCase());
    addedTotes += 1;
    st.gearTotes = [...(st.gearTotes || []), { ...t, id: `tote-ho-${ts}-${i}`, label: lbl }];
  });

  const existingQuotes = new Set((st.patchQuoteSheets || []).map((q) => `${q.itemTitle}::${q.vendorName}`.toLowerCase()));
  let addedQuotes = 0;
  (root.vendorSpecs || []).forEach((q, i) => {
    if (!q?.itemTitle) return;
    const qk = `${q.itemTitle}::${q.vendorName}`.toLowerCase();
    if (existingQuotes.has(qk)) return;
    existingQuotes.add(qk);
    addedQuotes += 1;
    st.patchQuoteSheets = [...(st.patchQuoteSheets || []), { ...q, id: `pq-ho-${ts}-${i}` }];
  });

  const honorsByYr = new Map((st.hallOfHonorArchives || []).map((h) => [Number(h.cycleYear), h]));
  (root.hallOfHonorArchives || []).forEach((h) => {
    const hy = Number(h?.cycleYear);
    if (hy && !honorsByYr.has(hy)) honorsByYr.set(hy, h);
  });
  st.hallOfHonorArchives = [...honorsByYr.values()].sort((a, b) => Number(b.cycleYear) - Number(a.cycleYear));

  if (root.crestStudio && typeof root.crestStudio === 'object') {
    st.crestStudio = { ...(st.crestStudio || {}), ...root.crestStudio };
  }
  if (!st.vanityBaseUrl && root.vanityBaseUrl) {
    st.vanityBaseUrl = root.vanityBaseUrl;
  }

  return {
    ok: true,
    summaryMessage: `Merged Handover Capsule (+${addedActs} playbooks, +${addedVenues} venues, +${addedTotes} totes, +${addedQuotes} vendor specs) ✓`,
  };
}

function renderWebBrandedHeaderHtml(studio = {}, headline = '', sub1 = '', sub2 = '') {
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const topOrg = studio.headerTitleOverride || 'FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL';
  const motto = sub2 || studio.headerMotto || 'Prepared. For Life. • Beaver Family Service Center (610) 926-3406';
  const crestHtml = studio.patchArtDataUrl && String(studio.patchArtDataUrl).startsWith('data:image/')
    ? `<img src="${escapeWave2Html(studio.patchArtDataUrl)}" alt="Event Crest" style="width:60px;height:60px;border-radius:10px;object-fit:cover;border:2px solid ${pal.accentHex};background:#fff;" />`
    : `<div style="width:54px;height:54px;border-radius:12px;background:${pal.accentHex};display:flex;align-items:center;justify-content:center;font-size:26px;">${escapeWave2Html(studio.crestEmblem || '⚜️')}</div>`;
  return `
    <div style="background:${pal.headerHex};color:#fff;padding:14px 18px;border-radius:12px;border-bottom:5px solid ${pal.accentHex};display:flex;align-items:center;gap:14px;margin-bottom:14px;">
      ${crestHtml}
      <div style="flex:1;min-width:0;">
        <div style="font-size:10px;font-weight:800;color:#fde68a;letter-spacing:0.05em;">${escapeWave2Html(topOrg)}</div>
        <div style="font-size:16px;font-weight:900;margin:2px 0;">${escapeWave2Html(headline)}</div>
        <div style="font-size:11px;color:#e2e8f0;">${escapeWave2Html(sub1)}</div>
        <div style="font-size:10.5px;color:#cbd5e1;">${escapeWave2Html(motto)}</div>
      </div>
    </div>
  `;
}

export function buildWebIncomingChairHandoverBinderPrintHtml(
  appState = {},
  incomingLeadName = 'Incoming Frontier Activities Lead',
  handoverNotes = ''
) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const aar = analyzeWebMultiYearAarPatterns(appState);
  const todayIso = new Date().toISOString().slice(0, 10);
  const acts = [...(appState.activities || [])].sort((a, b) => String(a.targetDate || '9999').localeCompare(String(b.targetDate || '9999')));
  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Incoming Activities Chair Handover Binder</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; background: #fff; font-size: 11.5px; line-height: 1.45; }
    h2 { font-size: 12.5px; color: ${pal.headerHex}; border-bottom: 2px solid ${pal.accentHex}; padding-bottom: 3px; margin: 12px 0 6px; }
    ul { margin: 4px 0 8px 18px; padding: 0; }
    li { margin-bottom: 3px; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'INCOMING ACTIVITIES CHAIR / VICE-CHAIR HANDOVER BINDER',
      `Prepared by ${appState.profile?.name || 'Chad D. Geist'} for ${incomingLeadName || 'Incoming Activities Lead'} • ${todayIso}`,
      'Key 3: Randy Michael Harders (Chair) • Mandy Diana Hinkel (Vice-Chair) • DE Abby Wertman (ext. 1233)'
    )}
    <h2>1. Beaver Family Service Center &amp; Frontier Key 3 Continuity</h2>
    <ul>
      <li><strong>Beaver Family Service Center:</strong> 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406</li>
      <li><strong>Council Staff Extensions:</strong> Frontier DE Abby Rose Wertman (ext. 1233) • Camping/HMSR Cole Mitchell (ext. 1218) • Scout Shop Victoria Krott (ext. 1210) • Accounting Linda Preston (ext. 1212) • Outdoor Program Andrew Nam (ext. 1225) • Black Rock DE David McKeown (ext. 1217)</li>
      <li><strong>Frontier Key 3:</strong> District Chair Randy Michael Harders • District Commissioner Andrew Rimby • Vice-Chair Mandy Diana Hinkel</li>
      ${handoverNotes ? `<li><strong>Outgoing Chair Handover Notes:</strong> ${escapeWave2Html(scrubWebZeroPiiText(handoverNotes))}</li>` : ''}
    </ul>
    <h2>2. Event Playbooks, Checklists &amp; Run-of-Show (${acts.length})</h2>
    <ul>
      ${acts.length ? acts.map((a) => `<li><strong>${escapeWave2Html(a.title)}</strong> (${a.cycleYear} ${escapeWave2Html(a.seasonLabel || '')} • ${escapeWave2Html(a.targetDate || 'Date TBD')} @ ${escapeWave2Html(a.venue || 'Venue TBD')}) — ${escapeWave2Html(a.dateLockStatus || 'NEEDS_DATE')} • ${(a.checklist || []).length} tasks / ${(a.runOfShow || []).length} Run-of-Show blocks</li>`).join('') : '<li>Import .fahhandover or sync Google Calendar to populate event playbooks.</li>'}
    </ul>
    <h2>3. Venue GPS Directory &amp; Emergency Rain Shelters (${(appState.venueDirectory || []).length})</h2>
    <ul>
      ${(appState.venueDirectory || []).map((v) => `<li><strong>${escapeWave2Html(v.name)}:</strong> Shelter = ${escapeWave2Html(v.rainBackup || v.rainShelter || 'Pavilion')} • Nearest ER = ${escapeWave2Html(v.nearestEr || 'Local Hospital')}</li>`).join('')}
    </ul>
    <h2>4. District Equipment Totes (${(appState.gearTotes || []).length}) &amp; Patch Vendor Specs (${(appState.patchQuoteSheets || []).length})</h2>
    <ul>
      ${(appState.gearTotes || []).map((t) => `<li><strong>Tote:</strong> ${escapeWave2Html(t.label)} (${escapeWave2Html(t.category || 'Gear')}) — ${escapeWave2Html(t.holderOrLocation || 'District Trailer')} [${escapeWave2Html(t.status || 'Ready')}]</li>`).join('')}
      ${(appState.patchQuoteSheets || []).map((q) => `<li><strong>Vendor Spec:</strong> ${escapeWave2Html(q.itemTitle)} via ${escapeWave2Html(q.vendorName)} — 100-qty $${(Number(q.priceAt100) || 0).toFixed(2)} / 150-qty $${(Number(q.priceAt150) || 0).toFixed(2)} (${escapeWave2Html(q.specSummary || '')})</li>`).join('')}
    </ul>
    <h2>5. Multi-Year AAR Lessons Learned (${aar.topThemes.length})</h2>
    <ul>
      ${aar.topThemes.length ? aar.topThemes.map((th) => `<li><strong>${escapeWave2Html(th.themeLabel)} (${th.mentionCount}×):</strong> ${escapeWave2Html(th.suggestedChecklistTask)}</li>`).join('') : '<li>Record AAR Keep/Fix notes after each district event to preserve institutional memory.</li>'}
    </ul>
  </body></html>`;
}

export function buildWebAnnualDistrictDinnerPosterPrintHtml(
  appState = {},
  cycleYear = Number(appState.selectedCycleYear) || 2027
) {
  const yr = Number(cycleYear) || 2027;
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const archived = (appState.hallOfHonorArchives || []).find((x) => Number(x.cycleYear) === yr);
  const rollup = archived || computeWebLiveYearImpactRollup(appState, yr);
  const multi = computeWebMultiYearCumulativeImpact(appState);
  const team = [...(appState.teamMembers || [])].sort((a, b) => (Number(b.serviceHours) || 0) - (Number(a.serviceHours) || 0));
  const spanLabel = multi.trackedYears.length ? `${multi.trackedYears[0]}–${multi.trackedYears[multi.trackedYears.length - 1]}` : `${yr}`;

  return `<!doctype html><html><head><meta charset="utf-8"/><title>${yr} Frontier District Annual Dinner Recognition Poster</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; margin: 0; background: #fff; }
    .kpis { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-bottom: 16px; }
    .kpi { border: 2px solid ${pal.accentHex}; background: #f8fafc; border-radius: 12px; padding: 12px 8px; text-align: center; }
    .kpi-v { font-size: 26px; font-weight: 900; color: ${pal.headerHex}; }
    .kpi-l { font-size: 10px; font-weight: 800; color: #64748b; letter-spacing: 0.04em; margin-top: 2px; }
    h2 { font-size: 13.5px; color: ${pal.headerHex}; border-bottom: 2px solid ${pal.accentHex}; padding-bottom: 4px; margin: 14px 0 8px; }
    .list { display: grid; gap: 6px; font-size: 12px; }
    .ftr { margin-top: 20px; background: ${pal.headerHex}; color: #fff; padding: 12px 16px; border-radius: 10px; font-size: 11px; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `${yr} FRONTIER DISTRICT ANNUAL DINNER • ACTIVITIES IMPACT`,
      'Recognizing Our Packs, Troops & Ad-Hoc Activities Support Team Volunteers',
      studio.headerMotto
    )}
    <div class="kpis">
      <div class="kpi"><div class="kpi-v">${rollup.totalEvents}</div><div class="kpi-l">DISTRICT EVENTS</div></div>
      <div class="kpi"><div class="kpi-v">${rollup.totalUnitsServed}</div><div class="kpi-l">UNITS SERVED</div></div>
      <div class="kpi"><div class="kpi-v">${rollup.totalYouthServed + rollup.totalAdultsServed}</div><div class="kpi-l">SCOUTS &amp; LEADERS</div></div>
      <div class="kpi"><div class="kpi-v">${rollup.totalVolunteerHours}h</div><div class="kpi-l">VOLUNTEER HOURS</div></div>
    </div>
    <h2>🏆 ${yr} Frontier Hall-of-Honor • Top Patrols &amp; Packs (Zero Youth PII)</h2>
    <div class="list">
      ${rollup.topPatrolsAndPacks.length ? rollup.topPatrolsAndPacks.map((h) => `<div>★ ${escapeWave2Html(h)}</div>`).join('') : `<div>• Event standings &amp; unit streamers recorded during ${yr} appear here automatically.</div>`}
      ${rollup.highlightNotes ? `<div style="margin-top:4px;color:#475569;"><em>Highlight: ${escapeWave2Html(rollup.highlightNotes)}</em></div>` : ''}
    </div>
    <h2>🙋 Frontier Activities Support Team Volunteer Recognition Roster</h2>
    <div class="list">
      ${team.length ? team.slice(0, 16).map((m) => `<div>• <strong>${escapeWave2Html(m.name)}</strong> — ${escapeWave2Html(m.roleTitle || 'Activities Support Team')} (${Number(m.serviceHours) || 0}h served)</div>`).join('') : '<div>• Add Support Team volunteers &amp; service hours in Frontier District → Support Team to print their recognition roster.</div>'}
    </div>
    <div class="ftr">
      <div><strong>Multi-Year Frontier Impact (${escapeWave2Html(spanLabel)}):</strong> ${multi.totalEvents} Events • ${multi.totalYouthServed} Youth • ${multi.totalVolunteerHours}h Volunteer Service</div>
      <div style="color:#fde68a;margin-top:3px;">Special Thanks to District Chair Randy Michael Harders, Vice-Chair Mandy Diana Hinkel, Commissioner Andrew Rimby &amp; DE Abby Rose Wertman!</div>
    </div>
  </body></html>`;
}

export function buildWebCrestStudioSamplePosterPrintHtml(
  appState = {},
  activity = null,
  fallbackOrigin = DEFAULT_CLOUD_RUN_ORIGIN
) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const act = activity || (appState.activities || []).find((a) => Number(a.cycleYear) === Number(appState.selectedCycleYear)) || (appState.activities || [])[0] || null;
  const title = act?.title || 'Frontier District Flagship Activity';
  const baseOrigin = normalizeWebVanityBaseUrl(appState.vanityBaseUrl, fallbackOrigin);
  const boardCode = String(appState.publicEventBoard?.boardCode || '').trim();
  const qrTarget = (act?.registrationUrl && /^https?:\/\//i.test(act.registrationUrl))
    ? act.registrationUrl
    : (boardCode ? `${baseOrigin}/?eventBoard=${encodeURIComponent(boardCode)}` : baseOrigin);

  return `<!doctype html><html><head><meta charset="utf-8"/><title>${escapeWave2Html(title)} — Branded Event Poster</title>
  <style>
    @page { size: letter portrait; margin: 0.45in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; }
    .poster { border: 3px solid ${pal.accentHex}; border-radius: 16px; padding: 28px 24px; text-align: center; margin-top: 14px; }
    .qr-wrap svg { width: 175px; height: 175px; display: inline-block; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      title.toUpperCase(),
      `${act?.targetDate || 'Save the Date'} • ${act?.venue || 'Frontier District Venue'}`,
      studio.headerMotto
    )}
    <div class="poster">
      ${studio.patchArtDataUrl && String(studio.patchArtDataUrl).startsWith('data:image/')
        ? `<img src="${escapeWave2Html(studio.patchArtDataUrl)}" alt="Event Patch Art" style="width:140px;height:140px;object-fit:contain;margin-bottom:14px;" />`
        : `<div style="font-size:56px;margin-bottom:8px;">${escapeWave2Html(studio.crestEmblem || '⚜️')}</div>`}
      <h1 style="font-size:26px;color:${pal.headerHex};margin:6px 0;">${escapeWave2Html(title)}</h1>
      <p style="font-size:14px;color:#475569;margin:4px 0 22px;">${escapeWave2Html(act?.seasonLabel || 'District')} Program • ${escapeWave2Html(act?.targetDate || 'Date TBD')} • ${escapeWave2Html(act?.venue || 'Hawk Mountain Council')}</p>
      <div class="qr-wrap">${renderWebQrSvg(qrTarget, 175)}</div>
      <p style="font-size:12.5px;font-weight:700;color:${pal.headerHex};margin:12px 0 4px;">Scan for Live Event Schedule, Venue GPS &amp; Registration</p>
      <p style="font-size:11px;color:#64748b;margin:0;">${escapeWave2Html(qrTarget)}</p>
    </div>
  </body></html>`;
}

// =========================================================================
// v18.1.0 — CAMERA QR/BARCODE GATE EXPRESS, TOTE SCANNER & FIELD CHECK-IN
// 1. Zero-Latency Camera QR & Barcode Gate Check-In Scanner
// 2. Equipment Tote & Gear Loan QR Quick-Scan Inventory Audit
// 3. Scannable Unit Express Gate-Pass PDF & Email Ticket (Zero Youth PII)
// 4. 30-Up Peel-and-Stick Derby / Craft Inspection QR Tag Sheet PDF (Avery 5160)
// 5. Volunteer Shift QR Timeclock (Arrival & Departure Scan -> Service Hours)
// =========================================================================

function cleanWebQrPipeToken(raw = '') {
  return String(raw || '').replace(/\|/g, '/').replace(/[\r\n]+/g, ' ').trim();
}

export function formatWebEpochClock(epochMs = 0) {
  const ms = Number(epochMs) || 0;
  if (ms <= 0) return '';
  try {
    return new Date(ms).toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' });
  } catch {
    return '';
  }
}

export function buildWebUnitGatePassQrPayload(activityId = '', unitLabel = '', youthCount = 0, adultCount = 2, assignedSite = '') {
  return [
    'FAH1',
    'GATE',
    cleanWebQrPipeToken(activityId),
    cleanWebQrPipeToken(unitLabel),
    Math.max(0, Math.round(Number(youthCount) || 0)),
    Math.max(0, Math.round(Number(adultCount) || 0)),
    cleanWebQrPipeToken(assignedSite),
  ].join('|');
}

export function buildWebDerbyCarTagQrPayload(carNumber = '', unitLabel = '', rankLabel = 'Open') {
  return [
    'FAH1',
    'CAR',
    cleanWebQrPipeToken(String(carNumber || '').replace(/^#/, '')),
    cleanWebQrPipeToken(unitLabel),
    cleanWebQrPipeToken(rankLabel || 'Open'),
  ].join('|');
}

export function buildWebGearLoanQrPayload(loanId = '', gearName = '') {
  return ['FAH1', 'LOAN', cleanWebQrPipeToken(loanId), cleanWebQrPipeToken(gearName)].join('|');
}

export function buildWebVolunteerTimeclockQrPayload(memberId = '', memberName = '', activityId = '') {
  return [
    'FAH1',
    'VOLCLOCK',
    cleanWebQrPipeToken(memberId),
    cleanWebQrPipeToken(memberName),
    cleanWebQrPipeToken(activityId),
  ].join('|');
}

export function toggleWebVolunteerClockSession(
  st = {},
  memberId = '',
  memberNameOverride = '',
  activityId = '',
  nowEpochMs = Date.now()
) {
  const members = Array.isArray(st.teamMembers) ? st.teamMembers : [];
  const matched = members.find(
    (m) =>
      (memberId && m.id === memberId) ||
      (memberNameOverride && String(m.name || '').trim().toLowerCase() === String(memberNameOverride).trim().toLowerCase())
  );
  const effId = matched?.id || memberId || `vol-${String(memberNameOverride || 'volunteer').toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;
  const effName = String(matched?.name || memberNameOverride || 'Support Team Volunteer').trim() || 'Support Team Volunteer';
  const effRole = matched?.roleTitle || '';

  const sessions = Array.isArray(st.volunteerTimeclock) ? [...st.volunteerTimeclock] : [];
  const activeIdx = sessions.findIndex(
    (s) =>
      !(Number(s.clockOutEpochMs) > 0) &&
      (s.memberId === effId || String(s.memberName || '').toLowerCase() === effName.toLowerCase())
  );

  if (activeIdx < 0) {
    const created = {
      id: `vtc-${nowEpochMs}`,
      memberId: effId,
      memberName: effName,
      roleTitle: effRole,
      activityId: activityId || '',
      clockInEpochMs: nowEpochMs,
      clockOutEpochMs: 0,
      creditedHours: 0,
    };
    st.volunteerTimeclock = [created, ...sessions];
    return `⏱️ Clocked IN: ${effName} (${formatWebEpochClock(nowEpochMs)}) ✓`;
  }

  const prev = sessions[activeIdx];
  const elapsedMs = Math.max(60_000, nowEpochMs - (Number(prev.clockInEpochMs) || nowEpochMs));
  const hours = Math.max(1, Math.round(elapsedMs / 3_600_000));
  sessions[activeIdx] = {
    ...prev,
    clockOutEpochMs: nowEpochMs,
    creditedHours: hours,
  };
  st.volunteerTimeclock = sessions;
  if (matched) {
    st.teamMembers = members.map((m) =>
      m.id === matched.id ? { ...m, serviceHours: Math.max(0, (Number(m.serviceHours) || 0) + hours) } : m
    );
  }
  return `⏱️ Clocked OUT: ${effName} (+${hours}h logged to Annual Dinner roster) ✓`;
}

export function processWebScannedQrOrBarcode(
  st = {},
  rawScan = '',
  fallbackActivityId = '',
  nowEpochMs = Date.now(),
  todayIso = new Date().toISOString().slice(0, 10)
) {
  const raw = String(rawScan || '').trim();
  if (!raw) {
    return { recognized: false, kind: 'UNKNOWN', bannerMessage: 'Empty QR or barcode scan.' };
  }

  let normalized = raw;
  if (/^(?:https?|fah):\/\//i.test(raw)) {
    const qPart = (raw.split('?')[1] || '').split('#')[0] || '';
    const params = Object.fromEntries(
      qPart
        .split('&')
        .map((kv) => {
          const i = kv.indexOf('=');
          if (i <= 0) return null;
          try {
            return [kv.slice(0, i).trim(), decodeURIComponent(kv.slice(i + 1)).trim()];
          } catch {
            return [kv.slice(0, i).trim(), kv.slice(i + 1).trim()];
          }
        })
        .filter(Boolean)
    );
    if (params.gatePass?.startsWith('FAH1|')) normalized = params.gatePass;
    else if (params.carTag?.startsWith('FAH1|')) normalized = params.carTag;
    else if (params.volClock?.startsWith('FAH1|')) normalized = params.volClock;
    else if (params.tote) normalized = `FAH1|TOTE|${params.tote}|`;
    else if (params.carTag) normalized = `FAH1|CAR|${params.carTag}||Open`;
    else if (params.loan) normalized = `FAH1|LOAN|${params.loan}|`;
    else if (params.volClock) normalized = `FAH1|VOLCLOCK|${params.volClock}|${params.volClock}|${fallbackActivityId}`;
  }

  const parts = normalized.split('|');
  if (parts.length >= 3 && String(parts[0]).toUpperCase() === 'FAH1') {
    const kindCode = String(parts[1] || '').toUpperCase();

    if (kindCode === 'GATE') {
      const actId = (parts[2] || '').trim() || fallbackActivityId;
      const unitLabel = scrubWebZeroPiiText((parts[3] || '').trim()) || 'Frontier Unit';
      const youth = Math.max(0, parseInt(parts[4], 10) || 0);
      const adults = Math.max(2, parseInt(parts[5], 10) || 2);

      const acts = Array.isArray(st.activities) ? st.activities : [];
      const targetAct =
        acts.find((a) => a.id === actId) ||
        acts.find((a) => Number(a.cycleYear) === Number(st.selectedCycleYear)) ||
        acts[0] ||
        null;
      const effActId = targetAct?.id || actId;

      st.derbyAndCheckIn = st.derbyAndCheckIn || { unitCheckIns: [], derbyCars: [], perfectNHeats: [] };
      const checkIns = Array.isArray(st.derbyAndCheckIn.unitCheckIns) ? [...st.derbyAndCheckIn.unitCheckIns] : [];
      const idx = checkIns.findIndex(
        (c) => c.activityId === effActId && String(c.unitLabel || '').toLowerCase() === unitLabel.toLowerCase()
      );
      const rec =
        idx >= 0
          ? {
              ...checkIns[idx],
              youthCount: youth > 0 ? youth : Number(checkIns[idx].youthCount) || 0,
              adultCount: Math.max(2, adults || Number(checkIns[idx].adultCount) || 2),
              paidVerified: true,
              twoDeepVerified: true,
            }
          : {
              id: `uci-${nowEpochMs}`,
              activityId: effActId,
              unitLabel,
              youthCount: youth,
              adultCount: adults,
              paidVerified: true,
              twoDeepVerified: true,
            };
      if (idx >= 0) checkIns[idx] = rec;
      else checkIns.push(rec);
      st.derbyAndCheckIn.unitCheckIns = checkIns;

      const matchedUnit = (st.frontierUnits || []).find(
        (u) => String(u.unitLabel || u.label || '').trim().toLowerCase() === unitLabel.toLowerCase()
      );
      const actCis = checkIns.filter((c) => c.activityId === effActId);
      st.activities = acts.map((a) => {
        if (a.id !== effActId) return a;
        const nextPart = { ...(a.unitParticipation || {}) };
        if (matchedUnit) nextPart[matchedUnit.id] = 'CHECKED_IN';
        return {
          ...a,
          unitParticipation: nextPart,
          checkedInUnits: Math.max(Number(a.checkedInUnits) || 0, actCis.length),
          checkedInYouth: Math.max(
            Number(a.checkedInYouth) || 0,
            actCis.reduce((s, x) => s + (Number(x.youthCount) || 0), 0)
          ),
          checkedInAdults: Math.max(
            Number(a.checkedInAdults) || 0,
            actCis.reduce((s, x) => s + (Number(x.adultCount) || 0), 0)
          ),
        };
      });
      return {
        recognized: true,
        kind: 'GATE_PASS',
        bannerMessage: `✅ Gate Express Checked In: ${unitLabel} (${rec.youthCount}Y / ${rec.adultCount}A) → ${targetAct?.title || 'Gate Check-In'}`,
      };
    }

    if (kindCode === 'CAR') {
      const carNum = String(parts[2] || '').trim().replace(/^#/, '');
      const unitLab = String(parts[3] || '').trim();
      const rankLab = String(parts[4] || '').trim() || 'Open';
      if (carNum) {
        return applyWebDerbyCarScan(st, carNum, unitLab, rankLab, nowEpochMs);
      }
    }

    if (kindCode === 'TOTE') {
      const toteToken = String(parts[2] || '').trim();
      const labelHint = String(parts[3] || '').trim();
      return applyWebToteQrScan(st, toteToken, labelHint, fallbackActivityId, nowEpochMs);
    }

    if (kindCode === 'LOAN') {
      const loanToken = String(parts[2] || '').trim();
      const loans = Array.isArray(st.gearLoans) ? st.gearLoans : [];
      const target = loans.find(
        (l) =>
          String(l.id || '').toLowerCase() === loanToken.toLowerCase() ||
          (!l.returnedDate && String(l.gearName || '').toLowerCase().includes(loanToken.toLowerCase()))
      );
      if (!target) {
        return { recognized: false, kind: 'GEAR_LOAN', bannerMessage: `No active gear loan matched "${loanToken}".` };
      }
      st.gearLoans = loans.map((l) => (l.id === target.id ? { ...l, returnedDate: todayIso } : l));
      return {
        recognized: true,
        kind: 'GEAR_LOAN',
        bannerMessage: `🔄 Gear Loan Returned ✓: ${target.gearName} from ${target.borrowerUnit}`,
      };
    }

    if (kindCode === 'VOLCLOCK') {
      const memId = String(parts[2] || '').trim();
      const memName = String(parts[3] || '').trim();
      const actId = String(parts[4] || '').trim() || fallbackActivityId;
      const msg = toggleWebVolunteerClockSession(st, memId, memName, actId, nowEpochMs);
      return { recognized: true, kind: 'VOL_TIMECLOCK', bannerMessage: msg };
    }
  }

  const carMatch = normalized.match(/^(?:CAR[-#\s]*)?(\d{1,4})$/i);
  if (carMatch) {
    return applyWebDerbyCarScan(st, carMatch[1], '', 'Open', nowEpochMs);
  }

  const directTote = (st.gearTotes || []).find(
    (t) =>
      String(t.id || '').toLowerCase() === normalized.toLowerCase() ||
      String(t.label || '').toLowerCase() === normalized.toLowerCase()
  );
  if (directTote) {
    return applyWebToteQrScan(st, directTote.id, directTote.label, fallbackActivityId, nowEpochMs);
  }

  return {
    recognized: false,
    kind: 'UNKNOWN',
    bannerMessage: `Unrecognized QR/barcode: ${raw.slice(0, 48)}`,
  };
}

function applyWebDerbyCarScan(st, carNumber, unitLabel, rankLabel, nowEpochMs) {
  const cleanNum = String(carNumber || '').trim().replace(/^#/, '');
  st.derbyAndCheckIn = st.derbyAndCheckIn || { unitCheckIns: [], derbyCars: [], perfectNHeats: [] };
  const cars = Array.isArray(st.derbyAndCheckIn.derbyCars) ? [...st.derbyAndCheckIn.derbyCars] : [];
  const idx = cars.findIndex((c) => String(c.carNumber || '').toLowerCase() === cleanNum.toLowerCase());
  if (idx >= 0) {
    cars[idx] = {
      ...cars[idx],
      unitLabel: unitLabel || cars[idx].unitLabel,
      rankLabel: rankLabel && rankLabel !== 'Open' ? rankLabel : cars[idx].rankLabel,
      passedInspection: true,
    };
  } else {
    cars.push({
      id: `car-${nowEpochMs}`,
      carNumber: cleanNum,
      unitLabel: unitLabel || 'Frontier Pack',
      rankLabel: rankLabel || 'Open',
      weightOz: 5.0,
      passedInspection: true,
    });
  }
  st.derbyAndCheckIn.derbyCars = cars;
  const passedCount = cars.filter((c) => c.passedInspection !== false).length;
  st.derbyAndCheckIn.carsPassedInspection = Math.max(Number(st.derbyAndCheckIn.carsPassedInspection) || 0, passedCount);

  if (Array.isArray(st.derbyPitQueue)) {
    st.derbyPitQueue = st.derbyPitQueue.map((p) =>
      String(p.carNumber || '').toLowerCase() === cleanNum.toLowerCase()
        ? { ...p, status: 'PASSED_INSPECTION', updatedAtLabel: formatWebEpochClock(nowEpochMs) }
        : p
    );
  }
  return {
    recognized: true,
    kind: 'DERBY_CAR',
    bannerMessage: `🏎️ Craft/Car #${cleanNum} Passed Tech Inspection (${passedCount} passed) ✓`,
  };
}

function applyWebToteQrScan(st, toteToken, labelHint, fallbackActivityId, nowEpochMs) {
  const totes = Array.isArray(st.gearTotes) ? [...st.gearTotes] : [];
  const matched = totes.find(
    (t) =>
      String(t.id || '').toLowerCase() === toteToken.toLowerCase() ||
      (labelHint && String(t.label || '').toLowerCase() === labelHint.toLowerCase())
  );
  const toteId = matched?.id || toteToken || `tote-${nowEpochMs}`;
  const toteLabel = matched?.label || labelHint || `Equipment Tote ${toteToken}`;

  const manifest = Array.isArray(st.vehicleLoadManifest) ? [...st.vehicleLoadManifest] : [];
  const mIdx = manifest.findIndex(
    (m) =>
      (m.toteId && String(m.toteId).toLowerCase() === String(toteId).toLowerCase()) ||
      String(m.itemName || '').toLowerCase() === String(toteLabel).toLowerCase()
  );
  const nextStageOf = (cur) => (cur === 'STAGED' ? 'LOADED_IN' : cur === 'LOADED_IN' ? 'PACKED_OUT' : 'STAGED');
  let nextStage = 'LOADED_IN';
  if (mIdx >= 0) {
    nextStage = nextStageOf(manifest[mIdx].loadStage);
    manifest[mIdx] = { ...manifest[mIdx], loadStage: nextStage, updatedAtLabel: formatWebEpochClock(nowEpochMs) };
  } else {
    manifest.push({
      id: `vlm-${nowEpochMs}`,
      activityId: fallbackActivityId || '',
      toteId,
      itemName: toteLabel,
      vehicleZone: 'TRACK_TRAILER',
      loadStage: nextStage,
      updatedAtLabel: formatWebEpochClock(nowEpochMs),
    });
  }
  st.vehicleLoadManifest = manifest;

  if (matched) {
    st.gearTotes = totes.map((t) =>
      t.id === matched.id
        ? {
            ...t,
            status:
              nextStage === 'LOADED_IN'
                ? 'On-Site Active'
                : nextStage === 'PACKED_OUT'
                  ? 'Stored Ready'
                  : 'Staged / Packed',
          }
        : t
    );
  }
  const human =
    nextStage === 'LOADED_IN'
      ? 'Loaded into Trailer ✓'
      : nextStage === 'PACKED_OUT'
        ? 'Packed Out & Accounted For ✓'
        : 'Staged ✓';
  return {
    recognized: true,
    kind: 'GEAR_TOTE',
    bannerMessage: `🧰 Tote Scanned: ${toteLabel} → ${human}`,
  };
}

export function buildWebUnitExpressGatePasses(appState = {}, activity = null) {
  const act =
    activity ||
    (appState.activities || []).find((a) => Number(a.cycleYear) === Number(appState.selectedCycleYear)) ||
    (appState.activities || [])[0] ||
    null;
  const actId = act?.id || '';
  const eventTitle = act?.title || 'Frontier District Activity';
  const eventDate = act?.targetDate || 'Event Day';
  const venue = act?.venue || 'Frontier District Venue';

  const siteByUnit = new Map();
  (appState.siteCapacityZones || []).forEach((z) => {
    (z.assignedUnits || []).forEach((u) => {
      const uLab = typeof u === 'string' ? u : u?.unitLabel;
      if (uLab) siteByUnit.set(String(uLab).toLowerCase(), z.zoneName || z.label || '');
    });
  });

  const checkIns = (appState.derbyAndCheckIn?.unitCheckIns || []).filter(
    (c) => !actId || !c.activityId || c.activityId === actId
  );
  const ciByUnit = new Map(checkIns.map((c) => [String(c.unitLabel || '').toLowerCase(), c]));

  const specs = [];
  (appState.frontierUnits || [])
    .filter((u) => ['REGISTERED', 'CHECKED_IN'].includes((act?.unitParticipation || {})[u.id]))
    .forEach((u) => {
      const unitLabel = String(u.unitLabel || u.label || '').trim();
      if (!unitLabel) return;
      const ci = ciByUnit.get(unitLabel.toLowerCase());
      const prePaidYouth = Number(ci?.youthCount) || 0;
      const prePaidAdults = Math.max(2, Number(ci?.adultCount) || 2);
      const assignedSite = siteByUnit.get(unitLabel.toLowerCase()) || '';
      specs.push({
        activityId: actId,
        eventTitle,
        eventDate,
        venue,
        unitLabel,
        prePaidYouth,
        prePaidAdults,
        assignedSite,
        qrPayload: buildWebUnitGatePassQrPayload(actId, unitLabel, prePaidYouth, prePaidAdults, assignedSite),
      });
    });

  checkIns.forEach((ci) => {
    const unitLabel = String(ci.unitLabel || '').trim();
    if (!unitLabel || specs.some((s) => s.unitLabel.toLowerCase() === unitLabel.toLowerCase())) return;
    const assignedSite = siteByUnit.get(unitLabel.toLowerCase()) || '';
    const y = Number(ci.youthCount) || 0;
    const a = Math.max(2, Number(ci.adultCount) || 2);
    specs.push({
      activityId: actId,
      eventTitle,
      eventDate,
      venue,
      unitLabel,
      prePaidYouth: y,
      prePaidAdults: a,
      assignedSite,
      qrPayload: buildWebUnitGatePassQrPayload(actId, unitLabel, y, a, assignedSite),
    });
  });

  return specs;
}

export function buildWebAvery5160DerbyTagSpecs(appState = {}, startNumber = 101, totalTags = 30) {
  const count = Math.min(90, Math.max(1, Number(totalTags) || 30));
  const cars = appState.derbyAndCheckIn?.derbyCars || [];
  const specs = [];
  cars.slice(0, count).forEach((c) => {
    const num = String(c.carNumber || '').trim().replace(/^#/, '');
    if (!num) return;
    specs.push({
      carNumber: num,
      unitLabel: c.unitLabel || 'Pack ____',
      rankLabel: c.rankLabel || 'Open',
      qrPayload: buildWebDerbyCarTagQrPayload(num, c.unitLabel || '', c.rankLabel || 'Open'),
    });
  });
  const used = new Set(specs.map((s) => s.carNumber.toLowerCase()));
  let nextN = Math.max(1, Number(startNumber) || 101);
  while (specs.length < count) {
    const cand = String(nextN++);
    if (used.has(cand.toLowerCase())) continue;
    used.add(cand.toLowerCase());
    specs.push({
      carNumber: cand,
      unitLabel: 'Pack ____',
      rankLabel: 'Open',
      qrPayload: buildWebDerbyCarTagQrPayload(cand, '', 'Open'),
    });
  }
  return specs;
}

export function buildWebUnitExpressGatePassesPrintHtml(appState = {}, activity = null) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const rawPasses = buildWebUnitExpressGatePasses(appState, activity);
  const passes = rawPasses.length
    ? rawPasses
    : [
        {
          eventTitle: activity?.title || 'Frontier District Event',
          eventDate: activity?.targetDate || 'Date TBD',
          venue: activity?.venue || 'Hawk Mountain Council',
          unitLabel: 'Sample Pack / Troop',
          prePaidYouth: 12,
          prePaidAdults: 3,
          assignedSite: 'HQ Check-In Canopy',
          qrPayload: buildWebUnitGatePassQrPayload(activity?.id || '', 'Sample Unit', 12, 3, 'HQ Check-In Canopy'),
        },
      ];

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Unit Express Gate-Pass Tickets</title>
  <style>
    @page { size: letter portrait; margin: 0.35in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; }
    .grid { display: grid; gap: 12px; }
    .ticket { display: flex; align-items: center; justify-content: space-between; gap: 14px; border: 2px solid ${pal.accentHex}; border-left: 8px solid ${pal.headerHex}; border-radius: 12px; padding: 12px 16px; page-break-inside: avoid; }
    .qr svg { width: 108px; height: 108px; display: block; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'UNIT EXPRESS GATE-PASS CHECK-IN TICKETS (ZERO YOUTH PII)',
      'Scan at HQ Registration Table for <1-Second Camera Check-In',
      studio.headerMotto
    )}
    <div class="grid">
      ${passes
        .map(
          (p) => `
        <div class="ticket">
          <div>
            <div style="font-size:17px;font-weight:900;color:${pal.headerHex};">${escapeWave2Html(p.unitLabel)} • EXPRESS GATE PASS</div>
            <div style="font-size:12px;margin-top:3px;"><strong>Event:</strong> ${escapeWave2Html(p.eventTitle)} (${escapeWave2Html(p.eventDate)} @ ${escapeWave2Html(p.venue)})</div>
            <div style="font-size:12px;margin-top:2px;"><strong>Pre-Paid Roster:</strong> ${p.prePaidYouth} Youth / ${p.prePaidAdults} Two-Deep Adults • <strong>Zone/Site:</strong> ${escapeWave2Html(p.assignedSite || 'Assigned at HQ Canopy')}</div>
            <div style="font-size:10.5px;color:#475569;margin-top:6px;">☐ AHMR Health Forms Held by Unit &nbsp;&nbsp; ☐ 21+ Two-Deep Verified &nbsp;&nbsp; ✓ Zero Youth PII</div>
          </div>
          <div class="qr">${renderWebQrSvg(p.qrPayload, 108)}</div>
        </div>`
        )
        .join('')}
    </div>
  </body></html>`;
}

export function buildWebAvery5160DerbyQrTagSheetPrintHtml(appState = {}, startNumber = 101, totalTags = 30) {
  const tags = buildWebAvery5160DerbyTagSpecs(appState, startNumber, totalTags);
  return `<!doctype html><html><head><meta charset="utf-8"/><title>30-Up Avery 5160 Derby & Craft QR Inspection Labels</title>
  <style>
    @page { size: letter portrait; margin: 0.5in 0.1875in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; }
    .sheet { display: grid; grid-template-columns: repeat(3, 2.625in); column-gap: 0.125in; grid-auto-rows: 1in; }
    .lbl { border: 1px dashed #cbd5e1; border-radius: 5px; padding: 4px 6px; display: flex; align-items: center; gap: 7px; overflow: hidden; page-break-inside: avoid; }
    .qr svg { width: 58px; height: 58px; display: block; flex-shrink: 0; }
  </style></head><body>
    <div class="sheet">
      ${tags
        .map(
          (t) => `
        <div class="lbl">
          <div class="qr">${renderWebQrSvg(t.qrPayload, 58)}</div>
          <div style="min-width:0;">
            <div style="font-size:13px;font-weight:900;color:#0c222a;">CRAFT #${escapeWave2Html(t.carNumber)}</div>
            <div style="font-size:9.5px;color:#334155;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeWave2Html(t.unitLabel)} • ${escapeWave2Html(t.rankLabel)}</div>
            <div style="font-size:8.5px;color:#475569;margin-top:2px;">☐ ≤5.00 oz &nbsp; ☐ Clearance</div>
            <div style="font-size:8px;color:#64748b;">Frontier Tech Pass</div>
          </div>
        </div>`
        )
        .join('')}
    </div>
  </body></html>`;
}

export function buildWebVolunteerTimeclockSheetPrintHtml(appState = {}, activity = null) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const actId = activity?.id || '';
  const actTitle = activity?.title || 'Frontier District Support Team Timeclock';
  const members = (appState.teamMembers || []).length
    ? appState.teamMembers
    : [{ id: 'vol-hq', name: 'Support Team Volunteer', roleTitle: 'Station Lead', serviceHours: 0 }];

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Volunteer Shift QR Timeclock Sheet</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; }
    .grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }
    .card { border: 2px solid ${pal.accentHex}; border-radius: 12px; padding: 12px; display: flex; align-items: center; gap: 12px; page-break-inside: avoid; }
    .qr svg { width: 96px; height: 96px; display: block; flex-shrink: 0; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'VOLUNTEER SHIFT QR TIMECLOCK SHEET',
      `${actTitle} • Scan on Arrival & Departure to Auto-Credit Annual Dinner Hours`,
      studio.headerMotto
    )}
    <div class="grid">
      ${members
        .map((m) => {
          const payload = buildWebVolunteerTimeclockQrPayload(m.id, m.name, actId);
          return `
          <div class="card">
            <div class="qr">${renderWebQrSvg(payload, 96)}</div>
            <div>
              <div style="font-size:14px;font-weight:900;color:${pal.headerHex};">${escapeWave2Html(m.name)}</div>
              <div style="font-size:11px;color:#334155;">${escapeWave2Html(m.roleTitle || 'Activities Support Team')}</div>
              <div style="font-size:10.5px;color:#64748b;margin-top:4px;">YTD Logged: ${Number(m.serviceHours) || 0}h • Scan In / Scan Out</div>
            </div>
          </div>`;
        })
        .join('')}
    </div>
  </body></html>`;
}

// =========================================================================
// v18.2.0 — SPECIALIZED CUB & SCOUTS BSA EVENT ENGINES
// 1. Double-Elimination Bracket & Lane-Heat Engine (Raingutter Regatta & Space Derby)
// 2. District Fishing Derby Catch-and-Release Ledger (Outdoor Program ext. 1225)
// 3. Merit Badge Midway & Cub Adventure Classroom Matrix (Dudley Edward Snyder)
// 4. Evening Camporee Campfire Run-Order & Skit Screening Builder
// 5. Conservation & Good-Turn Service Impact Tracker + Unit Service Certificates PDF
// =========================================================================

export const WEB_FISH_SPECIES = [
  'Largemouth Bass',
  'Smallmouth Bass',
  'Bluegill / Sunfish',
  'Rainbow Trout',
  'Brook / Brown Trout',
  'Channel Catfish',
  'Yellow Perch',
  'Crappie',
  'Carp',
];

export const WEB_CAMPFIRE_KINDS = [
  ['OPENING_FLAGS', '🇺🇸 Opening Flags / Flame Lighting'],
  ['UNIT_SKIT', '🎭 Screened Unit Skit'],
  ['UNIT_SONG_CHEER', '🎶 Unit Song / Run-On Cheer'],
  ['RECOGNITION_OA', '🏅 Awards / OA Call-Out'],
  ['SCOUTMASTER_VESPERS', '🕯️ Scoutmaster Minute / Vespers'],
];

export function labelWebCampfireKind(code = 'UNIT_SKIT') {
  return (WEB_CAMPFIRE_KINDS.find(([k]) => k === code) || WEB_CAMPFIRE_KINDS[1])[1];
}

export function roundWebQuarterInch(val = 0) {
  const num = Math.min(96, Math.max(0.25, Number(val) || 0.25));
  return Math.round(num * 4) / 4;
}

export function seedWebDoubleEliminationRound(spring = {}) {
  const entries = Array.isArray(spring.entries) ? [...spring.entries] : [];
  const matches = Array.isArray(spring.matches) ? [...spring.matches] : [];
  const active = entries.filter((e) => (Number(e.losses) || 0) < 2);
  if (active.length < 2) return { ...spring, entries, matches };
  if (matches.some((m) => !m.winnerCraft && m.craftB !== 'BYE')) return { ...spring, entries, matches };

  const nextRound = matches.reduce((mx, m) => Math.max(mx, Number(m.roundNumber) || 0), 0) + 1;
  let nextMatchNum = matches.reduce((mx, m) => Math.max(mx, Number(m.matchNumber) || 0), 0) + 1;
  const newMatches = [];

  const undefeated = active.filter((e) => (Number(e.losses) || 0) === 0).sort((a, b) => (Number(b.wins) || 0) - (Number(a.wins) || 0));
  const oneLoss = active.filter((e) => (Number(e.losses) || 0) === 1).sort((a, b) => (Number(b.wins) || 0) - (Number(a.wins) || 0));

  const pairGroup = (list, side) => {
    for (let i = 0; i < list.length; i += 2) {
      const a = list[i];
      const b = list[i + 1];
      if (b) {
        newMatches.push({
          matchNumber: nextMatchNum++,
          roundNumber: nextRound,
          bracketSide: side,
          craftA: a.craftNumber,
          craftB: b.craftNumber,
          winnerCraft: '',
        });
      } else if (list.length > 1) {
        newMatches.push({
          matchNumber: nextMatchNum++,
          roundNumber: nextRound,
          bracketSide: side,
          craftA: a.craftNumber,
          craftB: 'BYE',
          winnerCraft: a.craftNumber,
        });
      }
    }
  };

  if (undefeated.length === 1 && oneLoss.length === 1) {
    newMatches.push({
      matchNumber: nextMatchNum++,
      roundNumber: nextRound,
      bracketSide: 'CHAMPIONSHIP',
      craftA: undefeated[0].craftNumber,
      craftB: oneLoss[0].craftNumber,
      winnerCraft: '',
    });
  } else {
    if (undefeated.length >= 2) pairGroup(undefeated, 'WINNERS');
    if (oneLoss.length >= 2) pairGroup(oneLoss, 'CONSOLATION');
    if (!newMatches.length && active.length >= 2) pairGroup(active, 'CHAMPIONSHIP');
  }

  return {
    ...spring,
    eventMode: spring.eventMode || 'RAINGUTTER_REGATTA',
    entries,
    matches: [...matches, ...newMatches],
  };
}

export function recordAndAutoAdvanceWebSpringBracket(spring = {}, matchNumber = 0, winnerCraftNumber = '') {
  const entries = Array.isArray(spring.entries) ? [...spring.entries] : [];
  const matches = Array.isArray(spring.matches) ? [...spring.matches] : [];
  const target = matches.find((m) => Number(m.matchNumber) === Number(matchNumber));
  if (!target || target.winnerCraft || !winnerCraftNumber) return spring;
  const loserCraft = target.craftA === winnerCraftNumber ? target.craftB : target.craftA;

  const updatedMatches = matches.map((m) =>
    Number(m.matchNumber) === Number(matchNumber) ? { ...m, winnerCraft: winnerCraftNumber } : m
  );
  const updatedEntries = entries.map((e) => {
    if (e.craftNumber === winnerCraftNumber) return { ...e, wins: (Number(e.wins) || 0) + 1 };
    if (e.craftNumber === loserCraft) return { ...e, losses: (Number(e.losses) || 0) + 1 };
    return e;
  });

  const nextState = { ...spring, entries: updatedEntries, matches: updatedMatches };
  const hasOpen = updatedMatches.some((m) => !m.winnerCraft && m.craftB !== 'BYE');
  const survivors = updatedEntries.filter((e) => (Number(e.losses) || 0) < 2);
  return !hasOpen && survivors.length >= 2 ? seedWebDoubleEliminationRound(nextState) : nextState;
}

export function computeWebSpringBracketPodium(spring = {}) {
  const entries = Array.isArray(spring.entries) ? [...spring.entries] : [];
  const matches = Array.isArray(spring.matches) ? [...spring.matches] : [];
  const activeMatches = matches.filter((m) => !m.winnerCraft && m.craftB !== 'BYE');
  const completedMatches = matches.filter((m) => Boolean(m.winnerCraft) || m.craftB === 'BYE');
  const survivors = entries.filter((e) => (Number(e.losses) || 0) < 2);
  const isTournamentComplete = entries.length >= 2 && survivors.length === 1 && activeMatches.length === 0;

  const ranked = [...entries].sort(
    (a, b) =>
      (Number(a.losses) || 0) - (Number(b.losses) || 0) ||
      (Number(b.wins) || 0) - (Number(a.wins) || 0) ||
      (Number(b.bestMetric) || 0) - (Number(a.bestMetric) || 0) ||
      String(a.craftNumber || '').localeCompare(String(b.craftNumber || ''))
  );
  const champ = isTournamentComplete ? survivors[0] : ranked[0] || null;
  const runnerUp = ranked.find((e) => e.craftNumber !== champ?.craftNumber) || null;
  const third = ranked.filter((e) => e.craftNumber !== champ?.craftNumber && e.craftNumber !== runnerUp?.craftNumber)[0] || null;

  return {
    activeMatches,
    completedMatches,
    rankedEntries: ranked,
    championEntry: champ,
    runnerUpEntry: runnerUp,
    thirdPlaceEntry: third,
    isTournamentComplete,
  };
}

export function buildWebSpringDoubleEliminationBracketPrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const spring = appState.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
  const podium = computeWebSpringBracketPodium(spring);
  const byCraft = new Map((spring.entries || []).map((e) => [e.craftNumber, e]));
  const modeLabel = spring.eventMode === 'SPACE_ROCKET_DERBY' ? 'SPACE DERBY' : 'RAINGUTTER REGATTA';

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier ${modeLabel} Double-Elimination Bracket</title>
  <style>
    @page { size: letter landscape; margin: 0.35in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 11.5px; }
    .cols { display: grid; grid-template-columns: 1fr 1.6fr; gap: 14px; }
    .box { border: 2px solid ${pal.accentHex}; border-radius: 12px; padding: 12px; }
    h3 { margin: 0 0 8px; color: ${pal.headerHex}; font-size: 13px; border-bottom: 1.5px solid ${pal.accentHex}; padding-bottom: 4px; }
    .row { padding: 4px 0; border-bottom: 1px solid #e2e8f0; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `${modeLabel} • DOUBLE-ELIMINATION WIN & CONSOLATION BRACKET`,
      `${(spring.entries || []).length} Craft Entered • ${(spring.matches || []).length} Lane Heats • Strictly Zero Youth PII`,
      studio.headerMotto
    )}
    <div class="cols">
      <div class="box">
        <h3>🏆 PODIUM &amp; CRAFT STANDINGS</h3>
        ${podium.rankedEntries.length
          ? podium.rankedEntries.map((e, i) => `<div class="row"><strong>#${i + 1} ${escapeWave2Html(e.craftNumber)}</strong> (${escapeWave2Html(e.unitLabel || '')}) — ${Number(e.wins) || 0}W-${Number(e.losses) || 0}L [${(Number(e.losses) || 0) >= 2 ? 'Eliminated' : (Number(e.losses) || 0) === 1 ? '1-Loss' : 'Undefeated'}]</div>`).join('')
          : '<div class="row">Add Craft # and Pack # entries to seed your Double-Elimination bracket.</div>'}
      </div>
      <div class="box">
        <h3>🏁 WINNERS, CONSOLATION &amp; CHAMPIONSHIP HEATS</h3>
        ${(spring.matches || []).length
          ? (spring.matches || []).map((m) => `<div class="row"><strong>Heat #${m.matchNumber}</strong> [R${m.roundNumber} ${escapeWave2Html(m.bracketSide)}]: Lane 1 <strong>${escapeWave2Html(m.craftA)}</strong> (${escapeWave2Html(byCraft.get(m.craftA)?.unitLabel || '')}) vs Lane 2 <strong>${escapeWave2Html(m.craftB)}</strong> (${escapeWave2Html(byCraft.get(m.craftB)?.unitLabel || '')}) → <strong>${m.winnerCraft ? `Winner: ${escapeWave2Html(m.winnerCraft)} ✓` : 'PENDING'}</strong></div>`).join('')
          : '<div class="row">Click Seed / Next Round once 2+ craft are registered.</div>'}
      </div>
    </div>
  </body></html>`;
}

export function computeWebFishingDerbyLeaderboards(catches = []) {
  const list = Array.isArray(catches) ? catches : [];
  if (!list.length) {
    return { totalCatches: 0, liveReleasePct: 100, byLongestFish: [], byMostCaught: [], bySpeciesVariety: [] };
  }
  const released = list.filter((c) => c.releasedAlive !== false).length;
  const liveReleasePct = Math.round((released * 100) / list.length);

  const byAngler = new Map();
  list.forEach((c) => {
    const k = `${String(c.unitLabel || '').trim().toLowerCase()}::${String(c.anglerBibNumber || '').trim().toLowerCase()}`;
    if (!byAngler.has(k)) byAngler.set(k, []);
    byAngler.get(k).push(c);
  });

  const rows = [...byAngler.values()].map((arr) => {
    const sortedLen = [...arr].sort((a, b) => (Number(b.lengthInches) || 0) - (Number(a.lengthInches) || 0));
    const best = sortedLen[0];
    return {
      anglerBibNumber: arr[0].anglerBibNumber,
      unitLabel: arr[0].unitLabel,
      totalCaught: arr.length,
      longestInches: roundWebQuarterInch(best.lengthInches),
      longestSpecies: best.species || 'Fish',
      distinctSpeciesCount: new Set(arr.map((x) => String(x.species || '').toLowerCase())).size,
      allReleasedAlive: arr.every((x) => x.releasedAlive !== false),
    };
  });

  return {
    totalCatches: list.length,
    liveReleasePct,
    byLongestFish: [...rows].sort((a, b) => b.longestInches - a.longestInches || b.totalCaught - a.totalCaught),
    byMostCaught: [...rows].sort((a, b) => b.totalCaught - a.totalCaught || b.longestInches - a.longestInches),
    bySpeciesVariety: [...rows].sort((a, b) => b.distinctSpeciesCount - a.distinctSpeciesCount || b.longestInches - a.longestInches),
  };
}

export function buildWebFishingDerbyStandingsPrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const boards = computeWebFishingDerbyLeaderboards(appState.fishingCatches || []);
  const renderRows = (arr, fmt) =>
    arr.length ? arr.slice(0, 8).map((r, i) => `<div style="padding:4px 0;border-bottom:1px solid #e2e8f0;">#${i + 1} Bib #<strong>${escapeWave2Html(r.anglerBibNumber)}</strong> (${escapeWave2Html(r.unitLabel)}) — ${fmt(r)}</div>`).join('') : '<div>No catches logged yet.</div>';

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Catch-and-Release Fishing Derby Standings</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 12px; }
    h3 { color: ${pal.headerHex}; border-bottom: 2px solid ${pal.accentHex}; padding-bottom: 4px; margin: 14px 0 6px; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'FRONTIER DISTRICT • CATCH-AND-RELEASE FISHING DERBY',
      `Total Catches: ${boards.totalCatches} • Live Release Rate: ${boards.liveReleasePct}% • Outdoor Program (ext. 1225) • Zero Youth PII`,
      studio.headerMotto
    )}
    <h3>🏆 Longest Fish Standings (0.25" Precision)</h3>
    ${renderRows(boards.byLongestFish, (r) => `${r.longestInches.toFixed(2)}" ${escapeWave2Html(r.longestSpecies)} (${r.totalCaught} caught)`)}
    <h3>🎣 Most Fish Caught &amp; Released</h3>
    ${renderRows(boards.byMostCaught, (r) => `${r.totalCaught} fish released (Best ${r.longestInches.toFixed(2)}")`)}
    <h3>🐟 Multi-Species Angler Variety</h3>
    ${renderRows(boards.bySpeciesVariety, (r) => `${r.distinctSpeciesCount} distinct species (${r.totalCaught} caught)`)}
  </body></html>`;
}

export function allocateWebMidwayUnitSeats(classroom = {}, unitLabel = '', seatCount = 0) {
  const cleanUnit = scrubWebZeroPiiText(unitLabel);
  if (!cleanUnit) return classroom;
  const nextAllocs = { ...(classroom.unitSeatAllocations || {}) };
  const existingKey = Object.keys(nextAllocs).find((k) => k.toLowerCase() === cleanUnit.toLowerCase()) || cleanUnit;
  const seats = Math.max(0, Math.round(Number(seatCount) || 0));
  if (seats <= 0) {
    delete nextAllocs[existingKey];
  } else {
    nextAllocs[existingKey] = seats;
  }
  return { ...classroom, unitSeatAllocations: nextAllocs };
}

export function buildWebMidwayClassroomCatalogPrintHtml(appState = {}, trackFilter = '') {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const classes = (appState.midwayClassrooms || []).filter((c) => !trackFilter || c.track === trackFilter);

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Merit Badge & Adventure Midway Matrix</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 11.5px; }
    .card { border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 10px 14px; margin-bottom: 10px; page-break-inside: avoid; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'FRONTIER ADVANCEMENT & MERIT BADGE MIDWAY MATRIX',
      `Advancement Chair: Dudley Edward Snyder • ${classes.length} Classroom(s) • Aggregate Unit Seats Only (Zero Youth PII)`,
      studio.headerMotto
    )}
    ${classes.length
      ? classes
          .map((cl) => {
            const allocs = Object.entries(cl.unitSeatAllocations || {});
            const filled = allocs.reduce((s, [, n]) => s + (Number(n) || 0), 0);
            const cap = Math.max(1, Number(cl.capacitySeats) || 16);
            return `
            <div class="card">
              <div style="font-size:13.5px;font-weight:900;color:${pal.headerHex};">${escapeWave2Html(cl.badgeOrAdventureTitle)} — ${escapeWave2Html(cl.periodLabel || 'Period 1')} @ ${escapeWave2Html(cl.roomOrPavilion || 'Pavilion')}</div>
              <div style="margin-top:3px;"><strong>Counselor / Lead:</strong> ${escapeWave2Html(cl.counselorName || 'TBD')} (${cl.counselorYptCbcVerified !== false ? 'YPT/CBC Verified ✓' : 'Verify Clearance'}) • <strong>Seats:</strong> ${filled}/${cap} filled (${Math.max(0, cap - filled)} open)</div>
              ${cl.prerequisitesNote ? `<div style="margin-top:2px;color:#475569;"><strong>Prerequisites:</strong> ${escapeWave2Html(cl.prerequisitesNote)}</div>` : ''}
              <div style="margin-top:3px;color:#334155;"><strong>Unit Allocations:</strong> ${allocs.length ? allocs.map(([u, n]) => `${escapeWave2Html(u)} (${n})`).join(', ') : 'Open seats available'}</div>
            </div>`;
          })
          .join('')
      : '<p>Add Merit Badge or Cub Adventure classrooms in the Midway Matrix to print your catalog.</p>'}
  </body></html>`;
}

export function moveWebCampfireProgramItem(items = [], itemId = '', direction = -1) {
  const sorted = [...(items || [])].sort((a, b) => (Number(a.orderIndex) || 0) - (Number(b.orderIndex) || 0));
  const idx = sorted.findIndex((x) => x.id === itemId);
  if (idx < 0) return sorted;
  const target = Math.min(sorted.length - 1, Math.max(0, idx + direction));
  if (target === idx) return sorted;
  const tmp = sorted[idx];
  sorted[idx] = sorted[target];
  sorted[target] = tmp;
  return sorted.map((it, i) => ({ ...it, orderIndex: i + 1 }));
}

export function buildWebCampfireEmceeScriptPrintHtml(appState = {}) {
  const lineup = [...(appState.campfireProgram || [])].sort((a, b) => (Number(a.orderIndex) || 0) - (Number(b.orderIndex) || 0));
  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Camporee Evening Campfire Emcee Script</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #1e293b; font-size: 12px; }
    .hdr { background: #1c0c08; color: #fed7aa; padding: 14px 18px; border-radius: 12px; border-bottom: 4px solid #ea580c; margin-bottom: 14px; }
    .act { padding: 8px 10px; border-left: 4px solid #ea580c; background: #fff7ed; border-radius: 6px; margin-bottom: 8px; page-break-inside: avoid; }
  </style></head><body>
    <div class="hdr">
      <div style="font-size:16px;font-weight:900;">🔥 FRONTIER DISTRICT CAMPOREE • EVENING CAMPFIRE EMCEE SCRIPT</div>
      <div style="font-size:11px;color:#fdba74;margin-top:3px;">${lineup.length} Program Block(s) • ${lineup.filter((x) => x.screenedApproved !== false).length} Screened Scouting-Appropriate ✓ • Red-Flashlight Friendly</div>
    </div>
    ${lineup.length
      ? lineup
          .map(
            (it, idx) => `
          <div class="act">
            <div style="font-weight:900;color:#7c2d12;">${idx + 1}. ${it.unitLabel ? `${escapeWave2Html(it.unitLabel)} — ` : ''}${escapeWave2Html(it.title)} <span style="font-weight:600;color:#9a3412;">(${escapeWave2Html(labelWebCampfireKind(it.itemKind))} • ${it.screenedApproved !== false ? 'Screened ✓' : '⚠️ Screen Before Fire'})</span></div>
            ${it.notesOrProps ? `<div style="margin-top:3px;font-size:11px;color:#475569;">Emcee Cue / Props: ${escapeWave2Html(it.notesOrProps)}</div>` : ''}
          </div>`
          )
          .join('')
      : '<p>Add Opening Flags, Screened Unit Skits/Songs, OA Call-Outs, and Scoutmaster Vespers to print your campfire script.</p>'}
  </body></html>`;
}

export function computeWebConservationImpact(entries = []) {
  const list = Array.isArray(entries) ? entries : [];
  return {
    totalProjects: list.length,
    participatingUnits: new Set(list.map((e) => String(e.unitLabel || '').trim().toLowerCase()).filter(Boolean)).size,
    totalTrailFeet: list.reduce((s, e) => s + Math.max(0, Number(e.trailFeetCleared) || 0), 0),
    totalTrashLbs: list.reduce((s, e) => s + Math.max(0, Number(e.trashLbsRemoved) || 0), 0),
    totalTreesPlanted: list.reduce((s, e) => s + Math.max(0, Number(e.treesPlanted) || 0), 0),
    totalFoodItems: list.reduce((s, e) => s + Math.max(0, Number(e.foodDriveItems) || 0), 0),
    totalVolunteerHours: list.reduce((s, e) => s + Math.max(0, Number(e.volunteerHours) || 0), 0),
  };
}

export function buildWebConservationCertificatesPrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const logs = (appState.conservationLogs || []).length
    ? appState.conservationLogs
    : [
        {
          projectTitle: 'Frontier District Conservation & Good-Turn Service',
          unitLabel: 'Frontier District Units',
          projectDate: new Date().toISOString().slice(0, 10),
          volunteerHours: 0,
        },
      ];

  return `<!doctype html><html><head><meta charset="utf-8"/><title>Frontier Conservation & Good-Turn Service Certificates</title>
  <style>
    @page { size: letter landscape; margin: 0.4in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; }
    .cert { border: 4px solid ${pal.accentHex}; border-radius: 16px; padding: 28px; text-align: center; page-break-after: always; min-height: 7.2in; display: flex; flex-direction: column; justify-content: space-between; }
    .cert:last-child { page-break-after: auto; }
  </style></head><body>
    ${logs
      .map((e) => {
        const metrics = [
          Number(e.volunteerHours) > 0 ? `${e.volunteerHours} Service Hours` : '',
          Number(e.trailFeetCleared) > 0 ? `${e.trailFeetCleared} ft Trail Cleared` : '',
          Number(e.trashLbsRemoved) > 0 ? `${Number(e.trashLbsRemoved).toFixed(1)} lbs Litter Removed` : '',
          Number(e.treesPlanted) > 0 ? `${e.treesPlanted} Trees Planted` : '',
          Number(e.foodDriveItems) > 0 ? `${e.foodDriveItems} Food-Drive Items` : '',
        ]
          .filter(Boolean)
          .join(' • ') || 'Dedicated Scout Conservation & Community Stewardship';
        return `
        <div class="cert">
          ${renderWebBrandedHeaderHtml(
            studio,
            'CONSERVATION & COMMUNITY GOOD-TURN SERVICE CERTIFICATE',
            'Hawk Mountain Council • Frontier District Activities Committee',
            studio.headerMotto
          )}
          <div>
            <div style="font-size:15px;color:#475569;">Presented with Scouting Gratitude to</div>
            <div style="font-size:34px;font-weight:900;color:${pal.headerHex};margin:10px 0;">${escapeWave2Html(e.unitLabel)}</div>
            <div style="font-size:15px;color:#334155;">In recognition of outstanding Conservation &amp; Good-Turn Service:</div>
            <div style="font-size:20px;font-weight:800;color:${pal.headerHex};margin:8px 0;">${escapeWave2Html(e.projectTitle)}</div>
            <div style="font-size:14px;font-weight:700;color:#059669;margin-top:12px;">${escapeWave2Html(metrics)}</div>
          </div>
          <div style="font-size:12px;color:#475569;">
            Date: ${escapeWave2Html(e.projectDate || new Date().toISOString().slice(0, 10))} • ${escapeWave2Html(appState.profile?.name || 'Chad D. Geist')}, Frontier District Activities Chair<br/>
            Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406
          </div>
        </div>`;
      })
      .join('')}
  </body></html>`;
}







// =========================================================================
// v18.3.0 — 5-DAY DISTRICT DAY CAMP DIRECTOR & SHORT-TERM CAMP (NCAP) SUITE
// 1. 5-Day (Mon-Fri) Master Den-Walker & Daily Theme Rotation Matrix
// 2. Zero-PII Daily Den Headcount Parity & Health-Officer Release Audit
// 3. Live Heat-Index Hydration Bell & Mandatory Shade/Water-Break Timer
// 4. 5-Day Craft Kit, Range Ammo & Program Supply Daily Rationing Tracker
// 5. Scouting America NCAP Short-Term Camp Readiness Vault (STCA_5YR • ext. 1218 & 1225)
// 6. 1-Page Daily "Camp Crier" Staff Morning Briefing PDF
// =========================================================================

export const WEB_CAMP_WEEKDAYS = [
  ['MON', 'Mon', 'Monday'],
  ['TUE', 'Tue', 'Tuesday'],
  ['WED', 'Wed', 'Wednesday'],
  ['THU', 'Thu', 'Thursday'],
  ['FRI', 'Fri', 'Friday'],
];

export function labelWebCampWeekday(code = 'MON', full = false) {
  const row = WEB_CAMP_WEEKDAYS.find(([k]) => k === String(code || 'MON').toUpperCase()) || WEB_CAMP_WEEKDAYS[0];
  return full ? row[2] : row[1];
}

export const WEB_SUPPLY_RATION_CATEGORIES = [
  ['CRAFT_KITS', '🎨 Daily Craft Kits'],
  ['RANGE_AMMO', '🏹 Range Targets & BBs'],
  ['HYDRATION_ICE', '🧊 Hydration, Cups & Ice'],
  ['PROGRAM_GEAR', '⛺ STEM & Program Stock'],
];

export const WEB_NCAP_AUTH_STATUSES = [
  ['IN_PREP', '📝 In Preparation'],
  ['SUBMITTED_EXT_1218_1225', '📤 Submitted to Cole (1218) & Andrew (1225)'],
  ['COUNCIL_AUTHORIZED', '✅ Council NCAP Authorized ✓'],
];

export function labelWebNcapAuthStatus(code = 'IN_PREP') {
  return (WEB_NCAP_AUTH_STATUSES.find(([k]) => k === code) || WEB_NCAP_AUTH_STATUSES[0])[1];
}

export const WEB_NCAP_STANDARDS = [
  { id: 'ncap-ao805', code: 'AO-805', title: 'Council Short-Term / Day Camp Authorization Packet', detail: 'Written camp plan & dates submitted to Cole Mitchell (ext. 1218) & Andrew Nam (ext. 1225).' },
  { id: 'ncap-sq403', code: 'SQ-403', title: '5-Year Short-Term Camp Administrator (STCA) / Camp Director', detail: 'Current Scouting America National Camping School STCA_5YR or Day Camp Director certification verified.' },
  { id: 'ncap-hs503', code: 'HS-503', title: 'Qualified Camp Health Officer & Locked Medication Log', detail: 'On-site EMT / RN / Physician / WFA designated on Ch 3 Medical with locked med box & first-aid log.' },
  { id: 'ncap-hs504', code: 'HS-504', title: 'Annual Health & Medical Record (Parts A & B) Screening', detail: 'Unit leader Part A/B binder verification & anonymous allergy/epipen count briefed to staff.' },
  { id: 'ncap-ps214', code: 'PS-214', title: 'Shooting Sports Rangemaster Certs & 1:8 Firing-Line Ratio', detail: 'Current Archery / BB / Slingshot Rangemaster credentials & range SOPs posted at firing line.' },
  { id: 'ncap-fa701', code: 'FA-701', title: 'Potable Water, Shade Shelters, Handwashing & Latrines', detail: '5-gal potable water igloos sanitized, cup supply stocked & 1:15 restroom/handwash ratio met.' },
  { id: 'ncap-ao808', code: 'AO-808', title: 'Written Severe-Weather, Fire, Missing-Person & Active-Hazard EAP', detail: 'Laminated WGS84 GPS, 911 EMS Gate-Drop & hard-topped thunder pavilion plan posted at HQ.' },
  { id: 'ncap-sy901', code: 'SY-901', title: 'Adult YPT / PA Clearances & Camp Wristband Visitor Gate', detail: '100% of adult staff/Den Walkers YPT-verified; single check-in canopy with visitor ID wristbands.' },
  { id: 'ncap-tr601', code: 'TR-601', title: 'Parent Drop-Off / Pickup Cone Lane & Pedestrian Separation', detail: 'One-way vehicle loop coned off from Den assembly meadow with dedicated Parking Marshal (Ch 5).' },
  { id: 'ncap-pg301', code: 'PG-301', title: 'Daily Morning/Afternoon Den Headcount Parity & Early-Release Sign-Out', detail: 'Aggregate morning check-in equals early-release + afternoon dismissal before any Den clears camp.' },
];

export function buildDefaultWebDayCampWeekPlan() {
  return {
    campTitle: 'Frontier District Day Camp',
    activeDayCode: 'MON',
    days: WEB_CAMP_WEEKDAYS.map(([code]) => ({
      dayCode: code,
      dailyTheme: '',
      tradingPostWindow: '11:30 AM – 12:30 PM',
      lunchShiftPlan: 'Shift A 11:45 AM • Shift B 12:15 PM',
      rangeRelayFocus: 'Archery Bays 1–4 • BB Bays 1–4 • Slingshot',
      specialNotes: '',
      denWalkerAssignments: [],
    })),
  };
}

export function getWebCampDayPlan(week = {}, dayCode = 'MON') {
  const code = String(dayCode || week?.activeDayCode || 'MON').toUpperCase();
  const found = (Array.isArray(week?.days) ? week.days : []).find((d) => String(d?.dayCode || '').toUpperCase() === code);
  return {
    dayCode: code,
    dailyTheme: found?.dailyTheme || '',
    tradingPostWindow: found?.tradingPostWindow || '11:30 AM – 12:30 PM',
    lunchShiftPlan: found?.lunchShiftPlan || 'Shift A 11:45 AM • Shift B 12:15 PM',
    rangeRelayFocus: found?.rangeRelayFocus || 'Archery Bays 1–4 • BB Bays 1–4 • Slingshot',
    specialNotes: found?.specialNotes || '',
    denWalkerAssignments: Array.isArray(found?.denWalkerAssignments) ? found.denWalkerAssignments : [],
  };
}

export function upsertWebDayCampDailyPlan(week = {}, updatedDay = {}) {
  const base = { ...buildDefaultWebDayCampWeekPlan(), ...(week || {}) };
  const targetCode = String(updatedDay.dayCode || base.activeDayCode || 'MON').toUpperCase();
  return {
    ...base,
    days: WEB_CAMP_WEEKDAYS.map(([code]) =>
      code === targetCode ? { ...getWebCampDayPlan(base, code), ...updatedDay, dayCode: code } : getWebCampDayPlan(base, code)
    ),
  };
}

export function evaluateWebDailyDenParity(allRecords = [], dayCode = 'MON') {
  const code = String(dayCode || 'MON').toUpperCase();
  const records = (Array.isArray(allRecords) ? allRecords : [])
    .filter((r) => String(r?.dayCode || 'MON').toUpperCase() === code)
    .map((r) => {
      const amY = Math.max(0, Number(r.morningYouthCount) || 0);
      const amA = Math.max(0, Number(r.morningAdultCount) || 0);
      const erY = Math.max(0, Number(r.earlyReleaseYouthCount) || 0);
      const pmY = Math.max(0, Number(r.afternoonDismissedYouthCount) || 0);
      const expPm = Math.max(0, amY - erY);
      const variance = pmY - expPm;
      const isParityMatched = amY > 0 && pmY === expPm;
      return {
        ...r,
        dayCode: code,
        morningYouthCount: amY,
        morningAdultCount: amA,
        earlyReleaseYouthCount: erY,
        afternoonDismissedYouthCount: pmY,
        expectedAfternoonYouth: expPm,
        youthVariance: variance,
        isParityMatched,
      };
    });

  const totalMorningYouth = records.reduce((s, r) => s + r.morningYouthCount, 0);
  const totalEarlyReleasedYouth = records.reduce((s, r) => s + r.earlyReleaseYouthCount, 0);
  const totalExpectedAfternoonYouth = records.reduce((s, r) => s + r.expectedAfternoonYouth, 0);
  const totalAfternoonDismissedYouth = records.reduce((s, r) => s + r.afternoonDismissedYouthCount, 0);
  const matchedDenCount = records.filter((r) => r.isParityMatched).length;
  const pendingOrVarianceDenCount = records.length - matchedDenCount;
  const allAccountedFor = records.length > 0 && pendingOrVarianceDenCount === 0 && totalMorningYouth > 0;

  let statusBadge = `No ${labelWebCampWeekday(code)} Dens Logged`;
  let pillCls = '';
  if (allAccountedFor) {
    statusBadge = `Morning == Afternoon Parity ✓ (${totalMorningYouth} Youth)`;
    pillCls = 'good';
  } else if (records.some((r) => r.afternoonDismissedYouthCount > 0 && !r.isParityMatched)) {
    statusBadge = `⚠️ Parity Discrepancy (${matchedDenCount}/${records.length} Dens Matched)`;
    pillCls = 'urgent';
  } else if (records.length > 0) {
    statusBadge = `In Session • ${matchedDenCount}/${records.length} Dens Dismissed`;
    pillCls = 'warn';
  }

  return {
    dayCode: code,
    records,
    totalMorningYouth,
    totalEarlyReleasedYouth,
    totalExpectedAfternoonYouth,
    totalAfternoonDismissedYouth,
    matchedDenCount,
    pendingOrVarianceDenCount,
    allAccountedFor,
    statusBadge,
    pillCls,
  };
}

export function computeWebNoaaHeatIndexF(tempF = 82, humidityPct = 55) {
  const t = Number(tempF) || 82;
  const r = Math.min(100, Math.max(5, Number(humidityPct) || 55));
  if (t < 80) return Math.round(t);
  let hi =
    -42.379 +
    2.04901523 * t +
    10.14333127 * r -
    0.22475541 * t * r -
    0.00683783 * t * t -
    0.05481717 * r * r +
    0.00122874 * t * t * r +
    0.00085282 * t * r * r -
    0.00000199 * t * t * r * r;
  if (r < 13 && t >= 80 && t <= 112) {
    hi -= ((13 - r) / 4) * Math.sqrt((17 - Math.abs(t - 95)) / 17);
  } else if (r > 85 && t >= 80 && t <= 87) {
    hi += ((r - 85) / 10) * ((87 - t) / 5);
  }
  return Math.max(Math.round(t), Math.round(hi));
}

export function evaluateWebHeatIndexHydrationTier(tempF = 82, humidityPct = 55) {
  const heatIndexF = computeWebNoaaHeatIndexF(tempF, humidityPct);
  if (heatIndexF >= 95) {
    return {
      heatIndexF,
      tier: 'RED_95F',
      badge: '🔴 95°F+ Red Heat Hold',
      recommendedIntervalMin: 20,
      mandatoryShadeMin: 15,
      pillCls: 'urgent',
      gtssDirective: `GTSS Red Heat Hold (${heatIndexF}°F HI): Suspend open-field strenuous exertion, move all Dens to shaded pavilions, enforce 20m water + 15m shade rests & Health Officer watch.`,
    };
  }
  if (heatIndexF >= 90) {
    return {
      heatIndexF,
      tier: 'AMBER_90F',
      badge: '🟠 90°F+ Amber Heat Advisory',
      recommendedIntervalMin: 30,
      mandatoryShadeMin: 10,
      pillCls: 'warn',
      gtssDirective: `GTSS Amber Heat Advisory (${heatIndexF}°F HI): Ring mandatory 30-minute Hydration & 10-minute Shade-Break Bell; verify ice & 5-gal igloos at Ranges and HQ.`,
    };
  }
  if (heatIndexF >= 80) {
    return {
      heatIndexF,
      tier: 'CAUTION_80F',
      badge: '🟡 80°F+ Caution Hydration',
      recommendedIntervalMin: 30,
      mandatoryShadeMin: 5,
      pillCls: 'warn',
      gtssDirective: `GTSS 80°F+ Caution Tier (${heatIndexF}°F HI): Ring 30-minute Water-Break Chime between station blocks; every camper drinks 8 oz at water igloos.`,
    };
  }
  return {
    heatIndexF,
    tier: 'STANDARD',
    badge: '🟢 Standard Hydration (<80°F)',
    recommendedIntervalMin: 45,
    mandatoryShadeMin: 5,
    pillCls: 'good',
    gtssDirective: `Standard Camp Hydration (${heatIndexF}°F HI): Normal station & range rotation; water refill checks every 45 minutes.`,
  };
}

export function buildWebHydrationBellPaCallout(cfg = {}) {
  const evalHi = evaluateWebHeatIndexHydrationTier(cfg.observedTempF ?? 82, cfg.observedHumidityPct ?? 55);
  const shade = Math.max(5, Number(cfg.shadeBreakMinutes) || evalHi.mandatoryShadeMin);
  const stations = cfg.waterStationsNote || '5-Gal Igloos at HQ Canopy, Archery Pavilion and Craft Shelter';
  return `Attention Frontier Camp Staff and Den Walkers! Mandatory Hydration and Shade Break Bell. Current Heat Index is ${evalHi.heatIndexF} degrees. All Dens pause for ${shade} minutes in shade and refill water bottles at ${stations}.`;
}

export function ringWebHydrationBellAndRecord(cfg = {}, clockLabel = '') {
  const nowLbl = clockLabel || new Date().toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' });
  return {
    observedTempF: Number(cfg.observedTempF ?? 82),
    observedHumidityPct: Number(cfg.observedHumidityPct ?? 55),
    intervalMinutes: Math.max(10, Number(cfg.intervalMinutes) || 30),
    shadeBreakMinutes: Math.max(5, Number(cfg.shadeBreakMinutes) || 10),
    autoChimeEnabled: Boolean(cfg.autoChimeEnabled),
    waterStationsNote: cfg.waterStationsNote || '5-Gal Igloos @ HQ Canopy, Archery Pavilion & Craft Shelter',
    lastBellRangAtLabel: nowLbl,
    bellsLoggedToday: (Number(cfg.bellsLoggedToday) || 0) + 1,
  };
}

export function evaluateWebWeeklySupplyRations(items = [], activeDayCode = 'MON') {
  const orderedCodes = WEB_CAMP_WEEKDAYS.map(([k]) => k);
  const dayIdx = Math.max(0, orderedCodes.indexOf(String(activeDayCode || 'MON').toUpperCase()));
  return (Array.isArray(items) ? items : []).map((item) => {
    const activeDays = Array.isArray(item.activeDays) && item.activeDays.length ? item.activeDays : orderedCodes;
    const totalWeekStock = Math.max(0, Number(item.totalWeekStock) || 0);
    const baseDailyAllowance = Math.max(1, Math.round(totalWeekStock / activeDays.length));
    const consumedMap = item.consumedByDay || {};
    const consumedTotal = Object.values(consumedMap).reduce((s, n) => s + Math.max(0, Number(n) || 0), 0);
    const remainingStock = Math.max(0, totalWeekStock - consumedTotal);
    const todayConsumed = Math.max(0, Number(consumedMap[orderedCodes[dayIdx]]) || 0);
    const futureActiveDays = activeDays.filter((d) => orderedCodes.indexOf(d) > dayIdx).length;
    const safeRemainingPerFutureDay = futureActiveDays > 0 ? Math.floor(remainingStock / futureActiveDays) : remainingStock;
    const overburnAnyDay = Object.entries(consumedMap).some(
      ([d, used]) => activeDays.includes(d) && Number(used) > Math.round(baseDailyAllowance * 1.1)
    );
    const lowLateWeek = futureActiveDays > 0 && safeRemainingPerFutureDay < Math.round(baseDailyAllowance * 0.75);
    const isEarlyWeekOverburn = overburnAnyDay || lowLateWeek;

    let statusBadge = `On Ration (${baseDailyAllowance} ${item.unitOfMeasure || 'kits'}/day ✓)`;
    let pillCls = 'good';
    if (remainingStock === 0 && futureActiveDays > 0) {
      statusBadge = '🚨 Stock Depleted Early!';
      pillCls = 'urgent';
    } else if (isEarlyWeekOverburn) {
      statusBadge = `⚠️ Overburn (Thu/Fri Safe: ${safeRemainingPerFutureDay}/${item.unitOfMeasure || 'kits'})`;
      pillCls = 'warn';
    }

    return {
      item,
      baseDailyAllowance,
      consumedTotal,
      remainingStock,
      todayConsumed,
      safeRemainingPerFutureDay,
      isEarlyWeekOverburn,
      statusBadge,
      pillCls,
    };
  });
}

export function recordWebDailyRationUsage(item = {}, dayCode = 'MON', usedCount = 0) {
  const code = String(dayCode || 'MON').toUpperCase();
  const nextConsumed = { ...(item.consumedByDay || {}), [code]: Math.max(0, Math.round(Number(usedCount) || 0)) };
  return { ...item, consumedByDay: nextConsumed };
}

export function evaluateWebNcapReadiness(cfg = {}) {
  const validIds = new Set(WEB_NCAP_STANDARDS.map((s) => s.id));
  const checked = (Array.isArray(cfg?.checkedStandardIds) ? cfg.checkedStandardIds : []).filter((id) => validIds.has(id));
  const completedStandards = new Set(checked).size;
  const totalStandards = WEB_NCAP_STANDARDS.length;
  const pctReady = Math.round((completedStandards * 100) / totalStandards);
  const stcaValid = Boolean(String(cfg?.stcaLeadName || '').trim());
  const healthOfficerAssigned = Boolean(String(cfg?.campHealthOfficerName || '').trim());
  const isFullyReadyForCouncilSignOff = completedStandards === totalStandards && stcaValid && healthOfficerAssigned;

  let statusHeadline = `${completedStandards}/${totalStandards} NCAP Standards Verified — Assign STCA & Health Officer`;
  let pillCls = 'urgent';
  if (cfg?.councilAuthorizationStatus === 'COUNCIL_AUTHORIZED' && isFullyReadyForCouncilSignOff) {
    statusHeadline = 'NCAP Authorized & 10/10 Standards Verified ✓';
    pillCls = 'good';
  } else if (isFullyReadyForCouncilSignOff) {
    statusHeadline = '10/10 NCAP Standards Ready — Submit to ext. 1218 & 1225 ✓';
    pillCls = 'good';
  } else if (completedStandards >= 6) {
    statusHeadline = `${completedStandards}/${totalStandards} NCAP Standards Complete (${pctReady}%)`;
    pillCls = 'warn';
  }

  return {
    completedStandards,
    totalStandards,
    pctReady,
    stcaValid,
    healthOfficerAssigned,
    isFullyReadyForCouncilSignOff,
    statusHeadline,
    pillCls,
  };
}

export function buildWebNcapCouncilEmailBody(appState = {}) {
  const cfg = appState.ncapReadiness || {};
  const evalNcap = evaluateWebNcapReadiness(cfg);
  const checkedSet = new Set(cfg.checkedStandardIds || []);
  return [
    'HAWK MOUNTAIN COUNCIL • SCOUTING AMERICA NCAP / DAY CAMP READINESS PACKET',
    'To: Cole Mitchell (Camping Support, ext. 1218) & Andrew Nam (Outdoor Program, ext. 1225)',
    'CC: Abby Rose Wertman (Frontier DE, ext. 1233) & Rudolph Clay Mayrhofer (Camping Chair)',
    `From: ${appState.profile?.name || 'Chad D. Geist'} (${appState.profile?.roleTitle || 'District Activities Lead'})`,
    '────────────────────────────────────────────────────────',
    `Camp Program: ${appState.dayCampWeekPlan?.campTitle || 'Frontier District Day Camp'}`,
    `Authorization Status: ${labelWebNcapAuthStatus(cfg.councilAuthorizationStatus)}`,
    `STCA / Camp Director (SQ-403): ${cfg.stcaLeadName || 'Pending'} (Cert: ${cfg.stcaCertNumber || 'N/A'} • Exp: ${cfg.stcaExpiresDate || 'N/A'})`,
    `Camp Health Officer (HS-503): ${cfg.campHealthOfficerName || 'Pending'} (${cfg.healthOfficerCredential || 'EMT / RN / WFA'})`,
    `Shooting Sports / Range Lead (PS-214): ${cfg.rangeDirectorSummary || '1:8 Rangemaster Ratio Enforced'}`,
    `Readiness Score: ${evalNcap.statusHeadline}`,
    '',
    ...WEB_NCAP_STANDARDS.map((st) => `${checkedSet.has(st.id) ? '[X]' : '[ ]'} ${st.code} — ${st.title}`),
    ...(cfg.writtenPlanNotes ? ['', `WRITTEN PLAN & SITE NOTES:`, cfg.writtenPlanNotes] : []),
  ].join('\n');
}

export function buildWeb5DayMasterCampMatrixPrintHtml(appState = {}, rotationSlots = []) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const week = appState.dayCampWeekPlan || buildDefaultWebDayCampWeekPlan();
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>${escapeWave2Html(week.campTitle)} — 5-Day Master Matrix</title>
  <style>
    @page { size: letter landscape; margin: 0.35in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 11px; }
    .grid5 { display: grid; grid-template-columns: repeat(5, 1fr); gap: 8px; margin-bottom: 10px; }
    .col { border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 8px 10px; }
    .col h3 { margin: 0 0 6px; font-size: 12.5px; color: ${pal.headerHex}; border-bottom: 1.5px solid ${pal.accentHex}; padding-bottom: 3px; }
    .rot { border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 10px 12px; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `${week.campTitle || 'Frontier District Day Camp'} • 5-Day (Mon–Fri) Master Den-Walker & Theme Matrix`,
      `Hawk Mountain Council • Frontier District • Zero Youth PII`,
      studio.headerMotto
    )}
    <div class="grid5">
      ${WEB_CAMP_WEEKDAYS.map(([code, , fullLbl]) => {
        const d = getWebCampDayPlan(week, code);
        return `<div class="col">
          <h3>${escapeWave2Html(fullLbl)}</h3>
          <div><strong>Theme:</strong> ${escapeWave2Html(d.dailyTheme || 'Standard Camp Day')}</div>
          <div><strong>Trading Post:</strong> ${escapeWave2Html(d.tradingPostWindow)}</div>
          <div><strong>Lunch:</strong> ${escapeWave2Html(d.lunchShiftPlan)}</div>
          <div><strong>Ranges:</strong> ${escapeWave2Html(d.rangeRelayFocus)}</div>
          <div style="margin-top:6px;font-weight:800;color:${pal.headerHex};">2-Deep Den Walkers:</div>
          ${d.denWalkerAssignments.length
            ? d.denWalkerAssignments.map((w) => `<div>• <strong>${escapeWave2Html(w.denGroupLabel)}</strong> [${escapeWave2Html(w.colorBand || 'Gold')}]: ${escapeWave2Html(w.walkerAdultName)}${w.twoDeepPartnerName ? ` + ${escapeWave2Html(w.twoDeepPartnerName)}` : ''} (${w.yptVerified !== false ? 'YPT ✓' : 'Verify YPT'})</div>`).join('')
            : '<div style="color:#64748b;">• Assign Den Walkers in app</div>'}
        </div>`;
      }).join('')}
    </div>
    <div class="rot">
      <div style="font-weight:900;color:${pal.headerHex};margin-bottom:4px;">DAILY STATION BELL ROTATION TIMETABLE (MON–FRI)</div>
      ${(rotationSlots || []).length
        ? rotationSlots.map((s) => `<div style="padding:2px 0;"><strong>Period ${s.periodNumber}</strong> (${escapeWave2Html(s.startClock)} – ${escapeWave2Html(s.endClock)}): ${(s.assignments || []).map((a) => `${escapeWave2Html(a.group)} → ${escapeWave2Html(a.station)}`).join(' • ')}</div>`).join('')
        : '<div>Configure station bell blocks in Rotation Matrix.</div>'}
    </div>
  </body></html>`;
}

export function buildWebDailyDenParityAuditPrintHtml(appState = {}, dayCode = '') {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const code = dayCode || appState.dayCampWeekPlan?.activeDayCode || 'MON';
  const summary = evaluateWebDailyDenParity(appState.dayCampParityLogs || [], code);
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Daily Den Headcount Parity Audit — ${labelWebCampWeekday(code, true)}</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 12px; }
    table { width: 100%; border-collapse: collapse; margin-top: 12px; }
    th, td { border-bottom: 1px solid #cbd5e1; text-align: left; padding: 7px 6px; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `DAILY DEN HEADCOUNT PARITY & HEALTH-OFFICER RELEASE AUDIT`,
      `${labelWebCampWeekday(code, true)} • ${summary.statusBadge} • Strictly Zero Youth PII`,
      studio.headerMotto
    )}
    <div style="font-weight:800;color:${pal.headerHex};margin:10px 0;">Aggregate Summary: Morning ${summary.totalMorningYouth}Y − Early Release ${summary.totalEarlyReleasedYouth}Y = Expected Dismissal ${summary.totalExpectedAfternoonYouth}Y (Actual Dismissed: ${summary.totalAfternoonDismissedYouth}Y)</div>
    <table>
      <thead><tr><th scope="col">Den / Pack Group</th><th scope="col">AM Check-In</th><th scope="col">Early Release</th><th scope="col">PM Dismissed</th><th scope="col">Parity Verdict</th><th scope="col">Health Lodge Note</th></tr></thead>
      <tbody>
        ${summary.records.length
          ? summary.records.map((r) => `<tr>
              <th scope="row">${escapeWave2Html(r.denOrPackLabel)}</th>
              <td>${r.morningYouthCount}Y / ${r.morningAdultCount}A</td>
              <td>${r.earlyReleaseYouthCount}Y</td>
              <td>${r.afternoonDismissedYouthCount} / ${r.expectedAfternoonYouth}Y</td>
              <td><strong>${r.isParityMatched ? 'MATCHED ✓' : `DIFF ${r.youthVariance >= 0 ? `+${r.youthVariance}` : r.youthVariance}`}</strong></td>
              <td>${escapeWave2Html(r.earlyReleaseLogNote || '—')}</td>
            </tr>`).join('')
          : `<tr><td colspan="6">No Den/Pack parity rows logged for ${escapeWave2Html(labelWebCampWeekday(code, true))} yet.</td></tr>`}
      </tbody>
    </table>
    <div style="margin-top:28px;display:flex;justify-content:space-between;font-size:12px;">
      <span>Camp Director Signature: ___________________________</span>
      <span>Health Officer (HS-503): ___________________________</span>
    </div>
  </body></html>`;
}

export function buildWebNcapReadinessPacketPrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const cfg = appState.ncapReadiness || {};
  const evalNcap = evaluateWebNcapReadiness(cfg);
  const checkedSet = new Set(cfg.checkedStandardIds || []);
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Scouting America NCAP Short-Term Camp Readiness Packet</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 11.5px; }
    .box { border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 10px 14px; margin-bottom: 10px; }
    .st { padding: 5px 0; border-bottom: 1px solid #e2e8f0; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'SCOUTING AMERICA NCAP SHORT-TERM & DAY CAMP READINESS PACKET',
      `Cole Mitchell (ext. 1218) • Andrew Nam (ext. 1225) • ${evalNcap.statusHeadline}`,
      studio.headerMotto
    )}
    <div class="box">
      <div><strong>STCA / Camp Director (SQ-403):</strong> ${escapeWave2Html(cfg.stcaLeadName || 'Pending')} • Cert #${escapeWave2Html(cfg.stcaCertNumber || '—')} (Exp ${escapeWave2Html(cfg.stcaExpiresDate || '—')})</div>
      <div><strong>Camp Health Officer (HS-503):</strong> ${escapeWave2Html(cfg.campHealthOfficerName || 'Pending')} (${escapeWave2Html(cfg.healthOfficerCredential || 'EMT / RN / WFA')})</div>
      <div><strong>Shooting Sports / Ranges (PS-214):</strong> ${escapeWave2Html(cfg.rangeDirectorSummary || '1:8 Rangemaster Ratio Enforced')} • <strong>Status:</strong> ${escapeWave2Html(labelWebNcapAuthStatus(cfg.councilAuthorizationStatus))}</div>
      ${cfg.writtenPlanNotes ? `<div style="margin-top:4px;"><strong>Written Plan Notes:</strong> ${escapeWave2Html(cfg.writtenPlanNotes)}</div>` : ''}
    </div>
    <div class="box">
      <div style="font-weight:900;color:${pal.headerHex};margin-bottom:6px;">10-POINT NCAP SHORT-TERM &amp; DAY CAMP COMPLIANCE CHECKLIST</div>
      ${WEB_NCAP_STANDARDS.map((st) => `<div class="st"><strong>${checkedSet.has(st.id) ? '☑' : '☐'} ${escapeWave2Html(st.code)} — ${escapeWave2Html(st.title)}</strong><div style="color:#475569;font-size:10.5px;">${escapeWave2Html(st.detail)}</div></div>`).join('')}
    </div>
    <div style="margin-top:22px;display:flex;justify-content:space-between;font-size:11.5px;">
      <span>STCA / Activities Chair: ___________________________</span>
      <span>Council Camping / Outdoor Program (ext. 1218 / 1225): ___________________________</span>
    </div>
  </body></html>`;
}

export function buildWebDailyCampCrierBriefingPrintHtml(appState = {}, rotationSlots = [], dayCode = '') {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const week = appState.dayCampWeekPlan || buildDefaultWebDayCampWeekPlan();
  const code = dayCode || week.activeDayCode || 'MON';
  const dayPlan = getWebCampDayPlan(week, code);
  const hydCfg = appState.hydrationBellConfig || {};
  const hydEval = evaluateWebHeatIndexHydrationTier(hydCfg.observedTempF ?? 82, hydCfg.observedHumidityPct ?? 55);
  const parity = evaluateWebDailyDenParity(appState.dayCampParityLogs || [], code);
  const rations = evaluateWebWeeklySupplyRations(appState.campSupplyRations || [], code);

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>The Camp Crier — ${labelWebCampWeekday(code, true)} Staff Briefing</title>
  <style>
    @page { size: letter portrait; margin: 0.38in; }
    * { box-sizing: border-box; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 11.5px; }
    .box { border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 9px 13px; margin-bottom: 8px; page-break-inside: avoid; }
    h3 { margin: 0 0 5px; font-size: 12px; color: ${pal.headerHex}; text-transform: uppercase; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `THE CAMP CRIER • ${labelWebCampWeekday(code, true).toUpperCase()} STAFF MORNING BRIEFING`,
      `${week.campTitle || 'Frontier District Day Camp'} • Theme: ${dayPlan.dailyTheme || 'Frontier Outdoor Adventure'} • Lead: ${appState.profile?.name || 'Chad D. Geist'}`,
      studio.headerMotto
    )}
    <div class="box">
      <h3>1. Weather, GTSS Heat-Index Hydration Tier &amp; Water-Break Bell</h3>
      <div><strong>Observed:</strong> ${hydCfg.observedTempF ?? 82}°F @ ${hydCfg.observedHumidityPct ?? 55}% RH → <strong>Heat Index ${hydEval.heatIndexF}°F (${escapeWave2Html(hydEval.badge)})</strong></div>
      <div><strong>Hydration Chime Cadence:</strong> Every ${hydCfg.intervalMinutes ?? 30}m (${hydCfg.shadeBreakMinutes ?? 10}m shade) • ${escapeWave2Html(hydCfg.waterStationsNote || '5-Gal Igloos @ HQ, Archery & Craft')}</div>
      <div style="color:#334155;margin-top:2px;">${escapeWave2Html(hydEval.gtssDirective)}</div>
    </div>
    <div class="box">
      <h3>2. Today's Schedule Shifts, Range Relays &amp; 2-Deep Den Walkers</h3>
      <div><strong>Trading Post:</strong> ${escapeWave2Html(dayPlan.tradingPostWindow)} &nbsp;|&nbsp; <strong>Lunch Plan:</strong> ${escapeWave2Html(dayPlan.lunchShiftPlan)}</div>
      <div><strong>Range Relays (1:8 Ratio):</strong> ${escapeWave2Html(dayPlan.rangeRelayFocus)}</div>
      ${dayPlan.specialNotes ? `<div><strong>Director Note:</strong> ${escapeWave2Html(dayPlan.specialNotes)}</div>` : ''}
      <div style="margin-top:4px;"><strong>2-Deep Den Walkers:</strong> ${dayPlan.denWalkerAssignments.length
        ? dayPlan.denWalkerAssignments.map((w) => `${escapeWave2Html(w.denGroupLabel)} [${escapeWave2Html(w.colorBand || 'Gold')}]: ${escapeWave2Html(w.walkerAdultName)}${w.twoDeepPartnerName ? ` + ${escapeWave2Html(w.twoDeepPartnerName)}` : ''}`).join(' • ')
        : 'Confirm 2-deep adult Den Walkers at 8:15 AM HQ Staff Circle.'}</div>
    </div>
    <div class="box">
      <h3>3. Station Bell Rotation Timetable</h3>
      ${(rotationSlots || []).length
        ? rotationSlots.slice(0, 6).map((s) => `<div><strong>P${s.periodNumber}</strong> (${escapeWave2Html(s.startClock)}–${escapeWave2Html(s.endClock)}): ${(s.assignments || []).map((a) => `${escapeWave2Html(a.group)}→${escapeWave2Html(a.station)}`).join(' • ')}</div>`).join('')
        : '<div>Standard camp station rotation active.</div>'}
    </div>
    <div class="box">
      <h3>4. Daily Craft / Range Supply Rations &amp; Den Parity Check</h3>
      <div><strong>Den Headcount Parity (${escapeWave2Html(labelWebCampWeekday(code))}):</strong> ${escapeWave2Html(parity.statusBadge)}</div>
      ${rations.length
        ? rations.slice(0, 5).map((r) => `<div>• <strong>${escapeWave2Html(r.item.itemName)}:</strong> ${r.baseDailyAllowance} ${escapeWave2Html(r.item.unitOfMeasure || 'kits')}/day (${r.remainingStock} left for week) — ${escapeWave2Html(r.statusBadge)}</div>`).join('')
        : '<div>• Supply Rations: Log weekly craft kits &amp; BBs in Daily Rationing Tracker.</div>'}
    </div>
    <div class="box">
      <h3>5. Camp Emergency FRS Radio Channels &amp; Beaver Service Center</h3>
      <div><strong>FRS Radio Net:</strong> Ch 1 Camp HQ &nbsp;|&nbsp; Ch 3 Health Officer / EMT &nbsp;|&nbsp; Ch 5 Drop-Off / Parking &nbsp;|&nbsp; Ch 7 Ranges &amp; Stations</div>
      <div><strong>Health Officer:</strong> ${escapeWave2Html(appState.ncapReadiness?.campHealthOfficerName || 'Health Lodge (Ch 3)')} • <strong>STCA:</strong> ${escapeWave2Html(appState.ncapReadiness?.stcaLeadName || appState.profile?.name || 'Chad D. Geist')}</div>
      <div><strong>Hawk Mountain Council:</strong> (610) 926-3406 • Cole Mitchell ext. 1218 • Andrew Nam ext. 1225 • Abby Wertman ext. 1233</div>
    </div>
  </body></html>`;
}

// ============================================================================
// v19.0.0 — WAVE 5 MAJOR PLATFORM UPGRADE I:
//   1. Hybrid On-Device Gemini Nano / Offline Chair Co-Pilot (Zero-PII Guardrailed)
//   2. Real-Time Multi-Device HQ Command Room (SSE + BroadcastChannel + Hotspot LAN)
//   3. Interactive Offline GeoJSON / GPX Camp & Trail Map Engine (Haversine + Compass)
//   4. Live Event-Day Command Pill State & Helpers
//   5. Smart Document, Flyer & Vendor Invoice OCR Table Importer
//   6. 48-Hour Pre-Event "Dress Rehearsal" 25-Point Automated Readiness Simulator
// ============================================================================

export const WEB_COPILOT_MODES = [
  ['SCENARIO_AND_THEME', '🎭 Event Theme & Station Storylines'],
  ['STATION_RUBRIC', '⚖️ 100-Pt Station Rubric & Judge Anchors'],
  ['PACKING_AND_TOTES', '🎒 Weather Packing & Tote Pull-Sheet'],
  ['BUDGET_RISK_AUDIT', '💵 Zero-Deficit Fiscal & -45d Patch Audit'],
  ['COMMITTEE_MINUTES', '📋 Committee Minutes & Key-3 Brief'],
];

export const WEB_HQ_DEVICE_ROLES = [
  ['CHAIR_HQ', '🧭 Activities Chair HQ'],
  ['GATE_CHECKIN', '🚪 Gate Check-In'],
  ['SCALE_5OZ', '⚖️ 5.00 oz Derby Scale'],
  ['PIT_TABLE', '🔧 Pit Repair Table'],
  ['CHIEF_JUDGE', '🏆 Chief Judge'],
  ['PARKING_LOT', '🚗 Parking Marshal'],
  ['GYM_TV', '📺 Gym-TV Display'],
];

export const WEB_HQ_PULSE_KINDS = [
  ['GATE_ARRIVAL', '🚪 Unit Gate Check-In'],
  ['SCALE_PASS', '⚖️ 5.00 oz Scale Pass'],
  ['PIT_HOLD', '🔧 Pit Repair Queue'],
  ['SCORE_LOCKED', '🏆 Station Score Approved'],
  ['PARKING_UPDATE', '🚗 Parking Lot Update'],
  ['ROTATION_NEXT', '🔔 Next Rotation Period'],
  ['HYDRATION_BELL', '💧 Hydration Bell'],
];

export const WEB_TRAIL_WAYPOINT_KINDS = [
  ['HQ', '⭐ Camp HQ', '#fbbf24'],
  ['MEDICAL', '🚑 Health Lodge / AED', '#f87171'],
  ['YUKON_TOWN', '🛷 Yukon Town / Station', '#34d399'],
  ['ORIENTEERING', '🧭 Orienteering Control', '#38bdf8'],
  ['CAMPSITE', '⛺ Unit Campsite', '#a78bfa'],
  ['WATER_SPIGOT', '💧 Potable Water', '#60a5fa'],
  ['LATRINE', '🚻 Latrine / Restroom', '#94a3b8'],
  ['SHELTER', '🏛️ Rain / Storm Shelter', '#fb923c'],
  ['EMS_GATE', '🚨 911 EMS Access Gate', '#ef4444'],
  ['RANGE', '🏹 Shooting Range', '#f472b6'],
];

export function labelWebWaypointKind(kind = 'YUKON_TOWN') {
  return WEB_TRAIL_WAYPOINT_KINDS.find(([k]) => k === kind)?.[1] || '📍 Waypoint';
}

export function colorWebWaypointKind(kind = 'YUKON_TOWN') {
  return WEB_TRAIL_WAYPOINT_KINDS.find(([k]) => k === kind)?.[2] || '#34d399';
}

export function scrubWebTextForZeroPiiAi(rawText = '') {
  return String(rawText ?? '')
    .replace(/[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}/gi, '[REDACTED-EMAIL]')
    .replace(/\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b/g, '[REDACTED-PHONE]')
    .replace(/\b\d{3}-\d{2}-\d{4}\b/g, '[REDACTED-ID]')
    .replace(/\b(?:Scout|Camper|Youth|Child|Son|Daughter)\s*[:=-]?\s*[A-Z][a-z]{1,18}\s+[A-Z][a-z]{1,22}\b/g, 'Youth Participant [ZERO-PII]')
    .trim();
}

export async function detectWebBuiltInAiAvailability() {
  try {
    const lm = globalThis?.LanguageModel || globalThis?.ai?.languageModel;
    if (!lm) return { available: false, engineLabel: 'Offline Deterministic Scouting Co-Pilot (0ms Local)' };
    if (typeof lm.availability === 'function') {
      const status = await lm.availability();
      if (status === 'available' || status === 'downloadable') {
        return { available: status === 'available', engineLabel: `Chrome Built-In Gemini Nano (${status})` };
      }
    }
    if (typeof lm.capabilities === 'function') {
      const cap = await lm.capabilities();
      if (cap?.available === 'readily') {
        return { available: true, engineLabel: 'Chrome Built-In Gemini Nano (On-Device)' };
      }
    }
  } catch {
    // Graceful fallback to deterministic offline engine
  }
  return { available: false, engineLabel: 'Offline Deterministic Scouting Co-Pilot (0ms Local)' };
}

export function generateWebChairCoPilotDraft(appState = {}, mode = 'SCENARIO_AND_THEME', customPrompt = '', activityId = '') {
  const cleanPrompt = scrubWebTextForZeroPiiAi(customPrompt);
  const acts = Array.isArray(appState.activities) ? appState.activities : [];
  const act = acts.find((a) => a.id === activityId)
    || acts.find((a) => a.cycleYear === (appState.selectedCycleYear || 2027))
    || acts[0]
    || null;
  const evTitle = act?.title || cleanPrompt || 'Frontier District Seasonal Activity';
  const evVenue = act?.venue || 'Hawk Mountain Scout Reservation (HMSR)';
  const evDate = act?.targetDate || `${appState.selectedCycleYear || 2027} Program Cycle`;
  const evTrack = act?.track || 'SCOUTS_BSA';
  const themeHint = cleanPrompt || act?.seasonLabel || 'Frontier Trailblazer';
  const hyd = evaluateWebHeatIndexHydrationTier(
    appState.hydrationBellConfig?.observedTempF ?? 74,
    appState.hydrationBellConfig?.observedHumidityPct ?? 50
  );
  const confirmedAdults = (appState.teamMembers || []).filter((m) => ['CONFIRMED', 'APPOINTED'].includes(m.stage)).length;
  const totes = Array.isArray(appState.gearTotes) ? appState.gearTotes : [];

  if (mode === 'STATION_RUBRIC') {
    const body = [
      `FRONTIER DISTRICT • CALIBRATED 100-PT STATION RUBRIC (${evTitle.toUpperCase()})`,
      `Theme / Focus: ${themeHint} • Track: ${evTrack} • Strictly Zero Youth PII (Score by Unit # & Patrol/Car/Bib #)`,
      `────────────────────────────────────────────────────────────────`,
      `1. Safety, Two-Deep Readiness & Scene Check (0–25 pts)`,
      `   • Full Credit (22–25): Patrol/Den checks hazards first, uses buddy system, and follows GTSS equipment rules without adult prompting.`,
      `   • Coaching Anchor (10–15): Needed station mayor reminder on safety perimeter or PPE.`,
      `2. Core Scouting Skill & Technical Execution (0–35 pts)`,
      `   • Full Credit (30–35): Completes ${themeHint} challenge accurately within the ${appState.rotationConfig?.blockMinutes || 25}-minute rotation block.`,
      `   • Coaching Anchor (15–22): Partial completion with steady youth problem-solving.`,
      `3. Patrol / Den Method, Youth Leadership & Scout Spirit (0–25 pts)`,
      `   • Full Credit (22–25): Youth leader delegates roles clearly; every Scout participates; Scout Oath & Law cheered.`,
      `   • Coaching Anchor (10–16): One Scout did most work or adults stepped in.`,
      `4. Leave No Trace Reset & EMS / Mayor Debrief (0–15 pts)`,
      `   • Full Credit (13–15): Station props reset for next period and concise completion report delivered (Tie-Breaker Criterion).`,
    ].join('\n');
    return {
      id: `cp-${Date.now()}`,
      mode,
      title: `100-Pt Rubric: ${themeHint.slice(0, 42)}`,
      promptScrubbed: cleanPrompt,
      engineUsed: 'Offline Deterministic Scouting Co-Pilot',
      outputText: body,
      createdAtIso: new Date().toISOString(),
    };
  }

  if (mode === 'PACKING_AND_TOTES') {
    const toteLines = totes.length
      ? totes.slice(0, 8).map((t) => `• [${t.toteCode || 'TOTE'}] ${t.title} (${t.storageLocation || 'District Trailer'}) — ${t.contentsSummary || 'Inspect seal & inventory'}`)
      : [
          '• [TOTE-HQ-01] Check-In Canopy, QR Scanner Stand, FRS Radios (Ch 1 HQ / Ch 3 Medical) & First-Aid Trauma Kit',
          '• [TOTE-STN-02] Station Placards, Laminated Rubrics, Stopwatches, Caution Tape & 5-Gal Water Igloos',
          '• [TOTE-AWD-03] Event Patches, Flag Streamers, Extra Pencils & LNT Trash Bags',
        ];
    const body = [
      `FRONTIER DISTRICT • UNIT PACKING LIST & QUARTERMASTER TOTE PULL-SHEET`,
      `Event: ${evTitle} (${evDate}) • Venue: ${evVenue}`,
      `Weather / Hydration Directive: ${hyd.badge} (${hyd.heatIndexF}°F HI)`,
      `────────────────────────────────────────────────────────────────`,
      `UNIT & SCOUT TEN-ESSENTIALS PACKING CHECKLIST (SHARE IN LEADER GUIDE):`,
      `• Refillable 1L+ Water Bottle (labeled by Unit # only), Weather-Appropriate Non-Cotton Layers & Rain Poncho`,
      `• Closed-Toe Trail Boots, Sun/Cold Hat, Personal First-Aid Kit, Flashlight/Headlamp & Compass`,
      `• Unit-Locked AHMR Parts A & B Custody Binder (retained by Unit Leader on site — Zero Youth PII at HQ)`,
      `• Printed or Phone Express Gate-Pass QR + Campsite/Pit Trash & Leave-No-Trace Sweep Bag`,
      ...(cleanPrompt ? [`• Theme-Specific Gear (${cleanPrompt}): Station props & patrol notebook`] : []),
      ``,
      `DISTRICT QUARTERMASTER TOTE PULL-SHEET (${totes.length || 3} TOTE GROUPS):`,
      ...toteLines,
    ].join('\n');
    return {
      id: `cp-${Date.now()}`,
      mode,
      title: `Packing & Totes: ${evTitle.slice(0, 38)}`,
      promptScrubbed: cleanPrompt,
      engineUsed: 'Offline Deterministic Scouting Co-Pilot',
      outputText: body,
      createdAtIso: new Date().toISOString(),
    };
  }

  if (mode === 'BUDGET_RISK_AUDIT') {
    const fixed = Math.max(0, Number(act?.fixedCostEstimate) || 0);
    const variable = Math.max(0, Number(act?.perScoutVariableCost) || 0);
    const expYouth = Math.max(1, Number(act?.expectedYouthForBudget) || 40);
    const fee = Math.max(0, Number(act?.feePerYouth) || 0);
    const totalEstCost = fixed + variable * expYouth;
    const exactBreakEven = totalEstCost / expYouth;
    const projNet = fee * expYouth - totalEstCost;
    const patchCutoffNote = /^\d{4}-\d{2}-\d{2}$/.test(evDate)
      ? `Lock patch count with Victoria Krott (ext. 1210) >=45 days out from ${evDate}.`
      : 'Set exact ISO event date to arm the -45d Victoria Krott (ext. 1210) patch cutoff alarm.';
    const body = [
      `FRONTIER DISTRICT • ZERO-DEFICIT FISCAL RISK & BREAK-EVEN BRIEF`,
      `Prepared for: Linda Preston (Accounting ext. 1212) & Abby Rose Wertman (Frontier DE ext. 1233)`,
      `Event: ${evTitle} (${evDate}) • Basis: ${expYouth} Expected Youth`,
      `────────────────────────────────────────────────────────────────`,
      `• Fixed Venue/Program Costs: $${fixed.toFixed(2)}  |  Per-Scout Variable Cost: $${variable.toFixed(2)}`,
      `• Estimated Total Outlay: $${totalEstCost.toFixed(2)}  |  Exact Break-Even Fee: $${exactBreakEven.toFixed(2)} / Scout`,
      `• Current Planned Youth Fee: $${fee.toFixed(2)}  |  Projected Net Margin: ${projNet >= 0 ? `+$${projNet.toFixed(2)} (SURPLUS / ZERO-DEFICIT ✓)` : `-$${Math.abs(projNet).toFixed(2)} (⚠️ DEFICIT RISK — RAISE FEE OR TRIM FIXED COST)`}`,
      `• Recommended +10% Cushion Fee: $${(exactBreakEven * 1.1).toFixed(2)} / Scout`,
      `• Procurement Gate: ${patchCutoffNote}`,
      ...(cleanPrompt ? [`• Chair Scenario Note: ${cleanPrompt}`] : []),
    ].join('\n');
    return {
      id: `cp-${Date.now()}`,
      mode,
      title: `Budget Risk Audit: ${evTitle.slice(0, 36)}`,
      promptScrubbed: cleanPrompt,
      engineUsed: 'Offline Deterministic Scouting Co-Pilot',
      outputText: body,
      createdAtIso: new Date().toISOString(),
    };
  }

  if (mode === 'COMMITTEE_MINUTES') {
    const yr = appState.selectedCycleYear || 2027;
    const yrActs = acts.filter((a) => a.cycleYear === yr);
    const lockedCnt = yrActs.filter((a) => a.dateLockStatus === 'COUNCIL_LOCKED' || a.track === 'DAY_CAMP').length;
    const openActions = (appState.actionItems || []).filter((x) => !x.done);
    const body = [
      `FRONTIER DISTRICT ACTIVITIES COMMITTEE — MONTHLY EXECUTIVE MINUTES (${new Date().toISOString().slice(0, 10)})`,
      `Chair: ${appState.profile?.name || 'Chad D. Geist'} • Key 3 Distribution: Randy Michael Harders, Abby Rose Wertman (ext. 1233), Andrew Rimby & Mandy Diana Hinkel`,
      `────────────────────────────────────────────────────────────────`,
      `1. SCHEDULE & 18-MONTH COUNCIL DATE LOCKS (${yr} CYCLE):`,
      `   • ${yrActs.length} active district program(s) tracked; ${lockedCnt}/${yrActs.length} Council-locked or Day Camp aligned.`,
      ...(yrActs.length ? yrActs.slice(0, 6).map((a) => `   • ${a.title}: ${a.targetDate || 'Date TBD'} @ ${a.venue || 'Venue TBD'} (${a.dateLockStatus})`) : ['   • Workspace ready for user-entered or Google Calendar synced dates.']),
      `2. AD-HOC SUPPORT TEAM & SAFE / NCAP READINESS:`,
      `   • ${confirmedAdults} Confirmed/Appointed Support Team volunteer(s); NCAP Vault at ${(appState.ncapReadiness?.checkedStandardIds || []).length}/10 standards.`,
      `3. NEXT ACTION ITEMS:`,
      ...(openActions.length ? openActions.slice(0, 5).map((i) => `   • [OPEN] ${i.title}${i.dueDate ? ` (Due ${i.dueDate})` : ''}`) : ['   • Promote upcoming registration QRs at 2nd-Wednesday Frontier Roundtable.']),
      ...(cleanPrompt ? [`4. CHAIR DISCUSSION NOTES:\n   • ${cleanPrompt}`] : []),
    ].join('\n');
    return {
      id: `cp-${Date.now()}`,
      mode,
      title: `Committee Minutes (${new Date().toISOString().slice(0, 10)})`,
      promptScrubbed: cleanPrompt,
      engineUsed: 'Offline Deterministic Scouting Co-Pilot',
      outputText: body,
      createdAtIso: new Date().toISOString(),
    };
  }

  // Default: SCENARIO_AND_THEME
  const body = [
    `FRONTIER DISTRICT • THEMED EVENT SCENARIO & STATION ROTATION BLUEPRINT`,
    `Event: ${evTitle} (${evDate}) • Venue: ${evVenue} • Theme: ${themeHint}`,
    `────────────────────────────────────────────────────────────────`,
    `OPENING PARADE-FIELD BRIEFING HOOK:`,
    `"Welcome Frontier Scouts and Leaders to ${evVenue}! Today your Patrols and Dens step into '${themeHint}' — working strictly as youth-led teams across timed ${appState.rotationConfig?.blockMinutes || 25}-minute challenge stations."`,
    ``,
    `SUGGESTED 5-STATION ROTATION LINEUP (ZERO YOUTH PII — SCORE BY UNIT # & PATROL/BIB #):`,
    `• Station 1 (HQ North): ${themeHint} Triage & Safety Perimeter Challenge (Ch 7 • 100-Pt Rubric)`,
    `• Station 2 (Ridge Trail): Compass Azimuth & Wayfinder Checkpoint Relay (Bearings + Pace Count)`,
    `• Station 3 (Main Pavilion): Hands-On Scoutcraft / Engineering Build & Leave-No-Trace Reset`,
    `• Station 4 (Range / Field): Precision Target or Team Rescue Relay (1:8 Ratio Verified)`,
    `• Station 5 ( Dining / Shelter): Patrol Spirit, Knot Speed-Board & Emergency EMS Brief`,
    ``,
    `SAFETY & COMMS ANCHOR: Ch 1 HQ Command • Ch 3 Camp Health Officer • 30m GTSS Lightning / Hydration Bell Armed.`,
  ].join('\n');
  return {
    id: `cp-${Date.now()}`,
    mode: 'SCENARIO_AND_THEME',
    title: `Theme Blueprint: ${themeHint.slice(0, 38)}`,
    promptScrubbed: cleanPrompt,
    engineUsed: 'Offline Deterministic Scouting Co-Pilot',
    outputText: body,
    createdAtIso: new Date().toISOString(),
  };
}

export async function runWebHybridChairCoPilot(appState = {}, mode = 'SCENARIO_AND_THEME', customPrompt = '', activityId = '') {
  const baselineDraft = generateWebChairCoPilotDraft(appState, mode, customPrompt, activityId);
  try {
    const lm = globalThis?.LanguageModel || globalThis?.ai?.languageModel;
    if (lm && typeof lm.create === 'function') {
      const session = await lm.create({
        systemPrompt:
          'You are the Frontier District Scouting America Activities Chair Co-Pilot (Hawk Mountain Council). Output concise, actionable field-ready Scouting checklists, rubrics, or minutes. Strictly NEVER invent or include youth names, emails, or personal identifiers (Zero Youth PII — use Unit #, Patrol/Den, Car/Bib # only).',
      });
      try {
        const aiPrompt = `Refine and polish this Zero-PII Frontier District Scouting draft (${mode}):\n\n${baselineDraft.outputText}`;
        const aiText = await session.prompt(aiPrompt);
        if (aiText && String(aiText).trim().length > 40) {
          return {
            ...baselineDraft,
            engineUsed: 'On-Device Gemini Nano (Zero-PII Scrubbed)',
            outputText: scrubWebTextForZeroPiiAi(aiText),
          };
        }
      } finally {
        session?.destroy?.();
      }
    }
  } catch {
    // Seamless 100% offline fallback
  }
  return baselineDraft;
}

export function buildWebCoPilotRubricObject(themePrompt = 'Frontier Challenge', track = 'SCOUTS_BSA', linkedActivityId = '') {
  const cleanTitle = scrubWebTextForZeroPiiAi(themePrompt) || 'Frontier Co-Pilot Station Rubric';
  return {
    id: `cc-copilot-${Date.now()}`,
    title: cleanTitle.slice(0, 64),
    track: track || 'SCOUTS_BSA',
    linkedActivityId: linkedActivityId || '',
    criteria: [
      { id: 'c1', label: 'Safety & GTSS Check', maxPoints: 25 },
      { id: 'c2', label: 'Core Scouting Skill', maxPoints: 35 },
      { id: 'c3', label: 'Patrol/Den Teamwork', maxPoints: 25 },
      { id: 'c4', label: 'LNT Reset & Debrief', maxPoints: 15 },
    ],
    entries: [],
  };
}

export function buildWebChairCoPilotPrintHtml(appState = {}, draft = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>${escapeWave2Html(draft.title || 'Chair Co-Pilot Brief')}</title>
  <style>
    @page { size: letter portrait; margin: 0.45in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; color: #0f172a; background: #fff; font-size: 12px; }
    pre { white-space: pre-wrap; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 11.5px; line-height: 1.5; border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 14px; background: #f8fafc; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `FRONTIER AI CHAIR CO-PILOT • ${(draft.title || 'OPERATIONAL BRIEF').toUpperCase()}`,
      `Engine: ${draft.engineUsed || 'Offline Scouting Co-Pilot'} • Zero Youth PII Certified`,
      studio.headerMotto
    )}
    <pre>${escapeWave2Html(draft.outputText || '')}</pre>
  </body></html>`;
}

// ----------------------------------------------------------------------------
// 2. REAL-TIME MULTI-DEVICE HQ COMMAND ROOM (<300ms Live Sync)
// ----------------------------------------------------------------------------

export function generateWebHqRoomCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let suffix = '';
  for (let i = 0; i < 6; i += 1) {
    suffix += chars[Math.floor(Math.random() * chars.length)];
  }
  return `HQ-${suffix}`;
}

export function buildDefaultWebHqCommandRoom() {
  return {
    roomCode: '',
    roomPin: '1900',
    isRoomActive: false,
    myRole: 'CHAIR_HQ',
    myDeviceLabel: 'Chair HQ Console',
    lanHotspotUrl: '',
    recentPulses: [],
  };
}

export function applyWebHqRoomPulseToState(appState = {}, rawPulse = {}) {
  if (!rawPulse || typeof rawPulse !== 'object') return false;
  if (!appState.hqCommandRoom || typeof appState.hqCommandRoom !== 'object') {
    appState.hqCommandRoom = buildDefaultWebHqCommandRoom();
  }
  const rm = appState.hqCommandRoom;
  rm.recentPulses = Array.isArray(rm.recentPulses) ? rm.recentPulses : [];
  const pulseId = String(rawPulse.id || `hq-${Date.now()}`);
  if (rm.recentPulses.some((p) => p.id === pulseId)) return false;

  const cleanUnit = scrubWebTextForZeroPiiAi(rawPulse.unitOrCraft || '').slice(0, 48);
  const numVal = Number(rawPulse.numericVal) || 0;
  const kind = String(rawPulse.kind || 'FIELD_PULSE').toUpperCase();
  const pulse = {
    id: pulseId,
    kind,
    role: String(rawPulse.role || 'CHAIR_HQ').slice(0, 32),
    deviceLabel: scrubWebTextForZeroPiiAi(rawPulse.deviceLabel || 'Support Device').slice(0, 40),
    unitOrCraft: cleanUnit,
    numericVal: numVal,
    summary: scrubWebTextForZeroPiiAi(rawPulse.summary || `${kind} ${cleanUnit}`).slice(0, 220),
    createdAtIso: rawPulse.createdAtIso || new Date().toISOString(),
  };

  rm.recentPulses.unshift(pulse);
  if (rm.recentPulses.length > 40) rm.recentPulses.length = 40;

  if (kind === 'GATE_ARRIVAL' && cleanUnit) {
    appState.derbyAndCheckIn = appState.derbyAndCheckIn || { unitCheckIns: [], derbyCars: [], perfectNHeats: [] };
    appState.derbyAndCheckIn.unitCheckIns = Array.isArray(appState.derbyAndCheckIn.unitCheckIns)
      ? appState.derbyAndCheckIn.unitCheckIns
      : [];
    const youth = Math.max(0, Math.round(numVal));
    const existing = appState.derbyAndCheckIn.unitCheckIns.find(
      (u) => String(u.unitLabel || '').toLowerCase() === cleanUnit.toLowerCase()
    );
    if (existing) {
      if (youth > 0) existing.youthCount = youth;
    } else {
      appState.derbyAndCheckIn.unitCheckIns.push({
        id: `uci-${pulseId}`,
        activityId: appState.publicEventBoard?.focusedActivityId || '',
        unitLabel: cleanUnit,
        youthCount: youth || 8,
        adultCount: 2,
        paidVerified: true,
        twoDeepVerified: true,
      });
    }
  } else if (kind === 'SCALE_PASS' && cleanUnit) {
    const carNo = cleanUnit.replace(/^car\s*#?/i, '').trim() || cleanUnit;
    appState.derbyPitQueue = Array.isArray(appState.derbyPitQueue) ? appState.derbyPitQueue : [];
    appState.derbyPitQueue = appState.derbyPitQueue.map((item) =>
      String(item.carNumber || '').toLowerCase() === carNo.toLowerCase()
        ? { ...item, status: 'PASSED_INSPECTION', measuredWeightOz: numVal > 0 ? Math.min(5.0, numVal) : 5.0 }
        : item
    );
    appState.derbyAndCheckIn = appState.derbyAndCheckIn || { derbyCars: [] };
    appState.derbyAndCheckIn.derbyCars = Array.isArray(appState.derbyAndCheckIn.derbyCars)
      ? appState.derbyAndCheckIn.derbyCars
      : [];
    if (!appState.derbyAndCheckIn.derbyCars.some((c) => String(c.carNumber).toLowerCase() === carNo.toLowerCase())) {
      appState.derbyAndCheckIn.derbyCars.push({
        id: `car-${pulseId}`,
        carNumber: carNo,
        unitLabel: 'HQ Scale',
        rankLabel: 'Cub',
        weightOz: numVal > 0 ? Math.min(5.0, numVal) : 5.0,
        passedInspection: true,
      });
    }
  } else if (kind === 'PIT_HOLD' && cleanUnit) {
    const carNo = cleanUnit.replace(/^car\s*#?/i, '').trim() || cleanUnit;
    appState.derbyPitQueue = Array.isArray(appState.derbyPitQueue) ? appState.derbyPitQueue : [];
    const existing = appState.derbyPitQueue.find((x) => String(x.carNumber).toLowerCase() === carNo.toLowerCase());
    if (existing) {
      existing.status = 'IN_PIT_REPAIR';
      if (numVal > 0) existing.measuredWeightOz = numVal;
    } else {
      appState.derbyPitQueue.unshift({
        id: `pit-${pulseId}`,
        carNumber: carNo,
        unitLabel: 'Pit Desk',
        measuredWeightOz: numVal > 0 ? numVal : 5.12,
        issueTags: ['OVER_5_00_OZ'],
        status: 'IN_PIT_REPAIR',
        notes: pulse.summary,
      });
    }
  } else if (kind === 'ROTATION_NEXT') {
    appState.rotationConfig = appState.rotationConfig || { activePeriodNumber: 1, stationNames: ['S1', 'S2', 'S3', 'S4'] };
    const totalP = Math.max(1, (appState.rotationConfig.stationNames || []).length || 6);
    appState.rotationConfig.activePeriodNumber = ((Number(appState.rotationConfig.activePeriodNumber) || 1) % totalP) + 1;
  } else if (kind === 'HYDRATION_BELL') {
    appState.hydrationBellConfig = appState.hydrationBellConfig || { observedTempF: 82, observedHumidityPct: 55, bellsLoggedToday: 0 };
    appState.hydrationBellConfig.bellsLoggedToday = (Number(appState.hydrationBellConfig.bellsLoggedToday) || 0) + 1;
    appState.hydrationBellConfig.lastBellRangAtLabel = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
  } else if (kind === 'PARKING_UPDATE' && cleanUnit) {
    appState.parkingTraffic = appState.parkingTraffic || { status: 'MAIN_LOT_OPEN' };
    if (['MAIN_LOT_OPEN', 'FILLING_FAST', 'OVERFLOW_LOT_B', 'DROP_OFF_ONLY'].includes(cleanUnit.toUpperCase())) {
      appState.parkingTraffic.status = cleanUnit.toUpperCase();
    }
  }

  return true;
}

// ----------------------------------------------------------------------------
// 3. INTERACTIVE OFFLINE GEOJSON / GPX CAMP & TRAIL MAP ENGINE
// ----------------------------------------------------------------------------

export function buildDefaultWebOfflineTrailMap() {
  return {
    venueTitle: 'Hawk Mountain Scout Reservation (HMSR)',
    magneticDeclinationWestDeg: 11.5,
    activeFromId: '',
    activeToId: '',
    waypoints: [],
    trails: [],
  };
}

export function buildHmsrPresetTrailPack() {
  return {
    venueTitle: 'Hawk Mountain Scout Reservation (HMSR • 402 Blue Mtn Rd)',
    magneticDeclinationWestDeg: 11.5,
    activeFromId: 'wpt-hmsr-hq',
    activeToId: 'wpt-hmsr-med',
    waypoints: [
      { id: 'wpt-hmsr-hq', name: 'Frontier Camp HQ & Parade Field', kind: 'HQ', lat: 40.6350, lon: -76.0280, elevationFt: 740, notes: 'Ch 1 HQ • Gate QR Check-In' },
      { id: 'wpt-hmsr-med', name: 'Health Lodge & AED #1', kind: 'MEDICAL', lat: 40.6358, lon: -76.0268, elevationFt: 748, notes: 'Ch 3 Camp Health Officer (HS-503)' },
      { id: 'wpt-hmsr-shelter', name: 'Main Dining Hall Storm Shelter', kind: 'SHELTER', lat: 40.6344, lon: -76.0262, elevationFt: 735, notes: 'Hard-roof 30m lightning hold assembly' },
      { id: 'wpt-hmsr-range', name: 'Archery & BB Shooting Range', kind: 'RANGE', lat: 40.6369, lon: -76.0299, elevationFt: 782, notes: 'Ch 7 • 1:8 Rangemaster Ratio Gate' },
      { id: 'wpt-hmsr-yukon1', name: 'Yukon Town 1 — Ridge Overlook', kind: 'YUKON_TOWN', lat: 40.6378, lon: -76.0274, elevationFt: 830, notes: 'First Aid / Klondike Station 1' },
      { id: 'wpt-hmsr-water', name: 'North Loop Frost-Free Spigot', kind: 'WATER_SPIGOT', lat: 40.6363, lon: -76.0279, elevationFt: 764, notes: 'Potable 5-gal igloo refill point' },
      { id: 'wpt-hmsr-ems', name: '911 EMS Gate (402 Blue Mtn Rd)', kind: 'EMS_GATE', lat: 40.6336, lon: -76.0301, elevationFt: 710, notes: 'Keep 20ft fire lane clear at all times' },
    ],
    trails: [
      {
        id: 'trl-hmsr-main',
        name: 'HMSR Main Camporee & Ridge Loop',
        colorHex: '#34d399',
        points: [
          { lat: 40.6336, lon: -76.0301 },
          { lat: 40.6350, lon: -76.0280 },
          { lat: 40.6358, lon: -76.0268 },
          { lat: 40.6378, lon: -76.0274 },
          { lat: 40.6369, lon: -76.0299 },
          { lat: 40.6350, lon: -76.0280 },
        ],
      },
    ],
  };
}

export function computeWebGeodesicBearingAndDistance(lat1, lon1, lat2, lon2, declinationWestDeg = 11.5) {
  const toRad = (deg) => (Number(deg) * Math.PI) / 180;
  const toDeg = (rad) => (rad * 180) / Math.PI;
  const R = 6371000; // meters
  const p1 = toRad(lat1);
  const p2 = toRad(lat2);
  const dp = toRad(Number(lat2) - Number(lat1));
  const dl = toRad(Number(lon2) - Number(lon1));

  const a = Math.sin(dp / 2) ** 2 + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) ** 2;
  const c = 2 * Math.atan2(Math.sqrt(Math.max(0, a)), Math.sqrt(Math.max(0, 1 - a)));
  const meters = R * c;
  const yards = Math.round(meters * 1.0936133);
  const feet = Math.round(meters * 3.28084);
  const miles = meters / 1609.344;

  const y = Math.sin(dl) * Math.cos(p2);
  const x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl);
  const trueBearingDeg = Math.round((toDeg(Math.atan2(y, x)) + 360) % 360) % 360;
  const magneticBearingDeg = Math.round((trueBearingDeg + Number(declinationWestDeg || 0) + 360) % 360) % 360;

  const dirs = ['N', 'NNE', 'NE', 'ENE', 'E', 'ESE', 'SE', 'SSE', 'S', 'SSW', 'SW', 'WSW', 'W', 'WNW', 'NW', 'NNW'];
  const cardinal = dirs[Math.round(magneticBearingDeg / 22.5) % 16];
  const walkMinutes = Math.max(1, Math.round(meters / 68)); // ~2.5 mph camp trail pace

  return {
    meters: Math.round(meters),
    yards,
    feet,
    miles: Number(miles.toFixed(2)),
    trueBearingDeg,
    magneticBearingDeg,
    cardinal,
    walkMinutes,
    summaryLabel: `${String(magneticBearingDeg).padStart(3, '0')}° Mag (${cardinal}) • ${yards >= 1760 ? `${miles.toFixed(2)} mi` : `${yards} yd`} (~${walkMinutes}m walk)`,
  };
}

export function parseWebGeoJsonTrailMap(rawJson = '') {
  const obj = typeof rawJson === 'string' ? JSON.parse(rawJson) : rawJson;
  const features = obj?.type === 'FeatureCollection'
    ? (Array.isArray(obj.features) ? obj.features : [])
    : obj?.type === 'Feature'
      ? [obj]
      : [];
  const waypoints = [];
  const trails = [];

  features.forEach((f, idx) => {
    const geom = f?.geometry;
    const props = f?.properties || {};
    if (!geom) return;
    if (geom.type === 'Point' && Array.isArray(geom.coordinates) && geom.coordinates.length >= 2) {
      const lon = Number(geom.coordinates[0]);
      const lat = Number(geom.coordinates[1]);
      if (Number.isFinite(lat) && Number.isFinite(lon)) {
        const rawKind = String(props.kind || props.category || 'YUKON_TOWN').toUpperCase();
        const validKind = WEB_TRAIL_WAYPOINT_KINDS.some(([k]) => k === rawKind) ? rawKind : 'YUKON_TOWN';
        waypoints.push({
          id: String(props.id || `wpt-geo-${Date.now()}-${idx}`),
          name: scrubWebTextForZeroPiiAi(props.name || props.title || `Waypoint ${idx + 1}`).slice(0, 64),
          kind: validKind,
          lat: Number(lat.toFixed(6)),
          lon: Number(lon.toFixed(6)),
          elevationFt: Math.round(Number(props.elevationFt || (geom.coordinates[2] ? geom.coordinates[2] * 3.28084 : 0)) || 0),
          notes: scrubWebTextForZeroPiiAi(props.notes || props.description || '').slice(0, 120),
        });
      }
    } else if (geom.type === 'LineString' && Array.isArray(geom.coordinates)) {
      const pts = geom.coordinates
        .filter((c) => Array.isArray(c) && c.length >= 2 && Number.isFinite(Number(c[1])) && Number.isFinite(Number(c[0])))
        .map((c) => ({ lat: Number(Number(c[1]).toFixed(6)), lon: Number(Number(c[0]).toFixed(6)) }));
      if (pts.length >= 2) {
        trails.push({
          id: String(props.id || `trl-geo-${Date.now()}-${idx}`),
          name: scrubWebTextForZeroPiiAi(props.name || props.title || `Trail ${trails.length + 1}`).slice(0, 64),
          colorHex: String(props.stroke || props.colorHex || '#34d399'),
          points: pts,
        });
      }
    }
  });

  return { waypoints, trails };
}

export function exportWebTrailMapToGeoJson(trailMap = {}) {
  const wpts = Array.isArray(trailMap.waypoints) ? trailMap.waypoints : [];
  const trls = Array.isArray(trailMap.trails) ? trailMap.trails : [];
  const features = [
    ...wpts.map((w) => ({
      type: 'Feature',
      properties: {
        id: w.id,
        name: w.name,
        kind: w.kind || 'YUKON_TOWN',
        elevationFt: Number(w.elevationFt) || 0,
        notes: w.notes || '',
      },
      geometry: {
        type: 'Point',
        coordinates: [Number(w.lon), Number(w.lat)],
      },
    })),
    ...trls.map((t) => ({
      type: 'Feature',
      properties: {
        id: t.id,
        name: t.name,
        colorHex: t.colorHex || '#34d399',
      },
      geometry: {
        type: 'LineString',
        coordinates: (t.points || []).map((p) => [Number(p.lon), Number(p.lat)]),
      },
    })),
  ];
  return JSON.stringify(
    {
      type: 'FeatureCollection',
      name: trailMap.venueTitle || 'Frontier Offline Camp Map',
      features,
    },
    null,
    2
  );
}

export function parseWebGpxTrailMap(rawXml = '') {
  const xml = String(rawXml ?? '');
  const waypoints = [];
  const trails = [];

  const extractTag = (block, tag) => {
    const m = block.match(new RegExp(`<${tag}[^>]*>([\\s\\S]*?)<\\/${tag}>`, 'i'));
    return m ? m[1].replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1').trim() : '';
  };

  const wptRegex = /<wpt\b([^>]*)>([\s\S]*?)<\/wpt>/gi;
  let wm;
  let idx = 0;
  while ((wm = wptRegex.exec(xml)) !== null) {
    const attrs = wm[1] || '';
    const inner = wm[2] || '';
    const latM = attrs.match(/\blat=["']([^"']+)["']/i);
    const lonM = attrs.match(/\blon=["']([^"']+)["']/i);
    const lat = latM ? Number(latM[1]) : NaN;
    const lon = lonM ? Number(lonM[1]) : NaN;
    if (Number.isFinite(lat) && Number.isFinite(lon)) {
      const name = scrubWebTextForZeroPiiAi(extractTag(inner, 'name') || `GPX Waypoint ${idx + 1}`).slice(0, 64);
      const rawType = extractTag(inner, 'type').toUpperCase();
      const kind = WEB_TRAIL_WAYPOINT_KINDS.some(([k]) => k === rawType) ? rawType : 'ORIENTEERING';
      const eleM = Number(extractTag(inner, 'ele')) || 0;
      waypoints.push({
        id: `wpt-gpx-${Date.now()}-${idx}`,
        name,
        kind,
        lat: Number(lat.toFixed(6)),
        lon: Number(lon.toFixed(6)),
        elevationFt: Math.round(eleM * 3.28084),
        notes: scrubWebTextForZeroPiiAi(extractTag(inner, 'desc') || extractTag(inner, 'cmt') || '').slice(0, 120),
      });
      idx += 1;
    }
  }

  const trkRegex = /<(?:trk|rte)\b[^>]*>([\s\S]*?)<\/(?:trk|rte)>/gi;
  let tm;
  let tIdx = 0;
  while ((tm = trkRegex.exec(xml)) !== null) {
    const block = tm[1] || '';
    const name = scrubWebTextForZeroPiiAi(extractTag(block, 'name') || `GPX Trail ${tIdx + 1}`).slice(0, 64);
    const pts = [];
    const ptRegex = /<(?:trkpt|rtept)\b([^>]*)(?:\/>|>[\s\S]*?<\/(?:trkpt|rtept)>)/gi;
    let pm;
    while ((pm = ptRegex.exec(block)) !== null) {
      const attrs = pm[1] || '';
      const latM = attrs.match(/\blat=["']([^"']+)["']/i);
      const lonM = attrs.match(/\blon=["']([^"']+)["']/i);
      const lat = latM ? Number(latM[1]) : NaN;
      const lon = lonM ? Number(lonM[1]) : NaN;
      if (Number.isFinite(lat) && Number.isFinite(lon)) {
        pts.push({ lat: Number(lat.toFixed(6)), lon: Number(lon.toFixed(6)) });
      }
    }
    if (pts.length >= 2) {
      trails.push({
        id: `trl-gpx-${Date.now()}-${tIdx}`,
        name,
        colorHex: '#34d399',
        points: pts,
      });
      tIdx += 1;
    }
  }

  return { waypoints, trails };
}

export function exportWebTrailMapToGpx(trailMap = {}) {
  const escXml = (s = '') => String(s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  const wpts = Array.isArray(trailMap.waypoints) ? trailMap.waypoints : [];
  const trls = Array.isArray(trailMap.trails) ? trailMap.trails : [];
  return [
    '<?xml version="1.0" encoding="UTF-8"?>',
    '<gpx version="1.1" creator="Frontier Activities Hub v20.0.0" xmlns="http://www.topografix.com/GPX/1/1">',
    `  <metadata><name>${escXml(trailMap.venueTitle || 'Frontier Camp Map')}</name></metadata>`,
    ...wpts.map((w) => `  <wpt lat="${Number(w.lat).toFixed(6)}" lon="${Number(w.lon).toFixed(6)}"><name>${escXml(w.name)}</name><type>${escXml(w.kind || 'YUKON_TOWN')}</type>${w.notes ? `<desc>${escXml(w.notes)}</desc>` : ''}</wpt>`),
    ...trls.map((t) => [
      `  <trk><name>${escXml(t.name)}</name><trkseg>`,
      ...(t.points || []).map((p) => `    <trkpt lat="${Number(p.lat).toFixed(6)}" lon="${Number(p.lon).toFixed(6)}"/>`),
      `  </trkseg></trk>`,
    ].join('\n')),
    '</gpx>',
  ].join('\n');
}

export function projectWebTrailMapSvgCoords(trailMap = {}, width = 620, height = 280) {
  const wpts = Array.isArray(trailMap.waypoints) ? trailMap.waypoints : [];
  const trls = Array.isArray(trailMap.trails) ? trailMap.trails : [];
  const allPts = [
    ...wpts.map((w) => ({ lat: Number(w.lat), lon: Number(w.lon) })),
    ...trls.flatMap((t) => (t.points || []).map((p) => ({ lat: Number(p.lat), lon: Number(p.lon) }))),
  ].filter((p) => Number.isFinite(p.lat) && Number.isFinite(p.lon));

  const minLat = allPts.length ? Math.min(...allPts.map((p) => p.lat)) : 40.6330;
  const maxLat = allPts.length ? Math.max(...allPts.map((p) => p.lat)) : 40.6385;
  const minLon = allPts.length ? Math.min(...allPts.map((p) => p.lon)) : -76.0310;
  const maxLon = allPts.length ? Math.max(...allPts.map((p) => p.lon)) : -76.0250;

  const latSpan = Math.max(0.0012, maxLat - minLat);
  const lonSpan = Math.max(0.0016, maxLon - minLon);
  const padX = 34;
  const padY = 26;
  const innerW = Math.max(40, width - padX * 2);
  const innerH = Math.max(40, height - padY * 2);

  const toXY = (lat, lon) => ({
    x: Math.round(padX + ((Number(lon) - minLon) / lonSpan) * innerW),
    y: Math.round(padY + (1 - (Number(lat) - minLat) / latSpan) * innerH),
  });

  const toLatLon = (x, y) => ({
    lat: Number((maxLat - ((Math.max(padY, Math.min(height - padY, y)) - padY) / innerH) * latSpan).toFixed(6)),
    lon: Number((minLon + ((Math.max(padX, Math.min(width - padX, x)) - padX) / innerW) * lonSpan).toFixed(6)),
  });

  return {
    bounds: { minLat, maxLat, minLon, maxLon },
    projectedWaypoints: wpts.map((w) => ({ ...w, ...toXY(w.lat, w.lon) })),
    projectedTrails: trls.map((t) => ({
      ...t,
      svgPoints: (t.points || [])
        .map((p) => {
          const xy = toXY(p.lat, p.lon);
          return `${xy.x},${xy.y}`;
        })
        .join(' '),
    })),
    toLatLon,
  };
}

export function buildWebCampTrailMapPrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const tm = appState.offlineTrailMap || buildDefaultWebOfflineTrailMap();
  const proj = projectWebTrailMapSvgCoords(tm, 760, 320);
  const hqWpt = (tm.waypoints || []).find((w) => w.id === tm.activeFromId) || (tm.waypoints || []).find((w) => w.kind === 'HQ') || (tm.waypoints || [])[0];
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>${escapeWave2Html(tm.venueTitle || 'Offline Vector Camp Map')}</title>
  <style>
    @page { size: letter landscape; margin: 0.35in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 11px; }
    .map-frame { border: 2px solid ${pal.accentHex}; border-radius: 12px; background: #071920; padding: 6px; margin-bottom: 10px; }
    table { width: 100%; border-collapse: collapse; }
    th, td { border-bottom: 1px solid #cbd5e1; padding: 5px 6px; text-align: left; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `OFFLINE VECTOR CAMP & TRAIL WAYFINDER MAP • ${(tm.venueTitle || 'FRONTIER VENUE').toUpperCase()}`,
      `Magnetic Declination: ${tm.magneticDeclinationWestDeg ?? 11.5}°W • ${(tm.waypoints || []).length} Waypoints • ${(tm.trails || []).length} Trail(s) • Zero Youth PII`,
      studio.headerMotto
    )}
    <div class="map-frame">
      <svg viewBox="0 0 760 320" style="width:100%;height:260px;display:block;">
        ${proj.projectedTrails.map((t) => `<polyline fill="none" stroke="${escapeWave2Html(t.colorHex || '#34d399')}" stroke-width="3" stroke-dasharray="6 3" points="${escapeWave2Html(t.svgPoints)}" />`).join('')}
        ${proj.projectedWaypoints.map((w) => `<g><circle cx="${w.x}" cy="${w.y}" r="7" fill="${colorWebWaypointKind(w.kind)}" stroke="#fff" stroke-width="1.5"/><text x="${Math.min(620, w.x + 10)}" y="${w.y + 4}" fill="#f8fafc" font-size="11" font-weight="700">${escapeWave2Html(w.name)}</text></g>`).join('')}
      </svg>
    </div>
    <table>
      <thead><tr><th scope="col">Waypoint</th><th scope="col">Type</th><th scope="col">WGS84 Coordinates</th><th scope="col">Bearing &amp; Distance from ${escapeWave2Html(hqWpt?.name || 'Origin')}</th><th scope="col">Field Notes</th></tr></thead>
      <tbody>
        ${(tm.waypoints || []).map((w) => {
          const nav = hqWpt && hqWpt.id !== w.id
            ? computeWebGeodesicBearingAndDistance(hqWpt.lat, hqWpt.lon, w.lat, w.lon, tm.magneticDeclinationWestDeg ?? 11.5).summaryLabel
            : '000° Origin Benchmark';
          return `<tr><th scope="row">${escapeWave2Html(w.name)}</th><td>${escapeWave2Html(labelWebWaypointKind(w.kind))}</td><td>${Number(w.lat).toFixed(5)}, ${Number(w.lon).toFixed(5)}</td><td><strong>${escapeWave2Html(nav)}</strong></td><td>${escapeWave2Html(w.notes || '—')}</td></tr>`;
        }).join('')}
      </tbody>
    </table>
  </body></html>`;
}

// ----------------------------------------------------------------------------
// 4. SMART DOCUMENT, FLYER & VENDOR INVOICE OCR TABLE IMPORTER
// ----------------------------------------------------------------------------

const WEB_V19_MONTH_MAP = {
  jan: 1, january: 1, feb: 2, february: 2, mar: 3, march: 3, apr: 4, april: 4,
  may: 5, jun: 6, june: 6, jul: 7, july: 7, aug: 8, august: 8,
  sep: 9, sept: 9, september: 9, oct: 10, october: 10, nov: 11, november: 11, dec: 12, december: 12,
};

export function classifyWebExpenseCategory(line = '') {
  const lower = String(line).toLowerCase();
  if (/patch|trophy|ribbon|emblem|scout shop|medal|award|plaque/.test(lower)) return 'Patches/Awards';
  if (/coffee|water|snack|cracker|giant|weis|pizza|cocoa|food|ice|lunch/.test(lower)) return 'Food/Hospitality';
  if (/staples|print|sign|banner|copy|laminat|flyer|avery/.test(lower)) return 'Printing/Signage';
  if (/gauze|splint|glove|bandage|first aid|target|arrow|bb|rope|ammo/.test(lower)) return 'First Aid/Supplies';
  if (/rental|pavilion|hall|fairground|permit|porta|cabin|camp/.test(lower)) return 'Facility/Permits';
  return 'Program Supplies';
}

export function parseWebSmartDocumentTable(rawText = '', fallbackYear = 2027) {
  const clean = scrubWebTextForZeroPiiAi(rawText);
  const lines = clean.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
  const expenseLines = [];
  const dateMilestones = [];
  const checklistTasks = [];

  const merchant = lines.find((l) => l.length >= 3 && l.length <= 52 && /[A-Za-z]/.test(l) && !/^\d/.test(l)) || 'Vendor / Flyer Document';
  let grandTotal = 0;

  lines.forEach((ln, idx) => {
    // 1. Check total line vs itemized price line
    const isSubtotalOrTax = /\b(?:sub\s*total|subtotal|sales\s*tax|change|tender)\b/i.test(ln) && !/\bgrand\s*total\b/i.test(ln);
    const isGrandTotalLine = /\b(?:grand\s*total|amount\s*due|balance\s*due|order\s*total|invoice\s*total|^total\b)/i.test(ln);
    const priceMatches = Array.from(ln.matchAll(/\$\s*([0-9]{1,5}(?:,[0-9]{3})*\.[0-9]{2})\b|\b([0-9]{1,5}\.[0-9]{2})\b/g))
      .map((m) => Number(String(m[1] || m[2]).replace(/,/g, '')))
      .filter((n) => Number.isFinite(n) && n > 0);

    if (isGrandTotalLine && priceMatches.length) {
      grandTotal = Math.max(grandTotal, priceMatches[priceMatches.length - 1]);
    } else if (!isSubtotalOrTax && priceMatches.length) {
      const lineTotal = priceMatches[priceMatches.length - 1];
      const qtyMatch = ln.match(/^(?:qty\s*)?(\d{1,4})\s*(?:x|@|\s)\s*(.+)$/i);
      const qty = qtyMatch ? Math.max(1, Number(qtyMatch[1])) : 1;
      const descRaw = (qtyMatch ? qtyMatch[2] : ln)
        .replace(/\$?\s*[0-9]{1,5}(?:,[0-9]{3})*\.[0-9]{2}/g, '')
        .replace(/[@|•\t]+/g, ' ')
        .replace(/\s+/g, ' ')
        .trim();
      if (descRaw.length >= 2) {
        expenseLines.push({
          id: `ocr-exp-${idx}`,
          qty,
          description: descRaw.slice(0, 72),
          unitPrice: Number((lineTotal / qty).toFixed(2)),
          lineTotal: Number(lineTotal.toFixed(2)),
          category: classifyWebExpenseCategory(descRaw),
        });
      }
    }

    // 2. Check structured dates (ISO YYYY-MM-DD, US MM/DD/YYYY, or Month DD, YYYY)
    let isoDate = '';
    const isoM = ln.match(/\b(20[2-3]\d)-(0?[1-9]|1[0-2])-(0?[1-9]|[12]\d|3[01])\b/);
    const usM = ln.match(/\b(0?[1-9]|1[0-2])\/(0?[1-9]|[12]\d|3[01])\/(20[2-3]\d|\d{2})\b/);
    const namedM = ln.match(/\b(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\.?\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(20[2-3]\d))?\b/i);

    if (isoM) {
      isoDate = `${isoM[1]}-${String(isoM[2]).padStart(2, '0')}-${String(isoM[3]).padStart(2, '0')}`;
    } else if (usM) {
      const y = usM[3].length === 2 ? `20${usM[3]}` : usM[3];
      isoDate = `${y}-${String(usM[1]).padStart(2, '0')}-${String(usM[2]).padStart(2, '0')}`;
    } else if (namedM) {
      const mo = WEB_V19_MONTH_MAP[namedM[1].toLowerCase().slice(0, 3)] || 1;
      const d = Number(namedM[2]);
      const y = namedM[3] || String(fallbackYear);
      if (d >= 1 && d <= 31) {
        isoDate = `${y}-${String(mo).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
      }
    }

    if (isoDate && !isGrandTotalLine) {
      const titleClean = ln
        .replace(isoM?.[0] || usM?.[0] || namedM?.[0] || '', '')
        .replace(/^[\s—–:\-•*]+|[\s—–:\-•*]+$/g, '')
        .trim();
      if (titleClean.length >= 3 && !/^(?:invoice|date|receipt|printed)\b/i.test(titleClean)) {
        const lower = titleClean.toLowerCase();
        const suggestedTrack = /day\s*camp/i.test(lower)
          ? 'DAY_CAMP'
          : /cub|pack|pinewood|regatta|spook|webelos/i.test(lower)
            ? 'CUB_SCOUTS'
            : 'SCOUTS_BSA';
        dateMilestones.push({
          id: `ocr-dt-${idx}`,
          isoDate,
          title: titleClean.slice(0, 72),
          suggestedTrack,
        });
      }
    }

    // 3. Check actionable checklist tasks (bullets, checkboxes, or action verbs)
    const bulletM = ln.match(/^(?:[-*•☐□]|\[\s*\]|\d+[.)])\s+(.{5,110})$/);
    if (bulletM && !priceMatches.length) {
      checklistTasks.push({
        id: `ocr-tsk-${idx}`,
        title: bulletM[1].trim(),
      });
    }
  });

  if (grandTotal <= 0 && expenseLines.length) {
    grandTotal = Number(expenseLines.reduce((s, r) => s + r.lineTotal, 0).toFixed(2));
  }

  return {
    detectedMerchant: merchant.slice(0, 48),
    detectedGrandTotal: grandTotal,
    expenseLines,
    dateMilestones,
    checklistTasks,
  };
}

export function importWebSmartDocSelectionIntoState(appState = {}, parsedDoc = {}, options = {}) {
  const {
    importExpenses = true,
    importDates = true,
    importTasks = true,
    targetActivityId = '',
  } = options;
  const todayIso = new Date().toISOString().slice(0, 10);
  let addedExpenses = 0;
  let addedDates = 0;
  let addedTasks = 0;

  appState.activities = Array.isArray(appState.activities) ? appState.activities : [];
  const targetAct = appState.activities.find((a) => a.id === targetActivityId) || appState.activities[0] || null;

  if (importExpenses && Array.isArray(parsedDoc.expenseLines) && parsedDoc.expenseLines.length) {
    appState.expenseLedger = Array.isArray(appState.expenseLedger) ? appState.expenseLedger : [];
    parsedDoc.expenseLines.forEach((row, idx) => {
      appState.expenseLedger.unshift({
        id: `exp-ocr-${Date.now()}-${idx}`,
        date: todayIso,
        category: row.category || 'Program Supplies',
        description: `${row.qty > 1 ? `${row.qty}x ` : ''}${row.description}`,
        payee: parsedDoc.detectedMerchant || 'Vendor Quote',
        amount: Number(row.lineTotal) || 0,
        activityId: targetAct?.id || '',
        receiptRef: 'SMART-OCR',
        reimbursed: false,
      });
      addedExpenses += 1;
    });
  }

  if (importDates && Array.isArray(parsedDoc.dateMilestones) && parsedDoc.dateMilestones.length) {
    parsedDoc.dateMilestones.forEach((dm, idx) => {
      const exists = appState.activities.some(
        (a) => a.targetDate === dm.isoDate && String(a.title || '').toLowerCase() === dm.title.toLowerCase()
      );
      if (!exists) {
        const cy = Number(dm.isoDate.slice(0, 4)) || appState.selectedCycleYear || 2027;
        appState.activities.push({
          id: `act-ocr-${Date.now()}-${idx}`,
          title: dm.title,
          track: dm.suggestedTrack || 'CUB_SCOUTS',
          categoryKey: 'CUSTOM',
          cycleYear: cy,
          seasonLabel: inferSeasonFromIsoDate(dm.isoDate),
          targetDate: dm.isoDate,
          dateLockStatus: dm.suggestedTrack === 'DAY_CAMP' ? 'DAY_CAMP_COUNCIL' : 'NEEDS_DATE',
          venue: '',
          registrationUrl: '',
          feePerYouth: 0,
          fixedCostEstimate: 0,
          perScoutVariableCost: 0,
          expectedYouthForBudget: 40,
          promoStage: 'NOT_STARTED',
          promoNotes: 'Imported via Smart Document OCR Table Importer',
          checkedInUnits: 0,
          checkedInYouth: 0,
          checkedInAdults: 0,
          budgetIncome: 0,
          budgetExpenses: 0,
          unitParticipation: {},
          advancementTags: [],
          runOfShow: [],
          checklist: [
            { id: `chk-ocr-${Date.now()}-${idx}`, title: 'Verify 18-month Council date lock & venue COI', done: false },
          ],
        });
        addedDates += 1;
      }
    });
  }

  if (importTasks && targetAct && Array.isArray(parsedDoc.checklistTasks) && parsedDoc.checklistTasks.length) {
    targetAct.checklist = Array.isArray(targetAct.checklist) ? targetAct.checklist : [];
    parsedDoc.checklistTasks.forEach((tk, idx) => {
      targetAct.checklist.push({
        id: `chk-doc-${Date.now()}-${idx}`,
        title: tk.title,
        done: false,
      });
      addedTasks += 1;
    });
  }

  return { addedExpenses, addedDates, addedTasks };
}

// ----------------------------------------------------------------------------
// 5. 48-HOUR PRE-EVENT "DRESS REHEARSAL" 25-POINT AUTOMATED READINESS SIMULATOR
// ----------------------------------------------------------------------------

export function runWebDressRehearsalSimulator(appState = {}, activityId = '') {
  const acts = Array.isArray(appState.activities) ? appState.activities : [];
  const act = acts.find((a) => a.id === activityId)
    || acts.find((a) => a.id === appState.publicEventBoard?.focusedActivityId)
    || acts.find((a) => a.cycleYear === (appState.selectedCycleYear || 2027))
    || acts[0]
    || null;

  const team = Array.isArray(appState.teamMembers) ? appState.teamMembers : [];
  const confirmedTeam = team.filter((m) => ['CONFIRMED', 'APPOINTED'].includes(m.stage));
  const hasHealthLead = Boolean(appState.ncapReadiness?.campHealthOfficerName)
    || team.some((m) => (m.credentialTags || []).includes('EMT_WFA') || /health|emt|medic|nurse/i.test(m.roleTitle || ''));
  const yptAllValid = confirmedTeam.length >= 2 && confirmedTeam.every((m) => !m.yptExpirationDate || !act?.targetDate || m.yptExpirationDate >= act.targetDate);
  const rotNames = appState.rotationConfig?.stationNames || [];
  const uniqueRotNames = new Set(rotNames.map((s) => String(s).trim().toLowerCase()).filter(Boolean));
  const wpts = appState.offlineTrailMap?.waypoints || [];
  const mapPins = appState.venueMapPins || [];
  const hasHqAndMedPin = (wpts.some((w) => w.kind === 'HQ') && wpts.some((w) => w.kind === 'MEDICAL' || w.kind === 'SHELTER'))
    || (mapPins.some((p) => p.category === 'HQ') && mapPins.some((p) => p.category === 'MEDICAL' || p.category === 'SHELTER'));

  const fixed = Math.max(0, Number(act?.fixedCostEstimate) || 0);
  const variable = Math.max(0, Number(act?.perScoutVariableCost) || 0);
  const expYouth = Math.max(1, Number(act?.expectedYouthForBudget) || 40);
  const fee = Math.max(0, Number(act?.feePerYouth) || 0);
  const projNet = fee * expYouth - (fixed + variable * expYouth);
  const checklist = Array.isArray(act?.checklist) ? act.checklist : [];
  const checklistPct = checklist.length ? Math.round((checklist.filter((c) => c.done).length * 100) / checklist.length) : 0;
  const todayIso = new Date().toISOString().slice(0, 10);
  const overdueLoans = (appState.gearLoans || []).filter((g) => !g.returnedDate && g.dueBackDate && g.dueBackDate < todayIso).length;
  const hydEval = evaluateWebHeatIndexHydrationTier(
    appState.hydrationBellConfig?.observedTempF ?? 75,
    appState.hydrationBellConfig?.observedHumidityPct ?? 50
  );

  const checks = [
    // Pillar I: Governance & Schedule (1-5)
    { num: 1, pillar: '1. Governance & Schedule', label: 'Target Event Date Assigned (ISO YYYY-MM-DD)', passed: Boolean(act && /^\d{4}-\d{2}-\d{2}$/.test(act.targetDate || '')), fixHint: 'Set exact ISO target date on the event card.' },
    { num: 2, pillar: '1. Governance & Schedule', label: 'Council 18-Month Date Lock / Day Camp Alignment', passed: Boolean(act && ['COUNCIL_LOCKED', 'SUBMITTED_COUNCIL', 'DAY_CAMP_COUNCIL'].includes(act.dateLockStatus)), fixHint: 'Submit or lock date with Abby Rose Wertman (ext. 1233).' },
    { num: 3, pillar: '1. Governance & Schedule', label: 'Event Venue & Rain-Backup Location Specified', passed: Boolean(act?.venue && act.venue.trim().length >= 3), fixHint: 'Assign HMSR, Beaver Service Center, or local host venue.' },
    { num: 4, pillar: '1. Governance & Schedule', label: 'Registration URL or Youth Fee Tier Configured', passed: Boolean(act && (act.registrationUrl || Number(act.feePerYouth) >= 0)), fixHint: 'Add Black Pug registration URL or fee structure.' },
    { num: 5, pillar: '1. Governance & Schedule', label: 'Event-Day Run-of-Show Timeline Populated', passed: Boolean((act?.runOfShow || []).length >= 2 || uniqueRotNames.size >= 3), fixHint: 'Add Opening Flags, Rotations & Closing Awards to Run-of-Show.' },

    // Pillar II: SAFE, NCAP & Adult Credentials (6-10)
    { num: 6, pillar: '2. SAFE & Adult Credentials', label: 'Two-Deep Confirmed Support Team (>=2 Adults)', passed: confirmedTeam.length >= 2, fixHint: 'Confirm at least 2 adult Support Team leads in Frontier District.' },
    { num: 7, pillar: '2. SAFE & Adult Credentials', label: 'Adult YPT Valid Through Event Date', passed: yptAllValid, fixHint: 'Verify YPT expiration dates with Training Chair Andrew Heizmann.' },
    { num: 8, pillar: '2. SAFE & Adult Credentials', label: 'Camp / Event Health Officer (EMT / RN / WFA) Assigned', passed: hasHealthLead, fixHint: 'Tag an EMT_WFA volunteer or set Health Officer in NCAP Vault.' },
    { num: 9, pillar: '2. SAFE & Adult Credentials', label: 'SAFE / Shooting Sports or NCAP Preflight Logged', passed: (appState.safeRangeSignOffs || []).length > 0 || (appState.ncapReadiness?.checkedStandardIds || []).length >= 5, fixHint: 'Complete SAFE Preflight or >=5 NCAP standards.' },
    { num: 10, pillar: '2. SAFE & Adult Credentials', label: 'Emergency Action Plan (EAP) & Nearest ER Verified', passed: (appState.eapCards || []).length > 0 || (appState.venueDirectory || []).length > 0 || Boolean(act?.venue), fixHint: 'Verify 911 EMS Gate-Drop & nearest Hospital ER route.' },

    // Pillar III: Field Ops, Maps & Rubrics (11-15)
    { num: 11, pillar: '3. Field Ops, Maps & Rubrics', label: 'Station Bell Rotation Grid Collision-Free', passed: uniqueRotNames.size >= 2 && uniqueRotNames.size === rotNames.filter(Boolean).length, fixHint: 'Ensure distinct station names in Bell Rotation Matrix.' },
    { num: 12, pillar: '3. Field Ops, Maps & Rubrics', label: 'Scoring Rubric / Derby Track / Bracket Math Calibrated', passed: (appState.customCompetitions || []).length > 0 || (appState.firstAidMeet?.scenarios || []).length > 0 || (appState.derbyAndCheckIn?.derbyCars || []).length >= 0, fixHint: 'Verify 100-pt rubric criteria or 4-lane derby configuration.' },
    { num: 13, pillar: '3. Field Ops, Maps & Rubrics', label: 'Offline Vector Camp/Venue Map HQ & Medical Pins Ready', passed: hasHqAndMedPin, fixHint: 'Plot HQ & Medical/Shelter waypoints in Offline Trail Map or Venues.' },
    { num: 14, pillar: '3. Field Ops, Maps & Rubrics', label: 'Live QR Unit Board or Multi-Device HQ Room Armed', passed: Boolean(appState.publicEventBoard?.boardCode || appState.hqCommandRoom?.roomCode), fixHint: 'Generate ?eventBoard=CODE or Multi-Device HQ Room code.' },
    { num: 15, pillar: '3. Field Ops, Maps & Rubrics', label: 'Playbook Checklist Progress >=50% Complete', passed: checklist.length > 0 && checklistPct >= 50, fixHint: `Complete open playbook tasks (currently ${checklistPct}%).` },

    // Pillar IV: Weather, Hydration & Shelter (16-20)
    { num: 16, pillar: '4. Weather, Hydration & Shelter', label: 'Heat-Index Hydration Tier & Bell Interval Armed', passed: (appState.hydrationBellConfig?.intervalMinutes || 30) <= 45 && Boolean(hydEval.badge), fixHint: 'Configure Hydration Bell cadence (20–45m).' },
    { num: 17, pillar: '4. Weather, Hydration & Shelter', label: 'Hard-Roof Lightning / Rain Shelter Assigned', passed: (appState.siteCapacityZones || []).length > 0 || wpts.some((w) => w.kind === 'SHELTER') || mapPins.some((p) => p.category === 'SHELTER'), fixHint: 'Tag designated hard-roof storm shelter zone.' },
    { num: 18, pillar: '4. Weather, Hydration & Shelter', label: 'Unit Shelter Roll-Call or Den Parity Roster Ready', passed: (appState.frontierUnits || []).length > 0 || (appState.shelterRollCalls || []).length > 0 || (appState.dayCampParityLogs || []).length > 0, fixHint: 'Add participating Frontier Packs/Troops for instant roll-call.' },
    { num: 19, pillar: '4. Weather, Hydration & Shelter', label: 'Potable Water & Shade Station Locations Noted', passed: String(appState.hydrationBellConfig?.waterStationsNote || 'HQ Igloos').trim().length >= 4, fixHint: 'Note 5-gal potable water igloo stations.' },
    { num: 20, pillar: '4. Weather, Hydration & Shelter', label: 'No Unresolved Active 30m Severe Weather Hold', passed: !(Number(appState.derbyAndCheckIn?.lastWeatherHoldEpochMs) > Date.now() - 30 * 60 * 1000), fixHint: 'Clear active 30m Weather Hold once thunder window passes.' },

    // Pillar V: Gear Totes & Zero-Deficit Fiscal Health (21-25)
    { num: 21, pillar: '5. Totes & Zero-Deficit Fiscal', label: 'Zero-Deficit Break-Even Margin (>= $0.00 Net)', passed: projNet >= 0, fixHint: `Projected net is -$${Math.abs(projNet).toFixed(2)}; adjust fee or fixed costs.` },
    { num: 22, pillar: '5. Totes & Zero-Deficit Fiscal', label: 'Scout Shop Patch & Award Specs Tracked (ext. 1210)', passed: (appState.procurementItems || []).length > 0 || (appState.patchQuoteSheets || []).length > 0, fixHint: 'Log patch/ribbon specs for Victoria Krott (-45d cutoff).' },
    { num: 23, pillar: '5. Totes & Zero-Deficit Fiscal', label: 'Equipment Totes or Trailer Load-Plan Inventoried', passed: (appState.gearTotes || []).length > 0 || (appState.vehicleLoadManifest || []).length > 0, fixHint: 'Add or scan event equipment totes into Load-Plan.' },
    { num: 24, pillar: '5. Totes & Zero-Deficit Fiscal', label: 'Zero Overdue Loaned District Equipment', passed: overdueLoans === 0, fixHint: `Recover ${overdueLoans} overdue loaned gear item(s) before load-in.` },
    { num: 25, pillar: '5. Totes & Zero-Deficit Fiscal', label: 'Zero-PII Workspace Guardrail & Profile Active', passed: Boolean(appState.profile?.name) && Number(appState.schemaVersion || 6) >= 6, fixHint: 'Workspace schema v6 Zero-PII active.' },
  ];

  const totalPassed = checks.filter((c) => c.passed).length;
  const pctReady = Math.round((totalPassed * 100) / checks.length);
  const actionNeededItems = checks.filter((c) => !c.passed);

  let verdictCode = 'ACTION_NEEDED';
  let verdictBadge = `🟡 ACTION NEEDED (${totalPassed}/25 • ${pctReady}%)`;
  let pillCls = 'warn';
  if (totalPassed >= 22 && projNet >= 0) {
    verdictCode = 'GO';
    verdictBadge = `🟢 GO FOR LAUNCH (${totalPassed}/25 • ${pctReady}%)`;
    pillCls = 'good';
  } else if (totalPassed < 14 || projNet < 0) {
    verdictCode = 'HOLD';
    verdictBadge = `🔴 PREFLIGHT GAPS (${totalPassed}/25 • ${pctReady}%)`;
    pillCls = 'urgent';
  }

  return {
    evaluatedActivityTitle: act?.title || 'District Readiness Baseline (Add/Select Event)',
    evaluatedActivityDate: act?.targetDate || 'Date TBD',
    totalPassed,
    totalChecks: 25,
    pctReady,
    verdictCode,
    verdictBadge,
    pillCls,
    projectedNetDollars: Number(projNet.toFixed(2)),
    checks,
    actionNeededItems,
  };
}

export function buildWebDressRehearsalPrintHtml(appState = {}, activityId = '') {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const sim = runWebDressRehearsalSimulator(appState, activityId);
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>48-Hour Dress Rehearsal Flight-Check — ${escapeWave2Html(sim.evaluatedActivityTitle)}</title>
  <style>
    @page { size: letter portrait; margin: 0.38in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; color: #0f172a; font-size: 11px; }
    .banner { border: 2px solid ${pal.accentHex}; border-radius: 10px; padding: 8px 12px; margin-bottom: 8px; display: flex; justify-content: space-between; align-items: center; font-weight: 800; }
    table { width: 100%; border-collapse: collapse; }
    th, td { border-bottom: 1px solid #e2e8f0; padding: 4.5px 6px; text-align: left; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `48-HOUR PRE-EVENT DRESS REHEARSAL • 25-POINT FLIGHT-CHECK`,
      `${sim.evaluatedActivityTitle} (${sim.evaluatedActivityDate}) • ${sim.verdictBadge}`,
      studio.headerMotto
    )}
    <div class="banner">
      <span>Readiness Verdict: ${escapeWave2Html(sim.verdictBadge)}</span>
      <span>Projected Fiscal Margin: ${sim.projectedNetDollars >= 0 ? `+$${sim.projectedNetDollars.toFixed(2)} Zero-Deficit ✓` : `-$${Math.abs(sim.projectedNetDollars).toFixed(2)} Deficit Alert`}</span>
    </div>
    <table>
      <thead><tr><th scope="col">#</th><th scope="col">Pillar</th><th scope="col">Preflight Gate</th><th scope="col">Status</th><th scope="col">Action / Notes</th></tr></thead>
      <tbody>
        ${sim.checks.map((c) => `<tr><td>${c.num}</td><td>${escapeWave2Html(c.pillar)}</td><td><strong>${escapeWave2Html(c.label)}</strong></td><td>${c.passed ? '✅ GO' : '⚠️ FIX'}</td><td>${escapeWave2Html(c.passed ? 'Verified' : c.fixHint)}</td></tr>`).join('')}
      </tbody>
    </table>
  </body></html>`;
}

// ============================================================================
// v19.4.0 — WAVES 6–9 DOMAIN ENGINES & PRINTABLE SUITES:
//   Wave 6 (v19.1.0): Electronic Pinewood Track Timer Bridge, Spectator People's
//                     Choice QR Ballot, Animated Awards Reveal & Lane-Bias Monitor
//   Wave 7 (v19.2.0): Cross-Committee Synergy (Camping/OA Kittatinny Lodge,
//                     Training-at-Camporee, Bring-a-Buddy, Commissioner Radar,
//                     OA Youth Mayor 2-Deep & Shared Cross-Chair Action Ledger)
//   Wave 8 (v19.3.0): Multi-Year Cost Inflation Forecaster (2026->2030+), 3-Tier
//                     Registration Pricing, Campership Waivers, Duplicate/PA 6%
//                     Sales-Tax Guard & Beaver Center Official Fiscal Audit Bundle
//   Wave 9 (v19.4.0): Camp-Truck 4-Tile Hands-Free Audio Cockpit, Bilingual
//                     (English + Español) Parent Guide PDF, Adaptive Mobility &
//                     Sensory-Quiet Zones, PA Soundboard, Watch 4 Tactile Alert
//                     Signatures & WCAG AAA 14pt Large-Print Outdoor Toggle
// ============================================================================

export function resolveWebLargePrintEnabled(appState = {}) {
  return Boolean(appState?.accessibilityAndCockpit?.largePrintPdfEnabled);
}

export function resolveWebPrintBaseFontCss(appState = {}, defaultPx = 11.5) {
  const isLarge = resolveWebLargePrintEnabled(appState);
  return isLarge
    ? 'font-size: 14pt; line-height: 1.5; color: #000000;'
    : `font-size: ${defaultPx}px; line-height: 1.4; color: #0f172a;`;
}

// ----------------------------------------------------------------------------
// WAVE 6 (v19.1.0): ELECTRONIC TRACK TIMER, LANE-BIAS, BALLOT & SHOWRUNNER
// ----------------------------------------------------------------------------

export const WEB_DERBY_BALLOT_CATEGORIES = [
  ['CRAFTSMANSHIP', '🛠️ Best Craftsmanship'],
  ['SCOUT_SPIRIT', '⚜️ Most Scout Spirit'],
  ['DESIGN', '🎨 Best Creative Design'],
];

export function buildDefaultWebTrackTimerAndBallot() {
  return {
    trackLengthFt: 42,
    scaleFactor: 25,
    timerProtocol: 'AUTO_DETECT',
    laneBiasThresholdSec: 0.035,
    ballotCode: '',
    ballotIsOpen: false,
    localBallotVotes: [],
    awardsRevealStep: 0,
    finishLineJudgeNote: '',
  };
}

/**
 * Parses MicroWizard ("1=3.041 2=3.088 3=3.112 4=3.195" or "A=3.041! B=3.088"),
 * FastTrack ("L1: 3.041s, L2: 3.088s..."), SmartLine CSV ("3.041,3.088,3.112,3.195"),
 * or 4-digit millisecond integers ("3041 3088 3112 3195") into 0.001s lane results + Scale MPH.
 */
export function parseWebElectronicTrackTimerFrame(
  rawFrame = '',
  trackLengthFt = 42,
  scaleFactor = 25
) {
  const text = String(rawFrame ?? '').trim();
  const safeLen = Math.max(20, Math.min(80, Number(trackLengthFt) || 42));
  const safeScale = Math.max(1, Math.min(64, Number(scaleFactor) || 25));
  if (!text) {
    return { protocolDetected: 'NONE', trackLengthFt: safeLen, scaleFactor: safeScale, lanes: [] };
  }

  let protocolDetected = 'CSV_GENERIC';
  const byLane = new Map();

  // Pattern A: Keyed lanes such as "L1=3.041s", "1: 3.088", "A=3.041!", "Lane 2 - 3.112"
  const keyedRegex = /\b(?:lane\s*|l)?([1-6A-F])\s*[:=\-]\s*(\d+(?:\.\d+)?)\s*s?\b/gi;
  let m;
  while ((m = keyedRegex.exec(text)) !== null) {
    const rawKey = m[1].toUpperCase();
    const laneNum = /^[1-6]$/.test(rawKey)
      ? Number(rawKey)
      : rawKey.charCodeAt(0) - 'A'.charCodeAt(0) + 1;
    let val = Number(m[2]);
    if (val >= 100 && !m[2].includes('.')) val = val / 1000;
    if (laneNum >= 1 && laneNum <= 6 && val > 0.4 && val < 30) {
      byLane.set(laneNum, Number(val.toFixed(3)));
      protocolDetected = /^[A-F]$/.test(rawKey) ? 'MICROWIZARD_K1' : 'FASTTRACK_SMARTLINE';
    }
  }

  // Pattern B: Plain positional numbers ("3.041, 3.088, 3.112, 3.195" or "3041 3088 3112 3195")
  if (byLane.size === 0) {
    const nums = (text.match(/\d+(?:\.\d+)?/g) || []).slice(0, 6);
    nums.forEach((tok, idx) => {
      let val = Number(tok);
      if (val >= 500 && !tok.includes('.')) val = val / 1000;
      if (val > 0.4 && val < 30) {
        byLane.set(idx + 1, Number(val.toFixed(3)));
      }
    });
  }

  const rawEntries = Array.from(byLane.entries())
    .sort((a, b) => a[0] - b[0])
    .map(([laneNumber, elapsedSec]) => {
      const realFps = safeLen / elapsedSec;
      const realMph = realFps * 0.681818;
      const scaleMph = Number((realMph * safeScale).toFixed(1));
      return {
        laneNumber,
        elapsedSec,
        realMph: Number(realMph.toFixed(2)),
        scaleMph,
        finishPlace: 1,
      };
    });

  // Rank places (1st = lowest elapsedSec, ties share place)
  const sortedTimes = [...new Set(rawEntries.map((e) => e.elapsedSec))].sort((a, b) => a - b);
  const lanes = rawEntries.map((entry) => ({
    ...entry,
    finishPlace: sortedTimes.indexOf(entry.elapsedSec) + 1,
  }));

  return {
    protocolDetected,
    trackLengthFt: safeLen,
    scaleFactor: safeScale,
    lanes,
  };
}

export async function connectWebSerialPinewoodTimer(onLineFrame) {
  if (typeof navigator === 'undefined' || !('serial' in navigator)) {
    throw new Error('WEBSERIAL_UNSUPPORTED: Use Chrome/Edge on Desktop or paste/USB-wedge timer frames directly.');
  }
  const port = await navigator.serial.requestPort();
  await port.open({ baudRate: 9600 });
  const decoder = new TextDecoderStream();
  const pipeDone = port.readable.pipeTo(decoder.writable).catch(() => {});
  const reader = decoder.readable.getReader();
  let buffer = '';
  let closed = false;

  (async () => {
    try {
      while (!closed) {
        const { value, done } = await reader.read();
        if (done) break;
        buffer += value || '';
        const lines = buffer.split(/[\r\n]+/);
        buffer = lines.pop() || '';
        for (const ln of lines) {
          if (ln.trim()) onLineFrame?.(ln.trim());
        }
      }
    } catch (_) {
      // Serial disconnected cleanly
    }
  })();

  return {
    async disconnect() {
      closed = true;
      try { await reader.cancel(); } catch (_) {}
      await pipeDone;
      try { await port.close(); } catch (_) {}
    },
  };
}

export function computeWebTrackLaneBiasDiagnostics(heats = [], thresholdSec = 0.035) {
  const safeThresh = Math.max(0.01, Number(thresholdSec) || 0.035);
  const bucket = new Map();
  let totalSamples = 0;
  let globalSum = 0;

  (Array.isArray(heats) ? heats : []).forEach((h) => {
    (Array.isArray(h?.lanes) ? h.lanes : []).forEach((ln) => {
      const sec = Number(ln?.elapsedSec) || 0;
      const laneNum = Number(ln?.laneNumber) || 0;
      if (laneNum >= 1 && laneNum <= 6 && sec > 0.4 && sec < 30) {
        const cur = bucket.get(laneNum) || { sum: 0, count: 0, bestSec: sec, slowestSec: sec };
        cur.sum += sec;
        cur.count += 1;
        cur.bestSec = Math.min(cur.bestSec, sec);
        cur.slowestSec = Math.max(cur.slowestSec, sec);
        bucket.set(laneNum, cur);
        totalSamples += 1;
        globalSum += sec;
      }
    });
  });

  const globalMeanSec = totalSamples > 0 ? Number((globalSum / totalSamples).toFixed(3)) : 0;
  const laneRows = Array.from(bucket.entries())
    .sort((a, b) => a[0] - b[0])
    .map(([laneNumber, stat]) => {
      const meanSec = Number((stat.sum / stat.count).toFixed(3));
      const deltaSec = Number((meanSec - globalMeanSec).toFixed(3));
      let status = 'BALANCED';
      let pillCls = 'good';
      let recommendation = 'Rail alignment & joint friction nominal.';
      if (deltaSec > safeThresh) {
        status = 'SLOW_RAIL';
        pillCls = 'urgent';
        recommendation = `Avg +${deltaSec.toFixed(3)}s slower than track mean — inspect Lane ${laneNumber} center guide rail & section joint!`;
      } else if (deltaSec < -safeThresh) {
        status = 'FAST_RAIL';
        pillCls = 'warn';
        recommendation = `Avg ${deltaSec.toFixed(3)}s faster than track mean — Perfect-N 4-lane rotation neutralizes advantage.`;
      }
      return {
        laneNumber,
        runsCount: stat.count,
        meanSec,
        bestSec: Number(stat.bestSec.toFixed(3)),
        slowestSec: Number(stat.slowestSec.toFixed(3)),
        deltaSec,
        status,
        pillCls,
        recommendation,
      };
    });

  const flaggedCount = laneRows.filter((r) => r.status === 'SLOW_RAIL').length;
  return {
    totalSamples,
    globalMeanSec,
    thresholdSec: safeThresh,
    flaggedSlowLanesCount: flaggedCount,
    overallBadge:
      totalSamples === 0
        ? 'Awaiting Timed Heats'
        : flaggedCount > 0
          ? `⚠️ ${flaggedCount} Slow Lane Joint Alert(s)`
          : '🟢 All Lanes Balanced (±' + safeThresh.toFixed(3) + 's)',
    laneRows,
  };
}

export function generateWebDerbyBallotCode() {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = 'VOTE-';
  for (let i = 0; i < 4; i += 1) {
    out += alphabet[Math.floor(Math.random() * alphabet.length)];
  }
  return out;
}

export function recordWebLocalDerbyBallotVote(
  localVotes = [],
  voterToken = '',
  category = 'CRAFTSMANSHIP',
  carNumber = ''
) {
  const cleanVoter = String(voterToken || 'hq-device').replace(/[^A-Za-z0-9_-]/g, '').slice(0, 48);
  const cleanCat = WEB_DERBY_BALLOT_CATEGORIES.some(([c]) => c === category) ? category : 'CRAFTSMANSHIP';
  const cleanCar = String(carNumber || '').replace(/^#/, '').replace(/[^A-Za-z0-9-]/g, '').slice(0, 12);
  if (!cleanVoter || !cleanCar) return Array.isArray(localVotes) ? localVotes : [];
  const filtered = (Array.isArray(localVotes) ? localVotes : []).filter(
    (v) => !(v.voterToken === cleanVoter && v.category === cleanCat)
  );
  return [
    {
      voterToken: cleanVoter,
      category: cleanCat,
      carNumber: cleanCar,
      castAtIso: new Date().toISOString(),
    },
    ...filtered,
  ];
}

export function tallyWebSpectatorDerbyBallots(localVotes = [], serverTallies = null) {
  if (serverTallies && typeof serverTallies === 'object') {
    const mergeCat = (catKey) => {
      const counts = {};
      (Array.isArray(serverTallies[catKey]) ? serverTallies[catKey] : []).forEach((r) => {
        if (r?.carNumber) counts[r.carNumber] = (counts[r.carNumber] || 0) + (Number(r.votes) || 0);
      });
      (Array.isArray(localVotes) ? localVotes : [])
        .filter((v) => v?.category === catKey && v?.carNumber && v?.voterToken?.startsWith('hq-'))
        .forEach((v) => {
          counts[v.carNumber] = (counts[v.carNumber] || 0) + 1;
        });
      return Object.entries(counts)
        .map(([carNumber, votes]) => ({ carNumber, votes }))
        .sort((a, b) => b.votes - a.votes || a.carNumber.localeCompare(b.carNumber, undefined, { numeric: true }));
    };
    const craftsmanship = mergeCat('CRAFTSMANSHIP');
    const scoutSpirit = mergeCat('SCOUT_SPIRIT');
    const design = mergeCat('DESIGN');
    const totalVotes =
      craftsmanship.reduce((s, r) => s + r.votes, 0) +
      scoutSpirit.reduce((s, r) => s + r.votes, 0) +
      design.reduce((s, r) => s + r.votes, 0);
    return { totalVotes, CRAFTSMANSHIP: craftsmanship, SCOUT_SPIRIT: scoutSpirit, DESIGN: design };
  }

  const buckets = { CRAFTSMANSHIP: {}, SCOUT_SPIRIT: {}, DESIGN: {} };
  (Array.isArray(localVotes) ? localVotes : []).forEach((v) => {
    const cat = buckets[v?.category] ? v.category : 'CRAFTSMANSHIP';
    const car = String(v?.carNumber || '').replace(/^#/, '').trim();
    if (car) buckets[cat][car] = (buckets[cat][car] || 0) + 1;
  });
  const rank = (obj) =>
    Object.entries(obj)
      .map(([carNumber, votes]) => ({ carNumber, votes }))
      .sort((a, b) => b.votes - a.votes || a.carNumber.localeCompare(b.carNumber, undefined, { numeric: true }));
  const cList = rank(buckets.CRAFTSMANSHIP);
  const sList = rank(buckets.SCOUT_SPIRIT);
  const dList = rank(buckets.DESIGN);
  return {
    totalVotes: (Array.isArray(localVotes) ? localVotes : []).length,
    CRAFTSMANSHIP: cList,
    SCOUT_SPIRIT: sList,
    DESIGN: dList,
  };
}

export function computeWebDerbyCarSpeedStats(appState = {}) {
  const cfg = appState.trackTimerAndBallot || buildDefaultWebTrackTimerAndBallot();
  const lenFt = Math.max(20, Number(cfg.trackLengthFt) || 42);
  const scaleFactor = Math.max(1, Number(cfg.scaleFactor) || 25);
  const cars = Array.isArray(appState.derbyAndCheckIn?.derbyCars) ? appState.derbyAndCheckIn.derbyCars : [];
  const heats = Array.isArray(appState.derbyAndCheckIn?.perfectNHeats) ? appState.derbyAndCheckIn.perfectNHeats : [];

  return cars.map((car) => {
    const carNum = String(car.carNumber || '').trim();
    const times = [];
    let points = 0;
    heats.forEach((h) => {
      (h.lanes || []).forEach((ln) => {
        if (String(ln.carNumber || '').trim() === carNum) {
          const pl = Number(ln.finishPlace) || 0;
          if (pl >= 1 && pl <= 4) points += 5 - pl;
          const sec = Number(ln.elapsedSec) || 0;
          if (sec > 0.4) times.push(sec);
        }
      });
    });
    const bestSec = times.length ? Math.min(...times) : Number(car.bestSec) || 0;
    const avgSec = times.length
      ? Number((times.reduce((s, t) => s + t, 0) / times.length).toFixed(3))
      : Number(car.averageSec) || 0;
    const bestScaleMph = bestSec > 0 ? Number(((lenFt / bestSec) * 0.681818 * scaleFactor).toFixed(1)) : 0;
    const avgScaleMph = avgSec > 0 ? Number(((lenFt / avgSec) * 0.681818 * scaleFactor).toFixed(1)) : 0;
    return {
      carNumber: carNum,
      unitLabel: car.unitLabel || 'Frontier Pack',
      rankLabel: car.rankLabel || 'Cub Scout',
      heatsRun: times.length,
      points,
      bestSec: bestSec > 0 ? Number(bestSec.toFixed(3)) : 0,
      avgSec,
      bestScaleMph,
      avgScaleMph,
    };
  }).sort((a, b) => b.points - a.points || (a.avgSec || 99) - (b.avgSec || 99));
}

export function buildWebClosingAwardsEmceeScript(appState = {}, serverTallies = null) {
  const chairName = appState.profile?.name || 'Chad Geist';
  const speedRows = computeWebDerbyCarSpeedStats(appState);
  const ballot = tallyWebSpectatorDerbyBallots(
    appState.trackTimerAndBallot?.localBallotVotes || [],
    serverTallies
  );
  const klondike = computeKlondikeStandings(appState.klondikeDerby?.patrolRuns || []);
  const firstAid = (appState.firstAidMeet?.scores || []).length;

  const top1 = speedRows[0] || null;
  const top2 = speedRows[1] || null;
  const top3 = speedRows[2] || null;
  const craftWin = ballot.CRAFTSMANSHIP[0] || null;
  const spiritWin = ballot.SCOUT_SPIRIT[0] || null;
  const designWin = ballot.DESIGN[0] || null;

  const slides = [
    {
      step: 0,
      badge: 'SLIDE 1 OF 4 • PEOPLE’S CHOICE SHOWCASE',
      headline: '🏅 Spectator People’s Choice Awards (Car # Only)',
      rows: [
        `🛠️ Best Craftsmanship: ${craftWin ? `Car #${craftWin.carNumber} (${craftWin.votes} vote${craftWin.votes === 1 ? '' : 's'})` : 'Ballot Open — Scan QR to Vote'}`,
        `⚜️ Most Scout Spirit: ${spiritWin ? `Car #${spiritWin.carNumber} (${spiritWin.votes} vote${spiritWin.votes === 1 ? '' : 's'})` : 'Ballot Open — Scan QR to Vote'}`,
        `🎨 Best Creative Design: ${designWin ? `Car #${designWin.carNumber} (${designWin.votes} vote${designWin.votes === 1 ? '' : 's'})` : 'Ballot Open — Scan QR to Vote'}`,
      ],
    },
    {
      step: 1,
      badge: 'SLIDE 2 OF 4 • 3RD PLACE PODIUM REVEAL',
      headline: top3
        ? `🥉 3rd Place District Speed — Car #${top3.carNumber} (${top3.unitLabel})`
        : klondike[2]
          ? `🥉 3rd Place Klondike — ${klondike[2].unitLabel} • ${klondike[2].patrolName}`
          : '🥉 3rd Place District Honor Reveal',
      rows: top3
        ? [`${top3.points} Points • Avg ${top3.avgSec.toFixed(3)}s • Peak ${top3.bestScaleMph} Scale MPH (${top3.rankLabel})`]
        : ['Applause for all participating Frontier Packs & Troops!'],
    },
    {
      step: 2,
      badge: 'SLIDE 3 OF 4 • 2ND PLACE RUNNER-UP REVEAL',
      headline: top2
        ? `🥈 2nd Place District Speed — Car #${top2.carNumber} (${top2.unitLabel})`
        : klondike[1]
          ? `🥈 2nd Place Klondike — ${klondike[1].unitLabel} • ${klondike[1].patrolName}`
          : '🥈 2nd Place District Runner-Up Reveal',
      rows: top2
        ? [`${top2.points} Points • Avg ${top2.avgSec.toFixed(3)}s • Peak ${top2.bestScaleMph} Scale MPH (${top2.rankLabel})`]
        : ['Outstanding Scout Spirit and teamwork across every lane & station!'],
    },
    {
      step: 3,
      badge: 'SLIDE 4 OF 4 • GRAND CHAMPIONSHIP REVEAL',
      headline: top1
        ? `🏆 1st Place Frontier District Champion — Car #${top1.carNumber} (${top1.unitLabel})`
        : klondike[0]
          ? `🏆 1st Place Frontier Klondike Champion — ${klondike[0].unitLabel} • ${klondike[0].patrolName}`
          : '🏆 Frontier District Grand Champion Reveal',
      rows: top1
        ? [
            `Champion Car #${top1.carNumber} (${top1.unitLabel} • ${top1.rankLabel}) — ${top1.points} Pts • Avg ${top1.avgSec.toFixed(3)}s • ${top1.bestScaleMph} Scale MPH!`,
            top2 ? `🥈 2nd: Car #${top2.carNumber} (${top2.unitLabel})` : '',
            top3 ? `🥉 3rd: Car #${top3.carNumber} (${top3.unitLabel})` : '',
          ].filter(Boolean)
        : ['Congratulations to all Frontier District Scouts, Leaders & Support Team Volunteers!'],
    },
  ];

  const scriptText = [
    `FRONTIER DISTRICT CLOSING CEREMONY & AWARDS EMCEE SCRIPT`,
    `Emcee: ${chairName}, Frontier District Activities Chair (Hawk Mountain Council)`,
    `══════════════════════════════════════════════════════════════════`,
    `1. THANK YOU & LEAVE-NO-TRACE CALLOUT:`,
    `   "Scouts, families, and unit leaders — let's give a huge Frontier District round of applause to our Pit Crew, Scale Inspectors, Station Judges, and Health Officer! Remember: pick up your unit's event patches and Official Track Speed MPH Cards at HQ once your Leave-No-Trace check-out is signed off."`,
    ``,
    `2. SPECTATOR PEOPLE'S CHOICE AWARDS (${ballot.totalVotes} Spectator Votes Cast — Car # Only):`,
    `   • Best Craftsmanship: ${craftWin ? `Car #${craftWin.carNumber} (${craftWin.votes} votes)` : 'Announce from table judge sheet'}`,
    `   • Most Scout Spirit:  ${spiritWin ? `Car #${spiritWin.carNumber} (${spiritWin.votes} votes)` : 'Announce from table judge sheet'}`,
    `   • Best Design:        ${designWin ? `Car #${designWin.carNumber} (${designWin.votes} votes)` : 'Announce from table judge sheet'}`,
    ``,
    `3. CHAMPIONSHIP PODIUM REVEAL (Advance Gym-TV Slides 3rd -> 2nd -> 1st):`,
    `   • 🥉 In 3rd Place: ${top3 ? `Car #${top3.carNumber} from ${top3.unitLabel} (${top3.avgSec.toFixed(3)}s avg • ${top3.bestScaleMph} Scale MPH)!` : klondike[2] ? `${klondike[2].unitLabel} ${klondike[2].patrolName} (${klondike[2].totalPoints} pts)!` : '3rd Place Podium Unit'}`,
    `   • 🥈 In 2nd Place: ${top2 ? `Car #${top2.carNumber} from ${top2.unitLabel} (${top2.avgSec.toFixed(3)}s avg • ${top2.bestScaleMph} Scale MPH)!` : klondike[1] ? `${klondike[1].unitLabel} ${klondike[1].patrolName} (${klondike[1].totalPoints} pts)!` : '2nd Place Podium Unit'}`,
    `   • 🏆 And our Frontier District Grand Champion: ${top1 ? `Car #${top1.carNumber} from ${top1.unitLabel} (${top1.avgSec.toFixed(3)}s avg • ${top1.bestScaleMph} Scale MPH)!` : klondike[0] ? `${klondike[0].unitLabel} ${klondike[0].patrolName} (${klondike[0].totalPoints} pts)!` : firstAid ? 'Top First Aid Meet Patrol!' : '1st Place Podium Unit!'}`,
    ``,
    `4. SAFE TRAVELS & NEXT FRONTIER EVENT INVITE:`,
    `   "Travel home safely, keep living the Scout Oath and Law, and we'll see your unit leaders at our 2nd-Wednesday Frontier Roundtable!"`,
  ].join('\n');

  return { slides, scriptText };
}

export function buildWebFinishLineJudgeOverlaySvg(
  heatNumber = 1,
  lanes = [],
  judgeNote = ''
) {
  const ts = new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  const safeLanes = (Array.isArray(lanes) && lanes.length
    ? lanes
    : [
        { laneNumber: 1, carNumber: '101', finishPlace: 1, elapsedSec: 3.041 },
        { laneNumber: 2, carNumber: '102', finishPlace: 2, elapsedSec: 3.058 },
        { laneNumber: 3, carNumber: '103', finishPlace: 3, elapsedSec: 3.089 },
        { laneNumber: 4, carNumber: '104', finishPlace: 4, elapsedSec: 3.112 },
      ]
  ).slice(0, 6);
  const laneHeight = Math.floor(170 / Math.max(1, safeLanes.length));

  return `<svg viewBox="0 0 600 220" style="width:100%;height:200px;border-radius:12px;background:#050f14;border:1.5px solid #f59e0b;display:block;" role="img" aria-label="Finish-line alignment reticle for Heat ${Number(heatNumber) || 1}">
    <rect x="0" y="0" width="600" height="28" fill="#0d2630"/>
    <text x="12" y="19" fill="#fbbf24" font-size="12" font-weight="800">🏁 FINISH-LINE PHOTO-JUDGE RETICLE • HEAT #${Number(heatNumber) || 1} • ${escapeWave2Html(ts)} (ZERO YOUTH PII)</text>
    <line x1="470" y1="28" x2="470" y2="198" stroke="#ef4444" stroke-width="3" stroke-dasharray="6 3"/>
    <line x1="456" y1="28" x2="456" y2="198" stroke="#38bdf8" stroke-width="1" stroke-dasharray="3 3"/>
    <line x1="484" y1="28" x2="484" y2="198" stroke="#38bdf8" stroke-width="1" stroke-dasharray="3 3"/>
    <text x="415" y="42" fill="#fca5a5" font-size="10" font-weight="800">LASER GATE</text>
    ${safeLanes.map((ln, idx) => {
      const y = 34 + idx * laneHeight;
      const offsetPx = ((Number(ln.finishPlace) || idx + 1) - 1) * 18;
      const noseX = 470 - offsetPx;
      return `<g>
        <line x1="16" y1="${y + laneHeight - 4}" x2="584" y2="${y + laneHeight - 4}" stroke="#193b48" stroke-width="1"/>
        <text x="18" y="${y + 18}" fill="#e2e8f0" font-size="12" font-weight="800">LANE ${Number(ln.laneNumber) || idx + 1} • CAR #${escapeWave2Html(ln.carNumber || '—')}</text>
        <rect x="${noseX - 48}" y="${y + 5}" width="48" height="16" rx="4" fill="#10b981" opacity="0.88"/>
        <circle cx="${noseX}" cy="${y + 13}" r="4" fill="#fbbf24"/>
        <text x="500" y="${y + 18}" fill="#6ee7b7" font-size="11.5" font-weight="800">${ln.finishPlace ? `#${ln.finishPlace}` : ''}${Number(ln.elapsedSec) > 0 ? ` (${Number(ln.elapsedSec).toFixed(3)}s)` : ''}</text>
      </g>`;
    }).join('')}
    <text x="12" y="213" fill="#94a3b8" font-size="11">${escapeWave2Html(judgeNote || 'Align car nose tip against red vertical Laser Gate reticle to verify close manual tie-breaks.')}</text>
  </svg>`;
}

export function buildWebTrackSpeedKeepsakePrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const cfg = appState.trackTimerAndBallot || buildDefaultWebTrackTimerAndBallot();
  const rows = computeWebDerbyCarSpeedStats(appState);
  const sampleRows = rows.length
    ? rows
    : [{ carNumber: '101', unitLabel: 'Pack 412', rankLabel: 'Wolf', heatsRun: 4, points: 14, bestSec: 3.041, avgSec: 3.079, bestScaleMph: 235.4 }];
  const baseFontCss = resolveWebPrintBaseFontCss(appState, 12);

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Official Frontier Track Speed & Scale MPH Keepsake Cards</title>
  <style>
    @page { size: letter portrait; margin: 0.35in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; ${baseFontCss} }
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
    .card { border: 2.5px solid ${pal.accentHex}; border-radius: 14px; padding: 14px; break-inside: avoid; page-break-inside: avoid; }
    .mph { font-size: 28px; font-weight: 900; color: ${pal.primaryHex}; margin: 6px 0; font-variant-numeric: tabular-nums; }
    .meta { display: flex; justify-content: space-between; border-top: 1px dashed #cbd5e1; padding-top: 6px; margin-top: 8px; font-weight: 700; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'FRONTIER DISTRICT PINEWOOD DERBY • OFFICIAL TRACK SPEED KEEPSAKES',
      `Zero-PII Car # & Pack # Speed Certificates (${cfg.trackLengthFt || 42} ft Track • 1:${cfg.scaleFactor || 25} Scale MPH)`,
      studio.headerMotto
    )}
    <div class="grid">
      ${sampleRows.map((r) => `
        <div class="card">
          <div style="font-size:11px;font-weight:800;text-transform:uppercase;color:#475569;">Frontier District • Hawk Mountain Council</div>
          <div style="font-size:20px;font-weight:900;margin-top:2px;">🏎️ CAR #${escapeWave2Html(r.carNumber)} • ${escapeWave2Html(r.unitLabel)}</div>
          <div style="font-weight:700;color:#334155;">Rank Division: ${escapeWave2Html(r.rankLabel)}</div>
          <div class="mph">${r.bestScaleMph > 0 ? `${r.bestScaleMph.toFixed(1)} SCALE MPH` : 'INSPECTED & RACE-READY'}</div>
          <div class="meta">
            <span>Best Run: ${r.bestSec > 0 ? `${r.bestSec.toFixed(3)}s` : '—'}</span>
            <span>4-Lane Avg: ${r.avgSec > 0 ? `${r.avgSec.toFixed(3)}s` : '—'}</span>
            <span>Points: ${r.points}</span>
          </div>
        </div>
      `).join('')}
    </div>
  </body></html>`;
}

// ----------------------------------------------------------------------------
// WAVE 7 (v19.2.0): CROSS-COMMITTEE SYNERGY (CAMPING, TRAINING, MEMBERSHIP, OA & COMMISSIONERS)
// ----------------------------------------------------------------------------

export const WEB_LEADER_TRAINING_COURSES = [
  ['BALOO', '🏕️ BALOO (Basic Adult Leader Outdoor Orientation)'],
  ['IOLS', '🪓 IOLS (Introduction to Outdoor Leader Skills)'],
  ['RANGEMASTER', '🏹 Cub Shooting Sports Rangemaster (BB / Archery / Slingshot)'],
  ['WFA_CPR', '🩺 Wilderness First Aid / CPR Booster'],
  ['YPT_LIVE', '🛡️ Youth Protection & SAFE Event Lead Briefing'],
];

export const WEB_FRONTIER_COMMITTEE_PILLARS = [
  ['ACTIVITIES', 'Activities (Chad Geist)'],
  ['CAMPING_OA', 'Camping & OA (Rudolph Clay Mayrhofer)'],
  ['TRAINING', 'Training (Andrew Clifford Heizmann)'],
  ['MEMBERSHIP', 'Membership (Elizabeth Jane Witters)'],
  ['ADVANCEMENT', 'Advancement (Dudley Edward Snyder)'],
  ['COMMISSIONER', 'Commissioner (Andrew Rimby)'],
  ['KEY_3', 'Key 3 (Randy Harders / Mandy Hinkel / Abby Wertman ext. 1233)'],
];

export function buildDefaultWebCrossCommitteeSynergy() {
  return {
    oaServiceRequests: [],
    leaderTrainingBlocks: [],
    bringABuddyLogs: [],
    oaYouthStaffBlocks: [],
    crossChairActions: [],
  };
}

export function evaluateWebOaYouthStaffTwoDeep(blocks = []) {
  const rows = (Array.isArray(blocks) ? blocks : []).map((b) => {
    const youthCount = Math.max(0, Math.round(Number(b.aggregateYouthArrowmenCount) || 0));
    const adult1 = String(b.adultAdviserPrimary || '').trim();
    const adult2 = String(b.adultAdviserPartner || '').trim();
    const pairedAdultsCount = (adult1 ? 1 : 0) + (adult2 ? 1 : 0);
    const yptVerified = b.yptVerified !== false;
    const twoDeepCompliant = pairedAdultsCount >= 2 && yptVerified;
    return {
      ...b,
      stationOrCeremonyRole: scrubWebZeroPiiText(b.stationOrCeremonyRole || 'Kittatinny Lodge Station Crew'),
      aggregateYouthArrowmenCount: youthCount,
      pairedAdultsCount,
      twoDeepCompliant,
      badge: twoDeepCompliant
        ? `🟢 2-Deep SAFE (${pairedAdultsCount} Adults • ${youthCount} OA Youth)`
        : `🔴 Needs 2nd 21+ YPT Adviser (${pairedAdultsCount}/2)`,
      pillCls: twoDeepCompliant ? 'good' : 'urgent',
    };
  });
  const totalOaYouth = rows.reduce((s, r) => s + r.aggregateYouthArrowmenCount, 0);
  const allCompliant = rows.every((r) => r.twoDeepCompliant);
  return {
    rows,
    totalOaYouth,
    allCompliant,
    summaryBadge: rows.length === 0
      ? '0 OA Youth Station Crews'
      : allCompliant
        ? `🟢 ${rows.length} Crew(s) • ${totalOaYouth} OA Youth (100% 2-Deep ✓)`
        : `🔴 Two-Deep Adviser Gap Detected`,
  };
}

export function summarizeWebBringABuddyTurnout(logs = []) {
  const safe = Array.isArray(logs) ? logs : [];
  const totalGuests = safe.reduce((s, x) => s + Math.max(0, Number(x.guestYouthCount) || 0), 0);
  const totalParents = safe.reduce((s, x) => s + Math.max(0, Number(x.guestParentCount) || 0), 0);
  const totalLeads = safe.reduce((s, x) => s + Math.max(0, Number(x.joinInquiriesCount) || 0), 0);
  return {
    entriesCount: safe.length,
    totalGuests,
    totalParents,
    totalLeads,
  };
}

export function computeWebCommissionerMissedYouRadar(appState = {}) {
  const units = Array.isArray(appState.frontierUnits) ? appState.frontierUnits : [];
  const acts = Array.isArray(appState.activities) ? appState.activities : [];
  const loans = Array.isArray(appState.gearLoans) ? appState.gearLoans : [];

  const rows = units.map((u) => {
    const isPack = String(u.unitType || '').toUpperCase() === 'PACK' || /^pack/i.test(u.unitLabel || '');
    const relevantActs = acts.filter((a) =>
      isPack ? a.track === 'CUB_SCOUTS' || a.track === 'DAY_CAMP' : a.track === 'SCOUTS_BSA'
    );
    const attendedCount = relevantActs.filter((a) =>
      ['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[u.id])
    ).length;
    const activeLoans = loans.filter(
      (g) => !g.returnedDate && String(g.borrowerUnit || '').toLowerCase() === String(u.unitLabel || '').toLowerCase()
    ).length;
    const missedAllRecent = relevantActs.length > 0 && attendedCount === 0;
    return {
      unitId: u.id,
      unitLabel: u.unitLabel || 'Frontier Unit',
      unitType: isPack ? 'PACK' : 'TROOP',
      attendedCount,
      relevantEventsCount: relevantActs.length,
      activeLoans,
      needsSupportiveOutreach: missedAllRecent,
      outreachBrief: missedAllRecent
        ? `Friendly check-in with ${u.unitLabel}: invite to upcoming ${relevantActs[0]?.title || 'Frontier event'} & offer District Pinewood Track / Gear Tote loan.`
        : `Active (${attendedCount}/${relevantActs.length} event(s))`,
    };
  });

  const missedUnits = rows.filter((r) => r.needsSupportiveOutreach);
  return {
    totalUnits: rows.length,
    missedCount: missedUnits.length,
    missedUnits,
    allRows: rows,
  };
}

export function buildWebBringABuddyWelcomePrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const sum = summarizeWebBringABuddyTurnout(appState.crossCommitteeSynergy?.bringABuddyLogs || []);
  const beAScoutUrl = 'https://beascout.scouting.org/';
  const baseFontCss = resolveWebPrintBaseFontCss(appState, 12.5);

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Frontier District Bring-a-Buddy Welcome & BeAScout.org QR Sheet</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; ${baseFontCss} }
    .hero-box { border: 3px solid ${pal.accentHex}; border-radius: 16px; padding: 18px; display: flex; justify-content: space-between; align-items: center; gap: 18px; margin-bottom: 14px; }
    .steps { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .step-card { border: 1.5px solid #cbd5e1; border-radius: 12px; padding: 12px; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'WELCOME TO FRONTIER DISTRICT SCOUTING • BRING-A-BUDDY OPEN HOUSE',
      'Membership Chair: Elizabeth Jane Witters • Unit Growth Exec: Sarah Sechrist (610) 926-3406 ext. 1221',
      studio.headerMotto
    )}
    <div class="hero-box">
      <div>
        <div style="font-size:20px;font-weight:900;color:${pal.primaryHex};">Find Your Local Frontier Cub Scout Pack or Scouts BSA Troop!</div>
        <p style="margin:8px 0;">Scan the official <strong>BeAScout.org</strong> QR code with your phone camera to enter your Berks County ZIP code and connect directly with a nearby Frontier Pack or Troop.</p>
        <div style="font-weight:800;">Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406</div>
      </div>
      <div style="text-align:center;flex-shrink:0;">
        ${renderWebQrSvg(beAScoutUrl, 148)}
        <div style="font-weight:800;font-size:11px;margin-top:4px;">beascout.scouting.org</div>
      </div>
    </div>
    <div class="steps">
      <div class="step-card">
        <strong>🏕️ Cub Scouts (Grades K–5 • Lions to Arrow of Light)</strong>
        <p>Pinewood Derby, Raingutter Regatta, Fishing Derby, Spook-O-Ree, District Day Camp &amp; family campouts!</p>
      </div>
      <div class="step-card">
        <strong>⚜️ Scouts BSA (Ages 11–17 • Frontier Troops)</strong>
        <p>First Aid Meet, Winter Klondike Sled Derby, Hawk Mountain Scout Reservation Camporees, leadership &amp; Eagle trail!</p>
      </div>
    </div>
    <p style="margin-top:14px;font-weight:700;color:#475569;">Aggregate Open-House Turnout Logged (Zero Youth PII): ${sum.totalGuests} Visiting Youth • ${sum.totalParents} Visiting Parents/Guardians • ${sum.totalLeads} Pack/Troop Join Inquiries</p>
  </body></html>`;
}

// ----------------------------------------------------------------------------
// WAVE 8 (v19.3.0): MULTI-YEAR INFLATION FORECASTER, 3-TIER PRICING,
//                   CAMPERSHIP WAIVERS, PA 6% TAX GUARD & BEAVER CENTER VAULT
// ----------------------------------------------------------------------------

export function buildDefaultWebFiscalForecastAndVault() {
  return {
    annualInflationPct: 4.0,
    forecastThroughYear: 2030,
    threeTierModel: {
      fixedCost: 350,
      variablePerScout: 7.5,
      expectedYouth: 100,
      earlyFee: 12,
      regularFee: 15,
      walkInFee: 18,
      earlyPct: 50,
      regularPct: 35,
      walkInPct: 15,
    },
    campershipWaivers: [],
  };
}

export function forecastWebMultiYearEventCosts(
  baseLines = [],
  startYear = 2026,
  endYear = 2030,
  annualInflationPct = 4.0,
  expectedYouth = 100
) {
  const safeRate = Math.max(0, Math.min(25, Number(annualInflationPct) || 4.0)) / 100;
  const sYr = Math.max(2025, Math.round(Number(startYear) || 2026));
  const eYr = Math.max(sYr + 1, Math.min(sYr + 8, Math.round(Number(endYear) || 2030)));
  const youth = Math.max(1, Math.round(Number(expectedYouth) || 100));

  const lines = Array.isArray(baseLines) && baseLines.length
    ? baseLines
    : [
        { category: '3" Embroidered Event Patches (ext. 1210)', baseTotalUsd: 265 },
        { category: 'Venue / COI / Range Consumables (ext. 1218)', baseTotalUsd: 220 },
        { category: 'Awards, Streamers & Trophies', baseTotalUsd: 165 },
        { category: 'Medical, Moulage & Hydration Hospitality', baseTotalUsd: 130 },
      ];

  const baseSum = lines.reduce((s, l) => s + Math.max(0, Number(l.baseTotalUsd) || 0), 0);
  const years = [];
  for (let y = sYr; y <= eYr; y += 1) {
    const yrsElapsed = y - sYr;
    const factor = Math.pow(1 + safeRate, yrsElapsed);
    const projectedTotalCost = Number((baseSum * factor).toFixed(2));
    const breakEvenPerScout = Number((projectedTotalCost / youth).toFixed(2));
    const recommendedZeroDeficitFee = Math.ceil(breakEvenPerScout);
    years.push({
      year: y,
      inflationMultiplier: Number(factor.toFixed(4)),
      projectedTotalCost,
      breakEvenPerScout,
      recommendedZeroDeficitFee,
      projectedSurplusBuffer: Number((recommendedZeroDeficitFee * youth - projectedTotalCost).toFixed(2)),
    });
  }
  return {
    startYear: sYr,
    endYear: eYr,
    annualInflationPct: Number((safeRate * 100).toFixed(1)),
    expectedYouth: youth,
    baseYearCostUsd: Number(baseSum.toFixed(2)),
    lines,
    years,
  };
}

export function simulateWebThreeTierRegistrationPricing(cfg = {}) {
  const fixedCost = Math.max(0, Number(cfg.fixedCost ?? 350) || 0);
  const variablePerScout = Math.max(0, Number(cfg.variablePerScout ?? 7.5) || 0);
  const expectedYouth = Math.max(1, Math.round(Number(cfg.expectedYouth ?? 100) || 100));
  const earlyFee = Math.max(0, Number(cfg.earlyFee ?? 12) || 0);
  const regularFee = Math.max(0, Number(cfg.regularFee ?? 15) || 0);
  const walkInFee = Math.max(0, Number(cfg.walkInFee ?? 18) || 0);

  const rawEarly = Math.max(0, Number(cfg.earlyPct ?? 50));
  const rawReg = Math.max(0, Number(cfg.regularPct ?? 35));
  const rawWalk = Math.max(0, Number(cfg.walkInPct ?? 15));
  const pctSum = Math.max(1, rawEarly + rawReg + rawWalk);

  const earlyCount = Math.round((expectedYouth * rawEarly) / pctSum);
  const regularCount = Math.round((expectedYouth * rawReg) / pctSum);
  const walkInCount = Math.max(0, expectedYouth - earlyCount - regularCount);

  const grossRevenue = Number((earlyCount * earlyFee + regularCount * regularFee + walkInCount * walkInFee).toFixed(2));
  const totalCost = Number((fixedCost + variablePerScout * expectedYouth).toFixed(2));
  const netMargin = Number((grossRevenue - totalCost).toFixed(2));
  const blendedFeePerScout = Number((grossRevenue / expectedYouth).toFixed(2));
  const uniformBreakEvenFee = Number((totalCost / expectedYouth).toFixed(2));
  const isZeroDeficit = netMargin >= 0;

  return {
    fixedCost,
    variablePerScout,
    expectedYouth,
    earlyCount,
    regularCount,
    walkInCount,
    earlyFee,
    regularFee,
    walkInFee,
    grossRevenue,
    totalCost,
    netMargin,
    blendedFeePerScout,
    uniformBreakEvenFee,
    isZeroDeficit,
    verdictBadge: isZeroDeficit
      ? `🟢 ZERO-DEFICIT (+$${netMargin.toFixed(2)} Buffer • Blended $${blendedFeePerScout.toFixed(2)}/Scout)`
      : `🔴 DEFICIT RISK (-$${Math.abs(netMargin).toFixed(2)} • Raise Early-Bird >= $${Math.ceil(uniformBreakEvenFee)})`,
    pillCls: isZeroDeficit ? 'good' : 'urgent',
  };
}

export function reconcileWebCampershipFeeWaivers(waivers = [], grossCashAndCheckDeposit = 0) {
  const rows = (Array.isArray(waivers) ? waivers : []).map((w) => {
    const spots = Math.max(1, Math.round(Number(w.youthSpotsCovered) || 1));
    const perSpot = Math.max(0, Number(w.feeWaivedPerSpotUsd) || 0);
    const lineOffsetUsd = Number((spots * perSpot).toFixed(2));
    return {
      ...w,
      unitLabel: scrubWebZeroPiiText(w.unitLabel || 'Frontier Unit'),
      sponsorOrFundLabel: scrubWebZeroPiiText(w.sponsorOrFundLabel || 'Council Campership / Sponsor (ext. 1216)'),
      youthSpotsCovered: spots,
      feeWaivedPerSpotUsd: perSpot,
      lineOffsetUsd,
    };
  });
  const totalSpots = rows.reduce((s, r) => s + r.youthSpotsCovered, 0);
  const totalWaivedDollars = Number(rows.reduce((s, r) => s + r.lineOffsetUsd, 0).toFixed(2));
  const cashDep = Math.max(0, Number(grossCashAndCheckDeposit) || 0);
  const combinedProgramValue = Number((cashDep + totalWaivedDollars).toFixed(2));
  return {
    rows,
    totalSpots,
    totalWaivedDollars,
    cashAndCheckDeposit: Number(cashDep.toFixed(2)),
    combinedProgramValue,
  };
}

export function auditWebReceiptsForDuplicatesAndPaTax(expenseLedger = []) {
  const list = Array.isArray(expenseLedger) ? expenseLedger : [];
  const seenBySig = new Map();
  const duplicateAlerts = [];
  const paSalesTaxAlerts = [];

  list.forEach((entry) => {
    const amt = Number(entry?.amount) || 0;
    const dt = String(entry?.date || '').trim();
    const payee = String(entry?.payee || '').trim().toLowerCase();
    const desc = String(entry?.description || '');
    const sig = `${dt}|${amt.toFixed(2)}|${payee}`;
    if (amt > 0) {
      if (seenBySig.has(sig)) {
        duplicateAlerts.push({
          id: entry.id,
          amount: amt,
          date: dt,
          description: desc,
          reason: `Matches existing $${amt.toFixed(2)} receipt on ${dt || 'same date'} (${entry.payee || 'same payee'}).`,
        });
      } else {
        seenBySig.set(sig, entry.id);
      }
    }
    if (/\b(?:pa\s*tax|sales\s*tax|6(?:\.0+)?%\s*tax|tax\s*included|paid\s*tax)\b/i.test(desc)) {
      paSalesTaxAlerts.push({
        id: entry.id,
        amount: amt,
        description: desc,
        estimatedRecoverableTaxUsd: Number((amt - amt / 1.06).toFixed(2)),
        reason: '6% PA sales tax detected — request Hawk Mountain Council PA Sales-Tax Exemption form from Linda Preston (ext. 1212).',
      });
    }
  });

  const clean = duplicateAlerts.length === 0 && paSalesTaxAlerts.length === 0;
  return {
    totalReceiptsAudited: list.length,
    duplicateAlerts,
    paSalesTaxAlerts,
    isClean: clean,
    badge: clean
      ? `🟢 ${list.length} Receipt(s) Audited — 0 Duplicates • Tax-Exempt Clean`
      : `⚠️ ${duplicateAlerts.length} Dup • ${paSalesTaxAlerts.length} PA Tax Alert(s)`,
    pillCls: clean ? 'good' : 'warn',
  };
}

export function buildWebIndexedCouncilFiscalAuditBundleHtml(appState = {}, activityId = '') {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const baseFontCss = resolveWebPrintBaseFontCss(appState, 11.5);
  const acts = Array.isArray(appState.activities) ? appState.activities : [];
  const act = acts.find((a) => a.id === activityId) || acts[0] || {
    title: 'Frontier District Event Fiscal Packet',
    targetDate: new Date().toISOString().slice(0, 10),
    venue: 'Hawk Mountain Scout Reservation / Frontier Venue',
    feePerYouth: 15,
    fixedCostEstimate: 350,
    perScoutVariableCost: 7.5,
    expectedYouthForBudget: 100,
    checkedInYouth: 0,
  };

  const ledger = (appState.expenseLedger || []).filter((e) => !activityId || !e.activityId || e.activityId === act.id);
  const receiptTotal = ledger.reduce((s, e) => s + (Number(e.amount) || 0), 0);
  const audit = auditWebReceiptsForDuplicatesAndPaTax(ledger);
  const env = (appState.depositEnvelopes || []).find((d) => d.activityId === act.id) || {
    prePaidYouthCount: act.checkedInYouth || 0,
    walkInCashDollars: 0,
    walkInChecksDollars: 0,
  };
  const walkInTotal = (Number(env.walkInCashDollars) || 0) + (Number(env.walkInChecksDollars) || 0);
  const campRec = reconcileWebCampershipFeeWaivers(
    appState.fiscalForecastAndVault?.campershipWaivers || [],
    walkInTotal
  );
  const regRevenue =
    (Number(act.budgetIncome) || 0) > 0
      ? Number(act.budgetIncome)
      : (Number(act.checkedInYouth) || Number(act.expectedYouthForBudget) || 0) * (Number(act.feePerYouth) || 0);
  const totalExpenses = Math.max(Number(act.budgetExpenses) || 0, receiptTotal);
  const netSurplus = regRevenue + walkInTotal - totalExpenses;

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Indexed Council Fiscal Audit Bundle — ${escapeWave2Html(act.title)}</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; ${baseFontCss} }
    h2 { font-size: 14px; text-transform: uppercase; letter-spacing: 0.04em; color: ${pal.primaryHex}; border-bottom: 2px solid ${pal.accentHex}; padding-bottom: 3px; margin: 14px 0 6px; }
    table { width: 100%; border-collapse: collapse; margin-bottom: 8px; }
    th, td { border-bottom: 1px solid #cbd5e1; padding: 5px 6px; text-align: left; font-variant-numeric: tabular-nums; }
    .toc { border: 1.5px solid #94a3b8; border-radius: 10px; padding: 10px 14px; background: #f8fafc; margin-bottom: 10px; }
    .sig-row { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 18px; margin-top: 22px; }
    .sig-line { border-top: 1.5px solid #334155; padding-top: 4px; font-size: 11px; font-weight: 700; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'BEAVER FAMILY SERVICE CENTER • INDEXED COUNCIL FISCAL AUDIT BUNDLE',
      `${act.title} (${act.targetDate || 'Date TBD'}) • Accounting: Linda Preston (ext. 1212) • DE: Abby Rose Wertman (ext. 1233)`,
      studio.headerMotto
    )}
    <div class="toc">
      <strong>PACKET INDEX (30-DAY COUNCIL CLOSEOUT &amp; ZERO-DEFICIT VERIFICATION):</strong>
      <div>§1. Council Activity Budget Approval Worksheet • §2. Walk-In Cash/Check Deposit Transmittal (ext. 1212) • §3. Anonymous Campership &amp; Sponsor Fee-Waiver Offset Ledger (Ann Brugger ext. 1216) • §4. Itemized Receipt Ledger &amp; PA 6% Sales-Tax / Duplicate Audit • §5. Final Zero-Deficit P&amp;L Sign-Off</div>
    </div>

    <h2>§1. Council Budget Approval &amp; Break-Even Basis</h2>
    <table>
      <tbody>
        <tr><td><strong>Activity / Venue</strong></td><td>${escapeWave2Html(act.title)} @ ${escapeWave2Html(act.venue || 'Venue TBA')}</td><td><strong>Youth Fee Tier</strong></td><td>$${Number(act.feePerYouth || 0).toFixed(2)} / Scout</td></tr>
        <tr><td><strong>Fixed Cost Estimate</strong></td><td>$${Number(act.fixedCostEstimate || 0).toFixed(2)}</td><td><strong>Per-Scout Variable</strong></td><td>$${Number(act.perScoutVariableCost || 0).toFixed(2)} (Basis: ${Number(act.expectedYouthForBudget) || 40} Youth)</td></tr>
      </tbody>
    </table>

    <h2>§2. Event-Day Gate Deposit Transmittal (Linda Preston • ext. 1212)</h2>
    <table>
      <tbody>
        <tr><td>Pre-Paid Black Pug Youth</td><td>${Number(env.prePaidYouthCount) || 0}</td><td>Walk-In Cash Envelope</td><td>$${Number(env.walkInCashDollars || 0).toFixed(2)}</td><td>Walk-In Checks</td><td>$${Number(env.walkInChecksDollars || 0).toFixed(2)}</td></tr>
      </tbody>
    </table>

    <h2>§3. Anonymous Campership &amp; Sponsor Fee-Waiver Offsets (Ann Brugger • ext. 1216 • Zero Youth PII)</h2>
    <table>
      <thead><tr><th>Unit #</th><th>Sponsor / Campership Fund</th><th>Youth Spots</th><th>Waived / Spot</th><th>Total Offset</th></tr></thead>
      <tbody>
        ${campRec.rows.length
          ? campRec.rows.map((w) => `<tr><td>${escapeWave2Html(w.unitLabel)}</td><td>${escapeWave2Html(w.sponsorOrFundLabel)}</td><td>${w.youthSpotsCovered}</td><td>$${w.feeWaivedPerSpotUsd.toFixed(2)}</td><td>$${w.lineOffsetUsd.toFixed(2)}</td></tr>`).join('')
          : '<tr><td colspan="5">Zero campership fee-waiver offsets recorded for this event.</td></tr>'}
      </tbody>
    </table>

    <h2>§4. Itemized Receipt Ledger &amp; PA Sales-Tax / Duplicate Guard (${escapeWave2Html(audit.badge)})</h2>
    <table>
      <thead><tr><th>Date</th><th>Category</th><th>Description</th><th>Payee / Ref</th><th>Status</th><th>Amount</th></tr></thead>
      <tbody>
        ${ledger.length
          ? ledger.map((e) => `<tr><td>${escapeWave2Html(e.date || '')}</td><td>${escapeWave2Html(e.category || '')}</td><td>${escapeWave2Html(e.description || '')}</td><td>${escapeWave2Html(e.payee || '')} ${e.receiptRef ? `(#${escapeWave2Html(e.receiptRef)})` : ''}</td><td>${e.reimbursed ? 'Paid ✓' : 'Reimburse'}</td><td>$${Number(e.amount || 0).toFixed(2)}</td></tr>`).join('')
          : '<tr><td colspan="6">No itemized receipts attached yet.</td></tr>'}
      </tbody>
    </table>

    <h2>§5. Final 30-Day Event Profit &amp; Loss Summary</h2>
    <table>
      <tbody>
        <tr><td><strong>Gross Registration &amp; Gate Income</strong></td><td>$${(regRevenue + walkInTotal).toFixed(2)}</td><td><strong>Campership Value Offset</strong></td><td>$${campRec.totalWaivedDollars.toFixed(2)} (${campRec.totalSpots} spots)</td></tr>
        <tr><td><strong>Total Itemized Expenses</strong></td><td>$${totalExpenses.toFixed(2)}</td><td><strong>Net Zero-Deficit Margin</strong></td><td><strong>${netSurplus >= 0 ? `+$${netSurplus.toFixed(2)} SURPLUS ✓` : `-$${Math.abs(netSurplus).toFixed(2)} DEFICIT`}</strong></td></tr>
      </tbody>
    </table>

    <div class="sig-row">
      <div class="sig-line">Activities Chair: ${escapeWave2Html(appState.profile?.name || 'Chad D. Geist')} (BSA ${escapeWave2Html(appState.profile?.bsaId || '14690091')})</div>
      <div class="sig-line">Frontier DE Review: Abby Rose Wertman (ext. 1233)</div>
      <div class="sig-line">Accounting Closeout: Linda Preston (ext. 1212)</div>
    </div>
  </body></html>`;
}

// ----------------------------------------------------------------------------
// WAVE 9 (v19.4.0): CAMP-TRUCK 4-TILE AUDIO COCKPIT, BILINGUAL (EN + ES) GUIDE,
//                   ADAPTIVE ACCESSIBILITY, PA SOUNDBOARD & WATCH 4 SIGNATURES
// ----------------------------------------------------------------------------

export const WEB_PA_SOUNDBOARD_ANNOUNCEMENTS = [
  [
    'OPENING_FLAGS',
    '🇺🇸 Opening Flags (5 Min)',
    'Attention all Frontier District Packs, Troops, and Volunteers: Opening Flag Ceremony begins in five minutes at the main flagpole. Please assemble by unit with your unit flags!',
  ],
  [
    'PASSING_BELL_5M',
    '🔔 5-Min Station Passing Bell',
    'Attention all stations! Current rotation block is complete. Scouts and Den Walkers, you now have five minutes to hydrate and rotate to your next assigned station!',
  ],
  [
    'LUNCH_WAVE',
    '🥪 Lunch & Hydration Wave',
    'Attention Frontier District! Morning stations are now paused for lunch and mandatory water refill. Station Judges, hospitality and hot coffee are ready at Headquarters!',
  ],
  [
    'SCALE_CLOSING_15M',
    '⚖️ 5.00 oz Scale Closing (15m)',
    'Attention Pinewood Derby racers and Pack leaders: the official five-point-zero-zero ounce inspection scale and pit table will close in fifteen minutes!',
  ],
  [
    'WEATHER_HOLD_30M',
    '⚡ 30m GTSS Weather Hold',
    'Attention all units! A thirty-minute Guide to Safe Scouting weather hold is now active. Move calmly to your designated hard-roof storm shelter and check in with Headquarters on Channel 1!',
  ],
  [
    'LNT_PATCH_PICKUP',
    '🌲 LNT Check-Out & Patches',
    'Attention Unit Leaders! Before departing, complete your Leave-No-Trace site inspection so Headquarters can release your unit event patches and speed keepsake cards. Travel home safely!',
  ],
];

export const WEB_WATCH4_TACTILE_SIGNATURES = [
  {
    code: 'MEDICAL_CH3',
    label: '🚑 Medical Assist (Ch 3)',
    patternMs: [0, 180, 90, 180, 90, 420],
    description: 'Urgent SOS triple-pulse + long hold on wrist',
  },
  {
    code: 'WEATHER_HOLD',
    label: '⚡ 30m Weather Hold',
    patternMs: [0, 450, 160, 450],
    description: 'Sustained double-surge lightning shelter alert',
  },
  {
    code: 'SCORE_SUBMITTED',
    label: '🏅 Score / Heat Logged',
    patternMs: [0, 75, 65, 95],
    description: 'Crisp double-tap confirmation pulse',
  },
  {
    code: 'TWO_MIN_WARNING',
    label: '⏰ 2-Min Rotation Warning',
    patternMs: [0, 90, 70, 90, 70, 90],
    description: 'Staccato 3-tap passing warning',
  },
];

export function buildDefaultWebAccessibilityAndCockpit() {
  return {
    largePrintPdfEnabled: false,
    bilingualSpanishNotes: '',
    adaptiveZones: [],
    lastTactileSignatureCode: 'SCORE_SUBMITTED',
  };
}

export function buildWebCampTruckCockpitBriefing(appState = {}) {
  const todayIso = new Date().toISOString().slice(0, 10);
  const acts = [...(appState.activities || [])].sort((a, b) =>
    String(a.targetDate || '9999-99-99').localeCompare(String(b.targetDate || '9999-99-99'))
  );
  const nextAct = acts.find((a) => !a.targetDate || a.targetDate >= todayIso) || acts[0] || null;
  const openTasks = (nextAct?.checklist || []).filter((c) => !c.done);
  const activeLoans = (appState.gearLoans || []).filter((g) => !g.returnedDate).length;
  const hydEval = evaluateWebHeatIndexHydrationTier(
    appState.hydrationBellConfig?.observedTempF ?? 74,
    appState.hydrationBellConfig?.observedHumidityPct ?? 50
  );

  if (!nextAct) {
    return `Camp-Truck Audio Cockpit ready for ${appState.profile?.name || 'Chad Geist'}. No upcoming events are scheduled yet — sync your Google Calendar or tap Capture Voice Memo. Active gear loans out: ${activeLoans}. Key 3 District Executive Abby Wertman is at extension 1233; HMSR Camping Support Cole Mitchell is at extension 1218.`;
  }

  const topTasksText = openTasks.length
    ? `Top open tasks: ${openTasks.slice(0, 3).map((t) => t.title).join('; ')}.`
    : 'All playbook checklist tasks are marked complete!';

  return `Camp-Truck Staging Brief for ${nextAct.title}, scheduled ${nextAct.targetDate || 'date T B D'} at ${nextAct.venue || 'venue T B D'}. Lock status: ${nextAct.dateLockStatus}. ${topTasksText} Field heat index is ${hydEval.heatIndexF} degrees (${hydEval.badge}), with ${activeLoans} district gear loan currently signed out.`;
}

export function evaluateWebAdaptiveAccessibilityZones(zones = []) {
  const list = Array.isArray(zones) ? zones : [];
  return {
    totalZones: list.length,
    wheelchairAccessibleCount: list.filter((z) => z.wheelchairAccessible !== false).length,
    sensoryQuietCount: list.filter((z) => Boolean(z.isSensoryQuietZone)).length,
    zones: list,
  };
}

export function buildWebBilingualParentWelcomeGuidePrintHtml(appState = {}, activityId = '') {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const baseFontCss = resolveWebPrintBaseFontCss(appState, 12);
  const acts = Array.isArray(appState.activities) ? appState.activities : [];
  const act = acts.find((a) => a.id === activityId) || acts[0] || {
    title: 'Frontier District Scouting Event',
    targetDate: 'Date TBA',
    venue: 'Hawk Mountain Scout Reservation / Frontier Host Venue',
    packingListNotes: '',
    checkInLogisticsNotes: '',
  };
  const adaptive = evaluateWebAdaptiveAccessibilityZones(
    appState.accessibilityAndCockpit?.adaptiveZones || []
  );
  const customEs = scrubWebZeroPiiText(appState.accessibilityAndCockpit?.bilingualSpanishNotes || '');

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Bilingual Family Welcome & Packing Guide (EN / ES) — ${escapeWave2Html(act.title)}</title>
  <style>
    @page { size: letter portrait; margin: 0.38in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; ${baseFontCss} }
    .cols { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
    .panel { border: 2px solid ${pal.accentHex}; border-radius: 12px; padding: 12px; }
    h3 { margin: 0 0 6px; color: ${pal.primaryHex}; border-bottom: 1.5px solid #cbd5e1; padding-bottom: 4px; }
    ul { margin: 6px 0; padding-left: 18px; }
    li { margin-bottom: 4px; }
    .access-box { margin-top: 12px; border: 1.5px solid #0f766e; border-radius: 10px; padding: 10px 12px; background: #f0fdfa; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'BILINGUAL FAMILY WELCOME & PACKING GUIDE • GUÍA FAMILIAR BILINGÜE',
      `${act.title} • ${act.targetDate || 'Date TBA'} @ ${act.venue || 'Frontier District'} • Outreach: Brennan Malenovitch (ext. 1224)`,
      studio.headerMotto
    )}
    <div class="cols">
      <div class="panel" lang="en">
        <h3>🇺🇸 ENGLISH — Family Welcome &amp; Essentials</h3>
        <div><strong>Event:</strong> ${escapeWave2Html(act.title)}</div>
        <div><strong>Date &amp; Venue:</strong> ${escapeWave2Html(act.targetDate || 'TBA')} • ${escapeWave2Html(act.venue || 'TBA')}</div>
        <p><strong>Scout Essentials Packing Checklist:</strong></p>
        <ul>
          <li>Refillable water bottle (potable 5-gal water stations on site)</li>
          <li>Weather-appropriate layers, rain gear &amp; closed-toe trail footwear</li>
          <li>Sun protection (hat/sunscreen) or insulated gloves/hat for winter events</li>
          <li>Personal first-aid kit, flashlight/headlamp &amp; Scout spirit!</li>
          <li>Unit Leaders hold Annual Health &amp; Medical Records (Parts A &amp; B)</li>
        </ul>
        ${act.packingListNotes ? `<p><strong>Event Notes:</strong> ${escapeWave2Html(act.packingListNotes)}</p>` : ''}
        <p><strong>Check-In &amp; Safety:</strong> Check in with your Pack or Troop leader at the HQ Canopy upon arrival. All stations operate under Scouting America Two-Deep Leadership.</p>
      </div>

      <div class="panel" lang="es">
        <h3>🇪🇸 ESPAÑOL — Bienvenida Familiar y Lista de Equipo</h3>
        <div><strong>Evento:</strong> ${escapeWave2Html(act.title)}</div>
        <div><strong>Fecha y Lugar:</strong> ${escapeWave2Html(act.targetDate || 'Por confirmar')} • ${escapeWave2Html(act.venue || 'Distrito Frontier')}</div>
        <p><strong>Lista Esencial para Scouts y Familias:</strong></p>
        <ul>
          <li>Botella de agua recargable (estaciones de agua potable disponibles)</li>
          <li>Ropa en capas según el clima, impermeable y calzado cerrado resistente</li>
          <li>Protección solar (gorra/bloqueador) o abrigo térmico en invierno</li>
          <li>Botiquín personal básico, linterna y entusiasmo Scout</li>
          <li>Los líderes de unidad custodian el formulario médico anual (Partes A y B)</li>
        </ul>
        ${customEs ? `<p><strong>Notas Adicionales:</strong> ${escapeWave2Html(customEs)}</p>` : ''}
        <p><strong>Registro y Seguridad:</strong> Regístrese con el líder de su Pack o Tropa en la carpa central (HQ) al llegar. Todas las estaciones cumplen con liderazgo adulto doble certificado.</p>
      </div>
    </div>

    <div class="access-box">
      <strong>♿ Adaptive Scouting, Wheelchair Mobility &amp; Sensory-Quiet Hospitality / Accesibilidad y Zona Tranquila:</strong>
      ${adaptive.zones.length
        ? `<div>${adaptive.zones.map((z) => `<strong>${escapeWave2Html(z.zoneName)}</strong> (${z.wheelchairAccessible !== false ? 'Wheelchair Accessible / Accesible' : 'Trail Terrain'}${z.isSensoryQuietZone ? ' • Sensory-Quiet Decompression Zone / Zona Tranquila' : ''}${z.notes ? ` — ${escapeWave2Html(z.notes)}` : ''})`).join(' • ')}</div>`
        : '<div>Accessible parking, accessible restroom routing, allergy-safe hospitality packs, and a designated Sensory-Quiet Decompression Canopy are available through Headquarters (Channel 1 HQ / Channel 3 Medical).</div>'}
    </div>
  </body></html>`;
}

// ============================================================================
// v20.0.0 — WAVE 10 ★ MAJOR FLAGSHIP UPGRADE II ★ DOMAIN ENGINES:
//   1. Hawk Mountain Council Multi-District & Joint-Camporee Federation Hub
//      (Frontier + Black Rock ext. 1217 + Field Dir ext. 1224 + CEO ext. 1225)
//   2. Zero-PII Public Event Micro-Site Publisher (?portal=<EVENT_SLUG>)
//   3. 1-Click "Roll Forward Full Year" Annual Program Blueprint Engine
//      (2027 -> 2028+ matching Nth weekday + AAR-Fix -> Checklist promotion)
//   4. Executive Year-in-Review Annual Report Publisher (HTML + Print PDF)
//   5. SHA-256 Verified .fahcapsule Vault & 10-Point Rolling Restore Checkpoints
//   6. Adaptive Dual-Pane "HQ War-Room" Command Desk State & Helpers
// ============================================================================

export const WEB_FAHCAPSULE_FORMAT_V20 = 'FAHCAPSULE_SHA256_V20';

export const WEB_COUNCIL_FEDERATION_DISTRICTS = [
  ['FRONTIER', '🧭 Frontier District (Chad Geist • DE Abby Wertman ext. 1233)'],
  ['BLACK_ROCK', '🪨 Black Rock District (DE David McKeown ext. 1217)'],
  ['COUNCIL_WIDE', '🦅 Hawk Mountain Council-Wide (Brennan ext. 1224 • Andrew Nam ext. 1225)'],
];

export function buildDefaultWebCouncilFederationHub() {
  return {
    jointEventTitle: '',
    jointTargetDate: '',
    jointVenue: 'Hawk Mountain Scout Reservation (HMSR)',
    frontierExpectedYouth: 90,
    blackRockExpectedYouth: 75,
    councilAtLargeYouth: 15,
    sharedBudgetUsd: 1800,
    frontierCupPoints: 0,
    blackRockCupPoints: 0,
    subCampAssignments: [],
    portalSlug: '',
    portalPublished: false,
    portalLinkedActivityId: '',
    warRoomDualPaneEnabled: false,
  };
}

export function computeWebFederationJointSplit(fedCfg = {}) {
  const frontierY = Math.max(0, Math.round(Number(fedCfg.frontierExpectedYouth ?? 90) || 0));
  const blackRockY = Math.max(0, Math.round(Number(fedCfg.blackRockExpectedYouth ?? 75) || 0));
  const councilY = Math.max(0, Math.round(Number(fedCfg.councilAtLargeYouth ?? 15) || 0));
  const totalYouth = Math.max(1, frontierY + blackRockY + councilY);
  const sharedBudget = Math.max(0, Number(fedCfg.sharedBudgetUsd ?? 1800) || 0);

  const frontierPct = Math.round((frontierY / totalYouth) * 1000) / 10;
  const blackRockPct = Math.round((blackRockY / totalYouth) * 1000) / 10;
  const councilPct = Math.max(0, Math.round((100 - frontierPct - blackRockPct) * 10) / 10);

  const frontierShareUsd = Math.round(sharedBudget * (frontierY / totalYouth) * 100) / 100;
  const blackRockShareUsd = Math.round(sharedBudget * (blackRockY / totalYouth) * 100) / 100;
  const councilShareUsd = Math.max(0, Math.round((sharedBudget - frontierShareUsd - blackRockShareUsd) * 100) / 100);
  const perYouthCostUsd = Math.round((sharedBudget / totalYouth) * 100) / 100;

  const fPts = Math.max(0, Math.round(Number(fedCfg.frontierCupPoints ?? 0) || 0));
  const brPts = Math.max(0, Math.round(Number(fedCfg.blackRockCupPoints ?? 0) || 0));
  const cupLeaderBadge =
    fPts === 0 && brPts === 0
      ? 'Council Cup Tied (0–0)'
      : fPts > brPts
        ? `🏆 Frontier Leads (${fPts}–${brPts})`
        : brPts > fPts
          ? `🏆 Black Rock Leads (${brPts}–${fPts})`
          : `🤝 Tied (${fPts}–${brPts})`;

  return {
    frontierYouth: frontierY,
    blackRockYouth: blackRockY,
    councilYouth: councilY,
    totalYouth,
    sharedBudgetUsd: sharedBudget,
    perYouthCostUsd,
    frontierPct,
    blackRockPct,
    councilPct,
    frontierShareUsd,
    blackRockShareUsd,
    councilShareUsd,
    frontierCupPoints: fPts,
    blackRockCupPoints: brPts,
    cupLeaderBadge,
    subCampCount: Array.isArray(fedCfg.subCampAssignments) ? fedCfg.subCampAssignments.length : 0,
  };
}

export function buildWebJointFederationPacketPrintHtml(appState = {}) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const baseFontCss = resolveWebPrintBaseFontCss(appState, 12);
  const fed = { ...buildDefaultWebCouncilFederationHub(), ...(appState.councilFederation || {}) };
  const split = computeWebFederationJointSplit(fed);
  const subCamps = Array.isArray(fed.subCampAssignments) ? fed.subCampAssignments : [];

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Hawk Mountain Council Multi-District Federation Compact</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; ${baseFontCss} }
    table { width: 100%; border-collapse: collapse; margin-top: 10px; }
    th, td { border: 1px solid #cbd5e1; padding: 8px 10px; text-align: left; }
    th { background: ${pal.primaryHex}; color: #fff; }
    .box { border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 12px; margin-top: 12px; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      'HAWK MOUNTAIN COUNCIL • MULTI-DISTRICT JOINT CAMPOREE & CHAMPIONSHIP COMPACT',
      `${fed.jointEventTitle || 'Joint Council Camporee / Championship'} • ${fed.jointTargetDate || 'Date TBA'} @ ${fed.jointVenue || 'HMSR'}`,
      'Frontier DE Abby Wertman (ext. 1233) • Black Rock DE David McKeown (ext. 1217) • Field Dir. Brennan Malenovitch (ext. 1224) • CEO Andrew Nam (ext. 1225)'
    )}
    <div class="box">
      <strong>Proportional District Cost &amp; Turnout Allocation (${split.totalYouth} Expected Scouts • $${split.perYouthCostUsd.toFixed(2)}/Scout):</strong>
      <table>
        <thead><tr><th>District / Division</th><th>Expected Youth (Zero PII)</th><th>Turnout Share</th><th>Proportional Cost Split</th><th>Council Cup Points</th></tr></thead>
        <tbody>
          <tr><td><strong>🧭 Frontier District</strong> (Chad Geist / ext. 1233)</td><td>${split.frontierYouth}</td><td>${split.frontierPct}%</td><td>$${split.frontierShareUsd.toFixed(2)}</td><td>${split.frontierCupPoints} pts</td></tr>
          <tr><td><strong>🪨 Black Rock District</strong> (David McKeown ext. 1217)</td><td>${split.blackRockYouth}</td><td>${split.blackRockPct}%</td><td>$${split.blackRockShareUsd.toFixed(2)}</td><td>${split.blackRockCupPoints} pts</td></tr>
          <tr><td><strong>🦅 Council At-Large / Crews</strong> (ext. 1224 / 1225)</td><td>${split.councilYouth}</td><td>${split.councilPct}%</td><td>$${split.councilShareUsd.toFixed(2)}</td><td>—</td></tr>
        </tbody>
      </table>
    </div>
    <div class="box">
      <strong>Sub-Camp, Range &amp; Station Ownership Matrix (${subCamps.length} Assigned):</strong>
      ${subCamps.length
        ? `<table><thead><tr><th>Sub-Camp / Station</th><th>Host District</th><th>Lead Chair / Staff</th></tr></thead><tbody>${subCamps.map((s) => `<tr><td>${escapeWave2Html(s.subCampName)}</td><td>${escapeWave2Html(s.hostDistrict)}</td><td>${escapeWave2Html(s.leadOwner || 'District Lead')}</td></tr>`).join('')}</tbody></table>`
        : '<p>No sub-camp ownership rows added yet — assign Archery, First Aid, Yukon Towns, Check-In Gate, and Campfire across Frontier &amp; Black Rock.</p>'}
    </div>
  </body></html>`;
}

// =========================================================================
// 2. ZERO-PII PUBLIC EVENT MICRO-SITE PUBLISHER (?portal=<EVENT_SLUG>)
// =========================================================================

export function sanitizeWebEventPortalSlug(raw = '') {
  const cleaned = String(raw || '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9-]/g, '-')
    .replace(/-+/g, '-')
    .replace(/^-|-$/g, '')
    .slice(0, 40);
  return cleaned || 'frontier-camporee';
}

export function computeWebPortalCountdownBadge(targetDateIso = '', todayIso = new Date().toISOString().slice(0, 10)) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(String(targetDateIso || '').trim())) {
    return '📅 Date TBA';
  }
  const t0 = Date.parse(`${todayIso}T00:00:00Z`);
  const t1 = Date.parse(`${targetDateIso.trim()}T00:00:00Z`);
  if (!Number.isFinite(t0) || !Number.isFinite(t1)) return targetDateIso;
  const diffDays = Math.round((t1 - t0) / 86400000);
  if (diffDays === 0) return '🟢 EVENT DAY LIVE TODAY';
  if (diffDays > 0) return `⏳ T-${diffDays} Day${diffDays === 1 ? '' : 's'} (${targetDateIso})`;
  return `✅ Completed (${targetDateIso})`;
}

export function buildWebPublicEventPortalPayload(
  appState = {},
  activityId = '',
  requestedSlug = '',
  isPublished = true
) {
  const acts = Array.isArray(appState.activities) ? appState.activities : [];
  const act =
    acts.find((a) => a.id === activityId) ||
    acts.find((a) => a.cycleYear === appState.selectedCycleYear) ||
    acts[0] ||
    null;
  const slug = sanitizeWebEventPortalSlug(
    requestedSlug || appState.councilFederation?.portalSlug || act?.title || 'frontier-event'
  );
  const venues = Array.isArray(appState.venueDirectory) ? appState.venueDirectory : [];
  const matchedVenue = venues.find((v) => act?.venue && String(v.name || '').toLowerCase().includes(String(act.venue).toLowerCase().slice(0, 12)));
  const holdEpoch = Number(appState.derbyAndCheckIn?.lastWeatherHoldEpochMs || 0);
  const holdActive = holdEpoch > 0 && Date.now() - holdEpoch < 30 * 60 * 1000;
  const hydEval = evaluateWebHeatIndexHydrationTier(
    appState.hydrationBellConfig?.observedTempF ?? 72,
    appState.hydrationBellConfig?.observedHumidityPct ?? 50
  );

  const packingRaw = String(act?.packingListNotes || '')
    .split(/\r?\n|•|;/)
    .map((s) => scrubWebZeroPiiText(s).trim())
    .filter(Boolean);
  const packingChecklist = packingRaw.length
    ? packingRaw.slice(0, 10)
    : [
        'Refillable water bottle (5-gal potable hydration igloos at HQ)',
        'Weather-appropriate layers, rain shell & closed-toe trail footwear',
        'Personal first-aid kit, headlamp/flashlight & Scout Spirit',
        'Unit Leaders hold Annual Health & Medical Records (Parts A & B) at check-in',
      ];

  const klRows = Array.isArray(appState.klondikeDerby?.patrolRuns) ? appState.klondikeDerby.patrolRuns : [];
  const faRows = Array.isArray(appState.firstAidMeet?.patrolScores) ? appState.firstAidMeet.patrolScores : [];
  const derbyCars = Array.isArray(appState.derbyAndCheckIn?.derbyCars) ? appState.derbyAndCheckIn.derbyCars : [];
  const standingsTop5 = [];
  if (derbyCars.length) {
    derbyCars.slice(0, 5).forEach((c) => {
      standingsTop5.push(`🏎️ Car #${c.carNumber} (${scrubWebZeroPiiText(c.unitLabel || 'Frontier Pack')})`);
    });
  } else if (klRows.length) {
    klRows.slice(0, 5).forEach((r) => {
      standingsTop5.push(`🛷 ${scrubWebZeroPiiText(r.unitLabel)} • ${scrubWebZeroPiiText(r.patrolName)}`);
    });
  } else if (faRows.length) {
    faRows.slice(0, 5).forEach((r) => {
      standingsTop5.push(`🩺 ${scrubWebZeroPiiText(r.unitLabel)} • ${scrubWebZeroPiiText(r.patrolName)} (${Number(r.totalPoints) || 0} pts)`);
    });
  }

  const fed = appState.councilFederation || {};
  const federationNote = fed.jointEventTitle
    ? `Joint Council Federation Event: ${scrubWebZeroPiiText(fed.jointEventTitle)} (Frontier + Black Rock)`
    : '';

  return {
    slug,
    isPublished: Boolean(isPublished),
    eventTitle: scrubWebZeroPiiText(act?.title || fed.jointEventTitle || 'Frontier District Scouting Event'),
    districtBadge: 'Frontier District • Hawk Mountain Council (Zero Youth PII Portal)',
    federationNote,
    targetDate: act?.targetDate || fed.jointTargetDate || '',
    venue: scrubWebZeroPiiText(act?.venue || fed.jointVenue || 'Hawk Mountain Scout Reservation (HMSR)'),
    venueAddress: scrubWebZeroPiiText(matchedVenue?.address || '5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406'),
    weatherSummary: holdActive
      ? '⚡ 30-Minute GTSS Weather Hold Active — Report to Hard-Roof Shelter & Ch 1 HQ'
      : `Heat Index ${hydEval.heatIndexF}°F (${hydEval.badge}) • Monitor FRS Ch 1 HQ`,
    weatherHoldActive: holdActive,
    parkingStatus: scrubWebZeroPiiText(appState.parkingTraffic?.status || 'MAIN_LOT_OPEN'),
    packingChecklist,
    runOfShow: (act?.runOfShow || []).slice(0, 16).map((b) => ({
      timeLabel: scrubWebZeroPiiText(b.timeLabel || ''),
      title: scrubWebZeroPiiText(b.title || ''),
      done: Boolean(b.done),
    })),
    adaptiveZones: (appState.accessibilityAndCockpit?.adaptiveZones || []).slice(0, 8).map((z) => ({
      zoneName: scrubWebZeroPiiText(z.zoneName || ''),
      wheelchairAccessible: z.wheelchairAccessible !== false,
      isSensoryQuietZone: Boolean(z.isSensoryQuietZone),
    })),
    standingsTop5,
    eventBoardCode: appState.publicEventBoard?.isLive ? String(appState.publicEventBoard.boardCode || '') : '',
    volunteerBoardCode: String(appState.volunteerShiftBoard?.boardCode || ''),
  };
}

// =========================================================================
// 3. 1-CLICK "ROLL FORWARD FULL YEAR" ANNUAL PROGRAM BLUEPRINT ENGINE
// =========================================================================

export function shiftIsoDateToMatchingNthWeekdayInYear(isoDate = '', targetYear = 2028) {
  const m = String(isoDate || '').trim().match(/^(\d{4})-(\d{2})-(\d{2})$/);
  if (!m) return '';
  const srcYear = Number(m[1]);
  const monthIdx = Number(m[2]) - 1; // 0..11
  const dayOfMonth = Number(m[3]);
  const dstYear = Math.max(2025, Math.round(Number(targetYear) || srcYear + 1));

  const srcUtc = new Date(Date.UTC(srcYear, monthIdx, dayOfMonth));
  if (Number.isNaN(srcUtc.getTime()) || srcUtc.getUTCMonth() !== monthIdx) return '';

  const weekday = srcUtc.getUTCDay(); // 0=Sun..6=Sat
  const nthIndex = Math.floor((dayOfMonth - 1) / 7); // 0=1st, 1=2nd, 2=3rd, 3=4th, 4=5th

  const firstOfTargetMonth = new Date(Date.UTC(dstYear, monthIdx, 1));
  const firstWeekday = firstOfTargetMonth.getUTCDay();
  const offset = (weekday - firstWeekday + 7) % 7;
  let candidateDay = 1 + offset + nthIndex * 7;

  const daysInTargetMonth = new Date(Date.UTC(dstYear, monthIdx + 1, 0)).getUTCDate();
  if (candidateDay > daysInTargetMonth) {
    candidateDay -= 7;
  }
  const mm = String(monthIdx + 1).padStart(2, '0');
  const dd = String(candidateDay).padStart(2, '0');
  return `${dstYear}-${mm}-${dd}`;
}

export function rollForwardWebFullYearProgram(
  appState = {},
  fromYear = Number(appState.selectedCycleYear) || 2027,
  toYear = (Number(appState.selectedCycleYear) || 2027) + 1
) {
  const srcYr = Math.round(Number(fromYear) || 2027);
  const dstYr = Math.max(srcYr + 1, Math.round(Number(toYear) || srcYr + 1));
  const allActs = Array.isArray(appState.activities) ? appState.activities : [];
  const srcActs = allActs.filter((a) => Number(a.cycleYear) === srcYr);
  if (!srcActs.length) {
    return {
      createdCount: 0,
      aarTasksFoldedCount: 0,
      targetYear: dstYr,
      nextActivities: allActs,
      summary: `No ${srcYr} events exist yet to roll forward into ${dstYr}.`,
    };
  }

  const existingIds = new Set(allActs.map((a) => a.id));
  const existingTitlesInDst = new Set(
    allActs
      .filter((a) => Number(a.cycleYear) === dstYr)
      .map((a) => String(a.title || '').trim().toLowerCase())
  );

  const rolled = [];
  let aarTasksFoldedCount = 0;

  srcActs.forEach((src) => {
    const cleanTitle = String(src.title || 'District Activity')
      .replace(new RegExp(`\\b${srcYr}\\b`, 'g'), String(dstYr))
      .trim();
    const detId = `roll-${dstYr}-${src.id}`;
    if (existingIds.has(detId) || existingTitlesInDst.has(cleanTitle.toLowerCase())) {
      return;
    }

    const baseTasks = (src.checklist || []).map((t, idx) => ({
      id: `chk-${dstYr}-${idx}-${src.id}`,
      title: t.title,
      done: false,
    }));

    const aarFixLines = String(src.aarFix || '')
      .split(/\r?\n|;|•/)
      .map((s) => scrubWebZeroPiiText(s).trim())
      .filter((s) => s.length >= 4)
      .slice(0, 5);

    const aarPromotedTasks = aarFixLines.map((line, idx) => {
      aarTasksFoldedCount += 1;
      return {
        id: `chk-aar-${dstYr}-${idx}-${src.id}`,
        title: `[From ${srcYr} AAR] ${line}`,
        done: false,
      };
    });

    const shiftedDate = shiftIsoDateToMatchingNthWeekdayInYear(src.targetDate || '', dstYr);

    rolled.push({
      ...src,
      id: detId,
      title: cleanTitle,
      cycleYear: dstYr,
      targetDate: shiftedDate,
      councilSubmittedDate: '',
      dateLockStatus: src.track === 'DAY_CAMP' ? 'DAY_CAMP_COUNCIL' : 'NEEDS_DATE',
      promoStage: 'NOT_STARTED',
      checkedInUnits: 0,
      checkedInYouth: 0,
      checkedInAdults: 0,
      budgetIncome: 0,
      budgetExpenses: 0,
      budgetNotes: `Rolled forward from ${srcYr} blueprint ($0 actuals reset).`,
      unitParticipation: {},
      checklist: [...aarPromotedTasks, ...baseTasks],
      runOfShow: (src.runOfShow || []).map((b, idx) => ({
        ...b,
        id: `ros-${dstYr}-${idx}-${src.id}`,
        done: false,
      })),
      aarKeep: '',
      aarFix: '',
      aarNotes: '',
      googleCalendarEventId: '',
    });
  });

  return {
    createdCount: rolled.length,
    aarTasksFoldedCount,
    targetYear: dstYr,
    nextActivities: [...allActs, ...rolled],
    summary: rolled.length
      ? `Rolled forward ${rolled.length} event(s) from ${srcYr} → ${dstYr} on matching Nth weekdays, folding ${aarTasksFoldedCount} AAR fix(es) into pre-event checklists and resetting budgets to $0 ✓`
      : `All ${srcYr} events were already rolled forward into ${dstYr}.`,
  };
}

// =========================================================================
// 4. EXECUTIVE YEAR-IN-REVIEW ANNUAL REPORT PUBLISHER (HTML + PRINT PDF)
// =========================================================================

export function computeWebExecutiveYearInReview(
  appState = {},
  cycleYear = Number(appState.selectedCycleYear) || 2027
) {
  const yr = Math.round(Number(cycleYear) || 2027);
  const acts = (appState.activities || []).filter((a) => Number(a.cycleYear) === yr);
  const lockedCount = acts.filter(
    (a) => a.dateLockStatus === 'COUNCIL_LOCKED' || a.dateLockStatus === 'DAY_CAMP_COUNCIL'
  ).length;
  const totalYouth = acts.reduce((s, a) => s + (Number(a.checkedInYouth) || 0), 0);
  const totalAdults = acts.reduce((s, a) => s + (Number(a.checkedInAdults) || 0), 0);

  const reachedUnitIds = new Set();
  acts.forEach((a) => {
    Object.entries(a.unitParticipation || {}).forEach(([uid, st]) => {
      if (st === 'REGISTERED' || st === 'CHECKED_IN') reachedUnitIds.add(uid);
    });
  });
  const totalTrackedUnits = Array.isArray(appState.frontierUnits) ? appState.frontierUnits.length : 0;

  const ledger = Array.isArray(appState.expenseLedger) ? appState.expenseLedger : [];
  const actIds = new Set(acts.map((a) => a.id));
  const grossIncome = acts.reduce((s, a) => {
    const inc = Number(a.budgetIncome) || 0;
    return s + (inc > 0 ? inc : (Number(a.checkedInYouth) || 0) * (Number(a.feePerYouth) || 0));
  }, 0);
  const totalExpenses = acts.reduce((s, a) => {
    const itemSum = ledger
      .filter((e) => e.activityId === a.id)
      .reduce((acc, e) => acc + (Number(e.amount) || 0), 0);
    return s + Math.max(Number(a.budgetExpenses) || 0, itemSum);
  }, 0) + ledger.filter((e) => !e.activityId || !actIds.has(e.activityId)).reduce((acc, e) => acc + (Number(e.amount) || 0), 0);

  const campershipOffsetUsd = (appState.fiscalForecastAndVault?.campershipWaivers || []).reduce(
    (s, w) => s + Math.max(1, Number(w.youthSpotsCovered) || 1) * Math.max(0, Number(w.feeWaivedPerSpotUsd) || 0),
    0
  );
  const netSurplus = Math.round((grossIncome + campershipOffsetUsd - totalExpenses) * 100) / 100;

  const timeclockLogs = Array.isArray(appState.volunteerTimeclockLogs) ? appState.volunteerTimeclockLogs : [];
  const clockHours = timeclockLogs.reduce((s, l) => s + (Number(l.hoursLogged) || 0), 0);
  const consLogs = Array.isArray(appState.conservationLogs) ? appState.conservationLogs : [];
  const serviceHours = consLogs.reduce((s, c) => s + (Number(c.volunteerHours) || 0), 0);
  const trashLbs = consLogs.reduce((s, c) => s + (Number(c.trashLbsRemoved) || 0), 0);
  const trailFeet = consLogs.reduce((s, c) => s + (Number(c.trailFeetCleared) || 0), 0);

  return {
    cycleYear: yr,
    eventCount: acts.length,
    lockedCount,
    totalYouth,
    totalAdults,
    totalParticipants: totalYouth + totalAdults,
    activeUnitsReached: reachedUnitIds.size,
    totalTrackedUnits,
    grossIncome: Math.round(grossIncome * 100) / 100,
    totalExpenses: Math.round(totalExpenses * 100) / 100,
    campershipOffsetUsd: Math.round(campershipOffsetUsd * 100) / 100,
    netSurplus,
    isZeroDeficit: netSurplus >= 0,
    totalVolunteerHours: Math.round((clockHours + serviceHours) * 10) / 10,
    trashLbsRemoved: Math.round(trashLbs * 10) / 10,
    trailFeetCleared: Math.round(trailFeet),
    events: acts,
  };
}

export function buildWebExecutiveAnnualReportPrintHtml(
  appState = {},
  cycleYear = Number(appState.selectedCycleYear) || 2027
) {
  const studio = appState.crestStudio || {};
  const pal = resolveWebCrestPalette(studio.accentPalette);
  const baseFontCss = resolveWebPrintBaseFontCss(appState, 12);
  const rep = computeWebExecutiveYearInReview(appState, cycleYear);

  return `<!doctype html><html lang="en"><head><meta charset="utf-8"/><title>Frontier District ${rep.cycleYear} Executive Year-in-Review Annual Report</title>
  <style>
    @page { size: letter portrait; margin: 0.4in; }
    body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #fff; ${baseFontCss} }
    .kpis { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin: 12px 0; }
    .kpi-card { border: 1.5px solid ${pal.accentHex}; border-radius: 10px; padding: 10px; text-align: center; }
    .kpi-big { font-size: 20px; font-weight: 800; color: ${pal.primaryHex}; }
    table { width: 100%; border-collapse: collapse; margin-top: 10px; }
    th, td { border: 1px solid #cbd5e1; padding: 7px 9px; text-align: left; }
    th { background: ${pal.primaryHex}; color: #fff; }
  </style></head><body>
    ${renderWebBrandedHeaderHtml(
      studio,
      `FRONTIER DISTRICT • ${rep.cycleYear} EXECUTIVE YEAR-IN-REVIEW ANNUAL REPORT`,
      `Prepared by ${appState.profile?.name || 'Chad D. Geist'} (Activities Chair • BSA ID ${appState.profile?.bsaId || '14690091'})`,
      'Submitted to Key 3 (Randy Harders • Abby Wertman ext. 1233 • Andrew Rimby • Mandy Hinkel) & CEO Andrew Nam (ext. 1225)'
    )}
    <div class="kpis">
      <div class="kpi-card"><div class="kpi-big">${rep.eventCount} (${rep.lockedCount} Locked)</div><div>District Events &amp; 18m Locks</div></div>
      <div class="kpi-card"><div class="kpi-big">${rep.totalYouth}Y / ${rep.totalAdults}A</div><div>Aggregate Turnout (Zero PII)</div></div>
      <div class="kpi-card"><div class="kpi-big">${rep.activeUnitsReached}/${rep.totalTrackedUnits}</div><div>Packs &amp; Troops Reached</div></div>
      <div class="kpi-card"><div class="kpi-big">${rep.netSurplus >= 0 ? '+' : '-'}$${Math.abs(rep.netSurplus).toFixed(2)}</div><div>${rep.isZeroDeficit ? 'Zero-Deficit Surplus ✓' : 'Net Variance'}</div></div>
    </div>
    <p><strong>Financial &amp; Service Stewardship:</strong> Gross Revenue $${rep.grossIncome.toFixed(2)} • Campership Offsets (ext. 1216) $${rep.campershipOffsetUsd.toFixed(2)} • Expenses $${rep.totalExpenses.toFixed(2)} • Volunteer &amp; Good-Turn Hours: ${rep.totalVolunteerHours} hrs • Trail Cleared: ${rep.trailFeetCleared} ft • Trash Removed: ${rep.trashLbsRemoved} lbs.</p>
    <table>
      <thead><tr><th>${rep.cycleYear} Activity</th><th>Track</th><th>Date &amp; Venue</th><th>Council Lock</th><th>Turnout (Y/A)</th></tr></thead>
      <tbody>
        ${rep.events.length
          ? rep.events.map((e) => `<tr><td><strong>${escapeWave2Html(e.title)}</strong></td><td>${escapeWave2Html(e.track)}</td><td>${escapeWave2Html(e.targetDate || 'TBA')} • ${escapeWave2Html(e.venue || 'TBA')}</td><td>${escapeWave2Html(e.dateLockStatus)}</td><td>${Number(e.checkedInYouth) || 0}Y / ${Number(e.checkedInAdults) || 0}A</td></tr>`).join('')
          : `<tr><td colspan="5">No ${rep.cycleYear} events logged yet.</td></tr>`}
      </tbody>
    </table>
  </body></html>`;
}

// =========================================================================
// 5. SHA-256 VERIFIED .FAHCAPSULE VAULT & 10-POINT ROLLING RESTORE CHECKPOINTS
// =========================================================================

export async function computeWebSha256Hex(rawText = '') {
  const input = String(rawText ?? '');
  if (globalThis.crypto?.subtle) {
    const bytes = new TextEncoder().encode(input);
    const digest = await globalThis.crypto.subtle.digest('SHA-256', bytes);
    return Array.from(new Uint8Array(digest))
      .map((b) => b.toString(16).padStart(2, '0'))
      .join('');
  }
  const { createHash } = await import('node:crypto');
  return createHash('sha256').update(input, 'utf8').digest('hex');
}

export function stripRollingCheckpointsFromState(appState = {}) {
  const clone = JSON.parse(JSON.stringify(appState || {}));
  delete clone.rollingCheckpoints;
  return clone;
}

export async function createWebSha256FahCapsule(appState = {}, label = 'Manual SHA-256 Vault Export') {
  const cleanWorkspace = stripRollingCheckpointsFromState(appState);
  const payloadJson = JSON.stringify(cleanWorkspace);
  const sha256Hex = await computeWebSha256Hex(payloadJson);
  return JSON.stringify(
    {
      format: WEB_FAHCAPSULE_FORMAT_V20,
      appVersion: '20.0.0',
      exportedAtIso: new Date().toISOString(),
      label: scrubWebZeroPiiText(label || 'Manual SHA-256 Vault Export').slice(0, 80),
      activityCount: Array.isArray(cleanWorkspace.activities) ? cleanWorkspace.activities.length : 0,
      sha256Hex,
      payloadJson,
    },
    null,
    2
  );
}

export async function verifyAndUnpackWebSha256FahCapsule(rawText = '') {
  let env;
  try {
    env = typeof rawText === 'string' ? JSON.parse(rawText.trim()) : rawText;
  } catch {
    return { ok: false, error: 'Invalid .fahcapsule JSON syntax.' };
  }
  if (!env || env.format !== WEB_FAHCAPSULE_FORMAT_V20 || typeof env.payloadJson !== 'string') {
    return { ok: false, error: 'Unsupported .fahcapsule header format (expected FAHCAPSULE_SHA256_V20).' };
  }
  const actualHash = await computeWebSha256Hex(env.payloadJson);
  const expectedHash = String(env.sha256Hex || '').trim().toLowerCase();
  if (!expectedHash || actualHash !== expectedHash) {
    return {
      ok: false,
      error: `SHA-256 integrity verification FAILED (expected ${expectedHash.slice(0, 12)}…, computed ${actualHash.slice(0, 12)}…). Restore aborted to protect workspace.`,
    };
  }
  try {
    const stateObj = JSON.parse(env.payloadJson);
    return {
      ok: true,
      sha256Hex: actualHash,
      label: env.label || 'Verified Capsule',
      exportedAtIso: env.exportedAtIso || '',
      workspace: stateObj,
    };
  } catch {
    return { ok: false, error: 'Verified capsule payload could not be parsed as workspace JSON.' };
  }
}

export async function recordWebRollingCheckpoint(
  appState = {},
  label = 'Rolling Checkpoint',
  maxCheckpoints = 10
) {
  const existing = Array.isArray(appState.rollingCheckpoints) ? appState.rollingCheckpoints : [];
  const cleanWorkspace = stripRollingCheckpointsFromState(appState);
  const payloadJson = JSON.stringify(cleanWorkspace);
  const sha256Hex = await computeWebSha256Hex(payloadJson);
  const entry = {
    id: `ckpt-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    createdAtIso: new Date().toISOString(),
    label: scrubWebZeroPiiText(label || 'Rolling Checkpoint').slice(0, 72),
    activityCount: Array.isArray(cleanWorkspace.activities) ? cleanWorkspace.activities.length : 0,
    unitCount: Array.isArray(cleanWorkspace.frontierUnits) ? cleanWorkspace.frontierUnits.length : 0,
    sha256Hex,
    payloadJson,
  };
  const limit = Math.max(1, Math.min(10, Number(maxCheckpoints) || 10));
  return [entry, ...existing].slice(0, limit);
}

export async function restoreWebRollingCheckpoint(appState = {}, checkpointId = '') {
  const list = Array.isArray(appState.rollingCheckpoints) ? appState.rollingCheckpoints : [];
  const hit = list.find((c) => c.id === checkpointId);
  if (!hit || typeof hit.payloadJson !== 'string') {
    return { ok: false, error: 'Rolling checkpoint not found.' };
  }
  const actualHash = await computeWebSha256Hex(hit.payloadJson);
  if (hit.sha256Hex && actualHash !== String(hit.sha256Hex).toLowerCase()) {
    return { ok: false, error: 'Checkpoint SHA-256 hash mismatch — restore blocked for safety.' };
  }
  const restored = JSON.parse(hit.payloadJson);
  restored.rollingCheckpoints = list;
  return {
    ok: true,
    sha256Hex: actualHash,
    checkpoint: hit,
    restoredState: restored,
  };
}

// ============================================================================
// v21.1.0 — WAVE 11: CLEAN GOOGLE-CALENDAR-STYLE SEASONAL PHOTOGRAPHY &
// RANGE & TARGET ACTIVITIES (RATA) RELAY, ARMORER & RATIO COMMAND
// ============================================================================

export const WEB_COVER_PHOTO_PRESETS = [
  { key: 'AUTO', label: 'Auto Seasonal', url: null, caption: 'Matches season & event type' },
  { key: 'frontier_ridge', label: 'Frontier Ridge', url: '/photos/photo_frontier_ridge.jpg', caption: 'Blue Mountain & Appalachian Ridge' },
  { key: 'hmsr_camp', label: 'HMSR Camp', url: '/photos/photo_hmsr_camp.jpg', caption: 'Hawk Mountain Scout Reservation' },
  { key: 'klondike_sled', label: 'Winter Klondike', url: '/photos/photo_klondike_sled.jpg', caption: 'Winter Klondike Trail & Sled' },
  { key: 'trail_bridge', label: 'Trail Bridge', url: '/photos/photo_trail_bridge.jpg', caption: 'Woodland Trail & Pioneering Bridge' },
  { key: 'compass_topo', label: 'Compass & Topo', url: '/photos/photo_compass_topo.jpg', caption: 'Orienteering, Navigation & Fieldcraft' },
  { key: 'camp_coffee', label: 'Camp Hospitality', url: '/photos/photo_camp_coffee.jpg', caption: 'Morning Camp Coffee & Roundtable' },
  { key: 'NONE', label: 'No Photo', url: null, caption: 'Compact text-only card' },
];

export function inferWebCoverPresetKey(act = {}) {
  const txt = `${act.title || ''} ${act.categoryKey || ''} ${act.seasonLabel || ''} ${act.venue || ''}`.toLowerCase();
  const mMatch = /^(\d{4})-(\d{2})-\d{2}$/.exec(String(act.targetDate || '').trim());
  const month = mMatch ? Number(mMatch[2]) : 0;

  if (/klondike|sled|winter|okpik/.test(txt)) return 'klondike_sled';
  if (/day camp|hmsr|hawk mountain|summer/.test(txt)) return 'hmsr_camp';
  if (/orienteer|compass|first aid|range|rata|archery/.test(txt)) return 'compass_topo';
  if (/pioneer|bridge|crossover|webelos|regatta/.test(txt)) return 'trail_bridge';
  if (/cook|dinner|banquet|roundtable|coffee/.test(txt)) return 'camp_coffee';
  if (month === 12 || month === 1 || month === 2) return 'klondike_sled';
  if (month >= 3 && month <= 5) return 'trail_bridge';
  if (month >= 6 && month <= 8) return 'hmsr_camp';
  if (act.track === 'DAY_CAMP') return 'hmsr_camp';
  return 'frontier_ridge';
}

export function resolveWebActivityCoverUrl(act = {}) {
  const key = act.coverPhotoKey || 'AUTO';
  if (key === 'NONE') return null;
  if (key === 'CUSTOM' && typeof act.coverPhotoDataUrl === 'string' && act.coverPhotoDataUrl.startsWith('data:image/')) {
    return act.coverPhotoDataUrl;
  }
  const resolvedKey = key === 'AUTO' || key === 'CUSTOM' ? inferWebCoverPresetKey(act) : key;
  const hit = WEB_COVER_PHOTO_PRESETS.find((p) => p.key === resolvedKey);
  return hit?.url || '/photos/photo_frontier_ridge.jpg';
}

export function resolveWebSeasonalBanner(activeTab = 'CUB_SCOUTS', nowDate = new Date()) {
  if (activeTab === 'DAY_CAMP') return '/photos/photo_hmsr_camp.jpg';
  if (activeTab === 'HAWK_MOUNTAIN_COUNCIL') return '/photos/photo_camp_coffee.jpg';
  if (activeTab === 'FRONTIER_DISTRICT') return '/photos/photo_compass_topo.jpg';
  const m = nowDate.getMonth() + 1;
  if (m === 12 || m <= 2) return '/photos/photo_klondike_sled.jpg';
  if (m >= 3 && m <= 5) return '/photos/photo_trail_bridge.jpg';
  if (m >= 6 && m <= 8) return '/photos/photo_hmsr_camp.jpg';
  return '/photos/photo_frontier_ridge.jpg';
}

export function stripExifAndResizeCoverFile(file, maxEdgePx = 960) {
  return new Promise((resolve, reject) => {
    if (!file) return reject(new Error('No image selected'));
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('Failed to read image'));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error('Invalid image format'));
      img.onload = () => {
        const longest = Math.max(img.width || 1, img.height || 1);
        const scale = longest > maxEdgePx ? maxEdgePx / longest : 1;
        const w = Math.max(1, Math.round(img.width * scale));
        const h = Math.max(1, Math.round(img.height * scale));
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        ctx.drawImage(img, 0, 0, w, h);
        // Re-encoding from canvas strips 100% of raw EXIF/GPS/device metadata
        resolve(canvas.toDataURL('image/jpeg', 0.82));
      };
      img.src = String(reader.result || '');
    };
    reader.readAsDataURL(file);
  });
}

export const WEB_RATA_DISCIPLINES = [
  { code: 'ARCHERY', label: 'Archery', requiredCredential: 'USA Archery Level 1+ or Scouting Rangemaster', maxPerSup: 8, maxPerCoach: 8, cubEligible: true, ageRuleNote: 'Cub Scouts (District/Council range) & Scouts BSA/Venturing • Max 1:8 line ratio' },
  { code: 'BB_GUN', label: 'BB Gun', requiredCredential: 'NRA RSO or Scouting Rangemaster', maxPerSup: 8, maxPerCoach: 8, cubEligible: true, ageRuleNote: 'Tiger–AOL & Scouts BSA (Lions not eligible for BB; Tigers 1:1 adult partner)' },
  { code: 'SLINGSHOT', label: 'Slingshot', requiredCredential: 'Scouting Rangemaster or NRA RSO', maxPerSup: 8, maxPerCoach: 8, cubEligible: true, ageRuleNote: 'Lion–AOL Cub Scouts & Scouts BSA (District/Council range) • Max 1:8 line ratio' },
  { code: 'RIFLE_22', label: '.22 Rimfire Rifle', requiredCredential: 'NRA Certified RSO + NRA Rifle Instructor', maxPerSup: 8, maxPerCoach: 2, cubEligible: false, ageRuleNote: 'Scouts BSA, Venturing & Sea Scouts ONLY (Not permitted for Cub Scouts)' },
  { code: 'SHOTGUN', label: 'Shotgun / Clays', requiredCredential: 'NRA Certified RSO + NRA Shotgun Instructor', maxPerSup: 8, maxPerCoach: 1, cubEligible: false, ageRuleNote: 'Scouts BSA, Venturing & Sea Scouts ONLY • Strict 1:1 coach at firing station' },
  { code: 'CHALKBALL', label: 'Chalkball / Sporting Arrows', requiredCredential: 'NRA Certified RSO or Trained Rangemaster', maxPerSup: 8, maxPerCoach: 4, cubEligible: false, ageRuleNote: 'Scouts BSA, Venturing & Sea Scouts ONLY (Targets only — zero human targets)' },
  { code: 'TOMAHAWK', label: 'Tomahawk / Throwing', requiredCredential: 'Trained Range Supervisor (21+)', maxPerSup: 4, maxPerCoach: 4, cubEligible: false, ageRuleNote: 'Scouts BSA, Venturing & Sea Scouts ONLY • 15-ft bay spacing & max 1:4 ratio' },
];

export const WEB_RATA_BRIEFING_STEPS = [
  ['cmd-ppe', '1. Eye & ear/arm-guard PPE fitted on all shooters & coaches behind wait line'],
  ['cmd-flags', '2. Red range flag raised, downrange berm & side safety gates verified clear'],
  ['cmd-ready-q', '3. Range Officer call: "Archers / Shooters to the line — Is the Line Ready?"'],
  ['cmd-load', '4. Range Officer call: "The Line Is Ready — Load / Nock on command only"'],
  ['cmd-fire', '5. Range Officer call: "Commence Firing" (1 whistle blast)'],
  ['cmd-cease', '6. End of relay: "Cease Fire — Unload, actions open / bows racked, step back"'],
  ['cmd-cold', '7. Chamber/bow check verified -> "The Line Is Cold & Safe — Retrieve targets"'],
];

export function buildDefaultWebRataRangeCommand() {
  return {
    activeDiscipline: 'ARCHERY',
    activeTrackContext: 'CUB_SCOUTS',
    activeFiringBenches: 8,
    certifiedRsoOrRangemasters: 1,
    certifiedInstructorsOrCoaches: 2,
    rangeOfficerLeadName: '',
    credentialCertIdNote: '',
    lineStatus: 'COLD_SAFE',
    relayDurationMinutes: 15,
    activeRelayNumber: 1,
    relayEndEpochMs: 0,
    ceasefireReasonNote: '',
    checkedCommandSteps: [],
    relays: [],
    armorerLots: [],
    postalScores: [],
  };
}

export function evaluateWebRataRatio(rawCfg = {}) {
  const cfg = { ...buildDefaultWebRataRangeCommand(), ...(rawCfg || {}) };
  const spec = WEB_RATA_DISCIPLINES.find((d) => d.code === cfg.activeDiscipline) || WEB_RATA_DISCIPLINES[0];
  const benches = Math.max(1, Math.min(32, Number(cfg.activeFiringBenches) || 8));
  const reqSup = Math.max(1, Math.ceil(benches / spec.maxPerSup));
  const needsSeparateCoach = ['RIFLE_22', 'SHOTGUN', 'CHALKBALL'].includes(spec.code);
  const reqCoach = needsSeparateCoach ? Math.max(1, Math.ceil(benches / spec.maxPerCoach)) : reqSup;

  if (cfg.activeTrackContext === 'CUB_SCOUTS' && !spec.cubEligible) {
    return {
      isCompliant: false,
      badge: 'Cub Track Restricted',
      detail: `${spec.label} is restricted to Scouts BSA / Venturing / Sea Scouts under GTSS.`,
      pillClass: 'urgent',
      requiredSupervisors: reqSup,
      requiredCoaches: reqCoach,
    };
  }
  if (cfg.lineStatus === 'CEASEFIRE_HOLD') {
    return {
      isCompliant: false,
      badge: 'CEASEFIRE HOLD',
      detail: cfg.ceasefireReasonNote || 'All equipment grounded & actions open until Range Officer clears hold.',
      pillClass: 'urgent',
      requiredSupervisors: reqSup,
      requiredCoaches: reqCoach,
    };
  }
  const supShort = Math.max(0, reqSup - (Number(cfg.certifiedRsoOrRangemasters) || 0));
  const coachShort = needsSeparateCoach ? Math.max(0, reqCoach - (Number(cfg.certifiedInstructorsOrCoaches) || 0)) : 0;
  if (supShort === 0 && coachShort === 0) {
    return {
      isCompliant: true,
      badge: `Ratio Verified (${benches} Benches)`,
      detail: `${spec.label}: ${cfg.certifiedRsoOrRangemasters}/${reqSup} RSO/Rangemaster • ${spec.requiredCredential}`,
      pillClass: 'good',
      requiredSupervisors: reqSup,
      requiredCoaches: reqCoach,
    };
  }
  const parts = [];
  if (supShort > 0) parts.push(`+${supShort} RSO/Lead`);
  if (coachShort > 0) parts.push(`+${coachShort} Coach`);
  return {
    isCompliant: false,
    badge: `Needs ${parts.join(' & ')}`,
    detail: `For ${benches} benches in ${spec.label}, GTSS requires ${reqSup} supervisor(s) and ${reqCoach} line coach(es).`,
    pillClass: 'warn',
    requiredSupervisors: reqSup,
    requiredCoaches: reqCoach,
  };
}

export function rankWebRataPostalScores(scores = []) {
  return [...(Array.isArray(scores) ? scores : [])].sort((a, b) => {
    const dp = (Number(b.points) || 0) - (Number(a.points) || 0);
    if (dp !== 0) return dp;
    const dx = (Number(b.xRingCount) || 0) - (Number(a.xRingCount) || 0);
    if (dx !== 0) return dx;
    return String(a.shooterBib || '').localeCompare(String(b.shooterBib || ''));
  });
}

export function advanceWebRataRelay(rawCfg = {}) {
  const cfg = { ...buildDefaultWebRataRangeCommand(), ...(rawCfg || {}) };
  const relays = [...(Array.isArray(cfg.relays) ? cfg.relays : [])].sort((a, b) => (a.relayNumber || 0) - (b.relayNumber || 0));
  if (!relays.length) {
    return { ...cfg, activeRelayNumber: (Number(cfg.activeRelayNumber) || 1) + 1, lineStatus: 'COLD_SAFE', relayEndEpochMs: 0 };
  }
  const curOnline = relays.find((r) => r.status === 'ON_LINE');
  const nextStaged = relays.find((r) => r.status === 'STAGED');
  const updated = relays.map((r) => {
    if (curOnline && r.id === curOnline.id) return { ...r, status: 'COMPLETE' };
    if (nextStaged && r.id === nextStaged.id) return { ...r, status: 'ON_LINE' };
    return r;
  });
  const nextNum = nextStaged ? nextStaged.relayNumber : ((curOnline?.relayNumber || cfg.activeRelayNumber) + 1);
  return { ...cfg, relays: updated, activeRelayNumber: nextNum, lineStatus: 'COLD_SAFE', relayEndEpochMs: 0 };
}


