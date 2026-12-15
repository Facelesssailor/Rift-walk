"""
Synthesises the Rift Gate's sounds (2.161; re-made and added to for the 2.163 rebuild) into assets/riftwalk/sounds/ as
mono 44.1 kHz Ogg Vorbis.

  python3 synth_gate_sounds.py OUT_DIR

Every mechanical hit is timed to its clip at 20 frames a second (tools/clip_author.py, "2.163: the Rift Gate"). The
frame each sound is meant to be started on is in brackets; the times are seconds into the file. EVENTS below holds them.

Re-made for 2.163:
  gate_power_on   5.2 s  [power 0]      contactor clunk 0.02; hum rising 0.10-4.80; the six capacitor stages, each a
                                        servo rise and a seat clack at 1.00 1.20 1.60 1.80 2.20 2.40 (frames 20 24 32 36 44
                                        48); the fans spinning up 1.50-4.50; the vanes' test flutter 2.50-4.20
  gate_power_off  5.2 s  [power 100, going down]  hum falling 0-4.6; the stages land 3.20 3.40 3.80 4.00 4.40 4.60
                                        (frames 36 32 24 20 12 8 passed going down); fans running down; contactor drop 4.90
  gate_shoe       1.0 s  [link 60, 136, 216]  hydraulic push 0-0.60; flat steel clack 0.60 (frames 72, 148, 228)
  gate_linked     3.0 s  [link 240]     low two-note chord (D2 + A2), soft attack, rings out
  gate_unlink     1.4 s  [link falling through 238, 158, 82: once for each pair]  the pins lift 0-0.30 (tick 0.30);
                                        the release clack 0.50 (the shoe leaving the ring at its hit frame); an exhale
  gate_barrier    2.0 s  [clear 0, either way]  the booms' hydraulics 0-1.25; one bell stroke 1.30 (frame 26)
  gate_break      3.6 s  [break 0]      crack 0.00; falling metal groan 0.10-1.50 (frames 2-30); the slam 1.50 (frame 30)
  gate_reset     10.2 s  [recover 0]    arms folded home 0.20-1.60; the hanging shoe home 2.00 (40); pins 2.20 2.80 3.40
                                        (44 56 68) and releases 2.50 3.10 3.70 (50 62 74); slow rumble 4.30-7.50 (86-150),
                                        soft stop 7.50; the bars home 8.00 (160); the top stages seat 8.80 9.00 (176 180);
                                        relay ticks 8.10-9.80 (the strips, 160-196)
New for 2.163:
  gate_pin        0.8 s  [link hit + 4]  a pin sliding down 0-0.30 and its thunk home 0.30 (hit + 10)
  gate_unfold     3.6 s  [open 10]      the eight arms in turn: arm k whines out 0.40k .. 0.40k + 0.70, latches at 0.40k + 0.70
  gate_charge     2.0 s  [open 80]      a rising charge whine, fullest at 2.00 (frame 120)
  gate_beam       2.4 s  [open 120]     the beams firing 0.00, a held crackling tone to 1.50 (frame 150), down by 2.25 (165)
  gate_rip        1.5 s  [open 154]     a ragged tear widening 0-1.50 (frames 154-184), a low rumble under it
  gate_fold       3.6 s  [open falling through 80]  the eight arms fold home, emit_7 first: arm j (j = 7 - k) swings
                                        0.40j .. 0.40j + 0.70 with a lower, drier whine and a seating thunk at 0.40j + 0.70
Kept from 2.161 as they were: gate_pump, gate_roll, gate_field, gate_drone (loops), gate_chime, gate_cross, gate_seam,
gate_billow, gate_zip, gate_vent, gate_horn, gate_cool.
Fixed seeds: rerunning gives the same audio.

2.170: the supersized gate's own set, gate_large_* (one for each of the twenty-six):
  python3 synth_gate_sounds.py OUT_DIR --large       (writes only the gate_large_* files; the small set is untouched)
The supersized gate plays its clips SLOW = 1.5 times slower (RiftGateBlockEntity.SLOW) and starts each sound on the
same clip frame as the small gate, so each sound timed to a clip has to be 1.5 times as long with every hit 1.5 times
later. That is exactly what playing the small sound back at two thirds of the speed does (a fifth lower, 7.0
semitones), which is also what makes it deeper: each is the small sound, resampled. On top of that, the weight: under
every mechanical hit (the EVENTS times, x 1.5) a sub-bass thump (36-44 Hz) and the ring of a big steel frame (a few low
inharmonic partials, about a second of decay), and a short spread of early reflections (25-70 ms) for a large body.
The four loops are resampled round the loop (FFT), so they still close exactly (6, 6, 4.5 and 9 s). The horn is the
exception: it is sounded every two seconds through a warning, so it keeps its length and is re-pitched instead (a
ship's horn, 155 and 207 Hz).
"""
import sys
import numpy as np
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from synth_destab_sounds import SR, t_axis, bp, lp, hp, periodic_noise, norm, fade, write
from synth_loom_sounds import click
from synth_ward_sounds import seg, noise, after, glide, horn_tone, chime_note

TAU = 2 * np.pi

