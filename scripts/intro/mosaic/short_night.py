#!/usr/bin/env python3
"""N1: the short Night Portal version of L1 (Long run). Same oud and the same Rise-and-strike ending, the run cut
to about 1.3 s. Strike at HIT = 1.75 s in the file. For a 2.4 s Night Portal (the design scaled by 2400/3800) the
gold spark flares at 3200 * 2400/3800 = 2021 ms, so start the file 270 ms into the intro."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'long_sting.py')).read().split(chr(10) + 'if __name__ ==')[0].replace('HIT = 2.95', 'HIT = 1.75'))

def n1(path):
    m = Mix(6.0); t = .05
    line = [0, 2, 3, 4, 3, 4, 5, 6, 7]
    for i, k in enumerate(line):
        o(m, t, RAST[k], .62 + .03 * i, 1.3, slide=(-.5 if k in (2, 6) and i % 3 == 0 else 0), pan=-.3 + .06 * i, gain=.8)
        t += .13
    m.tremolo(t, hz(RAST[7]), HIT - t - .05, rate=17, gain=.45)
    m.add(HIT - .5, riser(.5, .45), .5)
    strike(m); m.reverb(.4, 3.6); m.save(path, 4.8)

if __name__ == '__main__':
    n1(f'{sys.argv[1]}/short-n1.wav'); print('n1')
