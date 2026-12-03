# Exercise how-tos: original Ironcue text. Generates Kotlin + Swift sources.
# Format: name: (setup, [cues], common mistake)
H = {
"Barbell Bench Press": ("Lie with eyes under the bar, feet flat, shoulder blades pinched together.", ["Grip a little wider than shoulders", "Lower to mid-chest with elbows ~45° from your body", "Press up and slightly back toward your face"], "Bouncing the bar off your chest or lifting your hips."),
"Incline Dumbbell Press": ("Set the bench to 30–45°, dumbbells at shoulder level, palms forward.", ["Keep shoulder blades back and down", "Lower until elbows are just below the bench line", "Press up and slightly together"], "Setting the bench too steep, which turns it into a shoulder press."),
"Dumbbell Bench Press": ("Kick the dumbbells up from your knees as you lie back; feet flat.", ["Wrists stacked over elbows", "Lower to the sides of your chest", "Press up without clanging the dumbbells"], "Letting elbows flare straight out to the sides."),
"Machine Chest Press": ("Set the seat so the handles line up with mid-chest.", ["Shoulder blades against the pad", "Press out smoothly to almost straight arms", "Control the way back"], "Letting the weight stack slam between reps."),
"Push-Up": ("Hands slightly wider than shoulders, body in a straight line from head to heels.", ["Brace your stomach and squeeze glutes", "Lower your chest to just above the floor", "Push the floor away"], "Hips sagging or piking up."),
"Cable Fly": ("Set pulleys around shoulder height, step forward with a slight lean.", ["Soft bend in the elbows, kept fixed", "Bring hands together in a wide arc", "Feel the stretch on the way back"], "Turning it into a press by bending the elbows more."),
"Dumbbell Fly": ("Lie on a flat bench, dumbbells above your chest, palms facing.", ["Keep a slight elbow bend throughout", "Open the arms until you feel a chest stretch", "Hug a big tree on the way up"], "Going too heavy and dropping too deep at the shoulder."),
"Barbell Row": ("Hinge forward to about 45°, bar hanging at arm's length, back flat.", ["Brace and keep your back still", "Pull the bar to your lower ribs", "Lower under control"], "Standing up more each rep to swing the weight."),
"Seated Cable Row": ("Sit tall with knees slightly bent, chest up.", ["Start the pull by drawing shoulder blades back", "Pull the handle to your stomach", "Let the shoulders reach forward on the return"], "Rocking the torso back and forth."),
"One-Arm Dumbbell Row": ("One hand and knee on a bench, back flat, dumbbell hanging below the shoulder.", ["Pull the elbow back toward your hip", "Keep shoulders level", "Lower fully for a stretch"], "Twisting the torso to lift the weight."),
"Inverted Row": ("Lie under a bar set at waist height, body straight, heels on the floor.", ["Grip just wider than shoulders", "Pull your chest to the bar", "Keep hips in line with shoulders"], "Letting the hips drop as you tire."),
"Lat Pulldown": ("Thighs under the pad, grip a little wider than shoulders.", ["Lean back slightly", "Pull the bar to your upper chest, elbows down", "Let your arms straighten fully on the way up"], "Pulling behind the neck or leaning far back."),
"Pull-Up": ("Hang from the bar, palms facing away, hands just wider than shoulders.", ["Start by pulling shoulders down", "Pull until your chin clears the bar", "Lower all the way with control"], "Half reps or kipping to get up."),
"Chin-Up": ("Hang from the bar, palms facing you, hands shoulder-width.", ["Brace and avoid swinging", "Pull your chest toward the bar", "Lower to straight arms"], "Swinging the legs to create momentum."),
"Back Squat": ("Bar on your upper back, feet about shoulder-width, toes slightly out. Use safety arms.", ["Brace your stomach before each rep", "Sit down between your heels, knees tracking over toes", "Drive up keeping your chest proud"], "Knees caving in or heels lifting."),
"Leg Press": ("Back flat on the pad, feet shoulder-width in the middle of the platform.", ["Lower until knees reach about 90°", "Keep your lower back on the pad", "Press through the whole foot"], "Locking the knees hard at the top."),
"Goblet Squat": ("Hold a dumbbell at your chest, feet shoulder-width.", ["Elbows inside the knees", "Sit down tall", "Push up through mid-foot"], "Rounding the upper back as the weight pulls forward."),
"Bodyweight Squat": ("Feet shoulder-width, arms forward for balance.", ["Sit back and down", "Go as low as you can with a flat back", "Stand up fully"], "Letting the knees collapse inward."),
"Bulgarian Split Squat": ("Back foot on a bench, front foot far enough forward to keep the knee comfortable.", ["Lower straight down", "Front knee follows the toes", "Drive up through the front heel"], "Standing too close to the bench."),
"Reverse Lunge": ("Stand tall, feet hip-width.", ["Step back and lower until both knees are near 90°", "Keep the torso upright", "Push through the front foot to return"], "Front knee caving in."),
"Leg Extension": ("Pad on the lower shins, knees in line with the machine's pivot.", ["Extend to nearly straight", "Squeeze for a moment at the top", "Lower slowly"], "Swinging the weight up with momentum."),
"Romanian Deadlift": ("Stand holding the bar at your hips, soft knees.", ["Push your hips back, bar close to the legs", "Stop when you feel a strong hamstring stretch", "Stand up by driving hips forward"], "Rounding the lower back to reach lower."),
"Dumbbell Romanian Deadlift": ("Stand with dumbbells at your thighs, soft knees.", ["Hips back, dumbbells slide down the legs", "Keep a flat back", "Squeeze glutes to stand"], "Bending the knees into a squat."),
"Lying Leg Curl": ("Lie face down, pad just above the heels, knees off the bench edge.", ["Keep hips pressed down", "Curl the heels toward your glutes", "Lower slowly"], "Hips lifting off the pad."),
"Seated Leg Curl": ("Sit with the pad above the heels and the thigh pad snug.", ["Curl down and back", "Pause briefly", "Return under control"], "Letting the weight snap back up."),
"Sliding Leg Curl": ("Lie on your back, heels on sliders or a towel, hips raised.", ["Keep hips up", "Pull heels toward you", "Slide out slowly"], "Dropping the hips as you curl."),
"Barbell Hip Thrust": ("Upper back on a bench, padded bar over your hips, feet flat.", ["Tuck your chin slightly", "Drive hips up until your body is flat", "Squeeze glutes at the top"], "Arching the lower back instead of using the glutes."),
"Dumbbell Hip Thrust": ("Upper back on a bench, dumbbell held on your hips.", ["Feet under knees at the top", "Push through the heels", "Pause and squeeze"], "Feet too far away, shifting work to the hamstrings."),
"Glute Bridge": ("Lie on your back, knees bent, feet flat.", ["Press heels into the floor", "Lift hips until your body is straight", "Lower slowly"], "Pushing through the toes."),
"Cable Kickback": ("Ankle strap on, hold the machine, slight forward lean.", ["Kick the leg back from the hip", "Keep the lower back still", "Return slowly"], "Arching the back to swing higher."),
"Overhead Press": ("Bar at collarbone height, grip just outside shoulders, glutes squeezed.", ["Move your head back as the bar passes", "Press straight up over mid-foot", "Lock out with the bar over your head"], "Leaning back into a standing bench press."),
"Seated Dumbbell Shoulder Press": ("Bench upright, dumbbells at shoulder height.", ["Back against the pad", "Press up until arms are almost straight", "Lower to ear level"], "Arching away from the backrest."),
"Pike Push-Up": ("Hands and feet on the floor, hips high in an upside-down V.", ["Lower the top of your head toward the floor", "Elbows point back", "Press back up"], "Letting the hips drop into a normal push-up."),
"Dumbbell Lateral Raise": ("Stand tall with light dumbbells at your sides.", ["Slight bend in the elbows", "Raise out to shoulder height", "Lower slowly"], "Shrugging or swinging with the body."),
"Cable Lateral Raise": ("Stand side-on to a low pulley, handle in the far hand.", ["Lead with the elbow", "Raise to shoulder height", "Control the return"], "Leaning away to cheat the weight up."),
"Face Pull": ("Rope at upper-chest height, step back until arms are straight.", ["Pull the rope toward your face", "Spread the rope ends apart", "Elbows high, finish with hands by your ears"], "Pulling down to the chest like a row."),
"Barbell Curl": ("Stand tall, shoulder-width underhand grip.", ["Elbows pinned to your sides", "Curl up without swinging", "Lower all the way"], "Rocking the torso to lift heavier."),
"Dumbbell Curl": ("Stand tall with dumbbells at your sides.", ["Turn palms up as you lift", "Keep elbows still", "Lower slowly"], "Swinging the elbows forward."),
"Hammer Curl": ("Dumbbells at your sides, palms facing each other.", ["Keep the neutral grip", "Curl to shoulder height", "Control the descent"], "Using the shoulders to lift."),
"Cable Curl": ("Face a low pulley with a straight or EZ handle.", ["Elbows fixed at your sides", "Curl up and squeeze", "Lower until arms are straight"], "Leaning back as the set gets hard."),
"Close-Grip Bench Press": ("Like a bench press with hands about shoulder-width. Use a spotter or safety arms.", ["Elbows close to your body", "Lower to the lower chest", "Press through the triceps"], "Grip so narrow it strains the wrists."),
"Cable Pushdown": ("Face a high pulley, elbows at your sides.", ["Keep elbows still", "Push down until arms are straight", "Let the forearms come up to parallel"], "Letting the elbows drift forward."),
"Overhead Dumbbell Extension": ("Hold one dumbbell overhead with both hands.", ["Elbows point forward, close to the head", "Lower behind your head", "Extend back up"], "Elbows flaring wide."),
"Dips": ("Support yourself on parallel bars, arms straight.", ["Lean slightly forward", "Lower until shoulders are just below elbows, if comfortable", "Push back up"], "Dropping too deep with the shoulders rolling forward."),
"Diamond Push-Up": ("Push-up position with hands close together under your chest.", ["Elbows travel back", "Body stays straight", "Lower until your chest nears your hands"], "Hips sagging."),
"Cable Crunch": ("Kneel facing a high pulley, rope beside your head.", ["Keep hips still", "Curl your ribs toward your hips", "Return slowly"], "Pulling with the arms or sitting back on the heels."),
"Hanging Leg Raise": ("Hang from a bar with straight arms.", ["Tilt the pelvis up as you lift", "Raise knees or legs without swinging", "Lower slowly"], "Swinging to get the legs up."),
"Ab Wheel Rollout": ("Kneel holding the wheel under your shoulders.", ["Brace hard, ribs down", "Roll out only as far as your back stays flat", "Pull back with your abs"], "Letting the lower back sag."),
"Dead Bug": ("Lie on your back, arms up, knees bent at 90°.", ["Press your lower back into the floor", "Extend the opposite arm and leg slowly", "Alternate sides"], "Lower back lifting off the floor."),
}

