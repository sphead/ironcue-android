#!/usr/bin/env python3
"""The 40 weekly tips posted by the official Ironcue account (original Ironcue text), with French and Spanish.

Posts store only the tip number; each app shows it in the reader's language, followed by DISCLAIMER.
General suggestions only: no injury treatment, no diet or supplement claims, no loads for specific people.

    python3 shared/tips.py   # writes the Android, iOS and server tables and adds the phrases to fr.json / es.json
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, ".."))
IOS = os.environ.get("REPWISE_IOS", os.path.abspath(os.path.join(ROOT, "..", "ironcue-ios")))
SERVER = os.environ.get("IRONCUE_SERVER", os.path.abspath(os.path.join(ROOT, "..", "ironcue-server")))

DISCLAIMER = (
    "General fitness tip, not medical or professional advice. Train within your own capacity and stop if something hurts.",
    "Conseil général de forme physique, pas un avis médical ni professionnel. Entraîne-toi selon tes capacités et arrête si tu as mal.",
    "Consejo general de forma física, no es un consejo médico ni profesional. Entrena según tu capacidad y para si algo te duele.",
)

# (English, French, Spanish). The order is the posting order; tip numbers are 1-based and must never change.
TIPS = [
    ("Log how many reps you had left in the tank. It helps the coach suggest a better next weight.",
     "Note combien de répétitions il te restait en réserve. Ça aide le coach à proposer un meilleur poids la prochaine fois.",
     "Anota cuántas repeticiones te quedaban en reserva. Ayuda al coach a sugerir un mejor peso la próxima vez."),
    ("Slept badly? It's fine to tap \"Feeling off\" and keep today a little lighter.",
     "Mal dormi ? Tu peux toucher « Pas en forme » et garder la séance un peu plus légère.",
     "¿Has dormido mal? Puedes tocar «No me siento bien» y hacer la sesión de hoy un poco más ligera."),
    ("Many people rush the big lifts. Resting a bit longer between heavy sets often helps the next set go better.",
     "Beaucoup de gens se pressent sur les gros exercices. Se reposer un peu plus entre les séries lourdes aide souvent la série suivante.",
     "Mucha gente va con prisa en los ejercicios grandes. Descansar un poco más entre series pesadas suele ayudar a la siguiente serie."),
    ("Warm-up sets count as practice. A couple of lighter sets before your first heavy one can make it feel smoother.",
     "Les séries d'échauffement servent d'entraînement technique. Deux séries plus légères avant la première lourde peuvent la rendre plus fluide.",
     "Las series de calentamiento cuentan como práctica. Un par de series ligeras antes de la primera pesada pueden hacerla más fluida."),
    ("Small steps add up. Adding 1 rep or a small amount of weight is still progress.",
     "Les petits pas s'additionnent. Ajouter 1 répétition ou un peu de poids, c'est déjà progresser.",
     "Los pasos pequeños suman. Añadir 1 repetición o un poco de peso ya es progresar."),
    ("Consistency beats intensity. A plan you can repeat every week usually goes further than one perfect week.",
     "La régularité l'emporte sur l'intensité. Un plan que tu peux répéter chaque semaine va souvent plus loin qu'une semaine parfaite.",
     "La constancia gana a la intensidad. Un plan que puedes repetir cada semana suele llegar más lejos que una semana perfecta."),
    ("If a weight feels too heavy today, tap \"Too heavy today\". The coach learns from it.",
     "Si un poids te semble trop lourd aujourd'hui, touche « Trop lourd aujourd'hui ». Le coach en tient compte.",
     "Si un peso te parece demasiado pesado hoy, toca «Demasiado pesado hoy». El coach aprende de ello."),
    ("Try to keep the same technique as the weight goes up. If your form changes, the weight may be ahead of you.",
     "Essaie de garder la même technique quand le poids augmente. Si ta technique change, le poids est peut-être trop en avance sur toi.",
     "Intenta mantener la misma técnica cuando sube el peso. Si tu técnica cambia, puede que el peso vaya por delante de ti."),
    ("Machine taken? Use Swap to find an exercise for the same muscles.",
     "Machine prise ? Utilise Échanger pour trouver un exercice pour les mêmes muscles.",
     "¿Máquina ocupada? Usa Cambiar para encontrar un ejercicio para los mismos músculos."),
    ("Logged a set wrong? Open the workout in History and tap the set to fix it. Your stats and next plan update.",
     "Une série mal notée ? Ouvre la séance dans l'Historique et touche la série pour la corriger. Tes stats et ton prochain plan se mettent à jour.",
     "¿Anotaste mal una serie? Abre el entrenamiento en el Historial y toca la serie para corregirla. Tus estadísticas y tu próximo plan se actualizan."),
    ("Deload weeks are part of the plan, not a step back. Lighter weeks give you room to keep progressing.",
     "Les semaines plus légères font partie du plan, ce n'est pas un recul. Elles te laissent de la marge pour continuer à progresser.",
     "Las semanas de descarga son parte del plan, no un paso atrás. Las semanas ligeras te dan margen para seguir progresando."),
    ("Training with a friend? Start a live session together in Crew. You each follow your own level.",
     "Tu t'entraînes avec un ami ? Lancez une séance en direct ensemble dans Groupe. Chacun suit son propre niveau.",
     "¿Entrenas con un amigo? Empezad una sesión en directo juntos en Grupo. Cada uno sigue su propio nivel."),
    ("Look at your Progress tab once a week. Seeing the trend can be more motivating than any single workout.",
     "Regarde ton onglet Progrès une fois par semaine. Voir la tendance peut motiver plus qu'une seule séance.",
     "Mira tu pestaña Progreso una vez por semana. Ver la tendencia puede motivar más que cualquier entrenamiento suelto."),
    ("Don't chase a record every session. Most workouts are about building towards the next one.",
     "Ne cherche pas un record à chaque séance. La plupart des séances servent à préparer la suivante.",
     "No persigas un récord en cada sesión. La mayoría de los entrenamientos sirven para construir el siguiente."),
    ("Short on time? Set your minutes on Today, and the plan keeps the most important exercises.",
     "Peu de temps ? Indique tes minutes sur Aujourd'hui, et le plan garde les exercices les plus importants.",
     "¿Poco tiempo? Indica tus minutos en Hoy y el plan mantiene los ejercicios más importantes."),
    ("Pick a set time of day for training. A routine makes it easier to show up.",
     "Choisis un moment fixe de la journée pour t'entraîner. Une routine aide à être au rendez-vous.",
     "Elige una hora fija del día para entrenar. Una rutina hace más fácil aparecer."),
    ("Controlled lowering is part of the rep. Rushing the way down often makes the lift look easier than it is.",
     "La descente contrôlée fait partie de la répétition. Descendre trop vite donne souvent l'impression que l'exercice est plus facile qu'il ne l'est.",
     "Bajar con control es parte de la repetición. Bajar con prisa suele hacer que el ejercicio parezca más fácil de lo que es."),
    ("Try to keep the same exercise order for a few weeks so your numbers stay comparable.",
     "Essaie de garder le même ordre d'exercices pendant quelques semaines pour que tes chiffres restent comparables.",
     "Intenta mantener el mismo orden de ejercicios unas semanas para que tus números sigan siendo comparables."),
    ("Bring a water bottle and keep sipping between sets.",
     "Prends une gourde et bois quelques gorgées entre les séries.",
     "Lleva una botella de agua y bebe un poco entre series."),
    ("A full range of motion with a lighter weight is often a better trade than a heavier half rep.",
     "Une amplitude complète avec un poids plus léger vaut souvent mieux qu'une demi-répétition plus lourde.",
     "Un recorrido completo con menos peso suele ser mejor que media repetición con más peso."),
    ("Can't do a pull-up yet? Assisted or negative pull-ups are a great way to build towards one.",
     "Pas encore de traction ? Les tractions assistées ou négatives sont un très bon moyen d'y arriver.",
     "¿Todavía no te sale una dominada? Las dominadas asistidas o negativas son una gran forma de llegar."),
    ("Your streak counts weeks, not days. Rest days are part of training.",
     "Ta série compte des semaines, pas des jours. Les jours de repos font partie de l'entraînement.",
     "Tu racha cuenta semanas, no días. Los días de descanso son parte del entrenamiento."),
    ("Compare yourself to last month's you, not to someone else's numbers.",
     "Compare-toi à toi le mois dernier, pas aux chiffres des autres.",
     "Compárate con tu yo del mes pasado, no con los números de otra persona."),
    ("If your gym is busy, pairing two exercises that use the same spot can save time.",
     "Si ta salle est pleine, enchaîner deux exercices au même endroit peut faire gagner du temps.",
     "Si tu gimnasio está lleno, combinar dos ejercicios que usan el mismo sitio puede ahorrar tiempo."),
    ("Breathing matters: many people find it helps to breathe in before the hard part of a rep and out through it.",
     "La respiration compte : beaucoup trouvent utile d'inspirer avant la partie difficile de la répétition et d'expirer pendant l'effort.",
     "La respiración importa: a mucha gente le ayuda inspirar antes de la parte difícil de la repetición y soltar el aire durante el esfuerzo."),
    ("Keep a spare routine for home or travel days, so a missed gym day doesn't become a missed week.",
     "Garde une routine de secours pour la maison ou les voyages, pour qu'un jour sans salle ne devienne pas une semaine sans entraînement.",
     "Ten una rutina de reserva para casa o los viajes, para que un día sin gimnasio no se convierta en una semana perdida."),
    ("Check your new records in History. They're easy to forget and fun to look back on.",
     "Regarde tes nouveaux records dans l'Historique. On les oublie vite et c'est sympa de les revoir.",
     "Revisa tus nuevos récords en el Historial. Se olvidan fácilmente y es divertido volver a verlos."),
    ("Feeling stiff? An easier first set and a slower start can help you ease into the session.",
     "Un peu raide ? Une première série plus facile et un départ plus lent peuvent t'aider à entrer dans la séance.",
     "¿Te notas rígido? Una primera serie más fácil y un comienzo más lento pueden ayudarte a entrar en la sesión."),
    ("A good workout doesn't have to leave you exhausted. Finishing with a rep or two in reserve is normal.",
     "Une bonne séance ne doit pas forcément t'épuiser. Finir avec une ou deux répétitions en réserve, c'est normal.",
     "Un buen entrenamiento no tiene que dejarte agotado. Terminar con una o dos repeticiones en reserva es normal."),
    ("Join this month's challenge. A small target makes it easier to keep going.",
     "Rejoins le défi du mois. Un petit objectif aide à continuer.",
     "Únete al reto de este mes. Un objetivo pequeño hace más fácil seguir."),
    ("If an exercise never feels right for you, swap it. There are many ways to train the same muscle.",
     "Si un exercice ne te convient jamais, remplace-le. Il y a plein de façons de travailler le même muscle.",
     "Si un ejercicio nunca te sienta bien, cámbialo. Hay muchas formas de entrenar el mismo músculo."),
    ("Set up the bench and equipment before your first set, so your rest timer is for resting.",
     "Prépare le banc et le matériel avant ta première série, pour que ton minuteur de repos serve à te reposer.",
     "Prepara el banco y el material antes de tu primera serie, para que el temporizador de descanso sea para descansar."),
    ("Decide what you'll do before you start. Fewer decisions in the gym, more energy for lifting.",
     "Décide ce que tu vas faire avant de commencer. Moins de décisions à la salle, plus d'énergie pour soulever.",
     "Decide qué vas a hacer antes de empezar. Menos decisiones en el gimnasio, más energía para levantar."),
    ("Progress isn't always a straight line. Some weeks are flat, and that's normal.",
     "Le progrès n'est pas toujours une ligne droite. Certaines semaines stagnent, et c'est normal.",
     "El progreso no siempre es una línea recta. Algunas semanas se estancan, y es normal."),
    ("Celebrate the boring wins: showing up, finishing the plan, logging the workout.",
     "Fête les petites victoires : venir, finir le plan, noter la séance.",
     "Celebra las victorias aburridas: aparecer, terminar el plan, anotar el entrenamiento."),
    ("Try a new variation every few months to keep training interesting.",
     "Essaie une nouvelle variante tous les quelques mois pour garder l'entraînement intéressant.",
     "Prueba una variante nueva cada pocos meses para que el entrenamiento siga siendo interesante."),
    ("A lighter set done well tells the coach more than a heavy set done badly.",
     "Une série plus légère bien faite en dit plus au coach qu'une série lourde mal faite.",
     "Una serie ligera bien hecha le dice más al coach que una serie pesada mal hecha."),
    ("If you train with a partner, cheer for their progress, not just your own.",
     "Si tu t'entraînes avec quelqu'un, encourage ses progrès, pas seulement les tiens.",
     "Si entrenas con alguien, celebra su progreso, no solo el tuyo."),
    ("Before a heavy set, take a moment to set up your feet, grip and posture.",
     "Avant une série lourde, prends un instant pour placer tes pieds, ta prise et ta posture.",
     "Antes de una serie pesada, tómate un momento para colocar los pies, el agarre y la postura."),
    ("Rest days are when you recover. Plan them like you plan workouts.",
     "Les jours de repos, c'est là que tu récupères. Planifie-les comme tes séances.",
     "Los días de descanso son cuando te recuperas. Planifícalos como planificas tus entrenamientos."),
]


def q(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def qs(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def main():
    assert len(TIPS) == 40 and all(len(t) == 3 and all(x.strip() for x in t) for t in TIPS)
    assert len({t[0] for t in TIPS}) == 40
    kt = ["package com.repwise.app.engine", "", "// GENERATED by shared/tips.py. Do not edit by hand.", "",
          "/** The official account's weekly tips. Posts carry only the number; the text is shown in the reader's language. */",
          "object OfficialTips {",
          f"    const val COUNT = {len(TIPS)}",
          f"    const val DISCLAIMER = {q(DISCLAIMER[0])}",
          "    private val en: List<String> = listOf("]
    kt += [f"        {q(t[0])}," for t in TIPS]
    kt += ["    )", "",
           "    /** Tip [id] (1-based) in the phone's language, or null for an unknown number (a newer app's tip). */",
           "    fun text(id: Int): String? = en.getOrNull(id - 1)?.let { tr(it) }",
           "", "    val disclaimer: String get() = tr(DISCLAIMER)", "}", ""]
    open(os.path.join(ROOT, "app/src/main/java/com/repwise/app/engine/OfficialTips.kt"), "w", encoding="utf-8").write("\n".join(kt))

    sw = ["// GENERATED by shared/tips.py in the Android repo. Do not edit by hand.", "",
          "/// The official account's weekly tips. Posts carry only the number; the text is shown in the reader's language.",
          "public enum OfficialTips {",
          f"    public static let count = {len(TIPS)}",
          f"    static let disclaimerEn = {qs(DISCLAIMER[0])}",
          "    static let en: [String] = ["]
    sw += [f"        {qs(t[0])}," for t in TIPS]
    sw += ["    ]", "",
           "    /// Tip `id` (1-based) in the phone's language, or nil for an unknown number (a newer app's tip).",
           "    public static func text(_ id: Int) -> String? { id >= 1 && id <= en.count ? tr(en[id - 1]) : nil }",
           "", "    public static var disclaimer: String { tr(disclaimerEn) }", "}", ""]
    open(os.path.join(IOS, "Sources/RepWiseCore/OfficialTips.swift"), "w", encoding="utf-8").write("\n".join(sw))

    ts = ["// GENERATED by shared/tips.py in the Android repo. Do not edit by hand.",
          "// The apps show tips in the reader's language from their own copy; this English list is for the admin page.",
          f"export const TIP_COUNT = {len(TIPS)};",
          "export const TIPS_EN: readonly string[] = ["]
    ts += [f"  {json.dumps(t[0], ensure_ascii=False)}," for t in TIPS]
    ts += ["];", ""]
    open(os.path.join(SERVER, "src/tips.ts"), "w", encoding="utf-8").write("\n".join(ts))

    for i, lang in enumerate(("fr", "es")):
        path = os.path.join(ROOT, "shared/i18n", lang + ".json")
        d = json.load(open(path, encoding="utf-8"))
        for t in TIPS + [DISCLAIMER]:
            d[t[0]] = t[i + 1]
        json.dump(d, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1, sort_keys=True)
        open(path, "a", encoding="utf-8").write("\n")
    print(f"{len(TIPS)} tips")


if __name__ == "__main__":
    main()