# the event times, in seconds: kept here so the notes and the code cannot drift apart
EVENTS = {
    'gate_power_on': {'clunk': 0.02, 'hum': (0.10, 4.80), 'seats': (1.00, 1.20, 1.60, 1.80, 2.20, 2.40), 'fans': (1.50, 4.50), 'vanes': (2.50, 4.20)},
    'gate_power_off': {'hum': (0.0, 4.60), 'lands': (3.20, 3.40, 3.80, 4.00, 4.40, 4.60), 'drop': 4.90},
    'gate_shoe': {'push': (0.0, 0.60), 'clack': 0.60},
    'gate_unlink': {'pins': (0.0, 0.30), 'clack': 0.50},
    'gate_pin': {'slide': (0.0, 0.30), 'thunk': 0.30},
    'gate_unfold': {'arms': tuple(round(0.4 * k, 2) for k in range(8)), 'swing': 0.70},
    'gate_fold': {'arms': tuple(round(0.4 * k, 2) for k in range(8)), 'swing': 0.70},
    'gate_charge': {'full': 2.00},
    'gate_beam': {'fire': 0.0, 'held': 1.50, 'gone': 2.25},
    'gate_rip': {'tear': (0.0, 1.50)},
    'gate_chime': {'tones': (0.05, 0.45)},
    'gate_seam': {'breath': (0.0, 0.30), 'tear': (0.30, 1.10)},
    'gate_billow': {'peak': 0.30},
    'gate_cross': {'swallow': (0.05, 0.35)},
    'gate_barrier': {'hydraulics': (0.0, 1.25), 'bell': 1.30},
    'gate_zip': {'zip': (0.0, 0.80), 'thud': 1.00},
    'gate_horn': {'low': (0.05, 0.90), 'high': (1.00, 1.85)},
    'gate_break': {'crack': 0.0, 'groan': (0.10, 1.50), 'slam': 1.50},
    'gate_cool': {'ticks': (0.21, 0.58, 1.02, 1.31, 1.97, 2.36, 3.05, 3.42, 4.17, 4.61)},
    'gate_reset': {'arms': (0.20, 1.60), 'home': 2.00, 'pins': (2.20, 2.80, 3.40), 'releases': (2.50, 3.10, 3.70), 'rumble': (4.30, 7.50),
                   'stop': 7.50, 'vanes': (6.00, 7.60), 'bars': 8.00, 'seats': (8.80, 9.00),
                   'relays': tuple(round(8.10 + 0.1 * k, 2) for k in range(18))},
}


def clunk(n, at, seed, weight=1.0):
    """A heavy contactor or jaw: a low thump with a short flat knock on top. One beat."""
    return (click(n, at, 62, 11, seed) * 2.4 + click(n, at, 150, 24, seed + 1) * 1.2 + click(n, at, 420, 45, seed + 2) * 0.6 * weight
            + click(n, at, 1700, 90, seed + 3) * 0.35 * weight)


def clack(n, at, seed, pitch=1.0):
    """A flat steel clack: a shoe landing on the ring."""
    return (click(n, at, 135 * pitch, 16, seed) * 2.0 + click(n, at, 520 * pitch, 38, seed + 1) * 1.3 + click(n, at, 2100 * pitch, 70, seed + 2) * 0.8
            + click(n, at, 3900 * pitch, 120, seed + 3) * 0.3)


def hiss(n, t, a, b, lo, hi, seed, edge=0.05):
    return bp(noise(n, seed), lo, hi) * seg(t, a, b, edge)


def wrap_add(x, proto, at):
    """Add a short sound to a loop at a time, wrapping round the end."""
    i = int(at * SR)
    m = len(proto)
    idx = (i + np.arange(m)) % len(x)
    np.add.at(x, idx, proto)


def servo(t, a, b, f0, f1, seed, bright=1.0):
    """A hydraulic or geared drive running from a to b: a whine gliding f0 to f1, with a hiss, eased in and out."""
    n = len(t)
    ph = glide(t, a, b, f0, f1)
    env = seg(t, a, b, min(0.06, (b - a) / 4)) * np.sin(np.pi * np.clip((t - a) / max(b - a, 1e-3), 0, 1)) ** 0.5
    w = (np.sin(ph) + 0.45 * np.sin(2 * ph) + 0.2 * np.sin(3.01 * ph) * bright) * env
    return w + bp(noise(n, seed), 700, 3500 * bright + 800) * env * 0.35


def thunk(n, at, seed, pitch=1.0):
    """Something heavy seated in its socket: a dull knock, no ring."""
    return lp(click(n, at, 70 * pitch, 13, seed) * 2.2 + click(n, at, 190 * pitch, 26, seed + 1) * 1.1 + click(n, at, 900 * pitch, 60, seed + 2) * 0.35, 2500)


