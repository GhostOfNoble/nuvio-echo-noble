#!/usr/bin/env python3
"""Longer oud run followed by the Rise-and-strike ending (C2), timed to the real intros.
The strike sits at HIT = 2.95 s in the file. Start the file 250 ms into the Night Portal (strike on the gold
spark at 3.2 s) and 200 ms into the launch Portal (strike as the logo flies out at 3.15 s)."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'cinematic.py')).read().split(chr(10) + 'if __name__ ==')[0])
HIT = 2.95

def strike(m):
    strum(m, HIT, [38, 45, 50, 57, 62], .42, 1.0)
    o(m, HIT + .03, 69, .8, 3.5, decay=.9985, gain=.35, pan=.3); o(m, HIT + .05, 74, .75, 3.5, decay=.9985, gain=.3, pan=-.3)
    m.add(HIT, subboom(4.0, 66, 34, 1.0), .8)
    m.add(HIT, bell(hz(86), 3.5, .07), 1, .3)

def l1(path):
    """L1 Long run: a flowing oud line that climbs and turns for ~2 s, a tremolo at the top, the swell, the strike."""
    m = Mix(7.0); t = .05
    line = [0, 1, 2, 1, 2, 3, 4, 3, 4, 5, 4, 5, 6, 5, 6, 7]
    for i, k in enumerate(line):
        o(m, t, RAST[k], .6 + .02 * i, 1.4, slide=(-.5 if k in (2, 6) and i % 3 == 0 else 0), pan=-.3 + .04 * i, gain=.8)
        t += .15 if i % 4 != 3 else .2            # a small lift every four notes, no gaps
    m.tremolo(t, hz(RAST[7]), HIT - t - .05, rate=17, gain=.45)
    m.add(HIT - .75, riser(.75, .45), .5)
    strike(m); m.reverb(.4, 3.6); m.save(path, 6.4)

def l2(path):
    """L2 On the cues: each part of the phrase follows the picture (night-portal times minus 0.25 s)."""
    m = Mix(7.0)
    for i, k in enumerate([0, 1, 2, 3, 4, 5]):        # the gold line draws (0-1.0 s in the intro)
        o(m, .02 + i * .12, RAST[k], .6 + .04 * i, 1.4, pan=-.3 + .1 * i, gain=.8)
    m.tremolo(.8, hz(RAST[4]), .6, rate=16, gain=.45)  # the squares turn and lock (1.05-1.7 s)
    o(m, 1.45, RAST[7], .85, 2.0, gain=.8); o(m, 1.45, RAST[0], .55, 2.0, gain=.5, pan=-.2)   # play button pops
    grace(m, 1.75, RAST[5], RAST[4], gain=.8, vel=.75)          # the glint (2.0 s)
    for i, k in enumerate([4, 5, 6, 7]):              # climbing into the close (2.0-2.55 s)
        o(m, 1.95 + i * .1, RAST[k], .65 + .05 * i, 1.2, pan=.2 - .1 * i, gain=.75)
    m.tremolo(2.4, hz(RAST[7]), .5, rate=18, gain=.42)
    m.add(HIT - .7, riser(.7, .45), .5)               # the star closes (2.55-3.3 s)
    strike(m); m.reverb(.4, 3.6); m.save(path, 6.4)

if __name__ == '__main__':
    for n, fn in [('l1', l1), ('l2', l2)]:
        fn(f'{sys.argv[1]}/long-{n}.wav'); print(n)
