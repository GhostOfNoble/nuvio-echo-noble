#!/usr/bin/env python3
"""Two-hit Mosaic stings: a short first hit, then a longer, resonant second hit, on Mosaic's own instruments
(oud, frame drum, deep boom, gold bells). Original material. Second hit at HIT2 in the file."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'cinematic.py')).read().split(chr(10) + 'if __name__ ==')[0])
_t = open(os.path.join(_d, 'darbuka.py')).read().split(chr(10) + 'if __name__ ==')[0]
exec(chr(10).join(l for l in _t.splitlines() if not l.startswith('exec(')))

def chord(notes, dur=3.5, vel=1.0, spread=.012, decay=.9985, damp=None):
    """Oud strum as one array; damp (s) = the player's hand stops the strings after that long."""
    n = int(R * dur); out = np.zeros(n)
    for j, md in enumerate(notes):
        for d in (1, 1.002):
            s = pluck(hz(md) * d, dur, bright=.72, vel=vel, decay=decay)
            i = int((j * spread + (d - 1) * 4) * R); out[i:] += s[:n - i]
    if damp:
        t = np.arange(n) / R; out *= np.where(t < damp, 1, np.exp(-(t - damp) * 28))
    return out / len(notes)

def big(m, at, notes, boom=1.0, hall_bell=True):
    m.add(at, chord(notes), 1.6)
    o(m, at + .03, 69, .8, 3.5, decay=.9985, gain=.35, pan=.3); o(m, at + .05, 74, .75, 3.5, decay=.9985, gain=.3, pan=-.3)
    m.add(at, subboom(4.0, 66, 34, 1.0), .8 * boom)
    if hall_bell: m.add(at, bell(hz(86), 3.5, .07), 1, .3)

def t1(path):
    """T1 Oud pair: a short, damped low strum, then the full ringing strike with the boom."""
    m = Mix(6.0); h1, h2 = .10, .44
    m.add(h1, chord([38, 45, 50], 1.0, .9, damp=.18), 2.6)
    m.add(h1, subboom(.6, 60, 40, .6) * np.exp(-np.arange(int(R * .6)) / R * 6), .5)
    big(m, h2, [38, 45, 50, 57, 62])
    m.reverb(.42, 3.6); m.save(path, 4.6)

def t2(path):
    """T2 Drum then oud: a deep frame-drum hit, then the oud strike with the boom."""
    m = Mix(6.0); h1, h2 = .10, .46
    m.add(h1, dum(1.0), 1.4); m.add(h1, subboom(.7, 58, 38, .7) * np.exp(-np.arange(int(R * .7)) / R * 5), .6)
    big(m, h2, [38, 45, 50, 57, 62]); m.add(h2, dum(1.0, True), .6)
    m.reverb(.42, 3.6); m.save(path, 4.6)

def t3(path):
    """T3 Rising pair: the first hit on the fifth (A), the second lifts to the home note (D) and rings. Warmer, a welcome."""
    m = Mix(6.0); h1, h2 = .10, .42
    m.add(h1, chord([45, 52, 57], 1.0, .9, damp=.2), 2.6)
    m.add(h1, subboom(.6, 64, 45, .5) * np.exp(-np.arange(int(R * .6)) / R * 6), .45)
    big(m, h2, [38, 50, 57, 62, 66])
    m.reverb(.4, 3.4); m.save(path, 4.6)

def t4(path):
    """T4 Deep pair: both hits low and heavy, a longer gap, the second huge with a long hall. The most cinematic."""
    m = Mix(6.0); h1, h2 = .10, .55
    m.add(h1, chord([38, 45, 50], 1.2, 1.0, damp=.26), 2.4); m.add(h1, dum(1.0), .6)
    m.add(h1, subboom(1.0, 56, 36, .8) * np.exp(-np.arange(int(R * 1.0)) / R * 4), .7)
    big(m, h2, [38, 45, 50, 57], boom=1.15); m.add(h2, dum(1.0, True), .6)
    m.reverb(.5, 4.4); m.save(path, 4.8)

if __name__ == '__main__':
    for n, fn in [('t1', t1), ('t2', t2), ('t3', t3), ('t4', t4)]:
        fn(f'{sys.argv[1]}/twohit-{n}.wav'); print(n)
