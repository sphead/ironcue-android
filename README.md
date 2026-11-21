# RepWise: adaptive workout coach for Android (v0.8)

A Hevy-style workout logger with a built-in coach. The coach decides **what to train today**
and **how many sets, reps and how much weight**, based on how you actually performed, and it
explains every decision in plain language.

## New in v0.8
- **Warm-up sets** ramp up to each compound lift's working weight (`engine/Training.kt` → `Warmups`).
- **Plate calculator** (kg or lb) on barbell lifts.
- **Program blocks** (4–8 weeks: build → lighter week → test week) and **goal mode** ("Bench 100 kg by June") — Pro.
- **Coming back after a break**: 2–4 weeks off → −10%, 4+ weeks → −20%, back to normal next session.
- **Ask the coach** offline, answered from your own logs, never assesses pain (`engine/Insights.kt` → `CoachQA`) — Pro.
- **Weekly streaks**, **personal-record celebration**, **shareable workout card**, **monthly recap** (Pro).
- **Exercise how-tos** for all 49 built-in exercises (generated from `shared/howto.py` for Android and iOS).
- **Custom exercises** (database v6), **edit past workouts**, **CSV export**.
- **RepWise Pro** screen with a testing switch; Google Play billing is wired in before launch.
- Engine tests: 54 (`/tmp/kt/test.sh` style JVM run, or `./gradlew test`).

## New in v0.7: pain mode removed (less legal risk)

- Replaced with **"Avoid an area today"**: pick shoulder/knee/back/etc.; exercises that load it are left out of
  *this session only*. No pain scores, no history, nothing saved, no load changes; it always points to a health professional.
- DB v5 deletes any stored pain history (`DROP TABLE pain_logs`). Privacy policy updated → terms version `2026-11-17.2`
  (existing users accept once).

## New in v0.6

- **Fixed: "How much time?" now changes the workout both ways.** Shorter → supersets, fewer accessory sets, then drops the
  least important exercises (big lifts last). Longer → adds sets to main lifts first. Full-body days now have real
  priorities (main lift per large muscle). 4 regression tests.
- **App lifecycle with clear steps:** Splash → **1 Sign in** → **2 Health and safety** → **3 Health check** → **4 Your details** → app.
  Each step shows "Step x of 4". Decided only by saved state (`AppFlow.kt`, 11 tests): sign-out → step 1; delete all → step 1;
  new terms version → step 2; retake health check → step 3.
- **Account screen** (Coach header → account icon): name, email, sign-in method, member since, units, training settings,
  sign in/out, safety and legal, delete account and all data, app version.
- Settings is now **Training settings** (with your name). DB v4 (name, member since), migration keeps your data.
- `TEST-CHECKLIST.md`: what to tap through on the phone after every build.

## New in v0.5: safety and legal layer

First launch now goes: **Health and safety notice + Terms + Privacy + 18+** → **Health check** → **Login** → **Your details** → app.
- Consent is versioned: change `LegalText.VERSION` and everyone re-accepts.
- Health check: 8 yes/no questions; any "yes" → recommend medical clearance (must acknowledge) + standing reminder on the Coach screen.
  Answers aren't stored.
- Workout: **When to stop** button in the header; spotter/safety-arm reminder on heavy barbell presses and squats.
- Settings → Safety and legal: When to stop, Terms, Privacy, Retake health check, **Delete all my data** (Google Play requirement).
- `legal/`: hostable drafts of the terms, privacy policy and health notice, plus **LAUNCH-CHECKLIST.md** (lawyer review, French version,
  Play Console forms, incorporation/insurance).

## New in v0.4

- **kg ⇄ lb in one tap.** The `kg | lb` switch sits in the Coach header, the Workout header and Settings.
  Weights are stored in kg; in lb mode the coach prescribes plate-friendly 5 lb steps (135, 140, 145…),
  and everything (plan, logging, history, progress, forecasts) shows pounds.
- **Splash screen.** Brand-blue screen with the RepWise mark (`core-splashscreen`), held until your data is loaded.
- **Sign in with Google** (Android Credential Manager). First launch shows a welcome screen:
  *Continue with Google* or *Continue without an account*. Settings → Account shows who's signed in, with a sign-out button.
  Your workouts still live on the phone; the Google ID token is ready for a future cloud backup/sync backend.
  **Needs a one-time setup (below).** Until then the Google button is hidden and the app works fully offline.
