"""
Synthesises the Chrono Loom's sounds (2.145) into assets/riftwalk/sounds/ as mono 44.1 kHz Ogg Vorbis.

  python3 synth_loom_sounds.py OUT_DIR

  loom_hum     4 s seamless loop: the rings turning: a soft whirr with a slow beat and the tick of the escapement.
  loom_weave   5 s: the shuttles being thrown, eight clacks gathering pace, a glassy tone rising under them.
  loom_engage  3.5 s: the field going out: a struck chord, a deep push, a long airy tail.
  loom_relief  3 s: the safety letting go: a hiss of vented air over a tone falling away.
  loom_spindown 5 s: the run-down: falling whirr, ticks slowing, a brake clunk and a sigh.
  loom_fail    7 s: metal groaning as the frame is dragged out of true, shuttles clattering down, then the snap.
Fixed seeds: rerunning gives the same files.
"""
import sys
import numpy as np
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from synth_destab_sounds import SR, t_axis, env_adsr, bp, lp, hp, sweep, periodic_noise, norm, fade, write


def click(n, at, f, decay, seed):
    """A short pitched knock at time at (seconds)."""
    x = np.zeros(n)
    i = int(at * SR)
    m = min(n - i, int(0.25 * SR))
    if m <= 0:
        return x
    t = np.arange(m) / SR
    rng = np.random.default_rng(seed)
    body = np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 2.76 * t) + 0.25 * np.sin(2 * np.pi * f * 5.4 * t)
    x[i:i + m] = (body + 0.6 * rng.normal(size=m) * np.exp(-t * 400)) * np.exp(-t * decay)
    return x


def hum():
    sec = 4.0
    t = t_axis(sec)
    n = len(t)
    # every partial completes a whole number of cycles in 4 s, so the loop is seamless
    x = 0.5 * np.sin(2 * np.pi * 110.0 * t) + 0.4 * np.sin(2 * np.pi * 110.5 * t) + 0.22 * np.sin(2 * np.pi * 220.25 * t) + 0.1 * np.sin(2 * np.pi * 329.75 * t)
    whirr = periodic_noise(n, 71, 500, 2600) * (0.6 + 0.4 * np.sin(2 * np.pi * 3.0 * t))
    ticks = sum(click(n, 0.5 * k + 0.02, 1900, 60, 80 + k) for k in range(8))
    return norm(norm(x) * 0.55 + norm(whirr) * 0.28 + norm(ticks) * 0.22, 0.7)


def weave():
    sec = 5.0
    t = t_axis(sec)
    n = len(t)
    times = [0.3, 0.8, 1.3, 1.8, 2.3, 2.75, 3.2, 3.6]
    clack = sum(click(n, a, 420 + 30 * k, 26, 100 + k) + 0.6 * click(n, a + 0.25, 700 + 20 * k, 40, 120 + k) for k, a in enumerate(times))
    phs, _ = sweep(330, 660, t, 1.4)
    tone = (np.sin(phs) + 0.4 * np.sin(2.0 * phs) + 0.2 * np.sin(3.01 * phs)) * (t / sec) ** 1.5
    shimmer = hp(periodic_noise(n, 73, 3000, 9000), 3000) * (t / sec) ** 2
    x = norm(clack) * 0.6 + norm(tone) * 0.4 + norm(shimmer) * 0.2
    return norm(fade(x * env_adsr(n, 0.05, 0.1, 1.0, 0.6), 0.01, 0.5))


def engage():
    sec = 3.5
    t = t_axis(sec)
    n = len(t)
    chord = sum(w * np.sin(2 * np.pi * f * t) * np.exp(-t * d) for f, w, d in ((196, 1.0, 1.2), (293.7, 0.8, 1.4), (392, 0.7, 1.6), (587.3, 0.4, 2.2), (784, 0.25, 3.0)))
    push = np.sin(sweep(90, 38, t, 0.6)[0]) * np.exp(-t * 2.2)
    air = lp(np.random.default_rng(75).normal(size=n), 1800) * np.exp(-((t - 0.5) / 0.9) ** 2)
    strike = click(n, 0.0, 1200, 30, 76)
    x = norm(chord) * 0.6 + push * 0.6 + norm(air) * 0.3 + norm(strike) * 0.3
    return norm(fade(x, 0.003, 0.8))


def relief():
    sec = 3.0
    t = t_axis(sec)
    n = len(t)
    hiss = bp(np.random.default_rng(77).normal(size=n), 1500, 8000) * np.exp(-t * 1.6) * np.clip(t / 0.03, 0, 1)
    phs, _ = sweep(440, 110, t, 0.7)
    tone = (np.sin(phs) + 0.3 * np.sin(2 * phs)) * np.exp(-t * 1.2)
    clunk = click(n, 0.05, 140, 14, 78)
    return norm(fade(norm(hiss) * 0.6 + norm(tone) * 0.4 + norm(clunk) * 0.5, 0.003, 0.6))


