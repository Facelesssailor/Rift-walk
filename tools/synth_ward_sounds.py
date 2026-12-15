"""
Synthesises the Ward Pylon's sounds (2.153) into assets/riftwalk/sounds/ as mono 44.1 kHz Ogg Vorbis.

  python3 synth_ward_sounds.py OUT_DIR

  ward_hum     4 s seamless loop: a quiet, steady insulator hum with a faint beat (two a loop) and a breath of corona.
  ward_wake    1.2 s: one low horn note with a soft attack, as a pylon wakes.
  ward_link    2.5 s: the arm's clack into its clip at 0.10 s, a short servo (0.25-1.05), a glassy bowed note rising
               from 0.95 to a clean "tink" at 2.20 s.
  ward_ready   1.6 s: a soft rising sweep (0-0.7), then two chime notes at 0.75 and 1.05 s.
  ward_layer   1.5 s: one steady tone that fades in over half a second and settles (the game plays it at four pitches
               to build a chord).
  ward_warn    3.0 s: three horn blasts at 0.05, 1.00 and 1.95 s, each a step higher.
  ward_hit     0.8 s: a muffled thump and a wiry ring that chirps downward as it runs away.
  ward_arc     0.6 s: a zip rising in pitch for half a second, cut off with a snap at 0.50 s.
  ward_trip    1.3 s: the clip letting go (a tick at 0.02), the crown's falling whine (0-0.6), the arm's HARD CLACK on
               its stop at 0.40 s (clip "trip" frame 8), the lines' whip-snap at 0.80 s (frame 16, where 'whip' ends).
  ward_unlink  2.5 s: the glassy note falling (0-1.2), a servo (1.0-2.0), a soft clack at 2.30 s.
  ward_burn    2.0 s: a crack at 0, a hollow pop at 0.10 s (the relief flap), a clang at 0.20 s (the crown seating: clip
               "burn" frame 4), ringing out.
  ward_buzzer  1.0 s: one low buzz (lock-out).
Fixed seeds: rerunning gives the same files.
"""
import sys
import numpy as np
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from synth_destab_sounds import SR, t_axis, bp, lp, hp, periodic_noise, norm, fade, write
from synth_loom_sounds import click


def seg(t, a, b, edge=0.01):
    """1 between a and b seconds, with soft edges."""
    return np.clip((t - a) / edge, 0, 1) * np.clip((b - t) / edge, 0, 1)


def noise(n, seed):
    return np.random.default_rng(seed).normal(size=n)


def after(t, a):
    return (t - a).clip(0)


def glide(t, a, b, f0, f1, curve=1.0):
    """Phase of a tone gliding from f0 at a seconds to f1 at b seconds (held outside)."""
    k = np.clip((t - a) / (b - a), 0, 1) ** curve
    return 2 * np.pi * np.cumsum(f0 * (f1 / f0) ** k) / SR


def hum():
    # every partial makes a whole number of cycles in 4 s, so the loop has no seam; 100 against 100.5 is the beat
    t = t_axis(4.0); n = len(t)
    x = 0.55 * np.sin(2 * np.pi * 100.0 * t) + 0.3 * np.sin(2 * np.pi * 100.5 * t) + 0.22 * np.sin(2 * np.pi * 200.25 * t) \
        + 0.1 * np.sin(2 * np.pi * 300.0 * t) + 0.05 * np.sin(2 * np.pi * 400.5 * t)
    corona = periodic_noise(n, 601, 2500, 6000) * (0.5 + 0.5 * np.abs(np.sin(2 * np.pi * 50.0 * t)))
    return norm(norm(x) * 0.75 + norm(corona) * 0.07, 0.5)


def horn_tone(t, f, a, b, attack=0.03, seed=0):
    """A brassy horn note from a to b seconds: saturated harmonics, the top opening with the attack."""
    d = after(t, a)
    env = np.clip(d / attack, 0, 1) * np.clip((b - t) / 0.08, 0, 1)
    ph = 2 * np.pi * f * d + 0.012 * np.sin(2 * np.pi * 5.5 * d)
    raw = np.sin(ph) + 0.55 * np.sin(2 * ph) + 0.4 * np.sin(3 * ph) + 0.25 * np.sin(4 * ph) + 0.15 * np.sin(5 * ph) + 0.08 * np.sin(6 * ph)
    return np.tanh(1.8 * raw * env) * env


def wake():
    t = t_axis(1.2)
    x = horn_tone(t, 146.83, 0.02, 1.12, attack=0.16)
    return norm(fade(lp(x, 1500), 0.02, 0.12), 0.75)