- **Starting-weight model (on-device ML).** First time you do an exercise, the coach suggests a weight instead of "Your pick":
  - `ml/train_starting_weight.py` trains a small neural net on **OpenPowerlifting** (800k raw meet results, Nov 14 2026 data):
    sex, age, bodyweight, experience → squat / bench / deadlift max. It uses a quantile loss (q = 0.30), so ~75% of comparable
    lifters beat the prediction (deliberately conservative).
  - Exported to TensorFlow Lite (`app/src/main/assets/starting_weight.tflite`, 7 KB) and run on the phone.
  - Competition numbers are scaled down for gym-goers (×0.55 beginner, ×0.75 intermediate, ×0.90 advanced), mapped to
    each exercise through movement-pattern ratios and equipment load factors, converted to the target reps, then a 15%
    safety margin and rounded down (never below the empty bar).
  - Needs **sex, age and bodyweight** in Settings → *About you (optional)*. Without them, the app asks you to pick first weights as before.
  - After your first logged session, your real numbers take over.
- Database v3 (migration keeps all data), 25 engine unit tests passing.

### Google sign-in setup (one time, ~10 minutes)

1. Go to **console.cloud.google.com**, create a project (e.g. "RepWise").
2. **APIs & Services → OAuth consent screen**: External, app name "RepWise", your email. While it's in *Testing*,
   add your Gmail under **Test users**.
