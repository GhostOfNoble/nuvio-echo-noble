#!/usr/bin/env python3
"""Cinematic takes on R4 Short sting: deeper low end, a big resonant hall and longer ring, so the hit 'resonates'.
Original material (oud in Rast notes), not modelled on any other brand's logo."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'oud_solo.py')).read().split(chr(10) + 'if __name__ ==')[0])

def subboom(dur=3.5, f0=62, f1=36, vel=1.0):
    t = np.arange(int(R * dur)) / R; f = f1 + (f0 - f1) * np.exp(-t * 7)
    s = np.sin(2 * np.pi * np.cumsum(f) / R) * np.exp(-t * 1.3)
    s += .3 * np.tanh(2.5 * s) + .15 * np.sin(2 * np.pi * np.cumsum(f * 2) / R) * np.exp(-t * 2)
    return vel * s * np.minimum(1, t / .006)

def riser(dur=.7, vel=.5):
    """A soft swell into the hit: filtered noise and a rising tone, getting louder."""
    t = np.arange(int(R * dur)) / R
    n = rng.normal(0, 1, len(t)); n = reson(n, 900, 1.5) * .5 + reson(n, 2400, 2) * .3
    f = 200 + 500 * (t / dur) ** 2
    tone = .3 * np.sin(2 * np.pi * np.cumsum(f) / R)
    return vel * (n + tone) * (t / dur) ** 2.5

def strum(m, at, notes, gain=.45, vel=1.0, spread=.018, decay=.9985, pan=0):
    for j, md in enumerate(notes):
        for d in (1, 1.002):
            m.add(at + j * spread + (d - 1) * 4, pluck(hz(md) * d, 3.5, bright=.72, vel=vel, decay=decay), gain, pan + (-.3 if d == 1 else .3))

def run(m, start=.08, step=.1, vel=.65):
    for i, k in enumerate([0, 2, 3, 4, 5, 6]):
        o(m, start + i * step, RAST[k], vel + .05 * i, 1.4, pan=-.3 + .12 * i, gain=.42)
    return start + 6 * step

def c1(path):
    """C1 Big hall: R4 as is, plus a deep low boom and the low octave on the hit, in a large, long hall."""
    m = Mix(6.0); hit = run(m) + .02
    o(m, hit, RAST[7], .95, 3.5, decay=.9985, gain=.5); o(m, hit, 57, .7, 3.5, decay=.9985, gain=.38, pan=-.25)
    strum(m, hit, [38, 45, 50], .35, .9)
    m.add(hit, subboom(), .7)
    m.tremolo(hit + .05, hz(RAST[7]), .5, rate=17, gain=.16, crescendo=False)
    m.reverb(.45, 4.2); m.save(path, 4.8)

def c2(path):
    """C2 Rise and strike: a swell rises under the run, then a wide, heavy oud strike with boom and a long ringing tail."""
    m = Mix(6.0)
    m.add(.05, riser(.75, .45), .5)
    hit = run(m, .12, .1, .6) + .03
    strum(m, hit, [38, 45, 50, 57, 62], .42, 1.0)
    o(m, hit + .03, 69, .8, 3.5, decay=.9985, gain=.35, pan=.3); o(m, hit + .05, 74, .75, 3.5, decay=.9985, gain=.3, pan=-.3)
    m.add(hit, subboom(4.0, 66, 34, 1.0), .8)
    m.add(hit, bell(hz(86), 3.5, .07), 1, .3)
    m.reverb(.5, 4.5); m.save(path, 5.0)

def c3(path):
    """C3 Deep strike: no run. Two slow, huge low oud strikes (low D then a lifted A), each with a deep boom, ringing out."""
    m = Mix(6.0)
    strum(m, .1, [38, 45, 50], .45, .85, spread=.03)
    m.add(.1, subboom(2.0, 58, 36, .65), .55)
    strum(m, .85, [45, 50, 57, 62], .48, 1.0, spread=.025)
    o(m, .9, 69, .85, 3.5, decay=.9988, gain=.38, pan=.25)
    m.add(.85, subboom(4.0, 64, 34, 1.0), .8)
    m.tremolo(.95, hz(74), .6, rate=17, gain=.12, crescendo=False)
    m.reverb(.5, 4.5); m.save(path, 5.0)

if __name__ == '__main__':
    for n, fn in [('c1', c1), ('c2', c2), ('c3', c3)]:
        fn(f'{sys.argv[1]}/option-{n}.wav'); print(n)