def servo(t, a, b, f, seed):
    """A smooth motor run from a to b seconds, winding up and coming to a soft stop."""
    n = len(t)
    up = np.clip((t - a) / 0.12, 0, 1) * np.clip((b - t) / 0.2, 0, 1)
    ph = 2 * np.pi * np.cumsum(f * (0.55 + 0.45 * up)) / SR
    tone = np.sin(ph) + 0.4 * np.sin(2 * ph) + 0.25 * np.sin(3.02 * ph) + 0.12 * np.sin(7 * ph)
    return (lp(tone, 1800) * 0.7 + bp(noise(n, seed), 900, 3200) * 0.18) * up


def glass(t, a, b, f0, f1):
    """A glassy bowed note gliding from f0 to f1 between a and b seconds."""
    ph = glide(t, a, b, f0, f1, 1.2)
    env = np.clip((t - a) / 0.25, 0, 1) * np.clip((b - t) / 0.12, 0, 1)
    x = np.sin(ph) + 0.32 * np.sin(2.0 * ph) + 0.16 * np.sin(3.0 * ph + 0.4) + 0.07 * np.sin(4.02 * ph)
    return x * env * (0.88 + 0.12 * np.sin(2 * np.pi * 6.0 * t))


def tink(t, a, f=2637.0):
    d = after(t, a)
    return np.where(t > a, (np.sin(2 * np.pi * f * d) + 0.45 * np.sin(2 * np.pi * 2.76 * f * d) * np.exp(-d * 30) + 0.25 * np.sin(2 * np.pi * 0.5 * f * d)) * np.exp(-d * 14), 0.0)


def link():
    t = t_axis(2.5); n = len(t)
    clack = click(n, 0.10, 150, 14, 611) * 2.0 + click(n, 0.10, 1900, 60, 612) * 0.6
    x = norm(clack) * 0.9 + norm(servo(t, 0.25, 1.05, 180, 613)) * 0.3 + norm(glass(t, 0.95, 2.2, 520.0, 1046.5)) * 0.55 + norm(tink(t, 2.2)) * 0.8
    return norm(fade(x, 0.01, 0.08))


def unlink():
    t = t_axis(2.5); n = len(t)
    clack = lp(click(n, 2.30, 130, 18, 621) * 1.6 + click(n, 2.30, 900, 70, 622) * 0.3, 1400)        # soft: not the trip's
    x = norm(glass(t, 0.0, 1.2, 1046.5, 520.0)) * 0.6 + norm(servo(t, 1.0, 2.0, 170, 623)) * 0.3 + norm(clack) * 0.4
    return norm(fade(x, 0.02, 0.1), 0.8)


def chime_note(t, a, f, decay=4.0):
    d = after(t, a)
    return np.where(t > a, (np.sin(2 * np.pi * f * d) + 0.4 * np.sin(2 * np.pi * 2 * f * d) + 0.2 * np.sin(2 * np.pi * 3.01 * f * d)) * np.exp(-d * decay), 0.0)


def ready():
    t = t_axis(1.6); n = len(t)
    ph = glide(t, 0.0, 0.7, 300.0, 1800.0)
    sweep_ = bp(noise(n, 631), 250, 5000) * (0.5 + 0.5 * np.sin(ph)) * np.sin(np.pi * np.clip(t / 0.72, 0, 1)) ** 2
    x = norm(lp(sweep_, 3500)) * 0.3 + chime_note(t, 0.75, 659.26) * 0.6 + chime_note(t, 1.05, 987.77) * 0.6
    return norm(fade(x, 0.02, 0.15), 0.75)


def layer():
    t = t_axis(1.5)
    f = 220.0
    x = np.sin(2 * np.pi * f * t) + 0.3 * np.sin(2 * np.pi * 2 * f * t) + 0.14 * np.sin(2 * np.pi * 3 * f * t) + 0.06 * np.sin(2 * np.pi * 4 * f * t)
    env = (1 - np.exp(-t * 6.0)) * (1.0 + 0.18 * np.exp(-((t - 0.55) / 0.18) ** 2))        # comes up, a little over, settles
    return norm(fade(x * env, 0.03, 0.35), 0.65)


def warn():
    t = t_axis(3.0)
    x = horn_tone(t, 311.13, 0.05, 0.8) + horn_tone(t, 369.99, 1.0, 1.75) + horn_tone(t, 440.0, 1.95, 2.85)
    return norm(fade(lp(x, 2600), 0.01, 0.1), 0.85)


def hit():
    t = t_axis(0.8); n = len(t)
    thump = lp(click(n, 0.01, 62, 11, 641) * 2.4 + click(n, 0.01, 140, 22, 642), 420)
    d = after(t, 0.02)
    wire = sum(w * np.sin(2 * np.pi * (fr * d + ch * np.exp(-d * 9.0))) * np.exp(-d * k)                 # each partial chirps down as it runs off
               for fr, w, k, ch in ((1380, 1.0, 3.6, 26.0), (2140, 0.6, 4.6, 40.0), (3290, 0.4, 6.0, 60.0), (4610, 0.2, 9.0, 90.0)))
    wire = np.where(t > 0.02, wire, 0.0) * (0.8 + 0.2 * np.sin(2 * np.pi * 23 * t))
    return norm(fade(norm(thump) * 0.9 + norm(wire) * 0.7, 0.003, 0.15), 0.85)


