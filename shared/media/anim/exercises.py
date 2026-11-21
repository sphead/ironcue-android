"""Pose + equipment for every built-in RepWise exercise.

Each function takes d (0 = start position, 1 = the other end of the rep) and rep (for alternating
moves) and returns (joints, equipment items). Form rules are built into the poses."""
import math

from rig import (ANK_H, FORE, PAD, FRAME, FRAME_D, BAR, THIGH, TORSO, UPPER, V, bench, barbell, body, box,
                 cable, cap, column, dirv, disc, dumbbell, ease, lerp, obox, pulley, shift, unit)
import numpy as np

EX = {}


def ex(name, muscle, views=("side",), floor=True, reps=1, timing=None):
    def deco(fn):
        EX[name] = dict(fn=fn, muscle=muscle, views=views, floor=floor, reps=reps, timing=timing)
        return fn
    return deco


SIDES = (1, -1)
STAND_P = V(-2, 211)


def stand_legs(stance=34, x=0.0):
    return {s: ("ik", V(x, ANK_H, s * stance), V(1, 0, 0.15 * s), 90) for s in SIDES}


def seated_legs(x=95, stance=42):
    return {s: ("ik", V(x, ANK_H, s * stance), V(1, 0.4, 0.2 * s), 90) for s in SIDES}


def arms_down(b=7):
    return {s: ("a", 0, b, 3, b - 2) for s in SIDES}


def ik_arms(fn, hint):
    """fn(J, side) -> hand target; hint(side) -> elbow hint."""
    return {s: ("ik", (lambda J, s=s: fn(J, s)), hint(s)) for s in SIDES}


def mid_hands(J):
    return (J["ha", 1] + J["ha", -1]) / 2


def bar_at_hands(J, **kw):
    c = mid_hands(J)
    return barbell(V(c[0], c[1], 0), **kw)


def dbs_at_hands(J, axis=V(0, 0, 1)):
    its = []
    for s in SIDES:
        its += dumbbell(J["ha", s], axis)
    return its


# ------------------------------------------------------------------ squat family

def squat_pelvis(d, depth=1.0):
    """Pelvis over the feet for squat depth d: shin leans forward, thigh goes past parallel."""
    sa = math.radians(4 + 34 * d * depth)
    ta = math.radians(6 + 96 * d * depth)
    knee = V(96 * math.sin(sa), ANK_H + 96 * math.cos(sa))
    return V(knee[0] - THIGH * math.sin(ta), knee[1] + THIGH * math.cos(ta) - 3)


def squat_legs(d, stance=46):
    return {s: ("ik", V(0, ANK_H, s * stance), V(1, 0.05, s * (0.25 + 0.35 * d)), 90) for s in SIDES}


@ex("Back Squat", "QUADS", views=("side", "front"))
def back_squat(d, rep):
    P = squat_pelvis(d)
    t = math.degrees(math.asin(max(-1, min(1, (18 - P[0]) / TORSO))))

    def bar(J):
        return J["S"] - J["f"] * 17 + J["u"] * 4
    J = body(P, t, squat_legs(d), ik_arms(lambda J, s: bar(J) + V(0, 0, s * 72), lambda s: V(-0.6, -1, 0.2 * s)),
             head=t * 0.45)
    b = bar(J)
    return J, barbell(V(b[0], b[1], 0), bias=-60)


@ex("Goblet Squat", "QUADS", views=("side", "front"))
def goblet_squat(d, rep):
    P = squat_pelvis(d)
    t = 4 + 24 * d

    def bell(J):
        return J["S"] + J["f"] * 36 - J["u"] * 28
    J = body(P, t, squat_legs(d), ik_arms(lambda J, s: bell(J) + V(0, 10, s * 9), lambda s: V(0.2, -1, 0.5 * s)),
             head=t * 0.4)
    return J, dumbbell(bell(J), V(0, 1, 0), R=16)


@ex("Bodyweight Squat", "QUADS", views=("side", "front"))
def bodyweight_squat(d, rep):
    P = squat_pelvis(d)
    t = 6 + 30 * d
    arms = {s: ("a", 10 + 78 * d, 8, 12 + 76 * d, 6) for s in SIDES}
    return body(P, t, squat_legs(d), arms, head=t * 0.4), []


@ex("Bulgarian Split Squat", "QUADS", views=("side", "front"))
def bulgarian(d, rep):
    P = V(lerp(-8, -24, d), lerp(203, 120, d))
    legs = {1: ("ik", V(58, ANK_H, 22), V(1, 0.1, 0.1), 90),
            -1: ("ik", V(-118, 104, -22), V(0.25, -1, 0), -80)}
    J = body(P, 6 + 10 * d, legs, {s: ("a", 0, 6, 2, 5) for s in SIDES}, head=4)
    return J, bench(-168, -88, 90, z=30) + dbs_at_hands(J, V(1, 0, 0))


