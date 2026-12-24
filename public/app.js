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
  setDoc,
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

function buildDefaultState() {
  const year = 2027;
  return {
    schemaVersion: 3,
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
      { id: `cub-fall-${year}`, title: 'Cub Scout Fall Event', track: 'CUB_SCOUTS', categoryKey: 'CUB_FALL', cycleYear: year, seasonLabel: 'Fall', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 40, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `cub-pinewood-${year}`, title: 'District Pinewood Derby', track: 'CUB_SCOUTS', categoryKey: 'PINEWOOD_DERBY', cycleYear: year, seasonLabel: 'Winter / Spring', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 50, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `cub-spring-${year}`, title: 'Cub Scout Spring Event', track: 'CUB_SCOUTS', categoryKey: 'CUB_SPRING', cycleYear: year, seasonLabel: 'Spring', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 40, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `bsa-first-aid-${year}`, title: 'Scouts BSA First Aid Meet', track: 'SCOUTS_BSA', categoryKey: 'FIRST_AID_MEET', cycleYear: year, seasonLabel: 'Fall', targetDate: '', dateLockStatus: 'NEEDS_DATE', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 45, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Lock Fall date ≥18m ahead w/ Council Activities Committee', done: false }] },
      { id: `day-camp-ops-${year}`, title: 'District Day Camp Operations & Support', track: 'DAY_CAMP', categoryKey: 'DAY_CAMP_OPS', cycleYear: year, seasonLabel: 'Summer', targetDate: '', dateLockStatus: 'DAY_CAMP_COUNCIL', venue: '', registrationUrl: '', feePerYouth: 0, fixedCostEstimate: 0, perScoutVariableCost: 0, expectedYouthForBudget: 60, promoStage: 'NOT_STARTED', checkedInUnits: 0, checkedInYouth: 0, checkedInAdults: 0, budgetNotes: '', unitParticipation: {}, checklist: [{ id: '1', title: 'Sync supplemental stations & volunteers w/ Day Camp Lead', done: false }] }
    ],
    teamMembers: [],
    firstAidMeet: {
      stationName: 'Station 1',
      problemDurationSec: 720,
      activeScenarioTitle: DEFAULT_SCENARIOS[0].title,
      scenarios: DEFAULT_SCENARIOS.map((s) => s.title),
      patrolScores: [],
      importedStationScores: {}
    },
    derbyAndCheckIn: {
      carsPassedInspection: 0,
      carsInPitRepair: 0,
      heatsCompleted: 0,
      currentHeatLabel: 'Scale & Inspection Open',
      unitCheckIns: [],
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
  showBanner(`Permission or sync issue (${operationType}). Sign in with your authorized Google account.`);
  throw new Error(JSON.stringify(errInfo));
}

function showBanner(html, isIframeFallback = false) {
  const el = document.getElementById('authNotice');
  el.style.display = 'flex';
  const openLink = isIframeFallback
    ? `<a class="btn-link primary" href="${standaloneUrl.toString()}" target="_blank" rel="noopener noreferrer">Open in Browser to Sign In</a>`
    : '';
  el.innerHTML = `<span>${html}</span>${openLink}`;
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
    if (unsubWorkspace) {
      unsubWorkspace();
      unsubWorkspace = null;
    }
    currentUser = user;
    const authBtn = document.getElementById('authBtn');
    if (!user) {
      authBtn.textContent = 'Sign in with Google';
      document.getElementById('nativeBridgeNotice').style.display = 'none';
      render();
      return;
    }

    authBtn.textContent = `Signed in (${user.displayName || user.email || 'Account'}) • Sign Out`;
    document.getElementById('authNotice').style.display = 'none';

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

    // Connectivity verification inside onAuthStateChanged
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
              const parsed = JSON.parse(data.payloadJson);
              const venuesRaw = parsed.venueDirectory?.length ? parsed.venueDirectory : DEFAULT_VENUES;
              appState = {
                ...buildDefaultState(),
                ...parsed,
                leadershipContacts: mergeLeadershipContacts(parsed.leadershipContacts),
                medicalScenarios: parsed.medicalScenarios?.length ? parsed.medicalScenarios : DEFAULT_SCENARIOS,
                venueDirectory: venuesRaw.map((v) =>
                  v.id === 'ven-hmc' && v.name === 'Hawk Mountain Council Service Center' ? DEFAULT_VENUES[1] : v
                ),
              };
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
  appState.schemaVersion = 3;
  appState.updatedAtEpochMs = Date.now();
  render();

  const wsPath = `activitiesWorkspaces/${user.uid}`;
  try {
    await setDoc(doc(db, 'activitiesWorkspaces', user.uid), {
      ownerId: user.uid,
      payloadJson: JSON.stringify(appState),
      schemaVersion: 3,
      updatedAt: new Date().toISOString(),
    });
  } catch (err) {
    handleFirestoreError(err, 'write', wsPath);
  }
}

function computeMultiStationStandings(fa) {
  const buckets = new Map();
  const allLists = [];
  if (fa?.patrolScores?.length) allLists.push(fa.patrolScores);
  Object.values(fa?.importedStationScores || {}).forEach((lst) => {
    if (Array.isArray(lst)) allLists.push(lst);
  });
  allLists.forEach((list) => {
    list.forEach((s) => {
      const key = `${(s.unitLabel || '').trim().toLowerCase()}::${(s.patrolName || '').trim().toLowerCase()}`;
      const cur = buckets.get(key) || { unitLabel: s.unitLabel, patrolName: s.patrolName, stations: 0, total: 0, clinical: 0 };
      const pts = (Number(s.sceneSafety20) || 0) + (Number(s.primarySkill40) || 0) + (Number(s.teamwork20) || 0) + (Number(s.emsTransport20) || 0);
      cur.stations += 1;
      cur.total += pts;
      cur.clinical += (Number(s.primarySkill40) || 0) + (Number(s.sceneSafety20) || 0);
      buckets.set(key, cur);
    });
  });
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

function render() {
  document.body.classList.toggle('gym-tv', gymTvActive);
  const yr = appState.selectedCycleYear || 2027;
  const yrActs = (appState.activities || []).filter((a) => a.cycleYear === yr);
  const distActs = yrActs.filter((a) => a.track !== 'DAY_CAMP');
  const locked = distActs.filter((a) => a.dateLockStatus === 'COUNCIL_LOCKED').length;
  const standings = computeMultiStationStandings(appState.firstAidMeet);
  const confirmedTeam = (appState.teamMembers || []).filter((m) => m.stage === 'CONFIRMED' || m.stage === 'APPOINTED').length;

  document.getElementById('kpiStrip').innerHTML = `
    <div class="kpi"><div class="kpi-label">Cycle Year</div><div class="kpi-val">${yr}</div></div>
    <div class="kpi"><div class="kpi-label">18m Council Locks</div><div class="kpi-val">${locked}/${distActs.length}</div></div>
    <div class="kpi"><div class="kpi-label">Support Team</div><div class="kpi-val">${confirmedTeam} Confirmed</div></div>
    <div class="kpi"><div class="kpi-label">First Aid Patrols</div><div class="kpi-val">${standings.length} Ranked</div></div>
    <div class="kpi"><div class="kpi-label">Derby Cars Passed</div><div class="kpi-val">${appState.derbyAndCheckIn?.carsPassedInspection || 0}</div></div>
  `;

  document.querySelectorAll('#navDock button').forEach((b) => {
    b.classList.toggle('active', b.dataset.tab === activeTab);
  });

  const canvas = document.getElementById('mainCanvas');

  if (gymTvActive) {
    document.getElementById('navDock').style.display = 'none';
    document.getElementById('heroSection').style.display = 'none';
    const rowsHtml = gymTvMode === 'FIRST_AID'
      ? (standings.length
          ? standings.map((s, idx) => `
              <div class="tv-row">
                <span>#${idx + 1} ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</span>
                <span style="color:var(--emerald);">${s.total} pts (${s.stations} stn)</span>
              </div>`).join('')
          : `<div class="tv-row"><span>Awaiting First Patrol Scores from Station Judges...</span><span>0 pts</span></div>`)
      : (appState.derbyAndCheckIn?.rankHeats || []).map((h) => `
          <div class="tv-row">
            <span>${escapeHtml(h.rankLabel)} (${escapeHtml(h.timeLabel)})</span>
            <span style="color:${h.status === 'ON_TRACK' ? 'var(--copper)' : h.status === 'DONE' ? 'var(--emerald)' : 'var(--muted)'};">${escapeHtml(h.status)}</span>
          </div>`).join('');

    canvas.innerHTML = `
      <div class="tv-board" style="margin-top:20px;">
        <div class="row-between">
          <div>
            <div class="eyebrow">LIVE STADIUM / GYM-TV DISPLAY • FRONTIER DISTRICT</div>
            <h2 style="font-size:32px;margin:4px 0;">${gymTvMode === 'FIRST_AID' ? 'Scouts BSA Fall First Aid Meet Standings' : 'District Pinewood Derby Live Race Board'}</h2>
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
    canvas.innerHTML = `
      <div class="row-between" style="margin-bottom:14px;">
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
          <h3>Recruit Ad-Hoc Support Team Member (Cubs • First Aid Meet • Day Camp)</h3>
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
                    <div class="muted">${escapeHtml(m.focusTrack)} • Radio ${escapeHtml(m.radioChannel || 'Ch 1 HQ')} • Arrival ${escapeHtml(m.arrivalTime || '7:45 AM')}</div>
                  </div>
                  <button type="button" class="pill good" data-stage-tm="${escapeHtml(m.id)}">${escapeHtml(m.stage)} ↻</button>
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
      btn.onclick = () => {
        window.__fahDirFilter = btn.dataset.dirFilter;
        render();
      };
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
          notes: ''
        });
      });
    };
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
    canvas.innerHTML = `
      <div class="grid-2">
        ${venues.map((v) => `
          <div class="card">
            <h3>${escapeHtml(v.name)}</h3>
            <div class="muted">${escapeHtml(v.address)}</div>
            <div class="subtile">
              <div><strong>Capacity:</strong> ${escapeHtml(v.capacity)}</div>
              <div><strong>Rain Backup:</strong> ${escapeHtml(v.rainBackup)}</div>
              <div><strong>COI &amp; Permit:</strong> ${escapeHtml(v.coiNotes)}</div>
              <div><strong>Nearest ER:</strong> ${escapeHtml(v.nearestEr)}</div>
            </div>
            <div class="row-between">
              <a class="btn-link" href="https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(v.address)}" target="_blank" rel="noopener noreferrer">Open in Google Maps</a>
              <span class="muted">${escapeHtml(v.notes)}</span>
            </div>
          </div>
        `).join('')}
      </div>
    `;
  } else if (activeTab === 'EVENT_DAY') {
    canvas.innerHTML = `
      <div class="grid-2">
        <div class="card">
          <h3>Fall First Aid Meet Patrol Scorer (Zero Youth PII)</h3>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
            <input id="faUnit" value="Troop 358" placeholder="Troop #" />
            <input id="faPatrol" placeholder="Patrol Name" />
          </div>
          <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px;">
            <label class="muted">Safety/20<input id="faS1" type="number" min="0" max="20" value="18" /></label>
            <label class="muted">Skill/40<input id="faS2" type="number" min="0" max="40" value="36" /></label>
            <label class="muted">Team/20<input id="faS3" type="number" min="0" max="20" value="18" /></label>
            <label class="muted">EMS/20<input id="faS4" type="number" min="0" max="20" value="18" /></label>
          </div>
          <button type="button" class="primary" id="saveFaBtn">Record Patrol Score</button>
          <div style="display:grid;gap:8px;">
            ${standings.map((s, idx) => `
              <div class="subtile"><div class="row-between"><strong>#${idx + 1} ${escapeHtml(s.unitLabel)} • ${escapeHtml(s.patrolName)}</strong><span class="pill good">${s.total} pts</span></div></div>
            `).join('')}
          </div>
        </div>

        <div class="card">
          <h3>Pinewood Derby Heats &amp; Inspection</h3>
          <div class="row-between">
            <span>Cars Passed Weigh-In (≤ 5.00 oz): <strong>${appState.derbyAndCheckIn?.carsPassedInspection || 0}</strong></span>
            <button type="button" class="emerald" id="passCarBtn">+1 Pass Car</button>
          </div>
          <div style="display:grid;gap:8px;">
            ${(appState.derbyAndCheckIn?.rankHeats || []).map((h) => `
              <div class="subtile">
                <div class="row-between">
                  <span><strong>${escapeHtml(h.rankLabel)}</strong> (${escapeHtml(h.timeLabel)})</span>
                  <button type="button" class="pill" data-heat-id="${escapeHtml(h.id)}">${escapeHtml(h.status)} ↻</button>
                </div>
              </div>
            `).join('')}
          </div>
        </div>
      </div>
    `;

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

    document.getElementById('passCarBtn').onclick = () => {
      ensureSignedInAndSave((st) => {
        st.derbyAndCheckIn.carsPassedInspection = (st.derbyAndCheckIn.carsPassedInspection || 0) + 1;
      });
    };

    canvas.querySelectorAll('[data-heat-id]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.dataset.heatId;
        ensureSignedInAndSave((st) => {
          const h = st.derbyAndCheckIn.rankHeats.find((x) => x.id === id);
          if (!h) return;
          const order = ['QUEUED', 'ON_TRACK', 'DONE'];
          h.status = order[(order.indexOf(h.status) + 1) % order.length];
        });
      };
    });
  } else {
    const reportBody = [
      `HAWK MOUNTAIN COUNCIL • COUNCIL ACTIVITIES COMMITTEE REPORT (${yr})`,
      `${appState.profile?.districtName || 'Frontier District'} • Prepared by ${appState.profile?.name || 'Chad D. Geist'}`,
      `────────────────────────────────────────────────────`,
      ...yrActs.map((a) => `• ${a.title}: ${a.targetDate || 'Date Pending'} [${a.dateLockStatus}] ${a.venue ? '@ ' + a.venue : ''}`),
      ``,
      `Confirmed / Appointed Support Team Members: ${confirmedTeam}`,
      `First Aid Meet Ranked Patrols: ${standings.length} • Pinewood Cars Inspected: ${appState.derbyAndCheckIn?.carsPassedInspection || 0}`
    ].join('\n');

    canvas.innerHTML = `
      <div class="card">
        <div class="row-between">
          <h3>Council Activities Committee &amp; DE Status Report</h3>
          <div style="display:flex;gap:8px;">
            <button type="button" class="primary" id="openGdocBtn">Copy &amp; Open New Google Doc</button>
            <button type="button" onclick="window.print()">Print / Save PDF</button>
          </div>
        </div>
        <pre class="subtile" style="white-space:pre-wrap;margin:0;">${escapeHtml(reportBody)}</pre>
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
