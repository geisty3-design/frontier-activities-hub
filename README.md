# Frontier Activities Hub

**Offline-first Native Kotlin + Jetpack Compose Pixel App & Companion Gym-TV Live Leaderboard PWA for the Frontier District Activities Lead & Support Team**

Built for **Chad D. Geist** (`BSA ID: 14690091`) • **Frontier District, Hawk Mountain Council** (`Beaver Family Service Center, 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406`)

> **Official Position Blueprint & Zero-PII Guardrails:** Built directly from Hawk Mountain Council's **District Activities Lead** and **District Activities Support Team Member** position descriptions. Strictly zero youth PII — all event check-ins, CSV imports, Pinewood Derby awards, and First Aid Meet scorecards track aggregate headcounts or Unit # / Patrol Name / Car # only.

---

## What's New in v11.0.0 (Wave 3) — Scouting America SAFE & Shooting Sports Range Pre-Flight Vault, 1:8 Rangemaster Throughput Calculator, 1-Page Laminated EAP & EMS Gate Card, Severe-Weather Shelter Roll-Call, Campsite/Pit-Table Matrix, Tote Calibration Radar & Field Marshal Strobe/Whistle

1. **Interactive Scouting America SAFE & Shooting Sports Range Pre-Flight Sign-Off Vault (`ext. 1233` & `ext. 1225`):** Timestamped event-morning safety checklists for `Archery`, `BB Gun`, `Slingshot`, `Campfire Arena`, `Parking / EMS Fire-Lane`, and `Two-Deep Leadership` with Rangemaster / Safety Lead credential notes and 1-tap signed Compliance PDF export for **Abby Rose Wertman (`ext. 1233`)** and **Andrew Nam (`ext. 1225`)**.
2. **Shooting Sports Rangemaster Ratio & Hourly Bay Throughput Calculator:** Computes Scouting America `1:8` certified Rangemaster & Two-Deep Line/Waiting Marshal staffing, maximum Scouts per rotation block, hourly throughput (`Scouts/hr`), and full-day capacity buffer from your firing bays, relay minutes, and expected youth turnout.
3. **1-Page Laminated Emergency Action Plan (EAP) & 911 EMS Gate-Drop Card PDF:** High-visibility red-bordered printable station card auto-filled with your venue's WGS84 HQ & Parking GPS coordinates, 911 EMS Gate-Drop protocol, `Ch 3 Medical` radio net, nearest Hospital ER address, Event Health Officer, and Hawk Mountain Council emergency extensions (`(610) 926-3406`, `ext. 1225`, `ext. 1233`, `ext. 1224`, `ext. 1218`).
4. **Severe-Weather Shelter Unit Accountability Roll-Call Board (`Pixel + Watch 4 + Web HQ`):** Automatically surfaces whenever a 30-Minute GTSS Weather Hold is active (or drilled on demand), pulling *only* your checked-in/registered Packs & Troops into a live `Accounted For ✓` shelter roll-call synced across Pixel Phone, **Pixel Watch 4**, Web HQ, and `?eventBoard=<CODE>`.
5. **Campsite, Pavilion & Pit-Table Capacity Assignment Matrix:** Assign checked-in/registered Troops and Packs to HMSR campsites, pavilions, or gym pit tables with live capacity-overbooking alerts and instant broadcast onto your public Unit Leader Live Board (`?eventBoard=<CODE>`).
6. **Gear Tote Calibration, Inspection & Restock Expiration Radar:** Track `5.00 oz` Pinewood Derby scale calibration dates, First-Aid tote trauma restock expirations, bowstring/eye-pro checks, and fire-extinguisher inspection tags on the equipment totes *you* enter — wired directly into `WorkManager` proactive alerts.
7. **Field Marshal Night-Strobe, Dual-Tone Whistle & Floor Timer Toolbar:** 1-thumb Pixel, **Pixel Watch 4**, and Web HQ utility featuring a full-screen Red Night-Vision Camporee Torch & Amber Marshal Strobe, zero-asset synthesized dual-frequency referee pea-whistle (`AudioTrack` PCM on Android + Web `AudioContext` on Web HQ), and `30s / 60s / 2m / 5m` gym floor timer with haptics.

---

## What's New in v10.0.0 (Wave 2) — Gate Cash & Check Deposit Transmittal (`ext. 1212`), Black Pug CSV Delta Diff, Closing-Flags Landscape Unit Certificates, Camporee Commissary Scaler, Support Team Comms Blast, Resizable Material You Widget v2 & Per-Organization Google Calendar Routing

1. **Event-Day Walk-In Fee, Cash & Check Deposit Envelope Tally (`ext. 1212`):** Reconciles pre-paid Black Pug registrations against event-day walk-in Youth/Adult counts, bill/coin cash denominations (`$20/$10/$5/$1/Coins`), itemized Unit checks (`Pack/Troop #`, `Check #`, `Amount`), and Two-Deep adult verification — generating a 1-page **Beaver Family Service Center Deposit Transmittal PDF** for **Linda Preston (`ext. 1212`)**, plus wrist walk-in tallying (`-1Y / +1Y / +1A`) on **Pixel Watch 4**.
2. **Black Pug / Council CSV "Delta Diff" Importer:** Compares a fresh Friday-night registration CSV against your previous import (or current workspace roster) strictly in RAM (discarding all Youth PII) to highlight `🆕 Newly Registered Packs/Troops`, `📈 Headcount Jumps`, and `🥗 New Anonymous Dietary Flags` before merging.
3. **Instant Closing-Flags Unit Participation & "Honor Patrol / Pack Streamer" Batch Landscape PDF:** Generates multi-page `11×8.5"` landscape Frontier District participation, Honor Unit, or Championship Gold Streamer certificates for every checked-in Pack, Troop, or Patrol (`zero youth PII`).
4. **Multi-Day Camporee Commissary & Cracker-Barrel Shopping List Scaler:** Auto-computes bulk cracker-barrel/commissary quantities, `5-gal` potable water jugs, `20-lb` ice bags, `48-qt` coolers, and labeled allergy-safe substitute packs from your real checked-in Youth + Adult headcounts and anonymous dietary flags.
5. **Support Team Channel & Station Comms Blast:** 1-tap Group SMS (`smsto:`) and BCC Gmail (`mailto:`) dispatch scoped to your confirmed Support Team channels (`Ch 3 Medical & Safety`, `Station Judges`, `Track & Pit Crew`, `Ch 1 HQ`, or `All Confirmed`).
6. **Resizable Material You Pixel Home-Screen Command Widget (`v2`):** Horizontal & vertical resizable Android 12–16 Material You dynamic-color widget with live countdown badges to your next real event, auto-expanding multi-event queue, and 1-tap `+ Event`, `🎙️ Voice`, `🔊 20s Brief`, and `⚡ 30m Hold` launchers.
7. **Per-Organization Google Calendar Routing:** Map `Cub Scouts`, `Scouts BSA`, `District Day Camp`, and `Frontier District` to separate Google Calendars (e.g., personal calendar vs. shared Frontier District calendar) across both Pixel Phone and Web HQ.

