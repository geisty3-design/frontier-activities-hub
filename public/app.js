import { initializeApp } from 'https://www.gstatic.com/firebasejs/11.4.0/firebase-app.js';
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged,
} from 'https://www.gstatic.com/firebasejs/11.4.0/firebase-auth.js';
import {
  getFirestore,
  doc,
  getDoc,
  setDoc,
  deleteDoc,
  collection,
  query,
  where,
  onSnapshot,
  getDocFromServer,
} from 'https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js';
import * as V700 from './v700.js';

// 127.0.0.1 -> localhost normalization guard for Google Sign-In
const standaloneUrl = new URL(window.location.href);
if (standaloneUrl.hostname === '127.0.0.1') {
  standaloneUrl.hostname = 'localhost';
  window.location.replace(standaloneUrl.toString());
}

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('/sw.js').catch(() => {});
}

const VALID_STATIONS = ['Station 1', 'Station 2', 'Station 3', 'Station 4', 'Station 5'];
const CUB_RANKS = ['Lion', 'Tiger', 'Wolf', 'Bear', 'Webelos', 'Arrow of Light'];
const ADULT_CRED_TAGS = [
  ['YPT', 'YPT Current'],
  ['HAZ_WX', 'Hazardous Weather'],
  ['BALOO', 'BALOO (Cub Outdoor)'],
  ['IOLS', 'IOLS'],
  ['EMT_WFA', 'EMT / RN / WFA'],
  ['RANGEMASTER', 'Rangemaster'],
  ['STCA_5YR', '5-Yr Short-Term Camp Admin'],
];

const urlParams = new URLSearchParams(window.location.search);
const eventBoardParam = (urlParams.get('eventBoard') || '').trim().toUpperCase();
const volunteerBoardParam = (urlParams.get('volunteerBoard') || '').trim().toUpperCase();
const guestRoomParam = (urlParams.get('judgeRoom') || '').trim().toUpperCase();
const rawStationParam = (urlParams.get('station') || 'Station 1').trim();
let guestStationSelected = VALID_STATIONS.includes(rawStationParam) ? rawStationParam : 'Station 1';

const DEFAULT_SCENARIOS = [
  { id: 'sc-1', title: '1. Compound Tibia Fracture & Trail Shock', prompt: 'Hiker slipped 8 ft down wet rocks; lower leg angulated with pale, clammy skin.', moulage: 'Torn sock, rigid shin splint padding, pale face powder.', supplies: 'SAM/board splints, cravats, trauma dressing, blanket.', rubricKey: 'Scene check (20) • Direct pressure + splint immobilized above/below joint + shock warmth (40) • Calm patrol delegation (20) • EMS brief (20).' },
  { id: 'sc-2', title: '2. Severe Arterial Forearm Bleed', prompt: 'Scout carving camp gadget lacerated forearm; bright red spurting blood.', moulage: 'Red stage gel along forearm sleeve; anxious rapid breathing.', supplies: 'Nitrile gloves, gauze pads, roller bandage, commercial tourniquet Trainer.', rubricKey: 'BSI gloves & scene safe (20) • Firm direct pressure, pressure dressing & tourniquet placement high/tight if uncontrolled (40) • Shock care & teamwork (20) • 911 handoff (20).' },
  { id: 'sc-3', title: '3. Hypothermia & Wet Cold Exposure', prompt: 'November rainstorm; hiker shivering uncontrollably, fumbling pack buckles, slurred words.', moulage: 'Damp outer jacket, shivering cues, confused answers.', supplies: 'Tarp/ground pad, dry wool/fleece layer, sleeping bag, warm sweet drink.', rubricKey: 'Move out of wind/wet (20) • Strip wet cotton, insulate from ground, warm core gradually—no rough rubbing (40) • Patrol coordination (20) • Evac decision (20).' },
  { id: 'sc-4', title: '4. Heat Exhaustion vs. Heat Stroke Triage', prompt: 'July Day Camp setup; volunteer dizzy, hot red skin, pulse racing, confused on day of week.', moulage: 'Water mist or dry hot-skin cue card, disoriented speech.', supplies: 'Shade tarp, water bottles, cold packs (neck/armpits/groin), fan.', rubricKey: 'Recognize life-threatening Heat Stroke red flags (20) • Immediate 911 + rapid active cooling in shade (40) • Patrol roles (20) • Continuous airway monitoring (20).' },
  { id: 'sc-5', title: '5. Anaphylaxis & Bee-Sting Airway Triage', prompt: 'Scout stung near yellowjacket nest; hives on neck, hoarse voice, carries prescribed EpiPen trainer.', moulage: 'Red hive marks on neck/wrist, wheezing acting prompt, trainer auto-injector.', supplies: 'EpiPen trainer, AHMR emergency card, blanket.', rubricKey: 'Verify scene clear of swarm & call 911 (20) • Assist victim with prescribed EpiPen outer thigh (hold 3-10s) & monitor breathing (40) • Calm reassurance (20) • Log time of dose for EMS (20).' },
  { id: 'sc-6', title: '6. Camp-Stove Flash & 2nd-Degree Forearm Burn', prompt: 'Backpacking stove flare-up blistered 4-inch patch on cook’s forearm.', moulage: 'Redness + faux blister wax on forearm (stove already off).', supplies: 'Cool potable water, sterile non-stick gauze, loose wrap.', rubricKey: 'Confirm fuel valve off / scene safe (20) • Cool with clean water 10+ min—never pop blisters or apply butter/ice—loose sterile dry dressing (40) • Shock & comfort (20) • Medical check (20).' },
  { id: 'sc-7', title: '7. Fall from Boulders — C-Spine Precaution', prompt: 'Climber fell backward 6 ft landing on shoulders; complains of neck pain and tingling fingers.', moulage: 'Lying supine beside pack, alert but neck tender.', supplies: 'Blankets for warmth, trauma kit, notepad for vitals.', rubricKey: 'Immediate manual head/neck stabilization—DO NOT move victim unless hazard (20) • ABCs, CMS finger/toe check, keep warm (40) • Dedicated caller for 911 (20) • Clear EMS directions (20).' },
  { id: 'sc-8', title: '8. Impaled Stick in Palm / Thigh Stabilization', prompt: 'Scout tripped carrying firewood; 5-inch branch splinter impaled in palm.', moulage: 'Doweling taped upright to palm pad with red theatrical gel.', supplies: 'Bulky gauze rolls, cravats, roller bandage, sling.', rubricKey: 'BSI gloves + NEVER remove impaled object (20) • Stabilize object in place with bulky donut/rolls & bandage securely (40) • Treat for shock (20) • Urgent transport plan (20).' },
  { id: 'sc-9', title: '9. Diabetic Hypoglycemia on Morning Hike', prompt: 'Scout with Type 1 diabetes skipped breakfast; shaky, sweaty, irritable, still able to swallow.', moulage: 'Medical ID bracelet tag, pale/sweaty acting prompt.', supplies: 'Glucose tablets / juice pouch, snack, first-aid log.', rubricKey: 'Spot Medical ID & rule of 15 (20) • Give 15-20g fast sugar while conscious/able to swallow, recheck in 15m (40) • Buddy support (20) • Adult/medical escalation if no improvement (20).' },
  { id: 'sc-10', title: '10. Timber Rattlesnake Bite on Trail', prompt: 'Hiker stepped over log on Appalachian ridge; two puncture marks on calf with swelling.', moulage: 'Two red dots + marker swelling ring on lower leg.', supplies: 'Marker pen, clean dressing, splint/immobilizer, watch.', rubricKey: 'Back patrol away from snake—no cutting, sucking, ice, or tourniquet (20) • Remove tight boots/jewelry, mark swelling edge w/ time, keep limb immobilized at/below heart (40) • Carry/911 plan (20) • Calm vitals (20).' },
  { id: 'sc-11', title: '11. Choking Adult -> Unresponsive CPR & AED', prompt: 'Adult leader clutching throat at cracker barrel, cannot cough or speak, then lowers to mat.', moulage: 'CPR manikin + AED trainer staged beside picnic table.', supplies: 'CPR manikin, barrier mask, AED trainer.', rubricKey: 'Abdominal thrusts while responsive, then immediate 911 + AED request (20) • High-quality chest compressions (100-120/min, 2 in) & prompt AED pad placement (40) • Smooth compressor switch (20) • EMS handoff (20).' },
  { id: 'sc-12', title: '12. Multi-Victim Washout (Championship Tie-Breaker)', prompt: 'Flash storm washed out footbridge: Victim A screaming w/ sprained ankle; Victim B quiet w/ heavy leg bleed; Victim C shivering.', moulage: '3 volunteer victims spaced 12 ft apart.', supplies: 'Full patrol trail first-aid kit, blankets, splints.', rubricKey: 'Rapid START triage—prioritize silent arterial bleeder (Victim B) over loud walking-wounded (20) • Simultaneous bleed control, hypothermia wrap & ankle splint (40) • Patrol Leader command (20) • Multi-patient 911 report (20).' }
];

const DEFAULT_VENUES = [
  { id: 'ven-hmsr', name: 'Hawk Mountain Scout Reservation (HMSR)', address: '402 Blue Mountain Rd, Schuylkill Haven, PA 17972', capacity: '500+ Outdoor / Pavilions & Dining Hall', rainBackup: 'Dining Hall, Handicraft Pavilions & Admin Buildings', coiNotes: 'Council-owned camp — reserve 12-18m ahead via Abby Rose Wertman (ext. 1233) & Cole Mitchell / Camping Support (ext. 1218).', nearestEr: 'Lehigh Valley Hospital–Schuylkill (Pottsville)', notes: 'Flagship council camp for Cub Fall/Spring Events & outdoor First Aid Meet stations (Outdoor Program: Andrew Nam, ext. 1225).' },
  { id: 'ven-hmc', name: 'Beaver Family Service Center (Hawk Mountain Council)', address: '5027 Pottsville Pike, Reading, PA 19605', capacity: '45–80 Conference / Training Rooms • Scout Shop On-Site', rainBackup: 'Indoor climate-controlled rooms', coiNotes: 'Main Line (610) 926-3406 — reserve room calendar via Abby Rose Wertman (ext. 1233) or Cole Mitchell (ext. 1218).', nearestEr: 'Penn State Health St. Joseph / Reading Hospital', notes: 'Council HQ & Scout Shop (Victoria Krott, ext. 1210; Accounting: Linda Preston, ext. 1212).' },
  { id: 'ven-oley', name: 'Oley Valley Fairgrounds / Community Hall', address: '26 Jefferson St, Oley, PA 19547', capacity: '250+ Indoor Hall & Fairground Pavilions', rainBackup: 'Main Exhibition Hall & Covered Pavilions', coiNotes: 'Request HMC Certificate of Insurance (COI) 60 days prior naming host association.', nearestEr: 'Tower Health Reading Hospital (West Reading)', notes: 'Central Frontier District hub with ample flat parking for Pinewood Derby track trailer.' },
  { id: 'ven-gym', name: 'Frontier School Gymnasium / Fire Company Hall (Template)', address: 'Frontier District, Berks County, PA', capacity: '200+ Gym Floor w/ Bleachers & PA', rainBackup: '100% Indoor Gymnasium', coiNotes: 'Submit School District / Fire Co. facility form + HMC COI at -90 days.', nearestEr: 'Tower Health Reading Hospital', notes: 'Confirm 120V power near finish line for electronic Pinewood timer + pit table outlets.' }
];

const DEFAULT_PINS = [
  { id: 'pin-hmsr-hq', venueId: 'ven-hmsr', label: 'Frontier HQ & Check-In', category: 'HQ', xPct: 0.22, yPct: 0.26 },
  { id: 'pin-hmsr-med', venueId: 'ven-hmsr', label: 'EMT / Health Officer', category: 'MEDICAL', xPct: 0.36, yPct: 0.30 },
  { id: 'pin-hmsr-s1', venueId: 'ven-hmsr', label: 'Station Bays 1–3', category: 'STATION', xPct: 0.58, yPct: 0.44 },
  { id: 'pin-hmsr-s2', venueId: 'ven-hmsr', label: 'Station Bays 4–5', category: 'STATION', xPct: 0.76, yPct: 0.62 },
  { id: 'pin-hmsr-rain', venueId: 'ven-hmsr', label: 'Dining Hall Rain Shelter', category: 'SHELTER', xPct: 0.45, yPct: 0.74 },
  { id: 'pin-oley-hq', venueId: 'ven-oley', label: 'HQ Registration Desk', category: 'HQ', xPct: 0.20, yPct: 0.30 },
  { id: 'pin-oley-track', venueId: 'ven-oley', label: '4-Lane Pinewood Track & Timer', category: 'TRACK', xPct: 0.52, yPct: 0.50 },
  { id: 'pin-oley-pit', venueId: 'ven-oley', label: '5.00 oz Scale & Pit Repair', category: 'STATION', xPct: 0.34, yPct: 0.66 },
  { id: 'pin-oley-park', venueId: 'ven-oley', label: 'Track Trailer Unload & Parking', category: 'PARKING', xPct: 0.82, yPct: 0.28 },
  { id: 'pin-hmc-hq', venueId: 'ven-hmc', label: 'Conference Room Check-In', category: 'HQ', xPct: 0.30, yPct: 0.40 },
  { id: 'pin-hmc-shop', venueId: 'ven-hmc', label: 'Scout Shop (ext. 1210)', category: 'STATION', xPct: 0.70, yPct: 0.55 },
  { id: 'pin-gym-hq', venueId: 'ven-gym', label: 'Gym Lobby Check-In & Scale', category: 'HQ', xPct: 0.22, yPct: 0.48 },
  { id: 'pin-gym-track', venueId: 'ven-gym', label: 'Center-Court Derby Track', category: 'TRACK', xPct: 0.54, yPct: 0.50 },
  { id: 'pin-gym-tv', venueId: 'ven-gym', label: 'Gym-TV Live Leaderboard', category: 'STATION', xPct: 0.80, yPct: 0.32 }
];

const DEFAULT_PROCUREMENT = [
  { id: 'proc-fall-patch', title: 'Cub Scout Fall Event 3" Embroidered Patch', activityCategory: 'CUB_FALL', specNotes: '3.0" round, 100% embroidered, merrowed border', neededQuantity: 0, onHandCarryover: 0, unitCost: 0, artworkCutoffDays: 45, status: 'SPEC_DRAFT' },
  { id: 'proc-derby-trophies', title: 'District Pinewood Derby Speed Trophies & Design Ribbons', activityCategory: 'PINEWOOD_DERBY', specNotes: '1st-3rd District Speed + 3 Design Awards + Patches', neededQuantity: 0, onHandCarryover: 0, unitCost: 0, artworkCutoffDays: 45, status: 'SPEC_DRAFT' },
  { id: 'proc-first-aid-awards', title: 'First Aid Meet Patrol Flag Streamers & Top-3 Plaques', activityCategory: 'FIRST_AID_MEET', specNotes: 'Troop/Patrol flag ribbon streamers + 1st/2nd/3rd plaques', neededQuantity: 0, onHandCarryover: 0, unitCost: 0, artworkCutoffDays: 45, status: 'SPEC_DRAFT' },
  { id: 'proc-spring-patch', title: 'Cub Scout Spring Event 3" Activity Crest', activityCategory: 'CUB_SPRING', specNotes: '3.0" custom Frontier District outdoor crest • -45d cutoff', neededQuantity: 0, onHandCarryover: 0, unitCost: 0, artworkCutoffDays: 45, status: 'SPEC_DRAFT' }
];

const DEFAULT_CONTACTS = [
  { id: 'frontier-district-chair', roleTitle: 'Frontier District Chair', relationship: 'Frontier District Key 3', personName: 'Randy Michael Harders', phone: '', email: '', notes: 'Frontier District Key 3 • District Committee & Nominating alignment' },
  { id: 'district-executive', roleTitle: 'Frontier District Executive', relationship: 'Frontier District & Beaver Family Service Center', personName: 'Abby Rose Wertman', phone: '(610) 926-3406 ext. 1233', email: '', notes: 'Frontier Key 3 & DE • Registration setup, facility reservations, COI & accounting codes' },
  { id: 'district-commissioner', roleTitle: 'Frontier District Commissioner', relationship: 'Frontier District Key 3', personName: 'Andrew Rimby', phone: '', email: '', notes: 'Frontier Key 3 • 2nd Wednesday Roundtable announcements & Commissioner unit word-of-mouth' },
  { id: 'district-vc-program', roleTitle: 'Frontier District Vice-Chair', relationship: 'Frontier District Leadership', personName: 'Mandy Diana Hinkel', phone: '', email: '', notes: 'Responsible To & Supported By • Frontier District program & committee alignment' },
  { id: 'frontier-activities-chair', roleTitle: 'Activities Committee Chair', relationship: 'Frontier District Committee Chair', personName: 'Chad Geist', phone: '', email: '', notes: 'Frontier District Activities Lead (BSA ID 14690091) • Cubs, First Aid Meet & Day Camp' },
  { id: 'frontier-camping-chair', roleTitle: 'Camping Committee Chair', relationship: 'Frontier District Committee Chair', personName: 'Rudolph Clay Mayrhofer', phone: '', email: '', notes: 'Frontier outdoor camping partner, camporee & HMSR coordination' },
  { id: 'frontier-advancement-chair', roleTitle: 'Advancement Committee Chair', relationship: 'Frontier District Committee Chair', personName: 'Dudley Edward Snyder', phone: '', email: '', notes: 'Rank & First Aid merit badge tie-ins for district activities' },
  { id: 'frontier-membership-chair', roleTitle: 'Membership Committee Chair', relationship: 'Frontier District Committee Chair', personName: 'Elizabeth Jane Witters', phone: '', email: '', notes: 'Pack & Troop recruiting tie-ins and unit attendance outreach' },
  { id: 'frontier-training-chair', roleTitle: 'Training Committee Chair', relationship: 'Frontier District Committee Chair', personName: 'Andrew Clifford Heizmann', phone: '', email: '', notes: 'YPT, SAFE, BALOO, IOLS & Short-Term Camp Administrator training readiness' },
  { id: 'district-ambassador', roleTitle: 'District Ambassador', relationship: 'Frontier District Promotion Partner', personName: '', phone: '', email: '', notes: 'Co-promotes flyers, social/email pushes & unit attendance drives' },
  { id: 'day-camp-lead', roleTitle: 'District Day Camp Lead', relationship: 'Frontier District Day Camp Partner', personName: '', phone: '', email: '', notes: 'Coordinates supplemental Day Camp operations, stations & volunteer asks' },
  { id: 'council-activities-chair', roleTitle: 'Council Activities Chair', relationship: 'Hawk Mountain Council Committee', personName: '', phone: '', email: '', notes: '18-month activity date approvals & Council Activities Committee alignment' },
  { id: 'hmc-ceo', roleTitle: 'CEO / Scout Executive', relationship: 'Beaver Family Service Center Staff', personName: 'Andrew Nam', phone: '(610) 926-3406 ext. 1225', email: '', notes: 'Hawk Mountain Council Scout Executive; also Interim Outdoor Program Director (ext. 1225)' },
  { id: 'hmc-outdoor-program', roleTitle: 'Outdoor Program Director (Interim)', relationship: 'Beaver Family Service Center Staff', personName: 'Andrew Nam (interim)', phone: '(610) 926-3406 ext. 1225', email: '', notes: 'Council outdoor program, camp properties & Council Activities support' },
  { id: 'hmc-field-director', roleTitle: 'Field Director', relationship: 'Beaver Family Service Center Staff', personName: 'Brennan Malenovitch', phone: '(610) 926-3406 ext. 1224', email: '', notes: 'Field service leadership; also Interim Outreach Executive (ext. 1224)' },
  { id: 'hmc-accounting', roleTitle: 'Accounting Manager', relationship: 'Beaver Family Service Center Staff', personName: 'Linda Preston', phone: '(610) 926-3406 ext. 1212', email: '', notes: 'Event budget accounting codes, receipts, reimbursements & no-deficit closeout' },
  { id: 'hmc-camping-support', roleTitle: 'Office Manager / Camping Support', relationship: 'Beaver Family Service Center Staff', personName: 'Cole Mitchell', phone: '(610) 926-3406 ext. 1218', email: '', notes: 'HMSR & camp facility reservations, COI certificates & Beaver Family Service Center rooms' },
  { id: 'hmc-scout-shop-reg', roleTitle: 'Scout Shop Lead / Registration Support', relationship: 'Beaver Family Service Center Staff', personName: 'Victoria Krott', phone: '(610) 926-3406 ext. 1210', email: '', notes: 'Black Pug / online registration setup, patches, ribbons, Pinewood kits & trophies' },
  { id: 'hmc-unit-growth', roleTitle: 'Unit Growth Executive', relationship: 'Beaver Family Service Center Staff', personName: 'Sarah Sechrist', phone: '(610) 926-3406 ext. 1221', email: '', notes: 'Unit growth & membership support across Hawk Mountain Council' },
  { id: 'hmc-summer-camp', roleTitle: 'Black Rock DE / Summer Camp Director', relationship: 'Beaver Family Service Center Staff', personName: 'David McKeown', phone: '(610) 926-3406 ext. 1217', email: '', notes: 'HMSR Summer Camp Director & Black Rock District Executive' },
  { id: 'hmc-development', roleTitle: 'Development Director', relationship: 'Beaver Family Service Center Staff', personName: 'Ann Brugger', phone: '(610) 926-3406 ext. 1216', email: '', notes: 'Council development, sponsorships & community donor relations' },
  { id: 'hmc-outreach', roleTitle: 'Outreach Executive (Interim)', relationship: 'Beaver Family Service Center Staff', personName: 'Brennan Malenovitch (interim)', phone: '(610) 926-3406 ext. 1224', email: '', notes: 'Council outreach initiatives & community partnerships' }
];

function mergeLeadershipContacts(savedList = []) {
  if (!Array.isArray(savedList) || savedList.length === 0) return DEFAULT_CONTACTS;
  const byId = new Map(savedList.map((c) => [c.id, c]));
  const legacyNames = new Set(['Abby Wertman', 'Andy Rimby']);
  const merged = DEFAULT_CONTACTS.map((def) => {
    const saved = byId.get(def.id);
    if (!saved) return def;
    const upgradedName = (!saved.personName || legacyNames.has(saved.personName)) ? def.personName : saved.personName;
    return {
      ...def,
      personName: upgradedName,
      phone: saved.phone || def.phone,
      email: saved.email || def.email,
      notes: saved.notes || def.notes,
    };
  });
  const defaultIds = new Set(DEFAULT_CONTACTS.map((c) => c.id));
  const extras = savedList.filter((c) => c?.id && !defaultIds.has(c.id));
  return [...merged, ...extras];
}

function formatDialTelHref(phone = '') {
  const m = String(phone).trim().match(/^(.*?)\s*(?:[-–—•,]?\s*)?(?:ext\.?|extension|x)\s*(\d+)\s*$/i);
  if (m) {
    const base = m[1].replace(/[^\d+]/g, '');
    const ext = m[2].replace(/\D/g, '');
    if (base && ext) return `tel:${base},${ext}`;
  }
  return `tel:${String(phone).replace(/[^\d+,;#*]/g, '')}`;
}

function generateRoomCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const arr = new Uint8Array(8);
  window.crypto.getRandomValues(arr);
  return 'FM' + Array.from(arr, (b) => chars[b % chars.length]).join('');
}

function shiftClockLabel(clock = '9:45 AM', addMin = 25) {
  const m = String(clock).trim().match(/^(\d{1,2}):(\d{2})\s*(AM|PM)$/i);
  if (!m) return clock;
  let hr = Number(m[1]) % 12;
  if (m[3].toUpperCase() === 'PM') hr += 12;
  let total = (hr * 60 + Number(m[2]) + addMin + 1440) % 1440;
  const newHr24 = Math.floor(total / 60);
  const newMin = total % 60;
  const ampm = newHr24 >= 12 ? 'PM' : 'AM';
  const newHr12 = newHr24 % 12 || 12;
  return `${newHr12}:${String(newMin).padStart(2, '0')} ${ampm}`;
}

function generatePerfectNHeats(cars = [], laneCount = 4) {
  const eligible = cars.filter((c) => c.passedInspection !== false && String(c.carNumber || '').trim());
  const n = eligible.length;
  if (n === 0) return [];
  if (n < laneCount) {
    return Array.from({ length: laneCount }, (_, h) => {
      const laneMap = new Map();
      eligible.forEach((car, idx) => {
        const ln = ((idx + h) % laneCount) + 1;
        laneMap.set(ln, String(car.carNumber).trim());
      });
      const lanes = [];
      for (let ln = 1; ln <= laneCount; ln += 1) {
        if (laneMap.has(ln)) lanes.push({ laneNumber: ln, carNumber: laneMap.get(ln), finishPlace: 0, elapsedSec: 0 });
      }
      return { heatNumber: h + 1, lanes, completed: false };
    });
  }
  const golomb = [0, 1, 3, 6].slice(0, laneCount);
  const uniqueMods = new Set(golomb.map((g) => g % n));
  const offsets = uniqueMods.size === laneCount ? golomb : Array.from({ length: laneCount }, (_, i) => i);
  return Array.from({ length: n }, (_, h) => ({
    heatNumber: h + 1,
    completed: false,
    lanes: offsets.map((off, idx) => ({
      laneNumber: idx + 1,
      carNumber: String(eligible[(h + off) % n].carNumber).trim(),
      finishPlace: 0,
      elapsedSec: 0,
    })),
  }));
}

function applyElectronicTimerToHeat(heat, rawLine) {
  const nums = Array.from(String(rawLine).matchAll(/\d+\.\d+/g))
    .map((m) => Number(m[0]))
    .filter((v) => v > 0.5 && v < 30);
  if (!nums.length) return null;
  const withTimes = heat.lanes.map((ln, idx) => ({
    ...ln,
    elapsedSec: nums[idx] ?? ln.elapsedSec ?? 0,
  }));
  const ranked = withTimes.filter((l) => l.elapsedSec > 0).sort((a, b) => a.elapsedSec - b.elapsedSec);
  const finalLanes = withTimes.map((ln) => {
    if (ln.elapsedSec <= 0) return ln;
    const pl = ranked.findIndex((r) => r.laneNumber === ln.laneNumber) + 1;
    return { ...ln, finishPlace: Math.max(1, pl) };
  });
  return {
    ...heat,
    lanes: finalLanes,
    completed: finalLanes.some((l) => l.finishPlace > 0),
  };
}