# The extra built-in exercises keep their how-tos (with French and Spanish) in shared/exercises/.
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), "exercises"))
from build import howtos as _more  # noqa: E402
H.update(_more())

def q(s): return '"' + s.replace('\\','\\\\').replace('"','\\"') + '"'

kt = ["package com.repwise.app.engine", "", "// GENERATED by shared/howto.py. Do not edit by hand.", "",
      "data class HowTo(val setup: String, val cues: List<String>, val mistake: String)", "",
      "object ExerciseHowTo {", "    val byName: Map<String, HowTo> = mapOf("]
for n,(s,c,m) in H.items():
    kt.append(f"        {q(n)} to HowTo({q(s)}, listOf({', '.join(q(x) for x in c)}), {q(m)}),")
kt += ["    )", "",
       "    /** Accepts the English or the translated name; returns the how-to in the phone's language. */",
       "    fun forName(name: String): HowTo? {",
       "        val h = byName[name] ?: byName[I18n.english(name)] ?: return null",
       "        return HowTo(tr(h.setup), h.cues.map { tr(it) }, tr(h.mistake))",
       "    }", "}", ""]
open('/home/claude/RepWise/app/src/main/java/com/repwise/app/engine/ExerciseHowTo.kt','w').write("\n".join(kt))

sw = ["// GENERATED by shared/howto.py in the Android repo. Do not edit by hand.", "",
      "public struct HowTo: Hashable, Sendable {", "    public let setup: String", "    public let cues: [String]", "    public let mistake: String", "}", "",
      "public enum ExerciseHowTo {", "    public static let byName: [String: HowTo] = ["]
for n,(s,c,m) in H.items():
    sw.append(f"        {q(n)}: HowTo(setup: {q(s)}, cues: [{', '.join(q(x) for x in c)}], mistake: {q(m)}),")
sw += ["    ]", "",
       "    /// Accepts the English or the translated name; returns the how-to in the phone's language.",
       "    public static func forName(_ name: String) -> HowTo? {",
       "        guard let h = byName[name] ?? byName[I18n.english(name)] else { return nil }",
       "        return HowTo(setup: tr(h.setup), cues: h.cues.map { tr($0) }, mistake: tr(h.mistake))",
       "    }", "}", ""]
open('/home/claude/RepWise-iOS/Sources/RepWiseCore/ExerciseHowTo.swift','w').write("\n".join(sw))
print(len(H))
