# RepWise manual test checklist (run on a phone after each build)

Tip: to replay onboarding from scratch, use Account → Delete account and all data,
or Android Settings → Apps → RepWise → Storage → Clear storage.

## 1. App lifecycle (onboarding)
- [ ] Launch: blue splash with the RepWise mark, then **Step 1 of 4 · Sign in**.
- [ ] Terms / Privacy links on the sign-in screen open the full text.
- [ ] "Continue without an account" → **Step 2 of 4 · Health and safety**.
- [ ] Step 2: "Agree and continue" with a box unticked shows an error; with all 3 ticked → Step 3.
- [ ] Step 2: "Back to sign-in" (and the Android back gesture) returns to Step 1.
- [ ] **Step 3 · Health check**: Continue with unanswered questions shows an error.
- [ ] Answer one "Yes": the doctor warning appears and must be ticked before continuing.
- [ ] **Step 4 · Your details**: empty name shows an error; age 15 shows the 18+ error; valid → Coach screen.
- [ ] Coach shows the doctor reminder if you answered "Yes" in step 3.
- [ ] Close and reopen the app: goes straight to Coach (no onboarding).

## 2. Account
- [ ] Coach header → account icon → **Account**: your name, "Local account · Member since …".
- [ ] kg | lb switch there changes every weight on Coach, Workout, History, Progress.
- [ ] Training settings opens, saves, and the plan updates.
- [ ] When to stop / Terms / Privacy open.
- [ ] Retake health check → health check screen → back to Coach.
- [ ] Sign in with Google (after Google Cloud setup) → name/email shown; Sign out → back to Step 1.
- [ ] Delete account and all data → confirm → back to Step 1, history empty.

## 3. Time budget (the bug fixed in v0.6)
- [ ] Coach → "How much time?" → 30 min: fewer exercises/sets, note "Your 30 min: …", Start button shows ~30 min.
- [ ] 60 min and 75 min: more sets than "No limit", note "+N sets to use your time".
- [ ] Switching back to "No limit" restores the original plan.

## 4. Workout
- [ ] Start workout → dark focus mode; − / + steppers; tap number to type; reps-left 0/1/2/3+; Log set → rest ring.
- [ ] +30 s and Skip rest work; superset exercises alternate.
- [ ] Safety (shield) button shows "When to stop"; barbell bench/squat show the spotter reminder.
- [ ] Swap (⇄) converts the weight; Finish → History shows the workout.

## 5. Coach
- [ ] Tap an exercise → Why? details; Too heavy / Too light change today's weight.
- [ ] Avoid an area → Shoulder → Apply: shoulder exercises disappear, note says to see a professional, weights unchanged.
- [ ] Finish the workout: the avoided area is cleared for next time (nothing saved).
- [ ] Existing install: after updating, you're asked to accept the updated terms once (privacy policy changed).
- [ ] Feeling off → lighter plan; tap again to undo.

## 6. New in v0.8
**Update test:** install v0.8 over v0.7 (don't uninstall). Your workouts must still be there (database upgrade 5 → 6).

Free features
- [ ] Workout → first set of a barbell/dumbbell compound shows **WARM-UP FIRST** chips (e.g. Bar × 10 · 50 × 8 · 70 × 5 · 85 × 3); tapping a chip ticks it; they don't count as sets. Curls show none.
- [ ] **Plates** button on barbell lifts: shows plates per side for the weight on screen; in lb shows 45 lb bar + lb plates; an odd weight says how much it's short.
- [ ] **How to** button: setup, key points, what to avoid.
- [ ] Add exercise → **+ Create your own exercise**: name, muscle, equipment, "uses several joints" → added to the workout; shows "(yours)" in the list; duplicate name shows an error.
- [ ] Finish a workout where you beat an old weight/reps → **🎉 New personal record** popup → **Share** opens the share sheet with an image card.
- [ ] History → tap a workout → edit a set's weight/reps, delete a set, rename, share, delete workout. Progress tab updates.
- [ ] Progress → **🔥 week streak** card (counts weeks where you hit your training days).
- [ ] Account → **Export my workouts (CSV)** → pick a folder → open the file in Sheets/Excel.
- [ ] Not training a lift for 2+ weeks (or change the phone date): plan says "Welcome back…" and weights are 10–20% lighter.

Pro features (Account → RepWise Pro → turn on **Pro (testing)**)
- [ ] Without Pro: Coach → "Ask the coach" opens the Pro screen; Progress shows a locked "Programs and goals" card and the forecast is hidden.
- [ ] Coach → **Ask the coach**: try the suggestion chips and "my shoulder hurts" (must say it can't assess pain and to see a professional).
- [ ] Progress → **Program → Start a program → 6 weeks**: card shows week 1 of 6; Coach notes mention the program week.
- [ ] Progress → **Goals → + Add goal**: pick a lift, target, date → shows on track / behind / need more data.
- [ ] Progress → monthly recap card ("November so far: …").
- [ ] Turning Pro off hides them again; your goals/program are kept.
- [ ] Account → Delete account and all data also removes goals, program, custom exercises and Pro.

## 7. New in v0.9: languages and exercise videos
- [ ] Phone in **Français**: every screen, coach message, exercise name, how-to and the Terms/Privacy are in French; weights show as **62,5 kg**.
- [ ] Phone in **Español**: same in Spanish (12.340 kg for big totals).
- [ ] Phone in another language (e.g. Deutsch): the app stays in English.
- [ ] Android 13+: Settings → Apps → RepWise → **Language** lets you pick English / Français / Español just for RepWise.
- [ ] Change the language while a workout is open: the Coach plan and notes switch language when you come back.
- [ ] Ask the coach in French ("j'ai mal à l'épaule") → it still points you to a health professional. (Coach Q&A understands English keywords best; French/Spanish questions are matched more loosely.)
- [ ] How to: no video yet (until MoveKit clips are added); the text shows in your language.
- [ ] Ask a native French and Spanish speaker to read through the app and note awkward wording. Tell me and I'll fix it in shared/i18n/fr.json / es.json.