function computePerfectNStandings(cars = [], heats = []) {
  if (!cars.length) return [];
  const maxLanes = Math.max(4, ...heats.map((h) => (h.lanes || []).length));
  const byKey = new Map(cars.map((c) => [String(c.carNumber).trim().toLowerCase(), c]));
  const runs = new Map(cars.map((c) => [String(c.carNumber).trim().toLowerCase(), []]));
  heats.forEach((h) => {
    const pos = (h.lanes || []).filter((l) => l.elapsedSec > 0).sort((a, b) => a.elapsedSec - b.elapsedSec);
    (h.lanes || []).forEach((ln) => {
      const k = String(ln.carNumber || '').trim().toLowerCase();
      const pl = ln.finishPlace > 0 ? ln.finishPlace : (ln.elapsedSec > 0 ? pos.findIndex((x) => x.laneNumber === ln.laneNumber) + 1 : 0);
      if (pl > 0 || ln.elapsedSec > 0) {
        if (!runs.has(k)) runs.set(k, []);
        runs.get(k).push({ ...ln, finishPlace: pl });
      }
    });
  });
  return Array.from(runs.entries()).map(([k, list]) => {
    const meta = byKey.get(k) || { carNumber: list[0]?.carNumber || k, unitLabel: 'Pack', rankLabel: 'Cub' };
    const scored = list.filter((r) => r.finishPlace > 0);
    const points = scored.reduce((acc, r) => acc + Math.max(1, maxLanes - r.finishPlace + 1), 0);
    const times = list.map((r) => Number(r.elapsedSec) || 0).filter((t) => t > 0);
    const averageSec = times.length ? times.reduce((a, b) => a + b, 0) / times.length : 0;
    return {
      carNumber: meta.carNumber,
      unitLabel: meta.unitLabel,
      rankLabel: meta.rankLabel || 'Cub',
      heatsRun: scored.length,
      points,
      averageSec,
    };
  }).sort((a, b) =>
    b.points - a.points ||
    ((a.averageSec || 999) - (b.averageSec || 999)) ||
    String(a.carNumber).localeCompare(String(b.carNumber))
  );
}

function generateStationRotationGrid(cfg) {
  const stations = (cfg?.stationNames || []).map((s) => s.trim()).filter(Boolean);
  const groups = (cfg?.groupLabels || []).map((g) => g.trim()).filter(Boolean);
  if (!stations.length || !groups.length) return [];
  const blockMin = Math.min(120, Math.max(10, Number(cfg.blockMinutes) || 25));
  const passMin = Math.min(30, Math.max(0, Number(cfg.passingMinutes) ?? 5));
  const stride = blockMin + passMin;
  return stations.map((_, p) => {
    const startClock = shiftClockLabel(cfg.startClock || '9:45 AM', p * stride);
    const endClock = shiftClockLabel(startClock, blockMin);
    const assignments = groups.map((grp, gIdx) => ({
      group: grp,
      station: stations[(gIdx + p) % stations.length],
    }));
    return { periodNumber: p + 1, startClock, endClock, assignments };
  });
}

function generateEventBoardCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const arr = new Uint8Array(8);
  window.crypto.getRandomValues(arr);
  return 'EB' + Array.from(arr, (b) => chars[b % chars.length]).join('');
}

function speakBrowserPa(announcement = '') {
  const clean = String(announcement || '').trim();
  if (!clean || typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  try {
    window.speechSynthesis.cancel();
    const u = new SpeechSynthesisUtterance(clean);
    u.lang = 'en-US';
    u.rate = 0.97;
    window.speechSynthesis.speak(u);
  } catch (e) {
    console.warn('Browser PA unavailable:', e);
  }
}

function formatActiveWeatherHoldBanner(lastEpochMs = 0) {
  const epoch = Number(lastEpochMs) || 0;
  if (epoch <= 0) return '';
  const endMs = epoch + 30 * 60 * 1000;
  const remSec = Math.floor((endMs - Date.now()) / 1000);
  if (remSec <= 0) return '';
  const mins = Math.floor(remSec / 60);
  const secs = remSec % 60;
  const clearTime = new Date(endMs).toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' });
  return `⚡ 30m Weather Hold: ${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')} left (All-Clear ${clearTime})`;
}

function computeHospitalityPlan(youthCount = 0, adultCount = 0, dietaryNotes = '', eventHours = 4) {
  const safeYouth = Math.max(0, Number(youthCount) || 0);
  const safeAdults = Math.max(0, Number(adultCount) || 0);
  const total = safeYouth + safeAdults;
  const hrs = Math.min(12, Math.max(2, Number(eventHours) || 4));
  const waterGallons = total > 0 ? Math.max(3, Math.ceil(total * hrs * 0.13)) : 0;
  const fiveGalIgloosNeeded = Math.ceil(waterGallons / 5);
  const adultCoffeeCups = Math.ceil(safeAdults * 1.6);
  const allergyBreakdown = {};
  ['Peanut', 'Tree Nut', 'Gluten', 'Dairy', 'Vegetarian'].forEach((flag) => {
    const m = String(dietaryNotes || '').match(new RegExp(`(\\d+)\\s+${flag}`, 'i'));
    const cnt = m ? Number(m[1]) : (new RegExp(flag, 'i').test(String(dietaryNotes || '')) ? 1 : 0);
    if (cnt > 0) allergyBreakdown[flag] = cnt;
  });
  const dedicatedAllergySafePacks = Object.values(allergyBreakdown).reduce((a, b) => a + b, 0);
  const estimatedCostUsd = safeAdults * 2.25 + total * 1.85 + dedicatedAllergySafePacks * 1.5;
  return {
    totalParticipants: total,
    youthCount: safeYouth,
    adultAndStaffCount: safeAdults,
    waterGallons,
    fiveGalIgloosNeeded,
    adultCoffeeCups,
    allergyBreakdown,
    dedicatedAllergySafePacks,
    estimatedCostUsd,
  };
}

function secondWednesdayOfMonth(year, monthIndex0) {
  const first = new Date(year, monthIndex0, 1, 12, 0, 0);
  const firstDow = first.getDay(); // 0=Sun..3=Wed
  const offsetToFirstWed = (3 - firstDow + 7) % 7;
  const dayNum = 1 + offsetToFirstWed + 7; // 8..14
  return new Date(year, monthIndex0, dayNum, 12, 0, 0);
}

function computeSecondWednesdaySchedule(now = new Date()) {
  const todayMidnight = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 12, 0, 0);
  let y = todayMidnight.getFullYear();
  let m = todayMidnight.getMonth();
  if (secondWednesdayOfMonth(y, m) < todayMidnight) {
    m += 1;
    if (m > 11) { m = 0; y += 1; }
  }
  const upcomingSix = [];
  for (let i = 0; i < 6; i += 1) {
    const tm = m + i;
    const ty = y + Math.floor(tm / 12);
    const d = secondWednesdayOfMonth(ty, tm % 12);
    upcomingSix.push(d.toISOString().slice(0, 10));
  }
  const nextDateObj = secondWednesdayOfMonth(y, m);
  const daysUntil = Math.max(0, Math.round((nextDateObj - todayMidnight) / 86400000));
  return { nextDate: upcomingSix[0], daysUntil, upcomingSix };
}

function evaluateMemberYpt(member, refDateStr = '') {
  const gate = refDateStr || new Date(Date.now() + 90 * 86400000).toISOString().slice(0, 10);
  const ypt = String(member.yptExpirationDate || '').trim();
  const spec = String(member.specialtyCertExpirationDate || '').trim();
  const tags = Array.isArray(member.credentialTags) ? member.credentialTags : [];
  if (ypt && ypt < gate) return { cls: 'urgent', badge: `YPT Expires ${ypt}` };
  if (spec && spec < gate) return { cls: 'urgent', badge: `Cert Expires ${spec}` };
  if (!ypt && !tags.includes('YPT')) return { cls: 'warn', badge: 'Verify YPT' };
  return { cls: 'good', badge: ypt ? `Cleared ✓ (thru ${ypt})` : 'Cleared ✓' };
}

