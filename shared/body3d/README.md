# 3D muscle bodies (approved design, Dec 13 2026)

Final sample: `final/index.html` (open with a local web server; needs three.js 0.160 in `final/vendor/`).

- Bodies: MakeHuman 1.3.0 base mesh and targets (CC0). Male and female, arms posed to hang naturally,
  face details smoothed (mannequin head), hands scaled 0.82.
- Muscle outlines: traced from BodyParts3D 4.0 (isa, 99% reduced OBJ set).
  **Credit required in the app (Settings → About):**
  "BodyParts3D, © The Database Center for Life Science licensed under CC Attribution 4.0 International"
- Muscles are merged into the main muscles (pec, deltoid, biceps, triceps, forearm front/back, abs, obliques,
  serratus, traps, rear shoulder, lats, spine, glutes, front thigh x3, sartorius, inner thigh, hamstrings x2,
  calf x2) and coloured by Ironcue's groups: chest, shoulders, arms, armsback, core, upperback, back, glutes,
  legs, legsback, calves. Head, hands, feet, neck and shins stay plain.

`final/<sex>_regions.png`: R = group id × 18 (see `names` in the json), G = 255 on muscle outlines.
`final/<sex>.json`: base64 positions (metres), UVs, uint16 indices, original vertex ids (for smooth normals).

Rebuild (source downloads are not committed: MakeHuman 1.3.0 source zip, BodyParts3D isa_BP3D_4.0_obj_99.zip):
1. Unzip MakeHuman to /tmp/mhsrc, BodyParts3D to /tmp/bp, and write /tmp/bp/classes.txt (file|name|muscle/bone/skip).
2. `python3 tools/bp3d_samples.py && python3 tools/bp3d_mesh.py && python3 tools/build_bodies.py`