@ex("Reverse Lunge", "QUADS")
def reverse_lunge(d, rep):
    s_ = d
    rear = V(-165 * s_, lerp(ANK_H, 32, s_) + 22 * math.sin(math.pi * s_), -22)
    P = V(-6 - 44 * s_, 212 - 96 * s_)
    legs = {1: ("ik", V(0, ANK_H, 22), V(1, 0.05, 0.1), 90),
            -1: ("ik", rear, V(0.3, -1, 0) if s_ > 0.5 else V(1, -0.2, 0), lerp(90, 30, s_))}
    arms = ik_arms(lambda J, s: J["P"] + V(-2, 22, s * 34), lambda s: V(-0.4, 0, s))
    return body(P, 4 + 4 * s_, legs, arms, head=2), []


@ex("Leg Press", "QUADS")
def leg_press(d, rep):
    sled = unit(V(math.cos(math.radians(42)), math.sin(math.radians(42))))
    up = V(-sled[1], sled[0])
    P = V(0, 70)
    L = lerp(184, 96, d)
    legs = {s: ("ik", P + sled * L + V(0, 0, s * 34), V(-0.3, 1, 0.25 * s), -138) for s in SIDES}
    arms = ik_arms(lambda J, s: V(22, 56, s * 64), lambda s: V(0.2, -1, s))
    J = body(P, -48, legs, arms, head=-36)
    a = (J["ank", 1] + J["ank", -1]) / 2
    plat = V(a[0], a[1]) + sled * 26
    z = V(0, 0, 1)
    eq = [box(-70, 380, 0, 10, -60, 60, FRAME_D, layer=-3),
          cap(V(30, 12, -50), V(30, 12, -50) + sled * 380, 7, FRAME, layer=-3),
          cap(V(30, 12, 50), V(30, 12, 50) + sled * 380, 7, FRAME, layer=-3),
          obox(P + J["u"] * 62 - J["f"] * 30, (J["u"], J["f"], z), (72, 7, 34), PAD, r=3, layer=-1),
          obox(V(18, 40), (V(1, -0.15), V(0.15, 1), z), (40, 7, 34), PAD, r=3, layer=-1),
          box(-20, 40, 10, 34, -24, 24, FRAME_D, layer=-2),
          obox(plat, (sled, up, z), (7, 70, 62), FRAME_D, r=3, layer=1, bias=60),
          disc(plat + sled * 30 + up * 20, z, 34, 8, (17, 24, 39), layer=-1)]
    return J, eq


def machine_seat(x0=-34, x1=86, top=96, back_t=-12, P=None, f=None, u=None):
    z = V(0, 0, 1)
    eq = [box(x0, x1, top - 18, top, -32, 32, PAD, layer=-1, r=3), box(10, 46, 0, top - 18, -18, 18, FRAME_D, layer=-2)]
    if P is not None:
        eq.append(obox(P + u * 64 - f * 31, (u, f, z), (62, 6, 30), PAD, r=3, layer=-1))
    return eq


@ex("Leg Extension", "QUADS")
def leg_extension(d, rep):
    sa = lerp(6, 86, d)
    legs = {s: ("a", 88, 4, sa, 4, sa + 90) for s in SIDES}
    arms = ik_arms(lambda J, s: V(14, 96, s * 50), lambda s: V(0, -1, 0.5 * s))
    J = body(V(0, 120), -12, legs, arms, head=-4)
    a = (J["ank", 1] + J["ank", -1]) / 2
    sr = math.radians(sa)
    front = V(math.cos(sr), math.sin(sr))
    roll = V(a[0], a[1]) + front * 17 - dirv(sa) * 4
    k = (J["knee", 1] + J["knee", -1]) / 2
    z = V(0, 0, 1)
    eq = machine_seat(P=J["P"], f=J["f"], u=J["u"]) + [
        disc(roll, z, 10, 50, PAD, bias=30),
        cap(V(k[0], k[1], 62), roll + z * 62, 5, BAR, bias=40),
        disc(V(k[0], k[1], 62), z, 9, 4, FRAME_D, bias=40)]
    return J, eq


@ex("Romanian Deadlift", "HAMSTRINGS")
def rdl(d, rep, dbs=False):
    ta, sa = 4 + 26 * d, -(4 + 6 * d)
    knee = V(-96 * math.sin(math.radians(sa)), ANK_H + 96 * math.cos(math.radians(sa)))
    P = V(knee[0] - THIGH * math.sin(math.radians(ta)), knee[1] + THIGH * math.cos(math.radians(ta)))
    t = 3 + 60 * d
    legs = {s: ("ik", V(0, ANK_H, s * 34), V(1, 0, 0.15 * s), 90) for s in SIDES}

    def hand(J, s):
        Sx, Sy = J["S"][0], J["S"][1]
        x = lerp(J["P"][0] + 32, knee[0] + 16, d)
        dy = math.sqrt(max(134 ** 2 - (Sx - x) ** 2, 0))
        return V(x, Sy - dy, s * (30 if dbs else 52))
    J = body(P, t, legs, ik_arms(hand, lambda s: V(-1, 0, 0.1 * s)), head=t * 0.75)
    return J, (dbs_at_hands(J) if dbs else bar_at_hands(J))


@ex("Dumbbell Romanian Deadlift", "HAMSTRINGS")
def db_rdl(d, rep):
    return rdl(d, rep, dbs=True)