---

## What's New in v9.0.0 (Wave 1) — Proactive Deadlines & Overdue Gear Alerts, Live NWS GTSS Venue Weather, What-If Break-Even Simulator, Google Sheets 2-Way Closeout, `.fahbackup` Restore, Roundtable Mode 6 & Pixel Watch 4 Quick-Judge

100% **user-only data (`zero pre-seeded / fake records`)**, **strictly zero youth PII**, and **zero main-thread blocking (`Dispatchers.IO`)** across your Pixel phone (`:app`), Pixel Watch 4 (`:wear`), and live Cloud Run Web & Gym-TV HQ:

1. **Automated Pixel Background Milestone & Overdue Gear Alerts (`WorkManager`):** Zero-battery 12-hour background worker + live in-app Radar alerting you *only* when your real events hit key cutoffs (`-18m` Date Lock, `-90d` COI/Range, `-60d` Reg Link, `-45d` Victoria Patch Cutoff, `-30d` Trophies, `-14d` Roundtable Push, `-7d` SAFE Pre-Flight) or when a signed-out District Gear Loan passes its `dueBackDate`.
2. **Live National Weather Service (`api.weather.gov`) GTSS Radar for Event Venue GPS:** Fetches real hourly forecasts, Rothfusz **Heat-Index** (summer Day Camp), NWS **Wind-Chill** (winter Klondike), wind gusts, precipitation probability, and active severe-weather alerts for your event's exact GPS coordinates — auto-prompting a 1-tap **30-Minute GTSS Weather Hold** whenever thunder/lightning/severe warnings fire.
3. **Interactive Break-Even Fee & "What-If" Rain-Turnout Simulator Slider:** Slide expected Youth turnout (`20 → 250`), rain/weather turnout drop-off (`50% → 100%`), and candidate per-Scout fee (`$0 → $65`) to compare Clear-Day vs. Rain-Day net surplus/deficit and lock a zero-deficit fee before emailing **Abby Rose Wertman (`ext. 1233`)** and **Victoria Krott (`ext. 1210`)**.
4. **Google Sheets Two-Way Financial, Receipt & Turnout Workbook Publisher (`ext. 1212`):** Publishes a real 3-tab Google Sheet (`Event Budgets & Turnout` with live `=I2-J2` & `=SUM(...)` formulas, `Receipts & Scout Shop`, and `Unit Turnout Summary`) in your Google Drive for **Linda Preston (`ext. 1212`)**, pulls updated actuals back into your workspace, and exports offline `.csv` closeout workbooks on Pixel & Web HQ.
5. **Offline Full-Workspace `.fahbackup` Snapshot & 1-Tap Restore (`Google Drive & Pixel Storage`):** Save timestamped `.fahbackup` bundles of your events, receipts, scorecards, gear loans, and templates to Google Drive or local storage with 1-tap restore across Pixel phone and Web HQ.
6. **Roundtable 1-Slide Projector Mode (`Gym-TV Mode 6`):** High-contrast **"Tonight at Frontier Roundtable"** projector screen (and 1-page printable PDF on Pixel) projecting *only* your upcoming events alongside crisp offline vector Registration & Volunteer Shift Signup QR codes.
7. **Pixel Watch 4 Wrist Run-of-Show Checkoff & Custom Scorecard Quick-Judge Deck:** Check off Run-of-Show timeline blocks (`✓ / ○`) and score Custom Competition patrols/teams (`-5 / +5 / Max`) right from your Pixel Watch 4 rotary crown over offline Bluetooth Wearable Data Layer.

---

## What's New in v8.0.0 — Two-Way Google Calendar Sync, 1-Tap Playbook Templates, Custom Competition Scorecards (Gym-TV Mode 5), Wrist/Phone Voice Field Notes, Gear Loan Tracker, Facility/COI Packets & Photo Lost & Found

100% **user-only data (`zero pre-seeded / fake records`)** and **zero main-thread blocking (`Dispatchers.IO`)** across your Pixel phone (`:app`), Pixel Watch 4 (`:wear`), and live Cloud Run Web & Gym-TV HQ:

