#!/usr/bin/env python3
"""Mosaic sound sketches: synthesised oud (Karplus-Strong + body resonance), no samples.
Timed to the Night Portal mock: star draws 0-1.0 s, locks/rotates 1.05-1.7, fills 1.5,
play pops 1.75, glint 2.0, closes 2.55-3.3, gold spark 3.15-3.85, black at 3.6."""
import sys, numpy as np, wave
R = 44100
rng = np.random.default_rng(7)

def hz(midi): return 440.0 * 2 ** ((midi - 69) / 12)

def pluck(f, dur=2.5, bright=0.6, decay=0.996, vel=1.0, slide=0.0):
    """One oud string: KS with a bright attack, fretless slide from f*(2**(slide/12))."""
    n = int(R * dur)
    P = R / f
    Pi = int(P)
    frac = P - Pi
    buf = rng.uniform(-1, 1, Pi + 2)
    # pick position (risha near the bridge): comb, then soften
    k = max(1, int(Pi * 0.13)); buf[k:] -= 0.8 * buf[:-k]
    for _ in range(int((1 - bright) * 6)): buf[1:] = 0.5 * (buf[1:] + buf[:-1])
    y = np.zeros(n + Pi + 2); y[:Pi + 2] = buf
    # time-varying period for slides (sample loop; short notes so it's fine)
    s0 = 2 ** (slide / 12.0)
    for i in range(Pi + 2, n + Pi + 2):
        t = (i - Pi) / R
        g = s0 + (1 - s0) * min(1.0, t / 0.09) if slide else 1.0
        p = P / g
        ip = int(p); fr = p - ip
        a = y[i - ip]; b = y[i - ip - 1]
        y[i] = decay * (0.5 * ((1 - fr) * a + fr * b) + 0.5 * ((1 - fr) * y[i - ip - 1] + fr * y[i - ip - 2]))
    out = y[Pi + 2:]
    # body: short resonant filters (oud bowl ~ 110, 230, 420 Hz)
    out = out + 0.35 * reson(out, 110, 8) + 0.25 * reson(out, 230, 10) + 0.12 * reson(out, 420, 12)
    env = np.minimum(1, np.arange(n) / (0.002 * R))
    return vel * out * env / (np.abs(out).max() + 1e-9)

def reson(x, f, q):
    w = 2 * np.pi * f / R; r = np.exp(-w / (2 * q))
    a1, a2 = -2 * r * np.cos(w), r * r
    y = np.zeros_like(x)
    for i in range(2, len(x)): y[i] = x[i] - x[i - 2] - a1 * y[i - 1] - a2 * y[i - 2]
    return y / (np.abs(y).max() + 1e-9)

def bell(f, dur=2.5, vel=0.3):
    t = np.arange(int(R * dur)) / R
    s = sum(a * np.sin(2 * np.pi * f * m * t) * np.exp(-t * d) for m, a, d in [(1, 1, 2.2), (2.76, .4, 4), (5.4, .2, 7), (8.9, .08, 10)])
    return vel * s * np.minimum(1, t / 0.003)

def drum(kind, vel=0.6):
    """Bendir / darbuka: 'dum' low, 'tek' high."""
    t = np.arange(int(R * 0.8)) / R
    if kind == 'dum':
        f = 75 + 60 * np.exp(-t * 30)
        s = np.sin(2 * np.pi * np.cumsum(f) / R) * np.exp(-t * 7) + 0.15 * rng.uniform(-1, 1, len(t)) * np.exp(-t * 25)
        s = s + 0.25 * np.sin(2 * np.pi * 190 * t) * np.exp(-t * 11)  # frame-drum skin
    else:
        s = rng.uniform(-1, 1, len(t)) * np.exp(-t * 45); s = np.diff(s, prepend=0) * 0.6 + 0.4 * np.sin(2 * np.pi * 620 * t) * np.exp(-t * 35)
    return vel * s