@ex("Lying Leg Curl", "HAMSTRINGS")
def lying_leg_curl(d, rep):
    sa = -95 - 112 * d
    legs = {s: ("a", -90, 3, sa, 3, sa + 90) for s in SIDES}
    arms = ik_arms(lambda J, s: V(152, 88, s * 46), lambda s: V(-0.3, -1, 0.6 * s))
    J = body(V(0, 122), 90, legs, arms, head=78)
    a = (J["ank", 1] + J["ank", -1]) / 2
    sr = math.radians(sa)
    back = -V(math.cos(sr), math.sin(sr))
    roll = V(a[0], a[1]) + back * 17
    k = (J["knee", 1] + J["knee", -1]) / 2
    z = V(0, 0, 1)
    eq = [box(-106, 150, 84, 98, -30, 30, PAD, layer=-1, r=3), box(-60, -30, 0, 84, -16, 16, FRAME_D, layer=-2),
          box(90, 120, 0, 84, -16, 16, FRAME_D, layer=-2),
          disc(roll, z, 10, 50, PAD, bias=30),
          cap(V(k[0], k[1], 62), roll + z * 62, 5, BAR, bias=40),
          disc(V(k[0], k[1], 62), z, 9, 4, FRAME_D, bias=40)]
    return J, eq


@ex("Seated Leg Curl", "HAMSTRINGS")
def seated_leg_curl(d, rep):
    sa = lerp(82, -12, d)
    legs = {s: ("a", 86, 4, sa, 4, sa + 90) for s in SIDES}
    arms = ik_arms(lambda J, s: V(14, 96, s * 50), lambda s: V(0, -1, 0.5 * s))
    J = body(V(0, 120), -12, legs, arms, head=-4)
    a = (J["ank", 1] + J["ank", -1]) / 2
    k = (J["knee", 1] + J["knee", -1]) / 2
    sr = math.radians(sa)
    back = -V(math.cos(sr), math.sin(sr))
    roll = V(a[0], a[1]) + back * 17
    z = V(0, 0, 1)
    thighpad = V(k[0] - 22, k[1] + 30)
    eq = machine_seat(P=J["P"], f=J["f"], u=J["u"]) + [
        disc(roll, z, 10, 50, PAD, bias=30),
        cap(V(k[0], k[1], 62), roll + z * 62, 5, BAR, bias=40),
        disc(thighpad, z, 11, 46, PAD, bias=30),
        disc(V(k[0], k[1], 62), z, 9, 4, FRAME_D, bias=40)]
    return J, eq


def lying_on_back(S, P, head=-90):
    dx, dy = (S - P)[0], (S - P)[1]
    return math.degrees(math.atan2(dx, dy)), head


@ex("Sliding Leg Curl", "HAMSTRINGS")
def sliding_leg_curl(d, rep):
    Sh = V(-160, 28)
    py = 70 + 42 * d
    P = V(Sh[0] + math.sqrt(TORSO ** 2 - (py - 28) ** 2), py)
    t, h = lying_on_back(Sh, P)
    ax = lerp(132, 42, d)
    legs = {s: ("ik", V(ax, 22, s * 24), V(0, 1, 0), 165) for s in SIDES}
    arms = ik_arms(lambda J, s: V(J["S"][0] + 124, 10, s * 52), lambda s: V(0, 1, s))
    J = body(P, t, legs, arms, head=h)
    eq = [disc(V(J["ank", s][0] - 6, 3, J["ank", s][2]), V(0, 1, 0), 15, 2.5, (148, 163, 184)) for s in SIDES]
    return J, eq


# ------------------------------------------------------------------ glutes

def hip_thrust(d, load):
    Sh = V(-112, 104)
    beta = math.radians(-32 + 34 * d)
    P = Sh + V(math.cos(beta), math.sin(beta)) * TORSO
    t, _ = lying_on_back(Sh, P)
    legs = {s: ("ik", V(96, ANK_H, s * 40), V(0.3, 1, 0.1 * s), 90) for s in SIDES}

    def load_at(J):
        return J["P"] + J["f"] * 38 + V(8, 0)
    zs = 62 if load == "bar" else 20
    arms = ik_arms(lambda J, s: load_at(J) + V(0, 4, s * zs), lambda s: V(0, -1, s))
    J = body(P, t, legs, arms, head=t + 32)
    c = load_at(J)
    eq = bench(-236, -118, 92)
    eq += barbell(V(c[0], c[1], 0)) if load == "bar" else dumbbell(V(c[0], c[1], 0), V(0, 0, 1), R=17)
    return J, eq


@ex("Barbell Hip Thrust", "GLUTES")
def bb_hip_thrust(d, rep):
    return hip_thrust(d, "bar")


@ex("Dumbbell Hip Thrust", "GLUTES")
def db_hip_thrust(d, rep):
    return hip_thrust(d, "db")