1. **Two-Way Google Calendar Sync (`App ↔ Google Calendar` Push & Update):** Push any event you create (or update any changed date, venue, or playbook summary) directly back to your Google Calendar with automatic **`-14d`** and **`-2d`** popup reminders — on-device via `WRITE_CALENDAR` + `CalendarContract.Events` on your Pixel phone, and via client-side GSI OAuth 2.0 (`calendar.events`) with an explicit confirmation modal on Web HQ.
2. **1-Tap "Load Playbook Template" When *You* Create or Sync an Event:** Workspace stays 100% clean until you tap a template (`🏁 Pinewood Derby`, `🚑 First Aid Meet`, `🛷 Klondike / Camporee`, `🏕️ Cub Fall / Spring`, `🏹 Shooting Sports Range`, `☀️ Day Camp Support`) to populate tailored checklists and a full event-day Run-of-Show.
3. **Facility, Range & Non-Council COI Reservation Packet (`ext. 1218` & `ext. 1233`):** Build HMSR camp/range reservation sheets and non-council Certificate of Insurance (COI) requests pre-addressed to **Cole Mitchell (`ext. 1218`, Camping Support)**, **Abby Rose Wertman (`ext. 1233`, Frontier DE)**, and **Rudolph Clay Mayrhofer (Camping Chair)** with 1-Page PDF export + 1-tap Gmail PDF attachment.
4. **District Track & Gear Loan Sign-Out Tracker:** Empty-by-default sign-out ledger for when a Frontier Pack or Troop borrows the 4-lane Pinewood Derby track, electronic timer, 5.00 oz scale, canopies, or First Aid totes — complete with `OUT ON LOAN` / `OVERDUE` / `RETURNED ✓` badges, optional condition photo, and 1-tap SMS Return Reminders.
5. **Hands-Free Voice Field Notes on Pixel, Pixel Watch 4 & Web HQ (`🎙️ Voice → Action / AAR Fix / Roundtable Note`):** Dictate hands-free from your Pixel phone, your **Pixel Watch 4 wrist (`Deck 2B: 🎙️ WRIST VOICE NOTE → PIXEL`)**, or Web HQ and file notes automatically into your Committee Action Items, an Event's `What to Improve Next Year` (`aarFix`), or your next 2nd-Wednesday Roundtable Packet.
6. **Custom Competition Scorecard Builder (+ Full-Screen Gym-TV Mode 5 & Offline Judge QR):** Create custom 1–6 criteria rubrics (`Dutch Oven Cook-Off`, `Pioneering Gateway`, `Orienteering`, `Lego Derby`, etc.), score by Unit # + Patrol/Den/Entry # (zero youth PII), merge offline `FAH1|CCOMP|...` Judge QRs via CameraX, print 1-Page Awards PDFs, and project live standings on **Gym-TV Mode 5 (`CUSTOM_COMP`)**.
7. **Event-Day Zero-PII Photo Lost & Found Board (`#LF-01`):** Snap or attach a compact (`< 8 KB`) item thumbnail with `#LF-01` item code, found zone, and HQ pickup table — automatically broadcast live on your Unit Leader Event Board (`?eventBoard=<CODE>`).
8. **1-Tap Pre-Addressed Gmail + Attached PDF Dispatch & `🔊 20-Second Chair Audio Briefing`:** Attach generated 1-page PDFs directly into Gmail drafts for Abby (`1233`), Cole (`1218`), Victoria (`1210`), and Andrew Rimby on your Pixel phone, or tap **`🔊 20s Chair Briefing`** on your Pixel, Pixel Watch 4, or Web HQ to hear your real upcoming countdown, next milestone gate, open actions, gear loans, and next 2nd-Wed Roundtable spoken aloud.

---

## What's New in v7.2.0 — User-Only Events & First-Class Google Calendar Sync (Pixel Phone, Pixel Watch 4 & Web HQ)

Clears all pre-seeded / placeholder events and operational sample data so your app only contains events and records **you create or sync in from your Google Calendar**:

1. **Zero Pre-Seeded Events & User-Only Baseline (`schemaVersion = 6`):** Fresh installs and existing workspaces automatically migrate (`v5 → v6`) to strip untouched pre-seeded template events, sample Packs/Troops, sample gear totes, sample Scout Shop orders, and sample Day Camp roles — **while 100% preserving** any custom events, Google Calendar events, or events where you entered a date, venue, fee, check-in, note, or completed task (along with your official Beaver Family Service Center `(610) 926-3406` & Frontier District Committee leadership directory).
2. **First-Class Google Calendar Sync (`📅 Sync Google Calendar`):**
   - **Pixel Phone (`READ_CALENDAR` + `CalendarContract`):** Pick one or more on-device Google Calendars, filter by keyword, auto-classify or override event tracks (`Cub Scouts`, `Scouts BSA`, `Day Camp`), enable **Auto-Sync on App Launch**, or import any RFC 5545 `.ics` file / pasted feed with zero duplicates (`googleCalendarEventId`).
   - **Web & Gym-TV HQ (Client-Side GSI OAuth 2.0):** Connect directly to Google Calendar (`calendar.calendarlist.readonly` + `calendar.events.readonly`), choose calendars & date windows, or import `.ics` feeds straight into your synced Cloud workspace.
3. **Permanent Deletion Tombstones (`deletedActivityIds`) & `Clear All Events`:** Every event can be permanently deleted (or cleared in bulk via **`🗑 Clear All Events`**) without Cloud Sync or Watch Bluetooth Sync ever resurrecting removed events.
4. **Pixel Watch 4 Clean Wrist Sync (`v7.2.0`):** Strips legacy fallback stub events on your wrist and shows a clean empty-state prompt whenever a section has no user/calendar events yet.

---

## What's New in v7.1.0 — Decluttered 5-Organization Workspace Architecture (Pixel Phone, Pixel Watch 4 & Web HQ)

Separates every Scouting organization into its own crisp, uncluttered workspace so nothing feels crowded on your Pixel phone, your Pixel Watch 4 rotary crown, or the live Web HQ:

