#!/usr/bin/env python3
"""Builds the static ironcue.app site. Run `python3 build.py`; it writes the HTML files next to it.

Edit the facts in CONFIG and the page bodies below, rebuild, commit, push: Cloudflare Pages publishes it.
No build step is needed on Cloudflare (the generated HTML is committed).
"""
from pathlib import Path

CONFIG = dict(
    owner="Seemant Kumar Chandel",          # legal name or company shown in the policies
    email="support@ironcue.app",
    location="Montréal, Québec, Canada",
    policy_version="2026-11-24",
    play_url="",                              # fill in when the listing is live
    appstore_url="",
)
ROOT = Path(__file__).parent
C = CONFIG
MAIL = f'<a href="mailto:{C["email"]}">{C["email"]}</a>'

NAV = [("/", "Home", ""), ("/support/", "Support", ""), ("/privacy/", "Privacy", "hide-sm"), ("/terms/", "Terms", "hide-sm")]


def page(path: str, title: str, description: str, body: str) -> None:
    nav = "".join(
        f'<a href="{href}" class="{cls}"{" aria-current=\"page\"" if href == path else ""}>{label}</a>'
        for href, label, cls in NAV
    )
    full_title = "Ironcue: the workout log that coaches you" if path == "/" else f"{title} · Ironcue"
    html = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{full_title}</title>
<meta name="description" content="{description}">
<link rel="canonical" href="https://ironcue.app{path}">
<link rel="icon" href="/assets/favicon.svg" type="image/svg+xml">
<link rel="icon" href="/assets/favicon-32.png" sizes="32x32">
<link rel="apple-touch-icon" href="/assets/apple-touch-icon.png">
<meta name="theme-color" content="#2563EB">
<meta property="og:type" content="website">
<meta property="og:title" content="{full_title}">
<meta property="og:description" content="{description}">
<meta property="og:url" content="https://ironcue.app{path}">
<meta property="og:image" content="https://ironcue.app/assets/og.png">
<meta name="twitter:card" content="summary_large_image">
<link rel="preload" href="/assets/jakarta-800.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="/assets/site.css">
</head>
<body>
<header class="top"><div class="wrap">
<a class="brand" href="/"><img src="/assets/mark.svg" alt="" width="30" height="30"><b>Iron<span>cue</span></b></a>
<nav aria-label="Main">{nav}</nav>
</div></header>
<main class="wrap">
{body}
</main>
<footer><div class="wrap">
<span>© 2026 {C["owner"]} · {C["location"]}</span>
<nav aria-label="Footer"><a href="/support/">Support</a><a href="/privacy/">Privacy</a><a href="/terms/">Terms</a><a href="/delete-account/">Delete your data</a><a href="mailto:{C["email"]}">Contact</a></nav>
</div></footer>
</body>
</html>
"""
    out = ROOT / path.strip("/") / "index.html" if path != "/404" else ROOT / "404.html"
    if path == "/":
        out = ROOT / "index.html"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(html, encoding="utf-8")


def store_buttons() -> str:
    def btn(url, small, big):
        if url:
            return f'<a class="store" href="{url}"><small>{small}</small><b>{big}</b></a>'
        return f'<span class="store" aria-disabled="true"><small>Coming soon to</small><b>{big}</b></span>'
    return f'<div class="stores">{btn(C["appstore_url"], "Download on the", "App Store")}{btn(C["play_url"], "Get it on", "Google Play")}</div>'


# ------------------------------------------------------------------ home

HOME = f"""
<section class="hero">
<div>
<span class="eyebrow">Strength training, coached</span>
<h1>The workout log that tells you what to lift next.</h1>
<p class="lede">Ironcue plans each session from how your last ones went: the exercises, the sets, and the weight for every set. Log as you go and it keeps adjusting.</p>
{store_buttons()}
<p class="note">Android and iPhone · English, French and Spanish</p>
</div>
<div aria-hidden="true">
<div class="phone"><div class="screen">
<div class="bar"><img src="/assets/mark.svg" alt="">Coach</div>
<div class="today">
<div class="row"><div>
<div class="lbl">TODAY · ABOUT 50 MIN</div>
<div class="day">Pull day</div>
<span class="chip">Back</span><span class="chip">Biceps</span>
</div>
<svg class="ring" viewBox="0 0 42 42"><circle cx="21" cy="21" r="16" fill="none" stroke="rgba(255,255,255,.25)" stroke-width="5"/><circle cx="21" cy="21" r="16" fill="none" stroke="#fff" stroke-width="5" stroke-linecap="round" stroke-dasharray="50 100" transform="rotate(-90 21 21)"/><text x="21" y="24" text-anchor="middle" fill="#fff" font-size="9" font-weight="700">2/4</text></svg>
</div>
<div class="go">Start workout</div>
</div>
<div class="bubble">Your back is fully recovered and last week's rows moved well, so I've added 2.5 kg.</div>
<div class="ex"><span>Barbell row · 3 × 8</span><b>62.5 kg</b></div>
<div class="ex"><span>Lat pulldown · 3 × 10</span><b>55 kg</b></div>
<div class="ex"><span>Hammer curl · 3 × 12</span><b>14 kg</b></div>
</div></div>
</div>
</section>