@ex("Glute Bridge", "GLUTES")
def glute_bridge(d, rep):
    Sh = V(-140, 28)
    beta = math.radians(26 * d)
    P = Sh + V(math.cos(beta), math.sin(beta)) * TORSO
    t, h = lying_on_back(Sh, P)
    legs = {s: ("ik", V(72, ANK_H, s * 30), V(0.3, 1, 0.1 * s), 90) for s in SIDES}
    arms = ik_arms(lambda J, s: V(J["S"][0] + 124, 10, s * 50), lambda s: V(0, 1, s))
    return body(P, t, legs, arms, head=h), []


@ex("Cable Kickback", "GLUTES")
def cable_kickback(d, rep):
    ta, sa = lerp(2, -42, d), lerp(-8, -50, d)
    legs = {-1: ("ik", V(0, ANK_H, -24), V(1, 0, 0), 90), 1: ("a", ta, 3, sa, 3, sa + 100)}
    arms = ik_arms(lambda J, s: V(146, J["S"][1] - 40, s * 30), lambda s: V(-0.2, -1, 0.3 * s))
    J = body(V(-4, 208), 28, legs, arms, head=12)
    a = J["ank", 1]
    eq = column(150, 190, -40, 40) + pulley(V(150, 26, 0)) + [
        cable(a + V(6, 0), V(150, 26, 0)),
        box(140, 152, J["S"][1] - 48, J["S"][1] - 32, -40, 40, BAR, layer=-1)]
    return J, eq


# ------------------------------------------------------------------ chest

def bench_press(d, grip_top, grip_bottom, hint, load):
    P = V(0, 115)
    legs = {s: ("ik", V(88, ANK_H, s * 48), V(1, 1, 0.1 * s), 90) for s in SIDES}

    def hand(J, s):
        Sh = J["S"]
        x = lerp(Sh[0] + 10, Sh[0] + 32, d)
        y = lerp(Sh[1] + 128, Sh[1] + 34, d)
        return V(x, y, s * lerp(grip_top, grip_bottom, d))
    J = body(P, -90, legs, ik_arms(hand, hint), head=-90)
    eq = bench(-196, 32, 92)
    if load == "bar":
        eq += bar_at_hands(J)
        eq += [cap(V(-170, 0, z), V(-170, 250, z), 5, FRAME, layer=-2) for z in (-122, 122)]
    else:
        eq += dbs_at_hands(J)
    return J, eq


@ex("Barbell Bench Press", "CHEST")
def bb_bench(d, rep):
    return bench_press(d, 62, 64, lambda s: V(-0.25, -1, 0.9 * s), "bar")


@ex("Close-Grip Bench Press", "TRICEPS")
def cg_bench(d, rep):
    return bench_press(d, 30, 32, lambda s: V(0.6, -1, 0.25 * s), "bar")


@ex("Dumbbell Bench Press", "CHEST")
def db_bench(d, rep):
    return bench_press(d, 44, 66, lambda s: V(-0.2, -1, 0.9 * s), "db")


@ex("Dumbbell Fly", "CHEST")
def db_fly(d, rep):
    P = V(0, 115)
    legs = {s: ("ik", V(88, ANK_H, s * 48), V(1, 1, 0.1 * s), 90) for s in SIDES}

    def hand(J, s):
        Sh = J["S"]
        return V(Sh[0] + lerp(6, 12, d), Sh[1] + lerp(128, 8, d), s * lerp(26, 146, d))
    J = body(P, -90, legs, ik_arms(hand, lambda s: V(-0.2, -1, 0.3 * s)), head=-90)
    return J, bench(-196, 32, 92) + dbs_at_hands(J, V(1, 0, 0))


@ex("Incline Dumbbell Press", "CHEST")
def incline_db(d, rep):
    P = V(0, 108)
    t = -52
    legs = {s: ("ik", V(100, ANK_H, s * 44), V(1, 0.5, 0.15 * s), 90) for s in SIDES}

    def hand(J, s):
        return J["S"] + J["f"] * lerp(128, 30, d) - J["u"] * lerp(4, 16, d) + V(0, 0, s * (lerp(40, 70, d) - 38))
    J = body(P, t, legs, ik_arms(hand, lambda s: V(-0.6, -0.8, s)), head=-44)
    z = V(0, 0, 1)
    eq = [box(-34, 56, 70, 86, -30, 30, PAD, layer=-1, r=3), box(0, 30, 0, 70, -16, 16, FRAME_D, layer=-2),
          obox(P + J["u"] * 74 - J["f"] * 30, (J["u"], J["f"], z), (80, 6, 30), PAD, r=3, layer=-1),
          cap(V(-60, 0), V(-30, 70), 6, FRAME_D, layer=-2)]
    return J, eq + dbs_at_hands(J)


@ex("Machine Chest Press", "CHEST")
def machine_chest(d, rep):
    P = V(0, 112)

    def hand(J, s):
        Sh = J["S"]
        return V(Sh[0] + lerp(34, 126, d), Sh[1] - lerp(10, 6, d), s * lerp(64, 52, d))
    J = body(P, -8, seated_legs(), ik_arms(hand, lambda s: V(-0.6, -0.5, 0.8 * s)), head=-4)
    Sh = J["S"]
    eq = machine_seat(x0=-40, x1=54, top=92, P=J["P"], f=J["f"], u=J["u"])
    eq += [box(-96, -70, 0, 340, -40, 40, FRAME, layer=-3)]
    for s in SIDES:
        h = J["ha", s]
        piv = V(Sh[0] + 6, Sh[1] + 150, s * 74)
        eq += [cap(h + V(0, -14, 0), h + V(0, 14, 0), 4.5, (30, 30, 30), bias=1.5),
               cap(h + V(0, 12, s * 6), piv, 6, BAR, bias=1.0), cap(piv, V(-80, piv[1] + 10, s * 74), 6, FRAME_D, layer=-1)]
    return J, eq