def arc():
    t = t_axis(0.6); n = len(t)
    ph = glide(t, 0.0, 0.5, 380.0, 3600.0, 1.4)
    buzz = np.sign(np.sin(ph)) * (0.6 + 0.4 * np.sign(np.sin(2 * np.pi * 100 * t)))
    zip_ = (lp(buzz, 6000) * 0.6 + bp(noise(n, 651), 1500, 8000) * 0.5) * seg(t, 0.0, 0.5, 0.004) * (0.25 + 0.75 * (t / 0.5).clip(0, 1) ** 1.5)
    snap = hp(noise(n, 652), 2500) * np.where(t > 0.5, np.exp(-(t - 0.5) * 90), 0.0) * 2.2 + click(n, 0.5, 2400, 90, 653) * 0.8
    return norm(fade(norm(zip_) * 0.6 + norm(snap) * 0.9, 0.004, 0.03), 0.8)


def whip_snap(n, t, a, seed):
    """A lash: a short rising swish into a crack at a seconds."""
    swish = bp(noise(n, seed), 1800, 9000) * np.clip((t - (a - 0.14)) / 0.14, 0, 1) ** 3 * (t < a)
    crack = hp(noise(n, seed + 1), 3000) * np.where(t >= a, np.exp(-(t - a) * 70), 0.0) * 3.0
    return swish * 0.6 + crack + click(n, a, 3100, 110, seed + 2) * 0.7


def trip():
    t = t_axis(1.3); n = len(t)
    tick = norm(click(n, 0.02, 2600, 140, 661), 0.22)
    ph = glide(t, 0.0, 0.6, 920.0, 110.0, 0.8)
    whine = (np.sin(ph) + 0.4 * np.sin(2 * ph) + 0.2 * np.sin(3.01 * ph)) * seg(t, 0.0, 0.62, 0.03) * (1.0 - 0.6 * (t / 0.62).clip(0, 1))
    clack = click(n, 0.40, 125, 12, 662) * 2.6 + click(n, 0.40, 410, 26, 663) * 1.2 + click(n, 0.40, 2050, 55, 664) * 0.8
    x = tick + norm(whine) * 0.4 + norm(clack) * 1.0 + norm(whip_snap(n, t, 0.80, 665)) * 0.75
    return norm(fade(x, 0.004, 0.2))


def burn():
    t = t_axis(2.0); n = len(t)
    crack = hp(noise(n, 671), 1200) * np.exp(-t * 28) * 2.6 + lp(noise(n, 672), 300) * np.exp(-t * 9) * 1.4
    d = after(t, 0.10)
    pop = np.where(t > 0.10, (bp(noise(n, 673), 140, 420) * 1.5 + np.sin(2 * np.pi * (210 * d - 160 * d ** 2).clip(0))) * np.exp(-d * 17), 0.0)
    d = after(t, 0.20)
    clang = np.where(t > 0.20, sum(w * np.sin(2 * np.pi * fr * d) * np.exp(-d * k) for fr, w, k in
                                   ((92, 1.0, 5.0), (318, 0.9, 2.4), (847, 0.6, 3.0), (1373, 0.4, 3.8), (2190, 0.25, 5.0), (3320, 0.12, 7.0))), 0.0)
    clang = clang + click(n, 0.20, 85, 7, 674) * 1.5
    return norm(fade(norm(crack) * 0.8 + norm(pop) * 0.7 + norm(clang) * 0.85, 0.002, 0.5))


def buzzer():
    t = t_axis(1.0)
    x = np.sign(np.sin(2 * np.pi * 92 * t)) * (0.7 + 0.3 * np.sign(np.sin(2 * np.pi * 46 * t)))
    return norm(fade(lp(x, 1400) * seg(t, 0.02, 0.85), 0.01, 0.05), 0.7)


SOUNDS = {'ward_hum': hum, 'ward_wake': wake, 'ward_link': link, 'ward_ready': ready, 'ward_layer': layer, 'ward_warn': warn,
          'ward_hit': hit, 'ward_arc': arc, 'ward_trip': trip, 'ward_unlink': unlink, 'ward_burn': burn, 'ward_buzzer': buzzer}

if __name__ == '__main__':
    out = sys.argv[1]
    for k, fn in SOUNDS.items():
        v = fn()
        write(out, k, v)
        print(k, round(len(v) / SR, 2), 's', 'peak', round(float(np.abs(v).max()), 2), 'nan' if np.isnan(v).any() else 'ok')
