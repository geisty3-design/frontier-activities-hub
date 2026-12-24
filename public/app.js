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

const urlParams = new URLSearchParams(window.location.search);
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

function buildDefaultState() {
  const year = 2027;
  return {
    schemaVersion: 4,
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
      { id: `cub-fall-${year}`, title: 'Cub Scout Fall Event', track: 'CUB_SCOUTS', categoryKey: 'CUB_FALL', cycleYear: year, seasonLabel: 'Fall', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 40, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `cub-pinewood-${year}`, title: 'District Pinewood Derby', track: 'CUB_SCOUTS', categoryKey: 'PINEWOOD_DERBY', cycleYear: year, seasonLabel: 'Winter / Spring', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 50, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `cub-spring-${year}`, title: 'Cub Scout Spring Event', track: 'CUB_SCOUTS', categoryKey: 'CUB_SPRING', cycleYear: year, seasonLabel: 'Spring', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 40, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `bsa-first-aid-${year}`, title: 'Scouts BSA First Aid Meet', track: 'SCOUTS_BSA', categoryKey: 'FIRST_AID_MEET', cycleYear: year, seasonLabel: 'Fall', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 45, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock Fall date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `day-camp-ops-${year}`, title: 'District Day Camp Operations & Support', track: 'DAY_CAMP', categoryKey: 'DAY_CAMP_OPS', cycleYear: year, seasonLabel: 'Summer', targetDate: '', dateLockStatus: 'DAY_CAMP_COUNCIL', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 60, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetIncome: 0, budgetExpenses: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Sync supplemental stations & volunteers w/ Day Camp Lead', done: false }] }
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
let auth = null;
let db = null;
let currentUser = null;
let unsubWorkspace = null;
let unsubChairRoom = null;
let subscribedChairRoomCode = '';
let liveRoomSubmissions = [];

// Guest Station Judge state (?judgeRoom=CODE&station=Station+N)
let guestRoomMeta = null;
let guestRoomLoaded = false;
let guestMySubmissions = [];
let unsubGuestJudge = null;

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
  if (!db || !currentUser || guestRoomParam) return;
  const code = String(appState.firstAidMeet?.liveRoom?.roomCode || '').trim().toUpperCase();
  if (!/^[A-Z0-9]{8,16}$/.test(code)) {
    if (unsubChairRoom) {
      unsubChairRoom();
      unsubChairRoom = null;
      subscribedChairRoomCode = '';
      liveRoomSubmissions = [];
    }
    return;
  }
  if (subscribedChairRoomCode === code && unsubChairRoom) return;
  if (unsubChairRoom) {
    unsubChairRoom();
    unsubChairRoom = null;
  }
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
  if (window.self !== window.top) {
    showBanner('Previewing inside an embedded frame — open in a full tab to use Google Sign-In.', true);
  }
  const res = await fetch('/firebase-applet-config.json');
  if (!res.ok) return;
  const cfg = await res.json();
  const app = initializeApp(cfg);
  auth = getAuth(app);
  db = getFirestore(app, cfg.firestoreDatabaseId);

  onAuthStateChanged(auth, async (user) => {
    if (unsubWorkspace) { unsubWorkspace(); unsubWorkspace = null; }
    if (unsubChairRoom) { unsubChairRoom(); unsubChairRoom = null; subscribedChairRoomCode = ''; }
    if (unsubGuestJudge) { unsubGuestJudge(); unsubGuestJudge = null; }

    currentUser = user;
    const authBtn = document.getElementById('authBtn');
    if (!user) {
      authBtn.textContent = 'Sign in with Google';
      document.getElementById('nativeBridgeNotice').style.display = 'none';
      guestRoomMeta = null;
      guestRoomLoaded = false;
      guestMySubmissions = [];
      render();
      return;
    }

    authBtn.textContent = `Signed in (${user.displayName || user.email || 'Account'}) • Sign Out`;
    document.getElementById('authNotice').style.display = 'none';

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
  appState.schemaVersion = 4;
  appState.updatedAtEpochMs = Date.now();
  syncChairLiveRoomSubscription();
  render();

  const wsPath = `activitiesWorkspaces/${user.uid}`;
  try {
    await setDoc(doc(db, 'activitiesWorkspaces', user.uid), {
      ownerId: user.uid,
      payloadJson: JSON.stringify(appState),
      schemaVersion: 4,
      updatedAt: new Date().toISOString(),
    });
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

function render() {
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
  const confirmedTeam = (appState.teamMembers || []).filter((m) => m.stage === 'CONFIRMED' || m.stage === 'APPOINTED').length;
  const room = appState.firstAidMeet?.liveRoom || {};

  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Cycle Year</div><div class="kpi-val">${yr}</div></div>
    <div class="kpi"><div class="kpi-label">18m Council Locks</div><div class="kpi-val">${locked}/${distActs.length}</div></div>
    <div class="kpi"><div class="kpi-label">Support Team</div><div class="kpi-val">${confirmedTeam} Confirmed</div></div>
    <div class="kpi"><div class="kpi-label">First Aid Patrols</div><div class="kpi-val">${standings.length} Ranked ${room.roomCode ? `(${room.roomCode})` : ''}</div></div>
    <div class="kpi"><div class="kpi-label">Derby Cars Passed</div><div class="kpi-val">${appState.derbyAndCheckIn?.carsPassedInspection || 0}</div></div>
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

    let rowsHtml = '';
    if (gymTvMode === 'FIRST_AID') {
      rowsHtml = standings.length
        ? standings.map((s, idx) => `
            <div class="tv-row">
              <span>#${idx + 1} ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</span>
              <span style="color:var(--emerald);">${s.total} pts (${s.stations} stn)</span>
            </div>`).join('')
        : `<div class="tv-row"><span>Awaiting First Patrol Scores${room.roomCode ? ` in Live Room ${escapeHtml(room.roomCode)}` : ''}...</span><span>0 pts</span></div>`;
    } else if (heats.length > 0) {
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
      rowsHtml = (appState.derbyAndCheckIn?.rankHeats || []).map((h) => `
        <div class="tv-row">
          <span>${escapeHtml(h.rankLabel)} (${escapeHtml(h.timeLabel)})</span>
          <span style="color:${h.status === 'ON_TRACK' ? 'var(--copper)' : h.status === 'DONE' ? 'var(--emerald)' : 'var(--muted)'};">${escapeHtml(h.status)}</span>
        </div>`).join('');
    }

    canvas.innerHTML = `
      <div class="tv-board" style="margin-top:20px;">
        <div class="row-between">
          <div>
            <div class="eyebrow">LIVE STADIUM / GYM-TV DISPLAY • FRONTIER DISTRICT ${room.roomCode && gymTvMode === 'FIRST_AID' ? `• ROOM ${escapeHtml(room.roomCode)}` : ''}</div>
            <h2 style="font-size:32px;margin:4px 0;">${gymTvMode === 'FIRST_AID' ? 'Scouts BSA Fall First Aid Meet Standings' : 'District Pinewood Derby Perfect-N Race Board'}</h2>
          </div>
          <div style="display:flex;gap:8px;">
            <button type="button" id="tvSwitchModeBtn" class="primary">${gymTvMode === 'FIRST_AID' ? 'Switch to Pinewood Derby' : 'Switch to First Aid Meet'}</button>
            <button type="button" id="tvExitBtn">Exit Gym-TV</button>
          </div>
        </div>
        ${rowsHtml}
      </div>
    `;
    document.getElementById('tvSwitchModeBtn').onclick = () => {
      gymTvMode = gymTvMode === 'FIRST_AID' ? 'DERBY' : 'FIRST_AID';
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
    canvas.innerHTML = `
      <div style="display:grid;gap:18px;">
        <div class="row-between">
          <div>
            <strong style="font-size:16px;">${yr} Yearly Activities &amp; 18-Month Council Date-Lock Radar</strong>
            <div class="muted">Select dates via Council Activities Committee at least 18 months ahead.</div>
          </div>
          <div style="display:flex;gap:8px;">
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
                <div class="muted">
                  Registered Units: <strong>${regUnits}</strong> • Youth: <strong>${a.checkedInYouth || 0}</strong> • Adults: <strong>${a.checkedInAdults || 0}</strong>
                  ${a.budgetNotes ? `<br/>Notes: ${escapeHtml(a.budgetNotes)}` : ''}
                </div>
                <div class="row-between">
                  <a class="btn-link" href="${buildGoogleCalendarUrl(a)}" target="_blank" rel="noopener noreferrer">+ Google Calendar</a>
                  <span class="muted">Promo: ${escapeHtml(a.promoStage)}</span>
                </div>
              </div>
            `;
          }).join('')}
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
    const contacts = mergeLeadershipContacts(appState.leadershipContacts);
    const dirFilter = window.__fahDirFilter || 'ALL';
    const shownContacts = contacts.filter((c) => {
      if (dirFilter === 'FRONTIER') return /Frontier|District/i.test(`${c.relationship} ${c.roleTitle}`);
      if (dirFilter === 'COUNCIL') return /Beaver|Council/i.test(c.relationship) || String(c.phone || '').includes('926-3406');
      return true;
    });

    canvas.innerHTML = `
      <div style="display:grid;gap:16px;">
        <div class="card">
          <h3>Ad-Hoc Support Team, Service Hours &amp; Volunteer Appreciation Certificates</h3>
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:10px;">
            <input id="tmName" placeholder="Volunteer Name" />
            <select id="tmTrack">
              <option value="CUB_SCOUTS">Cub Scouts (3 Events)</option>
              <option value="SCOUTS_BSA">Scouts BSA (First Aid Meet)</option>
              <option value="DAY_CAMP">District Day Camp Support</option>
            </select>
            <input id="tmRole" placeholder="Station / Event Role" />
            <select id="tmRadio">
              <option>Ch 1 HQ</option>
              <option>Ch 3 Medical</option>
              <option>Ch 5 Reg/Parking</option>
              <option>Ch 7 Stations</option>
            </select>
          </div>
          <div><button type="button" class="primary" id="addTmBtn">+ Save Team Member</button></div>
          <div style="display:grid;gap:10px;">
            ${members.length === 0 ? `<div class="muted">No Support Team recruits yet — add prospects above; syncs live to your Pixel.</div>` : members.map((m) => `
              <div class="subtile">
                <div class="row-between">
                  <div>
                    <strong>${escapeHtml(m.name)}</strong> — ${escapeHtml(m.roleTitle)}
                    <div class="muted">${escapeHtml(m.focusTrack)} • Radio ${escapeHtml(m.radioChannel || 'Ch 1 HQ')} • Served: <strong>${m.eventsServedCount || 0} evt (${m.serviceHours || 0}h)</strong></div>
                  </div>
                  <div style="display:flex;gap:6px;flex-wrap:wrap;">
                    <button type="button" data-log-hr="${escapeHtml(m.id)}">+1 Event (+4h)</button>
                    <button type="button" data-cert-tm="${escapeHtml(m.id)}">Certificate PDF</button>
                    <button type="button" class="pill good" data-stage-tm="${escapeHtml(m.id)}">${escapeHtml(m.stage)} ↻</button>
                  </div>
                </div>
              </div>
            `).join('')}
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
    canvas.querySelectorAll('[data-dir-filter]').forEach((btn) => {
      btn.onclick = () => { window.__fahDirFilter = btn.dataset.dirFilter; render(); };
    });
    document.getElementById('addTmBtn').onclick = () => {
      const name = document.getElementById('tmName').value.trim();
      if (!name) return;
      const focusTrack = document.getElementById('tmTrack').value;
      const roleTitle = document.getElementById('tmRole').value.trim() || 'Support Team Member';
      const radioChannel = document.getElementById('tmRadio').value;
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
    canvas.innerHTML = `
      <div class="row-between" style="margin-bottom:12px;">
        <div>
          <strong>Frontier Venues &amp; Tactical Site-Map Pinboard</strong>
          <div class="muted">Click anywhere on a venue tactical grid to drop HQ, Medical, Track, Shelter, or Station pins (synced with Pixel PDFs).</div>
        </div>
      </div>
      <div class="grid-2">
        ${venues.map((v) => {
          const vPins = allPins.filter((p) => p.venueId === v.id);
          return `
            <div class="card">
              <h3>${escapeHtml(v.name)}</h3>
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
                  return `<g><circle cx="${cx}" cy="${cy}" r="7" fill="${col}"/><text x="${Math.min(315, cx + 10)}" y="${cy + 4}" fill="#edf6f8" font-size="11" font-weight="700">${escapeHtml(p.label)}</text></g>`;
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
                <div><strong>Nearest ER:</strong> ${escapeHtml(v.nearestEr)}</div>
              </div>
              <div class="row-between">
                <a class="btn-link" href="https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(v.address)}" target="_blank" rel="noopener noreferrer">Open in Google Maps</a>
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
    const activeHeat = heats.find((h) => !h.completed) || heats[heats.length - 1];
    const rotSlots = generateStationRotationGrid(appState.rotationConfig);
    const baseOrigin = window.location.origin;

    canvas.innerHTML = `
      <div style="display:grid;gap:18px;">
        <div class="grid-2">
          <div class="card">
            <div class="row-between">
              <h3>Live Multi-Judge Room &amp; First Aid Scorer</h3>
              ${room.roomCode ? `<span class="pill ${room.isOpen ? 'good' : 'warn'}">${room.isOpen ? 'LIVE' : 'LOCKED'} • ${escapeHtml(room.roomCode)}</span>` : ''}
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
                <strong>${activeHeat.completed ? `All ${heats.length} Heats Complete` : `ON TRACK • Heat #${activeHeat.heatNumber} of ${heats.length}`}</strong>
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

        <div class="card">
          <div class="row-between">
            <div>
              <h3>Cub Event &amp; Day Camp Station Rotation Bell Matrix</h3>
              <div class="muted">Zero-collision cyclic Pack/Den rotation schedule (${appState.rotationConfig?.blockMinutes || 25}m station + ${appState.rotationConfig?.passingMinutes ?? 5}m transition).</div>
            </div>
            <button type="button" onclick="window.print()">Print Rotation Matrix</button>
          </div>
          <div class="grid-2">
            ${rotSlots.map((slot) => `
              <div class="subtile">
                <strong>Period ${slot.periodNumber} (${escapeHtml(slot.startClock)} – ${escapeHtml(slot.endClock)})</strong>
                <div class="muted">${slot.assignments.map((a) => `• ${escapeHtml(a.group)} → ${escapeHtml(a.station)}`).join('<br/>')}</div>
              </div>
            `).join('')}
          </div>
        </div>
      </div>
    `;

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
    const reportBody = [
      `HAWK MOUNTAIN COUNCIL • COUNCIL ACTIVITIES & NOMINATING REPORT (${yr})`,
      `${appState.profile?.districtName || 'Frontier District'} • Prepared by ${appState.profile?.name || 'Chad D. Geist'} (BSA ID ${appState.profile?.bsaId || '14690091'})`,
      `CC: Randy Michael Harders (District Chair) • Mandy Diana Hinkel (Vice-Chair) • Abby Rose Wertman (DE, ext. 1233)`,
      `────────────────────────────────────────────────────`,
      ...yrActs.map((a) => `• ${a.title}: ${a.targetDate || 'Date Pending'} [${a.dateLockStatus}] ${a.venue ? '@ ' + a.venue : ''}`),
      ``,
      `Support Team: ${confirmedTeam} Confirmed • ${totalHours} Logged Volunteer Service Hours`,
      `First Aid Meet Ranked Patrols: ${standings.length} • Pinewood Cars Inspected: ${appState.derbyAndCheckIn?.carsPassedInspection || 0}`,
      `Units Needing Commissioner/Membership Outreach (Andrew Rimby & Elizabeth Jane Witters): ${inactiveUnits.map((u) => u.unitLabel).join(', ') || 'All units active!'}`
    ].join('\n');

    canvas.innerHTML = `
      <div style="display:grid;gap:18px;">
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
            <h3>Council Activities, DE &amp; Nominating Recognition Dossier</h3>
            <div style="display:flex;gap:8px;">
              <button type="button" class="primary" id="openGdocBtn">Copy &amp; Open New Google Doc</button>
              <button type="button" onclick="window.print()">Print / Save PDF</button>
            </div>
          </div>
          <pre class="subtile" style="white-space:pre-wrap;margin:0;">${escapeHtml(reportBody)}</pre>
        </div>
      </div>
    `;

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