@ex("Cable Fly", "CHEST", views=("side", "front"))
def cable_fly(d, rep):
    def hand(J, s):
        Sh = J["S"]
        return V(Sh[0] + lerp(26, 108, d), Sh[1] + lerp(8, -26, d), s * lerp(150, 10, d))
    J = body(STAND_P, 12, stand_legs(40), ik_arms(hand, lambda s: V(-0.6, 0.2, 0.5 * s)), head=6)
    eq = []
    for s in SIDES:
        pul = V(-10, 330, s * 224)
        eq += [box(-30, 10, 0, 440, s * 214 - 16 + (0 if s > 0 else 0), s * 214 + 16, FRAME, layer=-2)]
        eq += [disc(pul, V(1, 0, 0), 9, 4, BAR, layer=-1), cable(J["ha", s], pul),
               cap(J["ha", s] + V(0, -12, 0), J["ha", s] + V(0, 12, 0), 4, (30, 30, 30), bias=2.2)]
    return J, eq


def push_up(d, hands_z, hint, phi_top=20.0, phi_bot=5.0):
    phi = math.radians(lerp(phi_top, phi_bot, d))
    a = V(0, 32)
    line = V(math.cos(phi), math.sin(phi))
    P = a + line * 196
    t = 90 - math.degrees(phi)
    la = math.degrees(phi) - 90
    legs = {s: ("a", la, 3, la, 3, 15) for s in SIDES}
    S_top = a + V(math.cos(math.radians(phi_top)), math.sin(math.radians(phi_top))) * 314
    J = body(P, t, legs, ik_arms(lambda J, s: V(S_top[0] + 4, 10, s * hands_z), hint), head=t - 12)
    return shift(J, V(-150, 0)), []


@ex("Push-Up", "CHEST")
def pushup(d, rep):
    return push_up(d, 54, lambda s: V(-1, 0.3, 0.6 * s))


@ex("Diamond Push-Up", "TRICEPS")
def diamond(d, rep):
    return push_up(d, 10, lambda s: V(-1, 0.2, 0.15 * s))


@ex("Pike Push-Up", "SHOULDERS")
def pike(d, rep):
    P = V(lerp(0, 40, d), lerp(175, 168, d))
    t = lerp(115, 150, d)
    legs = {s: ("ik", V(-80, 32, s * 28), V(0.6, -1, 0), 15) for s in SIDES}
    J = body(P, t, legs, ik_arms(lambda J, s: V(142, 10, s * 50), lambda s: V(-0.4, 0.6, 0.6 * s)), head=t + 10)
    return shift(J, V(-30, 0)), []


# ------------------------------------------------------------------ back

@ex("Barbell Row", "BACK", views=("side", "front"))
def bb_row(d, rep):
    sa, ta = math.radians(-14), math.radians(32)
    P = V(96 * math.sin(-sa) - THIGH * math.sin(ta), ANK_H + 96 * math.cos(sa) + THIGH * math.cos(ta))
    t = 58

    def hand(J, s):
        bottom = J["S"] + V(0, -130)
        top = J["P"] + J["u"] * 42 + J["f"] * 40
        return lerp(bottom, top, d) + V(0, 0, s * 56)
    J = body(P, t, stand_legs(34), ik_arms(hand, lambda s: V(-0.6, 1, 0.25 * s)), head=40)
    return J, bar_at_hands(J, bias=40)


@ex("Lat Pulldown", "BACK", views=("side", "front"))
def lat_pulldown(d, rep):
    P = V(0, 113)
    legs = {s: ("a", 92, 6, 2, 4, 90) for s in SIDES}

    def hand(J, s):
        Sh = J["S"]
        return V(Sh[0] + lerp(10, 30, d), Sh[1] + lerp(118, 12, d), s * lerp(96, 82, d))
    J = body(P, lerp(-8, -16, d), legs, ik_arms(hand, lambda s: V(-0.3, -1, 0.8 * s)), head=lerp(-6, -14, d))
    c = mid_hands(J) + V(0, 6, 0)
    k = (J["knee", 1] + J["knee", -1]) / 2
    top = V(J["S"][0] + 18, 470, 0)
    z = V(0, 0, 1)
    eq = [box(-34, 64, 72, 90, -30, 30, PAD, layer=-1, r=3), box(4, 34, 0, 72, -16, 16, FRAME_D, layer=-2),
          box(-110, -84, 0, 480, -36, 36, FRAME, layer=-3), cap(V(-97, 478), top, 6, FRAME, layer=-3),
          disc(V(k[0] - 8, k[1] + 26), z, 11, 44, PAD, bias=60),
          cable(c, top),
          cap(c + z * -96, c + z * 96, 3.6, BAR, bias=3)]
    for s in SIDES:
        eq.append(cap(c + z * s * 96, c + z * s * 132 + V(0, -14), 3.6, BAR, bias=3))
    return J, eq