<section>
<h2>Built around one question: what should I do today?</h2>
<div class="grid">
<div class="card"><div class="icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 17l6-6 4 4 6-7"/><path d="M15 8h5v5"/></svg></div><h3>Weights that move with you</h3><p>Every set suggests a weight from your history. Hit your reps and it goes up; struggle and it eases off. You can always override it.</p></div>
<div class="card"><div class="icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="4" y="5" width="16" height="15" rx="2"/><path d="M4 10h16M9 3v4M15 3v4"/></svg></div><h3>Plans that fit your week</h3><p>Tell it your training days, equipment and time. Each session is planned around what's recovered.</p></div>
<div class="card"><div class="icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="8"/><path d="M12 4v8l6 4"/></svg></div><h3>See your balance</h3><p>A weekly goal ring and a muscle-balance chart show at a glance what you've trained and what's falling behind.</p></div>
<div class="card"><div class="icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg></div><h3>Private by design</h3><p>Your workouts stay on your phone. No ads, no tracking, no data for sale.</p></div>
</div>
</section>

<section class="band">
<h2>Your programs, coached</h2>
<p>Build your own routines with your favourite exercises. Ironcue fills in the weights from your history and adjusts them as you get stronger. Three programs are free; Ironcue Pro makes them unlimited and adds training blocks, goals, forecasts and advanced charts.</p>
</section>

<section>
<h2>Questions?</h2>
<p>Read the <a href="/support/">FAQ</a> or email {MAIL}.</p>
</section>
"""

# ------------------------------------------------------------------ privacy

PRIVACY = f"""
<article class="doc">
<h1>Privacy Policy</h1>
<p class="meta">Version {C["policy_version"]} · Applies to the Ironcue apps for Android and iPhone.</p>

<div class="callout"><strong>In short:</strong> everything you log stays on your phone. We don't run servers for your data, we don't sell it, and we don't use ads, analytics or tracking.</div>

<h3>Who is responsible</h3>
<p>Ironcue is provided by {C["owner"]} ({C["location"]}), who is also the person in charge of the protection of personal information. Contact: {MAIL}.</p>

<h3>What Ironcue stores, and where</h3>
<p>Everything you enter is kept in the app's private storage on your phone:</p>
<ul>
<li>Your training profile: goal, experience, training days, equipment, units and, if you choose, sex, age and bodyweight.</li>
<li>Your workouts, sets, repetitions, weights and effort ratings, and your own programs.</li>
<li>Your "too heavy / too light" feedback on suggested weights.</li>
<li>That you completed the health check and accepted the terms (not your individual answers).</li>
<li>Your settings, such as theme, language and notification preferences.</li>
</ul>
<p>Body areas you choose to avoid for a session are kept only in memory for that session and are never saved.</p>

<h3>What we don't do</h3>
<p>We do not run servers that receive your workouts, do not sell or rent your data, do not show ads, and do not include analytics, advertising or tracking SDKs.</p>

<h3>Signing in (optional)</h3>
<p>On Android you can sign in with Google; Google shares your name, email address and profile picture with the app. On iPhone you can sign in with Apple; Apple shares a user identifier and, if you choose, your name and email address (which may be a private relay address). The app keeps these on your phone only, to show which account is signed in. Google's and Apple's own privacy policies apply to those accounts.</p>

<h3>Purchases</h3>
<p>Ironcue Pro is sold through Google Play or the App Store. They process the payment; we never see your card details. The app receives only whether your subscription is active, so it can unlock Pro features.</p>

<h3>Notifications</h3>
<p>Reminders, the weekly recap and the rest-timer alert are scheduled on your phone. Nothing is sent from a server. You can turn each one off in Account → Notifications or in your phone's settings.</p>

