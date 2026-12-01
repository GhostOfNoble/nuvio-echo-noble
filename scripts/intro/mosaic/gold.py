#!/usr/bin/env python3
"""Gold Spark iterations that feel like a welcome, not an ending.
What made round 1 sound sad: phrases that fall and come to rest on the low root, in Hijaz/Kurd, with long dark tails.
These rise, end on an open, lifted note (the fifth or the high root) with bells climbing, and use brighter plucks
and shorter tails. Spark at 3.15 s, black at 3.6 s, as in the Night Portal mock."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'oud.py')).read().split("if __name__")[0])

def pad(notes, dur, vel=.05, swell=1.6, at_peak=None):
    """A soft warm chord that swells up, like doors opening."""
    t = np.arange(int(R * dur)) / R
    s = sum(sum(np.sin(2 * np.pi * hz(n) * k * t * (1 + .0015 * j)) / k ** 1.8 for k in range(1, 5)) for j, n in enumerate(notes))
    e = np.minimum(1, (t / swell) ** 1.5) * np.minimum(1, (dur - t) / .8)
    return vel * s * e

def bells_up(m, at, notes, gap=.07, vel=.15):
    for i, n in enumerate(notes):
        m.add(at + i * gap, bell(hz(n), 2.6, vel), 1, -.3 + .3 * i)

def grace(m, at, main, below, gain=.5, vel=.8, pan=0):
    """A quick ornament: the note below flicked into the main note (a very Arabic/Andalusi touch)."""
    m.add(at - .06, pluck(hz(below), .5, bright=.8, vel=vel * .45), gain, pan)
    m.add(at, pluck(hz(main), 2.4, bright=.78, vel=vel), gain, pan)

def qraqeb(vel=.5):
    """Gnawa metal castanets: a bright, inharmonic clack."""
    n = int(R * .12); t = np.arange(n) / R
    s = np.diff(rng.normal(0, 1, n), prepend=0) * np.exp(-t * 90)
    for f, a in [(2950, .5), (4720, .4), (6130, .3), (8400, .2)]:
        s += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) * np.exp(-t * 55)
    return vel * s * .6

def b_rising(path):
    """B+ Gold Spark, rising: B's three plucks turned upwards (D, F#, A), tremolo on the high D, bells climb."""
    m = Mix(6.0)
    m.add(0.0, pad([50, 57], 4.6, .03, 2.0))
    grace(m, .15, 50, 49, vel=.75, pan=-.2)
    grace(m, .80, 54, 52, vel=.8)
    grace(m, 1.50, 57, 55, vel=.85, pan=.2)
    m.tremolo(1.75, hz(62), .8, rate=16, gain=.3)
    bells_up(m, 3.15, [74, 78, 81, 86])
    m.add(3.15, pluck(hz(69), 2.5, bright=.8, vel=.8), .4, .1)
    m.reverb(.26, 1.9); m.save(path, 4.6)

def b_rast(path):
    """B Rast: the Rast mode (bright, with the 'in-between' quarter-tone note heard in Arab and Andalusi music). Rises to the fifth."""
    m = Mix(6.0)
    RAST = [50, 52, 53.5, 55, 57, 59, 60.5, 62]   # D E F#(half-flat) G A B C#(half-flat) D
    m.add(0.0, pad([50, 57, 62], 4.6, .028, 2.0))
    grace(m, .15, RAST[0], 48, vel=.7, pan=-.2)
    for i, (at, k) in enumerate([(.55, 1), (.75, 2), (1.0, 3), (1.5, 4)]):
        m.add(at, pluck(hz(RAST[k]), 2.2, bright=.75, vel=.7 + .05 * i, slide=(-.5 if k == 2 else 0)), .45, -.1 + .1 * i)
    m.tremolo(1.75, hz(RAST[4]), .7, rate=16, gain=.28)
    grace(m, 2.55, RAST[5], RAST[4], vel=.7); m.add(2.8, pluck(hz(RAST[6]), 1.5, bright=.75, vel=.7, slide=-.5), .42)
    m.add(3.15, pluck(hz(RAST[7]), 2.6, bright=.8, vel=.95, decay=.998), .5)
    m.add(3.15, pluck(hz(57), 2.6, bright=.7, vel=.6, decay=.998), .35, -.2)
    bells_up(m, 3.15, [74, 81, 86])
    m.reverb(.26, 1.9); m.save(path, 4.6)

def b_welcome(path):
    """B Welcome: warm and open (Ajam, the Arabic major mode), a chord swelling under it, plucks climbing to the high root."""
    m = Mix(6.0)
    m.add(0.0, pad([38, 50, 57, 62, 66], 4.4, .03, 2.6))
    for at, n, below in [(.15, 57, 55), (.6, 62, 61), (1.05, 66, 64), (1.5, 69, 67)]:
        grace(m, at, n, below, vel=.8, pan=(-.2 if n < 63 else .2))
    m.tremolo(1.75, hz(74), .8, rate=16, gain=.26)
    for at, n in [(2.55, 71), (2.75, 73), (2.95, 69)]:
        m.add(at, pluck(hz(n), 1.4, bright=.8, vel=.6), .38, .1)
    m.add(3.15, pluck(hz(74), 2.6, bright=.85, vel=.95, decay=.998), .5)
    bells_up(m, 3.15, [78, 81, 86, 90], gap=.06)
    m.reverb(.25, 1.9); m.save(path, 4.6)

def b_gnawa(path):
    """B Gnawa: Moroccan Gnawa groove (metal qraqeb castanets in a lilting triplet, a deep gimbri bass riff), bells on the spark."""
    m = Mix(6.0); beat = .5
    for b in range(6):
        t0 = .1 + b * beat
        for off, v in [(0, .7), (beat * 2 / 3 - .06, .35), (beat * 2 / 3, .55)]:   # long-short-long lilt
            m.add(t0 + off + rng.uniform(-.004, .004), qraqeb(v * (.6 + .4 * b / 5)), .5, (-.35 if off == 0 else .35))
    riff = [(0, 38), (.33, 38), (.5, 41), (.83, 43), (1.0, 45), (1.33, 43), (1.5, 41), (1.83, 43), (2.0, 45), (2.33, 48), (2.5, 50)]
    for at, n in riff:   # gimbri: deep, thumpy plucked bass
        m.add(.1 + at, pluck(hz(n), 1.0, bright=.35, vel=.9, decay=.993), .55, 0)
        m.add(.1 + at, drum('tek', .15), .25, 0)    # the thumb slap on the skin
    m.add(3.15, pluck(hz(50), 2.4, bright=.45, vel=.9, decay=.997), .5)
    m.add(3.15, qraqeb(.8), .5, -.3); m.add(3.2, qraqeb(.6), .5, .3)
    bells_up(m, 3.15, [74, 78, 81, 86])
    m.reverb(.2, 1.6); m.save(path, 4.6)

if __name__ == '__main__':
    for n, fn in [('b-rising', b_rising), ('b-rast', b_rast), ('b-welcome', b_welcome), ('b-gnawa', b_gnawa)]:
        fn(f'{sys.argv[1]}/option-{n}.wav'); print(n)