function buildDefaultState() {
  const year = 2027;
  return {
    schemaVersion: 5,
    updatedAtEpochMs: Date.now(),
    selectedCycleYear: year,
    privacyShieldActive: false,
    profile: {
      name: 'Chad D. Geist',
      bsaId: '14690091',
      roleTitle: 'District Activities Lead',
      districtName: 'Frontier District',
      councilName: 'Hawk Mountain Council',
      councilAddress: 'Beaver Family Service Center, 5027 Pottsville Pike, Reading, PA 19605',
      termYear: '2027',
      nominatingAppointedDate: ''
    },
    leadershipContacts: DEFAULT_CONTACTS,
    frontierUnits: [
      { id: 'pack-307', unitLabel: 'Pack 307', unitType: 'PACK' },
      { id: 'pack-333', unitLabel: 'Pack 333', unitType: 'PACK' },
      { id: 'pack-358', unitLabel: 'Pack 358', unitType: 'PACK' },
      { id: 'pack-585', unitLabel: 'Pack 585', unitType: 'PACK' },
      { id: 'troop-358', unitLabel: 'Troop 358', unitType: 'TROOP' },
      { id: 'troop-585', unitLabel: 'Troop 585', unitType: 'TROOP' },
      { id: 'troop-377', unitLabel: 'Troop 377', unitType: 'TROOP' }
    ],
    activities: [
      { id: `cub-fall-${year}`, title: 'Cub Scout Fall Event', track: 'CUB_SCOUTS', categoryKey: 'CUB_FALL', cycleYear: year, seasonLabel: 'Fall', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 40, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', aarKeep: '', aarFix: '', unitParticipation: {}, runOfShow: [], checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `cub-pinewood-${year}`, title: 'District Pinewood Derby', track: 'CUB_SCOUTS', categoryKey: 'PINEWOOD_DERBY', cycleYear: year, seasonLabel: 'Winter / Spring', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 50, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', aarKeep: '', aarFix: '', unitParticipation: {}, runOfShow: [], checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `cub-spring-${year}`, title: 'Cub Scout Spring Event', track: 'CUB_SCOUTS', categoryKey: 'CUB_SPRING', cycleYear: year, seasonLabel: 'Spring', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 40, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', aarKeep: '', aarFix: '', unitParticipation: {}, runOfShow: [], checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `bsa-first-aid-${year}`, title: 'Scouts BSA First Aid Meet', track: 'SCOUTS_BSA', categoryKey: 'FIRST_AID_MEET', cycleYear: year, seasonLabel: 'Fall', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 45, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', aarKeep: '', aarFix: '', unitParticipation: {}, runOfShow: [], checklist: [{ id: '1', title: 'Lock Fall date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `day-camp-ops-${year}`, title: 'District Day Camp Operations & Support', track: 'DAY_CAMP', categoryKey: 'DAY_CAMP_OPS', cycleYear: year, seasonLabel: 'Summer', targetDate: '', dateLockStatus: 'DAY_CAMP_COUNCIL', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 60, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', aarKeep: '', aarFix: '', unitParticipation: {}, runOfShow: [], checklist: [{ id: '1', title: 'Sync supplemental stations & volunteers w/ Day Camp Lead', done: false }] }
    ],
    teamMembers: [],
    firstAidMeet: {
      stationName: 'Station 1',
      problemDurationSec: 720,
      activeScenarioTitle: DEFAULT_SCENARIOS[0].title,
      scenarios: DEFAULT_SCENARIOS.map((s) => s.title),
      patrolScores: [],
      importedStationScores: {},
      liveRoom: {
        roomCode: '',
        isOpen: false,
        meetTitle: 'Frontier District Fall First Aid Meet',
        lastSyncedIso: ''
      }
    },
    derbyAndCheckIn: {
      carsPassedInspection: 0,
      carsInPitRepair: 0,
      heatsCompleted: 0,
      currentHeatLabel: 'Scale & Inspection Open',
      unitCheckIns: [],
      derbyCars: [],
      perfectNHeats: [],
      rankHeats: [
        { id: 'dh-lions', rankLabel: 'Lions Rank Heats', timeLabel: '9:30 AM', status: 'QUEUED' },
        { id: 'dh-tigers', rankLabel: 'Tigers Rank Heats', timeLabel: '9:55 AM', status: 'QUEUED' },
        { id: 'dh-wolves', rankLabel: 'Wolves Rank Heats', timeLabel: '10:20 AM', status: 'QUEUED' },
        { id: 'dh-bears', rankLabel: 'Bears Rank Heats', timeLabel: '10:45 AM', status: 'QUEUED' },
        { id: 'dh-webelos', rankLabel: 'Webelos Rank Heats', timeLabel: '11:10 AM', status: 'QUEUED' },
        { id: 'dh-aol', rankLabel: 'Arrow of Light Heats', timeLabel: '11:35 AM', status: 'QUEUED' },
        { id: 'dh-finals', rankLabel: 'Frontier Grand Championship Finals', timeLabel: '12:00 PM', status: 'QUEUED' }
      ],
      awards: [
        { id: 'aw-1', awardTitle: '1st Place District Speed Champion', carNumber: '', unitLabel: '' },
        { id: 'aw-2', awardTitle: '2nd Place District Speed', carNumber: '', unitLabel: '' },
        { id: 'aw-3', awardTitle: '3rd Place District Speed', carNumber: '', unitLabel: '' },
        { id: 'aw-4', awardTitle: 'Best Scout Craftsmanship', carNumber: '', unitLabel: '' },
        { id: 'aw-5', awardTitle: 'Best Paint & Finish', carNumber: '', unitLabel: '' },
        { id: 'aw-6', awardTitle: 'Most Creative / Original Design', carNumber: '', unitLabel: '' }
      ],
      lastWeatherHoldEpochMs: 0
    },
    rotationConfig: {
      stationNames: [
        'Station 1: Archery Range',
        'Station 2: BB / Slingshot',
        'Station 3: Scoutcraft & Knots',
        'Station 4: Nature & Trail Lore',
        'Station 5: First Aid Relay',
        'Station 6: Frontier Field Games'
      ],
      groupLabels: ['Pack 307', 'Pack 333', 'Pack 358', 'Pack 585', 'Den Group E', 'Den Group F'],
      startClock: '9:45 AM',
      blockMinutes: 25,
      passingMinutes: 5,
      activePeriodNumber: 1
    },
    procurementItems: DEFAULT_PROCUREMENT,
    venueMapPins: DEFAULT_PINS,
    expenseLedger: [],
    publicEventBoard: {
      boardCode: '',
      isLive: false,
      focusedActivityId: '',
      lastBroadcastIso: ''
    },
    volunteerShiftBoard: {
      boardCode: '',
      isOpen: false,
      focusedActivityId: '',
      lastSyncedIso: '',
      shifts: [...V700.DEFAULT_VOLUNTEER_SHIFTS],
      pendingClaims: [],
    },
    klondikeDerby: {
      meetTitle: 'Frontier District Klondike Derby & Camporee',
      towns: [...V700.DEFAULT_KLONDIKE_TOWNS],
      patrolRuns: [],
    },
    cubSpringDerby: {
      eventMode: 'RAINGUTTER_REGATTA',
      entries: [],
      matches: [],
    },
    unitBoardSubmissions: [],
    tacticalDispatches: [],
    lastFieldhouseSyncIso: '',
    safetyIncidents: [],
    medicalScenarios: DEFAULT_SCENARIOS,
    venueDirectory: DEFAULT_VENUES,
    dayCampSupport: [
      { id: 'dc-sup-1', title: 'Supplemental Activity Station Lead(s)', category: 'ACTIVITY_STATION', neededCount: 2, filledCount: 0, status: 'OPEN', notes: '' },
      { id: 'dc-sup-2', title: 'Day Camp Operations / Check-In Volunteers', category: 'OPERATIONS', neededCount: 2, filledCount: 0, status: 'OPEN', notes: '' }
    ],
    meetingNotes: [],
    actionItems: [],
    termChecklist: []
  };
}

let appState = buildDefaultState();
let activeTab = 'ACTIVITIES';
let gymTvActive = false;
let gymTvMode = 'FIRST_AID';
let firebaseAppInstance = null;
let auth = null;
let db = null;
let currentUser = null;
let unsubWorkspace = null;
let unsubChairRoom = null;
let subscribedChairRoomCode = '';
let liveRoomSubmissions = [];

// v7.0.0 Server Maps & Workspace Config (/api/maps-config)
let mapsServerConfig = { apiKey: '', mapId: 'DEMO_MAP_ID', googleClientId: '' };

// Guest Station Judge state (?judgeRoom=CODE&station=Station+N)
let guestRoomMeta = null;
let guestRoomLoaded = false;
let guestMySubmissions = [];
let unsubGuestJudge = null;

// Unit Leader Live Event Board state (?eventBoard=CODE — Zero Login Wall to View; Google Sign-In to Check-In/AAR)
let publicBoardDoc = null;
let publicBoardLoaded = false;
let unsubPublicBoard = null;
let unitMySubmissions = [];
let unsubUnitMySubs = null;

// Volunteer Self-Signup Shift Board state (?volunteerBoard=CODE — Zero Login Wall to View; Google Sign-In to Claim)
let publicVolunteerDoc = null;
let publicVolunteerLoaded = false;
let unsubPublicVolunteer = null;
let volunteerMyClaims = [];
let unsubVolunteerMyClaims = null;

// Chair subscriptions for incoming Volunteer Shift Claims & Unit Board Submissions
let unsubChairVolClaims = null;
let subscribedChairVolCode = '';
let unsubChairUnitSubs = null;
let subscribedChairEventCode = '';

function buildPublicEventBoardFirestoreDoc(uid, state, boardCode, focusedActivityId, isLive) {
  const yr = state.selectedCycleYear || 2027;
  const yrActs = (state.activities || []).filter((a) => a.cycleYear === yr);
  const act = (state.activities || []).find((a) => a.id === focusedActivityId) || yrActs[0] || null;
  const weatherHold = formatActiveWeatherHoldBanner(state.derbyAndCheckIn?.lastWeatherHoldEpochMs);
  const slots = generateStationRotationGrid(state.rotationConfig);
  const activeSlot = slots.find((s) => s.periodNumber === (state.rotationConfig?.activePeriodNumber || 1)) || slots[0] || null;
  const derbyStandings = computePerfectNStandings(state.derbyAndCheckIn?.derbyCars || [], state.derbyAndCheckIn?.perfectNHeats || []);
  const faStandings = computeMultiStationStandings(state.firstAidMeet, liveRoomSubmissions);
  const pendingHeats = (state.derbyAndCheckIn?.perfectNHeats || []).filter((h) => !h.completed);
  const venues = state.venueDirectory?.length ? state.venueDirectory : DEFAULT_VENUES;
  const matchedVenue = venues.find((v) => act?.venue && String(act.venue).toLowerCase().includes(v.name.slice(0, 14).toLowerCase())) || venues[0];
  const pins = (state.venueMapPins || DEFAULT_PINS).filter((p) => p.venueId === matchedVenue?.id).slice(0, 20);
  const gpsMeta = V700.lookupVenueGps(matchedVenue?.id || act?.venue || '');
  const klStandings = V700.computeKlondikeStandings(state.klondikeDerby?.patrolRuns || []);
  const spStandings = V700.computeSpringStandings(state.cubSpringDerby || {});
  const activeDispatches = (state.tacticalDispatches || []).filter((d) => !d.resolved).slice(0, 6);

  const boardPayload = {
    districtName: state.profile?.districtName || 'Frontier District',
    councilName: state.profile?.councilName || 'Hawk Mountain Council',
    cycleYear: yr,
    eventTitle: act?.title || 'Frontier District Live Event HQ',
    targetDate: act?.targetDate || '',
    venue: act?.venue || matchedVenue?.name || '',
    registrationUrl: act?.registrationUrl || '',
    weatherHold,
    runOfShow: (act?.runOfShow || []).map((b) => ({ timeLabel: b.timeLabel, title: b.title, done: Boolean(b.done) })),
    activeRotation: activeSlot,
    onTrackHeat: pendingHeats[0] || null,
    onDeckHeat: pendingHeats[1] || null,
    derbyStandings: derbyStandings.slice(0, 8),
    firstAidStandings: faStandings.slice(0, 10).map((s) => ({
      unitLabel: s.unitLabel,
      patrolName: s.patrolName,
      points: s.total,
      stations: s.stations,
    })),
    klondikeStandings: klStandings.slice(0, 10),
    springEventMode: state.cubSpringDerby?.eventMode || 'RAINGUTTER_REGATTA',
    springStandings: spStandings.slice(0, 10),
    activeDispatches,
    venueGps: {
      hqLat: gpsMeta.hqLat,
      hqLon: gpsMeta.hqLon,
      parkingLat: gpsMeta.parkingLat,
      parkingLon: gpsMeta.parkingLon,
      erName: gpsMeta.erName,
      satelliteUrl: V700.buildSatelliteUrl(gpsMeta.hqLat, gpsMeta.hqLon),
      parkingUrl: V700.buildParkingPinUrl(gpsMeta),
      erRouteUrl: V700.buildErDirectionsUrl(gpsMeta),
    },
    siteMapTitle: matchedVenue?.name || '',
    siteMapPins: pins.map((p) => {
      const coord = V700.interpolatePinGps(gpsMeta, Number(p.xPct) || 0.5, Number(p.yPct) || 0.5);
      return { label: p.label, category: p.category, xPct: Number(p.xPct) || 0.5, yPct: Number(p.yPct) || 0.5, lat: coord.lat, lon: coord.lon };
    }),
  };

  return {
    ownerId: uid,
    boardCode,
    eventTitle: String(act?.title || 'Frontier District Live Event HQ').slice(0, 120),
    venueSummary: String(act?.venue || matchedVenue?.name || 'Frontier District').slice(0, 200),
    weatherBanner: String(weatherHold || 'All Frontier Stations Operating Normally').slice(0, 200),
    boardJson: JSON.stringify(boardPayload).slice(0, 78500),
    isLive: Boolean(isLive),
    updatedAt: new Date().toISOString(),
  };
}

function initPublicEventBoardListener() {
  if (!db || !/^[A-Z0-9]{8,16}$/.test(eventBoardParam)) {
    publicBoardLoaded = true;
    publicBoardDoc = null;
    render();
    return;
  }
  if (unsubPublicBoard) {
    unsubPublicBoard();
    unsubPublicBoard = null;
  }
  unsubPublicBoard = onSnapshot(
    doc(db, 'publicEventBoards', eventBoardParam),
    (snap) => {
      publicBoardDoc = snap.exists() ? snap.data() : null;
      publicBoardLoaded = true;
      render();
    },
    () => {
      publicBoardDoc = null;
      publicBoardLoaded = true;
      render();
    }
  );
}

function initPublicVolunteerBoardListener() {
  if (!db || !/^[A-Z0-9]{8,16}$/.test(volunteerBoardParam)) {
    publicVolunteerLoaded = true;
    publicVolunteerDoc = null;
    render();
    return;
  }
  if (unsubPublicVolunteer) {
    unsubPublicVolunteer();
    unsubPublicVolunteer = null;
  }
  unsubPublicVolunteer = onSnapshot(
    doc(db, 'publicVolunteerBoards', volunteerBoardParam),
    (snap) => {
      publicVolunteerDoc = snap.exists() ? snap.data() : null;
      publicVolunteerLoaded = true;
      render();
    },
    () => {
      publicVolunteerDoc = null;
      publicVolunteerLoaded = true;
      render();
    }
  );
}

function handleFirestoreError(error, operationType, path) {
  const u = auth?.currentUser;
  const errInfo = {
    error: error instanceof Error ? error.message : String(error),
    operationType,
    path,
    authInfo: {
      userId: u?.uid ?? null,
      email: u?.email ?? null,
      emailVerified: u?.emailVerified ?? null,
      isAnonymous: u?.isAnonymous ?? null,
      tenantId: u?.tenantId ?? null,
      providerInfo: (u?.providerData || []).map((p) => ({ providerId: p.providerId, email: p.email })),
    },
  };
  console.error('Firestore Error: ', JSON.stringify(errInfo));
  showBanner(`Permission or sync issue (${operationType}). Sign in with your Google account.`);
}

function showBanner(html, isIframeFallback = false) {
  const el = document.getElementById('authNotice');
  el.style.display = 'flex';
  const openLink = isIframeFallback
    ? `<a class="btn-link primary" href="${standaloneUrl.toString()}" target="_blank" rel="noopener noreferrer">Open in Browser to Sign In</a>`
    : '';
  el.innerHTML = `<span>${html}</span>${openLink}`;
}

function syncChairLiveRoomSubscription() {
  if (!db || !currentUser || guestRoomParam || eventBoardParam || volunteerBoardParam) return;
  const code = String(appState.firstAidMeet?.liveRoom?.roomCode || '').trim().toUpperCase();
  if (/^[A-Z0-9]{8,16}$/.test(code)) {
    if (subscribedChairRoomCode !== code || !unsubChairRoom) {
      if (unsubChairRoom) unsubChairRoom();
      subscribedChairRoomCode = code;
      const q = query(
        collection(db, 'liveMeetRooms', code, 'judgeSubmissions'),
        where('roomOwnerId', '==', currentUser.uid)
      );
      unsubChairRoom = onSnapshot(
        q,
        (snap) => {
          liveRoomSubmissions = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          render();
        },
        (err) => console.warn('Live room listener warning:', err?.message || err)
      );
    }
  } else if (unsubChairRoom) {
    unsubChairRoom();
    unsubChairRoom = null;
    subscribedChairRoomCode = '';
    liveRoomSubmissions = [];
  }

  // Subscribe to incoming Volunteer Shift Claims where boardOwnerId == currentUser.uid
  const vCode = String(appState.volunteerShiftBoard?.boardCode || '').trim().toUpperCase();
  if (/^[A-Z0-9]{8,16}$/.test(vCode)) {
    if (subscribedChairVolCode !== vCode || !unsubChairVolClaims) {
      if (unsubChairVolClaims) unsubChairVolClaims();
      subscribedChairVolCode = vCode;
      const vq = query(
        collection(db, 'publicVolunteerBoards', vCode, 'shiftClaims'),
        where('boardOwnerId', '==', currentUser.uid)
      );
      unsubChairVolClaims = onSnapshot(
        vq,
        (snap) => {
          const existingById = new Map((appState.volunteerShiftBoard?.pendingClaims || []).map((c) => [c.id, c]));
          const pulled = snap.docs.map((d) => ({
            id: d.id,
            ...d.data(),
            approvedIntoTeam: Boolean(existingById.get(d.id)?.approvedIntoTeam),
          }));
          appState.volunteerShiftBoard = appState.volunteerShiftBoard || { shifts: [...V700.DEFAULT_VOLUNTEER_SHIFTS], pendingClaims: [] };
          appState.volunteerShiftBoard.pendingClaims = pulled;
          render();
        },
        () => {}
      );
    }
  }

  // Subscribe to incoming Two-Way Unit Gate Check-Ins & AAR Surveys where boardOwnerId == currentUser.uid
  const eCode = String(appState.publicEventBoard?.boardCode || '').trim().toUpperCase();
  if (/^[A-Z0-9]{8,16}$/.test(eCode)) {
    if (subscribedChairEventCode !== eCode || !unsubChairUnitSubs) {
      if (unsubChairUnitSubs) unsubChairUnitSubs();
      subscribedChairEventCode = eCode;
      const eq = query(
        collection(db, 'publicEventBoards', eCode, 'unitSubmissions'),
        where('boardOwnerId', '==', currentUser.uid)
      );
      unsubChairUnitSubs = onSnapshot(
        eq,
        (snap) => {
          const targetId = appState.publicEventBoard?.focusedActivityId || (appState.activities || [])[0]?.id || '';
          let changed = false;
          snap.docs.forEach((d) => {
            if (V700.applyUnitSubmissionToState(appState, { id: d.id, ...d.data() }, targetId)) {
              changed = true;
            }
          });
          if (changed) render();
        },
        () => {}
      );
    }
  }
}

async function initGuestJudgePortal(user) {
  if (!db || !user || !/^[A-Z0-9]{8,16}$/.test(guestRoomParam)) {
    guestRoomLoaded = true;
    guestRoomMeta = null;
    render();
    return;
  }
  try {
    const roomSnap = await getDoc(doc(db, 'liveMeetRooms', guestRoomParam));
    guestRoomMeta = roomSnap.exists() ? roomSnap.data() : null;
    guestRoomLoaded = true;
  } catch (err) {
    handleFirestoreError(err, 'get', `liveMeetRooms/${guestRoomParam}`);
    guestRoomLoaded = true;
  }

  if (unsubGuestJudge) {
    unsubGuestJudge();
    unsubGuestJudge = null;
  }
  if (guestRoomMeta) {
    const q = query(
      collection(db, 'liveMeetRooms', guestRoomParam, 'judgeSubmissions'),
      where('judgeUid', '==', user.uid)
    );
    unsubGuestJudge = onSnapshot(
      q,
      (snap) => {
        guestMySubmissions = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      },
      (err) => handleFirestoreError(err, 'list', `liveMeetRooms/${guestRoomParam}/judgeSubmissions`)
    );
  }
  render();
}

async function initFirebase() {
  if (window.self !== window.top && !eventBoardParam && !volunteerBoardParam) {
    showBanner('Previewing inside an embedded frame — open in a full tab to use Google Sign-In.', true);
  }
  fetch('/api/maps-config')
    .then((r) => (r.ok ? r.json() : null))
    .then((mc) => {
      if (mc) {
        mapsServerConfig = mc;
        render();
      }
    })
    .catch(() => {});

  const res = await fetch('/firebase-applet-config.json');
  if (!res.ok) return;
  const cfg = await res.json();
  firebaseAppInstance = initializeApp(cfg);
  auth = getAuth(firebaseAppInstance);
  db = getFirestore(firebaseAppInstance, cfg.firestoreDatabaseId);

  if (eventBoardParam) {
    initPublicEventBoardListener();
  }
  if (volunteerBoardParam) {
    initPublicVolunteerBoardListener();
  }

  onAuthStateChanged(auth, async (user) => {
    if (unsubWorkspace) { unsubWorkspace(); unsubWorkspace = null; }
    if (unsubChairRoom) { unsubChairRoom(); unsubChairRoom = null; subscribedChairRoomCode = ''; }
    if (unsubChairVolClaims) { unsubChairVolClaims(); unsubChairVolClaims = null; subscribedChairVolCode = ''; }
    if (unsubChairUnitSubs) { unsubChairUnitSubs(); unsubChairUnitSubs = null; subscribedChairEventCode = ''; }
    if (unsubGuestJudge) { unsubGuestJudge(); unsubGuestJudge = null; }
    if (unsubUnitMySubs) { unsubUnitMySubs(); unsubUnitMySubs = null; }
    if (unsubVolunteerMyClaims) { unsubVolunteerMyClaims(); unsubVolunteerMyClaims = null; }

    currentUser = user;
    const authBtn = document.getElementById('authBtn');
    if (!user) {
      V700.clearWorkspaceAccessToken();
      authBtn.textContent = 'Sign in with Google';
      document.getElementById('nativeBridgeNotice').style.display = 'none';
      guestRoomMeta = null;
      guestRoomLoaded = false;
      guestMySubmissions = [];
      unitMySubmissions = [];
      volunteerMyClaims = [];
      render();
      return;
    }

    authBtn.textContent = `Signed in (${user.displayName || user.email || 'Account'}) • Sign Out`;
    document.getElementById('authNotice').style.display = 'none';

    if (eventBoardParam && /^[A-Z0-9]{8,16}$/.test(eventBoardParam)) {
      const uq = query(
        collection(db, 'publicEventBoards', eventBoardParam, 'unitSubmissions'),
        where('submitterUid', '==', user.uid)
      );
      unsubUnitMySubs = onSnapshot(uq, (snap) => {
        unitMySubmissions = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {});
      render();
      return;
    }

    if (volunteerBoardParam && /^[A-Z0-9]{8,16}$/.test(volunteerBoardParam)) {
      const vq = query(
        collection(db, 'publicVolunteerBoards', volunteerBoardParam, 'shiftClaims'),
        where('claimantUid', '==', user.uid)
      );
      unsubVolunteerMyClaims = onSnapshot(vq, (snap) => {
        volunteerMyClaims = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {});
      render();
      return;
    }

    if (guestRoomParam) {
      await initGuestJudgePortal(user);
      return;
    }

    // Native Pixel Deep-Link Bridge (?nativeAuth=1 -> frontieractivities://auth)
    const params = new URLSearchParams(window.location.search);
    if (params.get('nativeAuth') === '1' && user.stsTokenManager?.refreshToken) {
      const deepUrl = new URL('frontieractivities://auth');
      deepUrl.searchParams.set('uid', user.uid);
      deepUrl.searchParams.set('refreshToken', user.stsTokenManager.refreshToken);
      deepUrl.searchParams.set('email', user.email || '');
      deepUrl.searchParams.set('name', user.displayName || '');
      const bridgeEl = document.getElementById('nativeBridgeNotice');
      bridgeEl.style.display = 'flex';
      bridgeEl.innerHTML = `
        <span><strong>Google Account Ready for Pixel Sync!</strong> Tap to link your native Frontier Activities Hub Pixel app:</span>
        <a class="btn-link primary" href="${deepUrl.toString()}">Link Pixel App Now</a>
      `;
    }

    const wsRef = doc(db, 'activitiesWorkspaces', user.uid);
    getDocFromServer(wsRef).catch((e) => {
      if (String(e?.message || '').includes('the client is offline')) {
        console.warn('Offline mode active until connection resumes.');
      }
    });

    unsubWorkspace = onSnapshot(
      wsRef,
      (snap) => {
        if (snap.exists()) {
          const data = snap.data();
          if (data?.payloadJson) {
            try {
              const def = buildDefaultState();
              const parsed = JSON.parse(data.payloadJson);
              const venuesRaw = parsed.venueDirectory?.length ? parsed.venueDirectory : DEFAULT_VENUES;
              appState = {
                ...def,
                ...parsed,
                firstAidMeet: { ...def.firstAidMeet, ...(parsed.firstAidMeet || {}), liveRoom: { ...def.firstAidMeet.liveRoom, ...(parsed.firstAidMeet?.liveRoom || {}) } },
                derbyAndCheckIn: { ...def.derbyAndCheckIn, ...(parsed.derbyAndCheckIn || {}) },
                rotationConfig: { ...def.rotationConfig, ...(parsed.rotationConfig || {}) },
                publicEventBoard: { ...def.publicEventBoard, ...(parsed.publicEventBoard || {}) },
                volunteerShiftBoard: {
                  ...def.volunteerShiftBoard,
                  ...(parsed.volunteerShiftBoard || {}),
                  shifts: parsed.volunteerShiftBoard?.shifts?.length ? parsed.volunteerShiftBoard.shifts : def.volunteerShiftBoard.shifts,
                  pendingClaims: Array.isArray(parsed.volunteerShiftBoard?.pendingClaims) ? parsed.volunteerShiftBoard.pendingClaims : [],
                },
                klondikeDerby: { ...def.klondikeDerby, ...(parsed.klondikeDerby || {}) },
                cubSpringDerby: { ...def.cubSpringDerby, ...(parsed.cubSpringDerby || {}) },
                unitBoardSubmissions: Array.isArray(parsed.unitBoardSubmissions) ? parsed.unitBoardSubmissions : [],
                tacticalDispatches: Array.isArray(parsed.tacticalDispatches) ? parsed.tacticalDispatches : [],
                safetyIncidents: Array.isArray(parsed.safetyIncidents) ? parsed.safetyIncidents : [],
                procurementItems: parsed.procurementItems?.length ? parsed.procurementItems : DEFAULT_PROCUREMENT,
                venueMapPins: parsed.venueMapPins?.length ? parsed.venueMapPins : DEFAULT_PINS,
                expenseLedger: Array.isArray(parsed.expenseLedger) ? parsed.expenseLedger : [],
                leadershipContacts: mergeLeadershipContacts(parsed.leadershipContacts),
                medicalScenarios: parsed.medicalScenarios?.length ? parsed.medicalScenarios : DEFAULT_SCENARIOS,
                venueDirectory: venuesRaw.map((v) =>
                  v.id === 'ven-hmc' && v.name === 'Hawk Mountain Council Service Center' ? DEFAULT_VENUES[1] : v
                ),
              };
              syncChairLiveRoomSubscription();
              render();
            } catch (err) {
              console.error('Invalid workspace JSON', err);
            }
          }
        }
      },
      (err) => handleFirestoreError(err, 'get', `activitiesWorkspaces/${user.uid}`)
    );
  });
}

async function ensureSignedInAndSave(mutatorFn) {
  if (!auth) return;
  if (!auth.currentUser) {
    try {
      await signInWithPopup(auth, new GoogleAuthProvider());
    } catch (err) {
      const code = String(err?.code || '');
      if (
        window.self !== window.top ||
        code.includes('popup-blocked') ||
        code.includes('popup-closed') ||
        code.includes('cancelled-popup') ||
        code.includes('unauthorized-domain')
      ) {
        showBanner('Sign-in popup could not complete in this view.', true);
      } else {
        showBanner(`Sign-in required to save changes (${code || 'cancelled'}).`);
      }
      return;
    }
  }
  const user = auth.currentUser;
  if (!user) return;

  mutatorFn(appState);
  appState.schemaVersion = 5;
  appState.updatedAtEpochMs = Date.now();
  syncChairLiveRoomSubscription();
  render();

  const wsPath = `activitiesWorkspaces/${user.uid}`;
  try {
    await setDoc(doc(db, 'activitiesWorkspaces', user.uid), {
      ownerId: user.uid,
      payloadJson: JSON.stringify(appState),
      schemaVersion: 5,
      updatedAt: new Date().toISOString(),
    });
    const bCode = String(appState.publicEventBoard?.boardCode || '').trim().toUpperCase();
    if (appState.publicEventBoard?.isLive && /^[A-Z0-9]{8,16}$/.test(bCode)) {
      const boardDoc = buildPublicEventBoardFirestoreDoc(
        user.uid,
        appState,
        bCode,
        appState.publicEventBoard.focusedActivityId,
        true
      );
      await setDoc(doc(db, 'publicEventBoards', bCode), boardDoc).catch(() => {});
    }
    const vCode = String(appState.volunteerShiftBoard?.boardCode || '').trim().toUpperCase();
    if (appState.volunteerShiftBoard?.isOpen && /^[A-Z0-9]{8,16}$/.test(vCode)) {
      const vAct = (appState.activities || []).find((a) => a.id === appState.volunteerShiftBoard.focusedActivityId) || (appState.activities || [])[0];
      await setDoc(doc(db, 'publicVolunteerBoards', vCode), {
        ownerId: user.uid,
        boardCode: vCode,
        eventTitle: String(vAct?.title || 'Frontier District Volunteer Signup').slice(0, 120),
        eventDateLabel: String(vAct?.targetDate || `${appState.selectedCycleYear || 2027}`).slice(0, 60),
        venueLabel: String(vAct?.venue || 'Frontier District').slice(0, 160),
        shiftsJson: JSON.stringify(appState.volunteerShiftBoard.shifts || V700.DEFAULT_VOLUNTEER_SHIFTS).slice(0, 39500),
        isOpen: true,
        updatedAt: new Date().toISOString(),
      }).catch(() => {});
    }
  } catch (err) {
    handleFirestoreError(err, 'write', wsPath);
  }
}

function computeMultiStationStandings(fa, liveSubs = []) {
  const buckets = new Map();
  const seenIds = new Set();
  const addScore = (s) => {
    const sid = String(s.id || '');
    if (sid && seenIds.has(sid)) return;
    if (sid) seenIds.add(sid);
    const key = `${(s.unitLabel || '').trim().toLowerCase()}::${(s.patrolName || '').trim().toLowerCase()}`;
    if (key === '::') return;
    const cur = buckets.get(key) || { unitLabel: s.unitLabel, patrolName: s.patrolName, stations: 0, total: 0, clinical: 0 };
    const pts = (Number(s.sceneSafety20) || 0) + (Number(s.primarySkill40) || 0) + (Number(s.teamwork20) || 0) + (Number(s.emsTransport20) || 0);
    cur.stations += 1;
    cur.total += pts;
    cur.clinical += (Number(s.primarySkill40) || 0) + (Number(s.sceneSafety20) || 0);
    buckets.set(key, cur);
  };

  (fa?.patrolScores || []).forEach(addScore);
  Object.values(fa?.importedStationScores || {}).forEach((lst) => {
    if (Array.isArray(lst)) lst.forEach(addScore);
  });
  liveSubs.forEach((sub) => addScore({ ...sub, id: `room-${sub.id}` }));

  return Array.from(buckets.values()).sort((a, b) => b.total - a.total || b.clinical - a.clinical);
}

// Zero-PII Council Registration CSV Parser (Black Pug / Tentaroo)
export function parseZeroPiiRegistrationCsv(rawCsv) {
  const lines = rawCsv.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
  if (lines.length < 2) return { units: [], youth: 0, adults: 0, dietarySummary: '' };
  const unitsSet = new Set();
  let youth = 0;
  let adults = 0;
  const dietaryCounts = {};

  lines.slice(1).forEach((line) => {
    const cols = line.split(',').map((c) => c.replace(/^"|"$/g, '').trim());
    const joined = cols.join(' ');
    const unitMatch = joined.match(/\b(Pack|Troop)\s*#?\s*(\d{1,4})\b/i);
    if (unitMatch) {
      const typeCap = unitMatch[1][0].toUpperCase() + unitMatch[1].slice(1).toLowerCase();
      unitsSet.add(`${typeCap} ${unitMatch[2]}`);
    }
    if (/\b(adult|leader|parent|asm|scoutmaster|cubmaster|den leader)\b/i.test(joined)) {
      adults += 1;
    } else {
      youth += 1;
    }
    ['Peanut', 'Tree Nut', 'Gluten', 'Dairy', 'Vegetarian', 'Mobility', 'Asthma'].forEach((flag) => {
      if (new RegExp(flag, 'i').test(joined)) {
        dietaryCounts[flag] = (dietaryCounts[flag] || 0) + 1;
      }
    });
  });

  const dietarySummary = Object.entries(dietaryCounts)
    .map(([k, v]) => `${v} ${k}`)
    .join(', ');

  return {
    units: Array.from(unitsSet),
    youth,
    adults,
    dietarySummary,
  };
}

function buildGoogleCalendarUrl(act) {
  const d = (act.targetDate || '20271016').replace(/-/g, '');
  const nextDay = String(Number(d) + 1);
  const u = new URL('https://calendar.google.com/calendar/render');
  u.searchParams.set('action', 'TEMPLATE');
  u.searchParams.set('text', `Frontier District: ${act.title}`);
  u.searchParams.set('dates', `${d}/${nextDay}`);
  u.searchParams.set('location', act.venue || 'Frontier District • Hawk Mountain Council');
  u.searchParams.set('details', `Track: ${act.track} • Lock Status: ${act.dateLockStatus}`);
  return u.toString();
}

function escapeHtml(s) {
  return String(s ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function renderGuestJudgePortal() {
  document.getElementById('navDock').style.display = 'none';
  document.getElementById('gymTvBtn').style.display = 'none';
  document.getElementById('csvBtn').style.display = 'none';
  document.getElementById('heroEyebrow').textContent = `Frontier District • Live Guest Station Judge Portal`;
  document.getElementById('heroTitle').textContent = guestRoomMeta?.meetTitle || `First Aid Meet Room ${guestRoomParam}`;
  document.getElementById('heroSub').textContent = `Room ${guestRoomParam} • ${guestStationSelected} • Zero Youth PII (Troop # & Patrol Name only)`;
  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Room Code</div><div class="kpi-val">${escapeHtml(guestRoomParam)}</div></div>
    <div class="kpi"><div class="kpi-label">Assigned Bay</div><div class="kpi-val">${escapeHtml(guestStationSelected)}</div></div>
    <div class="kpi"><div class="kpi-label">Room Status</div><div class="kpi-val">${guestRoomMeta ? (guestRoomMeta.isOpen ? 'OPEN ✓' : 'LOCKED') : (currentUser ? 'Checking...' : 'Sign In')}</div></div>
    <div class="kpi"><div class="kpi-label">Your Patrols Scored</div><div class="kpi-val">${guestMySubmissions.length}</div></div>
  `;

  const canvas = document.getElementById('mainCanvas');
  if (!currentUser) {
    canvas.innerHTML = `
      <div class="card">
        <h3>Welcome, Volunteer First Aid Meet Station Judge!</h3>
        <p class="muted">Sign in with Google to submit official 100-point patrol scores for <strong>${escapeHtml(guestStationSelected)}</strong> into Room <strong>${escapeHtml(guestRoomParam)}</strong>. Scores stream directly to the Chief Judge Pixel &amp; Gym-TV Leaderboard (Strictly Zero Youth PII).</p>
        <div><button type="button" class="primary" id="guestSignInBtn">Sign in with Google to Score Patrols</button></div>
      </div>
    `;
    document.getElementById('guestSignInBtn').onclick = () => document.getElementById('authBtn').click();
    return;
  }

  if (guestRoomLoaded && !guestRoomMeta) {
    canvas.innerHTML = `
      <div class="card">
        <h3>Live Meet Room ${escapeHtml(guestRoomParam)} Not Found</h3>
        <p class="muted">Ask the Frontier District Meet Chair (Chad Geist) to tap <strong>Open Live Meet Room</strong> on his Pixel or Web HQ first, then refresh this page.</p>
      </div>
    `;
    return;
  }

  canvas.innerHTML = `
    <div class="grid-2">
      <div class="card">
        <div class="row-between">
          <h3>Submit 100-Pt Patrol Score (${escapeHtml(guestStationSelected)})</h3>
          <span class="pill ${guestRoomMeta?.isOpen ? 'good' : 'urgent'}">${guestRoomMeta?.isOpen ? 'Room Open' : 'Room Locked'}</span>
        </div>
        <label class="muted">Station Bay
          <select id="gjStation">
            ${VALID_STATIONS.map((s) => `<option value="${escapeHtml(s)}" ${s === guestStationSelected ? 'selected' : ''}>${escapeHtml(s)}</option>`).join('')}
          </select>
        </label>
        <label class="muted">Medical Scenario
          <select id="gjScenario">
            ${DEFAULT_SCENARIOS.map((sc) => `<option value="${escapeHtml(sc.title)}">${escapeHtml(sc.title)}</option>`).join('')}
          </select>
        </label>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
          <label class="muted">Scouts BSA Troop #
            <input id="gjUnit" value="Troop 358" maxlength="40" placeholder="Troop 358" />
          </label>
          <label class="muted">Patrol Name (Zero Youth PII)
            <input id="gjPatrol" maxlength="60" placeholder="Ravens Patrol" />
          </label>
        </div>
        <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:10px;">
          <label class="muted">Scene Safety &amp; Triage (0–20)
            <input id="gjS1" type="number" min="0" max="20" value="18" />
          </label>
          <label class="muted">Primary Clinical Skill (0–40)
            <input id="gjS2" type="number" min="0" max="40" value="36" />
          </label>
          <label class="muted">Patrol Method &amp; Teamwork (0–20)
            <input id="gjS3" type="number" min="0" max="20" value="18" />
          </label>
          <label class="muted">EMS Handoff &amp; Transport (0–20)
            <input id="gjS4" type="number" min="0" max="20" value="18" />
          </label>
        </div>
        <label class="muted">Clinical Feedback Note (optional, non-PII)
          <input id="gjNotes" maxlength="240" placeholder="Strong direct pressure & clear 911 report" />
        </label>
        <button type="button" class="primary" id="gjSubmitBtn" ${guestRoomMeta?.isOpen ? '' : 'disabled'}>Submit Score to Chief Judge &amp; Gym-TV</button>
      </div>

      <div class="card">
        <h3>Your Submitted Patrols (${guestMySubmissions.length})</h3>
        <div style="display:grid;gap:10px;">
          ${guestMySubmissions.length === 0 ? `<div class="muted">No patrols submitted from this device yet.</div>` : guestMySubmissions.map((s) => {
            const tot = (Number(s.sceneSafety20) || 0) + (Number(s.primarySkill40) || 0) + (Number(s.teamwork20) || 0) + (Number(s.emsTransport20) || 0);
            return `
              <div class="subtile">
                <div class="row-between">
                  <div>
                    <strong>${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</strong>
                    <div class="muted">${escapeHtml(s.stationName)} • ${escapeHtml(s.scenarioTitle)}</div>
                  </div>
                  <div style="display:flex;align-items:center;gap:8px;">
                    <span class="pill good">${tot} / 100</span>
                    ${guestRoomMeta?.isOpen ? `<button type="button" data-del-sub="${escapeHtml(s.id)}">✕</button>` : ''}
                  </div>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      </div>
    </div>
  `;

  document.getElementById('gjStation').onchange = (e) => {
    guestStationSelected = VALID_STATIONS.includes(e.target.value) ? e.target.value : 'Station 1';
    render();
  };

  document.getElementById('gjSubmitBtn').onclick = async () => {
    if (!guestRoomMeta?.isOpen || !currentUser) return;
    const patrolName = document.getElementById('gjPatrol').value.trim().slice(0, 60);
    if (!patrolName) return;
    const unitLabel = (document.getElementById('gjUnit').value.trim() || 'Troop').slice(0, 40);
    const stationName = VALID_STATIONS.includes(document.getElementById('gjStation').value)
      ? document.getElementById('gjStation').value
      : 'Station 1';
    const scenarioTitle = (document.getElementById('gjScenario').value || 'Scenario 1').slice(0, 120);
    const sceneSafety20 = Math.round(Math.min(20, Math.max(0, Number(document.getElementById('gjS1').value) || 0)));
    const primarySkill40 = Math.round(Math.min(40, Math.max(0, Number(document.getElementById('gjS2').value) || 0)));
    const teamwork20 = Math.round(Math.min(20, Math.max(0, Number(document.getElementById('gjS3').value) || 0)));
    const emsTransport20 = Math.round(Math.min(20, Math.max(0, Number(document.getElementById('gjS4').value) || 0)));
    const judgeNotes = document.getElementById('gjNotes').value.trim().slice(0, 240);

    const slug = `${stationName}-${unitLabel}-${patrolName}`.toLowerCase().replace(/[^a-z0-9]+/g, '-').slice(0, 72);
    const subId = `${currentUser.uid.slice(0, 16)}-${slug}`;
    const path = `liveMeetRooms/${guestRoomParam}/judgeSubmissions/${subId}`;
    try {
      await setDoc(doc(db, 'liveMeetRooms', guestRoomParam, 'judgeSubmissions', subId), {
        roomOwnerId: guestRoomMeta.ownerId,
        judgeUid: currentUser.uid,
        stationName,
        unitLabel,
        patrolName,
        scenarioTitle,
        sceneSafety20,
        primarySkill40,
        teamwork20,
        emsTransport20,
        judgeNotes,
        updatedAt: new Date().toISOString(),
      });
      document.getElementById('gjPatrol').value = '';
      document.getElementById('gjNotes').value = '';
    } catch (err) {
      handleFirestoreError(err, 'write', path);
    }
  };

  canvas.querySelectorAll('[data-del-sub]').forEach((btn) => {
    btn.onclick = async () => {
      const id = btn.dataset.delSub;
      try {
        await deleteDoc(doc(db, 'liveMeetRooms', guestRoomParam, 'judgeSubmissions', id));
      } catch (err) {
        handleFirestoreError(err, 'delete', `liveMeetRooms/${guestRoomParam}/judgeSubmissions/${id}`);
      }
    };
  });
}

function printVolunteerCertificate(member) {
  const win = window.open('', '_blank', 'noopener,noreferrer,width=960,height=680');
  if (!win) return;
  win.document.write(`<!DOCTYPE html><html><head><title>Frontier District Certificate — ${escapeHtml(member.name)}</title>
    <style>
      body{font-family:Georgia,serif;margin:0;padding:36px;background:#fff;color:#0f2026;text-align:center;}
      .frame{border:6px double #b45309;padding:44px;border-radius:16px;}
      .eyebrow{font-family:system-ui,sans-serif;font-size:13px;letter-spacing:0.14em;text-transform:uppercase;color:#b45309;font-weight:800;}
      h1{font-size:34px;margin:12px 0;}
      .recip{font-size:30px;color:#065f46;margin:18px 0;font-weight:bold;}
      .sigs{display:flex;justify-content:space-around;margin-top:46px;font-family:system-ui,sans-serif;font-size:13px;}
      .sig{border-top:1px solid #334155;padding-top:8px;width:210px;}
    </style></head><body>
    <div class="frame">
      <div class="eyebrow">Scouting America • Hawk Mountain Council • Frontier District</div>
      <h1>Certificate of Volunteer Appreciation</h1>
      <div>Proudly presented in grateful recognition of outstanding service to youth by</div>
      <div class="recip">${escapeHtml(member.name)}</div>
      <p>For dedicated leadership as <strong>${escapeHtml(member.roleTitle)}</strong> (${escapeHtml(member.focusTrack)}) on the Frontier District Ad-Hoc Activities Support Team — <strong>${member.eventsServedCount || 1} District Event(s) • ${member.serviceHours || 4} Service Hours</strong>.</p>
      <div class="sigs">
        <div class="sig"><strong>Chad D. Geist</strong><br/>Frontier District Activities Chair</div>
        <div class="sig"><strong>Randy Michael Harders</strong><br/>Frontier District Chair</div>
        <div class="sig"><strong>Abby Rose Wertman</strong><br/>Frontier District Executive</div>
      </div>
    </div>
    <script>window.onload=()=>window.print();</script>
  </body></html>`);
  win.document.close();
}

function printEventFlyerPoster(act, profile, boardUrl = '') {
  const win = window.open('', '_blank', 'noopener,noreferrer,width=900,height=980');
  if (!win) return;
  const linkUrl = act.registrationUrl || boardUrl || window.location.origin;
  win.document.write(`<!DOCTYPE html><html><head><title>${escapeHtml(act.title)} — Frontier District Flyer</title>
    <style>
      body{font-family:system-ui,-apple-system,sans-serif;margin:0;padding:32px;background:#fff;color:#0d2128;}
      .poster{border:3px solid #102a34;border-radius:20px;overflow:hidden;max-width:740px;margin:0 auto;}
      .hero{background:#0a1d24;color:#fff;padding:28px 32px;border-bottom:6px solid #e8951c;}
      .eyebrow{color:#fbbf24;font-size:12px;font-weight:800;letter-spacing:0.12em;text-transform:uppercase;}
      h1{font-family:Georgia,serif;font-size:34px;margin:8px 0 6px;}
      .box{margin:22px 28px;padding:18px 22px;background:#f2f7f9;border:1.5px solid #184452;border-radius:14px;display:grid;grid-template-columns:1fr 1fr;gap:14px;}
      .lbl{font-size:11px;font-weight:800;color:#b8700e;text-transform:uppercase;letter-spacing:0.08em;}
      .val{font-size:16px;font-weight:700;margin-top:2px;}
      .sec{margin:18px 28px;}
      .sec h3{font-size:14px;text-transform:uppercase;letter-spacing:0.08em;color:#102a34;margin-bottom:8px;border-bottom:1px solid #d2dee4;padding-bottom:4px;}
      li{margin:6px 0;font-size:14px;}
      .foot{margin:22px 28px 26px;padding-top:12px;border-top:1px solid #d2dee4;font-size:12px;color:#475569;display:flex;justify-content:space-between;}
    </style></head><body>
    <div class="poster">
      <div class="hero">
        <div class="eyebrow">Scouting America • ${escapeHtml(profile?.councilName || 'Hawk Mountain Council')} • ${escapeHtml(profile?.districtName || 'Frontier District')}</div>
        <h1>${escapeHtml(act.title)}</h1>
        <div>${escapeHtml(act.track)} • ${escapeHtml(act.seasonLabel)} ${act.cycleYear}</div>
        <p style="margin:10px 0 0;color:#c6e0e8;">${escapeHtml(act.promoNotes || 'Join Packs & Troops from across Frontier District for hands-on Scouting adventure, teamwork & patches!')}</p>
      </div>
      <div class="box">
        <div><div class="lbl">When</div><div class="val">${escapeHtml(act.targetDate || 'Date TBA at Frontier Roundtable')}</div></div>
        <div><div class="lbl">Where</div><div class="val">${escapeHtml(act.venue || 'Frontier District Venue TBA')}</div></div>
        <div><div class="lbl">Scout Fee</div><div class="val">${Number(act.feePerYouth) > 0 ? `$${Number(act.feePerYouth).toFixed(2)} / Scout` : 'See Council Registration Link'}</div></div>
        <div><div class="lbl">Registration / Live Board</div><div class="val" style="font-size:12px;word-break:break-all;">${escapeHtml(linkUrl)}</div></div>
      </div>
      <div class="sec">
        <h3>What Your Pack or Troop Should Bring</h3>
        <ul>
          <li>Current Scouting America Annual Health &amp; Medical Record (Parts A &amp; B) held by Unit Leader</li>
          <li>Refillable water bottle, weather-ready layers &amp; closed-toe trail footwear</li>
          <li>Two-deep YPT-current adult unit leadership &amp; unit Roster at Frontier HQ Check-In</li>
        </ul>
      </div>
      <div class="foot">
        <span>Activities Lead: <strong>${escapeHtml(profile?.name || 'Chad D. Geist')}</strong></span>
        <span>Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA • (610) 926-3406</span>
      </div>
    </div>
    <script>window.onload=()=>window.print();</script>
  </body></html>`);
  win.document.close();
}

function renderVolunteerShiftPortal() {
  document.getElementById('navDock').style.display = 'none';
  document.getElementById('gymTvBtn').style.display = 'none';
  document.getElementById('csvBtn').style.display = 'none';
  document.getElementById('heroEyebrow').textContent = `Frontier District • Volunteer Self-Signup & Station Shift Board`;

  const canvas = document.getElementById('mainCanvas');
  if (!publicVolunteerLoaded) {
    document.getElementById('heroTitle').textContent = `Loading Shift Board ${volunteerBoardParam}...`;
    canvas.innerHTML = `<div class="card"><div class="muted">Loading open Frontier District volunteer shifts...</div></div>`;
    return;
  }

  if (!publicVolunteerDoc || !publicVolunteerDoc.isOpen) {
    document.getElementById('heroTitle').textContent = `Volunteer Shift Board ${volunteerBoardParam} Closed`;
    document.getElementById('heroSub').textContent = 'This Frontier District Volunteer Shift Signup board is currently closed or not yet published.';
    canvas.innerHTML = `
      <div class="card">
        <h3>Volunteer Shift Board Not Active</h3>
        <p class="muted">Ask Frontier District Activities Chair <strong>Chad Geist</strong> to tap <strong>Open Shift QR</strong> in the Team tab at Roundtable.</p>
      </div>
    `;
    return;
  }

  let shifts = [];
  try { shifts = JSON.parse(publicVolunteerDoc.shiftsJson || '[]'); } catch { shifts = V700.DEFAULT_VOLUNTEER_SHIFTS; }
  document.getElementById('heroTitle').textContent = publicVolunteerDoc.eventTitle || 'Frontier District Event Volunteer Shifts';
  document.getElementById('heroSub').textContent = `${publicVolunteerDoc.eventDateLabel || ''} • ${publicVolunteerDoc.venueLabel || 'Frontier District'} • View shifts immediately (sign in with Google when claiming)`;
  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Board Code</div><div class="kpi-val">${escapeHtml(volunteerBoardParam)}</div></div>
    <div class="kpi"><div class="kpi-label">Open Shifts</div><div class="kpi-val">${shifts.length}</div></div>
    <div class="kpi"><div class="kpi-label">Your Claims</div><div class="kpi-val">${volunteerMyClaims.length}</div></div>
  `;

  canvas.innerHTML = `
    <div class="grid-2">
      <div class="card">
        <h3>Open Station &amp; Event-Day Shifts</h3>
        <div style="display:grid;gap:10px;">
          ${shifts.map((sh) => `
            <div class="subtile">
              <div class="row-between">
                <div>
                  <strong>${escapeHtml(sh.roleTitle)}</strong>
                  <div class="muted">${escapeHtml(sh.stationLabel)} • ${escapeHtml(sh.timeWindow)}</div>
                </div>
                <span class="pill ${(Number(sh.filledCount) || 0) >= (Number(sh.neededCount) || 1) ? 'good' : 'warn'}">${Number(sh.filledCount) || 0}/${Number(sh.neededCount) || 1} Filled</span>
              </div>
            </div>
          `).join('')}
        </div>
      </div>

      <div class="card">
        <h3>Claim a Volunteer Shift</h3>
        <p class="muted">Flows directly to Frontier Activities Chair <strong>Chad Geist</strong>'s Ad-Hoc Support Team inbox (contact details stay private between you and the Event Chair).</p>
        <label class="muted">Select Shift
          <select id="vbShiftSelect">
            ${shifts.map((sh) => `<option value="${escapeHtml(sh.id)}" data-title="${escapeHtml(sh.roleTitle)}">${escapeHtml(sh.roleTitle)} (${escapeHtml(sh.timeWindow)})</option>`).join('')}
          </select>
        </label>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
          <label class="muted">Your Name (Adult Scouter / Parent / OA)
            <input id="vbName" maxlength="80" value="${escapeHtml(currentUser?.displayName || '')}" placeholder="Alex Rivera" />
          </label>
          <label class="muted">Pack / Troop / District Affiliation
            <input id="vbUnit" maxlength="40" placeholder="Troop 358 or District" />
          </label>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
          <label class="muted">Credentials (YPT, BALOO, EMT_WFA, RANGEMASTER)
            <input id="vbCreds" maxlength="120" value="YPT" />
          </label>
          <label class="muted">YPT Expiration Date
            <input id="vbYpt" type="date" />
          </label>
        </div>
        <label class="muted">Email or Mobile (private to Event Chair)
          <input id="vbContact" maxlength="160" value="${escapeHtml(currentUser?.email || '')}" placeholder="scouter@example.org or 610-555-0199" />
        </label>
        <button type="button" class="primary" id="vbSubmitClaimBtn">${currentUser ? 'Claim Shift & Notify Event Chair' : 'Sign in with Google & Claim Shift'}</button>

        ${volunteerMyClaims.length ? `
          <div style="margin-top:12px;display:grid;gap:8px;">
            <strong>Your Claimed Shifts (${volunteerMyClaims.length})</strong>
            ${volunteerMyClaims.map((c) => `
              <div class="subtile row-between">
                <span><strong>${escapeHtml(c.shiftTitle)}</strong> (${escapeHtml(c.volunteerName)})</span>
                <button type="button" data-del-claim="${escapeHtml(c.id)}">Cancel</button>
              </div>
            `).join('')}
          </div>
        ` : ''}
      </div>
    </div>
  `;

  document.getElementById('vbSubmitClaimBtn').onclick = async () => {
    if (!auth) return;
    if (!auth.currentUser) {
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google to submit your volunteer shift claim.', true); return; }
    }
    const user = auth.currentUser;
    if (!user || !publicVolunteerDoc?.isOpen) return;
    const sel = document.getElementById('vbShiftSelect');
    const shiftId = (sel?.value || 'sh-checkin').slice(0, 80);
    const shiftTitle = (sel?.selectedOptions?.[0]?.dataset?.title || 'Event Volunteer').slice(0, 120);
    const volunteerName = (document.getElementById('vbName').value.trim() || user.displayName || 'Frontier Volunteer').slice(0, 80);
    const unitAffiliation = document.getElementById('vbUnit').value.trim().slice(0, 40);
    const credentialTagsCsv = (document.getElementById('vbCreds').value.trim() || 'YPT').slice(0, 120);
    const yptExpirationDate = (document.getElementById('vbYpt').value || '').slice(0, 20);
    const contactNote = (document.getElementById('vbContact').value.trim() || user.email || '').slice(0, 160);
    const claimId = `${user.uid.slice(0, 16)}-${shiftId}`.replace(/[^A-Za-z0-9_-]/g, '-').slice(0, 96);
    try {
      await setDoc(doc(db, 'publicVolunteerBoards', volunteerBoardParam, 'shiftClaims', claimId), {
        boardOwnerId: publicVolunteerDoc.ownerId,
        claimantUid: user.uid,
        shiftId,
        shiftTitle,
        volunteerName,
        unitAffiliation,
        credentialTagsCsv,
        yptExpirationDate,
        contactNote,
        updatedAt: new Date().toISOString(),
      });
      showBanner(`Shift claimed (${escapeHtml(shiftTitle)})! Thank you for supporting Frontier District.`);
    } catch (err) {
      handleFirestoreError(err, 'write', `publicVolunteerBoards/${volunteerBoardParam}/shiftClaims/${claimId}`);
    }
  };

  canvas.querySelectorAll('[data-del-claim]').forEach((btn) => {
    btn.onclick = async () => {
      const cid = btn.dataset.delClaim;
      try {
        await deleteDoc(doc(db, 'publicVolunteerBoards', volunteerBoardParam, 'shiftClaims', cid));
      } catch (err) {
        handleFirestoreError(err, 'delete', `publicVolunteerBoards/${volunteerBoardParam}/shiftClaims/${cid}`);
      }
    };
  });
}

function renderUnitLeaderEventBoard() {
  document.getElementById('navDock').style.display = 'none';
  document.getElementById('gymTvBtn').style.display = 'none';
  document.getElementById('csvBtn').style.display = 'none';
  document.getElementById('heroEyebrow').textContent = `Frontier District • Live Unit Leader Event Board (Zero Login to View • Zero Youth PII)`;

  const canvas = document.getElementById('mainCanvas');
  if (!publicBoardLoaded) {
    document.getElementById('heroTitle').textContent = `Loading Event Board ${eventBoardParam}...`;
    document.getElementById('kpiStrip').innerHTML = '';
    canvas.innerHTML = `<div class="card"><div class="muted">Connecting to live Frontier District Event Board...</div></div>`;
    return;
  }

  if (!publicBoardDoc || !publicBoardDoc.isLive) {
    document.getElementById('heroTitle').textContent = `Event Board ${eventBoardParam} Offline`;
    document.getElementById('heroSub').textContent = 'This Frontier District Unit Leader Live Board is currently paused or not active yet.';
    document.getElementById('kpiStrip').innerHTML = `
      <div class="kpi"><div class="kpi-label">Board Code</div><div class="kpi-val">${escapeHtml(eventBoardParam)}</div></div>
      <div class="kpi"><div class="kpi-label">Status</div><div class="kpi-val">Offline</div></div>
    `;
    canvas.innerHTML = `
      <div class="card">
        <h3>Unit Leader Live Event Board Paused</h3>
        <p class="muted">Ask Frontier District Activities Chair <strong>Chad Geist</strong> to tap <strong>Broadcast Live Unit Board</strong> at HQ Check-In, and this screen will automatically go live in real time.</p>
      </div>
    `;
    return;
  }

  let payload = {};
  try { payload = JSON.parse(publicBoardDoc.boardJson || '{}'); } catch { payload = {}; }
  const weatherHold = payload.weatherHold || '';
  const rot = payload.activeRotation || null;
  const onTrack = payload.onTrackHeat || null;
  const onDeck = payload.onDeckHeat || null;
  const derbyList = Array.isArray(payload.derbyStandings) ? payload.derbyStandings : [];
  const faList = Array.isArray(payload.firstAidStandings) ? payload.firstAidStandings : [];
  const klList = Array.isArray(payload.klondikeStandings) ? payload.klondikeStandings : [];
  const spList = Array.isArray(payload.springStandings) ? payload.springStandings : [];
  const dispatches = Array.isArray(payload.activeDispatches) ? payload.activeDispatches : [];
  const gps = payload.venueGps || null;
  const ros = Array.isArray(payload.runOfShow) ? payload.runOfShow : [];
  const pins = Array.isArray(payload.siteMapPins) ? payload.siteMapPins : [];

  document.getElementById('heroTitle').textContent = publicBoardDoc.eventTitle || payload.eventTitle || 'Frontier District Live Event HQ';
  document.getElementById('heroSub').textContent = `${publicBoardDoc.venueSummary || payload.venue || 'Frontier District'} • Updated ${new Date(publicBoardDoc.updatedAt).toLocaleTimeString()}`;
  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Board Code</div><div class="kpi-val">${escapeHtml(eventBoardParam)}</div></div>
    <div class="kpi"><div class="kpi-label">Target Date</div><div class="kpi-val">${escapeHtml(payload.targetDate || 'Event Day')}</div></div>
    <div class="kpi"><div class="kpi-label">Active Period</div><div class="kpi-val">${rot ? `P${rot.periodNumber} (${escapeHtml(rot.startClock)})` : 'Open'}</div></div>
    <div class="kpi"><div class="kpi-label">Trail Status</div><div class="kpi-val">${weatherHold ? '⚡ HOLD' : 'GREEN ✓'}</div></div>
  `;

  canvas.innerHTML = `
    <div style="display:grid;gap:18px;">
      ${weatherHold ? `
        <div class="alert-banner" role="alert" style="display:flex;border-color:#f87171;">
          <strong>${escapeHtml(weatherHold)} — Pause outdoor stations &amp; report to designated rain shelter!</strong>
        </div>
      ` : ''}

      ${dispatches.length ? `
        <div class="card" style="border-color:var(--copper);">
          <h3>📻 Live HQ &amp; Wrist Radio Dispatches</h3>
          ${dispatches.map((d) => `
            <div class="subtile row-between">
              <span><strong>${escapeHtml(d.badge || d.kind || 'HQ')}</strong> • ${escapeHtml(d.zoneLabel)}: ${escapeHtml(d.message)}</span>
              <span class="muted">${escapeHtml(d.timestampLabel || '')}</span>
            </div>
          `).join('')}
        </div>
      ` : ''}

      <div class="grid-2">
        <div class="card">
          <h3>⛺ Two-Way Unit Gate Arrival Check-In (Zero Youth PII)</h3>
          <p class="muted">Arriving at the trailhead or gym? Pre-check in your Pack or Troop headcount straight to HQ &amp; Chad's Pixel Watch 4 (aggregate counts only — zero youth names).</p>
          <div style="display:grid;grid-template-columns:1.2fr 0.8fr 0.8fr;gap:8px;">
            <label class="muted">Pack / Troop #<input id="ubGateUnit" maxlength="40" placeholder="Pack 307" /></label>
            <label class="muted">Youth Count<input id="ubGateYouth" type="number" min="0" max="500" value="12" /></label>
            <label class="muted">Adult Leaders<input id="ubGateAdults" type="number" min="0" max="200" value="4" /></label>
          </div>
          <label class="muted">Anonymous Allergy / Mobility Counts (optional, zero names)
            <input id="ubGateDietary" maxlength="200" placeholder="e.g. 1 Peanut, 2 Gluten-Free" />
          </label>
          <button type="button" class="primary" id="ubSubmitGateBtn">${currentUser ? '✓ Send Gate Arrival to HQ' : 'Sign in with Google & Send Gate Check-In'}</button>
        </div>

        <div class="card">
          <h3>★ 60-Second Post-Event Unit AAR Feedback</h3>
          <p class="muted">Help shape next year's Frontier District event! Your unit's feedback rolls automatically into next year's planning playbook.</p>
          <div style="display:grid;grid-template-columns:1.2fr 0.8fr;gap:8px;">
            <label class="muted">Pack / Troop #<input id="ubAarUnit" maxlength="40" placeholder="Pack 307" /></label>
            <label class="muted">Rating (1–5 ★)
              <select id="ubAarStars">
                <option value="5">★★★★★ (5)</option>
                <option value="4">★★★★ (4)</option>
                <option value="3">★★★ (3)</option>
                <option value="2">★★ (2)</option>
                <option value="1">★ (1)</option>
              </select>
            </label>
          </div>
          <label class="muted">What Scouts Loved (Keep Next Year)<input id="ubAarKeep" maxlength="400" placeholder="Archery & BB rotations ran right on time!" /></label>
          <label class="muted">What to Improve Next Year<input id="ubAarFix" maxlength="400" placeholder="Add second water cooler near Station 4" /></label>
          <button type="button" class="primary" id="ubSubmitAarBtn">${currentUser ? '★ Submit Unit AAR Feedback' : 'Sign in with Google & Submit AAR'}</button>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>Active Station Rotation ${rot ? `• Period ${rot.periodNumber} (${escapeHtml(rot.startClock)} – ${escapeHtml(rot.endClock)})` : ''}</h3>
          ${rot && Array.isArray(rot.assignments) && rot.assignments.length ? rot.assignments.map((a) => `
            <div class="subtile"><div class="row-between"><strong>${escapeHtml(a.group)}</strong><span class="pill good">${escapeHtml(a.station)}</span></div></div>
          `).join('') : `<div class="muted">Open station rotation — check with Frontier HQ Check-In desk.</div>`}
        </div>

        <div class="card">
          <h3>Event-Day Run-of-Show</h3>
          ${ros.length ? ros.map((b) => `
            <div class="subtile"><div class="row-between"><span><strong>${escapeHtml(b.timeLabel)}</strong> — ${escapeHtml(b.title)}</span><span class="pill ${b.done ? 'good' : ''}">${b.done ? 'Done ✓' : 'Upcoming'}</span></div></div>
          `).join('') : `<div class="muted">Standard Frontier District schedule in effect.</div>`}
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>Pinewood Derby Track Callouts &amp; Standings (Car # Only)</h3>
          ${onTrack ? `<div class="subtile" style="border:1.5px solid var(--copper);"><strong>🏁 ON TRACK — Heat #${onTrack.heatNumber}</strong><div>${(onTrack.lanes || []).map((l) => `Lane ${l.lane || l.laneNumber}: <strong>Car #${escapeHtml(l.carNumber)}</strong>`).join(' • ')}</div></div>` : ''}
          ${onDeck ? `<div class="subtile"><strong>⏭ ON DECK — Heat #${onDeck.heatNumber}</strong><div class="muted">${(onDeck.lanes || []).map((l) => `Lane ${l.lane || l.laneNumber}: Car #${escapeHtml(l.carNumber)}`).join(' • ')}</div></div>` : ''}
          ${derbyList.length ? derbyList.map((c, idx) => `
            <div class="subtile"><div class="row-between"><strong>#${idx + 1} Car #${escapeHtml(c.carNumber)} (${escapeHtml(c.unitLabel)} • ${escapeHtml(c.rankLabel)})</strong><span class="pill good">${c.points} pts${Number(c.averageSec) > 0 ? ` • ${Number(c.averageSec).toFixed(3)}s` : ''}</span></div></div>
          `).join('') : `<div class="muted">No Pinewood Derby heats posted for this event yet.</div>`}
        </div>

        <div class="card">
          <h3>Scouts BSA First Aid &amp; Klondike / Spring Standings</h3>
          ${faList.map((s, idx) => `
            <div class="subtile"><div class="row-between"><strong>First Aid #${idx + 1}: ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</strong><span class="pill good">${s.points} pts (${s.stations} stn)</span></div></div>
          `).join('')}
          ${klList.map((k) => `
            <div class="subtile"><div class="row-between"><strong>🛷 Klondike #${k.rank}: ${escapeHtml(k.unitLabel)} • ${escapeHtml(k.patrolName)}</strong><span class="pill good">${k.totalPoints} pts (${escapeHtml(k.sledTime || '--:--')})</span></div></div>
          `).join('')}
          ${spList.map((sp, idx) => `
            <div class="subtile"><div class="row-between"><strong>⛵ Spring #${idx + 1}: #${escapeHtml(sp.craftNumber)} (${escapeHtml(sp.unitLabel)})</strong><span class="pill good">${sp.wins || 0}W-${sp.losses || 0}L</span></div></div>
          `).join('')}
          ${!faList.length && !klList.length && !spList.length ? `<div class="muted">Live standings will appear here as heats and stations are scored.</div>` : ''}
        </div>
      </div>

      ${pins.length || gps ? `
        <div class="card">
          <div class="row-between">
            <h3>Tactical Venue Site Map &amp; GPS • ${escapeHtml(payload.siteMapTitle || publicBoardDoc.venueSummary || 'Event Grounds')}</h3>
            ${gps ? `
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                <a class="btn-link" href="${escapeHtml(gps.satelliteUrl)}" target="_blank" rel="noopener noreferrer">🛰 Satellite Map</a>
                <a class="btn-link" href="${escapeHtml(gps.parkingUrl)}" target="_blank" rel="noopener noreferrer">📍 Parking GPS</a>
                <a class="btn-link" href="${escapeHtml(gps.erRouteUrl)}" target="_blank" rel="noopener noreferrer">🚑 ER Directions</a>
              </div>
            ` : ''}
          </div>
          ${pins.length ? `
            <svg viewBox="0 0 400 180" style="width:100%;height:190px;border-radius:16px;background:#071920;border:1px solid var(--border);">
              <line x1="133" y1="0" x2="133" y2="180" stroke="#183844" stroke-dasharray="4 4"/>
              <line x1="266" y1="0" x2="266" y2="180" stroke="#183844" stroke-dasharray="4 4"/>
              <line x1="0" y1="60" x2="400" y2="60" stroke="#183844" stroke-dasharray="4 4"/>
              <line x1="0" y1="120" x2="400" y2="120" stroke="#183844" stroke-dasharray="4 4"/>
              ${pins.map((p) => {
                const cx = Math.round((Number(p.xPct) || 0.5) * 400);
                const cy = Math.round((Number(p.yPct) || 0.5) * 180);
                const col = p.category === 'MEDICAL' ? '#f87171' : p.category === 'HQ' ? '#fbbf24' : '#34d399';
                return `<g><circle cx="${cx}" cy="${cy}" r="7" fill="${col}"/><text x="${Math.min(305, cx + 10)}" y="${cy + 4}" fill="#edf6f8" font-size="11" font-weight="700">${escapeHtml(p.label)}</text></g>`;
              }).join('')}
            </svg>
          ` : ''}
        </div>
      ` : ''}
    </div>
  `;

  async function submitUnitBoardItem(kind) {
    if (!auth) return;
    if (!auth.currentUser) {
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google to send your unit check-in or AAR feedback.', true); return; }
    }
    const user = auth.currentUser;
    if (!user || !publicBoardDoc?.isLive) return;
    const isGate = kind === 'GATE_CHECKIN';
    const unitLabel = ((isGate ? document.getElementById('ubGateUnit').value : document.getElementById('ubAarUnit').value).trim() || 'Frontier Unit').slice(0, 40);
    const youthCount = isGate ? Math.min(500, Math.max(0, Math.round(Number(document.getElementById('ubGateYouth').value) || 0))) : 0;
    const adultCount = isGate ? Math.min(200, Math.max(0, Math.round(Number(document.getElementById('ubGateAdults').value) || 0))) : 0;
    const dietarySummary = isGate ? document.getElementById('ubGateDietary').value.trim().slice(0, 200) : '';
    const ratingStars = isGate ? 0 : Math.min(5, Math.max(1, Math.round(Number(document.getElementById('ubAarStars').value) || 5)));
    const aarKeep = isGate ? '' : document.getElementById('ubAarKeep').value.trim().slice(0, 400);
    const aarFix = isGate ? '' : document.getElementById('ubAarFix').value.trim().slice(0, 400);

    const slug = `${kind}-${unitLabel}`.toLowerCase().replace(/[^a-z0-9]+/g, '-').slice(0, 64);
    const subId = `${user.uid.slice(0, 16)}-${slug}`;
    try {
      await setDoc(doc(db, 'publicEventBoards', eventBoardParam, 'unitSubmissions', subId), {
        boardOwnerId: publicBoardDoc.ownerId,
        submitterUid: user.uid,
        submissionType: kind,
        unitLabel,
        youthCount,
        adultCount,
        dietarySummary,
        ratingStars,
        aarKeep,
        aarFix,
        updatedAt: new Date().toISOString(),
      });
      showBanner(isGate ? `Gate Check-In received for ${escapeHtml(unitLabel)} (${youthCount}Y / ${adultCount}A) ✓` : `Thank you! ${escapeHtml(unitLabel)} AAR rating (${ratingStars}★) recorded ✓`);
    } catch (err) {
      handleFirestoreError(err, 'write', `publicEventBoards/${eventBoardParam}/unitSubmissions/${subId}`);
    }
  }

  document.getElementById('ubSubmitGateBtn').onclick = () => submitUnitBoardItem('GATE_CHECKIN');
  document.getElementById('ubSubmitAarBtn').onclick = () => submitUnitBoardItem('UNIT_AAR');
}

function render() {
  if (volunteerBoardParam) {
    renderVolunteerShiftPortal();
    return;
  }
  if (eventBoardParam) {
    renderUnitLeaderEventBoard();
    return;
  }
  if (guestRoomParam) {
    renderGuestJudgePortal();
    return;
  }

  document.body.classList.toggle('gym-tv', gymTvActive);
  const yr = appState.selectedCycleYear || 2027;
  const yrActs = (appState.activities || []).filter((a) => a.cycleYear === yr);
  const distActs = yrActs.filter((a) => a.track !== 'DAY_CAMP');
  const locked = distActs.filter((a) => a.dateLockStatus === 'COUNCIL_LOCKED').length;
  const standings = computeMultiStationStandings(appState.firstAidMeet, liveRoomSubmissions);
  const derbyStandings = computePerfectNStandings(appState.derbyAndCheckIn?.derbyCars || [], appState.derbyAndCheckIn?.perfectNHeats || []);
  const klondikeStandings = V700.computeKlondikeStandings(appState.klondikeDerby?.patrolRuns || []);
  const springStandings = V700.computeSpringStandings(appState.cubSpringDerby || {});
  const confirmedTeam = (appState.teamMembers || []).filter((m) => m.stage === 'CONFIRMED' || m.stage === 'APPOINTED').length;
  const room = appState.firstAidMeet?.liveRoom || {};
  const board = appState.publicEventBoard || {};

  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Cycle Year</div><div class="kpi-val">${yr}</div></div>
    <div class="kpi"><div class="kpi-label">18m Council Locks</div><div class="kpi-val">${locked}/${distActs.length}</div></div>
    <div class="kpi"><div class="kpi-label">Unit Live Board</div><div class="kpi-val">${board.isLive && board.boardCode ? escapeHtml(board.boardCode) : 'Ready'}</div></div>
    <div class="kpi"><div class="kpi-label">First Aid / Klondike</div><div class="kpi-val">${standings.length + klondikeStandings.length} Patrols</div></div>
    <div class="kpi"><div class="kpi-label">Derby / Regatta</div><div class="kpi-val">${(appState.derbyAndCheckIn?.carsPassedInspection || 0) + springStandings.length} Entries</div></div>
  `;

  document.querySelectorAll('#navDock button').forEach((b) => {
    b.classList.toggle('active', b.dataset.tab === activeTab);
  });

  const canvas = document.getElementById('mainCanvas');

  if (gymTvActive) {
    document.getElementById('navDock').style.display = 'none';
    document.getElementById('heroSection').style.display = 'none';
    const heats = appState.derbyAndCheckIn?.perfectNHeats || [];
    const onTrackHeat = heats.find((h) => !h.completed);
    const onDeckHeat = heats.filter((h) => !h.completed)[1];

    let tvTitle = 'Scouts BSA Fall First Aid Meet Standings';
    let rowsHtml = '';
    if (gymTvMode === 'FIRST_AID') {
      rowsHtml = standings.length
        ? standings.map((s, idx) => `
            <div class="tv-row">
              <span>#${idx + 1} ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</span>
              <span style="color:var(--emerald);">${s.total} pts (${s.stations} stn)</span>
            </div>`).join('')
        : `<div class="tv-row"><span>Awaiting First Patrol Scores${room.roomCode ? ` in Live Room ${escapeHtml(room.roomCode)}` : ''}...</span><span>0 pts</span></div>`;
    } else if (gymTvMode === 'KLONDIKE') {
      tvTitle = 'Scouts BSA Klondike Derby & Camporee Standings';
      rowsHtml = klondikeStandings.length
        ? klondikeStandings.map((k) => `
            <div class="tv-row">
              <span>#${k.rank} ${escapeHtml(k.unitLabel)} • ${escapeHtml(k.patrolName)}</span>
              <span style="color:var(--emerald);">${k.totalPoints} pts (Sled ${k.sledPoints}/28 • Towns ${k.townPoints} • 🛷 ${escapeHtml(k.sledTime)})</span>
            </div>`).join('')
        : `<div class="tv-row"><span>Awaiting Klondike Patrol Sled &amp; Town Scores...</span><span>0 pts</span></div>`;
    } else if (gymTvMode === 'SPRING') {
      tvTitle = 'Cub Scout Spring Regatta, Rocket & Fishing Leaderboard';
      rowsHtml = springStandings.length
        ? springStandings.map((sp, idx) => `
            <div class="tv-row">
              <span>#${idx + 1} #${escapeHtml(sp.craftNumber)} (${escapeHtml(sp.unitLabel)} • ${escapeHtml(sp.rankLabel)})</span>
              <span style="color:var(--emerald);">${sp.wins || 0}W – ${sp.losses || 0}L${Number(sp.bestMetric) > 0 ? ` • ${Number(sp.bestMetric).toFixed(2)}` : ''}</span>
            </div>`).join('')
        : `<div class="tv-row"><span>Awaiting Spring Regatta / Rocket / Fishing Entries...</span><span>0W-0L</span></div>`;
    } else if (heats.length > 0) {
      tvTitle = 'District Pinewood Derby Perfect-N Race Board';
      const trackBanner = onTrackHeat
        ? `<div class="tv-row" style="border:2px solid var(--copper);"><span>🏁 ON TRACK — HEAT #${onTrackHeat.heatNumber}</span><span style="color:var(--copper);">${onTrackHeat.lanes.map((l) => `L${l.laneNumber}: #${escapeHtml(l.carNumber)}`).join(' • ')}</span></div>`
        : `<div class="tv-row"><span>🏁 ALL ${heats.length} PERFECT-N HEATS COMPLETE!</span><span style="color:var(--emerald);">FINAL STANDINGS</span></div>`;
      const deckBanner = onDeckHeat
        ? `<div class="tv-row"><span>⏭ ON DECK — HEAT #${onDeckHeat.heatNumber}</span><span class="muted">${onDeckHeat.lanes.map((l) => `L${l.laneNumber}: #${escapeHtml(l.carNumber)}`).join(' • ')}</span></div>`
        : '';
      const leaderRows = derbyStandings.slice(0, 8).map((c, i) => `
        <div class="tv-row">
          <span>#${i + 1} Car #${escapeHtml(c.carNumber)} (${escapeHtml(c.unitLabel)} • ${escapeHtml(c.rankLabel)})</span>
          <span style="color:var(--emerald);">${c.points} pts${c.averageSec > 0 ? ` • ${c.averageSec.toFixed(3)}s` : ''}</span>
        </div>`).join('');
      rowsHtml = trackBanner + deckBanner + leaderRows;
    } else {
      tvTitle = 'District Pinewood Derby Rank Schedule';
      rowsHtml = (appState.derbyAndCheckIn?.rankHeats || []).map((h) => `
        <div class="tv-row">
          <span>${escapeHtml(h.rankLabel)} (${escapeHtml(h.timeLabel)})</span>
          <span style="color:${h.status === 'ON_TRACK' ? 'var(--copper)' : h.status === 'DONE' ? 'var(--emerald)' : 'var(--muted)'};">${escapeHtml(h.status)}</span>
        </div>`).join('');
    }

    const tvModes = ['FIRST_AID', 'DERBY', 'KLONDIKE', 'SPRING'];
    canvas.innerHTML = `
      <div class="tv-board" style="margin-top:20px;">
        <div class="row-between">
          <div>
            <div class="eyebrow">LIVE STADIUM / GYM-TV DISPLAY • FRONTIER DISTRICT ${room.roomCode && gymTvMode === 'FIRST_AID' ? `• ROOM ${escapeHtml(room.roomCode)}` : ''}</div>
            <h2 style="font-size:32px;margin:4px 0;">${tvTitle}</h2>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" id="tvSwitchModeBtn" class="primary">Next Board (${gymTvMode}) ↻</button>
            <button type="button" id="tvExitBtn">Exit Gym-TV</button>
          </div>
        </div>
        ${rowsHtml}
      </div>
    `;
    document.getElementById('tvSwitchModeBtn').onclick = () => {
      gymTvMode = tvModes[(tvModes.indexOf(gymTvMode) + 1) % tvModes.length];
      render();
    };
    document.getElementById('tvExitBtn').onclick = () => {
      gymTvActive = false;
      render();
    };
    return;
  }

  document.getElementById('navDock').style.display = 'flex';
  document.getElementById('heroSection').style.display = 'grid';

  if (activeTab === 'ACTIVITIES') {
    const procItems = appState.procurementItems || DEFAULT_PROCUREMENT;
    const ledger = appState.expenseLedger || [];
    const incidents = appState.safetyIncidents || [];
    const hospActId = window.__fahHospAct || yrActs[0]?.id || '';
    const hospAct = yrActs.find((a) => a.id === hospActId) || yrActs[0] || {};
    const hospYouth = (Number(hospAct.checkedInYouth) || 0) > 0 ? Number(hospAct.checkedInYouth) : (Number(hospAct.expectedYouthForBudget) || 40);
    const hospAdults = (Number(hospAct.checkedInAdults) || 0) > 0 ? Number(hospAct.checkedInAdults) : Math.max(8, Math.round(hospYouth / 4) + confirmedTeam);
    const hospPlan = computeHospitalityPlan(hospYouth, hospAdults, hospAct.budgetNotes || '');
    const allergyText = Object.entries(hospPlan.allergyBreakdown).map(([k, v]) => `${v} ${k}`).join(' • ') || 'None flagged in CSV notes yet';

    canvas.innerHTML = `
      <div style="display:grid;gap:18px;">
        <div class="row-between">
          <div>
            <strong style="font-size:16px;">${yr} Yearly Activities, 18-Month Horizon &amp; AAR Continuity</strong>
            <div class="muted">Select dates via Council Activities Committee ≥18m ahead • Print 1-Page Flyers • Roll AAR fixes into ${yr + 1}.</div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            ${appState.activities.some((x) => x.cycleYear === yr - 1) ? `<button type="button" id="prevYrBtn">← ${yr - 1}</button>` : ''}
            <button type="button" id="planNextYrBtn">+ Plan ${yr + 1} (18m+)</button>
          </div>
        </div>
        <div class="grid-2">
          ${yrActs.map((a) => {
            const pillCls = a.dateLockStatus === 'COUNCIL_LOCKED' ? 'good' : a.dateLockStatus === 'PROPOSED_TO_COUNCIL' ? 'warn' : a.track === 'DAY_CAMP' ? '' : 'urgent';
            const regUnits = Object.values(a.unitParticipation || {}).filter((v) => v === 'REGISTERED' || v === 'CHECKED_IN').length;
            return `
              <div class="card">
                <div class="row-between">
                  <span class="pill">${escapeHtml(a.track)} • ${escapeHtml(a.seasonLabel)}</span>
                  <button type="button" class="pill ${pillCls}" data-cycle-lock="${escapeHtml(a.id)}">${escapeHtml(a.dateLockStatus)} ↻</button>
                </div>
                <h3>${escapeHtml(a.title)}</h3>
                <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
                  <label class="muted">Target Date
                    <input type="date" value="${escapeHtml(a.targetDate)}" data-date-act="${escapeHtml(a.id)}" />
                  </label>
                  <label class="muted">Venue
                    <input type="text" value="${escapeHtml(a.venue)}" placeholder="HMSR / Hall" data-venue-act="${escapeHtml(a.id)}" />
                  </label>
                </div>
                <label class="muted">AAR: What to Improve Next Year (rolls into ${yr + 1} checklist)
                  <input type="text" value="${escapeHtml(a.aarFix || '')}" placeholder="e.g. Order 25 extra patches; add 2nd scale at check-in" data-aar-act="${escapeHtml(a.id)}" />
                </label>
                <div class="muted">
                  Registered Units: <strong>${regUnits}</strong> • Youth: <strong>${a.checkedInYouth || 0}</strong> • Adults: <strong>${a.checkedInAdults || 0}</strong>
                  ${a.budgetNotes ? `<br/>Notes: ${escapeHtml(a.budgetNotes)}` : ''}
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                  <a class="btn-link" href="${buildGoogleCalendarUrl(a)}" target="_blank" rel="noopener noreferrer">+ Google Calendar</a>
                  <button type="button" data-flyer-act="${escapeHtml(a.id)}">Print 1-Page Flyer</button>
                  <button type="button" data-carry-act="${escapeHtml(a.id)}">Carry AAR → ${yr + 1}</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>

        <div class="grid-2">
          <div class="card">
            <div class="row-between">
              <div>
                <h3>Hospitality, Cracker Barrel &amp; Allergy-Safe Hydration Calculator</h3>
                <div class="muted">Auto-scales 5-gal water igloos, leader/judge coffee &amp; dedicated allergy-safe packs from anonymous CSV flags.</div>
              </div>
            </div>
            <label class="muted">Activity Basis
              <select id="hospActSelect">${yrActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === hospAct.id ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}</select>
            </label>
            <div class="subtile">
              <div><strong>Headcount Basis:</strong> ${hospPlan.youthCount} Youth + ${hospPlan.adultAndStaffCount} Adults/Judges (${hospPlan.totalParticipants} total)</div>
              <div><strong>Hydration:</strong> ${hospPlan.waterGallons} gal potable water (<strong>${hospPlan.fiveGalIgloosNeeded} × 5-gal igloos</strong>)</div>
              <div><strong>Adult / Judge Coffee:</strong> ${hospPlan.adultCoffeeCups} hot cups • <strong>Cracker Barrel:</strong> ${hospPlan.totalParticipants} servings</div>
              <div><strong>Allergy-Safe Packs (${hospPlan.dedicatedAllergySafePacks}):</strong> ${escapeHtml(allergyText)}</div>
              <div><strong>Estimated Hospitality Cost:</strong> $${hospPlan.estimatedCostUsd.toFixed(2)}</div>
            </div>
            <button type="button" class="primary" id="pushHospLedgerBtn">+ Push Hospitality ($${hospPlan.estimatedCostUsd.toFixed(2)}) to Receipt Ledger</button>
          </div>

          <div class="card">
            <h3>Zero-PII Event Health Officer &amp; Near-Miss Safety Log</h3>
            <div class="muted">Anonymous timestamped first-aid &amp; hazard log for Abby Rose Wertman (ext. 1233) &amp; Andrew Nam (ext. 1225) — strictly zero youth names.</div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
              <select id="incGroup">
                <option value="YOUTH">Youth Participant (Zero Name)</option>
                <option value="ADULT_VOLUNTEER">Adult Leader / Volunteer</option>
              </select>
              <select id="incSev">
                <option value="FIRST_AID_ONLY">Minor Station First Aid</option>
                <option value="NEAR_MISS">Near-Miss / Hazard Mitigated</option>
                <option value="PARENT_PICKUP">Parent / Leader Handoff</option>
                <option value="EMS_TRANSPORT">EMS / ER Transport (24h Council)</option>
              </select>
              <input id="incBay" placeholder="Location / Station Bay" />
              <input id="incSummary" placeholder="Observation (e.g. minor blister / wet cords)" />
            </div>
            <input id="incAction" placeholder="Care / Mitigation Taken (e.g. moleskin applied; cones placed)" />
            <button type="button" class="primary" id="addIncBtn">+ Log Zero-PII Safety Case</button>
            <div style="display:grid;gap:6px;">
              ${incidents.length === 0 ? `<div class="muted">0 safety or near-miss incidents logged.</div>` : incidents.map((inc) => `
                <div class="subtile">
                  <div class="row-between">
                    <div>
                      <strong>${escapeHtml(inc.caseCode)} • ${escapeHtml(inc.severity)}</strong> (${escapeHtml(inc.personGroup)} @ ${escapeHtml(inc.locationBay)})
                      <div class="muted">${escapeHtml(inc.timestampLabel)} — ${escapeHtml(inc.summary)} | Action: ${escapeHtml(inc.actionTaken)}</div>
                    </div>
                    <button type="button" data-del-inc="${escapeHtml(inc.id)}">✕</button>
                  </div>
                </div>
              `).join('')}
            </div>
          </div>
        </div>

        <div class="grid-2">
          <div class="card">
            <div class="row-between">
              <div>
                <h3>Patch, Ribbon &amp; Scout Shop Procurement Vault (-45d)</h3>
                <div class="muted">Victoria Krott (Scout Shop, ext. 1210) &amp; Linda Preston (Accounting, ext. 1212)</div>
              </div>
            </div>
            ${procItems.map((p) => {
              const net = Math.max(0, (Number(p.neededQuantity) || 0) - (Number(p.onHandCarryover) || 0));
              return `
                <div class="subtile">
                  <div class="row-between">
                    <strong>${escapeHtml(p.title)}</strong>
                    <button type="button" class="pill ${p.status === 'IN_TOTE' ? 'good' : 'warn'}" data-proc-status="${escapeHtml(p.id)}">${escapeHtml(p.status)} ↻</button>
                  </div>
                  <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;">
                    <label class="muted">Needed<input type="number" min="0" value="${Number(p.neededQuantity) || 0}" data-proc-need="${escapeHtml(p.id)}" /></label>
                    <label class="muted">Tote Carryover<input type="number" min="0" value="${Number(p.onHandCarryover) || 0}" data-proc-carry="${escapeHtml(p.id)}" /></label>
                    <label class="muted">Unit $<input type="number" min="0" step="0.01" value="${Number(p.unitCost) || 0}" data-proc-cost="${escapeHtml(p.id)}" /></label>
                  </div>
                  <div class="muted">Net to Order: <strong>${net}</strong> pcs • Est. Line: <strong>$${(net * (Number(p.unitCost) || 0)).toFixed(2)}</strong></div>
                </div>
              `;
            }).join('')}
          </div>

          <div class="card">
            <h3>Receipt &amp; Financial Closeout Ledger (Linda Preston ext. 1212)</h3>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
              <select id="expAct">${yrActs.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)}</option>`).join('')}</select>
              <select id="expCat">
                <option>Patches/Awards</option>
                <option>Venue/COI</option>
                <option>Program Supplies</option>
                <option>Medical/Moulage</option>
                <option>Hospitality</option>
              </select>
              <input id="expDesc" placeholder="Receipt description" />
              <input id="expAmt" type="number" min="0" step="0.01" placeholder="Amount ($)" />
              <input id="expPayee" placeholder="Reimburse to (Chad Geist)" />
              <input id="expRef" placeholder="Invoice / Receipt #" />
            </div>
            <button type="button" class="primary" id="addExpBtn">+ Log Event Receipt</button>
            <div style="display:grid;gap:8px;">
              ${ledger.length === 0 ? `<div class="muted">No receipts itemized yet. Syncs automatically with your Pixel Closeout PDF.</div>` : ledger.map((e) => `
                <div class="subtile">
                  <div class="row-between">
                    <div>
                      <strong>${escapeHtml(e.category)} • $${Number(e.amount || 0).toFixed(2)}</strong> — ${escapeHtml(e.description)}
                      <div class="muted">${escapeHtml(e.date)} • ${e.reimbursed ? 'Reimbursed ✓' : `Payee: ${escapeHtml(e.payee)}`} ${e.receiptRef ? `(#${escapeHtml(e.receiptRef)})` : ''}</div>
                    </div>
                    <div style="display:flex;gap:6px;">
                      <button type="button" class="pill ${e.reimbursed ? 'good' : 'warn'}" data-reimb-exp="${escapeHtml(e.id)}">${e.reimbursed ? 'Paid ✓' : 'Pending'}</button>
                      <button type="button" data-del-exp="${escapeHtml(e.id)}">✕</button>
                    </div>
                  </div>
                </div>
              `).join('')}
            </div>
          </div>
        </div>
      </div>
    `;

    const prevBtn = document.getElementById('prevYrBtn');
    if (prevBtn) {
      prevBtn.onclick = () => ensureSignedInAndSave((st) => { st.selectedCycleYear = yr - 1; });
    }

    document.getElementById('planNextYrBtn').onclick = () => {
      ensureSignedInAndSave((st) => {
        const next = (st.selectedCycleYear || 2027) + 1;
        st.selectedCycleYear = next;
        if (!st.activities.some((x) => x.cycleYear === next)) {
          const fresh = buildDefaultState().activities.map((x) => ({ ...x, id: x.id.replace('2027', String(next)), cycleYear: next }));
          st.activities.push(...fresh);
        }
      });
    };

    document.getElementById('hospActSelect').onchange = (e) => {
      window.__fahHospAct = e.target.value;
      render();
    };

    document.getElementById('pushHospLedgerBtn').onclick = () => {
      if (!hospAct.id || hospPlan.estimatedCostUsd <= 0) return;
      ensureSignedInAndSave((st) => {
        st.expenseLedger = st.expenseLedger || [];
        st.expenseLedger.push({
          id: `exp-hosp-${Date.now()}`,
          activityId: hospAct.id,
          date: new Date().toISOString().slice(0, 10),
          category: 'Hospitality',
          description: `Hospitality & Hydration (${hospPlan.waterGallons} gal water, ${hospPlan.adultCoffeeCups} coffee, ${hospPlan.dedicatedAllergySafePacks} allergy-safe packs)`,
          payee: st.profile?.name || 'Chad D. Geist',
          amount: Number(hospPlan.estimatedCostUsd.toFixed(2)),
          receiptRef: 'HOSP-EST',
          reimbursed: false,
        });
        const act = st.activities.find((a) => a.id === hospAct.id);
        if (act) act.budgetExpenses = st.expenseLedger.filter((x) => x.activityId === act.id).reduce((s, x) => s + (Number(x.amount) || 0), 0);
      });
    };

    document.getElementById('addIncBtn').onclick = () => {
      const summary = document.getElementById('incSummary').value.trim();
      if (!summary) return;
      const personGroup = document.getElementById('incGroup').value;
      const severity = document.getElementById('incSev').value;
      const locationBay = document.getElementById('incBay').value.trim() || 'Frontier HQ';
      const actionTaken = document.getElementById('incAction').value.trim() || 'Logged & monitored';
      ensureSignedInAndSave((st) => {
        st.safetyIncidents = st.safetyIncidents || [];
        const caseNum = String(st.safetyIncidents.length + 1).padStart(2, '0');
        st.safetyIncidents.push({
          id: `inc-${Date.now()}`,
          caseCode: `CASE-${caseNum}`,
          activityId: hospAct.id || '',
          timestampLabel: new Date().toLocaleString(),
          locationBay,
          personGroup,
          severity,
          summary,
          actionTaken,
          hazardResolved: true,
        });
      });
    };

    canvas.querySelectorAll('[data-del-inc]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.delInc;
        ensureSignedInAndSave((st) => {
          st.safetyIncidents = (st.safetyIncidents || []).filter((x) => x.id !== id);
        });
      };
    });

    canvas.querySelectorAll('[data-flyer-act]').forEach((btn) => {
      btn.onclick = () => {
        const act = (appState.activities || []).find((x) => x.id === btn.dataset.flyerAct);
        if (!act) return;
        const bUrl = board.isLive && board.boardCode ? `${window.location.origin}/?eventBoard=${encodeURIComponent(board.boardCode)}` : '';
        printEventFlyerPoster(act, appState.profile, bUrl);
      };
    });

    canvas.querySelectorAll('[data-aar-act]').forEach((inp) => {
      inp.onchange = () => {
        const id = inp.dataset.aarAct;
        ensureSignedInAndSave((st) => {
          const act = st.activities.find((x) => x.id === id);
          if (act) act.aarFix = inp.value.trim();
        });
      };
    });

    canvas.querySelectorAll('[data-carry-act]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.carryAct;
        ensureSignedInAndSave((st) => {
          const src = st.activities.find((x) => x.id === id);
          if (!src) return;
          const nextYear = (src.cycleYear || 2027) + 1;
          if (!st.activities.some((x) => x.cycleYear === nextYear)) {
            const fresh = buildDefaultState().activities.map((x) => ({ ...x, id: x.id.replace('2027', String(nextYear)), cycleYear: nextYear }));
            st.activities.push(...fresh);
          }
          const dest = st.activities.find((x) => x.cycleYear === nextYear && x.categoryKey === src.categoryKey);
          if (dest) {
            dest.venue = dest.venue || src.venue;
            dest.feePerYouth = dest.feePerYouth || src.feePerYouth;
            dest.fixedCostEstimate = dest.fixedCostEstimate || src.fixedCostEstimate;
            dest.perScoutVariableCost = dest.perScoutVariableCost || src.perScoutVariableCost;
            const fixes = String(src.aarFix || '').split(/[;\n]+/).map((s) => s.trim()).filter(Boolean);
            fixes.forEach((fx, i) => {
              const title = `AAR Improvement (${src.cycleYear}): ${fx}`;
              if (!(dest.checklist || []).some((t) => t.title === title)) {
                dest.checklist = [...(dest.checklist || []), { id: `aar-${Date.now()}-${i}`, title, done: false }];
              }
            });
          }
          st.selectedCycleYear = nextYear;
        });
      };
    });

    canvas.querySelectorAll('[data-cycle-lock]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.cycleLock;
        ensureSignedInAndSave((st) => {
          const act = st.activities.find((x) => x.id === id);
          if (!act || act.track === 'DAY_CAMP') return;
          const order = ['NEEDS_DATE', 'PROPOSED_TO_COUNCIL', 'COUNCIL_LOCKED'];
          act.dateLockStatus = order[(order.indexOf(act.dateLockStatus) + 1) % order.length];
        });
      };
    });

    canvas.querySelectorAll('[data-date-act]').forEach((inp) => {
      inp.onchange = () => {
        const id = inp.dataset.dateAct;
        ensureSignedInAndSave((st) => {
          const act = st.activities.find((x) => x.id === id);
          if (act) act.targetDate = inp.value;
        });
      };
    });

    canvas.querySelectorAll('[data-venue-act]').forEach((inp) => {
      inp.onchange = () => {
        const id = inp.dataset.venueAct;
        ensureSignedInAndSave((st) => {
          const act = st.activities.find((x) => x.id === id);
          if (act) act.venue = inp.value.trim();
        });
      };
    });

    canvas.querySelectorAll('[data-proc-status]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.procStatus;
        ensureSignedInAndSave((st) => {
          const item = (st.procurementItems || []).find((x) => x.id === id);
          if (!item) return;
          const order = ['SPEC_DRAFT', 'QUOTED', 'ORDERED', 'IN_TOTE'];
          item.status = order[(order.indexOf(item.status) + 1) % order.length];
        });
      };
    });
    const bindProcField = (attr, prop) => {
      canvas.querySelectorAll(`[${attr}]`).forEach((inp) => {
        inp.onchange = () => {
          const id = inp.getAttribute(attr);
          ensureSignedInAndSave((st) => {
            const item = (st.procurementItems || []).find((x) => x.id === id);
            if (item) item[prop] = Math.max(0, Number(inp.value) || 0);
          });
        };
      });
    };
    bindProcField('data-proc-need', 'neededQuantity');
    bindProcField('data-proc-carry', 'onHandCarryover');
    bindProcField('data-proc-cost', 'unitCost');

    document.getElementById('addExpBtn').onclick = () => {
      const desc = document.getElementById('expDesc').value.trim();
      const amt = Number(document.getElementById('expAmt').value) || 0;
      if (!desc || amt <= 0) return;
      const activityId = document.getElementById('expAct').value;
      const category = document.getElementById('expCat').value;
      const payee = document.getElementById('expPayee').value.trim() || appState.profile?.name || 'Chad D. Geist';
      const receiptRef = document.getElementById('expRef').value.trim();
      ensureSignedInAndSave((st) => {
        st.expenseLedger = st.expenseLedger || [];
        st.expenseLedger.push({
          id: `exp-${Date.now()}`,
          activityId,
          date: new Date().toISOString().slice(0, 10),
          category,
          description: desc,
          payee,
          amount: amt,
          receiptRef,
          reimbursed: false,
        });
        const act = st.activities.find((a) => a.id === activityId);
        if (act) {
          act.budgetExpenses = st.expenseLedger.filter((x) => x.activityId === activityId).reduce((s, x) => s + (Number(x.amount) || 0), 0);
        }
      });
    };
    canvas.querySelectorAll('[data-reimb-exp]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.reimbExp;
        ensureSignedInAndSave((st) => {
          const e = (st.expenseLedger || []).find((x) => x.id === id);
          if (e) e.reimbursed = !e.reimbursed;
        });
      };
    });
    canvas.querySelectorAll('[data-del-exp]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.delExp;
        ensureSignedInAndSave((st) => {
          const target = (st.expenseLedger || []).find((x) => x.id === id);
          st.expenseLedger = (st.expenseLedger || []).filter((x) => x.id !== id);
          if (target) {
            const act = st.activities.find((a) => a.id === target.activityId);
            if (act) act.budgetExpenses = st.expenseLedger.filter((x) => x.activityId === act.id).reduce((s, x) => s + (Number(x.amount) || 0), 0);
          }
        });
      };
    });
  } else if (activeTab === 'TEAM') {
    const members = appState.teamMembers || [];
    const volBoard = appState.volunteerShiftBoard || { shifts: [...V700.DEFAULT_VOLUNTEER_SHIFTS], pendingClaims: [] };
    const volShifts = volBoard.shifts?.length ? volBoard.shifts : V700.DEFAULT_VOLUNTEER_SHIFTS;
    const volClaims = Array.isArray(volBoard.pendingClaims) ? volBoard.pendingClaims : [];
    const focusedVolActId = volBoard.focusedActivityId || yrActs[0]?.id || '';
    const volLink = volBoard.boardCode ? `${window.location.origin}/?volunteerBoard=${encodeURIComponent(volBoard.boardCode)}` : '';
    const contacts = mergeLeadershipContacts(appState.leadershipContacts);
    const dirFilter = window.__fahDirFilter || 'ALL';
    const shownContacts = contacts.filter((c) => {
      if (dirFilter === 'FRONTIER') return /Frontier|District/i.test(`${c.relationship} ${c.roleTitle}`);
      if (dirFilter === 'COUNCIL') return /Beaver|Council/i.test(c.relationship) || String(c.phone || '').includes('926-3406');
      return true;
    });
    const nextEventGate = yrActs.map((a) => a.targetDate).filter(Boolean).sort()[0] || '';

    canvas.innerHTML = `
      <div style="display:grid;gap:16px;">
        <div class="card">
          <div class="row-between">
            <div>
              <h3>Zero-Login Volunteer Self-Signup &amp; Station Shift Board QR</h3>
              <div class="muted">Broadcast open event-day station roles (zero PII on public board). Parents, Scouters &amp; EMTs scan 1 link, sign in with Google to claim a shift, and land here for 1-tap approval into your Support Team.</div>
            </div>
            <span class="pill ${volBoard.isOpen && volBoard.boardCode ? 'good' : ''}">${volBoard.isOpen && volBoard.boardCode ? `OPEN • ${escapeHtml(volBoard.boardCode)}` : 'Board Offline'}</span>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <select id="volActSelect">${yrActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === focusedVolActId ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}</select>
            <button type="button" class="primary" id="publishVolBoardBtn">${volBoard.isOpen && volBoard.boardCode ? `Refresh Shift Board (${escapeHtml(volBoard.boardCode)})` : 'Open Volunteer Shift Board'}</button>
            ${volBoard.boardCode ? `<button type="button" id="copyVolLinkBtn">Copy Volunteer Signup Link</button>` : ''}
            ${volBoard.boardCode && volBoard.isOpen ? `<a class="btn-link" href="${escapeHtml(volLink)}" target="_blank" rel="noopener noreferrer">Open Volunteer Portal</a>` : ''}
            ${volBoard.boardCode && volBoard.isOpen ? `<button type="button" id="pauseVolBoardBtn">Close Shift Board</button>` : ''}
          </div>
          <div class="grid-2">
            <div class="subtile">
              <strong>Open Event-Day Shift Slots (${volShifts.reduce((s, x) => s + (Number(x.filledCount) || 0), 0)}/${volShifts.reduce((s, x) => s + (Number(x.neededCount) || 1), 0)} Filled)</strong>
              ${volShifts.map((s) => `
                <div class="row-between">
                  <div>
                    <strong>${escapeHtml(s.roleTitle)}</strong>
                    <div class="muted">${escapeHtml(s.stationLabel)} • ${escapeHtml(s.timeWindow)}</div>
                  </div>
                  <span class="pill ${(Number(s.filledCount) || 0) >= (Number(s.neededCount) || 1) ? 'good' : 'warn'}">${Number(s.filledCount) || 0}/${Number(s.neededCount) || 1}</span>
                </div>
              `).join('')}
            </div>
            <div class="subtile">
              <strong>Incoming Volunteer Shift Claims (${volClaims.length})</strong>
              ${volClaims.length === 0 ? `<div class="muted">No volunteer shift claims yet. Share the Volunteer Signup Link at Roundtable or via unit emails!</div>` : volClaims.map((cl) => `
                <div class="row-between">
                  <div>
                    <strong>${escapeHtml(cl.volunteerName)}</strong> — ${escapeHtml(cl.shiftTitle)}
                    <div class="muted">${escapeHtml(cl.unitAffiliation || 'District Volunteer')} • Tags: ${escapeHtml(cl.credentialTagsCsv || 'YPT')}${cl.yptExpirationDate ? ` • YPT ${escapeHtml(cl.yptExpirationDate)}` : ''}${cl.contactNote ? ` • ${escapeHtml(cl.contactNote)}` : ''}</div>
                  </div>
                  ${cl.approvedIntoTeam
                    ? `<span class="pill good">Approved ✓</span>`
                    : `<button type="button" class="emerald" data-approve-claim="${escapeHtml(cl.id)}">Approve into Team</button>`}
                </div>
              `).join('')}
            </div>
          </div>
        </div>

        <div class="card">
          <h3>Ad-Hoc Support Team, Adult YPT / Credential Radar &amp; Appreciation Certificates</h3>
          <div class="muted">Flags adult YPT, Hazardous Weather, BALOO, Rangemaster, EMT &amp; 5-Yr STCA expirations before your next event date (for Training Chair <strong>Andrew Clifford Heizmann</strong>).</div>
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;">
            <input id="tmName" placeholder="Adult Volunteer Name" />
            <select id="tmTrack">
              <option value="CUB_SCOUTS">Cub Scouts (3 Events)</option>
              <option value="SCOUTS_BSA">Scouts BSA (First Aid / Klondike)</option>
              <option value="DAY_CAMP">District Day Camp Support</option>
            </select>
            <input id="tmRole" placeholder="Station / Event Role" />
            <select id="tmRadio">
              <option>Ch 1 HQ</option>
              <option>Ch 3 Medical</option>
              <option>Ch 5 Reg/Parking</option>
              <option>Ch 7 Stations</option>
            </select>
            <label class="muted" style="font-size:12px;">YPT Expires
              <input id="tmYptDate" type="date" />
            </label>
          </div>
          <div style="display:flex;gap:10px;flex-wrap:wrap;">
            ${ADULT_CRED_TAGS.map(([code, lbl]) => `
              <label class="muted" style="display:inline-flex;align-items:center;gap:4px;font-size:12px;">
                <input type="checkbox" value="${escapeHtml(code)}" data-tm-cred ${code === 'YPT' ? 'checked' : ''} /> ${escapeHtml(lbl)}
              </label>
            `).join('')}
          </div>
          <div><button type="button" class="primary" id="addTmBtn">+ Save Team Member</button></div>
          <div style="display:grid;gap:10px;">
            ${members.length === 0 ? `<div class="muted">No Support Team recruits yet — add prospects above; syncs live to your Pixel.</div>` : members.map((m) => {
              const yptV = evaluateMemberYpt(m, nextEventGate);
              const tags = Array.isArray(m.credentialTags) && m.credentialTags.length ? ` • [${m.credentialTags.join(', ')}]` : '';
              return `
                <div class="subtile">
                  <div class="row-between">
                    <div>
                      <strong>${escapeHtml(m.name)}</strong> — ${escapeHtml(m.roleTitle)}
                      <div class="muted">${escapeHtml(m.focusTrack)} • Radio ${escapeHtml(m.radioChannel || 'Ch 1 HQ')} • Served: <strong>${m.eventsServedCount || 0} evt (${m.serviceHours || 0}h)</strong>${escapeHtml(tags)}</div>
                    </div>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                      <span class="pill ${yptV.cls}">${escapeHtml(yptV.badge)}</span>
                      <button type="button" data-log-hr="${escapeHtml(m.id)}">+1 Event (+4h)</button>
                      <button type="button" data-cert-tm="${escapeHtml(m.id)}">Certificate PDF</button>
                      <button type="button" class="pill good" data-stage-tm="${escapeHtml(m.id)}">${escapeHtml(m.stage)} ↻</button>
                    </div>
                  </div>
                </div>
              `;
            }).join('')}
          </div>
        </div>

        <div class="card">
          <div class="row-between">
            <div>
              <h3 style="margin:0;">Frontier District &amp; Beaver Family Service Center Directory</h3>
              <div class="muted">Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • <a href="tel:6109263406" style="color:var(--emerald);">(610) 926-3406</a></div>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              <button type="button" class="${dirFilter === 'ALL' ? 'primary' : ''}" data-dir-filter="ALL">All (${contacts.length})</button>
              <button type="button" class="${dirFilter === 'FRONTIER' ? 'primary' : ''}" data-dir-filter="FRONTIER">Frontier District</button>
              <button type="button" class="${dirFilter === 'COUNCIL' ? 'primary' : ''}" data-dir-filter="COUNCIL">Beaver Center Staff</button>
            </div>
          </div>
          <div class="grid-2">
            ${shownContacts.map((c) => `
              <div class="subtile">
                <div class="row-between">
                  <div>
                    <div class="eyebrow">${escapeHtml(c.roleTitle)}</div>
                    <strong>${escapeHtml(c.personName || 'Open / Unassigned')}</strong>
                  </div>
                  ${c.phone ? `<a class="btn-link" href="${escapeHtml(formatDialTelHref(c.phone))}">${escapeHtml(c.phone)}</a>` : ''}
                </div>
                ${c.notes ? `<div class="muted" style="margin-top:4px;">${escapeHtml(c.notes)}</div>` : ''}
              </div>
            `).join('')}
          </div>
        </div>
      </div>
    `;

    document.getElementById('publishVolBoardBtn').onclick = async () => {
      if (!auth) return;
      if (!auth.currentUser) {
        try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to open a Volunteer Shift Board.', true); return; }
      }
      const user = auth.currentUser;
      if (!user) return;
      const actId = document.getElementById('volActSelect').value;
      const targetAct = (appState.activities || []).find((a) => a.id === actId) || yrActs[0] || {};
      const code = volBoard.boardCode && /^[A-Z0-9]{8,16}$/.test(volBoard.boardCode) ? volBoard.boardCode : V700.generateVolunteerBoardCode();
      const nowIso = new Date().toISOString();
      try {
        await setDoc(doc(db, 'publicVolunteerBoards', code), {
          ownerId: user.uid,
          boardCode: code,
          eventTitle: String(targetAct.title || 'Frontier District Volunteer Signup').slice(0, 120),
          eventDateLabel: String(targetAct.targetDate || `${yr} Cycle`).slice(0, 60),
          venueLabel: String(targetAct.venue || 'Frontier District').slice(0, 160),
          shiftsJson: JSON.stringify(volShifts).slice(0, 39500),
          isOpen: true,
          updatedAt: nowIso,
        });
        await ensureSignedInAndSave((st) => {
          st.volunteerShiftBoard = {
            ...(st.volunteerShiftBoard || {}),
            boardCode: code,
            isOpen: true,
            focusedActivityId: actId,
            shifts: volShifts,
            pendingClaims: st.volunteerShiftBoard?.pendingClaims || [],
          };
        });
      } catch (err) {
        handleFirestoreError(err, 'write', `publicVolunteerBoards/${code}`);
      }
    };

    const copyVolBtn = document.getElementById('copyVolLinkBtn');
    if (copyVolBtn) {
      copyVolBtn.onclick = async () => {
        await navigator.clipboard.writeText(volLink).catch(() => {});
        copyVolBtn.textContent = 'Copied Link ✓';
      };
    }

    const pauseVolBtn = document.getElementById('pauseVolBoardBtn');
    if (pauseVolBtn) {
      pauseVolBtn.onclick = async () => {
        if (!currentUser || !volBoard.boardCode) return;
        const targetAct = (appState.activities || []).find((a) => a.id === focusedVolActId) || yrActs[0] || {};
        try {
          await setDoc(doc(db, 'publicVolunteerBoards', volBoard.boardCode), {
            ownerId: currentUser.uid,
            boardCode: volBoard.boardCode,
            eventTitle: String(targetAct.title || 'Frontier District Volunteer Signup').slice(0, 120),
            eventDateLabel: String(targetAct.targetDate || `${yr} Cycle`).slice(0, 60),
            venueLabel: String(targetAct.venue || 'Frontier District').slice(0, 160),
            shiftsJson: JSON.stringify(volShifts).slice(0, 39500),
            isOpen: false,
            updatedAt: new Date().toISOString(),
          });
          await ensureSignedInAndSave((st) => {
            st.volunteerShiftBoard.isOpen = false;
          });
        } catch (err) {
          handleFirestoreError(err, 'write', `publicVolunteerBoards/${volBoard.boardCode}`);
        }
      };
    }

    canvas.querySelectorAll('[data-approve-claim]').forEach((btn) => {
      btn.onclick = () => {
        const claimId = btn.dataset.approveClaim;
        const claim = volClaims.find((x) => x.id === claimId);
        if (!claim) return;
        ensureSignedInAndSave((st) => {
          V700.approveClaimIntoState(st, claim, focusedVolActId);
        });
      };
    });

    canvas.querySelectorAll('[data-dir-filter]').forEach((btn) => {
      btn.onclick = () => { window.__fahDirFilter = btn.dataset.dirFilter; render(); };
    });
    document.getElementById('addTmBtn').onclick = () => {
      const name = document.getElementById('tmName').value.trim();
      if (!name) return;
      const focusTrack = document.getElementById('tmTrack').value;
      const roleTitle = document.getElementById('tmRole').value.trim() || 'Support Team Member';
      const radioChannel = document.getElementById('tmRadio').value;
      const yptExpirationDate = document.getElementById('tmYptDate').value || '';
      const credentialTags = Array.from(canvas.querySelectorAll('[data-tm-cred]:checked')).map((el) => el.value);
      ensureSignedInAndSave((st) => {
        st.teamMembers.push({
          id: `tm-${Date.now()}`,
          name,
          focusTrack,
          roleTitle,
          radioChannel,
          arrivalTime: '7:45 AM',
          stage: 'ASKED',
          phone: '',
          email: '',
          notes: '',
          eventsServedCount: 0,
          serviceHours: 0,
          credentialTags,
          yptExpirationDate,
          specialtyCertExpirationDate: '',
        });
      });
    };
    canvas.querySelectorAll('[data-log-hr]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.logHr;
        ensureSignedInAndSave((st) => {
          const m = st.teamMembers.find((x) => x.id === id);
          if (!m) return;
          m.eventsServedCount = (m.eventsServedCount || 0) + 1;
          m.serviceHours = (m.serviceHours || 0) + 4;
        });
      };
    });
    canvas.querySelectorAll('[data-cert-tm]').forEach((btn) => {
      btn.onclick = () => {
        const m = (appState.teamMembers || []).find((x) => x.id === btn.dataset.certTm);
        if (m) printVolunteerCertificate(m);
      };
    });
    canvas.querySelectorAll('[data-stage-tm]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.stageTm;
        ensureSignedInAndSave((st) => {
          const m = st.teamMembers.find((x) => x.id === id);
          if (!m) return;
          const order = ['PROSPECT', 'ASKED', 'CONFIRMED', 'APPOINTED'];
          m.stage = order[(order.indexOf(m.stage) + 1) % order.length];
        });
      };
    });
  } else if (activeTab === 'SCENARIOS') {
    const scenarios = appState.medicalScenarios?.length ? appState.medicalScenarios : DEFAULT_SCENARIOS;
    canvas.innerHTML = `
      <div class="row-between" style="margin-bottom:14px;">
        <div>
          <strong>12 Sealed Scouts BSA First Aid Meet Scenarios &amp; Victim Moulage Vault</strong>
          <div class="muted">Click Print Packet to print clean judge rubric &amp; victim acting cards for all stations.</div>
        </div>
        <button type="button" class="primary" onclick="window.print()">Print Scenario Packet</button>
      </div>
      <div class="grid-2">
        ${scenarios.map((sc) => `
          <div class="card">
            <h3>${escapeHtml(sc.title)}</h3>
            <div class="subtile"><strong>Read-Aloud Patrol Prompt:</strong><span>${escapeHtml(sc.prompt)}</span></div>
            <div class="muted"><strong>Victim Moulage &amp; Acting:</strong> ${escapeHtml(sc.moulage)}</div>
            <div class="muted"><strong>Station Supplies:</strong> ${escapeHtml(sc.supplies)}</div>
            <div class="muted"><strong>100-Pt Scoring Key:</strong> ${escapeHtml(sc.rubricKey)}</div>
          </div>
        `).join('')}
      </div>
    `;
  } else if (activeTab === 'VENUES') {
    const venues = appState.venueDirectory?.length ? appState.venueDirectory : DEFAULT_VENUES;
    const allPins = appState.venueMapPins || DEFAULT_PINS;
    const missingMapsKeyAlert = !mapsServerConfig?.apiKey
      ? `<div class="alert-banner" role="alert" style="margin-bottom:14px;">
           <span><strong>Google Maps Platform Notice:</strong> Embedded Maps JavaScript SDK key (<code>GOOGLE_MAPS_CLIENT_KEY</code>) is not configured on this free Starter Tier project (<code>apikeys.googleapis.com</code> disabled until project upgrade). Real-world WGS84 GPS coordinates, 1-tap Satellite View, Parking GPS Pins, and Turn-by-Turn Hospital ER Navigation links remain fully active below.</span>
         </div>`
      : '';
    canvas.innerHTML = `
      ${missingMapsKeyAlert}
      <div class="row-between" style="margin-bottom:12px;">
        <div>
          <strong>Frontier Venues, Real-World WGS84 GPS, Satellite View &amp; Turn-by-Turn ER Overlay</strong>
          <div class="muted">Click anywhere on a venue tactical grid to drop HQ, Medical, Track, Shelter, or Station pins with interpolated WGS84 GPS coordinates (synced with Pixel PDFs &amp; Unit Leader Live Board).</div>
        </div>
      </div>
      <div class="grid-2">
        ${venues.map((v) => {
          const vPins = allPins.filter((p) => p.venueId === v.id);
          const gps = V700.lookupVenueGps(v.id || v.name);
          return `
            <div class="card">
              <div class="row-between">
                <h3>${escapeHtml(v.name)}</h3>
                <span class="pill good">GPS ${gps.hqLat.toFixed(4)}, ${gps.hqLon.toFixed(4)}</span>
              </div>
              <div class="muted">${escapeHtml(v.address)}</div>
              <svg viewBox="0 0 400 180" data-map-venue="${escapeHtml(v.id)}" style="width:100%;height:175px;border-radius:16px;background:#071920;border:1px solid var(--border);cursor:crosshair;">
                <line x1="133" y1="0" x2="133" y2="180" stroke="#183844" stroke-dasharray="4 4"/>
                <line x1="266" y1="0" x2="266" y2="180" stroke="#183844" stroke-dasharray="4 4"/>
                <line x1="0" y1="60" x2="400" y2="60" stroke="#183844" stroke-dasharray="4 4"/>
                <line x1="0" y1="120" x2="400" y2="120" stroke="#183844" stroke-dasharray="4 4"/>
                ${vPins.map((p) => {
                  const cx = Math.round((Number(p.xPct) || 0.5) * 400);
                  const cy = Math.round((Number(p.yPct) || 0.5) * 180);
                  const col = p.category === 'MEDICAL' ? '#f87171' : p.category === 'HQ' ? '#fbbf24' : '#34d399';
                  const pGps = V700.interpolatePinGps(gps, Number(p.xPct) || 0.5, Number(p.yPct) || 0.5);
                  return `<g><title>${escapeHtml(p.label)} (${pGps.lat.toFixed(5)}, ${pGps.lon.toFixed(5)})</title><circle cx="${cx}" cy="${cy}" r="7" fill="${col}"/><text x="${Math.min(315, cx + 10)}" y="${cy + 4}" fill="#edf6f8" font-size="11" font-weight="700">${escapeHtml(p.label)}</text></g>`;
                }).join('')}
              </svg>
              <div style="display:grid;grid-template-columns:1.2fr 0.8fr;gap:8px;">
                <input data-pin-lbl="${escapeHtml(v.id)}" placeholder="New pin label (then click map)" />
                <select data-pin-cat="${escapeHtml(v.id)}">
                  <option>STATION</option><option>HQ</option><option>MEDICAL</option><option>TRACK</option><option>PARKING</option><option>SHELTER</option>
                </select>
              </div>
              <div class="subtile">
                <div><strong>Capacity:</strong> ${escapeHtml(v.capacity)} • <strong>Rain Backup:</strong> ${escapeHtml(v.rainBackup)}</div>
                <div><strong>COI &amp; Permit:</strong> ${escapeHtml(v.coiNotes)}</div>
                <div><strong>Nearest ER:</strong> ${escapeHtml(gps.erName || v.nearestEr)} (${gps.erLat.toFixed(4)}, ${gps.erLon.toFixed(4)})</div>
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;justify-content:space-between;">
                <div style="display:flex;gap:6px;flex-wrap:wrap;">
                  <a class="btn-link" href="${escapeHtml(V700.buildSatelliteUrl(gps.hqLat, gps.hqLon))}" target="_blank" rel="noopener noreferrer">🛰 Satellite Map</a>
                  <a class="btn-link" href="${escapeHtml(V700.buildParkingPinUrl(gps))}" target="_blank" rel="noopener noreferrer">📍 Parking GPS</a>
                  <a class="btn-link" href="${escapeHtml(V700.buildErDirectionsUrl(gps))}" target="_blank" rel="noopener noreferrer">🚑 ER Directions</a>
                </div>
                <span class="muted">${vPins.length} Tactical Pin(s)</span>
              </div>
            </div>
          `;
        }).join('')}
      </div>
    `;
    canvas.querySelectorAll('svg[data-map-venue]').forEach((svg) => {
      svg.onclick = (ev) => {
        const venueId = svg.dataset.mapVenue;
        const rect = svg.getBoundingClientRect();
        const xPct = Math.min(0.94, Math.max(0.06, (ev.clientX - rect.left) / rect.width));
        const yPct = Math.min(0.92, Math.max(0.08, (ev.clientY - rect.top) / rect.height));
        const lblInp = canvas.querySelector(`[data-pin-lbl="${venueId}"]`);
        const catSel = canvas.querySelector(`[data-pin-cat="${venueId}"]`);
        const cat = catSel?.value || 'STATION';
        const label = (lblInp?.value.trim()) || `${cat} Pin`;
        ensureSignedInAndSave((st) => {
          st.venueMapPins = st.venueMapPins || [...DEFAULT_PINS];
          st.venueMapPins.push({ id: `pin-${Date.now()}`, venueId, label, category: cat, xPct, yPct });
        });
      };
    });
  } else if (activeTab === 'EVENT_DAY') {
    const dc = appState.derbyAndCheckIn || {};
    const cars = dc.derbyCars || [];
    const heats = dc.perfectNHeats || [];
    const pendingHeats = heats.filter((h) => !h.completed);
    const activeHeat = pendingHeats[0] || heats[heats.length - 1];
    const onDeckHeat = pendingHeats[1] || null;
    const rotSlots = generateStationRotationGrid(appState.rotationConfig);
    const activePeriodNum = appState.rotationConfig?.activePeriodNumber || 1;
    const activeSlot = rotSlots.find((s) => s.periodNumber === activePeriodNum) || rotSlots[0] || null;
    const baseOrigin = window.location.origin;
    const weatherHold = formatActiveWeatherHoldBanner(dc.lastWeatherHoldEpochMs);
    const focusedBoardId = board.focusedActivityId || yrActs[0]?.id || '';
    const boardLink = board.boardCode ? `${baseOrigin}/?eventBoard=${encodeURIComponent(board.boardCode)}` : '';
    const activeDispatches = (appState.tacticalDispatches || []).filter((d) => !d.resolved);
    const unitSubs = (appState.unitBoardSubmissions || []).slice(-6).reverse();
    const cubSpring = appState.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
    const springMatches = cubSpring.matches || [];
    const openSpringMatches = springMatches.filter((m) => !m.winnerCraft && m.craftB !== 'BYE');

    canvas.innerHTML = `
      <div style="display:grid;gap:18px;">
        <div class="card">
          <div class="row-between">
            <div>
              <h3>Two-Way Unit Leader Live Event Board QR (` + '`?eventBoard=<CODE>`' + `) &amp; 30m Weather Hold PA</h3>
              <div class="muted">Zero-login public schedule, active period, standings, GPS &amp; tactical radio ticker — plus Google-authenticated Unit Gate Arrival Check-Ins &amp; Post-Event Unit AAR ratings (zero youth PII).</div>
            </div>
            <span class="pill ${board.isLive && board.boardCode ? 'good' : ''}">${board.isLive && board.boardCode ? `LIVE • ${escapeHtml(board.boardCode)}` : 'Board Offline'}</span>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <select id="boardActSelect">${yrActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === focusedBoardId ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}</select>
            <button type="button" class="primary" id="publishBoardBtn">${board.isLive && board.boardCode ? `Refresh Unit Board (${escapeHtml(board.boardCode)})` : 'Broadcast Live Unit Board'}</button>
            ${board.boardCode ? `<button type="button" id="copyBoardLinkBtn">Copy Unit Leader Link</button>` : ''}
            ${board.boardCode && board.isLive ? `<a class="btn-link" href="${escapeHtml(boardLink)}" target="_blank" rel="noopener noreferrer">Open Live Board</a>` : ''}
            ${board.boardCode && board.isLive ? `<button type="button" id="pauseBoardBtn">Pause Board</button>` : ''}
            <button type="button" id="toggleWxHoldBtn">${weatherHold ? 'Clear 30m Weather Hold' : '⚡ Trigger 30m Weather Hold'}</button>
            <button type="button" id="paWxHoldBtn">🔊 PA Weather Hold</button>
          </div>
          ${weatherHold ? `<div class="subtile" style="border:1.5px solid #f87171;"><strong>${escapeHtml(weatherHold)}</strong></div>` : ''}
        </div>

        <div class="card">
          <div class="row-between">
            <div>
              <h3>Tactical Radio Dispatch Deck (Synced with Pixel Watch 4 &amp; Live Board) &amp; Unit Gate / AAR Feed</h3>
              <div class="muted">Fire 1-tap dispatches across Pixel Phone, Pixel Watch 4 &amp; Unit Leader Live Board, and monitor incoming Cubmaster/Scoutmaster Gate Check-Ins &amp; AARs.</div>
            </div>
            <span class="pill ${activeDispatches.length ? 'warn' : 'good'}">${activeDispatches.length} Active Dispatch(es)</span>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <input id="dispStation" value="HQ / Ch 1" placeholder="Station / Bay" style="max-width:190px;" />
            <button type="button" data-fire-disp="MEDICAL">🚑 Medical Assist (Ch 3)</button>
            <button type="button" data-fire-disp="HYDRATION">🧊 Water / Ice Resupply</button>
            <button type="button" data-fire-disp="TRACK_READY">🏁 Track Ready + PA</button>
            <button type="button" data-fire-disp="GATE_CLEAR">✅ Gate Check-In Complete</button>
          </div>
          <div class="grid-2">
            <div class="subtile">
              <strong>Active Tactical Dispatches</strong>
              ${activeDispatches.length === 0 ? `<div class="muted">Radio net clear — no active dispatches.</div>` : activeDispatches.map((d) => `
                <div class="row-between">
                  <div>
                    <strong>[${escapeHtml(d.code)}] ${escapeHtml(d.stationLabel)}</strong> — ${escapeHtml(d.message)}
                    <div class="muted">${escapeHtml(d.sourceDevice || 'WEB_HQ')} • ${escapeHtml(d.createdAtLabel || '')}</div>
                  </div>
                  <button type="button" class="pill good" data-resolve-disp="${escapeHtml(d.id)}">Resolve ✓</button>
                </div>
              `).join('')}
            </div>
            <div class="subtile">
              <strong>Recent Unit Gate Check-Ins &amp; AAR Ratings (${(appState.unitBoardSubmissions || []).length})</strong>
              ${unitSubs.length === 0 ? `<div class="muted">When unit leaders submit a Gate Arrival Check-In or Post-Event AAR on <code>?eventBoard=${escapeHtml(board.boardCode || 'CODE')}</code>, headcounts &amp; AAR notes merge automatically!</div>` : unitSubs.map((u) => `
                <div>
                  <strong>${escapeHtml(u.unitLabel)}</strong> • <span class="pill ${u.submissionType === 'GATE_CHECKIN' ? 'good' : 'warn'}">${u.submissionType === 'GATE_CHECKIN' ? `${u.youthCount || 0}Y + ${u.adultCount || 0}A Arrived` : `${'★'.repeat(Math.min(5, Math.max(1, Number(u.ratingStars) || 5)))} AAR`}</span>
                  <div class="muted">${escapeHtml(u.submissionType === 'GATE_CHECKIN' ? (u.dietarySummary || 'Two-deep verified at gate') : [u.aarKeep, u.aarFix ? `Improve: ${u.aarFix}` : ''].filter(Boolean).join(' • '))}</div>
                </div>
              `).join('')}
            </div>
          </div>
        </div>

        <div class="grid-2">
          <div class="card">
            <div class="row-between">
              <h3>Live Multi-Judge Room &amp; First Aid Scorer</h3>
              <div style="display:flex;gap:6px;align-items:center;">
                <button type="button" id="paFirstAidBtn">🔊 PA Scenario</button>
                ${room.roomCode ? `<span class="pill ${room.isOpen ? 'good' : 'warn'}">${room.isOpen ? 'LIVE' : 'LOCKED'} • ${escapeHtml(room.roomCode)}</span>` : ''}
              </div>
            </div>
            <div class="subtile">
              <div class="muted">Open a Live Judge Room so volunteer station judges scan/open a link on any phone (zero app install) and stream patrol scores straight to Gym-TV.</div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                <button type="button" class="primary" id="openLiveRoomBtn">${room.roomCode ? `Re-Sync Room ${escapeHtml(room.roomCode)}` : 'Open Live Multi-Judge Room'}</button>
                ${room.roomCode ? `<button type="button" id="toggleLiveRoomBtn">${room.isOpen ? 'Lock Room' : 'Reopen Room'}</button>` : ''}
              </div>
              ${room.roomCode ? `
                <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:4px;">
                  ${VALID_STATIONS.map((st) => {
                    const link = `${baseOrigin}/?judgeRoom=${encodeURIComponent(room.roomCode)}&station=${encodeURIComponent(st)}`;
                    return `<button type="button" data-copy-judge="${escapeHtml(link)}">Copy ${escapeHtml(st)} Link</button>`;
                  }).join('')}
                </div>
              ` : ''}
            </div>

            <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
              <input id="faUnit" value="Troop 358" placeholder="Troop #" />
              <input id="faPatrol" placeholder="Patrol Name (Zero PII)" />
            </div>
            <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px;">
              <label class="muted">Safety/20<input id="faS1" type="number" min="0" max="20" value="18" /></label>
              <label class="muted">Skill/40<input id="faS2" type="number" min="0" max="40" value="36" /></label>
              <label class="muted">Team/20<input id="faS3" type="number" min="0" max="20" value="18" /></label>
              <label class="muted">EMS/20<input id="faS4" type="number" min="0" max="20" value="18" /></label>
            </div>
            <button type="button" class="primary" id="saveFaBtn">Record HQ Patrol Score</button>
            <div style="display:grid;gap:8px;">
              ${standings.map((s, idx) => `
                <div class="subtile"><div class="row-between"><strong>#${idx + 1} ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</strong><span class="pill good">${s.total} pts (${s.stations} stn)</span></div></div>
              `).join('')}
            </div>
          </div>

          <div class="card">
            <div class="row-between">
              <h3>Pinewood Derby Perfect-N 4-Lane Engine</h3>
              <button type="button" class="emerald" id="buildPerfectNBtn" ${cars.length ? '' : 'disabled'}>Build 4-Lane Heats (${cars.length} Cars)</button>
            </div>
            <div style="display:grid;grid-template-columns:0.8fr 1.1fr 1fr auto;gap:8px;">
              <input id="pwCarNum" placeholder="Car #" />
              <input id="pwPack" value="Pack 307" placeholder="Pack #" />
              <select id="pwRank">${CUB_RANKS.map((r) => `<option>${escapeHtml(r)}</option>`).join('')}</select>
              <button type="button" class="primary" id="addPwCarBtn">+ Car</button>
            </div>
            ${activeHeat ? `
              <div class="subtile">
                <div class="row-between">
                  <strong>${activeHeat.completed ? `All ${heats.length} Heats Complete` : `ON TRACK • Heat #${activeHeat.heatNumber} of ${heats.length}`}</strong>
                  <button type="button" id="paDerbyHeatBtn">🔊 PA Callout</button>
                </div>
                ${activeHeat.lanes.map((ln) => `
                  <div class="row-between">
                    <span>Lane ${ln.laneNumber}: <strong>Car #${escapeHtml(ln.carNumber)}</strong> ${ln.elapsedSec > 0 ? `(${ln.elapsedSec.toFixed(3)}s)` : ''}</span>
                    <div style="display:flex;gap:4px;">
                      ${[1, 2, 3, 4].map((pl) => `<button type="button" class="${ln.finishPlace === pl ? 'primary' : ''}" data-pw-lane="${ln.laneNumber}" data-pw-place="${pl}">${pl}</button>`).join('')}
                    </div>
                  </div>
                `).join('')}
                <div style="display:grid;grid-template-columns:1fr auto;gap:8px;margin-top:6px;">
                  <input id="pwTimerInput" placeholder="Electronic timer secs: 3.041, 3.088, 3.112, 3.195" />
                  <button type="button" id="applyPwTimerBtn">Apply Timer</button>
                </div>
              </div>
            ` : `<div class="muted">Check in cars by Car # &amp; Pack # above (Zero Youth PII), then click Build 4-Lane Heats so every car runs once in every lane.</div>`}
            <div style="display:grid;gap:6px;">
              ${derbyStandings.slice(0, 8).map((c, idx) => `
                <div class="subtile"><div class="row-between"><strong>#${idx + 1} Car #${escapeHtml(c.carNumber)} (${escapeHtml(c.unitLabel)} • ${escapeHtml(c.rankLabel)})</strong><span class="pill good">${c.points} pts${c.averageSec > 0 ? ` • ${c.averageSec.toFixed(3)}s` : ''}</span></div></div>
              `).join('')}
            </div>
          </div>
        </div>

        <div class="grid-2">
          <div class="card">
            <div class="row-between">
              <h3>Scouts BSA Klondike Derby &amp; Camporee Scorer</h3>
              <span class="pill good">14-Pt Sled + 6 Towns + Sprint</span>
            </div>
            <div class="muted">Score patrol sled gear inspection (0–28 pts), 6 Yukon town skill checkpoints (0–20 pts each), Gold Nuggets bonus, and Sled Sprint stopwatch seconds (also loggable from Pixel Watch 4).</div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
              <input id="klUnit" value="Troop 358" placeholder="Troop #" />
              <input id="klPatrol" placeholder="Patrol Name (Zero PII)" />
            </div>
            <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;">
              <label class="muted">Sled Gear /28<input id="klSled" type="number" min="0" max="28" value="26" /></label>
              <label class="muted">Gold Nuggets /25<input id="klNuggets" type="number" min="0" max="25" value="10" /></label>
              <label class="muted">Sprint (sec)<input id="klSprintSec" type="number" min="0" value="145" /></label>
            </div>
            <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;">
              ${V700.DEFAULT_KLONDIKE_TOWNS.map((t, idx) => `
                <label class="muted" style="font-size:11.5px;">T${idx + 1}/20<input data-kl-town="${escapeHtml(t)}" type="number" min="0" max="20" value="18" /></label>
              `).join('')}
            </div>
            <button type="button" class="primary" id="saveKlondikeBtn">+ Record Klondike Patrol Score</button>
            <div style="display:grid;gap:6px;">
              ${klondikeStandings.map((k) => `
                <div class="subtile">
                  <div class="row-between">
                    <strong>#${k.rank} ${escapeHtml(k.unitLabel)} • ${escapeHtml(k.patrolName)}</strong>
                    <span class="pill good">${k.totalPoints} pts (🛷 ${escapeHtml(k.sledTime)})</span>
                  </div>
                  <div class="muted">Sled ${k.sledPoints}/28 • Towns ${k.townPoints}/120 • Nuggets +${k.nuggetsBonus} • Sprint Bonus +${k.sprintBonus}</div>
                </div>
              `).join('')}
            </div>
          </div>

          <div class="card">
            <div class="row-between">
              <h3>Cub Spring Regatta, Space Rocket &amp; Fishing Derby</h3>
              <select id="springModeSelect" style="max-width:195px;">
                <option value="RAINGUTTER_REGATTA" ${cubSpring.eventMode === 'RAINGUTTER_REGATTA' ? 'selected' : ''}>⛵ Raingutter Regatta</option>
                <option value="SPACE_ROCKET_DERBY" ${cubSpring.eventMode === 'SPACE_ROCKET_DERBY' ? 'selected' : ''}>🚀 Space Rocket Derby</option>
                <option value="FISHING_DERBY" ${cubSpring.eventMode === 'FISHING_DERBY' ? 'selected' : ''}>🎣 Fishing Derby</option>
              </select>
            </div>
            <div style="display:grid;grid-template-columns:0.8fr 1fr 0.9fr 0.8fr auto;gap:8px;">
              <input id="spCraftNum" placeholder="Boat/Tag #" />
              <input id="spPack" value="Pack 307" placeholder="Pack #" />
              <select id="spRank">${CUB_RANKS.map((r) => `<option>${escapeHtml(r)}</option>`).join('')}</select>
              <input id="spMetric" type="number" min="0" step="0.1" placeholder="Ft / In" />
              <button type="button" class="primary" id="addSpringEntryBtn">+ Entry</button>
            </div>
            <div class="row-between">
              <span class="muted">${(cubSpring.entries || []).length} Checked-In Craft / Tag(s) (Zero Youth PII)</span>
              <button type="button" class="emerald" id="nextSpringRoundBtn" ${(cubSpring.entries || []).length >= 2 && openSpringMatches.length === 0 ? '' : 'disabled'}>⚡ Next Double-Elim Round</button>
            </div>
            ${openSpringMatches.length ? `
              <div class="subtile">
                <strong>Active Double-Elimination Heats (Tap Winner)</strong>
                ${openSpringMatches.map((m) => `
                  <div class="row-between">
                    <span>M#${m.matchNumber} (R${m.roundNumber} ${escapeHtml(m.bracketSide)}):</span>
                    <div style="display:flex;gap:6px;">
                      <button type="button" class="primary" data-sp-match="${m.matchNumber}" data-sp-win="${escapeHtml(m.craftA)}">#${escapeHtml(m.craftA)} Wins</button>
                      <button type="button" class="primary" data-sp-match="${m.matchNumber}" data-sp-win="${escapeHtml(m.craftB)}">#${escapeHtml(m.craftB)} Wins</button>
                    </div>
                  </div>
                `).join('')}
              </div>
            ` : ''}
            <div style="display:grid;gap:6px;">
              ${springStandings.slice(0, 8).map((sp, idx) => `
                <div class="subtile"><div class="row-between"><strong>#${idx + 1} #${escapeHtml(sp.craftNumber)} (${escapeHtml(sp.unitLabel)} • ${escapeHtml(sp.rankLabel)})</strong><span class="pill good">${sp.wins || 0}W – ${sp.losses || 0}L${Number(sp.bestMetric) > 0 ? ` • ${Number(sp.bestMetric).toFixed(1)}` : ''}</span></div></div>
              `).join('')}
            </div>
          </div>
        </div>

        <div class="card">
          <div class="row-between">
            <div>
              <h3>Cub Event &amp; Day Camp Station Rotation Bell Matrix (Active: Period ${activePeriodNum})</h3>
              <div class="muted">Zero-collision cyclic Pack/Den rotation schedule (${appState.rotationConfig?.blockMinutes || 25}m station + ${appState.rotationConfig?.passingMinutes ?? 5}m transition).</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button type="button" id="paRotationBtn">🔊 PA Bell Callout</button>
              <button type="button" id="nextPeriodBtn">Next Period →</button>
              <button type="button" onclick="window.print()">Print Rotation Matrix</button>
            </div>
          </div>
          <div class="grid-2">
            ${rotSlots.map((slot) => `
              <div class="subtile" style="${slot.periodNumber === activePeriodNum ? 'border:1.5px solid var(--emerald);' : ''}">
                <strong>Period ${slot.periodNumber} (${escapeHtml(slot.startClock)} – ${escapeHtml(slot.endClock)}) ${slot.periodNumber === activePeriodNum ? '• ACTIVE' : ''}</strong>
                <div class="muted">${slot.assignments.map((a) => `• ${escapeHtml(a.group)} → ${escapeHtml(a.station)}`).join('<br/>')}</div>
              </div>
            `).join('')}
          </div>
        </div>
      </div>
    `;

    document.getElementById('publishBoardBtn').onclick = async () => {
      if (!auth) return;
      if (!auth.currentUser) {
        try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to broadcast a Unit Leader Live Board.', true); return; }
      }
      const user = auth.currentUser;
      if (!user) return;
      const focusedId = document.getElementById('boardActSelect').value;
      const code = board.boardCode && /^[A-Z0-9]{8,16}$/.test(board.boardCode) ? board.boardCode : generateEventBoardCode();
      const nowIso = new Date().toISOString();
      try {
        const boardDoc = buildPublicEventBoardFirestoreDoc(user.uid, appState, code, focusedId, true);
        await setDoc(doc(db, 'publicEventBoards', code), boardDoc);
        await ensureSignedInAndSave((st) => {
          st.publicEventBoard = {
            boardCode: code,
            isLive: true,
            focusedActivityId: focusedId,
            lastBroadcastIso: nowIso,
          };
        });
      } catch (err) {
        handleFirestoreError(err, 'write', `publicEventBoards/${code}`);
      }
    };

    const copyBoardBtn = document.getElementById('copyBoardLinkBtn');
    if (copyBoardBtn) {
      copyBoardBtn.onclick = async () => {
        await navigator.clipboard.writeText(boardLink).catch(() => {});
        copyBoardBtn.textContent = 'Copied Link ✓';
      };
    }

    const pauseBoardBtn = document.getElementById('pauseBoardBtn');
    if (pauseBoardBtn) {
      pauseBoardBtn.onclick = async () => {
        if (!currentUser || !board.boardCode) return;
        try {
          const pausedDoc = buildPublicEventBoardFirestoreDoc(currentUser.uid, appState, board.boardCode, focusedBoardId, false);
          await setDoc(doc(db, 'publicEventBoards', board.boardCode), pausedDoc);
          await ensureSignedInAndSave((st) => {
            st.publicEventBoard.isLive = false;
          });
        } catch (err) {
          handleFirestoreError(err, 'write', `publicEventBoards/${board.boardCode}`);
        }
      };
    }

    canvas.querySelectorAll('[data-fire-disp]').forEach((btn) => {
      btn.onclick = () => {
        const code = btn.dataset.fireDisp;
        const stationLabel = document.getElementById('dispStation').value.trim() || 'HQ / Ch 1';
        const msgMap = {
          MEDICAL: `Medical / Health Officer requested at ${stationLabel} (Ch 3 Medical)`,
          HYDRATION: `Water & ice igloo resupply requested at ${stationLabel}`,
          TRACK_READY: `Track & staging table ready at ${stationLabel} — next heat report now`,
          GATE_CLEAR: `Gate arrival check-in verified complete at ${stationLabel}`,
        };
        const message = msgMap[code] || `Dispatch from ${stationLabel}`;
        if (code === 'TRACK_READY') speakBrowserPa(`Attention Frontier District racers and patrols! ${message}.`);
        ensureSignedInAndSave((st) => {
          st.tacticalDispatches = st.tacticalDispatches || [];
          st.tacticalDispatches.push({
            id: `disp-${Date.now()}`,
            code,
            stationLabel,
            message,
            sourceDevice: 'WEB_HQ',
            createdAtLabel: new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }),
            resolved: false,
          });
        });
      };
    });

    canvas.querySelectorAll('[data-resolve-disp]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.resolveDisp;
        ensureSignedInAndSave((st) => {
          st.tacticalDispatches = (st.tacticalDispatches || []).map((d) => (d.id === id ? { ...d, resolved: true } : d));
        });
      };
    });

    document.getElementById('saveKlondikeBtn').onclick = () => {
      const patrolName = document.getElementById('klPatrol').value.trim();
      if (!patrolName) return;
      const unitLabel = document.getElementById('klUnit').value.trim() || 'Troop';
      const sledInspectionPoints = Math.min(28, Math.max(0, Number(document.getElementById('klSled').value) || 0));
      const goldNuggetsBonus = Math.min(25, Math.max(0, Number(document.getElementById('klNuggets').value) || 0));
      const sledRaceElapsedSec = Math.max(0, Number(document.getElementById('klSprintSec').value) || 0);
      const townSkillPoints = {};
      canvas.querySelectorAll('[data-kl-town]').forEach((inp) => {
        townSkillPoints[inp.dataset.klTown] = Math.min(20, Math.max(0, Number(inp.value) || 0));
      });
      ensureSignedInAndSave((st) => {
        st.klondikeDerby = st.klondikeDerby || { patrolRuns: [] };
        st.klondikeDerby.patrolRuns = (st.klondikeDerby.patrolRuns || []).filter(
          (r) => !(String(r.unitLabel).toLowerCase() === unitLabel.toLowerCase() && String(r.patrolName).toLowerCase() === patrolName.toLowerCase())
        );
        st.klondikeDerby.patrolRuns.push({
          id: `kl-${Date.now()}`,
          unitLabel,
          patrolName,
          sledInspectionPoints,
          townSkillPoints,
          goldNuggetsBonus,
          sledRaceElapsedSec,
        });
      });
    };

    document.getElementById('springModeSelect').onchange = (e) => {
      const mode = e.target.value;
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = st.cubSpringDerby || { entries: [], matches: [] };
        st.cubSpringDerby.eventMode = mode;
      });
    };

    document.getElementById('addSpringEntryBtn').onclick = () => {
      const craftNumber = document.getElementById('spCraftNum').value.trim();
      if (!craftNumber) return;
      const unitLabel = document.getElementById('spPack').value.trim() || 'Pack';
      const rankLabel = document.getElementById('spRank').value;
      const bestMetric = Math.max(0, Number(document.getElementById('spMetric').value) || 0);
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = st.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
        st.cubSpringDerby.entries = (st.cubSpringDerby.entries || []).filter((x) => x.craftNumber.toLowerCase() !== craftNumber.toLowerCase());
        st.cubSpringDerby.entries.push({
          id: `sp-${Date.now()}`,
          craftNumber,
          unitLabel,
          rankLabel,
          wins: 0,
          losses: 0,
          bestMetric,
        });
      });
    };

    document.getElementById('nextSpringRoundBtn').onclick = () => {
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = V700.generateNextSpringRound(st.cubSpringDerby || {});
      });
    };

    canvas.querySelectorAll('[data-sp-match]').forEach((btn) => {
      btn.onclick = () => {
        const matchNum = Number(btn.dataset.spMatch);
        const winCraft = btn.dataset.spWin;
        ensureSignedInAndSave((st) => {
          st.cubSpringDerby = V700.recordSpringMatchWinner(st.cubSpringDerby || {}, matchNum, winCraft);
        });
      };
    });

    document.getElementById('toggleWxHoldBtn').onclick = () => {
      ensureSignedInAndSave((st) => {
        st.derbyAndCheckIn.lastWeatherHoldEpochMs = weatherHold ? 0 : Date.now();
      });
    };

    document.getElementById('paWxHoldBtn').onclick = () => {
      speakBrowserPa('Attention all Frontier District Scouts, leaders, and station judges. A 30-minute Scouting America severe weather hold is now active. Pause all outdoor activities immediately and move calmly to the main indoor hall or covered pavilions.');
    };

    document.getElementById('paFirstAidBtn').onclick = () => {
      const sc = String(appState.firstAidMeet?.activeScenarioTitle || 'Scenario 1').replace(/^\d+\.\s*/, '');
      const mins = Math.ceil((appState.firstAidMeet?.problemDurationSec || 720) / 60);
      speakBrowserPa(`Attention Scouts BSA patrols! ${sc} is now underway. You have ${mins} minutes on the clock. Scene safety first — begin!`);
    };

    const paDerbyBtn = document.getElementById('paDerbyHeatBtn');
    if (paDerbyBtn && activeHeat) {
      paDerbyBtn.onclick = () => {
        if (activeHeat.completed) {
          speakBrowserPa('Attention Frontier District Pinewood Derby racers! All scheduled heats are now complete. Please gather near the awards stage for our championship trophy presentation.');
          return;
        }
        const laneCall = activeHeat.lanes.map((l) => `Lane ${l.laneNumber}, Car ${l.carNumber}`).join(', ');
        const deckCall = onDeckHeat ? ` On deck at the staging table for Heat ${onDeckHeat.heatNumber}: ${onDeckHeat.lanes.map((l) => `Car ${l.carNumber}`).join(', ')}.` : '';
        speakBrowserPa(`Attention Pinewood Derby racers! Heat ${activeHeat.heatNumber} is now on track: ${laneCall}.${deckCall}`);
      };
    }

    document.getElementById('paRotationBtn').onclick = () => {
      if (!activeSlot) return;
      const moves = activeSlot.assignments.map((a) => `${a.group} report to ${a.station}`).join('. ');
      speakBrowserPa(`Frontier District station rotation bell! Period ${activeSlot.periodNumber}, ${activeSlot.startClock} to ${activeSlot.endClock}, begins shortly. ${moves}.`);
    };

    document.getElementById('nextPeriodBtn').onclick = () => {
      if (!rotSlots.length) return;
      ensureSignedInAndSave((st) => {
        const cur = st.rotationConfig?.activePeriodNumber || 1;
        st.rotationConfig.activePeriodNumber = (cur % rotSlots.length) + 1;
      });
    };

    document.getElementById('openLiveRoomBtn').onclick = async () => {
      if (!auth) return;
      if (!auth.currentUser) {
        try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to open a Live Judge Room.', true); return; }
      }
      const user = auth.currentUser;
      if (!user) return;
      const code = room.roomCode && /^[A-Z0-9]{8,16}$/.test(room.roomCode) ? room.roomCode : generateRoomCode();
      const nowIso = new Date().toISOString();
      try {
        await setDoc(doc(db, 'liveMeetRooms', code), {
          ownerId: user.uid,
          roomCode: code,
          meetTitle: 'Frontier District Fall First Aid Meet',
          isOpen: true,
          updatedAt: nowIso,
        });
        await ensureSignedInAndSave((st) => {
          st.firstAidMeet.liveRoom = {
            roomCode: code,
            isOpen: true,
            meetTitle: 'Frontier District Fall First Aid Meet',
            lastSyncedIso: nowIso,
          };
        });
      } catch (err) {
        handleFirestoreError(err, 'write', `liveMeetRooms/${code}`);
      }
    };

    const toggleBtn = document.getElementById('toggleLiveRoomBtn');
    if (toggleBtn) {
      toggleBtn.onclick = async () => {
        if (!currentUser || !room.roomCode) return;
        const nextOpen = !room.isOpen;
        const nowIso = new Date().toISOString();
        try {
          await setDoc(doc(db, 'liveMeetRooms', room.roomCode), {
            ownerId: currentUser.uid,
            roomCode: room.roomCode,
            meetTitle: room.meetTitle || 'Frontier District Fall First Aid Meet',
            isOpen: nextOpen,
            updatedAt: nowIso,
          });
          await ensureSignedInAndSave((st) => {
            st.firstAidMeet.liveRoom.isOpen = nextOpen;
            st.firstAidMeet.liveRoom.lastSyncedIso = nowIso;
          });
        } catch (err) {
          handleFirestoreError(err, 'write', `liveMeetRooms/${room.roomCode}`);
        }
      };
    }

    canvas.querySelectorAll('[data-copy-judge]').forEach((btn) => {
      btn.onclick = async () => {
        const link = btn.dataset.copyJudge;
        await navigator.clipboard.writeText(link).catch(() => {});
        btn.textContent = 'Copied ✓';
      };
    });

    document.getElementById('saveFaBtn').onclick = () => {
      const patrolName = document.getElementById('faPatrol').value.trim();
      if (!patrolName) return;
      const unitLabel = document.getElementById('faUnit').value.trim() || 'Troop';
      const s1 = Math.min(20, Math.max(0, Number(document.getElementById('faS1').value) || 0));
      const s2 = Math.min(40, Math.max(0, Number(document.getElementById('faS2').value) || 0));
      const s3 = Math.min(20, Math.max(0, Number(document.getElementById('faS3').value) || 0));
      const s4 = Math.min(20, Math.max(0, Number(document.getElementById('faS4').value) || 0));
      ensureSignedInAndSave((st) => {
        st.firstAidMeet.patrolScores.push({
          id: `fa-${Date.now()}`,
          unitLabel,
          patrolName,
          scenarioTitle: st.firstAidMeet.activeScenarioTitle || 'Scenario 1',
          sceneSafety20: s1,
          primarySkill40: s2,
          teamwork20: s3,
          emsTransport20: s4,
          judgeNotes: '',
          scoredAtDate: new Date().toISOString().slice(0, 10)
        });
      });
    };

    document.getElementById('addPwCarBtn').onclick = () => {
      const carNumber = document.getElementById('pwCarNum').value.trim();
      if (!carNumber) return;
      const unitLabel = document.getElementById('pwPack').value.trim() || 'Pack';
      const rankLabel = document.getElementById('pwRank').value;
      ensureSignedInAndSave((st) => {
        st.derbyAndCheckIn.derbyCars = (st.derbyAndCheckIn.derbyCars || []).filter((c) => c.carNumber.toLowerCase() !== carNumber.toLowerCase());
        st.derbyAndCheckIn.derbyCars.push({
          id: `car-${Date.now()}`,
          carNumber,
          unitLabel,
          rankLabel,
          weightOz: 5.0,
          passedInspection: true,
        });
        st.derbyAndCheckIn.carsPassedInspection = Math.max(st.derbyAndCheckIn.carsPassedInspection || 0, st.derbyAndCheckIn.derbyCars.length);
      });
    };

    document.getElementById('buildPerfectNBtn').onclick = () => {
      ensureSignedInAndSave((st) => {
        st.derbyAndCheckIn.perfectNHeats = generatePerfectNHeats(st.derbyAndCheckIn.derbyCars || [], 4);
        st.derbyAndCheckIn.heatsCompleted = 0;
      });
    };

    canvas.querySelectorAll('[data-pw-lane]').forEach((btn) => {
      btn.onclick = () => {
        const laneNum = Number(btn.dataset.pwLane);
        const place = Number(btn.dataset.pwPlace);
        ensureSignedInAndSave((st) => {
          const h = (st.derbyAndCheckIn.perfectNHeats || []).find((x) => !x.completed) || st.derbyAndCheckIn.perfectNHeats.slice(-1)[0];
          if (!h) return;
          h.lanes = h.lanes.map((l) => (l.laneNumber === laneNum ? { ...l, finishPlace: place } : l));
          h.completed = h.lanes.every((l) => l.finishPlace > 0);
          st.derbyAndCheckIn.heatsCompleted = st.derbyAndCheckIn.perfectNHeats.filter((x) => x.completed).length;
        });
      };
    });

    const timerBtn = document.getElementById('applyPwTimerBtn');
    if (timerBtn) {
      timerBtn.onclick = () => {
        const raw = document.getElementById('pwTimerInput').value.trim();
        if (!raw) return;
        ensureSignedInAndSave((st) => {
          const idx = (st.derbyAndCheckIn.perfectNHeats || []).findIndex((x) => !x.completed);
          const targetIdx = idx >= 0 ? idx : st.derbyAndCheckIn.perfectNHeats.length - 1;
          if (targetIdx < 0) return;
          const updated = applyElectronicTimerToHeat(st.derbyAndCheckIn.perfectNHeats[targetIdx], raw);
          if (updated) {
            st.derbyAndCheckIn.perfectNHeats[targetIdx] = updated;
            st.derbyAndCheckIn.heatsCompleted = st.derbyAndCheckIn.perfectNHeats.filter((x) => x.completed).length;
          }
        });
      };
    }
  } else {
    const rt = computeSecondWednesdaySchedule();
    const reportMode = window.__fahReportMode || 'MASTER_BINDER';
    const years = Array.from(new Set([...(appState.activities || []).map((a) => a.cycleYear), yr])).sort();
    const trendRows = years.map((y) => {
      const acts = (appState.activities || []).filter((a) => a.cycleYear === y);
      const youth = acts.reduce((s, a) => s + (Number(a.checkedInYouth) || 0), 0);
      const activeUnits = new Set();
      acts.forEach((a) => Object.entries(a.unitParticipation || {}).forEach(([u, st]) => {
        if (st === 'REGISTERED' || st === 'CHECKED_IN') activeUnits.add(u);
      }));
      const inc = acts.reduce((s, a) => s + ((Number(a.budgetIncome) || 0) > 0 ? Number(a.budgetIncome) : (Number(a.checkedInYouth) || 0) * (Number(a.feePerYouth) || 0)), 0);
      const exp = acts.reduce((s, a) => {
        const led = (appState.expenseLedger || []).filter((e) => e.activityId === a.id).reduce((acc, e) => acc + (Number(e.amount) || 0), 0);
        return s + Math.max(Number(a.budgetExpenses) || 0, led);
      }, 0);
      return { y, youth, units: activeUnits.size, net: inc - exp };
    });

    const inactiveUnits = (appState.frontierUnits || []).filter((u) =>
      yrActs.every((a) => !['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[u.id]))
    );

    const totalHours = (appState.teamMembers || []).reduce((s, m) => s + (Number(m.serviceHours) || 0), 0);
    const nextEventGate = yrActs.map((a) => a.targetDate).filter(Boolean).sort()[0] || '';
    const openDcRoles = (appState.dayCampSupport || []).filter((r) => (Number(r.filledCount) || 0) < (Number(r.neededCount) || 1));
    const ledgerRows = appState.expenseLedger || [];
    const totalReceipts = ledgerRows.reduce((s, e) => s + (Number(e.amount) || 0), 0);

    const buildMasterBinderText = () => [
      `HAWK MOUNTAIN COUNCIL • FRONTIER DISTRICT MASTER COUNCIL & ROUNDTABLE BINDER (${yr})`,
      `Prepared by: ${appState.profile?.name || 'Chad D. Geist'} (BSA ID ${appState.profile?.bsaId || '14690091'} • ${appState.profile?.roleTitle || 'District Activities Lead'})`,
      `Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406`,
      `════════════════════════════════════════════════════════════`,
      `SECTION 1 — DE REGISTRATION & 18-MONTH COUNCIL LOCKS (Abby Rose Wertman, ext. 1233)`,
      ...yrActs.map((a) => {
        const gps = V700.lookupVenueGps(a.venue || '');
        return `• ${a.title}: ${a.targetDate || 'Date TBA'} [${a.dateLockStatus}] @ ${a.venue || 'Venue TBA'} (GPS ${gps.hqLat.toFixed(4)}, ${gps.hqLon.toFixed(4)} • Fee $${Number(a.feePerYouth || 0).toFixed(2)} • ${a.checkedInYouth || 0}Y/${a.checkedInAdults || 0}A)`;
      }),
      ``,
      `SECTION 2 — STATION ROTATION, SCORING & EVENT-DAY READINESS`,
      `• Active Rotation Schedule: ${appState.rotationConfig?.blockMinutes || 25}m blocks + ${appState.rotationConfig?.passingMinutes ?? 5}m transition`,
      `• Scored Patrols & Entries: ${standings.length} First Aid Patrol(s) • ${klondikeStandings.length} Klondike Patrol(s) • ${appState.derbyAndCheckIn?.carsPassedInspection || 0} Pinewood Car(s) • ${springStandings.length} Spring Craft/Tag(s)`,
      ``,
      `SECTION 3 — SAFE, HEALTH OFFICER & ADULT YPT READINESS (Andrew Clifford Heizmann)`,
      `• Confirmed Support Team: ${confirmedTeam} adult volunteer(s) • ${totalHours} logged service hours • ${(appState.safetyIncidents || []).length} zero-PII safety case(s)`,
      ...((appState.teamMembers || []).length === 0
        ? [`• Adult Support Team recruiting open via Volunteer Shift QR.`]
        : (appState.teamMembers || []).map((m) => {
            const v = evaluateMemberYpt(m, nextEventGate);
            return `• ${m.name} (${m.roleTitle}, ${m.radioChannel || 'Ch 1 HQ'}) — [${v.badge}]`;
          })),
      ``,
      `SECTION 4 — 2ND WEDNESDAY ROUNDTABLE PACKET (${rt.nextDate} • Andrew Rimby & Elizabeth Jane Witters)`,
      ...(openDcRoles.length ? openDcRoles.map((r) => `• Day Camp Supplemental Ask: ${r.title} (${r.filledCount || 0}/${r.neededCount || 2} filled)`) : [`• Day Camp Supplemental Roles Filled ✓`]),
      `• Frontier Units to Nudge Tonight: ${inactiveUnits.map((u) => u.unitLabel).join(', ') || 'All tracked Frontier Packs & Troops active!'}`,
      ``,
      `SECTION 5 — FINANCIAL CLOSEOUT & RECEIPT LEDGER (Linda Preston, Accounting Manager ext. 1212)`,
      `• Itemized Receipts Logged: ${ledgerRows.length} item(s) totaling $${totalReceipts.toFixed(2)}`,
      ...(ledgerRows.length ? ledgerRows.map((e) => `  - ${e.date} | ${e.category} | $${Number(e.amount || 0).toFixed(2)} | ${e.description} (${e.reimbursed ? 'Reimbursed ✓' : `Payee: ${e.payee}`})`) : [`  - No itemized receipts logged yet.`]),
    ].join('\n');

    let reportBody = '';
    if (reportMode === 'MASTER_BINDER') {
      reportBody = buildMasterBinderText();
    } else if (reportMode === 'RT_PACKET') {
      reportBody = [
        `FRONTIER DISTRICT • TONIGHT'S 2ND WEDNESDAY ROUNDTABLE PACKET (${rt.nextDate})`,
        `Prepared by: ${appState.profile?.name || 'Chad D. Geist'} (${appState.profile?.roleTitle || 'District Activities Lead'})`,
        `Partners: Andrew Rimby (District Commissioner) • Elizabeth Jane Witters (Membership Chair) • Abby Rose Wertman (DE, ext. 1233)`,
        `────────────────────────────────────────────────────`,
        `1. UPCOMING ${yr} FRONTIER DISTRICT ACTIVITIES & REGISTRATION`,
        ...yrActs.map((a) => `   • ${a.title}: ${a.targetDate || 'Date TBA'} @ ${a.venue || 'Venue TBA'} [${a.dateLockStatus}]`),
        ``,
        `2. VOLUNTEER & STATION JUDGE ASKS TONIGHT`,
        `   • Ad-Hoc Activities Support Team Confirmed: ${confirmedTeam} adult volunteer(s)`,
        ...(openDcRoles.length ? openDcRoles.map((r) => `   • Day Camp Ask: ${r.title} (${r.filledCount || 0}/${r.neededCount || 2} filled)`) : [`   • Day Camp Supplemental Roles Filled ✓`]),
        ``,
        `3. FRONTIER UNITS TO NUDGE AT BREAKOUTS`,
        `   • ${inactiveUnits.map((u) => u.unitLabel).join(', ') || 'All tracked Frontier Packs & Troops registered in at least 1 event!'}`
      ].join('\n');
    } else if (reportMode === 'YPT_BRIEF') {
      reportBody = [
        `FRONTIER DISTRICT • ADULT SUPPORT TEAM YPT & TRAINING READINESS BRIEF (${yr})`,
        `To: Andrew Clifford Heizmann (Frontier Training Chair) & Abby Rose Wertman (Frontier DE, ext. 1233)`,
        `Prepared by: ${appState.profile?.name || 'Chad D. Geist'} (${appState.profile?.roleTitle || 'District Activities Lead'})`,
        `Reference Event Gate: ${nextEventGate || `${yr} Activity Cycle`}`,
        `────────────────────────────────────────────────────`,
        ...((appState.teamMembers || []).length === 0
          ? [`• Support Team recruiting underway — no adult volunteer credentials logged yet.`]
          : (appState.teamMembers || []).map((m) => {
              const v = evaluateMemberYpt(m, nextEventGate);
              const tags = Array.isArray(m.credentialTags) && m.credentialTags.length ? m.credentialTags.join(', ') : 'Verify YPT';
              return `• ${m.name} (${m.roleTitle}) — [${v.badge}] • Tags: ${tags}`;
            }))
      ].join('\n');
    } else {
      reportBody = [
        `HAWK MOUNTAIN COUNCIL • COUNCIL ACTIVITIES & NOMINATING REPORT (${yr})`,
        `${appState.profile?.districtName || 'Frontier District'} • Prepared by ${appState.profile?.name || 'Chad D. Geist'} (BSA ID ${appState.profile?.bsaId || '14690091'})`,
        `CC: Randy Michael Harders (District Chair) • Mandy Diana Hinkel (Vice-Chair) • Abby Rose Wertman (DE, ext. 1233)`,
        `────────────────────────────────────────────────────`,
        ...yrActs.map((a) => `• ${a.title}: ${a.targetDate || 'Date Pending'} [${a.dateLockStatus}] ${a.venue ? '@ ' + a.venue : ''}`),
        ``,
        `Support Team: ${confirmedTeam} Confirmed • ${totalHours} Logged Volunteer Service Hours`,
        `First Aid Meet Ranked Patrols: ${standings.length} • Klondike Patrols: ${klondikeStandings.length} • Pinewood Cars: ${appState.derbyAndCheckIn?.carsPassedInspection || 0}`,
        `Zero-PII Safety Cases Logged: ${(appState.safetyIncidents || []).length}`,
        `Units Needing Commissioner/Membership Outreach (Andrew Rimby & Elizabeth Jane Witters): ${inactiveUnits.map((u) => u.unitLabel).join(', ') || 'All units active!'}`
      ].join('\n');
    }

    canvas.innerHTML = `
      <div style="display:grid;gap:18px;">
        <div class="grid-2">
          <div class="card">
            <div class="row-between">
              <div>
                <h3>Two-Way <code>Frontier Fieldhouse</code> Cloud Sync Bridge</h3>
                <div class="muted">Syncs your ${yr} Frontier District Activities, locked dates &amp; unit roster two-way with <strong>Frontier Fieldhouse</strong> (<code>frontier-fieldhouse-db</code>) on your Google account.</div>
              </div>
              <span class="pill ${appState.lastFieldhouseSyncIso ? 'good' : ''}">${appState.lastFieldhouseSyncIso ? 'Linked ✓' : 'Ready'}</span>
            </div>
            <div class="row-between">
              <span id="fhSyncStatus" class="muted">${appState.lastFieldhouseSyncIso ? `Last synced: ${escapeHtml(new Date(appState.lastFieldhouseSyncIso).toLocaleString())}` : 'Sign in with Google and click Sync to merge with Frontier Fieldhouse.'}</span>
              <button type="button" class="emerald" id="syncFieldhouseBtn">⇄ Sync with Frontier Fieldhouse</button>
            </div>
          </div>

          <div class="card">
            <div class="row-between">
              <div>
                <h3>2nd Wednesday Frontier Roundtable Auto-Countdown</h3>
                <div class="muted">Partnering with District Commissioner <strong>Andrew Rimby</strong> &amp; District Ambassador to promote upcoming Frontier activities.</div>
              </div>
              <span class="pill ${rt.daysUntil <= 7 ? 'warn' : 'good'}">${rt.daysUntil === 0 ? 'TONIGHT!' : `In ${rt.daysUntil} day(s) • ${rt.nextDate}`}</span>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              ${rt.upcomingSix.map((d, i) => `<span class="pill ${i === 0 ? 'good' : ''}">${i === 0 ? `Next RT: ${escapeHtml(d)}` : escapeHtml(d)}</span>`).join('')}
            </div>
          </div>
        </div>

        <div class="grid-2">
          <div class="card">
            <h3>Multi-Year Turnout, Retention &amp; No-Deficit Trends</h3>
            ${trendRows.map((t) => `
              <div class="subtile">
                <div class="row-between">
                  <strong>Cycle ${t.y}</strong>
                  <span class="pill ${t.net >= 0 ? 'good' : 'urgent'}">${t.net >= 0 ? '+' : '-'}$${Math.abs(t.net).toFixed(2)} Net</span>
                </div>
                <div class="muted">${t.units} Active Frontier Unit(s) • ${t.youth} Aggregate Youth Turnout</div>
              </div>
            `).join('')}
          </div>

          <div class="card">
            <h3>At-Risk / Inactive Units Outreach Radar (${yr})</h3>
            <div class="muted">Share with District Commissioner <strong>Andrew Rimby</strong> &amp; Membership Chair <strong>Elizabeth Jane Witters</strong>:</div>
            <div class="subtile">
              ${inactiveUnits.length ? inactiveUnits.map((u) => `• <strong>${escapeHtml(u.unitLabel)}</strong> (0 events registered in ${yr})`).join('<br/>') : 'All tracked Frontier Packs &amp; Troops are registered in at least one event!'}
            </div>
          </div>
        </div>

        <div class="card">
          <div class="row-between">
            <div>
              <h3>Master Council &amp; Roundtable Binder Publisher (Google Docs / Drive &amp; PDF)</h3>
              <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:6px;">
                <button type="button" class="${reportMode === 'MASTER_BINDER' ? 'primary' : ''}" data-rep-mode="MASTER_BINDER">5-Section Master Binder</button>
                <button type="button" class="${reportMode === 'COUNCIL' ? 'primary' : ''}" data-rep-mode="COUNCIL">Council &amp; Nominating</button>
                <button type="button" class="${reportMode === 'RT_PACKET' ? 'primary' : ''}" data-rep-mode="RT_PACKET">Tonight's RT Packet</button>
                <button type="button" class="${reportMode === 'YPT_BRIEF' ? 'primary' : ''}" data-rep-mode="YPT_BRIEF">Training Chair YPT</button>
              </div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
              <button type="button" class="gsi-material-button" id="publishWorkspaceDocBtn">${V700.getGoogleGButtonSvg()}<span>Publish Binder to Google Docs</span></button>
              <button type="button" id="openGdocBtn">Copy &amp; docs.new</button>
              <button type="button" onclick="window.print()">Print / Save PDF</button>
            </div>
          </div>
          <div id="wsResultNotice" class="alert-banner" role="alert" style="display:none;margin-top:4px;"></div>
          <pre class="subtile" style="white-space:pre-wrap;margin:0;">${escapeHtml(reportBody)}</pre>
        </div>
      </div>
    `;

    canvas.querySelectorAll('[data-rep-mode]').forEach((btn) => {
      btn.onclick = () => { window.__fahReportMode = btn.dataset.repMode; render(); };
    });

    document.getElementById('syncFieldhouseBtn').onclick = async () => {
      const statusEl = document.getElementById('fhSyncStatus');
      if (!auth) return;
      if (!auth.currentUser) {
        try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to sync with Frontier Fieldhouse.', true); return; }
      }
      if (!auth.currentUser) return;
      statusEl.textContent = 'Syncing two-way with Frontier Fieldhouse...';
      try {
        const msg = await V700.syncTwoWayWithFrontierFieldhouse(firebaseAppInstance, auth.currentUser, appState);
        await ensureSignedInAndSave(() => {});
        const refreshedEl = document.getElementById('fhSyncStatus');
        if (refreshedEl) refreshedEl.textContent = msg;
      } catch (err) {
        statusEl.textContent = `Fieldhouse Sync notice: ${err?.message || err}`;
      }
    };

    document.getElementById('publishWorkspaceDocBtn').onclick = () => {
      const wsDialog = document.getElementById('workspaceConfirmDialog');
      const docTitle = `Frontier District Master Council & Roundtable Binder (${yr})`;
      const binderPayload = buildMasterBinderText();
      document.getElementById('wsConfirmSummary').textContent =
        `Create a new Google Doc titled "${docTitle}" in your Google Drive containing all 5 sections: (1) Abby Rose Wertman's DE Setup Sheet, (2) Station Rotation & Scoring Summary, (3) Andrew Clifford Heizmann's SAFE & YPT Readiness, (4) Andrew Rimby's 2nd-Wed Roundtable Packet, and (5) Linda Preston's Accounting Closeout Ledger ($${totalReceipts.toFixed(2)}).`;
      document.getElementById('wsCancelTopBtn').onclick = () => wsDialog.close();
      document.getElementById('wsCancelBtn').onclick = () => wsDialog.close();
      document.getElementById('wsConfirmBtn').onclick = async () => {
        wsDialog.close();
        const noticeEl = document.getElementById('wsResultNotice');
        noticeEl.style.display = 'flex';
        noticeEl.textContent = 'Authorizing with Google Identity Services & publishing Google Doc...';
        try {
          const docUrl = await V700.createMasterBinderGoogleDoc(mapsServerConfig?.googleClientId || '', docTitle, binderPayload);
          noticeEl.innerHTML = `<span><strong>Master Binder Created in Google Docs ✓</strong></span><a class="btn-link primary" href="${escapeHtml(docUrl)}" target="_blank" rel="noopener noreferrer">Open Google Doc</a>`;
        } catch (err) {
          const msg = String(err?.message || err);
          if (msg.includes('GOOGLE_CLIENT_ID_MISSING')) {
            await navigator.clipboard.writeText(binderPayload).catch(() => {});
            noticeEl.innerHTML = `<span><strong>Master Binder copied to clipboard!</strong> Direct Google Docs API creation requires an OAuth Web Client ID (<code>GOOGLE_CLIENT_ID</code>); click to paste straight into a fresh Google Doc:</span><a class="btn-link primary" href="https://docs.new" target="_blank" rel="noopener noreferrer">Open docs.new</a>`;
          } else {
            noticeEl.textContent = `Google Workspace API notice: ${msg}`;
          }
        }
      };
      wsDialog.showModal();
    };

    document.getElementById('openGdocBtn').onclick = async () => {
      await navigator.clipboard.writeText(reportBody).catch(() => {});
      window.open('https://docs.new', '_blank', 'noopener,noreferrer');
    };
  }
}