def drone(f, dur, vel=0.12, swell=0.8):
    t = np.arange(int(R * dur)) / R
    s = sum(np.sin(2 * np.pi * f * m * t + rng.uniform(0, 6)) / m ** 1.4 for m in range(1, 7))
    s += 0.6 * sum(np.sin(2 * np.pi * f * 1.003 * m * t) / m ** 1.6 for m in range(1, 5))
    env = np.minimum(1, t / swell) * np.minimum(1, (dur - t) / 0.6)
    return vel * s * env

class Mix:
    def __init__(self, length): self.L = np.zeros(int(R * length)); self.Rr = np.zeros(int(R * length))
    def add(self, at, s, gain=1.0, pan=0.0):
        i = int(at * R); s = s[:max(0, len(self.L) - i)]
        self.L[i:i + len(s)] += s * gain * np.sqrt((1 - pan) / 2) * 1.414
        self.Rr[i:i + len(s)] += s * gain * np.sqrt((1 + pan) / 2) * 1.414
    def tremolo(self, at, f, dur, rate=14, gain=0.5, pan=0.0, crescendo=True):
        """Risha tremolo: fast repeated plucks on one note."""
        n = int(dur * rate)
        for j in range(n):
            v = (0.45 + 0.55 * j / max(1, n - 1)) if crescendo else 1.0
            self.add(at + j / rate + rng.uniform(-.004, .004), pluck(f, 1.2, bright=.55 + .1 * (j % 2), vel=v), gain, pan)
    def reverb(self, wet=0.25, t60=2.2):
        n = int(R * t60); t = np.arange(n) / R
        out = []
        for ch, seed in ((self.L, 1), (self.Rr, 2)):
            ir = np.random.default_rng(seed).normal(0, 1, n) * np.exp(-6.9 * t / t60)
            ir[: int(.012 * R)] = 0; ir /= np.sqrt((ir ** 2).sum())
            m = len(ch) + n; F = 1 << int(np.ceil(np.log2(m)))
            w = np.fft.irfft(np.fft.rfft(ch, F) * np.fft.rfft(ir, F), F)[: len(ch)]
            out.append(ch + wet * w * 3)
        self.L, self.Rr = out
    def save(self, path, fade_to=None):
        if fade_to:
            i = int(fade_to * R); f = np.linspace(1, 0, len(self.L) - i) ** 2
            self.L[i:] *= f; self.Rr[i:] *= f
        peak = max(np.abs(self.L).max(), np.abs(self.Rr).max())
        st = np.tanh(1.8 * np.stack([self.L, self.Rr], 1) / peak) / np.tanh(1.8) * 0.89
        with wave.open(path, 'wb') as w:
            w.setnchannels(2); w.setsampwidth(2); w.setframerate(R)
            w.writeframes((st * 32767).astype('<i2').tobytes())

D2, D3 = 38, 50
# Hijaz on D: D Eb F# G A Bb C D
H = {'D': 50, 'Eb': 51, 'F#': 54, 'G': 55, 'A': 57, 'Bb': 58, 'C': 60, 'D4': 62, 'A2': 45, 'D2': 38}
# Kurd on D: D Eb F G A Bb C
K = {'D': 50, 'Eb': 51, 'F': 53, 'G': 55, 'A': 57, 'Bb': 58, 'C': 60, 'D4': 62}

def opt_a(path):
    """A Hijaz flourish: a rising phrase while the star draws, tremolo on the fill, low D to land."""
    m = Mix(6.0)
    m.add(0.0, drone(hz(D2), 5.2, .045, 1.2))
    for at, n, v in [(0.10, 'D', .7), (0.32, 'Eb', .6), (0.50, 'F#', .75), (0.70, 'G', .7), (0.95, 'A', .9)]:
        m.add(at, pluck(hz(H[n]), 2.2, vel=v, slide=(-1 if n == 'F#' else 0)), .5, -.15)
    m.add(1.50, pluck(hz(H['Bb']), 1.6, vel=.7), .45, .1)
    m.tremolo(1.62, hz(H['A']), 0.9, rate=15, gain=.33, pan=.1)
    m.add(2.55, pluck(hz(H['G']), 1.4, vel=.6), .45); m.add(2.75, pluck(hz(H['F#']), 1.4, vel=.6), .45)
    m.add(2.95, pluck(hz(H['Eb']), 1.6, vel=.65, slide=1), .45)
    m.add(3.15, pluck(hz(H['D']), 3.0, vel=1.0, decay=.998), .6); m.add(3.15, pluck(hz(H['D2']), 3.0, vel=.8, decay=.998), .5)
    m.add(3.15, bell(hz(86), 2.4, .12), 1, .3)
    m.reverb(.3); m.save(path, 4.6)