@ex("Seated Cable Row", "BACK")
def seated_row(d, rep):
    P = V(0, 66)
    legs = {s: ("ik", V(178, 66, s * 30), V(0, 1, 0), 165) for s in SIDES}
    t = lerp(22, -6, d)

    def hand(J, s):
        start = J["S"] + V(128, -26)
        end = J["P"] + J["u"] * 56 + J["f"] * 42
        return lerp(start, end, d) + V(0, 0, s * 12)
    J = body(P, t, legs, ik_arms(hand, lambda s: V(-1, -0.4, 0.4 * s)), head=t * 0.6)
    c = mid_hands(J)
    eq = [box(-84, 70, 26, 44, -30, 30, PAD, layer=-1, r=3), box(-84, 300, 0, 26, -34, 34, FRAME_D, layer=-3),
          box(206, 216, 30, 120, -44, 44, FRAME, layer=-1), box(300, 334, 0, 220, -30, 30, FRAME, layer=-3),
          disc(V(300, 66), V(0, 0, 1), 9, 4, BAR, layer=-1),
          cable(c + V(12, 0), V(300, 66, 0)),
          cap(c + V(12, 0, 0), J["ha", 1], 3.5, (30, 30, 30), bias=3),
          cap(c + V(12, 0, 0), J["ha", -1], 3.5, (30, 30, 30), bias=3)]
    return J, eq


@ex("One-Arm Dumbbell Row", "BACK")
def one_arm_row(d, rep):
    P = V(0, 205)
    legs = {-1: ("a", 0, -1, -90, 0, -100), 1: ("ik", V(40, ANK_H, 46), V(1, 0, 0.2), 90)}

    def r_hand(J):
        bottom = J["S"] + V(2, -130, 6)
        top = V(40, 196, 46)
        return lerp(bottom, top, d)
    arms = {-1: ("ik", lambda J: J["S"] + V(4, -126, -44), V(-1, 0, 0)),
            1: ("ik", r_hand, V(-0.5, 1, 0.2))}
    J = body(P, 80, legs, arms, head=70)
    return J, bench(-130, 150, 92, z=40) + dumbbell(J["ha", 1], V(1, 0, 0))


def hang(d, grip, t0, t1, hint, legs_up=0.0):
    hands = 440
    Sh = V(lerp(-6, -10, d), lerp(308, 412, d))
    t = lerp(t0, t1, d)
    tr = math.radians(t)
    P = Sh - V(math.sin(tr), math.cos(tr)) * TORSO
    legs = {s: ("a", 12, 3, -40, 2, 30) for s in SIDES}
    J = body(P, t, legs, {s: ("ik", V(0, hands, s * grip), hint(s)) for s in SIDES}, head=-4)
    return J, pullbar(hands + 6)


def pullbar(y):
    return [cap(V(0, y, -170), V(0, y, 170), 4.5, BAR, bias=-3)] + \
           [cap(V(0, y, z), V(0, y + 40, z), 5, FRAME, layer=-1) for z in (-170, 170)]


@ex("Pull-Up", "BACK", views=("side", "front"), floor=False)
def pullup(d, rep):
    return hang(d, 84, -10, -16, lambda s: V(0, -1, 1.0 * s))


@ex("Chin-Up", "BACK", views=("side", "front"), floor=False)
def chinup(d, rep):
    return hang(d, 44, -4, -8, lambda s: V(0.6, -1, 0.3 * s))


@ex("Inverted Row", "BACK")
def inverted_row(d, rep):
    phi = math.radians(lerp(20, 43, d))
    ank = V(172, 22)
    line = V(-math.cos(phi), math.sin(phi))
    P = ank + line * 196
    t = math.degrees(math.atan2(line[0], line[1]))
    la = 90 - math.degrees(phi)
    legs = {s: ("a", la, 2, la, 2, 172) for s in SIDES}
    J = body(P, t, legs, {s: ("ik", V(-92, 272, s * 64), V(0.3, -1, 0.3 * s)) for s in SIDES}, head=t + 6)
    eq = [cap(V(-92, 280, -170), V(-92, 280, 170), 4.5, BAR, bias=-3)]
    eq += [cap(V(-92, 0, z), V(-92, 330, z), 6, FRAME, layer=-1) for z in (-170, 170)]
    return J, eq


# ------------------------------------------------------------------ shoulders

@ex("Overhead Press", "SHOULDERS", views=("side", "front"))
def ohp(d, rep):
    def hand(J, s):
        Sh = J["S"]
        return V(Sh[0] + lerp(22, -3, d) + 8 * math.sin(math.pi * d), Sh[1] + lerp(2, 134, d), s * 54)

    def hint(s):
        return V(1, -0.8, 0.4 * s)
    J = body(STAND_P, -2 - 3 * d, stand_legs(36), ik_arms(hand, hint), head=-2 - 6 * math.sin(math.pi * d))
    return J, bar_at_hands(J)


