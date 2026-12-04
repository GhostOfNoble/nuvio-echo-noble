#!/usr/bin/env python3
"""Two-hit stings, round 4: F1 and F4 with a quick snap between the hits (0.15 s instead of 0.32 s).
Hit 1 at 0.10 s, hit 2 at 0.25 s. In the re-timed intros: launch hit 1 = play button pops (1.60 s), hit 2 = MOSAIC
rises (1.75 s), so start the file 1500 ms in; short Night Portal hit 1 = play pops (1.106 s), hit 2 = the glint
(1.264 s), so start it 1006 ms in."""
import sys, os
_d = os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(_d, 'twohit2.py')).read().split(chr(10) + 'if __name__ ==')[0])
H1, H2 = .10, .25

def g1(path):
    """G1 = F1 snapped: a short high D, then straight into the low D, ringing."""
    m = Mix(4.5); first(m, H1, 62)
    m.add(H2, note(50, 3.0, 1.0), 1.0, -.1)
    m.reverb(.3, 2.4); m.save(path, 3.6)

def g2(path):
    """G2 = F4 snapped: G1 with the soft drum touch and the warm low note under the second hit."""
    m = Mix(4.5); first(m, H1, 62); m.add(H1, dum(.4), .2)
    m.add(H2, note(50, 3.0, 1.0), 1.0, -.1); m.add(H2, note(38, 2.8, .7), .45); m.add(H2, dum(.7, True), .35)
    m.reverb(.32, 2.6); m.save(path, 3.6)

if __name__ == '__main__':
    for n, fn in [('g1', g1), ('g2', g2)]:
        fn(f'{sys.argv[1]}/twohit-{n}.wav'); print(n)