def power_on():
    t = t_axis(5.2); n = len(t)
    e = EVENTS['gate_power_on']
    up = np.clip((t - 0.10) / 4.7, 0, 1) ** 1.2
    ph = TAU * np.cumsum(100.0 * (0.75 + 0.25 * up)) / SR
    hum = (np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3 * ph) + 0.14 * np.sin(5 * ph) + 0.07 * np.sin(7 * ph)) * up
    x = norm(clunk(n, e['clunk'], 801)) * 0.9 + norm(lp(hum, 1100)) * 0.4
    for k, s_ in enumerate(e['seats']):                 # each stage: a servo rise over 0.6 s, then its seat clack
        p = 1.0 + 0.08 * (k // 2) + (0.03 if k % 2 else 0.0)
        x = x + norm(servo(t, s_ - 0.6, s_, 160 * p, 260 * p, 803 + k)) * 0.16 + norm(clack(n, s_, 810 + 4 * k, 1.1 + 0.08 * (k // 2))) * 0.42
    a, b = e['fans']
    k = np.clip((t - a) / (b - a), 0, 1)
    whoosh = bp(noise(n, 830), 200, 1800) * k ** 1.5 * (0.7 + 0.3 * np.sin(TAU * np.cumsum(2 + 22 * k) / SR))
    x = x + norm(whoosh) * 0.14 * (t > a)
    a, b = e['vanes']
    fl = np.zeros(n)
    for j in range(12):
        at = a + j * (b - a - 0.4) / 11
        fl += click(n, at, 1300 + 60 * (j % 4), 80, 840 + j) * 0.5 + click(n, at + 0.25, 900, 60, 860 + j) * 0.35
    x = x + norm(fl) * 0.16
    return norm(fade(x, 0.003, 0.3), 0.85)














def pin():
    t = t_axis(0.8); n = len(t)
    e = EVENTS['gate_pin']
    a, b = e['slide']
    slide = bp(noise(n, 1101), 1500, 6000) * seg(t, a, b, 0.02) * (0.3 + 0.7 * np.clip(t / b, 0, 1) ** 2)
    x = norm(slide) * 0.25 + norm(thunk(n, b, 1102, 1.6)) * 0.8 + norm(click(n, b, 3200, 200, 1105)) * 0.25
    return norm(fade(x, 0.005, 0.15), 0.8)


def unfold():
    t = t_axis(3.6); n = len(t)
    e = EVENTS['gate_unfold']
    x = np.zeros(n)
    for k, a in enumerate(e['arms']):
        p = 1.0 + 0.03 * ((k * 3) % 5)
        x += norm(servo(t, a, a + e['swing'], 330 * p, 520 * p, 1110 + k)) * 0.35
        x += norm(click(n, a + e['swing'], 2600 * p, 160, 1130 + k) + click(n, a + e['swing'], 700, 50, 1150 + k) * 0.5) * 0.35
    return norm(fade(x, 0.01, 0.2), 0.75)


def fold():
    t = t_axis(3.6); n = len(t)
    e = EVENTS['gate_fold']
    x = np.zeros(n)
    for j, a in enumerate(e['arms']):
        p = 1.0 - 0.025 * ((j * 3) % 5)
        x += norm(servo(t, a, a + e['swing'], 420 * p, 230 * p, 1170 + j, bright=0.6)) * 0.3
        x += norm(hiss(n, t, a + 0.05, a + e['swing'], 300, 1400, 1190 + j, 0.05)) * 0.08
        x += norm(thunk(n, a + e['swing'], 1210 + 4 * j, 1.25)) * 0.5
    return norm(fade(x, 0.01, 0.25), 0.75)


def charge():
    t = t_axis(2.0); n = len(t)
    k = np.clip(t / EVENTS['gate_charge']['full'], 0, 1)
    ph = TAU * np.cumsum(180.0 + 900.0 * k ** 1.6) / SR
    tone = (np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.15 * np.sin(3 * ph)) * k ** 1.3
    shimmer = bp(noise(n, 1230), 2500, 9000) * k ** 2.5 * (0.6 + 0.4 * np.sin(TAU * np.cumsum(6 + 30 * k) / SR))
    x = norm(tone) * 0.6 + norm(shimmer) * 0.25
    return norm(fade(x, 0.15, 0.01), 0.75)


def beam():
    t = t_axis(2.4); n = len(t)
    e = EVENTS['gate_beam']
    env = np.clip(t / 0.01, 0, 1) * np.where(t < e['held'], 1.0, np.clip((e['gone'] - t) / (e['gone'] - e['held']), 0, 1) ** 1.5)
    zap = hp(noise(n, 1240), 1800) * np.exp(-t * 18) * 1.5 + click(n, 0.0, 180, 12, 1241) * 1.8
    ph = TAU * np.cumsum(220.0 * (1 + 0.004 * np.sin(TAU * 5.5 * t))) / SR
    held = (np.sin(ph) + 0.6 * np.sin(1.5 * ph) + 0.3 * np.sin(3 * ph) + 0.2 * np.sin(4.5 * ph)) * env
    rng = np.random.default_rng(1243)
    cr = np.zeros(n)
    m = int(0.015 * SR)
    for at in np.sort(rng.uniform(0.02, e['held'] + 0.4, 90)):
        i = int(at * SR)
        cr[i:i + m] += np.exp(-np.linspace(0, 7, m))[:len(cr[i:i + m])] * rng.uniform(0.3, 1.0)
    crackle = bp(noise(n, 1244), 2500, 8000) * cr * env
    x = norm(zap) * 0.8 + norm(lp(held, 3000)) * 0.45 + norm(crackle) * 0.3
    return norm(fade(x, 0.001, 0.12), 0.85)


def rip():
    t = t_axis(1.5); n = len(t)
    a, b = EVENTS['gate_rip']['tear']
    k = np.clip((t - a) / (b - a), 0, 1)
    grain = np.sign(np.sin(TAU * np.cumsum(26.0 + 40.0 * np.sin(np.pi * k)) / SR)) * 0.5 + 0.5
    tear = bp(noise(n, 1250), 500, 5000) * (0.3 + 0.7 * grain) * np.sin(np.pi * k) ** 0.6
    low = lp(noise(n, 1251), 160) * (0.4 + 0.6 * k) * seg(t, a, b, 0.1)
    x = norm(tear) * 0.7 + norm(low) * 0.55
    return norm(fade(x, 0.01, 0.25), 0.85)


def power_off():
    t = t_axis(5.2); n = len(t)
    e = EVENTS['gate_power_off']
    dn = np.clip(1 - t / e['hum'][1], 0, 1) ** 1.2
    ph = TAU * np.cumsum(100.0 * (0.5 + 0.5 * dn)) / SR
    hum = (np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3 * ph) + 0.14 * np.sin(5 * ph)) * dn
    x = norm(lp(hum, 1100)) * 0.4
    for k, s_ in enumerate(e['lands']):                 # each stage sinks over 0.6 s and lands
        p = 1.16 - 0.08 * (k // 2)
        x = x + norm(servo(t, s_ - 0.6, s_, 240 * p, 150 * p, 870 + k)) * 0.14 + norm(thunk(n, s_, 880 + 4 * k, 1.0 + 0.1 * (k // 2))) * 0.45
    whoosh = bp(noise(n, 899), 200, 1600) * np.clip(1 - t / 4.5, 0, 1) ** 1.5
    x = x + norm(whoosh) * 0.12 + norm(clunk(n, e['drop'], 811, 0.7)) * 0.8
    return norm(fade(x, 0.03, 0.1), 0.8)


def pump():
    # every partial is a whole number of cycles in 4 s; 50 against 50.5 is the beat (twice a loop)
    t = t_axis(4.0); n = len(t)
    x = 0.6 * np.sin(TAU * 50.0 * t) + 0.35 * np.sin(TAU * 50.5 * t) + 0.3 * np.sin(TAU * 100.0 * t) + 0.16 * np.sin(TAU * 150.25 * t) \
        + 0.08 * np.sin(TAU * 200.5 * t)
    flutter = periodic_noise(n, 821, 90, 420) * (0.55 + 0.45 * np.sin(TAU * 12.5 * t))
    return norm(norm(x) * 0.8 + norm(flutter) * 0.1, 0.5)


def roll():
    t = t_axis(4.0); n = len(t)
    rumble = periodic_noise(n, 831, 24, 150) * (0.8 + 0.2 * np.sin(TAU * 0.5 * t)) + periodic_noise(n, 832, 150, 600) * 0.22 * (0.7 + 0.3 * np.sin(TAU * 1.5 * t + 1.0))
    x = norm(rumble) * 0.9
    m = int(0.12 * SR)
    tt = np.arange(m) / SR
    for k in range(8):                                   # a roller tick every half second, each a little different
        f = 1500 + 90 * ((k * 5) % 8)
        proto = (np.sin(TAU * f * tt) + 0.5 * np.sin(TAU * 2.7 * f * tt)) * np.exp(-tt * 70) * (0.11 + 0.02 * (k % 3))
        proto[:8] *= np.linspace(0, 1, 8)
        wrap_add(x, proto, 0.25 + 0.5 * k)
    return norm(x, 0.6)


def shoe():
    t = t_axis(1.0); n = len(t)
    e = EVENTS['gate_shoe']
    a, b = e['push']
    push = hiss(n, t, a, b, 700, 4200, 841, 0.03) * (0.2 + 0.8 * (t / b).clip(0, 1) ** 1.5)
    ph = glide(t, a, b, 80.0, 160.0, 1.5)
    push = push + (np.sin(ph) + 0.4 * np.sin(2 * ph)) * seg(t, a, b, 0.03) * 0.5
    x = norm(push) * 0.33 + norm(clack(n, e['clack'], 842)) * 1.0
    return norm(fade(x, 0.01, 0.15))


def linked():
    t = t_axis(3.0)
    x = 0.0
    for f, w in ((73.42, 1.0), (110.0, 0.8), (146.84, 0.25)):
        x = x + w * (np.sin(TAU * f * t) + 0.45 * np.sin(TAU * 2 * f * t) + 0.22 * np.sin(TAU * 3 * f * t) + 0.1 * np.sin(TAU * 4.01 * f * t))
    env = (1 - np.exp(-t * 7.0)) * np.exp(-t * 0.8)
    return norm(fade(lp(x * env, 1400), 0.02, 0.6), 0.75)


def unlink():
    t = t_axis(1.4); n = len(t)
    e = EVENTS['gate_unlink']
    a, b = e['pins']
    lift = servo(t, a, b, 300, 420, 850) * 0.6 + click(n, b, 2400, 140, 853) * 0.8
    rel = clack(n, e['clack'], 851, 0.9)
    ex = hiss(n, t, e['clack'] + 0.01, 1.05, 900, 5000, 852, 0.03) * np.exp(-after(t, e['clack']) * 5.0)
    ph = glide(t, e['clack'], 1.1, 110.0, 73.42)
    note = (np.sin(ph) + 0.4 * np.sin(2 * ph)) * seg(t, e['clack'], 1.2, 0.04) * np.exp(-after(t, e['clack']) * 3.0)
    return norm(fade(norm(lift) * 0.3 + norm(rel) * 0.8 + norm(ex) * 0.3 + norm(note) * 0.25, 0.003, 0.15), 0.8)


def field():
    # 120 Hz and its harmonics (360 cycles in 3 s), a 120 1/3 Hz partner for a slow shimmer, crackle that loops
    t = t_axis(3.0); n = len(t)
    x = sum(w * np.sin(TAU * 120.0 * k * t + ph) for k, w, ph in ((1, 1.0, 0), (2, 0.55, 0.4), (3, 0.4, 1.1), (4, 0.2, 2.0), (5, 0.16, 0.3), (7, 0.08, 1.7)))
    x = x + 0.5 * np.sin(TAU * (120.0 + 1.0 / 3.0) * t) + 0.25 * np.sin(TAU * (240.0 + 2.0 / 3.0) * t)
    env = np.zeros(n)
    rng = np.random.default_rng(861)
    m = int(0.02 * SR)
    for at in np.sort(rng.uniform(0, 3.0, 26)):
        wrap_add(env, np.exp(-np.linspace(0, 6, m)) * rng.uniform(0.3, 1.0), at)
    crackle = periodic_noise(n, 862, 2500, 7500) * env
    x = lp(np.tile(x, 2), 2200)[n:]                  # filtered round the loop, so the filter's start-up is not in the file
    return norm(norm(x) * 0.8 + norm(crackle) * 0.09, 0.5)


def chime():
    t = t_axis(1.0)
    a, b = EVENTS['gate_chime']['tones']
    x = chime_note(t, a, 659.26, 5.0) * 0.7 + chime_note(t, b, 880.0, 4.5) * 0.7
    return norm(fade(x, 0.005, 0.12), 0.75)


def seam():
    t = t_axis(1.4); n = len(t)
    # a breath drawn in (a cymbal run backward): bright noise swelling to 0.30, cut
    swell = hp(noise(n, 871), 2500) * np.clip(t / 0.30, 0, 1) ** 3 * (t < 0.30)
    swell = swell + bp(noise(n, 872), 400, 1600) * np.clip(t / 0.30, 0, 1) ** 2 * (t < 0.31) * 0.6
    # the tear: cloth ripping, its pitch climbing as the seam runs up
    k = np.clip((t - 0.30) / 0.80, 0, 1)
    grain = np.sign(np.sin(TAU * np.cumsum(38.0 + 70.0 * k) / SR)) * 0.5 + 0.5
    rip = bp(noise(n, 873), 900, 6500) * (0.35 + 0.65 * grain) * seg(t, 0.30, 1.10, 0.012) * (1.0 - 0.45 * k)
    low = lp(noise(n, 874), 220) * seg(t, 0.28, 1.15, 0.05) * 0.9
    x = norm(swell) * 0.55 + norm(rip) * 0.75 + norm(low) * 0.45
    return norm(fade(x, 0.02, 0.25), 0.85)


def billow():
    t = t_axis(1.2); n = len(t)
    env = np.exp(-((t - 0.30) / 0.17) ** 2) + 0.35 * np.exp(-((t - 0.55) / 0.3) ** 2)
    air = lp(bp(noise(n, 881), 90, 1400), 900) * env
    ph = TAU * np.cumsum(58.0 - 22.0 * np.clip(t / 1.0, 0, 1)) / SR
    body = np.sin(ph) * np.exp(-((t - 0.32) / 0.2) ** 2)
    return norm(fade(norm(air) * 0.8 + norm(body) * 0.6, 0.03, 0.3), 0.7)


def drone():
    # all partials are multiples of 1/6 Hz; the noise is built to loop
    t = t_axis(6.0); n = len(t)
    a1 = periodic_noise(n, 891, 280, 900) * (0.6 + 0.4 * np.sin(TAU * t / 6.0))
    a2 = periodic_noise(n, 892, 900, 2600) * (0.5 + 0.5 * np.sin(TAU * 2 * t / 6.0 + 1.3)) * 0.5
    tones = 0.5 * np.sin(TAU * 147.0 * t) + 0.35 * np.sin(TAU * 220.5 * t + 0.7) + 0.2 * np.sin(TAU * (294.0 + 1.0 / 6.0) * t) \
        + 0.3 * np.sin(TAU * (147.0 + 1.0 / 3.0) * t)
    return norm(norm(a1 + a2) * 0.6 + norm(tones) * 0.3, 0.4)


def cross():
    t = t_axis(0.6); n = len(t)
    ph = glide(t, 0.05, 0.35, 520.0, 130.0, 0.7)
    gulp = (np.sin(ph) + 0.35 * np.sin(2 * ph)) * seg(t, 0.05, 0.37, 0.03) * np.sin(np.pi * np.clip((t - 0.05) / 0.32, 0, 1)) ** 1.2
    air = bp(noise(n, 901), 300, 2400) * seg(t, 0.03, 0.42, 0.05) * 0.5
    return norm(fade(norm(gulp) * 0.8 + norm(air) * 0.35, 0.01, 0.12), 0.7)


def barrier():
    t = t_axis(2.0); n = len(t)
    e = EVENTS['gate_barrier']
    a, b = e['hydraulics']
    ph = glide(t, a, b, 100.0, 140.0)
    hyd = (np.sin(ph) + 0.45 * np.sin(2 * ph) + 0.2 * np.sin(3.02 * ph)) * seg(t, a, b, 0.1) * 0.7 + hiss(n, t, a, b, 800, 3600, 911, 0.1) * 0.35
    at = e['bell']
    d = after(t, at)
    bell = np.where(t > at, sum(w * np.sin(TAU * f * d) * np.exp(-d * k) for f, w, k in
                                ((1318.5, 1.0, 4.0), (2637.0 * 1.003, 0.45, 6.0), (3560.0, 0.3, 8.0), (659.25, 0.35, 3.5))), 0.0)
    bell = bell + click(n, at, 2400, 150, 912) * 0.4
    return norm(fade(norm(lp(hyd, 1800)) * 0.35 + norm(bell) * 0.8, 0.02, 0.1), 0.75)


def zip_():
    t = t_axis(1.5); n = len(t)
    k = np.clip(t / 0.80, 0, 1)
    ph = glide(t, 0.0, 0.80, 240.0, 2600.0, 1.3)
    buzz = np.sign(np.sin(ph))
    z = (lp(buzz, 5000) * 0.5 + bp(noise(n, 921), 1500, 8000) * 0.6 * (0.5 + 0.5 * buzz)) * seg(t, 0.0, 0.80, 0.01) * (0.3 + 0.7 * k ** 1.5)
    thud = lp(click(n, 1.00, 58, 10, 922) * 2.6 + click(n, 1.00, 140, 22, 923) * 1.3 + click(n, 1.00, 380, 50, 924) * 0.5, 900)
    return norm(fade(norm(z) * 0.5 + norm(thud) * 1.0, 0.01, 0.12))


def vent():
    t = t_axis(1.6); n = len(t)
    env = np.clip(t / 0.25, 0, 1) * np.clip((1.5 - t) / 0.9, 0, 1) ** 1.2
    h = bp(noise(n, 931), 1200, 7000) * env
    fl = bp(noise(n, 932), 120, 500) * env * (0.5 + 0.5 * np.sin(TAU * 17.0 * t)) * 0.9
    return norm(fade(norm(h) * 0.7 + norm(fl) * 0.45, 0.02, 0.1), 0.7)


def horn():
    t = t_axis(2.0)
    e = EVENTS['gate_horn']
    x = horn_tone(t, 233.08, e['low'][0], e['low'][1], attack=0.05) + horn_tone(t, 311.13, e['high'][0], e['high'][1], attack=0.05)
    return norm(fade(lp(x, 2400), 0.01, 0.1), 0.85)


def break_():
    t = t_axis(3.6); n = len(t)
    e = EVENTS['gate_break']
    crack = hp(noise(n, 941), 1500) * np.exp(-t * 32) * 2.6 + click(n, 0.0, 2600, 120, 942) * 0.9 + lp(noise(n, 943), 260) * np.exp(-t * 10) * 1.2
    a, b = e['groan']
    ph = glide(t, a, b, 310.0, 78.0, 0.8)
    rough = 1.0 + 0.35 * lp(noise(n, 944), 40) / 0.05
    g = (np.sin(ph) + 0.6 * np.sin(2.01 * ph) + 0.45 * np.sin(2.98 * ph) + 0.25 * np.sin(4.2 * ph)) * seg(t, a, b + 0.02, 0.05)
    g = np.tanh(1.5 * g * np.clip(rough, 0.2, 2.0)) + bp(noise(n, 945), 500, 2500) * seg(t, a, b + 0.02, 0.05) * 0.25
    s_ = e['slam']
    slam = clunk(n, s_, 946) + click(n, s_, 95, 6, 950) * 1.5 + thunk(n, s_ + 0.01, 951, 1.3) * 0.8
    d = after(t, s_)
    ring = np.where(t > s_, sum(w * np.sin(TAU * f * d) * np.exp(-d * k) for f, w, k in ((88, 1.0, 3.0), (263, 0.5, 2.6), (702, 0.25, 3.4), (1190, 0.12, 4.5))), 0.0)
    x = norm(crack) * 0.9 + norm(g) * 0.5 + norm(slam) * 1.0 + norm(ring) * 0.35
    return norm(fade(x, 0.001, 0.6))


def cool():
    t = t_axis(5.0); n = len(t)
    x = np.zeros(n)
    for k, at in enumerate(EVENTS['gate_cool']['ticks']):
        x += click(n, at, 2300 + 370 * ((k * 3) % 5), 160, 951 + k) * (0.5 + 0.12 * ((k * 7) % 5)) + click(n, at, 760 + 90 * (k % 4), 70, 971 + k) * 0.3
    h = hp(noise(n, 961), 4500) * (0.6 + 0.4 * np.sin(TAU * 0.3 * t)) * np.clip(1.1 - t / 5.0, 0, 1)
    return norm(fade(norm(x) * 0.6 + norm(h) * 0.12, 0.05, 0.6), 0.6)


def reset():
    t = t_axis(10.2); n = len(t)
    e = EVENTS['gate_reset']
    a, b = e['arms']
    x = norm(servo(t, a, b, 380, 220, 980, bright=0.6)) * 0.18
    x = x + norm(clack(n, e['home'], 981)) * 0.8
    for k, at in enumerate(e['pins']):
        x = x + norm(servo(t, at, at + 0.3, 300, 420, 983 + k) + click(n, at + 0.3, 2400, 140, 984 + k)) * 0.15
    for k, at in enumerate(e['releases']):
        x = x + norm(clack(n, at, 985 + 4 * k, (0.85, 0.95, 0.78)[k])) * 0.6
    a, b = e['rumble']
    env = np.clip((t - a) / 0.6, 0, 1) * np.clip((b - t) / 0.4, 0, 1)
    rum = (lp(noise(n, 991), 150) + bp(noise(n, 992), 150, 600) * 0.2) * env
    tick = np.zeros(n)
    for at in np.arange(a + 0.3, b - 0.1, 0.5):
        tick += click(n, float(at), 1600, 75, 993) * 0.5
    x = x + norm(rum) * 0.5 + norm(tick) * 0.1
    x = x + norm(lp(clunk(n, e['stop'], 994, 0.4), 700)) * 0.5
    a, b = e['vanes']
    fl = np.zeros(n)
    for j in range(12):
        fl += click(n, a + j * (b - a) / 12, 1100 + 50 * (j % 3), 70, 1000 + j)
    x = x + norm(fl) * 0.12 + norm(clack(n, e['bars'], 995, 1.15)) * 0.5
    for k, at in enumerate(e['seats']):
        x = x + norm(servo(t, at - 0.7, at, 170, 270, 1020 + k)) * 0.12 + norm(clack(n, at, 1024 + k, 1.25)) * 0.4
    rel = np.zeros(n)
    for k, at in enumerate(e['relays']):
        rel += click(n, at, 3100, 190, 1030 + k) + click(n, at, 900, 90, 1060 + k) * 0.4
    x = x + norm(rel) * 0.2
    return norm(fade(x, 0.01, 0.2), 0.85)


SOUNDS = {'gate_power_on': power_on, 'gate_power_off': power_off, 'gate_pump': pump, 'gate_roll': roll, 'gate_shoe': shoe,
          'gate_linked': linked, 'gate_unlink': unlink, 'gate_field': field, 'gate_chime': chime, 'gate_seam': seam,
          'gate_billow': billow, 'gate_drone': drone, 'gate_cross': cross, 'gate_barrier': barrier, 'gate_zip': zip_,
          'gate_vent': vent, 'gate_horn': horn, 'gate_break': break_, 'gate_cool': cool, 'gate_reset': reset,
          'gate_pin': pin, 'gate_unfold': unfold, 'gate_charge': charge, 'gate_beam': beam, 'gate_rip': rip, 'gate_fold': fold}
LOOPS = ('gate_pump', 'gate_roll', 'gate_field', 'gate_drone')


# ---------------------------------------------------------------- 2.170: the supersized gate's set
LARGE_SLOW = 1.5        # RiftGateBlockEntity.SLOW
# the hits each sound carries (seconds into the small sound): where the large one gets its thump and frame ring
LARGE_HITS = {
    'gate_power_on': [EVENTS['gate_power_on']['clunk']] + list(EVENTS['gate_power_on']['seats']),
    'gate_power_off': list(EVENTS['gate_power_off']['lands']) + [EVENTS['gate_power_off']['drop']],
    'gate_shoe': [EVENTS['gate_shoe']['clack']],
    'gate_pin': [EVENTS['gate_pin']['thunk']],
    'gate_unlink': [EVENTS['gate_unlink']['clack']],
    'gate_unfold': [a + EVENTS['gate_unfold']['swing'] for a in EVENTS['gate_unfold']['arms']],
    'gate_fold': [a + EVENTS['gate_fold']['swing'] for a in EVENTS['gate_fold']['arms']],
    'gate_beam': [EVENTS['gate_beam']['fire']],
    'gate_zip': [EVENTS['gate_zip']['thud']],
    'gate_break': [EVENTS['gate_break']['crack'], EVENTS['gate_break']['slam']],
    'gate_reset': [EVENTS['gate_reset']['home']] + list(EVENTS['gate_reset']['releases']) + [EVENTS['gate_reset']['stop'], EVENTS['gate_reset']['bars']]
                  + list(EVENTS['gate_reset']['seats']),
    'gate_linked': [0.0],
}
LARGE_WEIGHT = {'gate_break': 1.0, 'gate_shoe': 0.9, 'gate_power_on': 0.55, 'gate_power_off': 0.55, 'gate_reset': 0.6, 'gate_zip': 0.7,
                'gate_pin': 0.5, 'gate_unlink': 0.6, 'gate_unfold': 0.35, 'gate_fold': 0.45, 'gate_beam': 0.5, 'gate_linked': 0.35}


def stretch(v, k, loop=False):
    """The sound played back k times slower (k times as long, a factor k lower). A loop is resampled round itself."""
    from scipy.signal import resample, resample_poly
    if loop:
        return resample(v, int(round(len(v) * k)))
    num, den = {1.5: (3, 2)}.get(k, (int(round(k * 100)), 100))
    return resample_poly(np.concatenate([v, np.zeros(int(0.05 * SR))]), num, den)[:int(round(len(v) * k))]


def thump(n, at, seed, w=1.0):
    """The weight under a hit: a sub-bass knock and the ring of a big steel frame."""
    t = np.arange(n) / SR
    d = t - at
    on = d >= 0
    rng = np.random.default_rng(seed)
    f0 = 36.0 + 8.0 * rng.random()
    sub = np.where(on, np.sin(TAU * f0 * d * (1 - 0.15 * np.clip(d / 0.3, 0, 1))) * np.exp(-np.clip(d, 0, None) * 9.0) * np.clip(d / 0.004, 0, 1), 0.0)
    ring = np.zeros(n)
    for f, a, k in ((57.0, 0.5, 3.2), (91.0, 0.35, 3.8), (137.0, 0.22, 4.6), (212.0, 0.12, 6.0)):
        f = f * (0.97 + 0.06 * rng.random())
        ring += np.where(on, a * np.sin(TAU * f * d + rng.random() * TAU) * np.exp(-np.clip(d, 0, None) * k) * np.clip(d / 0.01, 0, 1), 0.0)
    return (sub * 1.0 + ring * 0.45) * w


def body(v):
    """A short spread of early reflections: the sound of a big body, not a small one."""
    out = v.copy()
    for ms, g in ((25, 0.22), (41, 0.16), (67, 0.11), (97, 0.07)):
        i = int(ms * SR / 1000)
        out[i:] += lp(v, 2500)[:len(v) - i] * g
    return out


def horn_large():
    t = t_axis(2.0)
    e = EVENTS['gate_horn']
    x = horn_tone(t, 233.08 / LARGE_SLOW, e['low'][0], e['low'][1], attack=0.08) + horn_tone(t, 311.13 / LARGE_SLOW, e['high'][0], e['high'][1], attack=0.08)
    x = x + 0.35 * horn_tone(t, 233.08 / LARGE_SLOW / 2, e['low'][0], e['low'][1], attack=0.1)
    return norm(fade(body(lp(x, 1800)), 0.01, 0.1), 0.85)


def large(name):
    """gate_large_<name>: the small gate's sound slowed (or, for the horn, re-pitched) with the weight added."""
    if name == 'gate_horn':
        return horn_large()
    v = SOUNDS[name]()
    loop = name in LOOPS
    x = stretch(v, LARGE_SLOW, loop)
    if loop:
        return norm(x, float(np.abs(v).max()))
    n = len(x)
    w = LARGE_WEIGHT.get(name, 0.0)
    if name in LARGE_HITS and w > 0:
        th = np.zeros(n)
        for k, at in enumerate(LARGE_HITS[name]):
            th += thump(n, at * LARGE_SLOW, 2170 + 13 * k + len(name), 1.0)
        x = norm(x) + norm(lp(th, 400)) * w * 0.6
    x = body(x)
    return norm(fade(x, 0.002, 0.25), float(np.abs(v).max()))


LARGE_EVENTS = {('gate_large_' + k[5:]): {ev: (tuple(round(a * LARGE_SLOW, 3) for a in val) if isinstance(val, tuple) else round(val * LARGE_SLOW, 3))
                                          for ev, val in d.items()} for k, d in EVENTS.items() if k != 'gate_horn'}


def seam_jump(v):
    """How cleanly a loop closes: the step from the last sample to the first against the largest step inside it, and
    the level of the last 20 ms against the first 20 ms."""
    step = abs(float(v[0] - v[-1]))
    inner = float(np.abs(np.diff(v)).max())
    m = int(0.02 * SR)
    return step, inner, float(np.sqrt((v[-m:] ** 2).mean())), float(np.sqrt((v[:m] ** 2).mean()))


if __name__ == '__main__':
    out = sys.argv[1]
    if '--large' in sys.argv:
        for k in SOUNDS:
            v = large(k)
            nm = 'gate_large_' + k[5:]
            write(out, nm, v)
            line = '%-21s %.2f s  peak %.2f  rms %.3f  %s' % (nm, len(v) / SR, float(np.abs(v).max()), float(np.sqrt((v ** 2).mean())), 'NAN' if np.isnan(v).any() else 'ok')
            if k in LOOPS:
                line += '  loop: seam step %.4f (largest step inside %.4f), level end %.3f start %.3f' % seam_jump(v)
            print(line)
        sys.exit(0)
    for k, fn in SOUNDS.items():
        v = fn()
        write(out, k, v)
        line = '%-15s %.2f s  peak %.2f  rms %.3f  %s' % (k, len(v) / SR, float(np.abs(v).max()), float(np.sqrt((v ** 2).mean())), 'NAN' if np.isnan(v).any() else 'ok')
        if k in LOOPS:
            line += '  loop: seam step %.4f (largest step inside %.4f), level end %.3f start %.3f' % seam_jump(v)
        print(line)