@ex("Seated Dumbbell Shoulder Press", "SHOULDERS", views=("side", "front"))
def seated_db_press(d, rep):
    P = V(0, 118)

    def hand(J, s):
        Sh = J["S"]
        return V(Sh[0] + lerp(6, 2, d), Sh[1] + lerp(16, 132, d), s * lerp(80, 44, d))
    J = body(P, -6, seated_legs(), ik_arms(hand, lambda s: V(0, -1, 1.2 * s)), head=-4)
    z = V(0, 0, 1)
    eq = [box(-40, 50, 78, 96, -30, 30, PAD, layer=-1, r=3), box(-6, 24, 0, 78, -16, 16, FRAME_D, layer=-2),
          obox(J["P"] + J["u"] * 70 - J["f"] * 31, (J["u"], J["f"], z), (74, 6, 30), PAD, r=3, layer=-1)]
    return J, eq + dbs_at_hands(J)


@ex("Dumbbell Lateral Raise", "SHOULDERS", views=("front", "side"))
def lateral_raise(d, rep):
    arms = {s: ("a", 6, 10 + 78 * d, 12, 8 + 72 * d) for s in SIDES}
    J = body(STAND_P, 6, stand_legs(34), arms, head=2)
    return J, dbs_at_hands(J, V(1, 0, 0))


@ex("Cable Lateral Raise", "SHOULDERS", views=("front", "side"))
def cable_lateral(d, rep):
    arms = {1: ("a", 10, lerp(-14, 80, d), 12, lerp(-18, 72, d)),
            -1: ("ik", lambda J: V(J["S"][0] + 6, J["S"][1] - 70, -140), V(0, -1, -1))}
    J = body(STAND_P, 4, stand_legs(34), arms, head=2)
    pul = V(6, 40, -154)
    eq = [box(-20, 30, 0, 440, -190, -158, FRAME, layer=-2), disc(pul, V(1, 0, 0), 9, 4, BAR, layer=-1),
          cable(J["ha", 1], pul),
          cap(J["ha", 1] + V(0, -12, 0), J["ha", 1] + V(0, 12, 0), 4, (30, 30, 30), bias=2.2)]
    return J, eq


@ex("Face Pull", "SHOULDERS", views=("side", "front"))
def face_pull(d, rep):
    def hand(J, s):
        Sh = J["S"]
        return V(Sh[0] + lerp(126, 22, d), Sh[1] + lerp(16, 38, d), s * lerp(12, 74, d))
    J = body(STAND_P, -4, stand_legs(38), ik_arms(hand, lambda s: V(-0.6, 0.5, 1.0 * s)), head=-2)
    c = mid_hands(J) + V(lerp(16, 40, d), 0)
    pul = V(240, J["S"][1] + 30, 0)
    eq = column(240, 280, -40, 40, views=("side",)) + pulley(pul, views=("side",)) + [
        cable(c, pul), cap(c, J["ha", 1], 3.8, (40, 40, 40), bias=3), cap(c, J["ha", -1], 3.8, (40, 40, 40), bias=3)]
    return J, eq


# ------------------------------------------------------------------ arms

def curl_arms(d, b=6):
    return {s: ("a", 10 * d, b, 4 + 136 * d, b - 2) for s in SIDES}


@ex("Barbell Curl", "BICEPS", views=("side", "front"))
def bb_curl(d, rep):
    J = body(STAND_P, 0, stand_legs(34), curl_arms(d), head=0)
    return J, bar_at_hands(J, half=150, R=30, inner=100)


@ex("Dumbbell Curl", "BICEPS", views=("side", "front"))
def db_curl(d, rep):
    J = body(STAND_P, 0, stand_legs(34), curl_arms(d, 9), head=0)
    return J, dbs_at_hands(J)


@ex("Hammer Curl", "BICEPS", views=("side", "front"))
def hammer_curl(d, rep):
    J = body(STAND_P, 0, stand_legs(34), curl_arms(d, 8), head=0)
    a = math.radians(4 + 136 * d)
    return J, dbs_at_hands(J, V(math.cos(a), math.sin(a)))


@ex("Cable Curl", "BICEPS")
def cable_curl(d, rep):
    J = body(STAND_P, 2, stand_legs(34), curl_arms(d), head=0)
    c = mid_hands(J)
    z = V(0, 0, 1)
    eq = column(200, 240, -40, 40) + pulley(V(200, 30, 0)) + [
        cable(c, V(200, 30, 0)), cap(c - z * 44, c + z * 44, 3.6, BAR, bias=3)]
    return J, eq


@ex("Cable Pushdown", "TRICEPS", views=("side", "front"))
def pushdown(d, rep):
    arms = {s: ("a", 4, 4, lerp(118, 4, d), 2) for s in SIDES}
    J = body(STAND_P, 8, stand_legs(34), arms, head=4)
    c = mid_hands(J)
    z = V(0, 0, 1)
    pul = V(150, 420, 0)
    eq = column(170, 210, -40, 40, views=("side",)) + pulley(pul, views=("side",)) + [
        cable(c, pul), cap(c - z * 30, c + z * 30, 3.6, BAR, bias=3)]
    return J, eq


