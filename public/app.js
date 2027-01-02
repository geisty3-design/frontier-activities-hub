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
const coLeadBoardParam = (urlParams.get('coLeadBoard') || '').trim().toUpperCase();
const guestRoomParam = (urlParams.get('judgeRoom') || '').trim().toUpperCase();
const hqRoomParam = (urlParams.get('hqRoom') || '').trim().toUpperCase();
const hqRoleParam = (urlParams.get('hqRole') || 'GATE_CHECKIN').trim().toUpperCase();
const derbyVoteParam = (urlParams.get('derbyVote') || '').trim().toUpperCase();
const rawPortalParam = (urlParams.get('portal') || '').trim();
const portalParam = rawPortalParam ? V700.sanitizeWebEventPortalSlug(rawPortalParam) : '';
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
    schemaVersion: 6,
    updatedAtEpochMs: Date.now(),
    selectedCycleYear: year,
    privacyShieldActive: false,
    deletedActivityIds: [],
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
    frontierUnits: [],
    activities: [],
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
      groupLabels: ['Group A', 'Group B', 'Group C', 'Group D', 'Group E', 'Group F'],
      startClock: '9:45 AM',
      blockMinutes: 25,
      passingMinutes: 5,
      activePeriodNumber: 1
    },
    procurementItems: [],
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
    dayCampSupport: [],
    meetingNotes: [],
    actionItems: [],
    termChecklist: [],
    facilityRequests: [],
    gearLoans: [],
    voiceFieldMemos: [],
    customCompetitions: [],
    lostAndFoundItems: [],
    coLeadBoard: {
      boardCode: '',
      focusedActivityId: '',
      coLeadRoleLabel: 'Event Co-Lead',
      isOpen: false,
      lastSyncedIso: '',
      pendingUpdates: [],
    },
    unitOutreachLogs: [],
    crossoverBridges: [],
    patchQuoteSheets: [],
    inKindSponsorships: [],
    vehicleLoadManifest: [],
    carryoverCredits: [],
    mileageLogs: [],
    lntCheckouts: [],
    parkingTraffic: { status: 'MAIN_LOT_OPEN', note: '', updatedAtLabel: '' },
    gymTvSignage: { autoCycleEnabled: false, intervalSec: 20, bellChimeEnabled: true, spokenAnnouncerEnabled: true },
    vanityBaseUrl: '',
    crestStudio: {
      crestEmblem: '⚜️',
      accentPalette: 'FRONTIER_GOLD',
      headerTitleOverride: '',
      headerMotto: 'Prepared. For Life. • Beaver Family Service Center (610) 926-3406',
      patchArtDataUrl: '',
    },
    hallOfHonorArchives: [],
    volunteerTimeclock: [],
    fishingCatches: [],
    midwayClassrooms: [],
    campfireProgram: [],
    conservationLogs: [],
    dayCampWeekPlan: V700.buildDefaultWebDayCampWeekPlan(),
    dayCampParityLogs: [],
    hydrationBellConfig: {
      observedTempF: 82,
      observedHumidityPct: 55,
      intervalMinutes: 30,
      shadeBreakMinutes: 10,
      autoChimeEnabled: false,
      waterStationsNote: '5-Gal Igloos @ HQ Canopy, Archery Pavilion & Craft Shelter',
      lastBellRangAtLabel: '',
      bellsLoggedToday: 0,
    },
    campSupplyRations: [],
    ncapReadiness: {
      campClassification: 'DAY_CAMP',
      stcaLeadName: '',
      stcaCertNumber: '',
      stcaExpiresDate: '',
      campHealthOfficerName: '',
      healthOfficerCredential: 'EMT / RN / Physician / WFA',
      rangeDirectorSummary: '',
      councilAuthorizationStatus: 'IN_PREP',
      checkedStandardIds: [],
      writtenPlanNotes: '',
    },
    aiCoPilotDrafts: [],
    hqCommandRoom: V700.buildDefaultWebHqCommandRoom(),
    offlineTrailMap: V700.buildDefaultWebOfflineTrailMap(),
    liveCommandPill: {
      enabled: false,
      activeCountdownSec: 1500,
    },
    trackTimerAndBallot: V700.buildDefaultWebTrackTimerAndBallot(),
    crossCommitteeSynergy: V700.buildDefaultWebCrossCommitteeSynergy(),
    fiscalForecastAndVault: V700.buildDefaultWebFiscalForecastAndVault(),
    accessibilityAndCockpit: V700.buildDefaultWebAccessibilityAndCockpit(),
    councilFederation: V700.buildDefaultWebCouncilFederationHub(),
    rollingCheckpoints: [],
  };
}

let appState = buildDefaultState();
let activeTab = 'CUB_SCOUTS';

const LIFECYCLE_STAGES = [
  ['PLAN', '1. Plan & Schedule'],
  ['SAFETY', '2. Safety & Setup'],
  ['LIVE', '3. Live Ops & Scoring'],
  ['CLOSEOUT', '4. Closeout & Restock'],
];

const DEFAULT_PLAN_DRAWER_BY_ORG = {
  CUB_SCOUTS: 'cub-plan-events',
  SCOUTS_BSA: 'bsa-plan-events',
  DAY_CAMP: 'camp-plan-events',
  FRONTIER_DISTRICT: 'dist-plan-committee',
  HAWK_MOUNTAIN_COUNCIL: 'hmc-plan-staff',
};

const activeStageByOrg = {
  CUB_SCOUTS: 'PLAN',
  SCOUTS_BSA: 'PLAN',
  DAY_CAMP: 'PLAN',
  FRONTIER_DISTRICT: 'PLAN',
  HAWK_MOUNTAIN_COUNCIL: 'PLAN',
};

class ExclusiveAccordionSet extends Set {
  add(id) {
    const key = String(id || '');
    if (key && !key.startsWith('sim-')) {
      for (const existing of Array.from(this)) {
        if (!String(existing).startsWith('sim-')) {
          this.delete(existing);
        }
      }
    }
    return super.add(id);
  }
}

const openDrawers = new ExclusiveAccordionSet([DEFAULT_PLAN_DRAWER_BY_ORG.CUB_SCOUTS]);
let gymTvActive = false;
let gymTvMode = 'FIRST_AID';
let gymTvCustomCompIdx = 0;
let gymTvCarouselCountdown = 20;
let gymTvCarouselIdx = 0;
let gymTvPeriodTimerRunning = false;
let gymTvPeriodRemSec = 0;
let gymTvAnnouncedTwoMinForPeriod = 0;
let redNightVisionActive = (() => {
  try { return localStorage.getItem('fah_red_night') === '1'; } catch (_) { return false; }
})();
let sunlightMaxContrastActive = (() => {
  try { return localStorage.getItem('fah_sunlight_max') === '1'; } catch (_) { return false; }
})();
let winterGloveModeActive = (() => {
  try { return localStorage.getItem('fah_winter_glove') === '1'; } catch (_) { return false; }
})();
if (typeof document !== 'undefined') {
  if (redNightVisionActive) document.body?.classList?.add('red-night-vision');
  else if (sunlightMaxContrastActive) document.body?.classList?.add('sunlight-max-contrast');
  if (winterGloveModeActive) document.body?.classList?.add('winter-glove-mode');
}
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

// Scoped Single-Event Co-Lead Share Portal state (?coLeadBoard=CODE — Zero Login Wall to View; Google Sign-In to Propose Updates)
let publicCoLeadDoc = null;
let publicCoLeadLoaded = false;
let unsubPublicCoLead = null;
let coLeadMyUpdates = [];
let unsubCoLeadMyUpdates = null;

// Chair subscriptions for incoming Volunteer Shift Claims, Unit Board Submissions & Co-Lead Proposals
let unsubChairVolClaims = null;
let subscribedChairVolCode = '';
let unsubChairUnitSubs = null;
let subscribedChairEventCode = '';
let unsubChairCoLead = null;
let subscribedChairCoLeadCode = '';

function buildPublicCoLeadBoardFirestoreDoc(uid, state, boardCode, focusedActivityId, coLeadRoleLabel, isOpen) {
  const yr = state.selectedCycleYear || 2027;
  const yrActs = (state.activities || []).filter((a) => a.cycleYear === yr);
  const act = (state.activities || []).find((a) => a.id === focusedActivityId) || yrActs[0] || (state.activities || [])[0] || null;
  return {
    ownerId: uid,
    boardCode,
    activityId: String(act?.id || focusedActivityId || 'frontier-event').slice(0, 120),
    eventTitle: String(act?.title || 'Frontier District Delegated Event').slice(0, 120),
    eventDateLabel: String(act?.targetDate || `${yr} Cycle`).slice(0, 60),
    venueLabel: String(act?.venue || 'Frontier District').slice(0, 160),
    coLeadRoleLabel: String(coLeadRoleLabel || 'Event Co-Lead').slice(0, 120),
    planJson: V700.buildPublicCoLeadPlanJson(act),
    isOpen: Boolean(isOpen),
    updatedAt: new Date().toISOString(),
  };
}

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
  const customComps = (state.customCompetitions || []).slice(0, 3).map((comp) => ({
    title: comp.title,
    track: comp.track,
    standings: V700.computeWebCustomCompStandings(comp).slice(0, 8),
  }));
  const buildLostFoundList = (includePhotos) =>
    (state.lostAndFoundItems || [])
      .filter((lf) => !act?.id || !lf.activityId || lf.activityId === act.id)
      .slice(0, 8)
      .map((lf) => ({
        itemCode: lf.itemCode,
        description: lf.description,
        foundAtZone: lf.foundAtZone,
        pickupLocation: lf.pickupLocation,
        isClaimed: Boolean(lf.isClaimed),
        photoDataUrl: includePhotos ? (lf.photoDataUrl || '') : '',
      }));

  const makePayload = (includePhotos) => ({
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
    customCompetitions: customComps,
    lostAndFound: buildLostFoundList(includePhotos),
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
    siteAssignments: (state.siteCapacityZones || [])
      .filter((z) => !act?.id || !z.activityId || z.activityId === act.id)
      .slice(0, 24)
      .map((z) => {
        const used = (z.assignedUnits || []).reduce((s, u) => s + Math.max(0, Number(u.headcount) || 0), 0);
        const maxH = Math.max(1, Number(z.maxHeadcount) || 30);
        return {
          zoneName: z.zoneName,
          zoneKind: z.zoneKind || 'CAMPSITE',
          maxHeadcount: maxH,
          usedHeadcount: used,
          isOverbooked: used > maxH,
          assignedUnits: (z.assignedUnits || []).map((au) => ({
            unitLabel: au.unitLabel,
            headcount: Number(au.headcount) || 0,
            notes: au.notes || '',
          })),
        };
      }),
    shelterRollCall: (() => {
      const sum = V700.summarizeWebShelterRollCall(state.shelterRollCalls || [], act?.id || '');
      return {
        totalUnits: sum.totalUnits,
        accountedUnits: sum.accountedUnits,
        missingUnits: sum.missingUnits,
        allClear: sum.allClear,
        entries: sum.scoped.slice(0, 40).map((rc) => ({
          unitLabel: rc.unitLabel,
          shelterZone: rc.shelterZone || 'Main Shelter',
          accountedFor: Boolean(rc.accountedFor),
          checkedAtLabel: rc.checkedAtLabel || '',
        })),
      };
    })(),
    pitRepairQueue: (state.derbyPitQueue || [])
      .filter((p) => !act?.id || !p.activityId || p.activityId === act.id)
      .slice(0, 36)
      .map((p) => ({
        carNumber: p.carNumber,
        unitLabel: p.unitLabel || '',
        rankLabel: p.rankLabel || '',
        measuredWeightOz: Number(p.measuredWeightOz) || 5.05,
        defectsLabel: (p.defectTags || [])
          .map((t) => Object.fromEntries(V700.WEB_DERBY_PIT_DEFECTS)[t] || t)
          .join(', '),
        status: p.status || 'IN_PIT_REPAIR',
        statusLabel: (V700.WEB_DERBY_PIT_STATUSES[p.status] || V700.WEB_DERBY_PIT_STATUSES.IN_PIT_REPAIR).label,
        updatedAtLabel: p.updatedAtLabel || '',
      })),
    orienteeringTitle: state.orienteeringConfig?.courseTitle || 'Frontier Compass & Trail Orienteering Course',
    orienteeringStandings: V700.computeWebOrienteeringStandings(
      (state.orienteeringRuns || []).filter((r) => !act?.id || !r.activityId || r.activityId === act.id),
      state.orienteeringConfig || {}
    ).slice(0, 24).map((st) => ({
      rank: st.rank,
      waveNumber: st.run.waveNumber || 1,
      unitLabel: st.run.unitLabel || '',
      patrolOrTeamName: st.run.patrolOrTeamName || '',
      status: st.status,
      checkpointsPunched: Number(st.run.checkpointsPunched) || 0,
      totalCheckpoints: Number(state.orienteeringConfig?.totalCheckpoints) || 6,
      rawTimeLabel: V700.formatWebDurationMmSs(st.rawElapsedSec),
      netTimeLabel: V700.formatWebDurationMmSs(st.netAdjustedSec),
    })),
    parkingTraffic: {
      status: state.parkingTraffic?.status || 'MAIN_LOT_OPEN',
      label: V700.formatWebParkingTrafficLabel(state.parkingTraffic?.status || 'MAIN_LOT_OPEN'),
      shortBadge: V700.formatWebParkingShortBadge(state.parkingTraffic?.status || 'MAIN_LOT_OPEN'),
      note: state.parkingTraffic?.note || '',
      updatedAtLabel: state.parkingTraffic?.updatedAtLabel || '',
    },
    lntCheckouts: (state.lntCheckouts || [])
      .filter((x) => !act?.id || !x.activityId || x.activityId === act.id)
      .slice(0, 40)
      .map((x) => ({
        id: x.id,
        unitLabel: x.unitLabel,
        siteOrTableZone: x.siteOrTableZone || 'Campsite / Pit Table',
        patchCountRequested: Number(x.patchCountRequested) || 0,
        status: x.status || 'REQUESTED',
        statusLabel: V700.formatWebLntStatusLabel(x.status || 'REQUESTED'),
        updatedAtLabel: x.updatedAtLabel || '',
      })),
  });

  let safeBoardJson = JSON.stringify(makePayload(true));
  if (safeBoardJson.length > 78000) {
    safeBoardJson = JSON.stringify(makePayload(false));
  }

  return {
    ownerId: uid,
    boardCode,
    eventTitle: String(act?.title || 'Frontier District Live Event HQ').slice(0, 120),
    venueSummary: String(act?.venue || matchedVenue?.name || 'Frontier District').slice(0, 200),
    weatherBanner: String(weatherHold || 'All Frontier Stations Operating Normally').slice(0, 200),
    boardJson: safeBoardJson,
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

function initPublicCoLeadBoardListener() {
  if (!db || !/^[A-Z0-9]{8,16}$/.test(coLeadBoardParam)) {
    publicCoLeadLoaded = true;
    publicCoLeadDoc = null;
    render();
    return;
  }
  if (unsubPublicCoLead) {
    unsubPublicCoLead();
    unsubPublicCoLead = null;
  }
  unsubPublicCoLead = onSnapshot(
    doc(db, 'publicCoLeadBoards', coLeadBoardParam),
    (snap) => {
      publicCoLeadDoc = snap.exists() ? snap.data() : null;
      publicCoLeadLoaded = true;
      render();
    },
    () => {
      publicCoLeadDoc = null;
      publicCoLeadLoaded = true;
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
  if (!db || !currentUser || guestRoomParam || eventBoardParam || volunteerBoardParam || coLeadBoardParam || derbyVoteParam || portalParam) return;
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

  // Subscribe to incoming Scoped Single-Event Co-Lead Proposals where boardOwnerId == currentUser.uid
  const cCode = String(appState.coLeadBoard?.boardCode || '').trim().toUpperCase();
  if (/^[A-Z0-9]{8,16}$/.test(cCode)) {
    if (subscribedChairCoLeadCode !== cCode || !unsubChairCoLead) {
      if (unsubChairCoLead) unsubChairCoLead();
      subscribedChairCoLeadCode = cCode;
      const cq = query(
        collection(db, 'publicCoLeadBoards', cCode, 'coLeadUpdates'),
        where('boardOwnerId', '==', currentUser.uid)
      );
      unsubChairCoLead = onSnapshot(
        cq,
        (snap) => {
          const existingById = new Map((appState.coLeadBoard?.pendingUpdates || []).map((p) => [p.id, p]));
          let changed = false;
          const merged = [...(appState.coLeadBoard?.pendingUpdates || [])];
          snap.docs.forEach((d) => {
            const raw = d.data() || {};
            const prev = existingById.get(d.id);
            const nextItem = {
              id: d.id,
              activityId: appState.coLeadBoard?.focusedActivityId || '',
              coLeadName: raw.coLeadName || 'Event Co-Lead',
              itemKind: raw.itemKind || 'FIELD_NOTE',
              targetItemId: raw.targetItemId || '',
              summaryText: raw.summaryText || '',
              proposedDone: Boolean(raw.proposedDone),
              updatedAt: raw.updatedAt || '',
              status: prev?.status || 'PENDING',
            };
            const idx = merged.findIndex((x) => x.id === d.id);
            if (idx === -1) {
              merged.unshift(nextItem);
              changed = true;
            } else if (
              merged[idx].summaryText !== nextItem.summaryText ||
              merged[idx].proposedDone !== nextItem.proposedDone
            ) {
              merged[idx] = { ...nextItem, status: merged[idx].status || 'PENDING' };
              changed = true;
            }
          });
          if (changed) {
            appState.coLeadBoard = {
              ...(appState.coLeadBoard || {}),
              pendingUpdates: merged,
            };
            render();
          }
        },
        () => {}
      );
    }
  } else if (unsubChairCoLead) {
    unsubChairCoLead();
    unsubChairCoLead = null;
    subscribedChairCoLeadCode = '';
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
  if (window.self !== window.top && !eventBoardParam && !volunteerBoardParam && !coLeadBoardParam && !derbyVoteParam && !portalParam) {
    showBanner('Previewing inside an embedded frame — open in a full tab to use Google Sign-In.', true);
  }
  if (portalParam) {
    fetch(`/api/event-portal/${encodeURIComponent(portalParam)}`)
      .then((r) => (r.ok ? r.json() : null))
      .then((snap) => {
        if (snap) {
          window.__fahPublicPortalSnap = snap;
          render();
        }
      })
      .catch(() => {});
  }
  if (derbyVoteParam) {
    fetch(`/api/derby-ballot/${encodeURIComponent(derbyVoteParam)}`)
      .then((r) => (r.ok ? r.json() : null))
      .then((snap) => {
        if (snap) {
          window.__fahSpectatorBallotSnap = snap;
          render();
        }
      })
      .catch(() => {});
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
  if (coLeadBoardParam) {
    initPublicCoLeadBoardListener();
  }

  onAuthStateChanged(auth, async (user) => {
    if (unsubWorkspace) { unsubWorkspace(); unsubWorkspace = null; }
    if (unsubChairRoom) { unsubChairRoom(); unsubChairRoom = null; subscribedChairRoomCode = ''; }
    if (unsubChairVolClaims) { unsubChairVolClaims(); unsubChairVolClaims = null; subscribedChairVolCode = ''; }
    if (unsubChairUnitSubs) { unsubChairUnitSubs(); unsubChairUnitSubs = null; subscribedChairEventCode = ''; }
    if (unsubChairCoLead) { unsubChairCoLead(); unsubChairCoLead = null; subscribedChairCoLeadCode = ''; }
    if (unsubGuestJudge) { unsubGuestJudge(); unsubGuestJudge = null; }
    if (unsubUnitMySubs) { unsubUnitMySubs(); unsubUnitMySubs = null; }
    if (unsubVolunteerMyClaims) { unsubVolunteerMyClaims(); unsubVolunteerMyClaims = null; }
    if (unsubCoLeadMyUpdates) { unsubCoLeadMyUpdates(); unsubCoLeadMyUpdates = null; }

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
      coLeadMyUpdates = [];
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

    if (coLeadBoardParam && /^[A-Z0-9]{8,16}$/.test(coLeadBoardParam)) {
      const cq = query(
        collection(db, 'publicCoLeadBoards', coLeadBoardParam, 'coLeadUpdates'),
        where('submitterUid', '==', user.uid)
      );
      unsubCoLeadMyUpdates = onSnapshot(cq, (snap) => {
        coLeadMyUpdates = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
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
              const rawMerged = {
                ...def,
                ...parsed,
                schemaVersion: Number(parsed.schemaVersion) || Number(data.schemaVersion) || 5,
                deletedActivityIds: Array.isArray(parsed.deletedActivityIds) ? parsed.deletedActivityIds : [],
                frontierUnits: Array.isArray(parsed.frontierUnits) ? parsed.frontierUnits : [],
                activities: Array.isArray(parsed.activities) ? parsed.activities : [],
                dayCampSupport: Array.isArray(parsed.dayCampSupport) ? parsed.dayCampSupport : [],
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
                coLeadBoard: {
                  ...def.coLeadBoard,
                  ...(parsed.coLeadBoard || {}),
                  pendingUpdates: Array.isArray(parsed.coLeadBoard?.pendingUpdates) ? parsed.coLeadBoard.pendingUpdates : [],
                },
                unitOutreachLogs: Array.isArray(parsed.unitOutreachLogs) ? parsed.unitOutreachLogs : [],
                crossoverBridges: Array.isArray(parsed.crossoverBridges) ? parsed.crossoverBridges : [],
                patchQuoteSheets: Array.isArray(parsed.patchQuoteSheets) ? parsed.patchQuoteSheets : [],
                inKindSponsorships: Array.isArray(parsed.inKindSponsorships) ? parsed.inKindSponsorships : [],
                vehicleLoadManifest: Array.isArray(parsed.vehicleLoadManifest) ? parsed.vehicleLoadManifest : [],
                carryoverCredits: Array.isArray(parsed.carryoverCredits) ? parsed.carryoverCredits : [],
                mileageLogs: Array.isArray(parsed.mileageLogs) ? parsed.mileageLogs : [],
                lntCheckouts: Array.isArray(parsed.lntCheckouts) ? parsed.lntCheckouts : [],
                parkingTraffic: { ...def.parkingTraffic, ...(parsed.parkingTraffic || {}) },
                gymTvSignage: { ...def.gymTvSignage, ...(parsed.gymTvSignage || {}) },
                vanityBaseUrl: typeof parsed.vanityBaseUrl === 'string' ? parsed.vanityBaseUrl : '',
                crestStudio: { ...def.crestStudio, ...(parsed.crestStudio || {}) },
                hallOfHonorArchives: Array.isArray(parsed.hallOfHonorArchives) ? parsed.hallOfHonorArchives : [],
                volunteerTimeclock: Array.isArray(parsed.volunteerTimeclock) ? parsed.volunteerTimeclock : [],
                fishingCatches: Array.isArray(parsed.fishingCatches) ? parsed.fishingCatches : [],
                midwayClassrooms: Array.isArray(parsed.midwayClassrooms) ? parsed.midwayClassrooms : [],
                campfireProgram: Array.isArray(parsed.campfireProgram) ? parsed.campfireProgram : [],
                conservationLogs: Array.isArray(parsed.conservationLogs) ? parsed.conservationLogs : [],
                dayCampWeekPlan: { ...def.dayCampWeekPlan, ...(parsed.dayCampWeekPlan || {}), days: Array.isArray(parsed.dayCampWeekPlan?.days) ? parsed.dayCampWeekPlan.days : def.dayCampWeekPlan.days },
                dayCampParityLogs: Array.isArray(parsed.dayCampParityLogs) ? parsed.dayCampParityLogs : [],
                hydrationBellConfig: { ...def.hydrationBellConfig, ...(parsed.hydrationBellConfig || {}) },
                campSupplyRations: Array.isArray(parsed.campSupplyRations) ? parsed.campSupplyRations : [],
                ncapReadiness: { ...def.ncapReadiness, ...(parsed.ncapReadiness || {}), checkedStandardIds: Array.isArray(parsed.ncapReadiness?.checkedStandardIds) ? parsed.ncapReadiness.checkedStandardIds : [] },
                klondikeDerby: { ...def.klondikeDerby, ...(parsed.klondikeDerby || {}) },
                cubSpringDerby: { ...def.cubSpringDerby, ...(parsed.cubSpringDerby || {}) },
                unitBoardSubmissions: Array.isArray(parsed.unitBoardSubmissions) ? parsed.unitBoardSubmissions : [],
                tacticalDispatches: Array.isArray(parsed.tacticalDispatches) ? parsed.tacticalDispatches : [],
                safetyIncidents: Array.isArray(parsed.safetyIncidents) ? parsed.safetyIncidents : [],
                procurementItems: Array.isArray(parsed.procurementItems) ? parsed.procurementItems : [],
                venueMapPins: parsed.venueMapPins?.length ? parsed.venueMapPins : DEFAULT_PINS,
                expenseLedger: Array.isArray(parsed.expenseLedger) ? parsed.expenseLedger : [],
                facilityRequests: Array.isArray(parsed.facilityRequests) ? parsed.facilityRequests : [],
                gearLoans: Array.isArray(parsed.gearLoans) ? parsed.gearLoans : [],
                voiceFieldMemos: Array.isArray(parsed.voiceFieldMemos) ? parsed.voiceFieldMemos : [],
                customCompetitions: Array.isArray(parsed.customCompetitions) ? parsed.customCompetitions : [],
                lostAndFoundItems: Array.isArray(parsed.lostAndFoundItems) ? parsed.lostAndFoundItems : [],
                leadershipContacts: mergeLeadershipContacts(parsed.leadershipContacts),
                medicalScenarios: parsed.medicalScenarios?.length ? parsed.medicalScenarios : DEFAULT_SCENARIOS,
                venueDirectory: venuesRaw.map((v) =>
                  v.id === 'ven-hmc' && v.name === 'Hawk Mountain Council Service Center' ? DEFAULT_VENUES[1] : v
                ),
              };
              const { state: migratedState, didMigrate } = V700.migrateToUserOnlyV6(rawMerged);
              appState = migratedState;
              if (didMigrate) {
                appState.updatedAtEpochMs = Date.now();
                setDoc(wsRef, {
                  ownerId: user.uid,
                  payloadJson: JSON.stringify(appState),
                  schemaVersion: 6,
                  updatedAt: new Date().toISOString(),
                }).catch(() => {});
              }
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
  appState.schemaVersion = 6;
  appState.updatedAtEpochMs = Date.now();
  syncChairLiveRoomSubscription();
  render();

  const wsPath = `activitiesWorkspaces/${user.uid}`;
  try {
    await setDoc(doc(db, 'activitiesWorkspaces', user.uid), {
      ownerId: user.uid,
      payloadJson: JSON.stringify(appState),
      schemaVersion: 6,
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
    const cCode = String(appState.coLeadBoard?.boardCode || '').trim().toUpperCase();
    if (appState.coLeadBoard?.isOpen && /^[A-Z0-9]{8,16}$/.test(cCode)) {
      const coDoc = buildPublicCoLeadBoardFirestoreDoc(
        user.uid,
        appState,
        cCode,
        appState.coLeadBoard.focusedActivityId,
        appState.coLeadBoard.coLeadRoleLabel,
        true
      );
      await setDoc(doc(db, 'publicCoLeadBoards', cCode), coDoc).catch(() => {});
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
  const customCompList = Array.isArray(payload.customCompetitions) ? payload.customCompetitions : [];
  const lostFoundList = Array.isArray(payload.lostAndFound) ? payload.lostAndFound : [];
  const dispatches = Array.isArray(payload.activeDispatches) ? payload.activeDispatches : [];
  const gps = payload.venueGps || null;
  const ros = Array.isArray(payload.runOfShow) ? payload.runOfShow : [];
  const pins = Array.isArray(payload.siteMapPins) ? payload.siteMapPins : [];
  const siteAssignments = Array.isArray(payload.siteAssignments) ? payload.siteAssignments : [];
  const pitRepairQueue = Array.isArray(payload.pitRepairQueue) ? payload.pitRepairQueue : [];
  const orienteeringStandings = Array.isArray(payload.orienteeringStandings) ? payload.orienteeringStandings : [];
  const orienteeringTitle = payload.orienteeringTitle || 'Timed Orienteering & Trail Course';
  const shelterRoll = payload.shelterRollCall && Array.isArray(payload.shelterRollCall.entries)
    ? payload.shelterRollCall
    : { totalUnits: 0, accountedUnits: 0, allClear: false, entries: [] };
  const parkingTraffic = payload.parkingTraffic || { status: 'MAIN_LOT_OPEN', label: '🟢 Main Parking Lot Open & Clear', note: '' };
  const lntCheckouts = Array.isArray(payload.lntCheckouts) ? payload.lntCheckouts : [];

  document.getElementById('heroTitle').textContent = publicBoardDoc.eventTitle || payload.eventTitle || 'Frontier District Live Event HQ';
  document.getElementById('heroSub').textContent = `${publicBoardDoc.venueSummary || payload.venue || 'Frontier District'} • Updated ${new Date(publicBoardDoc.updatedAt).toLocaleTimeString()}`;
  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Board Code</div><div class="kpi-val">${escapeHtml(eventBoardParam)}</div></div>
    <div class="kpi"><div class="kpi-label">Target Date</div><div class="kpi-val">${escapeHtml(payload.targetDate || 'Event Day')}</div></div>
    <div class="kpi"><div class="kpi-label">Active Period</div><div class="kpi-val">${rot ? `P${rot.periodNumber} (${escapeHtml(rot.startClock)})` : 'Open'}</div></div>
    <div class="kpi"><div class="kpi-label">Trail Status</div><div class="kpi-val">${weatherHold ? '⚡ HOLD' : 'GREEN ✓'}</div></div>
  `;

  const parkBorder = parkingTraffic.status === 'DROP_OFF_15M_ONLY'
    ? '#f97316'
    : parkingTraffic.status === 'OVERFLOW_FIELD_ACTIVE'
      ? '#eab308'
      : 'var(--emerald)';

  canvas.innerHTML = `
    <div style="display:grid;gap:18px;">
      <div class="card" style="border-color:${parkBorder};padding:12px 16px;">
        <div class="row-between" style="flex-wrap:wrap;gap:10px;">
          <div>
            <div style="font-weight:800;font-size:14px;">🚗 ${escapeHtml(parkingTraffic.label || V700.formatWebParkingTrafficLabel(parkingTraffic.status))}</div>
            ${parkingTraffic.note ? `<div class="muted" style="font-size:12.5px;">${escapeHtml(parkingTraffic.note)}${parkingTraffic.updatedAtLabel ? ` • Updated ${escapeHtml(parkingTraffic.updatedAtLabel)}` : ''}</div>` : ''}
          </div>
          <button type="button" id="ubToggleRedNightBtn">${redNightVisionActive ? '🔴 Night Vision ON' : '🔴 Red Night Vision'}</button>
        </div>
      </div>

      ${weatherHold ? `
        <div class="alert-banner" role="alert" style="display:flex;border-color:#f87171;">
          <strong>${escapeHtml(weatherHold)} — Pause outdoor stations &amp; report to designated rain shelter!</strong>
        </div>
      ` : ''}

      ${(weatherHold || shelterRoll.entries.length > 0) ? `
        <div class="card" style="border-color:${shelterRoll.allClear ? 'var(--emerald)' : '#f87171'};">
          <div class="row-between">
            <h3>⛈️ Severe-Weather Shelter Unit Roll-Call Accountability</h3>
            <span class="pill ${shelterRoll.allClear ? 'good' : 'urgent'}">${shelterRoll.totalUnits ? `${shelterRoll.accountedUnits}/${shelterRoll.totalUnits} Accounted${shelterRoll.allClear ? ' ✓' : ''}` : 'Standby'}</span>
          </div>
          ${shelterRoll.entries.length ? `
            <div class="grid-2">
              ${shelterRoll.entries.map((rc) => `
                <div class="subtile row-between">
                  <div>
                    <strong>${escapeHtml(rc.unitLabel)}</strong>
                    <div class="muted">Shelter: ${escapeHtml(rc.shelterZone || 'Main Shelter')}${rc.checkedAtLabel ? ` • ${escapeHtml(rc.checkedAtLabel)}` : ''}</div>
                  </div>
                  <span class="pill ${rc.accountedFor ? 'good' : 'urgent'}">${rc.accountedFor ? 'Accounted ✓' : 'Report to Shelter'}</span>
                </div>
              `).join('')}
            </div>
          ` : `<div class="muted">Unit Leaders: confirm your Pack/Troop shelter arrival with Event HQ on FRS Ch 1.</div>`}
        </div>
      ` : ''}

      ${pitRepairQueue.length ? `
        <div class="card" style="border-color:var(--copper);">
          <div class="row-between">
            <h3>🔧 Pinewood Derby Pit-Repair &amp; Re-Weigh Board (Car # Only)</h3>
            <span class="pill ${pitRepairQueue.some((p) => p.status === 'READY_FOR_REWEIGH') ? 'warn' : 'good'}">${pitRepairQueue.filter((p) => p.status !== 'PASSED_INSPECTION').length} Active in Pit</span>
          </div>
          <div class="grid-2">
            ${pitRepairQueue.map((p) => `
              <div class="subtile row-between">
                <div>
                  <strong>🏎️ Car #${escapeHtml(p.carNumber)}</strong>${p.unitLabel ? ` • ${escapeHtml(p.unitLabel)}` : ''} (${Number(p.measuredWeightOz || 5).toFixed(2)} oz)
                  <div class="muted">${escapeHtml(p.defectsLabel || '')}</div>
                </div>
                <span class="pill ${p.status === 'PASSED_INSPECTION' ? 'good' : p.status === 'READY_FOR_REWEIGH' ? 'warn' : 'urgent'}">${escapeHtml(p.statusLabel || p.status)}</span>
              </div>
            `).join('')}
          </div>
        </div>
      ` : ''}

      ${orienteeringStandings.length ? `
        <div class="card">
          <div class="row-between">
            <h3>🧭 ${escapeHtml(orienteeringTitle)}</h3>
            <span class="pill good">${orienteeringStandings.length} Patrol Wave(s)</span>
          </div>
          <div style="display:grid;gap:6px;">
            ${orienteeringStandings.map((st) => `
              <div class="subtile row-between" style="font-variant-numeric:tabular-nums;">
                <div>
                  <strong>${st.rank > 0 ? `#${st.rank}` : `Wave ${st.waveNumber}`} • ${escapeHtml(st.unitLabel)} ${escapeHtml(st.patrolOrTeamName)}</strong>
                  <div class="muted">Checkpoints: ${st.checkpointsPunched}/${st.totalCheckpoints} • Raw: ${escapeHtml(st.rawTimeLabel)}</div>
                </div>
                <span class="pill ${st.status === 'FINISHED' ? 'good' : st.status === 'ON_TRAIL' ? 'warn' : ''}">${st.status === 'FINISHED' ? `Net ${escapeHtml(st.netTimeLabel)}` : st.status === 'ON_TRAIL' ? `⏱️ On Trail` : 'Staged'}</span>
              </div>
            `).join('')}
          </div>
        </div>
      ` : ''}

      ${siteAssignments.length ? `
        <div class="card">
          <div class="row-between">
            <h3>🏕️ Campsite, Pavilion &amp; Pit-Table Unit Assignments</h3>
            <span class="pill good">${siteAssignments.length} Zone(s)</span>
          </div>
          <div class="grid-2">
            ${siteAssignments.map((z) => `
              <div class="subtile">
                <div class="row-between">
                  <strong>${escapeHtml(z.zoneName)}</strong>
                  <span class="pill ${z.isOverbooked ? 'urgent' : 'good'}">${Number(z.usedHeadcount) || 0}/${Number(z.maxHeadcount) || 30} Cap</span>
                </div>
                <div class="muted" style="margin-top:4px;">
                  ${Array.isArray(z.assignedUnits) && z.assignedUnits.length
                    ? z.assignedUnits.map((au) => `<strong>${escapeHtml(au.unitLabel)}</strong> (${Number(au.headcount) || 0})`).join(' • ')
                    : 'Open capacity'}
                </div>
              </div>
            `).join('')}
          </div>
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
            <label class="muted">Pack / Troop #<input id="ubGateUnit" maxlength="40" placeholder="e.g. Pack 412" /></label>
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
            <label class="muted">Pack / Troop #<input id="ubAarUnit" maxlength="40" placeholder="e.g. Pack 412" /></label>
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

      <div class="card">
        <div class="row-between" style="flex-wrap:wrap;gap:8px;">
          <h3>🌲 Leave-No-Trace (LNT) Site / Pit Table Check-Out &amp; Closing Patch Handoff</h3>
          <span class="pill ${lntCheckouts.some((x) => x.status === 'PATCHES_RELEASED') ? 'good' : ''}">${lntCheckouts.filter((x) => x.status === 'PATCHES_RELEASED').length}/${lntCheckouts.length} Units Released</span>
        </div>
        <p class="muted">Ready to pack out? Submit a 1-tap LNT site / pit-table clearance request below. HQ verifies your area is spotless and releases your closing event patches!</p>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:8px;align-items:end;">
          <label class="muted">Pack / Troop #<input id="ubLntUnit" maxlength="40" placeholder="e.g. Troop 415" /></label>
          <label class="muted">Campsite / Pit Table Zone<input id="ubLntZone" maxlength="200" placeholder="e.g. Campsite 4 / Pit Table B" /></label>
          <label class="muted">Patches Needed (Youth+Adults)<input id="ubLntPatches" type="number" min="0" max="500" value="15" /></label>
          <label class="muted">LNT Sweep Note<input id="ubLntNote" maxlength="400" placeholder="Trash packed out &amp; fire ring cold" /></label>
        </div>
        <div style="margin-top:8px;">
          <button type="button" class="emerald" id="ubSubmitLntBtn">${currentUser ? '🌲 Request LNT Clearance & Closing Patches' : 'Sign in with Google & Request LNT Clearance'}</button>
        </div>
        ${lntCheckouts.length ? `
          <div class="grid-2" style="margin-top:10px;">
            ${lntCheckouts.map((x) => `
              <div class="subtile row-between">
                <div>
                  <strong>${escapeHtml(x.unitLabel)}</strong> • ${escapeHtml(x.siteOrTableZone || 'Site')}
                  <div class="muted">${x.patchCountRequested ? `${x.patchCountRequested} patches` : 'Closing checkout'}${x.updatedAtLabel ? ` • ${escapeHtml(x.updatedAtLabel)}` : ''}</div>
                </div>
                <span class="pill ${x.status === 'PATCHES_RELEASED' ? 'good' : x.status === 'LNT_VERIFIED' ? 'warn' : ''}">${escapeHtml(x.statusLabel || V700.formatWebLntStatusLabel(x.status))}</span>
              </div>
            `).join('')}
          </div>
        ` : ''}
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
          <h3>Scouts BSA First Aid, Klondike &amp; Custom Competition Standings</h3>
          ${faList.map((s, idx) => `
            <div class="subtile"><div class="row-between"><strong>First Aid #${idx + 1}: ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</strong><span class="pill good">${s.points} pts (${s.stations} stn)</span></div></div>
          `).join('')}
          ${klList.map((k) => `
            <div class="subtile"><div class="row-between"><strong>🛷 Klondike #${k.rank}: ${escapeHtml(k.unitLabel)} • ${escapeHtml(k.patrolName)}</strong><span class="pill good">${k.totalPoints} pts (${escapeHtml(k.sledTime || '--:--')})</span></div></div>
          `).join('')}
          ${spList.map((sp, idx) => `
            <div class="subtile"><div class="row-between"><strong>⛵ Spring #${idx + 1}: #${escapeHtml(sp.craftNumber)} (${escapeHtml(sp.unitLabel)})</strong><span class="pill good">${sp.wins || 0}W-${sp.losses || 0}L</span></div></div>
          `).join('')}
          ${customCompList.map((cc) => `
            <div class="subtile">
              <strong>🏆 ${escapeHtml(cc.title)}</strong>
              ${(cc.standings || []).map((st) => `
                <div class="row-between" style="margin-top:4px;">
                  <span>#${st.rank || 1} ${escapeHtml(st.unitLabel)} • ${escapeHtml(st.teamOrDenName || st.teamName || '')}</span>
                  <span class="pill good">${st.totalPoints} pts</span>
                </div>
              `).join('') || `<div class="muted">Scoring underway...</div>`}
            </div>
          `).join('')}
          ${!faList.length && !klList.length && !spList.length && !customCompList.length ? `<div class="muted">Live standings will appear here as heats and stations are scored.</div>` : ''}
        </div>
      </div>

      ${lostFoundList.length ? `
        <div class="card">
          <h3>🧳 Event-Day Lost &amp; Found Board (Zero PII — Claim at HQ Canopy)</h3>
          <div class="grid-2">
            ${lostFoundList.map((lf) => `
              <div class="subtile" style="display:flex;gap:10px;align-items:center;">
                ${String(lf.photoDataUrl || '').startsWith('data:image/') ? `<img src="${escapeHtml(lf.photoDataUrl)}" alt="${escapeHtml(lf.itemCode)}" style="width:58px;height:58px;object-fit:cover;border-radius:10px;flex-shrink:0;" />` : ''}
                <div style="flex:1;">
                  <div class="row-between">
                    <strong>#${escapeHtml(lf.itemCode)} — ${escapeHtml(lf.description)}</strong>
                    <span class="pill ${lf.isClaimed ? 'good' : 'warn'}">${lf.isClaimed ? 'Claimed ✓' : 'At HQ Table'}</span>
                  </div>
                  <div class="muted">Found @ ${escapeHtml(lf.foundAtZone || 'Station Area')} • Pickup: ${escapeHtml(lf.pickupLocation || 'HQ Canopy')}</div>
                </div>
              </div>
            `).join('')}
          </div>
        </div>
      ` : ''}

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
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google to send your unit check-in, LNT check-out, or AAR feedback.', true); return; }
    }
    const user = auth.currentUser;
    if (!user || !publicBoardDoc?.isLive) return;
    const isGate = kind === 'GATE_CHECKIN';
    const isLnt = kind === 'LNT_CHECKOUT';
    const rawUnit = isGate
      ? document.getElementById('ubGateUnit')?.value
      : isLnt
        ? document.getElementById('ubLntUnit')?.value
        : document.getElementById('ubAarUnit')?.value;
    const unitLabel = (String(rawUnit || '').trim() || 'Frontier Unit').slice(0, 40);
    const youthCount = isGate
      ? Math.min(500, Math.max(0, Math.round(Number(document.getElementById('ubGateYouth')?.value) || 0)))
      : isLnt
        ? Math.min(500, Math.max(0, Math.round(Number(document.getElementById('ubLntPatches')?.value) || 0)))
        : 0;
    const adultCount = isGate ? Math.min(200, Math.max(0, Math.round(Number(document.getElementById('ubGateAdults')?.value) || 0))) : 0;
    const dietarySummary = isGate
      ? String(document.getElementById('ubGateDietary')?.value || '').trim().slice(0, 200)
      : isLnt
        ? String(document.getElementById('ubLntZone')?.value || 'Campsite / Pit Table').trim().slice(0, 200)
        : '';
    const ratingStars = (isGate || isLnt) ? 0 : Math.min(5, Math.max(1, Math.round(Number(document.getElementById('ubAarStars')?.value) || 5)));
    const aarKeep = isGate
      ? ''
      : isLnt
        ? String(document.getElementById('ubLntNote')?.value || '').trim().slice(0, 400)
        : String(document.getElementById('ubAarKeep')?.value || '').trim().slice(0, 400);
    const aarFix = (isGate || isLnt) ? '' : String(document.getElementById('ubAarFix')?.value || '').trim().slice(0, 400);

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
      showBanner(
        isGate
          ? `Gate Check-In received for ${escapeHtml(unitLabel)} (${youthCount}Y / ${adultCount}A) ✓`
          : isLnt
            ? `🌲 LNT Clearance & Patch Request sent for ${escapeHtml(unitLabel)} (${escapeHtml(dietarySummary || 'Site')}) ✓`
            : `Thank you! ${escapeHtml(unitLabel)} AAR rating (${ratingStars}★) recorded ✓`
      );
    } catch (err) {
      handleFirestoreError(err, 'write', `publicEventBoards/${eventBoardParam}/unitSubmissions/${subId}`);
    }
  }

  document.getElementById('ubSubmitGateBtn').onclick = () => submitUnitBoardItem('GATE_CHECKIN');
  document.getElementById('ubSubmitAarBtn').onclick = () => submitUnitBoardItem('UNIT_AAR');
  const lntBtn = document.getElementById('ubSubmitLntBtn');
  if (lntBtn) lntBtn.onclick = () => submitUnitBoardItem('LNT_CHECKOUT');
  const ubNightBtn = document.getElementById('ubToggleRedNightBtn');
  if (ubNightBtn) {
    ubNightBtn.onclick = () => {
      redNightVisionActive = !redNightVisionActive;
      document.body.classList.toggle('red-night-vision', redNightVisionActive);
      try { localStorage.setItem('fah_red_night', redNightVisionActive ? '1' : '0'); } catch (_) {}
      render();
    };
  }
}

function renderCoLeadSharePortal() {
  document.getElementById('navDock').style.display = 'none';
  document.getElementById('gymTvBtn').style.display = 'none';
  document.getElementById('csvBtn').style.display = 'none';
  document.getElementById('heroEyebrow').textContent = `Frontier District • Scoped Single-Event Co-Lead Share Portal (Zero Youth PII)`;

  const canvas = document.getElementById('mainCanvas');
  if (!publicCoLeadLoaded) {
    document.getElementById('heroTitle').textContent = `Loading Co-Lead Portal ${coLeadBoardParam}...`;
    document.getElementById('kpiStrip').innerHTML = '';
    canvas.innerHTML = `<div class="card"><div class="muted">Connecting to delegated Frontier District Co-Lead event plan...</div></div>`;
    return;
  }

  if (!publicCoLeadDoc || !publicCoLeadDoc.isOpen) {
    document.getElementById('heroTitle').textContent = `Co-Lead Portal ${coLeadBoardParam} Closed`;
    document.getElementById('heroSub').textContent = 'This delegated single-event Co-Lead Share Portal is currently closed or not yet published.';
    document.getElementById('kpiStrip').innerHTML = `
      <div class="kpi"><div class="kpi-label">Portal Code</div><div class="kpi-val">${escapeHtml(coLeadBoardParam)}</div></div>
      <div class="kpi"><div class="kpi-label">Status</div><div class="kpi-val">Closed</div></div>
    `;
    canvas.innerHTML = `
      <div class="card">
        <h3>Co-Lead Portal Not Active</h3>
        <p class="muted">Ask Frontier District Activities Chair <strong>Chad Geist</strong> to open the Scoped Single-Event Co-Lead Share Link in Frontier District &rarr; 1. Plan &amp; Schedule.</p>
      </div>
    `;
    return;
  }

  let plan = { checklist: [], runOfShow: [], advancementTags: [] };
  try { plan = JSON.parse(publicCoLeadDoc.planJson || '{}') || plan; } catch { plan = { checklist: [], runOfShow: [], advancementTags: [] }; }
  const checklist = Array.isArray(plan.checklist) ? plan.checklist : [];
  const ros = Array.isArray(plan.runOfShow) ? plan.runOfShow : [];
  const advTags = Array.isArray(plan.advancementTags) ? plan.advancementTags : [];

  document.getElementById('heroTitle').textContent = publicCoLeadDoc.eventTitle || 'Delegated Frontier District Event';
  document.getElementById('heroSub').textContent = `${publicCoLeadDoc.coLeadRoleLabel || 'Event Co-Lead'} • ${publicCoLeadDoc.eventDateLabel || 'Date TBA'} • ${publicCoLeadDoc.venueLabel || 'Frontier District'} • View immediately (sign in with Google to send updates to Chair's approval inbox)`;
  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Portal Code</div><div class="kpi-val">${escapeHtml(coLeadBoardParam)}</div></div>
    <div class="kpi"><div class="kpi-label">Delegated Role</div><div class="kpi-val">${escapeHtml(publicCoLeadDoc.coLeadRoleLabel || 'Event Co-Lead')}</div></div>
    <div class="kpi"><div class="kpi-label">Checklist</div><div class="kpi-val">${checklist.filter((c) => c.done).length}/${checklist.length}</div></div>
    <div class="kpi"><div class="kpi-label">Run-of-Show</div><div class="kpi-val">${ros.filter((r) => r.done).length}/${ros.length}</div></div>
    <div class="kpi"><div class="kpi-label">Your Proposals</div><div class="kpi-val">${coLeadMyUpdates.length}</div></div>
  `;

  canvas.innerHTML = `
    <div class="grid-2">
      <div class="card">
        <div class="row-between">
          <h3>Delegated Event Checklist (${checklist.length})</h3>
          <span class="pill good">Scoped to 1 Event</span>
        </div>
        <p class="muted">Tap any task to propose marking it Done / Reopened in Activities Chair <strong>Chad Geist</strong>'s approval inbox (never touches budgets or other district events).</p>
        <label class="muted">Your Co-Lead Display Name
          <input id="clPortalName" maxlength="80" value="${escapeHtml(currentUser?.displayName || publicCoLeadDoc.coLeadRoleLabel || 'Event Co-Lead')}" placeholder="Your Name" />
        </label>
        <div style="display:grid;gap:8px;">
          ${checklist.length ? checklist.map((ck) => `
            <div class="subtile row-between" style="gap:8px;">
              <span>${ck.done ? '✓' : '○'} <strong>${escapeHtml(ck.title)}</strong></span>
              <button type="button" class="pill ${ck.done ? '' : 'good'}" data-cl-toggle-chk="${escapeHtml(ck.id)}" data-cl-title="${escapeHtml(ck.title)}" data-cl-next="${ck.done ? '0' : '1'}">${ck.done ? 'Propose Reopen' : 'Propose Done ✓'}</button>
            </div>
          `).join('') : `<div class="muted">No checklist items published on this event yet — propose a new task on the right.</div>`}
        </div>

        ${advTags.length ? `
          <div class="subtile" style="margin-top:8px;">
            <strong>Advancement &amp; Merit Badge Tie-Ins</strong>
            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:6px;">
              ${advTags.map((t) => `<span class="pill good">✓ ${escapeHtml(t)}</span>`).join('')}
            </div>
          </div>
        ` : ''}
      </div>

      <div class="card">
        <h3>Run-of-Show &amp; Propose Co-Lead Update</h3>
        <div style="display:grid;gap:6px;">
          ${ros.length ? ros.map((rb) => `
            <div class="subtile row-between" style="gap:8px;">
              <span><strong>${escapeHtml(rb.timeLabel || 'TBD')}</strong> — ${escapeHtml(rb.title)}${rb.ownerRole ? ` <span class="muted">(${escapeHtml(rb.ownerRole)})</span>` : ''}</span>
              <button type="button" class="pill ${rb.done ? '' : 'good'}" data-cl-toggle-ros="${escapeHtml(rb.id)}" data-cl-title="${escapeHtml(`${rb.timeLabel || ''} ${rb.title}`.trim())}" data-cl-next="${rb.done ? '0' : '1'}">${rb.done ? 'Reopen' : 'Mark Done ✓'}</button>
            </div>
          `).join('') : `<div class="muted">Run-of-Show timeline not added yet.</div>`}
        </div>

        <div class="subtile" style="margin-top:8px;display:grid;gap:8px;">
          <strong>Propose New Checklist Task or Field Note</strong>
          <select id="clPortalKind">
            <option value="NEW_TASK">➕ Propose New Checklist Task</option>
            <option value="FIELD_NOTE">📝 Send Co-Lead Logistics / Status Note</option>
          </select>
          <input id="clPortalSummary" maxlength="240" placeholder="e.g. Confirmed 4 lane judges & spare dry graphite at Pit Table" />
          <button type="button" class="primary" id="clSubmitProposalBtn">${currentUser ? '✓ Send Update to Chair Approval Inbox' : 'Sign in with Google & Send Update'}</button>
        </div>

        ${coLeadMyUpdates.length ? `
          <div style="margin-top:10px;display:grid;gap:6px;">
            <strong>Your Sent Co-Lead Updates (${coLeadMyUpdates.length})</strong>
            ${coLeadMyUpdates.map((u) => `
              <div class="subtile row-between">
                <span><span class="pill">${escapeHtml(u.itemKind)}</span> ${escapeHtml(u.summaryText)}</span>
                <button type="button" data-del-cl-upd="${escapeHtml(u.id)}">Withdraw</button>
              </div>
            `).join('')}
          </div>
        ` : ''}
      </div>
    </div>
  `;

  async function sendCoLeadProposal({ itemKind, targetItemId = '', summaryText, proposedDone = true }) {
    if (!auth) return;
    if (!auth.currentUser) {
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google to send your Co-Lead update to the Event Chair.', true); return; }
    }
    const user = auth.currentUser;
    if (!user || !publicCoLeadDoc?.isOpen) return;
    const cleanSummary = String(summaryText || '').trim().slice(0, 240);
    if (!cleanSummary) return;
    const coLeadName = (document.getElementById('clPortalName')?.value.trim() || user.displayName || publicCoLeadDoc.coLeadRoleLabel || 'Event Co-Lead').slice(0, 80);
    const slug = `${itemKind}-${targetItemId || cleanSummary.slice(0, 24)}`.toLowerCase().replace(/[^a-z0-9]+/g, '-').slice(0, 64);
    const updId = `${user.uid.slice(0, 16)}-${slug}-${Date.now().toString(36).slice(-4)}`.slice(0, 110);
    try {
      await setDoc(doc(db, 'publicCoLeadBoards', coLeadBoardParam, 'coLeadUpdates', updId), {
        boardOwnerId: publicCoLeadDoc.ownerId,
        submitterUid: user.uid,
        coLeadName,
        itemKind,
        targetItemId: String(targetItemId || '').slice(0, 120),
        summaryText: cleanSummary,
        proposedDone: Boolean(proposedDone),
        updatedAt: new Date().toISOString(),
      });
      const inp = document.getElementById('clPortalSummary');
      if (inp && (itemKind === 'NEW_TASK' || itemKind === 'FIELD_NOTE')) inp.value = '';
      showBanner(`Sent Co-Lead proposal ("${escapeHtml(cleanSummary)}") to Event Chair's approval inbox ✓`);
    } catch (err) {
      handleFirestoreError(err, 'write', `publicCoLeadBoards/${coLeadBoardParam}/coLeadUpdates/${updId}`);
    }
  }

  document.getElementById('clSubmitProposalBtn').onclick = () => {
    const itemKind = document.getElementById('clPortalKind')?.value === 'FIELD_NOTE' ? 'FIELD_NOTE' : 'NEW_TASK';
    const summaryText = document.getElementById('clPortalSummary')?.value || '';
    sendCoLeadProposal({ itemKind, targetItemId: '', summaryText, proposedDone: false });
  };

  canvas.querySelectorAll('[data-cl-toggle-chk]').forEach((btn) => {
    btn.onclick = () => {
      const targetItemId = btn.dataset.clToggleChk;
      const nextDone = btn.dataset.clNext === '1';
      const title = btn.dataset.clTitle || 'Checklist Task';
      sendCoLeadProposal({
        itemKind: 'CHECKLIST_TOGGLE',
        targetItemId,
        summaryText: `${nextDone ? 'Complete' : 'Reopen'}: ${title}`,
        proposedDone: nextDone,
      });
    };
  });

  canvas.querySelectorAll('[data-cl-toggle-ros]').forEach((btn) => {
    btn.onclick = () => {
      const targetItemId = btn.dataset.clToggleRos;
      const nextDone = btn.dataset.clNext === '1';
      const title = btn.dataset.clTitle || 'Run-of-Show Block';
      sendCoLeadProposal({
        itemKind: 'ROS_DONE',
        targetItemId,
        summaryText: `${nextDone ? 'Completed' : 'Reopen'} ROS: ${title}`,
        proposedDone: nextDone,
      });
    };
  });

  canvas.querySelectorAll('[data-del-cl-upd]').forEach((btn) => {
    btn.onclick = async () => {
      const uid = btn.dataset.delClUpd;
      try {
        await deleteDoc(doc(db, 'publicCoLeadBoards', coLeadBoardParam, 'coLeadUpdates', uid));
      } catch (err) {
        handleFirestoreError(err, 'delete', `publicCoLeadBoards/${coLeadBoardParam}/coLeadUpdates/${uid}`);
      }
    };
  });
}

function getOrCreateSpectatorVoterToken() {
  try {
    let tok = localStorage.getItem('fah_derby_voter_token');
    if (!tok || tok.length < 8) {
      tok = `vtr-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
      localStorage.setItem('fah_derby_voter_token', tok);
    }
    return tok;
  } catch {
    if (!window.__fahSessionVoterTok) {
      window.__fahSessionVoterTok = `vtr-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
    }
    return window.__fahSessionVoterTok;
  }
}

function renderSpectatorDerbyBallotPortal() {
  document.getElementById('navDock').style.display = 'none';
  const snap = window.__fahSpectatorBallotSnap || {
    ballotCode: derbyVoteParam,
    eventTitle: 'Frontier District Pinewood Derby',
    isOpen: true,
    totalVotes: 0,
    eligibleCars: [],
    tallies: { CRAFTSMANSHIP: [], SCOUT_SPIRIT: [], DESIGN: [] },
  };
  document.getElementById('heroEyebrow').textContent = `🏅 Zero-PII Spectator People's Choice Ballot • ${derbyVoteParam}`;
  document.getElementById('heroTitle').textContent = snap.eventTitle || 'Frontier District Pinewood Derby';
  document.getElementById('heroSub').textContent = `Vote strictly by Car # (1 vote per device per category — Zero Youth PII collected).`;
  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Ballot Code</div><div class="kpi-val">${escapeHtml(derbyVoteParam)}</div></div>
    <div class="kpi"><div class="kpi-label">Status</div><div class="kpi-val">${snap.isOpen !== false ? '🟢 OPEN' : '🔒 CLOSED'}</div></div>
    <div class="kpi"><div class="kpi-label">Votes Cast</div><div class="kpi-val">${Number(snap.totalVotes) || 0}</div></div>
    <div class="kpi"><div class="kpi-label">Eligible Cars</div><div class="kpi-val">${(snap.eligibleCars || []).length || 'Any Car #'}</div></div>
  `;

  const cars = Array.isArray(snap.eligibleCars) ? snap.eligibleCars : [];
  const canvas = document.getElementById('mainCanvas');
  canvas.innerHTML = `
    <div class="card" style="display:grid;gap:14px;">
      <div class="muted">Select or enter a <strong>Car #</strong> in each People&rsquo;s Choice category below. Submitting again from this phone updates your existing vote for that category (1-vote-per-device fairness).</div>
      <div class="grid-2">
        ${V700.WEB_DERBY_BALLOT_CATEGORIES.map(([catKey, catLbl]) => {
          const leaders = (snap.tallies?.[catKey] || []).slice(0, 3);
          return `
            <div class="subtile" style="display:grid;gap:8px;">
              <strong>${escapeHtml(catLbl)}</strong>
              <div style="display:grid;grid-template-columns:1fr auto;gap:8px;">
                ${cars.length
                  ? `<select data-spec-car-sel="${escapeHtml(catKey)}" aria-label="${escapeHtml(catLbl)} Car Number">
                      ${cars.map((c) => `<option value="${escapeHtml(c.carNumber)}">Car #${escapeHtml(c.carNumber)} (${escapeHtml(c.unitLabel)} • ${escapeHtml(c.rankLabel)})</option>`).join('')}
                    </select>`
                  : `<input data-spec-car-inp="${escapeHtml(catKey)}" aria-label="${escapeHtml(catLbl)} Car Number" placeholder="Enter Car # (e.g. 104)" />`}
                <button type="button" class="primary" data-spec-cast-cat="${escapeHtml(catKey)}" ${snap.isOpen === false ? 'disabled' : ''}>Cast Vote ✓</button>
              </div>
              <div class="muted" style="font-size:12px;">Current Leaders: ${leaders.length ? leaders.map((l) => `<strong>Car #${escapeHtml(l.carNumber)}</strong> (${l.votes})`).join(' • ') : 'First votes incoming!'}</div>
            </div>
          `;
        }).join('')}
      </div>
    </div>
  `;

  canvas.querySelectorAll('[data-spec-cast-cat]').forEach((btn) => {
    btn.onclick = async () => {
      const category = btn.getAttribute('data-spec-cast-cat') || 'CRAFTSMANSHIP';
      const selVal = canvas.querySelector(`[data-spec-car-sel="${category}"]`)?.value || '';
      const inpVal = canvas.querySelector(`[data-spec-car-inp="${category}"]`)?.value || '';
      const carNumber = String(selVal || inpVal).replace(/^#/, '').trim();
      if (!carNumber) {
        showBanner('Enter or choose a Car # first (Zero Youth PII).', true);
        return;
      }
      try {
        const res = await fetch(`/api/derby-ballot/${encodeURIComponent(derbyVoteParam)}/vote`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            voterToken: getOrCreateSpectatorVoterToken(),
            category,
            carNumber,
          }),
        });
        const data = await res.json();
        if (!res.ok) {
          showBanner(data?.error || 'Unable to submit ballot vote.', true);
          return;
        }
        window.__fahSpectatorBallotSnap = data;
        showBanner(`Vote recorded for Car #${carNumber} (${category}) ✓`);
        render();
      } catch (err) {
        showBanner(`Network notice: ${err?.message || err}`, true);
      }
    };
  });
}

function renderPublicEventMicroSitePortal() {
  document.getElementById('navDock').style.display = 'none';
  const snap = window.__fahPublicPortalSnap || {
    slug: portalParam,
    isPublished: false,
    eventTitle: 'Frontier District Event Micro-Site',
    districtBadge: 'Frontier District • Hawk Mountain Council',
  };
  const countdown = V700.computeWebPortalCountdownBadge(snap.targetDate || '');
  document.getElementById('heroEyebrow').textContent = snap.districtBadge || 'Frontier District • Hawk Mountain Council';
  document.getElementById('heroTitle').textContent = snap.eventTitle || `Event Portal (${portalParam})`;
  document.getElementById('heroSub').textContent = snap.isPublished
    ? `${snap.venue || 'Frontier District'} • ${snap.venueAddress || 'Reading, PA'} • Strictly Zero Youth PII Public Portal`
    : (snap.message || 'This public event micro-site is not yet published by Event HQ.');
  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Countdown</div><div class="kpi-val">${escapeHtml(countdown)}</div></div>
    <div class="kpi"><div class="kpi-label">Portal Status</div><div class="kpi-val">${snap.isPublished ? '🟢 LIVE' : '🔒 OFFLINE'}</div></div>
    <div class="kpi"><div class="kpi-label">Parking</div><div class="kpi-val">${escapeHtml(snap.parkingStatus || 'Main Lot')}</div></div>
    <div class="kpi"><div class="kpi-label">Safety Net</div><div class="kpi-val">${snap.weatherHoldActive ? '⚡ 30m HOLD' : '🟢 Normal'}</div></div>
  `;

  const canvas = document.getElementById('mainCanvas');
  if (!snap.isPublished) {
    canvas.innerHTML = `
      <div class="card" style="display:grid;gap:10px;">
        <strong>🔒 Public Event Micro-Site Standby (<code>?portal=${escapeHtml(portalParam)}</code>)</strong>
        <div class="muted">${escapeHtml(snap.message || 'Ask the Frontier District Activities Chair to click Publish Public Micro-Site in Event HQ.')}</div>
      </div>
    `;
    return;
  }

  const baseOrigin = window.location.origin;
  canvas.innerHTML = `
    <div style="display:grid;gap:14px;">
      ${snap.weatherHoldActive ? `
        <div class="alert-banner" role="alert" style="border-color:#ef4444;background:rgba(127,29,29,0.45);">
          <strong>${escapeHtml(snap.weatherSummary)}</strong>
        </div>
      ` : `
        <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
          <span><strong>🌤️ Live Field &amp; Safety Advisory:</strong> ${escapeHtml(snap.weatherSummary || 'Normal operations')}</span>
          ${snap.federationNote ? `<span class="pill good">${escapeHtml(snap.federationNote)}</span>` : ''}
        </div>
      `}

      <div class="portal-micro-grid">
        <div class="card" style="display:grid;gap:8px;align-content:start;">
          <strong>⏱️ Event Run-of-Show Schedule</strong>
          ${(snap.runOfShow || []).length
            ? (snap.runOfShow || []).map((b) => `
                <div class="row-between subtile" style="padding:8px 10px;">
                  <span><strong>${escapeHtml(b.timeLabel)}</strong> — ${escapeHtml(b.title)}</span>
                  <span class="pill ${b.done ? 'good' : ''}">${b.done ? 'Done ✓' : 'Scheduled'}</span>
                </div>
              `).join('')
            : '<div class="muted">Schedule blocks will appear here once published by Event HQ.</div>'}
        </div>

        <div class="card" style="display:grid;gap:8px;align-content:start;">
          <strong>🎒 Scout &amp; Family Packing Checklist</strong>
          <ul style="margin:0;padding-left:18px;display:grid;gap:6px;">
            ${(snap.packingChecklist || []).map((item) => `<li>${escapeHtml(item)}</li>`).join('')}
          </ul>
          ${(snap.adaptiveZones || []).length ? `
            <div class="subtile" style="margin-top:6px;">
              <strong>♿ Adaptive &amp; Sensory-Quiet Hospitality:</strong>
              <div class="muted">${(snap.adaptiveZones || []).map((z) => `${escapeHtml(z.zoneName)}${z.isSensoryQuietZone ? ' (🤫 Sensory-Quiet)' : ' (♿ Accessible)'}`).join(' • ')}</div>
            </div>
          ` : ''}
        </div>

        <div class="card" style="display:grid;gap:8px;align-content:start;">
          <strong>🏆 Live Unit &amp; Derby Standings (Zero Youth PII)</strong>
          ${(snap.standingsTop5 || []).length
            ? (snap.standingsTop5 || []).map((row) => `<div class="subtile" style="padding:8px 10px;"><strong>${escapeHtml(row)}</strong></div>`).join('')
            : '<div class="muted">Standings update automatically as heats and patrol stations are scored.</div>'}
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px;">
            ${snap.eventBoardCode ? `<a class="btn-link primary" href="${escapeHtml(`${baseOrigin}/?eventBoard=${encodeURIComponent(snap.eventBoardCode)}`)}" target="_blank" rel="noopener noreferrer">📻 Open Unit Leader Board</a>` : ''}
            ${snap.volunteerBoardCode ? `<a class="btn-link emerald" href="${escapeHtml(`${baseOrigin}/?volunteerBoard=${encodeURIComponent(snap.volunteerBoardCode)}`)}" target="_blank" rel="noopener noreferrer">🙋 Claim Volunteer Shift</a>` : ''}
            <button type="button" onclick="window.print()">🖨️ Print Guide</button>
          </div>
        </div>
      </div>
    </div>
  `;
}

function render() {
  if (portalParam) {
    renderPublicEventMicroSitePortal();
    return;
  }
  if (derbyVoteParam) {
    renderSpectatorDerbyBallotPortal();
    return;
  }
  if (coLeadBoardParam) {
    renderCoLeadSharePortal();
    return;
  }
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
  document.body.classList.toggle('large-print-wcag-aaa', Boolean(appState.accessibilityAndCockpit?.largePrintPdfEnabled));
  document.body.classList.toggle('hq-war-room-mode', Boolean(appState.councilFederation?.warRoomDualPaneEnabled));
  const yr = appState.selectedCycleYear || 2027;
  const yrActs = (appState.activities || []).filter((a) => a.cycleYear === yr);
  const distActs = yrActs.filter((a) => a.track !== 'DAY_CAMP');
  const locked = distActs.filter((a) => a.dateLockStatus === 'COUNCIL_LOCKED').length;
  const standings = computeMultiStationStandings(appState.firstAidMeet, liveRoomSubmissions);
  const derbyStandings = computePerfectNStandings(appState.derbyAndCheckIn?.derbyCars || [], appState.derbyAndCheckIn?.perfectNHeats || []);
  const klondikeStandings = V700.computeKlondikeStandings(appState.klondikeDerby?.patrolRuns || []);
  const springStandings = V700.computeSpringStandings(appState.cubSpringDerby || {});
  const customComps = Array.isArray(appState.customCompetitions) ? appState.customCompetitions : [];
  const confirmedTeam = (appState.teamMembers || []).filter((m) => m.stage === 'CONFIRMED' || m.stage === 'APPOINTED').length;
  const room = appState.firstAidMeet?.liveRoom || {};
  const board = appState.publicEventBoard || {};

  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Cycle Year</div><div class="kpi-val">${yr}</div></div>
    <div class="kpi"><div class="kpi-label">18m Council Locks</div><div class="kpi-val">${locked}/${distActs.length}</div></div>
    <div class="kpi"><div class="kpi-label">Unit Live Board</div><div class="kpi-val">${board.isLive && board.boardCode ? escapeHtml(board.boardCode) : 'Ready'}</div></div>
    <div class="kpi"><div class="kpi-label">First Aid / Klondike</div><div class="kpi-val">${standings.length + klondikeStandings.length} Patrols</div></div>
    <div class="kpi"><div class="kpi-label">Derby / Scorecards</div><div class="kpi-val">${(appState.derbyAndCheckIn?.carsPassedInspection || 0) + springStandings.length + customComps.length}</div></div>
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
    const activeCustomComp = customComps.length
      ? customComps[gymTvCustomCompIdx % customComps.length]
      : null;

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
      const spState = appState.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
      const podium = V700.computeWebSpringBracketPodium(spState);
      const fishBoards = V700.computeWebFishingDerbyLeaderboards(appState.fishingCatches || []);
      const modeIcon = spState.eventMode === 'SPACE_ROCKET_DERBY' ? '🚀 Space Derby' : '⛵ Raingutter Regatta';
      tvTitle = `${modeIcon} Double-Elimination Bracket & Fishing Derby`;
      const podiumBanner = podium.isTournamentComplete && podium.championEntry
        ? `<div class="tv-row" style="border:2px solid var(--emerald);"><span>🏆 CHAMPION — #${escapeHtml(podium.championEntry.craftNumber)} (${escapeHtml(podium.championEntry.unitLabel)})</span><span style="color:var(--emerald);">${podium.runnerUpEntry ? `🥈 #${escapeHtml(podium.runnerUpEntry.craftNumber)}` : ''}${podium.thirdPlaceEntry ? ` • 🥉 #${escapeHtml(podium.thirdPlaceEntry.craftNumber)}` : ''}</span></div>`
        : '';
      const activeBracketRows = podium.activeMatches.slice(0, 4).map((m) => `
        <div class="tv-row" style="border:2px solid var(--copper);">
          <span>🏁 HEAT #${m.matchNumber} • R${m.roundNumber} ${escapeHtml(m.bracketSide)}</span>
          <span style="color:var(--copper);">Lane 1: #${escapeHtml(m.craftA)}  vs  Lane 2: #${escapeHtml(m.craftB)}</span>
        </div>`).join('');
      const fishBanner = fishBoards.byLongestFish.length
        ? `<div class="tv-row"><span>🎣 Fishing Leader (${fishBoards.totalCatches} Caught • ${fishBoards.liveReleasePct}% Released Alive ✓)</span><span style="color:var(--emerald);">Bib #${escapeHtml(fishBoards.byLongestFish[0].anglerBibNumber)} (${escapeHtml(fishBoards.byLongestFish[0].unitLabel)}) — ${fishBoards.byLongestFish[0].longestInches.toFixed(2)}" ${escapeHtml(fishBoards.byLongestFish[0].longestSpecies)}</span></div>`
        : '';
      const rankRows = springStandings.length
        ? springStandings.slice(0, 8).map((sp, idx) => `
            <div class="tv-row">
              <span>#${idx + 1} #${escapeHtml(sp.craftNumber)} (${escapeHtml(sp.unitLabel)} • ${escapeHtml(sp.rankLabel)})</span>
              <span style="color:var(--emerald);">${sp.wins || 0}W – ${sp.losses || 0}L${Number(sp.bestMetric) > 0 ? ` • ${Number(sp.bestMetric).toFixed(2)}` : ''}</span>
            </div>`).join('')
        : (!fishBanner ? `<div class="tv-row"><span>Awaiting Spring Regatta / Space Derby / Fishing Entries...</span><span>0W-0L</span></div>` : '');
      rowsHtml = podiumBanner + activeBracketRows + fishBanner + rankRows;
    } else if (gymTvMode === 'CUSTOM_COMP') {
      tvTitle = activeCustomComp
        ? `🏆 ${escapeHtml(activeCustomComp.title)} Live Standings`
        : '🏆 Custom Competition Leaderboard (Mode 5)';
      const ccStandings = activeCustomComp ? V700.computeWebCustomCompStandings(activeCustomComp) : [];
      rowsHtml = ccStandings.length
        ? ccStandings.map((st) => `
            <div class="tv-row">
              <span>#${st.rank} ${escapeHtml(st.unitLabel)} • ${escapeHtml(st.teamOrDenName)}</span>
              <span style="color:var(--emerald);">${st.totalPoints}/${st.maxPossiblePoints} pts (${escapeHtml(st.breakdownSummary)})</span>
            </div>`).join('')
        : `<div class="tv-row"><span>${activeCustomComp ? 'Awaiting first team/patrol scores...' : 'Create a Custom Competition Scorecard in Cubs, Scouts BSA, or Day Camp to project live here!'}</span><span>0 pts</span></div>`;
    } else if (gymTvMode === 'ROUNDTABLE') {
      const rtNow = computeSecondWednesdaySchedule();
      const todayIsoTv = new Date().toISOString().slice(0, 10);
      const tvOrigin = window.location.origin;
      const tvBoard = appState.publicEventBoard || {};
      const upcomingRtActs = [...(appState.activities || [])]
        .filter((a) => !a.targetDate || a.targetDate >= todayIsoTv)
        .sort((a, b) => String(a.targetDate || '9999-99-99').localeCompare(String(b.targetDate || '9999-99-99')));
      tvTitle = `📽️ Tonight at Frontier Roundtable • ${escapeHtml(rtNow.nextDate)}`;

      const regTargetUrl =
        upcomingRtActs.find((a) => a.registrationUrl)?.registrationUrl ||
        (tvBoard.isLive && tvBoard.boardCode ? `${tvOrigin}/?eventBoard=${encodeURIComponent(tvBoard.boardCode)}` : tvOrigin);
      const volBoardTv = appState.volunteerShiftBoard || {};
      const volTargetUrl = volBoardTv.boardCode
        ? `${tvOrigin}/?volunteerBoard=${encodeURIComponent(volBoardTv.boardCode)}`
        : `${tvOrigin}/?volunteerBoard=OPEN`;

      const eventSlideRows = upcomingRtActs.length
        ? upcomingRtActs.slice(0, 6).map((a) => {
            const trkLbl = a.track === 'CUB_SCOUTS' ? '🏕️ Cub Scouts' : a.track === 'SCOUTS_BSA' ? '⚜️ Scouts BSA' : '☀️ Day Camp';
            const feeTxt = Number(a.feePerYouth) > 0 ? ` • $${Number(a.feePerYouth).toFixed(2)}/Scout` : '';
            return `
              <div class="tv-row">
                <span>${trkLbl} — <strong>${escapeHtml(a.title)}</strong>${a.venue ? ` @ ${escapeHtml(a.venue)}` : ''}</span>
                <span style="color:var(--emerald);">${escapeHtml(a.targetDate || 'Date TBA')}${escapeHtml(feeTxt)}</span>
              </div>`;
          }).join('')
        : `<div class="tv-row"><span>No upcoming events entered yet — add events or sync from your Google Calendar to project them tonight!</span><span>Add / Sync</span></div>`;

      rowsHtml = `
        ${eventSlideRows}
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:16px;margin-top:14px;">
          <div class="tv-row" style="display:flex;align-items:center;gap:14px;">
            ${V700.renderWebQrSvg(regTargetUrl, 132)}
            <div>
              <div style="font-size:18px;font-weight:800;color:var(--emerald);">📲 Event Info &amp; Registration QR</div>
              <div class="muted" style="font-size:14px;">Scan for dates, venues, schedules &amp; unit check-in</div>
            </div>
          </div>
          <div class="tv-row" style="display:flex;align-items:center;gap:14px;">
            ${V700.renderWebQrSvg(volTargetUrl, 132)}
            <div>
              <div style="font-size:18px;font-weight:800;color:var(--copper);">🙋 2-Hr Support Team Shift QR</div>
              <div class="muted" style="font-size:14px;">Pick one easy 2-hour event-day volunteer shift</div>
            </div>
          </div>
        </div>
      `;
    } else if (gymTvMode === 'ORIENTEERING') {
      const ortCfg = appState.orienteeringConfig || {};
      const ortStandings = V700.computeWebOrienteeringStandings(appState.orienteeringRuns || [], ortCfg);
      tvTitle = `🧭 ${escapeHtml(ortCfg.courseTitle || 'Timed Orienteering & Trail Course')}`;
      rowsHtml = ortStandings.length
        ? ortStandings.map((st) => `
            <div class="tv-row" style="font-variant-numeric:tabular-nums;">
              <span>${st.rank > 0 ? `#${st.rank}` : `Wave ${st.run.waveNumber || 1}`} ${escapeHtml(st.run.unitLabel)} • ${escapeHtml(st.run.patrolOrTeamName)} (${st.run.checkpointsPunched || 0}/${ortCfg.totalCheckpoints || 6} CP)</span>
              <span style="color:${st.status === 'FINISHED' ? 'var(--emerald)' : 'var(--copper)'};">${st.status === 'FINISHED' ? `Net ${V700.formatWebDurationMmSs(st.netAdjustedSec)}` : st.status === 'ON_TRAIL' ? `⏱️ ${V700.formatWebDurationMmSs(st.rawElapsedSec)}` : 'STAGED'}</span>
            </div>`).join('')
        : `<div class="tv-row"><span>Awaiting Staggered Orienteering Patrol Waves...</span><span>00:00</span></div>`;
    } else if (gymTvMode === 'ROTATION') {
      const rotSlots = generateStationRotationGrid(appState.rotationConfig);
      const curP = Number(appState.rotationConfig?.activePeriodNumber) || 1;
      const curSlot = rotSlots.find((s) => s.periodNumber === curP) || rotSlots[0] || null;
      const week = appState.dayCampWeekPlan || V700.buildDefaultWebDayCampWeekPlan();
      const dayPlan = V700.getWebCampDayPlan(week, week.activeDayCode);
      const hydCfg = appState.hydrationBellConfig || {};
      const hydEval = V700.evaluateWebHeatIndexHydrationTier(hydCfg.observedTempF ?? 82, hydCfg.observedHumidityPct ?? 55);
      const parity = V700.evaluateWebDailyDenParity(appState.dayCampParityLogs || [], week.activeDayCode);
      tvTitle = curSlot
        ? `🔔 ${escapeHtml(V700.labelWebCampWeekday(week.activeDayCode, true))} Rotation • Period ${curSlot.periodNumber} (${escapeHtml(curSlot.startClock)} – ${escapeHtml(curSlot.endClock)})`
        : '🔔 District & Day Camp Station Rotation Matrix';
      const campBanner = `
        <div class="tv-row" style="border:2px solid var(--copper);">
          <span>💧 ${escapeHtml(hydEval.badge)} (HI ${hydEval.heatIndexF}°F • ${hydCfg.intervalMinutes ?? 30}m Water Bell • ${hydCfg.bellsLoggedToday || 0} Rang)</span>
          <span style="color:var(--emerald);">${dayPlan.dailyTheme ? `Theme: ${escapeHtml(dayPlan.dailyTheme)} • ` : ''}${escapeHtml(parity.statusBadge)}</span>
        </div>`;
      const assignRows = curSlot && Array.isArray(curSlot.assignments) && curSlot.assignments.length
        ? curSlot.assignments.map((a) => `
            <div class="tv-row">
              <span><strong>${escapeHtml(a.group)}</strong></span>
              <span style="color:var(--emerald);">→ ${escapeHtml(a.station)}</span>
            </div>`).join('')
        : `<div class="tv-row"><span>Open Station Rotation Active</span><span>${appState.rotationConfig?.blockMinutes || 25}m Blocks</span></div>`;
      rowsHtml = campBanner + assignRows;
    } else if (gymTvMode === 'RUN_OF_SHOW') {
      const tvAct =
        (appState.activities || []).find((a) => a.id === appState.publicEventBoard?.focusedActivityId) ||
        yrActs[0] ||
        (appState.activities || [])[0] ||
        null;
      const tvRos = tvAct?.runOfShow || [];
      tvTitle = `📋 Event-Day Run-of-Show${tvAct ? ` • ${escapeHtml(tvAct.title)}` : ''}`;
      rowsHtml = tvRos.length
        ? tvRos.map((b) => `
            <div class="tv-row">
              <span><strong>${escapeHtml(b.timeLabel)}</strong> — ${escapeHtml(b.title)}${b.ownerRole ? ` (${escapeHtml(b.ownerRole)})` : ''}</span>
              <span style="color:${b.done ? 'var(--emerald)' : 'var(--copper)'};">${b.done ? 'DONE ✓' : 'UPCOMING'}</span>
            </div>`).join('')
        : `<div class="tv-row"><span>Add timed Run-of-Show blocks on your active event to project here</span><span>Schedule</span></div>`;
    } else if (gymTvMode === 'LOST_FOUND') {
      const openLf = (appState.lostAndFoundItems || []).filter((x) => !x.isClaimed);
      const lntSum = V700.summarizeWebLntCheckouts(appState.lntCheckouts || [], appState.publicEventBoard?.focusedActivityId || '');
      tvTitle = `🧳 Zero-PII Lost & Found (#LF-XX) • Leave-No-Trace Check-Out`;
      const lfRows = openLf.length
        ? openLf.slice(0, 6).map((lf) => `
            <div class="tv-row">
              <span><strong>#${escapeHtml(lf.itemCode)}</strong> — ${escapeHtml(lf.description)} <em>(Found @ ${escapeHtml(lf.foundAtZone || 'Field')})</em></span>
              <span style="color:var(--copper);">Pickup: ${escapeHtml(lf.pickupLocation || 'HQ Canopy')}</span>
            </div>`).join('')
        : `<div class="tv-row"><span>🎉 Zero Unclaimed Lost &amp; Found Items at HQ Canopy!</span><span style="color:var(--emerald);">All Clear ✓</span></div>`;
      const lntBanner = `<div class="tv-row"><span>🌲 Leave-No-Trace Site Check-Out &amp; Closing Patch Handoff</span><span style="color:var(--emerald);">${lntSum.patchesReleasedCount}/${lntSum.totalUnits} Units Released • ${V700.formatWebParkingShortBadge(appState.parkingTraffic?.status)}</span></div>`;
      rowsHtml = lntBanner + lfRows;
    } else if (gymTvMode === 'AWARDS_REVEAL') {
      const showDeck = V700.buildWebClosingAwardsEmceeScript(appState, window.__fahHqBallotServerTallies || null);
      const stepIdx = Math.max(0, Math.min(showDeck.slides.length - 1, Number(appState.trackTimerAndBallot?.awardsRevealStep) || 0));
      const activeSlide = showDeck.slides[stepIdx];
      tvTitle = `🏆 Closing Ceremony Award Reveal • ${escapeHtml(activeSlide.badge)}`;
      rowsHtml = `
        <div class="tv-row" style="border:3px solid var(--copper);padding:24px;display:grid;gap:12px;">
          <div style="font-size:30px;font-weight:900;color:var(--emerald);">${escapeHtml(activeSlide.headline)}</div>
          ${activeSlide.rows.map((r) => `<div style="font-size:21px;font-weight:700;">${escapeHtml(r)}</div>`).join('')}
        </div>
        <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:12px;">
          <button type="button" id="tvAwardsPrevBtn" ${stepIdx === 0 ? 'disabled' : ''}>◀ Previous Reveal</button>
          <button type="button" class="primary" id="tvAwardsNextBtn" ${stepIdx >= showDeck.slides.length - 1 ? 'disabled' : ''}>🥁 Reveal Next Podium Award ▶</button>
          <button type="button" class="emerald" id="tvAwardsSpeakSlideBtn">🔊 Speak Podium Callout</button>
        </div>
      `;
    } else if (heats.length > 0 || (appState.derbyPitQueue || []).length > 0) {
      tvTitle = 'District Pinewood Derby Race & Pit-Repair Board';
      const activePitCars = (appState.derbyPitQueue || []).filter((p) => p.status !== 'PASSED_INSPECTION');
      const pitBanner = activePitCars.length
        ? `<div class="tv-row" style="border:2px solid #f59e0b;"><span>🔧 PIT &amp; RE-WEIGH QUEUE (CAR # ONLY)</span><span style="color:#fbbf24;">${activePitCars.map((p) => `#${escapeHtml(p.carNumber)} (${p.status === 'READY_FOR_REWEIGH' ? '⚖️ RE-WEIGH NOW' : '🔧 IN PIT'})`).join(' • ')}</span></div>`
        : '';
      const trackBanner = heats.length
        ? (onTrackHeat
          ? `<div class="tv-row" style="border:2px solid var(--copper);"><span>🏁 ON TRACK — HEAT #${onTrackHeat.heatNumber}</span><span style="color:var(--copper);">${onTrackHeat.lanes.map((l) => `L${l.laneNumber}: #${escapeHtml(l.carNumber)}`).join(' • ')}</span></div>`
          : `<div class="tv-row"><span>🏁 ALL ${heats.length} PERFECT-N HEATS COMPLETE!</span><span style="color:var(--emerald);">FINAL STANDINGS</span></div>`)
        : '';
      const deckBanner = onDeckHeat
        ? `<div class="tv-row"><span>⏭ ON DECK — HEAT #${onDeckHeat.heatNumber}</span><span class="muted">${onDeckHeat.lanes.map((l) => `L${l.laneNumber}: #${escapeHtml(l.carNumber)}`).join(' • ')}</span></div>`
        : '';
      const leaderRows = derbyStandings.slice(0, 8).map((c, i) => `
        <div class="tv-row">
          <span>#${i + 1} Car #${escapeHtml(c.carNumber)} (${escapeHtml(c.unitLabel)} • ${escapeHtml(c.rankLabel)})</span>
          <span style="color:var(--emerald);">${c.points} pts${c.averageSec > 0 ? ` • ${c.averageSec.toFixed(3)}s` : ''}</span>
        </div>`).join('');
      rowsHtml = pitBanner + trackBanner + deckBanner + leaderRows;
    } else {
      tvTitle = 'District Pinewood Derby Rank Schedule';
      rowsHtml = (appState.derbyAndCheckIn?.rankHeats || []).map((h) => `
        <div class="tv-row">
          <span>${escapeHtml(h.rankLabel)} (${escapeHtml(h.timeLabel)})</span>
          <span style="color:${h.status === 'ON_TRACK' ? 'var(--copper)' : h.status === 'DONE' ? 'var(--emerald)' : 'var(--muted)'};">${escapeHtml(h.status)}</span>
        </div>`).join('');
    }

    const tvModes = ['FIRST_AID', 'DERBY', 'AWARDS_REVEAL', 'ROTATION', 'RUN_OF_SHOW', 'LOST_FOUND', 'KLONDIKE', 'ORIENTEERING', 'SPRING', 'CUSTOM_COMP', 'ROUNDTABLE'];
    const autoOn = Boolean(appState.gymTvSignage?.autoCycleEnabled);
    const periodBellLabel = gymTvPeriodTimerRunning
      ? `⏱️ P${appState.rotationConfig?.activePeriodNumber || 1} ${V700.formatWebDurationMmSs(gymTvPeriodRemSec)}`
      : `▶ Start P${appState.rotationConfig?.activePeriodNumber || 1} Bell (${appState.rotationConfig?.blockMinutes || 25}m)`;

    canvas.innerHTML = `
      <div class="tv-board" style="margin-top:20px;">
        <div class="row-between" style="flex-wrap:wrap;gap:12px;">
          <div>
            <div class="eyebrow">LIVE STADIUM / GYM-TV DISPLAY • FRONTIER DISTRICT • ${escapeHtml(V700.formatWebParkingShortBadge(appState.parkingTraffic?.status))}${room.roomCode && gymTvMode === 'FIRST_AID' ? ` • ROOM ${escapeHtml(room.roomCode)}` : ''}</div>
            <h2 style="font-size:32px;margin:4px 0;">${tvTitle}</h2>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" id="tvToggleCarouselBtn" class="${autoOn ? 'emerald' : ''}">${autoOn ? `⏸ Auto-Carousel (${gymTvCarouselCountdown}s)` : '▶ Auto-Cycle 20s'}</button>
            <button type="button" id="tvTogglePeriodTimerBtn">${escapeHtml(periodBellLabel)}</button>
            <button type="button" id="tvTwoMinWarnBtn">⚠️ 2m Warn</button>
            <button type="button" id="tvRingPeriodBellBtn">🔔 Bell → Next Period</button>
            ${gymTvMode === 'CUSTOM_COMP' && customComps.length > 1 ? `<button type="button" id="tvNextCustomCompBtn">Switch Scorecard (${(gymTvCustomCompIdx % customComps.length) + 1}/${customComps.length})</button>` : ''}
            <button type="button" id="tvAwardsQuickBtn" class="${gymTvMode === 'AWARDS_REVEAL' ? 'emerald' : ''}">🏆 Awards Reveal</button>
            <button type="button" id="tvRoundtableQuickBtn" class="${gymTvMode === 'ROUNDTABLE' ? 'emerald' : ''}">📽️ RT Slide</button>
            <button type="button" id="tvSwitchModeBtn" class="primary">Next Board (${gymTvMode}) ↻</button>
            <button type="button" id="tvExitBtn">Exit Gym-TV</button>
          </div>
        </div>
        ${rowsHtml}
      </div>
    `;
    const prevAwBtn = document.getElementById('tvAwardsPrevBtn');
    if (prevAwBtn) {
      prevAwBtn.onclick = () => {
        appState.trackTimerAndBallot = {
          ...(appState.trackTimerAndBallot || V700.buildDefaultWebTrackTimerAndBallot()),
          awardsRevealStep: Math.max(0, (Number(appState.trackTimerAndBallot?.awardsRevealStep) || 0) - 1),
        };
        render();
      };
    }
    const nextAwBtn = document.getElementById('tvAwardsNextBtn');
    if (nextAwBtn) {
      nextAwBtn.onclick = () => {
        V700.ringWebPeriodBellChime();
        appState.trackTimerAndBallot = {
          ...(appState.trackTimerAndBallot || V700.buildDefaultWebTrackTimerAndBallot()),
          awardsRevealStep: Math.min(3, (Number(appState.trackTimerAndBallot?.awardsRevealStep) || 0) + 1),
        };
        render();
      };
    }
    const spkAwBtn = document.getElementById('tvAwardsSpeakSlideBtn');
    if (spkAwBtn) {
      spkAwBtn.onclick = () => {
        const showDeck = V700.buildWebClosingAwardsEmceeScript(appState, window.__fahHqBallotServerTallies || null);
        const idx = Math.max(0, Math.min(showDeck.slides.length - 1, Number(appState.trackTimerAndBallot?.awardsRevealStep) || 0));
        const sl = showDeck.slides[idx];
        V700.speakWebPeriodCallout(`${sl.headline}. ${sl.rows.join('. ')}`);
      };
    }
    document.getElementById('tvAwardsQuickBtn').onclick = () => {
      gymTvMode = 'AWARDS_REVEAL';
      render();
    };
    const nextCompBtn = document.getElementById('tvNextCustomCompBtn');
    if (nextCompBtn) {
      nextCompBtn.onclick = () => {
        gymTvCustomCompIdx = (gymTvCustomCompIdx + 1) % Math.max(1, customComps.length);
        render();
      };
    }
    document.getElementById('tvToggleCarouselBtn').onclick = () => {
      appState.gymTvSignage = appState.gymTvSignage || { autoCycleEnabled: false, intervalSec: 20, bellChimeEnabled: true, spokenAnnouncerEnabled: true };
      appState.gymTvSignage.autoCycleEnabled = !appState.gymTvSignage.autoCycleEnabled;
      gymTvCarouselCountdown = Number(appState.gymTvSignage.intervalSec) || 20;
      render();
    };
    document.getElementById('tvTogglePeriodTimerBtn').onclick = () => {
      if (gymTvPeriodTimerRunning) {
        gymTvPeriodTimerRunning = false;
      } else {
        if (gymTvPeriodRemSec <= 0) {
          gymTvPeriodRemSec = (Number(appState.rotationConfig?.blockMinutes) || 25) * 60;
        }
        gymTvAnnouncedTwoMinForPeriod = 0;
        gymTvPeriodTimerRunning = true;
      }
      render();
    };
    document.getElementById('tvTwoMinWarnBtn').onclick = () => {
      const pNum = Number(appState.rotationConfig?.activePeriodNumber) || 1;
      const rotSlots = generateStationRotationGrid(appState.rotationConfig);
      const curSlot = rotSlots.find((s) => s.periodNumber === pNum);
      if (appState.gymTvSignage?.bellChimeEnabled !== false) V700.ringWebPeriodBellChime();
      if (appState.gymTvSignage?.spokenAnnouncerEnabled !== false) {
        V700.speakWebPeriodCallout(V700.buildWebPeriodTwoMinWarningSpeech(pNum, curSlot?.endClock || ''));
      }
    };
    document.getElementById('tvRingPeriodBellBtn').onclick = () => {
      const totalP = Math.max(1, Number(appState.rotationConfig?.totalPeriods) || 6);
      const nextP = ((Number(appState.rotationConfig?.activePeriodNumber) || 1) % totalP) + 1;
      appState.rotationConfig = { ...(appState.rotationConfig || {}), activePeriodNumber: nextP };
      gymTvPeriodRemSec = (Number(appState.rotationConfig?.blockMinutes) || 25) * 60;
      gymTvAnnouncedTwoMinForPeriod = 0;
      const rotSlots = generateStationRotationGrid(appState.rotationConfig);
      const nextSlot = rotSlots.find((s) => s.periodNumber === nextP);
      const assignSummary = (nextSlot?.assignments || []).slice(0, 4).map((a) => `${a.group} to ${a.station}`).join(', ');
      if (appState.gymTvSignage?.bellChimeEnabled !== false) V700.ringWebPeriodBellChime();
      if (appState.gymTvSignage?.spokenAnnouncerEnabled !== false) {
        V700.speakWebPeriodCallout(V700.buildWebPeriodTransitionSpeech(nextP, nextSlot?.startClock || '', assignSummary));
      }
      if (auth?.currentUser) {
        ensureSignedInAndSave((st) => {
          st.rotationConfig = { ...(st.rotationConfig || {}), activePeriodNumber: nextP };
        });
      } else {
        render();
      }
    };
    document.getElementById('tvRoundtableQuickBtn').onclick = () => {
      gymTvMode = 'ROUNDTABLE';
      render();
    };
    document.getElementById('tvSwitchModeBtn').onclick = () => {
      gymTvMode = tvModes[(tvModes.indexOf(gymTvMode) + 1) % tvModes.length];
      gymTvCarouselCountdown = Number(appState.gymTvSignage?.intervalSec) || 20;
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

  const photosEnabled = appState.showCleanEventPhotos !== false;
  document.body.classList.toggle('compact-no-photos', !photosEnabled);
  const togglePhotosBtn = document.getElementById('toggleCleanPhotosBtn');
  if (togglePhotosBtn) {
    togglePhotosBtn.textContent = photosEnabled ? '🖼️ Photos' : '📋 Compact';
  }
  const heroImg = document.getElementById('heroSeasonalPhoto');
  if (heroImg) {
    const targetSrc = V700.resolveWebSeasonalBanner(activeTab);
    if (heroImg.getAttribute('src') !== targetSrc) {
      heroImg.setAttribute('src', targetSrc);
    }
  }

  const cubActs = yrActs.filter((a) => a.track === 'CUB_SCOUTS');
  const bsaActs = yrActs.filter((a) => a.track === 'SCOUTS_BSA');
  const dayCampActs = yrActs.filter((a) => a.track === 'DAY_CAMP');
  const packsOnly = (appState.frontierUnits || []).filter((u) => String(u.unitType || '').toUpperCase() === 'PACK' || /^pack/i.test(u.unitLabel || ''));
  const troopsOnly = (appState.frontierUnits || []).filter((u) => String(u.unitType || '').toUpperCase() === 'TROOP' || /^troop/i.test(u.unitLabel || ''));
  const contacts = mergeLeadershipContacts(appState.leadershipContacts);
  const frontierCommitteeContacts = contacts.filter((c) => /Frontier/i.test(c.relationship || ''));
  const beaverCouncilContacts = contacts.filter((c) => /Beaver|Council/i.test(c.relationship || '') || String(c.phone || '').includes('926-3406'));
  const rt = computeSecondWednesdaySchedule();
  const dc = appState.derbyAndCheckIn || {};
  const weatherHold = formatActiveWeatherHoldBanner(dc.lastWeatherHoldEpochMs);
  const activeDispatches = (appState.tacticalDispatches || []).filter((d) => !d.resolved);
  const baseOrigin = window.location.origin;

  const activeStage = activeStageByOrg[activeTab] || 'PLAN';
  const accordionGroupName = `stage-accordion-${activeTab}-${activeStage}`;

  const drawerHtml = (drawerId, titleHtml, badgeHtml, bodyHtml) => `
    <details class="org-drawer" name="${escapeHtml(accordionGroupName)}" data-drawer-id="${escapeHtml(drawerId)}" ${openDrawers.has(drawerId) ? 'open' : ''}>
      <summary>
        <span>${titleHtml}</span>
        <span class="drawer-chevron">${badgeHtml || ''}<span>▾</span></span>
      </summary>
      <div class="org-drawer-body">${bodyHtml}</div>
    </details>
  `;

  const renderLifecycleStageBarHtml = () => `
    <div class="lifecycle-bar no-print" role="tablist" aria-label="Event lifecycle stages">
      ${LIFECYCLE_STAGES.map(([stageKey, stageLabel]) => `
        <button type="button" role="tab" aria-selected="${activeStage === stageKey ? 'true' : 'false'}" class="lifecycle-stage-btn ${activeStage === stageKey ? 'active' : ''}" data-lifecycle-stage="${escapeHtml(stageKey)}">
          <span>${escapeHtml(stageLabel)}</span>
        </button>
      `).join('')}
    </div>
  `;

  const cycleSwitcherHtml = () => `
    <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
      <button type="button" class="emerald" data-open-gcal-sync="1">📅 Sync Calendar</button>
      <button type="button" class="primary" data-open-add-event="1">+ Add Event</button>
      ${appState.activities.some((x) => x.cycleYear === yr - 1) || yr > 2026 ? `<button type="button" id="prevYrBtn">← ${yr - 1}</button>` : ''}
      <button type="button" id="planNextYrBtn">${yr + 1} →</button>
      ${(appState.activities || []).length > 0 ? `<button type="button" data-open-clear-events="1">🗑 Clear All</button>` : ''}
    </div>
  `;

  const renderNwsWeatherDrawerHtml = (trackKey, drawerId, scopedActsList = []) => {
    const selKey = `__fahNwsAct_${trackKey}`;
    const chosenId = window[selKey] && scopedActsList.some((a) => a.id === window[selKey])
      ? window[selKey]
      : (scopedActsList[0]?.id || '');
    const focusAct = scopedActsList.find((a) => a.id === chosenId) || scopedActsList[0] || null;
    const loc = V700.resolveWebEventVenueLocation(focusAct, appState.venueDirectory || DEFAULT_VENUES);
    const cached = V700.getCachedWebNwsVenueWeather(loc.lat, loc.lon, loc.shortName);
    const pillCls = cached
      ? (cached.severity === 'HOLD_RECOMMENDED' ? 'urgent' : cached.severity === 'CAUTION' ? 'warn' : 'good')
      : '';
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div>
          <div class="eyebrow">Live NWS (api.weather.gov) GTSS Venue Weather Radar</div>
          <strong>📍 ${focusAct ? `${escapeHtml(focusAct.title)} • ` : ''}${escapeHtml(loc.shortName)}</strong>
          <span class="muted" style="margin-left:8px;font-family:monospace;">(${loc.lat.toFixed(4)}, ${loc.lon.toFixed(4)})</span>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          ${scopedActsList.length > 1 ? `
            <select data-nws-act-sel="${escapeHtml(trackKey)}" style="max-width:210px;">
              ${scopedActsList.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === focusAct?.id ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}
            </select>
          ` : ''}
          <button type="button" data-fetch-nws="${escapeHtml(trackKey)}" data-nws-lat="${loc.lat}" data-nws-lon="${loc.lon}" data-nws-label="${escapeHtml(loc.shortName)}">↻ ${cached ? 'Refresh NWS' : 'Load Live NWS Forecast'}</button>
          <button type="button" class="${cached?.recommendThirtyMinHold ? 'primary' : ''}" data-start-gtss-hold="1">⚡ Start 30m Weather Hold</button>
        </div>
      </div>
      ${cached ? `
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:4px;">
          <span class="pill ${pillCls}">${cached.temperatureF}°F • ${escapeHtml(cached.shortForecast)}</span>
          <span class="pill">${cached.temperatureF <= 50 ? `Wind Chill ${cached.windChillF}°F` : cached.temperatureF >= 80 ? `Heat Index ${cached.heatIndexF}°F` : `RH ${cached.relativeHumidityPct}%`}</span>
          <span class="pill">Wind ${escapeHtml(cached.windLabel)}</span>
          ${cached.precipChancePct > 0 ? `<span class="pill warn">Precip ${cached.precipChancePct}%</span>` : ''}
          ${cached.activeAlert ? `<span class="pill urgent">🚨 ${escapeHtml(cached.activeAlert)}</span>` : ''}
        </div>
        <div class="muted">${escapeHtml(cached.gtssGuidance)}</div>
      ` : `<div class="muted">Click <strong>Load Live NWS Forecast</strong> to check real hourly temperature, wind-chill, heat-index &amp; active severe-weather alerts for this venue's GPS coordinates.</div>`}
    `;
    const badge = cached
      ? `<span class="pill ${pillCls}">${cached.temperatureF}°F • ${escapeHtml(cached.shortForecast)}</span>`
      : `<span class="pill">${escapeHtml(loc.shortName)}</span>`;
    return drawerHtml(drawerId, '🌤️ Live NWS Venue Weather &amp; GTSS Radar', badge, body);
  };

  const renderEmptyEventsCardHtml = (orgLabel) => `
    <div class="card">
      <div class="eyebrow">User-Only Events • Zero Pre-Filled Dummy Data</div>
      <h3>No ${escapeHtml(orgLabel)} events for ${yr} yet</h3>
      <div class="muted">Moving forward, Frontier Activities Hub only shows events that you personally enter or sync in from your Google Calendar.</div>
      <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:4px;">
        <button type="button" class="emerald" data-open-gcal-sync="1">📅 Sync from Google Calendar</button>
        <button type="button" class="primary" data-open-add-event="1">+ Add Event Manually</button>
      </div>
    </div>
  `;

  const renderActivityCardHtml = (a) => {
    const pillCls = a.dateLockStatus === 'COUNCIL_LOCKED' ? 'good' : a.dateLockStatus === 'PROPOSED_TO_COUNCIL' ? 'warn' : a.track === 'DAY_CAMP' ? '' : 'urgent';
    const regUnits = Object.values(a.unitParticipation || {}).filter((v) => v === 'REGISTERED' || v === 'CHECKED_IN').length;
    const tasksDone = (a.checklist || []).filter((c) => c.done).length;
    const tasksTotal = (a.checklist || []).length;
    const ros = Array.isArray(a.runOfShow) ? a.runOfShow : [];
    const rosDone = ros.filter((r) => r.done).length;

    const simState = (window.__fahSimState && window.__fahSimState[a.id]) || {};
    const simYouth = simState.youth ?? Math.min(250, Math.max(20, Number(a.expectedYouthForBudget) || 40));
    const simRainPct = simState.rainPct ?? 70;
    const defaultSim = V700.simulateWebWhatIfTurnout({
      fixedCost: a.fixedCostEstimate,
      variablePerScout: a.perScoutVariableCost,
      simulatedYouth: simYouth,
      rainTurnoutPct: simRainPct,
      candidateFeePerYouth: simState.fee !== undefined ? simState.fee : (Number(a.feePerYouth) > 0 ? Number(a.feePerYouth) : null),
    });

    const coverUrl = V700.resolveWebActivityCoverUrl(a);
    const curCoverKey = a.coverPhotoKey || 'AUTO';

    return `
      <div class="card">
        ${coverUrl ? `<img class="clean-event-cover no-print" src="${escapeHtml(coverUrl)}" alt="${escapeHtml(a.title)} cover photo" loading="lazy" decoding="async" />` : ''}
        <div class="row-between">
          <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
            <span class="pill">${escapeHtml(a.seasonLabel)} • ${yr}</span>
            ${a.googleCalendarEventId || a.webGoogleCalendarEventId ? `<span class="pill good">📅 Google Cal Linked</span>` : ''}
            ${tasksTotal > 0 ? `<span class="pill">${tasksDone}/${tasksTotal} Tasks${ros.length ? ` • ${rosDone}/${ros.length} ROS` : ''}</span>` : ''}
            ${Number(a.feePerYouth) > 0 ? `<span class="pill good">$${Number(a.feePerYouth).toFixed(2)}/Scout</span>` : ''}
          </div>
          <button type="button" class="pill ${pillCls}" data-cycle-lock="${escapeHtml(a.id)}">${escapeHtml(a.dateLockStatus)} ↻</button>
        </div>
        <h3>${escapeHtml(a.title)}</h3>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
          <label class="muted">Target Date
            <input type="date" value="${escapeHtml(a.targetDate)}" data-date-act="${escapeHtml(a.id)}" />
          </label>
          <label class="muted">Venue
            <input type="text" value="${escapeHtml(a.venue)}" placeholder="HMSR / Oley / Gym" data-venue-act="${escapeHtml(a.id)}" />
          </label>
        </div>
        <div class="row-between no-print" style="gap:8px;">
          <label class="muted" style="flex:1;min-width:170px;">Cover Photo
            <select data-cover-preset-act="${escapeHtml(a.id)}">
              ${V700.WEB_COVER_PHOTO_PRESETS.map((p) => `<option value="${escapeHtml(p.key)}" ${curCoverKey === p.key ? 'selected' : ''}>${escapeHtml(p.label)}</option>`).join('')}
              ${curCoverKey === 'CUSTOM' ? `<option value="CUSTOM" selected>Custom Photo (EXIF-Clean)</option>` : ''}
            </select>
          </label>
          <div style="display:flex;gap:6px;flex-wrap:wrap;align-self:flex-end;">
            <button type="button" data-upload-cover-act="${escapeHtml(a.id)}" title="Upload custom cover photo (auto-strips EXIF &amp; GPS)">📷 Custom Photo</button>
            <button type="button" data-open-rata-modal="${escapeHtml(a.track)}">🏹 RATA Range</button>
          </div>
        </div>
        <label class="muted">AAR: What to Improve Next Year (rolls into ${yr + 1})
          <input type="text" value="${escapeHtml(a.aarFix || '')}" placeholder="e.g. Order 25 extra patches; add 2nd check-in lane" data-aar-act="${escapeHtml(a.id)}" />
        </label>
        <div class="muted">
          Registered Units: <strong>${regUnits}</strong> • Youth: <strong>${a.checkedInYouth || 0}</strong> • Adults: <strong>${a.checkedInAdults || 0}</strong>
          ${a.budgetNotes ? `<br/>Notes: ${escapeHtml(a.budgetNotes)}` : ''}
        </div>

        <details class="subtile" ${openDrawers.has(`sim-${a.id}`) ? 'open' : ''} data-drawer-id="sim-${escapeHtml(a.id)}">
          <summary style="cursor:pointer;font-weight:700;">🎛️ Break-Even &amp; "What-If" Rain-Turnout Simulator${ros.length ? ` + Run-of-Show (${rosDone}/${ros.length})` : ''}</summary>
          <div style="display:grid;gap:8px;margin-top:8px;">
            <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:8px;">
              <label class="muted">Fixed Costs ($)
                <input type="number" min="0" step="1" value="${Number(a.fixedCostEstimate) || 0}" data-fixed-act="${escapeHtml(a.id)}" />
              </label>
              <label class="muted">Per-Scout Cost ($)
                <input type="number" min="0" step="0.5" value="${Number(a.perScoutVariableCost) || 0}" data-var-act="${escapeHtml(a.id)}" />
              </label>
              <label class="muted">Registration URL
                <input type="url" value="${escapeHtml(a.registrationUrl || '')}" placeholder="https://..." data-regurl-act="${escapeHtml(a.id)}" />
              </label>
            </div>
            <label class="muted">Expected Youth Turnout: <strong>${defaultSim.simulatedYouth} Scouts</strong>
              <input type="range" min="20" max="250" step="1" value="${defaultSim.simulatedYouth}" data-sim-youth="${escapeHtml(a.id)}" />
            </label>
            <label class="muted">Rain / Weather Turnout Stress Test: <strong>${defaultSim.rainTurnoutPct}% (${defaultSim.rainYouth} Scouts)</strong>
              <input type="range" min="50" max="100" step="5" value="${defaultSim.rainTurnoutPct}" data-sim-rain="${escapeHtml(a.id)}" />
            </label>
            <label class="muted">Candidate Fee per Scout: <strong>$${defaultSim.candidateFeePerYouth.toFixed(2)}</strong> (Exact Break-Even: $${defaultSim.exactBreakEvenAtSimulated.toFixed(2)} • Rain-Safe: $${defaultSim.rainSafeRecommendedFee.toFixed(2)})
              <input type="range" min="0" max="65" step="1" value="${Math.round(defaultSim.candidateFeePerYouth)}" data-sim-fee="${escapeHtml(a.id)}" />
            </label>
            <div class="muted" style="font-family:monospace;">
              • Clear-Day (${defaultSim.simulatedYouth} Scouts): <strong style="color:${defaultSim.netAtSimulated >= 0 ? 'var(--emerald)' : '#f87171'};">${defaultSim.netAtSimulated >= 0 ? '+' : '-'}$${Math.abs(defaultSim.netAtSimulated).toFixed(2)}</strong>
              • Rain-Day (${defaultSim.rainYouth} Scouts): <strong style="color:${defaultSim.netAtRain >= 0 ? 'var(--emerald)' : '#f87171'};">${defaultSim.netAtRain >= 0 ? '+' : '-'}$${Math.abs(defaultSim.netAtRain).toFixed(2)}</strong>
              ${defaultSim.minYouthToBreakEvenAtFee ? ` • Min Break-Even: ${defaultSim.minYouthToBreakEvenAtFee} Scouts` : ''}
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              <button type="button" class="primary" data-lock-sim-fee="${escapeHtml(a.id)}" data-fee-val="${defaultSim.candidateFeePerYouth}" data-youth-val="${defaultSim.simulatedYouth}">Lock $${defaultSim.candidateFeePerYouth.toFixed(0)} Fee &amp; ${defaultSim.simulatedYouth} Basis</button>
              <button type="button" class="emerald" data-lock-sim-fee="${escapeHtml(a.id)}" data-fee-val="${defaultSim.rainSafeRecommendedFee}" data-youth-val="${defaultSim.simulatedYouth}">Apply Rain-Safe ($${defaultSim.rainSafeRecommendedFee.toFixed(0)})</button>
            </div>
            ${ros.length ? `
              <div style="border-top:1px solid rgba(255,255,255,0.08);padding-top:8px;display:grid;gap:4px;">
                <strong>📋 Run-of-Show Checkoff (Synced w/ Pixel Watch 4)</strong>
                <div style="display:flex;gap:6px;flex-wrap:wrap;">
                  ${ros.map((r) => `<button type="button" class="pill ${r.done ? 'good' : ''}" data-toggle-ros="${escapeHtml(r.id)}" data-ros-act="${escapeHtml(a.id)}">${r.done ? '✓' : '○'} ${escapeHtml(r.timeLabel)} ${escapeHtml(r.title)}</button>`).join('')}
                </div>
              </div>
            ` : ''}
          </div>
        </details>

        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
          <select data-tpl-sel="${escapeHtml(a.id)}" style="max-width:205px;">
            <option value="">⚡ Load Playbook Template...</option>
            ${V700.PLAYBOOK_TEMPLATES.map((t) => `<option value="${escapeHtml(t.key)}">${escapeHtml(t.label)}</option>`).join('')}
          </select>
          <button type="button" data-apply-tpl="${escapeHtml(a.id)}">Load</button>
          <button type="button" class="emerald" data-push-gcal="${escapeHtml(a.id)}">📅 ${a.webGoogleCalendarEventId ? 'Update Google Cal' : 'Push to Google Cal'}</button>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <button type="button" data-flyer-act="${escapeHtml(a.id)}">Print 1-Page Flyer</button>
          <button type="button" data-carry-act="${escapeHtml(a.id)}">Carry AAR → ${yr + 1}</button>
          <button type="button" data-del-act="${escapeHtml(a.id)}" title="Delete this event">🗑 Delete</button>
        </div>
      </div>
    `;
  };

  const renderUnitRosterCardHtml = (unitType, unitsList, scopedActs, cardTitle, placeholderLabel) => {
    const focusActId = window[`__fahUnitFocus_${unitType}`] && scopedActs.some((x) => x.id === window[`__fahUnitFocus_${unitType}`])
      ? window[`__fahUnitFocus_${unitType}`]
      : (scopedActs[0]?.id || '');
    const focusAct = scopedActs.find((x) => x.id === focusActId) || scopedActs[0] || null;
    return `
      <div class="card">
        <div class="row-between">
          <div>
            <h3>${escapeHtml(cardTitle)} (${unitsList.length})</h3>
            <div class="muted">${unitsList.length ? 'Click any unit chip to cycle status (Not Contacted → Invited → Committed → Registered → Checked In).' : 'Add your Frontier units below or import a Council Registration CSV.'}</div>
          </div>
          ${scopedActs.length > 1 ? `
            <select data-unit-focus-select="${escapeHtml(unitType)}" style="max-width:230px;">
              ${scopedActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === focusAct?.id ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}
            </select>
          ` : ''}
        </div>
        <div class="unit-chip-row">
          ${unitsList.map((u) => {
            const stg = (focusAct?.unitParticipation || {})[u.id] || 'NOT_CONTACTED';
            const cls = stg === 'CHECKED_IN' || stg === 'REGISTERED' ? 'good' : stg === 'COMMITTED' || stg === 'INVITED' ? 'warn' : '';
            return `<button type="button" class="pill ${cls}" data-cycle-unit="${escapeHtml(u.id)}" data-cycle-unit-act="${escapeHtml(focusAct?.id || '')}">${escapeHtml(u.unitLabel)} • ${escapeHtml(stg)} ↻</button>`;
          }).join('')}
        </div>
        <div style="display:grid;grid-template-columns:1fr auto;gap:8px;">
          <input id="newUnitInput_${escapeHtml(unitType)}" placeholder="${escapeHtml(placeholderLabel)}" />
          <button type="button" data-add-unit-type="${escapeHtml(unitType)}">+ Add</button>
        </div>
      </div>
    `;
  };

  const renderRotationBodyHtml = () => {
    const rotSlots = generateStationRotationGrid(appState.rotationConfig);
    const activePeriodNum = appState.rotationConfig?.activePeriodNumber || 1;
    return `
      <div class="row-between">
        <div class="muted">Zero-collision cyclic schedule (${appState.rotationConfig?.blockMinutes || 25}m station + ${appState.rotationConfig?.passingMinutes ?? 5}m transition).</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" id="paRotationBtn">🔊 PA Bell Callout</button>
          <button type="button" id="nextPeriodBtn">Next Period →</button>
          <button type="button" onclick="window.print()">Print Matrix</button>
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
    `;
  };

  const renderCustomCompDrawerHtml = (trackKey, drawerId) => {
    const trackComps = customComps.filter((c) => c.track === trackKey);
    const body = `
      <div class="row-between">
        <div class="muted">Build your own rubric (1–6 criteria, e.g. Cooking Cook-Off, Campsite Gateway, Lego Derby, Orienteering). Zero Youth PII • Offline Judge QR merge • Projects full-screen in <strong>Gym-TV Mode 5</strong>!</div>
        <button type="button" class="emerald" data-open-gymtv-comp="1">📺 Open Gym-TV Mode 5</button>
      </div>
      <div class="subtile">
        <strong>+ Create Custom Competition Scorecard</strong>
        <div style="display:grid;grid-template-columns:1.2fr 1.6fr auto;gap:8px;margin-top:6px;">
          <input id="newCcTitle_${escapeHtml(trackKey)}" placeholder="Competition Title (e.g. Cast-Iron Cook-Off)" />
          <input id="newCcCriteria_${escapeHtml(trackKey)}" value="Skill & Execution:40, Teamwork & Spirit:30, Safety & Readiness:30" placeholder="Criterion:Max, Criterion:Max" />
          <button type="button" class="primary" data-create-cc="${escapeHtml(trackKey)}">+ Create</button>
        </div>
      </div>
      ${trackComps.length === 0 ? `<div class="muted">No custom competition scorecards created in this section yet — add one above when needed.</div>` : trackComps.map((comp) => {
        const compStandings = V700.computeWebCustomCompStandings(comp);
        const maxPts = (comp.criteria || []).reduce((s, c) => s + Math.max(1, Number(c.maxPoints) || 25), 0);
        return `
          <div class="subtile" style="border:1px solid var(--border);display:grid;gap:8px;">
            <div class="row-between">
              <div>
                <strong>🏆 ${escapeHtml(comp.title)}</strong>
                <div class="muted">Max ${maxPts} pts • ${(comp.entries || []).length} Scored Team(s) • ID: <code>${escapeHtml(comp.id)}</code></div>
              </div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;">
                <button type="button" onclick="window.print()">Print Awards Sheet</button>
                <button type="button" data-del-cc="${escapeHtml(comp.id)}">🗑 Delete</button>
              </div>
            </div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
              <input id="ccUnit_${escapeHtml(comp.id)}" placeholder="Pack / Troop # (Zero PII)" />
              <input id="ccTeam_${escapeHtml(comp.id)}" placeholder="Patrol / Den / Entry # (Zero PII)" />
            </div>
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:8px;">
              ${(comp.criteria || []).map((c) => `
                <label class="muted" style="font-size:12px;">${escapeHtml(c.label)} /${c.maxPoints}
                  <input type="number" min="0" max="${c.maxPoints}" value="${Math.round(c.maxPoints * 0.85)}" data-cc-score="${escapeHtml(comp.id)}" data-cc-crit="${escapeHtml(c.id)}" />
                </label>
              `).join('')}
            </div>
            <div class="row-between" style="flex-wrap:wrap;gap:8px;">
              <button type="button" class="primary" data-save-cc-entry="${escapeHtml(comp.id)}">+ Record Team Score</button>
              <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                <input id="ccQrInput_${escapeHtml(comp.id)}" placeholder="Paste Judge QR string (FAH1|CCOMP|...)" style="min-width:210px;" />
                <button type="button" data-merge-cc-qr="${escapeHtml(comp.id)}">Merge Judge QR</button>
              </div>
            </div>
            ${compStandings.length ? `
              <div style="display:grid;gap:6px;">
                ${compStandings.map((st) => {
                  const rawEntry = (comp.entries || []).find((e) => e.id === st.entryId);
                  const qrStr = rawEntry ? V700.encodeWebCustomCompQr(comp, rawEntry) : '';
                  return `
                    <div class="row-between" style="padding:6px 8px;border-radius:8px;background:rgba(255,255,255,0.03);">
                      <div>
                        <strong>#${st.rank} ${escapeHtml(st.unitLabel)} • ${escapeHtml(st.teamOrDenName)}</strong>
                        <div class="muted">${escapeHtml(st.breakdownSummary)}</div>
                      </div>
                      <div style="display:flex;gap:6px;align-items:center;">
                        <span class="pill good">${st.totalPoints}/${st.maxPossiblePoints} pts</span>
                        ${qrStr ? `<button type="button" data-copy-judge="${escapeHtml(qrStr)}">Copy QR Code</button>` : ''}
                      </div>
                    </div>
                  `;
                }).join('')}
              </div>
            ` : ''}
          </div>
        `;
      }).join('')}
    `;
    return drawerHtml(drawerId, '🏆 Custom Competition Scorecard Builder (+ Gym-TV Mode 5 &amp; Judge QR)', `<span class="pill good">${trackComps.length} Scorecard(s)</span>`, body);
  };

  const renderCommissaryDrawerHtml = (trackScope, drawerId, scopedActs) => {
    const pool = scopedActs.length ? scopedActs : yrActs;
    const selKey = `__fahW2Act_${trackScope}`;
    const chosenAct = pool.find((a) => a.id === window[selKey]) || pool[0] || null;
    if (!chosenAct) {
      return drawerHtml(
        drawerId,
        '🛒 Cracker-Barrel &amp; Commissary Shopping Scaler',
        `<span class="pill">Headcount Scaler</span>`,
        `<div class="muted">Create an event or sync from Google Calendar first to scale commissary shopping lists, water igloos &amp; allergy-safe packs.</div>`
      );
    }
    const commCfg = (window.__fahCommCfg && window.__fahCommCfg[trackScope]) || {};
    const mealProfile = commCfg.mealProfile || (trackScope === 'CUB_SCOUTS' ? 'CUB_DAY_HYDRATION' : 'CRACKER_BARREL');
    const youthBasis = commCfg.youthCount !== undefined
      ? commCfg.youthCount
      : ((Number(chosenAct.checkedInYouth) || 0) > 0 ? Number(chosenAct.checkedInYouth) : (Number(chosenAct.expectedYouthForBudget) || 40));
    const adultBasis = commCfg.adultCount !== undefined
      ? commCfg.adultCount
      : ((Number(chosenAct.checkedInAdults) || 0) > 0 ? Number(chosenAct.checkedInAdults) : 12);
    const nightsCount = commCfg.nightsCount || 2;
    const dietaryText = commCfg.dietaryText !== undefined ? commCfg.dietaryText : (chosenAct.budgetNotes || '');

    const commPlan = V700.computeWebCommissaryShoppingPlan({
      youthCount: youthBasis,
      adultCount: adultBasis,
      mealProfile,
      nightsCount,
      dietarySourceText: dietaryText,
    });

    const body = `
      ${pool.length > 1 ? `
        <div class="row-between">
          <span class="muted">Target Event:</span>
          <select data-w2-act-sel="${escapeHtml(trackScope)}" style="max-width:290px;">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === chosenAct.id ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'Date TBA')})</option>`).join('')}
          </select>
        </div>
      ` : ''}
      <div style="display:grid;grid-template-columns:1.3fr 0.6fr 0.6fr 0.55fr;gap:6px;">
        <select data-w2-comm-prof="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}">
          <option value="CRACKER_BARREL" ${mealProfile === 'CRACKER_BARREL' ? 'selected' : ''}>Cracker-Barrel</option>
          <option value="SATURDAY_TRAIL_LUNCH" ${mealProfile === 'SATURDAY_TRAIL_LUNCH' ? 'selected' : ''}>Event Trail Lunch</option>
          <option value="WEEKEND_CAMPOREE_STAFF" ${mealProfile === 'WEEKEND_CAMPOREE_STAFF' ? 'selected' : ''}>2-Night Camporee Staff</option>
          <option value="CUB_DAY_HYDRATION" ${mealProfile === 'CUB_DAY_HYDRATION' ? 'selected' : ''}>Cub Snacks &amp; Hydration</option>
        </select>
        <input data-w2-comm-y="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" type="number" min="0" value="${youthBasis}" title="Youth" />
        <input data-w2-comm-a="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" type="number" min="0" value="${adultBasis}" title="Adults" />
        <input data-w2-comm-n="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" type="number" min="1" max="5" value="${nightsCount}" title="Nights" />
      </div>
      <input data-w2-comm-diet="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" value="${escapeHtml(dietaryText)}" placeholder="Anonymous Allergy Counts (e.g. 3 Gluten, 2 Peanut, 2 Dairy, 4 Vegetarian)" />
      <div style="display:grid;gap:4px;">
        ${commPlan.items.map((it) => `
          <div style="padding:6px 8px;border-radius:8px;background:rgba(255,255,255,0.03);font-size:12.5px;">
            <div class="row-between"><strong>${escapeHtml(it.item)}</strong><span class="pill good">${escapeHtml(it.quantityLabel)}</span></div>
            ${it.allergyNote ? `<div style="color:var(--copper);font-size:11.5px;">⚠️ ${escapeHtml(it.allergyNote)}</div>` : ''}
          </div>
        `).join('')}
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" data-w2-copy-comm="${escapeHtml(trackScope)}" data-act-title="${escapeHtml(chosenAct.title)}">📋 Copy Shopping List</button>
        <button type="button" class="emerald" data-w2-proc-comm="${escapeHtml(trackScope)}" data-act-id="${escapeHtml(chosenAct.id)}">+ Add to Procurement</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🛒 Cracker-Barrel &amp; Commissary Shopping Scaler',
      `<span class="pill good">${commPlan.coolers48QtNeeded}× 48qt • ${commPlan.potableWaterGallons} gal Water</span>`,
      body
    );
  };

  const renderCertificatesDrawerHtml = (trackScope, drawerId, scopedActs) => {
    const pool = scopedActs.length ? scopedActs : yrActs;
    const selKey = `__fahW2Act_${trackScope}`;
    const chosenAct = pool.find((a) => a.id === window[selKey]) || pool[0] || null;
    if (!chosenAct) {
      return drawerHtml(
        drawerId,
        '🎖️ Closing-Flags Landscape Unit Certificates',
        `<span class="pill">Landscape PDF</span>`,
        `<div class="muted">Create an event or sync from Google Calendar first to print Closing-Flags unit participation and streamer certificates.</div>`
      );
    }
    const recipients = V700.resolveWebCertificateRecipients(appState, chosenAct);
    const certTier = window[`__fahCertTier_${trackScope}`] || 'PARTICIPATION';
    const certCit = window[`__fahCertCit_${trackScope}`] || '';

    const body = `
      ${pool.length > 1 ? `
        <div class="row-between">
          <span class="muted">Target Event:</span>
          <select data-w2-act-sel="${escapeHtml(trackScope)}" style="max-width:290px;">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === chosenAct.id ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'Date TBA')})</option>`).join('')}
          </select>
        </div>
      ` : ''}
      <div class="muted">Generates 1 crisp 11×8.5&quot; landscape certificate per checked-in Pack, Troop, or Patrol (Zero Youth PII) ready for on-site printing or Save-as-PDF.</div>
      <div style="display:grid;grid-template-columns:1.2fr 0.6fr 0.6fr auto;gap:6px;">
        <input data-w2-gate-unit="${escapeHtml(trackScope)}" placeholder="${trackScope === 'SCOUTS_BSA' ? 'Troop # (e.g. Troop 521)' : 'Pack # (e.g. Pack 521)'}" />
        <input data-w2-gate-y="${escapeHtml(trackScope)}" type="number" min="0" value="8" title="Youth" />
        <input data-w2-gate-a="${escapeHtml(trackScope)}" type="number" min="0" value="2" title="Adults" />
        <button type="button" class="emerald" data-w2-add-gate="${escapeHtml(trackScope)}" data-act-id="${escapeHtml(chosenAct.id)}">+ Gate Check-In</button>
      </div>
      <div class="grid-2">
        <select data-w2-cert-tier="${escapeHtml(trackScope)}">
          <option value="PARTICIPATION" ${certTier === 'PARTICIPATION' ? 'selected' : ''}>Frontier Unit Participation Certificate</option>
          <option value="HONOR_UNIT" ${certTier === 'HONOR_UNIT' ? 'selected' : ''}>Honor Pack / Honor Patrol Streamer</option>
          <option value="CHAMPION_STREAMER" ${certTier === 'CHAMPION_STREAMER' ? 'selected' : ''}>District Champion Gold Streamer</option>
        </select>
        <input data-w2-cert-cit="${escapeHtml(trackScope)}" value="${escapeHtml(certCit)}" placeholder="Optional Streamer Citation (e.g. 100% Patrol Spirit &amp; LNT Honors)" />
      </div>
      <div class="muted">${recipients.length ? `Included: ${recipients.map((r) => escapeHtml(r.subGroupLabel ? `${r.unitLabel} (${r.subGroupLabel})` : r.unitLabel)).join(' • ')}` : 'Check in or mark at least 1 unit Registered/Checked-In to batch-print.'}</div>
      <div>
        <button type="button" class="primary" data-w2-print-certs="${escapeHtml(trackScope)}" data-act-id="${escapeHtml(chosenAct.id)}" ${recipients.length ? '' : 'disabled'}>📜 Print ${recipients.length || ''} Landscape Unit Certificate(s)</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🎖️ Closing-Flags Landscape Unit Certificates (Zero Youth PII)',
      `<span class="pill ${recipients.length ? 'good' : ''}">${recipients.length} Unit(s)</span>`,
      body
    );
  };

  const renderActiveShelterBannerHtml = (trackScope, scopedActs) => {
    if (!weatherHold) return '';
    const pool = scopedActs.length ? scopedActs : yrActs;
    const act = pool[0] || null;
    const actId = act?.id || '';
    const sum = V700.summarizeWebShelterRollCall(appState.shelterRollCalls || [], actId);
    return `
      <div class="card" style="border:2px solid #f87171;">
        <div class="row-between" style="flex-wrap:wrap;gap:8px;">
          <div>
            <h3>⚡ ACTIVE 30-MIN WEATHER HOLD • SHELTER ROLL-CALL BOARD</h3>
            <div class="muted">${escapeHtml(weatherHold)} — Check off arriving Packs &amp; Troops below (syncs with Pixel Phone, Pixel Watch 4 &amp; Live Unit QR Board).</div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <span class="pill ${sum.allClear ? 'good' : 'urgent'}">${sum.totalUnits ? `${sum.accountedUnits}/${sum.totalUnits} Safe${sum.allClear ? ' ✓' : ''}` : '0 Units Synced'}</span>
            <button type="button" class="emerald" data-w3-sync-shelter="${escapeHtml(trackScope)}" data-act-id="${escapeHtml(actId)}">🔄 Sync Checked-In Units</button>
            <button type="button" data-w3-pa-shelter="${escapeHtml(actId)}">🔊 PA Missing</button>
          </div>
        </div>
        ${sum.scoped.length ? `
          <div class="grid-2" style="margin-top:8px;">
            ${sum.scoped.map((rc) => `
              <div class="subtile row-between">
                <div>
                  <strong>${escapeHtml(rc.unitLabel)}</strong>
                  <div class="muted">Shelter: ${escapeHtml(rc.shelterZone || 'Main Shelter')}${rc.checkedAtLabel ? ` • ${escapeHtml(rc.checkedAtLabel)}` : ''}</div>
                </div>
                <button type="button" class="pill ${rc.accountedFor ? 'good' : 'urgent'}" data-w3-toggle-shelter="${escapeHtml(rc.id)}">${rc.accountedFor ? 'Accounted ✓' : 'Mark Safe'}</button>
              </div>
            `).join('')}
          </div>
        ` : ''}
      </div>
    `;
  };

  const renderSafeAndRangeDrawerHtml = (trackScope, drawerId, scopedActs) => {
    const pool = scopedActs.length ? scopedActs : yrActs;
    const selKey = `__fahW3Act_${trackScope}`;
    const chosenAct = pool.find((a) => a.id === window[selKey]) || pool[0] || null;
    const actId = chosenAct?.id || '';

    const discKey = `__fahW3Disc_${trackScope}`;
    const selectedDisc = window[discKey] || 'ARCHERY';
    const allSignOffs = Array.isArray(appState.safeRangeSignOffs) ? appState.safeRangeSignOffs : [];
    const scopedSignOffs = allSignOffs.filter((r) => (r.activityId || '') === actId);
    const activeRec = scopedSignOffs.find((r) => r.discipline === selectedDisc) || {
      id: `sr-${actId || 'dist'}-${selectedDisc}`,
      activityId: actId,
      discipline: selectedDisc,
      rangemasterOrLeadName: '',
      credentialOrCertNote: '',
      verifierTwoDeepName: appState.profile?.name || 'Chad D. Geist',
      bayCount: 8,
      checkedItemKeys: [],
      notes: '',
      signedOffAtIso: '',
    };
    const checklistItems = V700.getWebSafeChecklistForDiscipline(selectedDisc);
    const checkedSet = new Set(Array.isArray(activeRec.checkedItemKeys) ? activeRec.checkedItemKeys : []);
    const isSigned = V700.isWebSafeRecordSigned(activeRec);
    const signedTotal = scopedSignOffs.filter((r) => V700.isWebSafeRecordSigned(r)).length;

    const tpCfg = (window.__fahW3Tp && window.__fahW3Tp[trackScope]) || {};
    const defaultYouth = chosenAct
      ? ((Number(chosenAct.checkedInYouth) || 0) > 0 ? Number(chosenAct.checkedInYouth) : (Number(chosenAct.expectedYouthForBudget) || 64))
      : 64;
    const tpCalc = V700.computeWebShootingSportsThroughput({
      discipline: tpCfg.discipline || (['ARCHERY', 'BB_GUN', 'SLINGSHOT'].includes(selectedDisc) ? selectedDisc : 'ARCHERY'),
      firingBays: tpCfg.firingBays ?? 8,
      relayMinutes: tpCfg.relayMinutes ?? 15,
      rotationBlockMinutes: tpCfg.rotationBlockMinutes ?? 45,
      operatingHours: tpCfg.operatingHours ?? 5,
      expectedYouth: tpCfg.expectedYouth ?? defaultYouth,
    });

    const activeEap = (appState.eapCards || []).find((e) => (e.activityId || '') === actId) || {
      id: `eap-${actId || 'default'}`,
      activityId: actId,
      venueOverrideName: '',
      emsGateDropInstructions: 'Keep main camp / school fire-lane clear; meet EMS rig at main entrance with orange strobe & guide to station.',
      severeWeatherShelterZone: 'Main Dining Hall / School Gymnasium Interior Corridor',
      healthOfficerName: '',
      healthOfficerPhone: '',
      radioMedicalChannel: 'FRS/GMRS Ch 3 • Medical / Safety (Ch 1 • Event HQ)',
    };

    const scopedZones = (appState.siteCapacityZones || []).filter((z) => !actId || !z.activityId || z.activityId === actId);
    const knownUnits = V700.collectWebRealEventUnits(appState, chosenAct);

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Scouting America SAFE &amp; Shooting Sports Range Pre-Flight Vault (<strong>Abby ext. 1233 &amp; Andrew Nam ext. 1225</strong>), 1:8 Rangemaster Ratio, 1-Page Laminated EAP Card &amp; Site Capacity Matrix.</div>
        ${pool.length > 1 ? `
          <select data-w3-act-sel="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" style="max-width:250px;">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === actId ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'TBA')})</option>`).join('')}
          </select>
        ` : ''}
      </div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;align-content:start;">
          <div class="row-between">
            <strong>🛡️ SAFE &amp; Range Pre-Flight Sign-Off Vault</strong>
            <span class="pill ${isSigned ? 'good' : 'warn'}">${isSigned ? 'Signed ✓' : `${checkedSet.size}/${checklistItems.length} Checked`}</span>
          </div>
          <select data-w3-disc-sel="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}">
            ${V700.WEB_SAFE_DISCIPLINES.map(([code, lbl]) => {
              const done = scopedSignOffs.some((r) => r.discipline === code && V700.isWebSafeRecordSigned(r));
              return `<option value="${escapeHtml(code)}" ${code === selectedDisc ? 'selected' : ''}>${escapeHtml(lbl)}${done ? ' ✓' : ''}</option>`;
            }).join('')}
          </select>
          <div style="display:grid;grid-template-columns:1.1fr 0.9fr;gap:6px;">
            <input value="${escapeHtml(activeRec.rangemasterOrLeadName || '')}" placeholder="Rangemaster / Safety Lead (21+)" data-w3-safe-field="rangemasterOrLeadName" data-act-id="${escapeHtml(actId)}" data-disc="${escapeHtml(selectedDisc)}" data-drawer="${escapeHtml(drawerId)}" />
            <input value="${escapeHtml(activeRec.credentialOrCertNote || '')}" placeholder="Cert Note (NRA / USA Arch / YPT)" data-w3-safe-field="credentialOrCertNote" data-act-id="${escapeHtml(actId)}" data-disc="${escapeHtml(selectedDisc)}" data-drawer="${escapeHtml(drawerId)}" />
          </div>
          <div style="display:grid;grid-template-columns:1.3fr 0.6fr;gap:6px;">
            <input value="${escapeHtml(activeRec.verifierTwoDeepName || '')}" placeholder="Two-Deep Verifier (21+)" data-w3-safe-field="verifierTwoDeepName" data-act-id="${escapeHtml(actId)}" data-disc="${escapeHtml(selectedDisc)}" data-drawer="${escapeHtml(drawerId)}" />
            <input type="number" min="1" max="40" value="${Number(activeRec.bayCount) || 8}" title="Firing Bays / Zones" data-w3-safe-field="bayCount" data-act-id="${escapeHtml(actId)}" data-disc="${escapeHtml(selectedDisc)}" data-drawer="${escapeHtml(drawerId)}" />
          </div>
          <div style="display:grid;gap:4px;">
            ${checklistItems.map(([itemKey, itemTxt]) => `
              <label style="display:flex;gap:8px;align-items:flex-start;font-size:12px;padding:5px 7px;border-radius:8px;background:rgba(255,255,255,0.03);cursor:pointer;">
                <input type="checkbox" ${checkedSet.has(itemKey) ? 'checked' : ''} data-w3-safe-chk="${escapeHtml(itemKey)}" data-act-id="${escapeHtml(actId)}" data-disc="${escapeHtml(selectedDisc)}" data-drawer="${escapeHtml(drawerId)}" />
                <span>${escapeHtml(itemTxt)}</span>
              </label>
            `).join('')}
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="emerald" data-w3-sign-safe="1" data-act-id="${escapeHtml(actId)}" data-disc="${escapeHtml(selectedDisc)}" data-drawer="${escapeHtml(drawerId)}">✓ Check All &amp; Stamp Sign-Off</button>
            <button type="button" class="primary" data-w3-print-safe="1" data-act-id="${escapeHtml(actId)}" data-disc="${escapeHtml(selectedDisc)}">📄 Print SAFE Compliance PDF (${signedTotal})</button>
          </div>
        </div>

        <div style="display:grid;gap:10px;align-content:start;">
          <div class="subtile" style="display:grid;gap:8px;">
            <div class="row-between">
              <strong>🏹 1:8 Rangemaster Ratio &amp; Hourly Bay Throughput</strong>
              <span class="pill ${tpCalc.pillCls}">${escapeHtml(tpCalc.verdictBadge)}</span>
            </div>
            <div style="display:grid;grid-template-columns:1.2fr repeat(4,0.7fr);gap:6px;">
              <select data-w3-tp-disc="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}">
                <option value="ARCHERY" ${tpCalc.discipline === 'ARCHERY' ? 'selected' : ''}>🏹 Archery (1:8)</option>
                <option value="BB_GUN" ${tpCalc.discipline === 'BB_GUN' ? 'selected' : ''}>🎯 BB Gun (1:8)</option>
                <option value="SLINGSHOT" ${tpCalc.discipline === 'SLINGSHOT' ? 'selected' : ''}>🪨 Slingshot (1:8)</option>
                <option value="RIFLE_SHOTGUN_1_TO_1" ${tpCalc.discipline === 'RIFLE_SHOTGUN_1_TO_1' ? 'selected' : ''}>🔫 Rifle/Shotgun (1:1)</option>
              </select>
              <label class="muted" style="font-size:11px;">Bays<input type="number" min="1" max="32" value="${tpCalc.firingBays}" data-w3-tp-bays="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" /></label>
              <label class="muted" style="font-size:11px;">Relay m<input type="number" min="5" max="60" value="${tpCalc.relayMinutes}" data-w3-tp-relay="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" /></label>
              <label class="muted" style="font-size:11px;">Range h<input type="number" min="1" max="12" step="0.5" value="${tpCalc.operatingHours}" data-w3-tp-hrs="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" /></label>
              <label class="muted" style="font-size:11px;">Scouts<input type="number" min="0" value="${tpCalc.expectedYouth}" data-w3-tp-youth="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" /></label>
            </div>
            <div class="muted" style="font-size:12px;">
              <strong>Required Staff:</strong> ${tpCalc.requiredCertifiedRangemasters} Certified Rangemaster(s) + ${tpCalc.requiredLineCoachesOrAssistants} Line Marshal(s) &nbsp;•&nbsp;
              <strong>Throughput:</strong> ${tpCalc.scoutsPerHour}/hr (${tpCalc.maxDailyCapacity}/day max)<br/>
              ${escapeHtml(tpCalc.recommendation)}
            </div>
          </div>

          <div class="subtile" style="display:grid;gap:8px;">
            <div class="row-between">
              <strong>🚑 1-Page Laminated EAP &amp; 911 EMS Gate-Drop Card</strong>
              <span class="pill good">WGS84 + Ch 3</span>
            </div>
            <div style="display:grid;grid-template-columns:1.1fr 0.9fr;gap:6px;">
              <input value="${escapeHtml(activeEap.healthOfficerName || '')}" placeholder="Event Health Officer / EMT" data-w3-eap-field="healthOfficerName" data-act-id="${escapeHtml(actId)}" data-drawer="${escapeHtml(drawerId)}" />
              <input value="${escapeHtml(activeEap.healthOfficerPhone || '')}" placeholder="Phone or Ch 3 Medical" data-w3-eap-field="healthOfficerPhone" data-act-id="${escapeHtml(actId)}" data-drawer="${escapeHtml(drawerId)}" />
            </div>
            <input value="${escapeHtml(activeEap.emsGateDropInstructions || '')}" placeholder="911 EMS Gate-Drop &amp; Fire-Lane Instructions" data-w3-eap-field="emsGateDropInstructions" data-act-id="${escapeHtml(actId)}" data-drawer="${escapeHtml(drawerId)}" />
            <input value="${escapeHtml(activeEap.severeWeatherShelterZone || '')}" placeholder="Hard-Topped Severe-Weather Shelter Location" data-w3-eap-field="severeWeatherShelterZone" data-act-id="${escapeHtml(actId)}" data-drawer="${escapeHtml(drawerId)}" />
            <button type="button" class="primary" data-w3-print-eap="1" data-act-id="${escapeHtml(actId)}">🚑 Print 1-Page Laminated EAP Card PDF</button>
          </div>

          <div class="subtile" style="display:grid;gap:8px;">
            <div class="row-between">
              <strong>🏕️ Campsite, Pavilion &amp; Pit-Table Capacity Matrix</strong>
              <span class="pill ${scopedZones.some((z) => (z.assignedUnits || []).reduce((s, u) => s + (Number(u.headcount) || 0), 0) > (Number(z.maxHeadcount) || 30)) ? 'urgent' : 'good'}">${scopedZones.length} Zone(s)</span>
            </div>
            <div style="display:grid;grid-template-columns:1.2fr 0.9fr 0.6fr auto;gap:6px;">
              <input id="w3ZoneName_${escapeHtml(drawerId)}" placeholder="HMSR Campsite / Pavilion / Pit A" />
              <select id="w3ZoneKind_${escapeHtml(drawerId)}">
                <option value="CAMPSITE">HMSR Campsite</option>
                <option value="PAVILION">Pavilion / Shelter</option>
                <option value="PIT_TABLE">Gym Pit Table</option>
                <option value="ACTIVITY_BAY">Activity / Range Area</option>
              </select>
              <input id="w3ZoneMax_${escapeHtml(drawerId)}" type="number" min="1" value="32" title="Max Capacity" />
              <button type="button" class="primary" data-w3-add-zone="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(actId)}">+ Zone</button>
            </div>
            ${scopedZones.length ? `
              <div style="display:grid;grid-template-columns:1fr 1fr 0.6fr auto;gap:6px;">
                <select id="w3AssignZone_${escapeHtml(drawerId)}">
                  ${scopedZones.map((z) => `<option value="${escapeHtml(z.id)}">${escapeHtml(z.zoneName)} (Max ${z.maxHeadcount})</option>`).join('')}
                </select>
                <input id="w3AssignUnit_${escapeHtml(drawerId)}" list="w3KnownUnits_${escapeHtml(drawerId)}" placeholder="Pack / Troop #" />
                <datalist id="w3KnownUnits_${escapeHtml(drawerId)}">
                  ${knownUnits.map((u) => `<option value="${escapeHtml(u.unitLabel)}"></option>`).join('')}
                </datalist>
                <input id="w3AssignHc_${escapeHtml(drawerId)}" type="number" min="1" value="14" title="Headcount" />
                <button type="button" class="emerald" data-w3-assign-unit="${escapeHtml(drawerId)}">Assign</button>
              </div>
              <div style="display:grid;gap:6px;">
                ${scopedZones.map((z) => {
                  const used = (z.assignedUnits || []).reduce((s, u) => s + Math.max(0, Number(u.headcount) || 0), 0);
                  const maxH = Math.max(1, Number(z.maxHeadcount) || 30);
                  const over = used > maxH;
                  return `
                    <div style="padding:7px 9px;border-radius:8px;background:rgba(255,255,255,0.03);">
                      <div class="row-between">
                        <strong>${escapeHtml(z.zoneName)} <span class="muted">(${escapeHtml(z.zoneKind || 'CAMPSITE')})</span></strong>
                        <div style="display:flex;gap:6px;align-items:center;">
                          <span class="pill ${over ? 'urgent' : 'good'}">${used}/${maxH} ${over ? `OVER +${used - maxH}` : 'Cap'}</span>
                          <button type="button" data-w3-del-zone="${escapeHtml(z.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                        </div>
                      </div>
                      ${(z.assignedUnits || []).length ? `
                        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:5px;">
                          ${(z.assignedUnits || []).map((au) => `
                            <button type="button" class="pill" data-w3-unassign-unit="${escapeHtml(au.unitLabel)}" data-zone-id="${escapeHtml(z.id)}" data-drawer="${escapeHtml(drawerId)}">${escapeHtml(au.unitLabel)} (${au.headcount}) ✕</button>
                          `).join('')}
                        </div>
                      ` : `<div class="muted" style="font-size:11.5px;">No units assigned yet — broadcasts automatically to <code>?eventBoard=CODE</code>.</div>`}
                    </div>
                  `;
                }).join('')}
              </div>
            ` : `<div class="muted">Add campsites, pavilions, or gym pit tables above to track capacity &amp; broadcast unit zones.</div>`}
          </div>
        </div>
      </div>
    `;

    return drawerHtml(
      drawerId,
      '🛡️ SAFE &amp; Range Pre-Flight, 1:8 Throughput, Laminated EAP &amp; Site Capacity',
      `<span class="pill ${signedTotal > 0 ? 'good' : ''}">${signedTotal} Signed • ${tpCalc.scoutsPerHour}/hr Range</span>`,
      body
    );
  };

  const renderShelterRollCallDrawerHtml = (trackScope, drawerId, scopedActs) => {
    const pool = scopedActs.length ? scopedActs : yrActs;
    const selKey = `__fahW3Act_${trackScope}`;
    const chosenAct = pool.find((a) => a.id === window[selKey]) || pool[0] || null;
    const actId = chosenAct?.id || '';
    const activeEap = (appState.eapCards || []).find((e) => (e.activityId || '') === actId) || {};
    const shelterSum = V700.summarizeWebShelterRollCall(appState.shelterRollCalls || [], actId);

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Check off every Pack &amp; Troop's arrival at hard-topped shelter during severe-weather holds — syncs live across Web HQ, Pixel Phone, Pixel Watch 4 &amp; <code>?eventBoard=CODE</code>.</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="emerald" data-w3-sync-shelter="${escapeHtml(trackScope)}" data-act-id="${escapeHtml(actId)}" data-drawer="${escapeHtml(drawerId)}">🔄 Sync Checked-In Units</button>
          <button type="button" data-w3-pa-shelter="${escapeHtml(actId)}">🔊 PA Missing Units</button>
          ${shelterSum.totalUnits ? `<button type="button" data-w3-reset-shelter="${escapeHtml(actId)}" data-drawer="${escapeHtml(drawerId)}">Reset Drill</button>` : ''}
        </div>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr auto;gap:6px;">
        <input id="w3ShelterUnit_${escapeHtml(drawerId)}" placeholder="Add Pack / Troop #" />
        <input id="w3ShelterLoc_${escapeHtml(drawerId)}" value="${escapeHtml(activeEap.severeWeatherShelterZone || 'Main Shelter')}" placeholder="Shelter Location" />
        <button type="button" data-w3-add-shelter="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(actId)}">+ Unit</button>
      </div>
      ${shelterSum.scoped.length ? `
        <div style="display:grid;gap:5px;">
          ${shelterSum.scoped.map((rc) => `
            <div class="row-between" style="padding:6px 8px;border-radius:8px;background:rgba(255,255,255,0.03);">
              <div>
                <strong>${escapeHtml(rc.unitLabel)}</strong>
                <span class="muted"> • ${escapeHtml(rc.shelterZone || 'Main Shelter')}${rc.checkedAtLabel ? ` (${escapeHtml(rc.checkedAtLabel)})` : ''}</span>
              </div>
              <div style="display:flex;gap:6px;align-items:center;">
                <button type="button" class="pill ${rc.accountedFor ? 'good' : 'urgent'}" data-w3-toggle-shelter="${escapeHtml(rc.id)}" data-drawer="${escapeHtml(drawerId)}">${rc.accountedFor ? 'Accounted ✓' : 'Awaiting'}</button>
                <button type="button" data-w3-del-shelter="${escapeHtml(rc.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
              </div>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted">Tap <strong>Sync Checked-In Units</strong> to load your real event Packs &amp; Troops.</div>`}
    `;

    return drawerHtml(
      drawerId,
      '⚡ Severe-Weather Shelter Unit Accountability Roll-Call',
      `<span class="pill ${shelterSum.allClear ? 'good' : shelterSum.totalUnits ? 'warn' : ''}">${shelterSum.totalUnits ? `${shelterSum.accountedUnits}/${shelterSum.totalUnits} Safe` : 'Ready'}</span>`,
      body
    );
  };

  const renderGearToteCalibrationDrawerHtml = (drawerId) => {
    const totes = Array.isArray(appState.gearTotes) ? appState.gearTotes : [];
    const evals = V700.evaluateWebGearToteExpirations(totes);
    const attentionCount = evals.filter((e) => e.pillCls === 'urgent' || e.pillCls === 'warn').length;
    const body = `
      <div class="muted">Track your real equipment totes (e.g., <strong>5.00 oz Digital Derby Scale</strong>, <strong>First-Aid Tote #1</strong>, <strong>Archery Bow Tote</strong>, <strong>ABC Fire Extinguisher</strong>) with calibration &amp; trauma-restock expiration dates.</div>
      <div style="display:grid;grid-template-columns:1.3fr 1.1fr 1fr 0.9fr auto;gap:8px;align-items:center;">
        <input id="w3ToteLabel" placeholder="Tote / Equipment (e.g. 5.00 oz Digital Derby Scale)" />
        <select id="w3ToteKind">
          ${V700.WEB_TOTE_INSPECTION_KINDS.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}
        </select>
        <input id="w3ToteHolder" placeholder="Custodian / Storage Location" />
        <input id="w3ToteExpDate" type="date" title="Next Calibration / Restock Expiration Date" />
        <button type="button" class="primary" id="w3AddToteBtn">+ Add Tote</button>
      </div>
      ${evals.length === 0 ? `<div class="muted">Zero equipment totes added yet — add your totes above to monitor calibration &amp; restock expirations.</div>` : `
        <div style="display:grid;gap:8px;">
          ${evals.map((ev) => `
            <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
              <div>
                <strong>${escapeHtml(ev.tote.label)}</strong> — <span class="muted">${escapeHtml(ev.kindLabel)}</span>
                <div class="muted">Location: ${escapeHtml(ev.tote.holderOrLocation || 'District Storage')}${ev.tote.lastInspectedDate ? ` • Last Checked: ${escapeHtml(ev.tote.lastInspectedDate)}` : ''}</div>
              </div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                <span class="pill ${ev.pillCls}">${escapeHtml(ev.statusBadge)}</span>
                <input type="date" value="${escapeHtml(ev.tote.expirationOrCalibrationDate || '')}" data-w3-tote-exp="${escapeHtml(ev.tote.id)}" style="max-width:150px;" />
                <button type="button" class="emerald" data-w3-tote-plus12m="${escapeHtml(ev.tote.id)}">✓ Stamp +12m</button>
                <button type="button" data-w3-del-tote="${escapeHtml(ev.tote.id)}">✕</button>
              </div>
            </div>
          `).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '⚖️ Gear Tote 5.00 oz Scale Calibration &amp; First-Aid Expiration Radar',
      `<span class="pill ${attentionCount > 0 ? 'urgent' : totes.length ? 'good' : ''}">${attentionCount > 0 ? `${attentionCount} Attention` : `${totes.length} Tote(s)`}</span>`,
      body
    );
  };

  const renderMeshSyncDrawerHtml = (drawerId, scopedActs = []) => {
    const activeAct = scopedActs[0] || yrActs[0] || null;
    const meshRole = window.__w4MeshRole || 'HQ_CHIEF_JUDGE';
    const meshName = window.__w4MeshNodeName || `${appState.profile?.name || 'Chad D. Geist'} • Web HQ`;

    const body = `
      <div class="muted">100% wire-compatible with Android Pixel Google Nearby Connections (<code>FAH_NEARBY_MESH_V12</code>). Beam patrol scores, Derby pit queue, check-ins &amp; trail times across tabs via BroadcastChannel or air-gapped clipboard/file drop.</div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
        <input id="w4MeshName_${escapeHtml(drawerId)}" value="${escapeHtml(meshName)}" placeholder="Mesh Callsign" />
        <select id="w4MeshRole_${escapeHtml(drawerId)}">
          ${V700.WEB_MESH_ROLES.map(([k, lbl]) => `<option value="${escapeHtml(k)}" ${k === meshRole ? 'selected' : ''}>${escapeHtml(lbl)}</option>`).join('')}
        </select>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" class="primary" data-w4-mesh-broadcast="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(activeAct?.id || '')}">📡 Broadcast Local Mesh</button>
        <button type="button" data-w4-mesh-copy="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(activeAct?.id || '')}">📋 Copy .fahmesh</button>
        <button type="button" data-w4-mesh-download="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(activeAct?.id || '')}">💾 Download .fahmesh</button>
      </div>
      <textarea id="w4MeshPaste_${escapeHtml(drawerId)}" rows="2" placeholder="Paste offline .fahmesh JSON packet from Pixel or Station Judge..."></textarea>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" class="emerald" data-w4-mesh-merge="${escapeHtml(drawerId)}">✅ Validate &amp; Merge Peer Packet</button>
        <label class="btn-link" style="cursor:pointer;">📂 Load .fahmesh File<input type="file" accept=".fahmesh,.json,application/json" data-w4-mesh-file="${escapeHtml(drawerId)}" style="display:none;" /></label>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '📡 Zero-Cell-Signal P2P Nearby Mesh Sync (.fahmesh)',
      `<span class="pill good">0-Bar P2P</span>`,
      body
    );
  };

  const renderChiefJudgeAuditDrawerHtml = (defaultAuditScope, drawerId) => {
    const scopeKey = window[`__w4AuditScope_${drawerId}`] || defaultAuditScope || 'FIRST_AID_MEET';
    const selCompId = window[`__w4AuditComp_${drawerId}`] || (appState.customCompetitions?.[0]?.id || '');
    const audit = V700.auditWebCompetitionScoreSpreadAndTies(appState, scopeKey, selCompId);

    const body = `
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${[
          ['FIRST_AID_MEET', '🩹 First Aid Stations'],
          ['KLONDIKE_DERBY', '🛷 Klondike Towns'],
          ['CUSTOM_COMPETITION', '🏆 Custom Rubric'],
        ].map(([k, lbl]) => `<button type="button" class="${scopeKey === k ? 'primary' : ''}" data-w4-audit-scope="${escapeHtml(k)}" data-drawer="${escapeHtml(drawerId)}">${lbl}</button>`).join('')}
      </div>
      ${audit.stationRows.length === 0 ? `<div class="muted">Zero scores recorded yet for ${escapeHtml(audit.competitionTitle)}. Score entries or merge a judge packet to audit ±8% harsh/lenient outliers and ties.</div>` : `
        <div class="muted">${escapeHtml(audit.competitionTitle)} • ${audit.totalTeamsEvaluated} Teams • Global Mean <strong>${audit.globalMeanPct.toFixed(1)}%</strong></div>
        <div style="overflow-x:auto;">
          <table style="width:100%;border-collapse:collapse;font-size:12.5px;font-variant-numeric:tabular-nums;">
            <thead>
              <tr style="text-align:left;border-bottom:1px solid rgba(255,255,255,0.14);">
                <th scope="col" style="padding:4px;">Station / Pillar</th>
                <th scope="col" style="padding:4px;">Avg</th>
                <th scope="col" style="padding:4px;">Range</th>
                <th scope="col" style="padding:4px;">Status</th>
              </tr>
            </thead>
            <tbody>
              ${audit.stationRows.map((r) => `
                <tr style="border-bottom:1px dashed rgba(255,255,255,0.08);">
                  <td style="padding:4px;"><strong>${escapeHtml(r.label)}</strong></td>
                  <td style="padding:4px;">${r.meanPoints.toFixed(1)}/${r.maxPossiblePoints}</td>
                  <td style="padding:4px;">${r.minPoints}–${r.maxPoints} (n=${r.entriesScored})</td>
                  <td style="padding:4px;"><span class="pill ${escapeHtml(r.pillCls)}">${escapeHtml(r.badge)}</span></td>
                </tr>
              `).join('')}
            </tbody>
          </table>
        </div>
        ${audit.tieBreakerCards.map((tc) => `
          <div class="subtile" style="border-color:var(--copper);">
            <div class="row-between">
              <strong>🏅 ${escapeHtml(tc.rankSlotLabel)}</strong>
              <span class="pill ${tc.isExactTie ? 'warn' : 'good'}">Edge: ${escapeHtml(tc.resolvedWinnerLabel)}</span>
            </div>
            ${tc.explanationSteps.map((s) => `<div class="muted">• ${escapeHtml(s)}</div>`).join('')}
          </div>
        `).join('')}
      `}
    `;
    return drawerHtml(
      drawerId,
      '⚖️ Chief Judge Score-Spread &amp; Rubric Tie-Breaker Audit',
      `<span class="pill ${escapeHtml(audit.pillCls || 'good')}">${escapeHtml(audit.overallVerdictBadge)}</span>`,
      body
    );
  };

  const renderDerbyPitQueueDrawerHtml = (drawerId, scopedActs = []) => {
    const pitList = Array.isArray(appState.derbyPitQueue) ? appState.derbyPitQueue : [];
    const activePit = pitList.filter((p) => p.status !== 'PASSED_INSPECTION');
    const readyCount = pitList.filter((p) => p.status === 'READY_FOR_REWEIGH').length;
    const actId = scopedActs[0]?.id || '';
    const defectMap = Object.fromEntries(V700.WEB_DERBY_PIT_DEFECTS);

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Strictly <strong>Car # &amp; Pack # only</strong> (Zero Youth PII). Broadcasts live onto Gym-TV, Pixel Watch 4, and <code>?eventBoard=&lt;CODE&gt;</code>.</div>
        ${readyCount > 0 ? `<button type="button" data-w4-pit-pa="1">🔊 PA Call Re-Weigh (${readyCount})</button>` : ''}
      </div>
      <div style="display:grid;grid-template-columns:0.7fr 0.7fr 0.9fr 1.1fr 1.2fr auto;gap:8px;">
        <input id="w4PitCar_${escapeHtml(drawerId)}" placeholder="Car #" />
        <input id="w4PitWt_${escapeHtml(drawerId)}" type="number" step="0.01" value="5.08" placeholder="oz" />
        <input id="w4PitUnit_${escapeHtml(drawerId)}" placeholder="Pack #" />
        <select id="w4PitDefect_${escapeHtml(drawerId)}">
          ${V700.WEB_DERBY_PIT_DEFECTS.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}
        </select>
        <input id="w4PitNotes_${escapeHtml(drawerId)}" placeholder="Adjustment note (optional)" />
        <button type="button" class="primary" data-w4-pit-add="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(actId)}">+ Send to Pit</button>
      </div>
      ${pitList.length === 0 ? `<div class="muted">0 cars in Pit-Repair Queue — all checked-in cars currently clear.</div>` : `
        <div style="display:grid;gap:8px;">
          ${pitList.map((p) => {
            const stMeta = V700.WEB_DERBY_PIT_STATUSES[p.status] || V700.WEB_DERBY_PIT_STATUSES.IN_PIT_REPAIR;
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;font-variant-numeric:tabular-nums;">
                <div>
                  <strong>🏎️ Car #${escapeHtml(p.carNumber)}</strong>${p.unitLabel ? ` • ${escapeHtml(p.unitLabel)}` : ''} (${Number(p.measuredWeightOz || 5).toFixed(2)} oz)
                  <div class="muted">${(p.defectTags || []).map((t) => escapeHtml(defectMap[t] || t)).join(' • ')}${p.pitNotes ? ` — ${escapeHtml(p.pitNotes)}` : ''}</div>
                </div>
                <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                  <span class="pill ${stMeta.pillCls}">${escapeHtml(stMeta.label)}</span>
                  ${p.status === 'IN_PIT_REPAIR' ? `<button type="button" class="primary" data-w4-pit-status="READY_FOR_REWEIGH" data-car="${escapeHtml(p.carNumber)}" data-drawer="${escapeHtml(drawerId)}">⚖️ Ready Re-Weigh</button>` : ''}
                  ${p.status !== 'PASSED_INSPECTION' ? `<button type="button" class="emerald" data-w4-pit-status="PASSED_INSPECTION" data-car="${escapeHtml(p.carNumber)}" data-drawer="${escapeHtml(drawerId)}">✅ Pass &le; 5.00 oz</button>` : ''}
                  <button type="button" data-w4-pit-del="${escapeHtml(p.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🔧 Pinewood Derby Pit-Repair &amp; 5.00 oz Re-Weigh Queue (Car # Only)',
      `<span class="pill ${readyCount > 0 ? 'warn' : activePit.length > 0 ? 'urgent' : 'good'}">${activePit.length ? `${activePit.length} In Pit` : 'Pit Clear ✓'}</span>`,
      body
    );
  };

  const renderOrienteeringGridDrawerHtml = (drawerId, scopedActs = []) => {
    const cfg = appState.orienteeringConfig || {
      courseTitle: 'Frontier Compass & Trail Orienteering Course',
      staggerIntervalMinutes: 3,
      totalCheckpoints: 6,
      bonusSecPerCheckpoint: 60,
      penaltySecPerMiss: 120,
    };
    const standings = V700.computeWebOrienteeringStandings(appState.orienteeringRuns || [], cfg);
    const onTrailCount = standings.filter((s) => s.status === 'ON_TRAIL').length;
    const nextStaged = standings.filter((s) => s.status === 'STAGED').sort((a, b) => (a.run.waveNumber || 1) - (b.run.waveNumber || 1))[0];
    const actId = scopedActs[0]?.id || '';

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">${escapeHtml(cfg.courseTitle)} • <strong>${cfg.staggerIntervalMinutes}m Stagger</strong> • -${cfg.bonusSecPerCheckpoint}s/Checkpoint Bonus • +${cfg.penaltySecPerMiss}s/Miss Penalty</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          ${[2, 3, 5, 10].map((m) => `<button type="button" class="${Number(cfg.staggerIntervalMinutes) === m ? 'primary' : ''}" data-w4-ort-stagger="${m}" data-drawer="${escapeHtml(drawerId)}">${m}m Interval</button>`).join('')}
          ${nextStaged ? `<button type="button" class="emerald" data-w4-ort-start="${escapeHtml(nextStaged.run.id)}" data-drawer="${escapeHtml(drawerId)}">🚀 Launch Group #${nextStaged.run.waveNumber}</button>` : ''}
        </div>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr auto;gap:8px;">
        <input id="w4OrtUnit_${escapeHtml(drawerId)}" placeholder="Unit (e.g. Troop 415)" />
        <input id="w4OrtPatrol_${escapeHtml(drawerId)}" placeholder="Patrol / Den (Zero Youth PII)" />
        <button type="button" class="primary" data-w4-ort-add="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(actId)}">+ Stage Patrol</button>
      </div>
      ${standings.length === 0 ? `<div class="muted">Stage patrols above to launch staggered 2–10 minute trail starts and compute net adjusted course times.</div>` : `
        <div style="display:grid;gap:8px;">
          ${standings.map((st) => {
            const r = st.run;
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;font-variant-numeric:tabular-nums;">
                <div>
                  <strong>${st.rank > 0 ? `#${st.rank}` : `Start #${r.waveNumber}`} • ${escapeHtml(r.unitLabel)} • ${escapeHtml(r.patrolOrTeamName)}</strong>
                  <div class="muted">Raw: ${V700.formatWebDurationMmSs(st.rawElapsedSec)} • Checkpoints: ${r.checkpointsPunched || 0}/${cfg.totalCheckpoints || 6} (-${st.bonusCreditSec}s) • Misses: ${r.missedOrHintCount || 0} (+${st.penaltyAddedSec}s)</div>
                </div>
                <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                  <span class="pill ${st.status === 'FINISHED' ? 'good' : st.status === 'ON_TRAIL' ? 'warn' : ''}">${st.status === 'FINISHED' ? `Net ${V700.formatWebDurationMmSs(st.netAdjustedSec)}` : st.status === 'ON_TRAIL' ? `⏱️ ${V700.formatWebDurationMmSs(st.rawElapsedSec)}` : `Stagger +${V700.formatWebDurationMmSs(r.scheduledOffsetSec || 0)}`}</span>
                  ${st.status === 'STAGED' ? `<button type="button" class="primary" data-w4-ort-start="${escapeHtml(r.id)}" data-drawer="${escapeHtml(drawerId)}">▶ Start</button>` : ''}
                  ${st.status === 'ON_TRAIL' ? `<button type="button" class="emerald" data-w4-ort-finish="${escapeHtml(r.id)}" data-drawer="${escapeHtml(drawerId)}">🏁 Finish</button>` : ''}
                  <button type="button" data-w4-ort-punch="${escapeHtml(r.id)}" data-drawer="${escapeHtml(drawerId)}">+CP (${r.checkpointsPunched || 0})</button>
                  <button type="button" data-w4-ort-miss="${escapeHtml(r.id)}" data-drawer="${escapeHtml(drawerId)}">+Miss (${r.missedOrHintCount || 0})</button>
                  <button type="button" data-w4-ort-del="${escapeHtml(r.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🧭 Timed Orienteering &amp; Trail Staggered-Start Stopwatch Grid',
      `<span class="pill ${onTrailCount > 0 ? 'warn' : standings.length ? 'good' : ''}">${onTrailCount > 0 ? `${onTrailCount} On Trail` : `${standings.length} Patrol(s)`}</span>`,
      body
    );
  };

  const renderStationPlacardsDrawerHtml = (drawerId, scopedActs = [], defaultPlacardMode = 'ROTATIONS') => {
    const act = scopedActs[0] || yrActs[0] || null;
    const plMode = window[`__w4PlacardMode_${drawerId}`] || defaultPlacardMode;
    const body = `
      <div class="muted">Prints full-page 8.5&quot;×11&quot; weatherproof station signs with Giant Station #, FRS/GMRS Radio Protocol, Active Rubric/Bell Summary, and scannable Vector SVG QR Code.</div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        ${[
          ['FIRST_AID', '🩹 First Aid Stations'],
          ['KLONDIKE', '🛷 Klondike Towns'],
          ['ROTATIONS', '🔔 Bell Rotation Stations'],
        ].map(([k, lbl]) => `<button type="button" class="${plMode === k ? 'primary' : ''}" data-w4-pl-mode="${escapeHtml(k)}" data-drawer="${escapeHtml(drawerId)}">${lbl}</button>`).join('')}
        <button type="button" class="emerald" data-w4-print-placards="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(act?.id || '')}">🖨️ Print Multi-Page Station Placards &amp; QR Pack</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🪧 Printable Weatherproof Station Placards &amp; QR Door-Signs',
      `<span class="pill good">8.5×11 PDF</span>`,
      body
    );
  };

  const renderSupplyBurnDrawerHtml = (drawerId, scopedActs = []) => {
    const logs = Array.isArray(appState.supplyBurnLog) ? appState.supplyBurnLog : [];
    const totalBurnCost = logs.reduce((acc, b) => acc + Math.max(0, (Number(b.qtyPacked) || 0) - (Number(b.qtyRemaining) || 0)) * (Number(b.unitCost) || 0), 0);
    const needRestockCount = logs.filter((b) => Math.max(0, (Number(b.qtyPacked) || 0) - (Number(b.qtyRemaining) || 0)) > 0).length;
    const act = scopedActs[0] || yrActs[0] || null;
    const catMap = Object.fromEntries(V700.WEB_SUPPLY_BURN_CATEGORIES.map(([k, lbl]) => [k, lbl]));

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:6px;">
        <div class="muted">Track actual gauze, paper targets, BBs, cocoa cups, or patches used and push exact restock counts (+10% safety buffer) to Victoria Krott (ext. 1210).</div>
        ${needRestockCount > 0 ? `<button type="button" class="emerald" data-w4-burn-push="${escapeHtml(drawerId)}">🛒 Push Restock (+10%) to Victoria ext. 1210</button>` : ''}
      </div>
      <div style="display:grid;grid-template-columns:1.3fr 1.1fr 0.6fr 0.6fr 0.6fr auto;gap:6px;">
        <input id="w4BurnName_${escapeHtml(drawerId)}" placeholder="Item (e.g. 4&quot; Gauze / Targets)" />
        <select id="w4BurnCat_${escapeHtml(drawerId)}">
          ${V700.WEB_SUPPLY_BURN_CATEGORIES.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}
        </select>
        <input id="w4BurnPack_${escapeHtml(drawerId)}" type="number" min="0" value="24" placeholder="Packed" title="Qty Packed" />
        <input id="w4BurnRem_${escapeHtml(drawerId)}" type="number" min="0" value="6" placeholder="Left" title="Qty Remaining" />
        <input id="w4BurnCost_${escapeHtml(drawerId)}" type="number" min="0" step="0.01" value="1.50" placeholder="$" title="Unit Cost" />
        <button type="button" class="primary" data-w4-burn-add="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(act?.id || '')}">+ Log</button>
      </div>
      ${logs.length === 0 ? `<div class="muted">No station consumables logged yet.</div>` : `
        <div style="display:grid;gap:6px;">
          ${logs.map((b) => {
            const packed = Math.max(0, Number(b.qtyPacked) || 0);
            const rem = Math.max(0, Number(b.qtyRemaining) || 0);
            const burned = Math.max(0, packed - rem);
            const pct = packed > 0 ? Math.round((burned * 100) / packed) : 0;
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:6px;font-variant-numeric:tabular-nums;">
                <div>
                  <strong>${escapeHtml(b.itemName)}</strong>
                  <div class="muted">${escapeHtml(catMap[b.category] || 'Consumables')} • Leftover: ${rem} • Used Cost: $${(burned * (Number(b.unitCost) || 0)).toFixed(2)}</div>
                </div>
                <div style="display:flex;gap:6px;align-items:center;">
                  <span class="pill ${pct >= 85 ? 'urgent' : pct >= 50 ? 'warn' : 'good'}">Burned ${burned}/${packed} (${pct}%)</span>
                  <button type="button" data-w4-burn-delta="-1" data-id="${escapeHtml(b.id)}" data-drawer="${escapeHtml(drawerId)}">Used +1</button>
                  <button type="button" data-w4-burn-delta="1" data-id="${escapeHtml(b.id)}" data-drawer="${escapeHtml(drawerId)}">Left +1</button>
                  <button type="button" data-w4-burn-del="${escapeHtml(b.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '📦 Event Consumables &amp; Supply Burn-Rate Log (Auto-Restock ext. 1210)',
      `<span class="pill ${needRestockCount > 0 ? 'warn' : ''}">${needRestockCount > 0 ? `${needRestockCount} Restock ($${totalBurnCost.toFixed(0)})` : `${logs.length} Logged`}</span>`,
      body
    );
  };

  const openWorkspaceConfirm = ({ title, summary, confirmLabel, onConfirm }) => {
    const wsDialog = document.getElementById('workspaceConfirmDialog');
    document.getElementById('wsConfirmTitle').textContent = title;
    document.getElementById('wsConfirmSummary').textContent = summary;
    document.getElementById('wsConfirmBtn').textContent = confirmLabel;
    document.getElementById('wsCancelTopBtn').onclick = () => wsDialog.close();
    document.getElementById('wsCancelBtn').onclick = () => wsDialog.close();
    document.getElementById('wsConfirmBtn').onclick = async () => {
      wsDialog.close();
      await onConfirm();
    };
    wsDialog.showModal();
  };

  const renderLeaderGuideDrawerHtml = (trackScope, drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : yrActs;
    const selKey = `__fahV13GuideAct_${trackScope}`;
    const chosenAct = pool.find((a) => a.id === window[selKey]) || pool[0] || null;
    if (!chosenAct) {
      return drawerHtml(
        drawerId,
        '📖 2-Page Unit Leader &amp; Parent Event Guide PDF Compiler',
        `<span class="pill">2-Page PDF</span>`,
        `<div class="muted">Add or sync an event first to compile a ready-to-send 2-page Unit Leader &amp; Parent Event Guide PDF (venue GPS, ER, packing list, Run-of-Show, advancement tags &amp; registration QR).</div>`
      );
    }
    const defaultPacking = V700.defaultWebPackingListForTrack(chosenAct.track, Boolean(chosenAct.isOvernightEvent)).join('\n');
    const packingVal = chosenAct.packingListNotes || defaultPacking;
    const logisticsVal = chosenAct.checkInLogisticsNotes || '';

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Compiles a clean 2-page ready-to-email PDF packet with WGS84 GPS, Hospital ER, fee cutoffs, advancement value, packing checklist, Run-of-Show &amp; vector Registration / Live Board QR.</div>
        ${pool.length > 1 ? `
          <select data-v13-guide-act="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" style="max-width:270px;">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === chosenAct.id ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'Date TBA')})</option>`).join('')}
          </select>
        ` : ''}
      </div>
      <div class="grid-2">
        <label class="muted">Scout &amp; Unit Packing Checklist (1 item per line)
          <textarea rows="4" data-v13-packing-act="${escapeHtml(chosenAct.id)}" data-drawer="${escapeHtml(drawerId)}" placeholder="Water bottle, AHMR Parts A &amp; B...">${escapeHtml(packingVal)}</textarea>
        </label>
        <label class="muted">HQ Check-In, Parking &amp; Trailer Drop Notes (1 bullet per line)
          <textarea rows="4" data-v13-logistics-act="${escapeHtml(chosenAct.id)}" data-drawer="${escapeHtml(drawerId)}" placeholder="Check in ONE adult leader at Frontier HQ Canopy with aggregate Youth + Adult counts (Zero Youth PII)...">${escapeHtml(logisticsVal)}</textarea>
        </label>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" class="primary" data-v13-print-guide="${escapeHtml(chosenAct.id)}" data-drawer="${escapeHtml(drawerId)}">🖨️ Print / Save 2-Page Unit Leader &amp; Parent Guide PDF</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '📖 2-Page Unit Leader &amp; Parent Event Guide PDF Compiler',
      `<span class="pill good">2-Page PDF + QR</span>`,
      body
    );
  };

  const renderAdvancementDrawerHtml = (trackScope, drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : yrActs;
    const selKey = `__fahV13AdvAct_${trackScope}`;
    const chosenAct = pool.find((a) => a.id === window[selKey]) || pool[0] || null;
    const advContact = contacts.find((c) => c.id === 'frontier-advancement-chair') || {};
    if (!chosenAct) {
      return drawerHtml(
        drawerId,
        '🎖️ Advancement, Adventure &amp; Merit Badge Tagging (Dudley Edward Snyder)',
        `<span class="pill">0 Tagged</span>`,
        `<div class="muted">Add or sync an event first to tag Cub Scout Adventures, Scouts BSA Rank/Merit Badge requirements, or Day Camp range awards.</div>`
      );
    }
    const activeTags = Array.isArray(chosenAct.advancementTags) ? chosenAct.advancementTags : [];
    const presets = V700.ADVANCEMENT_PRESETS_BY_TRACK[chosenAct.track] || V700.ADVANCEMENT_PRESETS_BY_TRACK[trackScope] || V700.ADVANCEMENT_PRESETS_BY_TRACK.CUB_SCOUTS;
    const allChips = Array.from(new Set([...presets, ...activeTags]));
    const briefTxt = V700.buildWebAdvancementBrief(appState, trackScope);
    const gmailUrl = V700.buildGmailComposeUrl({
      to: advContact.email || '',
      subject: `[Frontier District] ${yr} Advancement & Merit Badge Tie-Ins (${chosenAct.title})`,
      body: briefTxt,
    });

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Tag requirements fulfilled at <strong>${escapeHtml(chosenAct.title)}</strong> — automatically appears on the 2-Page Unit Leader Guide PDF, Roundtable Slide Deck &amp; brief for Advancement Chair <strong>Dudley Edward Snyder</strong>.</div>
        ${pool.length > 1 ? `
          <select data-v13-adv-act="${escapeHtml(trackScope)}" data-drawer="${escapeHtml(drawerId)}" style="max-width:270px;">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === chosenAct.id ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}
          </select>
        ` : ''}
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${allChips.map((tag) => {
          const on = activeTags.includes(tag);
          return `<button type="button" class="pill ${on ? 'good' : ''}" data-v13-toggle-adv="${escapeHtml(tag)}" data-act-id="${escapeHtml(chosenAct.id)}" data-drawer="${escapeHtml(drawerId)}">${on ? '✓ ' : '+ '}${escapeHtml(tag)}</button>`;
        }).join('')}
      </div>
      <div style="display:grid;grid-template-columns:1fr auto;gap:8px;">
        <input id="v13CustomAdv_${escapeHtml(drawerId)}" maxlength="120" placeholder="Add custom Adventure, Rank, or Merit Badge requirement..." />
        <button type="button" class="primary" data-v13-add-adv="${escapeHtml(drawerId)}" data-act-id="${escapeHtml(chosenAct.id)}">+ Add Requirement</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Gmail Brief to Dudley Snyder</a>
        <button type="button" data-v13-copy-adv="${escapeHtml(trackScope)}">📋 Copy Advancement Brief</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🎖️ Advancement, Adventure &amp; Merit Badge Tagging (Dudley Edward Snyder)',
      `<span class="pill ${activeTags.length ? 'good' : ''}">${activeTags.length} Tagged</span>`,
      body
    );
  };

  const renderCrossoverBridgeDrawerHtml = (drawerId, scopedActs = []) => {
    const bridges = Array.isArray(appState.crossoverBridges) ? appState.crossoverBridges : [];
    const totalWebelos = bridges.reduce((s, b) => s + (Number(b.estimatedWebelosYouth) || 0), 0);
    const membContact = contacts.find((c) => c.id === 'frontier-membership-chair') || {};
    const growthContact = contacts.find((c) => c.id === 'hmc-unit-growth') || {};
    const toEmails = [membContact.email, growthContact.email].filter(Boolean).join(',');
    const briefTxt = V700.buildWebCrossoverBridgeBrief(appState);
    const gmailUrl = V700.buildGmailComposeUrl({
      to: toEmails,
      subject: `[Frontier District] ${yr} Webelos / Arrow of Light Crossover Camporee Pairings`,
      body: briefTxt,
    });
    const actPool = scopedActs.length ? scopedActs : yrActs;

    const body = `
      <div class="muted">Pair visiting Cub Packs (Webelos / Arrow of Light Dens) with host Scouts BSA Troops for Fall First Aid Meet spectating, Klondike visits, or Spring Camporee — strictly aggregate unit/den counts (<strong>Zero Youth PII</strong>) for <strong>Elizabeth Jane Witters</strong> &amp; <strong>Sarah Sechrist (ext. 1221)</strong>.</div>
      <div style="display:grid;grid-template-columns:1fr 1fr 1.2fr;gap:8px;">
        <input id="v13BrPack_${escapeHtml(drawerId)}" list="v13PacksList_${escapeHtml(drawerId)}" placeholder="Cub Pack (e.g. Pack 412)" />
        <datalist id="v13PacksList_${escapeHtml(drawerId)}">${packsOnly.map((p) => `<option value="${escapeHtml(p.unitLabel)}"></option>`).join('')}</datalist>
        <input id="v13BrTroop_${escapeHtml(drawerId)}" list="v13TroopsList_${escapeHtml(drawerId)}" placeholder="Host Troop (e.g. Troop 415)" />
        <datalist id="v13TroopsList_${escapeHtml(drawerId)}">${troopsOnly.map((t) => `<option value="${escapeHtml(t.unitLabel)}"></option>`).join('')}</datalist>
        <select id="v13BrAct_${escapeHtml(drawerId)}">
          <option value="">District Outdoor Event / Camporee</option>
          ${actPool.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)}</option>`).join('')}
        </select>
      </div>
      <div style="display:grid;grid-template-columns:0.6fr 0.7fr 0.7fr 1.4fr auto;gap:8px;align-items:end;">
        <label class="muted">Dens<input id="v13BrDens_${escapeHtml(drawerId)}" type="number" min="1" max="20" value="1" /></label>
        <label class="muted">Webelos/AOL<input id="v13BrYouth_${escapeHtml(drawerId)}" type="number" min="0" max="200" value="8" /></label>
        <label class="muted">Adults<input id="v13BrAdults_${escapeHtml(drawerId)}" type="number" min="0" max="100" value="3" /></label>
        <label class="muted">Hosting Note (e.g. Saturday Lunch &amp; Patrol Demo)<input id="v13BrNotes_${escapeHtml(drawerId)}" placeholder="Hosting plan (Zero Youth PII)" /></label>
        <button type="button" class="primary" data-v13-add-bridge="${escapeHtml(drawerId)}">+ Pair Units</button>
      </div>
      ${bridges.length === 0 ? `<div class="muted">No Pack-to-Troop crossover camporee pairings logged yet.</div>` : `
        <div style="display:grid;gap:6px;">
          ${bridges.map((b) => {
            const evTitle = (appState.activities || []).find((a) => a.id === b.activityId)?.title || 'District Event';
            const cls = b.status === 'ATTENDED' || b.status === 'CONFIRMED' ? 'good' : 'warn';
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
                <div>
                  <strong>${escapeHtml(b.packLabel)} &rarr; Hosted by ${escapeHtml(b.hostTroopLabel)}</strong> <span class="muted">@ ${escapeHtml(evTitle)}</span>
                  <div class="muted">${Number(b.denCount) || 1} Den(s) • ${Number(b.estimatedWebelosYouth) || 0} Webelos/AOL • ${Number(b.estimatedAdults) || 0} Adults${b.campingNotes ? ` • ${escapeHtml(b.campingNotes)}` : ''}</div>
                </div>
                <div style="display:flex;gap:6px;align-items:center;">
                  <button type="button" class="pill ${cls}" data-v13-cycle-bridge="${escapeHtml(b.id)}" data-drawer="${escapeHtml(drawerId)}">${escapeHtml(b.status || 'PAIRED')} ↻</button>
                  <button type="button" data-v13-del-bridge="${escapeHtml(b.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Gmail Membership Crossover Brief (ext. 1221)</a>
        <button type="button" data-v13-copy-bridge="1">📋 Copy Crossover Brief</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🌉 Webelos / Arrow of Light Crossover Camporee Bridge (ext. 1221)',
      `<span class="pill ${bridges.length ? 'good' : ''}">${bridges.length} Pairing(s)${totalWebelos ? ` • ${totalWebelos} AOL` : ''}</span>`,
      body
    );
  };

  const renderCoLeadPortalDrawerHtml = (drawerId, scopedActs = []) => {
    const cl = appState.coLeadBoard || { boardCode: '', focusedActivityId: '', coLeadRoleLabel: 'Event Co-Lead', isOpen: false, pendingUpdates: [] };
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const focusId = cl.focusedActivityId || pool[0]?.id || '';
    const portalUrl = cl.boardCode ? `${baseOrigin}/?coLeadBoard=${encodeURIComponent(cl.boardCode)}` : '';
    const pendingList = (cl.pendingUpdates || []).filter((p) => (p.status || 'PENDING') === 'PENDING');

    const body = `
      <div class="muted">Delegate <strong>one specific event's</strong> non-PII checklist &amp; Run-of-Show to a trusted Support Team Event Co-Lead (<code>?coLeadBoard=CODE</code>) without exposing district-wide budgets or other events. Co-Lead checkoffs land in your approval inbox below.</div>
      <div style="display:grid;grid-template-columns:1.2fr 1fr auto;gap:8px;align-items:center;">
        <select id="v13CoLeadActSel">
          ${pool.length ? pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === focusId ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'Date TBA')})</option>`).join('') : `<option value="">Add an event first</option>`}
        </select>
        <input id="v13CoLeadRoleInp" maxlength="120" value="${escapeHtml(cl.coLeadRoleLabel || 'Event Co-Lead')}" placeholder="Delegated Role (e.g. Pinewood Derby Co-Lead)" />
        <button type="button" class="primary" id="v13PublishCoLeadBtn" ${pool.length ? '' : 'disabled'}>${cl.isOpen && cl.boardCode ? `Refresh Portal (${escapeHtml(cl.boardCode)})` : 'Open Co-Lead Share Link'}</button>
      </div>
      ${cl.boardCode ? `
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <span class="pill ${cl.isOpen ? 'good' : 'warn'}">${cl.isOpen ? `ACTIVE • ${escapeHtml(cl.boardCode)}` : `CLOSED • ${escapeHtml(cl.boardCode)}`}</span>
          <button type="button" id="v13CopyCoLeadBtn">📋 Copy Co-Lead Link</button>
          ${cl.isOpen ? `<a class="btn-link" href="${escapeHtml(portalUrl)}" target="_blank" rel="noopener noreferrer">Open Co-Lead Portal</a>` : ''}
          ${cl.isOpen ? `<button type="button" id="v13CloseCoLeadBtn">Lock Portal</button>` : ''}
        </div>
      ` : ''}
      <div class="subtile" style="display:grid;gap:8px;">
        <div class="row-between">
          <strong>Chair Approval Inbox (${pendingList.length} Pending Proposal${pendingList.length === 1 ? '' : 's'})</strong>
          <span class="muted">Synced with Pixel &amp; Pixel Watch 4</span>
        </div>
        ${pendingList.length === 0 ? `<div class="muted">No pending Co-Lead updates awaiting your approval.</div>` : pendingList.map((p) => `
          <div class="row-between" style="flex-wrap:wrap;gap:8px;padding:6px 8px;border-radius:8px;background:rgba(255,255,255,0.03);">
            <div>
              <strong>${escapeHtml(p.coLeadName || 'Event Co-Lead')}</strong> • <span class="pill">${escapeHtml(p.itemKind)}</span>
              <div>${escapeHtml(p.summaryText)}</div>
            </div>
            <div style="display:flex;gap:6px;">
              <button type="button" class="emerald" data-v13-approve-cl="${escapeHtml(p.id)}" data-drawer="${escapeHtml(drawerId)}">✓ Approve &amp; Apply</button>
              <button type="button" data-v13-dismiss-cl="${escapeHtml(p.id)}" data-drawer="${escapeHtml(drawerId)}">Dismiss</button>
            </div>
          </div>
        `).join('')}
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🤝 Scoped Single-Event Co-Lead Share Portal &amp; Approval Inbox',
      `<span class="pill ${pendingList.length ? 'warn' : cl.isOpen ? 'good' : ''}">${pendingList.length ? `${pendingList.length} Pending` : cl.isOpen && cl.boardCode ? `OPEN • ${escapeHtml(cl.boardCode)}` : 'Ready'}</span>`,
      body
    );
  };

  const renderUnitOutreachDrawerHtml = (drawerId) => {
    const radar = V700.computeWebUnitOutreachRadar(appState);
    const reachedCount = radar.filter((r) => !r.needsPersonalInvite).length;
    const needsCount = radar.filter((r) => r.needsPersonalInvite).length;
    const commishContact = contacts.find((c) => c.id === 'district-commissioner') || {};
    const briefTxt = V700.buildWebCommissionerOutreachBrief(appState);
    const gmailUrl = V700.buildGmailComposeUrl({
      to: commishContact.email || '',
      subject: `[Frontier District] Roundtable Check-In & 30-Day Unit Outreach Pulse`,
      body: briefTxt,
    });

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">1-tap 2nd-Wednesday Roundtable unit check-ins &amp; 30-day outreach gap radar for District Commissioner <strong>Andrew Rimby</strong> (also controllable from your <strong>Pixel Watch 4</strong> wrist deck!).</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Gmail Pulse to Andrew Rimby</a>
          <button type="button" id="v13CopyOutreachBtn">📋 Copy Commissioner Brief</button>
        </div>
      </div>
      ${radar.length === 0 ? `<div class="muted">Add Frontier Cub Packs or Scouts BSA Troops in 1. Plan &amp; Schedule (or import a Council CSV) to track Roundtable check-ins &amp; 30-day outreach gaps.</div>` : `
        <div style="display:grid;gap:6px;">
          ${radar.map((r) => `
            <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
              <div>
                <strong>${escapeHtml(r.unitLabel)}</strong>
                <span class="muted"> • ${r.lastTouchDate ? `Last touch: ${escapeHtml(r.lastTouchDate)} (${r.daysSinceTouch ?? 0}d ago)` : 'No touchpoint logged yet'}</span>
              </div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                <span class="pill ${r.needsPersonalInvite ? 'warn' : 'good'}">${r.needsPersonalInvite ? 'Needs Invite' : 'Connected ✓'}</span>
                <button type="button" class="emerald" data-v13-touch-unit="${escapeHtml(r.unitLabel)}" data-outcome="CHECKED_IN_RT" data-drawer="${escapeHtml(drawerId)}">✓ RT Check-In</button>
                <button type="button" data-v13-touch-unit="${escapeHtml(r.unitLabel)}" data-outcome="VERBAL_COMMIT" data-drawer="${escapeHtml(drawerId)}">🤝 Commit</button>
                <button type="button" data-v13-touch-unit="${escapeHtml(r.unitLabel)}" data-outcome="LEFT_FLYER" data-drawer="${escapeHtml(drawerId)}">📄 Guide Sent</button>
                <button type="button" data-v13-touch-unit="${escapeHtml(r.unitLabel)}" data-outcome="NEEDS_FOLLOWUP" data-drawer="${escapeHtml(drawerId)}">🔔 Follow-Up</button>
              </div>
            </div>
          `).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '📣 Unit Outreach Touchpoint &amp; Roundtable Check-In Radar (Andrew Rimby)',
      `<span class="pill ${needsCount === 0 && radar.length ? 'good' : needsCount ? 'warn' : ''}">${reachedCount}/${radar.length} Reached (30d)</span>`,
      body
    );
  };

  const renderSlidesDeckDrawerHtml = (drawerId) => {
    const slides = V700.buildWebWidescreenSlideSpecs(appState, rt);
    const lastSlidesUrl = window.__fahLastSlidesUrl || '';
    const gSvg = V700.getGoogleGButtonSvg();

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Generates a 4-slide 16:9 widescreen presentation covering your ${yr} Schedule, Advancement Value, Commissioner Outreach / Webelos Crossover, and Support Team QR Portals directly in <strong>Google Slides</strong> or as a printable 16:9 PDF deck.</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <button type="button" id="v13CreateGoogleSlidesBtn" class="gsi-material-button" style="display:inline-flex;align-items:center;gap:8px;padding:8px 14px;border-radius:10px;border:1px solid #3c5a67;background:#0c222b;color:#f1f8fa;font-weight:700;cursor:pointer;">
            ${gSvg}<span>Export 4-Slide Deck to Google Slides</span>
          </button>
          <button type="button" class="primary" id="v13PrintSlideDeckBtn">🖨️ Print / Save 16:9 Widescreen PDF</button>
          ${lastSlidesUrl ? `<a class="btn-link primary" href="${escapeHtml(lastSlidesUrl)}" target="_blank" rel="noopener noreferrer">Open Google Slides</a>` : ''}
        </div>
      </div>
      <div id="slidesResultNotice" class="alert-banner" role="alert" style="display:none;"></div>
      <div class="grid-2">
        ${slides.map((sl) => `
          <div class="subtile">
            <div class="eyebrow">Slide ${sl.slideNumber} • ${escapeHtml(sl.eyebrow)}</div>
            <strong>${escapeHtml(sl.title)}</strong>
            <ul style="margin:6px 0 0;padding-left:18px;font-size:12.5px;" class="muted">
              ${sl.bullets.slice(0, 4).map((b) => `<li>${escapeHtml(b)}</li>`).join('')}
            </ul>
          </div>
        `).join('')}
      </div>
    `;
    return drawerHtml(
      drawerId,
      '📽️ 1-Click Google Slides &amp; 16:9 Widescreen Roundtable Deck Exporter',
      `<span class="pill good">Google Slides + 16:9 PDF</span>`,
      body
    );
  };

  const renderVolunteerThankYouDrawerHtml = (drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : yrActs;
    const selKey = `__fahV13ThanksAct_${drawerId}`;
    const chosenAct = pool.find((a) => a.id === window[selKey]) || pool[0] || null;
    const drafts = V700.buildWebVolunteerThankYouDrafts(appState, chosenAct);
    const allEmails = Array.from(new Set(drafts.map((d) => d.email.trim()).filter((e) => e.includes('@'))));
    const totalHrs = drafts.reduce((s, d) => s + (Number(d.serviceHours) || 0), 0);
    const bccAllUrl = allEmails.length
      ? `https://mail.google.com/mail/?view=cm&fs=1&bcc=${encodeURIComponent(allEmails.join(','))}&su=${encodeURIComponent(`Thank You Frontier District Activities Support Team!`)}&body=${encodeURIComponent(`Thank you to our entire Frontier District Activities Support Team (${drafts.length} volunteers • ${totalHrs} logged service hours) for serving Frontier District Scouts!\n\nYours in Scouting,\n${appState.profile?.name || 'Chad D. Geist'}\nFrontier District Activities Lead`)}`
      : '';

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">1-click personalized post-event volunteer appreciation drafts including each Support Team Scouter's role and official logged service hours.</div>
        ${pool.length > 0 ? `
          <select data-v13-thanks-act="${escapeHtml(drawerId)}" style="max-width:270px;">
            <option value="">All ${yr} Frontier District Events</option>
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === chosenAct?.id ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}
          </select>
        ` : ''}
      </div>
      ${drafts.length === 0 ? `<div class="muted">Confirm Support Team volunteers or log volunteer service hours (+1 Event / +4h) in 1. Plan &amp; Schedule to generate personalized thank-you dispatches.</div>` : `
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          ${bccAllUrl ? `<a class="btn-link primary" href="${escapeHtml(bccAllUrl)}" target="_blank" rel="noopener noreferrer">✉️ BCC Group Thank-You (${allEmails.length})</a>` : ''}
          <button type="button" data-v13-copy-all-thanks="${escapeHtml(drawerId)}">📋 Copy All ${drafts.length} Personalized Letters</button>
        </div>
        <div style="display:grid;gap:6px;">
          ${drafts.map((d) => {
            const indivGmail = V700.buildGmailComposeUrl({ to: d.email, subject: d.subject, body: d.body });
            const smsHref = d.phone
              ? `sms:${encodeURIComponent(String(d.phone).replace(/[^\d+]/g, ''))}?body=${encodeURIComponent(`Hi ${d.volunteerName} — thank you for serving as ${d.roleTitle} (${d.serviceHours}h logged) for Frontier District Scouts! — ${appState.profile?.name || 'Chad Geist'}`)}`
              : '';
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
                <div>
                  <strong>${escapeHtml(d.volunteerName)}</strong> — ${escapeHtml(d.roleTitle)}
                  <div class="muted">Logged Service: <strong>${d.serviceHours}h</strong> across ${d.eventsServedCount} event(s)${d.email ? ` • ${escapeHtml(d.email)}` : ''}</div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap;">
                  <a class="btn-link primary" href="${escapeHtml(indivGmail)}" target="_blank" rel="noopener noreferrer">✉️ Personalized Gmail</a>
                  ${smsHref ? `<a class="btn-link" href="${escapeHtml(smsHref)}">💬 SMS</a>` : ''}
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '💌 Post-Event Volunteer Thank-You &amp; Logged Hours Batch Dispatcher',
      `<span class="pill ${drafts.length ? 'good' : ''}">${drafts.length} Volunteer(s) • ${totalHrs}h</span>`,
      body
    );
  };

  const renderPatchQuoteDrawerHtml = (drawerId) => {
    const quotes = Array.isArray(appState.patchQuoteSheets) ? appState.patchQuoteSheets : [];
    const shopContact = contacts.find((c) => c.id === 'hmc-scout-shop-reg') || {};
    const body = `
      <div class="muted">Compare 50 / 100 / 150 / 250 quantity price breaks with amortized setup &amp; shipping fees, attach a compressed patch artwork proof (&lt;10KB), check the -45d artwork approval gate, and push the winning tier directly into your Scout Shop Procurement Ledger for <strong>Victoria Krott (ext. 1210)</strong>.</div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.1fr 1fr 0.9fr;gap:8px;">
          <input id="v14PqTitle" placeholder="Patch or Trophy Item (e.g. 2027 Pinewood Patch)" />
          <input id="v14PqVendor" placeholder="Vendor Quoted (e.g. Moritz / Stadri)" />
          <select id="v14PqAct">
            <option value="">General / All Frontier Events</option>
            ${yrActs.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'TBD')})</option>`).join('')}
          </select>
        </div>
        <div style="display:grid;grid-template-columns:1.4fr 0.8fr 0.8fr;gap:8px;align-items:center;">
          <input id="v14PqSpec" value="3&quot; 100% embroidered, merrowed border, plastic backing" placeholder="Specs" />
          <input id="v14PqSetup" type="number" min="0" step="0.01" placeholder="Setup/Ship $" />
          <input id="v14PqProofFile" type="file" accept="image/*" title="Optional patch artwork proof image" />
        </div>
        <div style="display:grid;grid-template-columns:repeat(4,1fr) 0.9fr auto;gap:8px;align-items:end;">
          <label class="muted">50 pcs $/ea<input id="v14Pq50" type="number" min="0" step="0.01" placeholder="0.00" /></label>
          <label class="muted">100 pcs $/ea<input id="v14Pq100" type="number" min="0" step="0.01" placeholder="0.00" /></label>
          <label class="muted">150 pcs $/ea<input id="v14Pq150" type="number" min="0" step="0.01" placeholder="0.00" /></label>
          <label class="muted">250 pcs $/ea<input id="v14Pq250" type="number" min="0" step="0.01" placeholder="0.00" /></label>
          <label class="muted">Target Tier
            <select id="v14PqSelTier"><option value="50">50 pcs</option><option value="100" selected>100 pcs</option><option value="150">150 pcs</option><option value="250">250 pcs</option></select>
          </label>
          <button type="button" class="primary" id="v14AddPatchQuoteBtn">+ Save Quote</button>
        </div>
      </div>
      ${quotes.length === 0 ? `<div class="muted">No patch or trophy vendor quotes logged yet.</div>` : `
        <div style="display:grid;gap:10px;">
          ${quotes.map((q) => {
            const act = (appState.activities || []).find((a) => a.id === q.activityId) || null;
            const cutoff = V700.computeWebArtworkCutoffInfo(q, act);
            const sum = V700.computeWebPatchTierSummary(q);
            const brief = V700.buildWebVictoriaPatchQuoteBrief(appState, q);
            const gmailUrl = V700.buildGmailComposeUrl({
              to: shopContact.email || '',
              subject: `[Frontier Patch/Trophy Quote • ${sum.selectedTierQty} pcs] ${q.itemTitle}`,
              body: brief,
            });
            return `
              <div class="subtile" style="display:grid;gap:8px;">
                <div class="row-between" style="flex-wrap:wrap;gap:8px;">
                  <div style="display:flex;gap:10px;align-items:center;">
                    ${String(q.artworkThumbDataUrl || '').startsWith('data:image/')
                      ? `<img src="${escapeHtml(q.artworkThumbDataUrl)}" alt="Patch artwork proof" style="width:52px;height:52px;object-fit:cover;border-radius:10px;border:1px solid var(--border);" />`
                      : ''}
                    <div>
                      <strong>${escapeHtml(q.itemTitle)} • ${escapeHtml(q.vendorName || 'Vendor')}</strong>
                      <div class="muted">${escapeHtml(act ? `${act.title} (${act.targetDate || 'TBD'})` : q.specSummary || '')}</div>
                    </div>
                  </div>
                  <span class="pill ${cutoff.cls}">${escapeHtml(cutoff.badge)}</span>
                </div>
                <div style="overflow-x:auto;">
                  <table style="width:100%;border-collapse:collapse;font-size:12.5px;font-variant-numeric:tabular-nums;">
                    <thead>
                      <tr style="border-bottom:1px solid var(--border);text-align:left;">
                        <th scope="col" style="padding:5px;">Tier</th>
                        <th scope="col" style="padding:5px;">Raw $/ea</th>
                        <th scope="col" style="padding:5px;">Effective $/ea</th>
                        <th scope="col" style="padding:5px;">Total Order</th>
                        <th scope="col" style="padding:5px;">Select</th>
                      </tr>
                    </thead>
                    <tbody>
                      ${sum.tiers.map((t) => `
                        <tr style="border-bottom:1px solid rgba(255,255,255,0.06);">
                          <th scope="row" style="padding:5px;">${t.qty} pcs</th>
                          <td style="padding:5px;">${t.raw > 0 ? `$${t.raw.toFixed(2)}` : '—'}</td>
                          <td style="padding:5px;">${t.raw > 0 ? `$${t.effectiveUnit.toFixed(2)}` : '—'}${t.raw > 0 && t.qty === sum.bestTierQty ? ' <span class="pill good">Best/ea</span>' : ''}</td>
                          <td style="padding:5px;">${t.raw > 0 ? `$${t.totalOrder.toFixed(2)}` : '—'}</td>
                          <td style="padding:5px;">
                            <button type="button" class="${t.qty === sum.selectedTierQty ? 'primary' : ''}" data-v14-pq-tier="${t.qty}" data-id="${escapeHtml(q.id)}" data-drawer="${escapeHtml(drawerId)}">${t.qty === sum.selectedTierQty ? 'Selected ✓' : 'Pick'}</button>
                          </td>
                        </tr>
                      `).join('')}
                    </tbody>
                  </table>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                  <button type="button" class="emerald" data-v14-push-pq="${escapeHtml(q.id)}" data-drawer="${escapeHtml(drawerId)}">🛒 Push Winning Tier to Scout Shop (ext. 1210)</button>
                  <button type="button" data-v14-print-pq="${escapeHtml(q.id)}">🖨️ Print 1-Page Spec PDF</button>
                  <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Email Victoria</a>
                  <button type="button" data-v14-del-pq="${escapeHtml(q.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🎨 Patch &amp; Trophy Vendor Tier-Quote Vault (Victoria Krott ext. 1210)',
      `<span class="pill ${quotes.length ? 'good' : ''}">${quotes.length} Quote(s)</span>`,
      body
    );
  };

  const renderInKindSponsorshipDrawerHtml = (drawerId) => {
    const items = Array.isArray(appState.inKindSponsorships) ? appState.inKindSponsorships : [];
    const totalUsd = items.reduce((s, x) => s + Math.max(0, Number(x.estimatedValueUsd) || 0), 0);
    const body = `
      <div class="muted">Track donated snacks, cracker-barrel supplies, Pinewood lumber, trophies, EMT support, or venue fee waivers coordinated with Development Director <strong>Ann Brugger (ext. 1216)</strong>, and generate a formal 1-Page Donor Thank-You Letter PDF.</div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.2fr 0.9fr 0.9fr 0.7fr;gap:8px;">
          <input id="v14InkDonor" placeholder="Business or Community Donor" />
          <select id="v14InkCat">
            ${V700.WEB_INKIND_CATEGORIES.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}
          </select>
          <select id="v14InkAct">
            <option value="">All Frontier Events</option>
            ${yrActs.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)}</option>`).join('')}
          </select>
          <input id="v14InkVal" type="number" min="0" step="0.01" placeholder="Est. Value $" />
        </div>
        <div style="display:grid;grid-template-columns:0.9fr 1fr 1.3fr auto;gap:8px;">
          <input id="v14InkContact" placeholder="Contact Name (opt)" />
          <input id="v14InkEmail" placeholder="Donor Email (opt)" />
          <input id="v14InkDesc" placeholder="Donated Goods / Waiver Details (e.g. 8 cases apples &amp; cocoa)" />
          <button type="button" class="primary" id="v14AddInKindBtn">+ Log Donation</button>
        </div>
      </div>
      ${items.length === 0 ? `<div class="muted">No in-kind community donations logged yet.</div>` : `
        <div style="display:grid;gap:8px;">
          ${items.map((s) => {
            const act = (appState.activities || []).find((a) => a.id === s.activityId) || null;
            const gmailUrl = V700.buildGmailComposeUrl({
              to: s.contactEmail || '',
              subject: `Thank You from Frontier District Scouting (${s.donorOrBusinessName})`,
              body: V700.buildWebDonorThankYouEmailBody(appState, s),
            });
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
                <div>
                  <strong>${escapeHtml(s.donorOrBusinessName)} • $${(Number(s.estimatedValueUsd) || 0).toFixed(2)}</strong>
                  <div class="muted">${escapeHtml(s.itemDescription)} • ${escapeHtml(act?.title || 'Frontier District')} (${escapeHtml(V700.labelWebInKindCategory(s.contributionCategory))})</div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                  <button type="button" class="pill ${s.status === 'THANKED' ? 'good' : 'warn'}" data-v14-cycle-ink="${escapeHtml(s.id)}" data-drawer="${escapeHtml(drawerId)}">${escapeHtml(s.status || 'RECEIVED')} ↻</button>
                  <button type="button" class="primary" data-v14-print-ink="${escapeHtml(s.id)}">🖨️ Thank-You Letter PDF</button>
                  <a class="btn-link" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Gmail Thank-You</a>
                  <button type="button" data-v14-del-ink="${escapeHtml(s.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🤝 In-Kind Community Donation &amp; Sponsorship Ledger (Ann Brugger ext. 1216)',
      `<span class="pill ${totalUsd > 0 ? 'good' : ''}">$${totalUsd.toFixed(0)} Offset</span>`,
      body
    );
  };

  const renderAnnualFiscalRollupDrawerHtml = (drawerId) => {
    const rep = V700.computeWebAnnualFiscalRollup(appState, yr);
    const acctContact = contacts.find((c) => c.id === 'hmc-accounting') || {};
    const deContact = contacts.find((c) => c.id === 'district-executive') || {};
    const brief = V700.buildWebAnnualFiscalRollupBrief(appState, rep);
    const gmailUrl = V700.buildGmailComposeUrl({
      to: [acctContact.email, deContact.email].filter(Boolean).join(','),
      subject: `[Frontier District] ${rep.cycleYear} Master Activities Fiscal Rollup (ext. 1212)`,
      body: brief,
    });
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">${escapeHtml(rep.healthHeadline)}</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="primary" id="v14PrintFiscalRollupBtn">🖨️ Print 1-Page Fiscal Rollup PDF</button>
          <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Email Linda (1212) &amp; Abby (1233)</a>
          <button type="button" id="v14CopyFiscalRollupBtn">📋 Copy Brief</button>
        </div>
      </div>
      <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(145px,1fr));gap:8px;font-variant-numeric:tabular-nums;">
        <div class="subtile"><div class="muted">Gross Revenue</div><strong>$${rep.totalGrossIncome.toFixed(2)}</strong></div>
        <div class="subtile"><div class="muted">Cash Expenses</div><strong>$${rep.totalCashExpenses.toFixed(2)}</strong></div>
        <div class="subtile"><div class="muted">Net Cash Surplus</div><strong>${rep.netCashSurplus >= 0 ? '+' : '-'}$${Math.abs(rep.netCashSurplus).toFixed(2)}</strong></div>
        <div class="subtile"><div class="muted">In-Kind Offset (1216)</div><strong>$${rep.totalInKindSponsorshipValue.toFixed(2)}</strong></div>
        <div class="subtile"><div class="muted">Carryover Credit (1210)</div><strong>$${rep.totalCarryoverCreditDollars.toFixed(2)}</strong></div>
        <div class="subtile"><div class="muted">Open Reimbursements</div><strong>$${rep.totalUnreimbursedOutOfPocket.toFixed(2)}</strong></div>
      </div>
      <div style="overflow-x:auto;">
        <table style="width:100%;border-collapse:collapse;font-size:12.5px;font-variant-numeric:tabular-nums;">
          <thead>
            <tr style="border-bottom:1px solid var(--border);text-align:left;">
              <th scope="col" style="padding:6px;">Date</th>
              <th scope="col" style="padding:6px;">Event</th>
              <th scope="col" style="padding:6px;">Basis</th>
              <th scope="col" style="padding:6px;">Youth</th>
              <th scope="col" style="padding:6px;">Revenue</th>
              <th scope="col" style="padding:6px;">Cash Exp</th>
              <th scope="col" style="padding:6px;">Net Cash</th>
              <th scope="col" style="padding:6px;">In-Kind</th>
            </tr>
          </thead>
          <tbody>
            ${rep.eventRows.length === 0 ? `<tr><td colspan="8" class="muted" style="padding:8px;">No ${rep.cycleYear} events entered yet.</td></tr>` : rep.eventRows.map((r) => `
              <tr style="border-bottom:1px solid rgba(255,255,255,0.06);">
                <td style="padding:6px;">${escapeHtml(r.targetDate)}</td>
                <th scope="row" style="padding:6px;">${escapeHtml(r.title)}</th>
                <td style="padding:6px;">${r.isActualized ? 'Actual' : 'Projected'}</td>
                <td style="padding:6px;">${r.youthCount}</td>
                <td style="padding:6px;">$${r.grossIncome.toFixed(2)}</td>
                <td style="padding:6px;">$${r.cashExpenses.toFixed(2)}</td>
                <td style="padding:6px;"><strong>${r.netCashSurplus >= 0 ? '+' : '-'}$${Math.abs(r.netCashSurplus).toFixed(2)}</strong></td>
                <td style="padding:6px;">$${r.inKindValue.toFixed(2)}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>
      </div>
    `;
    return drawerHtml(
      drawerId,
      `📈 ${rep.cycleYear} Master District Activities Fiscal Rollup (Linda Preston ext. 1212)`,
      `<span class="pill ${rep.healthCls}">${rep.netCashSurplus >= 0 ? '+' : '-'}$${Math.abs(rep.netCashSurplus).toFixed(0)} Net</span>`,
      body
    );
  };

  const renderVehicleLoadManifestDrawerHtml = (drawerId) => {
    const items = Array.isArray(appState.vehicleLoadManifest) ? appState.vehicleLoadManifest : [];
    const loadedCnt = items.filter((i) => i.loadStage === 'LOADED_IN' || i.loadStage === 'PACKED_OUT').length;
    const packedCnt = items.filter((i) => i.loadStage === 'PACKED_OUT').length;
    const leftAtCamp = items.filter((i) => i.loadStage === 'LOADED_IN').length;
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">2-stage <strong>Load-In</strong> &amp; <strong>Camp Pack-Out</strong> checkoff across your Track Trailer, Pickup Bed, HQ Trunk, and Support Team SUVs — synced with Pixel NFC stickers (<code>FAH1|LOAD|&lt;id&gt;</code>) and <strong>Pixel Watch 4</strong> so zero gear is left behind at camp.</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" id="v14SyncTotesLoadBtn">🔄 Pull My Gear Totes (${(appState.gearTotes || []).length})</button>
          <button type="button" class="primary" id="v14PrintLoadManifestBtn">🖨️ Print 1-Page Load-Plan PDF</button>
          ${items.some((i) => i.loadStage && i.loadStage !== 'STAGED') ? `<button type="button" id="v14ResetLoadStagesBtn">↺ Reset Stages</button>` : ''}
        </div>
      </div>
      <div class="subtile" style="display:grid;grid-template-columns:1.3fr 1fr 0.9fr 1.1fr auto;gap:8px;">
        <input id="v14LoadName" placeholder="Gear / Track Section (e.g. 4-Lane Pinewood Track)" />
        <select id="v14LoadZone">
          ${V700.WEB_VEHICLE_ZONES.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}
        </select>
        <input id="v14LoadDriver" placeholder="Driver (optional)" />
        <input id="v14LoadNotes" placeholder="Tie-down / loading notes" />
        <button type="button" class="primary" id="v14AddLoadItemBtn">+ Add Gear</button>
      </div>
      ${items.length === 0 ? `<div class="muted">No load-plan manifest items yet — click <strong>Pull My Gear Totes</strong> or add your track sections, electronic timer, scale, canopies, and totes above.</div>` : `
        <div style="display:grid;gap:8px;">
          ${items.map((lm) => {
            const stg = lm.loadStage || 'STAGED';
            const pillCls = stg === 'PACKED_OUT' ? 'good' : stg === 'LOADED_IN' ? 'warn' : '';
            const pillLbl = stg === 'PACKED_OUT' ? 'Packed Out from Camp ✓' : stg === 'LOADED_IN' ? 'Loaded to Vehicle ✓' : 'Staged to Load';
            const btnLbl = stg === 'STAGED' ? '🚚 Mark Loaded In ✓' : stg === 'LOADED_IN' ? '🏕️ Mark Packed Out ✓' : '↺ Reset';
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
                <div>
                  <strong>${escapeHtml(lm.itemName)}</strong> • <span class="muted">${escapeHtml(V700.labelWebVehicleZone(lm.vehicleZone, true))}</span>
                  <div class="muted">${[lm.assignedDriver ? `Driver: ${lm.assignedDriver}` : '', lm.weightOrNotes || '', `NFC: FAH1|LOAD|${lm.id}`].filter(Boolean).map(escapeHtml).join(' • ')}</div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                  <span class="pill ${pillCls}">${escapeHtml(pillLbl)}</span>
                  <button type="button" class="emerald" data-v14-step-load="${escapeHtml(lm.id)}" data-drawer="${escapeHtml(drawerId)}">${escapeHtml(btnLbl)}</button>
                  <button type="button" data-v14-del-load="${escapeHtml(lm.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🚚 Vehicle &amp; Track-Trailer 2-Stage Load-Plan Manifest (+ NFC &amp; Watch 4)',
      `<span class="pill ${leftAtCamp > 0 ? 'warn' : items.length ? 'good' : ''}">In ${loadedCnt}/${items.length} • Out ${packedCnt}/${items.length}</span>`,
      body
    );
  };

  const renderCarryoverCreditDrawerHtml = (drawerId, scopedActs = []) => {
    const list = Array.isArray(appState.carryoverCredits) ? appState.carryoverCredits : [];
    const totalUsd = list.reduce((s, c) => s + Math.max(0, Number(c.quantityLeftover) || 0) * Math.max(0, Number(c.unitCostPaid) || 0), 0);
    const pool = scopedActs.length ? scopedActs : yrActs;
    const procItems = Array.isArray(appState.procurementItems) ? appState.procurementItems : [];
    const body = `
      <div class="muted">Log surplus undated patches, patrol streamers, ribbons, or trophies after an event and apply the on-hand carryover quantity directly onto matching Scout Shop orders for <strong>Victoria Krott (ext. 1210)</strong>.</div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.3fr 0.9fr 0.6fr 0.6fr;gap:8px;">
          <input data-v14-co-title="${escapeHtml(drawerId)}" placeholder="Surplus Item (e.g. Undated First Aid Patches)" />
          <select data-v14-co-cat="${escapeHtml(drawerId)}">
            <option value="PATCHES">Undated Event Patches</option>
            <option value="RIBBONS_STREAMERS">Ribbons &amp; Patrol Streamers</option>
            <option value="TROPHIES_MEDALS">Undated Trophies &amp; Medals</option>
            <option value="PROGRAM_KITS">Derby Kits / Program Supplies</option>
          </select>
          <input data-v14-co-qty="${escapeHtml(drawerId)}" type="number" min="1" placeholder="Qty Left" />
          <input data-v14-co-cost="${escapeHtml(drawerId)}" type="number" min="0" step="0.01" placeholder="Unit $" />
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr 1fr auto;gap:8px;">
          <select data-v14-co-act="${escapeHtml(drawerId)}">
            <option value="">Source Event (optional)</option>
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)}</option>`).join('')}
          </select>
          <select data-v14-co-disp="${escapeHtml(drawerId)}">
            <option value="CARRYOVER_NEXT_YEAR">Carry Over to Next Cycle Budget</option>
            <option value="ROUNDTABLE_GIVEAWAY">Roundtable / Ambassador Promo</option>
            <option value="SCOUT_SHOP_CREDIT">Scout Shop Return Credit (ext. 1210)</option>
          </select>
          <input data-v14-co-tote="${escapeHtml(drawerId)}" placeholder="Stored In Tote (e.g. HQ Awards Tote #2)" />
          <button type="button" class="primary" data-v14-add-carry="${escapeHtml(drawerId)}">+ Log Credit</button>
        </div>
      </div>
      ${list.length === 0 ? `<div class="muted">No leftover patch or award carryover credits logged yet.</div>` : `
        <div style="display:grid;gap:8px;">
          ${list.map((c) => {
            const val = Math.max(0, Number(c.quantityLeftover) || 0) * Math.max(0, Number(c.unitCostPaid) || 0);
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
                <div>
                  <strong>${escapeHtml(c.itemTitle)} • ${Number(c.quantityLeftover) || 0} left ($${val.toFixed(2)})</strong>
                  <div class="muted">${escapeHtml(c.disposition || 'CARRYOVER_NEXT_YEAR')}${c.storageToteLabel ? ` • ${escapeHtml(c.storageToteLabel)}` : ''}</div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                  ${procItems.slice(0, 3).map((p) => `
                    <button type="button" class="${c.appliedToProcurementId === p.id ? 'emerald' : ''}" data-v14-apply-carry="${escapeHtml(c.id)}" data-proc-id="${escapeHtml(p.id)}" data-drawer="${escapeHtml(drawerId)}">${c.appliedToProcurementId === p.id ? `✓ Applied: ${escapeHtml(p.title.slice(0, 16))}` : `Apply → ${escapeHtml(p.title.slice(0, 16))}`}</button>
                  `).join('')}
                  <button type="button" data-v14-del-carry="${escapeHtml(c.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🏷️ Leftover Patch &amp; Award Carryover Credit Tracker (ext. 1210)',
      `<span class="pill ${totalUsd > 0 ? 'good' : ''}">$${totalUsd.toFixed(2)} Credit</span>`,
      body
    );
  };

  const renderReimbursementVoucherDrawerHtml = (drawerId) => {
    const mLogs = Array.isArray(appState.mileageLogs) ? appState.mileageLogs : [];
    const openMileage = mLogs.filter((m) => !m.reimbursed);
    const openReceipts = (appState.expenseLedger || []).filter((e) => !e.reimbursed);
    const mileTotal = openMileage.reduce((s, m) => s + Math.max(0, Number(m.miles) || 0) * Math.max(0, Number(m.ratePerMile ?? 0.25) || 0), 0);
    const recTotal = openReceipts.reduce((s, e) => s + Math.max(0, Number(e.amount) || 0), 0);
    const grandOpen = mileTotal + recTotal;
    const acctContact = contacts.find((c) => c.id === 'hmc-accounting') || {};
    const claimant = window.__fahV14Claimant || appState.profile?.name || 'Chad D. Geist';
    const brief = V700.buildWebReimbursementVoucherBrief(appState, claimant, openMileage, openReceipts);
    const gmailUrl = V700.buildGmailComposeUrl({
      to: acctContact.email || '',
      subject: `[Frontier Reimbursement Voucher • $${grandOpen.toFixed(2)}] ${claimant}`,
      body: brief,
    });
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Combines volunteer trip mileage legs (${openMileage.length} open • $${mileTotal.toFixed(2)}) and unreimbursed out-of-pocket receipts (${openReceipts.length} open • $${recTotal.toFixed(2)}) into a signature-ready 1-Page Beaver Family Service Center Reimbursement Voucher PDF for <strong>Linda Preston (ext. 1212)</strong>.</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="primary" id="v14PrintVoucherBtn">🖨️ Print 1-Page Voucher PDF</button>
          <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Email Linda Preston (1212)</a>
          ${grandOpen > 0 ? `<button type="button" class="emerald" id="v14MarkAllReimbursedBtn">✓ Mark Open Claim Paid</button>` : ''}
        </div>
      </div>
      <div class="subtile" style="display:grid;grid-template-columns:1fr 0.8fr 1.2fr 1.1fr 0.55fr 0.55fr auto;gap:8px;">
        <input id="v14MiVol" value="${escapeHtml(claimant)}" placeholder="Claimant Name" />
        <input id="v14MiDate" type="date" value="${escapeHtml(new Date().toISOString().slice(0, 10))}" />
        <input id="v14MiRoute" placeholder="Origin → Destination (e.g. Home → HMSR)" />
        <input id="v14MiPurpose" placeholder="Purpose (e.g. Trailer haul &amp; patch pickup)" />
        <input id="v14MiMiles" type="number" min="0.1" step="0.1" placeholder="Miles" />
        <input id="v14MiRate" type="number" min="0" step="0.01" value="0.25" title="$/mile rate" />
        <button type="button" class="primary" id="v14AddMileageBtn">+ Trip</button>
      </div>
      ${mLogs.length === 0 ? `<div class="muted">No volunteer mileage legs logged yet.</div>` : `
        <div style="display:grid;gap:6px;font-variant-numeric:tabular-nums;">
          ${mLogs.map((m) => {
            const amt = Math.max(0, Number(m.miles) || 0) * Math.max(0, Number(m.ratePerMile ?? 0.25) || 0);
            return `
              <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
                <div>
                  <strong>${escapeHtml(m.date || '')} • ${escapeHtml(m.originToDestination)} (${Number(m.miles || 0).toFixed(1)} mi = $${amt.toFixed(2)})</strong>
                  <div class="muted">${escapeHtml(m.volunteerName || claimant)} • ${escapeHtml(m.purpose || '')}</div>
                </div>
                <div style="display:flex;gap:6px;">
                  <button type="button" class="pill ${m.reimbursed ? 'good' : 'warn'}" data-v14-toggle-mi="${escapeHtml(m.id)}" data-drawer="${escapeHtml(drawerId)}">${m.reimbursed ? 'Paid ✓' : 'Open'}</button>
                  <button type="button" data-v14-del-mi="${escapeHtml(m.id)}" data-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🧾 Volunteer Mileage &amp; Receipt Reimbursement Voucher PDF (ext. 1212)',
      `<span class="pill ${grandOpen > 0 ? 'warn' : 'good'}">$${grandOpen.toFixed(2)} Open</span>`,
      body
    );
  };

  // --- Pixel Watch 4 Pro Field Suite & Voice Lost/Found Companion Drawer ---
  const renderFieldWatchAndQuickLfDrawerHtml = (drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const act = pool.find((a) => a.id === window.__fahV15ActId) ||
      pool.find((a) => a.id === appState.publicEventBoard?.focusedActivityId) ||
      pool[0] || null;
    const actId = act?.id || '';
    const nextRos = act ? V700.evaluateWebNextRunOfShowCountdown(act.runOfShow || []) : null;
    const gateRows = V700.buildWebGateUnitsSummary(appState, act);
    const arrivedCount = gateRows.filter((g) => g.participationStage === 'CHECKED_IN').length;
    const shelterCount = gateRows.filter((g) => g.shelterAccountedFor).length;
    const openLf = (appState.lostAndFoundItems || []).filter((x) => !x.isClaimed);

    const pillHtml = nextRos && nextRos.isWithinFiveMinWindow
      ? `<span class="pill warn">⏰ T-${nextRos.minutesUntil}m Next Block</span>`
      : `<span class="pill ${arrivedCount > 0 ? 'good' : ''}">${arrivedCount}/${gateRows.length} Units • ${openLf.length} #LF</span>`;

    const body = `
      <div style="font-size:12.5px;color:#475569;margin-bottom:10px;">
        Companion HQ console synced with your <strong>Pixel Watch 4 Pro Field Suite</strong> (Rotary Crown Gate Check-In &amp; Shelter Roll-Call, Live NWS Complication &amp; Tile, Simultaneous Multi-Clock Tactile Engine, <code>T-5m</code> Run-of-Show Haptic Tap, 14-Hour Camporee OLED AOD, and Voice <code>#LF-XX</code> Poster). Strictly zero youth PII.
      </div>
      ${pool.length > 1 ? `
        <div class="inline-form" style="margin-bottom:10px;">
          <label for="v15WatchActSel" style="font-size:12px;font-weight:700;">Active Field Event:</label>
          <select id="v15WatchActSel" aria-label="Active Field Event">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === actId ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.monthLabel || '')} ${a.cycleYear || ''})</option>`).join('')}
          </select>
        </div>
      ` : ''}
      ${nextRos ? `
        <div class="meta-box" style="margin-bottom:12px;border-left:4px solid ${nextRos.isWithinFiveMinWindow ? '#d97706' : '#0f766e'};display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
          <div>
            <div style="font-weight:800;font-size:13px;color:${nextRos.isWithinFiveMinWindow ? '#b45309' : '#0f172a'};">
              ⏰ ${nextRos.minutesUntil >= 0 ? `Next Block in ${nextRos.minutesUntil}m` : `In-Window (${Math.abs(nextRos.minutesUntil)}m ago)`}: ${escapeHtml(nextRos.timeLabel)} • ${escapeHtml(nextRos.title)}
            </div>
            <div style="font-size:11.5px;color:#64748b;">
              ${nextRos.ownerRole ? `Lead: ${escapeHtml(nextRos.ownerRole)} • ` : ''}Pixel Watch 4 delivers a gentle 5-minute wrist tap when entering the T-5m window.
            </div>
          </div>
          <button type="button" class="primary" data-v15-ros-done="${escapeHtml(nextRos.blockId)}" data-act-id="${escapeHtml(actId)}">✓ Mark Block Done</button>
        </div>
      ` : `
        <div class="meta-box" style="margin-bottom:12px;font-size:12px;color:#64748b;">
          📋 Add timed Run-of-Show blocks (e.g., <code>8:30 AM</code>, <code>1:15 PM</code>) on your event to arm automatic Pixel Watch 4 <code>T-5m</code> wrist nudges.
        </div>
      `}

      <div class="meta-box" style="margin-bottom:12px;">
        <div style="font-weight:700;font-size:12.5px;margin-bottom:6px;">🎙️ Instant Voice / Phrase Lost &amp; Found Poster (<code>#LF-XX</code> → Watch 4 &amp; Live Unit Board)</div>
        <div class="inline-form">
          <input id="v15LfPhraseInput" aria-label="Lost and found item phrase" placeholder="Say or type e.g. 'Lost green water bottle at Station 2' (Zero Youth PII)" style="flex:2;min-width:220px;" />
          <button type="button" id="v15VoiceLfBtn" data-act-id="${escapeHtml(actId)}">🎙️ Dictate Item</button>
          <button type="button" class="primary" id="v15PostLfBtn" data-act-id="${escapeHtml(actId)}">+ Post #LF-XX</button>
        </div>
        <div id="v15VoiceLfNotice" style="font-size:11.5px;color:#0f766e;margin-top:4px;"></div>
        ${openLf.length > 0 ? `
          <div style="display:flex;flex-wrap:wrap;gap:6px;margin-top:8px;">
            ${openLf.slice(0, 8).map((item) => `
              <span class="pill warn" style="display:inline-flex;align-items:center;gap:6px;">
                <strong>#${escapeHtml(item.itemCode)}</strong> ${escapeHtml(item.description)} <em>(${escapeHtml(item.foundAtZone || 'Field')})</em>
                <button type="button" data-v15-claim-lf="${escapeHtml(item.id)}" style="padding:1px 6px;font-size:11px;border-radius:999px;">✓ Claimed</button>
              </span>
            `).join('')}
          </div>
        ` : ''}
      </div>

      <div style="font-weight:700;font-size:12.5px;margin-bottom:6px;">
        ⌚ Rotary-Synced Unit Gate Check-In &amp; Rain-Shelter Roll-Call (${arrivedCount} On-Site • ${shelterCount} Shelter Safe)
      </div>
      ${gateRows.length === 0 ? `
        <div class="empty-hint">Add your Frontier Packs or Troops in your unit roster to enable 1-tap wrist &amp; HQ gate check-in.</div>
      ` : `
        <div style="overflow-x:auto;">
          <table style="width:100%;border-collapse:collapse;font-size:12.5px;font-variant-numeric:tabular-nums;">
            <thead>
              <tr style="border-bottom:1.5px solid #cbd5e1;text-align:left;">
                <th scope="col" style="padding:6px 4px;">Unit</th>
                <th scope="col" style="padding:6px 4px;">Gate Status</th>
                <th scope="col" style="padding:6px 4px;">Headcount</th>
                <th scope="col" style="padding:6px 4px;">Gate Check-In</th>
                <th scope="col" style="padding:6px 4px;">Shelter Roll-Call</th>
              </tr>
            </thead>
            <tbody>
              ${gateRows.map((g) => {
                const isArrived = g.participationStage === 'CHECKED_IN';
                return `
                  <tr style="border-bottom:1px solid #e2e8f0;">
                    <th scope="row" style="padding:6px 4px;font-weight:700;">${escapeHtml(g.unitLabel)}</th>
                    <td style="padding:6px 4px;"><span class="pill ${isArrived ? 'good' : ''}">${isArrived ? 'On-Site ✓' : escapeHtml(g.participationStage)}</span></td>
                    <td style="padding:6px 4px;">${g.youthCount}Y / ${g.adultCount}A</td>
                    <td style="padding:6px 4px;">
                      <div style="display:flex;gap:4px;flex-wrap:wrap;">
                        <button type="button" class="${isArrived ? '' : 'primary'}" data-v15-gate-unit="${escapeHtml(g.unitId)}" data-unit-label="${escapeHtml(g.unitLabel)}" data-arrived="${isArrived ? '1' : '0'}" data-act-id="${escapeHtml(actId)}" style="padding:3px 8px;font-size:11.5px;">${isArrived ? 'Reset' : '✓ Arrived'}</button>
                        <button type="button" data-v15-gate-y="${escapeHtml(g.unitId)}" data-unit-label="${escapeHtml(g.unitLabel)}" data-act-id="${escapeHtml(actId)}" style="padding:3px 7px;font-size:11.5px;">+1Y</button>
                        <button type="button" data-v15-gate-a="${escapeHtml(g.unitId)}" data-unit-label="${escapeHtml(g.unitLabel)}" data-act-id="${escapeHtml(actId)}" style="padding:3px 7px;font-size:11.5px;">+1A</button>
                      </div>
                    </td>
                    <td style="padding:6px 4px;">
                      <button type="button" class="pill ${g.shelterAccountedFor ? 'good' : 'warn'}" data-v15-shelter-unit="${escapeHtml(g.unitLabel)}" data-act-id="${escapeHtml(actId)}">${g.shelterAccountedFor ? '⛈️ Safe ✓' : '⛈️ Mark Safe'}</button>
                    </td>
                  </tr>
                `;
              }).join('')}
            </tbody>
          </table>
        </div>
      `}
    `;

    return drawerHtml(
      drawerId,
      '⌚ Pixel Watch 4 Field Command, Gate Check-In &amp; Voice Lost/Found',
      pillHtml,
      body
    );
  };

  // --- 8-Up Foldable Pocket Trail-Pass PDF Printer (2. Safety & Setup) ---
  const renderEightUpPocketTrailPassDrawerHtml = (drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const act = pool.find((a) => a.id === window.__fahV16PassActId) ||
      pool.find((a) => a.id === appState.publicEventBoard?.focusedActivityId) ||
      pool[0] || null;
    const actId = act?.id || '';
    const rosCount = (act?.runOfShow || []).length;
    const body = `
      <div class="muted">Prints 8 compact foldable Unit Leader Pocket Trail-Passes on a single 8.5&quot;×11&quot; Letter sheet (with dashed cut &amp; fold guides) containing your event's Run-of-Show, rotation groups, tactical venue pins, rain shelter, FRS radio channels (<code>Ch 1 HQ • Ch 3 Medical</code>), and live <code>?eventBoard=CODE</code> QR code.</div>
      ${pool.length > 1 ? `
        <div class="inline-form">
          <label for="v16PocketPassActSel" style="font-size:12px;font-weight:700;">Target Event:</label>
          <select id="v16PocketPassActSel" aria-label="Target event for pocket passes">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === actId ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || a.cycleYear || '')})</option>`).join('')}
          </select>
        </div>
      ` : ''}
      <div class="meta-box">
        <div><strong>${escapeHtml(act?.title || 'Add or select an event')}</strong> • ${escapeHtml(act?.targetDate || String(appState.selectedCycleYear || 2027))} • ${escapeHtml(act?.venue || 'Frontier Venue')}</div>
        <div class="muted" style="margin-top:4px;">Includes ${rosCount} Run-of-Show block(s) • ${appState.rotationConfig?.totalPeriods || 6} Rotation Periods (${appState.rotationConfig?.blockMinutes || 25}m) • ${V700.formatWebParkingShortBadge(appState.parkingTraffic?.status)} • LNT &amp; Patch Handoff Checkboxes</div>
      </div>
      <div>
        <button type="button" class="primary" id="v16PrintPocketPassBtn" data-act-id="${escapeHtml(actId)}">🖨️ Open &amp; Print 8-Up Foldable Pocket Trail-Passes PDF</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🪪 8-Up Foldable Pocket Trail-Pass PDF Printer',
      `<span class="pill good">8 Passes / Sheet</span>`,
      body
    );
  };

  // --- Live Parking Lot Traffic Ticker, Automated Period-Bell Announcer & Red Night Vision (3. Live Ops) ---
  const renderParkingBellNightDrawerHtml = (drawerId) => {
    const pt = appState.parkingTraffic || { status: 'MAIN_LOT_OPEN', note: '', updatedAtLabel: '' };
    const tvCfg = appState.gymTvSignage || { autoCycleEnabled: false, intervalSec: 20, bellChimeEnabled: true, spokenAnnouncerEnabled: true };
    const badgeCls = pt.status === 'DROP_OFF_15M_ONLY' ? 'urgent' : pt.status === 'OVERFLOW_FIELD_ACTIVE' ? 'warn' : 'good';
    const body = `
      <div class="muted">Broadcasts live parking &amp; troop-trailer drop-off status to the top of <code>?eventBoard=&lt;CODE&gt;</code> and Gym-TV, controls hands-free Gym-TV 20s multi-board carousel &amp; spoken period bells, and toggles zero-blue Red-Light Night-Vision mode.</div>
      <div class="meta-box">
        <div style="font-weight:700;font-size:12.5px;margin-bottom:6px;">🚗 Live Parking Lot &amp; Trailer Drop-Off Traffic Status</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
          ${V700.WEB_PARKING_STATUSES.map((code) => `
            <button type="button" class="${pt.status === code ? 'primary' : ''}" data-v16-park-status="${escapeHtml(code)}">${escapeHtml(V700.formatWebParkingShortBadge(code))}</button>
          `).join('')}
        </div>
        <div class="inline-form">
          <input id="v16ParkNoteInput" aria-label="Parking arrival note" value="${escapeHtml(pt.note || '')}" placeholder="Optional arrival note (e.g. Troop trailers stage in North Field — follow OA crew)" style="flex:2;min-width:220px;" />
          <button type="button" id="v16SaveParkNoteBtn">Save Note</button>
        </div>
      </div>

      <div class="meta-box">
        <div style="font-weight:700;font-size:12.5px;margin-bottom:6px;">📺 Autonomous 20s Gym-TV Carousel &amp; 🔔 Spoken Period-Bell Announcer</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <button type="button" class="${tvCfg.autoCycleEnabled ? 'emerald' : ''}" id="v16ToggleTvCarouselBtn">${tvCfg.autoCycleEnabled ? '⏸ Gym-TV 20s Auto-Carousel ON' : '▶ Enable Gym-TV 20s Auto-Carousel'}</button>
          <button type="button" id="v16LaunchAutoGymTvBtn" class="primary">📺 Launch Autonomous Gym-TV Now</button>
          <button type="button" id="v16TwoMinWarnBtn">⚠️ Ring 2-Min Warning</button>
          <button type="button" id="v16RingPeriodBellBtn">🔔 Ring Bell → Next Period (P${((Number(appState.rotationConfig?.activePeriodNumber) || 1) % Math.max(1, Number(appState.rotationConfig?.totalPeriods) || 6)) + 1})</button>
        </div>
      </div>

      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div>
          <strong>🔴 Red-Light Night-Vision Camporee Theme</strong>
          <div class="muted" style="font-size:12px;">True red-on-black zero-blue/zero-green display for evening campfires, night orienteering &amp; cracker-barrels.</div>
        </div>
        <button type="button" id="v16ToggleRedNightBtn" class="${redNightVisionActive ? 'primary' : ''}">${redNightVisionActive ? '🔴 Night Vision ON • Turn Off' : '🔴 Enable Red Night Vision'}</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🚗 Live Parking Ticker, Gym-TV Bell Announcer &amp; Red Night Vision',
      `<span class="pill ${badgeCls}">${escapeHtml(V700.formatWebParkingShortBadge(pt.status))}</span>`,
      body
    );
  };

  // --- Leave-No-Trace (LNT) Site Clearance & Closing Patch Handoff (4. Closeout & Restock) ---
  const renderLntCheckoutDrawerHtml = (drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const act = pool.find((a) => a.id === window.__fahV16LntActId) ||
      pool.find((a) => a.id === appState.publicEventBoard?.focusedActivityId) ||
      pool[0] || null;
    const actId = act?.id || '';
    const sum = V700.summarizeWebLntCheckouts(appState.lntCheckouts || [], actId);
    const pillCls = sum.requestedCount > 0 ? 'warn' : 'good';
    const body = `
      <div class="muted">Units submit 1-tap <code>Campsite / Pit Table Cleared ✓</code> requests on <code>?eventBoard=&lt;CODE&gt;</code> (Zero Youth PII). Verify LNT site clearance here and release closing event patches!</div>
      <div class="inline-form">
        <input id="v16LntUnitInput" aria-label="Pack or Troop unit" placeholder="Unit (e.g. Troop 415)" style="max-width:160px;" />
        <input id="v16LntZoneInput" aria-label="Campsite or Pit Table zone" placeholder="Site / Pit Table (e.g. Site 4 Ridge)" style="flex:1;min-width:170px;" />
        <input id="v16LntPatchesInput" aria-label="Patches requested" type="number" min="0" max="500" placeholder="Patches" style="max-width:105px;" />
        <button type="button" class="primary" id="v16AddLntBtn" data-act-id="${escapeHtml(actId)}">+ Log Check-Out</button>
      </div>
      ${sum.scoped.length === 0 ? `
        <div class="empty-hint">No Leave-No-Trace check-out requests yet. Requests submitted by unit leaders on <code>?eventBoard=&lt;CODE&gt;</code> appear here automatically.</div>
      ` : `
        <div style="overflow-x:auto;">
          <table style="width:100%;border-collapse:collapse;font-size:12.5px;font-variant-numeric:tabular-nums;">
            <thead>
              <tr style="border-bottom:1.5px solid var(--border);text-align:left;">
                <th scope="col" style="padding:6px 4px;">Unit</th>
                <th scope="col" style="padding:6px 4px;">Site / Pit Table</th>
                <th scope="col" style="padding:6px 4px;">Patches</th>
                <th scope="col" style="padding:6px 4px;">LNT &amp; Patch Status</th>
                <th scope="col" style="padding:6px 4px;">HQ Action</th>
              </tr>
            </thead>
            <tbody>
              ${sum.scoped.map((item) => {
                const stCls = item.status === 'PATCHES_RELEASED' ? 'good' : item.status === 'LNT_VERIFIED' ? 'warn' : '';
                const nextBtnLbl = item.status === 'REQUESTED'
                  ? '🌲 Verify LNT Clear'
                  : item.status === 'LNT_VERIFIED'
                    ? '🎖️ Release Patches'
                    : '↺ Reopen';
                return `
                  <tr style="border-bottom:1px solid var(--border);">
                    <th scope="row" style="padding:6px 4px;font-weight:700;">${escapeHtml(item.unitLabel)}</th>
                    <td style="padding:6px 4px;">${escapeHtml(item.siteOrTableZone || 'Site')}${item.notes ? `<div class="muted" style="font-size:11px;">${escapeHtml(item.notes)}</div>` : ''}</td>
                    <td style="padding:6px 4px;">${Number(item.patchCountRequested) || 0}</td>
                    <td style="padding:6px 4px;"><span class="pill ${stCls}">${escapeHtml(V700.formatWebLntStatusLabel(item.status))}</span></td>
                    <td style="padding:6px 4px;">
                      <div style="display:flex;gap:6px;flex-wrap:wrap;">
                        <button type="button" class="${item.status === 'PATCHES_RELEASED' ? '' : 'primary'}" data-v16-step-lnt="${escapeHtml(item.id)}">${nextBtnLbl}</button>
                        <button type="button" data-v16-del-lnt="${escapeHtml(item.id)}" aria-label="Remove LNT entry">✕</button>
                      </div>
                    </td>
                  </tr>
                `;
              }).join('')}
            </tbody>
          </table>
        </div>
      `}
    `;
    return drawerHtml(
      drawerId,
      '🌲 Leave-No-Trace Site Check-Out &amp; Closing Patch Handoff',
      `<span class="pill ${pillCls}">${sum.patchesReleasedCount}/${sum.totalUnits} Released</span>`,
      body
    );
  };

  // --- v17.0.0 Wave 9: Offline Natural-Language Quick-Command Bar, Co-Pilot, Monthly Chair Brief, Credential Matcher & Tote QR Stickers ---
  const renderNlCommandBarDrawerHtml = (drawerId) => {
    const lastFeedback = window.__fahV17NlFeedback || '';
    const draft = window.__fahV17NlDraft || '';
    const body = `
      <div class="muted">Type or dictate commands to add events, sign out gear totes/scales, add playbook tasks, log receipts, post <code>#LF-XX</code> items, or update lot parking — parsed 100% locally in 0ms.</div>
      <form id="v17NlCommandForm" class="inline-form" style="align-items:stretch;">
        <input id="v17NlCommandInput" type="search" aria-label="Natural-language chair command" value="${escapeHtml(draft)}" placeholder='e.g. "Add Cub Fall Fest Oct 16 at HMSR" or "Sign out 5oz scale to Pack 412 due March 20"' style="flex:1;min-width:260px;" />
        <button type="button" id="v17NlVoiceBtn" aria-label="Dictate command by voice">🎙️ Speak</button>
        <button type="submit" class="primary">⚡ Run Command</button>
      </form>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        <button type="button" data-v17-nl-tpl="Add Cub Fall Fest Oct 16 at HMSR">+ Event</button>
        <button type="button" data-v17-nl-tpl="Sign out 5oz scale to Pack 412 due March 20">+ Gear Loan</button>
        <button type="button" data-v17-nl-tpl="Add task Order 150 closing patches">+ Playbook Task</button>
        <button type="button" data-v17-nl-tpl="Log receipt $48.50 at Scout Shop for ribbons">+ Receipt</button>
        <button type="button" data-v17-nl-tpl="Lost blue fleece jacket at Dining Hall">+ Lost &amp; Found</button>
      </div>
      ${lastFeedback ? `<div role="status" aria-live="polite" style="padding:8px 10px;border-radius:10px;background:rgba(16,185,129,0.12);border:1px solid rgba(16,185,129,0.35);font-size:12.5px;font-weight:700;">${escapeHtml(lastFeedback)}</div>` : ''}
    `;
    return drawerHtml(drawerId, '⚡ Offline Natural-Language Quick-Command Bar', '<span class="pill good">0ms Local</span>', body);
  };

  const renderDateConflictAndAarCoPilotDrawerHtml = (drawerId, scopedActs = []) => {
    const conflicts = V700.scanAllWebDateConflicts(appState);
    const testDate = window.__fahV17TestDate || '';
    const testTitle = window.__fahV17TestTitle || 'Proposed Frontier Activity';
    const simConflicts = /^\d{4}-\d{2}-\d{2}$/.test(testDate)
      ? V700.analyzeWebDateConflicts(appState, testDate, testTitle)
      : [];
    const aar = V700.analyzeWebMultiYearAarPatterns(appState);
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const targetAct = pool.find((a) => a.id === appState.publicEventBoard?.focusedActivityId) || pool[0] || null;
    const body = `
      <div class="muted">Checks proposed and scheduled dates against <strong>2nd-Wednesday Frontier Roundtable</strong>, major holidays, same-day / <code>±6d</code> district overlaps, and Council's <strong>18-month date-lock window</strong> — plus mines recurring AAR fix patterns.</div>
      <div class="inline-form">
        <label class="muted" style="display:flex;align-items:center;gap:6px;">Test Date:
          <input id="v17CoPilotDateInput" type="date" value="${escapeHtml(testDate)}" />
        </label>
        <input id="v17CoPilotTitleInput" aria-label="Draft event title" value="${escapeHtml(testTitle)}" placeholder="Draft Event Title" style="flex:1;min-width:180px;" />
        <button type="button" class="primary" id="v17TestDateBtn">🗓️ Check Proposed Date</button>
      </div>
      ${/^\d{4}-\d{2}-\d{2}$/.test(testDate) ? (
        simConflicts.length === 0
          ? `<div class="pill good" style="display:inline-block;">✓ ${escapeHtml(testDate)} is clear of 2nd-Wed Roundtable, holidays, and existing Frontier District events!</div>`
          : `<div style="display:grid;gap:6px;">${simConflicts.map((f) => `<div style="padding:8px 10px;border-radius:10px;background:rgba(245,158,11,0.12);border:1px solid rgba(245,158,11,0.4);font-size:12.5px;"><strong>⚠️ ${escapeHtml(f.headline)}</strong> — ${escapeHtml(f.recommendation)}</div>`).join('')}</div>`
      ) : ''}
      ${conflicts.length > 0 ? `
        <div style="margin-top:6px;">
          <div style="font-weight:800;font-size:12.5px;margin-bottom:6px;">Active Schedule &amp; 18-Month Horizon Alerts (${conflicts.length})</div>
          <div style="display:grid;gap:6px;">
            ${conflicts.slice(0, 6).map((c) => `
              <div style="padding:8px 10px;border-radius:10px;background:var(--bg-elev, rgba(15,23,42,0.5));border:1px solid var(--border);font-size:12.5px;">
                <strong>${escapeHtml(c.activityTitle)} (${escapeHtml(c.targetDate)}) • ${escapeHtml(c.headline)}</strong>
                <div class="muted">${escapeHtml(c.recommendation)}</div>
              </div>
            `).join('')}
          </div>
        </div>
      ` : ''}
      <div style="margin-top:8px;border-top:1px solid var(--border);padding-top:8px;">
        <div style="font-weight:800;font-size:12.5px;margin-bottom:6px;">📊 Multi-Year AAR Pattern &amp; Improvement Analyzer${aar.averageStarRating > 0 ? ` • ${aar.averageStarRating.toFixed(1)}★ Avg (${aar.totalSurveyCount} surveys)` : ''}</div>
        ${aar.topThemes.length === 0
          ? '<div class="empty-hint">No recurring AAR fix themes yet. As you record post-event AAR notes or receive 1–5★ unit surveys on <code>?eventBoard=&lt;CODE&gt;</code>, top trends appear here automatically.</div>'
          : `<div style="display:grid;gap:8px;">${aar.topThemes.slice(0, 4).map((t) => `
              <div style="padding:10px;border-radius:10px;border:1px solid var(--border);">
                <div class="row-between" style="flex-wrap:wrap;gap:6px;">
                  <strong>${escapeHtml(t.themeLabel)} (${t.mentionCount}×)</strong>
                  ${targetAct ? `<button type="button" class="emerald" data-v17-adopt-aar="${escapeHtml(t.suggestedChecklistTask)}" data-act-id="${escapeHtml(targetAct.id)}">+ Adopt into ${escapeHtml(targetAct.title.slice(0, 22))} Playbook</button>` : ''}
                </div>
                ${t.sampleFixes.map((s) => `<div class="muted" style="font-size:12px;">• ${escapeHtml(s)}</div>`).join('')}
              </div>
            `).join('')}</div>`
        }
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🧠 Smart Date-Conflict Detector &amp; Multi-Year AAR Co-Pilot',
      `<span class="pill ${conflicts.length ? 'warn' : 'good'}">${conflicts.length ? `${conflicts.length} Alerts` : '0 Conflicts ✓'}</span>`,
      body
    );
  };

  const renderMonthlyChairBriefDrawerHtml = (drawerId) => {
    const brief = V700.buildWebMonthlyDistrictCommitteeBrief(appState);
    const recipients = (appState.leadershipContacts || [])
      .filter((c) => /Harders|Hinkel|Wertman/i.test(c.personName || c.name || ''))
      .map((c) => c.email)
      .filter((e) => e && e.includes('@'))
      .join(',');
    const mailHref = `mailto:${encodeURIComponent(recipients)}?subject=${encodeURIComponent(`Frontier District Activities Committee Monthly Progress Brief (${new Date().toISOString().slice(0, 10)})`)}&body=${encodeURIComponent(brief)}`;
    const body = `
      <div class="muted">Auto-compiles your 30-day &amp; cycle progress for District Chair <strong>Randy Michael Harders</strong>, Vice-Chair <strong>Mandy Diana Hinkel</strong>, and Frontier DE <strong>Abby Rose Wertman (ext. 1233)</strong>.</div>
      <pre style="white-space:pre-wrap;font-size:12px;line-height:1.45;padding:10px;border-radius:10px;border:1px solid var(--border);max-height:220px;overflow:auto;">${escapeHtml(brief)}</pre>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" id="v17CopyMonthlyBriefBtn">📋 Copy Committee Brief</button>
        <a class="btn-link" href="${escapeHtml(mailHref)}">✉️ Email Chair &amp; Vice-Chair</a>
        <button type="button" class="primary" id="v17PrintMonthlyBriefBtn">🖨️ Print / Save 1-Page Brief PDF</button>
      </div>
    `;
    return drawerHtml(drawerId, '📋 Monthly District Committee Chair Progress Brief (Harders &amp; Hinkel)', '<span class="pill good">1-Tap Brief</span>', body);
  };

  const renderCredentialMatcherDrawerHtml = (drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const act = pool.find((a) => a.id === window.__fahV17CredActId) ||
      pool.find((a) => a.id === appState.publicEventBoard?.focusedActivityId) ||
      pool[0] || null;
    const matches = V700.matchWebCredentialsToStations(appState, act);
    const covered = matches.filter((m) => m.isCovered).length;
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Recommends Support Team adults holding valid <code>YPT</code>, <code>BALOO</code>, <code>IOLS</code>, <code>RANGEMASTER</code>, <code>EMT_WFA</code>, <code>HAZ_WX</code> &amp; <code>STCA_5YR</code> as of event date.</div>
        ${pool.length > 1 ? `
          <select id="v17CredActSel" aria-label="Select event for credential matching">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === act?.id ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}
          </select>
        ` : ''}
      </div>
      <div style="display:grid;gap:8px;">
        ${matches.map((m) => `
          <div style="padding:10px;border-radius:10px;border:1px solid var(--border);">
            <div class="row-between" style="gap:8px;flex-wrap:wrap;">
              <strong>${escapeHtml(m.stationOrRoleLabel)}</strong>
              <span class="pill ${m.isCovered ? 'good' : 'warn'}">${escapeHtml(m.isCovered ? `${m.requiredTag} ✓` : `Needs ${m.requiredTag}`)}</span>
            </div>
            <div class="muted" style="font-size:12px;margin-top:4px;">${escapeHtml(m.recommendation)}</div>
          </div>
        `).join('')}
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🎯 Smart Credential-to-Station Volunteer Matcher',
      `<span class="pill ${covered === matches.length ? 'good' : 'warn'}">${covered}/${matches.length} Covered</span>`,
      body
    );
  };

  const renderVanityAndToteQrDrawerHtml = (drawerId) => {
    const curVanity = appState.vanityBaseUrl || 'https://frontier-activities-hub.cloud.run';
    const cmd = V700.buildWebCloudRunDomainMappingCommand(curVanity);
    const labelCount = Math.min(10, Math.max(1, (appState.gearTotes || []).length + (appState.publicEventBoard?.boardCode ? 1 : 0) + (appState.volunteerShiftBoard?.boardCode ? 1 : 0)));
    const body = `
      <div class="muted">Configure your short <code>.cloud.run</code> QR base domain for printed placards, pocket passes, and weatherproof 10-up (<code>2"×4"</code> Avery 5163/8163) equipment tote &amp; clipboard QR/NFC labels.</div>
      <div class="inline-form">
        <input id="v17VanityUrlInput" aria-label="Short .cloud.run QR domain" value="${escapeHtml(curVanity)}" placeholder="https://frontier-activities-hub.cloud.run" style="flex:1;min-width:240px;" />
        <button type="button" id="v17SaveVanityUrlBtn">💾 Save QR Domain</button>
        <button type="button" id="v17CopyDomainCmdBtn">📋 Copy gcloud Map Cmd</button>
        <button type="button" class="primary" id="v17PrintToteQrSheetBtn">🏷️ Print 10-Up Tote QR Sheet</button>
      </div>
      <div class="muted" style="font-size:11.5px;">Cloud Run mapping command: <code>${escapeHtml(cmd)}</code></div>
    `;
    return drawerHtml(
      drawerId,
      '🏷️ Short .cloud.run URL &amp; Permanent Tote QR Sticker Sheet',
      `<span class="pill good">${labelCount} Labels</span>`,
      body
    );
  };

  const renderCrestAndAllWeatherDrawerHtml = (drawerId) => {
    const studio = appState.crestStudio || {};
    const curEmblem = studio.crestEmblem || '⚜️';
    const curPalette = studio.accentPalette || 'FRONTIER_GOLD';
    const palObj = V700.resolveWebCrestPalette(curPalette);
    const hasArt = Boolean(studio.patchArtDataUrl && String(studio.patchArtDataUrl).startsWith('data:image/'));
    const body = `
      <div class="muted">Customize Frontier District flyer/certificate/binder crests, color accents, and all-weather outdoor touch &amp; contrast ergonomics for winter Klondike gloves or direct midday sun.</div>
      <div class="inline-form" style="margin-top:8px;">
        <button type="button" id="v18DrawerWinterGloveBtn" class="${winterGloveModeActive ? 'primary' : ''}">🧤 Winter-Glove Oversized Touch: ${winterGloveModeActive ? 'ON' : 'OFF'}</button>
        <button type="button" id="v18DrawerSunlightBtn" class="${sunlightMaxContrastActive ? 'primary' : ''}">☀️ Sunlight Max-Contrast: ${sunlightMaxContrastActive ? 'ON' : 'OFF'}</button>
        <button type="button" id="v18DrawerRedNightBtn" class="${redNightVisionActive ? 'primary' : ''}">🔴 Red-Light Night Vision: ${redNightVisionActive ? 'ON' : 'OFF'}</button>
      </div>
      <div class="inline-form" style="margin-top:10px;align-items:center;">
        <span class="muted" style="font-weight:700;">Header Emblem:</span>
        ${(V700.WEB_CREST_EMBLEMS || ['⚜️', '🧭', '🏕️', '🦅', '🏔️', '🔥']).map((em) => `
          <button type="button" data-v18-emblem="${escapeHtml(em)}" class="${curEmblem === em ? 'primary' : ''}" style="min-width:44px;">${escapeHtml(em)}</button>
        `).join('')}
        <select id="v18PaletteSelect" aria-label="Header accent palette">
          ${Object.entries(V700.WEB_CREST_PALETTES || {}).map(([key, info]) => `
            <option value="${escapeHtml(key)}" ${curPalette === key ? 'selected' : ''}>${escapeHtml(info.label)}</option>
          `).join('')}
        </select>
      </div>
      <div class="inline-form" style="margin-top:8px;">
        <input id="v18HeaderTitleInput" aria-label="Custom PDF header title" value="${escapeHtml(studio.headerTitleOverride || '')}" placeholder="FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL" style="flex:1;min-width:230px;" />
        <input id="v18HeaderMottoInput" aria-label="Custom PDF header motto" value="${escapeHtml(studio.headerMotto || '')}" placeholder="Prepared. For Life. • Beaver Family Service Center (610) 926-3406" style="flex:1;min-width:230px;" />
        <button type="button" id="v18SaveCrestStudioBtn">💾 Save Branding</button>
      </div>
      <div class="inline-form" style="margin-top:8px;align-items:center;">
        <label class="muted" for="v18PatchArtInput" style="font-weight:700;">Custom Event Patch Art (PNG/JPG):</label>
        <input type="file" id="v18PatchArtInput" accept="image/*" />
        ${hasArt ? `<button type="button" id="v18ClearPatchArtBtn">🗑️ Clear Patch Art</button>` : ''}
        <button type="button" class="primary" id="v18PrintCrestPosterBtn">🖨️ Preview Branded Event Poster PDF</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🎨 Event Crest Studio &amp; All-Weather Glove / Sunlight Ergonomics',
      `<span class="pill good">${escapeHtml(curEmblem)} ${escapeHtml(palObj.label)}${winterGloveModeActive ? ' • 🧤' : ''}${sunlightMaxContrastActive ? ' • ☀️' : ''}</span>`,
      body
    );
  };

  const renderHallOfHonorAndDinnerDrawerHtml = (drawerId) => {
    const curYr = Number(appState.selectedCycleYear) || 2027;
    const live = V700.computeWebLiveYearImpactRollup(appState, curYr);
    const multi = V700.computeWebMultiYearCumulativeImpact(appState);
    const archives = appState.hallOfHonorArchives || [];
    const spanTxt = multi.trackedYears.length ? `${multi.trackedYears[0]}–${multi.trackedYears[multi.trackedYears.length - 1]}` : `${curYr}`;
    const body = `
      <div class="muted">Preserve Zero-PII multi-year Frontier District impact (<code>2026 → 2030+</code>) and print an <code>8.5"×11"</code> Annual District Dinner Recognition Poster celebrating Packs, Troops, and Support Team volunteers.</div>
      <div class="kpi-grid" style="margin:10px 0;">
        <div class="subtile"><strong>${live.totalEvents}</strong><div class="muted">${curYr} Events</div></div>
        <div class="subtile"><strong>${live.totalUnitsServed}</strong><div class="muted">${curYr} Units Served</div></div>
        <div class="subtile"><strong>${live.totalYouthServed + live.totalAdultsServed}</strong><div class="muted">${curYr} Scouts &amp; Adults</div></div>
        <div class="subtile"><strong>${multi.totalEvents} ev • ${multi.totalVolunteerHours}h</strong><div class="muted">Multi-Year (${escapeHtml(spanTxt)})</div></div>
      </div>
      <div class="inline-form">
        <input id="v18HonorLineInput" aria-label="Top Patrol or Pack honor line" placeholder="Optional honor (e.g. Klondike Honor Sled: Troop 412 Raven Patrol)" style="flex:1;min-width:230px;" />
        <input id="v18HonorHighlightInput" aria-label="Cycle year highlight note" placeholder="Cycle highlight note (Zero Youth PII)" style="flex:1;min-width:210px;" />
        <button type="button" id="v18ArchiveYearBtn">📌 Archive ${curYr} Cycle</button>
        <button type="button" class="primary" id="v18PrintDinnerPosterBtn">🍽️ Print Annual District Dinner Poster PDF</button>
      </div>
      ${archives.length ? `
        <div style="display:grid;gap:6px;margin-top:10px;">
          ${archives.map((rec) => `
            <div class="subtile row-between">
              <div>
                <strong>🏆 ${Number(rec.cycleYear)} Frontier Hall-of-Honor</strong> — ${rec.totalEvents} events • ${rec.totalUnitsServed} units • ${rec.totalYouthServed + rec.totalAdultsServed} Scouts &amp; leaders • ${rec.totalVolunteerHours}h volunteer service
                ${(rec.topPatrolsAndPacks || []).length ? `<div class="muted" style="font-size:12px;">★ ${(rec.topPatrolsAndPacks || []).map(escapeHtml).join(' • ')}</div>` : ''}
                ${rec.highlightNotes ? `<div class="muted" style="font-size:11.5px;"><em>${escapeHtml(rec.highlightNotes)}</em></div>` : ''}
              </div>
              <button type="button" data-v18-del-honor-year="${Number(rec.cycleYear)}">🗑️ Remove</button>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted" style="margin-top:8px;">No archived years pinned yet — click <strong>Archive ${curYr} Cycle</strong> after events conclude to lock your yearly impact snapshot.</div>`}
    `;
    return drawerHtml(
      drawerId,
      '🏆 Multi-Year Frontier Hall-of-Honor &amp; Annual District Dinner Poster',
      `<span class="pill good">${archives.length} Archived Yr(s)</span>`,
      body
    );
  };

  const renderHandoverCapsuleDrawerHtml = (drawerId) => {
    const actsCount = (appState.activities || []).length;
    const venuesCount = (appState.venueDirectory || []).length;
    const totesCount = (appState.gearTotes || []).length;
    const quotesCount = (appState.patchQuoteSheets || []).length;
    const body = `
      <div class="muted">Package custom event playbooks, venue GPS &amp; rain-shelter directory, equipment totes, patch vendor specs, and AAR lessons learned into a 1-tap <code>.fahhandover</code> continuity capsule + print-ready Onboarding Binder PDF for an incoming Frontier Activities Chair or Vice-Chair.</div>
      <div class="inline-form" style="margin-top:8px;">
        <input id="v18IncomingLeadInput" data-v18-incoming-lead aria-label="Incoming Chair or Vice-Chair name" value="${escapeHtml(window.__fahV18IncomingLead || 'Incoming Frontier Activities Lead')}" placeholder="Incoming Activities Chair / Vice-Chair Name" style="flex:1;min-width:220px;" />
        <input id="v18HandoverNotesInput" data-v18-handover-notes aria-label="Outgoing Chair continuity notes" value="${escapeHtml(window.__fahV18HandoverNotes || '')}" placeholder="Continuity notes (Key 3 contacts, trailer keys, date locks)" style="flex:1;min-width:240px;" />
      </div>
      <div class="inline-form" style="margin-top:8px;align-items:center;">
        <button type="button" data-v18-dl-handover="${escapeHtml(drawerId)}">📦 Download .fahhandover Capsule</button>
        <button type="button" class="primary" data-v18-print-handover="${escapeHtml(drawerId)}">🖨️ Print Incoming Chair Handover Binder PDF</button>
        <label class="muted" style="font-weight:700;">Import Capsule / Template:
          <input type="file" data-v18-import-handover="${escapeHtml(drawerId)}" accept=".fahhandover,.fahtemplate,application/json" />
        </label>
      </div>
      <div class="muted" style="font-size:11.5px;margin-top:6px;">Ready to package: <strong>${actsCount}</strong> playbook(s) • <strong>${venuesCount}</strong> venue(s) • <strong>${totesCount}</strong> equipment tote(s) • <strong>${quotesCount}</strong> vendor quote sheet(s) • Zero Youth PII enforced ✓</div>
    `;
    return drawerHtml(
      drawerId,
      '🤝 Incoming Chair / Vice-Chair Handover Capsule (.fahhandover &amp; Binder PDF)',
      `<span class="pill good">${actsCount} Playbooks • ${totesCount} Totes</span>`,
      body
    );
  };

  const renderCrossDistrictTemplateDrawerHtml = (drawerId, candidateActs = []) => {
    const allActs = candidateActs.length ? candidateActs : (appState.activities || []);
    const selId = window.__fahV18TplActId && allActs.some((a) => a.id === window.__fahV18TplActId)
      ? window.__fahV18TplActId
      : (allActs[0]?.id || '');
    const selAct = allActs.find((a) => a.id === selId) || null;
    const body = `
      <div class="muted">Export or import a sanitized <code>.fahtemplate</code> playbook (checklists, Run-of-Show timeline, station rotation timing, and rubric structure <strong>only</strong> — zero unit attendance, zero finances, zero volunteer contacts) for sister Hawk Mountain Council districts (Black Rock DE David McKeown <code>ext. 1217</code>).</div>
      <div class="inline-form" style="margin-top:8px;">
        <select id="v18TemplateActSelect" aria-label="Select event playbook to export as clean template" style="flex:1;min-width:220px;">
          ${allActs.length
            ? allActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === selId ? 'selected' : ''}>${escapeHtml(a.title)} (${a.cycleYear} ${escapeHtml(a.seasonLabel || '')})</option>`).join('')
            : `<option value="">(Add or sync an event first to export its structure)</option>`}
        </select>
        <button type="button" id="v18DownloadCleanTemplateBtn" ${selAct ? '' : 'disabled'}>📤 Download Clean .fahtemplate</button>
        <button type="button" id="v18EmailSisterDistrictTplBtn" ${selAct ? '' : 'disabled'}>✉️ Email Sister District (ext. 1217)</button>
      </div>
      <div class="inline-form" style="margin-top:8px;align-items:center;">
        <label class="muted" for="v18ImportCleanTemplateInput" style="font-weight:700;">Import Sister-District <code>.fahtemplate</code>:</label>
        <input type="file" id="v18ImportCleanTemplateInput" accept=".fahtemplate,application/json" />
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🔄 Sanitized Cross-District Playbook Template Exporter (.fahtemplate)',
      `<span class="pill good">Zero Workspace Data ✓</span>`,
      body
    );
  };

  const renderExpressQrGateAndAveryDrawerHtml = (drawerId, candidateActs = [], includeAvery5160 = true) => {
    const acts = candidateActs.length ? candidateActs : (appState.activities || []);
    const selId = window.__fahV1810ActId && acts.some((a) => a.id === window.__fahV1810ActId)
      ? window.__fahV1810ActId
      : (acts[0]?.id || '');
    const selAct = acts.find((a) => a.id === selId) || acts[0] || null;
    const passes = V700.buildWebUnitExpressGatePasses(appState, selAct);
    const body = `
      <div class="muted">Sub-second camera or USB-barcode check-in for <strong>Unit Express Gate Passes</strong>, <strong>30-Up Avery 5160 Craft/Car # QR stickers</strong>, and <strong>Equipment Totes</strong> (<code>?tote=...</code>) — strictly Zero Youth PII.</div>
      <div class="inline-form" style="margin-top:8px;">
        <select data-v1810-act-sel="${escapeHtml(drawerId)}" aria-label="Target event for Express Gate Passes" style="flex:1;min-width:210px;">
          ${acts.length
            ? acts.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === selAct?.id ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'Date TBD')})</option>`).join('')
            : `<option value="">(Add or sync an event to target check-ins)</option>`}
        </select>
        <button type="button" class="primary" data-v1810-open-cam="${escapeHtml(drawerId)}">📷 Launch Camera QR / Barcode Scanner</button>
      </div>
      <div class="inline-form" style="margin-top:8px;">
        <input data-v1810-quick-token="${escapeHtml(drawerId)}" aria-label="Quick Car # or FAH1 QR token" placeholder="Quick Car # (e.g. 104) or paste FAH1|GATE|..." style="flex:1;min-width:220px;" />
        <button type="button" data-v1810-run-token="${escapeHtml(drawerId)}">Process Scan ✓</button>
        <button type="button" data-v1810-print-passes="${escapeHtml(drawerId)}">🎫 Print Unit Express Gate Passes (${passes.length})</button>
        <button type="button" data-v1810-email-passes="${escapeHtml(drawerId)}">✉️ Email Gate Tickets</button>
      </div>
      ${includeAvery5160 ? `
        <div class="inline-form" style="margin-top:8px;align-items:center;">
          <span class="muted" style="font-weight:700;">30-Up Avery 5160 Craft/Derby QR Labels:</span>
          <input id="v1810AveryStartInput" type="number" min="1" max="9999" value="${Number(window.__fahV1810AveryStart) || 101}" aria-label="Start Craft/Car Number" style="width:92px;" />
          <input id="v1810AveryCountInput" type="number" min="1" max="90" value="${Number(window.__fahV1810AveryCount) || 30}" aria-label="Number of Avery 5160 labels" style="width:84px;" />
          <button type="button" id="v1810PrintAvery5160Btn">🏷️ Print 30-Up Avery 5160 QR Sheet</button>
        </div>
      ` : ''}
    `;
    return drawerHtml(
      drawerId,
      includeAvery5160
        ? '📷 Express QR Gate Scanner, Gate Passes &amp; 30-Up Avery 5160 Stickers'
        : '📷 Express QR Gate &amp; Tote Scanner + Unit Gate-Pass Tickets',
      `<span class="pill good">${passes.length} Gate Pass(es)</span>`,
      body
    );
  };

  const renderUniversalQrAndVolunteerTimeclockDrawerHtml = (drawerId) => {
    const sessions = Array.isArray(appState.volunteerTimeclock) ? appState.volunteerTimeclock : [];
    const activeSessions = sessions.filter((s) => !(Number(s.clockOutEpochMs) > 0));
    const recentClosed = sessions.filter((s) => Number(s.clockOutEpochMs) > 0).slice(0, 5);
    const members = appState.teamMembers || [];
    const body = `
      <div class="muted">Scan Equipment Tote QRs (<code>?tote=...</code>), Gear Loan return QRs, Unit Gate Passes, or <strong>Volunteer Shift Timeclock Badges</strong> on arrival &amp; departure to auto-log service hours for Annual Dinner recognition.</div>
      <div class="inline-form" style="margin-top:8px;">
        <button type="button" class="primary" data-v1810-open-cam="${escapeHtml(drawerId)}">📷 Scan Tote / Loan / Volunteer QR</button>
        <button type="button" id="v1810PrintTimeclockSheetBtn">🖨️ Print Volunteer QR Timeclock Sheet</button>
      </div>
      ${members.length ? `
        <div class="inline-form" style="margin-top:8px;">
          ${members.map((m) => {
            const onShift = activeSessions.some((s) => s.memberId === m.id);
            return `<button type="button" data-v1810-toggle-vol="${escapeHtml(m.id)}" class="${onShift ? 'emerald' : ''}">${onShift ? `🟢 ${escapeHtml(m.name)} (Clock Out)` : `⏱️ ${escapeHtml(m.name)} (${Number(m.serviceHours) || 0}h)`}</button>`;
          }).join('')}
        </div>
      ` : ''}
      <div class="inline-form" style="margin-top:8px;">
        <input id="v1810WalkUpVolNameInput" aria-label="Walk-up adult volunteer name" placeholder="Walk-up Adult Volunteer Name (Clock In / Out)" style="flex:1;min-width:220px;" />
        <button type="button" id="v1810ToggleWalkUpVolBtn">⏱️ Toggle Shift Clock</button>
      </div>
      ${activeSessions.length ? `
        <div style="display:grid;gap:6px;margin-top:8px;">
          ${activeSessions.map((s) => `
            <div class="subtile row-between">
              <span>🟢 <strong>${escapeHtml(s.memberName)}</strong> — Clocked in at ${escapeHtml(V700.formatWebEpochClock(s.clockInEpochMs))}</span>
              <button type="button" data-v1810-clockout-name="${escapeHtml(s.memberName)}">Clock Out ✓</button>
            </div>
          `).join('')}
        </div>
      ` : ''}
      ${recentClosed.length ? `
        <div class="muted" style="margin-top:8px;font-size:12px;">
          Recent Logged Shifts: ${recentClosed.map((s) => `${escapeHtml(s.memberName)} (+${s.creditedHours}h)`).join(' • ')}
        </div>
      ` : ''}
    `;
    return drawerHtml(
      drawerId,
      '📷 Universal Field QR Audit &amp; Volunteer Shift QR Timeclock',
      `<span class="pill ${activeSessions.length ? 'good' : ''}">${activeSessions.length} On Shift</span>`,
      body
    );
  };

  // =========================================================================
  // v18.2.0 — SPECIALIZED CUB & SCOUTS BSA EVENT ENGINES DRAWERS
  // =========================================================================
  const renderDoubleElimBracketDrawerHtml = (drawerId) => {
    const sp = appState.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
    const entries = Array.isArray(sp.entries) ? sp.entries : [];
    const podium = V700.computeWebSpringBracketPodium(sp);
    const byCraft = new Map(entries.map((e) => [e.craftNumber, e]));
    const modeTitle = sp.eventMode === 'SPACE_ROCKET_DERBY' ? '🚀 Space Derby' : '⛵ Raingutter Regatta';
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Auto-seeds Double-Elimination Win &amp; Consolation brackets by Craft # &amp; Pack # (Zero Youth PII), syncs 1-tap Lane 1 / Lane 2 winners with Pixel Watch 4 &amp; Gym-TV, and prints a Landscape Bracket Sheet PDF.</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" class="${sp.eventMode !== 'SPACE_ROCKET_DERBY' ? 'primary' : ''}" data-v1820-de-mode="RAINGUTTER_REGATTA" data-v1820-drawer="${escapeHtml(drawerId)}">⛵ Raingutter Regatta</button>
          <button type="button" class="${sp.eventMode === 'SPACE_ROCKET_DERBY' ? 'primary' : ''}" data-v1820-de-mode="SPACE_ROCKET_DERBY" data-v1820-drawer="${escapeHtml(drawerId)}">🚀 Space Derby</button>
        </div>
      </div>
      <div style="display:grid;grid-template-columns:0.8fr 1fr 0.9fr auto;gap:8px;">
        <input data-v1820-de-craft="${escapeHtml(drawerId)}" aria-label="Craft or Rocket Number" placeholder="Craft # (e.g. R-12)" />
        <input data-v1820-de-unit="${escapeHtml(drawerId)}" aria-label="Pack Number" placeholder="Pack # (e.g. Pack 412)" />
        <select data-v1820-de-rank="${escapeHtml(drawerId)}" aria-label="Cub Scout Rank">${CUB_RANKS.map((r) => `<option>${escapeHtml(r)}</option>`).join('')}</select>
        <button type="button" class="primary" data-v1820-de-add="${escapeHtml(drawerId)}">+ Add Craft</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        <button type="button" class="emerald" data-v1820-de-seed="${escapeHtml(drawerId)}" ${entries.length >= 2 && podium.activeMatches.length === 0 && !podium.isTournamentComplete ? '' : 'disabled'}>⚡ Seed / Next Bracket Round</button>
        <button type="button" data-v1820-de-print="${escapeHtml(drawerId)}">🖨️ Print Landscape Bracket PDF</button>
        ${(sp.matches || []).length ? `<button type="button" data-v1820-de-reset="${escapeHtml(drawerId)}">↺ Reset Heats</button>` : ''}
      </div>
      ${podium.isTournamentComplete && podium.championEntry ? `
        <div class="subtile" style="border:1.5px solid var(--emerald);">
          <strong>🏆 ${modeTitle} Champion: #${escapeHtml(podium.championEntry.craftNumber)} (${escapeHtml(podium.championEntry.unitLabel)})</strong>
          <div class="muted">${podium.runnerUpEntry ? `🥈 Runner-Up: #${escapeHtml(podium.runnerUpEntry.craftNumber)} (${escapeHtml(podium.runnerUpEntry.unitLabel)})` : ''}${podium.thirdPlaceEntry ? ` • 🥉 3rd: #${escapeHtml(podium.thirdPlaceEntry.craftNumber)} (${escapeHtml(podium.thirdPlaceEntry.unitLabel)})` : ''}</div>
        </div>
      ` : ''}
      ${podium.activeMatches.length ? `
        <div class="subtile" style="display:grid;gap:8px;">
          <strong>🏁 Active Lane Heats (${podium.activeMatches.length} Open • Tap Lane 1 or Lane 2 Winner)</strong>
          ${podium.activeMatches.map((m) => `
            <div class="row-between" style="flex-wrap:wrap;gap:8px;">
              <span><strong>Heat #${m.matchNumber}</strong> • R${m.roundNumber} ${escapeHtml(m.bracketSide)}</span>
              <div style="display:flex;gap:6px;flex-wrap:wrap;">
                <button type="button" class="primary" data-v1820-de-win="${escapeHtml(m.craftA)}" data-v1820-de-match="${m.matchNumber}" data-v1820-drawer="${escapeHtml(drawerId)}">Lane 1: #${escapeHtml(m.craftA)} (${escapeHtml(byCraft.get(m.craftA)?.unitLabel || 'Pack')}) ✓</button>
                <button type="button" class="primary" data-v1820-de-win="${escapeHtml(m.craftB)}" data-v1820-de-match="${m.matchNumber}" data-v1820-drawer="${escapeHtml(drawerId)}">Lane 2: #${escapeHtml(m.craftB)} (${escapeHtml(byCraft.get(m.craftB)?.unitLabel || 'Pack')}) ✓</button>
              </div>
            </div>
          `).join('')}
        </div>
      ` : ''}
      ${podium.rankedEntries.length ? `
        <div style="display:grid;gap:6px;">
          ${podium.rankedEntries.slice(0, 10).map((e, idx) => {
            const losses = Number(e.losses) || 0;
            const statusLbl = losses >= 2 ? 'Eliminated' : losses === 1 ? '1-Loss Consolation' : 'Undefeated';
            const cls = losses >= 2 ? '' : losses === 1 ? 'warn' : 'good';
            return `<div class="subtile row-between">
              <span><strong>#${idx + 1} Craft #${escapeHtml(e.craftNumber)}</strong> (${escapeHtml(e.unitLabel)} • ${escapeHtml(e.rankLabel || 'Cub')})</span>
              <span class="pill ${cls}">${Number(e.wins) || 0}W–${losses}L • ${statusLbl}</span>
            </div>`;
          }).join('')}
        </div>
      ` : `<div class="muted">Register 2 or more boats or rockets by Craft # &amp; Pack # above to auto-seed the Double-Elimination bracket.</div>`}
    `;
    return drawerHtml(
      drawerId,
      `${modeTitle} Double-Elimination Win &amp; Consolation Bracket Engine`,
      `<span class="pill ${podium.activeMatches.length ? 'warn' : entries.length ? 'good' : ''}">${entries.length} Craft • ${(sp.matches || []).length} Heats</span>`,
      body
    );
  };

  const renderFishingDerbyDrawerHtml = (drawerId) => {
    const catches = Array.isArray(appState.fishingCatches) ? appState.fishingCatches : [];
    const boards = V700.computeWebFishingDerbyLeaderboards(catches);
    const tabKey = window.__fahV1820FishTab || 'LONGEST';
    const activeRows = tabKey === 'MOST'
      ? boards.byMostCaught
      : tabKey === 'VARIETY'
        ? boards.bySpeciesVariety
        : boards.byLongestFish;
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Catch-and-release derby ledger for Outdoor Program (ext. 1225) — logs Unit # &amp; Angler Bib # (Zero Youth PII), species, 0.25&quot; length precision, and live-release verification.</div>
        <button type="button" data-v1820-fish-print="${escapeHtml(drawerId)}">🖨️ Print Fishing Standings PDF</button>
      </div>
      <div style="display:grid;grid-template-columns:1fr 0.85fr 1.15fr 0.75fr auto auto;gap:8px;align-items:center;">
        <input data-v1820-fish-unit="${escapeHtml(drawerId)}" aria-label="Pack or Troop Number" placeholder="Pack / Troop #" />
        <input data-v1820-fish-bib="${escapeHtml(drawerId)}" aria-label="Angler Bib Number" placeholder="Bib # (e.g. A-14)" />
        <select data-v1820-fish-species="${escapeHtml(drawerId)}" aria-label="Fish species">${V700.WEB_FISH_SPECIES.map((s) => `<option value="${escapeHtml(s)}">${escapeHtml(s)}</option>`).join('')}</select>
        <input data-v1820-fish-len="${escapeHtml(drawerId)}" type="number" min="0.25" max="96" step="0.25" value="9.50" aria-label="Length in inches" title="Length in inches (0.25 in steps)" />
        <label class="muted" style="display:inline-flex;align-items:center;gap:4px;font-size:12px;">
          <input type="checkbox" data-v1820-fish-rel="${escapeHtml(drawerId)}" checked /> Released ✓
        </label>
        <button type="button" class="primary" data-v1820-fish-add="${escapeHtml(drawerId)}">+ Log Catch</button>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        <button type="button" class="${tabKey === 'LONGEST' ? 'primary' : ''}" data-v1820-fish-tab="LONGEST" data-v1820-drawer="${escapeHtml(drawerId)}">🏆 Longest Fish</button>
        <button type="button" class="${tabKey === 'MOST' ? 'primary' : ''}" data-v1820-fish-tab="MOST" data-v1820-drawer="${escapeHtml(drawerId)}">🎣 Most Caught</button>
        <button type="button" class="${tabKey === 'VARIETY' ? 'primary' : ''}" data-v1820-fish-tab="VARIETY" data-v1820-drawer="${escapeHtml(drawerId)}">🐟 Multi-Species Variety</button>
      </div>
      ${activeRows.length ? `
        <div style="display:grid;gap:6px;">
          ${activeRows.slice(0, 8).map((r, idx) => `
            <div class="subtile row-between">
              <span><strong>#${idx + 1} Bib #${escapeHtml(r.anglerBibNumber)}</strong> (${escapeHtml(r.unitLabel)}) — Best: ${r.longestInches.toFixed(2)}&quot; ${escapeHtml(r.longestSpecies)}</span>
              <span class="pill good">${r.totalCaught} Caught • ${r.distinctSpeciesCount} Species${r.allReleasedAlive ? ' • Live ✓' : ''}</span>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted">No catches logged yet — enter Unit #, Angler Bib #, species &amp; length above.</div>`}
      ${catches.length ? `
        <div style="display:grid;gap:4px;margin-top:4px;">
          ${catches.slice(0, 6).map((c) => `
            <div class="row-between muted" style="font-size:12px;">
              <span>${escapeHtml(c.loggedAtLabel || 'Logged')} • <strong>Bib #${escapeHtml(c.anglerBibNumber)}</strong> (${escapeHtml(c.unitLabel)}) — ${Number(c.lengthInches || 0).toFixed(2)}&quot; ${escapeHtml(c.species)} ${c.releasedAlive !== false ? '• Released ✓' : ''}</span>
              <button type="button" data-v1820-fish-del="${escapeHtml(c.id)}" data-v1820-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          `).join('')}
        </div>
      ` : ''}
    `;
    return drawerHtml(
      drawerId,
      '🎣 District Catch-and-Release Fishing Derby Ledger (ext. 1225)',
      `<span class="pill ${boards.totalCatches ? 'good' : ''}">${boards.totalCatches} Caught • ${boards.liveReleasePct}% Released</span>`,
      body
    );
  };

  const renderMidwayMatrixDrawerHtml = (drawerId, trackScope) => {
    const classes = (appState.midwayClassrooms || []).filter((c) => (c.track || 'SCOUTS_BSA') === trackScope);
    const totalSeats = classes.reduce((s, c) => s + Math.max(1, Number(c.capacitySeats) || 16), 0);
    const filledSeats = classes.reduce((s, c) => s + Object.values(c.unitSeatAllocations || {}).reduce((a, n) => a + (Number(n) || 0), 0), 0);
    const isCub = trackScope === 'CUB_SCOUTS';
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Coordinate ${isCub ? 'Cub Adventure' : 'Merit Badge'} Midway classrooms with Advancement Chair <strong>Dudley Edward Snyder</strong> — tracks period, pavilion/room, counselor YPT/CBC clearance, prerequisites, and aggregate ${isCub ? 'Pack' : 'Troop'} seat blocks (Zero Youth PII).</div>
        <button type="button" data-v1820-midway-print="${escapeHtml(trackScope)}">🖨️ Print Midway Catalog PDF</button>
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.3fr 1fr 0.9fr 0.6fr;gap:8px;">
          <input data-v1820-mw-title="${escapeHtml(drawerId)}" aria-label="Badge or Adventure Title" placeholder="${isCub ? 'Cub Adventure (e.g. Chef\'s Knife / Bobcat)' : 'Merit Badge (e.g. First Aid / Citizenship)'}" />
          <input data-v1820-mw-period="${escapeHtml(drawerId)}" aria-label="Period window" value="Period 1 (9:00–10:15 AM)" placeholder="Period" />
          <input data-v1820-mw-room="${escapeHtml(drawerId)}" aria-label="Room or Pavilion" value="Pavilion A" placeholder="Room / Pavilion" />
          <input data-v1820-mw-cap="${escapeHtml(drawerId)}" type="number" min="1" max="200" value="16" aria-label="Seat capacity" title="Classroom seat capacity" />
        </div>
        <div style="display:grid;grid-template-columns:1fr 1.3fr auto auto;gap:8px;align-items:center;">
          <input data-v1820-mw-counselor="${escapeHtml(drawerId)}" aria-label="Adult Counselor or Instructor" placeholder="Adult Counselor / Lead Name" />
          <input data-v1820-mw-prereq="${escapeHtml(drawerId)}" aria-label="Prerequisites note" placeholder="Prerequisites / Materials to bring..." />
          <label class="muted" style="display:inline-flex;align-items:center;gap:4px;font-size:12px;">
            <input type="checkbox" data-v1820-mw-ypt="${escapeHtml(drawerId)}" checked /> YPT/CBC ✓
          </label>
          <button type="button" class="primary" data-v1820-mw-add="${escapeHtml(drawerId)}" data-v1820-track="${escapeHtml(trackScope)}">+ Add Class</button>
        </div>
      </div>
      ${classes.length ? `
        <div style="display:grid;gap:8px;">
          ${classes.map((cl) => {
            const allocEntries = Object.entries(cl.unitSeatAllocations || {});
            const filled = allocEntries.reduce((s, [, n]) => s + (Number(n) || 0), 0);
            const cap = Math.max(1, Number(cl.capacitySeats) || 16);
            const open = Math.max(0, cap - filled);
            return `
              <div class="subtile" style="display:grid;gap:6px;">
                <div class="row-between" style="flex-wrap:wrap;gap:6px;">
                  <div>
                    <strong>${escapeHtml(cl.badgeOrAdventureTitle)}</strong> — ${escapeHtml(cl.periodLabel || 'Period 1')} @ ${escapeHtml(cl.roomOrPavilion || 'Pavilion')}
                    <div class="muted">Lead: ${escapeHtml(cl.counselorName || 'TBD')} (${cl.counselorYptCbcVerified !== false ? 'YPT/CBC ✓' : 'Verify YPT/CBC'})${cl.prerequisitesNote ? ` • Prereqs: ${escapeHtml(cl.prerequisitesNote)}` : ''}</div>
                  </div>
                  <div style="display:flex;gap:6px;align-items:center;">
                    <span class="pill ${open === 0 ? 'warn' : 'good'}">${filled}/${cap} Seats (${open} Open)</span>
                    <button type="button" data-v1820-mw-del="${escapeHtml(cl.id)}" data-v1820-drawer="${escapeHtml(drawerId)}">✕</button>
                  </div>
                </div>
                <div class="muted" style="font-size:12px;">Unit Allocations: ${allocEntries.length ? allocEntries.map(([u, n]) => `<strong>${escapeHtml(u)}</strong> (${n})`).join(' • ') : 'No unit seat blocks reserved yet'}</div>
                <div style="display:grid;grid-template-columns:1fr 90px auto;gap:6px;">
                  <input data-v1820-mw-alloc-unit="${escapeHtml(cl.id)}" aria-label="Unit Number for seat block" placeholder="${isCub ? 'Pack # (e.g. Pack 412)' : 'Troop # (e.g. Troop 358)'}" />
                  <input data-v1820-mw-alloc-seats="${escapeHtml(cl.id)}" type="number" min="0" max="${cap}" value="4" aria-label="Seat count (0 removes)" title="Seats to allocate (0 clears)" />
                  <button type="button" data-v1820-mw-alloc-btn="${escapeHtml(cl.id)}" data-v1820-drawer="${escapeHtml(drawerId)}">Save Unit Seats</button>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      ` : `<div class="muted">No ${isCub ? 'Cub Adventure' : 'Merit Badge'} Midway classrooms added yet.</div>`}
    `;
    return drawerHtml(
      drawerId,
      isCub
        ? '🏫 Cub Adventure Midway Classroom &amp; Pack Seat Matrix (Dudley Snyder)'
        : '🏫 Merit Badge Midway Classroom, Counselor YPT &amp; Seat Matrix (Dudley Snyder)',
      `<span class="pill ${classes.length ? 'good' : ''}">${classes.length} Classes • ${filledSeats}/${totalSeats} Seats</span>`,
      body
    );
  };

  const renderCampfireProgramDrawerHtml = (drawerId) => {
    const lineup = [...(appState.campfireProgram || [])].sort((a, b) => (Number(a.orderIndex) || 0) - (Number(b.orderIndex) || 0));
    const doneCnt = lineup.filter((x) => x.performedDone).length;
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Sequence Opening Flags, screened Scouting-appropriate Patrol/Troop Skits &amp; Songs, OA/Award Call-Outs, and Scoutmaster Vespers — syncs live cues to your Pixel Watch 4 &amp; prints an Emcee Script PDF.</div>
        <button type="button" id="v1820PrintCampfireScriptBtn">🖨️ Print Campfire Emcee Script PDF</button>
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.1fr 0.85fr 1.3fr;gap:8px;">
          <select id="v1820CfKindSel" aria-label="Program block type">${V700.WEB_CAMPFIRE_KINDS.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}</select>
          <input id="v1820CfUnitInput" aria-label="Troop or Pack Number" placeholder="Unit # (e.g. Troop 358)" />
          <input id="v1820CfTitleInput" aria-label="Skit, song, or ceremony title" placeholder="Skit / Song / Ceremony Title" />
        </div>
        <div style="display:grid;grid-template-columns:1fr auto auto;gap:8px;align-items:center;">
          <input id="v1820CfNotesInput" aria-label="Emcee cue or props note" placeholder="Emcee intro cue, flashlight/prop notes..." />
          <label class="muted" style="display:inline-flex;align-items:center;gap:4px;font-size:12px;">
            <input type="checkbox" id="v1820CfScreenedChk" checked /> Screened ✓
          </label>
          <button type="button" class="primary" id="v1820AddCampfireBtn" data-v1820-drawer="${escapeHtml(drawerId)}">+ Add to Lineup</button>
        </div>
      </div>
      ${lineup.length ? `
        <div style="display:grid;gap:6px;">
          ${lineup.map((it, idx) => `
            <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
              <div>
                <strong>#${idx + 1} ${it.unitLabel ? `${escapeHtml(it.unitLabel)} — ` : ''}${escapeHtml(it.title)}</strong>
                <div class="muted">${escapeHtml(V700.labelWebCampfireKind(it.itemKind))} • ${it.screenedApproved !== false ? 'Screened ✓' : '⚠️ Needs Skit Screening'}${it.notesOrProps ? ` • Cue: ${escapeHtml(it.notesOrProps)}` : ''}</div>
              </div>
              <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                <button type="button" data-v1820-cf-move="-1" data-v1820-cf-id="${escapeHtml(it.id)}" data-v1820-drawer="${escapeHtml(drawerId)}" ${idx === 0 ? 'disabled' : ''}>↑</button>
                <button type="button" data-v1820-cf-move="1" data-v1820-cf-id="${escapeHtml(it.id)}" data-v1820-drawer="${escapeHtml(drawerId)}" ${idx === lineup.length - 1 ? 'disabled' : ''}>↓</button>
                <button type="button" data-v1820-cf-screen="${escapeHtml(it.id)}" data-v1820-drawer="${escapeHtml(drawerId)}" class="pill ${it.screenedApproved !== false ? 'good' : 'warn'}">${it.screenedApproved !== false ? 'Screened ✓' : 'Unscreened'}</button>
                <button type="button" data-v1820-cf-done="${escapeHtml(it.id)}" data-v1820-drawer="${escapeHtml(drawerId)}" class="${it.performedDone ? 'emerald' : ''}">${it.performedDone ? 'Performed ✓' : 'Mark Done'}</button>
                <button type="button" data-v1820-cf-del="${escapeHtml(it.id)}" data-v1820-drawer="${escapeHtml(drawerId)}">✕</button>
              </div>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted">No campfire acts added yet — build your Camporee Evening Campfire run-order above.</div>`}
    `;
    return drawerHtml(
      drawerId,
      '🔥 Evening Camporee Campfire Run-Order &amp; Skit Screening Builder',
      `<span class="pill ${lineup.length ? 'good' : ''}">${doneCnt}/${lineup.length} Acts</span>`,
      body
    );
  };

  const renderConservationImpactDrawerHtml = (drawerId) => {
    const logs = Array.isArray(appState.conservationLogs) ? appState.conservationLogs : [];
    const impact = V700.computeWebConservationImpact(logs);
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Record aggregate Conservation &amp; Community Good-Turn service metrics by Unit # (Zero Youth PII) and print landscape Unit Good-Turn Service Certificates PDF.</div>
        <button type="button" data-v1820-cons-print="${escapeHtml(drawerId)}">🏅 Print Good-Turn Service Certificates PDF</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <span class="pill good">${impact.participatingUnits} Unit(s) • ${impact.totalVolunteerHours} Service Hrs</span>
        <span class="pill">${impact.totalTrailFeet} ft Trail</span>
        <span class="pill">${impact.totalTrashLbs.toFixed(1)} lbs Trash</span>
        <span class="pill">${impact.totalTreesPlanted} Trees</span>
        <span class="pill">${impact.totalFoodItems} Food Items</span>
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:0.9fr 1.4fr 0.8fr;gap:8px;">
          <input data-v1820-cons-unit="${escapeHtml(drawerId)}" aria-label="Pack or Troop Number" placeholder="Pack / Troop #" />
          <input data-v1820-cons-title="${escapeHtml(drawerId)}" aria-label="Conservation or Service Project Title" placeholder="Service Project (e.g. HMSR Trail Drainage &amp; Litter Sweep)" />
          <input data-v1820-cons-date="${escapeHtml(drawerId)}" type="date" aria-label="Service Date" value="${new Date().toISOString().slice(0, 10)}" />
        </div>
        <div style="display:grid;grid-template-columns:repeat(5,1fr) auto;gap:8px;align-items:end;">
          <label class="muted" style="font-size:11.5px;">Service Hrs<input data-v1820-cons-hrs="${escapeHtml(drawerId)}" type="number" min="0" value="12" /></label>
          <label class="muted" style="font-size:11.5px;">Trail Feet<input data-v1820-cons-trail="${escapeHtml(drawerId)}" type="number" min="0" value="0" /></label>
          <label class="muted" style="font-size:11.5px;">Trash Lbs<input data-v1820-cons-trash="${escapeHtml(drawerId)}" type="number" min="0" step="0.5" value="0" /></label>
          <label class="muted" style="font-size:11.5px;">Trees<input data-v1820-cons-trees="${escapeHtml(drawerId)}" type="number" min="0" value="0" /></label>
          <label class="muted" style="font-size:11.5px;">Food Items<input data-v1820-cons-food="${escapeHtml(drawerId)}" type="number" min="0" value="0" /></label>
          <button type="button" class="primary" data-v1820-cons-add="${escapeHtml(drawerId)}">+ Log Service</button>
        </div>
      </div>
      ${logs.length ? `
        <div style="display:grid;gap:6px;">
          ${logs.map((e) => `
            <div class="subtile row-between" style="flex-wrap:wrap;gap:6px;">
              <div>
                <strong>${escapeHtml(e.unitLabel)} — ${escapeHtml(e.projectTitle)}</strong> (${escapeHtml(e.projectDate || '')})
                <div class="muted">${Number(e.volunteerHours) || 0}h • ${Number(e.trailFeetCleared) || 0} ft trail • ${Number(e.trashLbsRemoved || 0).toFixed(1)} lbs litter • ${Number(e.treesPlanted) || 0} trees • ${Number(e.foodDriveItems) || 0} food items</div>
              </div>
              <button type="button" data-v1820-cons-del="${escapeHtml(e.id)}" data-v1820-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted">No Conservation or Good-Turn Service projects logged yet.</div>`}
    `;
    return drawerHtml(
      drawerId,
      '🌲 Conservation &amp; Community Good-Turn Service Impact Tracker',
      `<span class="pill ${logs.length ? 'good' : ''}">${impact.totalVolunteerHours} Hrs • ${logs.length} Project(s)</span>`,
      body
    );
  };

  // =========================================================================
  // v18.3.0 — 5-DAY DISTRICT DAY CAMP DIRECTOR & SHORT-TERM CAMP (NCAP) DRAWERS
  // =========================================================================
  const renderFiveDayCampPlanAndCrierDrawerHtml = (drawerId) => {
    const week = appState.dayCampWeekPlan || V700.buildDefaultWebDayCampWeekPlan();
    const activeCode = String(week.activeDayCode || 'MON').toUpperCase();
    const dayPlan = V700.getWebCampDayPlan(week, activeCode);
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Extend station rotations across a 5-day (Mon–Fri) camp week with per-day themes, 2-deep Den Walkers, Trading Post windows, lunch shifts, range relays &amp; a printable <strong>1-Page Daily &ldquo;Camp Crier&rdquo; Staff Morning Briefing PDF</strong>.</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" class="emerald" id="v1830PrintCampCrierBtn" data-v1830-drawer="${escapeHtml(drawerId)}">📰 Print 1-Page Camp Crier PDF</button>
          <button type="button" id="v1830Print5DayMatrixBtn" data-v1830-drawer="${escapeHtml(drawerId)}">🗓️ Print 5-Day Master Matrix PDF</button>
        </div>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${V700.WEB_CAMP_WEEKDAYS.map(([code, shortLbl]) => {
          const dp = V700.getWebCampDayPlan(week, code);
          return `<button type="button" class="${activeCode === code ? 'primary' : ''}" data-v1830-camp-day="${escapeHtml(code)}" data-v1830-drawer="${escapeHtml(drawerId)}">${escapeHtml(shortLbl)}${dp.dailyTheme ? ' ✓' : ''}</button>`;
        }).join('')}
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1fr 1.2fr;gap:8px;">
          <input id="v1830CampTitleInput" aria-label="Camp Program Title" value="${escapeHtml(week.campTitle || 'Frontier District Day Camp')}" placeholder="Camp Program Title" />
          <input id="v1830CampThemeInput" aria-label="Daily Theme" value="${escapeHtml(dayPlan.dailyTheme || '')}" placeholder="${escapeHtml(V700.labelWebCampWeekday(activeCode, true))} Daily Theme (e.g. Archery &amp; Rocket Pioneers)" />
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr 1.3fr;gap:8px;">
          <input id="v1830CampTradingInput" aria-label="Trading Post Window" value="${escapeHtml(dayPlan.tradingPostWindow)}" placeholder="Trading Post Window" />
          <input id="v1830CampLunchInput" aria-label="Lunch Shifts Plan" value="${escapeHtml(dayPlan.lunchShiftPlan)}" placeholder="Lunch Shifts" />
          <input id="v1830CampRangeInput" aria-label="Range Relays Focus" value="${escapeHtml(dayPlan.rangeRelayFocus)}" placeholder="Range Relays Focus" />
        </div>
        <div style="display:grid;grid-template-columns:1fr auto;gap:8px;">
          <input id="v1830CampNotesInput" aria-label="Morning Staff Circle Notes" value="${escapeHtml(dayPlan.specialNotes || '')}" placeholder="Morning Staff Circle / Special Notes (Zero Youth PII)..." />
          <button type="button" class="primary" id="v1830SaveDayPlanBtn" data-v1830-drawer="${escapeHtml(drawerId)}">💾 Save ${escapeHtml(V700.labelWebCampWeekday(activeCode))} Plan</button>
        </div>
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <strong>2-Deep Adult Den Walkers for ${escapeHtml(V700.labelWebCampWeekday(activeCode, true))} (Zero Youth PII)</strong>
        <div style="display:grid;grid-template-columns:1.1fr 0.6fr 1fr 1fr auto auto;gap:8px;align-items:center;">
          <input id="v1830DwGroupInput" aria-label="Den Group Label" placeholder="Den Group (e.g. Den 1 Wolves • Pack 412)" />
          <input id="v1830DwColorInput" aria-label="Color Band" value="Gold" placeholder="Band Color" />
          <input id="v1830DwAdult1Input" aria-label="Lead Adult Den Walker" placeholder="Lead Adult Den Walker" />
          <input id="v1830DwAdult2Input" aria-label="2nd Adult Partner" placeholder="2nd Adult Partner" />
          <label class="muted" style="display:inline-flex;align-items:center;gap:4px;font-size:12px;">
            <input type="checkbox" id="v1830DwYptChk" checked /> YPT ✓
          </label>
          <button type="button" class="primary" id="v1830AddDenWalkerBtn" data-v1830-drawer="${escapeHtml(drawerId)}">+ Den Walker</button>
        </div>
        ${dayPlan.denWalkerAssignments.length ? `
          <div style="display:grid;gap:6px;">
            ${dayPlan.denWalkerAssignments.map((w) => `
              <div class="row-between">
                <span><strong>${escapeHtml(w.denGroupLabel)}</strong> [${escapeHtml(w.colorBand || 'Gold')}] — ${escapeHtml(w.walkerAdultName)}${w.twoDeepPartnerName ? ` + ${escapeHtml(w.twoDeepPartnerName)}` : ''} (${w.yptVerified !== false ? 'YPT ✓' : 'Verify YPT'})</span>
                <button type="button" data-v1830-del-walker="${escapeHtml(w.id)}" data-v1830-drawer="${escapeHtml(drawerId)}">✕</button>
              </div>
            `).join('')}
          </div>
        ` : `<div class="muted">No Den Walkers assigned for ${escapeHtml(V700.labelWebCampWeekday(activeCode, true))} yet.</div>`}
      </div>
    `;
    return drawerHtml(
      drawerId,
      '📰 5-Day (Mon–Fri) Master Den-Walker Matrix &amp; 1-Page Camp Crier PDF',
      `<span class="pill good">${escapeHtml(V700.labelWebCampWeekday(activeCode))} • ${dayPlan.denWalkerAssignments.length} Den(s)</span>`,
      body
    );
  };

  const renderDailyDenParityDrawerHtml = (drawerId) => {
    const activeCode = String(appState.dayCampWeekPlan?.activeDayCode || 'MON').toUpperCase();
    const parity = V700.evaluateWebDailyDenParity(appState.dayCampParityLogs || [], activeCode);
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Verifies aggregate Morning Check-In == Early-Release Sign-Out + Afternoon Dismissal per Den/Pack group (Strictly Zero Youth PII).</div>
        <button type="button" id="v1830PrintParityBtn" data-v1830-drawer="${escapeHtml(drawerId)}">🖨️ Print Den Parity Audit PDF</button>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${V700.WEB_CAMP_WEEKDAYS.map(([code, shortLbl]) => `<button type="button" class="${activeCode === code ? 'primary' : ''}" data-v1830-camp-day="${escapeHtml(code)}" data-v1830-drawer="${escapeHtml(drawerId)}">${escapeHtml(shortLbl)}</button>`).join('')}
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.4fr repeat(4,0.65fr);gap:8px;align-items:end;">
          <label class="muted" style="font-size:11.5px;">Den / Pack Group<input id="v1830ParDenInput" placeholder="e.g. Den 2 Bears • Pack 412" /></label>
          <label class="muted" style="font-size:11.5px;">AM Youth<input id="v1830ParAmY" type="number" min="0" value="12" /></label>
          <label class="muted" style="font-size:11.5px;">AM Adults<input id="v1830ParAmA" type="number" min="0" value="2" /></label>
          <label class="muted" style="font-size:11.5px;">Early Out<input id="v1830ParEarlyY" type="number" min="0" value="0" /></label>
          <label class="muted" style="font-size:11.5px;">PM Out<input id="v1830ParPmY" type="number" min="0" value="12" /></label>
        </div>
        <div style="display:grid;grid-template-columns:1fr auto;gap:8px;">
          <input id="v1830ParNoteInput" aria-label="Health Officer Early-Release Timestamp Note" placeholder="Early-Release Timestamp Note (No youth names — e.g. 1:30 PM Parent Handoff @ HQ)" />
          <button type="button" class="primary" id="v1830AddParityBtn" data-v1830-drawer="${escapeHtml(drawerId)}">+ Save Den Parity</button>
        </div>
      </div>
      ${parity.records.length ? `
        <div style="display:grid;gap:6px;">
          ${parity.records.map((r) => `
            <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
              <div>
                <strong>${escapeHtml(r.denOrPackLabel)}</strong> — AM: ${r.morningYouthCount}Y/${r.morningAdultCount}A • Early Out: ${r.earlyReleaseYouthCount}Y • PM Dismissed: ${r.afternoonDismissedYouthCount}/${r.expectedAfternoonYouth}Y
                ${r.earlyReleaseLogNote ? `<div class="muted">Health Lodge Note: ${escapeHtml(r.earlyReleaseLogNote)}</div>` : ''}
              </div>
              <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                <span class="pill ${r.isParityMatched ? 'good' : 'urgent'}">${r.isParityMatched ? `Matched (${r.expectedAfternoonYouth}Y ✓)` : `Diff ${r.youthVariance >= 0 ? `+${r.youthVariance}` : r.youthVariance}`}</span>
                ${!r.isParityMatched ? `<button type="button" class="emerald" data-v1830-par-match="${escapeHtml(r.id)}" data-v1830-drawer="${escapeHtml(drawerId)}">✓ Match PM (${r.expectedAfternoonYouth}Y)</button>` : ''}
                <button type="button" data-v1830-par-del="${escapeHtml(r.id)}" data-v1830-drawer="${escapeHtml(drawerId)}">✕</button>
              </div>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted">No Den/Pack headcount parity rows logged for ${escapeHtml(V700.labelWebCampWeekday(activeCode, true))} yet.</div>`}
    `;
    return drawerHtml(
      drawerId,
      '✅ Zero-PII Daily Den Headcount Parity &amp; Health-Officer Release Audit',
      `<span class="pill ${parity.pillCls}">${escapeHtml(parity.statusBadge)}</span>`,
      body
    );
  };

  const renderHeatIndexHydrationBellDrawerHtml = (drawerId) => {
    const cfg = appState.hydrationBellConfig || {};
    const evalHi = V700.evaluateWebHeatIndexHydrationTier(cfg.observedTempF ?? 82, cfg.observedHumidityPct ?? 55);
    const timerActive = Boolean(window.__fahHydrationTimerId);
    const remSec = Number(window.__fahHydrationRemSec) || ((cfg.intervalMinutes || 30) * 60);
    const body = `
      <div class="subtile">
        <div class="row-between" style="flex-wrap:wrap;gap:6px;">
          <strong>${escapeHtml(evalHi.badge)} • Heat Index ${evalHi.heatIndexF}°F</strong>
          <span class="pill ${evalHi.pillCls}">Every ${cfg.intervalMinutes || 30}m • ${cfg.bellsLoggedToday || 0} Bell(s) Today</span>
        </div>
        <div class="muted" style="margin-top:4px;">${escapeHtml(evalHi.gtssDirective)}</div>
        ${cfg.lastBellRangAtLabel ? `<div class="muted" style="margin-top:3px;">Last Hydration Bell Rang @ <strong>${escapeHtml(cfg.lastBellRangAtLabel)}</strong></div>` : ''}
      </div>
      <div style="display:grid;grid-template-columns:0.65fr 0.65fr 1.6fr auto;gap:8px;align-items:end;">
        <label class="muted" style="font-size:11.5px;">Temp °F<input id="v1830HiTempInput" type="number" min="-10" max="125" value="${cfg.observedTempF ?? 82}" /></label>
        <label class="muted" style="font-size:11.5px;">Humidity %<input id="v1830HiHumInput" type="number" min="5" max="100" value="${cfg.observedHumidityPct ?? 55}" /></label>
        <label class="muted" style="font-size:11.5px;">Water &amp; Shade Stations<input id="v1830HiStationsInput" value="${escapeHtml(cfg.waterStationsNote || '5-Gal Igloos @ HQ Canopy, Archery Pavilion & Craft Shelter')}" /></label>
        <button type="button" class="primary" id="v1830ApplyHiBtn" data-v1830-drawer="${escapeHtml(drawerId)}">Apply HI</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" class="emerald" id="v1830RingHydrationNowBtn" data-v1830-drawer="${escapeHtml(drawerId)}">💧 Ring Hydration Bell + Web PA Now</button>
        <button type="button" id="v1830ToggleHydrationTimerBtn" data-v1830-drawer="${escapeHtml(drawerId)}">${timerActive ? `⏸ Pause Timer (${V700.formatWebDurationMmSs(remSec)})` : `▶ Start ${cfg.intervalMinutes || 30}m Hydration Bell Timer`}</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '💧 Live Heat-Index Hydration Bell &amp; Mandatory Shade/Water-Break Timer',
      `<span class="pill ${evalHi.pillCls}">HI ${evalHi.heatIndexF}°F • ${cfg.bellsLoggedToday || 0} Bells</span>`,
      body
    );
  };

  const renderFiveDaySupplyRationingDrawerHtml = (drawerId) => {
    const activeCode = String(appState.dayCampWeekPlan?.activeDayCode || 'MON').toUpperCase();
    const rows = V700.evaluateWebWeeklySupplyRations(appState.campSupplyRations || [], activeCode);
    const overburnCnt = rows.filter((r) => r.isEarlyWeekOverburn).length;
    const body = `
      <div class="muted">Splits craft kits, range BBs, paper targets &amp; ice across Monday–Friday and recalculates remaining daily safe allowances so Thursday/Friday rotations never run short.</div>
      <div style="display:grid;grid-template-columns:1.1fr 1.3fr 0.65fr 0.65fr auto;gap:8px;align-items:center;">
        <select id="v1830RatCatSel" aria-label="Supply category">${V700.WEB_SUPPLY_RATION_CATEGORIES.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}</select>
        <input id="v1830RatNameInput" aria-label="Consumable supply name" placeholder="Consumable (e.g. Copperhead BBs / Leathercraft Kits)" />
        <input id="v1830RatQtyInput" type="number" min="1" value="100" aria-label="Total 5-day week stock" title="Total week stock" />
        <input id="v1830RatUnitInput" aria-label="Unit of measure" value="kits" placeholder="Unit" />
        <button type="button" class="primary" id="v1830AddRationBtn" data-v1830-drawer="${escapeHtml(drawerId)}">+ Add Stock</button>
      </div>
      ${rows.length ? `
        <div style="display:grid;gap:8px;">
          ${rows.map((r) => `
            <div class="subtile" style="display:grid;gap:6px;">
              <div class="row-between" style="flex-wrap:wrap;gap:6px;">
                <div>
                  <strong>${escapeHtml(r.item.itemName)}</strong>
                  <span class="muted"> — Week Stock: ${r.item.totalWeekStock} ${escapeHtml(r.item.unitOfMeasure)} • Used: ${r.consumedTotal} • Remaining: <strong>${r.remainingStock}</strong> (Safe Future/Day: ${r.safeRemainingPerFutureDay})</span>
                </div>
                <div style="display:flex;gap:6px;align-items:center;">
                  <span class="pill ${r.pillCls}">${escapeHtml(r.statusBadge)}</span>
                  <button type="button" data-v1830-rat-del="${escapeHtml(r.item.id)}" data-v1830-drawer="${escapeHtml(drawerId)}">✕</button>
                </div>
              </div>
              <div style="display:grid;grid-template-columns:repeat(5,1fr);gap:6px;">
                ${V700.WEB_CAMP_WEEKDAYS.map(([dCode, shortLbl]) => {
                  const used = Number((r.item.consumedByDay || {})[dCode]) || 0;
                  return `<label class="muted" style="font-size:11.5px;">${escapeHtml(shortLbl)} (/${r.baseDailyAllowance})
                    <input type="number" min="0" value="${used}" data-v1830-rat-use="${escapeHtml(r.item.id)}" data-v1830-day="${escapeHtml(dCode)}" data-v1830-drawer="${escapeHtml(drawerId)}" />
                  </label>`;
                }).join('')}
              </div>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted">No 5-day rationed consumables added yet.</div>`}
    `;
    return drawerHtml(
      drawerId,
      '🎨 5-Day Craft Kit, Range Ammo &amp; Program Supply Daily Rationing Tracker',
      `<span class="pill ${overburnCnt ? 'warn' : rows.length ? 'good' : ''}">${rows.length} Rationed${overburnCnt ? ` • ${overburnCnt} Overburn` : ''}</span>`,
      body
    );
  };

  const renderNcapShortTermCampVaultDrawerHtml = (drawerId) => {
    const cfg = appState.ncapReadiness || {};
    const evalNcap = V700.evaluateWebNcapReadiness(cfg);
    const checkedSet = new Set(cfg.checkedStandardIds || []);
    const contacts = appState.leadershipContacts || [];
    const coleEmail = contacts.find((c) => c.id === 'hmc-camping-support')?.email || '';
    const andrewEmail = contacts.find((c) => c.id === 'hmc-ceo')?.email || '';
    const toEmails = [coleEmail, andrewEmail].filter(Boolean).join(',');
    const gmailUrl = V700.buildGmailComposeUrl({
      to: toEmails,
      subject: `[Frontier District] NCAP Short-Term & Day Camp Readiness Packet`,
      body: V700.buildWebNcapCouncilEmailBody(appState),
    });

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Tracks Scouting America <code>NCAP</code> Short-Term &amp; Day Camp standards (<code>STCA_5YR</code>, Camp Health Officer, Rangemasters, written EAP &amp; Council sign-off) for <strong>Cole Mitchell (ext. 1218)</strong> &amp; <strong>Andrew Nam (ext. 1225)</strong>.</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" data-v1830-ncap-print="${escapeHtml(drawerId)}">🖨️ Print NCAP Readiness PDF</button>
          <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Gmail Packet (1218 / 1225)</a>
        </div>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${V700.WEB_NCAP_AUTH_STATUSES.map(([code, lbl]) => `<button type="button" class="${(cfg.councilAuthorizationStatus || 'IN_PREP') === code ? 'primary' : ''}" data-v1830-ncap-status="${escapeHtml(code)}" data-v1830-drawer="${escapeHtml(drawerId)}">${escapeHtml(lbl)}</button>`).join('')}
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.2fr 0.8fr 0.8fr;gap:8px;">
          <input data-v1830-ncap-stca="${escapeHtml(drawerId)}" aria-label="STCA or Camp Director Name" value="${escapeHtml(cfg.stcaLeadName || '')}" placeholder="STCA / Camp Director (SQ-403)" />
          <input data-v1830-ncap-cert="${escapeHtml(drawerId)}" aria-label="STCA Certificate Number" value="${escapeHtml(cfg.stcaCertNumber || '')}" placeholder="STCA Cert #" />
          <input data-v1830-ncap-exp="${escapeHtml(drawerId)}" aria-label="STCA Expiration Date" value="${escapeHtml(cfg.stcaExpiresDate || '')}" placeholder="Expires (YYYY-MM-DD)" />
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr 1.2fr;gap:8px;">
          <input data-v1830-ncap-health="${escapeHtml(drawerId)}" aria-label="Camp Health Officer Name" value="${escapeHtml(cfg.campHealthOfficerName || '')}" placeholder="Camp Health Officer (HS-503)" />
          <input data-v1830-ncap-hcred="${escapeHtml(drawerId)}" aria-label="Health Officer Credential" value="${escapeHtml(cfg.healthOfficerCredential || 'EMT / RN / Physician / WFA')}" placeholder="EMT / RN / WFA Credential" />
          <input data-v1830-ncap-range="${escapeHtml(drawerId)}" aria-label="Shooting Sports Rangemasters Summary" value="${escapeHtml(cfg.rangeDirectorSummary || '')}" placeholder="Rangemasters &amp; 1:8 Ratio Summary (PS-214)" />
        </div>
        <div style="display:grid;grid-template-columns:1fr auto;gap:8px;">
          <input data-v1830-ncap-notes="${escapeHtml(drawerId)}" aria-label="Written Camp Plan Notes" value="${escapeHtml(cfg.writtenPlanNotes || '')}" placeholder="Written Camp Plan &amp; Site Notes (Zero Youth PII)..." />
          <button type="button" class="primary" data-v1830-ncap-save="${escapeHtml(drawerId)}">💾 Save NCAP Roster</button>
        </div>
      </div>
      <div class="grid-2">
        ${V700.WEB_NCAP_STANDARDS.map((st) => `
          <label class="subtile" style="display:flex;gap:8px;align-items:flex-start;cursor:pointer;">
            <input type="checkbox" data-v1830-ncap-chk="${escapeHtml(st.id)}" data-v1830-drawer="${escapeHtml(drawerId)}" ${checkedSet.has(st.id) ? 'checked' : ''} style="margin-top:3px;" />
            <div>
              <strong>${escapeHtml(st.code)} • ${escapeHtml(st.title)}</strong>
              <div class="muted" style="font-size:11.5px;">${escapeHtml(st.detail)}</div>
            </div>
          </label>
        `).join('')}
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🏕️ Scouting America NCAP Short-Term &amp; Day Camp Readiness Vault (ext. 1218 &amp; 1225)',
      `<span class="pill ${evalNcap.pillCls}">${evalNcap.completedStandards}/${evalNcap.totalStandards} NCAP (${evalNcap.pctReady}%)</span>`,
      body
    );
  };

  // =========================================================================
  // v19.0.0 — MAJOR PLATFORM UPGRADE I:
  //   Hybrid AI Chair Co-Pilot • Multi-Device HQ Command Room • Offline GeoJSON/GPX
  //   Trail Maps • Live Event-Day Command Pill • Smart Doc OCR • 25-Pt Dress Rehearsal
  // =========================================================================
  const renderLiveCommandPillBannerHtml = () => {
    const pillCfg = appState.liveCommandPill || { enabled: false, activeCountdownSec: 1500 };
    if (!pillCfg.enabled) return '';
    const rotCfg = appState.rotationConfig || {};
    const curPeriod = Number(rotCfg.activePeriodNumber) || 1;
    const totalPeriods = Math.max(1, (rotCfg.stationNames || []).length || 6);
    const heats = appState.derbyAndCheckIn?.perfectNHeats || [];
    const activeHeat = heats.find((h) => !h.completed);
    const remSec = Number(window.__fahLivePillRemSec ?? pillCfg.activeCountdownSec ?? ((Number(rotCfg.blockMinutes) || 25) * 60));
    const running = Boolean(window.__fahLivePillTimerId);
    const hydEval = V700.evaluateWebHeatIndexHydrationTier(
      appState.hydrationBellConfig?.observedTempF ?? 76,
      appState.hydrationBellConfig?.observedHumidityPct ?? 50
    );
    const hqRm = appState.hqCommandRoom || {};
    const connCount = (window.__fahHqConnectedDevices || []).length;
    const blockLabel = activeHeat
      ? `Heat #${activeHeat.heatNumber}/${heats.length}`
      : `Period ${curPeriod}/${totalPeriods}`;
    return `
      <div role="region" aria-label="Event-Day Live Command Pill" style="position:sticky;top:8px;z-index:35;margin-bottom:10px;padding:10px 14px;border-radius:999px;background:linear-gradient(90deg,#082029,#0f3340);border:1.5px solid var(--emerald);box-shadow:0 8px 22px rgba(0,0,0,0.35);display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;">
        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
          <span class="pill good">🟢 LIVE PILL • ${escapeHtml(blockLabel)}</span>
          <strong id="v1900LivePillClock" style="font-variant-numeric:tabular-nums;font-size:15px;">⏱️ ${escapeHtml(V700.formatWebDurationMmSs(remSec))}</strong>
          <span class="pill ${ weatherHold ? 'urgent' : hydEval.pillCls }">${escapeHtml(weatherHold ? '⚡ 30m Weather Hold' : `${hydEval.heatIndexF}°F HI • ${hydEval.badge}`)}</span>
          ${hqRm.isRoomActive && hqRm.roomCode ? `<span class="pill good">📡 ${escapeHtml(hqRm.roomCode)} (${Math.max(1, connCount)} dev)</span>` : ''}
        </div>
        <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
          <button type="button" id="v1900PillToggleTimerBtn">${running ? '⏸ Pause' : '▶ Start'}</button>
          <button type="button" class="primary" id="v1900PillNextBlockBtn">⏭ Next Block</button>
          <button type="button" class="emerald" id="v1900PillRingBellBtn">🔔 PA Bell</button>
          <button type="button" id="v1900PillDismissBtn" aria-label="Close Live Command Pill">✕</button>
        </div>
      </div>
    `;
  };

  const renderHybridAiCoPilotDrawerHtml = (drawerId, scopedActs = []) => {
    const drafts = Array.isArray(appState.aiCoPilotDrafts) ? appState.aiCoPilotDrafts : [];
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const selMode = window.__fahV1900CoPilotMode || 'SCENARIO_AND_THEME';
    const selActId = window.__fahV1900CoPilotActId || pool[0]?.id || '';
    const engineBadge = window.__fahV1900AiEngineLabel || 'Zero-PII Hybrid AI Ready';
    const latest = drafts[0] || null;

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Generates custom event themes, calibrated 100-pt station rubrics, weather packing &amp; tote pull-sheets, zero-deficit budget audits, and Committee minutes — using on-device <strong>Gemini Nano</strong> when available with automatic <strong>Zero-PII local scrubbing</strong> &amp; 100% offline fallback.</div>
        <span class="pill good">${escapeHtml(engineBadge)}</span>
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.2fr 1fr;gap:8px;">
          <select data-v1900-cp-mode="${escapeHtml(drawerId)}" aria-label="Co-Pilot generation mode">
            ${V700.WEB_COPILOT_MODES.map(([code, lbl]) => `<option value="${escapeHtml(code)}" ${selMode === code ? 'selected' : ''}>${escapeHtml(lbl)}</option>`).join('')}
          </select>
          <select data-v1900-cp-act="${escapeHtml(drawerId)}" aria-label="Target event context">
            <option value="">General Workspace Context</option>
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${selActId === a.id ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'Date TBD')})</option>`).join('')}
          </select>
        </div>
        <div style="display:grid;grid-template-columns:1fr auto auto;gap:8px;">
          <input data-v1900-cp-prompt="${escapeHtml(drawerId)}" aria-label="Theme or custom Co-Pilot instructions" value="${escapeHtml(window.__fahV1900CoPilotPrompt || '')}" placeholder="Theme or focus (e.g. Appalachian Mountain Rescue, Space Pioneers, Rainy-Day Backup)..." />
          <button type="button" class="primary" data-v1900-cp-run="${escapeHtml(drawerId)}">✨ Generate Co-Pilot Draft</button>
          <button type="button" class="emerald" data-v1900-cp-adopt-rubric="${escapeHtml(drawerId)}">+ Adopt 100-Pt Rubric</button>
        </div>
      </div>
      ${latest ? `
        <div class="subtile" style="display:grid;gap:6px;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>${escapeHtml(latest.title)}</strong>
            <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
              <span class="pill good">${escapeHtml(latest.engineUsed || 'Zero-PII Co-Pilot')}</span>
              <button type="button" data-v1900-cp-copy="${escapeHtml(latest.id)}">📋 Copy</button>
              <button type="button" data-v1900-cp-print="${escapeHtml(latest.id)}">🖨️ Print PDF</button>
              <button type="button" data-v1900-cp-del="${escapeHtml(latest.id)}" data-v1900-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          </div>
          <pre style="white-space:pre-wrap;font-size:12px;line-height:1.45;margin:0;padding:10px;border-radius:10px;border:1px solid var(--border);max-height:240px;overflow:auto;">${escapeHtml(latest.outputText)}</pre>
        </div>
      ` : `<div class="muted">Select a Co-Pilot mode above and click <strong>✨ Generate Co-Pilot Draft</strong> — all personal names, emails &amp; phone numbers are scrubbed locally before synthesis.</div>`}
    `;
    return drawerHtml(
      drawerId,
      '🤖 Hybrid On-Device AI Chair Co-Pilot (Zero-PII Guardrailed)',
      `<span class="pill good">${drafts.length ? `${drafts.length} Saved` : 'Gemini Nano + Offline'}</span>`,
      body
    );
  };

  const renderMultiDeviceHqRoomDrawerHtml = (drawerId) => {
    const rm = appState.hqCommandRoom || V700.buildDefaultWebHqCommandRoom();
    const pulses = Array.isArray(rm.recentPulses) ? rm.recentPulses : [];
    const connected = Array.isArray(window.__fahHqConnectedDevices) ? window.__fahHqConnectedDevices : [];
    const joinUrl = rm.roomCode
      ? `${baseOrigin}/?hqRoom=${encodeURIComponent(rm.roomCode)}&hqRole=GATE_CHECKIN`
      : '';
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Link 2–12 Support Team devices (<code>Gate</code>, <code>5.00 oz Scale</code>, <code>Pit Table</code>, <code>Chief Judge</code>, <code>Parking</code>, <code>Gym-TV</code>) via live Cloud SSE + local LAN/BroadcastChannel sync (<code>&lt;300ms</code>, Strictly Zero Youth PII).</div>
        <span class="pill ${rm.isRoomActive && rm.roomCode ? 'good' : ''}">${rm.isRoomActive && rm.roomCode ? `LIVE • ${escapeHtml(rm.roomCode)} (${Math.max(1, connected.length)} Online)` : 'Room Standby'}</span>
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:0.9fr 0.6fr 1fr 1fr auto;gap:8px;align-items:center;">
          <input data-v1900-hq-code="${escapeHtml(drawerId)}" aria-label="HQ Command Room Code" value="${escapeHtml(rm.roomCode || '')}" placeholder="Room (e.g. HQ-FRNT19)" />
          <input data-v1900-hq-pin="${escapeHtml(drawerId)}" aria-label="4-Digit Room PIN" value="${escapeHtml(rm.roomPin || '1900')}" placeholder="PIN" />
          <select data-v1900-hq-role="${escapeHtml(drawerId)}" aria-label="This device role">
            ${V700.WEB_HQ_DEVICE_ROLES.map(([code, lbl]) => `<option value="${escapeHtml(code)}" ${(rm.myRole || 'CHAIR_HQ') === code ? 'selected' : ''}>${escapeHtml(lbl)}</option>`).join('')}
          </select>
          <input data-v1900-hq-dev="${escapeHtml(drawerId)}" aria-label="Device nickname" value="${escapeHtml(rm.myDeviceLabel || 'Chair HQ Console')}" placeholder="Device Label" />
          <button type="button" class="primary" data-v1900-hq-toggle="${escapeHtml(drawerId)}">${rm.isRoomActive && rm.roomCode ? '⏸ Pause Room' : '📡 Open / Join HQ Room'}</button>
        </div>
        ${rm.roomCode ? `
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <button type="button" data-copy-judge="${escapeHtml(joinUrl)}">📋 Copy Crew Join Link (${escapeHtml(rm.roomCode)})</button>
            <span class="muted" style="font-size:12px;">Connected Stations: ${connected.length ? connected.map((c) => `<strong>${escapeHtml(c.deviceLabel)}</strong> (${escapeHtml(c.role)})`).join(' • ') : 'This HQ Console (ready for crew)'}</span>
          </div>
        ` : ''}
      </div>
      <div class="subtile" style="display:grid;gap:8px;">
        <strong>⚡ Broadcast Instant Field Update to All Connected Screens (&lt;300ms)</strong>
        <div style="display:grid;grid-template-columns:1.1fr 1fr 0.7fr 1.2fr auto;gap:8px;align-items:center;">
          <select data-v1900-pulse-kind="${escapeHtml(drawerId)}" aria-label="Field update kind">
            ${V700.WEB_HQ_PULSE_KINDS.map(([code, lbl]) => `<option value="${escapeHtml(code)}">${escapeHtml(lbl)}</option>`).join('')}
          </select>
          <input data-v1900-pulse-unit="${escapeHtml(drawerId)}" aria-label="Unit or Car Number" placeholder="Pack 412 / Car #118" />
          <input data-v1900-pulse-num="${escapeHtml(drawerId)}" type="number" step="0.01" value="5.00" aria-label="Count, weight oz, or points" title="Youth count, oz weight, or score" />
          <input data-v1900-pulse-note="${escapeHtml(drawerId)}" aria-label="Short field status note" placeholder="Optional note (Zero Youth PII)" />
          <button type="button" class="emerald" data-v1900-pulse-send="${escapeHtml(drawerId)}">🚀 Broadcast</button>
        </div>
      </div>
      ${pulses.length ? `
        <div style="display:grid;gap:6px;">
          ${pulses.slice(0, 8).map((p) => `
            <div class="subtile row-between" style="flex-wrap:wrap;gap:6px;">
              <div>
                <strong>[${escapeHtml(p.role)}] ${escapeHtml(p.summary)}</strong>
                <div class="muted" style="font-size:11.5px;">${escapeHtml(p.deviceLabel)} • ${escapeHtml(new Date(p.createdAtIso || Date.now()).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit', second: '2-digit' }))}</div>
              </div>
              <span class="pill good">${escapeHtml(p.kind)}</span>
            </div>
          `).join('')}
        </div>
      ` : `<div class="muted">Open an HQ Room above to stream real-time Gate Check-Ins, 5.00 oz Scale passes, Pit updates &amp; Judge approvals across all team phones and Gym-TV.</div>`}
    `;
    return drawerHtml(
      drawerId,
      '📡 Real-Time Multi-Device HQ Command Room (&lt;300ms Live Sync)',
      `<span class="pill ${rm.isRoomActive && rm.roomCode ? 'good' : ''}">${rm.isRoomActive && rm.roomCode ? `${escapeHtml(rm.roomCode)} • LIVE` : `${pulses.length} Pulses`}</span>`,
      body
    );
  };

  const renderOfflineVectorTrailMapDrawerHtml = (drawerId) => {
    const tm = appState.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap();
    const wpts = Array.isArray(tm.waypoints) ? tm.waypoints : [];
    const trls = Array.isArray(tm.trails) ? tm.trails : [];
    const proj = V700.projectWebTrailMapSvgCoords(tm, 620, 260);
    const fromWpt = wpts.find((w) => w.id === tm.activeFromId) || wpts[0] || null;
    const toWpt = wpts.find((w) => w.id === tm.activeToId) || wpts[1] || wpts[0] || null;
    const nav = fromWpt && toWpt && fromWpt.id !== toWpt.id
      ? V700.computeWebGeodesicBearingAndDistance(fromWpt.lat, fromWpt.lon, toWpt.lat, toWpt.lon, tm.magneticDeclinationWestDeg ?? 11.5)
      : null;

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Offline vector GeoJSON / GPX camp &amp; trail cartography with live magnetic compass azimuth (<code>${tm.magneticDeclinationWestDeg ?? 11.5}°W</code> Berks/Schuylkill declination) &amp; distance-to-station synced to Pixel Watch 4.</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" class="emerald" data-v1900-map-hmsr="${escapeHtml(drawerId)}">🗺️ Load HMSR Camp Map Pack</button>
          <button type="button" data-v1900-map-print="${escapeHtml(drawerId)}">🖨️ Print Vector Trail Map PDF</button>
        </div>
      </div>
      <div class="subtile" style="padding:8px;">
        <svg viewBox="0 0 620 260" data-v1900-trail-svg="${escapeHtml(drawerId)}" style="width:100%;height:230px;border-radius:12px;background:#06161c;border:1px solid var(--border);cursor:crosshair;display:block;">
          <line x1="155" y1="0" x2="155" y2="260" stroke="#13313d" stroke-dasharray="4 4"/>
          <line x1="310" y1="0" x2="310" y2="260" stroke="#13313d" stroke-dasharray="4 4"/>
          <line x1="465" y1="0" x2="465" y2="260" stroke="#13313d" stroke-dasharray="4 4"/>
          <line x1="0" y1="86" x2="620" y2="86" stroke="#13313d" stroke-dasharray="4 4"/>
          <line x1="0" y1="172" x2="620" y2="172" stroke="#13313d" stroke-dasharray="4 4"/>
          <text x="12" y="20" fill="#6ee7b7" font-size="11" font-weight="800">N ↑ (${tm.magneticDeclinationWestDeg ?? 11.5}°W Declination) • ${escapeHtml(tm.venueTitle || 'Frontier Camp Map')}</text>
          ${proj.projectedTrails.map((t) => `<polyline fill="none" stroke="${escapeHtml(t.colorHex || '#34d399')}" stroke-width="3" stroke-dasharray="6 3" points="${escapeHtml(t.svgPoints)}" />`).join('')}
          ${fromWpt && toWpt && fromWpt.id !== toWpt.id ? (() => {
            const fp = proj.projectedWaypoints.find((x) => x.id === fromWpt.id);
            const tp = proj.projectedWaypoints.find((x) => x.id === toWpt.id);
            return fp && tp ? `<line x1="${fp.x}" y1="${fp.y}" x2="${tp.x}" y2="${tp.y}" stroke="#fbbf24" stroke-width="2" stroke-dasharray="3 3" />` : '';
          })() : ''}
          ${proj.projectedWaypoints.map((w) => `
            <g>
              <circle cx="${w.x}" cy="${w.y}" r="7" fill="${V700.colorWebWaypointKind(w.kind)}" stroke="#ffffff" stroke-width="1.5" />
              <text x="${Math.min(485, w.x + 10)}" y="${w.y + 4}" fill="#f1f8fa" font-size="11" font-weight="700">${escapeHtml(w.name.slice(0, 24))}</text>
            </g>
          `).join('')}
        </svg>
      </div>
      ${wpts.length >= 2 ? `
        <div class="subtile" style="display:grid;gap:6px;">
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
            <label class="muted" style="font-size:11.5px;">Compass Origin ("From")
              <select data-v1900-map-from="${escapeHtml(drawerId)}">
                ${wpts.map((w) => `<option value="${escapeHtml(w.id)}" ${w.id === fromWpt?.id ? 'selected' : ''}>${escapeHtml(w.name)}</option>`).join('')}
              </select>
            </label>
            <label class="muted" style="font-size:11.5px;">Target Station ("To" • Syncs to Watch 4)
              <select data-v1900-map-to="${escapeHtml(drawerId)}">
                ${wpts.map((w) => `<option value="${escapeHtml(w.id)}" ${w.id === toWpt?.id ? 'selected' : ''}>${escapeHtml(w.name)}</option>`).join('')}
              </select>
            </label>
          </div>
          ${nav ? `<div style="font-weight:800;color:var(--emerald);">🧭 Bearing to ${escapeHtml(toWpt.name)}: ${escapeHtml(nav.summaryLabel)} (True ${String(nav.trueBearingDeg).padStart(3, '0')}°)</div>` : ''}
        </div>
      ` : ''}
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1.2fr 1fr 0.7fr 0.7fr auto;gap:8px;align-items:center;">
          <input data-v1900-wpt-name="${escapeHtml(drawerId)}" aria-label="Waypoint label" placeholder="Waypoint (e.g. Yukon Town 2 / Water Spigot) — or click map" />
          <select data-v1900-wpt-kind="${escapeHtml(drawerId)}" aria-label="Waypoint category">
            ${V700.WEB_TRAIL_WAYPOINT_KINDS.map(([code, lbl]) => `<option value="${escapeHtml(code)}">${escapeHtml(lbl)}</option>`).join('')}
          </select>
          <input data-v1900-wpt-lat="${escapeHtml(drawerId)}" type="number" step="0.0001" value="40.6354" aria-label="Latitude" />
          <input data-v1900-wpt-lon="${escapeHtml(drawerId)}" type="number" step="0.0001" value="-76.0275" aria-label="Longitude" />
          <button type="button" class="primary" data-v1900-wpt-add="${escapeHtml(drawerId)}">+ Pin</button>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <label class="btn-link" style="cursor:pointer;">📂 Import .geojson / .gpx
            <input type="file" accept=".geojson,.json,.gpx,.xml" data-v1900-map-import="${escapeHtml(drawerId)}" style="display:none;" />
          </label>
          <button type="button" data-v1900-map-exp-geo="${escapeHtml(drawerId)}" ${wpts.length || trls.length ? '' : 'disabled'}>⬇ Export .geojson</button>
          <button type="button" data-v1900-map-exp-gpx="${escapeHtml(drawerId)}" ${wpts.length || trls.length ? '' : 'disabled'}>⬇ Export .gpx</button>
          ${wpts.length ? `<button type="button" data-v1900-map-clear="${escapeHtml(drawerId)}">✕ Clear Pins</button>` : ''}
        </div>
      </div>
      ${wpts.length ? `
        <div style="display:grid;gap:4px;">
          ${wpts.slice(0, 8).map((w) => `
            <div class="row-between muted" style="font-size:12px;">
              <span><strong>${escapeHtml(V700.labelWebWaypointKind(w.kind))} • ${escapeHtml(w.name)}</strong> (${Number(w.lat).toFixed(4)}, ${Number(w.lon).toFixed(4)})</span>
              <button type="button" data-v1900-wpt-del="${escapeHtml(w.id)}" data-v1900-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          `).join('')}
        </div>
      ` : ''}
    `;
    return drawerHtml(
      drawerId,
      '🧭 Interactive Offline GeoJSON / GPX Camp &amp; Trail Wayfinder Map',
      `<span class="pill ${wpts.length ? 'good' : ''}">${wpts.length} Pins • ${trls.length} Trail(s)</span>`,
      body
    );
  };

  const renderLiveCommandPillControlDrawerHtml = (drawerId) => {
    const pillCfg = appState.liveCommandPill || { enabled: false, activeCountdownSec: 1500 };
    const rotCfg = appState.rotationConfig || {};
    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Pins a persistent live Event-Day Command Pill across all tabs (mirroring the <strong>Android 16 Promoted Lock-Screen Live Update</strong> on your Pixel &amp; <strong>Pixel Watch 4 Command Tile</strong>) showing active Period/Heat, Countdown, Weather/HI &amp; 1-tap Next Block.</div>
        <button type="button" class="${pillCfg.enabled ? 'emerald' : 'primary'}" data-v1900-toggle-pill="${escapeHtml(drawerId)}">${pillCfg.enabled ? '🟢 Command Pill Active (Click to Hide)' : '🚀 Launch Event-Day Command Pill'}</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" data-v1900-pill-reset="${escapeHtml(drawerId)}">↺ Reset ${rotCfg.blockMinutes || 25}m Period Clock</button>
        <button type="button" data-v1900-pill-next="${escapeHtml(drawerId)}">⏭ Advance Next Period + PA</button>
      </div>
    `;
    return drawerHtml(
      drawerId,
      '📲 Event-Day Live Command Pill &amp; Lock-Screen Sync Bar',
      `<span class="pill ${pillCfg.enabled ? 'good' : ''}">${pillCfg.enabled ? 'LIVE ON SCREEN' : 'Standby'}</span>`,
      body
    );
  };

  const renderSmartDocOcrTableDrawerHtml = (drawerId, scopedActs = []) => {
    const rawDraft = window.__fahV1900OcrRaw || '';
    const parsed = rawDraft.trim() ? V700.parseWebSmartDocumentTable(rawDraft, appState.selectedCycleYear || 2027) : null;
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const targetActId = window.__fahV1900OcrActId || pool[0]?.id || '';
    const totalFound = parsed ? (parsed.expenseLines.length + parsed.dateMilestones.length + parsed.checklistTasks.length) : 0;

    const body = `
      <div class="muted">Drop a vendor quote text/CSV file or paste OCR text from an invoice, Council calendar flyer, or supply sheet to auto-extract itemized prices (<code>ext. 1212</code>), calendar dates, and playbook tasks (Zero Youth PII scrubbed).</div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        <label class="btn-link" style="cursor:pointer;">📄 Load Quote / Flyer (.txt, .csv, .md)
          <input type="file" accept=".txt,.csv,.md,.ics" data-v1900-ocr-file="${escapeHtml(drawerId)}" style="display:none;" />
        </label>
        ${pool.length ? `
          <select data-v1900-ocr-act="${escapeHtml(drawerId)}" aria-label="Target event for imported tasks and receipts">
            ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === targetActId ? 'selected' : ''}>Link to: ${escapeHtml(a.title)}</option>`).join('')}
          </select>
        ` : ''}
        <button type="button" class="primary" data-v1900-ocr-parse="${escapeHtml(drawerId)}">🔍 Extract Table</button>
      </div>
      <textarea data-v1900-ocr-input="${escapeHtml(drawerId)}" rows="4" aria-label="Vendor invoice or flyer OCR text" placeholder="Paste vendor quote, receipt lines, or Council flyer text here — e.g.&#10;Beaver Scout Shop Quote&#10;150 x 3-in Camporee Patches $247.50&#10;2027-10-16 — Frontier Fall Camporee @ HMSR&#10;- Reserve Archery &amp; BB Ranges with Cole (ext. 1218)">${escapeHtml(rawDraft)}</textarea>
      ${parsed ? `
        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>Detected Source: ${escapeHtml(parsed.detectedMerchant)} • Est. Total $${parsed.detectedGrandTotal.toFixed(2)}</strong>
            <button type="button" class="emerald" data-v1900-ocr-import="${escapeHtml(drawerId)}" ${totalFound ? '' : 'disabled'}>✓ Import All (${totalFound} Extracted Items)</button>
          </div>
          ${parsed.expenseLines.length ? `<div><strong>💵 Line-Item Prices (${parsed.expenseLines.length}):</strong> ${parsed.expenseLines.map((r) => `${r.qty}× ${escapeHtml(r.description)} ($${r.lineTotal.toFixed(2)} • ${escapeHtml(r.category)})`).join('  |  ')}</div>` : ''}
          ${parsed.dateMilestones.length ? `<div><strong>📅 Event Dates (${parsed.dateMilestones.length}):</strong> ${parsed.dateMilestones.map((d) => `${escapeHtml(d.isoDate)} → ${escapeHtml(d.title)} [${escapeHtml(d.suggestedTrack)}]`).join('  |  ')}</div>` : ''}
          ${parsed.checklistTasks.length ? `<div><strong>☑️ Checklist Tasks (${parsed.checklistTasks.length}):</strong> ${parsed.checklistTasks.map((t) => escapeHtml(t.title)).join('  |  ')}</div>` : ''}
          ${totalFound === 0 ? `<div class="muted">No structured prices ($0.00), dates (YYYY-MM-DD / Month DD, YYYY), or bulleted tasks detected yet.</div>` : ''}
        </div>
      ` : ''}
    `;
    return drawerHtml(
      drawerId,
      '🧾 Smart Document, Flyer &amp; Vendor Invoice OCR Table Importer',
      `<span class="pill ${totalFound ? 'good' : ''}">${totalFound ? `${totalFound} Extracted` : 'OCR Parser'}</span>`,
      body
    );
  };

  const renderDressRehearsalSimulatorDrawerHtml = (drawerId, scopedActs = []) => {
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const selActId = window.__fahV1900DressActId || pool[0]?.id || '';
    const sim = V700.runWebDressRehearsalSimulator(appState, selActId);
    const showAll25 = Boolean(window.__fahV1900DressShowAll);

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Runs a 25-point preflight audit across Governance, SAFE/NCAP credentials, Rubrics/Maps, Weather/Hydration, and Zero-Deficit Fiscal break-even margin 48 hours before launch.</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
          ${pool.length > 1 ? `
            <select data-v1900-dr-act="${escapeHtml(drawerId)}" aria-label="Select event for 48-hour dress rehearsal">
              ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === selActId ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}
            </select>
          ` : ''}
          <button type="button" data-v1900-dr-toggle-all="${escapeHtml(drawerId)}">${showAll25 ? 'Show Punch-List Only' : `View All 25 Gates`}</button>
          <button type="button" class="primary" data-v1900-dr-print="${escapeHtml(drawerId)}">🖨️ Print 48h Flight-Check PDF</button>
        </div>
      </div>
      <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
        <div>
          <strong>${escapeHtml(sim.evaluatedActivityTitle)} (${escapeHtml(sim.evaluatedActivityDate)})</strong>
          <div class="muted">Projected Net Margin: <strong>${sim.projectedNetDollars >= 0 ? `+$${sim.projectedNetDollars.toFixed(2)} (Zero-Deficit ✓)` : `-$${Math.abs(sim.projectedNetDollars).toFixed(2)} (Deficit Risk)`}</strong> • ${sim.actionNeededItems.length} Open Punch-List Item(s)</div>
        </div>
        <span class="pill ${sim.pillCls}">${escapeHtml(sim.verdictBadge)}</span>
      </div>
      <div style="display:grid;gap:6px;">
        ${(showAll25 ? sim.checks : sim.actionNeededItems).map((c) => `
          <div class="subtile row-between" style="flex-wrap:wrap;gap:6px;">
            <div>
              <strong>#${c.num} [${escapeHtml(c.pillar)}] ${escapeHtml(c.label)}</strong>
              ${!c.passed ? `<div class="muted" style="font-size:12px;">👉 ${escapeHtml(c.fixHint)}</div>` : ''}
            </div>
            <span class="pill ${c.passed ? 'good' : 'warn'}">${c.passed ? 'GO ✓' : 'ACTION'}</span>
          </div>
        `).join('') || `<div class="subtile"><strong style="color:var(--emerald);">🟢 All 25 Preflight Gates Passed — Frontier Event Cleared for Launch!</strong></div>`}
      </div>
    `;
    return drawerHtml(
      drawerId,
      '🛫 48-Hour Pre-Event &ldquo;Dress Rehearsal&rdquo; 25-Point Readiness Simulator',
      `<span class="pill ${sim.pillCls}">${sim.totalPassed}/25 (${sim.pctReady}%)</span>`,
      body
    );
  };

  // =========================================================================
  // v19.4.0 — ELECTRONIC TRACK TIMER BRIDGE, CROSS-COMMITTEE SYNERGY,
  //           MULTI-YEAR FISCAL FORECASTER & CAMP-TRUCK / BILINGUAL ACCESS SUITE
  // =========================================================================
  const renderTrackTimerBallotAndShowrunnerDrawerHtml = (drawerId) => {
    const cfg = appState.trackTimerAndBallot || V700.buildDefaultWebTrackTimerAndBallot();
    const heats = appState.derbyAndCheckIn?.perfectNHeats || [];
    const activeHeat = heats.find((h) => !h.completed) || heats[heats.length - 1] || null;
    const laneDiag = V700.computeWebTrackLaneBiasDiagnostics(heats, cfg.laneBiasThresholdSec || 0.035);
    const ballotTallies = V700.tallyWebSpectatorDerbyBallots(
      cfg.localBallotVotes || [],
      window.__fahHqBallotServerTallies || null
    );
    const ballotUrl = cfg.ballotCode
      ? `${baseOrigin}/?derbyVote=${encodeURIComponent(cfg.ballotCode)}`
      : '';
    const showDeck = V700.buildWebClosingAwardsEmceeScript(appState, window.__fahHqBallotServerTallies || null);
    const serialSupported = typeof navigator !== 'undefined' && 'serial' in navigator;

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Auto-ingests <code>0.001s</code> finish frames from <strong>MicroWizard / FastTrack / SmartLine</strong> USB/WebSerial electronic track timers, monitors lane-joint friction, runs a <strong>Zero-PII Spectator People&rsquo;s Choice QR Ballot</strong> (<code>Car #</code> only), and drives Gym-TV Championship Award Reveals.</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          ${serialSupported ? `<button type="button" class="emerald" data-v1940-serial-connect="${escapeHtml(drawerId)}">${window.__fahSerialPortConn ? '🟢 USB Timer Connected (Disconnect)' : '🔌 Connect USB Track Timer (WebSerial)'}</button>` : ''}
          <button type="button" class="primary" data-v1940-speed-cards="${escapeHtml(drawerId)}">🖨️ Half-Page Speed &amp; MPH Cards</button>
          <button type="button" data-v1940-launch-awards-tv="${escapeHtml(drawerId)}">🏆 Launch Gym-TV Awards Reveal</button>
        </div>
      </div>

      <div class="subtile" style="display:grid;gap:8px;">
        <div class="row-between" style="flex-wrap:wrap;gap:6px;">
          <strong>⏱️ Electronic Track Timer Frame Parser &amp; Scale MPH (${cfg.trackLengthFt || 42} ft • 1:${cfg.scaleFactor || 25} Scale)</strong>
          <span class="pill ${laneDiag.flaggedSlowLanesCount ? 'urgent' : 'good'}">${escapeHtml(laneDiag.overallBadge)}</span>
        </div>
        <div style="display:grid;grid-template-columns:88px 88px 1fr auto;gap:8px;align-items:center;">
          <input type="number" min="24" max="64" value="${Number(cfg.trackLengthFt) || 42}" data-v1940-trk-len="${escapeHtml(drawerId)}" aria-label="Track length in feet" title="Track length (ft)" />
          <input type="number" min="1" max="64" value="${Number(cfg.scaleFactor) || 25}" data-v1940-trk-scale="${escapeHtml(drawerId)}" aria-label="Scale MPH factor" title="Scale factor (1:25)" />
          <input data-v1940-timer-frame="${escapeHtml(drawerId)}" aria-label="Electronic timer frame" placeholder="MicroWizard / FastTrack frame e.g. L1=3.041s L2=3.088s L3=3.112s L4=3.195s" />
          <button type="button" class="primary" data-v1940-apply-frame="${escapeHtml(drawerId)}">⚡ Ingest to Heat</button>
        </div>
        ${laneDiag.laneRows.length ? `
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(145px,1fr));gap:8px;">
            ${laneDiag.laneRows.map((lr) => `
              <div class="subtile">
                <div class="row-between">
                  <strong>Lane ${lr.laneNumber} (${lr.runsCount})</strong>
                  <span class="pill ${lr.pillCls}">${lr.deltaSec >= 0 ? `+${lr.deltaSec.toFixed(3)}s` : `${lr.deltaSec.toFixed(3)}s`}</span>
                </div>
                <div class="muted" style="font-size:12px;">Mean ${lr.meanSec.toFixed(3)}s • Best ${lr.bestSec.toFixed(3)}s</div>
              </div>
            `).join('')}
          </div>
        ` : ''}
      </div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>🏅 Spectator QR &ldquo;People&rsquo;s Choice&rdquo; Ballot (Car # Only)</strong>
            <span class="pill ${cfg.ballotIsOpen && cfg.ballotCode ? 'good' : ''}">${cfg.ballotIsOpen && cfg.ballotCode ? `OPEN • ${escapeHtml(cfg.ballotCode)} (${ballotTallies.totalVotes} Votes)` : `${ballotTallies.totalVotes} Votes`}</span>
          </div>
          <div style="display:flex;gap:6px;flex-wrap:wrap;">
            <button type="button" class="primary" data-v1940-ballot-open="${escapeHtml(drawerId)}">${cfg.ballotIsOpen && cfg.ballotCode ? '🔄 Sync Cars &amp; Refresh Tally' : '📲 Open Spectator QR Ballot'}</button>
            ${cfg.ballotCode ? `<button type="button" data-copy-judge="${escapeHtml(ballotUrl)}">📋 Copy Ballot Link</button>` : ''}
            ${cfg.ballotCode && cfg.ballotIsOpen ? `<button type="button" data-v1940-ballot-close="${escapeHtml(drawerId)}">🔒 Lock Ballot</button>` : ''}
          </div>
          <div style="display:grid;grid-template-columns:1fr 0.8fr auto;gap:6px;">
            <select data-v1940-hq-vote-cat="${escapeHtml(drawerId)}" aria-label="People's Choice category">
              ${V700.WEB_DERBY_BALLOT_CATEGORIES.map(([c, lbl]) => `<option value="${escapeHtml(c)}">${escapeHtml(lbl)}</option>`).join('')}
            </select>
            <input data-v1940-hq-vote-car="${escapeHtml(drawerId)}" aria-label="Paper ballot Car Number" placeholder="Car # (e.g. 104)" />
            <button type="button" data-v1940-hq-vote-add="${escapeHtml(drawerId)}">+ Tally</button>
          </div>
          <div class="muted" style="font-size:12px;">
            🛠️ Craftsmanship: <strong>${ballotTallies.CRAFTSMANSHIP[0] ? `Car #${escapeHtml(ballotTallies.CRAFTSMANSHIP[0].carNumber)} (${ballotTallies.CRAFTSMANSHIP[0].votes})` : '—'}</strong> •
            ⚜️ Spirit: <strong>${ballotTallies.SCOUT_SPIRIT[0] ? `Car #${escapeHtml(ballotTallies.SCOUT_SPIRIT[0].carNumber)} (${ballotTallies.SCOUT_SPIRIT[0].votes})` : '—'}</strong> •
            🎨 Design: <strong>${ballotTallies.DESIGN[0] ? `Car #${escapeHtml(ballotTallies.DESIGN[0].carNumber)} (${ballotTallies.DESIGN[0].votes})` : '—'}</strong>
          </div>
        </div>

        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>🎯 High-Contrast Finish-Line Photo-Judge Reticle</strong>
            <span class="pill">Heat #${activeHeat?.heatNumber || 1}</span>
          </div>
          ${V700.buildWebFinishLineJudgeOverlaySvg(activeHeat?.heatNumber || 1, activeHeat?.lanes || [], cfg.finishLineJudgeNote || '')}
        </div>
      </div>

      <div class="subtile" style="display:grid;gap:6px;">
        <div class="row-between" style="flex-wrap:wrap;gap:6px;">
          <strong>🎙️ Auto-Generated Closing Ceremony Emcee Script</strong>
          <div style="display:flex;gap:6px;">
            <button type="button" data-v1940-speak-emcee="${escapeHtml(drawerId)}">🔊 Read Script</button>
            <button type="button" data-v1940-copy-emcee="${escapeHtml(drawerId)}">📋 Copy Script</button>
          </div>
        </div>
        <pre style="white-space:pre-wrap;font-size:12px;margin:0;max-height:175px;overflow:auto;">${escapeHtml(showDeck.scriptText)}</pre>
      </div>
    `;

    return drawerHtml(
      drawerId,
      '⚡ Electronic Track Timer Bridge, Spectator People&rsquo;s Choice QR &amp; Awards Showrunner',
      `<span class="pill ${laneDiag.flaggedSlowLanesCount ? 'urgent' : 'good'}">${escapeHtml(laneDiag.overallBadge)}</span>`,
      body
    );
  };

  const renderCrossCommitteeSynergyDrawerHtml = (drawerId) => {
    const syn = appState.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
    const oaEval = V700.evaluateWebOaYouthStaffTwoDeep(syn.oaYouthStaffBlocks || []);
    const buddySum = V700.summarizeWebBringABuddyTurnout(syn.bringABuddyLogs || []);
    const commRadar = V700.computeWebCommissionerMissedYouRadar(appState);
    const oaReqs = Array.isArray(syn.oaServiceRequests) ? syn.oaServiceRequests : [];
    const trnBlocks = Array.isArray(syn.leaderTrainingBlocks) ? syn.leaderTrainingBlocks : [];
    const actions = Array.isArray(syn.crossChairActions) ? syn.crossChairActions : [];
    const openActions = actions.filter((a) => !a.done).length;

    const body = `
      <div class="muted">Coordinates Activities directly with <strong>Camping &amp; Kittatinny OA Lodge</strong> (Rudolph Clay Mayrhofer &amp; Cole Mitchell <code>ext. 1218</code>), <strong>Adult Training</strong> (Andrew Clifford Heizmann), <strong>Membership</strong> (Elizabeth Jane Witters &amp; Sarah Sechrist <code>ext. 1221</code>), and <strong>District Commissioner</strong> (Andrew Rimby).</div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>🏹 Kittatinny OA Lodge Service &amp; Youth Mayor 2-Deep Ratio</strong>
            <span class="pill ${oaEval.allCompliant ? 'good' : 'urgent'}">${escapeHtml(oaEval.summaryBadge)}</span>
          </div>
          <div class="muted" style="font-size:12px;">Zero Youth PII — tracks OA Chapter/Lodge station role, aggregate youth arrowman count &amp; >=2 paired 21+ YPT adult advisers.</div>
          <div style="display:grid;grid-template-columns:1.2fr 70px 1fr 1fr auto;gap:6px;">
            <input data-v1940-oa-role="${escapeHtml(drawerId)}" aria-label="OA Chapter ceremony or station role" placeholder="Role (e.g. Crossover Ceremony / Town 3)" />
            <input data-v1940-oa-youth="${escapeHtml(drawerId)}" type="number" min="1" value="4" aria-label="Aggregate OA youth count" title="Aggregate OA youth count" />
            <input data-v1940-oa-ad1="${escapeHtml(drawerId)}" aria-label="Primary 21+ YPT Adviser" placeholder="21+ Adviser #1" />
            <input data-v1940-oa-ad2="${escapeHtml(drawerId)}" aria-label="Second 21+ YPT Adviser" placeholder="21+ Adviser #2" />
            <button type="button" class="primary" data-v1940-oa-add="${escapeHtml(drawerId)}">+ Crew</button>
          </div>
          ${oaEval.rows.map((r) => `
            <div class="row-between" style="font-size:12.5px;">
              <span><strong>${escapeHtml(r.stationOrCeremonyRole)}</strong> — ${r.aggregateYouthArrowmenCount} OA Youth • Advisers: ${escapeHtml(r.adultAdviserPrimary || '—')} &amp; ${escapeHtml(r.adultAdviserPartner || '—')}</span>
              <div style="display:flex;gap:6px;align-items:center;">
                <span class="pill ${r.pillCls}">${escapeHtml(r.badge)}</span>
                <button type="button" data-v1940-oa-del="${escapeHtml(r.id)}" data-v1940-drawer="${escapeHtml(drawerId)}">✕</button>
              </div>
            </div>
          `).join('')}
        </div>

        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>🎓 Adult Leader Training-at-Camporee Co-Scheduler (Andrew Heizmann)</strong>
            <span class="pill good">${trnBlocks.length} Block(s)</span>
          </div>
          <div style="display:grid;grid-template-columns:1fr 0.9fr 1fr auto;gap:6px;">
            <select data-v1940-trn-course="${escapeHtml(drawerId)}" aria-label="Adult training course">
              ${V700.WEB_LEADER_TRAINING_COURSES.map(([c, lbl]) => `<option value="${escapeHtml(c)}">${escapeHtml(lbl)}</option>`).join('')}
            </select>
            <input data-v1940-trn-date="${escapeHtml(drawerId)}" type="date" aria-label="Training block date" />
            <input data-v1940-trn-lead="${escapeHtml(drawerId)}" aria-label="Instructor or venue bay" placeholder="Instructor / Pavilion" />
            <button type="button" class="primary" data-v1940-trn-add="${escapeHtml(drawerId)}">+ Co-Schedule</button>
          </div>
          ${trnBlocks.map((b) => `
            <div class="row-between" style="font-size:12.5px;">
              <span><strong>${escapeHtml(b.courseCode)}</strong> (${escapeHtml(b.targetDate || 'Weekend Block')}) — ${escapeHtml(b.instructorOrLocation || 'HMSR')}</span>
              <button type="button" data-v1940-trn-del="${escapeHtml(b.id)}" data-v1940-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          `).join('')}
        </div>
      </div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>🤝 Membership &ldquo;Bring-a-Buddy&rdquo; Open-House Kit (ext. 1221)</strong>
            <button type="button" class="emerald" data-v1940-buddy-print="${escapeHtml(drawerId)}">🖨️ BeAScout.org QR Welcome Sheet</button>
          </div>
          <div style="display:grid;grid-template-columns:1fr 74px 74px auto;gap:6px;">
            <input data-v1940-bud-unit="${escapeHtml(drawerId)}" aria-label="Host Pack or Troop" placeholder="Host Unit (e.g. Pack 412)" />
            <input data-v1940-bud-youth="${escapeHtml(drawerId)}" type="number" min="0" value="3" aria-label="Visiting guest youth count" title="Visiting guest youth" />
            <input data-v1940-bud-leads="${escapeHtml(drawerId)}" type="number" min="0" value="2" aria-label="Join inquiries count" title="Join inquiries" />
            <button type="button" class="primary" data-v1940-bud-add="${escapeHtml(drawerId)}">+ Log</button>
          </div>
          <div class="muted" style="font-size:12px;">Aggregate Turnout (Zero Youth PII): <strong>${buddySum.totalGuests} Visiting Youth</strong> • <strong>${buddySum.totalLeads} Join Inquiries</strong></div>
        </div>

        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>🧭 Commissioner &ldquo;Missed You&rdquo; Unit Radar (Andrew Rimby)</strong>
            <span class="pill ${commRadar.missedCount ? 'warn' : 'good'}">${commRadar.missedCount} Unit(s) to Invite</span>
          </div>
          <div class="muted" style="font-size:12px;">
            ${commRadar.missedUnits.length
              ? commRadar.missedUnits.slice(0, 4).map((u) => `<strong>${escapeHtml(u.unitLabel)}</strong> (0/${u.relevantEventsCount} evts)`).join(' • ')
              : 'All tracked Frontier Packs &amp; Troops are actively engaged or add units in Pack/Troop rosters!'}
          </div>
          <div><button type="button" data-v1940-copy-rimby="${escapeHtml(drawerId)}">📋 Copy Supportive Commissioner Outreach Brief</button></div>
        </div>
      </div>

      <div class="subtile" style="display:grid;gap:8px;">
        <div class="row-between">
          <strong>📋 Shared Frontier District Committee Cross-Chair Action Ledger</strong>
          <span class="pill ${openActions ? 'warn' : 'good'}">${openActions} Open / ${actions.length} Total</span>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1.5fr 0.8fr auto;gap:6px;">
          <select data-v1940-act-pillar="${escapeHtml(drawerId)}" aria-label="Committee chair owner">
            ${V700.WEB_FRONTIER_COMMITTEE_PILLARS.map(([k, lbl]) => `<option value="${escapeHtml(k)}">${escapeHtml(lbl)}</option>`).join('')}
          </select>
          <input data-v1940-act-title="${escapeHtml(drawerId)}" aria-label="Cross-chair action item" placeholder="Action item (e.g. Confirm BALOO instructors &amp; camping nights w/ Rudolph)..." />
          <input data-v1940-act-due="${escapeHtml(drawerId)}" type="date" aria-label="Target due date" />
          <button type="button" class="primary" data-v1940-act-add="${escapeHtml(drawerId)}">+ Action</button>
        </div>
        ${actions.map((ac) => `
          <div class="row-between" style="font-size:12.5px;">
            <span><strong>[${escapeHtml(ac.pillar)}]</strong> ${escapeHtml(ac.title)}${ac.dueDate ? ` <span class="muted">(Due ${escapeHtml(ac.dueDate)})</span>` : ''}</span>
            <div style="display:flex;gap:6px;">
              <button type="button" class="pill ${ac.done ? 'good' : 'warn'}" data-v1940-act-toggle="${escapeHtml(ac.id)}" data-v1940-drawer="${escapeHtml(drawerId)}">${ac.done ? 'Done ✓' : 'Open'}</button>
              <button type="button" data-v1940-act-del="${escapeHtml(ac.id)}" data-v1940-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          </div>
        `).join('')}
      </div>
    `;

    return drawerHtml(
      drawerId,
      '🤝 Cross-Committee District Synergy (Camping/OA, Training, Membership &amp; Commissioner)',
      `<span class="pill ${oaEval.allCompliant ? 'good' : 'urgent'}">${oaEval.rows.length} OA • ${trnBlocks.length} Training • ${openActions} Actions</span>`,
      body
    );
  };

  const renderFiscalForecasterAndBeaverVaultDrawerHtml = (drawerId, scopedActs = []) => {
    const fv = appState.fiscalForecastAndVault || V700.buildDefaultWebFiscalForecastAndVault();
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const selAct = pool[0] || null;
    const baseLines = (appState.expenseLedger || []).length
      ? Object.entries(
          (appState.expenseLedger || []).reduce((acc, e) => {
            const cat = e.category || 'Program Supplies';
            acc[cat] = (acc[cat] || 0) + (Number(e.amount) || 0);
            return acc;
          }, {})
        ).map(([category, baseTotalUsd]) => ({ category, baseTotalUsd }))
      : [];
    const forecast = V700.forecastWebMultiYearEventCosts(
      baseLines,
      appState.selectedCycleYear || 2027,
      fv.forecastThroughYear || 2031,
      fv.annualInflationPct ?? 4.0,
      fv.threeTierModel?.expectedYouth || selAct?.expectedYouthForBudget || 100
    );
    const tierSim = V700.simulateWebThreeTierRegistrationPricing(fv.threeTierModel || {});
    const receiptAudit = V700.auditWebReceiptsForDuplicatesAndPaTax(appState.expenseLedger || []);
    const campRec = V700.reconcileWebCampershipFeeWaivers(fv.campershipWaivers || [], 0);

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Models multi-year vendor cost inflation (<code>${forecast.startYear} → ${forecast.endYear}</code>), simulates <strong>Early-Bird / Regular / Walk-In</strong> registration fees ahead of Victoria Krott&rsquo;s <code>-45d</code> (<code>ext. 1210</code>) patch cutoff, reconciles anonymous campership offsets (<code>ext. 1216</code>), flags duplicate receipts &amp; <code>6%</code> PA sales tax, and prints the <strong>1-Click Indexed Beaver Service Center Fiscal Audit Bundle</strong> for <strong>Linda Preston (<code>ext. 1212</code>)</strong>.</div>
        <button type="button" class="primary" data-v1940-print-audit-bundle="${escapeHtml(drawerId)}">🖨️ 1-Click Council Fiscal Audit Bundle PDF</button>
      </div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>📈 Multi-Year Cost &amp; Inflation Forecaster (${forecast.annualInflationPct}%/yr)</strong>
            <span class="pill good">Basis: ${forecast.expectedYouth} Youth</span>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr auto;gap:6px;">
            <label class="muted" style="font-size:11.5px;">Annual Inflation %
              <input type="number" step="0.5" min="0" max="20" value="${forecast.annualInflationPct}" data-v1940-inf-pct="${escapeHtml(drawerId)}" />
            </label>
            <label class="muted" style="font-size:11.5px;">Through Cycle Year
              <input type="number" min="2028" max="2035" value="${forecast.endYear}" data-v1940-inf-end="${escapeHtml(drawerId)}" />
            </label>
            <button type="button" data-v1940-inf-save="${escapeHtml(drawerId)}" style="align-self:end;">Update</button>
          </div>
          <div style="display:grid;gap:4px;font-variant-numeric:tabular-nums;font-size:12.5px;">
            ${forecast.years.map((yrRow) => `
              <div class="row-between">
                <span><strong>Cycle ${yrRow.year}:</strong> Est. Cost $${yrRow.projectedTotalCost.toFixed(2)} (Break-even $${yrRow.breakEvenPerScout.toFixed(2)})</span>
                <span class="pill good">Rec. Fee $${yrRow.recommendedZeroDeficitFee}/Scout</span>
              </div>
            `).join('')}
          </div>
        </div>

        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>🎟️ Early-Bird / Regular / Walk-In 3-Tier Fee Simulator</strong>
            <span class="pill ${tierSim.pillCls}">${escapeHtml(tierSim.verdictBadge)}</span>
          </div>
          <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:6px;">
            <label class="muted" style="font-size:11.5px;">Fixed $<input type="number" min="0" value="${tierSim.fixedCost}" data-v1940-t3-fixed="${escapeHtml(drawerId)}" /></label>
            <label class="muted" style="font-size:11.5px;">Var/Scout $<input type="number" step="0.25" min="0" value="${tierSim.variablePerScout}" data-v1940-t3-var="${escapeHtml(drawerId)}" /></label>
            <label class="muted" style="font-size:11.5px;">Exp. Youth<input type="number" min="5" value="${tierSim.expectedYouth}" data-v1940-t3-youth="${escapeHtml(drawerId)}" /></label>
            <label class="muted" style="font-size:11.5px;">Early $ (${tierSim.earlyCount})<input type="number" step="0.5" min="0" value="${tierSim.earlyFee}" data-v1940-t3-early="${escapeHtml(drawerId)}" /></label>
            <label class="muted" style="font-size:11.5px;">Regular $ (${tierSim.regularCount})<input type="number" step="0.5" min="0" value="${tierSim.regularFee}" data-v1940-t3-reg="${escapeHtml(drawerId)}" /></label>
            <label class="muted" style="font-size:11.5px;">Walk-In $ (${tierSim.walkInCount})<input type="number" step="0.5" min="0" value="${tierSim.walkInFee}" data-v1940-t3-walk="${escapeHtml(drawerId)}" /></label>
          </div>
          <div class="row-between">
            <span class="muted" style="font-size:12px;">Revenue $${tierSim.grossRevenue.toFixed(2)} vs Cost $${tierSim.totalCost.toFixed(2)}</span>
            <button type="button" class="emerald" data-v1940-t3-save="${escapeHtml(drawerId)}">Calculate 3-Tier Split</button>
          </div>
        </div>
      </div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>🎗️ Anonymous Campership &amp; Sponsor Fee-Waivers (Ann Brugger ext. 1216)</strong>
            <span class="pill good">${campRec.totalSpots} Spots • $${campRec.totalWaivedDollars.toFixed(2)}</span>
          </div>
          <div style="display:grid;grid-template-columns:0.9fr 66px 76px 1fr auto;gap:6px;">
            <input data-v1940-cw-unit="${escapeHtml(drawerId)}" aria-label="Unit Number" placeholder="Unit # (Zero PII)" />
            <input data-v1940-cw-spots="${escapeHtml(drawerId)}" type="number" min="1" value="2" aria-label="Youth spots covered" title="Spots" />
            <input data-v1940-cw-amt="${escapeHtml(drawerId)}" type="number" step="0.5" min="0" value="15" aria-label="Waived dollars per spot" title="$ / Spot" />
            <input data-v1940-cw-fund="${escapeHtml(drawerId)}" aria-label="Sponsor or campership fund" placeholder="HMC Campership / Sponsor" />
            <button type="button" class="primary" data-v1940-cw-add="${escapeHtml(drawerId)}">+ Offset</button>
          </div>
          ${campRec.rows.map((w) => `
            <div class="row-between" style="font-size:12.5px;">
              <span><strong>${escapeHtml(w.unitLabel)}</strong> — ${w.youthSpotsCovered} spot(s) × $${w.feeWaivedPerSpotUsd.toFixed(2)} = <strong>$${w.lineOffsetUsd.toFixed(2)}</strong> (${escapeHtml(w.sponsorOrFundLabel)})</span>
              <button type="button" data-v1940-cw-del="${escapeHtml(w.id)}" data-v1940-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          `).join('')}
        </div>

        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>🛡️ Duplicate Receipt &amp; 6% PA Sales-Tax Exemption Guard (ext. 1212)</strong>
            <span class="pill ${receiptAudit.pillCls}">${escapeHtml(receiptAudit.badge)}</span>
          </div>
          ${receiptAudit.isClean
            ? `<div class="muted" style="font-size:12.5px;">All itemized receipts passed duplicate &amp; 6% PA sales-tax exemption screening. Remember to present Hawk Mountain Council&rsquo;s PA Sales-Tax Exemption certificate at checkout!</div>`
            : `<div style="display:grid;gap:4px;font-size:12px;">
                ${receiptAudit.duplicateAlerts.map((d) => `<div style="color:#fbbf24;">⚠️ Duplicate Candidate: $${d.amount.toFixed(2)} — ${escapeHtml(d.description)} (${escapeHtml(d.reason)})</div>`).join('')}
                ${receiptAudit.paSalesTaxAlerts.map((t) => `<div style="color:#fca5a5;">🧾 PA 6% Sales Tax Flag: $${t.amount.toFixed(2)} (~$${t.estimatedRecoverableTaxUsd.toFixed(2)} tax) — ${escapeHtml(t.reason)}</div>`).join('')}
              </div>`}
        </div>
      </div>
    `;

    return drawerHtml(
      drawerId,
      '📊 Multi-Year Cost Inflation Forecaster, 3-Tier Pricing &amp; Beaver Center Fiscal Audit Vault',
      `<span class="pill ${tierSim.pillCls}">${escapeHtml(receiptAudit.isClean ? 'Audit Clean ✓' : 'Review Flags')}</span>`,
      body
    );
  };

  const renderAccessibilityPaAndBilingualDrawerHtml = (drawerId, scopedActs = []) => {
    const acc = appState.accessibilityAndCockpit || V700.buildDefaultWebAccessibilityAndCockpit();
    const pool = scopedActs.length ? scopedActs : (appState.activities || []);
    const selActId = window.__fahV1940BilingualActId || pool[0]?.id || '';
    const zonesEval = V700.evaluateWebAdaptiveAccessibilityZones(acc.adaptiveZones || []);
    const largeOn = Boolean(acc.largePrintPdfEnabled);

    const body = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Hands-free <strong>Camp-Truck 4-Tile Audio Cockpit</strong>, 1-tap <strong>Bluetooth PA Loudspeaker Soundboard</strong>, <strong>Pixel Watch 4 Tactile Alert Signatures</strong>, <strong>Adaptive Mobility &amp; Sensory-Quiet Zone</strong> tagging, <strong>WCAG AAA 14pt Large-Print Outdoor PDF</strong> mode, and <strong>1-Click Bilingual (<code>English + Español</code>) Family Welcome Guides</strong> (Brennan Malenovitch <code>ext. 1224</code>).</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" class="${largeOn ? 'emerald' : ''}" data-v1940-toggle-14pt="${escapeHtml(drawerId)}">${largeOn ? '🔎 14pt WCAG AAA Print ON ✓' : '🔎 Enable 14pt Large-Print Mode'}</button>
          <button type="button" class="primary" data-v1940-open-cockpit="${escapeHtml(drawerId)}">🚛 Open 4-Tile Camp-Truck Cockpit</button>
        </div>
      </div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;">
          <strong>📢 Offline Bluetooth PA Loudspeaker Soundboard</strong>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">
            ${V700.WEB_PA_SOUNDBOARD_ANNOUNCEMENTS.map(([code, lbl]) => `
              <button type="button" data-v1940-pa-preset="${escapeHtml(code)}">${escapeHtml(lbl)}</button>
            `).join('')}
          </div>
        </div>

        <div class="subtile" style="display:grid;gap:8px;">
          <strong>⌚ Pixel Watch 4 Distinct Tactile Alert Signatures</strong>
          <div class="muted" style="font-size:12px;">Unique wrist haptic waveforms so you can tell Medical Ch 3, Weather Holds, Score Logs &amp; 2-Min Warnings apart without looking down.</div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">
            ${V700.WEB_WATCH4_TACTILE_SIGNATURES.map((sig) => `
              <button type="button" class="${acc.lastTactileSignatureCode === sig.code ? 'emerald' : ''}" data-v1940-test-haptic="${escapeHtml(sig.code)}" data-v1940-drawer="${escapeHtml(drawerId)}" title="${escapeHtml(sig.description)}">${escapeHtml(sig.label)}</button>
            `).join('')}
          </div>
        </div>
      </div>

      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>🌎 Bilingual (English + Español) Family Guide PDF (ext. 1224)</strong>
            <button type="button" class="primary" data-v1940-print-bilingual="${escapeHtml(drawerId)}">🖨️ Print EN + ES Guide</button>
          </div>
          ${pool.length ? `
            <select data-v1940-bi-act="${escapeHtml(drawerId)}" aria-label="Select event for bilingual guide">
              ${pool.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === selActId ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'TBA')})</option>`).join('')}
            </select>
          ` : ''}
          <input data-v1940-bi-es-note="${escapeHtml(drawerId)}" value="${escapeHtml(acc.bilingualSpanishNotes || '')}" aria-label="Optional custom Spanish family note" placeholder="Optional custom Spanish note (e.g. Estacionamiento frente al pabellón principal)..." />
        </div>

        <div class="subtile" style="display:grid;gap:8px;">
          <div class="row-between">
            <strong>♿ Adaptive Mobility &amp; Sensory-Quiet Zone Planner</strong>
            <span class="pill good">${zonesEval.wheelchairAccessibleCount} Accessible • ${zonesEval.sensoryQuietCount} Quiet</span>
          </div>
          <div style="display:grid;grid-template-columns:1fr auto auto auto;gap:6px;align-items:center;">
            <input data-v1940-az-name="${escapeHtml(drawerId)}" aria-label="Station or sensory zone name" placeholder="Zone (e.g. HQ Decompression Tent / Accessible Restroom)" />
            <label class="muted" style="font-size:11.5px;display:inline-flex;gap:4px;align-items:center;"><input type="checkbox" checked data-v1940-az-wc="${escapeHtml(drawerId)}" /> ♿</label>
            <label class="muted" style="font-size:11.5px;display:inline-flex;gap:4px;align-items:center;"><input type="checkbox" data-v1940-az-quiet="${escapeHtml(drawerId)}" /> 🤫 Quiet</label>
            <button type="button" class="primary" data-v1940-az-add="${escapeHtml(drawerId)}">+ Zone</button>
          </div>
          ${zonesEval.zones.map((z) => `
            <div class="row-between" style="font-size:12.5px;">
              <span><strong>${escapeHtml(z.zoneName)}</strong> ${z.wheelchairAccessible !== false ? '♿ Accessible' : ''} ${z.isSensoryQuietZone ? '• 🤫 Sensory-Quiet' : ''}</span>
              <button type="button" data-v1940-az-del="${escapeHtml(z.id)}" data-v1940-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          `).join('')}
        </div>
      </div>
    `;

    return drawerHtml(
      drawerId,
      '🚛 Camp-Truck Audio Cockpit, PA Soundboard, Bilingual (EN/ES) Guide &amp; Adaptive Access',
      `<span class="pill ${largeOn ? 'good' : ''}">${largeOn ? '14pt AAA Print' : `${zonesEval.totalZones} Access Zones`}</span>`,
      body
    );
  };

  // =========================================================================
  // v20.0.0 — COUNCIL MULTI-DISTRICT FEDERATION HUB, PUBLIC EVENT MICRO-SITE
  // (?portal=<SLUG>), FULL-YEAR ROLLOVER, EXECUTIVE ANNUAL REPORT, SHA-256
  // .FAHCAPSULE VAULT, 10-PT ROLLING CHECKPOINTS & DUAL-PANE HQ WAR-ROOM
  // =========================================================================

  const renderCouncilFederationAndMicroSiteDrawerHtml = (drawerId, orgActs = yrActs) => {
    const fed = { ...V700.buildDefaultWebCouncilFederationHub(), ...(appState.councilFederation || {}) };
    const split = V700.computeWebFederationJointSplit(fed);
    const subCamps = Array.isArray(fed.subCampAssignments) ? fed.subCampAssignments : [];
    const baseOrigin = window.location.origin;
    const activeSlug = V700.sanitizeWebEventPortalSlug(
      fed.portalSlug || orgActs[0]?.title || fed.jointEventTitle || 'frontier-camporee'
    );
    const portalUrl = `${baseOrigin}/?portal=${encodeURIComponent(activeSlug)}`;
    const gmailFedUrl = V700.buildGmailComposeUrl({
      to: '',
      subject: `[Hawk Mountain Council Joint Federation] ${fed.jointEventTitle || 'Joint Camporee & Championship'} (${fed.jointTargetDate || yr})`,
      body: [
        `Hawk Mountain Council Joint Camporee / Championship Coordination:`,
        `• Frontier Chair: Chad D. Geist (DE Abby Rose Wertman ext. 1233)`,
        `• Black Rock DE: David McKeown (ext. 1217)`,
        `• Field Director / Outreach: Brennan Malenovitch (ext. 1224) • CEO / Outdoor Program: Andrew Nam (ext. 1225)`,
        `• Turnout & Cost Split (${split.totalYouth} Est. Youth @ $${split.perYouthCostUsd.toFixed(2)}/Scout):`,
        `  - Frontier District: ${split.frontierYouth}Y (${split.frontierPct}%) → $${split.frontierShareUsd.toFixed(2)}`,
        `  - Black Rock District: ${split.blackRockYouth}Y (${split.blackRockPct}%) → $${split.blackRockShareUsd.toFixed(2)}`,
        `  - Council At-Large: ${split.councilYouth}Y (${split.councilPct}%) → $${split.councilShareUsd.toFixed(2)}`,
        `• Public Event Micro-Site (Zero Youth PII): ${portalUrl}`,
      ].join('\n'),
    });

    const body = `
      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;align-content:start;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>🦅 Hawk Mountain Council Multi-District Federation (Frontier + Black Rock ext. 1217)</strong>
            <span class="pill good">${escapeHtml(split.cupLeaderBadge)}</span>
          </div>
          <div class="muted">Coordinate joint camporees &amp; Council championships with Black Rock DE <strong>David McKeown (ext. 1217)</strong>, Field Director <strong>Brennan Malenovitch (ext. 1224)</strong>, Frontier DE <strong>Abby Wertman (ext. 1233)</strong> &amp; CEO <strong>Andrew Nam (ext. 1225)</strong>.</div>
          <div style="display:grid;grid-template-columns:1.2fr 0.8fr;gap:6px;">
            <input value="${escapeHtml(fed.jointEventTitle || '')}" placeholder="Joint Event (e.g. HMC Joint Klondike / Camporall)" data-v2000-fed-title="${escapeHtml(drawerId)}" />
            <input type="date" value="${escapeHtml(fed.jointTargetDate || '')}" data-v2000-fed-date="${escapeHtml(drawerId)}" />
          </div>
          <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:6px;">
            <label class="muted">Frontier Y<input type="number" min="0" value="${split.frontierYouth}" data-v2000-fed-fy="${escapeHtml(drawerId)}" /></label>
            <label class="muted">Black Rock Y<input type="number" min="0" value="${split.blackRockYouth}" data-v2000-fed-bry="${escapeHtml(drawerId)}" /></label>
            <label class="muted">Council Y<input type="number" min="0" value="${split.councilYouth}" data-v2000-fed-cy="${escapeHtml(drawerId)}" /></label>
            <label class="muted">Shared $<input type="number" min="0" step="10" value="${split.sharedBudgetUsd}" data-v2000-fed-budget="${escapeHtml(drawerId)}" /></label>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr auto;gap:6px;align-items:end;">
            <label class="muted">Frontier Cup Pts<input type="number" min="0" value="${split.frontierCupPoints}" data-v2000-fed-fpts="${escapeHtml(drawerId)}" /></label>
            <label class="muted">Black Rock Cup Pts<input type="number" min="0" value="${split.blackRockCupPoints}" data-v2000-fed-brpts="${escapeHtml(drawerId)}" /></label>
            <button type="button" class="primary" data-v2000-fed-save="${escapeHtml(drawerId)}">Save Split ✓</button>
          </div>
          <div class="muted" style="font-size:12px;">
            <strong>Proportional Cost Split ($${split.perYouthCostUsd.toFixed(2)}/Scout):</strong>
            Frontier <strong>$${split.frontierShareUsd.toFixed(2)}</strong> (${split.frontierPct}%) •
            Black Rock <strong>$${split.blackRockShareUsd.toFixed(2)}</strong> (${split.blackRockPct}%) •
            Council <strong>$${split.councilShareUsd.toFixed(2)}</strong> (${split.councilPct}%)
          </div>
          <div style="display:grid;grid-template-columns:1fr 0.9fr 0.9fr auto;gap:6px;">
            <input placeholder="Sub-Camp / Station (e.g. Archery)" data-v2000-sc-name="${escapeHtml(drawerId)}" />
            <select data-v2000-sc-dist="${escapeHtml(drawerId)}">
              <option value="Frontier District">🧭 Frontier District</option>
              <option value="Black Rock District">🪨 Black Rock District</option>
              <option value="Council Outdoor Staff">🦅 Council Staff (1225)</option>
            </select>
            <input placeholder="Lead Name" data-v2000-sc-lead="${escapeHtml(drawerId)}" />
            <button type="button" data-v2000-sc-add="${escapeHtml(drawerId)}">+ Assign</button>
          </div>
          ${subCamps.map((sc) => `
            <div class="row-between" style="font-size:12.5px;">
              <span><strong>${escapeHtml(sc.subCampName)}</strong> → ${escapeHtml(sc.hostDistrict)} (${escapeHtml(sc.leadOwner || 'Lead')})</span>
              <button type="button" data-v2000-sc-del="${escapeHtml(sc.id)}" data-v2000-drawer="${escapeHtml(drawerId)}">✕</button>
            </div>
          `).join('')}
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" data-v2000-print-fed="${escapeHtml(drawerId)}">🖨️ Print Joint Federation Compact PDF</button>
            <a class="btn-link" href="${escapeHtml(gmailFedUrl)}" target="_blank" rel="noopener noreferrer">✉️ Email David (1217) &amp; Brennan (1224)</a>
          </div>
        </div>

        <div class="subtile" style="display:grid;gap:8px;align-content:start;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>🌐 Zero-PII Public Event Micro-Site Publisher (<code>?portal=${escapeHtml(activeSlug)}</code>)</strong>
            <span class="pill ${fed.portalPublished ? 'good' : ''}">${fed.portalPublished ? '🟢 LIVE PORTAL' : 'Draft'}</span>
          </div>
          <div class="muted">Publishes a read-only public event micro-site behind one QR / URL (<code>Countdown</code>, <code>Venue &amp; Parking</code>, <code>Packing Checklist</code>, <code>Live Weather / Hold Banner</code>, <code>Run-of-Show</code>, <code>Adaptive Zones</code>, <code>Top-5 Standings</code> &amp; <code>Volunteer Shift Link</code>) with <strong>strictly Zero Youth PII</strong>.</div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">
            <label class="muted">Source Activity
              <select data-v2000-portal-act="${escapeHtml(drawerId)}">
                ${(appState.activities || []).length
                  ? (appState.activities || []).map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === fed.portalLinkedActivityId ? 'selected' : ''}>${escapeHtml(a.title)} (${a.cycleYear})</option>`).join('')
                  : '<option value="">Joint Federation Event</option>'}
              </select>
            </label>
            <label class="muted">Event URL Slug
              <input value="${escapeHtml(activeSlug)}" placeholder="e.g. frontier-spring-camporee" data-v2000-portal-slug="${escapeHtml(drawerId)}" />
            </label>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="primary" data-v2000-portal-pub="${escapeHtml(drawerId)}">🚀 Publish / Refresh Public Micro-Site</button>
            ${fed.portalPublished ? `<button type="button" data-v2000-portal-unpub="${escapeHtml(drawerId)}">🔒 Unpublish</button>` : ''}
            <button type="button" data-copy-judge="${escapeHtml(portalUrl)}">📋 Copy Micro-Site Link</button>
            <a class="btn-link emerald" href="${escapeHtml(portalUrl)}" target="_blank" rel="noopener noreferrer">↗ Preview Portal</a>
          </div>
          <div class="subtile" style="font-size:12px;">
            <strong>Shareable QR / Public Link:</strong> <code>${escapeHtml(portalUrl)}</code>
          </div>
        </div>
      </div>
    `;

    return drawerHtml(
      drawerId,
      '🦅 Multi-District Council Federation Hub (ext. 1217 / 1224 / 1225) &amp; 🌐 Public Event Micro-Site Publisher',
      `<span class="pill ${fed.portalPublished ? 'good' : ''}">${fed.portalPublished ? `LIVE • ?portal=${escapeHtml(activeSlug)}` : `${split.totalYouth} Joint Scouts`}</span>`,
      body
    );
  };

  const renderAnnualRolloverExecutiveReportAndCapsuleVaultDrawerHtml = (drawerId) => {
    const curYr = Number(appState.selectedCycleYear) || 2027;
    const nextYr = curYr + 1;
    const execRep = V700.computeWebExecutiveYearInReview(appState, curYr);
    const ckpts = Array.isArray(appState.rollingCheckpoints) ? appState.rollingCheckpoints : [];

    const body = `
      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:10px;align-content:start;">
          <div>
            <strong>⏩ 1-Click &ldquo;Roll Forward Full Year&rdquo; Program Blueprint (${curYr} &rarr; ${nextYr})</strong>
            <div class="muted">Shifts your ${curYr} calendar to matching ${nextYr} Nth weekdays (e.g. 2nd Saturday / 3rd Saturday), promotes every <strong>AAR &ldquo;Fix Next Year&rdquo;</strong> note into a concrete ${nextYr} pre-event checklist task, preserves Run-of-Show &amp; fee models, and resets actual budgets/turnout to <strong>$0</strong>.</div>
          </div>
          <div style="display:grid;grid-template-columns:0.6fr 0.6fr auto;gap:8px;align-items:end;">
            <label class="muted">Source Year<input type="number" min="2025" max="2040" value="${curYr}" data-v2000-roll-from="${escapeHtml(drawerId)}" /></label>
            <label class="muted">Target Year<input type="number" min="2026" max="2041" value="${nextYr}" data-v2000-roll-to="${escapeHtml(drawerId)}" /></label>
            <button type="button" class="primary" data-v2000-roll-exec="${escapeHtml(drawerId)}">⏩ Roll Forward Year</button>
          </div>

          <hr style="border:none;border-top:1px solid var(--border);width:100%;margin:2px 0;" />

          <div>
            <div class="row-between" style="flex-wrap:wrap;gap:6px;">
              <strong>🏛️ Executive Year-in-Review Annual Report (${curYr})</strong>
              <span class="pill ${execRep.isZeroDeficit ? 'good' : 'warn'}">${execRep.netSurplus >= 0 ? '+' : '-'}$${Math.abs(execRep.netSurplus).toFixed(2)} Stewardship</span>
            </div>
            <div class="muted">Boardroom annual report for Frontier Key 3 &amp; CEO <strong>Andrew Nam (ext. 1225)</strong>: <strong>${execRep.eventCount}</strong> event(s) (${execRep.lockedCount} Council-locked), <strong>${execRep.totalYouth}Y / ${execRep.totalAdults}A</strong> turnout across <strong>${execRep.activeUnitsReached}/${execRep.totalTrackedUnits}</strong> units, and <strong>${execRep.totalVolunteerHours} hrs</strong> volunteer &amp; Good-Turn service.</div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="emerald" data-v2000-print-exec-report="${escapeHtml(drawerId)}">🖨️ Open / Print Executive Annual Report PDF</button>
          </div>
        </div>

        <div class="subtile" style="display:grid;gap:10px;align-content:start;">
          <div class="row-between" style="flex-wrap:wrap;gap:6px;">
            <strong>🔐 SHA-256 Verified <code>.fahcapsule</code> Vault &amp; 10-Point Rolling Checkpoints</strong>
            <span class="pill good">${ckpts.length}/10 Checkpoints</span>
          </div>
          <div class="muted">Cryptographic SHA-256 integrity-sealed <code>.fahcapsule</code> archive + automatic 10-point rolling restore ring buffer (blocks corrupted or tampered files before overwriting your workspace).</div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="primary" data-v2000-export-capsule="${escapeHtml(drawerId)}">🔐 Download SHA-256 .fahcapsule</button>
            <button type="button" class="emerald" data-v2000-create-ckpt="${escapeHtml(drawerId)}">📌 Save Rolling Checkpoint Now</button>
          </div>
          <label class="muted">♻️ Verify SHA-256 &amp; Restore from <code>.fahcapsule</code> File:
            <input type="file" accept=".fahcapsule,.json,application/json" data-v2000-import-capsule="${escapeHtml(drawerId)}" />
          </label>
          ${ckpts.length ? `
            <div style="display:grid;gap:6px;max-height:190px;overflow-y:auto;">
              ${ckpts.map((c, idx) => `
                <div class="row-between" style="padding:6px 8px;border-radius:8px;background:rgba(255,255,255,0.03);font-size:12px;">
                  <div>
                    <strong>#${idx + 1} ${escapeHtml(c.label || 'Checkpoint')}</strong>
                    <div class="muted" style="font-size:11px;">${escapeHtml(String(c.createdAtIso || '').slice(0, 16).replace('T', ' '))} • ${c.activityCount || 0} ev • SHA-256 <code>${escapeHtml(String(c.sha256Hex || '').slice(0, 10))}…</code></div>
                  </div>
                  <button type="button" data-v2000-restore-ckpt="${escapeHtml(c.id)}" data-v2000-drawer="${escapeHtml(drawerId)}">Restore</button>
                </div>
              `).join('')}
            </div>
          ` : '<div class="muted" style="font-size:12px;">No rolling checkpoints saved yet — click <strong>Save Rolling Checkpoint Now</strong> or run a Full-Year Rollover (auto-checkpoints first!).</div>'}
        </div>
      </div>
    `;

    return drawerHtml(
      drawerId,
      `⏩ 1-Click Full-Year Rollover (${curYr} → ${nextYr}), 🏛️ Executive Annual Report &amp; 🔐 SHA-256 .fahcapsule Vault`,
      `<span class="pill good">${ckpts.length}/10 Checkpoints • SHA-256</span>`,
      body
    );
  };

  const renderWarRoomWorkspaceWrapHtml = (innerWorkspaceHtml, orgKey = activeTab) => {
    const warOn = Boolean(appState.councilFederation?.warRoomDualPaneEnabled);
    if (!warOn) return innerWorkspaceHtml;

    const activeDispatches = (appState.tacticalDispatches || []).filter((d) => !d.resolved);
    const holdBanner = formatActiveWeatherHoldBanner(appState.derbyAndCheckIn?.lastWeatherHoldEpochMs);
    const rollCalls = Array.isArray(appState.shelterRollCalls) ? appState.shelterRollCalls : [];
    const accounted = rollCalls.filter((r) => r.accountedFor).length;
    const hydEval = V700.evaluateWebHeatIndexHydrationTier(
      appState.hydrationBellConfig?.observedTempF ?? 72,
      appState.hydrationBellConfig?.observedHumidityPct ?? 50
    );
    const rotPeriod = appState.rotationConfig?.activePeriodNumber || 1;
    const ckptCount = Array.isArray(appState.rollingCheckpoints) ? appState.rollingCheckpoints.length : 0;

    return `
      <div class="war-room-split">
        <aside class="war-room-rail no-print" aria-label="HQ War-Room Tactical Command Desk">
          <div class="row-between">
            <div>
              <div class="eyebrow">Foldable / Tablet / Chromebook</div>
              <strong>🖥️ HQ War-Room Command Desk</strong>
            </div>
            <button type="button" data-v2000-toggle-warroom="1">Exit Split ✕</button>
          </div>

          <div class="subtile" style="display:grid;gap:6px;">
            <div class="row-between">
              <strong>⚡ Weather &amp; Shelter Roll-Call</strong>
              <span class="pill ${holdBanner ? 'urgent' : 'good'}">${holdBanner ? '30m HOLD' : `${hydEval.heatIndexF}°F HI`}</span>
            </div>
            <div class="muted" style="font-size:12px;">${holdBanner ? escapeHtml(holdBanner) : escapeHtml(hydEval.badge)} • Period #${rotPeriod} • Shelter: <strong>${accounted}/${rollCalls.length}</strong> units accounted</div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              <button type="button" class="${holdBanner ? '' : 'primary'}" data-v2000-war-hold="${holdBanner ? 'CLEAR' : 'START'}">${holdBanner ? '✓ Clear Hold' : '⚡ 30m Weather Hold'}</button>
              <button type="button" data-v2000-war-ckpt="1">📌 Checkpoint (${ckptCount}/10)</button>
            </div>
          </div>

          <div class="subtile" style="display:grid;gap:6px;">
            <div class="row-between">
              <strong>📻 Radio Net (Ch 1 HQ • Ch 3 Med)</strong>
              <span class="pill ${activeDispatches.length ? 'warn' : 'good'}">${activeDispatches.length} Active</span>
            </div>
            <div style="display:grid;grid-template-columns:0.85fr 1fr auto;gap:6px;">
              <select id="warRoomDispKind">
                <option value="HQ_OPS">📻 Ch 1 HQ</option>
                <option value="MEDICAL_FIRST_AID">🚑 Ch 3 Med</option>
                <option value="SUPPLY_RUNNER">📦 Supply</option>
                <option value="SAFETY_HOLD">⚡ Safety</option>
              </select>
              <input id="warRoomDispZone" placeholder="Zone / Note..." />
              <button type="button" class="primary" id="warRoomPostDispBtn">Log</button>
            </div>
            ${activeDispatches.length
              ? activeDispatches.slice(0, 5).map((d) => `
                  <div class="row-between" style="font-size:12px;padding:5px 7px;border-radius:8px;background:rgba(255,255,255,0.04);">
                    <span><strong>${escapeHtml(d.kind)}</strong> @ ${escapeHtml(d.zoneLabel)} (${escapeHtml(d.timestampLabel || '')})</span>
                    <button type="button" data-resolve-disp="${escapeHtml(d.id)}">✓</button>
                  </div>
                `).join('')
              : '<div class="muted" style="font-size:12px;">Radio net clear — all stations nominal.</div>'}
          </div>

          ${rollCalls.length ? `
            <div class="subtile" style="display:grid;gap:5px;max-height:200px;overflow-y:auto;">
              <strong>🏠 Shelter Unit Accountability (${accounted}/${rollCalls.length})</strong>
              ${rollCalls.slice(0, 14).map((rc) => `
                <div class="row-between" style="font-size:12px;">
                  <span>${escapeHtml(rc.unitLabel)} (${escapeHtml(rc.shelterZone || 'Shelter')})</span>
                  <button type="button" class="pill ${rc.accountedFor ? 'good' : 'urgent'}" data-v2000-war-rc="${escapeHtml(rc.id)}">${rc.accountedFor ? 'Safe ✓' : 'Missing'}</button>
                </div>
              `).join('')}
            </div>
          ` : ''}
        </aside>

        <div>${innerWorkspaceHtml}</div>
      </div>
    `;
  };


  // =========================================================================
  // 1. CUB SCOUTS (PACKS) WORKSPACE
  // =========================================================================
  if (activeTab === 'CUB_SCOUTS') {
    const cars = dc.derbyCars || [];
    const heats = dc.perfectNHeats || [];
    const pendingHeats = heats.filter((h) => !h.completed);
    const activeHeat = pendingHeats[0] || heats[heats.length - 1];
    const cubSpring = appState.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
    const activeCubPacks = packsOnly.filter((p) => cubActs.some((a) => ['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[p.id]))).length;

    document.getElementById('heroEyebrow').textContent = `🏕️ Cub Scouts • Frontier Packs`;
    document.getElementById('heroTitle').textContent = `Cub Scout Events & Pack Operations`;
    document.getElementById('heroSub').textContent = `Organized by Event Stage: 1) Plan & Schedule • 2) Safety & Setup • 3) Live Ops & Scoring • 4) Closeout & Restock`;
    document.getElementById('kpiStrip').innerHTML = `
      <div class="kpi"><div class="kpi-label">Cycle Year</div><div class="kpi-val">${yr}</div></div>
      <div class="kpi"><div class="kpi-label">Cub Events Locked</div><div class="kpi-val">${cubActs.filter((a) => a.dateLockStatus === 'COUNCIL_LOCKED').length}/${cubActs.length}</div></div>
      <div class="kpi"><div class="kpi-label">Frontier Cub Packs</div><div class="kpi-val">${activeCubPacks}/${packsOnly.length} Active</div></div>
      <div class="kpi"><div class="kpi-label">Pinewood Derby</div><div class="kpi-val">${cars.length} Cars</div></div>
      <div class="kpi"><div class="kpi-label">Spring Entries</div><div class="kpi-val">${(cubSpring.entries || []).length} Craft</div></div>
    `;

    const derbyDrawerBody = `
      <div class="row-between">
        <div class="muted">Every inspected car runs once in Lanes 1–4 with electronic timer auto-place parsing &amp; PA heat callouts.</div>
        <button type="button" class="emerald" id="buildPerfectNBtn" ${cars.length ? '' : 'disabled'}>Build 4-Lane Heats (${cars.length} Cars)</button>
      </div>
      <div style="display:grid;grid-template-columns:0.8fr 1.1fr 1fr auto;gap:8px;">
        <input id="pwCarNum" placeholder="Car #" />
        <input id="pwPack" placeholder="Pack #" />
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
      ` : `<div class="muted">Check in cars by Car # &amp; Pack # above (Zero Youth PII), then click Build 4-Lane Heats.</div>`}
      <div style="display:grid;gap:6px;">
        ${derbyStandings.slice(0, 8).map((c, idx) => `
          <div class="subtile"><div class="row-between"><strong>#${idx + 1} Car #${escapeHtml(c.carNumber)} (${escapeHtml(c.unitLabel)} • ${escapeHtml(c.rankLabel)})</strong><span class="pill good">${c.points} pts${c.averageSec > 0 ? ` • ${c.averageSec.toFixed(3)}s` : ''}</span></div></div>
        `).join('')}
      </div>
    `;

    const cubPlanEventsBody = `
      <div class="row-between">
        <div class="muted">Your ${yr} Cub Scout events, Break-Even Turnout Simulator &amp; Frontier Cub Pack roster.</div>
        ${cycleSwitcherHtml()}
      </div>
      <div class="grid-2">
        ${cubActs.length ? cubActs.map(renderActivityCardHtml).join('') : renderEmptyEventsCardHtml('Cub Scout')}
        ${renderUnitRosterCardHtml('PACK', packsOnly, cubActs, 'Frontier Cub Scout Packs Roster', 'Add Frontier Pack (e.g. Pack 412)')}
      </div>
    `;

    let cubStageHtml = '';
    if (activeStage === 'PLAN') {
      cubStageHtml = `
        ${drawerHtml('cub-plan-events', `📅 ${yr} Cub Events, Budget Simulator &amp; Frontier Packs Roster`, `<span class="pill good">${cubActs.length} Events • ${packsOnly.length} Packs</span>`, cubPlanEventsBody)}
        ${renderCouncilFederationAndMicroSiteDrawerHtml('cub-fed-portal', cubActs)}
        ${renderHybridAiCoPilotDrawerHtml('cub-ai-copilot', cubActs)}
        ${renderLeaderGuideDrawerHtml('CUB_SCOUTS', 'cub-v13-guide', cubActs)}
        ${renderMidwayMatrixDrawerHtml('cub-midway', 'CUB_SCOUTS')}
        ${renderAdvancementDrawerHtml('CUB_SCOUTS', 'cub-v13-adv', cubActs)}
        ${renderCrossoverBridgeDrawerHtml('cub-v13-crossover', cubActs)}
        ${renderCommissaryDrawerHtml('CUB_SCOUTS', 'cub-commissary', cubActs)}
      `;
    } else if (activeStage === 'SAFETY') {
      cubStageHtml = `
        ${renderDressRehearsalSimulatorDrawerHtml('cub-dress-rehearsal', cubActs)}
        ${renderAccessibilityPaAndBilingualDrawerHtml('cub-access-pa', cubActs)}
        ${renderNwsWeatherDrawerHtml('CUB_SCOUTS', 'cub-weather', cubActs)}
        ${renderSafeAndRangeDrawerHtml('CUB_SCOUTS', 'cub-w3-safe', cubActs)}
        ${drawerHtml('cub-rotation', `🔔 Den &amp; Pack Station Bell Rotation Matrix`, `<span class="pill">Period ${appState.rotationConfig?.activePeriodNumber || 1}</span>`, renderRotationBodyHtml())}
        ${renderStationPlacardsDrawerHtml('cub-placards', cubActs, 'ROTATIONS')}
      `;
    } else if (activeStage === 'LIVE') {
      cubStageHtml = `
        ${renderLiveCommandPillControlDrawerHtml('cub-live-pill')}
        ${renderMultiDeviceHqRoomDrawerHtml('cub-hq-room')}
        ${renderExpressQrGateAndAveryDrawerHtml('cub-qr-express', cubActs, true)}
        ${drawerHtml('cub-derby', '🏎️ Pinewood Derby Perfect-N 4-Lane Engine &amp; Electronic Timer', `<span class="pill good">${cars.length} Cars • ${dc.heatsCompleted || 0}/${heats.length} Heats</span>`, derbyDrawerBody)}
        ${renderTrackTimerBallotAndShowrunnerDrawerHtml('cub-timer-ballot')}
        ${renderDerbyPitQueueDrawerHtml('cub-w4-pit', cubActs)}
        ${renderDoubleElimBracketDrawerHtml('cub-de-bracket')}
        ${renderFishingDerbyDrawerHtml('cub-fishing')}
        ${renderCustomCompDrawerHtml('CUB_SCOUTS', 'cub-custom-comp')}
        ${renderChiefJudgeAuditDrawerHtml('CUSTOM_COMPETITION', 'cub-w4-audit')}
        ${renderMeshSyncDrawerHtml('cub-w4-mesh', cubActs)}
        ${renderShelterRollCallDrawerHtml('CUB_SCOUTS', 'cub-shelter', cubActs)}
      `;
    } else {
      cubStageHtml = `
        ${renderTrackTimerBallotAndShowrunnerDrawerHtml('cub-closeout-showrunner')}
        ${renderCertificatesDrawerHtml('CUB_SCOUTS', 'cub-certs', cubActs)}
        ${renderSupplyBurnDrawerHtml('cub-w4-burn', cubActs)}
        ${renderCarryoverCreditDrawerHtml('cub-carryover', cubActs)}
      `;
    }

    canvas.innerHTML = renderWarRoomWorkspaceWrapHtml(`
      <div class="org-workspace">
        ${renderLiveCommandPillBannerHtml()}
        ${renderActiveShelterBannerHtml('CUB_SCOUTS', cubActs)}
        ${renderLifecycleStageBarHtml()}
        ${cubStageHtml}
      </div>
    `, 'CUB_SCOUTS');
  }

  // =========================================================================
  // 2. SCOUTS BSA (TROOPS) WORKSPACE
  // =========================================================================
  else if (activeTab === 'SCOUTS_BSA') {
    const activeTroops = troopsOnly.filter((t) => bsaActs.some((a) => ['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[t.id]))).length;
    const scenarios = appState.medicalScenarios?.length ? appState.medicalScenarios : DEFAULT_SCENARIOS;

    document.getElementById('heroEyebrow').textContent = `⚜️ Scouts BSA • Frontier Troops`;
    document.getElementById('heroTitle').textContent = `Troop Events, First Aid Meet & Klondike HQ`;
    document.getElementById('heroSub').textContent = `Organized by Event Stage: 1) Plan & Schedule • 2) Safety & Setup • 3) Live Ops & Scoring • 4) Closeout & Restock`;
    document.getElementById('kpiStrip').innerHTML = `
      <div class="kpi"><div class="kpi-label">Cycle Year</div><div class="kpi-val">${yr}</div></div>
      <div class="kpi"><div class="kpi-label">Frontier Troops</div><div class="kpi-val">${activeTroops}/${troopsOnly.length} Active</div></div>
      <div class="kpi"><div class="kpi-label">Live Judge Room</div><div class="kpi-val">${room.roomCode ? escapeHtml(room.roomCode) : 'Ready'}</div></div>
      <div class="kpi"><div class="kpi-label">First Aid Patrols</div><div class="kpi-val">${standings.length} Ranked</div></div>
      <div class="kpi"><div class="kpi-label">Klondike Patrols</div><div class="kpi-val">${klondikeStandings.length} Ranked</div></div>
    `;

    const firstAidBody = `
      <div class="row-between">
        <div class="muted">Volunteer station judges scan/open a link on any phone (zero app install) and stream patrol scores straight to Chief Judge &amp; Gym-TV.</div>
        <button type="button" id="paFirstAidBtn">🔊 PA Scenario Start</button>
      </div>
      <div class="subtile">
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
        <input id="faUnit" placeholder="Troop #" />
        <input id="faPatrol" placeholder="Patrol Name (Zero PII)" />
      </div>
      <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px;">
        <label class="muted">Safety/20<input id="faS1" type="number" min="0" max="20" value="18" /></label>
        <label class="muted">Skill/40<input id="faS2" type="number" max="40" min="0" value="36" /></label>
        <label class="muted">Team/20<input id="faS3" type="number" min="0" max="20" value="18" /></label>
        <label class="muted">EMS/20<input id="faS4" type="number" min="0" max="20" value="18" /></label>
      </div>
      <div><button type="button" class="primary" id="saveFaBtn">Record HQ Patrol Score</button></div>
      <div style="display:grid;gap:8px;">
        ${standings.map((s, idx) => `
          <div class="subtile"><div class="row-between"><strong>#${idx + 1} ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</strong><span class="pill good">${s.total} pts (${s.stations} stn)</span></div></div>
        `).join('')}
      </div>
    `;

    const klondikeBody = `
      <div class="muted">Score patrol sled gear inspection (0–28 pts), 6 Yukon town checkpoints (0–20 pts each), Gold Nuggets bonus, and Sled Sprint stopwatch seconds (synced with Pixel Watch 4).</div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
        <input id="klUnit" placeholder="Troop #" />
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
      <div><button type="button" class="primary" id="saveKlondikeBtn">+ Record Klondike Patrol Score</button></div>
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
    `;

    const scenariosBody = `
      <div class="row-between">
        <div class="muted">Official victim moulage, acting cues, supplies &amp; 100-pt clinical rubric keys for all 12 stations.</div>
        <button type="button" class="primary" onclick="window.print()">Print Scenario Packet</button>
      </div>
      <div class="grid-2">
        ${scenarios.map((sc) => `
          <div class="subtile">
            <strong>${escapeHtml(sc.title)}</strong>
            <div class="muted"><strong>Prompt:</strong> ${escapeHtml(sc.prompt)}</div>
            <div class="muted"><strong>Moulage:</strong> ${escapeHtml(sc.moulage)}</div>
            <div class="muted"><strong>Supplies:</strong> ${escapeHtml(sc.supplies)}</div>
            <div class="muted"><strong>Rubric:</strong> ${escapeHtml(sc.rubricKey)}</div>
          </div>
        `).join('')}
      </div>
    `;

    const bsaPlanEventsBody = `
      <div class="row-between">
        <div class="muted">Your ${yr} Scouts BSA events, Break-Even Turnout Simulator &amp; Frontier Troops roster.</div>
        ${cycleSwitcherHtml()}
      </div>
      <div class="grid-2">
        ${bsaActs.length ? bsaActs.map(renderActivityCardHtml).join('') : renderEmptyEventsCardHtml('Scouts BSA')}
        ${renderUnitRosterCardHtml('TROOP', troopsOnly, bsaActs, 'Frontier Scouts BSA Troops Roster', 'Add Frontier Troop (e.g. Troop 415)')}
      </div>
    `;

    let bsaStageHtml = '';
    if (activeStage === 'PLAN') {
      bsaStageHtml = `
        ${drawerHtml('bsa-plan-events', `📅 ${yr} Troop Events, Budget Simulator &amp; Troops Roster`, `<span class="pill good">${bsaActs.length} Events • ${troopsOnly.length} Troops</span>`, bsaPlanEventsBody)}
        ${renderCouncilFederationAndMicroSiteDrawerHtml('bsa-fed-portal', bsaActs)}
        ${renderHybridAiCoPilotDrawerHtml('bsa-ai-copilot', bsaActs)}
        ${renderCrossCommitteeSynergyDrawerHtml('bsa-cross-synergy')}
        ${renderLeaderGuideDrawerHtml('SCOUTS_BSA', 'bsa-v13-guide', bsaActs)}
        ${renderMidwayMatrixDrawerHtml('bsa-midway', 'SCOUTS_BSA')}
        ${renderAdvancementDrawerHtml('SCOUTS_BSA', 'bsa-v13-adv', bsaActs)}
        ${renderCrossoverBridgeDrawerHtml('bsa-v13-crossover', bsaActs)}
        ${renderCommissaryDrawerHtml('SCOUTS_BSA', 'bsa-commissary', bsaActs)}
      `;
    } else if (activeStage === 'SAFETY') {
      bsaStageHtml = `
        ${renderDressRehearsalSimulatorDrawerHtml('bsa-dress-rehearsal', bsaActs)}
        ${renderAccessibilityPaAndBilingualDrawerHtml('bsa-access-pa', bsaActs)}
        ${renderOfflineVectorTrailMapDrawerHtml('bsa-trail-map')}
        ${renderNwsWeatherDrawerHtml('SCOUTS_BSA', 'bsa-weather', bsaActs)}
        ${renderSafeAndRangeDrawerHtml('SCOUTS_BSA', 'bsa-w3-safe', bsaActs)}
        ${renderNcapShortTermCampVaultDrawerHtml('bsa-ncap')}
        ${drawerHtml('bsa-scenarios', '📋 12 Sealed First Aid Medical Scenarios &amp; Moulage Vault', `<span class="pill">12 Scenarios</span>`, scenariosBody)}
        ${renderStationPlacardsDrawerHtml('bsa-placards', bsaActs, 'FIRST_AID')}
      `;
    } else if (activeStage === 'LIVE') {
      bsaStageHtml = `
        ${renderLiveCommandPillControlDrawerHtml('bsa-live-pill')}
        ${renderMultiDeviceHqRoomDrawerHtml('bsa-hq-room')}
        ${renderExpressQrGateAndAveryDrawerHtml('bsa-qr-express', bsaActs, false)}
        ${drawerHtml('bsa-first-aid', '🩺 Live Multi-Judge Room &amp; 100-Pt First Aid Meet Scorer', `<span class="pill ${room.isOpen ? 'good' : ''}">${room.roomCode ? `${room.isOpen ? 'LIVE' : 'LOCKED'} • ${escapeHtml(room.roomCode)}` : `${standings.length} Patrols`}</span>`, firstAidBody)}
        ${drawerHtml('bsa-klondike', '🛷 Klondike Derby &amp; Camporee Scorer (Sled + 6 Towns + Sprint)', `<span class="pill good">${klondikeStandings.length} Patrols</span>`, klondikeBody)}
        ${renderOrienteeringGridDrawerHtml('bsa-w4-ort', bsaActs)}
        ${renderCampfireProgramDrawerHtml('bsa-campfire')}
        ${renderFishingDerbyDrawerHtml('bsa-fishing')}
        ${renderCustomCompDrawerHtml('SCOUTS_BSA', 'bsa-custom-comp')}
        ${renderChiefJudgeAuditDrawerHtml('FIRST_AID_MEET', 'bsa-w4-audit')}
        ${renderMeshSyncDrawerHtml('bsa-w4-mesh', bsaActs)}
        ${renderShelterRollCallDrawerHtml('SCOUTS_BSA', 'bsa-shelter', bsaActs)}
      `;
    } else {
      bsaStageHtml = `
        ${renderConservationImpactDrawerHtml('bsa-conservation')}
        ${renderCertificatesDrawerHtml('SCOUTS_BSA', 'bsa-certs', bsaActs)}
        ${renderSupplyBurnDrawerHtml('bsa-w4-burn', bsaActs)}
        ${renderCarryoverCreditDrawerHtml('bsa-carryover', bsaActs)}
      `;
    }

    canvas.innerHTML = renderWarRoomWorkspaceWrapHtml(`
      <div class="org-workspace">
        ${renderLiveCommandPillBannerHtml()}
        ${renderActiveShelterBannerHtml('SCOUTS_BSA', bsaActs)}
        ${renderLifecycleStageBarHtml()}
        ${bsaStageHtml}
      </div>
    `, 'SCOUTS_BSA');
  }

  // =========================================================================
  // 3. DISTRICT DAY CAMP WORKSPACE
  // =========================================================================
  else if (activeTab === 'DAY_CAMP') {
    const dcAct = dayCampActs[0] || yrActs[0] || {};
    const dcRoles = appState.dayCampSupport || [];
    const filledRoles = dcRoles.reduce((s, r) => s + (Number(r.filledCount) || 0), 0);
    const neededRoles = dcRoles.reduce((s, r) => s + Math.max(1, Number(r.neededCount) || 1), 0);
    const hospActId = window.__fahHospAct || dcAct.id || '';
    const hospAct = yrActs.find((a) => a.id === hospActId) || dcAct;
    const hospYouth = (Number(hospAct.checkedInYouth) || 0) > 0 ? Number(hospAct.checkedInYouth) : (Number(hospAct.expectedYouthForBudget) || 60);
    const hospAdults = (Number(hospAct.checkedInAdults) || 0) > 0 ? Number(hospAct.checkedInAdults) : Math.max(10, Math.round(hospYouth / 4) + confirmedTeam);
    const hospPlan = computeHospitalityPlan(hospYouth, hospAdults, hospAct.budgetNotes || '');
    const allergyText = Object.entries(hospPlan.allergyBreakdown).map(([k, v]) => `${v} ${k}`).join(' • ') || 'None flagged in CSV notes yet';

    document.getElementById('heroEyebrow').textContent = `☀️ Frontier District Day Camp`;
    document.getElementById('heroTitle').textContent = `Day Camp Supplemental Stations & Support`;
    document.getElementById('heroSub').textContent = `Organized by Camp Stage: 1) Plan & Staffing • 2) Safety & Setup • 3) Live Camp Ops • 4) Closeout & Restock`;
    document.getElementById('kpiStrip').innerHTML = `
      <div class="kpi"><div class="kpi-label">Cycle Year</div><div class="kpi-val">${yr}</div></div>
      <div class="kpi"><div class="kpi-label">Camp Date</div><div class="kpi-val">${escapeHtml(dcAct.targetDate || 'Not Set')}</div></div>
      <div class="kpi"><div class="kpi-label">Supplemental Roles</div><div class="kpi-val">${filledRoles}/${neededRoles} Filled</div></div>
      <div class="kpi"><div class="kpi-label">Camp Headcount</div><div class="kpi-val">${hospPlan.youthCount}Y / ${hospPlan.adultAndStaffCount}A</div></div>
      <div class="kpi"><div class="kpi-label">5-Gal Water Igloos</div><div class="kpi-val">${hospPlan.fiveGalIgloosNeeded} Igloos</div></div>
    `;

    const hospDrawerBody = `
      <div class="muted">Auto-scales 5-gal potable water igloos, volunteer coffee &amp; dedicated allergy-safe packs from anonymous CSV dietary flags.</div>
      <label class="muted">Activity Basis
        <select id="hospActSelect">${yrActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === hospAct.id ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}</select>
      </label>
      <div class="subtile">
        <div><strong>Headcount Basis:</strong> ${hospPlan.youthCount} Youth + ${hospPlan.adultAndStaffCount} Adults/Staff (${hospPlan.totalParticipants} total)</div>
        <div><strong>Hydration:</strong> ${hospPlan.waterGallons} gal potable water (<strong>${hospPlan.fiveGalIgloosNeeded} × 5-gal igloos</strong>)</div>
        <div><strong>Staff Coffee:</strong> ${hospPlan.adultCoffeeCups} hot cups • <strong>Snacks / Cracker Barrel:</strong> ${hospPlan.totalParticipants} servings</div>
        <div><strong>Allergy-Safe Packs (${hospPlan.dedicatedAllergySafePacks}):</strong> ${escapeHtml(allergyText)}</div>
        <div><strong>Estimated Hospitality Cost:</strong> $${hospPlan.estimatedCostUsd.toFixed(2)}</div>
      </div>
      <div><button type="button" class="primary" id="pushHospLedgerBtn">+ Push Hospitality ($${hospPlan.estimatedCostUsd.toFixed(2)}) to Council Receipt Ledger</button></div>
    `;

    const campPlanBody = `
      <div class="row-between">
        <div class="muted">Dedicated workspace for your ${yr} Day Camp dates and supplemental volunteer station roles.</div>
        ${cycleSwitcherHtml()}
      </div>
      <div class="grid-2">
        ${dayCampActs.length ? dayCampActs.map(renderActivityCardHtml).join('') : renderEmptyEventsCardHtml('District Day Camp')}
        <div class="card">
          <div class="row-between">
            <div>
              <h3>Supplemental Day Camp Station &amp; Ops Roles</h3>
              <div class="muted">Track supplemental volunteer &amp; station commitments requested by the District Day Camp Lead.</div>
            </div>
            <span class="pill ${filledRoles >= neededRoles && neededRoles > 0 ? 'good' : 'warn'}">${filledRoles}/${neededRoles} Filled</span>
          </div>
          <div style="display:grid;gap:10px;">
            ${dcRoles.map((r) => `
              <div class="subtile">
                <div class="row-between">
                  <strong>${escapeHtml(r.title)}</strong>
                  <div style="display:flex;gap:6px;align-items:center;">
                    <button type="button" data-dc-delta="-1" data-dc-id="${escapeHtml(r.id)}">−</button>
                    <span class="pill ${(Number(r.filledCount) || 0) >= (Number(r.neededCount) || 1) ? 'good' : 'warn'}">${Number(r.filledCount) || 0}/${Number(r.neededCount) || 1}</span>
                    <button type="button" data-dc-delta="1" data-dc-id="${escapeHtml(r.id)}">+</button>
                  </div>
                </div>
              </div>
            `).join('')}
          </div>
          <div style="display:grid;grid-template-columns:1fr 90px auto;gap:8px;">
            <input id="newDcRoleTitle" placeholder="Add Day Camp station / ops need..." />
            <input id="newDcRoleNeed" type="number" min="1" value="2" title="Volunteers needed" />
            <button type="button" class="primary" id="addDcRoleBtn">+ Role</button>
          </div>
        </div>
      </div>
    `;

    let campStageHtml = '';
    if (activeStage === 'PLAN') {
      campStageHtml = `
        ${drawerHtml('camp-plan-events', `📅 ${yr} Day Camp Schedule &amp; Supplemental Station Staffing`, `<span class="pill good">${filledRoles}/${neededRoles} Filled</span>`, campPlanBody)}
        ${renderCouncilFederationAndMicroSiteDrawerHtml('camp-fed-portal', dayCampActs)}
        ${renderFiveDayCampPlanAndCrierDrawerHtml('camp-5day-plan')}
        ${renderFiveDaySupplyRationingDrawerHtml('camp-rations')}
        ${renderLeaderGuideDrawerHtml('DAY_CAMP', 'camp-v13-guide', dayCampActs)}
        ${renderAdvancementDrawerHtml('DAY_CAMP', 'camp-v13-adv', dayCampActs)}
        ${drawerHtml('camp-hosp', '🧊 Camp Hospitality, 5-Gal Water Igloo &amp; Allergy Calculator', `<span class="pill good">${hospPlan.waterGallons} gal • $${hospPlan.estimatedCostUsd.toFixed(2)}</span>`, hospDrawerBody)}
        ${renderCommissaryDrawerHtml('DAY_CAMP', 'camp-commissary', dayCampActs)}
      `;
    } else if (activeStage === 'SAFETY') {
      campStageHtml = `
        ${renderDressRehearsalSimulatorDrawerHtml('camp-dress-rehearsal', dayCampActs)}
        ${renderAccessibilityPaAndBilingualDrawerHtml('camp-access-pa', dayCampActs)}
        ${renderOfflineVectorTrailMapDrawerHtml('camp-trail-map')}
        ${renderNwsWeatherDrawerHtml('DAY_CAMP', 'camp-weather', dayCampActs)}
        ${renderNcapShortTermCampVaultDrawerHtml('camp-ncap')}
        ${renderSafeAndRangeDrawerHtml('DAY_CAMP', 'camp-w3-safe', dayCampActs)}
        ${drawerHtml('camp-rotation', '🔔 Day Camp Den Bell Rotation Schedule', `<span class="pill">Period ${appState.rotationConfig?.activePeriodNumber || 1}</span>`, renderRotationBodyHtml())}
        ${renderStationPlacardsDrawerHtml('camp-placards', dayCampActs, 'ROTATIONS')}
      `;
    } else if (activeStage === 'LIVE') {
      campStageHtml = `
        ${renderLiveCommandPillControlDrawerHtml('camp-live-pill')}
        ${renderHeatIndexHydrationBellDrawerHtml('camp-hydration-bell')}
        ${renderDailyDenParityDrawerHtml('camp-den-parity')}
        ${renderOrienteeringGridDrawerHtml('camp-w4-ort', dayCampActs)}
        ${renderCustomCompDrawerHtml('DAY_CAMP', 'camp-custom-comp')}
        ${renderMeshSyncDrawerHtml('camp-w4-mesh', dayCampActs)}
        ${renderShelterRollCallDrawerHtml('DAY_CAMP', 'camp-shelter', dayCampActs)}
      `;
    } else {
      campStageHtml = `
        ${renderCertificatesDrawerHtml('DAY_CAMP', 'camp-certs', dayCampActs)}
        ${renderSupplyBurnDrawerHtml('camp-w4-burn', dayCampActs)}
        ${renderCarryoverCreditDrawerHtml('camp-carryover', dayCampActs)}
      `;
    }

    canvas.innerHTML = renderWarRoomWorkspaceWrapHtml(`
      <div class="org-workspace">
        ${renderLiveCommandPillBannerHtml()}
        ${renderActiveShelterBannerHtml('DAY_CAMP', dayCampActs)}
        ${renderLifecycleStageBarHtml()}
        ${campStageHtml}
      </div>
    `, 'DAY_CAMP');
  }

  // =========================================================================
  // 4. FRONTIER DISTRICT COMMITTEE & SUPPORT TEAM WORKSPACE
  // =========================================================================
  else if (activeTab === 'FRONTIER_DISTRICT') {
    const members = appState.teamMembers || [];
    const volBoard = appState.volunteerShiftBoard || { shifts: [...V700.DEFAULT_VOLUNTEER_SHIFTS], pendingClaims: [] };
    const volClaims = Array.isArray(volBoard.pendingClaims) ? volBoard.pendingClaims : [];
    const focusedVolActId = volBoard.focusedActivityId || yrActs[0]?.id || '';
    const volLink = volBoard.boardCode ? `${baseOrigin}/?volunteerBoard=${encodeURIComponent(volBoard.boardCode)}` : '';
    const nextEventGate = yrActs.map((a) => a.targetDate).filter(Boolean).sort()[0] || '';
    const inactivePacks = packsOnly.filter((u) => cubActs.every((a) => !['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[u.id])));
    const inactiveTroops = troopsOnly.filter((u) => bsaActs.every((a) => !['REGISTERED', 'CHECKED_IN'].includes((a.unitParticipation || {})[u.id])));
    const focusedBoardId = board.focusedActivityId || yrActs[0]?.id || '';
    const boardLink = board.boardCode ? `${baseOrigin}/?eventBoard=${encodeURIComponent(board.boardCode)}` : '';
    const unitSubs = (appState.unitBoardSubmissions || []).slice(-6).reverse();
    const venues = appState.venueDirectory?.length ? appState.venueDirectory : DEFAULT_VENUES;
    const allPins = appState.venueMapPins || DEFAULT_PINS;
    const memos = Array.isArray(appState.voiceFieldMemos) ? appState.voiceFieldMemos : [];
    const gearLoans = Array.isArray(appState.gearLoans) ? appState.gearLoans : [];
    const activeLoansCount = gearLoans.filter((g) => !g.returnedDate).length;
    const todayIso = new Date().toISOString().slice(0, 10);
    const lostFound = Array.isArray(appState.lostAndFoundItems) ? appState.lostAndFoundItems : [];
    const briefingPreview = V700.buildWebChairAudioBriefing(appState, rt);

    document.getElementById('heroEyebrow').textContent = `🧭 Frontier District Committee & Support Team`;
    document.getElementById('heroTitle').textContent = `Frontier District Key 3, Committee Chairs & Live Field Ops`;
    document.getElementById('heroSub').textContent = `1. Plan & Schedule • 2. Safety & Setup • 3. Live Ops & Scoring • 4. Closeout & Restock`;
    document.getElementById('kpiStrip').innerHTML = `
      <div class="kpi"><div class="kpi-label">Frontier Chairs</div><div class="kpi-val">${frontierCommitteeContacts.length} Leaders</div></div>
      <div class="kpi"><div class="kpi-label">Support Team</div><div class="kpi-val">${confirmedTeam} Confirmed</div></div>
      <div class="kpi"><div class="kpi-label">2nd-Wed Roundtable</div><div class="kpi-val">${rt.daysUntil === 0 ? 'TONIGHT!' : `In ${rt.daysUntil}d`}</div></div>
      <div class="kpi"><div class="kpi-label">Gear Loans Out</div><div class="kpi-val">${activeLoansCount} Active</div></div>
      <div class="kpi"><div class="kpi-label">Lost &amp; Found</div><div class="kpi-val">${lostFound.filter((x) => !x.isClaimed).length} Open</div></div>
    `;

    const voiceAndBriefingBody = `
      <div class="subtile">
        <div class="row-between">
          <strong>🔊 20-Second Chair Audio Briefing (100% Your Real Schedule &amp; Action Items)</strong>
          <button type="button" class="primary" id="speakDistrictBriefingBtn">🔊 Speak Briefing</button>
        </div>
        <div class="muted">${escapeHtml(briefingPreview)}</div>
      </div>
      <div class="row-between">
        <strong>🎙️ Recent Hands-Free Voice Field Memos (${memos.length})</strong>
        <button type="button" class="emerald" data-open-voice-memo="1">🎙️ New Voice Field Note</button>
      </div>
      ${memos.length === 0 ? `<div class="muted">No voice field notes recorded yet — tap <strong>🎙️ Voice Note</strong> on your Pixel, Pixel Watch 4, or above to dictate straight into Action Items, AAR Fixes, or Roundtable Notes.</div>` : memos.slice(0, 10).map((m) => `
        <div class="subtile row-between">
          <div>
            <strong>[${escapeHtml(m.targetBucket)}]</strong> ${escapeHtml(m.transcript)}
            <div class="muted">${escapeHtml(m.sourceDevice || 'PIXEL')} • ${escapeHtml(m.createdAtLabel || '')}</div>
          </div>
          <button type="button" data-del-vm="${escapeHtml(m.id)}">✕</button>
        </div>
      `).join('')}
    `;

    const gearLoansBody = `
      <div class="muted">Empty by default — log when a Frontier Pack or Troop borrows the District Pinewood Track, Electronic Timer, 5.00 oz Scale, Canopies, or First Aid Totes.</div>
      <div style="display:grid;grid-template-columns:1.2fr 0.9fr 1fr 0.9fr 0.9fr auto;gap:8px;">
        <input id="glGearName" placeholder="Gear (e.g. 4-Lane Pinewood Track)" />
        <input id="glUnit" placeholder="Pack / Troop #" />
        <input id="glContact" placeholder="Adult Leader Name" />
        <input id="glPhone" placeholder="Phone (for SMS)" />
        <input id="glDueDate" type="date" title="Due Back Date" />
        <button type="button" class="primary" id="addGearLoanBtn">+ Sign Out</button>
      </div>
      ${gearLoans.length === 0 ? `<div class="muted">Zero gear items currently signed out.</div>` : gearLoans.map((gl) => {
        const isOverdue = !gl.returnedDate && gl.dueBackDate && gl.dueBackDate < todayIso;
        const badgeCls = gl.returnedDate ? 'good' : isOverdue ? 'urgent' : 'warn';
        const badgeTxt = gl.returnedDate ? `RETURNED ${gl.returnedDate} ✓` : isOverdue ? `OVERDUE (Due ${gl.dueBackDate})` : `OUT ON LOAN${gl.dueBackDate ? ` • Due ${gl.dueBackDate}` : ''}`;
        const smsHref = gl.borrowerPhone
          ? `sms:${encodeURIComponent(gl.borrowerPhone.replace(/[^\d+]/g, ''))}?body=${encodeURIComponent(`Hi ${gl.borrowerContactName || gl.borrowerUnit} — friendly reminder from ${appState.profile?.name || 'Chad Geist'} (Frontier District Activities) about returning the ${gl.gearName}${gl.dueBackDate ? ` (due ${gl.dueBackDate})` : ''}.`)}`
          : '';
        return `
          <div class="subtile row-between" style="flex-wrap:wrap;gap:8px;">
            <div>
              <strong>${escapeHtml(gl.gearName)}</strong> — ${escapeHtml(gl.borrowerUnit)}${gl.borrowerContactName ? ` (${escapeHtml(gl.borrowerContactName)})` : ''}
              <div class="muted">Signed Out: ${escapeHtml(gl.checkoutDate || todayIso)}${gl.conditionNotes ? ` • ${escapeHtml(gl.conditionNotes)}` : ''}</div>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
              <span class="pill ${badgeCls}">${escapeHtml(badgeTxt)}</span>
              ${!gl.returnedDate && smsHref ? `<a class="btn-link" href="${escapeHtml(smsHref)}">💬 SMS Reminder</a>` : ''}
              <button type="button" data-toggle-loan="${escapeHtml(gl.id)}">${gl.returnedDate ? 'Reopen' : 'Mark Returned ✓'}</button>
              <button type="button" data-del-loan="${escapeHtml(gl.id)}">✕</button>
            </div>
          </div>
        `;
      }).join('')}
    `;

    const lostFoundBody = `
      <div class="muted">Zero-PII event-day Lost &amp; Found board (no youth names — tagged by <code>#LF-01</code> item code, zone found, pickup table &amp; optional compressed photo). Automatically broadcasts to your live Unit Leader Event Board (<code>?eventBoard=CODE</code>)!</div>
      <div style="display:grid;grid-template-columns:1.3fr 1fr 1fr 1fr auto;gap:8px;align-items:center;">
        <input id="lfDesc" placeholder="Item (e.g. Blue Nalgene Bottle w/ Compass Sticker)" />
        <input id="lfZone" value="Station Bay" placeholder="Found @ Zone" />
        <input id="lfPickup" value="HQ Check-In Canopy" placeholder="Pickup Table" />
        <input id="lfPhotoFile" type="file" accept="image/*" title="Optional item photo (compressed <8KB)" />
        <button type="button" class="primary" id="addLostFoundBtn">+ Log Item</button>
      </div>
      ${lostFound.length === 0 ? `<div class="muted">No Lost &amp; Found items logged.</div>` : `
        <div class="grid-2">
          ${lostFound.map((lf) => `
            <div class="subtile" style="display:flex;gap:10px;align-items:center;">
              ${String(lf.photoDataUrl || '').startsWith('data:image/') ? `<img src="${escapeHtml(lf.photoDataUrl)}" alt="${escapeHtml(lf.itemCode)}" style="width:56px;height:56px;object-fit:cover;border-radius:10px;flex-shrink:0;" />` : ''}
              <div style="flex:1;">
                <div class="row-between">
                  <strong>#${escapeHtml(lf.itemCode)} — ${escapeHtml(lf.description)}</strong>
                  <span class="pill ${lf.isClaimed ? 'good' : 'warn'}">${lf.isClaimed ? `Claimed${lf.claimedByUnit ? ` (${lf.claimedByUnit})` : ''} ✓` : 'Unclaimed'}</span>
                </div>
                <div class="muted">Found @ ${escapeHtml(lf.foundAtZone)} • Pickup: ${escapeHtml(lf.pickupLocation)}</div>
                <div style="display:flex;gap:6px;margin-top:6px;">
                  <button type="button" data-toggle-lf="${escapeHtml(lf.id)}">${lf.isClaimed ? 'Mark Unclaimed' : 'Mark Claimed ✓'}</button>
                  <button type="button" data-del-lf="${escapeHtml(lf.id)}">✕</button>
                </div>
              </div>
            </div>
          `).join('')}
        </div>
      `}
    `;

    const volTeamBody = `
      <div class="subtile">
        <div class="row-between">
          <div>
            <strong>Zero-Login Volunteer Self-Signup Shift QR (<code>?volunteerBoard=CODE</code>)</strong>
            <div class="muted">Broadcast open event-day shifts at Roundtable; 1-tap approve claims into your Ad-Hoc Support Team.</div>
          </div>
          <span class="pill ${volBoard.isOpen && volBoard.boardCode ? 'good' : ''}">${volBoard.isOpen && volBoard.boardCode ? `OPEN • ${escapeHtml(volBoard.boardCode)}` : 'Board Offline'}</span>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <select id="volActSelect">${yrActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === focusedVolActId ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}</select>
          <button type="button" class="primary" id="publishVolBoardBtn">${volBoard.isOpen && volBoard.boardCode ? `Refresh Shift Board (${escapeHtml(volBoard.boardCode)})` : 'Open Volunteer Shift Board'}</button>
          ${volBoard.boardCode ? `<button type="button" id="copyVolLinkBtn">Copy Signup Link</button>` : ''}
          ${volBoard.boardCode && volBoard.isOpen ? `<a class="btn-link" href="${escapeHtml(volLink)}" target="_blank" rel="noopener noreferrer">Open Volunteer Portal</a>` : ''}
          ${volBoard.boardCode && volBoard.isOpen ? `<button type="button" id="pauseVolBoardBtn">Close Shift Board</button>` : ''}
        </div>
        ${volClaims.length ? `
          <div style="display:grid;gap:6px;margin-top:6px;">
            <strong>Incoming Volunteer Shift Claims (${volClaims.length})</strong>
            ${volClaims.map((cl) => `
              <div class="row-between">
                <span><strong>${escapeHtml(cl.volunteerName)}</strong> — ${escapeHtml(cl.shiftTitle)} (${escapeHtml(cl.unitAffiliation || 'District')} • ${escapeHtml(cl.credentialTagsCsv || 'YPT')})</span>
                ${cl.approvedIntoTeam ? `<span class="pill good">Approved ✓</span>` : `<button type="button" class="emerald" data-approve-claim="${escapeHtml(cl.id)}">Approve into Team</button>`}
              </div>
            `).join('')}
          </div>
        ` : ''}
      </div>

      <div>
        <strong>Ad-Hoc Activities Support Team &amp; Adult YPT / Credential Radar (Training Chair: Andrew Clifford Heizmann)</strong>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(165px,1fr));gap:10px;margin-top:8px;">
          <input id="tmName" placeholder="Adult Volunteer Name" />
          <select id="tmTrack">
            <option value="CUB_SCOUTS">Cub Scouts</option>
            <option value="SCOUTS_BSA">Scouts BSA</option>
            <option value="DAY_CAMP">District Day Camp</option>
          </select>
          <input id="tmRole" placeholder="Station / Event Role" />
          <select id="tmRadio">
            <option>Ch 1 HQ</option>
            <option>Ch 3 Medical</option>
            <option>Ch 5 Reg/Parking</option>
            <option>Ch 7 Stations</option>
          </select>
          <label class="muted" style="font-size:12px;">YPT Expires<input id="tmYptDate" type="date" /></label>
        </div>
        <div style="display:flex;gap:10px;flex-wrap:wrap;margin:8px 0;">
          ${ADULT_CRED_TAGS.map(([code, lbl]) => `
            <label class="muted" style="display:inline-flex;align-items:center;gap:4px;font-size:12px;">
              <input type="checkbox" value="${escapeHtml(code)}" data-tm-cred ${code === 'YPT' ? 'checked' : ''} /> ${escapeHtml(lbl)}
            </label>
          `).join('')}
        </div>
        <button type="button" class="primary" id="addTmBtn">+ Save Support Team Member</button>
      </div>
      <div style="display:grid;gap:8px;">
        ${members.length === 0 ? `<div class="muted">No Support Team recruits yet — add prospects above or approve QR shift claims.</div>` : members.map((m) => {
          const yptV = evaluateMemberYpt(m, nextEventGate);
          const tags = Array.isArray(m.credentialTags) && m.credentialTags.length ? ` • [${m.credentialTags.join(', ')}]` : '';
          return `
            <div class="subtile">
              <div class="row-between">
                <div>
                  <strong>${escapeHtml(m.name)}</strong> — ${escapeHtml(m.roleTitle)}
                  <div class="muted">${escapeHtml(m.focusTrack)} • ${escapeHtml(m.radioChannel || 'Ch 1 HQ')} • Served: <strong>${m.eventsServedCount || 0} evt (${m.serviceHours || 0}h)</strong>${escapeHtml(tags)}</div>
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
    `;

    const liveOpsBody = `
      <div class="subtile">
        <div class="row-between">
          <strong>Two-Way Unit Leader Live Board (<code>?eventBoard=CODE</code>) &amp; 30m GTSS Weather Hold</strong>
          <span class="pill ${board.isLive && board.boardCode ? 'good' : ''}">${board.isLive && board.boardCode ? `LIVE • ${escapeHtml(board.boardCode)}` : 'Board Offline'}</span>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <select id="boardActSelect">${yrActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === focusedBoardId ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}</select>
          <button type="button" class="primary" id="publishBoardBtn">${board.isLive && board.boardCode ? `Refresh Unit Board (${escapeHtml(board.boardCode)})` : 'Broadcast Live Unit Board'}</button>
          ${board.boardCode ? `<button type="button" id="copyBoardLinkBtn">Copy Unit Link</button>` : ''}
          ${board.boardCode && board.isLive ? `<a class="btn-link" href="${escapeHtml(boardLink)}" target="_blank" rel="noopener noreferrer">Open Live Board</a>` : ''}
          ${board.boardCode && board.isLive ? `<button type="button" id="pauseBoardBtn">Pause Board</button>` : ''}
          <button type="button" id="toggleWxHoldBtn">${weatherHold ? 'Clear 30m Weather Hold' : '⚡ Trigger 30m Weather Hold'}</button>
          <button type="button" id="paWxHoldBtn">🔊 PA Weather Hold</button>
        </div>
        ${weatherHold ? `<div style="color:#fca5a5;font-weight:800;">${escapeHtml(weatherHold)}</div>` : ''}
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        <input id="dispStation" value="HQ / Ch 1" placeholder="Station / Bay" style="max-width:190px;" />
        <button type="button" data-fire-disp="MEDICAL">🚑 Medical Assist (Ch 3)</button>
        <button type="button" data-fire-disp="HYDRATION">🧊 Water / Ice Resupply</button>
        <button type="button" data-fire-disp="TRACK_READY">🏁 Track Ready + PA</button>
        <button type="button" data-fire-disp="GATE_CLEAR">✅ Gate Complete</button>
      </div>
      <div class="grid-2">
        <div class="subtile">
          <strong>Active Tactical Radio Dispatches (${activeDispatches.length})</strong>
          ${activeDispatches.length === 0 ? `<div class="muted">Radio net clear — synced with Pixel Watch 4.</div>` : activeDispatches.map((d) => `
            <div class="row-between">
              <span><strong>[${escapeHtml(d.code)}] ${escapeHtml(d.stationLabel)}</strong> — ${escapeHtml(d.message)}</span>
              <button type="button" class="pill good" data-resolve-disp="${escapeHtml(d.id)}">Resolve ✓</button>
            </div>
          `).join('')}
        </div>
        <div class="subtile">
          <strong>Incoming Unit Gate Arrivals &amp; AARs (${(appState.unitBoardSubmissions || []).length})</strong>
          ${unitSubs.length === 0 ? `<div class="muted">Gate Check-Ins &amp; AARs from unit leaders appear here automatically.</div>` : unitSubs.map((u) => `
            <div>
              <strong>${escapeHtml(u.unitLabel)}</strong> • <span class="pill ${u.submissionType === 'GATE_CHECKIN' ? 'good' : 'warn'}">${u.submissionType === 'GATE_CHECKIN' ? `${u.youthCount || 0}Y + ${u.adultCount || 0}A` : `${'★'.repeat(Math.min(5, Math.max(1, Number(u.ratingStars) || 5)))} AAR`}</span>
            </div>
          `).join('')}
        </div>
      </div>
    `;

    const missingMapsKeyAlert = !mapsServerConfig?.apiKey
      ? `<div class="alert-banner" role="alert">
           <span><strong>Google Maps Platform Notice:</strong> Embedded Maps JavaScript SDK key (<code>GOOGLE_MAPS_CLIENT_KEY</code>) is not configured on this free Starter Tier project (<code>apikeys.googleapis.com</code> disabled until project upgrade). Real-world WGS84 GPS coordinates, 1-tap Satellite View, Parking GPS Pins, and Turn-by-Turn Hospital ER Navigation links remain active below.</span>
         </div>`
      : '';

    const venuesBody = `
      ${missingMapsKeyAlert}
      <div class="grid-2">
        ${venues.map((v) => {
          const vPins = allPins.filter((p) => p.venueId === v.id);
          const gps = V700.lookupVenueGps(v.id || v.name);
          return `
            <div class="subtile">
              <div class="row-between">
                <strong>${escapeHtml(v.name)}</strong>
                <span class="pill good">GPS ${gps.hqLat.toFixed(4)}, ${gps.hqLon.toFixed(4)}</span>
              </div>
              <div class="muted">${escapeHtml(v.address)} • ER: ${escapeHtml(gps.erName || v.nearestEr)}</div>
              <svg viewBox="0 0 400 180" data-map-venue="${escapeHtml(v.id)}" style="width:100%;height:165px;border-radius:14px;background:#071920;border:1px solid var(--border);cursor:crosshair;">
                <line x1="133" y1="0" x2="133" y2="180" stroke="#183844" stroke-dasharray="4 4"/>
                <line x1="266" y1="0" x2="266" y2="180" stroke="#183844" stroke-dasharray="4 4"/>
                <line x1="0" y1="60" x2="400" y2="60" stroke="#183844" stroke-dasharray="4 4"/>
                <line x1="0" y1="120" x2="400" y2="120" stroke="#183844" stroke-dasharray="4 4"/>
                ${vPins.map((p) => {
                  const cx = Math.round((Number(p.xPct) || 0.5) * 400);
                  const cy = Math.round((Number(p.yPct) || 0.5) * 180);
                  const col = p.category === 'MEDICAL' ? '#f87171' : p.category === 'HQ' ? '#fbbf24' : '#34d399';
                  return `<g><circle cx="${cx}" cy="${cy}" r="7" fill="${col}"/><text x="${Math.min(310, cx + 10)}" y="${cy + 4}" fill="#edf6f8" font-size="11" font-weight="700">${escapeHtml(p.label)}</text></g>`;
                }).join('')}
              </svg>
              <div style="display:grid;grid-template-columns:1.2fr 0.8fr;gap:8px;">
                <input data-pin-lbl="${escapeHtml(v.id)}" placeholder="New pin label (then click map)" />
                <select data-pin-cat="${escapeHtml(v.id)}"><option>STATION</option><option>HQ</option><option>MEDICAL</option><option>TRACK</option><option>PARKING</option><option>SHELTER</option></select>
              </div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;">
                <a class="btn-link" href="${escapeHtml(V700.buildSatelliteUrl(gps.hqLat, gps.hqLon))}" target="_blank" rel="noopener noreferrer">🛰 Satellite</a>
                <a class="btn-link" href="${escapeHtml(V700.buildParkingPinUrl(gps))}" target="_blank" rel="noopener noreferrer">📍 Parking GPS</a>
                <a class="btn-link" href="${escapeHtml(V700.buildErDirectionsUrl(gps))}" target="_blank" rel="noopener noreferrer">🚑 ER Route</a>
              </div>
            </div>
          `;
        }).join('')}
      </div>
    `;

    const committeeAndRtBody = `
      <div class="grid-2">
        <div class="subtile" style="display:grid;gap:8px;align-content:start;">
          <div class="row-between">
            <strong>Frontier District Key 3 &amp; Committee Chairs</strong>
            <span class="pill good">${frontierCommitteeContacts.length} Chairs</span>
          </div>
          <div class="muted">Strictly Frontier District leadership (Beaver Service Center staff are separated into Hawk Mtn Council).</div>
          ${frontierCommitteeContacts.map((c) => `
            <div class="subtile">
              <div class="row-between">
                <div>
                  <div class="eyebrow">${escapeHtml(c.roleTitle)}</div>
                  <strong>${escapeHtml(c.personName || 'Open / Unassigned')}</strong>
                </div>
                ${c.phone ? `<a class="btn-link" href="${escapeHtml(formatDialTelHref(c.phone))}">${escapeHtml(c.phone)}</a>` : ''}
              </div>
              ${c.notes ? `<div class="muted">${escapeHtml(c.notes)}</div>` : ''}
            </div>
          `).join('')}
        </div>

        <div class="subtile" style="display:grid;gap:10px;align-content:start;">
          <div class="row-between">
            <div>
              <strong>2nd-Wednesday Frontier Roundtable &amp; Unit Outreach</strong>
              <div class="muted">With Commissioner <strong>Andrew Rimby</strong> &amp; Membership Chair <strong>Elizabeth Jane Witters</strong></div>
            </div>
            <span class="pill ${rt.daysUntil <= 7 ? 'warn' : 'good'}">${rt.daysUntil === 0 ? 'TONIGHT!' : `In ${rt.daysUntil}d • ${rt.nextDate}`}</span>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <button type="button" class="emerald" data-open-rt-slide="1">📽️ Project Tonight's Roundtable Slide</button>
            ${rt.upcomingSix.slice(0, 4).map((d, i) => `<span class="pill ${i === 0 ? 'good' : ''}">${i === 0 ? `Next RT: ${escapeHtml(d)}` : escapeHtml(d)}</span>`).join('')}
          </div>
          <div class="subtile">
            <strong>🏕️ Cub Packs to Nudge (${inactivePacks.length}):</strong>
            <span class="muted">${inactivePacks.map((u) => escapeHtml(u.unitLabel)).join(' • ') || 'All Frontier Cub Packs registered! ✓'}</span>
          </div>
          <div class="subtile">
            <strong>⚜️ Scouts BSA Troops to Nudge (${inactiveTroops.length}):</strong>
            <span class="muted">${inactiveTroops.map((u) => escapeHtml(u.unitLabel)).join(' • ') || 'All Frontier Scouts BSA Troops registered! ✓'}</span>
          </div>
        </div>
      </div>
    `;

    const fieldhouseSyncBody = `
      <div class="muted">Sync Frontier District activities, locked dates &amp; unit rosters two-way with <code>frontier-fieldhouse-db</code>.</div>
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <span id="fhSyncStatus" class="muted">${appState.lastFieldhouseSyncIso ? `Synced ${escapeHtml(new Date(appState.lastFieldhouseSyncIso).toLocaleString())}` : 'Sign in with Google to sync two-way.'}</span>
        <button type="button" class="emerald" id="syncFieldhouseBtn">⇄ Sync Fieldhouse</button>
      </div>
    `;

    const alertsDrawerHtml = (() => {
      const alerts = V700.evaluateWebProactiveAlerts(appState);
      const alertsBody = `
        <div class="row-between" style="flex-wrap:wrap;gap:8px;">
          <div class="muted">Scans ONLY your real events (-18m Date Lock, -90d COI, -60d Reg, -45d Victoria Patch Cutoff, -14d RT), signed-out District Gear Loans, and Gear Tote Calibration / First-Aid Restock Expirations.</div>
          <button type="button" id="webBrowserAlertSweepBtn">🔔 Run Browser Alert Check</button>
        </div>
        ${alerts.length === 0
          ? `<div class="subtile"><strong style="color:var(--emerald);">✅ All Clear — Zero overdue gear loans, zero expiring totes, and zero urgent milestone gates in the next 21 days.</strong></div>`
          : `<div style="display:grid;gap:6px;">${alerts.map((al) => `
              <div class="subtile row-between">
                <div>
                  <strong>${escapeHtml(al.title)}</strong>
                  <div class="muted">${escapeHtml(al.detail)}</div>
                </div>
                <span class="pill ${al.daysDelta < 0 ? 'urgent' : 'warn'}">${al.daysDelta < 0 ? `Late ${-al.daysDelta}d` : al.daysDelta === 0 ? 'TODAY' : `${al.daysDelta}d`}</span>
              </div>
            `).join('')}</div>`}
      `;
      return drawerHtml('dist-alerts', '⏰ Proactive Milestone Cutoffs, Overdue Loans &amp; Tote Expiration Radar', `<span class="pill ${alerts.some((x) => x.daysDelta < 0) ? 'urgent' : alerts.length ? 'warn' : 'good'}">${alerts.length} Active Alert(s)</span>`, alertsBody);
    })();

    const commsBlastDrawerHtml = (() => {
      const blastScope = window.__fahBlastScope || 'ALL_CONFIRMED';
      const blastConfirmedOnly = window.__fahBlastConfirmedOnly !== false;
      const blastActId = window.__fahBlastActId || yrActs[0]?.id || '';
      const blastCustomMsg = window.__fahBlastMsg || '';
      const matchedTeam = V700.filterWebSupportTeamForBlast(appState, blastScope, blastActId, blastConfirmedOnly);
      const emails = Array.from(new Set(matchedTeam.map((m) => (m.email || '').trim()).filter((e) => e.includes('@'))));
      const phones = Array.from(new Set(matchedTeam.map((m) => String(m.phone || '').replace(/[^\d+]/g, '')).filter((p) => p.length >= 7)));
      const chosenEv = (appState.activities || []).find((a) => a.id === blastActId) || null;
      const scopeLblMap = {
        ALL_CONFIRMED: 'All Confirmed Support Team',
        CH3_MEDICAL_SAFETY: 'Ch 3 Medical, EMT & Safety',
        CH4_JUDGES_STATIONS: 'Station Judges & Mayors',
        CH2_OPS_TRACK: 'Ch 2 Track, Pit & Operations',
        CH1_HQ_REG: 'Ch 1 HQ & Registration Desk',
        EVENT_ASSIGNED: 'Assigned to Selected Event',
      };
      const subj = `[Frontier Staff • ${scopeLblMap[blastScope] || 'Support Team'}] ${chosenEv?.title || 'Frontier District Event'}${chosenEv?.targetDate ? ` (${chosenEv.targetDate})` : ''}`;
      const bodyTxt = blastCustomMsg.trim()
        ? `Frontier Support Team (${scopeLblMap[blastScope]}):\n\n${blastCustomMsg.trim()}\n\n— ${appState.profile?.name || 'Chad Geist'}, Frontier Activities Lead`
        : `Hi Frontier Support Team (${scopeLblMap[blastScope]})! Quick station & comms check${chosenEv ? ` for ${chosenEv.title}` : ''}: please monitor your assigned FRS channel (Ch 1 HQ / Ch 3 Medical) and check in at HQ 30 minutes before opening flags. — ${appState.profile?.name || 'Chad Geist'}`;
      const bccGmailUrl = emails.length
        ? `https://mail.google.com/mail/?view=cm&fs=1&bcc=${encodeURIComponent(emails.join(','))}&su=${encodeURIComponent(subj)}&body=${encodeURIComponent(bodyTxt)}`
        : '';
      const smsHref = phones.length
        ? `sms:${encodeURIComponent(phones.join(','))}?body=${encodeURIComponent(bodyTxt)}`
        : '';
      const blastBody = `
        <div class="muted">1-click Group SMS or BCC Gmail dispatch scoped strictly to your Support Team volunteers (Zero Youth PII).</div>
        <div style="display:grid;grid-template-columns:1.2fr 1.1fr auto;gap:8px;align-items:center;">
          <select id="w2BlastScopeSel">
            ${Object.entries(scopeLblMap).map(([k, lbl]) => `<option value="${escapeHtml(k)}" ${blastScope === k ? 'selected' : ''}>${escapeHtml(lbl)}</option>`).join('')}
          </select>
          <select id="w2BlastActSel">
            <option value="">All / General Event</option>
            ${(appState.activities || []).map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === blastActId ? 'selected' : ''}>${escapeHtml(a.title)}</option>`).join('')}
          </select>
          <label class="muted" style="display:inline-flex;align-items:center;gap:6px;">
            <input type="checkbox" id="w2BlastConfChk" ${blastConfirmedOnly ? 'checked' : ''} /> Confirmed Only
          </label>
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" data-w2-blast-tpl="Opening Flags in 15 minutes at HQ — please confirm your station is staffed and radio check on your assigned channel.">15m Opening Check</button>
          <button type="button" data-w2-blast-tpl="⚡ 30-Minute GTSS Weather Hold active! Escort all Packs/Troops to designated shelter and confirm headcount on Ch 1 HQ.">⚡ Weather Hold</button>
          <button type="button" data-w2-blast-tpl="Final rotation wrapping up — please bring completed station scorecards to HQ for Closing-Flags awards &amp; streamers!">Scorecard Turn-In</button>
        </div>
        <textarea id="w2BlastMsgInput" rows="2" placeholder="Custom tactical dispatch message (leave blank for standard station check-in)...">${escapeHtml(blastCustomMsg)}</textarea>
        <div class="muted">${matchedTeam.length ? `Recipients (${matchedTeam.length}): ${matchedTeam.map((m) => escapeHtml(`${m.name} (${m.radioChannel || 'Ch 1 HQ'})`)).join(' • ')}` : 'No matching volunteers yet — add Support Team members in 1. Plan & Schedule or uncheck Confirmed Only.'}</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          ${bccGmailUrl ? `<a class="btn-link primary" href="${escapeHtml(bccGmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ BCC Gmail (${emails.length})</a>` : `<button type="button" disabled>✉️ BCC Gmail (0 emails)</button>`}
          ${smsHref ? `<a class="btn-link" href="${escapeHtml(smsHref)}">💬 Group SMS (${phones.length})</a>` : `<button type="button" disabled>💬 Group SMS (0 phones)</button>`}
          <button type="button" id="w2CopyBlastBtn">📋 Copy Dispatch Text</button>
        </div>
      `;
      return drawerHtml('dist-comms-blast', '📡 Support Team Channel &amp; Station Comms Blast (Group SMS &amp; BCC Gmail)', `<span class="pill good">${matchedTeam.length} Matched</span>`, blastBody);
    })();

    const calRoutingDrawerHtml = (() => {
      const r = appState.orgCalendarRouting || {};
      const webCals = Array.isArray(window.__fahWebGoogleCals) ? window.__fahWebGoogleCals : [];
      const calOptionsFor = (curId, curLbl) => {
        const base = [{ id: 'primary', summary: 'Primary Personal Google Calendar' }];
        const merged = [...base];
        webCals.forEach((c) => {
          if (!merged.some((x) => x.id === c.id)) merged.push(c);
        });
        if (curId && curId !== 'primary' && !merged.some((x) => x.id === curId)) {
          merged.push({ id: curId, summary: curLbl || curId });
        }
        return merged.map((c) => `<option value="${escapeHtml(c.id)}" ${c.id === (curId || 'primary') ? 'selected' : ''}>${escapeHtml(c.summary)}</option>`).join('');
      };
      const routingBody = `
        <div class="row-between" style="flex-wrap:wrap;gap:8px;">
          <div class="muted">Map <strong>Cub Scouts</strong>, <strong>Scouts BSA</strong>, <strong>District Day Camp</strong>, and <strong>Frontier District</strong> to separate Google Calendars (e.g., personal calendar vs. shared Frontier District calendar).</div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" id="w2LoadGoogleCalsBtn" class="gsi-material-button" style="display:inline-flex;align-items:center;gap:6px;padding:7px 12px;border-radius:10px;border:1px solid #3c5a67;background:#0c222b;color:#f1f8fa;font-weight:700;cursor:pointer;">${V700.getGoogleGButtonSvg()}<span>Load My Google Calendars</span></button>
            <button type="button" class="emerald" id="w2PushRoutedCalsBtn" ${(appState.activities || []).some((a) => /^\d{4}-\d{2}-\d{2}$/.test(a.targetDate || '')) ? '' : 'disabled'}>🔄 Push All Scheduled Events to Mapped Calendars</button>
          </div>
        </div>
        <div class="grid-2">
          <label class="muted">🏕️ Cub Scouts Calendar
            <select data-w2-route-track="CUB_SCOUTS">${calOptionsFor(r.cubScoutsWebCalId, r.cubScoutsCalLabel)}</select>
          </label>
          <label class="muted">⚜️ Scouts BSA Calendar
            <select data-w2-route-track="SCOUTS_BSA">${calOptionsFor(r.scoutsBsaWebCalId, r.scoutsBsaCalLabel)}</select>
          </label>
          <label class="muted">☀️ District Day Camp Calendar
            <select data-w2-route-track="DAY_CAMP">${calOptionsFor(r.dayCampWebCalId, r.dayCampCalLabel)}</select>
          </label>
          <label class="muted">🧭 Frontier District / RT Calendar
            <select data-w2-route-track="FRONTIER_DISTRICT">${calOptionsFor(r.frontierDistrictWebCalId, r.frontierDistrictCalLabel)}</select>
          </label>
        </div>
      `;
      return drawerHtml('dist-cal-routing', '🗓️ Per-Organization Google Calendar Routing (Cubs / Scouts BSA / Day Camp / District)', `<span class="pill good">4 Org Routes</span>`, routingBody);
    })();

    const curStage = activeStageByOrg[activeTab] || 'PLAN';
    let stageHtml = '';
    if (curStage === 'PLAN') {
      stageHtml = `
        <div class="org-section-label">1. Plan &amp; Schedule — Council Federation &amp; Micro-Site, Full-Year Rollover &amp; SHA-256 Vault, Cross-Committee Synergy &amp; AI Co-Pilot</div>
        ${renderCouncilFederationAndMicroSiteDrawerHtml('dist-fed-portal', yrActs)}
        ${renderAnnualRolloverExecutiveReportAndCapsuleVaultDrawerHtml('dist-rollover-vault')}
        ${renderCrossCommitteeSynergyDrawerHtml('dist-cross-synergy')}
        ${renderHybridAiCoPilotDrawerHtml('dist-ai-copilot', yrActs)}
        ${renderSmartDocOcrTableDrawerHtml('dist-smart-ocr', yrActs)}
        ${renderNlCommandBarDrawerHtml('dist-nl-cmd')}
        ${renderDateConflictAndAarCoPilotDrawerHtml('dist-copilot-aar', yrActs)}
        ${renderMonthlyChairBriefDrawerHtml('dist-monthly-brief')}
        ${drawerHtml('dist-plan-committee', '🧭 Frontier District Key 3, Committee Chairs &amp; 2nd-Wednesday Roundtable', `<span class="pill good">${frontierCommitteeContacts.length} Chairs • RT ${rt.daysUntil === 0 ? 'TONIGHT' : `in ${rt.daysUntil}d`}</span>`, committeeAndRtBody)}
        ${renderUnitOutreachDrawerHtml('dist-v13-outreach')}
        ${renderSlidesDeckDrawerHtml('dist-v13-slides')}
        ${renderCoLeadPortalDrawerHtml('dist-v13-colead', yrActs)}
        ${drawerHtml('dist-vol', '🙋 Volunteer Self-Signup QR &amp; Ad-Hoc Activities Support Team', `<span class="pill good">${confirmedTeam} Confirmed • ${volClaims.filter((c) => !c.approvedIntoTeam).length} Pending</span>`, volTeamBody)}
        ${calRoutingDrawerHtml}
        ${alertsDrawerHtml}
        ${drawerHtml('dist-voice', '🎙️ Hands-Free Voice Field Notes &amp; 🔊 20-Second Chair Audio Briefing', `<span class="pill good">${memos.length} Voice Note(s)</span>`, voiceAndBriefingBody)}
      `;
    } else if (curStage === 'SAFETY') {
      stageHtml = `
        <div class="org-section-label">2. Safety &amp; Setup — 48h Dress Rehearsal, Bilingual Guides &amp; Adaptive Access, Offline Camp Map, Credential Matcher &amp; SAFE</div>
        ${renderDressRehearsalSimulatorDrawerHtml('dist-dress-rehearsal', yrActs)}
        ${renderAccessibilityPaAndBilingualDrawerHtml('dist-access-safety', yrActs)}
        ${renderOfflineVectorTrailMapDrawerHtml('dist-trail-map')}
        ${renderCredentialMatcherDrawerHtml('dist-cred-matcher', yrActs)}
        ${renderCrestAndAllWeatherDrawerHtml('dist-crest-ergo')}
        ${renderVehicleLoadManifestDrawerHtml('dist-load-plan')}
        ${renderNwsWeatherDrawerHtml('FRONTIER_DISTRICT', 'dist-nws-wx', yrActs)}
        ${drawerHtml('dist-venues', '🛰 Frontier District Venues, Tactical Grid, WGS84 GPS &amp; ER Routes', `<span class="pill">${venues.length} Venues</span>`, venuesBody)}
        ${renderSafeAndRangeDrawerHtml('FRONTIER_DISTRICT', 'dist-w3-safe', yrActs)}
        ${renderStationPlacardsDrawerHtml('dist-placards', yrActs, 'ROTATIONS')}
        ${renderEightUpPocketTrailPassDrawerHtml('dist-pocket-pass', yrActs)}
      `;
    } else if (curStage === 'LIVE') {
      stageHtml = `
        <div class="org-section-label">3. Live Ops &amp; Scoring — Camp-Truck Cockpit &amp; PA Soundboard, Live Command Pill, Multi-Device HQ Room &amp; Watch 4</div>
        ${renderAccessibilityPaAndBilingualDrawerHtml('dist-access-live', yrActs)}
        ${renderLiveCommandPillControlDrawerHtml('dist-live-pill')}
        ${renderMultiDeviceHqRoomDrawerHtml('dist-hq-room')}
        ${drawerHtml('dist-live', '📻 Two-Way Unit Leader Live Board, 30m Weather Hold &amp; Radio Dispatch', `<span class="pill ${board.isLive ? 'good' : ''}">${board.isLive && board.boardCode ? `LIVE • ${escapeHtml(board.boardCode)}` : `${activeDispatches.length} Dispatches`}</span>`, liveOpsBody)}
        ${renderUniversalQrAndVolunteerTimeclockDrawerHtml('dist-qr-timeclock')}
        ${renderParkingBellNightDrawerHtml('dist-parking-night')}
        ${renderFieldWatchAndQuickLfDrawerHtml('dist-watch-field', yrActs)}
        ${renderMeshSyncDrawerHtml('dist-w4-mesh', yrActs)}
        ${commsBlastDrawerHtml}
        ${renderChiefJudgeAuditDrawerHtml('FIRST_AID_MEET', 'dist-w4-audit')}
        ${renderShelterRollCallDrawerHtml('FRONTIER_DISTRICT', 'dist-shelter', yrActs)}
      `;
    } else {
      stageHtml = `
        <div class="org-section-label">4. Closeout &amp; Restock — Executive Annual Report, Full-Year Rollover &amp; SHA-256 Vault, Hall-of-Honor, Handover &amp; Loans</div>
        ${renderAnnualRolloverExecutiveReportAndCapsuleVaultDrawerHtml('dist-closeout-vault')}
        ${renderHallOfHonorAndDinnerDrawerHtml('dist-hall-honor')}
        ${renderHandoverCapsuleDrawerHtml('dist-handover')}
        ${renderConservationImpactDrawerHtml('dist-conservation')}
        ${renderLntCheckoutDrawerHtml('dist-lnt-checkout', yrActs)}
        ${renderVanityAndToteQrDrawerHtml('dist-vanity-tote-qr')}
        ${renderVolunteerThankYouDrawerHtml('dist-v13-thanks', yrActs)}
        ${drawerHtml('dist-loans', '🧰 District Track &amp; Gear Loan Sign-Out Tracker (Track, Timer, Scale &amp; Totes)', `<span class="pill ${activeLoansCount ? 'warn' : 'good'}">${activeLoansCount} Out on Loan</span>`, gearLoansBody)}
        ${renderGearToteCalibrationDrawerHtml('dist-w3-totes')}
        ${renderSupplyBurnDrawerHtml('dist-w4-burn', yrActs)}
        ${drawerHtml('dist-lostfound', '🧳 Event-Day Zero-PII Photo Lost &amp; Found Board (Auto-Syncs to Live Unit Board)', `<span class="pill">${lostFound.filter((x) => !x.isClaimed).length} Unclaimed</span>`, lostFoundBody)}
        ${drawerHtml('dist-fieldhouse', '⇄ Two-Way Frontier Fieldhouse Cloud Bridge', `<span class="pill ${appState.lastFieldhouseSyncIso ? 'good' : ''}">${appState.lastFieldhouseSyncIso ? 'Linked ✓' : 'Ready'}</span>`, fieldhouseSyncBody)}
      `;
    }

    canvas.innerHTML = renderWarRoomWorkspaceWrapHtml(`
      <div class="org-workspace">
        ${renderLiveCommandPillBannerHtml()}
        ${renderActiveShelterBannerHtml('FRONTIER_DISTRICT', yrActs)}
        ${renderLifecycleStageBarHtml()}
        ${stageHtml}
      </div>
    `, 'FRONTIER_DISTRICT');
  }

  // =========================================================================
  // 5. HAWK MOUNTAIN COUNCIL & BEAVER FAMILY SERVICE CENTER WORKSPACE
  // =========================================================================
  else {
    const procItems = Array.isArray(appState.procurementItems) ? appState.procurementItems : [];
    const ledger = appState.expenseLedger || [];
    const totalReceipts = ledger.reduce((s, e) => s + (Number(e.amount) || 0), 0);
    const incidents = appState.safetyIncidents || [];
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

    const buildMasterBinderText = () => [
      `HAWK MOUNTAIN COUNCIL • FRONTIER DISTRICT MASTER COUNCIL & ROUNDTABLE BINDER (${yr})`,
      `Prepared by: ${appState.profile?.name || 'Chad D. Geist'} (BSA ID ${appState.profile?.bsaId || '14690091'} • ${appState.profile?.roleTitle || 'District Activities Lead'})`,
      `Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406`,
      `════════════════════════════════════════════════════════════`,
      `SECTION 1 — DE REGISTRATION & 18-MONTH COUNCIL LOCKS (Abby Rose Wertman, ext. 1233)`,
      ...(yrActs.length
        ? yrActs.map((a) => {
            const gps = V700.lookupVenueGps(a.venue || '');
            return `• ${a.title}: ${a.targetDate || 'Date TBA'} [${a.dateLockStatus}] @ ${a.venue || 'Venue TBA'} (GPS ${gps.hqLat.toFixed(4)}, ${gps.hqLon.toFixed(4)} • Fee $${Number(a.feePerYouth || 0).toFixed(2)} • ${a.checkedInYouth || 0}Y/${a.checkedInAdults || 0}A)`;
          })
        : [`• No events added or synced for ${yr} yet.`]),
      ``,
      `SECTION 2 — STATION ROTATION, SCORING & EVENT-DAY READINESS`,
      `• Active Rotation Schedule: ${appState.rotationConfig?.blockMinutes || 25}m blocks + ${appState.rotationConfig?.passingMinutes ?? 5}m transition`,
      `• Scored Patrols & Entries: ${standings.length} First Aid Patrol(s) • ${klondikeStandings.length} Klondike Patrol(s) • ${appState.derbyAndCheckIn?.carsPassedInspection || 0} Pinewood Car(s) • ${springStandings.length} Spring Craft/Tag(s)`,
      ``,
      `SECTION 3 — SAFE, HEALTH OFFICER & ADULT YPT READINESS (Andrew Clifford Heizmann)`,
      `• Confirmed Support Team: ${confirmedTeam} adult volunteer(s) • ${totalHours} logged service hours • ${incidents.length} zero-PII safety case(s)`,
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
      `• Itemized Receipts Logged: ${ledger.length} item(s) totaling $${totalReceipts.toFixed(2)}`,
      ...(ledger.length ? ledger.map((e) => `  - ${e.date} | ${e.category} | $${Number(e.amount || 0).toFixed(2)} | ${e.description} (${e.reimbursed ? 'Reimbursed ✓' : `Payee: ${e.payee}`})`) : [`  - No itemized receipts logged yet.`]),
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
        ...(yrActs.length ? yrActs.map((a) => `• ${a.title}: ${a.targetDate || 'Date TBA'} @ ${a.venue || 'Venue TBA'} [${a.dateLockStatus}]`) : [`• No events scheduled for ${yr} yet.`]),
        `• Frontier Units to Nudge: ${inactiveUnits.map((u) => u.unitLabel).join(', ') || 'All active!'}`
      ].join('\n');
    } else if (reportMode === 'YPT_BRIEF') {
      reportBody = [
        `FRONTIER DISTRICT • ADULT SUPPORT TEAM YPT & TRAINING READINESS BRIEF (${yr})`,
        `To: Andrew Clifford Heizmann (Frontier Training Chair) & Abby Rose Wertman (Frontier DE, ext. 1233)`,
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
        `────────────────────────────────────────────────────`,
        ...(yrActs.length ? yrActs.map((a) => `• ${a.title}: ${a.targetDate || 'Date Pending'} [${a.dateLockStatus}] ${a.venue ? '@ ' + a.venue : ''}`) : [`• No events scheduled for ${yr} yet.`]),
        `Support Team: ${confirmedTeam} Confirmed • ${totalHours} Logged Volunteer Service Hours • Zero-PII Safety Cases: ${incidents.length}`,
      ].join('\n');
    }

    const facilityRequests = Array.isArray(appState.facilityRequests) ? appState.facilityRequests : [];
    const deContact = contacts.find((c) => c.id === 'district-executive') || {};
    const campingSupportContact = contacts.find((c) => c.id === 'hmc-camping-support') || {};
    const shopContact = contacts.find((c) => c.id === 'hmc-scout-shop-reg') || {};
    const commishContact = contacts.find((c) => c.id === 'district-commissioner') || {};

    document.getElementById('heroEyebrow').textContent = `🦅 Hawk Mountain Council & Beaver Family Service Center`;
    document.getElementById('heroTitle').textContent = `Beaver Service Center Staff, 18m Date Locks, SAFE & Financial Closeout`;
    document.getElementById('heroSub').textContent = `5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • 1. Plan & Schedule • 2. Safety & Setup • 3. Live Ops & Scoring • 4. Closeout & Restock`;
    document.getElementById('kpiStrip').innerHTML = `
      <div class="kpi"><div class="kpi-label">Service Center</div><div class="kpi-val">(610) 926-3406</div></div>
      <div class="kpi"><div class="kpi-label">18m Council Locks</div><div class="kpi-val">${locked}/${distActs.length} Locked</div></div>
      <div class="kpi"><div class="kpi-label">Facility &amp; COI</div><div class="kpi-val">${facilityRequests.length} Packet(s)</div></div>
      <div class="kpi"><div class="kpi-label">Scout Shop Orders</div><div class="kpi-val">${procItems.filter((p) => p.status === 'ORDERED' || p.status === 'IN_TOTE').length}/${procItems.length}</div></div>
      <div class="kpi"><div class="kpi-label">Accounting Ledger</div><div class="kpi-val">$${totalReceipts.toFixed(2)}</div></div>
    `;

    const facilityCoiBody = `
      <div class="muted">Generate &amp; track HMSR camp/range reservations and non-council Certificate of Insurance (COI) packets for <strong>Cole Mitchell (ext. 1218, Camping Support)</strong>, <strong>Abby Rose Wertman (ext. 1233, Frontier DE)</strong>, and <strong>Rudolph Clay Mayrhofer (Camping Chair)</strong>.</div>
      <div class="subtile" style="display:grid;gap:8px;">
        <div style="display:grid;grid-template-columns:1fr 1fr 0.9fr;gap:8px;">
          <select id="facKind">
            <option value="HMSR_CAMP_FACILITY">🏕️ HMSR / Council Camp &amp; Range Reservation</option>
            <option value="NON_COUNCIL_COI">📄 Non-Council Venue &amp; COI Certificate Request</option>
          </select>
          <select id="facActSelect">
            <option value="">Link Event (optional)...</option>
            ${yrActs.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'TBD')})</option>`).join('')}
          </select>
          <input id="facDate" type="date" />
        </div>
        <div style="display:grid;grid-template-columns:1.2fr 1.2fr 0.7fr;gap:8px;">
          <input id="facHolder" placeholder="Facility / Certificate Holder (e.g. HMSR or Oley Valley Fair Assoc.)" />
          <input id="facAreas" placeholder="Areas / Pavilions / Ranges (e.g. Archery, BB, Dining Hall)" />
          <input id="facHeadcount" type="number" min="5" value="85" placeholder="Est. Total" />
        </div>
        <div style="display:grid;grid-template-columns:1.2fr 1fr 1fr auto;gap:8px;">
          <input id="facAddress" placeholder="Certificate Holder Street Address (for Non-Council COI)" />
          <input id="facWindow" value="7:00 AM – 3:00 PM" placeholder="Setup / Teardown Window" />
          <input id="facLead" placeholder="Rangemaster / STCA Safety Lead" />
          <button type="button" class="primary" id="addFacilityReqBtn">+ Save Packet</button>
        </div>
      </div>
      ${facilityRequests.length === 0 ? `<div class="muted">No facility, range, or COI reservation packets created yet.</div>` : facilityRequests.map((req) => {
        const packetTxt = V700.buildWebFacilityCoiPacketText(req, appState.profile);
        const toEmails = [campingSupportContact.email, deContact.email].filter(Boolean).join(',');
        const gmailUrl = V700.buildGmailComposeUrl({
          to: toEmails,
          subject: `[Frontier District] ${req.requestKind === 'NON_COUNCIL_COI' ? 'COI Request' : 'Camp/Range Reservation'}: ${req.activityTitle || req.facilityOrHolderName}`,
          body: packetTxt,
        });
        const pillCls = req.status === 'CONFIRMED' ? 'good' : req.status === 'SENT_TO_COLE_ABBY' ? 'warn' : '';
        return `
          <div class="subtile" style="display:grid;gap:6px;">
            <div class="row-between" style="flex-wrap:wrap;gap:6px;">
              <div>
                <strong>${escapeHtml(req.facilityOrHolderName)}</strong> — ${escapeHtml(req.activityTitle || 'Frontier Activity')} (${escapeHtml(req.eventDate || 'Date TBD')})
                <div class="muted">${escapeHtml(req.rangesAndAreas || 'General Grounds')} • ${req.estimatedHeadcount || 60} est. • Window: ${escapeHtml(req.setupWindow || '7:00 AM – 3:00 PM')}</div>
              </div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                <button type="button" class="pill ${pillCls}" data-cycle-fac="${escapeHtml(req.id)}">${escapeHtml(req.status)} ↻</button>
                <a class="btn-link primary" href="${escapeHtml(gmailUrl)}" target="_blank" rel="noopener noreferrer">✉️ Open Gmail Draft</a>
                <button type="button" data-copy-judge="${escapeHtml(packetTxt)}">Copy Packet</button>
                <button type="button" onclick="window.print()">Print PDF</button>
                <button type="button" data-del-fac="${escapeHtml(req.id)}">✕</button>
              </div>
            </div>
          </div>
        `;
      }).join('')}
    `;

    const gmailCommsBody = `
      <div class="muted">1-click pre-addressed Gmail drafts &amp; printable 1-page PDF briefs for your core Beaver Family Service Center &amp; Frontier Key 3 partners (on Pixel phone, attaches the generated 1-page PDF directly to Gmail via FileProvider).</div>
      <div class="grid-2">
        <div class="subtile">
          <strong>Abby Rose Wertman • Frontier DE (ext. 1233)</strong>
          <div class="muted">18-Month Date Locks, Black Pug Registration &amp; Accounting Codes</div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px;">
            <a class="btn-link primary" href="${escapeHtml(V700.buildGmailComposeUrl({
              to: deContact.email || '',
              subject: `[Frontier District] ${yr} Activity Dates & Registration Setup`,
              body: buildMasterBinderText().slice(0, 1500),
            }))}" target="_blank" rel="noopener noreferrer">✉️ Gmail to Abby</a>
            <a class="btn-link" href="${escapeHtml(formatDialTelHref(deContact.phone || '(610) 926-3406 ext. 1233'))}">📞 Dial ext. 1233</a>
          </div>
        </div>
        <div class="subtile">
          <strong>Cole Mitchell • Office Mgr / Camping Support (ext. 1218)</strong>
          <div class="muted">HMSR Camp / Range Reservations &amp; Non-Council COI Certificates</div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px;">
            <a class="btn-link primary" href="${escapeHtml(V700.buildGmailComposeUrl({
              to: campingSupportContact.email || '',
              subject: `[Frontier District] ${yr} HMSR Facility / Range & COI Requests`,
              body: facilityRequests[0] ? V700.buildWebFacilityCoiPacketText(facilityRequests[0], appState.profile) : `Hi Cole — sharing our ${yr} Frontier District camp/range & COI schedule:\n\n${yrActs.map((a) => `• ${a.title}: ${a.targetDate || 'TBD'} @ ${a.venue || 'TBD'}`).join('\n')}`,
            }))}" target="_blank" rel="noopener noreferrer">✉️ Gmail to Cole</a>
            <a class="btn-link" href="${escapeHtml(formatDialTelHref(campingSupportContact.phone || '(610) 926-3406 ext. 1218'))}">📞 Dial ext. 1218</a>
          </div>
        </div>
        <div class="subtile">
          <strong>Victoria Krott • Scout Shop / Reg Support (ext. 1210)</strong>
          <div class="muted">-45d Event Patches, Ribbons, Pinewood Kits &amp; Speed Trophies</div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px;">
            <a class="btn-link primary" href="${escapeHtml(V700.buildGmailComposeUrl({
              to: shopContact.email || '',
              subject: `[Frontier District] ${yr} Patch, Ribbon & Trophy Order Specs`,
              body: procItems.length ? procItems.map((p) => `• ${p.title}: Need ${Math.max(0, (Number(p.neededQuantity) || 0) - (Number(p.onHandCarryover) || 0))} (${p.specNotes || 'Standard spec'})`).join('\n') : `Hi Victoria — coordinating ${yr} Frontier District event patches & awards.`,
            }))}" target="_blank" rel="noopener noreferrer">✉️ Gmail to Victoria</a>
            <a class="btn-link" href="${escapeHtml(formatDialTelHref(shopContact.phone || '(610) 926-3406 ext. 1210'))}">📞 Dial ext. 1210</a>
          </div>
        </div>
        <div class="subtile">
          <strong>Andrew Rimby • Frontier District Commissioner</strong>
          <div class="muted">2nd-Wednesday Roundtable Packet (${escapeHtml(rt.nextDate)}) &amp; Unit Nudges</div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px;">
            <a class="btn-link primary" href="${escapeHtml(V700.buildGmailComposeUrl({
              to: commishContact.email || '',
              subject: `[Frontier District] ${rt.nextDate} Roundtable Activities Packet`,
              body: `Hi Andrew — here are our Frontier District Activities announcements for the ${rt.nextDate} Roundtable:\n\n${yrActs.map((a) => `• ${a.title}: ${a.targetDate || 'Date TBA'} @ ${a.venue || 'Venue TBA'}`).join('\n') || '• Schedule updates incoming.'}`,
            }))}" target="_blank" rel="noopener noreferrer">✉️ Gmail RT Packet</a>
            <button type="button" onclick="window.print()">🖨 Print 1-Page PDF</button>
          </div>
        </div>
      </div>
    `;

    const procLedgerBody = `
      <div class="grid-2">
        <div class="subtile">
          <strong>Patch, Trophy &amp; Scout Shop Vault (-45d • Victoria Krott ext. 1210)</strong>
          <div style="display:grid;grid-template-columns:1.3fr 1fr auto;gap:8px;margin-top:6px;">
            <input id="newProcTitle" placeholder="Add patch, ribbon, or trophy item..." />
            <input id="newProcSpec" placeholder="Spec (e.g. 3&quot; embroidered)" />
            <button type="button" class="primary" id="addProcItemBtn">+ Item</button>
          </div>
          ${procItems.length === 0 ? `<div class="muted">No procurement items added yet — add your own patch, ribbon, or trophy orders above.</div>` : procItems.map((p) => {
            const net = Math.max(0, (Number(p.neededQuantity) || 0) - (Number(p.onHandCarryover) || 0));
            return `
              <div class="subtile">
                <div class="row-between">
                  <strong>${escapeHtml(p.title)}</strong>
                  <button type="button" class="pill ${p.status === 'IN_TOTE' ? 'good' : 'warn'}" data-proc-status="${escapeHtml(p.id)}">${escapeHtml(p.status)} ↻</button>
                </div>
                <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;">
                  <label class="muted">Needed<input type="number" min="0" value="${Number(p.neededQuantity) || 0}" data-proc-need="${escapeHtml(p.id)}" /></label>
                  <label class="muted">Carryover<input type="number" min="0" value="${Number(p.onHandCarryover) || 0}" data-proc-carry="${escapeHtml(p.id)}" /></label>
                  <label class="muted">Unit $<input type="number" min="0" step="0.01" value="${Number(p.unitCost) || 0}" data-proc-cost="${escapeHtml(p.id)}" /></label>
                </div>
                <div class="muted">Net to Order: <strong>${net}</strong> pcs • Est. Line: <strong>$${(net * (Number(p.unitCost) || 0)).toFixed(2)}</strong></div>
              </div>
            `;
          }).join('')}
        </div>

        <div class="subtile">
          <strong>Receipt &amp; Financial Closeout Ledger (Linda Preston ext. 1212)</strong>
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
            ${ledger.length === 0 ? `<div class="muted">No receipts itemized yet. Syncs with Pixel OCR &amp; Closeout PDF.</div>` : ledger.map((e) => `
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
    `;

    const safetyBody = `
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
      <div><button type="button" class="primary" id="addIncBtn">+ Log Zero-PII Safety Case</button></div>
      <div style="display:grid;gap:6px;">
        ${incidents.length === 0 ? `<div class="muted">0 safety or near-miss incidents logged.</div>` : incidents.map((inc) => `
          <div class="subtile row-between">
            <div>
              <strong>${escapeHtml(inc.caseCode)} • ${escapeHtml(inc.severity)}</strong> (${escapeHtml(inc.personGroup)} @ ${escapeHtml(inc.locationBay)})
              <div class="muted">${escapeHtml(inc.timestampLabel)} — ${escapeHtml(inc.summary)} | Action: ${escapeHtml(inc.actionTaken)}</div>
            </div>
            <button type="button" data-del-inc="${escapeHtml(inc.id)}">✕</button>
          </div>
        `).join('')}
      </div>
    `;

    const binderBody = `
      <div class="grid-2">
        ${trendRows.map((t) => `
          <div class="subtile row-between">
            <span><strong>Cycle ${t.y}:</strong> ${t.units} Active Unit(s) • ${t.youth} Youth</span>
            <span class="pill ${t.net >= 0 ? 'good' : 'urgent'}">${t.net >= 0 ? '+' : '-'}$${Math.abs(t.net).toFixed(2)} Net</span>
          </div>
        `).join('')}
      </div>
      <div class="row-between">
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" class="${reportMode === 'MASTER_BINDER' ? 'primary' : ''}" data-rep-mode="MASTER_BINDER">5-Section Master Binder</button>
          <button type="button" class="${reportMode === 'COUNCIL' ? 'primary' : ''}" data-rep-mode="COUNCIL">Council &amp; Nominating</button>
          <button type="button" class="${reportMode === 'RT_PACKET' ? 'primary' : ''}" data-rep-mode="RT_PACKET">Tonight's RT Packet</button>
          <button type="button" class="${reportMode === 'YPT_BRIEF' ? 'primary' : ''}" data-rep-mode="YPT_BRIEF">Training Chair YPT</button>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <button type="button" class="gsi-material-button" id="publishWorkspaceDocBtn">${V700.getGoogleGButtonSvg()}<span>Publish Binder to Google Docs</span></button>
          <button type="button" id="openGdocBtn">Copy &amp; docs.new</button>
          <button type="button" onclick="window.print()">Print / Save PDF</button>
        </div>
      </div>
      <div id="wsResultNotice" class="alert-banner" role="alert" style="display:none;"></div>
      <pre class="subtile" style="white-space:pre-wrap;margin:0;">${escapeHtml(reportBody)}</pre>
    `;

    const beaverStaffBody = `
      <div class="muted">5027 Pottsville Pike, Reading, PA 19605 • <a href="tel:6109263406" style="color:var(--emerald);">(610) 926-3406</a> (isolated from Frontier District Committee).</div>
      <div class="grid-2">
        ${beaverCouncilContacts.map((c) => `
          <div class="subtile">
            <div class="row-between">
              <div>
                <div class="eyebrow">${escapeHtml(c.roleTitle)}</div>
                <strong>${escapeHtml(c.personName || 'Council Chair')}</strong>
              </div>
              ${c.phone ? `<a class="btn-link" href="${escapeHtml(formatDialTelHref(c.phone))}">${escapeHtml(c.phone)}</a>` : ''}
            </div>
            ${c.notes ? `<div class="muted">${escapeHtml(c.notes)}</div>` : ''}
          </div>
        `).join('')}
      </div>
    `;

    const dateLocksBody = `
      <div class="row-between" style="flex-wrap:wrap;gap:8px;">
        <div class="muted">Submit district activity dates ≥18 months ahead to Council Activities Committee &amp; Abby Rose Wertman (ext. 1233).</div>
        ${cycleSwitcherHtml()}
      </div>
      <div style="display:grid;gap:10px;">
        ${distActs.length === 0 ? `<div class="muted">No ${yr} district events added yet — click <strong>📅 Sync Calendar</strong> or <strong>+ Add Event</strong> above.</div>` : distActs.map((a) => {
          const pillCls = a.dateLockStatus === 'COUNCIL_LOCKED' ? 'good' : a.dateLockStatus === 'PROPOSED_TO_COUNCIL' ? 'warn' : 'urgent';
          return `
            <div class="subtile">
              <div class="row-between">
                <div>
                  <strong>${escapeHtml(a.title)}</strong>
                  <div class="muted">${escapeHtml(a.seasonLabel)} ${yr} • ${escapeHtml(a.venue || 'Venue TBA')}</div>
                </div>
                <button type="button" class="pill ${pillCls}" data-cycle-lock="${escapeHtml(a.id)}">${escapeHtml(a.dateLockStatus)} ↻</button>
              </div>
              <input type="date" value="${escapeHtml(a.targetDate)}" data-date-act="${escapeHtml(a.id)}" />
            </div>
          `;
        }).join('')}
      </div>
    `;

    const gateDepositDrawerHtml = (() => {
      const allActs = appState.activities || [];
      const depAct = allActs.find((a) => a.id === window.__fahDepActId) || yrActs[0] || allActs[0] || null;
      if (!depAct) {
        return drawerHtml(
          'hmc-gate-deposit',
          '💵 Event-Day Walk-In Cash &amp; Check Deposit Transmittal (Linda Preston ext. 1212)',
          `<span class="pill">ext. 1212</span>`,
          `<div class="muted">Create an event or sync from Google Calendar first to tally event-day walk-in deposits and print a Beaver Service Center Deposit Transmittal PDF.</div>`
        );
      }
      const env = V700.findOrCreateWebDepositEnvelope(appState, depAct);
      const tot = V700.computeWebDepositTotals(env);
      const acctContact = contacts.find((c) => c.id === 'hmc-accounting') || {};
      const varSign = tot.variance >= 0 ? '+' : '-';
      const varCls = Math.abs(tot.variance) < 0.01 ? 'good' : tot.variance > 0 ? 'warn' : 'urgent';
      const gmailTransmittalUrl = V700.buildGmailComposeUrl({
        to: acctContact.email || '',
        subject: `[Beaver Service Center Deposit Transmittal] ${depAct.title} ($${tot.envelopeTotal.toFixed(2)})`,
        body: V700.buildWebDepositTransmittalBrief(appState, depAct, env),
      });
      const depBody = `
        <div class="row-between" style="flex-wrap:wrap;gap:8px;">
          <div class="muted">Reconciles pre-paid Black Pug headcounts against event-day walk-in cash/checks and prints a Beaver Family Service Center Deposit Transmittal PDF for <strong>Linda Preston (ext. 1212)</strong>.</div>
          ${allActs.length > 1 ? `
            <select id="w2DepActSel" style="max-width:260px;">
              ${allActs.map((a) => `<option value="${escapeHtml(a.id)}" ${a.id === depAct.id ? 'selected' : ''}>${escapeHtml(a.title)} (${escapeHtml(a.targetDate || 'TBD')})</option>`).join('')}
            </select>
          ` : ''}
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <span class="pill good">Physical Deposit: $${tot.envelopeTotal.toFixed(2)}</span>
          <span class="pill">Expected Walk-In: $${tot.expectedWalkIn.toFixed(2)}</span>
          <span class="pill ${varCls}">Over/Short: ${varSign}$${Math.abs(tot.variance).toFixed(2)}</span>
          <span class="pill good">Combined Gross: $${tot.grandGross.toFixed(2)} (${tot.combinedYouth}Y/${tot.combinedAdults}A)</span>
        </div>
        <div class="grid-2">
          <div class="subtile" style="display:grid;gap:8px;">
            <strong>1. Pre-Paid Black Pug &amp; Gate Walk-In Headcounts</strong>
            <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:6px;">
              <label class="muted">Pre-Paid Youth<input type="number" min="0" value="${env.prepaidBlackPugYouth || 0}" data-dep-field="prepaidBlackPugYouth" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">Pre-Paid Adults<input type="number" min="0" value="${env.prepaidBlackPugAdults || 0}" data-dep-field="prepaidBlackPugAdults" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">Pre-Paid $<input type="number" min="0" step="0.01" value="${Number(env.prepaidBlackPugAmount || 0)}" data-dep-field="prepaidBlackPugAmount" data-act-id="${escapeHtml(depAct.id)}" /></label>
            </div>
            <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:6px;">
              <label class="muted">Walk-In Y<input type="number" min="0" value="${env.walkInYouthCount || 0}" data-dep-field="walkInYouthCount" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">Youth Fee $<input type="number" min="0" step="0.01" value="${Number(env.walkInYouthFee || 0)}" data-dep-field="walkInYouthFee" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">Walk-In A<input type="number" min="0" value="${env.walkInAdultCount || 0}" data-dep-field="walkInAdultCount" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">Adult Fee $<input type="number" min="0" step="0.01" value="${Number(env.walkInAdultFee || 0)}" data-dep-field="walkInAdultFee" data-act-id="${escapeHtml(depAct.id)}" /></label>
            </div>
            <strong>2. Two-Deep Cash Verification &amp; Envelope Seal</strong>
            <div style="display:grid;grid-template-columns:1.2fr 0.8fr;gap:6px;">
              <input value="${escapeHtml(env.verifierTwoDeepName || '')}" placeholder="2nd Adult Verifier Name" data-dep-str="verifierTwoDeepName" data-act-id="${escapeHtml(depAct.id)}" />
              <input value="${escapeHtml(env.envelopeSealCode || '')}" placeholder="Envelope / Bag #" data-dep-str="envelopeSealCode" data-act-id="${escapeHtml(depAct.id)}" />
            </div>
          </div>

          <div class="subtile" style="display:grid;gap:8px;">
            <strong>3. Physical Bill/Coin Tally ($${tot.cash.toFixed(2)}) &amp; Checks ($${tot.checksTotal.toFixed(2)})</strong>
            <div style="display:grid;grid-template-columns:repeat(5,1fr);gap:6px;">
              <label class="muted">$20s<input type="number" min="0" value="${env.cashBills20 || 0}" data-dep-field="cashBills20" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">$10s<input type="number" min="0" value="${env.cashBills10 || 0}" data-dep-field="cashBills10" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">$5s<input type="number" min="0" value="${env.cashBills5 || 0}" data-dep-field="cashBills5" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">$1s<input type="number" min="0" value="${env.cashBills1 || 0}" data-dep-field="cashBills1" data-act-id="${escapeHtml(depAct.id)}" /></label>
              <label class="muted">Coins $<input type="number" min="0" step="0.01" value="${Number(env.cashCoinsTotal || 0)}" data-dep-field="cashCoinsTotal" data-act-id="${escapeHtml(depAct.id)}" /></label>
            </div>
            <div style="display:grid;grid-template-columns:1fr 0.8fr 0.8fr auto;gap:6px;">
              <input id="w2ChkUnit" placeholder="Pack/Troop #" />
              <input id="w2ChkNum" placeholder="Check #" />
              <input id="w2ChkAmt" type="number" min="0" step="0.01" placeholder="Amount $" />
              <button type="button" class="primary" id="w2AddChkBtn" data-act-id="${escapeHtml(depAct.id)}">+ Check</button>
            </div>
            ${(env.checks || []).map((chk) => `
              <div class="row-between" style="padding:5px 8px;border-radius:8px;background:rgba(255,255,255,0.03);font-size:12.5px;">
                <span><strong>${escapeHtml(chk.unitLabel)}</strong> • Check #${escapeHtml(chk.checkNumber || '—')} • $${Number(chk.amount || 0).toFixed(2)}</span>
                <button type="button" data-del-dep-chk="${escapeHtml(chk.id)}" data-act-id="${escapeHtml(depAct.id)}">✕</button>
              </div>
            `).join('')}
          </div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="primary" id="w2PrintTransmittalBtn" data-act-id="${escapeHtml(depAct.id)}">🖨️ Print Beaver Deposit Transmittal PDF</button>
          <a class="btn-link" href="${escapeHtml(gmailTransmittalUrl)}" target="_blank" rel="noopener noreferrer">✉️ Email Transmittal to Linda (ext. 1212)</a>
          <button type="button" class="emerald" id="w2SyncDepositToActBtn" data-act-id="${escapeHtml(depAct.id)}">✓ Sync Totals to Event Budget</button>
        </div>
      `;
      return drawerHtml('hmc-gate-deposit', '💵 Event-Day Walk-In Cash &amp; Check Deposit Transmittal (Linda Preston ext. 1212)', `<span class="pill good">$${tot.envelopeTotal.toFixed(2)} Envelope</span>`, depBody);
    })();

    const sheetsBackupDrawerHtml = (() => {
      const gSvg = V700.getGoogleGButtonSvg();
      const lastSheetUrl = appState.lastCloseoutSpreadsheetUrl || '';
      const driveBackups = Array.isArray(window.__fahDriveBackupFiles) ? window.__fahDriveBackupFiles : [];
      const sheetsAndBackupBody = `
        <div class="grid-2">
          <div class="subtile" style="display:grid;gap:10px;align-content:start;">
            <div>
              <strong>📊 Google Sheets 2-Way Financial, Receipt &amp; Turnout Workbook (Linda Preston ext. 1212)</strong>
              <div class="muted">Creates a 3-tab Google Sheet (<code>Event Budgets &amp; Turnout</code> with live <code>=I2-J2</code> &amp; <code>=SUM(...)</code> net-surplus formulas, <code>Receipts &amp; Scout Shop</code>, and <code>Unit Turnout Summary</code>) or pulls updated actuals back into your workspace.</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button type="button" id="publishCloseoutSheetBtn" class="gsi-material-button" style="display:inline-flex;align-items:center;gap:8px;padding:8px 14px;border-radius:10px;border:1px solid #3c5a67;background:#0c222b;color:#f1f8fa;font-weight:700;cursor:pointer;">
                ${gSvg}<span>Publish 3-Tab Google Sheet</span>
              </button>
              <button type="button" id="downloadCloseoutCsvBtn">⬇ Download Closeout CSV</button>
              ${lastSheetUrl ? `<a class="btn-link primary" href="${escapeHtml(lastSheetUrl)}" target="_blank" rel="noopener noreferrer">Open Last Sheet</a>` : ''}
            </div>
            <div style="display:grid;grid-template-columns:1fr auto;gap:8px;align-items:center;">
              <input id="pullSheetUrlInput" value="${escapeHtml(lastSheetUrl || appState.lastCloseoutSpreadsheetId || '')}" placeholder="Paste Google Sheet URL or ID to pull actuals back..." />
              <button type="button" id="pullCloseoutSheetBtn" class="gsi-material-button" style="display:inline-flex;align-items:center;gap:8px;padding:8px 12px;border-radius:10px;border:1px solid #3c5a67;background:#0c222b;color:#f1f8fa;font-weight:700;cursor:pointer;">
                ${gSvg}<span>Pull Actuals</span>
              </button>
            </div>
          </div>

          <div class="subtile" style="display:grid;gap:10px;align-content:start;">
            <div>
              <strong>💾 Offline Full-Workspace <code>.fahbackup</code> Snapshot &amp; 1-Tap Restore (Google Drive &amp; Disk)</strong>
              <div class="muted">Save timestamped <code>.fahbackup</code> bundles (${(appState.activities || []).length} events, ${ledger.length} receipts, ${(appState.customCompetitions || []).length} scorecards, ${(appState.gearLoans || []).length} gear loans) to disk or Google Drive — 100% cross-compatible with your Pixel phone!</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button type="button" class="primary" id="downloadFahBackupBtn">💾 Download .fahbackup</button>
              <button type="button" id="uploadFahBackupDriveBtn" class="gsi-material-button" style="display:inline-flex;align-items:center;gap:8px;padding:8px 14px;border-radius:10px;border:1px solid #3c5a67;background:#0c222b;color:#f1f8fa;font-weight:700;cursor:pointer;">
                ${gSvg}<span>Save .fahbackup to Drive</span>
              </button>
              <button type="button" id="listFahBackupsDriveBtn" class="gsi-material-button" style="display:inline-flex;align-items:center;gap:8px;padding:8px 12px;border-radius:10px;border:1px solid #3c5a67;background:#0c222b;color:#f1f8fa;font-weight:700;cursor:pointer;">
                ${gSvg}<span>List Drive Backups</span>
              </button>
            </div>
            <label class="muted">♻️ 1-Tap Restore from Local <code>.fahbackup</code> or <code>.json</code> File:
              <input type="file" id="restoreLocalFahBackupInput" accept=".fahbackup,.json,application/json" />
            </label>
            ${driveBackups.length ? `
              <div style="display:grid;gap:6px;">
                ${driveBackups.map((f) => `
                  <div class="row-between" style="padding:6px 8px;border-radius:8px;background:rgba(255,255,255,0.03);">
                    <span style="font-size:12.5px;"><strong>${escapeHtml(f.name)}</strong> <span class="muted">(${escapeHtml(String(f.modifiedTime || '').slice(0, 16).replace('T', ' '))})</span></span>
                    <button type="button" class="emerald" data-restore-drive-id="${escapeHtml(f.id)}" data-restore-drive-name="${escapeHtml(f.name)}">1-Tap Restore</button>
                  </div>
                `).join('')}
              </div>
            ` : ''}
          </div>
        </div>
        <div id="sheetsBackupNotice" class="alert-banner" role="alert" style="display:none;"></div>
      `;
      return drawerHtml('hmc-sheets-backup', '📊 Google Sheets 2-Way Closeout Workbook (ext. 1212) &amp; 💾 .fahbackup Drive / Local Restore', `<span class="pill good">Sheets + .fahbackup</span>`, sheetsAndBackupBody);
    })();

    const curStage = activeStageByOrg[activeTab] || 'PLAN';
    let stageHtml = '';
    if (curStage === 'PLAN') {
      stageHtml = `
        <div class="org-section-label">1. Plan &amp; Schedule — Beaver Service Center Staff, Multi-District Federation &amp; Public Micro-Site, Full-Year Rollover, Inflation &amp; 18m Date Locks</div>
        ${drawerHtml('hmc-plan-staff', '🦅 Beaver Family Service Center Staff Directory • (610) 926-3406', `<span class="pill good">${beaverCouncilContacts.length} Staff</span>`, beaverStaffBody)}
        ${renderCouncilFederationAndMicroSiteDrawerHtml('hmc-fed-portal', yrActs)}
        ${renderAnnualRolloverExecutiveReportAndCapsuleVaultDrawerHtml('hmc-rollover-vault')}
        ${renderFiscalForecasterAndBeaverVaultDrawerHtml('hmc-fiscal-forecaster', yrActs)}
        ${renderSmartDocOcrTableDrawerHtml('hmc-smart-ocr', yrActs)}
        ${renderCrossDistrictTemplateDrawerHtml('hmc-cross-tpl', yrActs)}
        ${drawerHtml('hmc-gmail', '✉️ 1-Click Pre-Addressed Gmail &amp; Printable PDF Briefs (Abby, Cole, Victoria, Rimby)', `<span class="pill">4 Key Partners</span>`, gmailCommsBody)}
        ${drawerHtml('hmc-date-locks', `📅 18-Month Council Activities Date-Lock Radar (${yr})`, `<span class="pill good">${locked}/${distActs.length} Locked</span>`, dateLocksBody)}
        ${drawerHtml('hmc-facility', '🏛️ Facility, Range &amp; Non-Council COI Reservation Packet (Cole ext. 1218 &amp; Abby ext. 1233)', `<span class="pill good">${facilityRequests.length} Packet(s)</span>`, facilityCoiBody)}
        ${renderPatchQuoteDrawerHtml('hmc-patch-quotes')}
        ${renderInKindSponsorshipDrawerHtml('hmc-sponsorships')}
      `;
    } else if (curStage === 'SAFETY') {
      stageHtml = `
        <div class="org-section-label">2. Safety &amp; Setup — 48h Dress Rehearsal, Bilingual Guides &amp; Adaptive Access, Council SAFE &amp; Range Ratios, NCAP Vault &amp; Health Log</div>
        ${renderDressRehearsalSimulatorDrawerHtml('hmc-dress-rehearsal', yrActs)}
        ${renderAccessibilityPaAndBilingualDrawerHtml('hmc-access-safety', yrActs)}
        ${renderSafeAndRangeDrawerHtml('HAWK_MOUNTAIN_COUNCIL', 'hmc-w3-safe', yrActs)}
        ${renderNcapShortTermCampVaultDrawerHtml('hmc-ncap')}
        ${drawerHtml('hmc-safety', '🩺 Zero-PII Council Event Health Officer &amp; Near-Miss Log (ext. 1233)', `<span class="pill">${incidents.length} Cases</span>`, safetyBody)}
        ${renderStationPlacardsDrawerHtml('hmc-placards', yrActs, 'ROTATIONS')}
      `;
    } else if (curStage === 'LIVE') {
      stageHtml = `
        <div class="org-section-label">3. Live Ops &amp; Scoring — Walk-In Gate Deposit Tally (ext. 1212) &amp; Black Pug CSV Check-In</div>
        ${gateDepositDrawerHtml}
        ${renderCertificatesDrawerHtml('HAWK_MOUNTAIN_COUNCIL', 'hmc-certs', yrActs)}
      `;
    } else {
      stageHtml = `
        <div class="org-section-label">4. Closeout &amp; Restock — Executive Annual Report &amp; SHA-256 Vault, Indexed Council Fiscal Audit Bundle, Fiscal Rollup &amp; Binder</div>
        ${renderAnnualRolloverExecutiveReportAndCapsuleVaultDrawerHtml('hmc-closeout-vault')}
        ${renderFiscalForecasterAndBeaverVaultDrawerHtml('hmc-fiscal-audit-vault', yrActs)}
        ${renderAnnualFiscalRollupDrawerHtml('hmc-fiscal-rollup')}
        ${renderSmartDocOcrTableDrawerHtml('hmc-smart-ocr-closeout', yrActs)}
        ${renderHandoverCapsuleDrawerHtml('hmc-handover')}
        ${renderReimbursementVoucherDrawerHtml('hmc-reimbursement')}
        ${drawerHtml('hmc-proc', '🏅 Scout Shop Procurement (ext. 1210) &amp; Accounting Closeout Ledger (ext. 1212)', `<span class="pill good">$${totalReceipts.toFixed(2)} Receipts</span>`, procLedgerBody)}
        ${renderCarryoverCreditDrawerHtml('hmc-carryover', yrActs)}
        ${renderSupplyBurnDrawerHtml('hmc-w4-burn', yrActs)}
        ${renderVolunteerThankYouDrawerHtml('hmc-v13-thanks', yrActs)}
        ${sheetsBackupDrawerHtml}
        ${drawerHtml('hmc-binder', '📑 5-Section Master Council Binder Publisher (Google Docs / Drive &amp; PDF)', `<span class="pill good">Google Docs + PDF</span>`, binderBody)}
      `;
    }

    canvas.innerHTML = renderWarRoomWorkspaceWrapHtml(`
      <div class="org-workspace">
        ${renderLiveCommandPillBannerHtml()}
        ${renderLifecycleStageBarHtml()}
        ${stageHtml}
      </div>
    `, 'HAWK_MOUNTAIN_COUNCIL');

    const setSheetsBackupNotice = (htmlOrText, isHtml = false) => {
      const el = document.getElementById('sheetsBackupNotice');
      if (!el) return;
      el.style.display = 'flex';
      if (isHtml) el.innerHTML = htmlOrText;
      else el.textContent = htmlOrText;
    };

    const dlCsvBtn = document.getElementById('downloadCloseoutCsvBtn');
    if (dlCsvBtn) {
      dlCsvBtn.onclick = () => {
        const csv = V700.buildWebCloseoutCsvBundle(appState);
        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `frontier-financial-closeout-${new Date().toISOString().slice(0, 10)}.csv`;
        a.click();
        URL.revokeObjectURL(url);
        showBanner('Downloaded financial & turnout closeout CSV workbook ✓');
      };
    }

    const pubSheetBtn = document.getElementById('publishCloseoutSheetBtn');
    if (pubSheetBtn) {
      pubSheetBtn.onclick = () => {
        const sheetTitle = `Frontier District Financial & Turnout Closeout (${yr})`;
        const evCnt = (appState.activities || []).length;
        const recCnt = ledger.length;
        const procCnt = procItems.length;
        openWorkspaceConfirm({
          title: '📊 Confirm Google Sheets Workbook Creation',
          summary: `Create a new 3-tab Google Sheet titled "${sheetTitle}" in your Google Drive writing ${evCnt} event budget row(s), ${recCnt} itemized receipt(s), and ${procCnt} Scout Shop procurement item(s) with live net-surplus formulas for Linda Preston (ext. 1212).`,
          confirmLabel: `Confirm & Create Google Sheet`,
          onConfirm: async () => {
            setSheetsBackupNotice('Authorizing Google Sheets & creating 3-tab closeout workbook...');
            try {
              const res = await V700.publishFinancialCloseoutGoogleSheet(mapsServerConfig?.googleClientId || '', sheetTitle, appState);
              ensureSignedInAndSave((st) => {
                st.lastCloseoutSpreadsheetId = res.spreadsheetId;
                st.lastCloseoutSpreadsheetUrl = res.spreadsheetUrl;
              });
              setSheetsBackupNotice(`<span><strong>3-Tab Financial Workbook Created in Google Sheets ✓</strong></span><a class="btn-link primary" href="${escapeHtml(res.spreadsheetUrl)}" target="_blank" rel="noopener noreferrer">Open Google Sheet</a>`, true);
            } catch (err) {
              const msg = String(err?.message || err);
              if (msg.includes('GOOGLE_CLIENT_ID_MISSING')) {
                const csv = V700.buildWebCloseoutCsvBundle(appState);
                await navigator.clipboard.writeText(csv).catch(() => {});
                setSheetsBackupNotice(`<span><strong>Closeout CSV copied to clipboard!</strong> Direct Google Sheets API creation requires an OAuth Web Client ID (<code>GOOGLE_CLIENT_ID</code>); click <strong>Download Closeout CSV</strong> or open a fresh Sheet:</span><a class="btn-link primary" href="https://sheets.new" target="_blank" rel="noopener noreferrer">Open sheets.new</a>`, true);
              } else {
                setSheetsBackupNotice(`Google Sheets API error: ${msg}`);
              }
            }
          },
        });
      };
    }

    const pullSheetBtn = document.getElementById('pullCloseoutSheetBtn');
    if (pullSheetBtn) {
      pullSheetBtn.onclick = () => {
        const rawTarget = document.getElementById('pullSheetUrlInput')?.value.trim() || '';
        if (!rawTarget) {
          setSheetsBackupNotice('Paste a Google Sheet URL or Spreadsheet ID first.');
          return;
        }
        openWorkspaceConfirm({
          title: '📊 Confirm Two-Way Pull from Google Sheet',
          summary: `Read actual Fee/Scout, Checked-In Youth/Adults, Income, and Expenses from "${rawTarget}" and update matching events in your Frontier Activities Hub workspace?`,
          confirmLabel: 'Confirm & Pull Actuals',
          onConfirm: async () => {
            setSheetsBackupNotice('Reading first tab from Google Sheets...');
            try {
              const patches = await V700.pullFinancialActualsFromGoogleSheet(mapsServerConfig?.googleClientId || '', rawTarget);
              let applied = 0;
              ensureSignedInAndSave((st) => {
                (st.activities || []).forEach((act) => {
                  const p = patches.find((x) => (x.id && x.id === act.id) || (x.title && x.title.toLowerCase() === String(act.title || '').toLowerCase()));
                  if (!p) return;
                  if (p.feePerYouth !== null) act.feePerYouth = p.feePerYouth;
                  if (p.checkedInYouth !== null) act.checkedInYouth = Math.max(0, Math.round(p.checkedInYouth));
                  if (p.checkedInAdults !== null) act.checkedInAdults = Math.max(0, Math.round(p.checkedInAdults));
                  if (p.budgetIncome !== null) act.budgetIncome = p.budgetIncome;
                  if (p.budgetExpenses !== null) act.budgetExpenses = p.budgetExpenses;
                  applied += 1;
                });
              });
              setSheetsBackupNotice(`Reconciled ${applied} event(s) from Google Sheets ✓`);
            } catch (err) {
              setSheetsBackupNotice(`Google Sheets read notice: ${String(err?.message || err)}`);
            }
          },
        });
      };
    }

    const dlFahBtn = document.getElementById('downloadFahBackupBtn');
    if (dlFahBtn) {
      dlFahBtn.onclick = () => {
        const json = V700.encodeWebFahBackupBundle(appState, '20.0.0');
        const blob = new Blob([json], { type: 'application/json;charset=utf-8' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `frontier-activities-${new Date().toISOString().slice(0, 10)}.fahbackup`;
        a.click();
        URL.revokeObjectURL(url);
        showBanner('Downloaded .fahbackup full-workspace snapshot ✓');
      };
    }

    const upFahDriveBtn = document.getElementById('uploadFahBackupDriveBtn');
    if (upFahDriveBtn) {
      upFahDriveBtn.onclick = () => {
        const fileName = `frontier-activities-${new Date().toISOString().slice(0, 10)}.fahbackup`;
        openWorkspaceConfirm({
          title: '☁️ Confirm Google Drive .fahbackup Upload',
          summary: `Upload full-workspace snapshot "${fileName}" (${(appState.activities || []).length} event(s), ${ledger.length} receipt(s), ${(appState.customCompetitions || []).length} scorecard(s)) to your Google Drive?`,
          confirmLabel: 'Confirm & Save to Google Drive',
          onConfirm: async () => {
            setSheetsBackupNotice('Uploading .fahbackup snapshot to Google Drive...');
            try {
              const bundle = V700.encodeWebFahBackupBundle(appState, '20.0.0');
              const uploaded = await V700.uploadFahBackupToGoogleDrive(mapsServerConfig?.googleClientId || '', fileName, bundle);
              setSheetsBackupNotice(
                uploaded?.webViewLink
                  ? `<span><strong>Saved ${escapeHtml(fileName)} to Google Drive ✓</strong></span><a class="btn-link primary" href="${escapeHtml(uploaded.webViewLink)}" target="_blank" rel="noopener noreferrer">View in Drive</a>`
                  : `Saved ${fileName} to Google Drive ✓`,
                Boolean(uploaded?.webViewLink)
              );
            } catch (err) {
              setSheetsBackupNotice(`Google Drive backup notice: ${String(err?.message || err)}`);
            }
          },
        });
      };
    }

    const listFahDriveBtn = document.getElementById('listFahBackupsDriveBtn');
    if (listFahDriveBtn) {
      listFahDriveBtn.onclick = async () => {
        setSheetsBackupNotice('Listing app-created .fahbackup snapshots from Google Drive...');
        try {
          window.__fahDriveBackupFiles = await V700.listFahBackupsInGoogleDrive(mapsServerConfig?.googleClientId || '');
          openDrawers.add('hmc-sheets-backup');
          render();
          setSheetsBackupNotice(
            window.__fahDriveBackupFiles.length
              ? `Found ${window.__fahDriveBackupFiles.length} .fahbackup snapshot(s) in Google Drive.`
              : 'No app-created .fahbackup snapshots found in Google Drive yet — click Save .fahbackup to Drive first.'
          );
        } catch (err) {
          setSheetsBackupNotice(`Google Drive list notice: ${String(err?.message || err)}`);
        }
      };
    }

    canvas.querySelectorAll('[data-restore-drive-id]').forEach((btn) => {
      btn.onclick = () => {
        const fid = btn.dataset.restoreDriveId;
        const fname = btn.dataset.restoreDriveName || 'Drive .fahbackup';
        openWorkspaceConfirm({
          title: '♻️ Confirm 1-Tap Restore from Google Drive',
          summary: `Download "${fname}" from Google Drive and overwrite your current workspace state?`,
          confirmLabel: 'Confirm & Restore Workspace',
          onConfirm: async () => {
            setSheetsBackupNotice(`Downloading ${fname} from Google Drive...`);
            try {
              const raw = await V700.downloadFahBackupFromGoogleDrive(mapsServerConfig?.googleClientId || '', fid);
              const summary = V700.inspectAndDecodeWebFahBackup(raw);
              if (!summary.isValid || !summary.restoredState) {
                setSheetsBackupNotice('Selected Drive file is not a valid .fahbackup snapshot.');
                return;
              }
              ensureSignedInAndSave((st) => {
                Object.keys(st).forEach((k) => delete st[k]);
                Object.assign(st, summary.restoredState);
              });
              showBanner(`Restored ${fname} (${summary.activityCount} events, ${summary.receiptCount} receipts) ✓`);
            } catch (err) {
              setSheetsBackupNotice(`Google Drive restore notice: ${String(err?.message || err)}`);
            }
          },
        });
      };
    });

    const localRestoreInp = document.getElementById('restoreLocalFahBackupInput');
    if (localRestoreInp) {
      localRestoreInp.onchange = async (ev) => {
        const file = ev.target?.files?.[0];
        if (!file) return;
        const raw = await file.text();
        ev.target.value = '';
        const summary = V700.inspectAndDecodeWebFahBackup(raw);
        if (!summary.isValid || !summary.restoredState) {
          setSheetsBackupNotice('Invalid .fahbackup or JSON snapshot file.');
          return;
        }
        openWorkspaceConfirm({
          title: '♻️ Confirm 1-Tap Local .fahbackup Restore',
          summary: `Restore "${file.name}" (${summary.activityCount} event(s), ${summary.unitCount} unit(s), ${summary.receiptCount} receipt(s), ${summary.customCompCount} custom scorecard(s)) into your workspace?`,
          confirmLabel: `Confirm & Restore ${summary.activityCount} Event(s)`,
          onConfirm: async () => {
            ensureSignedInAndSave((st) => {
              Object.keys(st).forEach((k) => delete st[k]);
              Object.assign(st, summary.restoredState);
            });
            showBanner(`Restored ${file.name} (${summary.activityCount} events) ✓`);
          },
        });
      };
    }

    const wsPubBtn = document.getElementById('publishWorkspaceDocBtn');
    if (wsPubBtn) {
      wsPubBtn.onclick = () => {
        const docTitle = `Frontier District Master Council & Roundtable Binder (${yr})`;
        const binderPayload = buildMasterBinderText();
        openWorkspaceConfirm({
          title: 'Confirm Google Workspace Binder Publication',
          summary: `Create a new Google Doc titled "${docTitle}" in your Google Drive containing all 5 sections: (1) Abby Rose Wertman's DE Setup Sheet, (2) Station Rotation & Scoring Summary, (3) Andrew Clifford Heizmann's SAFE & YPT Readiness, (4) Andrew Rimby's 2nd-Wed Roundtable Packet, and (5) Linda Preston's Accounting Closeout Ledger ($${totalReceipts.toFixed(2)}).`,
          confirmLabel: 'Confirm & Create in Google Docs / Drive',
          onConfirm: async () => {
            const noticeEl = document.getElementById('wsResultNotice');
            if (!noticeEl) return;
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
          },
        });
      };
    }

    const gdocBtn = document.getElementById('openGdocBtn');
    if (gdocBtn) {
      gdocBtn.onclick = async () => {
        await navigator.clipboard.writeText(reportBody).catch(() => {});
        window.open('https://docs.new', '_blank', 'noopener,noreferrer');
      };
    }
  }

  // =========================================================================
  // UNIFIED DELEGATES ACROSS ALL 5 ORGANIZATION SECTIONS
  // =========================================================================
  const onId = (id, fn) => {
    const el = document.getElementById(id);
    if (el) el.onclick = fn;
  };

  canvas.querySelectorAll('[data-lifecycle-stage]').forEach((btn) => {
    btn.onclick = () => {
      const nextStage = btn.dataset.lifecycleStage || 'PLAN';
      activeStageByOrg[activeTab] = nextStage;
      for (const existing of Array.from(openDrawers)) {
        if (!String(existing).startsWith('sim-')) {
          openDrawers.delete(existing);
        }
      }
      if (nextStage === 'PLAN' && DEFAULT_PLAN_DRAWER_BY_ORG[activeTab]) {
        openDrawers.add(DEFAULT_PLAN_DRAWER_BY_ORG[activeTab]);
      }
      render();
    };
  });

  canvas.querySelectorAll('details[data-drawer-id]').forEach((det) => {
    det.addEventListener('toggle', () => {
      const id = det.dataset.drawerId;
      if (det.open) openDrawers.add(id);
      else openDrawers.delete(id);
    });
  });

  onId('prevYrBtn', () => ensureSignedInAndSave((st) => { st.selectedCycleYear = yr - 1; }));
  onId('planNextYrBtn', () => {
    ensureSignedInAndSave((st) => {
      st.selectedCycleYear = (st.selectedCycleYear || 2027) + 1;
    });
  });

  canvas.querySelectorAll('[data-open-gcal-sync]').forEach((btn) => {
    btn.onclick = () => openGoogleCalendarSyncModal();
  });
  canvas.querySelectorAll('[data-open-add-event]').forEach((btn) => {
    btn.onclick = () => openAddEventModal();
  });
  canvas.querySelectorAll('[data-open-clear-events]').forEach((btn) => {
    btn.onclick = () => openClearAllEventsModal();
  });

  canvas.querySelectorAll('[data-unit-focus-select]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahUnitFocus_${sel.dataset.unitFocusSelect}`] = sel.value;
      render();
    };
  });

  canvas.querySelectorAll('[data-cycle-unit]').forEach((btn) => {
    btn.onclick = () => {
      const unitId = btn.dataset.cycleUnit;
      const actId = btn.dataset.cycleUnitAct;
      if (!unitId || !actId) return;
      const order = ['NOT_CONTACTED', 'INVITED', 'COMMITTED', 'REGISTERED', 'CHECKED_IN'];
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (!act) return;
        act.unitParticipation = act.unitParticipation || {};
        const cur = act.unitParticipation[unitId] || 'NOT_CONTACTED';
        act.unitParticipation[unitId] = order[(order.indexOf(cur) + 1) % order.length];
      });
    };
  });

  canvas.querySelectorAll('[data-add-unit-type]').forEach((btn) => {
    btn.onclick = () => {
      const uType = btn.dataset.addUnitType;
      const inp = document.getElementById(`newUnitInput_${uType}`);
      const raw = inp?.value.trim();
      if (!raw) return;
      const prefix = uType === 'TROOP' ? 'Troop' : 'Pack';
      const normalized = /^(pack|troop)\b/i.test(raw) ? raw : `${prefix} ${raw}`;
      ensureSignedInAndSave((st) => {
        st.frontierUnits = st.frontierUnits || [];
        if (!st.frontierUnits.some((u) => u.unitLabel.toLowerCase() === normalized.toLowerCase())) {
          st.frontierUnits.push({
            id: `u-${normalized.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`,
            unitLabel: normalized,
            unitType: uType,
          });
        }
      });
    };
  });

  canvas.querySelectorAll('[data-dc-delta]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.dcId;
      const delta = Number(btn.dataset.dcDelta) || 0;
      ensureSignedInAndSave((st) => {
        const r = (st.dayCampSupport || []).find((x) => x.id === id);
        if (!r) return;
        r.filledCount = Math.max(0, (Number(r.filledCount) || 0) + delta);
        r.status = r.filledCount >= (Number(r.neededCount) || 1) ? 'FILLED' : 'OPEN';
      });
    };
  });

  onId('addDcRoleBtn', () => {
    const title = document.getElementById('newDcRoleTitle')?.value.trim();
    const neededCount = Math.max(1, Number(document.getElementById('newDcRoleNeed')?.value) || 2);
    if (!title) return;
    ensureSignedInAndSave((st) => {
      st.dayCampSupport = st.dayCampSupport || [];
      st.dayCampSupport.push({ id: `dc-${Date.now()}`, title, category: 'ACTIVITY_STATION', neededCount, filledCount: 0, status: 'OPEN', notes: '' });
    });
  });

  const hospSel = document.getElementById('hospActSelect');
  if (hospSel) {
    hospSel.onchange = (e) => {
      window.__fahHospAct = e.target.value;
      render();
    };
  }

  onId('pushHospLedgerBtn', () => {
    const actId = document.getElementById('hospActSelect')?.value || dayCampActs[0]?.id || yrActs[0]?.id;
    const hAct = yrActs.find((a) => a.id === actId) || yrActs[0] || {};
    const hYouth = (Number(hAct.checkedInYouth) || 0) > 0 ? Number(hAct.checkedInYouth) : (Number(hAct.expectedYouthForBudget) || 60);
    const hAdults = (Number(hAct.checkedInAdults) || 0) > 0 ? Number(hAct.checkedInAdults) : Math.max(10, Math.round(hYouth / 4) + confirmedTeam);
    const plan = computeHospitalityPlan(hYouth, hAdults, hAct.budgetNotes || '');
    if (!hAct.id || plan.estimatedCostUsd <= 0) return;
    ensureSignedInAndSave((st) => {
      st.expenseLedger = st.expenseLedger || [];
      st.expenseLedger.push({
        id: `exp-hosp-${Date.now()}`,
        activityId: hAct.id,
        date: new Date().toISOString().slice(0, 10),
        category: 'Hospitality',
        description: `Hospitality & Hydration (${plan.waterGallons} gal water, ${plan.adultCoffeeCups} coffee, ${plan.dedicatedAllergySafePacks} allergy-safe packs)`,
        payee: st.profile?.name || 'Chad D. Geist',
        amount: Number(plan.estimatedCostUsd.toFixed(2)),
        receiptRef: 'HOSP-EST',
        reimbursed: false,
      });
      const act = st.activities.find((a) => a.id === hAct.id);
      if (act) act.budgetExpenses = st.expenseLedger.filter((x) => x.activityId === act.id).reduce((s, x) => s + (Number(x.amount) || 0), 0);
    });
  });

  onId('addIncBtn', () => {
    const summary = document.getElementById('incSummary')?.value.trim();
    if (!summary) return;
    const personGroup = document.getElementById('incGroup')?.value || 'YOUTH';
    const severity = document.getElementById('incSev')?.value || 'FIRST_AID_ONLY';
    const locationBay = document.getElementById('incBay')?.value.trim() || 'Frontier HQ';
    const actionTaken = document.getElementById('incAction')?.value.trim() || 'Logged & monitored';
    ensureSignedInAndSave((st) => {
      st.safetyIncidents = st.safetyIncidents || [];
      const caseNum = String(st.safetyIncidents.length + 1).padStart(2, '0');
      st.safetyIncidents.push({
        id: `inc-${Date.now()}`,
        caseCode: `CASE-${caseNum}`,
        activityId: yrActs[0]?.id || '',
        timestampLabel: new Date().toLocaleString(),
        locationBay,
        personGroup,
        severity,
        summary,
        actionTaken,
        hazardResolved: true,
      });
    });
  });

  canvas.querySelectorAll('[data-del-inc]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.delInc;
      ensureSignedInAndSave((st) => { st.safetyIncidents = (st.safetyIncidents || []).filter((x) => x.id !== id); });
    };
  });

  canvas.querySelectorAll('[data-flyer-act]').forEach((btn) => {
    btn.onclick = () => {
      const act = (appState.activities || []).find((x) => x.id === btn.dataset.flyerAct);
      if (!act) return;
      const bUrl = board.isLive && board.boardCode ? `${baseOrigin}/?eventBoard=${encodeURIComponent(board.boardCode)}` : '';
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
        let dest = st.activities.find(
          (x) => x.cycleYear === nextYear && x.title.toLowerCase() === String(src.title || '').toLowerCase()
        );
        const fixes = String(src.aarFix || '').split(/[;\n]+/).map((s) => s.trim()).filter(Boolean);
        if (!dest) {
          dest = {
            ...src,
            id: `carry-${nextYear}-${Date.now()}`,
            cycleYear: nextYear,
            targetDate: '',
            dateLockStatus: src.track === 'DAY_CAMP' ? 'DAY_CAMP_COUNCIL' : 'NEEDS_DATE',
            googleCalendarEventId: '',
            checkedInUnits: 0,
            checkedInYouth: 0,
            checkedInAdults: 0,
            budgetIncome: 0,
            budgetExpenses: 0,
            aarKeep: '',
            aarFix: '',
            aarNotes: '',
            unitParticipation: {},
            checklist: (src.checklist || []).map((c) => ({ ...c, done: false })),
          };
          st.activities.push(dest);
        }
        fixes.forEach((fx, i) => {
          const title = `AAR Improvement (${src.cycleYear}): ${fx}`;
          if (!(dest.checklist || []).some((t) => t.title === title)) {
            dest.checklist = [...(dest.checklist || []), { id: `aar-${Date.now()}-${i}`, title, done: false }];
          }
        });
        st.selectedCycleYear = nextYear;
      });
    };
  });

  canvas.querySelectorAll('[data-del-act]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.delAct;
      if (!id) return;
      ensureSignedInAndSave((st) => {
        st.activities = (st.activities || []).filter((x) => x.id !== id);
        const delSet = new Set(Array.isArray(st.deletedActivityIds) ? st.deletedActivityIds : []);
        delSet.add(id);
        st.deletedActivityIds = Array.from(delSet);
      });
    };
  });

  onId('addProcItemBtn', () => {
    const title = document.getElementById('newProcTitle')?.value.trim();
    if (!title) return;
    const specNotes = document.getElementById('newProcSpec')?.value.trim() || 'Custom event supply / patch';
    ensureSignedInAndSave((st) => {
      st.procurementItems = Array.isArray(st.procurementItems) ? st.procurementItems : [];
      st.procurementItems.push({
        id: `proc-${Date.now()}`,
        title,
        activityCategory: 'CUSTOM',
        specNotes,
        neededQuantity: 0,
        onHandCarryover: 0,
        unitCost: 0,
        artworkCutoffDays: 45,
        status: 'SPEC_DRAFT',
      });
    });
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

  canvas.querySelectorAll('[data-cover-preset-act]').forEach((sel) => {
    sel.onchange = () => {
      const id = sel.dataset.coverPresetAct;
      const val = sel.value || 'AUTO';
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((x) => x.id === id);
        if (act) act.coverPhotoKey = val;
      });
    };
  });

  canvas.querySelectorAll('[data-upload-cover-act]').forEach((btn) => {
    btn.onclick = () => {
      window.__pendingCoverUploadActId = btn.dataset.uploadCoverAct;
      const fileInp = document.getElementById('cleanCoverFileInput');
      if (fileInp) {
        fileInp.value = '';
        fileInp.click();
      }
    };
  });

  canvas.querySelectorAll('[data-open-rata-modal]').forEach((btn) => {
    btn.onclick = () => {
      const trk = btn.dataset.openRataModal || '';
      openRataRangeCommandModal(trk);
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

  onId('addExpBtn', () => {
    const desc = document.getElementById('expDesc')?.value.trim();
    const amt = Number(document.getElementById('expAmt')?.value) || 0;
    if (!desc || amt <= 0) return;
    const activityId = document.getElementById('expAct')?.value || yrActs[0]?.id || '';
    const category = document.getElementById('expCat')?.value || 'Patches/Awards';
    const payee = document.getElementById('expPayee')?.value.trim() || appState.profile?.name || 'Chad D. Geist';
    const receiptRef = document.getElementById('expRef')?.value.trim() || '';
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
      if (act) act.budgetExpenses = st.expenseLedger.filter((x) => x.activityId === activityId).reduce((s, x) => s + (Number(x.amount) || 0), 0);
    });
  });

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

  onId('publishVolBoardBtn', async () => {
    if (!auth) return;
    if (!auth.currentUser) {
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to open a Volunteer Shift Board.', true); return; }
    }
    const user = auth.currentUser;
    if (!user) return;
    const volBoard = appState.volunteerShiftBoard || { shifts: [...V700.DEFAULT_VOLUNTEER_SHIFTS], pendingClaims: [] };
    const volShifts = volBoard.shifts?.length ? volBoard.shifts : V700.DEFAULT_VOLUNTEER_SHIFTS;
    const actId = document.getElementById('volActSelect')?.value || yrActs[0]?.id || '';
    const targetAct = (appState.activities || []).find((a) => a.id === actId) || yrActs[0] || {};
    const code = volBoard.boardCode && /^[A-Z0-9]{8,16}$/.test(volBoard.boardCode) ? volBoard.boardCode : V700.generateVolunteerBoardCode();
    try {
      await setDoc(doc(db, 'publicVolunteerBoards', code), {
        ownerId: user.uid,
        boardCode: code,
        eventTitle: String(targetAct.title || 'Frontier District Volunteer Signup').slice(0, 120),
        eventDateLabel: String(targetAct.targetDate || `${yr} Cycle`).slice(0, 60),
        venueLabel: String(targetAct.venue || 'Frontier District').slice(0, 160),
        shiftsJson: JSON.stringify(volShifts).slice(0, 39500),
        isOpen: true,
        updatedAt: new Date().toISOString(),
      });
      await ensureSignedInAndSave((st) => {
        st.volunteerShiftBoard = { ...(st.volunteerShiftBoard || {}), boardCode: code, isOpen: true, focusedActivityId: actId, shifts: volShifts, pendingClaims: st.volunteerShiftBoard?.pendingClaims || [] };
      });
    } catch (err) {
      handleFirestoreError(err, 'write', `publicVolunteerBoards/${code}`);
    }
  });

  onId('copyVolLinkBtn', async () => {
    const code = appState.volunteerShiftBoard?.boardCode;
    if (!code) return;
    await navigator.clipboard.writeText(`${baseOrigin}/?volunteerBoard=${encodeURIComponent(code)}`).catch(() => {});
    const b = document.getElementById('copyVolLinkBtn');
    if (b) b.textContent = 'Copied Link ✓';
  });

  onId('pauseVolBoardBtn', async () => {
    const volBoard = appState.volunteerShiftBoard || {};
    if (!currentUser || !volBoard.boardCode) return;
    const targetAct = (appState.activities || []).find((a) => a.id === volBoard.focusedActivityId) || yrActs[0] || {};
    try {
      await setDoc(doc(db, 'publicVolunteerBoards', volBoard.boardCode), {
        ownerId: currentUser.uid,
        boardCode: volBoard.boardCode,
        eventTitle: String(targetAct.title || 'Frontier District Volunteer Signup').slice(0, 120),
        eventDateLabel: String(targetAct.targetDate || `${yr} Cycle`).slice(0, 60),
        venueLabel: String(targetAct.venue || 'Frontier District').slice(0, 160),
        shiftsJson: JSON.stringify(volBoard.shifts || V700.DEFAULT_VOLUNTEER_SHIFTS).slice(0, 39500),
        isOpen: false,
        updatedAt: new Date().toISOString(),
      });
      await ensureSignedInAndSave((st) => { st.volunteerShiftBoard.isOpen = false; });
    } catch (err) {
      handleFirestoreError(err, 'write', `publicVolunteerBoards/${volBoard.boardCode}`);
    }
  });

  canvas.querySelectorAll('[data-approve-claim]').forEach((btn) => {
    btn.onclick = () => {
      const claimId = btn.dataset.approveClaim;
      const claim = (appState.volunteerShiftBoard?.pendingClaims || []).find((x) => x.id === claimId);
      if (!claim) return;
      ensureSignedInAndSave((st) => {
        V700.approveClaimIntoState(st, claim, st.volunteerShiftBoard?.focusedActivityId || yrActs[0]?.id || '');
      });
    };
  });

  onId('addTmBtn', () => {
    const name = document.getElementById('tmName')?.value.trim();
    if (!name) return;
    const focusTrack = document.getElementById('tmTrack')?.value || 'CUB_SCOUTS';
    const roleTitle = document.getElementById('tmRole')?.value.trim() || 'Support Team Member';
    const radioChannel = document.getElementById('tmRadio')?.value || 'Ch 1 HQ';
    const yptExpirationDate = document.getElementById('tmYptDate')?.value || '';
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
  });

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

  onId('publishBoardBtn', async () => {
    if (!auth) return;
    if (!auth.currentUser) {
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to broadcast a Unit Leader Live Board.', true); return; }
    }
    const user = auth.currentUser;
    if (!user) return;
    const focusedId = document.getElementById('boardActSelect')?.value || yrActs[0]?.id || '';
    const code = board.boardCode && /^[A-Z0-9]{8,16}$/.test(board.boardCode) ? board.boardCode : generateEventBoardCode();
    const nowIso = new Date().toISOString();
    try {
      const boardDoc = buildPublicEventBoardFirestoreDoc(user.uid, appState, code, focusedId, true);
      await setDoc(doc(db, 'publicEventBoards', code), boardDoc);
      await ensureSignedInAndSave((st) => {
        st.publicEventBoard = { boardCode: code, isLive: true, focusedActivityId: focusedId, lastBroadcastIso: nowIso };
      });
    } catch (err) {
      handleFirestoreError(err, 'write', `publicEventBoards/${code}`);
    }
  });

  onId('copyBoardLinkBtn', async () => {
    if (!board.boardCode) return;
    await navigator.clipboard.writeText(`${baseOrigin}/?eventBoard=${encodeURIComponent(board.boardCode)}`).catch(() => {});
    const b = document.getElementById('copyBoardLinkBtn');
    if (b) b.textContent = 'Copied Link ✓';
  });

  onId('pauseBoardBtn', async () => {
    if (!currentUser || !board.boardCode) return;
    try {
      const pausedDoc = buildPublicEventBoardFirestoreDoc(currentUser.uid, appState, board.boardCode, board.focusedActivityId || yrActs[0]?.id || '', false);
      await setDoc(doc(db, 'publicEventBoards', board.boardCode), pausedDoc);
      await ensureSignedInAndSave((st) => { st.publicEventBoard.isLive = false; });
    } catch (err) {
      handleFirestoreError(err, 'write', `publicEventBoards/${board.boardCode}`);
    }
  });

  canvas.querySelectorAll('[data-fire-disp]').forEach((btn) => {
    btn.onclick = () => {
      const code = btn.dataset.fireDisp;
      const stationLabel = document.getElementById('dispStation')?.value.trim() || 'HQ / Ch 1';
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

  onId('toggleWxHoldBtn', () => {
    ensureSignedInAndSave((st) => { st.derbyAndCheckIn.lastWeatherHoldEpochMs = weatherHold ? 0 : Date.now(); });
  });
  onId('paWxHoldBtn', () => {
    speakBrowserPa('Attention all Frontier District Scouts, leaders, and station judges. A 30-minute Scouting America severe weather hold is now active. Pause all outdoor activities immediately and move calmly to the main indoor hall or covered pavilions.');
  });

  onId('paFirstAidBtn', () => {
    const sc = String(appState.firstAidMeet?.activeScenarioTitle || 'Scenario 1').replace(/^\d+\.\s*/, '');
    const mins = Math.ceil((appState.firstAidMeet?.problemDurationSec || 720) / 60);
    speakBrowserPa(`Attention Scouts BSA patrols! ${sc} is now underway. You have ${mins} minutes on the clock. Scene safety first — begin!`);
  });

  onId('openLiveRoomBtn', async () => {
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
        st.firstAidMeet.liveRoom = { roomCode: code, isOpen: true, meetTitle: 'Frontier District Fall First Aid Meet', lastSyncedIso: nowIso };
      });
    } catch (err) {
      handleFirestoreError(err, 'write', `liveMeetRooms/${code}`);
    }
  });

  onId('toggleLiveRoomBtn', async () => {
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
  });

  canvas.querySelectorAll('[data-copy-judge]').forEach((btn) => {
    btn.onclick = async () => {
      await navigator.clipboard.writeText(btn.dataset.copyJudge).catch(() => {});
      btn.textContent = 'Copied ✓';
    };
  });

  onId('saveFaBtn', () => {
    const patrolName = document.getElementById('faPatrol')?.value.trim();
    if (!patrolName) return;
    const unitLabel = document.getElementById('faUnit')?.value.trim() || 'Troop';
    const s1 = Math.min(20, Math.max(0, Number(document.getElementById('faS1')?.value) || 0));
    const s2 = Math.min(40, Math.max(0, Number(document.getElementById('faS2')?.value) || 0));
    const s3 = Math.min(20, Math.max(0, Number(document.getElementById('faS3')?.value) || 0));
    const s4 = Math.min(20, Math.max(0, Number(document.getElementById('faS4')?.value) || 0));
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
        scoredAtDate: new Date().toISOString().slice(0, 10),
      });
    });
  });

  onId('saveKlondikeBtn', () => {
    const patrolName = document.getElementById('klPatrol')?.value.trim();
    if (!patrolName) return;
    const unitLabel = document.getElementById('klUnit')?.value.trim() || 'Troop';
    const sledInspectionPoints = Math.min(28, Math.max(0, Number(document.getElementById('klSled')?.value) || 0));
    const goldNuggetsBonus = Math.min(25, Math.max(0, Number(document.getElementById('klNuggets')?.value) || 0));
    const sledRaceElapsedSec = Math.max(0, Number(document.getElementById('klSprintSec')?.value) || 0);
    const townSkillPoints = {};
    canvas.querySelectorAll('[data-kl-town]').forEach((inp) => {
      townSkillPoints[inp.dataset.klTown] = Math.min(20, Math.max(0, Number(inp.value) || 0));
    });
    ensureSignedInAndSave((st) => {
      st.klondikeDerby = st.klondikeDerby || { patrolRuns: [] };
      st.klondikeDerby.patrolRuns = (st.klondikeDerby.patrolRuns || []).filter(
        (r) => !(String(r.unitLabel).toLowerCase() === unitLabel.toLowerCase() && String(r.patrolName).toLowerCase() === patrolName.toLowerCase())
      );
      st.klondikeDerby.patrolRuns.push({ id: `kl-${Date.now()}`, unitLabel, patrolName, sledInspectionPoints, townSkillPoints, goldNuggetsBonus, sledRaceElapsedSec });
    });
  });

  onId('addPwCarBtn', () => {
    const carNumber = document.getElementById('pwCarNum')?.value.trim();
    if (!carNumber) return;
    const unitLabel = document.getElementById('pwPack')?.value.trim() || 'Pack';
    const rankLabel = document.getElementById('pwRank')?.value || 'Wolf';
    ensureSignedInAndSave((st) => {
      st.derbyAndCheckIn.derbyCars = (st.derbyAndCheckIn.derbyCars || []).filter((c) => c.carNumber.toLowerCase() !== carNumber.toLowerCase());
      st.derbyAndCheckIn.derbyCars.push({ id: `car-${Date.now()}`, carNumber, unitLabel, rankLabel, weightOz: 5.0, passedInspection: true });
      st.derbyAndCheckIn.carsPassedInspection = Math.max(st.derbyAndCheckIn.carsPassedInspection || 0, st.derbyAndCheckIn.derbyCars.length);
    });
  });

  onId('buildPerfectNBtn', () => {
    ensureSignedInAndSave((st) => {
      st.derbyAndCheckIn.perfectNHeats = generatePerfectNHeats(st.derbyAndCheckIn.derbyCars || [], 4);
      st.derbyAndCheckIn.heatsCompleted = 0;
    });
  });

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

  onId('applyPwTimerBtn', () => {
    const raw = document.getElementById('pwTimerInput')?.value.trim();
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
  });

  onId('paDerbyHeatBtn', () => {
    const heats = dc.perfectNHeats || [];
    const pending = heats.filter((h) => !h.completed);
    const activeHeat = pending[0] || heats[heats.length - 1];
    const onDeckHeat = pending[1] || null;
    if (!activeHeat) return;
    if (activeHeat.completed) {
      speakBrowserPa('Attention Frontier District Pinewood Derby racers! All scheduled heats are now complete. Please gather near the awards stage for our championship trophy presentation.');
      return;
    }
    const laneCall = activeHeat.lanes.map((l) => `Lane ${l.laneNumber}, Car ${l.carNumber}`).join(', ');
    const deckCall = onDeckHeat ? ` On deck for Heat ${onDeckHeat.heatNumber}: ${onDeckHeat.lanes.map((l) => `Car ${l.carNumber}`).join(', ')}.` : '';
    speakBrowserPa(`Attention Pinewood Derby racers! Heat ${activeHeat.heatNumber} is now on track: ${laneCall}.${deckCall}`);
  });

  const springSel = document.getElementById('springModeSelect');
  if (springSel) {
    springSel.onchange = (e) => {
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = st.cubSpringDerby || { entries: [], matches: [] };
        st.cubSpringDerby.eventMode = e.target.value;
      });
    };
  }

  onId('addSpringEntryBtn', () => {
    const craftNumber = document.getElementById('spCraftNum')?.value.trim();
    if (!craftNumber) return;
    const unitLabel = document.getElementById('spPack')?.value.trim() || 'Pack';
    const rankLabel = document.getElementById('spRank')?.value || 'Wolf';
    const bestMetric = Math.max(0, Number(document.getElementById('spMetric')?.value) || 0);
    ensureSignedInAndSave((st) => {
      st.cubSpringDerby = st.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
      st.cubSpringDerby.entries = (st.cubSpringDerby.entries || []).filter((x) => x.craftNumber.toLowerCase() !== craftNumber.toLowerCase());
      st.cubSpringDerby.entries.push({ id: `sp-${Date.now()}`, craftNumber, unitLabel, rankLabel, wins: 0, losses: 0, bestMetric });
    });
  });

  onId('nextSpringRoundBtn', () => {
    ensureSignedInAndSave((st) => { st.cubSpringDerby = V700.generateNextSpringRound(st.cubSpringDerby || {}); });
  });

  canvas.querySelectorAll('[data-sp-match]').forEach((btn) => {
    btn.onclick = () => {
      const matchNum = Number(btn.dataset.spMatch);
      const winCraft = btn.dataset.spWin;
      ensureSignedInAndSave((st) => { st.cubSpringDerby = V700.recordSpringMatchWinner(st.cubSpringDerby || {}, matchNum, winCraft); });
    };
  });

  onId('paRotationBtn', () => {
    const rotSlots = generateStationRotationGrid(appState.rotationConfig);
    const activeSlot = rotSlots.find((s) => s.periodNumber === (appState.rotationConfig?.activePeriodNumber || 1)) || rotSlots[0];
    if (!activeSlot) return;
    const moves = activeSlot.assignments.map((a) => `${a.group} report to ${a.station}`).join('. ');
    speakBrowserPa(`Frontier District station rotation bell! Period ${activeSlot.periodNumber}, ${activeSlot.startClock} to ${activeSlot.endClock}, begins shortly. ${moves}.`);
  });

  onId('nextPeriodBtn', () => {
    const rotSlots = generateStationRotationGrid(appState.rotationConfig);
    if (!rotSlots.length) return;
    ensureSignedInAndSave((st) => {
      const cur = st.rotationConfig?.activePeriodNumber || 1;
      st.rotationConfig.activePeriodNumber = (cur % rotSlots.length) + 1;
    });
  });

  canvas.querySelectorAll('[data-rep-mode]').forEach((btn) => {
    btn.onclick = () => { window.__fahReportMode = btn.dataset.repMode; render(); };
  });

  onId('syncFieldhouseBtn', async () => {
    const statusEl = document.getElementById('fhSyncStatus');
    if (!auth) return;
    if (!auth.currentUser) {
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to sync with Frontier Fieldhouse.', true); return; }
    }
    if (!auth.currentUser) return;
    if (statusEl) statusEl.textContent = 'Syncing two-way with Frontier Fieldhouse...';
    try {
      const msg = await V700.syncTwoWayWithFrontierFieldhouse(firebaseAppInstance, auth.currentUser, appState);
      await ensureSignedInAndSave(() => {});
      const refreshedEl = document.getElementById('fhSyncStatus');
      if (refreshedEl) refreshedEl.textContent = msg;
    } catch (err) {
      if (statusEl) statusEl.textContent = `Fieldhouse Sync notice: ${err?.message || err}`;
    }
  });

  // =========================================================================
  // v8.0.0 DELEGATES: PLAYBOOK TEMPLATES, TWO-WAY GCAL PUSH, CUSTOM COMP,
  //                   VOICE MEMOS, GEAR LOANS, LOST & FOUND & FACILITY/COI
  // =========================================================================
  canvas.querySelectorAll('[data-apply-tpl]').forEach((btn) => {
    btn.onclick = () => {
      const actId = btn.dataset.applyTpl;
      const sel = canvas.querySelector(`[data-tpl-sel="${CSS.escape(actId)}"]`);
      const tplKey = sel?.value || '';
      if (!tplKey) {
        showBanner('Choose a Playbook Template from the dropdown first.');
        return;
      }
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (!act) return;
        const added = V700.applyWebPlaybookTemplate(act, tplKey);
        showBanner(`Loaded playbook template (+${added} task(s) & Run-of-Show) onto "${escapeHtml(act.title)}" ✓`);
      });
    };
  });

  canvas.querySelectorAll('[data-push-gcal]').forEach((btn) => {
    btn.onclick = () => {
      const act = (appState.activities || []).find((a) => a.id === btn.dataset.pushGcal);
      if (!act) return;
      openGcalPushConfirmationModal(act);
    };
  });

  canvas.querySelectorAll('[data-open-gymtv-comp]').forEach((btn) => {
    btn.onclick = () => {
      gymTvMode = 'CUSTOM_COMP';
      gymTvActive = true;
      render();
    };
  });

  canvas.querySelectorAll('[data-create-cc]').forEach((btn) => {
    btn.onclick = () => {
      const trk = btn.dataset.createCc;
      const title = document.getElementById(`newCcTitle_${trk}`)?.value.trim();
      if (!title) return;
      const rawCrit = document.getElementById(`newCcCriteria_${trk}`)?.value.trim() || 'Skill & Execution:40, Teamwork & Spirit:30, Safety & Readiness:30';
      const criteria = rawCrit
        .split(',')
        .map((chunk, idx) => {
          const [lbl, mx] = chunk.split(':').map((s) => s.trim());
          return lbl ? { id: `c${idx + 1}`, label: lbl, maxPoints: Math.min(200, Math.max(5, Number(mx) || 25)) } : null;
        })
        .filter(Boolean)
        .slice(0, 6);
      ensureSignedInAndSave((st) => {
        st.customCompetitions = Array.isArray(st.customCompetitions) ? st.customCompetitions : [];
        st.customCompetitions.unshift({
          id: `cc-${Date.now()}`,
          title,
          track: trk,
          linkedActivityId: '',
          criteria: criteria.length ? criteria : [
            { id: 'c1', label: 'Skill & Execution', maxPoints: 40 },
            { id: 'c2', label: 'Teamwork & Spirit', maxPoints: 30 },
            { id: 'c3', label: 'Safety & Readiness', maxPoints: 30 },
          ],
          entries: [],
        });
      });
    };
  });

  canvas.querySelectorAll('[data-save-cc-entry]').forEach((btn) => {
    btn.onclick = () => {
      const compId = btn.dataset.saveCcEntry;
      const unitLabel = document.getElementById(`ccUnit_${compId}`)?.value.trim() || 'Unit';
      const teamOrDenName = document.getElementById(`ccTeam_${compId}`)?.value.trim();
      if (!teamOrDenName) return;
      const scoresByCriterionId = {};
      canvas.querySelectorAll(`[data-cc-score="${CSS.escape(compId)}"]`).forEach((inp) => {
        scoresByCriterionId[inp.dataset.ccCrit] = Math.max(0, Number(inp.value) || 0);
      });
      ensureSignedInAndSave((st) => {
        st.customCompetitions = (st.customCompetitions || []).map((c) => {
          if (c.id !== compId) return c;
          const rest = (c.entries || []).filter(
            (e) => !(String(e.unitLabel || '').toLowerCase() === unitLabel.toLowerCase() && String(e.teamOrDenName || '').toLowerCase() === teamOrDenName.toLowerCase())
          );
          rest.push({
            id: `ce-${Date.now()}`,
            unitLabel,
            teamOrDenName,
            scoresByCriterionId,
            judgeNotes: '',
          });
          return { ...c, entries: rest };
        });
      });
    };
  });

  canvas.querySelectorAll('[data-merge-cc-qr]').forEach((btn) => {
    btn.onclick = () => {
      const compId = btn.dataset.mergeCcQr;
      const rawQr = document.getElementById(`ccQrInput_${compId}`)?.value.trim();
      if (!rawQr) return;
      ensureSignedInAndSave((st) => {
        st.customCompetitions = (st.customCompetitions || []).map((c) => {
          if (c.id !== compId) return c;
          return V700.mergeWebCustomCompQr(c, rawQr) || c;
        });
      });
    };
  });

  canvas.querySelectorAll('[data-del-cc]').forEach((btn) => {
    btn.onclick = () => {
      const compId = btn.dataset.delCc;
      ensureSignedInAndSave((st) => {
        st.customCompetitions = (st.customCompetitions || []).filter((c) => c.id !== compId);
      });
    };
  });

  onId('speakDistrictBriefingBtn', () => {
    speakBrowserPa(V700.buildWebChairAudioBriefing(appState, rt));
  });

  canvas.querySelectorAll('[data-open-voice-memo]').forEach((btn) => {
    btn.onclick = () => openVoiceMemoModal();
  });

  canvas.querySelectorAll('[data-del-vm]').forEach((btn) => {
    btn.onclick = () => {
      const vmId = btn.dataset.delVm;
      ensureSignedInAndSave((st) => {
        st.voiceFieldMemos = (st.voiceFieldMemos || []).filter((m) => m.id !== vmId);
      });
    };
  });

  onId('addGearLoanBtn', () => {
    const gearName = document.getElementById('glGearName')?.value.trim();
    const borrowerUnit = document.getElementById('glUnit')?.value.trim();
    if (!gearName || !borrowerUnit) return;
    const borrowerContactName = document.getElementById('glContact')?.value.trim() || '';
    const borrowerPhone = document.getElementById('glPhone')?.value.trim() || '';
    const dueBackDate = document.getElementById('glDueDate')?.value || '';
    ensureSignedInAndSave((st) => {
      st.gearLoans = Array.isArray(st.gearLoans) ? st.gearLoans : [];
      st.gearLoans.unshift({
        id: `gl-${Date.now()}`,
        gearName,
        borrowerUnit,
        borrowerContactName,
        borrowerPhone,
        borrowerEmail: '',
        checkoutDate: new Date().toISOString().slice(0, 10),
        dueBackDate,
        returnedDate: '',
        conditionNotes: '',
        photoDataUrl: '',
      });
    });
  });

  canvas.querySelectorAll('[data-toggle-loan]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.toggleLoan;
      const todayStr = new Date().toISOString().slice(0, 10);
      ensureSignedInAndSave((st) => {
        st.gearLoans = (st.gearLoans || []).map((g) =>
          g.id === id ? { ...g, returnedDate: g.returnedDate ? '' : todayStr } : g
        );
      });
    };
  });

  canvas.querySelectorAll('[data-del-loan]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.delLoan;
      ensureSignedInAndSave((st) => {
        st.gearLoans = (st.gearLoans || []).filter((g) => g.id !== id);
      });
    };
  });

  onId('addLostFoundBtn', async () => {
    const description = document.getElementById('lfDesc')?.value.trim();
    if (!description) return;
    const foundAtZone = document.getElementById('lfZone')?.value.trim() || 'Station Bay';
    const pickupLocation = document.getElementById('lfPickup')?.value.trim() || 'HQ Check-In Canopy';
    const file = document.getElementById('lfPhotoFile')?.files?.[0] || null;
    const photoDataUrl = file ? await V700.compressImageFileToLostFoundDataUrl(file) : '';
    ensureSignedInAndSave((st) => {
      st.lostAndFoundItems = Array.isArray(st.lostAndFoundItems) ? st.lostAndFoundItems : [];
      const nextNum = st.lostAndFoundItems.length + 1;
      st.lostAndFoundItems.unshift({
        id: `lf-${Date.now()}`,
        itemCode: `LF-${String(nextNum).padStart(2, '0')}`,
        activityId: st.publicEventBoard?.focusedActivityId || '',
        description,
        foundAtZone,
        pickupLocation,
        claimedByUnit: '',
        isClaimed: false,
        photoDataUrl,
      });
    });
  });

  canvas.querySelectorAll('[data-toggle-lf]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.toggleLf;
      ensureSignedInAndSave((st) => {
        st.lostAndFoundItems = (st.lostAndFoundItems || []).map((x) =>
          x.id === id ? { ...x, isClaimed: !x.isClaimed } : x
        );
      });
    };
  });

  canvas.querySelectorAll('[data-del-lf]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.delLf;
      ensureSignedInAndSave((st) => {
        st.lostAndFoundItems = (st.lostAndFoundItems || []).filter((x) => x.id !== id);
      });
    };
  });

  const facActSel = document.getElementById('facActSelect');
  if (facActSel) {
    facActSel.onchange = () => {
      const linked = (appState.activities || []).find((a) => a.id === facActSel.value);
      if (linked) {
        const dtInp = document.getElementById('facDate');
        const holderInp = document.getElementById('facHolder');
        if (dtInp && linked.targetDate) dtInp.value = linked.targetDate;
        if (holderInp && !holderInp.value && linked.venue) holderInp.value = linked.venue;
      }
    };
  }

  onId('addFacilityReqBtn', () => {
    const facilityOrHolderName = document.getElementById('facHolder')?.value.trim();
    if (!facilityOrHolderName) return;
    const requestKind = document.getElementById('facKind')?.value || 'HMSR_CAMP_FACILITY';
    const actId = document.getElementById('facActSelect')?.value || '';
    const linked = (appState.activities || []).find((a) => a.id === actId);
    const eventDate = document.getElementById('facDate')?.value || linked?.targetDate || '';
    const rangesAndAreas = document.getElementById('facAreas')?.value.trim() || '';
    const estimatedHeadcount = Math.max(5, Number(document.getElementById('facHeadcount')?.value) || 60);
    const holderAddress = document.getElementById('facAddress')?.value.trim() || '';
    const setupWindow = document.getElementById('facWindow')?.value.trim() || '7:00 AM – 3:00 PM';
    const stcaOrRangeLead = document.getElementById('facLead')?.value.trim() || '';
    ensureSignedInAndSave((st) => {
      st.facilityRequests = Array.isArray(st.facilityRequests) ? st.facilityRequests : [];
      st.facilityRequests.unshift({
        id: `fac-${Date.now()}`,
        activityId: actId,
        activityTitle: linked?.title || '',
        eventDate,
        requestKind,
        facilityOrHolderName,
        holderAddress,
        setupWindow,
        rangesAndAreas,
        estimatedHeadcount,
        stcaOrRangeLead,
        status: 'DRAFT',
        notes: '',
      });
    });
  });

  canvas.querySelectorAll('[data-cycle-fac]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.cycleFac;
      const order = ['DRAFT', 'SENT_TO_COLE_ABBY', 'CONFIRMED'];
      ensureSignedInAndSave((st) => {
        st.facilityRequests = (st.facilityRequests || []).map((r) =>
          r.id === id ? { ...r, status: order[(order.indexOf(r.status) + 1) % order.length] } : r
        );
      });
    };
  });

  canvas.querySelectorAll('[data-del-fac]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.delFac;
      ensureSignedInAndSave((st) => {
        st.facilityRequests = (st.facilityRequests || []).filter((r) => r.id !== id);
      });
    };
  });

  // v9.0.0 Wave 1: Live NWS Venue Weather, What-If Sliders, Run-of-Show & Roundtable Mode 6
  canvas.querySelectorAll('[data-nws-act-sel]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahNwsAct_${sel.dataset.nwsActSel}`] = sel.value;
      render();
    };
  });

  canvas.querySelectorAll('[data-fetch-nws]').forEach((btn) => {
    btn.onclick = async () => {
      const lat = Number(btn.dataset.nwsLat);
      const lon = Number(btn.dataset.nwsLon);
      const lbl = btn.dataset.nwsLabel || 'Frontier Venue';
      btn.disabled = true;
      btn.textContent = 'Syncing NWS...';
      try {
        const wx = await V700.fetchWebNwsVenueWeather(lat, lon, lbl, { forceRefresh: true });
        render();
        if (wx.recommendThirtyMinHold) {
          showBanner(`⚡ NWS Severe Weather Alert at ${lbl}: ${wx.activeAlert || wx.shortForecast} — 30m GTSS Hold Recommended!`, true);
        } else {
          showBanner(`Live NWS ${lbl}: ${wx.temperatureF}°F • ${wx.shortForecast}`);
        }
      } catch (err) {
        btn.disabled = false;
        btn.textContent = '↻ Retry NWS';
        showBanner(`NWS api.weather.gov unavailable right now (${String(err?.message || err)})`, true);
      }
    };
  });

  canvas.querySelectorAll('[data-start-gtss-hold]').forEach((btn) => {
    btn.onclick = () => {
      ensureSignedInAndSave((st) => {
        st.derbyAndCheckIn = st.derbyAndCheckIn || {};
        st.derbyAndCheckIn.lastWeatherHoldEpochMs = Date.now();
      });
      speakBrowserPa('Attention all Frontier District stations: Thirty-minute Guide to Safe Scouting severe weather hold is now active. Move all youth and staff to designated storm shelters immediately.');
      showBanner('⚡ Started 30m GTSS Severe Weather Hold');
    };
  });

  const updateSimCache = (actId, field, val) => {
    window.__fahSimState = window.__fahSimState || {};
    window.__fahSimState[actId] = { ...(window.__fahSimState[actId] || {}), [field]: val };
    openDrawers.add(`sim-${actId}`);
    render();
  };

  canvas.querySelectorAll('[data-sim-youth]').forEach((inp) => {
    inp.onchange = () => updateSimCache(inp.dataset.simYouth, 'youth', Number(inp.value) || 40);
  });
  canvas.querySelectorAll('[data-sim-rain]').forEach((inp) => {
    inp.onchange = () => updateSimCache(inp.dataset.simRain, 'rainPct', Number(inp.value) || 70);
  });
  canvas.querySelectorAll('[data-sim-fee]').forEach((inp) => {
    inp.onchange = () => updateSimCache(inp.dataset.simFee, 'fee', Number(inp.value) || 0);
  });

  canvas.querySelectorAll('[data-fixed-act]').forEach((inp) => {
    inp.onchange = () => {
      const id = inp.dataset.fixedAct;
      openDrawers.add(`sim-${id}`);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === id);
        if (act) act.fixedCostEstimate = Math.max(0, Number(inp.value) || 0);
      });
    };
  });
  canvas.querySelectorAll('[data-var-act]').forEach((inp) => {
    inp.onchange = () => {
      const id = inp.dataset.varAct;
      openDrawers.add(`sim-${id}`);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === id);
        if (act) act.perScoutVariableCost = Math.max(0, Number(inp.value) || 0);
      });
    };
  });
  canvas.querySelectorAll('[data-regurl-act]').forEach((inp) => {
    inp.onchange = () => {
      const id = inp.dataset.regurlAct;
      openDrawers.add(`sim-${id}`);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === id);
        if (act) act.registrationUrl = inp.value.trim();
      });
    };
  });

  canvas.querySelectorAll('[data-lock-sim-fee]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.lockSimFee;
      const feeVal = Math.max(0, Number(btn.dataset.feeVal) || 0);
      const youthVal = Math.max(5, Math.round(Number(btn.dataset.youthVal) || 40));
      openDrawers.add(`sim-${id}`);
      if (window.__fahSimState?.[id]) {
        window.__fahSimState[id].fee = feeVal;
        window.__fahSimState[id].youth = youthVal;
      }
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === id);
        if (act) {
          act.feePerYouth = feeVal;
          act.expectedYouthForBudget = youthVal;
        }
      });
      showBanner(`Locked $${feeVal.toFixed(2)}/Scout @ ${youthVal} youth basis ✓`);
    };
  });

  canvas.querySelectorAll('[data-toggle-ros]').forEach((btn) => {
    btn.onclick = () => {
      const blockId = btn.dataset.toggleRos;
      const actId = btn.dataset.rosAct;
      openDrawers.add(`sim-${actId}`);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (!act || !Array.isArray(act.runOfShow)) return;
        act.runOfShow = act.runOfShow.map((r) => (r.id === blockId ? { ...r, done: !r.done } : r));
      });
    };
  });

  canvas.querySelectorAll('[data-open-rt-slide]').forEach((btn) => {
    btn.onclick = () => {
      gymTvMode = 'ROUNDTABLE';
      gymTvActive = true;
      render();
    };
  });

  onId('webBrowserAlertSweepBtn', async () => {
    const alerts = V700.evaluateWebProactiveAlerts(appState);
    if (!alerts.length) {
      showBanner('✅ Zero overdue gear loans and zero urgent milestone gates in the next 21 days!');
      return;
    }
    const top = alerts[0];
    if ('Notification' in window) {
      const perm = Notification.permission === 'granted'
        ? 'granted'
        : await Notification.requestPermission().catch(() => 'denied');
      if (perm === 'granted') {
        new Notification(top.title, { body: `${top.detail} (${alerts.length} total active alert(s))` });
      }
    }
    showBanner(`${top.title} — ${top.detail} (${alerts.length} active alert(s))`);
  });

  // =========================================================================
  // v10.0.0 Wave 2: Certificates, Commissary, Comms Blast, Calendar Routing & Gate Deposit
  // =========================================================================
  canvas.querySelectorAll('[data-w2-act-sel]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahW2Act_${sel.dataset.w2ActSel}`] = sel.value;
      render();
    };
  });

  canvas.querySelectorAll('[data-w2-cert-tier]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahCertTier_${sel.dataset.w2CertTier}`] = sel.value;
      render();
    };
  });

  canvas.querySelectorAll('[data-w2-cert-cit]').forEach((inp) => {
    inp.onchange = () => {
      window[`__fahCertCit_${inp.dataset.w2CertCit}`] = inp.value;
    };
  });

  canvas.querySelectorAll('[data-w2-add-gate]').forEach((btn) => {
    btn.onclick = () => {
      const tk = btn.dataset.w2AddGate;
      const actId = btn.dataset.actId;
      const unitLbl = (canvas.querySelector(`[data-w2-gate-unit="${tk}"]`)?.value || '').trim();
      if (!unitLbl) return;
      const yCnt = Math.max(0, Number(canvas.querySelector(`[data-w2-gate-y="${tk}"]`)?.value) || 0);
      const aCnt = Math.max(0, Number(canvas.querySelector(`[data-w2-gate-a="${tk}"]`)?.value) || 0);
      ensureSignedInAndSave((st) => {
        st.derbyAndCheckIn = st.derbyAndCheckIn || { unitCheckIns: [] };
        st.derbyAndCheckIn.unitCheckIns = Array.isArray(st.derbyAndCheckIn.unitCheckIns) ? st.derbyAndCheckIn.unitCheckIns : [];
        st.derbyAndCheckIn.unitCheckIns.push({
          id: `uci-${Date.now()}`,
          activityId: actId,
          unitLabel: unitLbl,
          youthCount: yCnt,
          adultCount: aCnt,
          paidVerified: true,
          twoDeepVerified: aCnt >= 2,
        });
        const act = (st.activities || []).find((a) => a.id === actId);
        if (act) {
          act.checkedInUnits = (Number(act.checkedInUnits) || 0) + 1;
          act.checkedInYouth = (Number(act.checkedInYouth) || 0) + yCnt;
          act.checkedInAdults = (Number(act.checkedInAdults) || 0) + aCnt;
        }
      });
      showBanner(`Checked in ${unitLbl} (${yCnt}Y / ${aCnt}A) ✓`);
    };
  });

  canvas.querySelectorAll('[data-w2-print-certs]').forEach((btn) => {
    btn.onclick = () => {
      const tk = btn.dataset.w2PrintCerts;
      const act = (appState.activities || []).find((a) => a.id === btn.dataset.actId);
      if (!act) return;
      const recipients = V700.resolveWebCertificateRecipients(appState, act);
      const tier = window[`__fahCertTier_${tk}`] || 'PARTICIPATION';
      const cit = (canvas.querySelector(`[data-w2-cert-cit="${tk}"]`)?.value || window[`__fahCertCit_${tk}`] || '').trim();
      const html = V700.buildWebLandscapeCertificatesPrintHtml(appState, act, recipients, tier, cit);
      const win = window.open('', '_blank', 'width=1060,height=780');
      if (win) {
        win.document.open();
        win.document.write(html);
        win.document.close();
        win.focus();
        setTimeout(() => win.print(), 260);
      } else {
        showBanner('Allow popups to open the Landscape Batch Certificates print sheet.', true);
      }
    };
  });

  const updateCommCfg = (tk, drawerId, patch) => {
    window.__fahCommCfg = window.__fahCommCfg || {};
    window.__fahCommCfg[tk] = { ...(window.__fahCommCfg[tk] || {}), ...patch };
    if (drawerId) openDrawers.add(drawerId);
    render();
  };
  canvas.querySelectorAll('[data-w2-comm-prof]').forEach((el) => {
    el.onchange = () => updateCommCfg(el.dataset.w2CommProf, el.dataset.drawer, { mealProfile: el.value });
  });
  canvas.querySelectorAll('[data-w2-comm-y]').forEach((el) => {
    el.onchange = () => updateCommCfg(el.dataset.w2CommY, el.dataset.drawer, { youthCount: Number(el.value) || 0 });
  });
  canvas.querySelectorAll('[data-w2-comm-a]').forEach((el) => {
    el.onchange = () => updateCommCfg(el.dataset.w2CommA, el.dataset.drawer, { adultCount: Number(el.value) || 0 });
  });
  canvas.querySelectorAll('[data-w2-comm-n]').forEach((el) => {
    el.onchange = () => updateCommCfg(el.dataset.w2CommN, el.dataset.drawer, { nightsCount: Number(el.value) || 2 });
  });
  canvas.querySelectorAll('[data-w2-comm-diet]').forEach((el) => {
    el.onchange = () => updateCommCfg(el.dataset.w2CommDiet, el.dataset.drawer, { dietaryText: el.value });
  });

  canvas.querySelectorAll('[data-w2-copy-comm]').forEach((btn) => {
    btn.onclick = async () => {
      const tk = btn.dataset.w2CopyComm;
      const cfg = (window.__fahCommCfg && window.__fahCommCfg[tk]) || {};
      const plan = V700.computeWebCommissaryShoppingPlan({
        youthCount: cfg.youthCount ?? 40,
        adultCount: cfg.adultCount ?? 12,
        mealProfile: cfg.mealProfile || (tk === 'CUB_SCOUTS' ? 'CUB_DAY_HYDRATION' : 'CRACKER_BARREL'),
        nightsCount: cfg.nightsCount || 2,
        dietarySourceText: cfg.dietaryText || '',
      });
      const txt = V700.formatWebCommissaryShoppingText(btn.dataset.actTitle || 'Frontier Event', plan);
      await navigator.clipboard.writeText(txt).catch(() => {});
      showBanner('Copied Commissary & Cracker-Barrel Shopping List ✓');
    };
  });

  canvas.querySelectorAll('[data-w2-proc-comm]').forEach((btn) => {
    btn.onclick = () => {
      const tk = btn.dataset.w2ProcComm;
      const act = (appState.activities || []).find((a) => a.id === btn.dataset.actId);
      const cfg = (window.__fahCommCfg && window.__fahCommCfg[tk]) || {};
      const plan = V700.computeWebCommissaryShoppingPlan({
        youthCount: cfg.youthCount ?? (act?.checkedInYouth || act?.expectedYouthForBudget || 40),
        adultCount: cfg.adultCount ?? (act?.checkedInAdults || 12),
        mealProfile: cfg.mealProfile || (tk === 'CUB_SCOUTS' ? 'CUB_DAY_HYDRATION' : 'CRACKER_BARREL'),
        nightsCount: cfg.nightsCount || 2,
        dietarySourceText: cfg.dietaryText ?? (act?.budgetNotes || ''),
      });
      ensureSignedInAndSave((st) => {
        st.procurementItems = Array.isArray(st.procurementItems) ? st.procurementItems : [];
        st.procurementItems.push({
          id: `proc-comm-${Date.now()}`,
          title: `${act?.title || 'Frontier'} Commissary (${plan.totalParticipants} ppl)`,
          activityCategory: act?.categoryKey || 'COMMISSARY',
          specNotes: plan.items.map((i) => `${i.item}: ${i.quantityLabel}`).join(' • ').slice(0, 260),
          neededQuantity: 1,
          onHandCarryover: 0,
          unitCost: 0,
          artworkCutoffDays: 14,
          status: 'NEEDED',
        });
      });
      showBanner('Added Commissary bundle to Scout Shop & Procurement Vault ✓');
    };
  });

  // Support Team Channel Comms Blast
  const blastScopeSel = document.getElementById('w2BlastScopeSel');
  if (blastScopeSel) {
    blastScopeSel.onchange = () => {
      window.__fahBlastScope = blastScopeSel.value;
      openDrawers.add('dist-comms-blast');
      render();
    };
  }
  const blastActSel = document.getElementById('w2BlastActSel');
  if (blastActSel) {
    blastActSel.onchange = () => {
      window.__fahBlastActId = blastActSel.value;
      openDrawers.add('dist-comms-blast');
      render();
    };
  }
  const blastConfChk = document.getElementById('w2BlastConfChk');
  if (blastConfChk) {
    blastConfChk.onchange = () => {
      window.__fahBlastConfirmedOnly = blastConfChk.checked;
      openDrawers.add('dist-comms-blast');
      render();
    };
  }
  const blastMsgInp = document.getElementById('w2BlastMsgInput');
  if (blastMsgInp) {
    blastMsgInp.onchange = () => {
      window.__fahBlastMsg = blastMsgInp.value;
      openDrawers.add('dist-comms-blast');
      render();
    };
  }
  canvas.querySelectorAll('[data-w2-blast-tpl]').forEach((btn) => {
    btn.onclick = () => {
      window.__fahBlastMsg = btn.dataset.w2BlastTpl;
      openDrawers.add('dist-comms-blast');
      render();
    };
  });
  onId('w2CopyBlastBtn', async () => {
    const txt = document.getElementById('w2BlastMsgInput')?.value || 'Frontier Support Team station & radio check — monitor Ch 1 HQ / Ch 3 Medical.';
    await navigator.clipboard.writeText(txt).catch(() => {});
    showBanner('Copied Support Team dispatch message ✓');
  });

  // Per-Organization Google Calendar Routing
  onId('w2LoadGoogleCalsBtn', async () => {
    try {
      const cals = await V700.listUserGoogleCalendars(mapsServerConfig?.googleClientId || '');
      window.__fahWebGoogleCals = cals;
      openDrawers.add('dist-cal-routing');
      render();
      showBanner(`Loaded ${cals.length} Google Calendar(s) for Per-Organization Routing ✓`);
    } catch (err) {
      showBanner(`Google Calendar list notice: ${err?.message || err}`, true);
    }
  });

  canvas.querySelectorAll('[data-w2-route-track]').forEach((sel) => {
    sel.onchange = () => {
      const tk = sel.dataset.w2RouteTrack;
      const calId = sel.value || 'primary';
      const calLabel = sel.options[sel.selectedIndex]?.text || calId;
      openDrawers.add('dist-cal-routing');
      ensureSignedInAndSave((st) => {
        st.orgCalendarRouting = st.orgCalendarRouting || {};
        if (tk === 'CUB_SCOUTS') {
          st.orgCalendarRouting.cubScoutsWebCalId = calId;
          st.orgCalendarRouting.cubScoutsCalLabel = calLabel;
        } else if (tk === 'SCOUTS_BSA') {
          st.orgCalendarRouting.scoutsBsaWebCalId = calId;
          st.orgCalendarRouting.scoutsBsaCalLabel = calLabel;
        } else if (tk === 'DAY_CAMP') {
          st.orgCalendarRouting.dayCampWebCalId = calId;
          st.orgCalendarRouting.dayCampCalLabel = calLabel;
        } else {
          st.orgCalendarRouting.frontierDistrictWebCalId = calId;
          st.orgCalendarRouting.frontierDistrictCalLabel = calLabel;
        }
      });
      showBanner(`Mapped ${tk} → ${calLabel} ✓`);
    };
  });

  onId('w2PushRoutedCalsBtn', () => {
    const scheduled = (appState.activities || []).filter((a) => /^\d{4}-\d{2}-\d{2}$/.test(a.targetDate || ''));
    if (!scheduled.length) return;
    const wsDialog = document.getElementById('workspaceConfirmDialog');
    document.getElementById('wsConfirmTitle').textContent = '🗓️ Confirm Per-Organization Google Calendar Routing';
    document.getElementById('wsConfirmSummary').textContent =
      `Action: Create or update ${scheduled.length} scheduled Frontier event(s) in their mapped organization Google Calendars (Cub Scouts, Scouts BSA, District Day Camp).\nAffected Items: ${scheduled.length} calendar event(s).`;
    document.getElementById('wsConfirmBtn').textContent = `Route & Sync ${scheduled.length} Event(s)`;
    document.getElementById('wsCancelTopBtn').onclick = () => wsDialog.close();
    document.getElementById('wsCancelBtn').onclick = () => wsDialog.close();
    document.getElementById('wsConfirmBtn').onclick = async () => {
      wsDialog.close();
      try {
        const cloneActs = JSON.parse(JSON.stringify(appState.activities || []));
        const tempState = { ...appState, activities: cloneActs };
        const pushed = await V700.pushAllWebOrgEventsToRoutedCalendars(mapsServerConfig?.googleClientId || '', tempState);
        await ensureSignedInAndSave((st) => {
          st.activities = cloneActs;
        });
        showBanner(`Routed & synced ${pushed} scheduled event(s) across mapped Google Calendars ✓`);
      } catch (err) {
        showBanner(`Google Calendar routing error: ${err?.message || err}`, true);
      }
    };
    wsDialog.showModal();
  });

  // Gate Deposit Envelope & Beaver Transmittal PDF (Organization 5)
  const depActSel = document.getElementById('w2DepActSel');
  if (depActSel) {
    depActSel.onchange = () => {
      window.__fahDepActId = depActSel.value;
      openDrawers.add('hmc-gate-deposit');
      render();
    };
  }

  const mutateDepositEnvelope = (actId, mutator) => {
    openDrawers.add('hmc-gate-deposit');
    ensureSignedInAndSave((st) => {
      const act = (st.activities || []).find((a) => a.id === actId);
      if (!act) return;
      const cur = V700.findOrCreateWebDepositEnvelope(st, act);
      mutator(cur);
      st.gateDeposits = (Array.isArray(st.gateDeposits) ? st.gateDeposits : [])
        .filter((d) => d.activityId !== actId)
        .concat([cur]);
    });
  };

  canvas.querySelectorAll('[data-dep-field]').forEach((inp) => {
    inp.onchange = () => {
      const field = inp.dataset.depField;
      const actId = inp.dataset.actId;
      const num = Math.max(0, Number(inp.value) || 0);
      mutateDepositEnvelope(actId, (env) => { env[field] = num; });
    };
  });

  canvas.querySelectorAll('[data-dep-str]').forEach((inp) => {
    inp.onchange = () => {
      const field = inp.dataset.depStr;
      const actId = inp.dataset.actId;
      mutateDepositEnvelope(actId, (env) => { env[field] = inp.value.trim(); });
    };
  });

  onId('w2AddChkBtn', () => {
    const btn = document.getElementById('w2AddChkBtn');
    const actId = btn?.dataset.actId;
    const amt = Number(document.getElementById('w2ChkAmt')?.value) || 0;
    if (!actId || amt <= 0) return;
    const unitLabel = (document.getElementById('w2ChkUnit')?.value || '').trim() || 'Walk-In Unit';
    const checkNumber = (document.getElementById('w2ChkNum')?.value || '').trim();
    mutateDepositEnvelope(actId, (env) => {
      env.checks = Array.isArray(env.checks) ? env.checks : [];
      env.checks.push({
        id: `chk-${Date.now()}`,
        unitLabel,
        checkNumber,
        amount: amt,
        memo: '',
      });
    });
    showBanner(`Added $${amt.toFixed(2)} check to deposit envelope ✓`);
  });

  canvas.querySelectorAll('[data-del-dep-chk]').forEach((btn) => {
    btn.onclick = () => {
      const chkId = btn.dataset.delDepChk;
      mutateDepositEnvelope(btn.dataset.actId, (env) => {
        env.checks = (env.checks || []).filter((c) => c.id !== chkId);
      });
    };
  });

  onId('w2PrintTransmittalBtn', () => {
    const actId = document.getElementById('w2PrintTransmittalBtn')?.dataset.actId;
    const act = (appState.activities || []).find((a) => a.id === actId);
    if (!act) return;
    const env = V700.findOrCreateWebDepositEnvelope(appState, act);
    const html = V700.buildWebDepositTransmittalPrintHtml(appState, act, env);
    const win = window.open('', '_blank', 'width=860,height=920');
    if (win) {
      win.document.open();
      win.document.write(html);
      win.document.close();
      win.focus();
      setTimeout(() => win.print(), 240);
    } else {
      showBanner('Allow popups to print the Beaver Service Center Deposit Transmittal PDF.', true);
    }
  });

  onId('w2SyncDepositToActBtn', () => {
    const actId = document.getElementById('w2SyncDepositToActBtn')?.dataset.actId;
    const act = (appState.activities || []).find((a) => a.id === actId);
    if (!act) return;
    const env = V700.findOrCreateWebDepositEnvelope(appState, act);
    const tot = V700.computeWebDepositTotals(env);
    openDrawers.add('hmc-gate-deposit');
    ensureSignedInAndSave((st) => {
      const target = (st.activities || []).find((a) => a.id === actId);
      if (target) {
        target.checkedInYouth = tot.combinedYouth;
        target.checkedInAdults = tot.combinedAdults;
        target.budgetIncome = tot.grandGross;
      }
      env.closedOutAtIso = new Date().toISOString().slice(0, 10);
      st.gateDeposits = (Array.isArray(st.gateDeposits) ? st.gateDeposits : [])
        .filter((d) => d.activityId !== actId)
        .concat([env]);
    });
    showBanner(`Synced $${tot.grandGross.toFixed(2)} gross & ${tot.combinedYouth}Y/${tot.combinedAdults}A to ${act.title} ✓`);
  });

  // =========================================================================
  // v11.0.0 Wave 3: SAFE & Range Pre-Flight, Throughput, Laminated EAP,
  // Shelter Roll-Call, Site Capacity Matrix & Gear Tote Calibration Radar
  // =========================================================================

  canvas.querySelectorAll('[data-open-marshal-modal]').forEach((btn) => {
    btn.onclick = () => document.getElementById('marshalToolbarTopBtn')?.click();
  });

  canvas.querySelectorAll('[data-w3-act-sel]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahW3Act_${sel.dataset.w3ActSel}`] = sel.value;
      if (sel.dataset.drawer) openDrawers.add(sel.dataset.drawer);
      render();
    };
  });

  canvas.querySelectorAll('[data-w3-disc-sel]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahW3Disc_${sel.dataset.w3DiscSel}`] = sel.value;
      if (sel.dataset.drawer) openDrawers.add(sel.dataset.drawer);
      render();
    };
  });

  const mutateSafeRecord = (actId, disc, drawerId, mutator) => {
    if (drawerId) openDrawers.add(drawerId);
    ensureSignedInAndSave((st) => {
      const list = Array.isArray(st.safeRangeSignOffs) ? st.safeRangeSignOffs : [];
      const existing = list.find((r) => (r.activityId || '') === actId && r.discipline === disc) || {
        id: `sr-${actId || 'dist'}-${disc}`,
        activityId: actId,
        discipline: disc,
        rangemasterOrLeadName: '',
        credentialOrCertNote: '',
        verifierTwoDeepName: st.profile?.name || 'Chad D. Geist',
        bayCount: 8,
        checkedItemKeys: [],
        notes: '',
        signedOffAtIso: '',
      };
      mutator(existing);
      st.safeRangeSignOffs = list
        .filter((r) => !((r.activityId || '') === actId && r.discipline === disc))
        .concat([existing]);
    });
  };

  canvas.querySelectorAll('[data-w3-safe-field]').forEach((inp) => {
    inp.onchange = () => {
      const field = inp.dataset.w3SafeField;
      mutateSafeRecord(inp.dataset.actId || '', inp.dataset.disc || 'ARCHERY', inp.dataset.drawer, (rec) => {
        rec[field] = field === 'bayCount' ? Math.min(40, Math.max(1, Number(inp.value) || 8)) : inp.value.trim();
      });
    };
  });

  canvas.querySelectorAll('[data-w3-safe-chk]').forEach((cb) => {
    cb.onchange = () => {
      const key = cb.dataset.w3SafeChk;
      mutateSafeRecord(cb.dataset.actId || '', cb.dataset.disc || 'ARCHERY', cb.dataset.drawer, (rec) => {
        const set = new Set(Array.isArray(rec.checkedItemKeys) ? rec.checkedItemKeys : []);
        if (cb.checked) set.add(key);
        else set.delete(key);
        rec.checkedItemKeys = Array.from(set);
      });
    };
  });

  canvas.querySelectorAll('[data-w3-sign-safe]').forEach((btn) => {
    btn.onclick = () => {
      const disc = btn.dataset.disc || 'ARCHERY';
      const allKeys = V700.getWebSafeChecklistForDiscipline(disc).map(([k]) => k);
      mutateSafeRecord(btn.dataset.actId || '', disc, btn.dataset.drawer, (rec) => {
        rec.checkedItemKeys = allKeys;
        rec.rangemasterOrLeadName = rec.rangemasterOrLeadName || appState.profile?.name || 'Chad D. Geist';
        rec.verifierTwoDeepName = rec.verifierTwoDeepName || appState.profile?.name || 'Chad D. Geist';
        rec.signedOffAtIso = new Date().toISOString();
      });
      showBanner(`Signed off ${escapeHtml(disc)} Pre-Flight Checklist ✓`);
    };
  });

  canvas.querySelectorAll('[data-w3-print-safe]').forEach((btn) => {
    btn.onclick = () => {
      const actId = btn.dataset.actId || '';
      const act = (appState.activities || []).find((a) => a.id === actId) || null;
      const recs = (appState.safeRangeSignOffs || []).filter((r) => (r.activityId || '') === actId);
      const html = V700.buildWebSafePreflightPrintHtml(appState, act, recs);
      const win = window.open('', '_blank', 'width=860,height=940');
      if (win) {
        win.document.open();
        win.document.write(html);
        win.document.close();
        win.focus();
        setTimeout(() => win.print(), 240);
      } else {
        showBanner('Allow popups to print the SAFE & Shooting Sports Pre-Flight Compliance PDF.', true);
      }
    };
  });

  // Shooting Sports Throughput Calculator interactive controls
  const bindTpInput = (attr, key, isNum) => {
    canvas.querySelectorAll(`[${attr}]`).forEach((el) => {
      el.onchange = () => {
        const trk = el.getAttribute(attr);
        window.__fahW3Tp = window.__fahW3Tp || {};
        window.__fahW3Tp[trk] = window.__fahW3Tp[trk] || {};
        window.__fahW3Tp[trk][key] = isNum ? Number(el.value) || 0 : el.value;
        if (el.dataset.drawer) openDrawers.add(el.dataset.drawer);
        render();
      };
    });
  };
  bindTpInput('data-w3-tp-disc', 'discipline', false);
  bindTpInput('data-w3-tp-bays', 'firingBays', true);
  bindTpInput('data-w3-tp-relay', 'relayMinutes', true);
  bindTpInput('data-w3-tp-hrs', 'operatingHours', true);
  bindTpInput('data-w3-tp-youth', 'expectedYouth', true);

  // 1-Page Laminated EAP Card
  canvas.querySelectorAll('[data-w3-eap-field]').forEach((inp) => {
    inp.onchange = () => {
      const actId = inp.dataset.actId || '';
      const field = inp.dataset.w3EapField;
      if (inp.dataset.drawer) openDrawers.add(inp.dataset.drawer);
      ensureSignedInAndSave((st) => {
        const list = Array.isArray(st.eapCards) ? st.eapCards : [];
        const cur = list.find((e) => (e.activityId || '') === actId) || {
          id: `eap-${actId || 'default'}`,
          activityId: actId,
          venueOverrideName: '',
          emsGateDropInstructions: 'Keep main camp / school fire-lane clear; meet EMS rig at main entrance with orange strobe & guide to station.',
          severeWeatherShelterZone: 'Main Dining Hall / School Gymnasium Interior Corridor',
          healthOfficerName: '',
          healthOfficerPhone: '',
          radioMedicalChannel: 'FRS/GMRS Ch 3 • Medical / Safety (Ch 1 • Event HQ)',
        };
        cur[field] = inp.value.trim();
        st.eapCards = list.filter((e) => (e.activityId || '') !== actId).concat([cur]);
      });
    };
  });

  canvas.querySelectorAll('[data-w3-print-eap]').forEach((btn) => {
    btn.onclick = () => {
      const actId = btn.dataset.actId || '';
      const act = (appState.activities || []).find((a) => a.id === actId) || null;
      const eap = (appState.eapCards || []).find((e) => (e.activityId || '') === actId) || {};
      const html = V700.buildWebLaminatedEapPrintHtml(appState, act, eap);
      const win = window.open('', '_blank', 'width=860,height=960');
      if (win) {
        win.document.open();
        win.document.write(html);
        win.document.close();
        win.focus();
        setTimeout(() => win.print(), 240);
      } else {
        showBanner('Allow popups to print the 1-Page Laminated Emergency Action Plan (EAP) Card.', true);
      }
    };
  });

  // Severe-Weather Shelter Roll-Call handlers
  canvas.querySelectorAll('[data-w3-sync-shelter]').forEach((btn) => {
    btn.onclick = () => {
      const actId = btn.dataset.actId || '';
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId) || null;
        const eap = (st.eapCards || []).find((e) => (e.activityId || '') === actId);
        const defShelter = eap?.severeWeatherShelterZone || 'Main Hard-Topped Shelter';
        st.shelterRollCalls = V700.syncWebShelterRollCallFromUnits(st, act, defShelter);
        const count = (st.shelterRollCalls || []).filter((r) => (r.activityId || '') === actId).length;
        showBanner(count ? `Synced ${count} checked-in/registered unit(s) into Shelter Roll-Call ✓` : 'No checked-in/registered units yet — add a unit manually or import Gate Check-In.');
      });
    };
  });

  canvas.querySelectorAll('[data-w3-pa-shelter]').forEach((btn) => {
    btn.onclick = () => {
      const actId = btn.dataset.w3PaShelter || '';
      const sum = V700.summarizeWebShelterRollCall(appState.shelterRollCalls || [], actId);
      const missing = sum.scoped.filter((e) => !e.accountedFor).map((e) => e.unitLabel);
      const speech = !sum.totalUnits
        ? 'Attention Frontier Unit Leaders: please confirm unit shelter arrival on Channel 1 HQ.'
        : missing.length === 0
          ? `Frontier Shelter Roll-Call complete: all ${sum.totalUnits} units are accounted for.`
          : `Attention Unit Leaders: Shelter Roll-Call awaiting confirmation from ${missing.join(', ')}.`;
      speakBrowserPa(speech);
      showBanner(`🔊 PA Shelter Roll-Call: "${escapeHtml(speech)}"`);
    };
  });

  canvas.querySelectorAll('[data-w3-add-shelter]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w3AddShelter;
      const actId = btn.dataset.actId || '';
      const unitLabel = document.getElementById(`w3ShelterUnit_${dId}`)?.value.trim();
      const shelterZone = document.getElementById(`w3ShelterLoc_${dId}`)?.value.trim() || 'Main Shelter';
      if (!unitLabel) return;
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        st.shelterRollCalls = Array.isArray(st.shelterRollCalls) ? st.shelterRollCalls : [];
        st.shelterRollCalls.push({
          id: `shrc-${Date.now()}`,
          activityId: actId,
          unitLabel,
          youthCount: 0,
          adultCount: 0,
          shelterZone,
          accountedFor: false,
          checkedAtLabel: '',
          notes: '',
        });
      });
    };
  });

  canvas.querySelectorAll('[data-w3-toggle-shelter]').forEach((btn) => {
    btn.onclick = () => {
      const rcId = btn.dataset.w3ToggleShelter;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.shelterRollCalls = (st.shelterRollCalls || []).map((rc) => {
          if (rc.id !== rcId) return rc;
          const next = !rc.accountedFor;
          return {
            ...rc,
            accountedFor: next,
            checkedAtLabel: next ? new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) : '',
          };
        });
      });
    };
  });

  canvas.querySelectorAll('[data-w3-del-shelter]').forEach((btn) => {
    btn.onclick = () => {
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.shelterRollCalls = (st.shelterRollCalls || []).filter((rc) => rc.id !== btn.dataset.w3DelShelter);
      });
    };
  });

  canvas.querySelectorAll('[data-w3-reset-shelter]').forEach((btn) => {
    btn.onclick = () => {
      const actId = btn.dataset.w3ResetShelter || '';
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.shelterRollCalls = (st.shelterRollCalls || []).map((rc) =>
          (!actId || (rc.activityId || '') === actId) ? { ...rc, accountedFor: false, checkedAtLabel: '' } : rc
        );
      });
      showBanner('Reset Shelter Roll-Call checkmarks for next drill ✓');
    };
  });

  // Campsite, Pavilion & Pit-Table Capacity Assignment Matrix handlers
  canvas.querySelectorAll('[data-w3-add-zone]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w3AddZone;
      const actId = btn.dataset.actId || '';
      const zoneName = document.getElementById(`w3ZoneName_${dId}`)?.value.trim();
      const zoneKind = document.getElementById(`w3ZoneKind_${dId}`)?.value || 'CAMPSITE';
      const maxHeadcount = Math.max(1, Number(document.getElementById(`w3ZoneMax_${dId}`)?.value) || 30);
      if (!zoneName) return;
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        st.siteCapacityZones = Array.isArray(st.siteCapacityZones) ? st.siteCapacityZones : [];
        st.siteCapacityZones.push({
          id: `zone-${Date.now()}`,
          activityId: actId,
          zoneName,
          zoneKind,
          maxHeadcount,
          assignedUnits: [],
          notes: '',
        });
      });
      showBanner(`Added ${escapeHtml(zoneName)} (max ${maxHeadcount}) ✓`);
    };
  });

  canvas.querySelectorAll('[data-w3-assign-unit]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w3AssignUnit;
      const zoneId = document.getElementById(`w3AssignZone_${dId}`)?.value || '';
      const unitLabel = document.getElementById(`w3AssignUnit_${dId}`)?.value.trim();
      const headcount = Math.max(1, Number(document.getElementById(`w3AssignHc_${dId}`)?.value) || 1);
      if (!zoneId || !unitLabel) return;
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        st.siteCapacityZones = (st.siteCapacityZones || []).map((z) => {
          if (z.id !== zoneId) return z;
          const nextUnits = (z.assignedUnits || [])
            .filter((u) => u.unitLabel.toLowerCase() !== unitLabel.toLowerCase())
            .concat([{ unitLabel, headcount, notes: '' }]);
          const used = nextUnits.reduce((s, u) => s + (Number(u.headcount) || 0), 0);
          if (used > (Number(z.maxHeadcount) || 30)) {
            showBanner(`⚠️ ${escapeHtml(z.zoneName)} is over capacity (${used}/${z.maxHeadcount})!`, true);
          } else {
            showBanner(`Assigned ${escapeHtml(unitLabel)} (${headcount}) to ${escapeHtml(z.zoneName)} ✓`);
          }
          return { ...z, assignedUnits: nextUnits };
        });
      });
    };
  });

  canvas.querySelectorAll('[data-w3-unassign-unit]').forEach((btn) => {
    btn.onclick = () => {
      const zId = btn.dataset.zoneId;
      const uLab = btn.dataset.w3UnassignUnit;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.siteCapacityZones = (st.siteCapacityZones || []).map((z) =>
          z.id === zId
            ? { ...z, assignedUnits: (z.assignedUnits || []).filter((u) => u.unitLabel !== uLab) }
            : z
        );
      });
    };
  });

  canvas.querySelectorAll('[data-w3-del-zone]').forEach((btn) => {
    btn.onclick = () => {
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.siteCapacityZones = (st.siteCapacityZones || []).filter((z) => z.id !== btn.dataset.w3DelZone);
      });
    };
  });

  // Gear Tote Calibration & Restock Expiration Radar handlers
  onId('w3AddToteBtn', () => {
    const label = document.getElementById('w3ToteLabel')?.value.trim();
    if (!label) return;
    const inspectionKind = document.getElementById('w3ToteKind')?.value || 'SCALE_5OZ_CALIBRATION';
    const holderOrLocation = document.getElementById('w3ToteHolder')?.value.trim() || '';
    const expirationOrCalibrationDate = document.getElementById('w3ToteExpDate')?.value || '';
    openDrawers.add('dist-w3-totes');
    ensureSignedInAndSave((st) => {
      st.gearTotes = Array.isArray(st.gearTotes) ? st.gearTotes : [];
      st.gearTotes.push({
        id: `tote-${Date.now()}`,
        label,
        category: 'District Gear',
        status: 'STORED_READY',
        holderOrLocation,
        inspectionKind,
        lastInspectedDate: new Date().toISOString().slice(0, 10),
        expirationOrCalibrationDate,
        inspectionNotes: '',
      });
    });
    showBanner(`Added ${escapeHtml(label)} to Gear Tote Calibration Radar ✓`);
  });

  canvas.querySelectorAll('[data-w3-tote-exp]').forEach((inp) => {
    inp.onchange = () => {
      const toteId = inp.dataset.w3ToteExp;
      openDrawers.add('dist-w3-totes');
      ensureSignedInAndSave((st) => {
        st.gearTotes = (st.gearTotes || []).map((t) =>
          t.id === toteId ? { ...t, expirationOrCalibrationDate: inp.value } : t
        );
      });
    };
  });

  canvas.querySelectorAll('[data-w3-tote-plus12m]').forEach((btn) => {
    btn.onclick = () => {
      const toteId = btn.dataset.w3TotePlus12m;
      const now = new Date();
      const todayIso = now.toISOString().slice(0, 10);
      const nextYr = new Date(now.getFullYear() + 1, now.getMonth(), now.getDate()).toISOString().slice(0, 10);
      openDrawers.add('dist-w3-totes');
      ensureSignedInAndSave((st) => {
        st.gearTotes = (st.gearTotes || []).map((t) =>
          t.id === toteId ? { ...t, lastInspectedDate: todayIso, expirationOrCalibrationDate: nextYr } : t
        );
      });
      showBanner(`Stamped tote inspected today (next due ${nextYr}) ✓`);
    };
  });

  canvas.querySelectorAll('[data-w3-del-tote]').forEach((btn) => {
    btn.onclick = () => {
      openDrawers.add('dist-w3-totes');
      ensureSignedInAndSave((st) => {
        st.gearTotes = (st.gearTotes || []).filter((t) => t.id !== btn.dataset.w3DelTote);
      });
    };
  });

  // =========================================================================
  // WAVE 4 (v12.0.0) INTERACTIVE HANDLERS
  // (P2P .fahmesh Relay, Chief Judge Audit, Derby Pit Queue, Orienteering Grid,
  //  Supply Burn-Rate Auto-Restock & Weatherproof Station QR Placards)
  // =========================================================================
  const buildLocalMeshPacketForDrawer = (dId, actId = '') => {
    const name = document.getElementById(`w4MeshName_${dId}`)?.value.trim()
      || `${appState.profile?.name || 'Chad D. Geist'} • Web HQ`;
    const role = document.getElementById(`w4MeshRole_${dId}`)?.value || 'HQ_CHIEF_JUDGE';
    window.__w4MeshNodeName = name;
    window.__w4MeshRole = role;
    return V700.encodeWebMeshSyncPacket(appState, name, role, actId);
  };

  const applyIncomingMeshPacket = (rawPacket, dId = '') => {
    const res = V700.mergeWebMeshSyncPacket(appState, rawPacket);
    if (!res.ok) {
      showBanner(`⚠️ ${escapeHtml(res.summaryLine)}`, true);
      return;
    }
    if (dId) openDrawers.add(dId);
    if (res.acceptedCount > 0) {
      ensureSignedInAndSave((st) => {
        Object.assign(st, res.updatedState);
      });
    } else {
      render();
    }
    showBanner(`📡 ${escapeHtml(res.summaryLine)}`);
  };

  canvas.querySelectorAll('[data-w4-mesh-broadcast]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4MeshBroadcast;
      openDrawers.add(dId);
      const packet = buildLocalMeshPacketForDrawer(dId, btn.dataset.actId || '');
      if (window.__fahMeshChannel) {
        window.__fahMeshChannel.postMessage({ senderTabId: window.__fahMeshTabId, packet });
        showBanner('📡 Broadcasted .fahmesh packet across local Web HQ mesh channel ✓');
      } else {
        showBanner('BroadcastChannel unavailable in this browser — use Copy or Download .fahmesh.', true);
      }
    };
  });

  canvas.querySelectorAll('[data-w4-mesh-copy]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.dataset.w4MeshCopy;
      openDrawers.add(dId);
      const packet = buildLocalMeshPacketForDrawer(dId, btn.dataset.actId || '');
      try {
        await navigator.clipboard.writeText(packet);
        showBanner('📋 Copied .fahmesh offline peer packet to clipboard ✓');
      } catch {
        const box = document.getElementById(`w4MeshPaste_${dId}`);
        if (box) box.value = packet;
        showBanner('Placed .fahmesh packet in text box for manual copy.');
      }
    };
  });

  canvas.querySelectorAll('[data-w4-mesh-download]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4MeshDownload;
      openDrawers.add(dId);
      const packet = buildLocalMeshPacketForDrawer(dId, btn.dataset.actId || '');
      const blob = new Blob([packet], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `frontier-mesh-${new Date().toISOString().slice(0, 10)}.fahmesh`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      showBanner('💾 Downloaded .fahmesh peer packet ✓');
    };
  });

  canvas.querySelectorAll('[data-w4-mesh-merge]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4MeshMerge;
      const raw = document.getElementById(`w4MeshPaste_${dId}`)?.value.trim() || '';
      if (!raw) {
        showBanner('Paste a .fahmesh JSON packet first.', true);
        return;
      }
      applyIncomingMeshPacket(raw, dId);
    };
  });

  canvas.querySelectorAll('[data-w4-mesh-file]').forEach((inp) => {
    inp.onchange = async () => {
      const dId = inp.dataset.w4MeshFile;
      const file = inp.files?.[0];
      if (!file) return;
      const raw = await file.text();
      inp.value = '';
      applyIncomingMeshPacket(raw, dId);
    };
  });

  canvas.querySelectorAll('[data-w4-audit-scope]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.drawer;
      if (dId) {
        openDrawers.add(dId);
        window[`__w4AuditScope_${dId}`] = btn.dataset.w4AuditScope;
      }
      render();
    };
  });

  // Derby Pit-Repair Queue (Car # Only — Zero Youth PII)
  canvas.querySelectorAll('[data-w4-pit-pa]').forEach((btn) => {
    btn.onclick = () => {
      const ready = (appState.derbyPitQueue || []).filter((p) => p.status === 'READY_FOR_REWEIGH');
      const speech = ready.length
        ? `Attention Pinewood Derby Pit Table: Car ${ready.map((p) => `#${p.carNumber}`).join(', ')} ready for re-weigh at the official 5-ounce scale.`
        : 'Pinewood Derby Pit Table: zero cars waiting for re-weigh.';
      speakBrowserPa(speech);
      showBanner(`🔊 PA Pit Callout: "${escapeHtml(speech)}"`);
    };
  });

  canvas.querySelectorAll('[data-w4-pit-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4PitAdd;
      const actId = btn.dataset.actId || '';
      const carNumber = document.getElementById(`w4PitCar_${dId}`)?.value.trim().replace(/^#/, '') || '';
      if (!carNumber) return;
      const measuredWeightOz = Number(document.getElementById(`w4PitWt_${dId}`)?.value) || 5.05;
      const unitLabel = document.getElementById(`w4PitUnit_${dId}`)?.value.trim() || '';
      const defect = document.getElementById(`w4PitDefect_${dId}`)?.value || 'OVER_WEIGHT_5OZ';
      const pitNotes = document.getElementById(`w4PitNotes_${dId}`)?.value.trim() || '';
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        V700.upsertWebDerbyPitRepairItem(st, {
          activityId: actId,
          carNumber,
          unitLabel,
          measuredWeightOz,
          defectTags: [defect],
          status: 'IN_PIT_REPAIR',
          pitNotes,
        });
      });
      showBanner(`🔧 Sent Car #${escapeHtml(carNumber)} to Pit-Repair Queue ✓`);
    };
  });

  canvas.querySelectorAll('[data-w4-pit-status]').forEach((btn) => {
    btn.onclick = () => {
      const nextStatus = btn.dataset.w4PitStatus;
      const carNum = btn.dataset.car;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        const existing = (st.derbyPitQueue || []).find((p) => String(p.carNumber).toLowerCase() === String(carNum).toLowerCase());
        if (!existing) return;
        V700.upsertWebDerbyPitRepairItem(st, {
          ...existing,
          status: nextStatus,
          measuredWeightOz: nextStatus === 'PASSED_INSPECTION'
            ? Math.min(5.0, Number(existing.measuredWeightOz) || 5.0)
            : existing.measuredWeightOz,
        });
      });
      showBanner(`🏎️ Car #${escapeHtml(carNum)} → ${escapeHtml(nextStatus.replaceAll('_', ' '))} ✓`);
    };
  });

  canvas.querySelectorAll('[data-w4-pit-del]').forEach((btn) => {
    btn.onclick = () => {
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.derbyPitQueue = (st.derbyPitQueue || []).filter((p) => p.id !== btn.dataset.w4PitDel);
        if (st.derbyAndCheckIn) {
          st.derbyAndCheckIn.carsInPitRepair = st.derbyPitQueue.filter((p) => p.status !== 'PASSED_INSPECTION').length;
        }
      });
    };
  });

  // Timed Orienteering & Trail Course Staggered-Start Grid
  canvas.querySelectorAll('[data-w4-ort-stagger]').forEach((btn) => {
    btn.onclick = () => {
      const mins = Math.max(1, Number(btn.dataset.w4OrtStagger) || 3);
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.orienteeringConfig = {
          courseTitle: 'Frontier Compass & Trail Orienteering Course',
          totalCheckpoints: 6,
          bonusSecPerCheckpoint: 60,
          penaltySecPerMiss: 120,
          ...(st.orienteeringConfig || {}),
          staggerIntervalMinutes: mins,
        };
        st.orienteeringRuns = (st.orienteeringRuns || []).map((r, idx) => ({
          ...r,
          scheduledOffsetSec: ((Number(r.waveNumber) || (idx + 1)) - 1) * mins * 60,
        }));
      });
      showBanner(`🧭 Updated Orienteering wave stagger to ${mins} min ✓`);
    };
  });

  canvas.querySelectorAll('[data-w4-ort-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4OrtAdd;
      const actId = btn.dataset.actId || '';
      const unitLabel = document.getElementById(`w4OrtUnit_${dId}`)?.value.trim() || '';
      const patrolOrTeamName = document.getElementById(`w4OrtPatrol_${dId}`)?.value.trim() || '';
      if (!unitLabel && !patrolOrTeamName) return;
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        st.orienteeringRuns = Array.isArray(st.orienteeringRuns) ? st.orienteeringRuns : [];
        const staggerMin = Math.max(1, Number(st.orienteeringConfig?.staggerIntervalMinutes) || 3);
        const nextWave = st.orienteeringRuns.reduce((mx, r) => Math.max(mx, Number(r.waveNumber) || 0), 0) + 1;
        st.orienteeringRuns.push({
          id: `ort-${Date.now()}`,
          activityId: actId,
          waveNumber: nextWave,
          unitLabel: unitLabel || 'Frontier Unit',
          patrolOrTeamName: patrolOrTeamName || `Wave ${nextWave}`,
          scheduledOffsetSec: (nextWave - 1) * staggerMin * 60,
          startEpochMs: 0,
          finishEpochMs: 0,
          manualRawElapsedSec: 0,
          checkpointsPunched: 0,
          missedOrHintCount: 0,
          notes: '',
          updatedAtEpochMs: Date.now(),
        });
      });
      showBanner(`🧭 Staged ${escapeHtml(unitLabel || patrolOrTeamName)} on Orienteering Grid ✓`);
    };
  });

  canvas.querySelectorAll('[data-w4-ort-start]').forEach((btn) => {
    btn.onclick = () => {
      const runId = btn.dataset.w4OrtStart;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      const nowMs = Date.now();
      ensureSignedInAndSave((st) => {
        st.orienteeringRuns = (st.orienteeringRuns || []).map((r) =>
          r.id === runId ? { ...r, startEpochMs: nowMs, finishEpochMs: 0, updatedAtEpochMs: nowMs } : r
        );
      });
      showBanner('🚀 Launched Orienteering wave onto trail ✓');
    };
  });

  canvas.querySelectorAll('[data-w4-ort-finish]').forEach((btn) => {
    btn.onclick = () => {
      const runId = btn.dataset.w4OrtFinish;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      const nowMs = Date.now();
      ensureSignedInAndSave((st) => {
        st.orienteeringRuns = (st.orienteeringRuns || []).map((r) =>
          r.id === runId ? { ...r, finishEpochMs: Math.max(nowMs, (Number(r.startEpochMs) || nowMs) + 1000), updatedAtEpochMs: nowMs } : r
        );
      });
      showBanner('🏁 Stamped Orienteering finish time ✓');
    };
  });

  canvas.querySelectorAll('[data-w4-ort-punch]').forEach((btn) => {
    btn.onclick = () => {
      const runId = btn.dataset.w4OrtPunch;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        const maxCp = Math.max(1, Number(st.orienteeringConfig?.totalCheckpoints) || 12);
        st.orienteeringRuns = (st.orienteeringRuns || []).map((r) =>
          r.id === runId
            ? { ...r, checkpointsPunched: ((Number(r.checkpointsPunched) || 0) + 1) % (maxCp + 1), updatedAtEpochMs: Date.now() }
            : r
        );
      });
    };
  });

  canvas.querySelectorAll('[data-w4-ort-miss]').forEach((btn) => {
    btn.onclick = () => {
      const runId = btn.dataset.w4OrtMiss;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.orienteeringRuns = (st.orienteeringRuns || []).map((r) =>
          r.id === runId
            ? { ...r, missedOrHintCount: ((Number(r.missedOrHintCount) || 0) + 1) % 10, updatedAtEpochMs: Date.now() }
            : r
        );
      });
    };
  });

  canvas.querySelectorAll('[data-w4-ort-del]').forEach((btn) => {
    btn.onclick = () => {
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.orienteeringRuns = (st.orienteeringRuns || []).filter((r) => r.id !== btn.dataset.w4OrtDel);
      });
    };
  });

  // Event Consumables & Supply Burn-Rate Log + Batch Station QR Placards
  canvas.querySelectorAll('[data-w4-burn-push]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4BurnPush;
      openDrawers.add(dId);
      let count = 0;
      ensureSignedInAndSave((st) => {
        count = V700.pushWebBurnRateRestockToProcurement(st, 10);
      });
      showBanner(`🛒 Pushed ${count} restock item(s) (+10% safety buffer) to Victoria Krott (ext. 1210) Procurement Vault ✓`);
    };
  });

  canvas.querySelectorAll('[data-w4-burn-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4BurnAdd;
      const actId = btn.dataset.actId || '';
      const itemName = document.getElementById(`w4BurnName_${dId}`)?.value.trim() || '';
      if (!itemName) return;
      const category = document.getElementById(`w4BurnCat_${dId}`)?.value || 'FIRST_AID_MOULAGE';
      const qtyPacked = Math.max(0, Number(document.getElementById(`w4BurnPack_${dId}`)?.value) || 0);
      const qtyRemaining = Math.min(qtyPacked, Math.max(0, Number(document.getElementById(`w4BurnRem_${dId}`)?.value) || 0));
      const unitCost = Math.max(0, Number(document.getElementById(`w4BurnCost_${dId}`)?.value) || 0);
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        st.supplyBurnLog = Array.isArray(st.supplyBurnLog) ? st.supplyBurnLog : [];
        st.supplyBurnLog.push({
          id: `burn-${Date.now()}`,
          activityId: actId,
          itemName,
          category,
          unitOfMeasure: 'ea',
          qtyPacked,
          qtyRemaining,
          unitCost,
          notes: '',
        });
      });
      showBanner(`📦 Logged ${escapeHtml(itemName)} burn rate (${Math.max(0, qtyPacked - qtyRemaining)}/${qtyPacked} used) ✓`);
    };
  });

  canvas.querySelectorAll('[data-w4-burn-delta]').forEach((btn) => {
    btn.onclick = () => {
      const delta = Number(btn.dataset.w4BurnDelta) || 0;
      const itemId = btn.dataset.id;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.supplyBurnLog = (st.supplyBurnLog || []).map((b) => {
          if (b.id !== itemId) return b;
          const packed = Math.max(0, Number(b.qtyPacked) || 0);
          const rem = Math.min(packed, Math.max(0, (Number(b.qtyRemaining) || 0) + delta));
          return { ...b, qtyRemaining: rem };
        });
      });
    };
  });

  canvas.querySelectorAll('[data-w4-burn-del]').forEach((btn) => {
    btn.onclick = () => {
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.supplyBurnLog = (st.supplyBurnLog || []).filter((b) => b.id !== btn.dataset.w4BurnDel);
      });
    };
  });

  canvas.querySelectorAll('[data-w4-pl-mode]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.drawer;
      if (dId) {
        openDrawers.add(dId);
        window[`__w4PlacardMode_${dId}`] = btn.dataset.w4PlMode;
      }
      render();
    };
  });

  canvas.querySelectorAll('[data-w4-print-placards]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.w4PrintPlacards;
      const actId = btn.dataset.actId || '';
      openDrawers.add(dId);
      const act = (appState.activities || []).find((a) => a.id === actId) || null;
      const mode = window[`__w4PlacardMode_${dId}`] || 'ROTATIONS';
      const html = V700.buildWebStationPlacardPrintHtml(appState, act, mode, window.location.origin);
      const win = window.open('', '_blank');
      if (win) {
        win.document.open();
        win.document.write(html);
        win.document.close();
        win.focus();
        setTimeout(() => win.print(), 240);
      } else {
        showBanner('Allow popups to print the multi-page Weatherproof Station Placards & QR Pack.', true);
      }
    };
  });

  // =========================================================================
  // v13.0.0: 2-Page Leader Guides, Advancement Tie-Ins, Co-Lead Share Portal,
  // Unit Outreach Radar, Webelos/AOL Crossover Bridge, Google Slides Deck &
  // Post-Event Volunteer Thank-You Batch Dispatcher
  // =========================================================================
  canvas.querySelectorAll('[data-v13-guide-act]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahV13GuideAct_${sel.dataset.v13GuideAct}`] = sel.value;
      if (sel.dataset.drawer) openDrawers.add(sel.dataset.drawer);
      render();
    };
  });

  canvas.querySelectorAll('[data-v13-packing-act]').forEach((ta) => {
    ta.onchange = () => {
      const actId = ta.dataset.v13PackingAct;
      if (ta.dataset.drawer) openDrawers.add(ta.dataset.drawer);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (act) act.packingListNotes = ta.value;
      });
    };
  });

  canvas.querySelectorAll('[data-v13-logistics-act]').forEach((ta) => {
    ta.onchange = () => {
      const actId = ta.dataset.v13LogisticsAct;
      if (ta.dataset.drawer) openDrawers.add(ta.dataset.drawer);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (act) act.checkInLogisticsNotes = ta.value;
      });
    };
  });

  canvas.querySelectorAll('[data-v13-print-guide]').forEach((btn) => {
    btn.onclick = () => {
      const actId = btn.dataset.v13PrintGuide;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      const act = (appState.activities || []).find((a) => a.id === actId) || null;
      const html = V700.buildWebLeaderGuidePrintHtml(appState, act, window.location.origin);
      const win = window.open('', '_blank', 'width=900,height=980');
      if (win) {
        win.document.open();
        win.document.write(html);
        win.document.close();
        win.focus();
        setTimeout(() => win.print(), 240);
      } else {
        showBanner('Allow popups to print or save the 2-Page Unit Leader & Parent Event Guide PDF.', true);
      }
    };
  });

  canvas.querySelectorAll('[data-v13-adv-act]').forEach((sel) => {
    sel.onchange = () => {
      window[`__fahV13AdvAct_${sel.dataset.v13AdvAct}`] = sel.value;
      if (sel.dataset.drawer) openDrawers.add(sel.dataset.drawer);
      render();
    };
  });

  canvas.querySelectorAll('[data-v13-toggle-adv]').forEach((btn) => {
    btn.onclick = () => {
      const tag = btn.dataset.v13ToggleAdv;
      const actId = btn.dataset.actId;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (!act) return;
        const set = new Set(Array.isArray(act.advancementTags) ? act.advancementTags : []);
        if (set.has(tag)) set.delete(tag);
        else set.add(tag);
        act.advancementTags = Array.from(set);
      });
    };
  });

  canvas.querySelectorAll('[data-v13-add-adv]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.v13AddAdv;
      const actId = btn.dataset.actId;
      const raw = document.getElementById(`v13CustomAdv_${dId}`)?.value.trim();
      if (!raw) return;
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (!act) return;
        const list = Array.isArray(act.advancementTags) ? act.advancementTags : [];
        if (!list.includes(raw)) act.advancementTags = [...list, raw.slice(0, 120)];
      });
    };
  });

  canvas.querySelectorAll('[data-v13-copy-adv]').forEach((btn) => {
    btn.onclick = async () => {
      const txt = V700.buildWebAdvancementBrief(appState, btn.dataset.v13CopyAdv || null);
      await navigator.clipboard.writeText(txt).catch(() => {});
      showBanner('Copied Advancement & Merit Badge Tie-In Brief for Dudley Edward Snyder ✓');
    };
  });

  canvas.querySelectorAll('[data-v13-add-bridge]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.v13AddBridge;
      const packRaw = document.getElementById(`v13BrPack_${dId}`)?.value.trim();
      const troopRaw = document.getElementById(`v13BrTroop_${dId}`)?.value.trim();
      if (!packRaw || !troopRaw) return;
      const packLabel = /^pack\b/i.test(packRaw) ? packRaw : `Pack ${packRaw}`;
      const hostTroopLabel = /^troop\b/i.test(troopRaw) ? troopRaw : `Troop ${troopRaw}`;
      const activityId = document.getElementById(`v13BrAct_${dId}`)?.value || '';
      const denCount = Math.min(20, Math.max(1, Number(document.getElementById(`v13BrDens_${dId}`)?.value) || 1));
      const estimatedWebelosYouth = Math.min(200, Math.max(0, Number(document.getElementById(`v13BrYouth_${dId}`)?.value) || 0));
      const estimatedAdults = Math.min(100, Math.max(0, Number(document.getElementById(`v13BrAdults_${dId}`)?.value) || 0));
      const campingNotes = (document.getElementById(`v13BrNotes_${dId}`)?.value || '').trim().slice(0, 200);
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        st.crossoverBridges = Array.isArray(st.crossoverBridges) ? st.crossoverBridges : [];
        st.crossoverBridges.unshift({
          id: `xbr-${Date.now()}`,
          activityId,
          packLabel,
          hostTroopLabel,
          denCount,
          estimatedWebelosYouth,
          estimatedAdults,
          campingNotes,
          status: 'PAIRED',
        });
      });
      showBanner(`Paired ${packLabel} ↔ ${hostTroopLabel} (${denCount} Den(s), ${estimatedWebelosYouth} Webelos/AOL) ✓`);
    };
  });

  canvas.querySelectorAll('[data-v13-cycle-bridge]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v13CycleBridge;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      const order = ['PAIRED', 'INVITED', 'CONFIRMED', 'ATTENDED'];
      ensureSignedInAndSave((st) => {
        st.crossoverBridges = (st.crossoverBridges || []).map((b) =>
          b.id === id ? { ...b, status: order[(order.indexOf(b.status || 'PAIRED') + 1) % order.length] } : b
        );
      });
    };
  });

  canvas.querySelectorAll('[data-v13-del-bridge]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v13DelBridge;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        st.crossoverBridges = (st.crossoverBridges || []).filter((b) => b.id !== id);
      });
    };
  });

  canvas.querySelectorAll('[data-v13-copy-bridge]').forEach((btn) => {
    btn.onclick = async () => {
      const txt = V700.buildWebCrossoverBridgeBrief(appState);
      await navigator.clipboard.writeText(txt).catch(() => {});
      showBanner('Copied Webelos / AOL Crossover Camporee Brief ✓');
    };
  });

  onId('v13PublishCoLeadBtn', async () => {
    if (!auth) return;
    if (!auth.currentUser) {
      try { await signInWithPopup(auth, new GoogleAuthProvider()); } catch { showBanner('Sign in with Google first to publish a Scoped Co-Lead Share Link.', true); return; }
    }
    const user = auth.currentUser;
    if (!user) return;
    const focusedActivityId = document.getElementById('v13CoLeadActSel')?.value || yrActs[0]?.id || (appState.activities || [])[0]?.id || '';
    const coLeadRoleLabel = (document.getElementById('v13CoLeadRoleInp')?.value.trim() || 'Event Co-Lead').slice(0, 120);
    const existingCode = String(appState.coLeadBoard?.boardCode || '').trim().toUpperCase();
    const code = /^[A-Z0-9]{8,16}$/.test(existingCode) ? existingCode : V700.generateCoLeadBoardCode();
    openDrawers.add('dist-v13-colead');
    try {
      const coDoc = buildPublicCoLeadBoardFirestoreDoc(user.uid, appState, code, focusedActivityId, coLeadRoleLabel, true);
      await setDoc(doc(db, 'publicCoLeadBoards', code), coDoc);
      await ensureSignedInAndSave((st) => {
        st.coLeadBoard = {
          ...(st.coLeadBoard || {}),
          boardCode: code,
          focusedActivityId,
          coLeadRoleLabel,
          isOpen: true,
          lastSyncedIso: new Date().toISOString(),
          pendingUpdates: Array.isArray(st.coLeadBoard?.pendingUpdates) ? st.coLeadBoard.pendingUpdates : [],
        };
      });
      showBanner(`Published Scoped Co-Lead Share Link (${code}) ✓`);
    } catch (err) {
      handleFirestoreError(err, 'write', `publicCoLeadBoards/${code}`);
    }
  });

  onId('v13CopyCoLeadBtn', async () => {
    const code = appState.coLeadBoard?.boardCode;
    if (!code) return;
    await navigator.clipboard.writeText(`${baseOrigin}/?coLeadBoard=${encodeURIComponent(code)}`).catch(() => {});
    const b = document.getElementById('v13CopyCoLeadBtn');
    if (b) b.textContent = 'Copied Link ✓';
  });

  onId('v13CloseCoLeadBtn', async () => {
    const cl = appState.coLeadBoard || {};
    if (!currentUser || !cl.boardCode) return;
    openDrawers.add('dist-v13-colead');
    try {
      const closedDoc = buildPublicCoLeadBoardFirestoreDoc(currentUser.uid, appState, cl.boardCode, cl.focusedActivityId, cl.coLeadRoleLabel, false);
      await setDoc(doc(db, 'publicCoLeadBoards', cl.boardCode), closedDoc);
      await ensureSignedInAndSave((st) => {
        if (st.coLeadBoard) st.coLeadBoard.isOpen = false;
      });
    } catch (err) {
      handleFirestoreError(err, 'write', `publicCoLeadBoards/${cl.boardCode}`);
    }
  });

  canvas.querySelectorAll('[data-v13-approve-cl]').forEach((btn) => {
    btn.onclick = () => {
      const pid = btn.dataset.v13ApproveCl;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        V700.applyWebCoLeadProposal(st, pid);
      });
      showBanner('Approved & applied Co-Lead proposal onto event plan ✓');
    };
  });

  canvas.querySelectorAll('[data-v13-dismiss-cl]').forEach((btn) => {
    btn.onclick = () => {
      const pid = btn.dataset.v13DismissCl;
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      ensureSignedInAndSave((st) => {
        V700.dismissWebCoLeadProposal(st, pid);
      });
    };
  });

  canvas.querySelectorAll('[data-v13-touch-unit]').forEach((btn) => {
    btn.onclick = () => {
      const unitLabel = btn.dataset.v13TouchUnit;
      const outcome = btn.dataset.outcome || 'CHECKED_IN_RT';
      if (btn.dataset.drawer) openDrawers.add(btn.dataset.drawer);
      const todayStr = new Date().toISOString().slice(0, 10);
      ensureSignedInAndSave((st) => {
        st.unitOutreachLogs = Array.isArray(st.unitOutreachLogs) ? st.unitOutreachLogs : [];
        st.unitOutreachLogs.unshift({
          id: `out-${Date.now()}`,
          unitLabel,
          touchChannel: outcome === 'CHECKED_IN_RT' ? 'ROUNDTABLE' : 'DIRECT_OUTREACH',
          outcome,
          loggedDate: todayStr,
          notes: '',
        });
      });
      showBanner(`Logged ${unitLabel} touchpoint (${todayStr}) ✓`);
    };
  });

  onId('v13CopyOutreachBtn', async () => {
    const txt = V700.buildWebCommissionerOutreachBrief(appState);
    await navigator.clipboard.writeText(txt).catch(() => {});
    showBanner('Copied Roundtable & 30-Day Unit Outreach Brief for Andrew Rimby ✓');
  });

  onId('v13PrintSlideDeckBtn', () => {
    openDrawers.add('dist-v13-slides');
    const html = V700.buildWebSlideDeckPrintHtml(appState, rt, window.location.origin);
    const win = window.open('', '_blank', 'width=1120,height=720');
    if (win) {
      win.document.open();
      win.document.write(html);
      win.document.close();
      win.focus();
      setTimeout(() => win.print(), 240);
    } else {
      showBanner('Allow popups to print or save the 16:9 Widescreen Roundtable Slide Deck PDF.', true);
    }
  });

  onId('v13CreateGoogleSlidesBtn', () => {
    openDrawers.add('dist-v13-slides');
    const slideSpecs = V700.buildWebWidescreenSlideSpecs(appState, rt);
    const deckTitle = `Frontier District Activities Roundtable & Committee Update (${yr})`;
    openWorkspaceConfirm({
      title: '📽️ Confirm Google Slides Presentation Creation',
      summary: `Action: Create a new 16:9 Google Slides presentation in your Google Drive.\nTarget Presentation: "${deckTitle}"\nAffected Items: ${slideSpecs.length} widescreen slides (Schedule, Advancement Value, Commissioner Outreach & Crossover, Support Team QR Portals).`,
      confirmLabel: `Confirm & Create ${slideSpecs.length}-Slide Deck`,
      onConfirm: async () => {
        const noticeEl = document.getElementById('slidesResultNotice');
        if (noticeEl) {
          noticeEl.style.display = 'flex';
          noticeEl.textContent = 'Authorizing with Google Identity Services & building 4-slide Google Slides presentation...';
        }
        try {
          const deckUrl = await V700.createRoundtableGoogleSlidesDeck(
            mapsServerConfig?.googleClientId || '',
            deckTitle,
            slideSpecs
          );
          window.__fahLastSlidesUrl = deckUrl;
          if (noticeEl) {
            noticeEl.innerHTML = `<span><strong>4-Slide Roundtable Deck Created in Google Slides ✓</strong></span><a class="btn-link primary" href="${escapeHtml(deckUrl)}" target="_blank" rel="noopener noreferrer">Open Google Slides</a>`;
          }
        } catch (err) {
          const msg = String(err?.message || err);
          if (noticeEl) {
            noticeEl.style.display = 'flex';
            if (msg.includes('GOOGLE_CLIENT_ID_MISSING')) {
              const plainDeck = slideSpecs.map((s) => `SLIDE ${s.slideNumber}: ${s.title}\n${s.bullets.map((b) => `• ${b}`).join('\n')}`).join('\n\n');
              await navigator.clipboard.writeText(plainDeck).catch(() => {});
              noticeEl.innerHTML = `<span><strong>Slide outline copied!</strong> Direct Google Slides API creation requires an OAuth Web Client ID (<code>GOOGLE_CLIENT_ID</code>); click <strong>Print / Save 16:9 Widescreen PDF</strong> right now or paste into a fresh deck:</span><a class="btn-link primary" href="https://slides.new" target="_blank" rel="noopener noreferrer">Open slides.new</a>`;
            } else {
              noticeEl.textContent = `Google Slides API notice: ${msg}`;
            }
          }
        }
      },
    });
  });

  canvas.querySelectorAll('[data-v13-thanks-act]').forEach((sel) => {
    sel.onchange = () => {
      const dId = sel.dataset.v13ThanksAct;
      window[`__fahV13ThanksAct_${dId}`] = sel.value;
      openDrawers.add(dId);
      render();
    };
  });

  canvas.querySelectorAll('[data-v13-copy-all-thanks]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.dataset.v13CopyAllThanks;
      const chosenId = window[`__fahV13ThanksAct_${dId}`] || '';
      const act = (appState.activities || []).find((a) => a.id === chosenId) || null;
      const drafts = V700.buildWebVolunteerThankYouDrafts(appState, act);
      const joined = drafts.map((d) => `TO: ${d.volunteerName}${d.email ? ` <${d.email}>` : ''}\nSUBJECT: ${d.subject}\n\n${d.body}`).join('\n\n────────────────────────────────────────\n\n');
      await navigator.clipboard.writeText(joined).catch(() => {});
      showBanner(`Copied ${drafts.length} personalized volunteer thank-you letter(s) ✓`);
    };
  });

  // =========================================================================
  // v14.0.0 — PATCH QUOTES, SPONSORSHIPS, MASTER FISCAL ROLLUP, VEHICLE LOAD-PLAN,
  // CARRYOVER CREDITS & VOLUNTEER MILEAGE / RECEIPT REIMBURSEMENT VOUCHERS
  // =========================================================================
  const openV14PrintWindow = (html, fallbackBanner = 'Allow popups to print or save the 1-Page PDF.') => {
    const win = window.open('', '_blank', 'width=980,height=780');
    if (win) {
      win.document.open();
      win.document.write(html);
      win.document.close();
      win.focus();
      setTimeout(() => win.print(), 220);
    } else {
      showBanner(fallbackBanner, true);
    }
  };

  onId('v14AddPatchQuoteBtn', async () => {
    const itemTitle = document.getElementById('v14PqTitle')?.value.trim() || '';
    const vendorName = document.getElementById('v14PqVendor')?.value.trim() || '';
    if (!itemTitle) {
      showBanner('Enter a Patch or Trophy item title first.', true);
      return;
    }
    const activityId = document.getElementById('v14PqAct')?.value || '';
    const specSummary = document.getElementById('v14PqSpec')?.value.trim() || '3" 100% embroidered, merrowed border, plastic backing';
    const setupAndShippingFee = Math.max(0, Number(document.getElementById('v14PqSetup')?.value) || 0);
    const priceAt50 = Math.max(0, Number(document.getElementById('v14Pq50')?.value) || 0);
    const priceAt100 = Math.max(0, Number(document.getElementById('v14Pq100')?.value) || 0);
    const priceAt150 = Math.max(0, Number(document.getElementById('v14Pq150')?.value) || 0);
    const priceAt250 = Math.max(0, Number(document.getElementById('v14Pq250')?.value) || 0);
    const selectedTierQty = Number(document.getElementById('v14PqSelTier')?.value) || 100;
    const proofFile = document.getElementById('v14PqProofFile')?.files?.[0] || null;
    const artworkThumbDataUrl = proofFile ? await V700.compressImageFileToPatchThumbDataUrl(proofFile, 96) : '';

    openDrawers.clear();
    openDrawers.add('hmc-patch-quotes');
    ensureSignedInAndSave((st) => {
      st.patchQuoteSheets = Array.isArray(st.patchQuoteSheets) ? st.patchQuoteSheets : [];
      st.patchQuoteSheets.unshift({
        id: `pq-${Date.now()}`,
        activityId,
        itemTitle,
        vendorName: vendorName || 'Scout Shop Vendor',
        specSummary,
        artworkThumbDataUrl,
        priceAt50,
        priceAt100,
        priceAt150,
        priceAt250,
        setupAndShippingFee,
        selectedTierQty,
        artworkApprovedDate: '',
        status: 'COMPARING',
        linkedProcurementId: '',
      });
    });
    showBanner(`Saved vendor tier-quote for ${itemTitle} ✓`);
  });

  canvas.querySelectorAll('[data-v14-pq-tier]').forEach((btn) => {
    btn.onclick = () => {
      const qty = Number(btn.dataset.v14PqTier) || 100;
      const qid = btn.dataset.id;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        const q = (st.patchQuoteSheets || []).find((x) => x.id === qid);
        if (q) q.selectedTierQty = qty;
      });
    };
  });

  canvas.querySelectorAll('[data-v14-push-pq]').forEach((btn) => {
    btn.onclick = () => {
      const qid = btn.dataset.v14PushPq;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      let pushed = null;
      ensureSignedInAndSave((st) => {
        pushed = V700.pushWebQuoteToProcurement(st, qid);
      });
      if (pushed) {
        showBanner(`Pushed ${pushed.neededQuantity} pcs @ $${pushed.unitCost.toFixed(2)}/ea to Scout Shop Procurement (Victoria ext. 1210) ✓`);
      }
    };
  });

  canvas.querySelectorAll('[data-v14-print-pq]').forEach((btn) => {
    btn.onclick = () => {
      const qid = btn.dataset.v14PrintPq;
      const quote = (appState.patchQuoteSheets || []).find((x) => x.id === qid);
      if (!quote) return;
      openDrawers.clear();
      openDrawers.add('hmc-patch-quotes');
      openV14PrintWindow(
        V700.buildWebPatchQuoteSpecPrintHtml(appState, quote),
        'Allow popups to print or save the 1-Page Patch & Trophy Spec Sheet PDF.'
      );
    };
  });

  canvas.querySelectorAll('[data-v14-del-pq]').forEach((btn) => {
    btn.onclick = () => {
      const qid = btn.dataset.v14DelPq;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        st.patchQuoteSheets = (st.patchQuoteSheets || []).filter((x) => x.id !== qid);
      });
    };
  });

  onId('v14AddInKindBtn', () => {
    const donorOrBusinessName = document.getElementById('v14InkDonor')?.value.trim() || '';
    const itemDescription = document.getElementById('v14InkDesc')?.value.trim() || '';
    if (!donorOrBusinessName || !itemDescription) {
      showBanner('Enter the Community Donor name and Donated Goods / Waiver details first.', true);
      return;
    }
    const contributionCategory = document.getElementById('v14InkCat')?.value || 'FOOD_HOSPITALITY';
    const activityId = document.getElementById('v14InkAct')?.value || '';
    const estimatedValueUsd = Math.max(0, Number(document.getElementById('v14InkVal')?.value) || 0);
    const contactName = document.getElementById('v14InkContact')?.value.trim() || '';
    const contactEmail = document.getElementById('v14InkEmail')?.value.trim() || '';

    openDrawers.clear();
    openDrawers.add('hmc-sponsorships');
    ensureSignedInAndSave((st) => {
      st.inKindSponsorships = Array.isArray(st.inKindSponsorships) ? st.inKindSponsorships : [];
      st.inKindSponsorships.unshift({
        id: `ink-${Date.now()}`,
        activityId,
        donorOrBusinessName,
        contactName,
        contactEmail,
        contributionCategory,
        itemDescription,
        estimatedValueUsd,
        status: 'RECEIVED',
        receivedDate: new Date().toISOString().slice(0, 10),
        notes: '',
      });
    });
    showBanner(`Logged in-kind sponsorship from ${donorOrBusinessName} ✓`);
  });

  canvas.querySelectorAll('[data-v14-cycle-ink]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14CycleInk;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      const order = ['PLEDGED', 'RECEIVED', 'THANKED'];
      ensureSignedInAndSave((st) => {
        const row = (st.inKindSponsorships || []).find((x) => x.id === id);
        if (row) {
          const idx = order.indexOf(row.status || 'RECEIVED');
          row.status = order[(idx + 1) % order.length];
        }
      });
    };
  });

  canvas.querySelectorAll('[data-v14-print-ink]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14PrintInk;
      let target = (appState.inKindSponsorships || []).find((x) => x.id === id);
      if (!target) return;
      openDrawers.clear();
      openDrawers.add('hmc-sponsorships');
      ensureSignedInAndSave((st) => {
        const row = (st.inKindSponsorships || []).find((x) => x.id === id);
        if (row) {
          row.status = 'THANKED';
          target = row;
        }
      });
      openV14PrintWindow(
        V700.buildWebDonorThankYouPrintHtml(appState, target),
        'Allow popups to print or save the 1-Page Donor Thank-You Letter PDF.'
      );
    };
  });

  canvas.querySelectorAll('[data-v14-del-ink]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14DelInk;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        st.inKindSponsorships = (st.inKindSponsorships || []).filter((x) => x.id !== id);
      });
    };
  });

  onId('v14PrintFiscalRollupBtn', () => {
    openDrawers.clear();
    openDrawers.add('hmc-fiscal-rollup');
    openV14PrintWindow(
      V700.buildWebAnnualFiscalRollupPrintHtml(appState, yr),
      'Allow popups to print or save the 1-Page Annual Master Fiscal Rollup PDF.'
    );
  });

  onId('v14CopyFiscalRollupBtn', async () => {
    const rep = V700.computeWebAnnualFiscalRollup(appState, yr);
    const txt = V700.buildWebAnnualFiscalRollupBrief(appState, rep);
    await navigator.clipboard.writeText(txt).catch(() => {});
    showBanner(`Copied ${yr} Master Activities Fiscal Rollup brief for Linda Preston (ext. 1212) ✓`);
  });

  onId('v14SyncTotesLoadBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-load-plan');
    let added = 0;
    ensureSignedInAndSave((st) => {
      added = V700.syncWebTotesToLoadManifest(st);
    });
    showBanner(added > 0 ? `Synced ${added} gear tote(s) into Vehicle & Track-Trailer Load-Plan ✓` : 'All gear totes are already on your Vehicle Load-Plan ✓');
  });

  onId('v14PrintLoadManifestBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-load-plan');
    openV14PrintWindow(
      V700.buildWebVehicleLoadManifestPrintHtml(appState),
      'Allow popups to print or save the 1-Page Vehicle & Track-Trailer Load-Plan Manifest PDF.'
    );
  });

  onId('v14ResetLoadStagesBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-load-plan');
    ensureSignedInAndSave((st) => {
      (st.vehicleLoadManifest || []).forEach((m) => {
        m.loadStage = 'STAGED';
      });
    });
    showBanner('Reset all Vehicle Load-Plan items to Staged to Load ✓');
  });

  onId('v14AddLoadItemBtn', () => {
    const itemName = document.getElementById('v14LoadName')?.value.trim() || '';
    if (!itemName) {
      showBanner('Enter a Gear or Track Section name first.', true);
      return;
    }
    const vehicleZone = document.getElementById('v14LoadZone')?.value || 'TRACK_TRAILER';
    const assignedDriver = document.getElementById('v14LoadDriver')?.value.trim() || '';
    const weightOrNotes = document.getElementById('v14LoadNotes')?.value.trim() || '';
    const stamp = new Date().toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' });

    openDrawers.clear();
    openDrawers.add('dist-load-plan');
    ensureSignedInAndSave((st) => {
      st.vehicleLoadManifest = Array.isArray(st.vehicleLoadManifest) ? st.vehicleLoadManifest : [];
      st.vehicleLoadManifest.unshift({
        id: `load-${Date.now()}`,
        activityId: '',
        toteId: '',
        itemName,
        vehicleZone,
        loadStage: 'STAGED',
        assignedDriver,
        weightOrNotes,
        updatedAtLabel: stamp,
      });
    });
    showBanner(`Added ${itemName} to ${V700.labelWebVehicleZone(vehicleZone, true)} Load-Plan ✓`);
  });

  canvas.querySelectorAll('[data-v14-step-load]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14StepLoad;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        V700.advanceWebLoadManifestStage(st, id);
      });
    };
  });

  canvas.querySelectorAll('[data-v14-del-load]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14DelLoad;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        st.vehicleLoadManifest = (st.vehicleLoadManifest || []).filter((x) => x.id !== id);
      });
    };
  });

  canvas.querySelectorAll('[data-v14-add-carry]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.dataset.v14AddCarry;
      const itemTitle = canvas.querySelector(`[data-v14-co-title="${dId}"]`)?.value.trim() || '';
      const quantityLeftover = Math.max(0, Math.round(Number(canvas.querySelector(`[data-v14-co-qty="${dId}"]`)?.value) || 0));
      if (!itemTitle || quantityLeftover <= 0) {
        showBanner('Enter the surplus item name and leftover quantity first.', true);
        return;
      }
      const category = canvas.querySelector(`[data-v14-co-cat="${dId}"]`)?.value || 'PATCHES';
      const unitCostPaid = Math.max(0, Number(canvas.querySelector(`[data-v14-co-cost="${dId}"]`)?.value) || 0);
      const sourceActivityId = canvas.querySelector(`[data-v14-co-act="${dId}"]`)?.value || '';
      const disposition = canvas.querySelector(`[data-v14-co-disp="${dId}"]`)?.value || 'CARRYOVER_NEXT_YEAR';
      const storageToteLabel = canvas.querySelector(`[data-v14-co-tote="${dId}"]`)?.value.trim() || '';

      openDrawers.clear();
      openDrawers.add(dId);
      ensureSignedInAndSave((st) => {
        st.carryoverCredits = Array.isArray(st.carryoverCredits) ? st.carryoverCredits : [];
        st.carryoverCredits.unshift({
          id: `carry-${Date.now()}`,
          sourceActivityId,
          cycleYear: yr,
          itemTitle,
          category,
          quantityLeftover,
          unitCostPaid,
          disposition,
          storageToteLabel,
          appliedToProcurementId: '',
        });
      });
      showBanner(`Logged ${quantityLeftover} leftover ${itemTitle} carryover credit ✓`);
    };
  });

  canvas.querySelectorAll('[data-v14-apply-carry]').forEach((btn) => {
    btn.onclick = () => {
      const creditId = btn.dataset.v14ApplyCarry;
      const procId = btn.dataset.procId;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      let ok = false;
      ensureSignedInAndSave((st) => {
        ok = V700.applyWebCarryoverToProcurement(st, creditId, procId);
      });
      if (ok) showBanner('Applied leftover carryover quantity to Scout Shop Procurement item ✓');
    };
  });

  canvas.querySelectorAll('[data-v14-del-carry]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14DelCarry;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        st.carryoverCredits = (st.carryoverCredits || []).filter((x) => x.id !== id);
      });
    };
  });

  onId('v14AddMileageBtn', () => {
    const volunteerName = document.getElementById('v14MiVol')?.value.trim() || appState.profile?.name || 'Chad D. Geist';
    const date = document.getElementById('v14MiDate')?.value || new Date().toISOString().slice(0, 10);
    const originToDestination = document.getElementById('v14MiRoute')?.value.trim() || '';
    const purpose = document.getElementById('v14MiPurpose')?.value.trim() || 'District Activities Support';
    const miles = Math.max(0, Number(document.getElementById('v14MiMiles')?.value) || 0);
    const ratePerMile = Math.max(0, Number(document.getElementById('v14MiRate')?.value ?? 0.25) || 0);
    if (!originToDestination || miles <= 0) {
      showBanner('Enter Origin → Destination and trip Miles first.', true);
      return;
    }
    window.__fahV14Claimant = volunteerName;
    openDrawers.clear();
    openDrawers.add('hmc-reimbursement');
    ensureSignedInAndSave((st) => {
      st.mileageLogs = Array.isArray(st.mileageLogs) ? st.mileageLogs : [];
      st.mileageLogs.unshift({
        id: `mi-${Date.now()}`,
        activityId: '',
        date,
        volunteerName,
        originToDestination,
        purpose,
        miles,
        ratePerMile,
        reimbursed: false,
      });
    });
    showBanner(`Logged ${miles.toFixed(1)} mi trip for ${volunteerName} ✓`);
  });

  canvas.querySelectorAll('[data-v14-toggle-mi]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14ToggleMi;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        const m = (st.mileageLogs || []).find((x) => x.id === id);
        if (m) m.reimbursed = !m.reimbursed;
      });
    };
  });

  canvas.querySelectorAll('[data-v14-del-mi]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.dataset.v14DelMi;
      if (btn.dataset.drawer) {
        openDrawers.clear();
        openDrawers.add(btn.dataset.drawer);
      }
      ensureSignedInAndSave((st) => {
        st.mileageLogs = (st.mileageLogs || []).filter((x) => x.id !== id);
      });
    };
  });

  onId('v14PrintVoucherBtn', () => {
    openDrawers.clear();
    openDrawers.add('hmc-reimbursement');
    const claimant = document.getElementById('v14MiVol')?.value.trim() || window.__fahV14Claimant || appState.profile?.name || 'Chad D. Geist';
    window.__fahV14Claimant = claimant;
    const openMileage = (appState.mileageLogs || []).filter((m) => !m.reimbursed);
    const openReceipts = (appState.expenseLedger || []).filter((e) => !e.reimbursed);
    openV14PrintWindow(
      V700.buildWebReimbursementVoucherPrintHtml(appState, claimant, openMileage, openReceipts),
      'Allow popups to print or save the 1-Page Reimbursement Voucher PDF.'
    );
  });

  onId('v14MarkAllReimbursedBtn', () => {
    openDrawers.clear();
    openDrawers.add('hmc-reimbursement');
    ensureSignedInAndSave((st) => {
      (st.mileageLogs || []).forEach((m) => { m.reimbursed = true; });
      (st.expenseLedger || []).forEach((e) => { e.reimbursed = true; });
    });
    showBanner('Marked all open mileage legs & out-of-pocket receipts Paid ✓');
  });

  // --- v15.0.0 Pixel Watch 4 Field Command, Voice #LF-XX & Rotary Gate Check-In ---
  const watchActSel = document.getElementById('v15WatchActSel');
  if (watchActSel) {
    watchActSel.onchange = () => {
      window.__fahV15ActId = watchActSel.value;
      openDrawers.clear();
      openDrawers.add('dist-watch-field');
      render();
    };
  }

  canvas.querySelectorAll('[data-v15-ros-done]').forEach((btn) => {
    btn.onclick = () => {
      const blkId = btn.dataset.v15RosDone;
      const actId = btn.dataset.actId || '';
      openDrawers.clear();
      openDrawers.add('dist-watch-field');
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((a) => a.id === actId);
        if (act && Array.isArray(act.runOfShow)) {
          act.runOfShow = act.runOfShow.map((b) => (b.id === blkId ? { ...b, done: true } : b));
        }
      });
      showBanner('Marked Run-of-Show block Done ✓ (synced with Pixel Watch 4)');
    };
  });

  onId('v15PostLfBtn', (btn) => {
    const phrase = document.getElementById('v15LfPhraseInput')?.value.trim() || '';
    const actId = btn.dataset.actId || '';
    if (!phrase) {
      showBanner('Enter or dictate an item phrase (e.g., "Lost green water bottle at Station 2").');
      return;
    }
    openDrawers.clear();
    openDrawers.add('dist-watch-field');
    let created = null;
    ensureSignedInAndSave((st) => {
      created = V700.postWebVoiceLostAndFound(st, phrase, actId, 'HQ Check-In Canopy');
    });
    if (created) {
      showBanner(`Posted #${created.itemCode}: ${created.description} (${created.foundAtZone}) ✓`);
    }
  });

  onId('v15VoiceLfBtn', (btn) => {
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    const noticeEl = document.getElementById('v15VoiceLfNotice');
    const actId = btn.dataset.actId || '';
    if (!SpeechRec) {
      if (noticeEl) {
        noticeEl.textContent = 'Browser voice dictation unavailable here — type phrase above or dictate directly on Pixel Watch 4.';
      }
      document.getElementById('v15LfPhraseInput')?.focus();
      return;
    }
    try {
      const rec = new SpeechRec();
      rec.lang = 'en-US';
      rec.interimResults = false;
      rec.maxAlternatives = 1;
      if (noticeEl) noticeEl.textContent = '🎙️ Listening... Say e.g. "Lost green water bottle at Station 2"';
      rec.onresult = (ev) => {
        const spoken = String(ev?.results?.[0]?.[0]?.transcript || '').trim();
        const inp = document.getElementById('v15LfPhraseInput');
        if (inp) inp.value = spoken;
        if (!spoken) return;
        openDrawers.clear();
        openDrawers.add('dist-watch-field');
        let created = null;
        ensureSignedInAndSave((st) => {
          created = V700.postWebVoiceLostAndFound(st, spoken, actId, 'HQ Check-In Canopy');
        });
        if (created) {
          showBanner(`Voice posted #${created.itemCode}: ${created.description} (${created.foundAtZone}) ✓`);
        }
      };
      rec.onerror = () => {
        if (noticeEl) noticeEl.textContent = 'Voice capture stopped — type phrase above or tap Dictate Item again.';
      };
      rec.start();
    } catch (_err) {
      if (noticeEl) noticeEl.textContent = 'Voice capture unavailable — type phrase above or dictate on Pixel Watch 4.';
    }
  });

  canvas.querySelectorAll('[data-v15-claim-lf]').forEach((btn) => {
    btn.onclick = () => {
      const lfId = btn.dataset.v15ClaimLf;
      openDrawers.clear();
      openDrawers.add('dist-watch-field');
      ensureSignedInAndSave((st) => {
        st.lostAndFoundItems = (st.lostAndFoundItems || []).map((item) =>
          item.id === lfId ? { ...item, isClaimed: true } : item
        );
      });
      showBanner('Marked Lost & Found item Claimed ✓');
    };
  });

  canvas.querySelectorAll('[data-v15-gate-unit]').forEach((btn) => {
    btn.onclick = () => {
      const unitId = btn.dataset.v15GateUnit;
      const unitLabel = btn.dataset.unitLabel || '';
      const arrived = btn.dataset.arrived !== '1';
      const actId = btn.dataset.actId || '';
      openDrawers.clear();
      openDrawers.add('dist-watch-field');
      let msg = '';
      ensureSignedInAndSave((st) => {
        msg = V700.applyWebUnitGateCheckIn(st, actId, unitId, unitLabel, arrived, 0, 0);
      });
      if (msg) showBanner(msg);
    };
  });

  canvas.querySelectorAll('[data-v15-gate-y]').forEach((btn) => {
    btn.onclick = () => {
      const unitId = btn.dataset.v15GateY;
      const unitLabel = btn.dataset.unitLabel || '';
      const actId = btn.dataset.actId || '';
      openDrawers.clear();
      openDrawers.add('dist-watch-field');
      ensureSignedInAndSave((st) => {
        V700.applyWebUnitGateCheckIn(st, actId, unitId, unitLabel, true, 1, 0);
      });
    };
  });

  canvas.querySelectorAll('[data-v15-gate-a]').forEach((btn) => {
    btn.onclick = () => {
      const unitId = btn.dataset.v15GateA;
      const unitLabel = btn.dataset.unitLabel || '';
      const actId = btn.dataset.actId || '';
      openDrawers.clear();
      openDrawers.add('dist-watch-field');
      ensureSignedInAndSave((st) => {
        V700.applyWebUnitGateCheckIn(st, actId, unitId, unitLabel, true, 0, 1);
      });
    };
  });

  canvas.querySelectorAll('[data-v15-shelter-unit]').forEach((btn) => {
    btn.onclick = () => {
      const unitLabel = (btn.dataset.v15ShelterUnit || '').trim();
      const actId = btn.dataset.actId || '';
      if (!unitLabel) return;
      openDrawers.clear();
      openDrawers.add('dist-watch-field');
      ensureSignedInAndSave((st) => {
        st.shelterRollCalls = Array.isArray(st.shelterRollCalls) ? st.shelterRollCalls : [];
        const idx = st.shelterRollCalls.findIndex(
          (rc) => (!actId || !rc.activityId || rc.activityId === actId) &&
            String(rc.unitLabel || '').trim().toLowerCase() === unitLabel.toLowerCase()
        );
        const ts = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
        if (idx >= 0) {
          const cur = st.shelterRollCalls[idx];
          const next = !cur.accountedFor;
          st.shelterRollCalls[idx] = {
            ...cur,
            accountedFor: next,
            checkedAtLabel: next ? ts : '',
          };
        } else {
          st.shelterRollCalls.push({
            id: `shrc-${Date.now()}`,
            activityId: actId,
            unitLabel,
            youthCount: 0,
            adultCount: 0,
            shelterZone: 'Main Shelter',
            accountedFor: true,
            checkedAtLabel: ts,
            notes: '',
          });
        }
      });
    };
  });

  // --- v16.0.0 8-Up Pocket Trail-Passes, Parking Ticker, Gym-TV Bell, Red Night & LNT Check-Out ---
  const passSel = document.getElementById('v16PocketPassActSel');
  if (passSel) {
    passSel.onchange = () => {
      window.__fahV16PassActId = passSel.value;
      openDrawers.clear();
      openDrawers.add('dist-pocket-pass');
      render();
    };
  }

  onId('v16PrintPocketPassBtn', (btn) => {
    openDrawers.clear();
    openDrawers.add('dist-pocket-pass');
    const actId = btn.dataset.actId || '';
    const act = (appState.activities || []).find((a) => a.id === actId) || null;
    const html = V700.buildWebEightUpPocketTrailPassPrintHtml(appState, act, window.location.origin);
    const win = window.open('', '_blank');
    if (!win) {
      showBanner('Allow popups to print or save the 8-Up Foldable Pocket Trail-Passes PDF.');
      return;
    }
    win.document.open();
    win.document.write(html);
    win.document.close();
    win.focus();
    setTimeout(() => { try { win.print(); } catch (_) {} }, 350);
  });

  canvas.querySelectorAll('[data-v16-park-status]').forEach((btn) => {
    btn.onclick = () => {
      const code = btn.dataset.v16ParkStatus || 'MAIN_LOT_OPEN';
      const note = document.getElementById('v16ParkNoteInput')?.value.trim() || appState.parkingTraffic?.note || '';
      const ts = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
      openDrawers.clear();
      openDrawers.add('dist-parking-night');
      ensureSignedInAndSave((st) => {
        st.parkingTraffic = { status: code, note, updatedAtLabel: ts };
      });
      showBanner(`🚗 Parking Ticker updated: ${V700.formatWebParkingShortBadge(code)} ✓`);
    };
  });

  onId('v16SaveParkNoteBtn', () => {
    const note = document.getElementById('v16ParkNoteInput')?.value.trim() || '';
    const ts = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
    openDrawers.clear();
    openDrawers.add('dist-parking-night');
    ensureSignedInAndSave((st) => {
      st.parkingTraffic = { ...(st.parkingTraffic || { status: 'MAIN_LOT_OPEN' }), note, updatedAtLabel: ts };
    });
    showBanner('Saved live parking arrival note ✓');
  });

  onId('v16ToggleTvCarouselBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-parking-night');
    ensureSignedInAndSave((st) => {
      st.gymTvSignage = st.gymTvSignage || { autoCycleEnabled: false, intervalSec: 20, bellChimeEnabled: true, spokenAnnouncerEnabled: true };
      st.gymTvSignage.autoCycleEnabled = !st.gymTvSignage.autoCycleEnabled;
      gymTvCarouselCountdown = Number(st.gymTvSignage.intervalSec) || 20;
    });
  });

  onId('v16LaunchAutoGymTvBtn', () => {
    appState.gymTvSignage = appState.gymTvSignage || { autoCycleEnabled: true, intervalSec: 20, bellChimeEnabled: true, spokenAnnouncerEnabled: true };
    appState.gymTvSignage.autoCycleEnabled = true;
    gymTvCarouselCountdown = 20;
    gymTvActive = true;
    gymTvMode = 'FIRST_AID';
    render();
  });

  onId('v16TwoMinWarnBtn', () => {
    const pNum = Number(appState.rotationConfig?.activePeriodNumber) || 1;
    const rotSlots = generateStationRotationGrid(appState.rotationConfig);
    const curSlot = rotSlots.find((s) => s.periodNumber === pNum);
    V700.ringWebPeriodBellChime();
    V700.speakWebPeriodCallout(V700.buildWebPeriodTwoMinWarningSpeech(pNum, curSlot?.endClock || ''));
    showBanner(`🔔 Announced 2-Minute Warning for Period ${pNum}`);
  });

  onId('v16RingPeriodBellBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-parking-night');
    const totalP = Math.max(1, Number(appState.rotationConfig?.totalPeriods) || 6);
    const nextP = ((Number(appState.rotationConfig?.activePeriodNumber) || 1) % totalP) + 1;
    const nextCfg = { ...(appState.rotationConfig || {}), activePeriodNumber: nextP };
    const rotSlots = generateStationRotationGrid(nextCfg);
    const nextSlot = rotSlots.find((s) => s.periodNumber === nextP);
    const assignSummary = (nextSlot?.assignments || []).slice(0, 4).map((a) => `${a.group} to ${a.station}`).join(', ');
    V700.ringWebPeriodBellChime();
    V700.speakWebPeriodCallout(V700.buildWebPeriodTransitionSpeech(nextP, nextSlot?.startClock || '', assignSummary));
    ensureSignedInAndSave((st) => {
      st.rotationConfig = { ...(st.rotationConfig || {}), activePeriodNumber: nextP };
    });
    showBanner(`🔔 Rang Bell & Advanced to Period ${nextP} ✓`);
  });

  onId('v16ToggleRedNightBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-parking-night');
    redNightVisionActive = !redNightVisionActive;
    document.body.classList.toggle('red-night-vision', redNightVisionActive);
    try { localStorage.setItem('fah_red_night', redNightVisionActive ? '1' : '0'); } catch (_) {}
    render();
    showBanner(redNightVisionActive ? '🔴 Red-Light Night-Vision Theme Enabled' : 'Standard Theme Restored');
  });

  onId('v16AddLntBtn', (btn) => {
    const unitLabel = document.getElementById('v16LntUnitInput')?.value.trim() || '';
    const zone = document.getElementById('v16LntZoneInput')?.value.trim() || 'Campsite / Pit Table';
    const patches = Number(document.getElementById('v16LntPatchesInput')?.value) || 0;
    const actId = btn.dataset.actId || '';
    if (!unitLabel) {
      showBanner('Enter a Pack or Troop unit label first.');
      return;
    }
    openDrawers.clear();
    openDrawers.add('dist-lnt-checkout');
    ensureSignedInAndSave((st) => {
      V700.upsertWebLntCheckoutRequest(st, actId, unitLabel, zone, patches, '');
    });
    showBanner(`🌲 Logged Leave-No-Trace Check-Out for ${escapeHtml(unitLabel)} ✓`);
  });

  canvas.querySelectorAll('[data-v16-step-lnt]').forEach((btn) => {
    btn.onclick = () => {
      const entryId = btn.dataset.v16StepLnt;
      openDrawers.clear();
      openDrawers.add('dist-lnt-checkout');
      let updated = null;
      ensureSignedInAndSave((st) => {
        updated = V700.advanceWebLntCheckoutStatus(st, entryId, st.profile?.name || 'HQ Team');
      });
      if (updated) {
        showBanner(`${escapeHtml(updated.unitLabel)}: ${V700.formatWebLntStatusLabel(updated.status)}`);
      }
    };
  });

  canvas.querySelectorAll('[data-v16-del-lnt]').forEach((btn) => {
    btn.onclick = () => {
      const entryId = btn.dataset.v16DelLnt;
      openDrawers.clear();
      openDrawers.add('dist-lnt-checkout');
      ensureSignedInAndSave((st) => {
        st.lntCheckouts = (st.lntCheckouts || []).filter((x) => x.id !== entryId);
      });
    };
  });

  // --- v17.0.0 Wave 9: Natural-Language Command Bar, Co-Pilot, Monthly Chair Brief, Credential Matcher & Tote QR Stickers ---
  const runNlCommandText = (rawText) => {
    const trimmed = String(rawText || '').trim();
    openDrawers.clear();
    openDrawers.add('dist-nl-cmd');
    if (!trimmed) {
      window.__fahV17NlFeedback = 'Type or speak a command first.';
      render();
      return;
    }
    const probeClone = typeof structuredClone === 'function' ? structuredClone(appState) : JSON.parse(JSON.stringify(appState));
    const probe = V700.executeWebNaturalLanguageCommand(probeClone, trimmed);
    window.__fahV17NlFeedback = probe.summaryMessage;
    if (probe.recognized) {
      window.__fahV17NlDraft = '';
      ensureSignedInAndSave((st) => {
        V700.executeWebNaturalLanguageCommand(st, trimmed);
      });
      showBanner(probe.summaryMessage);
    } else {
      window.__fahV17NlDraft = trimmed;
      render();
      showBanner(probe.summaryMessage);
    }
  };

  const nlForm = document.getElementById('v17NlCommandForm');
  if (nlForm) {
    nlForm.onsubmit = (ev) => {
      ev.preventDefault();
      runNlCommandText(document.getElementById('v17NlCommandInput')?.value || '');
    };
  }

  canvas.querySelectorAll('[data-v17-nl-tpl]').forEach((btn) => {
    btn.onclick = () => {
      window.__fahV17NlDraft = btn.dataset.v17NlTpl || '';
      openDrawers.clear();
      openDrawers.add('dist-nl-cmd');
      render();
      document.getElementById('v17NlCommandInput')?.focus();
    };
  });

  onId('v17NlVoiceBtn', () => {
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) {
      showBanner('Browser speech recognition unavailable — type your command directly into the bar.');
      return;
    }
    try {
      const rec = new SpeechRec();
      rec.lang = 'en-US';
      rec.interimResults = false;
      rec.maxAlternatives = 1;
      showBanner('🎙️ Listening for Chair command...');
      rec.onresult = (e) => {
        const transcript = e.results?.[0]?.[0]?.transcript || '';
        if (transcript) runNlCommandText(transcript);
      };
      rec.onerror = () => showBanner('Voice capture canceled or unavailable — type command in the bar.');
      rec.start();
    } catch (_) {
      showBanner('Voice capture unavailable — type command in the bar.');
    }
  });

  onId('v17TestDateBtn', () => {
    window.__fahV17TestDate = document.getElementById('v17CoPilotDateInput')?.value.trim() || '';
    window.__fahV17TestTitle = document.getElementById('v17CoPilotTitleInput')?.value.trim() || 'Proposed Frontier Activity';
    openDrawers.clear();
    openDrawers.add('dist-copilot-aar');
    render();
  });

  canvas.querySelectorAll('[data-v17-adopt-aar]').forEach((btn) => {
    btn.onclick = () => {
      const taskTitle = btn.dataset.v17AdoptAar || '';
      const actId = btn.dataset.actId || '';
      if (!taskTitle || !actId) return;
      openDrawers.clear();
      openDrawers.add('dist-copilot-aar');
      ensureSignedInAndSave((st) => {
        const target = (st.activities || []).find((a) => a.id === actId);
        if (target) {
          target.checklist = [...(target.checklist || []), { id: `aar-${Date.now()}`, title: taskTitle, done: false }];
        }
      });
      showBanner('✓ Adopted AAR improvement into event playbook checklist');
    };
  });

  onId('v17CopyMonthlyBriefBtn', () => {
    const brief = V700.buildWebMonthlyDistrictCommitteeBrief(appState);
    navigator.clipboard?.writeText(brief).catch(() => {});
    showBanner('📋 Copied Monthly District Committee Brief for Randy Harders & Mandy Hinkel ✓');
  });

  onId('v17PrintMonthlyBriefBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-monthly-brief');
    const html = V700.buildWebMonthlyCommitteeBriefPrintHtml(appState);
    const win = window.open('', '_blank');
    if (!win) {
      showBanner('Allow popups to print or save the 1-Page Monthly Committee Brief PDF.');
      return;
    }
    win.document.open();
    win.document.write(html);
    win.document.close();
    win.focus();
    setTimeout(() => { try { win.print(); } catch (_) {} }, 350);
  });

  const credSel = document.getElementById('v17CredActSel');
  if (credSel) {
    credSel.onchange = () => {
      window.__fahV17CredActId = credSel.value;
      openDrawers.clear();
      openDrawers.add('dist-cred-matcher');
      render();
    };
  }

  onId('v17SaveVanityUrlBtn', () => {
    const raw = document.getElementById('v17VanityUrlInput')?.value.trim() || '';
    const normalized = V700.normalizeWebVanityBaseUrl(raw, window.location.origin);
    openDrawers.clear();
    openDrawers.add('dist-vanity-tote-qr');
    ensureSignedInAndSave((st) => {
      st.vanityBaseUrl = normalized;
    });
    showBanner(`🏷️ Saved short QR base domain: ${normalized} ✓`);
  });

  onId('v17CopyDomainCmdBtn', () => {
    const raw = document.getElementById('v17VanityUrlInput')?.value.trim() || appState.vanityBaseUrl || '';
    const cmd = V700.buildWebCloudRunDomainMappingCommand(raw);
    navigator.clipboard?.writeText(cmd).catch(() => {});
    showBanner('📋 Copied Cloud Run .cloud.run domain-mapping command ✓');
  });

  onId('v17PrintToteQrSheetBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-vanity-tote-qr');
    const html = V700.buildWebPermanentToteQrStickerSheetPrintHtml(appState, window.location.origin);
    const win = window.open('', '_blank');
    if (!win) {
      showBanner('Allow popups to print the 10-Up Weatherproof Tote QR Sticker Sheet.');
      return;
    }
    win.document.open();
    win.document.write(html);
    win.document.close();
    win.focus();
    setTimeout(() => { try { win.print(); } catch (_) {} }, 350);
  });

  // v18.0.0 — Crest Studio, All-Weather Glove/Sunlight Ergonomics, Hall-of-Honor & Dinner Poster, Handover Capsule & Cross-District Templates
  const openPrintWindow = (html, blockedMsg) => {
    const win = window.open('', '_blank');
    if (!win) {
      showBanner(blockedMsg);
      return;
    }
    win.document.open();
    win.document.write(html);
    win.document.close();
    win.focus();
    setTimeout(() => { try { win.print(); } catch (_) {} }, 350);
  };

  onId('v18DrawerWinterGloveBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-crest-ergo');
    toggleWinterGloveMode();
  });

  onId('v18DrawerSunlightBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-crest-ergo');
    toggleSunlightMaxContrastMode();
  });

  onId('v18DrawerRedNightBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-crest-ergo');
    toggleRedNightVisionMode();
  });

  document.querySelectorAll('[data-v18-emblem]').forEach((btn) => {
    btn.onclick = () => {
      const em = btn.getAttribute('data-v18-emblem') || '⚜️';
      openDrawers.clear();
      openDrawers.add('dist-crest-ergo');
      ensureSignedInAndSave((st) => {
        st.crestStudio = { ...(st.crestStudio || {}), crestEmblem: em };
      });
      showBanner(`🎨 Event header emblem updated to ${em} ✓`);
    };
  });

  const palSel = document.getElementById('v18PaletteSelect');
  if (palSel) {
    palSel.onchange = () => {
      const code = palSel.value || 'FRONTIER_GOLD';
      openDrawers.clear();
      openDrawers.add('dist-crest-ergo');
      ensureSignedInAndSave((st) => {
        st.crestStudio = { ...(st.crestStudio || {}), accentPalette: code };
      });
      showBanner(`🎨 Applied ${V700.resolveWebCrestPalette(code).label} accent palette ✓`);
    };
  }

  onId('v18SaveCrestStudioBtn', () => {
    const titleVal = document.getElementById('v18HeaderTitleInput')?.value.trim() || '';
    const mottoVal = document.getElementById('v18HeaderMottoInput')?.value.trim() || 'Prepared. For Life. • Beaver Family Service Center (610) 926-3406';
    const palVal = document.getElementById('v18PaletteSelect')?.value || appState.crestStudio?.accentPalette || 'FRONTIER_GOLD';
    openDrawers.clear();
    openDrawers.add('dist-crest-ergo');
    ensureSignedInAndSave((st) => {
      st.crestStudio = {
        ...(st.crestStudio || {}),
        accentPalette: palVal,
        headerTitleOverride: titleVal,
        headerMotto: mottoVal,
      };
    });
    showBanner('🎨 Saved Event Crest & PDF Header Branding ✓');
  });

  const patchArtInput = document.getElementById('v18PatchArtInput');
  if (patchArtInput) {
    patchArtInput.onchange = () => {
      const file = patchArtInput.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        const img = new Image();
        img.onload = () => {
          const maxDim = 256;
          const scale = Math.min(1, maxDim / Math.max(img.width || 1, img.height || 1));
          const c = document.createElement('canvas');
          c.width = Math.max(1, Math.round(img.width * scale));
          c.height = Math.max(1, Math.round(img.height * scale));
          const ctx = c.getContext('2d');
          ctx.drawImage(img, 0, 0, c.width, c.height);
          const dataUrl = c.toDataURL('image/png', 0.88);
          openDrawers.clear();
          openDrawers.add('dist-crest-ergo');
          ensureSignedInAndSave((st) => {
            st.crestStudio = { ...(st.crestStudio || {}), patchArtDataUrl: dataUrl };
          });
          showBanner('🎨 Attached custom event patch artwork to PDF headers ✓');
        };
        img.src = String(reader.result || '');
      };
      reader.readAsDataURL(file);
    };
  }

  onId('v18ClearPatchArtBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-crest-ergo');
    ensureSignedInAndSave((st) => {
      st.crestStudio = { ...(st.crestStudio || {}), patchArtDataUrl: '' };
    });
    showBanner('Cleared custom event patch artwork ✓');
  });

  onId('v18PrintCrestPosterBtn', () => {
    openDrawers.clear();
    openDrawers.add('dist-crest-ergo');
    const html = V700.buildWebCrestStudioSamplePosterPrintHtml(appState, null, window.location.origin);
    openPrintWindow(html, 'Allow popups to preview the Branded Event Poster PDF.');
  });

  onId('v18ArchiveYearBtn', () => {
    const curYr = Number(appState.selectedCycleYear) || 2027;
    const honorLine = document.getElementById('v18HonorLineInput')?.value.trim() || '';
    const highlight = document.getElementById('v18HonorHighlightInput')?.value.trim() || '';
    openDrawers.clear();
    openDrawers.add('dist-hall-honor');
    ensureSignedInAndSave((st) => {
      V700.snapshotWebYearIntoHallOfHonor(st, curYr, highlight, honorLine);
    });
    showBanner(`🏆 Pinned ${curYr} Zero-PII Impact Snapshot into Frontier Hall-of-Honor ✓`);
  });

  document.querySelectorAll('[data-v18-del-honor-year]').forEach((btn) => {
    btn.onclick = () => {
      const yrToRemove = Number(btn.getAttribute('data-v18-del-honor-year'));
      if (!yrToRemove) return;
      openDrawers.clear();
      openDrawers.add('dist-hall-honor');
      ensureSignedInAndSave((st) => {
        st.hallOfHonorArchives = (st.hallOfHonorArchives || []).filter((x) => Number(x.cycleYear) !== yrToRemove);
      });
      showBanner(`Removed ${yrToRemove} Hall-of-Honor snapshot ✓`);
    };
  });

  onId('v18PrintDinnerPosterBtn', () => {
    const curYr = Number(appState.selectedCycleYear) || 2027;
    openDrawers.clear();
    openDrawers.add('dist-hall-honor');
    const html = V700.buildWebAnnualDistrictDinnerPosterPrintHtml(appState, curYr);
    openPrintWindow(html, 'Allow popups to print the Annual District Dinner Recognition Poster PDF.');
  });

  const readHandoverInputs = (scopeEl) => {
    const drawer = scopeEl?.closest('details') || document;
    const lead = drawer.querySelector('[data-v18-incoming-lead]')?.value.trim() || 'Incoming Frontier Activities Lead';
    const notes = drawer.querySelector('[data-v18-handover-notes]')?.value.trim() || '';
    window.__fahV18IncomingLead = lead;
    window.__fahV18HandoverNotes = notes;
    return { lead, notes };
  };

  document.querySelectorAll('[data-v18-dl-handover]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v18-dl-handover') || 'dist-handover';
      const { lead, notes } = readHandoverInputs(btn);
      openDrawers.clear();
      openDrawers.add(dId);
      const json = V700.encodeWebHandoverCapsuleJson(appState, lead, notes);
      const blob = new Blob([json], { type: 'application/json;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `frontier-chair-handover-${new Date().toISOString().slice(0, 10)}.fahhandover`;
      a.click();
      URL.revokeObjectURL(url);
      showBanner('📦 Downloaded Incoming Chair / Vice-Chair .fahhandover Continuity Capsule ✓');
    };
  });

  document.querySelectorAll('[data-v18-print-handover]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v18-print-handover') || 'dist-handover';
      const { lead, notes } = readHandoverInputs(btn);
      openDrawers.clear();
      openDrawers.add(dId);
      const html = V700.buildWebIncomingChairHandoverBinderPrintHtml(appState, lead, notes);
      openPrintWindow(html, 'Allow popups to print the Incoming Chair Handover Binder PDF.');
    };
  });

  document.querySelectorAll('[data-v18-import-handover]').forEach((inp) => {
    inp.onchange = async () => {
      const file = inp.files?.[0];
      if (!file) return;
      const dId = inp.getAttribute('data-v18-import-handover') || 'dist-handover';
      const raw = await file.text();
      openDrawers.clear();
      openDrawers.add(dId);
      let res = { ok: false, summaryMessage: 'Could not import capsule.' };
      ensureSignedInAndSave((st) => {
        res = V700.importWebHandoverCapsuleIntoState(st, raw);
      });
      showBanner(res.summaryMessage);
    };
  });

  const tplSel = document.getElementById('v18TemplateActSelect');
  if (tplSel) {
    tplSel.onchange = () => {
      window.__fahV18TplActId = tplSel.value;
      openDrawers.clear();
      openDrawers.add('hmc-cross-tpl');
      render();
    };
  }

  onId('v18DownloadCleanTemplateBtn', () => {
    const actId = document.getElementById('v18TemplateActSelect')?.value || '';
    const act = (appState.activities || []).find((a) => a.id === actId) || (appState.activities || [])[0];
    if (!act) return;
    openDrawers.clear();
    openDrawers.add('hmc-cross-tpl');
    const json = V700.exportWebSanitizedCrossDistrictTemplateJson(appState, act);
    const slug = String(act.title || 'frontier-playbook').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'playbook';
    const blob = new Blob([json], { type: 'application/json;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${slug}-clean.fahtemplate`;
    a.click();
    URL.revokeObjectURL(url);
    showBanner(`📤 Exported sanitized .fahtemplate for "${act.title}" (Zero Workspace Data ✓)`);
  });

  onId('v18EmailSisterDistrictTplBtn', () => {
    const actId = document.getElementById('v18TemplateActSelect')?.value || '';
    const act = (appState.activities || []).find((a) => a.id === actId) || (appState.activities || [])[0];
    if (!act) return;
    const summary = V700.buildWebSisterDistrictTemplateShareSummary(appState, act);
    navigator.clipboard?.writeText(summary).catch(() => {});
    const subj = encodeURIComponent(`Sanitized Event Playbook Template: ${act.title} (Frontier District)`);
    const body = encodeURIComponent(summary);
    window.open(`mailto:?subject=${subj}&body=${body}`, '_blank');
    showBanner('✉️ Opened Sister-District Playbook Share Email (copied summary to clipboard) ✓');
  });

  const tplImportInput = document.getElementById('v18ImportCleanTemplateInput');
  if (tplImportInput) {
    tplImportInput.onchange = async () => {
      const file = tplImportInput.files?.[0];
      if (!file) return;
      const raw = await file.text();
      openDrawers.clear();
      openDrawers.add('hmc-cross-tpl');
      let res = { ok: false, summaryMessage: 'Invalid .fahtemplate file.' };
      ensureSignedInAndSave((st) => {
        res = V700.importWebCrossDistrictTemplateIntoState(st, raw, st.selectedCycleYear);
      });
      showBanner(res.summaryMessage);
    };
  }

  // v18.1.0 — Express Camera QR/Barcode Scanner, Unit Gate-Pass Tickets, 30-Up Avery 5160 Tags & Volunteer Shift Timeclock
  document.querySelectorAll('[data-v1810-act-sel]').forEach((sel) => {
    sel.onchange = () => {
      const dId = sel.getAttribute('data-v1810-act-sel') || 'cub-qr-express';
      window.__fahV1810ActId = sel.value;
      openDrawers.clear();
      openDrawers.add(dId);
      render();
    };
  });

  document.querySelectorAll('[data-v1810-open-cam]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1810-open-cam') || '';
      if (dId) {
        openDrawers.clear();
        openDrawers.add(dId);
      }
      openExpressQrCameraScannerDialog(dId);
    };
  });

  document.querySelectorAll('[data-v1810-run-token]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1810-run-token') || 'cub-qr-express';
      const inp = document.querySelector(`[data-v1810-quick-token="${dId}"]`);
      const token = inp?.value.trim() || '';
      if (!token) return;
      openDrawers.clear();
      openDrawers.add(dId);
      handleExpressQrDetected(token);
      if (inp) inp.value = '';
    };
  });

  document.querySelectorAll('[data-v1810-quick-token]').forEach((inp) => {
    inp.onkeydown = (ev) => {
      if (ev.key === 'Enter') {
        ev.preventDefault();
        const dId = inp.getAttribute('data-v1810-quick-token') || 'cub-qr-express';
        const token = inp.value.trim();
        if (!token) return;
        openDrawers.clear();
        openDrawers.add(dId);
        handleExpressQrDetected(token);
        inp.value = '';
      }
    };
  });

  document.querySelectorAll('[data-v1810-print-passes]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1810-print-passes') || 'cub-qr-express';
      const actId = document.querySelector(`[data-v1810-act-sel="${dId}"]`)?.value || window.__fahV1810ActId || '';
      const act = (appState.activities || []).find((a) => a.id === actId) || (appState.activities || [])[0] || null;
      openDrawers.clear();
      openDrawers.add(dId);
      const html = V700.buildWebUnitExpressGatePassesPrintHtml(appState, act);
      openPrintWindow(html, 'Allow popups to print Unit Express Gate-Pass Tickets PDF.');
    };
  });

  document.querySelectorAll('[data-v1810-email-passes]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1810-email-passes') || 'cub-qr-express';
      const actId = document.querySelector(`[data-v1810-act-sel="${dId}"]`)?.value || window.__fahV1810ActId || '';
      const act = (appState.activities || []).find((a) => a.id === actId) || (appState.activities || [])[0] || null;
      const passes = V700.buildWebUnitExpressGatePasses(appState, act);
      const lines = [
        'FRONTIER DISTRICT • UNIT EXPRESS GATE-PASS CHECK-IN TICKETS (ZERO YOUTH PII)',
        `Event: ${act?.title || 'Frontier District Event'} (${act?.targetDate || 'Date TBD'})`,
        '',
        ...(passes.length
          ? passes.map((p) => `• ${p.unitLabel}: ${p.prePaidYouth}Y / ${p.prePaidAdults}A • Zone: ${p.assignedSite || 'HQ Canopy'} • Token: ${p.qrPayload}`)
          : ['• Mark Packs/Troops Registered on your event card to issue Express Gate Passes.']),
      ].join('\n');
      navigator.clipboard?.writeText(lines).catch(() => {});
      window.open(
        `mailto:?subject=${encodeURIComponent(`${act?.title || 'Frontier Event'} — Express Gate Check-In Passes`)}&body=${encodeURIComponent(lines)}`,
        '_blank'
      );
      showBanner('✉️ Opened Express Gate-Pass Email (copied summary to clipboard) ✓');
    };
  });

  onId('v1810PrintAvery5160Btn', () => {
    const startN = Math.max(1, Number(document.getElementById('v1810AveryStartInput')?.value) || 101);
    const countN = Math.min(90, Math.max(1, Number(document.getElementById('v1810AveryCountInput')?.value) || 30));
    window.__fahV1810AveryStart = startN;
    window.__fahV1810AveryCount = countN;
    openDrawers.clear();
    openDrawers.add('cub-qr-express');
    const html = V700.buildWebAvery5160DerbyQrTagSheetPrintHtml(appState, startN, countN);
    openPrintWindow(html, 'Allow popups to print the 30-Up Avery 5160 QR Sticker Sheet.');
  });

  onId('v1810PrintTimeclockSheetBtn', () => {
    const act = (appState.activities || []).find((a) => Number(a.cycleYear) === Number(appState.selectedCycleYear)) || (appState.activities || [])[0] || null;
    openDrawers.clear();
    openDrawers.add('dist-qr-timeclock');
    const html = V700.buildWebVolunteerTimeclockSheetPrintHtml(appState, act);
    openPrintWindow(html, 'Allow popups to print the Volunteer Shift QR Timeclock Sheet.');
  });

  document.querySelectorAll('[data-v1810-toggle-vol]').forEach((btn) => {
    btn.onclick = () => {
      const memId = btn.getAttribute('data-v1810-toggle-vol') || '';
      if (!memId) return;
      openDrawers.clear();
      openDrawers.add('dist-qr-timeclock');
      playWebQrAckBeep();
      let msg = '';
      ensureSignedInAndSave((st) => {
        const actId = (st.activities || []).find((a) => Number(a.cycleYear) === Number(st.selectedCycleYear))?.id || '';
        msg = V700.toggleWebVolunteerClockSession(st, memId, '', actId);
      });
      showBanner(msg);
    };
  });

  onId('v1810ToggleWalkUpVolBtn', () => {
    const nm = document.getElementById('v1810WalkUpVolNameInput')?.value.trim() || '';
    if (!nm) return;
    openDrawers.clear();
    openDrawers.add('dist-qr-timeclock');
    playWebQrAckBeep();
    let msg = '';
    ensureSignedInAndSave((st) => {
      const actId = (st.activities || []).find((a) => Number(a.cycleYear) === Number(st.selectedCycleYear))?.id || '';
      msg = V700.toggleWebVolunteerClockSession(st, '', nm, actId);
    });
    showBanner(msg);
  });

  document.querySelectorAll('[data-v1810-clockout-name]').forEach((btn) => {
    btn.onclick = () => {
      const nm = btn.getAttribute('data-v1810-clockout-name') || '';
      if (!nm) return;
      openDrawers.clear();
      openDrawers.add('dist-qr-timeclock');
      playWebQrAckBeep();
      let msg = '';
      ensureSignedInAndSave((st) => {
        msg = V700.toggleWebVolunteerClockSession(st, '', nm, '');
      });
      showBanner(msg);
    };
  });

  // =========================================================================
  // v18.2.0 — SPECIALIZED CUB & SCOUTS BSA EVENT ENGINE HANDLERS
  // =========================================================================
  const keepOnlyDrawerOpen = (dId) => {
    if (!dId) return;
    openDrawers.clear();
    openDrawers.add(dId);
  };

  document.querySelectorAll('[data-v1820-de-mode]').forEach((btn) => {
    btn.onclick = () => {
      const mode = btn.getAttribute('data-v1820-de-mode') || 'RAINGUTTER_REGATTA';
      const dId = btn.getAttribute('data-v1820-drawer') || 'cub-de-bracket';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = st.cubSpringDerby || { eventMode: mode, entries: [], matches: [] };
        st.cubSpringDerby.eventMode = mode;
      });
    };
  });

  document.querySelectorAll('[data-v1820-de-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1820-de-add') || 'cub-de-bracket';
      const craftNumber = document.querySelector(`[data-v1820-de-craft="${dId}"]`)?.value.trim() || '';
      const unitLabel = document.querySelector(`[data-v1820-de-unit="${dId}"]`)?.value.trim() || '';
      const rankLabel = document.querySelector(`[data-v1820-de-rank="${dId}"]`)?.value || 'Wolf';
      if (!craftNumber || !unitLabel) {
        showBanner('Enter both Craft # and Pack # (Zero Youth PII).', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = st.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
        st.cubSpringDerby.entries = Array.isArray(st.cubSpringDerby.entries) ? st.cubSpringDerby.entries : [];
        if (st.cubSpringDerby.entries.some((e) => String(e.craftNumber).toLowerCase() === craftNumber.toLowerCase())) return;
        st.cubSpringDerby.entries.push({
          id: `sp-${Date.now()}`,
          craftNumber,
          unitLabel,
          rankLabel,
          bestMetric: 0,
          wins: 0,
          losses: 0,
        });
      });
      showBanner(`Registered Craft #${craftNumber} (${unitLabel}) ✓`);
    };
  });

  document.querySelectorAll('[data-v1820-de-seed]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1820-de-seed') || 'cub-de-bracket';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = V700.seedWebDoubleEliminationRound(st.cubSpringDerby || {});
      });
      showBanner('Seeded Double-Elimination bracket heats ✓');
    };
  });

  document.querySelectorAll('[data-v1820-de-win]').forEach((btn) => {
    btn.onclick = () => {
      const winCraft = btn.getAttribute('data-v1820-de-win') || '';
      const matchNum = Number(btn.getAttribute('data-v1820-de-match')) || 0;
      const dId = btn.getAttribute('data-v1820-drawer') || 'cub-de-bracket';
      if (!winCraft || !matchNum) return;
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = V700.recordAndAutoAdvanceWebSpringBracket(st.cubSpringDerby || {}, matchNum, winCraft);
      });
      showBanner(`Heat #${matchNum} won by Craft #${winCraft} ✓`);
    };
  });

  document.querySelectorAll('[data-v1820-de-reset]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1820-de-reset') || 'cub-de-bracket';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.cubSpringDerby = st.cubSpringDerby || { eventMode: 'RAINGUTTER_REGATTA', entries: [], matches: [] };
        st.cubSpringDerby.matches = [];
        st.cubSpringDerby.entries = (st.cubSpringDerby.entries || []).map((e) => ({ ...e, wins: 0, losses: 0 }));
      });
      showBanner('Reset Double-Elimination heats & W-L records ✓');
    };
  });

  document.querySelectorAll('[data-v1820-de-print]').forEach((btn) => {
    btn.onclick = () => {
      const html = V700.buildWebSpringDoubleEliminationBracketPrintHtml(appState);
      openPrintWindow(html, 'Allow popups to print the Landscape Double-Elimination Bracket PDF.');
    };
  });

  document.querySelectorAll('[data-v1820-fish-tab]').forEach((btn) => {
    btn.onclick = () => {
      window.__fahV1820FishTab = btn.getAttribute('data-v1820-fish-tab') || 'LONGEST';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'cub-fishing');
      render();
    };
  });

  document.querySelectorAll('[data-v1820-fish-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1820-fish-add') || 'cub-fishing';
      const unitLabel = document.querySelector(`[data-v1820-fish-unit="${dId}"]`)?.value.trim() || '';
      const anglerBibNumber = document.querySelector(`[data-v1820-fish-bib="${dId}"]`)?.value.trim() || '';
      const species = document.querySelector(`[data-v1820-fish-species="${dId}"]`)?.value || 'Bluegill / Sunfish';
      const rawLen = document.querySelector(`[data-v1820-fish-len="${dId}"]`)?.value || '8';
      const releasedAlive = document.querySelector(`[data-v1820-fish-rel="${dId}"]`)?.checked !== false;
      if (!unitLabel || !anglerBibNumber) {
        showBanner('Enter Unit # and Angler Bib # (Zero Youth PII).', true);
        return;
      }
      const lengthInches = V700.roundWebQuarterInch(rawLen);
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.fishingCatches = Array.isArray(st.fishingCatches) ? st.fishingCatches : [];
        st.fishingCatches.unshift({
          id: `fish-${Date.now()}`,
          activityId: '',
          unitLabel,
          anglerBibNumber,
          species,
          lengthInches,
          releasedAlive,
          loggedAtLabel: new Date().toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' }),
        });
      });
      showBanner(`Logged ${lengthInches.toFixed(2)}" ${species} for Bib #${anglerBibNumber} (${unitLabel}) ✓`);
    };
  });

  document.querySelectorAll('[data-v1820-fish-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1820-fish-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'cub-fishing');
      ensureSignedInAndSave((st) => {
        st.fishingCatches = (st.fishingCatches || []).filter((c) => c.id !== id);
      });
    };
  });

  document.querySelectorAll('[data-v1820-fish-print]').forEach((btn) => {
    btn.onclick = () => {
      const html = V700.buildWebFishingDerbyStandingsPrintHtml(appState);
      openPrintWindow(html, 'Allow popups to print the Fishing Derby Standings PDF.');
    };
  });

  document.querySelectorAll('[data-v1820-mw-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1820-mw-add') || 'bsa-midway';
      const track = btn.getAttribute('data-v1820-track') || 'SCOUTS_BSA';
      const badgeOrAdventureTitle = document.querySelector(`[data-v1820-mw-title="${dId}"]`)?.value.trim() || '';
      if (!badgeOrAdventureTitle) {
        showBanner('Enter a Merit Badge or Cub Adventure title.', true);
        return;
      }
      const periodLabel = document.querySelector(`[data-v1820-mw-period="${dId}"]`)?.value.trim() || 'Period 1';
      const roomOrPavilion = document.querySelector(`[data-v1820-mw-room="${dId}"]`)?.value.trim() || 'Pavilion A';
      const capacitySeats = Math.max(1, Number(document.querySelector(`[data-v1820-mw-cap="${dId}"]`)?.value) || 16);
      const counselorName = document.querySelector(`[data-v1820-mw-counselor="${dId}"]`)?.value.trim() || '';
      const prerequisitesNote = document.querySelector(`[data-v1820-mw-prereq="${dId}"]`)?.value.trim() || '';
      const counselorYptCbcVerified = document.querySelector(`[data-v1820-mw-ypt="${dId}"]`)?.checked !== false;
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.midwayClassrooms = Array.isArray(st.midwayClassrooms) ? st.midwayClassrooms : [];
        st.midwayClassrooms.push({
          id: `mw-${Date.now()}`,
          activityId: '',
          track,
          badgeOrAdventureTitle,
          periodLabel,
          roomOrPavilion,
          counselorName,
          counselorYptCbcVerified,
          capacitySeats,
          prerequisitesNote,
          unitSeatAllocations: {},
        });
      });
      showBanner(`Added "${badgeOrAdventureTitle}" Midway classroom ✓`);
    };
  });

  document.querySelectorAll('[data-v1820-mw-alloc-btn]').forEach((btn) => {
    btn.onclick = () => {
      const classId = btn.getAttribute('data-v1820-mw-alloc-btn') || '';
      const dId = btn.getAttribute('data-v1820-drawer') || 'bsa-midway';
      const unitLabel = document.querySelector(`[data-v1820-mw-alloc-unit="${classId}"]`)?.value.trim() || '';
      const seats = Number(document.querySelector(`[data-v1820-mw-alloc-seats="${classId}"]`)?.value) || 0;
      if (!classId || !unitLabel) {
        showBanner('Enter Unit # to reserve or clear Midway seats.', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.midwayClassrooms = (st.midwayClassrooms || []).map((c) =>
          c.id === classId ? V700.allocateWebMidwayUnitSeats(c, unitLabel, seats) : c
        );
      });
      showBanner(seats > 0 ? `Allocated ${seats} seat(s) for ${unitLabel} ✓` : `Cleared seats for ${unitLabel} ✓`);
    };
  });

  document.querySelectorAll('[data-v1820-mw-del]').forEach((btn) => {
    btn.onclick = () => {
      const classId = btn.getAttribute('data-v1820-mw-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'bsa-midway');
      ensureSignedInAndSave((st) => {
        st.midwayClassrooms = (st.midwayClassrooms || []).filter((c) => c.id !== classId);
      });
    };
  });

  document.querySelectorAll('[data-v1820-midway-print]').forEach((btn) => {
    btn.onclick = () => {
      const trackScope = btn.getAttribute('data-v1820-midway-print') || '';
      const html = V700.buildWebMidwayClassroomCatalogPrintHtml(appState, trackScope);
      openPrintWindow(html, 'Allow popups to print the Midway Classroom Catalog PDF.');
    };
  });

  onId('v1820AddCampfireBtn', () => {
    const title = document.getElementById('v1820CfTitleInput')?.value.trim() || '';
    if (!title) {
      showBanner('Enter a skit, song, or ceremony title.', true);
      return;
    }
    const itemKind = document.getElementById('v1820CfKindSel')?.value || 'UNIT_SKIT';
    const unitLabel = document.getElementById('v1820CfUnitInput')?.value.trim() || '';
    const notesOrProps = document.getElementById('v1820CfNotesInput')?.value.trim() || '';
    const screenedApproved = document.getElementById('v1820CfScreenedChk')?.checked !== false;
    keepOnlyDrawerOpen('bsa-campfire');
    ensureSignedInAndSave((st) => {
      st.campfireProgram = Array.isArray(st.campfireProgram) ? st.campfireProgram : [];
      st.campfireProgram.push({
        id: `cf-${Date.now()}`,
        activityId: '',
        orderIndex: st.campfireProgram.length + 1,
        itemKind,
        unitLabel,
        title,
        notesOrProps,
        screenedApproved,
        performedDone: false,
      });
    });
    showBanner(`Added "${title}" to Evening Campfire lineup ✓`);
  });

  document.querySelectorAll('[data-v1820-cf-move]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1820-cf-id') || '';
      const dir = Number(btn.getAttribute('data-v1820-cf-move')) || -1;
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'bsa-campfire');
      ensureSignedInAndSave((st) => {
        st.campfireProgram = V700.moveWebCampfireProgramItem(st.campfireProgram || [], id, dir);
      });
    };
  });

  document.querySelectorAll('[data-v1820-cf-screen]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1820-cf-screen') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'bsa-campfire');
      ensureSignedInAndSave((st) => {
        st.campfireProgram = (st.campfireProgram || []).map((x) =>
          x.id === id ? { ...x, screenedApproved: x.screenedApproved === false } : x
        );
      });
    };
  });

  document.querySelectorAll('[data-v1820-cf-done]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1820-cf-done') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'bsa-campfire');
      ensureSignedInAndSave((st) => {
        st.campfireProgram = (st.campfireProgram || []).map((x) =>
          x.id === id ? { ...x, performedDone: !x.performedDone } : x
        );
      });
    };
  });

  document.querySelectorAll('[data-v1820-cf-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1820-cf-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'bsa-campfire');
      ensureSignedInAndSave((st) => {
        st.campfireProgram = (st.campfireProgram || [])
          .filter((x) => x.id !== id)
          .map((x, idx) => ({ ...x, orderIndex: idx + 1 }));
      });
    };
  });

  onId('v1820PrintCampfireScriptBtn', () => {
    const html = V700.buildWebCampfireEmceeScriptPrintHtml(appState);
    openPrintWindow(html, 'Allow popups to print the Campfire Emcee Script PDF.');
  });

  document.querySelectorAll('[data-v1820-cons-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1820-cons-add') || 'dist-conservation';
      const unitLabel = document.querySelector(`[data-v1820-cons-unit="${dId}"]`)?.value.trim() || '';
      const projectTitle = document.querySelector(`[data-v1820-cons-title="${dId}"]`)?.value.trim() || '';
      if (!unitLabel || !projectTitle) {
        showBanner('Enter Unit # and Service Project title.', true);
        return;
      }
      const projectDate = document.querySelector(`[data-v1820-cons-date="${dId}"]`)?.value || new Date().toISOString().slice(0, 10);
      const volunteerHours = Math.max(0, Math.round(Number(document.querySelector(`[data-v1820-cons-hrs="${dId}"]`)?.value) || 0));
      const trailFeetCleared = Math.max(0, Math.round(Number(document.querySelector(`[data-v1820-cons-trail="${dId}"]`)?.value) || 0));
      const trashLbsRemoved = Math.max(0, Number(document.querySelector(`[data-v1820-cons-trash="${dId}"]`)?.value) || 0);
      const treesPlanted = Math.max(0, Math.round(Number(document.querySelector(`[data-v1820-cons-trees="${dId}"]`)?.value) || 0));
      const foodDriveItems = Math.max(0, Math.round(Number(document.querySelector(`[data-v1820-cons-food="${dId}"]`)?.value) || 0));
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.conservationLogs = Array.isArray(st.conservationLogs) ? st.conservationLogs : [];
        st.conservationLogs.unshift({
          id: `cons-${Date.now()}`,
          activityId: '',
          projectTitle,
          unitLabel,
          projectDate,
          trailFeetCleared,
          trashLbsRemoved,
          treesPlanted,
          foodDriveItems,
          volunteerHours,
        });
      });
      showBanner(`Logged Conservation & Good-Turn Service for ${unitLabel} ✓`);
    };
  });

  document.querySelectorAll('[data-v1820-cons-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1820-cons-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1820-drawer') || 'dist-conservation');
      ensureSignedInAndSave((st) => {
        st.conservationLogs = (st.conservationLogs || []).filter((x) => x.id !== id);
      });
    };
  });

  document.querySelectorAll('[data-v1820-cons-print]').forEach((btn) => {
    btn.onclick = () => {
      const html = V700.buildWebConservationCertificatesPrintHtml(appState);
      openPrintWindow(html, 'Allow popups to print Unit Conservation & Good-Turn Service Certificates PDF.');
    };
  });

  // =========================================================================
  // v18.3.0 — 5-DAY DISTRICT DAY CAMP DIRECTOR & SHORT-TERM CAMP (NCAP) HANDLERS
  // =========================================================================
  document.querySelectorAll('[data-v1830-camp-day]').forEach((btn) => {
    btn.onclick = () => {
      const code = btn.getAttribute('data-v1830-camp-day') || 'MON';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1830-drawer') || 'camp-5day-plan');
      ensureSignedInAndSave((st) => {
        st.dayCampWeekPlan = { ...(st.dayCampWeekPlan || V700.buildDefaultWebDayCampWeekPlan()), activeDayCode: code };
      });
    };
  });

  onId('v1830SaveDayPlanBtn', () => {
    const campTitle = document.getElementById('v1830CampTitleInput')?.value.trim() || 'Frontier District Day Camp';
    const dailyTheme = document.getElementById('v1830CampThemeInput')?.value.trim() || '';
    const tradingPostWindow = document.getElementById('v1830CampTradingInput')?.value.trim() || '11:30 AM – 12:30 PM';
    const lunchShiftPlan = document.getElementById('v1830CampLunchInput')?.value.trim() || 'Shift A 11:45 AM • Shift B 12:15 PM';
    const rangeRelayFocus = document.getElementById('v1830CampRangeInput')?.value.trim() || 'Archery Bays 1–4 • BB Bays 1–4 • Slingshot';
    const specialNotes = V700.scrubWebZeroPiiText(document.getElementById('v1830CampNotesInput')?.value || '');
    keepOnlyDrawerOpen('camp-5day-plan');
    let dayLbl = 'Monday';
    ensureSignedInAndSave((st) => {
      const base = st.dayCampWeekPlan || V700.buildDefaultWebDayCampWeekPlan();
      const code = base.activeDayCode || 'MON';
      dayLbl = V700.labelWebCampWeekday(code, true);
      const curDay = V700.getWebCampDayPlan(base, code);
      st.dayCampWeekPlan = V700.upsertWebDayCampDailyPlan(
        { ...base, campTitle },
        { ...curDay, dailyTheme, tradingPostWindow, lunchShiftPlan, rangeRelayFocus, specialNotes }
      );
    });
    showBanner(`Saved ${dayLbl} Day Camp Plan ✓`);
  });

  onId('v1830AddDenWalkerBtn', () => {
    const denGroupLabel = V700.scrubWebZeroPiiText(document.getElementById('v1830DwGroupInput')?.value || '');
    const colorBand = document.getElementById('v1830DwColorInput')?.value.trim() || 'Gold';
    const walkerAdultName = document.getElementById('v1830DwAdult1Input')?.value.trim() || '';
    const twoDeepPartnerName = document.getElementById('v1830DwAdult2Input')?.value.trim() || '';
    const yptVerified = document.getElementById('v1830DwYptChk')?.checked !== false;
    if (!denGroupLabel || !walkerAdultName) {
      showBanner('Enter Den Group and Lead Adult Den Walker (Zero Youth PII).', true);
      return;
    }
    keepOnlyDrawerOpen('camp-5day-plan');
    ensureSignedInAndSave((st) => {
      const base = st.dayCampWeekPlan || V700.buildDefaultWebDayCampWeekPlan();
      const code = base.activeDayCode || 'MON';
      const curDay = V700.getWebCampDayPlan(base, code);
      st.dayCampWeekPlan = V700.upsertWebDayCampDailyPlan(base, {
        ...curDay,
        denWalkerAssignments: [
          ...curDay.denWalkerAssignments,
          {
            id: `dw-${Date.now()}`,
            denGroupLabel,
            walkerAdultName,
            twoDeepPartnerName,
            yptVerified,
            colorBand,
          },
        ],
      });
    });
    showBanner(`Assigned 2-Deep Den Walker for ${denGroupLabel} ✓`);
  });

  document.querySelectorAll('[data-v1830-del-walker]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1830-del-walker') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1830-drawer') || 'camp-5day-plan');
      ensureSignedInAndSave((st) => {
        const base = st.dayCampWeekPlan || V700.buildDefaultWebDayCampWeekPlan();
        const code = base.activeDayCode || 'MON';
        const curDay = V700.getWebCampDayPlan(base, code);
        st.dayCampWeekPlan = V700.upsertWebDayCampDailyPlan(base, {
          ...curDay,
          denWalkerAssignments: curDay.denWalkerAssignments.filter((w) => w.id !== id),
        });
      });
    };
  });

  onId('v1830PrintCampCrierBtn', () => {
    const html = V700.buildWebDailyCampCrierBriefingPrintHtml(
      appState,
      generateStationRotationGrid(appState.rotationConfig)
    );
    openPrintWindow(html, 'Allow popups to print the 1-Page Daily Camp Crier Staff Morning Briefing PDF.');
  });

  onId('v1830Print5DayMatrixBtn', () => {
    const html = V700.buildWeb5DayMasterCampMatrixPrintHtml(
      appState,
      generateStationRotationGrid(appState.rotationConfig)
    );
    openPrintWindow(html, 'Allow popups to print the 5-Day Master Den-Walker & Theme Matrix PDF.');
  });

  onId('v1830AddParityBtn', () => {
    const denOrPackLabel = V700.scrubWebZeroPiiText(document.getElementById('v1830ParDenInput')?.value || '');
    if (!denOrPackLabel) {
      showBanner('Enter a Den or Pack group label (Zero Youth PII).', true);
      return;
    }
    const morningYouthCount = Math.max(0, Math.round(Number(document.getElementById('v1830ParAmY')?.value) || 0));
    const morningAdultCount = Math.max(0, Math.round(Number(document.getElementById('v1830ParAmA')?.value) || 0));
    const earlyReleaseYouthCount = Math.max(0, Math.round(Number(document.getElementById('v1830ParEarlyY')?.value) || 0));
    const afternoonDismissedYouthCount = Math.max(0, Math.round(Number(document.getElementById('v1830ParPmY')?.value) || 0));
    const earlyReleaseLogNote = V700.scrubWebZeroPiiText(document.getElementById('v1830ParNoteInput')?.value || '');
    keepOnlyDrawerOpen('camp-den-parity');
    ensureSignedInAndSave((st) => {
      const code = String(st.dayCampWeekPlan?.activeDayCode || 'MON').toUpperCase();
      st.dayCampParityLogs = (st.dayCampParityLogs || []).filter(
        (x) => !(String(x.dayCode).toUpperCase() === code && String(x.denOrPackLabel).toLowerCase() === denOrPackLabel.toLowerCase())
      );
      st.dayCampParityLogs.unshift({
        id: `par-${Date.now()}`,
        dayCode: code,
        denOrPackLabel,
        morningYouthCount,
        morningAdultCount,
        earlyReleaseYouthCount,
        earlyReleaseLogNote,
        afternoonDismissedYouthCount,
        afternoonAdultsPresent: morningAdultCount,
        healthOfficerVerified: earlyReleaseYouthCount === 0 || Boolean(earlyReleaseLogNote),
        updatedAtLabel: new Date().toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' }),
      });
    });
    showBanner(`Saved Den Headcount Parity for ${denOrPackLabel} ✓`);
  });

  document.querySelectorAll('[data-v1830-par-match]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1830-par-match') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1830-drawer') || 'camp-den-parity');
      ensureSignedInAndSave((st) => {
        st.dayCampParityLogs = (st.dayCampParityLogs || []).map((r) => {
          if (r.id !== id) return r;
          const exp = Math.max(0, (Number(r.morningYouthCount) || 0) - (Number(r.earlyReleaseYouthCount) || 0));
          return {
            ...r,
            afternoonDismissedYouthCount: exp,
            updatedAtLabel: new Date().toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' }),
          };
        });
      });
      showBanner('Afternoon dismissal headcount verified in parity ✓');
    };
  });

  document.querySelectorAll('[data-v1830-par-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1830-par-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1830-drawer') || 'camp-den-parity');
      ensureSignedInAndSave((st) => {
        st.dayCampParityLogs = (st.dayCampParityLogs || []).filter((r) => r.id !== id);
      });
    };
  });

  onId('v1830PrintParityBtn', () => {
    const html = V700.buildWebDailyDenParityAuditPrintHtml(appState);
    openPrintWindow(html, 'Allow popups to print the Daily Den Headcount Parity Audit PDF.');
  });

  const fireWebHydrationBellNow = () => {
    V700.ringWebPeriodBellChime();
    let speech = '';
    ensureSignedInAndSave((st) => {
      const nextCfg = V700.ringWebHydrationBellAndRecord(st.hydrationBellConfig || {});
      st.hydrationBellConfig = nextCfg;
      speech = V700.buildWebHydrationBellPaCallout(nextCfg);
    });
    if (speech) speakBrowserPa(speech);
    showBanner('💧 Rang Mandatory Hydration & Shade-Break Bell + Web PA Callout ✓');
  };

  onId('v1830ApplyHiBtn', () => {
    const observedTempF = Math.min(125, Math.max(-10, Math.round(Number(document.getElementById('v1830HiTempInput')?.value) || 82)));
    const observedHumidityPct = Math.min(100, Math.max(5, Math.round(Number(document.getElementById('v1830HiHumInput')?.value) || 55)));
    const waterStationsNote = document.getElementById('v1830HiStationsInput')?.value.trim() || '5-Gal Igloos @ HQ Canopy, Archery Pavilion & Craft Shelter';
    const evalHi = V700.evaluateWebHeatIndexHydrationTier(observedTempF, observedHumidityPct);
    window.__fahHydrationRemSec = evalHi.recommendedIntervalMin * 60;
    keepOnlyDrawerOpen('camp-hydration-bell');
    ensureSignedInAndSave((st) => {
      st.hydrationBellConfig = {
        ...(st.hydrationBellConfig || {}),
        observedTempF,
        observedHumidityPct,
        intervalMinutes: evalHi.recommendedIntervalMin,
        shadeBreakMinutes: evalHi.mandatoryShadeMin,
        waterStationsNote,
      };
    });
    showBanner(`Heat Index ${evalHi.heatIndexF}°F (${evalHi.badge}) → ${evalHi.recommendedIntervalMin}m water-break bell ✓`);
  });

  onId('v1830RingHydrationNowBtn', () => {
    keepOnlyDrawerOpen('camp-hydration-bell');
    fireWebHydrationBellNow();
  });

  onId('v1830ToggleHydrationTimerBtn', () => {
    keepOnlyDrawerOpen('camp-hydration-bell');
    if (window.__fahHydrationTimerId) {
      clearInterval(window.__fahHydrationTimerId);
      window.__fahHydrationTimerId = null;
      render();
      return;
    }
    const intervalMin = Math.max(10, Number(appState.hydrationBellConfig?.intervalMinutes) || 30);
    if (!window.__fahHydrationRemSec || window.__fahHydrationRemSec <= 0) {
      window.__fahHydrationRemSec = intervalMin * 60;
    }
    window.__fahHydrationTimerId = setInterval(() => {
      window.__fahHydrationRemSec = Math.max(0, (Number(window.__fahHydrationRemSec) || 1) - 1);
      if (window.__fahHydrationRemSec <= 0) {
        window.__fahHydrationRemSec = (Math.max(10, Number(appState.hydrationBellConfig?.intervalMinutes) || 30)) * 60;
        fireWebHydrationBellNow();
      } else {
        const btn = document.getElementById('v1830ToggleHydrationTimerBtn');
        if (btn) btn.textContent = `⏸ Pause Timer (${V700.formatWebDurationMmSs(window.__fahHydrationRemSec)})`;
      }
    }, 1000);
    render();
  });

  onId('v1830AddRationBtn', () => {
    const category = document.getElementById('v1830RatCatSel')?.value || 'CRAFT_KITS';
    const itemName = document.getElementById('v1830RatNameInput')?.value.trim() || '';
    const totalWeekStock = Math.max(1, Math.round(Number(document.getElementById('v1830RatQtyInput')?.value) || 100));
    const unitOfMeasure = document.getElementById('v1830RatUnitInput')?.value.trim() || 'kits';
    if (!itemName) {
      showBanner('Enter a craft kit, range target, or program supply name.', true);
      return;
    }
    keepOnlyDrawerOpen('camp-rations');
    ensureSignedInAndSave((st) => {
      st.campSupplyRations = Array.isArray(st.campSupplyRations) ? st.campSupplyRations : [];
      st.campSupplyRations.unshift({
        id: `rat-${Date.now()}`,
        itemName,
        category,
        unitOfMeasure,
        totalWeekStock,
        activeDays: ['MON', 'TUE', 'WED', 'THU', 'FRI'],
        consumedByDay: {},
      });
    });
    showBanner(`Added "${itemName}" (${Math.max(1, Math.round(totalWeekStock / 5))} ${unitOfMeasure}/day Mon–Fri) ✓`);
  });

  document.querySelectorAll('[data-v1830-rat-use]').forEach((inp) => {
    inp.onchange = () => {
      const id = inp.getAttribute('data-v1830-rat-use') || '';
      const dayCode = inp.getAttribute('data-v1830-day') || 'MON';
      const used = Math.max(0, Math.round(Number(inp.value) || 0));
      keepOnlyDrawerOpen(inp.getAttribute('data-v1830-drawer') || 'camp-rations');
      ensureSignedInAndSave((st) => {
        st.campSupplyRations = (st.campSupplyRations || []).map((it) =>
          it.id === id ? V700.recordWebDailyRationUsage(it, dayCode, used) : it
        );
      });
    };
  });

  document.querySelectorAll('[data-v1830-rat-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1830-rat-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1830-drawer') || 'camp-rations');
      ensureSignedInAndSave((st) => {
        st.campSupplyRations = (st.campSupplyRations || []).filter((it) => it.id !== id);
      });
    };
  });

  document.querySelectorAll('[data-v1830-ncap-status]').forEach((btn) => {
    btn.onclick = () => {
      const status = btn.getAttribute('data-v1830-ncap-status') || 'IN_PREP';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1830-drawer') || 'camp-ncap');
      ensureSignedInAndSave((st) => {
        st.ncapReadiness = { ...(st.ncapReadiness || {}), councilAuthorizationStatus: status };
      });
    };
  });

  document.querySelectorAll('[data-v1830-ncap-save]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1830-ncap-save') || 'camp-ncap';
      const stcaLeadName = document.querySelector(`[data-v1830-ncap-stca="${dId}"]`)?.value.trim() || '';
      const stcaCertNumber = document.querySelector(`[data-v1830-ncap-cert="${dId}"]`)?.value.trim() || '';
      const stcaExpiresDate = document.querySelector(`[data-v1830-ncap-exp="${dId}"]`)?.value.trim() || '';
      const campHealthOfficerName = document.querySelector(`[data-v1830-ncap-health="${dId}"]`)?.value.trim() || '';
      const healthOfficerCredential = document.querySelector(`[data-v1830-ncap-hcred="${dId}"]`)?.value.trim() || 'EMT / RN / Physician / WFA';
      const rangeDirectorSummary = document.querySelector(`[data-v1830-ncap-range="${dId}"]`)?.value.trim() || '';
      const writtenPlanNotes = V700.scrubWebZeroPiiText(document.querySelector(`[data-v1830-ncap-notes="${dId}"]`)?.value || '');
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.ncapReadiness = {
          ...(st.ncapReadiness || {}),
          stcaLeadName,
          stcaCertNumber,
          stcaExpiresDate,
          campHealthOfficerName,
          healthOfficerCredential,
          rangeDirectorSummary,
          writtenPlanNotes,
        };
      });
      showBanner('Saved NCAP Short-Term & Day Camp Readiness Vault ✓');
    };
  });

  document.querySelectorAll('[data-v1830-ncap-chk]').forEach((cb) => {
    cb.onchange = () => {
      const stdId = cb.getAttribute('data-v1830-ncap-chk') || '';
      keepOnlyDrawerOpen(cb.getAttribute('data-v1830-drawer') || 'camp-ncap');
      ensureSignedInAndSave((st) => {
        const cur = new Set(st.ncapReadiness?.checkedStandardIds || []);
        if (cb.checked) cur.add(stdId);
        else cur.delete(stdId);
        st.ncapReadiness = { ...(st.ncapReadiness || {}), checkedStandardIds: [...cur] };
      });
    };
  });

  document.querySelectorAll('[data-v1830-ncap-print]').forEach((btn) => {
    btn.onclick = () => {
      const html = V700.buildWebNcapReadinessPacketPrintHtml(appState);
      openPrintWindow(html, 'Allow popups to print the Scouting America NCAP Readiness Packet PDF.');
    };
  });

  // =========================================================================
  // v19.0.0 — MAJOR PLATFORM UPGRADE I EVENT HANDLERS & LIVE HQ SSE SYNC
  // =========================================================================
  if (!window.__fahV1900AiProbed) {
    window.__fahV1900AiProbed = true;
    V700.detectWebBuiltInAiAvailability().then((res) => {
      window.__fahV1900AiEngineLabel = res.engineLabel;
    }).catch(() => {});
  }

  // Auto-join HQ Command Room if ?hqRoom=<CODE> was scanned
  if (hqRoomParam && !window.__fahV1900UrlRoomJoined) {
    window.__fahV1900UrlRoomJoined = true;
    appState.hqCommandRoom = {
      ...(appState.hqCommandRoom || V700.buildDefaultWebHqCommandRoom()),
      roomCode: hqRoomParam,
      myRole: V700.WEB_HQ_DEVICE_ROLES.some(([k]) => k === hqRoleParam) ? hqRoleParam : 'GATE_CHECKIN',
      myDeviceLabel: `${hqRoleParam} Mobile`,
      isRoomActive: true,
    };
    activeTab = 'FRONTIER_DISTRICT';
    activeStageByOrg.FRONTIER_DISTRICT = 'LIVE';
    keepOnlyDrawerOpen('dist-hq-room');
    setTimeout(() => connectOrRefreshHqRoomSse(), 30);
  }

  function connectOrRefreshHqRoomSse() {
    const rm = appState.hqCommandRoom || {};
    if (typeof BroadcastChannel !== 'undefined' && !window.__fahHqBroadcast) {
      window.__fahHqBroadcast = new BroadcastChannel('frontier-hq-room-v19');
      window.__fahHqBroadcast.onmessage = (ev) => {
        const msg = ev?.data;
        if (!msg || msg.roomCode !== (appState.hqCommandRoom?.roomCode || '')) return;
        if (msg.pulse && V700.applyWebHqRoomPulseToState(appState, msg.pulse)) {
          saveLocalCache();
          render();
          showBanner(`📡 [${escapeHtml(msg.pulse.role)}] ${escapeHtml(msg.pulse.summary)}`);
        }
      };
    }

    const desiredKey = rm.isRoomActive && rm.roomCode ? `${rm.roomCode}::${rm.myRole || 'CHAIR_HQ'}::${rm.roomPin || ''}` : '';
    if (window.__fahHqSseKey === desiredKey) return;
    if (window.__fahHqEventSource) {
      try { window.__fahHqEventSource.close(); } catch (_) {}
      window.__fahHqEventSource = null;
    }
    window.__fahHqSseKey = desiredKey;
    if (!desiredKey || typeof EventSource === 'undefined') return;

    const streamUrl = `/api/hq-room/${encodeURIComponent(rm.roomCode)}/stream?role=${encodeURIComponent(rm.myRole || 'CHAIR_HQ')}&device=${encodeURIComponent(rm.myDeviceLabel || 'HQ Device')}&pin=${encodeURIComponent(rm.roomPin || '')}`;
    try {
      const es = new EventSource(streamUrl);
      es.addEventListener('snapshot', (ev) => {
        try {
          const snap = JSON.parse(ev.data || '{}');
          window.__fahHqConnectedDevices = Array.isArray(snap.connectedDevices) ? snap.connectedDevices : [];
          let changed = false;
          (snap.pulses || []).slice().reverse().forEach((p) => {
            if (V700.applyWebHqRoomPulseToState(appState, p)) changed = true;
          });
          if (changed) saveLocalCache();
          render();
        } catch (_) {}
      });
      es.addEventListener('presence', (ev) => {
        try {
          const data = JSON.parse(ev.data || '{}');
          window.__fahHqConnectedDevices = Array.isArray(data.connectedDevices) ? data.connectedDevices : [];
          render();
        } catch (_) {}
      });
      es.addEventListener('pulse', (ev) => {
        try {
          const data = JSON.parse(ev.data || '{}');
          if (data.pulse && V700.applyWebHqRoomPulseToState(appState, data.pulse)) {
            saveLocalCache();
            render();
            showBanner(`📡 [${escapeHtml(data.pulse.role)}] ${escapeHtml(data.pulse.summary)}`);
          }
        } catch (_) {}
      });
      window.__fahHqEventSource = es;
    } catch (_) {}
  }

  connectOrRefreshHqRoomSse();

  const advanceLiveCommandBlock = (speakCallout = true) => {
    let nextP = 1;
    let speech = '';
    ensureSignedInAndSave((st) => {
      st.rotationConfig = st.rotationConfig || { activePeriodNumber: 1, blockMinutes: 25, stationNames: ['S1', 'S2', 'S3', 'S4'] };
      const totalP = Math.max(1, (st.rotationConfig.stationNames || []).length || 6);
      nextP = ((Number(st.rotationConfig.activePeriodNumber) || 1) % totalP) + 1;
      st.rotationConfig.activePeriodNumber = nextP;
      const blockSec = (Math.max(10, Number(st.rotationConfig.blockMinutes) || 25)) * 60;
      window.__fahLivePillRemSec = blockSec;
      st.liveCommandPill = { ...(st.liveCommandPill || {}), enabled: true, activeCountdownSec: blockSec };
      const slots = generateStationRotationGrid(st.rotationConfig);
      const sl = slots.find((s) => s.periodNumber === nextP);
      const assignTxt = (sl?.assignments || []).slice(0, 4).map((a) => `${a.group} to ${a.station}`).join(', ');
      speech = V700.buildWebPeriodTransitionSpeech(nextP, sl?.startClock || '', assignTxt);
    });
    V700.ringWebPeriodBellChime();
    if (speakCallout && speech) speakBrowserPa(speech);
    showBanner(`⏭ Advanced to Period ${nextP} + Rang Passing Bell ✓`);
  };

  onId('v1900PillToggleTimerBtn', () => {
    if (window.__fahLivePillTimerId) {
      clearInterval(window.__fahLivePillTimerId);
      window.__fahLivePillTimerId = null;
      render();
      return;
    }
    const blockSec = (Math.max(10, Number(appState.rotationConfig?.blockMinutes) || 25)) * 60;
    if (!window.__fahLivePillRemSec || window.__fahLivePillRemSec <= 0) {
      window.__fahLivePillRemSec = blockSec;
    }
    window.__fahLivePillTimerId = setInterval(() => {
      window.__fahLivePillRemSec = Math.max(0, (Number(window.__fahLivePillRemSec) || 1) - 1);
      if (window.__fahLivePillRemSec <= 0) {
        advanceLiveCommandBlock(true);
      } else {
        const clk = document.getElementById('v1900LivePillClock');
        if (clk) clk.textContent = `⏱️ ${V700.formatWebDurationMmSs(window.__fahLivePillRemSec)}`;
      }
    }, 1000);
    render();
  });

  onId('v1900PillNextBlockBtn', () => advanceLiveCommandBlock(true));
  onId('v1900PillRingBellBtn', () => {
    V700.ringWebPeriodBellChime();
    const curP = Number(appState.rotationConfig?.activePeriodNumber) || 1;
    const slots = generateStationRotationGrid(appState.rotationConfig);
    const sl = slots.find((s) => s.periodNumber === curP);
    speakBrowserPa(`Attention Frontier District! Active rotation Period ${curP} (${sl?.startClock || ''} to ${sl?.endClock || ''}).`);
    showBanner(`🔔 Rang Period ${curP} Bell + PA Callout ✓`);
  });
  onId('v1900PillDismissBtn', () => {
    if (window.__fahLivePillTimerId) {
      clearInterval(window.__fahLivePillTimerId);
      window.__fahLivePillTimerId = null;
    }
    ensureSignedInAndSave((st) => {
      st.liveCommandPill = { ...(st.liveCommandPill || {}), enabled: false };
    });
  });

  document.querySelectorAll('[data-v1900-toggle-pill]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-toggle-pill') || '';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const nextOn = !(st.liveCommandPill?.enabled);
        const blockSec = (Math.max(10, Number(st.rotationConfig?.blockMinutes) || 25)) * 60;
        if (nextOn && !window.__fahLivePillRemSec) window.__fahLivePillRemSec = blockSec;
        st.liveCommandPill = { enabled: nextOn, activeCountdownSec: blockSec };
      });
    };
  });

  document.querySelectorAll('[data-v1900-pill-reset]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-pill-reset') || '';
      keepOnlyDrawerOpen(dId);
      window.__fahLivePillRemSec = (Math.max(10, Number(appState.rotationConfig?.blockMinutes) || 25)) * 60;
      render();
      showBanner('Reset Live Command Pill countdown ✓');
    };
  });

  document.querySelectorAll('[data-v1900-pill-next]').forEach((btn) => {
    btn.onclick = () => {
      keepOnlyDrawerOpen(btn.getAttribute('data-v1900-pill-next') || '');
      advanceLiveCommandBlock(true);
    };
  });

  // 1. Hybrid On-Device AI Chair Co-Pilot Handlers
  document.querySelectorAll('[data-v1900-cp-mode]').forEach((sel) => {
    sel.onchange = () => {
      window.__fahV1900CoPilotMode = sel.value;
      keepOnlyDrawerOpen(sel.getAttribute('data-v1900-cp-mode') || '');
      render();
    };
  });
  document.querySelectorAll('[data-v1900-cp-act]').forEach((sel) => {
    sel.onchange = () => {
      window.__fahV1900CoPilotActId = sel.value;
    };
  });
  document.querySelectorAll('[data-v1900-cp-run]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v1900-cp-run') || 'dist-ai-copilot';
      const mode = document.querySelector(`[data-v1900-cp-mode="${dId}"]`)?.value || 'SCENARIO_AND_THEME';
      const actId = document.querySelector(`[data-v1900-cp-act="${dId}"]`)?.value || '';
      const prompt = document.querySelector(`[data-v1900-cp-prompt="${dId}"]`)?.value || '';
      window.__fahV1900CoPilotMode = mode;
      window.__fahV1900CoPilotActId = actId;
      window.__fahV1900CoPilotPrompt = prompt;
      btn.disabled = true;
      btn.textContent = '✨ Synthesizing (Zero-PII)...';
      const draft = await V700.runWebHybridChairCoPilot(appState, mode, prompt, actId);
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.aiCoPilotDrafts = [draft, ...(Array.isArray(st.aiCoPilotDrafts) ? st.aiCoPilotDrafts : [])].slice(0, 15);
      });
      showBanner(`🤖 Generated Zero-PII Co-Pilot Brief (${escapeHtml(draft.engineUsed)}) ✓`);
    };
  });
  document.querySelectorAll('[data-v1900-cp-adopt-rubric]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-cp-adopt-rubric') || 'dist-ai-copilot';
      const prompt = document.querySelector(`[data-v1900-cp-prompt="${dId}"]`)?.value || 'Frontier Co-Pilot Challenge';
      const actId = document.querySelector(`[data-v1900-cp-act="${dId}"]`)?.value || '';
      const track = activeTab === 'CUB_SCOUTS' ? 'CUB_SCOUTS' : activeTab === 'DAY_CAMP' ? 'DAY_CAMP' : 'SCOUTS_BSA';
      const comp = V700.buildWebCoPilotRubricObject(prompt, track, actId);
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.customCompetitions = [comp, ...(Array.isArray(st.customCompetitions) ? st.customCompetitions : [])];
      });
      showBanner(`🏆 Adopted 100-Pt Rubric "${escapeHtml(comp.title)}" into Live Scorecards ✓`);
    };
  });
  document.querySelectorAll('[data-v1900-cp-copy]').forEach((btn) => {
    btn.onclick = async () => {
      const id = btn.getAttribute('data-v1900-cp-copy') || '';
      const draft = (appState.aiCoPilotDrafts || []).find((d) => d.id === id);
      if (draft?.outputText) {
        await navigator.clipboard.writeText(draft.outputText).catch(() => {});
        showBanner('Copied Zero-PII Co-Pilot brief to clipboard ✓');
      }
    };
  });
  document.querySelectorAll('[data-v1900-cp-print]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1900-cp-print') || '';
      const draft = (appState.aiCoPilotDrafts || []).find((d) => d.id === id);
      if (draft) {
        openPrintWindow(V700.buildWebChairCoPilotPrintHtml(appState, draft), 'Allow popups to print the AI Chair Co-Pilot Brief PDF.');
      }
    };
  });
  document.querySelectorAll('[data-v1900-cp-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1900-cp-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1900-drawer') || 'dist-ai-copilot');
      ensureSignedInAndSave((st) => {
        st.aiCoPilotDrafts = (st.aiCoPilotDrafts || []).filter((d) => d.id !== id);
      });
    };
  });

  // 2. Multi-Device HQ Command Room Handlers
  document.querySelectorAll('[data-v1900-hq-toggle]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-hq-toggle') || 'dist-hq-room';
      const rawCode = (document.querySelector(`[data-v1900-hq-code="${dId}"]`)?.value || '').trim().toUpperCase().replace(/[^A-Z0-9-]/g, '');
      const roomCode = rawCode || appState.hqCommandRoom?.roomCode || V700.generateWebHqRoomCode();
      const roomPin = (document.querySelector(`[data-v1900-hq-pin="${dId}"]`)?.value || '1900').trim().slice(0, 12);
      const myRole = document.querySelector(`[data-v1900-hq-role="${dId}"]`)?.value || 'CHAIR_HQ';
      const myDeviceLabel = (document.querySelector(`[data-v1900-hq-dev="${dId}"]`)?.value || 'Chair HQ Console').trim();
      const nextActive = !(appState.hqCommandRoom?.isRoomActive && appState.hqCommandRoom?.roomCode === roomCode);
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.hqCommandRoom = {
          ...(st.hqCommandRoom || V700.buildDefaultWebHqCommandRoom()),
          roomCode,
          roomPin,
          myRole,
          myDeviceLabel,
          isRoomActive: nextActive,
        };
      });
      connectOrRefreshHqRoomSse();
      showBanner(nextActive ? `📡 Multi-Device HQ Room ${escapeHtml(roomCode)} LIVE (<300ms SSE)` : `Paused HQ Room ${escapeHtml(roomCode)}`);
    };
  });

  document.querySelectorAll('[data-v1900-pulse-send]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v1900-pulse-send') || 'dist-hq-room';
      const kind = document.querySelector(`[data-v1900-pulse-kind="${dId}"]`)?.value || 'GATE_ARRIVAL';
      const unitOrCraft = (document.querySelector(`[data-v1900-pulse-unit="${dId}"]`)?.value || '').trim();
      const numericVal = Number(document.querySelector(`[data-v1900-pulse-num="${dId}"]`)?.value) || 0;
      const note = (document.querySelector(`[data-v1900-pulse-note="${dId}"]`)?.value || '').trim();
      const rm = appState.hqCommandRoom || V700.buildDefaultWebHqCommandRoom();
      const roomCode = rm.roomCode || V700.generateWebHqRoomCode();
      const pulse = {
        id: `hq-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
        kind,
        role: rm.myRole || 'CHAIR_HQ',
        deviceLabel: rm.myDeviceLabel || 'Chair HQ Console',
        unitOrCraft,
        numericVal,
        summary: `${kind.replace(/_/g, ' ')}: ${unitOrCraft || 'HQ'}${numericVal ? ` (${numericVal})` : ''}${note ? ` — ${note}` : ''}`,
        pin: rm.roomPin || '',
        createdAtIso: new Date().toISOString(),
      };
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.hqCommandRoom = { ...(st.hqCommandRoom || rm), roomCode, isRoomActive: true };
        V700.applyWebHqRoomPulseToState(st, pulse);
      });
      window.__fahHqBroadcast?.postMessage({ roomCode, pulse });
      try {
        await fetch(`/api/hq-room/${encodeURIComponent(roomCode)}/events`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', 'X-HQ-Pin': rm.roomPin || '' },
          body: JSON.stringify(pulse),
        });
      } catch (_) {}
      connectOrRefreshHqRoomSse();
      showBanner(`🚀 Broadcasted ${escapeHtml(pulse.summary)} to HQ Room ${escapeHtml(roomCode)} ✓`);
    };
  });

  // 3. Interactive Offline GeoJSON / GPX Camp & Trail Map Handlers
  document.querySelectorAll('[data-v1900-map-hmsr]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-map-hmsr') || 'dist-trail-map';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.offlineTrailMap = V700.buildHmsrPresetTrailPack();
      });
      showBanner('🗺️ Loaded HMSR Offline Vector Camp & Trail Map Pack (7 Waypoints + Ridge Loop) ✓');
    };
  });
  document.querySelectorAll('[data-v1900-map-print]').forEach((btn) => {
    btn.onclick = () => {
      openPrintWindow(V700.buildWebCampTrailMapPrintHtml(appState), 'Allow popups to print the Offline Vector Camp & Trail Wayfinder Map PDF.');
    };
  });
  document.querySelectorAll('[data-v1900-map-from]').forEach((sel) => {
    sel.onchange = () => {
      keepOnlyDrawerOpen(sel.getAttribute('data-v1900-map-from') || '');
      ensureSignedInAndSave((st) => {
        st.offlineTrailMap = { ...(st.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap()), activeFromId: sel.value };
      });
    };
  });
  document.querySelectorAll('[data-v1900-map-to]').forEach((sel) => {
    sel.onchange = () => {
      keepOnlyDrawerOpen(sel.getAttribute('data-v1900-map-to') || '');
      ensureSignedInAndSave((st) => {
        st.offlineTrailMap = { ...(st.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap()), activeToId: sel.value };
      });
    };
  });
  document.querySelectorAll('[data-v1900-trail-svg]').forEach((svg) => {
    svg.onclick = (ev) => {
      const dId = svg.getAttribute('data-v1900-trail-svg') || 'dist-trail-map';
      const rect = svg.getBoundingClientRect();
      if (!rect.width || !rect.height) return;
      const sx = ((ev.clientX - rect.left) / rect.width) * 620;
      const sy = ((ev.clientY - rect.top) / rect.height) * 260;
      const proj = V700.projectWebTrailMapSvgCoords(appState.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap(), 620, 260);
      const { lat, lon } = proj.toLatLon(sx, sy);
      const nameInp = document.querySelector(`[data-v1900-wpt-name="${dId}"]`);
      const kindSel = document.querySelector(`[data-v1900-wpt-kind="${dId}"]`);
      const name = (nameInp?.value || '').trim() || `Station Pin ${(appState.offlineTrailMap?.waypoints || []).length + 1}`;
      const kind = kindSel?.value || 'YUKON_TOWN';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const tm = st.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap();
        const wpt = { id: `wpt-${Date.now()}`, name: V700.scrubWebTextForZeroPiiAi(name), kind, lat, lon, elevationFt: 740, notes: '' };
        tm.waypoints = [...(tm.waypoints || []), wpt];
        if (!tm.activeFromId) tm.activeFromId = wpt.id;
        else tm.activeToId = wpt.id;
        st.offlineTrailMap = tm;
      });
      showBanner(`📍 Dropped "${escapeHtml(name)}" (${lat.toFixed(4)}, ${lon.toFixed(4)}) ✓`);
    };
  });
  document.querySelectorAll('[data-v1900-wpt-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-wpt-add') || 'dist-trail-map';
      const name = (document.querySelector(`[data-v1900-wpt-name="${dId}"]`)?.value || '').trim();
      if (!name) {
        showBanner('Enter a station, campsite, water spigot, or EMS gate label first.', true);
        return;
      }
      const kind = document.querySelector(`[data-v1900-wpt-kind="${dId}"]`)?.value || 'YUKON_TOWN';
      const lat = Number(document.querySelector(`[data-v1900-wpt-lat="${dId}"]`)?.value) || 40.6350;
      const lon = Number(document.querySelector(`[data-v1900-wpt-lon="${dId}"]`)?.value) || -76.0280;
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const tm = st.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap();
        const wpt = { id: `wpt-${Date.now()}`, name: V700.scrubWebTextForZeroPiiAi(name), kind, lat, lon, elevationFt: 740, notes: '' };
        tm.waypoints = [...(tm.waypoints || []), wpt];
        if (!tm.activeFromId) tm.activeFromId = wpt.id;
        else tm.activeToId = wpt.id;
        st.offlineTrailMap = tm;
      });
      showBanner(`📍 Added Waypoint "${escapeHtml(name)}" ✓`);
    };
  });
  document.querySelectorAll('[data-v1900-wpt-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1900-wpt-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1900-drawer') || 'dist-trail-map');
      ensureSignedInAndSave((st) => {
        const tm = st.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap();
        tm.waypoints = (tm.waypoints || []).filter((w) => w.id !== id);
        st.offlineTrailMap = tm;
      });
    };
  });
  document.querySelectorAll('[data-v1900-map-clear]').forEach((btn) => {
    btn.onclick = () => {
      keepOnlyDrawerOpen(btn.getAttribute('data-v1900-map-clear') || 'dist-trail-map');
      ensureSignedInAndSave((st) => {
        st.offlineTrailMap = V700.buildDefaultWebOfflineTrailMap();
      });
    };
  });
  document.querySelectorAll('[data-v1900-map-import]').forEach((inp) => {
    inp.onchange = async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const dId = inp.getAttribute('data-v1900-map-import') || 'dist-trail-map';
      const raw = await file.text();
      try {
        const imported = file.name.toLowerCase().endsWith('.gpx') || raw.trim().startsWith('<')
          ? V700.parseWebGpxTrailMap(raw)
          : V700.parseWebGeoJsonTrailMap(raw);
        keepOnlyDrawerOpen(dId);
        ensureSignedInAndSave((st) => {
          const tm = st.offlineTrailMap || V700.buildDefaultWebOfflineTrailMap();
          tm.waypoints = [...(tm.waypoints || []), ...imported.waypoints];
          tm.trails = [...(tm.trails || []), ...imported.trails];
          if (!tm.activeFromId && tm.waypoints[0]) tm.activeFromId = tm.waypoints[0].id;
          if (!tm.activeToId && tm.waypoints[1]) tm.activeToId = tm.waypoints[1].id;
          st.offlineTrailMap = tm;
        });
        showBanner(`🗺️ Imported ${imported.waypoints.length} waypoint(s) & ${imported.trails.length} trail(s) from ${escapeHtml(file.name)} ✓`);
      } catch (err) {
        showBanner(`Could not parse GeoJSON/GPX file: ${err?.message || err}`, true);
      }
    };
  });
  document.querySelectorAll('[data-v1900-map-exp-geo]').forEach((btn) => {
    btn.onclick = () => {
      const json = V700.exportWebTrailMapToGeoJson(appState.offlineTrailMap || {});
      const blob = new Blob([json], { type: 'application/geo+json;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `frontier-camp-map-${new Date().toISOString().slice(0, 10)}.geojson`;
      a.click();
      URL.revokeObjectURL(url);
    };
  });
  document.querySelectorAll('[data-v1900-map-exp-gpx]').forEach((btn) => {
    btn.onclick = () => {
      const gpx = V700.exportWebTrailMapToGpx(appState.offlineTrailMap || {});
      const blob = new Blob([gpx], { type: 'application/gpx+xml;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `frontier-camp-map-${new Date().toISOString().slice(0, 10)}.gpx`;
      a.click();
      URL.revokeObjectURL(url);
    };
  });

  // 4. Smart Document, Flyer & Vendor Invoice OCR Table Importer Handlers
  document.querySelectorAll('[data-v1900-ocr-file]').forEach((inp) => {
    inp.onchange = async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const dId = inp.getAttribute('data-v1900-ocr-file') || '';
      window.__fahV1900OcrRaw = await file.text();
      keepOnlyDrawerOpen(dId);
      render();
    };
  });
  document.querySelectorAll('[data-v1900-ocr-act]').forEach((sel) => {
    sel.onchange = () => { window.__fahV1900OcrActId = sel.value; };
  });
  document.querySelectorAll('[data-v1900-ocr-parse]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-ocr-parse') || '';
      window.__fahV1900OcrRaw = document.querySelector(`[data-v1900-ocr-input="${dId}"]`)?.value || '';
      keepOnlyDrawerOpen(dId);
      render();
    };
  });
  document.querySelectorAll('[data-v1900-ocr-import]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-ocr-import') || '';
      const raw = document.querySelector(`[data-v1900-ocr-input="${dId}"]`)?.value || window.__fahV1900OcrRaw || '';
      const actId = document.querySelector(`[data-v1900-ocr-act="${dId}"]`)?.value || window.__fahV1900OcrActId || '';
      const parsed = V700.parseWebSmartDocumentTable(raw, appState.selectedCycleYear || 2027);
      let res = { addedExpenses: 0, addedDates: 0, addedTasks: 0 };
      window.__fahV1900OcrRaw = '';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        res = V700.importWebSmartDocSelectionIntoState(st, parsed, { targetActivityId: actId });
      });
      showBanner(`🧾 Imported ${res.addedExpenses} line-item receipt(s), ${res.addedDates} event date(s) & ${res.addedTasks} playbook task(s) ✓`);
    };
  });

  // 5. 48-Hour Dress Rehearsal Readiness Simulator Handlers
  document.querySelectorAll('[data-v1900-dr-act]').forEach((sel) => {
    sel.onchange = () => {
      window.__fahV1900DressActId = sel.value;
      keepOnlyDrawerOpen(sel.getAttribute('data-v1900-dr-act') || '');
      render();
    };
  });
  document.querySelectorAll('[data-v1900-dr-toggle-all]').forEach((btn) => {
    btn.onclick = () => {
      window.__fahV1900DressShowAll = !window.__fahV1900DressShowAll;
      keepOnlyDrawerOpen(btn.getAttribute('data-v1900-dr-toggle-all') || '');
      render();
    };
  });
  document.querySelectorAll('[data-v1900-dr-print]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1900-dr-print') || '';
      const actId = document.querySelector(`[data-v1900-dr-act="${dId}"]`)?.value || window.__fahV1900DressActId || '';
      openPrintWindow(V700.buildWebDressRehearsalPrintHtml(appState, actId), 'Allow popups to print the 48-Hour Dress Rehearsal 25-Point Flight-Check PDF.');
    };
  });

  // =========================================================================
  // v19.4.0 — TRACK TIMER / BALLOT / AWARDS, CROSS-COMMITTEE SYNERGY,
  //           FISCAL FORECASTER & CAMP-TRUCK / BILINGUAL / PA HANDLERS
  // =========================================================================
  const ingestElectronicTimerFrame = (rawFrame, dId = 'cub-timer-ballot') => {
    const lenFt = Number(document.querySelector(`[data-v1940-trk-len="${dId}"]`)?.value) || Number(appState.trackTimerAndBallot?.trackLengthFt) || 42;
    const scaleF = Number(document.querySelector(`[data-v1940-trk-scale="${dId}"]`)?.value) || Number(appState.trackTimerAndBallot?.scaleFactor) || 25;
    const parsed = V700.parseWebElectronicTrackTimerFrame(rawFrame, lenFt, scaleF);
    if (!parsed.lanes.length) {
      showBanner('Enter or stream valid lane finish times (e.g. L1=3.041s L2=3.088s L3=3.112s L4=3.195s).', true);
      return;
    }
    keepOnlyDrawerOpen(dId);
    let heatUpdatedNum = 0;
    ensureSignedInAndSave((st) => {
      st.trackTimerAndBallot = {
        ...(st.trackTimerAndBallot || V700.buildDefaultWebTrackTimerAndBallot()),
        trackLengthFt: parsed.trackLengthFt,
        scaleFactor: parsed.scaleFactor,
        timerProtocol: parsed.protocolDetected,
      };
      const heats = st.derbyAndCheckIn?.perfectNHeats || [];
      const targetHeat = heats.find((h) => !h.completed) || heats[heats.length - 1];
      if (targetHeat && Array.isArray(targetHeat.lanes)) {
        heatUpdatedNum = targetHeat.heatNumber;
        targetHeat.lanes = targetHeat.lanes.map((ln) => {
          const hit = parsed.lanes.find((p) => p.laneNumber === Number(ln.laneNumber));
          return hit
            ? { ...ln, elapsedSec: hit.elapsedSec, finishPlace: hit.finishPlace, scaleMph: hit.scaleMph }
            : ln;
        });
        targetHeat.completed = targetHeat.lanes.every((l) => Number(l.finishPlace) > 0);
        st.derbyAndCheckIn.heatsCompleted = heats.filter((h) => h.completed).length;
      }
    });
    const best = parsed.lanes.find((l) => l.finishPlace === 1) || parsed.lanes[0];
    showBanner(
      heatUpdatedNum
        ? `⚡ Heat #${heatUpdatedNum} ingested (${parsed.protocolDetected}) — Winner Lane ${best.laneNumber}: ${best.elapsedSec.toFixed(3)}s (${best.scaleMph} Scale MPH) ✓`
        : `⚡ Parsed ${parsed.lanes.length} lanes (${best.elapsedSec.toFixed(3)}s • ${best.scaleMph} Scale MPH) — build Perfect-N heats to auto-apply!`
    );
  };

  document.querySelectorAll('[data-v1940-apply-frame]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-apply-frame') || 'cub-timer-ballot';
      const raw = document.querySelector(`[data-v1940-timer-frame="${dId}"]`)?.value || '';
      ingestElectronicTimerFrame(raw, dId);
    };
  });

  document.querySelectorAll('[data-v1940-serial-connect]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v1940-serial-connect') || 'cub-timer-ballot';
      keepOnlyDrawerOpen(dId);
      if (window.__fahSerialPortConn) {
        await window.__fahSerialPortConn.disconnect();
        window.__fahSerialPortConn = null;
        showBanner('Disconnected USB WebSerial Pinewood Track Timer.');
        render();
        return;
      }
      try {
        window.__fahSerialPortConn = await V700.connectWebSerialPinewoodTimer((frame) => {
          ingestElectronicTimerFrame(frame, dId);
        });
        showBanner('🟢 Connected USB Electronic Pinewood Track Timer (9600 baud) — awaiting finish frames ✓');
        render();
      } catch (err) {
        showBanner(`USB Timer notice: ${err?.message || err}`, true);
      }
    };
  });

  document.querySelectorAll('[data-v1940-speed-cards]').forEach((btn) => {
    btn.onclick = () => {
      openPrintWindow(
        V700.buildWebTrackSpeedKeepsakePrintHtml(appState),
        'Allow popups to print Official Half-Page Track Speed & Scale MPH Keepsake Cards.'
      );
    };
  });

  document.querySelectorAll('[data-v1940-launch-awards-tv]').forEach((btn) => {
    btn.onclick = () => {
      gymTvMode = 'AWARDS_REVEAL';
      gymTvActive = true;
      render();
    };
  });

  document.querySelectorAll('[data-v1940-ballot-open]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v1940-ballot-open') || 'cub-timer-ballot';
      keepOnlyDrawerOpen(dId);
      const code = appState.trackTimerAndBallot?.ballotCode || V700.generateWebDerbyBallotCode();
      const cars = (appState.derbyAndCheckIn?.derbyCars || []).map((c) => ({
        carNumber: c.carNumber,
        unitLabel: c.unitLabel,
        rankLabel: c.rankLabel,
      }));
      ensureSignedInAndSave((st) => {
        st.trackTimerAndBallot = {
          ...(st.trackTimerAndBallot || V700.buildDefaultWebTrackTimerAndBallot()),
          ballotCode: code,
          ballotIsOpen: true,
        };
      });
      try {
        const res = await fetch(`/api/derby-ballot/${encodeURIComponent(code)}/sync`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ isOpen: true, eligibleCars: cars }),
        });
        if (res.ok) {
          const snap = await res.json();
          window.__fahHqBallotServerTallies = snap.tallies || null;
          render();
        }
      } catch (_) {}
      showBanner(`📲 Spectator People's Choice QR Ballot LIVE (${code}) ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-ballot-close]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v1940-ballot-close') || 'cub-timer-ballot';
      keepOnlyDrawerOpen(dId);
      const code = appState.trackTimerAndBallot?.ballotCode || '';
      ensureSignedInAndSave((st) => {
        st.trackTimerAndBallot = {
          ...(st.trackTimerAndBallot || V700.buildDefaultWebTrackTimerAndBallot()),
          ballotIsOpen: false,
        };
      });
      if (code) {
        fetch(`/api/derby-ballot/${encodeURIComponent(code)}/sync`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ isOpen: false }),
        }).catch(() => {});
      }
      showBanner('🔒 Locked Spectator People’s Choice Ballot for Closing Awards ✓');
    };
  });

  document.querySelectorAll('[data-v1940-hq-vote-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-hq-vote-add') || 'cub-timer-ballot';
      const cat = document.querySelector(`[data-v1940-hq-vote-cat="${dId}"]`)?.value || 'CRAFTSMANSHIP';
      const car = (document.querySelector(`[data-v1940-hq-vote-car="${dId}"]`)?.value || '').replace(/^#/, '').trim();
      if (!car) {
        showBanner('Enter a Car # to tally (Zero Youth PII).', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const cur = st.trackTimerAndBallot || V700.buildDefaultWebTrackTimerAndBallot();
        st.trackTimerAndBallot = {
          ...cur,
          localBallotVotes: V700.recordWebLocalDerbyBallotVote(
            cur.localBallotVotes || [],
            `hq-paper-${Date.now()}`,
            cat,
            car
          ),
        };
      });
      showBanner(`Tallied People's Choice vote for Car #${car} (${cat}) ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-speak-emcee]').forEach((btn) => {
    btn.onclick = () => {
      const deck = V700.buildWebClosingAwardsEmceeScript(appState, window.__fahHqBallotServerTallies || null);
      speakBrowserPa(deck.scriptText);
    };
  });

  document.querySelectorAll('[data-v1940-copy-emcee]').forEach((btn) => {
    btn.onclick = async () => {
      const deck = V700.buildWebClosingAwardsEmceeScript(appState, window.__fahHqBallotServerTallies || null);
      await navigator.clipboard?.writeText(deck.scriptText).catch(() => {});
      showBanner('Copied Closing Ceremony Emcee Script ✓');
    };
  });

  // Cross-Committee Synergy Handlers
  document.querySelectorAll('[data-v1940-oa-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-oa-add') || 'dist-cross-synergy';
      const role = (document.querySelector(`[data-v1940-oa-role="${dId}"]`)?.value || '').trim();
      const youth = Math.max(1, Math.round(Number(document.querySelector(`[data-v1940-oa-youth="${dId}"]`)?.value) || 4));
      const ad1 = (document.querySelector(`[data-v1940-oa-ad1="${dId}"]`)?.value || '').trim();
      const ad2 = (document.querySelector(`[data-v1940-oa-ad2="${dId}"]`)?.value || '').trim();
      if (!role) {
        showBanner('Enter an OA Lodge/Chapter ceremony or station role (Zero Youth PII).', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          oaYouthStaffBlocks: [
            {
              id: `oa-${Date.now()}`,
              stationOrCeremonyRole: role,
              aggregateYouthArrowmenCount: youth,
              adultAdviserPrimary: ad1,
              adultAdviserPartner: ad2,
              yptVerified: true,
            },
            ...(syn.oaYouthStaffBlocks || []),
          ],
        };
      });
      showBanner(`Logged Kittatinny OA Youth Crew (${role}) with 2-Deep check ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-oa-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1940-oa-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1940-drawer') || 'dist-cross-synergy');
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          oaYouthStaffBlocks: (syn.oaYouthStaffBlocks || []).filter((x) => x.id !== id),
        };
      });
    };
  });

  document.querySelectorAll('[data-v1940-trn-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-trn-add') || 'dist-cross-synergy';
      const courseCode = document.querySelector(`[data-v1940-trn-course="${dId}"]`)?.value || 'BALOO';
      const targetDate = document.querySelector(`[data-v1940-trn-date="${dId}"]`)?.value || '';
      const instructorOrLocation = (document.querySelector(`[data-v1940-trn-lead="${dId}"]`)?.value || '').trim() || 'HMSR Training Pavilion';
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          leaderTrainingBlocks: [
            { id: `trn-${Date.now()}`, courseCode, targetDate, instructorOrLocation },
            ...(syn.leaderTrainingBlocks || []),
          ],
        };
      });
      showBanner(`Co-scheduled ${courseCode} adult training block w/ Andrew Heizmann ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-trn-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1940-trn-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1940-drawer') || 'dist-cross-synergy');
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          leaderTrainingBlocks: (syn.leaderTrainingBlocks || []).filter((x) => x.id !== id),
        };
      });
    };
  });

  document.querySelectorAll('[data-v1940-bud-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-bud-add') || 'dist-cross-synergy';
      const hostUnit = (document.querySelector(`[data-v1940-bud-unit="${dId}"]`)?.value || '').trim() || 'Frontier Open House';
      const guestYouthCount = Math.max(0, Math.round(Number(document.querySelector(`[data-v1940-bud-youth="${dId}"]`)?.value) || 0));
      const joinInquiriesCount = Math.max(0, Math.round(Number(document.querySelector(`[data-v1940-bud-leads="${dId}"]`)?.value) || 0));
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          bringABuddyLogs: [
            { id: `bud-${Date.now()}`, hostUnit, guestYouthCount, guestParentCount: guestYouthCount, joinInquiriesCount },
            ...(syn.bringABuddyLogs || []),
          ],
        };
      });
      showBanner(`Logged aggregate Bring-a-Buddy turnout for ${hostUnit} ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-buddy-print]').forEach((btn) => {
    btn.onclick = () => {
      openPrintWindow(
        V700.buildWebBringABuddyWelcomePrintHtml(appState),
        'Allow popups to print the Bring-a-Buddy Welcome & BeAScout.org QR Sheet.'
      );
    };
  });

  document.querySelectorAll('[data-v1940-copy-rimby]').forEach((btn) => {
    btn.onclick = async () => {
      const radar = V700.computeWebCommissionerMissedYouRadar(appState);
      const txt = [
        `FRONTIER COMMISSIONER SUPPORTIVE UNIT OUTREACH BRIEF (Andrew Rimby)`,
        ...radar.missedUnits.map((u) => `• ${u.unitLabel}: ${u.outreachBrief}`),
      ].join('\n');
      await navigator.clipboard?.writeText(txt).catch(() => {});
      showBanner('Copied Commissioner Supportive Unit Outreach Brief ✓');
    };
  });

  document.querySelectorAll('[data-v1940-act-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-act-add') || 'dist-cross-synergy';
      const pillar = document.querySelector(`[data-v1940-act-pillar="${dId}"]`)?.value || 'ACTIVITIES';
      const title = (document.querySelector(`[data-v1940-act-title="${dId}"]`)?.value || '').trim();
      const dueDate = document.querySelector(`[data-v1940-act-due="${dId}"]`)?.value || '';
      if (!title) {
        showBanner('Enter a cross-committee action item.', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          crossChairActions: [
            { id: `xact-${Date.now()}`, pillar, title, dueDate, done: false },
            ...(syn.crossChairActions || []),
          ],
        };
      });
      showBanner('Added Cross-Chair District Committee action ✓');
    };
  });

  document.querySelectorAll('[data-v1940-act-toggle]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1940-act-toggle') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1940-drawer') || 'dist-cross-synergy');
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          crossChairActions: (syn.crossChairActions || []).map((a) => (a.id === id ? { ...a, done: !a.done } : a)),
        };
      });
    };
  });

  document.querySelectorAll('[data-v1940-act-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1940-act-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1940-drawer') || 'dist-cross-synergy');
      ensureSignedInAndSave((st) => {
        const syn = st.crossCommitteeSynergy || V700.buildDefaultWebCrossCommitteeSynergy();
        st.crossCommitteeSynergy = {
          ...syn,
          crossChairActions: (syn.crossChairActions || []).filter((a) => a.id !== id),
        };
      });
    };
  });

  // Fiscal Forecaster, 3-Tier Pricing, Campership Waivers & Audit Bundle Handlers
  document.querySelectorAll('[data-v1940-inf-save]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-inf-save') || 'hmc-fiscal-forecaster';
      const pct = Number(document.querySelector(`[data-v1940-inf-pct="${dId}"]`)?.value) || 4.0;
      const endYr = Number(document.querySelector(`[data-v1940-inf-end="${dId}"]`)?.value) || 2031;
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.fiscalForecastAndVault = {
          ...(st.fiscalForecastAndVault || V700.buildDefaultWebFiscalForecastAndVault()),
          annualInflationPct: pct,
          forecastThroughYear: endYr,
        };
      });
      showBanner(`Updated multi-year cost inflation model (${pct}%/yr through ${endYr}) ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-t3-save]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-t3-save') || 'hmc-fiscal-forecaster';
      const fixedCost = Number(document.querySelector(`[data-v1940-t3-fixed="${dId}"]`)?.value) || 0;
      const variablePerScout = Number(document.querySelector(`[data-v1940-t3-var="${dId}"]`)?.value) || 0;
      const expectedYouth = Math.max(1, Number(document.querySelector(`[data-v1940-t3-youth="${dId}"]`)?.value) || 100);
      const earlyFee = Number(document.querySelector(`[data-v1940-t3-early="${dId}"]`)?.value) || 0;
      const regularFee = Number(document.querySelector(`[data-v1940-t3-reg="${dId}"]`)?.value) || 0;
      const walkInFee = Number(document.querySelector(`[data-v1940-t3-walk="${dId}"]`)?.value) || 0;
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const cur = st.fiscalForecastAndVault || V700.buildDefaultWebFiscalForecastAndVault();
        st.fiscalForecastAndVault = {
          ...cur,
          threeTierModel: {
            ...(cur.threeTierModel || {}),
            fixedCost,
            variablePerScout,
            expectedYouth,
            earlyFee,
            regularFee,
            walkInFee,
          },
        };
      });
      showBanner('Updated 3-Tier Early-Bird / Regular / Walk-In Pricing Simulator ✓');
    };
  });

  document.querySelectorAll('[data-v1940-cw-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-cw-add') || 'hmc-fiscal-forecaster';
      const unitLabel = (document.querySelector(`[data-v1940-cw-unit="${dId}"]`)?.value || '').trim();
      const youthSpotsCovered = Math.max(1, Math.round(Number(document.querySelector(`[data-v1940-cw-spots="${dId}"]`)?.value) || 1));
      const feeWaivedPerSpotUsd = Math.max(0, Number(document.querySelector(`[data-v1940-cw-amt="${dId}"]`)?.value) || 0);
      const sponsorOrFundLabel = (document.querySelector(`[data-v1940-cw-fund="${dId}"]`)?.value || '').trim() || 'Council Campership (ext. 1216)';
      if (!unitLabel) {
        showBanner('Enter a Unit # for anonymous campership offset (Zero Youth PII).', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const cur = st.fiscalForecastAndVault || V700.buildDefaultWebFiscalForecastAndVault();
        st.fiscalForecastAndVault = {
          ...cur,
          campershipWaivers: [
            { id: `cw-${Date.now()}`, unitLabel, youthSpotsCovered, feeWaivedPerSpotUsd, sponsorOrFundLabel },
            ...(cur.campershipWaivers || []),
          ],
        };
      });
      showBanner(`Recorded anonymous campership waiver offset for ${unitLabel} ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-cw-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1940-cw-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1940-drawer') || 'hmc-fiscal-forecaster');
      ensureSignedInAndSave((st) => {
        const cur = st.fiscalForecastAndVault || V700.buildDefaultWebFiscalForecastAndVault();
        st.fiscalForecastAndVault = {
          ...cur,
          campershipWaivers: (cur.campershipWaivers || []).filter((x) => x.id !== id),
        };
      });
    };
  });

  document.querySelectorAll('[data-v1940-print-audit-bundle]').forEach((btn) => {
    btn.onclick = () => {
      openPrintWindow(
        V700.buildWebIndexedCouncilFiscalAuditBundleHtml(appState),
        'Allow popups to print the Indexed Beaver Service Center Council Fiscal Audit Bundle PDF.'
      );
    };
  });

  // Camp-Truck Cockpit, PA Soundboard, Watch 4 Tactile Signatures, Bilingual Guide & Adaptive Access
  document.querySelectorAll('[data-v1940-toggle-14pt]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-toggle-14pt') || '';
      if (dId) keepOnlyDrawerOpen(dId);
      let nextOn = false;
      ensureSignedInAndSave((st) => {
        const cur = st.accessibilityAndCockpit || V700.buildDefaultWebAccessibilityAndCockpit();
        nextOn = !cur.largePrintPdfEnabled;
        st.accessibilityAndCockpit = { ...cur, largePrintPdfEnabled: nextOn };
      });
      showBanner(nextOn ? '🔎 14pt WCAG AAA Large-Print Outdoor Mode Enabled ✓' : 'Standard print sizing restored.');
    };
  });

  document.querySelectorAll('[data-v1940-open-cockpit]').forEach((btn) => {
    btn.onclick = () => openCampTruckCockpitModal();
  });

  document.querySelectorAll('[data-v1940-pa-preset]').forEach((btn) => {
    btn.onclick = () => {
      const code = btn.getAttribute('data-v1940-pa-preset') || '';
      const entry = V700.WEB_PA_SOUNDBOARD_ANNOUNCEMENTS.find(([c]) => c === code);
      if (!entry) return;
      V700.ringWebPeriodBellChime();
      setTimeout(() => speakBrowserPa(entry[2]), 420);
      showBanner(`📢 PA Broadcast: ${entry[1]} ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-test-haptic]').forEach((btn) => {
    btn.onclick = () => {
      const code = btn.getAttribute('data-v1940-test-haptic') || 'SCORE_SUBMITTED';
      const sig = V700.WEB_WATCH4_TACTILE_SIGNATURES.find((s) => s.code === code) || V700.WEB_WATCH4_TACTILE_SIGNATURES[0];
      if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
        try { navigator.vibrate(sig.patternMs); } catch (_) {}
      }
      keepOnlyDrawerOpen(btn.getAttribute('data-v1940-drawer') || '');
      ensureSignedInAndSave((st) => {
        st.accessibilityAndCockpit = {
          ...(st.accessibilityAndCockpit || V700.buildDefaultWebAccessibilityAndCockpit()),
          lastTactileSignatureCode: sig.code,
        };
      });
      showBanner(`⌚ Tactile Signature Armed: ${sig.label} (${sig.description}) ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-bi-act]').forEach((sel) => {
    sel.onchange = () => {
      window.__fahV1940BilingualActId = sel.value;
    };
  });

  document.querySelectorAll('[data-v1940-print-bilingual]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-print-bilingual') || '';
      const actId = document.querySelector(`[data-v1940-bi-act="${dId}"]`)?.value || window.__fahV1940BilingualActId || '';
      const esNote = (document.querySelector(`[data-v1940-bi-es-note="${dId}"]`)?.value || '').trim();
      if (esNote !== (appState.accessibilityAndCockpit?.bilingualSpanishNotes || '')) {
        appState.accessibilityAndCockpit = {
          ...(appState.accessibilityAndCockpit || V700.buildDefaultWebAccessibilityAndCockpit()),
          bilingualSpanishNotes: esNote,
        };
        saveLocalCache();
      }
      openPrintWindow(
        V700.buildWebBilingualParentWelcomeGuidePrintHtml(appState, actId),
        'Allow popups to print the Bilingual (English + Español) Parent Welcome & Packing Guide PDF.'
      );
    };
  });

  document.querySelectorAll('[data-v1940-az-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v1940-az-add') || '';
      const zoneName = (document.querySelector(`[data-v1940-az-name="${dId}"]`)?.value || '').trim();
      const wheelchairAccessible = document.querySelector(`[data-v1940-az-wc="${dId}"]`)?.checked !== false;
      const isSensoryQuietZone = Boolean(document.querySelector(`[data-v1940-az-quiet="${dId}"]`)?.checked);
      if (!zoneName) {
        showBanner('Enter an accessible station, parking, or sensory-quiet zone name.', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const cur = st.accessibilityAndCockpit || V700.buildDefaultWebAccessibilityAndCockpit();
        st.accessibilityAndCockpit = {
          ...cur,
          adaptiveZones: [
            { id: `az-${Date.now()}`, zoneName, wheelchairAccessible, isSensoryQuietZone },
            ...(cur.adaptiveZones || []),
          ],
        };
      });
      showBanner(`Added adaptive / sensory hospitality zone "${zoneName}" ✓`);
    };
  });

  document.querySelectorAll('[data-v1940-az-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v1940-az-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v1940-drawer') || '');
      ensureSignedInAndSave((st) => {
        const cur = st.accessibilityAndCockpit || V700.buildDefaultWebAccessibilityAndCockpit();
        st.accessibilityAndCockpit = {
          ...cur,
          adaptiveZones: (cur.adaptiveZones || []).filter((z) => z.id !== id),
        };
      });
    };
  });

  // =========================================================================
  // v20.0.0 — FEDERATION HUB, PUBLIC EVENT MICRO-SITE, FULL-YEAR ROLLOVER,
  // EXECUTIVE ANNUAL REPORT, SHA-256 CAPSULE VAULT & DUAL-PANE WAR-ROOM
  // =========================================================================

  document.querySelectorAll('[data-v2000-fed-save]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v2000-fed-save') || 'hmc-fed-portal';
      const jointEventTitle = (document.querySelector(`[data-v2000-fed-title="${dId}"]`)?.value || '').trim();
      const jointTargetDate = (document.querySelector(`[data-v2000-fed-date="${dId}"]`)?.value || '').trim();
      const frontierExpectedYouth = Math.max(0, Math.round(Number(document.querySelector(`[data-v2000-fed-fy="${dId}"]`)?.value) || 0));
      const blackRockExpectedYouth = Math.max(0, Math.round(Number(document.querySelector(`[data-v2000-fed-bry="${dId}"]`)?.value) || 0));
      const councilAtLargeYouth = Math.max(0, Math.round(Number(document.querySelector(`[data-v2000-fed-cy="${dId}"]`)?.value) || 0));
      const sharedBudgetUsd = Math.max(0, Number(document.querySelector(`[data-v2000-fed-budget="${dId}"]`)?.value) || 0);
      const frontierCupPoints = Math.max(0, Math.round(Number(document.querySelector(`[data-v2000-fed-fpts="${dId}"]`)?.value) || 0));
      const blackRockCupPoints = Math.max(0, Math.round(Number(document.querySelector(`[data-v2000-fed-brpts="${dId}"]`)?.value) || 0));
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const cur = { ...V700.buildDefaultWebCouncilFederationHub(), ...(st.councilFederation || {}) };
        st.councilFederation = {
          ...cur,
          jointEventTitle,
          jointTargetDate,
          frontierExpectedYouth,
          blackRockExpectedYouth,
          councilAtLargeYouth,
          sharedBudgetUsd,
          frontierCupPoints,
          blackRockCupPoints,
        };
      });
      showBanner('Saved Multi-District Federation turnout, proportional cost split & Council Cup points ✓');
    };
  });

  document.querySelectorAll('[data-v2000-sc-add]').forEach((btn) => {
    btn.onclick = () => {
      const dId = btn.getAttribute('data-v2000-sc-add') || 'hmc-fed-portal';
      const subCampName = (document.querySelector(`[data-v2000-sc-name="${dId}"]`)?.value || '').trim();
      const hostDistrict = document.querySelector(`[data-v2000-sc-dist="${dId}"]`)?.value || 'Frontier District';
      const leadOwner = (document.querySelector(`[data-v2000-sc-lead="${dId}"]`)?.value || '').trim();
      if (!subCampName) {
        showBanner('Enter a sub-camp, range, or station name first.', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const cur = { ...V700.buildDefaultWebCouncilFederationHub(), ...(st.councilFederation || {}) };
        st.councilFederation = {
          ...cur,
          subCampAssignments: [
            { id: `sc-${Date.now()}`, subCampName, hostDistrict, leadOwner },
            ...(cur.subCampAssignments || []),
          ],
        };
      });
      showBanner(`Assigned "${subCampName}" to ${hostDistrict} ✓`);
    };
  });

  document.querySelectorAll('[data-v2000-sc-del]').forEach((btn) => {
    btn.onclick = () => {
      const id = btn.getAttribute('data-v2000-sc-del') || '';
      keepOnlyDrawerOpen(btn.getAttribute('data-v2000-drawer') || 'hmc-fed-portal');
      ensureSignedInAndSave((st) => {
        const cur = { ...V700.buildDefaultWebCouncilFederationHub(), ...(st.councilFederation || {}) };
        st.councilFederation = {
          ...cur,
          subCampAssignments: (cur.subCampAssignments || []).filter((s) => s.id !== id),
        };
      });
    };
  });

  document.querySelectorAll('[data-v2000-print-fed]').forEach((btn) => {
    btn.onclick = () => {
      openPrintWindow(
        V700.buildWebJointFederationPacketPrintHtml(appState),
        'Allow popups to print the Hawk Mountain Council Multi-District Federation Compact PDF.'
      );
    };
  });

  document.querySelectorAll('[data-v2000-portal-pub]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v2000-portal-pub') || 'hmc-fed-portal';
      const actId = document.querySelector(`[data-v2000-portal-act="${dId}"]`)?.value || '';
      const rawSlug = document.querySelector(`[data-v2000-portal-slug="${dId}"]`)?.value || '';
      const payload = V700.buildWebPublicEventPortalPayload(appState, actId, rawSlug, true);
      try {
        const res = await fetch(`/api/event-portal/${encodeURIComponent(payload.slug)}/publish`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(payload),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        keepOnlyDrawerOpen(dId);
        ensureSignedInAndSave((st) => {
          const cur = { ...V700.buildDefaultWebCouncilFederationHub(), ...(st.councilFederation || {}) };
          st.councilFederation = {
            ...cur,
            portalSlug: payload.slug,
            portalLinkedActivityId: actId,
            portalPublished: true,
          };
        });
        showBanner(`🌐 Published Zero-PII Public Event Micro-Site: ?portal=${payload.slug} ✓`);
      } catch (err) {
        showBanner(`Micro-site publish notice: ${err?.message || err}`, true);
      }
    };
  });

  document.querySelectorAll('[data-v2000-portal-unpub]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v2000-portal-unpub') || 'hmc-fed-portal';
      const slug = V700.sanitizeWebEventPortalSlug(appState.councilFederation?.portalSlug || 'frontier-camporee');
      try {
        await fetch(`/api/event-portal/${encodeURIComponent(slug)}/publish`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ slug, isPublished: false }),
        });
      } catch (_) {}
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        const cur = { ...V700.buildDefaultWebCouncilFederationHub(), ...(st.councilFederation || {}) };
        st.councilFederation = { ...cur, portalPublished: false };
      });
      showBanner(`Unpublished public micro-site ?portal=${slug}`);
    };
  });

  document.querySelectorAll('[data-v2000-roll-exec]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v2000-roll-exec') || 'hmc-rollover-vault';
      const fromYr = Number(document.querySelector(`[data-v2000-roll-from="${dId}"]`)?.value) || (appState.selectedCycleYear || 2027);
      const toYr = Number(document.querySelector(`[data-v2000-roll-to="${dId}"]`)?.value) || (fromYr + 1);
      const preCheckpoints = await V700.recordWebRollingCheckpoint(appState, `Pre-Rollover (${fromYr} → ${toYr})`);
      const outcome = V700.rollForwardWebFullYearProgram(appState, fromYr, toYr);
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.rollingCheckpoints = preCheckpoints;
        st.activities = outcome.nextActivities;
        if (outcome.createdCount > 0) {
          st.selectedCycleYear = outcome.targetYear;
        }
      });
      showBanner(outcome.summary, outcome.createdCount === 0);
    };
  });

  document.querySelectorAll('[data-v2000-print-exec-report]').forEach((btn) => {
    btn.onclick = () => {
      openPrintWindow(
        V700.buildWebExecutiveAnnualReportPrintHtml(appState, appState.selectedCycleYear || 2027),
        'Allow popups to open and print the Executive Year-in-Review Annual Report PDF.'
      );
    };
  });

  document.querySelectorAll('[data-v2000-export-capsule]').forEach((btn) => {
    btn.onclick = async () => {
      const capsuleJson = await V700.createWebSha256FahCapsule(
        appState,
        `Frontier Workspace Capsule (${appState.selectedCycleYear || 2027})`
      );
      const blob = new Blob([capsuleJson], { type: 'application/json;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `frontier-activities-${new Date().toISOString().slice(0, 10)}.fahcapsule`;
      a.click();
      URL.revokeObjectURL(url);
      showBanner('🔐 Downloaded SHA-256 integrity-verified .fahcapsule archive ✓');
    };
  });

  document.querySelectorAll('[data-v2000-create-ckpt]').forEach((btn) => {
    btn.onclick = async () => {
      const dId = btn.getAttribute('data-v2000-create-ckpt') || 'hmc-rollover-vault';
      const nextList = await V700.recordWebRollingCheckpoint(
        appState,
        `Manual Checkpoint (${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })})`
      );
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        st.rollingCheckpoints = nextList;
      });
      showBanner(`📌 Saved SHA-256 rolling checkpoint (${nextList.length}/10) ✓`);
    };
  });

  document.querySelectorAll('[data-v2000-import-capsule]').forEach((inp) => {
    inp.onchange = async () => {
      const file = inp.files?.[0];
      if (!file) return;
      const dId = inp.getAttribute('data-v2000-import-capsule') || 'hmc-rollover-vault';
      try {
        const raw = await file.text();
        const verified = await V700.verifyAndUnpackWebSha256FahCapsule(raw);
        if (!verified.ok) {
          showBanner(verified.error || 'SHA-256 capsule verification failed.', true);
          inp.value = '';
          return;
        }
        const safetyCkpts = await V700.recordWebRollingCheckpoint(appState, 'Auto Safety Before Capsule Restore');
        keepOnlyDrawerOpen(dId);
        ensureSignedInAndSave((st) => {
          Object.assign(st, verified.workspace, { rollingCheckpoints: safetyCkpts });
        });
        showBanner(`🔐 Verified SHA-256 (${verified.sha256Hex.slice(0, 10)}…) & restored workspace ✓`);
      } catch (err) {
        showBanner(`Capsule import error: ${err?.message || err}`, true);
      } finally {
        inp.value = '';
      }
    };
  });

  document.querySelectorAll('[data-v2000-restore-ckpt]').forEach((btn) => {
    btn.onclick = async () => {
      const ckptId = btn.getAttribute('data-v2000-restore-ckpt') || '';
      const dId = btn.getAttribute('data-v2000-drawer') || 'hmc-rollover-vault';
      const res = await V700.restoreWebRollingCheckpoint(appState, ckptId);
      if (!res.ok) {
        showBanner(res.error || 'Unable to restore checkpoint.', true);
        return;
      }
      keepOnlyDrawerOpen(dId);
      ensureSignedInAndSave((st) => {
        Object.assign(st, res.restoredState);
      });
      showBanner(`♻️ Restored verified checkpoint "${res.checkpoint.label}" ✓`);
    };
  });

  // Dual-Pane HQ War-Room Rail Controls
  document.querySelectorAll('[data-v2000-toggle-warroom]').forEach((btn) => {
    btn.onclick = () => {
      let nextOn = false;
      ensureSignedInAndSave((st) => {
        const cur = { ...V700.buildDefaultWebCouncilFederationHub(), ...(st.councilFederation || {}) };
        nextOn = !cur.warRoomDualPaneEnabled;
        st.councilFederation = { ...cur, warRoomDualPaneEnabled: nextOn };
      });
      showBanner(nextOn ? '🖥️ Dual-Pane HQ War-Room Layout Active ✓' : 'Exited Dual-Pane HQ War-Room Layout.');
    };
  });

  document.querySelectorAll('[data-v2000-war-hold]').forEach((btn) => {
    btn.onclick = () => {
      const mode = btn.getAttribute('data-v2000-war-hold') || 'START';
      ensureSignedInAndSave((st) => {
        st.derbyAndCheckIn = {
          ...(st.derbyAndCheckIn || {}),
          lastWeatherHoldEpochMs: mode === 'CLEAR' ? 0 : Date.now(),
        };
      });
      showBanner(mode === 'CLEAR' ? 'Cleared 30-Minute Weather Hold ✓' : '⚡ 30-Minute GTSS Weather Hold Triggered ✓');
    };
  });

  document.querySelectorAll('[data-v2000-war-ckpt]').forEach((btn) => {
    btn.onclick = async () => {
      const nextList = await V700.recordWebRollingCheckpoint(appState, 'War-Room Quick Checkpoint');
      ensureSignedInAndSave((st) => {
        st.rollingCheckpoints = nextList;
      });
      showBanner(`📌 War-Room SHA-256 checkpoint saved (${nextList.length}/10) ✓`);
    };
  });

  const warPostDispBtn = document.getElementById('warRoomPostDispBtn');
  if (warPostDispBtn) {
    warPostDispBtn.onclick = () => {
      const kind = document.getElementById('warRoomDispKind')?.value || 'HQ_OPS';
      const zoneLabel = (document.getElementById('warRoomDispZone')?.value || '').trim();
      if (!zoneLabel) {
        showBanner('Enter a station or zone for radio dispatch.', true);
        return;
      }
      ensureSignedInAndSave((st) => {
        st.tacticalDispatches = [
          {
            id: `disp-${Date.now()}`,
            kind,
            zoneLabel,
            timestampLabel: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
            epochMs: Date.now(),
            resolved: false,
          },
          ...(st.tacticalDispatches || []),
        ];
      });
      showBanner(`📻 Logged ${kind} dispatch @ ${zoneLabel} ✓`);
    };
  }

  document.querySelectorAll('[data-v2000-war-rc]').forEach((btn) => {
    btn.onclick = () => {
      const rcId = btn.getAttribute('data-v2000-war-rc') || '';
      ensureSignedInAndSave((st) => {
        st.shelterRollCalls = (st.shelterRollCalls || []).map((r) =>
          r.id === rcId ? { ...r, accountedFor: !r.accountedFor } : r
        );
      });
    };
  });
}

let expressQrMediaStream = null;
let expressQrScanTimer = null;

function playWebQrAckBeep() {
  try {
    const Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return;
    const ctx = new Ctx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.value = 1046.5;
    gain.gain.value = 0.12;
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.11);
    setTimeout(() => { try { ctx.close(); } catch (_) {} }, 220);
  } catch (_) {}
}

function stopExpressQrCameraScanner() {
  if (expressQrScanTimer) {
    clearInterval(expressQrScanTimer);
    expressQrScanTimer = null;
  }
  if (expressQrMediaStream) {
    expressQrMediaStream.getTracks().forEach((t) => { try { t.stop(); } catch (_) {} });
    expressQrMediaStream = null;
  }
  const vid = document.getElementById('expressQrVideo');
  if (vid) {
    vid.srcObject = null;
    vid.style.display = 'none';
  }
}

function handleExpressQrDetected(rawToken) {
  const actFallback =
    window.__fahV1810ActId ||
    (appState.activities || []).find((a) => Number(a.cycleYear) === Number(appState.selectedCycleYear))?.id ||
    (appState.activities || [])[0]?.id ||
    '';
  const probe = JSON.parse(JSON.stringify(appState));
  const preview = V700.processWebScannedQrOrBarcode(probe, rawToken, actFallback);
  const resBox = document.getElementById('expressQrLastResult');
  if (resBox) {
    resBox.style.display = 'flex';
    resBox.textContent = preview.bannerMessage;
  }
  if (preview.recognized) {
    playWebQrAckBeep();
    ensureSignedInAndSave((st) => {
      V700.processWebScannedQrOrBarcode(st, rawToken, actFallback);
    });
  }
  showBanner(preview.bannerMessage);
  return preview;
}

async function openExpressQrCameraScannerDialog(returnDrawerId = '') {
  document.getElementById('quickToolsPopover')?.hidePopover?.();
  const dlg = document.getElementById('expressQrScannerDialog');
  const vid = document.getElementById('expressQrVideo');
  const statusEl = document.getElementById('expressQrCameraStatus');
  const manualInp = document.getElementById('expressQrManualInput');
  if (!dlg) return;
  if (returnDrawerId) window.__fahV1810ReturnDrawer = returnDrawerId;
  if (!dlg.open) dlg.showModal();
  setTimeout(() => manualInp?.focus(), 60);

  stopExpressQrCameraScanner();
  if (!navigator.mediaDevices?.getUserMedia) {
    if (statusEl) statusEl.textContent = 'Camera stream unavailable in this browser — use a USB barcode gun or paste a QR token below.';
    return;
  }
  try {
    const stream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: { ideal: 'environment' } },
      audio: false,
    });
    expressQrMediaStream = stream;
    if (vid) {
      vid.srcObject = stream;
      vid.style.display = 'block';
      await vid.play().catch(() => {});
    }
    if ('BarcodeDetector' in window) {
      const detector = new window.BarcodeDetector({
        formats: ['qr_code', 'code_128', 'code_39', 'ean_13', 'upc_a'],
      });
      if (statusEl) statusEl.textContent = '🟢 Live Camera QR & Barcode Detector active — aim at any Gate Pass, Car #, Tote, or Volunteer QR.';
      let lastHit = '';
      let lastHitAt = 0;
      expressQrScanTimer = setInterval(async () => {
        if (!vid || vid.readyState < 2) return;
        try {
          const codes = await detector.detect(vid);
          const hit = codes?.[0]?.rawValue?.trim();
          if (hit && (hit !== lastHit || Date.now() - lastHitAt > 2500)) {
            lastHit = hit;
            lastHitAt = Date.now();
            handleExpressQrDetected(hit);
          }
        } catch (_) {}
      }, 240);
    } else if (statusEl) {
      statusEl.textContent = 'Camera preview active (use Chrome/Android/Pixel for native BarcodeDetector, or scan via USB barcode gun below).';
    }
  } catch (err) {
    if (statusEl) statusEl.textContent = `Camera permission not granted (${String(err?.message || 'use USB scanner or manual field below')}).`;
  }
}

const qrScannerTopBtn = document.getElementById('qrScannerTopBtn');
if (qrScannerTopBtn) qrScannerTopBtn.onclick = () => openExpressQrCameraScannerDialog();

const closeExpressQrBtn = document.getElementById('closeExpressQrDialogBtn');
if (closeExpressQrBtn) {
  closeExpressQrBtn.onclick = () => {
    stopExpressQrCameraScanner();
    document.getElementById('expressQrScannerDialog')?.close();
  };
}
document.getElementById('expressQrScannerDialog')?.addEventListener('close', stopExpressQrCameraScanner);

const expressQrManualBtn = document.getElementById('expressQrProcessManualBtn');
if (expressQrManualBtn) {
  expressQrManualBtn.onclick = () => {
    const inp = document.getElementById('expressQrManualInput');
    const val = inp?.value.trim() || '';
    if (!val) return;
    handleExpressQrDetected(val);
    if (inp) {
      inp.value = '';
      inp.focus();
    }
  };
}
document.getElementById('expressQrManualInput')?.addEventListener('keydown', (ev) => {
  if (ev.key === 'Enter') {
    ev.preventDefault();
    expressQrManualBtn?.click();
  }
});

function toggleRedNightVisionMode() {
  redNightVisionActive = !redNightVisionActive;
  if (redNightVisionActive && sunlightMaxContrastActive) {
    sunlightMaxContrastActive = false;
    document.body.classList.remove('sunlight-max-contrast');
    try { localStorage.setItem('fah_sunlight_max', '0'); } catch (_) {}
  }
  document.body.classList.toggle('red-night-vision', redNightVisionActive);
  try { localStorage.setItem('fah_red_night', redNightVisionActive ? '1' : '0'); } catch (_) {}
  document.getElementById('quickToolsPopover')?.hidePopover?.();
  render();
  showBanner(redNightVisionActive ? '🔴 Red-Light Night-Vision Camporee Mode ON' : 'Night-Vision Mode OFF');
}

function toggleSunlightMaxContrastMode() {
  sunlightMaxContrastActive = !sunlightMaxContrastActive;
  if (sunlightMaxContrastActive && redNightVisionActive) {
    redNightVisionActive = false;
    document.body.classList.remove('red-night-vision');
    try { localStorage.setItem('fah_red_night', '0'); } catch (_) {}
  }
  document.body.classList.toggle('sunlight-max-contrast', sunlightMaxContrastActive);
  try { localStorage.setItem('fah_sunlight_max', sunlightMaxContrastActive ? '1' : '0'); } catch (_) {}
  document.getElementById('quickToolsPopover')?.hidePopover?.();
  render();
  showBanner(sunlightMaxContrastActive ? '☀️ Direct-Sunlight Max-Contrast Outdoor Theme ON' : 'Sunlight Max-Contrast OFF');
}

function toggleWinterGloveMode() {
  winterGloveModeActive = !winterGloveModeActive;
  document.body.classList.toggle('winter-glove-mode', winterGloveModeActive);
  try { localStorage.setItem('fah_winter_glove', winterGloveModeActive ? '1' : '0'); } catch (_) {}
  document.getElementById('quickToolsPopover')?.hidePopover?.();
  render();
  showBanner(winterGloveModeActive ? '🧤 Winter-Glove Oversized Touch Mode ON (52px+ targets)' : 'Winter-Glove Touch Mode OFF');
}

// Topbar All-Weather Field Ergonomics buttons & Autonomous 20s Gym-TV Carousel + Period-Bell Engine
const redNightTopBtn = document.getElementById('redNightTopBtn');
if (redNightTopBtn) redNightTopBtn.onclick = toggleRedNightVisionMode;

const sunlightTopBtn = document.getElementById('sunlightTopBtn');
if (sunlightTopBtn) sunlightTopBtn.onclick = toggleSunlightMaxContrastMode;

const winterGloveTopBtn = document.getElementById('winterGloveTopBtn');
if (winterGloveTopBtn) winterGloveTopBtn.onclick = toggleWinterGloveMode;

if (typeof window !== 'undefined' && !window.__fahV16GymTvTicker) {
  const carouselCycleModes = ['FIRST_AID', 'DERBY', 'ROTATION', 'RUN_OF_SHOW', 'LOST_FOUND'];
  window.__fahV16GymTvTicker = setInterval(() => {
    if (!gymTvActive) return;
    let shouldRender = false;

    if (appState.gymTvSignage?.autoCycleEnabled) {
      gymTvCarouselCountdown -= 1;
      if (gymTvCarouselCountdown <= 0) {
        gymTvCarouselIdx = (gymTvCarouselIdx + 1) % carouselCycleModes.length;
        gymTvMode = carouselCycleModes[gymTvCarouselIdx];
        gymTvCarouselCountdown = Math.max(10, Number(appState.gymTvSignage?.intervalSec) || 20);
        shouldRender = true;
      } else {
        const btn = document.getElementById('tvToggleCarouselBtn');
        if (btn) btn.textContent = `⏸ Auto-Carousel (${gymTvCarouselCountdown}s)`;
      }
    }

    if (gymTvPeriodTimerRunning) {
      gymTvPeriodRemSec = Math.max(0, gymTvPeriodRemSec - 1);
      const curP = Number(appState.rotationConfig?.activePeriodNumber) || 1;
      if (gymTvPeriodRemSec === 120 && gymTvAnnouncedTwoMinForPeriod !== curP) {
        gymTvAnnouncedTwoMinForPeriod = curP;
        const rotSlots = generateStationRotationGrid(appState.rotationConfig);
        const curSlot = rotSlots.find((s) => s.periodNumber === curP);
        if (appState.gymTvSignage?.bellChimeEnabled !== false) V700.ringWebPeriodBellChime();
        if (appState.gymTvSignage?.spokenAnnouncerEnabled !== false) {
          V700.speakWebPeriodCallout(V700.buildWebPeriodTwoMinWarningSpeech(curP, curSlot?.endClock || ''));
        }
      } else if (gymTvPeriodRemSec === 0) {
        const totalP = Math.max(1, Number(appState.rotationConfig?.totalPeriods) || 6);
        const nextP = (curP % totalP) + 1;
        appState.rotationConfig = { ...(appState.rotationConfig || {}), activePeriodNumber: nextP };
        gymTvPeriodRemSec = (Number(appState.rotationConfig?.blockMinutes) || 25) * 60;
        gymTvAnnouncedTwoMinForPeriod = 0;
        const rotSlots = generateStationRotationGrid(appState.rotationConfig);
        const nextSlot = rotSlots.find((s) => s.periodNumber === nextP);
        const assignSummary = (nextSlot?.assignments || []).slice(0, 4).map((a) => `${a.group} to ${a.station}`).join(', ');
        if (appState.gymTvSignage?.bellChimeEnabled !== false) V700.ringWebPeriodBellChime();
        if (appState.gymTvSignage?.spokenAnnouncerEnabled !== false) {
          V700.speakWebPeriodCallout(V700.buildWebPeriodTransitionSpeech(nextP, nextSlot?.startClock || '', assignSummary));
        }
        shouldRender = true;
      } else {
        const pBtn = document.getElementById('tvTogglePeriodTimerBtn');
        if (pBtn) pBtn.textContent = `⏱️ P${curP} ${V700.formatWebDurationMmSs(gymTvPeriodRemSec)}`;
      }
    }

    if (shouldRender) render();
  }, 1000);
}

// Local P2P Mesh BroadcastChannel Relay (zero-internet same-device / multi-tab mesh testing)
if (typeof BroadcastChannel !== 'undefined' && !window.__fahMeshChannel) {
  window.__fahMeshTabId = `tab-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
  window.__fahMeshChannel = new BroadcastChannel('frontier-nearby-mesh-v12');
  window.__fahMeshChannel.onmessage = (ev) => {
    const msg = ev?.data;
    if (!msg || msg.senderTabId === window.__fahMeshTabId || !msg.packet) return;
    const res = V700.mergeWebMeshSyncPacket(appState, msg.packet);
    if (res.ok && res.acceptedCount > 0) {
      appState = res.updatedState;
      saveLocalCache();
      render();
      showBanner(`📡 ${escapeHtml(res.summaryLine)}`);
    }
  };
}

// Wire top navigation, Quick Tools popover auto-close, and CSV Delta Diff dialog
document.querySelectorAll('#navDock button').forEach((btn) => {
  btn.onclick = () => {
    activeTab = btn.dataset.tab;
    for (const existing of Array.from(openDrawers)) {
      if (!String(existing).startsWith('sim-')) {
        openDrawers.delete(existing);
      }
    }
    if ((activeStageByOrg[activeTab] || 'PLAN') === 'PLAN' && DEFAULT_PLAN_DRAWER_BY_ORG[activeTab]) {
      openDrawers.add(DEFAULT_PLAN_DRAWER_BY_ORG[activeTab]);
    }
    render();
  };
});

document.querySelectorAll('#quickToolsPopover button, #quickToolsPopover a').forEach((el) => {
  el.addEventListener('click', () => {
    document.getElementById('quickToolsPopover')?.hidePopover?.();
  });
});

document.getElementById('gymTvBtn').onclick = () => {
  gymTvActive = !gymTvActive;
  render();
};

const rtSlideTopBtn = document.getElementById('rtSlideTopBtn');
if (rtSlideTopBtn) {
  rtSlideTopBtn.onclick = () => {
    gymTvMode = 'ROUNDTABLE';
    gymTvActive = true;
    render();
  };
}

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
let latestCsvDeltaReport = null;
let latestRawCsvText = '';

document.getElementById('csvBtn').onclick = () => {
  const sel = document.getElementById('csvTargetActivity');
  const yrActs = (appState.activities || []).filter((a) => a.cycleYear === (appState.selectedCycleYear || 2027));
  const pool = yrActs.length ? yrActs : (appState.activities || []);
  sel.innerHTML = pool.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)}</option>`).join('');
  sel.onchange = () => {
    if (latestRawCsvText) previewCsvText(latestRawCsvText);
  };
  csvDialog.showModal();
};

document.getElementById('closeCsvBtn').onclick = () => csvDialog.close();

function previewCsvText(raw) {
  latestRawCsvText = raw;
  const targetId = document.getElementById('csvTargetActivity')?.value || '';
  latestCsvDeltaReport = V700.computeWebCsvDeltaDiff(appState, targetId, raw);
  const snap = latestCsvDeltaReport.snapshotToSave;
  const ySign = latestCsvDeltaReport.youthDelta >= 0 ? `+${latestCsvDeltaReport.youthDelta}` : `${latestCsvDeltaReport.youthDelta}`;
  const aSign = latestCsvDeltaReport.adultDelta >= 0 ? `+${latestCsvDeltaReport.adultDelta}` : `${latestCsvDeltaReport.adultDelta}`;
  const parts = [
    `Delta vs. ${latestCsvDeltaReport.comparedAgainstLabel}: ${snap.units.length} Unit(s) • ${snap.youthCount} Youth (${ySign}) • ${snap.adultCount} Adults (${aSign}) — 0 Youth PII retained.`,
  ];
  if (latestCsvDeltaReport.newlyAddedUnits.length) {
    parts.push(`🆕 Newly Registered: ${latestCsvDeltaReport.newlyAddedUnits.join(', ')}`);
  }
  if (latestCsvDeltaReport.headcountChanges.length) {
    parts.push(`📈 Headcount Jumps: ${latestCsvDeltaReport.headcountChanges.map((c) => `${c.unitLabel} (${c.previousCount}→${c.newCount})`).join(', ')}`);
  }
  const newDiet = Object.entries(latestCsvDeltaReport.newOrIncreasedDietaryFlags);
  if (newDiet.length) {
    parts.push(`🥗 New Dietary Flags: ${newDiet.map(([k, v]) => `+${v} ${k}`).join(', ')}`);
  }
  document.getElementById('csvPreviewStat').textContent = parts.join('  |  ');
}

document.getElementById('csvPasteArea').oninput = (e) => previewCsvText(e.target.value);
document.getElementById('csvFileInput').onchange = async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  const text = await file.text();
  previewCsvText(text);
};

document.getElementById('applyCsvBtn').onclick = () => {
  if (!latestCsvDeltaReport) return;
  const rep = latestCsvDeltaReport;
  csvDialog.close();
  ensureSignedInAndSave((st) => {
    V700.applyWebCsvDeltaToState(st, rep);
  });
  showBanner(`Merged Black Pug CSV Delta (${rep.snapshotToSave.units.length} unit(s), ${rep.newYouthCount}Y / ${rep.newAdultCount}A) ✓`);
};

// =========================================================================
// v7.2.0 / v8.0.0 / v10.0.0 GOOGLE CALENDAR TWO-WAY SYNC & PER-ORG ROUTING
// =========================================================================
const gcalDialog = document.getElementById('gcalSyncDialog');
const gcalPushConfirmDialog = document.getElementById('gcalPushConfirmDialog');
const voiceMemoDialog = document.getElementById('voiceMemoDialog');
const addEventDialog = document.getElementById('addEventDialog');
const clearEventsDialog = document.getElementById('clearEventsDialog');

let pendingGcalPushActId = '';
let activeWebSpeechRecognizer = null;
let gcalFetchedEvents = [];
let gcalSelectedUids = new Set();
let gcalTrackByUid = new Map();

function defaultTrackForActiveTab() {
  if (activeTab === 'SCOUTS_BSA') return 'SCOUTS_BSA';
  if (activeTab === 'DAY_CAMP') return 'DAY_CAMP';
  return 'CUB_SCOUTS';
}

function openGcalPushConfirmationModal(act) {
  if (!act) return;
  pendingGcalPushActId = act.id;
  const noticeEl = document.getElementById('gcalPushResultNotice');
  if (noticeEl) noticeEl.style.display = 'none';
  const fallbackLink = document.getElementById('gcalPushFallbackWebLink');
  if (fallbackLink) fallbackLink.href = buildGoogleCalendarUrl(act);

  const routedCalId = V700.resolveWebOrgRoutedCalendarId(appState, act.track) || act.webGoogleCalendarId || 'primary';
  const isUpdate = Boolean(act.webGoogleCalendarEventId);
  const titleEl = document.getElementById('gcalPushConfirmTitle');
  if (titleEl) {
    titleEl.textContent = isUpdate
      ? '📅 Confirm Google Calendar Event Update'
      : '📅 Confirm New Google Calendar Event Creation';
  }
  const confirmBtn = document.getElementById('confirmGcalPushBtn');
  if (confirmBtn) {
    confirmBtn.disabled = !/^\d{4}-\d{2}-\d{2}$/.test(act.targetDate || '');
    confirmBtn.textContent = isUpdate ? 'Confirm & Update 1 Event' : 'Confirm & Create 1 Event';
  }
  const summaryEl = document.getElementById('gcalPushConfirmSummary');
  if (summaryEl) {
    summaryEl.textContent = /^\d{4}-\d{2}-\d{2}$/.test(act.targetDate || '')
      ? `Action: ${isUpdate ? 'Update existing event' : 'Create new all-day event'} in routed Google Calendar (${routedCalId}).\nTarget Event: "${act.title}" (${act.track})\nDate: ${act.targetDate}${act.venue ? ` • Venue: ${act.venue}` : ''}\nReminders: -14 days and -2 days popup alerts\nAffected Items: 1 calendar event.`
      : `Set a Target Date (YYYY-MM-DD) on "${act.title}" first, or click "Open Google Calendar Template" below.`;
  }
  gcalPushConfirmDialog?.showModal();
}

document.getElementById('closeGcalPushTopBtn').onclick = () => gcalPushConfirmDialog?.close();
document.getElementById('cancelGcalPushBtn').onclick = () => gcalPushConfirmDialog?.close();
document.getElementById('confirmGcalPushBtn').onclick = async () => {
  const act = (appState.activities || []).find((a) => a.id === pendingGcalPushActId);
  if (!act) return;
  const noticeEl = document.getElementById('gcalPushResultNotice');
  if (noticeEl) {
    noticeEl.style.display = 'flex';
    noticeEl.textContent = 'Authorizing with Google Identity Services & writing to Google Calendar...';
  }
  try {
    const routedCalId = V700.resolveWebOrgRoutedCalendarId(appState, act.track) || act.webGoogleCalendarId || 'primary';
    const res = await V700.pushOrUpdateGoogleCalendarEvent(
      mapsServerConfig?.googleClientId || '',
      act,
      routedCalId
    );
    gcalPushConfirmDialog?.close();
    await ensureSignedInAndSave((st) => {
      const target = (st.activities || []).find((x) => x.id === act.id);
      if (target) {
        target.webGoogleCalendarEventId = res.eventId;
        target.webGoogleCalendarId = res.calendarId;
        target.googleCalendarEventId = target.googleCalendarEventId || res.iCalUID;
      }
    });
    showBanner(
      `${res.mode === 'UPDATED' ? 'Updated' : 'Created'} "${escapeHtml(act.title)}" on your Google Calendar ✓${res.htmlLink ? ` <a class="btn-link primary" href="${escapeHtml(res.htmlLink)}" target="_blank" rel="noopener noreferrer">View Event</a>` : ''}`
    );
  } catch (err) {
    const msg = String(err?.message || err);
    if (noticeEl) {
      noticeEl.style.display = 'flex';
      if (msg.includes('GOOGLE_CLIENT_ID_MISSING')) {
        noticeEl.innerHTML = `<span><strong>Direct Calendar API Note:</strong> Your Pixel phone pushes directly to your on-device Google Calendar with zero setup! On Web HQ, either configure <code>GOOGLE_CLIENT_ID</code> or click <strong>Open Google Calendar Template</strong> below to save this event in 1 click.</span>`;
      } else {
        noticeEl.textContent = `Google Calendar write notice: ${msg}`;
      }
    }
  }
};

function openVoiceMemoModal() {
  const actSel = document.getElementById('vmActivitySelect');
  const yrActs = (appState.activities || []).filter((a) => a.cycleYear === (appState.selectedCycleYear || 2027));
  if (actSel) {
    actSel.innerHTML = yrActs.length
      ? yrActs.map((a) => `<option value="${escapeHtml(a.id)}">${escapeHtml(a.title)}</option>`).join('')
      : '<option value="">(No events yet — saves to Action Items)</option>';
  }
  const txt = document.getElementById('vmTranscriptInput');
  if (txt) txt.value = '';
  voiceMemoDialog?.showModal();
}

document.getElementById('voiceMemoTopBtn').onclick = () => openVoiceMemoModal();
document.getElementById('chairBriefingTopBtn').onclick = () => {
  const rt = computeSecondWednesdaySchedule();
  const speech = V700.buildWebChairAudioBriefing(appState, rt);
  speakBrowserPa(speech);
  showBanner(`🔊 Speaking 20s Chair Briefing: "${escapeHtml(speech)}"`);
};
document.getElementById('closeVoiceMemoBtn').onclick = () => voiceMemoDialog?.close();
document.getElementById('cancelVoiceMemoBtn').onclick = () => voiceMemoDialog?.close();
document.getElementById('vmStartMicBtn').onclick = () => {
  const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
  const micBtn = document.getElementById('vmStartMicBtn');
  const txt = document.getElementById('vmTranscriptInput');
  if (!SR) {
    showBanner('Browser speech recognition is not supported in this browser — type your note or dictate from your Pixel / Pixel Watch 4.');
    return;
  }
  try {
    if (activeWebSpeechRecognizer) {
      activeWebSpeechRecognizer.stop();
      activeWebSpeechRecognizer = null;
    }
    const rec = new SR();
    rec.lang = 'en-US';
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    if (micBtn) micBtn.textContent = '🎙️ Listening...';
    rec.onresult = (ev) => {
      const spoken = ev.results?.[0]?.[0]?.transcript || '';
      if (txt && spoken) {
        txt.value = txt.value ? `${txt.value} ${spoken}`.trim() : spoken.trim();
      }
    };
    rec.onend = () => {
      if (micBtn) micBtn.textContent = '🎙️ Start Dictation';
      activeWebSpeechRecognizer = null;
    };
    rec.onerror = () => {
      if (micBtn) micBtn.textContent = '🎙️ Start Dictation';
      activeWebSpeechRecognizer = null;
    };
    activeWebSpeechRecognizer = rec;
    rec.start();
  } catch {
    if (micBtn) micBtn.textContent = '🎙️ Start Dictation';
  }
};
document.getElementById('saveVoiceMemoBtn').onclick = () => {
  const transcript = document.getElementById('vmTranscriptInput')?.value.trim();
  if (!transcript) return;
  const bucket = document.getElementById('vmBucketSelect')?.value || 'ACTION_ITEM';
  const linkedActId = document.getElementById('vmActivitySelect')?.value || '';
  const rt = computeSecondWednesdaySchedule();
  voiceMemoDialog?.close();
  ensureSignedInAndSave((st) => {
    const msg = V700.fileWebVoiceMemoIntoState(st, transcript, bucket, activeTab, linkedActId, rt.nextDate);
    showBanner(escapeHtml(msg));
  });
};

function renderGcalEventChecklist() {
  const kw = (document.getElementById('gcalKeywordInput')?.value || '').trim().toLowerCase();
  const listEl = document.getElementById('gcalEventChecklist');
  const applyBtn = document.getElementById('applyGcalSyncBtn');
  const statusEl = document.getElementById('gcalStatusText');
  if (!listEl || !applyBtn || !statusEl) return;

  const visible = gcalFetchedEvents.filter((ev) => {
    if (!kw) return true;
    return `${ev.title} ${ev.location} ${ev.description}`.toLowerCase().includes(kw);
  });
  const selectedVisibleCount = visible.filter((ev) => gcalSelectedUids.has(ev.uid)).length;
  applyBtn.disabled = selectedVisibleCount === 0;
  applyBtn.textContent = selectedVisibleCount > 0 ? `Sync Selected Events (${selectedVisibleCount})` : 'Sync Selected Events';
  if (gcalFetchedEvents.length > 0) {
    statusEl.textContent = `Showing ${visible.length} event(s) • ${selectedVisibleCount} selected to sync`;
  }

  listEl.innerHTML = visible.map((ev) => {
    const checked = gcalSelectedUids.has(ev.uid);
    const trk = gcalTrackByUid.get(ev.uid) || ev.suggestedTrack || defaultTrackForActiveTab();
    return `
      <div class="subtile" style="display:grid;grid-template-columns:auto 1fr auto;gap:10px;align-items:center;">
        <input type="checkbox" data-gcal-chk="${escapeHtml(ev.uid)}" ${checked ? 'checked' : ''} />
        <div>
          <strong>${escapeHtml(ev.title)}</strong>
          <div class="muted">${escapeHtml(ev.startIsoDate)}${ev.location ? ` • ${escapeHtml(ev.location)}` : ''}</div>
        </div>
        <select data-gcal-trk="${escapeHtml(ev.uid)}" style="max-width:135px;">
          <option value="CUB_SCOUTS" ${trk === 'CUB_SCOUTS' ? 'selected' : ''}>🏕️ Cub Scouts</option>
          <option value="SCOUTS_BSA" ${trk === 'SCOUTS_BSA' ? 'selected' : ''}>⚜️ Scouts BSA</option>
          <option value="DAY_CAMP" ${trk === 'DAY_CAMP' ? 'selected' : ''}>☀️ Day Camp</option>
        </select>
      </div>
    `;
  }).join('');

  listEl.querySelectorAll('[data-gcal-chk]').forEach((cb) => {
    cb.onchange = () => {
      const uid = cb.dataset.gcalChk;
      if (cb.checked) gcalSelectedUids.add(uid);
      else gcalSelectedUids.delete(uid);
      renderGcalEventChecklist();
    };
  });
  listEl.querySelectorAll('[data-gcal-trk]').forEach((sel) => {
    sel.onchange = () => {
      gcalTrackByUid.set(sel.dataset.gcalTrk, sel.value);
    };
  });
}

function loadGcalEventsIntoModal(events, sourceLabel) {
  gcalFetchedEvents = events;
  gcalSelectedUids = new Set(events.map((e) => e.uid));
  gcalTrackByUid = new Map(events.map((e) => [e.uid, e.suggestedTrack || defaultTrackForActiveTab()]));
  const statusEl = document.getElementById('gcalStatusText');
  if (statusEl) statusEl.textContent = `Loaded ${events.length} event(s) from ${sourceLabel}.`;
  renderGcalEventChecklist();
}

function openGoogleCalendarSyncModal() {
  const alertEl = document.getElementById('gcalAlertBanner');
  if (alertEl) alertEl.style.display = 'none';
  renderGcalEventChecklist();
  gcalDialog?.showModal();
}

function openAddEventModal() {
  const trkSel = document.getElementById('addEvTrack');
  if (trkSel) trkSel.value = defaultTrackForActiveTab();
  const titleInp = document.getElementById('addEvTitle');
  if (titleInp) titleInp.value = '';
  const dateInp = document.getElementById('addEvDate');
  if (dateInp) dateInp.value = '';
  const venueInp = document.getElementById('addEvVenue');
  if (venueInp) venueInp.value = '';
  const tplSel = document.getElementById('addEvTemplate');
  if (tplSel) tplSel.value = '';
  addEventDialog?.showModal();
}

function openClearAllEventsModal() {
  const sumEl = document.getElementById('clearEvSummary');
  if (sumEl) {
    sumEl.textContent = `This removes all ${(appState.activities || []).length} event(s) currently in Frontier Activities Hub and records deletion tombstones so Cloud Sync won't bring them back. Moving forward, only events you add or sync from Google Calendar will appear.`;
  }
  clearEventsDialog?.showModal();
}

document.getElementById('gcalSyncTopBtn').onclick = () => openGoogleCalendarSyncModal();
document.getElementById('addEventTopBtn').onclick = () => openAddEventModal();
document.getElementById('closeGcalDialogBtn').onclick = () => gcalDialog.close();
document.getElementById('cancelGcalDialogBtn').onclick = () => gcalDialog.close();
document.getElementById('gcalKeywordInput').oninput = () => renderGcalEventChecklist();

document.getElementById('gcalSelectAllBtn').onclick = () => {
  gcalFetchedEvents.forEach((e) => gcalSelectedUids.add(e.uid));
  renderGcalEventChecklist();
};
document.getElementById('gcalSelectNoneBtn').onclick = () => {
  gcalSelectedUids.clear();
  renderGcalEventChecklist();
};

document.getElementById('gcalOauthConnectBtn').onclick = async () => {
  const alertEl = document.getElementById('gcalAlertBanner');
  const calSel = document.getElementById('gcalCalendarSelect');
  const statusEl = document.getElementById('gcalStatusText');
  const clientId = mapsServerConfig?.googleClientId || '';
  if (alertEl) alertEl.style.display = 'none';
  if (statusEl) statusEl.textContent = 'Authorizing Google Calendar access...';
  try {
    const calendars = await V700.listUserGoogleCalendars(clientId);
    if (calSel && calendars.length > 0) {
      calSel.style.display = 'inline-block';
      calSel.innerHTML = calendars.map((c) => `<option value="${escapeHtml(c.id)}">${escapeHtml(c.summary)}${c.primary ? ' (Primary)' : ''}</option>`).join('');
      const chosenCalId = calSel.value || 'primary';
      const evs = await V700.fetchGoogleCalendarEvents(clientId, chosenCalId, defaultTrackForActiveTab());
      loadGcalEventsIntoModal(evs, calendars.find((c) => c.id === chosenCalId)?.summary || 'Google Calendar');
      calSel.onchange = async () => {
        if (statusEl) statusEl.textContent = 'Loading selected calendar...';
        try {
          const nextEvs = await V700.fetchGoogleCalendarEvents(clientId, calSel.value, defaultTrackForActiveTab());
          loadGcalEventsIntoModal(nextEvs, calSel.options[calSel.selectedIndex]?.text || 'Google Calendar');
        } catch (e2) {
          if (alertEl) {
            alertEl.style.display = 'flex';
            alertEl.textContent = `Google Calendar error: ${e2?.message || e2}`;
          }
        }
      };
    } else {
      const evs = await V700.fetchGoogleCalendarEvents(clientId, 'primary', defaultTrackForActiveTab());
      loadGcalEventsIntoModal(evs, 'Primary Google Calendar');
    }
  } catch (err) {
    const msg = String(err?.message || err);
    if (alertEl) {
      alertEl.style.display = 'flex';
      if (msg.includes('GOOGLE_CLIENT_ID_MISSING')) {
        alertEl.innerHTML = `<span><strong>Web OAuth Client ID Setup (or use native Pixel Sync / <code>.ics</code> below):</strong> Your Pixel phone app syncs Google Calendar directly on-device with zero setup! To enable 1-click browser Google Calendar API fetch on Web HQ, add an OAuth 2.0 Web Client ID (<code>GOOGLE_CLIENT_ID</code>) with authorized origin <code>${escapeHtml(window.location.origin)}</code> in <a href="https://console.cloud.google.com/auth/clients?project=single-complex-h3x0l&utm_source=antigravity" target="_blank" rel="noopener noreferrer" style="color:var(--emerald);">Google Cloud Console Clients</a> (and test users in <a href="https://console.cloud.google.com/auth/audience?project=single-complex-h3x0l&utm_source=antigravity" target="_blank" rel="noopener noreferrer" style="color:var(--emerald);">OAuth Audience</a>), or import any Google Calendar <code>.ics</code> file below right now.</span>`;
      } else {
        alertEl.textContent = `Google Calendar authorization notice: ${msg}`;
      }
    }
    if (statusEl) statusEl.textContent = 'Use .ics File / Feed below or sync from your Pixel phone app.';
  }
};

document.getElementById('gcalIcsFileInput').onchange = async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  const text = await file.text();
  const parsed = V700.parseIcsCalendarEvents(text, defaultTrackForActiveTab());
  loadGcalEventsIntoModal(parsed, file.name);
};

document.getElementById('gcalIcsPasteArea').oninput = (e) => {
  const parsed = V700.parseIcsCalendarEvents(e.target.value, defaultTrackForActiveTab());
  loadGcalEventsIntoModal(parsed, 'pasted .ics feed');
};

document.getElementById('applyGcalSyncBtn').onclick = () => {
  const kw = (document.getElementById('gcalKeywordInput')?.value || '').trim().toLowerCase();
  const chosen = gcalFetchedEvents
    .filter((ev) => {
      if (!gcalSelectedUids.has(ev.uid)) return false;
      if (!kw) return true;
      return `${ev.title} ${ev.location} ${ev.description}`.toLowerCase().includes(kw);
    })
    .map((ev) => ({
      ...ev,
      suggestedTrack: gcalTrackByUid.get(ev.uid) || ev.suggestedTrack || defaultTrackForActiveTab(),
    }));
  if (!chosen.length) return;
  gcalDialog.close();
  ensureSignedInAndSave((st) => {
    const syncedCount = V700.upsertCalendarEventsIntoState(st, chosen);
    showBanner(`Synced ${syncedCount} event(s) from Google Calendar ✓`);
  });
};

document.getElementById('addEvDate').onchange = (e) => {
  const iso = e.target.value;
  if (/^\d{4}-\d{2}-\d{2}$/.test(iso)) {
    const seasonSel = document.getElementById('addEvSeason');
    if (seasonSel) seasonSel.value = V700.inferSeasonFromIsoDate(iso);
  }
};
document.getElementById('closeAddEventBtn').onclick = () => addEventDialog.close();
document.getElementById('cancelAddEventBtn').onclick = () => addEventDialog.close();
document.getElementById('confirmAddEventBtn').onclick = () => {
  const title = document.getElementById('addEvTitle')?.value.trim();
  if (!title) return;
  const track = document.getElementById('addEvTrack')?.value || 'CUB_SCOUTS';
  const targetDate = document.getElementById('addEvDate')?.value || '';
  const seasonLabel = document.getElementById('addEvSeason')?.value || 'Fall';
  const venue = document.getElementById('addEvVenue')?.value.trim() || '';
  const tplKey = document.getElementById('addEvTemplate')?.value || '';
  const cycleYear = /^\d{4}-\d{2}-\d{2}$/.test(targetDate) ? Number(targetDate.slice(0, 4)) : (appState.selectedCycleYear || 2027);
  addEventDialog.close();
  ensureSignedInAndSave((st) => {
    st.activities = Array.isArray(st.activities) ? st.activities : [];
    const newAct = {
      id: `custom-${Date.now()}`,
      title,
      track,
      categoryKey: tplKey || 'CUSTOM',
      cycleYear,
      seasonLabel,
      targetDate,
      dateLockStatus: track === 'DAY_CAMP' ? 'DAY_CAMP_COUNCIL' : 'NEEDS_DATE',
      venue,
      registrationUrl: '',
      feePerYouth: 0,
      fixedCostEstimate: 0,
      perScoutVariableCost: 0,
      expectedYouthForBudget: 40,
      promoStage: 'NOT_STARTED',
      promoNotes: '',
      checkedInUnits: 0,
      checkedInYouth: 0,
      checkedInAdults: 0,
      budgetIncome: 0,
      budgetExpenses: 0,
      budgetNotes: '',
      aarKeep: '',
      aarFix: '',
      aarNotes: '',
      googleCalendarEventId: '',
      webGoogleCalendarEventId: '',
      webGoogleCalendarId: 'primary',
      unitParticipation: {},
      advancementTags: [],
      packingListNotes: '',
      checkInLogisticsNotes: '',
      runOfShow: [],
      checklist: [
        { id: `c1-${Date.now()}`, title: 'Submit date ≥18m ahead w/ Council Activities Committee', done: false },
        { id: `c2-${Date.now()}`, title: 'Assign Support Team Lead & verify venue COI', done: false },
      ],
    };
    if (tplKey) {
      V700.applyWebPlaybookTemplate(newAct, tplKey);
    }
    st.activities.push(newAct);
    st.selectedCycleYear = cycleYear;
    if (['CUB_SCOUTS', 'SCOUTS_BSA', 'DAY_CAMP'].includes(track)) {
      activeTab = track;
    }
  });
};

document.getElementById('closeClearEvBtn').onclick = () => clearEventsDialog.close();
document.getElementById('cancelClearEvBtn').onclick = () => clearEventsDialog.close();
document.getElementById('confirmClearEvBtn').onclick = () => {
  clearEventsDialog.close();
  ensureSignedInAndSave((st) => {
    const delSet = new Set(Array.isArray(st.deletedActivityIds) ? st.deletedActivityIds : []);
    (st.activities || []).forEach((a) => { if (a?.id) delSet.add(a.id); });
    st.activities = [];
    st.deletedActivityIds = Array.from(delSet);
    showBanner('Cleared all events — workspace now only holds events you add or sync from Google Calendar ✓');
  });
};

// =========================================================================
// v11.0.0 Wave 3: Field Marshal Night-Strobe, Web Audio Whistle & Floor Timer
// =========================================================================
const marshalDialog = document.getElementById('marshalTorchDialog');
let marshalStrobeTimer = null;
let marshalFloorInterval = null;
let marshalFloorSec = 60;
let marshalFloorRunning = false;

function stopMarshalBeacon() {
  if (marshalStrobeTimer) {
    clearInterval(marshalStrobeTimer);
    marshalStrobeTimer = null;
  }
  const stage = document.getElementById('marshalBeaconStage');
  const lbl = document.getElementById('marshalBeaconLabel');
  if (stage) {
    stage.style.background = '#12252e';
    stage.style.color = '#edf6f8';
  }
  if (lbl) lbl.textContent = 'Torch Standby — Choose Beacon Mode';
}

function updateMarshalFloorReadout() {
  const el = document.getElementById('marshalTimerReadout');
  const btn = document.getElementById('marshalTimerToggleBtn');
  const mins = Math.floor(Math.max(0, marshalFloorSec) / 60);
  const secs = String(Math.max(0, marshalFloorSec) % 60).padStart(2, '0');
  if (el) el.textContent = `Floor Timer: ${mins}:${secs}`;
  if (btn) btn.textContent = marshalFloorRunning ? 'Pause' : 'Start';
}

function setMarshalFloorRunning(run) {
  marshalFloorRunning = run;
  if (marshalFloorInterval) {
    clearInterval(marshalFloorInterval);
    marshalFloorInterval = null;
  }
  if (marshalFloorRunning) {
    marshalFloorInterval = setInterval(() => {
      marshalFloorSec -= 1;
      if (marshalFloorSec <= 0) {
        marshalFloorSec = 0;
        setMarshalFloorRunning(false);
        V700.playWebMarshalWhistle({ durationMs: 850 });
      }
      updateMarshalFloorReadout();
    }, 1000);
  }
  updateMarshalFloorReadout();
}

const marshalTopBtn = document.getElementById('marshalToolbarTopBtn');
if (marshalTopBtn) {
  marshalTopBtn.onclick = () => {
    updateMarshalFloorReadout();
    marshalDialog?.showModal();
  };
}
const closeMarshalBtn = document.getElementById('closeMarshalDialogBtn');
if (closeMarshalBtn) {
  closeMarshalBtn.onclick = () => {
    stopMarshalBeacon();
    marshalDialog?.close();
  };
}
marshalDialog?.addEventListener('close', () => stopMarshalBeacon());

const singleWhistleBtn = document.getElementById('marshalSingleWhistleBtn');
if (singleWhistleBtn) {
  singleWhistleBtn.onclick = () => V700.playWebMarshalWhistle({ durationMs: 680, tripleBlast: false });
}
const tripleWhistleBtn = document.getElementById('marshalTripleWhistleBtn');
if (tripleWhistleBtn) {
  tripleWhistleBtn.onclick = () => V700.playWebMarshalWhistle({ tripleBlast: true });
}

document.querySelectorAll('[data-marshal-torch]').forEach((btn) => {
  btn.onclick = () => {
    stopMarshalBeacon();
    const mode = btn.dataset.marshalTorch;
    const stage = document.getElementById('marshalBeaconStage');
    const lbl = document.getElementById('marshalBeaconLabel');
    if (!stage || !lbl || mode === 'OFF') return;
    if (mode === 'RED') {
      stage.style.background = '#b91c1c';
      stage.style.color = '#ffffff';
      lbl.textContent = '🔴 Red Night-Vision Camporee Torch Active';
    } else if (mode === 'WHITE') {
      stage.style.background = '#ffffff';
      stage.style.color = '#09141a';
      lbl.textContent = '🔦 Max White Floodlight Active';
    } else if (mode === 'STROBE') {
      let on = true;
      lbl.textContent = '🚨 Amber Marshal Strobe Active';
      stage.style.background = '#f59e0b';
      stage.style.color = '#09141a';
      marshalStrobeTimer = setInterval(() => {
        on = !on;
        stage.style.background = on ? '#f59e0b' : '#090d10';
        stage.style.color = on ? '#09141a' : '#f8fafc';
      }, 220);
    }
  };
});

const toggleFloorBtn = document.getElementById('marshalTimerToggleBtn');
if (toggleFloorBtn) {
  toggleFloorBtn.onclick = () => {
    if (marshalFloorSec <= 0) marshalFloorSec = 60;
    setMarshalFloorRunning(!marshalFloorRunning);
  };
}
const resetFloorBtn = document.getElementById('marshalTimerResetBtn');
if (resetFloorBtn) {
  resetFloorBtn.onclick = () => {
    marshalFloorSec = 60;
    setMarshalFloorRunning(false);
  };
}
document.querySelectorAll('[data-marshal-sec]').forEach((btn) => {
  btn.onclick = () => {
    marshalFloorSec = Number(btn.dataset.marshalSec) || 60;
    setMarshalFloorRunning(true);
  };
});

// =========================================================================
// v19.4.0 Camp-Truck Hands-Free 4-Tile Driving & Staging Cockpit + 14pt AAA
// =========================================================================
const campTruckDialog = document.getElementById('campTruckCockpitDialog');
function openCampTruckCockpitModal() {
  const trEl = document.getElementById('campTruckCockpitTranscript');
  if (trEl) trEl.textContent = V700.buildWebCampTruckCockpitBriefing(appState);
  campTruckDialog?.showModal();
}

const cockpitTopBtn = document.getElementById('campTruckCockpitTopBtn');
if (cockpitTopBtn) {
  cockpitTopBtn.onclick = () => {
    document.getElementById('quickToolsPopover')?.hidePopover?.();
    openCampTruckCockpitModal();
  };
}
const closeCockpitBtn = document.getElementById('closeCampTruckDialogBtn');
if (closeCockpitBtn) {
  closeCockpitBtn.onclick = () => campTruckDialog?.close();
}
const cockpitReadBtn = document.getElementById('cockpitTileReadEventBtn');
if (cockpitReadBtn) {
  cockpitReadBtn.onclick = () => {
    const brief = V700.buildWebCampTruckCockpitBriefing(appState);
    const trEl = document.getElementById('campTruckCockpitTranscript');
    if (trEl) trEl.textContent = brief;
    speakBrowserPa(brief);
  };
}
const cockpitMemoBtn = document.getElementById('cockpitTileVoiceMemoBtn');
if (cockpitMemoBtn) {
  cockpitMemoBtn.onclick = () => {
    campTruckDialog?.close();
    openVoiceMemoModal();
  };
}
const largePrintTopBtn = document.getElementById('largePrintTopBtn');
if (largePrintTopBtn) {
  largePrintTopBtn.onclick = () => {
    document.getElementById('quickToolsPopover')?.hidePopover?.();
    let nextOn = false;
    ensureSignedInAndSave((st) => {
      const cur = st.accessibilityAndCockpit || V700.buildDefaultWebAccessibilityAndCockpit();
      nextOn = !cur.largePrintPdfEnabled;
      st.accessibilityAndCockpit = { ...cur, largePrintPdfEnabled: nextOn };
    });
    showBanner(nextOn ? '🔎 14pt WCAG AAA Large-Print Outdoor Mode Enabled ✓' : 'Standard print sizing restored.');
  };
}
const warRoomTopBtn = document.getElementById('warRoomTopBtn');
if (warRoomTopBtn) {
  warRoomTopBtn.onclick = () => {
    document.getElementById('quickToolsPopover')?.hidePopover?.();
    let nextOn = false;
    ensureSignedInAndSave((st) => {
      const cur = { ...V700.buildDefaultWebCouncilFederationHub(), ...(st.councilFederation || {}) };
      nextOn = !cur.warRoomDualPaneEnabled;
      st.councilFederation = { ...cur, warRoomDualPaneEnabled: nextOn };
    });
    showBanner(nextOn ? '🖥️ Dual-Pane HQ War-Room Layout Enabled (Radio + Shelter + Live Ops) ✓' : 'Single-pane workspace restored.');
  };
}

// =========================================================================
// v21.1.0 Wave 11: Clean Google-Calendar-Style Photography & RATA Range Command
// =========================================================================
const toggleCleanPhotosBtn = document.getElementById('toggleCleanPhotosBtn');
if (toggleCleanPhotosBtn) {
  toggleCleanPhotosBtn.onclick = () => {
    let nextPhotos = true;
    ensureSignedInAndSave((st) => {
      nextPhotos = st.showCleanEventPhotos === false;
      st.showCleanEventPhotos = nextPhotos;
    });
    showBanner(nextPhotos ? 'Clean seasonal & event cover photos enabled' : 'Compact text-only view enabled');
  };
}

const cleanCoverFileInput = document.getElementById('cleanCoverFileInput');
if (cleanCoverFileInput) {
  cleanCoverFileInput.onchange = async (ev) => {
    const file = ev.target?.files?.[0];
    const actId = window.__pendingCoverUploadActId;
    if (!file || !actId) return;
    try {
      const cleanDataUrl = await V700.stripExifAndResizeCoverFile(file, 960);
      ensureSignedInAndSave((st) => {
        const act = (st.activities || []).find((x) => x.id === actId);
        if (act) {
          act.coverPhotoKey = 'CUSTOM';
          act.coverPhotoDataUrl = cleanDataUrl;
        }
      });
      showBanner('Cover photo updated (EXIF & GPS metadata stripped)');
    } catch {
      showBanner('Could not process selected photo.');
    }
  };
}

const rataDialog = document.getElementById('rataRangeCommandDialog');
let rataModalSection = 'RATIO';
let rataTimerTick = null;

function printWebRataMarshalReport() {
  const cfg = { ...V700.buildDefaultWebRataRangeCommand(), ...(appState.rataRangeCommand || {}) };
  const spec = V700.WEB_RATA_DISCIPLINES.find((d) => d.code === cfg.activeDiscipline) || V700.WEB_RATA_DISCIPLINES[0];
  const evalRes = V700.evaluateWebRataRatio(cfg);
  const ranked = V700.rankWebRataPostalScores(cfg.postalScores);
  const w = window.open('', '_blank', 'width=860,height=920');
  if (!w) return;
  w.document.write(`<!DOCTYPE html><html><head><meta charset="utf-8"/><title>Frontier RATA Range Marshal Report</title>
    <style>
      body{font-family:system-ui,-apple-system,sans-serif;padding:28px 34px;color:#1f1f1f;line-height:1.45;}
      h1{font-size:19px;margin:0 0 4px;color:#0b57d0;}
      h2{font-size:13.5px;margin:18px 0 6px;border-bottom:1px solid #dfe4ec;padding-bottom:4px;}
      .meta{font-size:12px;color:#444746;}
      table{width:100%;border-collapse:collapse;font-size:12px;margin-top:6px;}
      th,td{border:1px solid #dfe4ec;padding:6px 8px;text-align:left;}
      th{background:#f0f4f9;}
    </style></head><body>
    <h1>FRONTIER DISTRICT • RATA RANGE MARSHAL &amp; ARMORER REPORT</h1>
    <div class="meta">Hawk Mountain Council • Beaver Family Service Center (610) 926-3406 ext. 1218 / 1225 • Zero Youth PII</div>
    <h2>1. Discipline, Credentials &amp; GTSS Ratio Verification</h2>
    <div><strong>${escapeHtml(spec.label)}</strong> (${escapeHtml(cfg.activeTrackContext)}) • Status: <strong>${escapeHtml(cfg.lineStatus)}</strong></div>
    <div>Verdict: <strong>${escapeHtml(evalRes.badge)}</strong> — ${escapeHtml(evalRes.detail)}</div>
    <div>Range Officer: ${escapeHtml(cfg.rangeOfficerLeadName || '________________')} • Credential: ${escapeHtml(cfg.credentialCertIdNote || spec.requiredCredential)}</div>
    <h2>2. Firing-Line Relay Schedule (${(cfg.relays || []).length} Relays • ${cfg.relayDurationMinutes}m Blocks)</h2>
    <table><thead><tr><th>Relay #</th><th>Time</th><th>Unit / Den</th><th>Benches</th><th>Shooters</th><th>Status</th></tr></thead><tbody>
      ${(cfg.relays || []).length ? cfg.relays.map((r) => `<tr><td>#${r.relayNumber}</td><td>${escapeHtml(r.timeLabel)}</td><td>${escapeHtml(r.unitLabel)}</td><td>${escapeHtml(r.benchAssignment)}</td><td>${r.shooterCount}</td><td>${escapeHtml(r.status)}</td></tr>`).join('') : '<tr><td colspan="6">No relays queued.</td></tr>'}
    </tbody></table>
    <h2>3. Armorer Ammunition, CO2, Target &amp; PPE Sanitation Ledger</h2>
    <table><thead><tr><th>Item</th><th>Lot #</th><th>Issued</th><th>Returned</th><th>Expended</th><th>Variance</th></tr></thead><tbody>
      ${(cfg.armorerLots || []).length ? cfg.armorerLots.map((l) => {
        const variance = (Number(l.issuedQty) || 0) - ((Number(l.returnedUnfiredQty) || 0) + (Number(l.expendedQty) || 0));
        return `<tr><td>${escapeHtml(l.itemLabel)}</td><td>${escapeHtml(l.lotCode || '—')}</td><td>${l.issuedQty}</td><td>${l.returnedUnfiredQty}</td><td>${l.expendedQty}</td><td>${variance}</td></tr>`;
      }).join('') : '<tr><td colspan="6">No armorer lots logged.</td></tr>'}
    </tbody></table>
    <h2>4. Zero-PII Postal Shoot Qualifier Standings (Unit # + Bib # Only)</h2>
    <table><thead><tr><th>Rank</th><th>Shooter Bib #</th><th>Unit #</th><th>Discipline</th><th>Points</th><th>X-Rings</th></tr></thead><tbody>
      ${ranked.length ? ranked.map((s, idx) => `<tr><td>#${idx + 1}</td><td>${escapeHtml(s.shooterBib)}</td><td>${escapeHtml(s.unitLabel)}</td><td>${escapeHtml(s.discipline)}</td><td>${s.points}</td><td>${s.xRingCount}X</td></tr>`).join('') : '<tr><td colspan="6">No postal qualifiers logged.</td></tr>'}
    </tbody></table>
    <script>window.onload=()=>setTimeout(()=>window.print(),200);<\/script></body></html>`);
  w.document.close();
}

function renderRataDialogBody() {
  const body = document.getElementById('rataDialogBody');
  if (!body) return;
  const cfg = { ...V700.buildDefaultWebRataRangeCommand(), ...(appState.rataRangeCommand || {}) };
  const spec = V700.WEB_RATA_DISCIPLINES.find((d) => d.code === cfg.activeDiscipline) || V700.WEB_RATA_DISCIPLINES[0];
  const evalRes = V700.evaluateWebRataRatio(cfg);
  const remSec = cfg.relayEndEpochMs > Date.now() ? Math.max(0, Math.floor((cfg.relayEndEpochMs - Date.now()) / 1000)) : 0;
  const timerStr = remSec > 0
    ? `Stop ${String(Math.floor(remSec / 60)).padStart(2, '0')}:${String(remSec % 60).padStart(2, '0')}`
    : `Start ${cfg.relayDurationMinutes}m Relay`;
  const isHold = cfg.lineStatus === 'CEASEFIRE_HOLD';
  const ranked = V700.rankWebRataPostalScores(cfg.postalScores);

  body.innerHTML = `
    <img class="clean-cover-banner no-print" src="/photos/photo_compass_topo.jpg" alt="Frontier RATA Range Command" />
    <div class="subtile">
      <div class="row-between">
        <div>
          <strong>${escapeHtml(spec.label)} • Relay #${cfg.activeRelayNumber}</strong>
          <div class="muted">${escapeHtml(cfg.lineStatus === 'HOT_FIRING' ? 'Hot Line — Firing Active' : isHold ? 'CEASEFIRE HOLD — Ground All Equipment' : 'Cold Line — Safe / Target Pull')}</div>
        </div>
        <span class="pill ${evalRes.pillClass}">${escapeHtml(evalRes.badge)}</span>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:4px;">
        <button type="button" id="rataToggleHoldBtn" style="${isHold ? '' : 'background:var(--coral-bg);color:var(--coral);border-color:transparent;'}">${isHold ? 'Clear Hold -> Cold Line' : '🚨 Ceasefire Hold'}</button>
        <button type="button" class="primary" id="rataToggleTimerBtn">${escapeHtml(timerStr)}</button>
        <button type="button" id="rataNextRelayBtn">Next Relay →</button>
        <button type="button" id="rataPrintPdfBtn">🖨️ Marshal PDF</button>
      </div>
    </div>

    <div class="photo-chip-row">
      ${[
        ['RATIO', 'Ratios & Command'],
        ['RELAYS', `Relays (${(cfg.relays || []).length})`],
        ['ARMORER', `Armorer (${(cfg.armorerLots || []).length})`],
        ['POSTAL', `Postal Shoot (${(cfg.postalScores || []).length})`],
      ].map(([k, lbl]) => `<button type="button" class="pill-chip ${rataModalSection === k ? 'active' : ''}" data-rata-sec="${k}">${escapeHtml(lbl)}</button>`).join('')}
    </div>

    ${rataModalSection === 'RATIO' ? `
      <div class="subtile">
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
          <label class="muted">RATA Discipline
            <select id="rataDisciplineSel">
              ${V700.WEB_RATA_DISCIPLINES.map((d) => `<option value="${d.code}" ${cfg.activeDiscipline === d.code ? 'selected' : ''}>${escapeHtml(d.label)}</option>`).join('')}
            </select>
          </label>
          <label class="muted">Program Track
            <select id="rataTrackSel">
              <option value="CUB_SCOUTS" ${cfg.activeTrackContext === 'CUB_SCOUTS' ? 'selected' : ''}>Cub Scouts</option>
              <option value="SCOUTS_BSA" ${cfg.activeTrackContext === 'SCOUTS_BSA' ? 'selected' : ''}>Scouts BSA / Venturing</option>
              <option value="DAY_CAMP" ${cfg.activeTrackContext === 'DAY_CAMP' ? 'selected' : ''}>District Day Camp</option>
            </select>
          </label>
        </div>
        <div class="muted">${escapeHtml(spec.ageRuleNote)}<br/><strong>${escapeHtml(evalRes.detail)}</strong></div>
        <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;">
          <label class="muted">Active Benches<input type="number" min="1" max="32" id="rataBenchesInp" value="${cfg.activeFiringBenches}" /></label>
          <label class="muted">Certified RSO / Lead<input type="number" min="0" max="16" id="rataRsoInp" value="${cfg.certifiedRsoOrRangemasters}" /></label>
          <label class="muted">Line Coaches<input type="number" min="0" max="32" id="rataCoachInp" value="${cfg.certifiedInstructorsOrCoaches}" /></label>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
          <label class="muted">Range Officer Name<input id="rataLeadInp" value="${escapeHtml(cfg.rangeOfficerLeadName || '')}" placeholder="Range Officer" /></label>
          <label class="muted">Credential / Cert ID<input id="rataCertInp" value="${escapeHtml(cfg.credentialCertIdNote || '')}" placeholder="${escapeHtml(spec.requiredCredential)}" /></label>
        </div>
        <button type="button" class="primary" id="rataSaveRatioBtn">Save Credentials &amp; Ratios</button>
        <div style="border-top:1px solid var(--border);padding-top:8px;display:grid;gap:6px;">
          <strong>"Is the Line Ready?" Command Sequence</strong>
          ${V700.WEB_RATA_BRIEFING_STEPS.map(([sk, sl]) => {
            const done = (cfg.checkedCommandSteps || []).includes(sk);
            return `<label style="display:flex;gap:8px;align-items:center;font-size:13px;cursor:pointer;"><input type="checkbox" style="width:auto;" data-rata-step="${sk}" ${done ? 'checked' : ''} /><span>${escapeHtml(sl)}</span></label>`;
          }).join('')}
        </div>
      </div>
    ` : ''}

    ${rataModalSection === 'RELAYS' ? `
      <div class="subtile">
        <div style="display:grid;grid-template-columns:1.2fr 0.9fr 1fr 0.7fr auto;gap:8px;align-items:end;">
          <label class="muted">Unit / Den #<input id="rataRelUnit" placeholder="Pack 307 Den 2" /></label>
          <label class="muted">Time<input id="rataRelTime" value="9:30 AM" /></label>
          <label class="muted">Benches<input id="rataRelBench" value="Benches A–D" /></label>
          <label class="muted">Shooters<input id="rataRelQty" type="number" min="1" max="32" value="6" /></label>
          <button type="button" class="primary" id="rataAddRelayBtn">+ Relay</button>
        </div>
        <div style="display:grid;gap:6px;margin-top:6px;">
          ${(cfg.relays || []).length ? cfg.relays.map((r) => `
            <div class="row-between" style="padding:8px 10px;border-radius:10px;background:var(--surface);">
              <span><strong>Relay #${r.relayNumber}</strong> • ${escapeHtml(r.unitLabel)} (${escapeHtml(r.timeLabel)} • ${escapeHtml(r.benchAssignment)} • ${r.shooterCount} shooters)</span>
              <div style="display:flex;gap:6px;">
                <button type="button" class="pill ${r.status === 'ON_LINE' ? 'good' : r.status === 'STAGED' ? 'warn' : ''}" data-rata-cycle-rel="${escapeHtml(r.id)}">${escapeHtml(r.status)}</button>
                <button type="button" data-rata-del-rel="${escapeHtml(r.id)}">✕</button>
              </div>
            </div>
          `).join('') : '<div class="muted">No relays queued yet.</div>'}
        </div>
      </div>
    ` : ''}

    ${rataModalSection === 'ARMORER' ? `
      <div class="subtile">
        <div style="display:grid;grid-template-columns:1.3fr 0.8fr 0.7fr 0.7fr 0.7fr auto;gap:8px;align-items:end;">
          <label class="muted">Ammo / Target<input id="rataLotItem" placeholder=".22 Brick / Arrows / BBs" /></label>
          <label class="muted">Lot #<input id="rataLotCode" placeholder="CCI-27A" /></label>
          <label class="muted">Issued<input id="rataLotIss" type="number" min="0" value="500" /></label>
          <label class="muted">Ret<input id="rataLotRet" type="number" min="0" value="120" /></label>
          <label class="muted">Exp<input id="rataLotExp" type="number" min="0" value="380" /></label>
          <button type="button" class="primary" id="rataAddLotBtn">+ Lot</button>
        </div>
        <div style="display:grid;gap:6px;margin-top:6px;">
          ${(cfg.armorerLots || []).length ? cfg.armorerLots.map((l) => {
            const v = (Number(l.issuedQty) || 0) - ((Number(l.returnedUnfiredQty) || 0) + (Number(l.expendedQty) || 0));
            return `<div class="row-between" style="padding:8px 10px;border-radius:10px;background:var(--surface);">
              <span><strong>${escapeHtml(l.itemLabel)}</strong> ${l.lotCode ? `(Lot ${escapeHtml(l.lotCode)})` : ''} — Issued ${l.issuedQty} • Ret ${l.returnedUnfiredQty} • Exp ${l.expendedQty}</span>
              <div style="display:flex;gap:6px;align-items:center;">
                <span class="pill ${v === 0 ? 'good' : 'warn'}">${v === 0 ? 'Reconciled' : `Var ${v}`}</span>
                <button type="button" data-rata-del-lot="${escapeHtml(l.id)}">✕</button>
              </div>
            </div>`;
          }).join('') : '<div class="muted">No armorer lots logged yet.</div>'}
        </div>
      </div>
    ` : ''}

    ${rataModalSection === 'POSTAL' ? `
      <div class="subtile">
        <div style="display:grid;grid-template-columns:1fr 1fr 0.8fr 0.8fr auto;gap:8px;align-items:end;">
          <label class="muted">Unit #<input id="rataPostUnit" placeholder="Troop 358" /></label>
          <label class="muted">Shooter Bib #<input id="rataPostBib" placeholder="R-104" /></label>
          <label class="muted">Points<input id="rataPostPts" type="number" min="0" value="46" /></label>
          <label class="muted">X-Rings<input id="rataPostX" type="number" min="0" value="2" /></label>
          <button type="button" class="primary" id="rataAddPostalBtn">+ Score</button>
        </div>
        <div style="display:grid;gap:6px;margin-top:6px;">
          ${ranked.length ? ranked.map((s, idx) => `
            <div class="row-between" style="padding:8px 10px;border-radius:10px;background:var(--surface);">
              <span><strong>#${idx + 1} Bib ${escapeHtml(s.shooterBib)}</strong> (${escapeHtml(s.unitLabel)} • ${escapeHtml(s.discipline)})</span>
              <div style="display:flex;gap:6px;align-items:center;">
                <span class="pill good">${s.points} pts • ${s.xRingCount}X</span>
                <button type="button" data-rata-del-post="${escapeHtml(s.id)}">✕</button>
              </div>
            </div>
          `).join('') : '<div class="muted">No postal target qualifiers recorded yet (Zero Youth PII — Unit # &amp; Bib # only).</div>'}
        </div>
      </div>
    ` : ''}
  `;

  const saveRata = (mutator) => {
    ensureSignedInAndSave((st) => {
      st.rataRangeCommand = { ...V700.buildDefaultWebRataRangeCommand(), ...(st.rataRangeCommand || {}) };
      mutator(st.rataRangeCommand);
    });
    renderRataDialogBody();
  };

  body.querySelectorAll('[data-rata-sec]').forEach((b) => {
    b.onclick = () => {
      rataModalSection = b.dataset.rataSec;
      renderRataDialogBody();
    };
  });

  const holdBtn = document.getElementById('rataToggleHoldBtn');
  if (holdBtn) {
    holdBtn.onclick = () => saveRata((rc) => {
      rc.lineStatus = rc.lineStatus === 'CEASEFIRE_HOLD' ? 'COLD_SAFE' : 'CEASEFIRE_HOLD';
      rc.relayEndEpochMs = 0;
    });
  }
  const timerBtn = document.getElementById('rataToggleTimerBtn');
  if (timerBtn) {
    timerBtn.onclick = () => saveRata((rc) => {
      if (rc.relayEndEpochMs > Date.now()) {
        rc.relayEndEpochMs = 0;
        rc.lineStatus = 'COLD_SAFE';
      } else {
        rc.relayEndEpochMs = Date.now() + (Number(rc.relayDurationMinutes) || 15) * 60000;
        rc.lineStatus = 'HOT_FIRING';
      }
    });
  }
  const nextBtn = document.getElementById('rataNextRelayBtn');
  if (nextBtn) {
    nextBtn.onclick = () => saveRata((rc) => {
      Object.assign(rc, V700.advanceWebRataRelay(rc));
    });
  }
  const pdfBtn = document.getElementById('rataPrintPdfBtn');
  if (pdfBtn) pdfBtn.onclick = () => printWebRataMarshalReport();

  const discSel = document.getElementById('rataDisciplineSel');
  if (discSel) discSel.onchange = () => saveRata((rc) => { rc.activeDiscipline = discSel.value; });
  const trkSel = document.getElementById('rataTrackSel');
  if (trkSel) trkSel.onchange = () => saveRata((rc) => { rc.activeTrackContext = trkSel.value; });
  const saveRatioBtn = document.getElementById('rataSaveRatioBtn');
  if (saveRatioBtn) {
    saveRatioBtn.onclick = () => saveRata((rc) => {
      rc.activeFiringBenches = Math.max(1, Math.min(32, Number(document.getElementById('rataBenchesInp')?.value) || 8));
      rc.certifiedRsoOrRangemasters = Math.max(0, Math.min(16, Number(document.getElementById('rataRsoInp')?.value) || 0));
      rc.certifiedInstructorsOrCoaches = Math.max(0, Math.min(32, Number(document.getElementById('rataCoachInp')?.value) || 0));
      rc.rangeOfficerLeadName = document.getElementById('rataLeadInp')?.value.trim() || '';
      rc.credentialCertIdNote = document.getElementById('rataCertInp')?.value.trim() || '';
    });
  }
  body.querySelectorAll('[data-rata-step]').forEach((cb) => {
    cb.onchange = () => saveRata((rc) => {
      const sk = cb.dataset.rataStep;
      const set = new Set(rc.checkedCommandSteps || []);
      if (cb.checked) set.add(sk); else set.delete(sk);
      rc.checkedCommandSteps = Array.from(set);
    });
  });

  const addRelayBtn = document.getElementById('rataAddRelayBtn');
  if (addRelayBtn) {
    addRelayBtn.onclick = () => {
      const unitLabel = document.getElementById('rataRelUnit')?.value.trim();
      if (!unitLabel) return;
      const timeLabel = document.getElementById('rataRelTime')?.value.trim() || 'TBD';
      const benchAssignment = document.getElementById('rataRelBench')?.value.trim() || 'Benches A–D';
      const shooterCount = Math.max(1, Math.min(32, Number(document.getElementById('rataRelQty')?.value) || 6));
      saveRata((rc) => {
        const list = Array.isArray(rc.relays) ? rc.relays : [];
        const nextNum = list.reduce((mx, x) => Math.max(mx, x.relayNumber || 0), 0) + 1;
        const status = list.some((x) => x.status === 'ON_LINE') ? 'STAGED' : 'ON_LINE';
        rc.relays = [...list, { id: `rel-${Date.now()}`, relayNumber: nextNum, timeLabel, unitLabel, benchAssignment, shooterCount, status }];
        if (status === 'ON_LINE') rc.activeRelayNumber = nextNum;
      });
    };
  }
  body.querySelectorAll('[data-rata-cycle-rel]').forEach((b) => {
    b.onclick = () => saveRata((rc) => {
      const order = ['STAGED', 'ON_LINE', 'COMPLETE'];
      rc.relays = (rc.relays || []).map((r) => r.id === b.dataset.rataCycleRel ? { ...r, status: order[(order.indexOf(r.status) + 1) % order.length] } : r);
    });
  });
  body.querySelectorAll('[data-rata-del-rel]').forEach((b) => {
    b.onclick = () => saveRata((rc) => { rc.relays = (rc.relays || []).filter((r) => r.id !== b.dataset.rataDelRel); });
  });

  const addLotBtn = document.getElementById('rataAddLotBtn');
  if (addLotBtn) {
    addLotBtn.onclick = () => {
      const itemLabel = document.getElementById('rataLotItem')?.value.trim();
      if (!itemLabel) return;
      const lotCode = document.getElementById('rataLotCode')?.value.trim() || '';
      const issuedQty = Math.max(0, Number(document.getElementById('rataLotIss')?.value) || 0);
      const returnedUnfiredQty = Math.max(0, Number(document.getElementById('rataLotRet')?.value) || 0);
      const expendedQty = Math.max(0, Number(document.getElementById('rataLotExp')?.value) || 0);
      saveRata((rc) => {
        rc.armorerLots = [...(rc.armorerLots || []), { id: `lot-${Date.now()}`, itemLabel, lotCode, issuedQty, returnedUnfiredQty, expendedQty, eyeEarSanitized: true }];
      });
    };
  }
  body.querySelectorAll('[data-rata-del-lot]').forEach((b) => {
    b.onclick = () => saveRata((rc) => { rc.armorerLots = (rc.armorerLots || []).filter((l) => l.id !== b.dataset.rataDelLot); });
  });

  const addPostalBtn = document.getElementById('rataAddPostalBtn');
  if (addPostalBtn) {
    addPostalBtn.onclick = () => {
      const unitLabel = document.getElementById('rataPostUnit')?.value.trim();
      const shooterBib = document.getElementById('rataPostBib')?.value.trim();
      if (!unitLabel || !shooterBib) return;
      const points = Math.max(0, Number(document.getElementById('rataPostPts')?.value) || 0);
      const xRingCount = Math.max(0, Number(document.getElementById('rataPostX')?.value) || 0);
      saveRata((rc) => {
        rc.postalScores = [...(rc.postalScores || []), { id: `ps-${Date.now()}`, discipline: rc.activeDiscipline, unitLabel, shooterBib, points, xRingCount }];
      });
    };
  }
  body.querySelectorAll('[data-rata-del-post]').forEach((b) => {
    b.onclick = () => saveRata((rc) => { rc.postalScores = (rc.postalScores || []).filter((s) => s.id !== b.dataset.rataDelPost); });
  });
}

function openRataRangeCommandModal(trackHint = '') {
  if (trackHint && ['CUB_SCOUTS', 'SCOUTS_BSA', 'DAY_CAMP'].includes(trackHint) && !appState.rataRangeCommand) {
    appState.rataRangeCommand = { ...V700.buildDefaultWebRataRangeCommand(), activeTrackContext: trackHint };
  }
  renderRataDialogBody();
  if (rataTimerTick) clearInterval(rataTimerTick);
  rataTimerTick = setInterval(() => {
    if (rataDialog?.open && (appState.rataRangeCommand?.relayEndEpochMs || 0) > Date.now()) {
      const btn = document.getElementById('rataToggleTimerBtn');
      if (btn) {
        const rem = Math.max(0, Math.floor((appState.rataRangeCommand.relayEndEpochMs - Date.now()) / 1000));
        btn.textContent = `Stop ${String(Math.floor(rem / 60)).padStart(2, '0')}:${String(rem % 60).padStart(2, '0')}`;
      }
    }
  }, 1000);
  rataDialog?.showModal();
}

const rataQuickTopBtn = document.getElementById('rataQuickTopBtn');
if (rataQuickTopBtn) {
  rataQuickTopBtn.onclick = () => {
    document.getElementById('quickToolsPopover')?.hidePopover?.();
    openRataRangeCommandModal();
  };
}
const closeRataDialogBtn = document.getElementById('closeRataDialogBtn');
if (closeRataDialogBtn) {
  closeRataDialogBtn.onclick = () => {
    if (rataTimerTick) { clearInterval(rataTimerTick); rataTimerTick = null; }
    rataDialog?.close();
  };
}

render();
initFirebase();