<h3>On-device estimates</h3>
<p>Starting-weight suggestions are calculated on your phone by a small model built from public, anonymous powerlifting competition results (OpenPowerlifting). Your data isn't sent anywhere for this.</p>

<h3>Sharing</h3>
<p>Workout summary images are created only when you tap Share, and go only to the app you choose. CSV exports are created only when you ask for one.</p>

<h3>Backups</h3>
<p>Phone backups you turn on (Google backup on Android, iCloud or computer backups on iPhone) may include Ironcue's data, under Google's or Apple's terms.</p>

<h3>Your choices and rights</h3>
<ul>
<li>View and change your information in the app at any time.</li>
<li>Download a copy of your workouts: Account → Export my workouts (CSV).</li>
<li>Delete everything: Account → Your data → Delete account and all data. Uninstalling the app also removes it. See <a href="/delete-account/">Delete your data</a>.</li>
<li>Contact {MAIL} to exercise your rights of access, correction or deletion under applicable law, including Québec's Act respecting the protection of personal information in the private sector and Canada's PIPEDA.</li>
</ul>
<p>Because we don't hold your workout data, we usually can't retrieve or delete it for you. It's on your phone, under your control.</p>

<h3>Children</h3>
<p>Ironcue is for people 18 and over.</p>

<h3>Changes</h3>
<p>If our practices change (for example, if we add optional cloud backup), we'll update this policy, change the version date above, and ask you to review it in the app.</p>
</article>
"""

# ------------------------------------------------------------------ terms

TERMS = f"""
<article class="doc">
<h1>Terms of Use</h1>
<p class="meta">Version {C["policy_version"]}</p>

<h3>1. Who we are</h3>
<p>Ironcue is provided by {C["owner"]} ("we"), {C["location"]}. Contact: {MAIL}.</p>

<h3>2. Eligibility</h3>
<p>You must be at least 18 years old to use Ironcue.</p>

<h3>3. What Ironcue is</h3>
<p>Ironcue is a workout log and planner that suggests exercises, sets, repetitions and weights based on the information you enter. It is for general fitness and information only. It is not a medical device and does not provide medical, physiotherapy or nutritional advice, diagnosis or treatment.</p>

<h3>4. Your responsibility</h3>
<p>You decide whether, how and how much to exercise. Consult a physician before starting or changing any exercise program. Suggestions in the app are estimates that may be inaccurate for you: use your own judgment, start conservatively, use proper technique and safety equipment, and stop if you feel pain or unwell.</p>

<h3>5. Risks</h3>
<p>Physical exercise, including strength training, carries inherent risks of injury, illness and, in rare cases, death. By using Ironcue you acknowledge these risks and choose to exercise voluntarily.</p>

<h3>6. Ironcue Pro</h3>
<p>Ironcue Pro is an optional subscription sold through Google Play or the App Store, which handle billing, renewals, refunds and cancellation under their own terms. Subscriptions renew automatically until you cancel in your Google Play or App Store account settings. Free trials, if offered, convert to a paid subscription unless cancelled before they end. Features that are free may change, but we won't remove programs or data you already created.</p>

<h3>7. Limitation of liability</h3>
<p>To the maximum extent permitted by applicable law, Ironcue is provided "as is" without warranties of any kind, and we are not liable for indirect, incidental or consequential damages arising from your use of the app. Nothing in these terms excludes or limits liability that cannot be excluded or limited under applicable law, including, in Québec, liability for bodily or moral injury caused to another and consumers' rights under the Consumer Protection Act.</p>

<h3>8. Your data</h3>
<p>How we handle your information is described in the <a href="/privacy/">Privacy Policy</a>.</p>

<h3>9. Changes</h3>
<p>We may update these terms. If a change is material, the app will ask you to accept it again.</p>

<h3>10. Governing law</h3>
<p>These terms are governed by the laws of the Province of Québec and the federal laws of Canada applicable there, without limiting any consumer protection rights you have where you live.</p>
</article>
"""

# ------------------------------------------------------------------ delete account (Google Play requirement)

DELETE = f"""
<article class="doc">
<h1>Delete your Ironcue account and data</h1>
<p class="meta">Ironcue by {C["owner"]}</p>

<p>Ironcue keeps your account and workouts on your phone, not on our servers. You can delete all of it yourself, at any time, in a few seconds.</p>