1. **🏕️ Cub Scouts (`Packs` Only):** Isolates the 3 yearly Cub Scout events (`Cub Scout Fall Event`, `District Pinewood Derby`, `Cub Scout Spring Event`) and **Frontier Cub Packs** (`Pack 307`, `333`, `358`, `585`) from Scouts BSA Troops, with focused 1-at-a-time sub-drawers for Pinewood Derby Perfect-N racing, Spring Regatta / Space Rocket / Fishing brackets, Den Rotation Matrix, and Cub Promo.
2. **⚜️ Scouts BSA (`Troops` Only):** Isolates the **Fall First Aid Meet**, **Klondike Derby & Camporee**, **12 Sealed Medical Scenarios**, and **Frontier Scouts BSA Troops** (`Troop 358`, `585`, `377`) from Cub Packs.
3. **☀️ District Day Camp:** Dedicated home for Summer Day Camp support, supplemental station & volunteer role commitments with the District Day Camp Lead, Camp Hospitality & 5-Gal Water Igloo Hydration Calculator, and Camp Station Rotation Bell Matrix.
4. **🧭 Frontier District Committee & Support Team:** Strictly separates **Frontier District Key 3 & Committee Chairs** (`Randy Michael Harders`, `Abby Rose Wertman`, `Andrew Rimby`, `Mandy Diana Hinkel`, `Chad Geist`, `Rudolph Clay Mayrhofer`, `Dudley Edward Snyder`, `Elizabeth Jane Witters`, `Andrew Clifford Heizmann`) from Beaver Service Center staff, alongside Volunteer Self-Signup QR (`?volunteerBoard=<CODE>`), Ad-Hoc Support Team, 2nd-Wed Roundtable (with separated Pack vs. Troop outreach nudges), Two-Way Unit Leader Live Board (`?eventBoard=<CODE>`), Tactical Radio Dispatch, Venues/GPS, and `Frontier Fieldhouse` Sync.
5. **🦅 Hawk Mountain Council & Beaver Family Service Center:** Dedicated home for **Beaver Family Service Center Staff (`(610) 926-3406` extensions)**, the **18-Month Council Activities Date-Lock Radar (`2027 → 2028+`)**, **Scout Shop Procurement Vault (`Victoria Krott ext. 1210`)**, **Accounting Receipt & Closeout Ledger (`Linda Preston ext. 1212` + Offline Camera OCR)**, **Zero-PII Council Safety Log (`Abby Rose Wertman ext. 1233`)**, and the **5-Section Master Council Binder Publisher** (Google Docs / Drive & PDF).
6. **Pixel Watch 4 Organization Wrist Filter (`v7.1.0`):** New top-of-wrist 5-Organization Selector (`🏕️ Cubs`, `⚜️ BSA`, `☀️ Camp`, `🧭 Dist`, `🦅 HMC`, `✦ All`) so spinning the crown shows only the 2–3 cards for your active organization (while automatically pinning any active 30m GTSS Weather Hold alert at the top).

---

## What's New in v7.0.0 — Volunteer Shift Self-Signup QR, Klondike & Spring Regatta Engines, Two-Way Unit Gate/AAR, Offline Receipt OCR, Watch Tactical Radio & Frontier Fieldhouse Sync