def fail():
    sec = 7.0
    t = t_axis(sec)
    n = len(t)
    rng = np.random.default_rng(79)
    # 0-2.2 s: the groan: a low saw whose pitch slides and stutters, through a moving resonance
    f = 70 + 30 * np.sin(2 * np.pi * 0.7 * t) + 25 * (t / 2.2) + 18 * lp(rng.normal(size=n), 6) * 40
    phs = 2 * np.pi * np.cumsum(f) / SR
    groan = (2 * ((phs / (2 * np.pi)) % 1.0) - 1.0)
    groan = bp(groan, 180, 1400) * np.clip(t / 0.4, 0, 1) * np.clip((3.9 - t) / 0.3, 0, 1) * (0.4 + 0.6 * (t / 3.9) ** 2)
    screech = bp(rng.normal(size=n), 2200, 5200) * np.exp(-((t - 1.9) / 0.5) ** 2) * (0.5 + 0.5 * np.sin(2 * np.pi * 23 * t))
    # 1.5-3 s: the shuttles hitting the platform
    clatter = sum(click(n, 2.6 + 0.2 * k, 800 + 150 * k, 22, 130 + k) + 0.5 * click(n, 2.85 + 0.2 * k, 1000 + 150 * k, 35, 140 + k) for k in range(4))
    # 3.9 s: the snap, and the frame ringing
    snap = click(n, 3.9, 90, 5, 150) * 2.0 + click(n, 3.9, 2400, 50, 151)
    boom = np.where(t > 3.9, np.sin(2 * np.pi * (55 * (t - 3.9) - 12 * (t - 3.9) ** 2).clip(0)) * np.exp(-(t - 3.9) * 2.0), 0.0)
    ring = np.where(t > 3.95, sum(w * np.sin(2 * np.pi * fr * (t - 3.95)) * np.exp(-(t - 3.95) * d) for fr, w, d in ((523, 1.0, 1.1), (1318, 0.5, 1.6), (2217, 0.3, 2.4), (3100, 0.15, 3.0))), 0.0)
    x = norm(groan) * 0.55 + norm(screech) * 0.3 + norm(clatter) * 0.45 + norm(snap) * 0.8 + boom * 0.7 + norm(ring) * 0.35
    return norm(fade(x, 0.02, 0.8))


def spindown():
    """5 s: the shut-down. The weave lets go (a soft falling shimmer), the rings run down: a whirr that falls in pitch
    and thins, the escapement's ticks coming further and further apart, then the brake: a low clunk and a sigh."""
    sec = 5.0
    t = t_axis(sec)
    n = len(t)
    phs, _ = sweep(220, 48, t, 0.7)
    whirr = (np.sin(phs) + 0.5 * np.sin(2.0 * phs) + 0.25 * np.sin(3.01 * phs)) * (1.0 - t / sec) ** 0.7
    air = bp(periodic_noise(n, 181, 400, 2600), 400, 2600) * (1.0 - t / sec) ** 1.5
    tt = 0.15
    gap = 0.14
    ticks = np.zeros(n)
    k = 0
    while tt < 4.2:
        ticks = ticks + click(n, tt, 1900 - 120 * k, 60, 190 + k) * (1.0 - tt / 5.0)
        gap *= 1.22
        tt += gap
        k += 1
    phs2, _ = sweep(1320, 440, t, 1.0)
    shimmer = np.sin(phs2) * np.exp(-t * 2.2) * 0.6
    brake = click(n, 4.3, 70, 6, 230) * 2.4 + click(n, 4.3, 300, 24, 231)
    sigh = bp(np.random.default_rng(232).normal(size=n), 700, 5000) * np.where(t > 4.35, np.exp(-(t - 4.35) * 4.0), 0.0)
    x = norm(whirr) * 0.55 + norm(air) * 0.25 + norm(ticks) * 0.3 + shimmer * 0.25 + norm(brake) * 0.7 + norm(sigh) * 0.3
    return norm(fade(x, 0.02, 0.3))


if __name__ == '__main__':
    out = sys.argv[1]
    for k, v in {'loom_hum': hum(), 'loom_weave': weave(), 'loom_engage': engage(), 'loom_relief': relief(), 'loom_fail': fail(), 'loom_spindown': spindown()}.items():
        write(out, k, v)
        print(k, round(len(v) / SR, 2), 's', 'peak', round(float(np.abs(v).max()), 2), 'nan' if np.isnan(v).any() else 'ok')