// Wire top navigation and CSV dialog
document.querySelectorAll('#navDock button').forEach((btn) => {
  btn.onclick = () => {
    activeTab = btn.dataset.tab;
    render();
  };
});

document.getElementById('gymTvBtn').onclick = () => {
  gymTvActive = !gymTvActive;
  render();
};

document.getElementById('authBtn').onclick = async () => {
  if (!auth) return;
  if (currentUser) {
    V700.clearWorkspaceAccessToken();
    await signOut(auth);
  } else {
    try {
      await signInWithPopup(auth, new GoogleAuthProvider());
    } catch (err) {
      showBanner('Could not complete Google Sign-In popup.', true);
    }
  }
};

const csvDialog = document.getElementById('csvDialog');
let latestCsvResult = null;

document.getElementById('csvBtn').onclick = () => {
  const sel = document.getElementById('csvTargetActivity');
  const yrActs = (appState.activities || []).filter((a) => a.cycleYear === (appState.selectedCycleYear || 2027));
  sel.innerHTML = yrActs.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)}</option>`).join('');
  csvDialog.showModal();
};

document.getElementById('closeCsvBtn').onclick = () => csvDialog.close();

function previewCsvText(raw) {
  latestCsvResult = parseZeroPiiRegistrationCsv(raw);
  document.getElementById('csvPreviewStat').textContent =
    `Found ${latestCsvResult.units.length} Frontier unit(s), ${latestCsvResult.youth} Youth, ${latestCsvResult.adults} Adults (0 youth names retained).`;
}

document.getElementById('csvPasteArea').oninput = (e) => previewCsvText(e.target.value);
document.getElementById('csvFileInput').onchange = async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  const text = await file.text();
  previewCsvText(text);
};

document.getElementById('applyCsvBtn').onclick = () => {
  if (!latestCsvResult) return;
  const targetId = document.getElementById('csvTargetActivity').value;
  csvDialog.close();
  ensureSignedInAndSave((st) => {
    const act = st.activities.find((a) => a.id === targetId);
    if (!act) return;
    act.checkedInUnits = latestCsvResult.units.length;
    act.checkedInYouth = latestCsvResult.youth;
    act.checkedInAdults = latestCsvResult.adults;
    if (latestCsvResult.dietarySummary) {
      act.budgetNotes = `Aggregate Dietary/Access Flags: ${latestCsvResult.dietarySummary}`;
    }
    latestCsvResult.units.forEach((uLbl) => {
      let existing = st.frontierUnits.find((u) => u.unitLabel.toLowerCase() === uLbl.toLowerCase());
      if (!existing) {
        existing = {
          id: `u-${uLbl.toLowerCase().replace(/\s+/g, '-')}`,
          unitLabel: uLbl,
          unitType: uLbl.toLowerCase().startsWith('troop') ? 'TROOP' : 'PACK'
        };
        st.frontierUnits.push(existing);
      }
      act.unitParticipation = act.unitParticipation || {};
      act.unitParticipation[existing.id] = 'REGISTERED';
    });
  });
};

render();
initFirebase();