1. **Zero-Login Volunteer Self-Signup & Station Shift Board (`?volunteerBoard=<CODE>`):** Broadcast open event-day shifts (`HQ Check-In`, `5.00 oz Scale Inspector`, `First Aid Judge`, `Shooting Sports Rangemaster`, `Health Officer`, `Hospitality`) with zero login wall and zero PII (`allow list: if false`). Parents, Scouters, and EMTs scan 1 QR, sign in with Google to submit a private shift claim (`shiftClaims/{claimId}` visible only to the board owner & claimant), and appear in your Pixel & Web inbox for **1-tap `Approve into Support Team`**.
2. **Klondike Derby / Camporee & Cub Spring Regatta / Rocket / Fishing Scoring Engines:** Score Scouts BSA patrols across **14-point Sled Gear Inspection (`28 pts`)**, **6 Yukon Town Skill Checkpoints (`120 pts`)**, **Gold Nuggets (`25 pts`)**, and **Timed Sled Sprint Stopwatch**, plus Cub Scout **Double-Elimination Raingutter Regatta, Space Rocket Derby, and Fishing Derby** brackets & leaderboards (strictly zero youth PII — Patrol Name / Boat / Rocket / Tag # + Unit # only), projected live on **4-Mode Gym-TV**.
3. **Two-Way Unit Gate Check-In & Instant Post-Event Unit AAR Survey (`?eventBoard=<CODE>`):** Upgrade the Unit Leader Live Event Board into a two-way command portal — authenticated Cubmasters and Scoutmasters submit zero-PII **Gate Arrival Check-Ins** (`Unit #`, `Youth`, `Adults`, anonymous dietary counts) and **1–5 ★ Unit AAR Surveys** (*"What Scouts Loved"*, *"What to Improve Next Year"*), merging automatically into your Activity headcounts, AAR continuity cards, and Pixel Watch 4 wrist alerts.
4. **100% Offline On-Device Pixel Camera OCR for Receipts & Timer Sheets (`ML Kit Text Recognition v2`):** Snap any receipt or paper timer sheet completely offline on your Pixel (`com.google.mlkit:text-recognition:16.0.1`) to auto-extract merchant, date, `$` amount, invoice #, and category into **Linda Preston's (`ext. 1212`) Financial Closeout Ledger** — embedding compact receipt photo thumbnails straight into a **Multi-Page Accounting Closeout PDF**.
5. **Pixel Watch 4 Tactical Radio Dispatch Deck & Wrist Klondike Stopwatch (`v7.0.0` Wrist OTA):** Added **Deck 5B (`📻 HQ DISPATCH & 🛷 KLONDIKE`)** on your Pixel Watch 4 for 1-tap dispatches (`🚑 Med`, `🧊 H2O`, `🏁 Track`, `✅ Gate`) firing alerts + Bluetooth PA callouts on your Pixel Phone and a live ticker on `?eventBoard=<CODE>`, plus a count-up **Wrist Klondike Sled Sprint Stopwatch**. Install `v7.0.0` directly from your wrist using your `v6.1.0` built-in Watch OTA Auto-Updater!
6. **Real-World Venue WGS84 GPS, Satellite View & Turn-by-Turn Hospital ER Overlay:** Verified trailhead & HQ GPS coordinates for **HMSR (`40.5831, -76.0964`)**, **Beaver Family Service Center (`40.3982, -75.9522`)**, and **Oley Valley Fairgrounds (`40.3895, -75.7924`)**, interpolated tactical pin `lat, lon`, 1-tap **Satellite View**, **Parking GPS Brief**, and **Turn-by-Turn Hospital ER Navigation** (`Lehigh Valley Hospital–Schuylkill` & `Reading Hospital`).
7. **1-Tap Google Drive & Google Docs "Master Council & Roundtable Binder" Publisher:** Compiles all 5 leadership sections — **Abby Rose Wertman's (`ext. 1233`) DE Setup Sheet**, **Station Rotation & Scoring Summary**, **Andrew Clifford Heizmann's SAFE & YPT Readiness**, **Andrew Rimby's 2nd-Wed Roundtable Packet**, and **Linda Preston's (`ext. 1212`) Accounting Closeout** — into a Multi-Page Master Binder PDF (`Save to Google Drive` on Pixel) or a live Google Doc via client-side GSI OAuth 2.0 (`docs.new` fallback).
8. **Two-Way Cross-App Sync Bridge with `Frontier Fieldhouse` (`com.chadgeist.frontierfieldhouse`):** Syncs your Frontier Packs/Troops, 5 yearly District Activities, locked dates, and AAR notes two-way between `frontier-activities-db` and `frontier-fieldhouse-db` on Google Cloud (plus offline Pixel-to-Pixel `FAH1|FIELDHOUSE|` intent/clipboard beam).

---

## What's New in v6.1.0 — Built-In Pixel Watch 4 Wi-Fi/LTE & Phone Bluetooth OTA Auto-Updater

Once `FrontierActivitiesHub-pixelwatch4.apk` (`v6.1.0+`) is installed on your Pixel Watch 4 a single time, **all future watch updates happen directly on your wrist with zero ADB and zero third-party tools**:

1. **Standalone On-Watch Wi-Fi / LTE OTA Auto-Updater (`WatchOtaUpdater` + `PackageInstaller.Session`):** Automatically checks GitHub Releases on launch (when `Auto: ON ✓` is enabled), strictly isolates the `FrontierActivitiesHub-pixelwatch4.apk` asset (never downloading the phone APK), surfaces a green **`⬇ WATCH UPDATE READY`** banner at the top of your wrist, and installs in-place via Wear OS's native `PackageInstaller.Session` API.
2. **Offline Phone → Watch Bluetooth OTA Relay (`Wearable ChannelClient`):** Even at camp with zero Wi-Fi on your watch, tap **`Push Watch OTA Update via Bluetooth`** in your Pixel phone's `Settings → Pixel Watch 4 Companion & Watch OTA` card — or tap **`Phone BT`** right on your Pixel Watch 4 (`Deck 8: ⬇ WATCH OTA AUTO-UPDATER`) — and your Pixel phone downloads the Watch APK over 5G/Wi-Fi and streams it directly over Bluetooth to your wrist, automatically popping up the native Wear OS update prompt.

---

## What's New in v6.0.0 — Dedicated Native Pixel Watch 4 (Wear OS) App & Two-Way Offline Bluetooth Sync

Built in `:wear` (`FrontierActivitiesHub-pixelwatch4.apk`) with **Jetpack Compose for Wear OS** and signed with the identical package ID (`com.chadgeist.frontieractivities`) & release certificate as your Pixel phone so **Google Play Services Wearable Data Layer** syncs phone ↔ watch two-way over Bluetooth **100% offline** (zero extra sign-in):

1. **Remote Bluetooth PA Trigger Deck (`🔊 Speak on Phone` + Wrist Speaker Fallback):** Tap `🔊 Heat`, `🔊 Bell`, `🔊 1st Aid`, or `🔊 PA Hold` on your Pixel Watch 4 to fire voice announcements out of your Pixel phone's Bluetooth PA speaker across the gym—or toggle `⌚+📱` to also speak from the Pixel Watch 4's built-in hardware speaker.
2. **Wrist First Aid Meet & Station Rotation Timers (Rotary Crown + 2-Min Haptics):** Spin the Pixel Watch 4 crown to scroll all 8 wrist decks, start/pause/reset First Aid (`10m / 12m / 15m`) & Rotation Bell timers with crisp wrist vibration at `02:00` and `00:00`, and tap **`Next+🔊`** to advance `Period 1 → Period 2` across your Pixel phone, Gym-TV, and the Unit Leader Live Event Board simultaneously.
3. **Pinewood Derby Pit & Track Glance Card:** Live **On-Track** (`L1–L4 Car #s`) & **On-Deck** heats + current leader car on your wrist, with 1-tap **`🔊 Call`** and **`Next →`** heat advancement.
4. **1-Tap `⚡ 30m Weather Hold` Wrist Trigger & All-Clear Countdown:** Start or clear a 30-minute GTSS lightning/thunder hold straight from your wrist in the rain, synced two-way with your phone's lock-screen chronometer, widget, and Unit Leader Live Event Board.
5. **Trailhead Gate Headcount Clicker (`+1 Y`, `+5 Y`, `+1 A`, `-1`):** Cycle through your 5 Frontier activities and tally arriving Youth & Adults at the check-in gate (zero PII), syncing live into `checkedInYouth` and `checkedInAdults` on your phone.
6. **Pixel Watch 4 Swipeable Tile, Watch-Face Complication & Beaver Center Speed-Dial:** Add the **Frontier Activities HQ Tile** or **Frontier District Pulse** watch-face complication (`SHORT_TEXT` / `LONG_TEXT`), plus 1-tap wrist calling (`⌚`) or phone dialing (`📱`) to **Abby Rose Wertman (`ext. 1233`)**, **Cole Mitchell (`ext. 1218`)**, **Victoria Krott (`ext. 1210`)**, **Linda Preston (`ext. 1212`)**, and **Andrew Nam (`ext. 1225`)**.

### One-Time First Install of `FrontierActivitiesHub-pixelwatch4.apk` on Your Pixel Watch 4
- **From Your Pixel Phone (No Computer Needed):** Download `FrontierActivitiesHub-pixelwatch4.apk` (`v6.1.0`) onto your Pixel phone and push it once over Wi-Fi using **Wear Installer 2** or **Bugjaeger** (enable *Settings → System → About → tap Build Number 7× → Developer Options → Wireless Debugging* on your Pixel Watch 4). After that one-time install, all future watch updates install natively via the built-in **Watch OTA Auto-Updater** or **Phone Bluetooth OTA Relay**!
- **Or from Laptop (`adb`):** `adb pair <watch-ip>:<pair-port>` → `adb connect <watch-ip>:<connect-port>` → `adb install -r FrontierActivitiesHub-pixelwatch4.apk`.

---

## What's New in v5.0.0 — Unit Leader Live Event Board QR, Bluetooth PA Voice Announcer, 2nd-Wed Roundtable Radar & Continuity Suite

1. **Zero-Install, Zero-Login "Unit Leader Live Event Board" QR (`?eventBoard=<CODE>`):** Broadcast a read-only public event bulletin (`EB...`) from your Pixel or Web HQ. Cubmasters, Den Leaders, and Scoutmasters scan 1 QR at Check-In or Roundtable (zero app install, zero sign-in wall) to view the live Run-of-Show, Active Station Rotation Period, On-Track / On-Deck Pinewood Derby Car #s, Live Standings, Tactical SVG Site Map, and 30m Weather Hold alerts — strictly zero PII (`allow list: if false`).
2. **Pixel `TextToSpeech` & Browser PA / Bullhorn Voice Announcer:** 1-tap `🔊 PA` voice callouts over your Bluetooth speaker, gym PA, or bullhorn for Pinewood Derby *"On Track / On Deck"* Car # callouts, First Aid Meet scenario start / 2-minute warnings / time-up, Station Rotation period bells, and 30-minute GTSS Severe Weather Hold shelter directives.
3. **Hospitality, Cracker Barrel & Allergy-Safe Hydration Calculator:** Auto-scales potable water gallons (`5-gal` igloos), judge/leader hot coffee cups, cracker-barrel servings, and dedicated allergy-safe packs (`Peanut`, `Tree Nut`, `Gluten`, `Dairy`, `Vegetarian` parsed from anonymous CSV flags) with 1-tap `+ Push Hospitality to Receipt Ledger`.
4. **Adult YPT, Hazardous Weather, BALOO, Rangemaster, EMT & 5-Yr STCA Credential Radar:** Track adult volunteer credential tags and YPT/specialty expiration dates on your Ad-Hoc Support Team, automatically flagging expirations before an event's Target Date and exporting a **1-Page YPT & Training Readiness PDF** for Training Chair **Andrew Clifford Heizmann** & DE **Abby Rose Wertman (`ext. 1233`)**.
5. **Zero-PII Event Health Officer & Near-Miss Safety Log:** Anonymous timestamped case log (`CASE-01`, `YOUTH` / `ADULT_VOLUNTEER`, `FIRST_AID_ONLY` / `NEAR_MISS` / `PARENT_PICKUP` / `EMS_TRANSPORT`, bay, observation, action taken — zero youth names) with a **1-Page Council Safety Brief PDF** for **Abby Rose Wertman (`ext. 1233`)** & **Andrew Nam (`ext. 1225`)**.
6. **1-Page Printable Event Flyer & Roundtable Poster PDF Generator:** Native portrait poster PDF with Frontier Ridge hero banner, large scannable Registration / Live Board QR code, When/Where/Fee summary box, "What Your Pack or Troop Should Bring", and Beaver Family Service Center `(610) 926-3406` footer.
7. **2nd Wednesday Frontier Roundtable Auto-Countdown & Tonight's Packet Compiler:** Automatically computes every **2nd Wednesday of the month** (next Roundtable countdown + upcoming 6 dates) and compiles **Tonight's Roundtable Packet** for District Commissioner **Andrew Rimby** and Membership Chair **Elizabeth Jane Witters**.
8. **1-Tap "Carry-Forward & Roll AAR Fixes into Next Year" (`2027 → 2028+` Continuity Engine):** Carries venue, fee baselines, and Run-of-Show forward into `cycleYear + 1` while turning every line of `What to Improve Next Year` (`aarFix`) into checkable `AAR Improvement (...)` tasks on next year's playbook.

---

## What's New in v4.0.0 — Full Version Upgrade: Live Guest Judge Rooms, Perfect-N Derby Engine, Rotation Matrix & Procurement/Closeout Suite

1. **Live Multi-Judge Room (`Zero-Install Guest Browser QR`):** Open a 10-character Live Room (`FM...`) on your Pixel or Web HQ and flash `Station 1..5 Guest Judge QR` links. Guest EMTs, nurses, and Scouter judges on iPhone or Android scan with their camera, sign in with Google, and score patrols (`Troop #` + `Patrol Name` + `20/40/20/20` rubric, zero youth PII) directly in Safari/Chrome — streaming scores live to the Chief Judge Pixel & **Full-Screen Gym-TV Leaderboard**.
2. **Pinewood Derby "Perfect-N" Balanced 4-Lane Heat Engine & Timer Scorer:** Check in cars by **Car # + Pack # + Rank + Weight** (zero youth PII), build balanced 4-lane cyclic/Golomb schedules where every car runs once in every lane, score via `1st..4th` tap pills or electronic timer times (`3.041, 3.088, 3.112, 3.195`), project **On-Track / On-Deck Heats** on Gym-TV, and 1-tap sync Top 3 Speed Champions to your Trophy Slate.
3. **Cub Event & Day Camp Station Rotation Matrix ("Bell Schedule Builder"):** Conflict-free cyclic Pack/Den station rotation schedule (`20–45m` blocks + transition passing minutes) with a **Pixel Lock-Screen Bell Countdown Chronometer** and **1-Page Rotation Matrix PDF**.
4. **Patch, Ribbon, Trophy & Scout Shop Procurement Vault (`-45d`):** Track artwork specs, needed quantities, leftover tote carryover inventory, `netToOrder`, and status (`Spec Draft → Quoted → Ordered → In Tote`), exporting a **1-Page Scout Shop Order PDF** addressed to **Victoria Krott (`ext. 1210`)** and **Linda Preston (`ext. 1212`)**.
5. **Interactive Venue Tactical Site-Map & Floorplan Pinboard (PDF-Embedded Vector Maps):** Drop color-coded tactical pins (`HQ`, `MEDICAL`, `STATION`, `TRACK`, `PARKING`, `SHELTER`) on HMSR, Beaver Family Service Center, Oley Fairgrounds, or School Gyms — automatically embedded as vector maps on Volunteer Station Card PDFs.
6. **Volunteer Appreciation Certificates & Year-End Nominating Dossier:** Log volunteer events & service hours, print landscape **1-Page Frontier District Certificates of Appreciation**, send 1-tap Thank-You notes, and export the **Annual Nominating & District Dinner Recognition Dossier** for **Randy Michael Harders** and **Mandy Diana Hinkel**.
7. **Multi-Year Turnout, Unit Retention & Budget Trend Analytics (`2027 → 2030+`):** Visual year-over-year turnout & net surplus trend chart plus an **At-Risk / Inactive Units Outreach Radar** for District Commissioner **Andrew Rimby** and Membership Chair **Elizabeth Jane Witters**.
8. **Quick-Capture Receipt & Financial Closeout Ledger (`ext. 1212`):** Itemize event receipts & volunteer reimbursements reconciled against registration revenue, and export a **1-Page Accounting Closeout PDF** for **Linda Preston (`ext. 1212`)** and **Abby Rose Wertman (`ext. 1233`)**.

---

## What's New in v3.1.0 — Beaver Family Service Center Extensions & Frontier District Leadership Roster

- **Beaver Family Service Center Staff Directory (`(610) 926-3406`) with 1-Tap Auto-Extension Dialing:** Pre-loaded with Andrew Nam (`ext. 1225`, CEO/Scout Executive & Interim Outdoor Program Director), Brennan Malenovitch (`ext. 1224`, Field Director & Interim Outreach Executive), Abby Rose Wertman (`ext. 1233`, Frontier DE), Linda Preston (`ext. 1212`, Accounting Manager), Cole Mitchell (`ext. 1218`, Office Manager/Camping Support), Victoria Krott (`ext. 1210`, Scout Shop Lead/Registration Support), Sarah Sechrist (`ext. 1221`, Unit Growth Executive), David McKeown (`ext. 1217`, Black Rock DE/Summer Camp Director), and Ann Brugger (`ext. 1216`, Development Director). Tapping **Call** on your Pixel automatically inserts a 2-second DTMF pause (`tel:6109263406,<ext>`) to dial the extension directly.
- **Full Frontier District Key 3 & Committee Chairs Roster:** Pre-loaded with District Chair **Randy Michael Harders**, District Executive **Abby Rose Wertman** (`ext. 1233`), District Commissioner **Andrew Rimby**, Vice-Chair **Mandy Diana Hinkel**, Activities Chair **Chad Geist**, Camping Chair **Rudolph Clay Mayrhofer**, Advancement Chair **Dudley Edward Snyder**, Membership Chair **Elizabeth Jane Witters**, and Training Chair **Andrew Clifford Heizmann** — searchable via top-bar **Quick Jump & Extension Lookup** and pre-addressed on 1-Page DE & Program PDFs.

---

## What's New in v3.0.0 — Live Gym-TV Sync, CameraX QR, NFC Stickers & Field Playbooks

1. **Companion Desktop Web & Full-Screen Gym-TV Live Leaderboard + Two-Way Sync:** Open the companion web app (`https://frontier-activities-hub-160011858577.us-east1.run.app`) on any laptop or school gym HDMI screen to project live First Aid Meet multi-station patrol standings and Pinewood Derby rank heats, synced two-way with your Pixel via `Settings → Web Companion & Gym-TV Live Leaderboard`.
2. **Built-In Pixel Live CameraX + ML Kit QR Scanner & Hardware `NfcAdapter` Tag Reader/Writer:** Scan 5 First Aid Judge QRs (`FAH1|FA|...`) or Gear Tote QRs (`FAH1|TOTE|...`) directly in-app with 1-second haptic merge — plus encode & tap `NTAG213/215` NFC stickers on your Pinewood track, 5.00 oz scale, and First Aid totes.
3. **Council Black Pug / Tentaroo CSV Attendance Importer (Zero Youth PII):** Pick or paste a registration CSV on Pixel or Web; youth names, DOBs, and addresses are discarded in RAM while automatically populating registered Frontier Packs/Troops, Youth/Adult headcounts, and anonymous dietary/accessibility flags.
4. **12 Sealed Scouts BSA Medical Scenarios & Printable Victim Moulage + Judge Rubric PDFs:** 12 turnkey First Aid Meet problems (compound tibia fracture, arterial bleed, hypothermia, heat stroke, anaphylaxis, stove burn, C-spine fall, impaled object, diabetic hypoglycemia, rattlesnake bite, choking/CPR/AED, and 3-victim washout tie-breaker) with 1-tap **1-Page Moulage & Judge Key PDFs**.
5. **Hawk Mountain & Frontier Venue Playbook Directory:** Pre-seeded playbooks for **Hawk Mountain Scout Reservation (HMSR)**, **Hawk Mountain Council Service Center**, **Oley Valley Fairgrounds**, and **Frontier School Gym / Fire Co. Hall** (plus `+ Venue` builder) with capacity, rain backup, COI notes, nearest ER, Google Maps launcher, and 1-tap **Apply to Activity**.
6. **1-Tap Google Calendar & Google Docs Workspace Bridges:** Native Pixel Google Calendar event insertion (`+ Google Calendar`) alongside `.ics`, plus `Open in Google Docs` (`docs.new`) from the Leadership Reports hub on both Pixel and Web.

---

## What's New in v2.0.0 — Full District Event Command Suite

1. **Frontier Unit Participation & Retention Matrix (`Activities` & `Units Board`):** Pre-loaded with Frontier's Packs & Troops (`Pack 307`, `333`, `358`, `585` & `Troop 358`, `585`, `377` + `+ Unit` builder). Track `Not Signed Up → Verbal Yes (RT) → Registered ✓ → On-Site ✓` per event and generate a 1-tap **"Units to Nudge Tonight"** brief for your **District Ambassador** and **Roundtable**.
2. **Auto-Backdated `-18m` / `-90d` / `-60d` / `-45d` / `-30d` / `-14d` / `-7d` Deadlines + Offline Pixel Reminders:** Automatically generates backdated milestone gates whenever you set a Target Date, paired with a 12-hour offline `WorkManager` reminder engine for upcoming deadlines and 2nd Wednesday Roundtable prep.
3. **No-Deficit Break-Even Fee Calculator & 1-Page "Abby's DE Registration Setup Sheet" PDF (`Activities` → `Fee Calc & Abby PDF`):** Enter fixed costs (venue, EMT, track), per-Scout costs (patches, ribbons, supplies), and conservative youth headcount to compute exact break-even pricing, 10%-buffered regular fee, early-bird/walk-in tiers, and a **1-Page DE Registration & Accounting Setup PDF** ready for **Abby Wertman**.
4. **Multi-Judge Offline QR Score Merging for the Fall First Aid Meet (`Promo & Ops` → `First Aid Judge`):** Every judge can score patrols at `Station 1..5` and flash an offline `FAH1|FA|...` QR code; the Chief Judge merges all bays offline into **District Overall Multi-Station Standings** (with automatic clinical tie-breaker on `Primary First Aid Skill + Scene Safety`) and exports a **1-Page Multi-Station Awards PDF**.
5. **Pinewood Derby 6-Point Inspection Gauge, Rank Heat Schedule & Awards MC Teleprompter (`Promo & Ops` → `Pinewood & Check-In`):** Tap-tile car inspection checklist (`≤ 5.00 oz`, `≤ 7.00"`, `≤ 2.75"`, `≥ 3/8"` clearance, official BSA wheels, dry lube), Lion→AOL rank heat schedule with `+15m` shift, zero-PII Speed & Design trophy slate (Car # & Pack # only), and Closing Ceremony MC Script + Results PDF.
6. **1-Page Volunteer Station Briefing Cards & FRS Radio Net (`Ad-Hoc Team`):** Assign arrival times, walkie-talkie channels (`Ch 1 HQ`, `Ch 3 Medical`, `Ch 5 Reg/Parking`, `Ch 7 Stations`), and station supply notes, then send each volunteer a **1-Page Station Card PDF** or SMS.
7. **Live NWS Weather, Wind-Chill & Offline NOAA Astronomical Sunset Strip (`Activities`):** Live `api.weather.gov` forecast & active weather alerts plus 100% offline sunset times for **Frontier · Oley**, **HMSR Camp**, and **HMC Reading**.
8. **Pixel Lock-Screen Live Countdown Chronometer (`EventTimerNotificationHelper`):** Pins active First Aid Meet scenario timers and 30-minute GTSS Severe Weather Holds directly to your Pixel lock screen & status bar with zero battery drain.
9. **Scouting America `S · A · F · E` + COI / EMT / 5-Year STCA Pre-Flight & District Gear Totes (`SAFE & AAR` + `Gear & Totes`):** Interactive compliance pre-flight plus a physical inventory & QR tagger for the District Pinewood track, calibrated scale, First Aid totes, radios, and banners.
10. **1-Tap Multi-Event `.ics` District Calendar Sync:** Exports all scheduled Frontier activities in one `.ics` feed for Pixel Google Calendar, **Frontier Fieldhouse**, and unit calendars.

---

## Pixel-Native Features
- **Material 3 Expressive + 3 Field Lighting Modes:** **Ridge OLED Dark**, **Campfire Night** (zero blue light), and **Daylight Trail** + **Pixel Material You** dynamic wallpaper color.
- **4×2 Resizable Pixel Home-Screen Widget:** Shows `18m Date-Lock` progress, confirmed team count, next upcoming activity countdown (or active 30m Weather Hold), and 1-tap `+ Team`, `Event Day`, and `⚡ 30m` launchers.
- **2 Android Quick Settings Shade Tiles:** `Activities Event Day` and `30m Weather Hold`.
- **Cross-App Bridge:** 1-tap launcher into **Frontier Fieldhouse** (`com.chadgeist.frontierfieldhouse`) when installed on the same Pixel.
- **Zero-Tap OTA Auto-Update & 12-Hour Wi-Fi Autopilot:** Configurable **`Auto-check on launch, resume & 12h Wi-Fi`** and **`Auto-download & prompt install when found`** switches, background Wi-Fi APK pre-staging via `WorkManager`, and a live top-of-screen install banner.

## Build Locally (JDK 21 + Gradle 8.8)

```bash
cd android
gradle testDebugUnitTest assembleRelease
```
