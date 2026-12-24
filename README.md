# Frontier Activities Hub

**Offline-first Native Kotlin + Jetpack Compose Pixel App for the Frontier District Activities Lead & Support Team**

Built for **Chad D. Geist** (`BSA ID: 14690091`) • **Frontier District, Hawk Mountain Council** (`5027 Pottsville Pike, Reading, PA 19605`)

> **Official Position Blueprint & Zero-PII Guardrails:** Built directly from Hawk Mountain Council's **District Activities Lead** and **District Activities Support Team Member** position descriptions. Strictly zero youth PII — all event check-ins, Pinewood Derby awards, and First Aid Meet scorecards track aggregate headcounts or Unit # / Patrol Name / Car # only.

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
