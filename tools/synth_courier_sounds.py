"""
Synthesises the Courier launch tube's sounds (2.150) into assets/riftwalk/sounds/ as mono 44.1 kHz Ogg Vorbis.

  python3 synth_courier_sounds.py OUT_DIR

  courier_hum      4 s seamless loop: the tube powered and idle: a low transformer hum with a slow beat.
  courier_load     5 s: breech door up, rollers, a solid seat-clunk, door down, a heavy ratchet-and-clack for the lock.
  courier_unload   5 s: the same parts in the order they move when a canister is brought back out.
  courier_charge   6.4 s: a whine that steps up a note with each of five collars, then a short ready tone.
  courier_horn     1.5 s: the two-tone warning before the petals open.
  courier_petals   1.6 s: petal motors and four stops, one after another.
  courier_fire     3 s: click, half a second of nothing, five thumps running together into a crack, a struck-bell ring.
  courier_vent     3 s: a long sigh of vented air from the breech.
  courier_buzzer   1 s: flat buzzer (hangfire).
  courier_bell     1.4 s: station bell, two strokes (a parcel is coming in).
  courier_catch    4 s: falling whoosh, five thumps each lower and later, thud, hydraulic hiss, latch.
  courier_chime    1.2 s: two rising notes (the parcel is in the inbox).
  courier_misfire  3.2 s: the whine stutters and overshoots, a crack with a ringing after-tone, a clang as the tube bottoms.
  courier_reset    5 s: a long groan as the buffers push the tube back up, four petal stops, a latch.
Fixed seeds: rerunning gives the same files.
"""
import sys
import numpy as np
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from synth_destab_sounds import SR, t_axis, env_adsr, bp, lp, hp, sweep, periodic_noise, norm, fade, write
from synth_loom_sounds import click


def seg(t, a, b):
    """1 between a and b seconds, with 10 ms edges."""
    return np.clip((t - a) / 0.01, 0, 1) * np.clip((b - t) / 0.01, 0, 1)


def noise(n, seed):
    return np.random.default_rng(seed).normal(size=n)


def hum():
    t = t_axis(4.0); n = len(t)
    x = 0.6 * np.sin(2 * np.pi * 50.0 * t) + 0.35 * np.sin(2 * np.pi * 100.25 * t) + 0.2 * np.sin(2 * np.pi * 150.5 * t) + 0.08 * np.sin(2 * np.pi * 300.25 * t)
    air = periodic_noise(n, 401, 200, 1200) * (0.7 + 0.3 * np.sin(2 * np.pi * 0.5 * t))
    return norm(norm(x) * 0.7 + norm(air) * 0.18, 0.6)


def motor(t, a, b, f, seed):
    """A geared motor running from a to b seconds."""
    n = len(t)
    m = seg(t, a, b)
    saw = 2 * ((f * t) % 1.0) - 1
    return (lp(saw, 1400) * 0.6 + bp(noise(n, seed), 600, 2400) * 0.4) * m


def load():
    t = t_axis(5.0); n = len(t)
    x = motor(t, 0.05, 0.95, 62, 411) * 0.6
    x += bp(noise(n, 412), 150, 700) * seg(t, 1.0, 2.9) * (0.6 + 0.4 * np.sign(np.sin(2 * np.pi * 9 * t))) * 0.7        # rollers
    x += click(n, 2.95, 95, 9, 413) * 2.2 + click(n, 2.95, 320, 30, 414)                                                # seat
    x += motor(t, 3.1, 3.95, 58, 415) * 0.6 + click(n, 3.97, 180, 25, 416)
    x += sum(click(n, 4.1 + 0.07 * k, 900 + 60 * k, 70, 417 + k) for k in range(6)) * 0.7                                # ratchet
    x += click(n, 4.6, 140, 12, 430) * 2.0 + click(n, 4.6, 2100, 60, 431) * 0.6                                         # clack
    return norm(fade(x, 0.01, 0.2))


def charge():
    t = t_axis(6.4); n = len(t)
    f = np.zeros(n)
    notes = (220.0, 261.6, 311.1, 370.0, 440.0)
    for k, fr in enumerate(notes):
        a = 1.2 * k
        m = (t >= a) & (t < a + 1.2)
        f[m] = fr * (0.94 + 0.06 * np.clip((t[m] - a) / 0.5, 0, 1))
    f[t >= 6.0] = 440.0
    ph = 2 * np.pi * np.cumsum(f) / SR
    whine = (np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3.01 * ph) + 0.15 * np.sin(5.02 * ph)) * seg(t, 0.0, 6.0) * (0.5 + 0.5 * t / 6.0)
    steps = sum(click(n, 1.2 * k + 0.01, 500 + 80 * k, 40, 440 + k) for k in range(5))
    ready = (np.sin(2 * np.pi * 880 * t) + 0.5 * np.sin(2 * np.pi * 1320 * t)) * seg(t, 6.02, 6.3) * np.exp(-(t - 6.02).clip(0) * 6)
    hiss = hp(noise(n, 446), 4000) * (t / 6.4) ** 2 * seg(t, 0, 6.0)
    return norm(fade(norm(whine) * 0.6 + norm(steps) * 0.35 + ready * 0.6 + norm(hiss) * 0.12, 0.02, 0.1))


