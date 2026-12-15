"""
Synthesises the Rift Destabilizer's sounds (2.104) into assets/riftwalk/sounds/ as mono 44.1 kHz Ogg Vorbis.

  python3 synth_destab_sounds.py OUT_DIR

  destabilizer_hum        8 s seamless loop: a low drone on two slightly detuned notes that beat against each
                          other and wobble, glassy overtones that come and go, a faint electrical sizzle.
  destabilizer_charge     5 s: a rising whine that builds, crackles thickening as it goes.
  destabilizer_ignite     4 s: the beam reaching the top: a deep thump, a sharp crack, a glassy sweep up, rumble.
  destabilizer_pour       5 s: the field pouring down over the dome: a rush of filtered noise sliding down, chimes.
  destabilizer_crackle1-3 short electrical snaps from the core while it runs.
  destabilizer_shutdown   3.5 s: the whine falling away and a final clunk.
Everything is generated from fixed seeds, so rerunning gives the same files.
"""
import os, subprocess, sys, tempfile
import numpy as np
from scipy import signal
from scipy.io import wavfile

SR = 44100

def t_axis(sec):
    return np.arange(int(sec * SR)) / SR

def env_adsr(n, a, d, s, r):
    e = np.ones(n) * s
    A, D, R = int(a * SR), int(d * SR), int(r * SR)
    e[:A] = np.linspace(0, 1, A, endpoint=False)
    e[A:A + D] = np.linspace(1, s, D, endpoint=False)
    e[n - R:] = np.linspace(e[n - R - 1] if n - R - 1 >= 0 else s, 0, R)
    return e

def bp(x, lo, hi, order=2):
    sos = signal.butter(order, [lo, hi], btype='band', fs=SR, output='sos')
    return signal.sosfilt(sos, x)

def lp(x, f, order=2):
    return signal.sosfilt(signal.butter(order, f, btype='low', fs=SR, output='sos'), x)

def hp(x, f, order=2):
    return signal.sosfilt(signal.butter(order, f, btype='high', fs=SR, output='sos'), x)

def sweep(f0, f1, t, curve=1.0):
    """Phase of a sine gliding from f0 to f1 over t (curve > 1 lingers low)."""
    k = (t / t[-1]) ** curve
    f = f0 + (f1 - f0) * k
    return 2 * np.pi * np.cumsum(f) / SR, f