3. Get your debug signing **SHA-1** (Windows, in a terminal):
   `keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android`
   (Android Studio's own JDK has `keytool` under `C:\Program Files\Android\Android Studio\jbr\bin`.)
4. **Credentials → Create credentials → OAuth client ID → Android**: package `com.repwise.app`, paste the SHA-1.
5. **Credentials → Create credentials → OAuth client ID → Web application** (name it anything). Copy its **Client ID**.
6. Paste that Web client ID into `app/src/main/res/values/strings.xml` → `google_web_client_id`, then Run again.

### Retraining the model

```
pip install tensorflow-cpu pandas
python ml/train_starting_weight.py openpowerlifting-latest.zip --out app/src/main/assets/starting_weight.tflite
```
Data: OpenPowerlifting bulk CSV (public domain), https://openpowerlifting.gitlab.io/opl-csv/bulk-csv.html

## New in v0.3: the RepWise look

Designed for "easy to understand, easy to see, easy to navigate" (design canvas: *RepWise UI directions*, C + B).

- **Coach tab: "coach chat" (light).** The plan reads as short messages from your coach plus one clear plan card.
  Tap an exercise → the reason in plain words, *Too heavy / Too light / Swap*. Quick replies at the bottom:
  *How much time?*, *Feeling off*, *Something hurts*. Jargon is translated ("RIR" → "reps left", "deload" → "lighter session").
- **Workout tab: "instrument panel" focus mode (dark).** One big card for the set you're on: − / + steppers
  (tap the number to type), "How many more reps could you have done? 0 / 1 / 2 / 3+", one **Log set** button.
  A big rest ring with *+30 s* and *Skip rest*. Supersets alternate automatically. An overview below lets you jump to any set,
  add or remove sets, swap or remove exercises.
- **Type:** Plus Jakarta Sans for text, Barlow Condensed for big numbers (bundled in `res/font`, SIL Open Font License, see `FONT-LICENSE-*.txt`).
- **Colors:** light blue-and-white app; the live workout switches to dark (status bar and nav bar follow).
- Bigger touch targets (44–58 dp), labelled bottom tabs: Coach · Workout · History · Progress.

## New in v0.2

| Feature | Where | How it works |
|---|---|---|
| **Why? + push back** | Coach → tap the 💡 reason | Full breakdown (target, last session, best e1RM, what the coach learned about you). **Too heavy / Too light** adjusts today and is saved as feedback. |
| **Personal learning** | `engine/PersonalModel.kt` | Per lift: hit rate on prescribed reps, RIR vs target, feedback taps (30 days). Fast responders get double jumps; lifts with missed targets or "too heavy" feedback must hold the top of the range twice before weight goes up. On-device, no dataset needed. |
| **Pain & injury mode** | Coach → *Report pain* | Joint + 0–10 score. 1–3: loads −15%, further from failure. 4+: exercises that load that joint are swapped out. 7+, persistent (10+ days ≥4) or worsening → recommends a physio/doctor. Log 0 to clear. |
| **Time-boxed sessions** | Coach → 30/45/60/75 min chips | Estimates time per set + rest, then supersets accessories → trims accessory sets → drops lowest-priority exercises → trims main lifts. Saved as your default. |
| **Gym-crowd swaps** | ⇄ on plan cards and in the live workout | Like-for-like by movement pattern first, then same muscle; respects equipment and pain. Converts the load (e.g. 100 kg barbell bench ≈ 38 kg dumbbells), rounded down. Completed sets are kept. |
| **Weekly review** | Stats (top card) | Sessions vs target, volume vs last week, biggest strength changes, best session, under-trained muscles, two focus points for next week. |
| **Plateau forecast** | Stats → strength trend | Linear trend of estimated 1RM (last 8 sessions): "+1.5 kg/week → 100 kg around Mar 12", or a flat-trend warning. |

Also: a "Feeling off today" toggle (−10% load, one set fewer), superset labels and a 60 s rest timer in the logger, and a plan time estimate.

**Database:** upgraded to v2 with a migration (`MIGRATION_1_2`), so v0.1 workout history is kept.

**Verified:** the engine, database entities, repository and ViewModel compile with the Kotlin compiler, and all 17 engine unit tests pass.
The Compose screens couldn't be compiled outside Android Studio, so expect possibly a small fix or two on first build.

## What's in v1

| Screen | What it does |
|---|---|
| **Onboarding / Profile** | Goal (strength / muscle / endurance), experience, days per week (2–6), equipment, bodyweight |
| **Coach** | Today's plan: recovery-based day choice, exercises, sets × reps × weight × RIR, a "why" for each exercise |
| **Workout** | Live logger: kg / reps / RIR per set, one-tap check-off (fills in the coach's targets), rest timer, add/remove exercises & sets, finish/discard |
| **History** | Past sessions with duration, total volume and best set per exercise |
| **Stats** | Workouts total & this week, weekly volume, sets per muscle vs target, estimated-1RM trend chart per exercise |

Everything is stored offline on the device (Room/SQLite). No account or server needed.

## How the coach works (`engine/ProgressionEngine.kt`)

A transparent, rules-based engine built on proven methods. It is pure Kotlin and unit-tested:

1. **Scheme per exercise**: rep range, sets and target RIR (reps in reserve) from goal × experience × compound/isolation.
2. **Day selection**: 2–3 days → full body, 4 → upper/lower, 5–6 → push/pull/legs. Picks the day whose muscles
   are most recovered (large muscles ~72 h, small ~48 h).
3. **Exercise selection**: filtered by equipment. The main lift stays consistent (the one you've done most);
   accessories rotate.
4. **Progression (double progression + RIR autoregulation)**:
   - All sets hit the top of the range → add weight (double jump if RIR shows it was easy), reset reps.
   - Inside the range → same weight, +1 rep (hold if it was a grind).
   - Missed the bottom of the range → hold; missed twice → drop ~5%.
   - Estimated 1RM flat for 3 sessions → ~10% deload, then return to the old weight.
   - Bodyweight moves progress by reps and suggest harder variations.
5. **Weekly volume check**: if a muscle is far below its weekly set target, the coach adds a set.

## Open & run

1. Install **Android Studio** (Ladybug 2024.2 or newer).
2. *File → Open* → select the `RepWise` folder. Let Gradle sync. Android Studio downloads Gradle 8.14.3
   and the dependencies. If it asks to create the Gradle wrapper scripts, accept.
3. Plug in a phone with USB debugging (or start an emulator) and press **Run ▶**.
4. Run the engine tests: right-click `app/src/test/.../ProgressionEngineTest` → *Run*.

> If sync flags a version mismatch, accept Android Studio's suggested AGP/Kotlin update.

Stack: Kotlin 2.1, Jetpack Compose (Material 3), Room 2.6, Navigation Compose, minSdk 26, targetSdk 35.

## Project layout

```
app/src/main/java/com/repwise/app/
├── model/Enums.kt              Goal, Experience, Equipment, Muscle…
├── engine/
│   ├── CoachModels.kt          Pure models the coach works with
│   ├── ProgressionEngine.kt    ← the coach: day choice, selection, progression, session options
│   ├── PersonalModel.kt        Per-user learning (hit rate, RIR surplus, feedback)
│   ├── PainTracker.kt          Pain status per joint
│   ├── SessionPlanner.kt       Time budgeting, supersets, swaps, load conversion
│   ├── ExerciseCatalog.kt      Movement pattern, load ratio, joint stress per exercise
│   └── StatsCalculator.kt      Weekly sets, e1RM series, forecast, weekly review
├── data/                       Room entities, DAO, seed exercise library (49 exercises), repository
├── MainViewModel.kt            UI state + actions
├── MainActivity.kt / RepWiseApp.kt
└── ui/                         Compose screens: Coach, Workout, History, Stats, Profile
```

## Roadmap ideas (v2+)

- Retrain the starting-weight model with opted-in RepWise user data (needs a backend)
- Cloud backup/sync using the Google sign-in token
- **LLM coach layer**: chat ("my shoulder hurts, swap bench?"), natural-language explanations, weekly review.
  Keep the rule engine as the safe baseline that produces the numbers.
- Health Connect: sleep / HRV / readiness to scale volume on bad-recovery days.
- Custom exercises, supersets, warm-up set calculator, plate calculator, lb support.
- Cloud sync + accounts (FastAPI backend), social feed, routines/templates.
- Learn per-user progression rates from history (personalised increments).