def horn():
    t = t_axis(1.5); n = len(t)
    def tone(f):
        return np.tanh(2.5 * (np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 2 * t) + 0.3 * np.sin(2 * np.pi * f * 3 * t)))
    x = tone(392) * seg(t, 0.02, 0.7) + tone(311) * seg(t, 0.75, 1.45)
    return norm(fade(lp(x, 2600), 0.01, 0.05), 0.8)


def petals():
    # the clip's four stops fall at 0.90, 1.05, 1.20 and 1.35 s (frames 30 + 5k of 50, over a 30-tick move)
    t = t_axis(1.6); n = len(t)
    x = sum(motor(t, 0.12 + 0.15 * k, 0.88 + 0.15 * k, 90 + 6 * k, 450 + k) * 0.4 for k in range(4))
    x = x + sum(click(n, 0.90 + 0.15 * k, 260 + 20 * k, 30, 460 + k) * 1.2 for k in range(4))
    return norm(fade(x, 0.01, 0.1), 0.8)


def unload():
    """The load clip run backward: lock back (0.2-0.9 s), door up (1.0-1.9), rollers out (2.1-4.0), door down (4.1-5.0)."""
    t = t_axis(5.0); n = len(t)
    x = click(n, 0.2, 140, 12, 560) * 2.0 + click(n, 0.2, 2100, 60, 561) * 0.6
    x += sum(click(n, 0.3 + 0.09 * k, 1200 - 50 * k, 70, 562 + k) for k in range(6)) * 0.7
    x += motor(t, 1.0, 1.9, 62, 570) * 0.6
    x += bp(noise(n, 571), 150, 700) * seg(t, 2.1, 4.0) * (0.6 + 0.4 * np.sign(np.sin(2 * np.pi * 9 * t))) * 0.7
    x += click(n, 4.0, 110, 12, 572) * 1.6
    x += motor(t, 4.1, 4.95, 58, 573) * 0.6 + click(n, 4.97, 180, 25, 574)
    return norm(fade(x, 0.01, 0.1))


def fire():
    t = t_axis(3.0); n = len(t)
    x = click(n, 0.02, 2400, 120, 470) * 0.5
    gaps = np.cumsum([0.0, 0.11, 0.09, 0.07, 0.05])                       # shortening, as the canister gathers speed
    for k, g in enumerate(gaps):
        a = 0.55 + g
        x = x + click(n, a, 70 + 14 * k, 9, 471 + k) * (1.6 + 0.3 * k) + click(n, a, 900 + 300 * k, 60, 480 + k) * 0.5
    a = 0.55 + gaps[-1] + 0.04
    crack = hp(noise(n, 490), 1500) * np.where(t > a, np.exp(-(t - a) * 22), 0.0) * 2.0
    boom = np.where(t > a, np.sin(2 * np.pi * (60 * (t - a) - 14 * (t - a) ** 2).clip(0)) * np.exp(-(t - a) * 2.4), 0.0)
    ring = np.where(t > a, sum(w * np.sin(2 * np.pi * fr * (t - a)) * np.exp(-(t - a) * d) for fr, w, d in ((196, 1.0, 1.2), (523, 0.6, 1.5), (1245, 0.35, 2.2), (2090, 0.2, 3.0))), 0.0)
    whoosh = bp(noise(n, 491), 300, 2500) * np.where(t > a, np.exp(-(t - a) * 3.0), 0.0)
    return norm(fade(norm(x) * 0.7 + crack * 0.5 + boom * 0.9 + norm(ring) * 0.45 + norm(whoosh) * 0.3, 0.005, 0.5))


def vent():
    t = t_axis(3.0); n = len(t)
    x = bp(noise(n, 500), 900, 6000) * np.exp(-t * 1.3) * (1 - np.exp(-t * 30))
    x += lp(noise(n, 501), 300) * np.exp(-t * 2.0) * 0.5
    return norm(fade(x, 0.01, 0.6), 0.7)


def buzzer():
    t = t_axis(1.0)
    x = np.sign(np.sin(2 * np.pi * 138 * t)) * (0.7 + 0.3 * np.sign(np.sin(2 * np.pi * 46 * t)))
    return norm(fade(lp(x, 1800) * seg(t, 0.02, 0.9), 0.01, 0.05), 0.7)


def bell_stroke(t, a):
    d = (t - a).clip(0)
    return np.where(t > a, sum(w * np.sin(2 * np.pi * fr * d) * np.exp(-d * k) for fr, w, k in ((660, 1.0, 3.0), (1782, 0.5, 4.0), (2983, 0.3, 6.0), (330, 0.4, 2.0))), 0.0)


