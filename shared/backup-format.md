# Ironcue backup format (v1)

Used by Android and iPhone to back up to `api.ironcue.app` (`PUT/GET /v1/backup`). The file is UTF-8 JSON,
gzip-compressed. The server stores it as-is (it never reads it). Merge rules: `engine/BackupMerge.kt`
(Android) and `BackupMerge.swift` (iPhone) must behave the same.

```jsonc
{
  "format": "ironcue-backup", "formatVersion": 1,
  "createdAt": 1793620800000, "platform": "android" | "ios", "appVersion": "0.9.0",
  "profile": null | { "goal": "STRENGTH|HYPERTROPHY|ENDURANCE", "experience": "BEGINNER|INTERMEDIATE|ADVANCED",
               "daysPerWeek": 3, "equipment": "FULL_GYM|DUMBBELLS|BODYWEIGHT", "bodyweightKg": 70.0|null,
               "sessionMinutes": 60|null, "useLbs": false, "sex": "M"|"F"|null, "age": 30|null,
               "displayName": "Sam"|null, "createdAt": 1793620800000|null },
  // Exercises referenced below plus every custom exercise. Matched by English name (case-insensitive).
  "exercises": [ { "name": "Bench press", "muscle": "CHEST", "equip": "BARBELL", "compound": true, "incrementKg": 2.5, "custom": false } ],
  // Finished workouts only (no live workout, no sample workouts). Weights always in kg.
  "workouts": [ { "startedAt": 1793620800000, "finishedAt": 1793624400000, "title": "Push",
                  "sets": [ { "exercise": "Bench press", "order": 0, "index": 0, "weightKg": 60.0, "reps": 8, "rir": 2|null,
                              "completed": true, "targetWeightKg": 60.0|null, "targetReps": 8|null, "targetRir": 2|null, "superset": 1|null } ],
                  "notes": [ { "exercise": "Bench press", "text": "Add 2.5 kg next time" } ] } ],
  "body": [ { "metric": "WEIGHT", "value": 70.2, "takenAt": 1793620800000 } ],      // BodyMetric names
  "feedback": [ { "exercise": "Bench press", "kind": "TOO_HEAVY|TOO_LIGHT", "createdAt": 1793620800000 } ],
  "routines": [ { "id": 1793620800000, "name": "My push day", "items": [ { "exercise": "Bench press", "sets": 3, "reps": 8 } ] } ],
  "deleted": [ "w:<startedAt>", "b:<metric>:<takenAt>", "r:<routine id>" ],          // tombstones, newest 5000
  "program": null | { "id": "push_pull_legs", "daysPerWeek": 3, "startedAt": <ms>, "completed": 4, "together": false },
  "trial": null | { "programId": "upper_lower_12", "startedAt": <ms>, "workouts": 0..5 }  // the one-time program trial: its first 5 workouts (older backups: no "workouts" = 0)
}
```

Natural keys (same on every phone): workout = `startedAt`; body entry = metric + `takenAt`; feedback = exercise + `createdAt`;
program = `id`; exercise = English name. Merging adds what's missing, applies the other side's tombstones, takes the
backup's profile only if the phone has none, and never overwrites a record present on both sides.
`program` and `trial` were added later in format 1 (older apps ignore them). A phone takes the backup's program when it
has no profile yet (a fresh install), or when it's the same program (id + startedAt) with more workouts completed; it takes
the backup's trial when it has none, so a reinstall doesn't give a second trial.
Readers reject a `formatVersion` newer than they know.