<h3>In the app (Android or iPhone)</h3>
<ol class="steps">
<li>Open Ironcue and go to the <strong>Account</strong> tab.</li>
<li>Scroll to <strong>Your data</strong> and tap <strong>Delete account and all data</strong>.</li>
<li>Confirm. Ironcue erases everything it stored and signs you out.</li>
</ol>
<p>Want to keep a copy first? Use <strong>Account → Export my workouts (CSV)</strong> before deleting.</p>

<h3>If you no longer have the app</h3>
<p>Uninstalling Ironcue removes its data from your phone. If you think a copy may exist in a phone backup, you can remove it from your Google or iCloud backup settings.</p>

<h3>What gets deleted</h3>
<ul>
<li>Your profile, training settings and health-check status.</li>
<li>All workouts, sets, programs, goals and feedback.</li>
<li>Your sign-in details (Google or Apple name and email) stored by the app.</li>
<li>Your notification settings and scheduled reminders.</li>
</ul>

<h3>What is kept</h3>
<p>Nothing on our side: we don't hold your data. Purchase records for Ironcue Pro are kept by Google Play or the App Store under their own policies. Deleting your Ironcue data doesn't cancel a subscription; cancel it in your Google Play or App Store account.</p>

<h3>Need help?</h3>
<p>Email {MAIL} with the subject "Delete my data" and we'll reply within 30 days.</p>
</article>
"""

# ------------------------------------------------------------------ support

FAQ = [
    ("How does Ironcue choose my weights?",
     "Each suggestion starts from your recent sets for that exercise. If you hit your target reps with reps to spare, the weight goes up next time; if a set was a grind or you fell short, it holds or eases off. For exercises you haven't logged yet, it estimates a safe starting weight on your phone and adjusts after your first session."),
    ("Can I use my own routine?",
     "Yes. On the Coach tab, under Your programs, tap New program, add exercises, and set the sets and reps. The coach fills in the weights each time you start it. Three programs are free; Pro makes them unlimited."),
    ("What does Ironcue Pro add?",
     "Unlimited programs, training blocks with lighter and test weeks, strength goals and plateau forecasts, advanced charts and rep maxes, 30- and 90-day muscle balance, the monthly recap, and Ask the coach."),
    ("How do I cancel Pro?",
     "Subscriptions are managed by the store. On Android: Google Play → Profile → Payments and subscriptions → Subscriptions. On iPhone: Settings → your name → Subscriptions. Cancelling keeps Pro until the end of the period you paid for."),
    ("I got a new phone. How do I move my workouts?",
     "Your data lives on your phone. Restoring your phone from a Google or iCloud backup usually brings Ironcue's data along. You can also export your workouts as a CSV from Account at any time."),
    ("Can I switch between kilograms and pounds?",
     "Yes, in Account, or during a workout. Your history converts automatically."),
    ("Reminders aren't showing up.",
     "Check Account → Notifications in Ironcue, then make sure notifications are allowed for Ironcue in your phone's settings. Some Android phones also limit background apps to save battery; allowing Ironcue to run in the background fixes that."),
    ("Is Ironcue medical advice?",
     "No. It's a training log and planner. Talk to a doctor before starting or changing an exercise program, and stop if something hurts or feels wrong."),
    ("How do I delete my data?",
     'Account → Your data → Delete account and all data. See <a href="/delete-account/">Delete your data</a> for details.'),
]

SUPPORT = f"""
<article class="doc">
<h1>Support</h1>
<p class="lede">Email {MAIL}. We usually reply within two business days.</p>
<div class="callout">When reporting a problem, include your phone model, the app version (Account, at the bottom), and what you were doing when it happened.</div>
<h2>FAQ</h2>
{"".join(f"<details><summary>{q}</summary><p>{a}</p></details>" for q, a in FAQ)}
</article>
"""

NOT_FOUND = """
<article class="doc">
<h1>That page doesn't exist</h1>
<p>Try the <a href="/">home page</a> or <a href="/support/">support</a>.</p>
</article>
"""

if __name__ == "__main__":
    page("/", "Ironcue", "Ironcue plans each strength session from how your last ones went and suggests the weight for every set. Private by design.", HOME)
    page("/privacy/", "Privacy Policy", "How Ironcue handles your data: it stays on your phone. No ads, no tracking.", PRIVACY)
    page("/terms/", "Terms of Use", "The terms for using the Ironcue app.", TERMS)
    page("/delete-account/", "Delete your data", "How to delete your Ironcue account and all your data.", DELETE)
    page("/support/", "Support", "Ironcue help, FAQ and contact.", SUPPORT)
    page("/404", "Not found", "Page not found.", NOT_FOUND)
    print("built")