def bell():
    t = t_axis(1.4)
    return norm(fade(bell_stroke(t, 0.02) + bell_stroke(t, 0.5), 0.005, 0.2), 0.8)


def catch():
    t = t_axis(4.0); n = len(t)
    ph, _ = sweep(1800, 300, t[t < 1.6], 1.0)
    whoosh = np.zeros(n)
    m = t < 1.6
    whoosh[m] = bp(noise(m.sum(), 510), 200, 3000) * (t[m] / 1.6) ** 2 * (0.6 + 0.4 * np.sin(ph))
    gaps = np.cumsum([0.0, 0.08, 0.12, 0.18, 0.26])                       # lengthening, as it is braked
    x = whoosh * 0.8
    for k, g in enumerate(gaps):
        x = x + click(n, 1.6 + g, 130 - 14 * k, 9, 511 + k) * (1.8 - 0.2 * k)
    a = 1.6 + gaps[-1] + 0.36
    x = x + click(n, a, 60, 6, 520) * 2.6 + click(n, a, 240, 24, 521)
    x = x + bp(noise(n, 522), 1500, 7000) * np.where(t > a + 0.05, np.exp(-(t - a - 0.05) * 3.5), 0.0) * 0.5              # hydraulic hiss
    x = x + click(n, a + 0.75, 1500, 60, 523) * 0.8 + click(n, a + 0.75, 300, 30, 524)                                   # latch
    return norm(fade(x, 0.02, 0.3))


def chime():
    t = t_axis(1.2)
    x = bell_stroke(t, 0.02) * 0.0
    for a, f in ((0.02, 784.0), (0.32, 1046.5)):
        d = (t - a).clip(0)
        x = x + np.where(t > a, (np.sin(2 * np.pi * f * d) + 0.4 * np.sin(2 * np.pi * 2 * f * d) + 0.2 * np.sin(2 * np.pi * 3.01 * f * d)) * np.exp(-d * 4.0), 0.0)
    return norm(fade(x, 0.005, 0.2), 0.7)


def misfire():
    t = t_axis(3.2); n = len(t)
    f = 300 + 260 * (t / 2.0).clip(0, 1) ** 2 + 90 * np.sign(np.sin(2 * np.pi * (5 + 8 * t) * t))                         # stuttering, overshooting
    ph = 2 * np.pi * np.cumsum(f) / SR
    whine = (np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3.02 * ph)) * seg(t, 0.0, 2.0) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 11 * t)).clip(0))
    a = 2.0
    crack = hp(noise(n, 530), 1200) * np.where(t > a, np.exp(-(t - a) * 16), 0.0) * 2.4
    ring = np.where(t > a, sum(w * np.sin(2 * np.pi * fr * (t - a)) * np.exp(-(t - a) * d) for fr, w, d in ((311, 1.0, 2.0), (830, 0.6, 2.4), (1970, 0.4, 3.0), (2793, 0.25, 4.0))), 0.0)
    clang = click(n, 2.45, 85, 5, 531) * 2.4 + click(n, 2.45, 410, 10, 532) * 1.2 + click(n, 2.45, 1130, 14, 533) * 0.6
    return norm(fade(norm(whine) * 0.5 + crack * 0.6 + norm(ring) * 0.5 + norm(clang) * 0.9, 0.01, 0.4))


def reset():
    t = t_axis(5.0); n = len(t)
    ph, _ = sweep(48, 82, t, 1.3)
    groan = (np.sin(ph) + 0.6 * np.sin(2.01 * ph) + 0.4 * np.sin(3.03 * ph)) * seg(t, 0.05, 3.2) * (0.7 + 0.3 * np.sin(2 * np.pi * 3.3 * t))
    creak = bp(noise(n, 540), 700, 1800) * seg(t, 0.05, 3.2) * np.sin(2 * np.pi * 1.7 * t).clip(0) ** 4
    stops = sum(click(n, 3.3 + 0.3 * k, 260 + 20 * k, 30, 541 + k) * 1.2 for k in range(4))
    latch = click(n, 4.6, 1500, 60, 550) * 0.8 + click(n, 4.6, 200, 20, 551) * 1.5
    return norm(fade(norm(groan) * 0.6 + norm(creak) * 0.25 + norm(stops) * 0.5 + norm(latch) * 0.5, 0.02, 0.3))


if __name__ == '__main__':
    out = sys.argv[1]
    for k, v in {'courier_hum': hum(), 'courier_load': load(), 'courier_unload': unload(), 'courier_charge': charge(), 'courier_horn': horn(), 'courier_petals': petals(), 'courier_fire': fire(),
                 'courier_vent': vent(), 'courier_buzzer': buzzer(), 'courier_bell': bell(), 'courier_catch': catch(), 'courier_chime': chime(), 'courier_misfire': misfire(),
                 'courier_reset': reset()}.items():
        write(out, k, v)
        print(k, round(len(v) / SR, 2), 's', 'peak', round(float(np.abs(v).max()), 2), 'nan' if np.isnan(v).any() else 'ok')