@ex("Overhead Dumbbell Extension", "TRICEPS", views=("side", "front"))
def oh_extension(d, rep):
    fa = 182 + 148 * d
    arms = {s: ("a", 176, -5, fa, -14) for s in SIDES}
    J = body(STAND_P, 0, stand_legs(34), arms, head=4)
    c = mid_hands(J)
    return J, dumbbell(c + dirv(fa) * 6, dirv(fa), R=16)


@ex("Dips", "TRICEPS", views=("side", "front"))
def dips(d, rep):
    Sh = V(lerp(2, -10, d), lerp(398, 318, d))
    t = lerp(4, 18, d)
    tr = math.radians(t)
    P = Sh - V(math.sin(tr), math.cos(tr)) * TORSO
    legs = {s: ("a", 10, 2, -70, 2, 20) for s in SIDES}
    J = body(P, t, legs, {s: ("ik", V(6, 266, s * 56), V(-1, 0, 0.2 * s)) for s in SIDES}, head=t * 0.5)
    eq = []
    for z in (-56, 56):
        eq += [cap(V(-70, 258, z), V(120, 258, z), 6, BAR), cap(V(-60, 0, z), V(-60, 258, z), 6, FRAME, layer=-1),
               cap(V(110, 0, z), V(110, 258, z), 6, FRAME, layer=-1)]
    return J, eq


# ------------------------------------------------------------------ core

@ex("Cable Crunch", "CORE")
def cable_crunch(d, rep):
    t = lerp(18, 80, d)
    legs = {s: ("a", 2, 2, -90, 1, -95) for s in SIDES}

    def hand(J, s):
        return J["Hc"] + J["fh"] * 16 + V(0, 0, s * 22) - J["hd"] * 4
    J = body(V(0, 0), t, legs, ik_arms(hand, lambda s: V(0.2, -1, 0.4 * s)), head=t + 10)
    k = (J["knee", 1] + J["knee", -1]) / 2
    J = shift(J, V(-k[0], 14 - k[1]))
    c = (J["ha", 1] + J["ha", -1]) / 2
    pul = V(160, 440, 0)
    eq = column(160, 200, -40, 40) + pulley(pul) + [cable(c, pul),
                                                     cap(c + V(6, 6), J["ha", 1], 3.6, (40, 40, 40), bias=3),
                                                     cap(c + V(6, 6), J["ha", -1], 3.6, (40, 40, 40), bias=3),
                                                     box(-130, 30, 0, 6, -44, 44, PAD, layer=-1)]
    return J, eq


@ex("Hanging Leg Raise", "CORE", floor=False)
def hanging_leg_raise(d, rep):
    hands = 440
    Sh = V(-4, 308)
    t = lerp(-4, -16, d)
    tr = math.radians(t)
    P = Sh - V(math.sin(tr), math.cos(tr)) * TORSO
    legs = {s: ("a", 4 + 96 * d, 3, 2 + 98 * d, 3, 2 + 98 * d + 60) for s in SIDES}
    J = body(P, t, legs, {s: ("ik", V(0, hands, s * 70), V(0, -1, 0.6 * s)) for s in SIDES}, head=-4)
    return J, pullbar(hands + 6)


@ex("Ab Wheel Rollout", "CORE")
def ab_wheel(d, rep):
    knee = V(0, 14)
    ta = lerp(20, -68, d)
    P = knee - dirv(ta) * THIGH
    t = lerp(64, 72, d)
    legs = {s: ("a", ta, 2, -90, 1, -95) for s in SIDES}

    def wheel(J):
        Sh = J["S"]
        return V(Sh[0] + math.sqrt(max(134 ** 2 - (Sh[1] - 22) ** 2, 0)), 22)
    J = body(V(P[0], P[1]), t, legs, ik_arms(lambda J, s: wheel(J) + V(0, 0, s * 26), lambda s: V(-1, 1, 0.1 * s)),
             head=t)
    w = wheel(J)
    z = V(0, 0, 1)
    return J, [disc(w, z, 22, 9, (17, 24, 39)), disc(w, z, 9, 10, BAR, bias=0.1),
               cap(w - z * 34, w + z * 34, 3.5, BAR, bias=2.5)]


@ex("Dead Bug", "CORE", reps=2)
def dead_bug(d, rep):
    Sh = V(-130, 28)
    P = V(-12, 28)
    t, h = lying_on_back(Sh, P)
    arm_side, leg_side = (1, -1) if rep == 0 else (-1, 1)
    arms, legs = {}, {}
    for s in SIDES:
        a_ext = s == arm_side
        ua = lerp(180, 262, d) if a_ext else 180
        arms[s] = ("a", ua, 8, ua, 6)
        l_ext = s == leg_side
        ta = lerp(180, 106, d) if l_ext else 180
        sa = lerp(90, 100, d) if l_ext else 90
        legs[s] = ("a", ta, 3, sa, 2, sa + 75)
    return body(P, t, legs, arms, head=h), []
