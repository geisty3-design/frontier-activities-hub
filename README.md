# Frontier Activities Hub

**Offline-first Native Kotlin + Jetpack Compose Pixel App for the Frontier District Activities Lead & Support Team**

Built for **Chad D. Geist** (`BSA ID: 14690091`) • **Frontier District, Hawk Mountain Council** (`5027 Pottsville Pike, Reading, PA 19605`)

> **Official Position Blueprint & Zero-PII Guardrails:** Built directly from Hawk Mountain Council's **District Activities Lead** and **District Activities Support Team Member** position descriptions. Strictly zero youth PII — all event check-ins, Pinewood Derby counts, and First Aid Meet scorecards track aggregate headcounts or Unit # & Patrol Name only.

---

## Core Modules (4 Mobile-First Tabs)

### 1. `Activities` — Yearly Portfolio & 18-Month Council Date-Lock Radar
- **3 Official Program Tracks (5 Yearly Activities):**
  - **Cub Scouts (3 Yearly Events):** `Cub Scout Fall Event` · `District Pinewood Derby` · `Cub Scout Spring Event`
  - **Scouts BSA:** `Scouts BSA First Aid Meet` (held in the Fall)
  - **District Day Camp:** `District Day Camp Operations & Support`
- **18-Month Council Date-Lock Engine:** Evaluates every event against Hawk Mountain Council's **18-month advance date-selection rule** through the Council Activities Committee (`Date Needed` → `Proposed to Council` → `Council Locked ✓`), plus 1-tap **`+ Plan Next Cycle (18m+)`** and **`Copy 18-Month Date Sheet`**.
- **4-Tab Activity Playbook Sheet:**
  - `18m & Details`: Target date, venue, council registration link, Scout fee, assigned Support Team Lead, `.ics` Pixel Calendar export, and **1-Page Activity Playbook PDF**.
  - `Checklist & Schedule`: Step-by-step event checklist + time-blocked **Event-Day Run of Show** with **`+30m / -15m` live weather/schedule shift**.
  - `Turnout & Budget`: Aggregate unit/youth/adult attendance counters + receipts vs. expenses ledger.
  - `After-Action`: *Keep / Fix / Council Report* notes for next year's cycle.

### 2. `Ad-Hoc Team` — Support Team Recruiting, 3 Focus Lanes & Nominating Tracker
- **3 Support Team Member Focus Lanes:**
  - `Cub Scouts` (promote & support one of the three yearly Cub events)
  - `Scouts BSA` (promote & support the yearly Fall First Aid Meet)
  - `District Day Camp` (promote & support supplemental activity stations & volunteer roles)
- **Pipeline & Annual Nominating Committee Appointment:** Track recruits from `Prospect` → `Asked / Invited` → `Confirmed` → `Nominating Appointed`.
- **1-Tap Outreach Dock & Role PDF:** Launch Pixel `tel:`, `sms:`, or `mailto:` pre-filled with an editable single-track recruiting note, or share a **1-Page Support Team Role Overview PDF**.
- **Reporting Chain & Key Partners Directory:** Quick-dial directory for **Council Activities Chair**, **District Vice-Chair of Program**, **District Executive (Abby Wertman)**, **District Ambassador**, **District Day Camp Lead**, and **District/Roundtable Commissioner (Andy Rimby)**.

### 3. `Promo & Ops` — District Ambassador Engine & Live Event-Day Command
- **`Ambassador Promo`:** Track promotion status (`Not Started` → `Flyer / Blurb Ready` → `Sent to Ambassador` → `Announced at RT` → `Final Unit Push`), generate 1-tap promo blurbs, and display scannable **100% offline ISO/IEC 18004 QR codes** at Roundtable.
- **`First Aid Judge`:** Live **Fall First Aid Meet** countdown clock (`10m / 12m / 15m / 20m` with 2-minute haptic warning), medical scenario switcher, **100-point patrol rubric** (`Scene Safety /20`, `Primary Assessment & Skill /40`, `Teamwork /20`, `EMS Handoff & Kit /20`), auto-ranked standings, and **1-Page Official Standings PDF**.
- **`Derby & Check-In`:** Aggregate Pack/Troop HQ check-in board (with 2-deep verification), Pinewood Derby `≤ 5.0 oz` weigh-in / pit repair / heat counters, and **30-Minute GTSS Severe Weather Hold** timer.
- **`Day Camp Ops`:** Track supplemental activity stations and volunteer positions requested by the **District Day Camp Lead**.

### 4. `Meetings` — Committee Cadence, 1-Tap Reports & Annual Term
- **4 Official Meeting Logs (with Pixel Voice Dictation):** `Council Activities Committee`, `District Committee & Roundtable`, `Program Kickoff`, and `Ad-Hoc Event Planning`.
- **1-Tap Executive Reports & 1-Page PDFs:** Instant status briefs for the **Council Activities Chair**, **District Vice-Chair of Program & DE**, and a **2-Minute Frontier Roundtable Pitch**.
- **Annual Term Checklist & Continuity:** Nominating Committee annual appointment checklist, 8-step Undo, 5-slot offline Snapshot Vault, JSON Backup/Restore, and sanitized **Chair Starter Template** export.

---

## Pixel-Native Features
- **Material 3 Expressive + 3 Field Lighting Modes:** **Ridge OLED Dark**, **Campfire Night** (zero blue light), and **Daylight Trail** + **Pixel Material You** dynamic wallpaper color.
- **4×2 Resizable Pixel Home-Screen Widget:** Shows `18m Date-Lock` progress, confirmed team count, next upcoming activity countdown (or active 30m Weather Hold), and 1-tap `+ Team`, `Event Day`, and `⚡ 30m` launchers.
- **2 Android Quick Settings Shade Tiles:** `Activities Event Day` and `30m Weather Hold`.
- **Cross-App Bridge:** 1-tap launcher into **Frontier Fieldhouse** (`com.chadgeist.frontierfieldhouse`) when installed on the same Pixel.
- **Zero-Tap OTA Auto-Update & 12-Hour Wi-Fi Autopilot:** Configurable **`Auto-check on launch, resume & 12h Wi-Fi`** and **`Auto-download & prompt install when found`** switches (accessible from both **Field Tools → OTA Auto-Update** and **Settings**), background Wi-Fi APK pre-staging via `WorkManager`, and a live top-of-screen install banner so new releases from `geisty3-design/frontier-activities-hub` install in-place without losing any local data.

## Build Locally (JDK 21 + Gradle 8.8)

```bash
cd android
gradle testDebugUnitTest assembleRelease
```
