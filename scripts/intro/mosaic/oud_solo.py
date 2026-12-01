#!/usr/bin/env python3
"""Oud on its own, in the bright Rast style of B2 (the one Nabil liked). No pad, no bells, no drums."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'gold.py')).read().split(chr(10) + 'if __name__ ==')[0].replace("exec(open(os.path.join(_d, 'oud.py'))", "exec(open(os.path.join(_d, 'oud.py'))"))
RAST = [50, 52, 53.5, 55, 57, 59, 60.5, 62]

def o(m, at, md, vel=.75, dur=2.2, slide=0, pan=0, gain=.45, decay=.996):
    m.add(at, pluck(hz(md), dur, bright=.75, vel=vel, slide=slide, decay=decay), gain, pan)

def r1(path):
    """R1 B2 with the oud alone: the same notes, nothing else."""
    m = Mix(6.0)
    grace(m, .15, RAST[0], 48, vel=.7, pan=-.2)
    for i, (at, k) in enumerate([(.55, 1), (.75, 2), (1.0, 3), (1.5, 4)]):
        o(m, at, RAST[k], .7 + .05 * i, slide=(-.5 if k == 2 else 0), pan=-.1 + .1 * i)
    m.tremolo(1.75, hz(RAST[4]), .7, rate=16, gain=.3)
    grace(m, 2.55, RAST[5], RAST[4], vel=.7); o(m, 2.8, RAST[6], .7, 1.5, slide=-.5)
    o(m, 3.15, RAST[7], .95, 2.6, decay=.998, gain=.5); o(m, 3.15, 57, .6, 2.6, decay=.998, gain=.35, pan=-.2)
    m.reverb(.22, 1.7); m.save(path, 4.6)

def r2(path):
    """R2 Oud flourish: a freer, busier solo line, quick turns around each note as it climbs, tremolo at the top."""
    m = Mix(6.0); t = .12
    run = [(0, .7), (1, .6), (0, .55), (2, .7), (3, .75), (2, .55), (3, .65), (4, .85),
           (5, .7), (4, .6), (5, .7), (6, .75), (7, .9)]
    for i, (k, v) in enumerate(run):
        o(m, t, RAST[k], v, 1.6, slide=(-.5 if k in (2, 6) and i % 2 else 0), pan=-.2 + .03 * i, gain=.42)
        t += .17 if i not in (3, 7, 11) else .26
    m.tremolo(t + .02, hz(RAST[7]), 3.1 - t - .02, rate=17, gain=.28)
    o(m, 3.15, RAST[7] + 7, .9, 2.6, decay=.998, gain=.45, pan=.15); o(m, 3.15, RAST[7], .8, 2.6, decay=.998, gain=.45, pan=-.15)
    o(m, 3.15, 50, .6, 2.6, decay=.998, gain=.3)
    m.reverb(.22, 1.7); m.save(path, 4.6)

def r3(path):
    """R3 Two ouds: the same tune played together by two ouds, one an octave lower, in a gentle 6/8 strum."""
    m = Mix(6.0); e = .15; t = .15
    seq = [0, 2, 3, 4, 3, 4, 5, 4, 5, 6, 7, 6]
    for i, k in enumerate(seq):
        o(m, t, RAST[k], .7 + .02 * i, 1.6, pan=.25, gain=.38)
        o(m, t + .012, RAST[k] - 12, .6 + .02 * i, 1.6, pan=-.25, gain=.34)
        if i % 3 == 0: o(m, t + e * .5, RAST[k] - 12, .35, .8, pan=-.25, gain=.25)   # the lilt
        t += e * (2 if i % 3 == 2 else 1)
    m.tremolo(t, hz(RAST[7]), 3.1 - t, rate=16, gain=.25) if t < 3.0 else None
    o(m, 3.15, RAST[7], .95, 2.6, decay=.998, gain=.5, pan=.2); o(m, 3.15, RAST[4], .75, 2.6, decay=.998, gain=.4, pan=-.2)
    o(m, 3.15, 50, .6, 2.6, decay=.998, gain=.3)
    m.reverb(.22, 1.7); m.save(path, 4.6)

def r4(path):
    """R4 Short sting: a quick rising oud run into the high D (about 1.5 s)."""
    m = Mix(4.0)
    for i, k in enumerate([0, 2, 3, 4, 5, 6]):
        o(m, .08 + i * .1, RAST[k], .65 + .05 * i, 1.4, pan=-.2 + .08 * i, gain=.42)
    o(m, .7, RAST[7], .95, 2.4, decay=.998, gain=.5); o(m, .7, 57, .65, 2.4, decay=.998, gain=.35, pan=-.2)
    m.tremolo(.75, hz(RAST[7]), .5, rate=17, gain=.18, crescendo=False)
    m.reverb(.22, 1.7); m.save(path, 2.8)

if __name__ == '__main__':
    for n, fn in [('r1', r1), ('r2', r2), ('r3', r3), ('r4', r4)]:
        fn(f'{sys.argv[1]}/option-{n}.wav'); print(n)