def opt_b(path):
    """B Gold spark: minimal. Three plucks, a short tremolo, a gold bell on the spark. Most subtle."""
    m = Mix(6.0)
    m.add(0.0, drone(hz(D2), 4.8, .03, 1.6))
    m.add(0.15, pluck(hz(H['A']), 2.5, vel=.8), .5, -.2)
    m.add(0.80, pluck(hz(H['F#']), 2.5, vel=.7, slide=-1), .5, 0)
    m.add(1.50, pluck(hz(H['Eb']), 2.5, vel=.75, slide=1), .5, .2)
    m.tremolo(1.75, hz(H['D']), 0.75, rate=16, gain=.3)
    for f, d in [(hz(86), 0), (hz(93), .06), (hz(98), .12)]: m.add(3.15 + d, bell(f, 2.5, .16), 1, .25)
    m.add(3.15, pluck(hz(H['D']), 3, vel=.8, decay=.998), .45)
    m.reverb(.35, 2.6); m.save(path, 4.6)

def opt_c(path):
    """C Oud and bendir: the same phrase with a soft frame drum (dum tek-tek dum)."""
    m = Mix(6.0)
    m.add(0.0, drone(hz(D2), 5.0, .035, 1.0))
    beat = 0.36
    pat = ['dum', None, 'tek', 'tek', 'dum', None, 'tek', None]
    for j in range(9):
        k = pat[j % 8]
        if k: m.add(0.1 + j * beat, drum(k, .55 if k == 'dum' else .35), .5, -.3 if k == 'tek' else 0)
    for at, n in [(0.10, 'D'), (0.46, 'Eb'), (0.64, 'F#'), (0.82, 'G'), (1.18, 'A'), (1.54, 'Bb'), (1.72, 'A'), (2.08, 'G'), (2.44, 'F#'), (2.80, 'Eb')]:
        m.add(at, pluck(hz(H[n]), 1.8, vel=.75), .45, .15)
    m.add(3.15, drum('dum', .8), .6); m.add(3.15, pluck(hz(H['D']), 3, vel=1, decay=.998), .6); m.add(3.15, pluck(hz(H['D2']), 3, vel=.8, decay=.998), .5)
    m.add(3.15, bell(hz(86), 2.2, .1), 1, .3)
    m.reverb(.22); m.save(path, 4.6)

def opt_d(path):
    """D Night: slower and lower in Kurd (darker), long reverb, cinematic."""
    m = Mix(6.0)
    m.add(0.0, drone(hz(D2), 5.4, .05, 1.6)); m.add(0.0, drone(hz(45), 5.4, .018, 2.0))
    for at, n, v in [(0.2, 'A', .8), (0.9, 'Bb', .7), (1.5, 'A', .8), (2.0, 'G', .6), (2.3, 'F', .65), (2.7, 'Eb', .7)]:
        m.add(at, pluck(hz(K[n] - 12), 2.8, bright=.45, vel=v, decay=.998, slide=(1 if n == 'Eb' else 0)), .55, -.1)
    m.add(3.15, pluck(hz(K['D'] - 12), 3.2, bright=.5, vel=1, decay=.999), .7)
    m.add(3.15, pluck(hz(K['A'] - 12), 3.2, bright=.5, vel=.6, decay=.999), .4, .2)
    m.add(3.2, bell(hz(81), 2.6, .1), 1, .35)
    m.reverb(.45, 3.2); m.save(path, 4.8)

if __name__ == '__main__':
    out = sys.argv[1]
    for name, fn in [('a', opt_a), ('b', opt_b), ('c', opt_c), ('d', opt_d)]:
        fn(f'{out}/option-{name}.wav'); print(name)