def periodic_noise(n, seed, lo, hi):
    """Band-limited noise that loops seamlessly (built in the frequency domain)."""
    rng = np.random.default_rng(seed)
    spec = np.zeros(n // 2 + 1, complex)
    fr = np.fft.rfftfreq(n, 1 / SR)
    band = (fr >= lo) & (fr <= hi)
    spec[band] = rng.normal(size=band.sum()) + 1j * rng.normal(size=band.sum())
    x = np.fft.irfft(spec, n)
    return x / (np.abs(x).max() + 1e-9)

def crackle(n, seed, rate, bright=4000):
    """Random electrical snaps: tiny noise bursts with fast decays."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    times = np.cumsum(rng.exponential(1.0 / rate, int(rate * n / SR * 3) + 5))
    for tt in times:
        i = int(tt * SR)
        if i >= n:
            break
        L = int(SR * rng.uniform(0.002, 0.012))
        burst = rng.normal(size=L) * np.exp(-np.linspace(0, 6, L)) * rng.uniform(0.3, 1.0)
        out[i:i + L] += burst[:max(0, min(L, n - i))]
    return bp(out, 1200, min(bright * 2, 16000))

def norm(x, peak=0.89):
    return x / (np.abs(x).max() + 1e-9) * peak

def fade(x, a=0.01, r=0.05):
    A, R = int(a * SR), int(r * SR)
    x = x.copy()
    x[:A] *= np.linspace(0, 1, A)
    x[len(x) - R:] *= np.linspace(1, 0, R)
    return x

# ---------------------------------------------------------------- sounds

def hum():
    sec = 8.0
    t = t_axis(sec)
    n = len(t)
    # every frequency is a multiple of 1/8 Hz, so the loop closes exactly
    wob = 1.0 + 0.004 * np.sin(2 * np.pi * 0.25 * t) + 0.002 * np.sin(2 * np.pi * 0.875 * t)
    ph = lambda f: 2 * np.pi * f * t
    drone = np.zeros(n)
    for k, w in ((1, 1.0), (2, 0.55), (3, 0.32), (4, 0.18), (5, 0.12), (7, 0.05)):
        drone += w * np.sin(ph(55.0 * k) * wob) + 0.8 * w * np.sin(ph(55.75 * k) * wob + k)
    # glassy overtones that swell in and out, never in step
    glass = (np.sin(ph(880.0)) * (0.5 + 0.5 * np.sin(ph(0.375))) ** 3
             + np.sin(ph(1318.5)) * (0.5 + 0.5 * np.sin(ph(0.25) + 2.0)) ** 3 * 0.8
             + np.sin(ph(1975.875)) * (0.5 + 0.5 * np.sin(ph(0.625) + 4.0)) ** 4 * 0.5)
    sizzle = periodic_noise(n, 3, 3000, 9000) * (0.6 + 0.4 * np.sin(ph(0.5)))
    rumble = periodic_noise(n, 4, 25, 90)
    x = norm(drone) * 0.75 + norm(glass) * 0.12 + sizzle * 0.035 + rumble * 0.25
    # a slow, uneven swell in loudness: it never sits still
    x *= 0.85 + 0.1 * np.sin(ph(0.125)) + 0.05 * np.sin(ph(0.75) + 1.0)
    return norm(x, 0.8)

def charge():
    sec = 5.0
    t = t_axis(sec)
    phs, f = sweep(55, 330, t, 1.6)
    whine = sum(w * np.sin(k * phs) for k, w in ((1, 1.0), (2, 0.5), (3, 0.3), (5, 0.12)))
    whine *= (t / sec) ** 1.2
    sub = np.sin(sweep(40, 70, t)[0]) * 0.6
    cr = crackle(len(t), 11, 6.0) * np.clip((t / sec) ** 2 * 3, 0, 1) + crackle(len(t), 12, 30.0) * np.clip((t / sec - 0.6) * 2.5, 0, 1)
    swell = lp(np.random.default_rng(13).normal(size=len(t)), 600) * (t / sec) ** 3
    x = norm(whine) * 0.6 + sub * 0.4 + norm(cr) * 0.35 + norm(swell) * 0.25
    x *= env_adsr(len(t), 0.4, 0.1, 1.0, 0.25)
    return norm(fade(x, 0.02, 0.25))

def ignite():
    sec = 4.0
    t = t_axis(sec)
    n = len(t)
    thump = np.sin(sweep(95, 34, t, 0.25)[0]) * np.exp(-t * 3.2)
    crack = np.zeros(n)
    L = int(0.045 * SR)
    crack[:L] = np.random.default_rng(21).normal(size=L) * np.exp(-np.linspace(0, 5, L))
    crack = hp(crack, 900)
    gph, _ = sweep(500, 2100, t, 0.7)
    glass = (np.sin(gph) + 0.6 * np.sin(gph * 1.5 + 1) + 0.4 * np.sin(gph * 2.01 + 2)) * np.exp(-t * 1.1) * np.clip(t * 8, 0, 1)
    rumble = lp(np.random.default_rng(22).normal(size=n), 140, 4) * np.exp(-t * 0.9)
    cr = crackle(n, 23, 25.0) * np.exp(-t * 1.5)
    x = norm(thump) * 0.9 + norm(crack) * 0.55 + norm(glass) * 0.28 + norm(rumble) * 0.45 + norm(cr) * 0.2
    return norm(fade(x, 0.002, 0.4))

def pour():
    sec = 5.0
    t = t_axis(sec)
    n = len(t)
    rng = np.random.default_rng(31)
    noise = rng.normal(size=n)
    # a band of noise sliding from high to low, shaped frame by frame in the frequency domain
    f, tt, Z = signal.stft(noise, SR, nperseg=2048)
    k = np.clip(tt / sec, 0, 1)
    centre = 6000 * (1 - k) ** 1.6 + 220
    width = centre * 0.45
    gain = np.exp(-0.5 * ((f[:, None] - centre[None, :]) / width[None, :]) ** 2)
    gain += 0.12 * np.exp(-0.5 * ((f[:, None] - 0.5 * centre[None, :]) / width[None, :]) ** 2)
    _, out = signal.istft(Z * gain, SR, nperseg=2048)
    out = out[:n] if len(out) >= n else np.pad(out, (0, n - len(out)))
    out *= np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 0.8
    chimes = np.zeros(n)
    for i, (f, at) in enumerate(((1760, 0.3), (1318.5, 0.9), (1975.5, 1.6), (1174.7, 2.4), (1568, 3.1))):
        tt = np.clip(t - at, 0, None)
        chimes += np.sin(2 * np.pi * f * tt) * np.exp(-tt * 2.2) * np.clip(tt * 150, 0, 1) * (0.6 + 0.4 * rng.random())
    sub = np.sin(2 * np.pi * 48 * t) * np.sin(np.pi * t / sec) * 0.5
    x = norm(out) * 0.7 + norm(chimes) * 0.18 + sub * 0.35
    return norm(fade(x, 0.08, 0.6))

def crack_variant(seed, sec):
    t = t_axis(sec)
    n = len(t)
    rng = np.random.default_rng(seed)
    x = crackle(n, seed, rng.uniform(35, 60), bright=rng.uniform(3000, 6000)) * np.exp(-t * rng.uniform(4, 8))
    f = rng.uniform(1400, 2600)
    zap = np.sin(sweep(f, f * 0.45, t)[0]) * np.exp(-t * 14) * 0.5
    snap = np.zeros(n)
    L = int(0.008 * SR)
    snap[:L] = rng.normal(size=L) * np.exp(-np.linspace(0, 4, L))
    return norm(fade(norm(x) * 0.8 + norm(zap) * 0.35 + hp(snap, 1500) * 0.9, 0.001, 0.05))

def shutdown():
    sec = 3.5
    t = t_axis(sec)
    phs, _ = sweep(330, 42, t, 0.55)
    whine = sum(w * np.sin(k * phs) for k, w in ((1, 1.0), (2, 0.45), (3, 0.25)))
    whine *= np.exp(-t * 0.7)
    clunk = np.zeros(len(t))
    at = int(2.7 * SR)
    L = int(0.25 * SR)
    clunk[at:at + L] = lp(np.random.default_rng(41).normal(size=L), 300) * np.exp(-np.linspace(0, 9, L))
    clunk[at:at + L] += np.sin(2 * np.pi * 70 * np.arange(L) / SR) * np.exp(-np.linspace(0, 7, L)) * 0.8
    cr = crackle(len(t), 42, 10.0) * np.exp(-t * 1.2)
    x = norm(whine) * 0.75 + norm(clunk) * 0.6 + norm(cr) * 0.2
    return norm(fade(x, 0.01, 0.2))

def write(out_dir, name, x):
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as f:
        wavfile.write(f.name, SR, (x * 32767).astype(np.int16))
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', f.name, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '5',
                        os.path.join(out_dir, name + '.ogg')], check=True)
        os.unlink(f.name)

def main(out_dir):
    os.makedirs(out_dir, exist_ok=True)
    sounds = {'destabilizer_hum': hum(), 'destabilizer_charge': charge(), 'destabilizer_ignite': ignite(),
              'destabilizer_pour': pour(), 'destabilizer_shutdown': shutdown(),
              'destabilizer_crackle1': crack_variant(51, 0.45), 'destabilizer_crackle2': crack_variant(52, 0.6),
              'destabilizer_crackle3': crack_variant(53, 0.35)}
    for k, v in sounds.items():
        write(out_dir, k, v)
        print(k, f"{len(v) / SR:.2f}s")

if __name__ == '__main__':
    main(sys.argv[1])
