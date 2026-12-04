#!/usr/bin/env python3
"""Two-hit stings, round 2: gentler, at the pitch the launch sound (L1) opens on (the oud's D around 147 Hz, before
its line climbs). Bright oud as in L1, doubled strings, no deep boom. Second hit at HIT2 in the file."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'twohit.py')).read().split(chr(10) + 'if __name__ ==')[0])

def note(md, dur=3.2, vel=.9, damp=None, decay=.9985):
    """One oud note on its pair of strings, bright like L1."""
    n = int(R * dur)
    s = pluck(hz(md), dur, bright=.75, vel=vel, decay=decay) + .8 * pluck(hz(md) * 1.0018, dur, bright=.75, vel=vel, decay=decay)
    if damp:
        t = np.arange(n) / R; s *= np.where(t < damp, 1, np.exp(-(t - damp) * 22))
    return s / 1.8

def first(m, at, md=50):
    m.add(at - .05, pluck(hz(md - 1), .4, bright=.8, vel=.35), .5)   # the little flick into the note, as in L1
    m.add(at, note(md, 1.0, .85, damp=.2), 1.0, -.1)

def p1(path):
    """P1 Same note twice: a short D, then a longer D with its octave ringing above."""
    m = Mix(5.0); h1, h2 = .10, .42
    first(m, h1)
    m.add(h2, note(50, 3.2, 1.0), 1.0, -.1); m.add(h2 + .015, note(62, 3.2, .6), .55, .2)
    m.tremolo(h2 + .25, hz(62), .6, rate=16, gain=.12, crescendo=False)
    m.reverb(.3, 2.6); m.save(path, 3.8)

def p2(path):
    """P2 D then up to A: the second, longer hit lifts a fifth. A welcome."""
    m = Mix(5.0); h1, h2 = .10, .42
    first(m, h1)
    m.add(h2, note(57, 3.2, 1.0), 1.0, .1); m.add(h2 + .015, note(50, 3.2, .7), .6, -.15)
    m.tremolo(h2 + .25, hz(69), .6, rate=16, gain=.1, crescendo=False)
    m.reverb(.3, 2.6); m.save(path, 3.8)

def p3(path):
    """P3 One step higher: the same idea at the high D the launch tremolo sits on."""
    m = Mix(5.0); h1, h2 = .10, .42
    first(m, h1, 62)
    m.add(h2, note(62, 3.2, 1.0), 1.0, -.1); m.add(h2 + .015, note(69, 3.2, .55), .45, .2)
    m.tremolo(h2 + .25, hz(74), .5, rate=17, gain=.1, crescendo=False)
    m.reverb(.3, 2.6); m.save(path, 3.8)

def p4(path):
    """P4 P1 with a little weight: a soft frame-drum touch and a warm low D under the second hit, no boom."""
    m = Mix(5.0); h1, h2 = .10, .42
    first(m, h1); m.add(h1, dum(.5), .25)
    m.add(h2, note(50, 3.2, 1.0), 1.0, -.1); m.add(h2 + .015, note(62, 3.2, .6), .55, .2)
    m.add(h2, note(38, 3.0, .7), .45); m.add(h2, dum(.7, True), .35)
    m.tremolo(h2 + .25, hz(62), .6, rate=16, gain=.12, crescendo=False)
    m.reverb(.32, 2.8); m.save(path, 3.8)

if __name__ == '__main__':
    for n, fn in [('p1', p1), ('p2', p2), ('p3', p3), ('p4', p4)]:
        fn(f'{sys.argv[1]}/twohit-{n}.wav'); print(n)
