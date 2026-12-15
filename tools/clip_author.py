"""
Rift Walk clip author (2.109): machine animation authored as Blender keyframes.

Each clip is a set of keyframes on named machine sections (see model_passes.py: destab_sections). Every section gets
six channels in its own local frame, applied after the node's own position and rotation:
    dx dy dz     translate (blocks)
    drx dry drz  rotate (radians, JOML rotateXYZ order, as the game does)
Keyframes are written into Blender F-curves with Blender's interpolation and easing (BACK, ELASTIC, EXPO, SINE,
BEZIER...), the curves are evaluated by Blender at every frame, and the baked samples are written into the model JSON
under "clips", which the game plays exactly. Clips can also carry plain curves (named 0..1 values over the clip) that
effects code reads instead of hand-written timing.

Usage:  python3 tools/clip_author.py MODEL_IN.json MODEL_OUT.json
"""
import math, json
import sys

import bpy

# frame, value, interpolation, easing   (easing applies to the segment that starts at this key)
K = lambda f, v, i='BEZIER', e='AUTO': (f, v, i, e)

CLIPS = {
    'rift_destabilizer': {
        # driven by the machine's shown strength 0..1 (frame = strength * 100): plays forward on start-up and
        # backward on shut-down, so the two always match. The beam fires at 34.
        'startup': {
            'frames': 101,
            'drive': 'strength',
            'keys': {},
            'curves': {},
        },
        # one-shot consequences, 20 frames a second from the moment they happen
        'stall': {'frames': 60, 'drive': 'time', 'keys': {}, 'curves': {}},
        'slam': {'frames': 50, 'drive': 'time', 'keys': {}, 'curves': {}},
        'drop': {'frames': 60, 'drive': 'time', 'keys': {}, 'curves': {}},
    },
}


def destab_stall():
    """Brown-out: the segments start to unclamp, jam half-open and judder, the core sputters, then all of it slumps."""
    keys = {}
    for i in range(8):
        ks = [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(4, 0.07, 'LINEAR')]
        f = 6
        while f < 34:
            ks.append(K(f, 0.07 + (0.03 if (f // 2 + i) % 2 else -0.025), 'LINEAR'))
            f += 2 + (i % 2)
        ks += [K(36, 0.06, 'BACK', 'EASE_IN'), K(40, -0.02, 'SINE', 'EASE_OUT'), K(44, 0.0, 'CONSTANT')]
        keys['seg_%d' % i] = {'dx': ks}
    core = [K(0, 0.0, 'LINEAR')]
    for j, f in enumerate(range(3, 33, 3)):
        core.append(K(f, (-0.08 if j % 2 else 0.05) * (1.0 - f / 40.0), 'LINEAR'))
    core += [K(35, -0.25, 'BOUNCE', 'EASE_OUT'), K(50, -0.05, 'SINE', 'EASE_IN_OUT'), K(59, 0.0, 'CONSTANT')]
    keys['core'] = {'dy': core}
    keys['gimbal_outer'] = {'drx': [K(0, 0.0, 'LINEAR'), K(8, 0.03, 'LINEAR'), K(14, -0.03, 'LINEAR'), K(20, 0.03, 'LINEAR'), K(26, -0.02, 'LINEAR'), K(36, 0.0, 'CONSTANT')]}
    curves = {'sputter': [K(0, 1.0, 'LINEAR'), K(6, 0.2, 'LINEAR'), K(9, 0.9, 'LINEAR'), K(14, 0.1, 'LINEAR'), K(17, 0.7, 'LINEAR'), K(24, 0.0, 'LINEAR'), K(26, 0.5, 'LINEAR'), K(32, 0.0, 'CONSTANT')]}
    return keys, curves


def destab_slam():
    """Cold slam: the whole frame takes a hit; the gimbal shudders hard and rings down, the legs squat, the drums jump."""
    keys = {
        'gimbal_outer': {'drx': [K(0, 0.0, 'LINEAR'), K(2, 0.14, 'ELASTIC', 'EASE_OUT'), K(40, 0.0, 'CONSTANT')],
                         'drz': [K(0, 0.0, 'LINEAR'), K(3, -0.12, 'ELASTIC', 'EASE_OUT'), K(40, 0.0, 'CONSTANT')]},
        'leg_left': {'dy': [K(0, 0.0, 'LINEAR'), K(2, -0.06, 'ELASTIC', 'EASE_OUT'), K(30, 0.0, 'CONSTANT')]},
        'leg_right': {'dy': [K(0, 0.0, 'LINEAR'), K(2, -0.06, 'ELASTIC', 'EASE_OUT'), K(30, 0.0, 'CONSTANT')]},
        'core': {'dy': [K(0, 0.0, 'LINEAR'), K(2, -0.3, 'ELASTIC', 'EASE_OUT'), K(40, 0.0, 'CONSTANT')]},
    }
    for k, name in enumerate(('cap_ne', 'cap_se', 'cap_sw', 'cap_nw')):
        keys[name] = {'dy': [K(0, 0.0, 'LINEAR'), K(2 + k, 0.12, 'BOUNCE', 'EASE_OUT'), K(14 + k, 0.0, 'CONSTANT')]}
    for i in range(8):
        keys['seg_%d' % i] = {'dx': [K(0, 0.0, 'LINEAR'), K(1, -0.04, 'ELASTIC', 'EASE_OUT'), K(20, 0.0, 'CONSTANT')]}
    return keys, {'shock': [K(0, 1.0, 'EXPO', 'EASE_OUT'), K(30, 0.0, 'CONSTANT')]}


def destab_drop():
    """Hard drop: the segments slam home, the core falls and bounces, the coil compresses, the frame shudders."""
    keys = {
        'core': {'dy': [K(0, 0.0, 'LINEAR'), K(5, -0.45, 'BOUNCE', 'EASE_OUT'), K(40, -0.1, 'SINE', 'EASE_IN_OUT'), K(59, 0.0, 'CONSTANT')]},
        'coil': {'dy': [K(0, 0.0, 'LINEAR'), K(4, -0.1, 'ELASTIC', 'EASE_OUT'), K(30, 0.0, 'CONSTANT')]},
        'gimbal_outer': {'drx': [K(0, 0.0, 'LINEAR'), K(3, -0.15, 'ELASTIC', 'EASE_OUT'), K(45, 0.0, 'CONSTANT')]},
    }
    for i in range(8):
        keys['seg_%d' % i] = {'dx': [K(0, 0.0, 'LINEAR'), K(1, 0.05, 'BACK', 'EASE_IN'), K(3 + 0.25 * i, -0.035, 'SINE', 'EASE_OUT'), K(9 + 0.25 * i, 0.0, 'CONSTANT')]}
    return keys, {'shock': [K(0, 1.0, 'EXPO', 'EASE_OUT'), K(40, 0.0, 'CONSTANT')]}


def destab_startup():
    keys = {}
    # 2.156 (owner: "why does destabilizer frame bounce when starting"): nothing in the start-up bounces any more. The
    # 2.109 clip gave the drums a BOUNCE settle, the ring segments an overshoot when they clamped, the core a spring
    # past its rest, the coil and gimbal an ELASTIC ring and the legs an ELASTIC squat into the floor. The moves stay
    # (drums lift and settle, segments unclamp and close, the core sinks under the load and comes back); each now
    # goes to its place once and stops. The legs and the gimbal do not move: a frame standing on the ground stands.
    # the capacitor drums charge one after another: each lifts and settles
    for k, name in enumerate(('cap_ne', 'cap_se', 'cap_sw', 'cap_nw')):
        f0 = 2 + 4 * k
        keys[name] = {'dy': [K(f0, 0.0, 'SINE', 'EASE_OUT'), K(f0 + 3, 0.14, 'SINE', 'EASE_IN_OUT'), K(f0 + 8, 0.0, 'CONSTANT')]}
    # the ring segments unclamp in sequence, sliding outward on their rails, hold, then close at ignition
    for i in range(8):
        f0 = 17 + 1.25 * i
        keys['seg_%d' % i] = {'dx': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'EXPO', 'EASE_OUT'), K(f0 + 6, 0.14, 'LINEAR'),
                                     K(33, 0.14, 'SINE', 'EASE_IN'), K(36, 0.0, 'CONSTANT')]}
    # the core sinks under the load, then comes back up to its rest as the beam fires
    keys['core'] = {'dy': [K(26, 0.0, 'SINE', 'EASE_IN'), K(33, -0.2, 'SINE', 'EASE_IN_OUT'), K(41, 0.0, 'CONSTANT')]}
    # the main coil compresses with it and comes back
    keys['coil'] = {'dy': [K(28, 0.0, 'SINE', 'EASE_IN'), K(33.5, -0.07, 'SINE', 'EASE_IN_OUT'), K(41, 0.0, 'CONSTANT')]}
    curves = {
        # how charged each drum looks (effects and glow read these)
        'cap_ne': [K(2, 0.0, 'SINE', 'EASE_OUT'), K(6, 1.0, 'CONSTANT')],
        'cap_se': [K(6, 0.0, 'SINE', 'EASE_OUT'), K(10, 1.0, 'CONSTANT')],
        'cap_sw': [K(10, 0.0, 'SINE', 'EASE_OUT'), K(14, 1.0, 'CONSTANT')],
        'cap_nw': [K(14, 0.0, 'SINE', 'EASE_OUT'), K(18, 1.0, 'CONSTANT')],
        # the strain the frame is under: rises through the unclamp, peaks just before the beam, drops when it fires
        'load': [K(0, 0.0, 'SINE', 'EASE_IN'), K(32, 1.0, 'EXPO', 'EASE_OUT'), K(38, 0.15, 'SINE', 'EASE_IN_OUT'), K(100, 0.0, 'CONSTANT')],
    }
    return keys, curves


def gen_precharge():
    """Coil pre-charge, driven by the charge 0..1: each stack's top lifts hard, overshoots and locks raised, in turn."""
    keys, curves = {}, {}
    for k in range(4):
        f0 = 4 + 24 * k
        keys['coiltop_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'SINE', 'EASE_OUT'), K(f0 + 9, 0.06, 'SINE', 'EASE_IN_OUT'), K(f0 + 18, 0.03, 'CONSTANT')]}
        keys['coil_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(f0 + 9, 0.0, 'LINEAR'), K(f0 + 10, -0.03, 'SINE', 'EASE_OUT'), K(f0 + 16, 0.0, 'CONSTANT')]}
        curves['coil_%d' % k] = [K(f0, 0.0, 'SINE', 'EASE_OUT'), K(f0 + 18, 1.0, 'CONSTANT')]
    return keys, curves


def gen_burst():
    """Coil burst: stack 0 is thrown up and comes down crooked, rocking; its neighbours flinch."""
    keys = {
        'coil_0': {'dy': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(4, 0.18, 'BOUNCE', 'EASE_OUT'), K(26, 0.0, 'CONSTANT')],
                   'drx': [K(0, 0.0, 'LINEAR'), K(4, 0.16, 'LINEAR'), K(10, 0.05, 'LINEAR'), K(16, 0.13, 'LINEAR'), K(24, 0.08, 'SINE', 'EASE_IN_OUT'), K(70, 0.08, 'SINE', 'EASE_IN_OUT'), K(79, 0.0, 'CONSTANT')],
                   'drz': [K(0, 0.0, 'LINEAR'), K(5, -0.11, 'LINEAR'), K(12, -0.03, 'LINEAR'), K(20, -0.07, 'SINE', 'EASE_IN_OUT'), K(70, -0.07, 'SINE', 'EASE_IN_OUT'), K(79, 0.0, 'CONSTANT')]},
        'coiltop_0': {'dy': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(3, 0.12, 'BOUNCE', 'EASE_OUT'), K(30, -0.03, 'SINE', 'EASE_IN_OUT'), K(70, -0.03, 'SINE', 'EASE_IN_OUT'), K(79, 0.0, 'CONSTANT')]},
    }
    for k in (1, 2, 3):
        keys['coil_%d' % k] = {'dy': [K(0, 0.0, 'LINEAR'), K(2 + k, 0.06, 'BOUNCE', 'EASE_OUT'), K(16 + k, 0.0, 'CONSTANT')]}
    return keys, {'flash': [K(0, 1.0, 'EXPO', 'EASE_OUT'), K(24, 0.0, 'CONSTANT')]}


def spire_align():
    """Lens alignment, driven 0..1: the two crown rings start out of place (drawn in toward each other) and turned against each other, wind in, slow, and
    click into line with a small overshoot."""
    keys = {
        'crown_a': {'dry': [K(0, 2.6, 'SINE', 'EASE_OUT'), K(88, -0.05, 'BACK', 'EASE_OUT'), K(96, 0.0, 'CONSTANT')],
                    'dy': [K(0, 0.45, 'SINE', 'EASE_IN_OUT'), K(84, 0.06, 'BACK', 'EASE_OUT'), K(92, 0.0, 'CONSTANT')]},
        'crown_b': {'dry': [K(0, -2.6, 'SINE', 'EASE_OUT'), K(88, 0.05, 'BACK', 'EASE_OUT'), K(96, 0.0, 'CONSTANT')],
                    'dy': [K(0, -0.45, 'SINE', 'EASE_IN_OUT'), K(84, -0.06, 'BACK', 'EASE_OUT'), K(92, 0.0, 'CONSTANT')]},
    }
    return keys, {'lock': [K(0, 0.0, 'CONSTANT'), K(88, 0.0, 'EXPO', 'EASE_OUT'), K(96, 1.0, 'CONSTANT')]}


def _h(i, j):
    """A repeatable pseudo-random number in -1..1."""
    x = math.sin(i * 127.1 + j * 311.7) * 43758.5453
    return (x - math.floor(x)) * 2.0 - 1.0


def gen_pumps():
    """Pump start, driven by coolant pressure 0..1: each housing kicks as its pump catches, shivers while pressure
    builds, and settles with a thunk when it is up."""
    keys = {}
    for i in range(4):
        f0 = 2 + 5 * i
        ks = [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'LINEAR'), K(f0 + 2, 0.07, 'ELASTIC', 'EASE_OUT'), K(f0 + 14, 0.0, 'LINEAR')]
        f = f0 + 16
        while f < 88:
            ks.append(K(f, 0.012 * _h(i, f) * (1.0 - f / 100.0), 'LINEAR'))
            f += 3
        ks += [K(90, 0.0, 'LINEAR'), K(93, -0.035, 'BOUNCE', 'EASE_OUT'), K(100, 0.0, 'CONSTANT')]
        keys['pumpbody_%d' % i] = {'dy': ks}
    return keys, {'pressure': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(100, 1.0, 'CONSTANT')]}


def _clamps(keys, fn):
    return  # 2.126: the clamp jaws were removed from the model
    for k in range(4):
        for j in range(4):
            keys['clamp_%d_%d' % (k, j)] = {'dx': fn(k, j)}


def gen_open():
    """
    The opening (2.121), driven 0..1 over twenty seconds, in four beats.
      Lock (frames 0-24): the clamp jaws drive in on each stack in turn; the stack takes the thud.
      Feed (25-68): each stack top lifts a little as the energy passes through it, one after another.
      Suspend (69-96): nothing moves. The machine holds its charge, still and quiet (the hush is in the effects).
      Release (97-100): the rift tears open.
    2.123: no part leaves its seat. The head is bolted into its mount and the stack tops stay on their stacks.
    """
    keys = {}
    _clamps(keys, lambda k, j: [K(0, 0.0, 'CONSTANT'), K(2 + 5 * k + 0.5 * j, 0.0, 'EXPO', 'EASE_IN'), K(5 + 5 * k + 0.5 * j, -0.2, 'CONSTANT'), K(100, -0.2, 'CONSTANT')])
    for k in range(4):
        lock = 5 + 5 * k
        feed = 28 + 10 * k
        keys['coil_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(lock, 0.0, 'LINEAR'), K(lock + 1, -0.035, 'BOUNCE', 'EASE_OUT'), K(lock + 8, 0.0, 'CONSTANT'), K(100, 0.0, 'CONSTANT')]}
        # 2.123: nothing floats. The top only dips a hair as the charge passes through it
        keys['coiltop_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(feed, 0.0, 'SINE', 'EASE_OUT'), K(feed + 3, -0.02, 'SINE', 'EASE_IN_OUT'), K(feed + 10, 0.0, 'CONSTANT'), K(100, 0.0, 'CONSTANT')]}
    return keys, {'lock': [K(0, 0.0, 'CONSTANT'), K(88, 0.0, 'EXPO', 'EASE_OUT'), K(96, 1.0, 'CONSTANT')]}


def _h(i, j):
    """A repeatable pseudo-random number in -1..1."""
    x = math.sin(i * 127.1 + j * 311.7) * 43758.5453
    return (x - math.floor(x)) * 2.0 - 1.0


def gen_pumps():
    """Pump start, driven by coolant pressure 0..1: each housing kicks as its pump catches, shivers while pressure
    builds, and settles with a thunk when it is up."""
    keys = {}
    for i in range(4):
        f0 = 2 + 5 * i
        ks = [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'LINEAR'), K(f0 + 2, 0.07, 'ELASTIC', 'EASE_OUT'), K(f0 + 14, 0.0, 'LINEAR')]
        f = f0 + 16
        while f < 88:
            ks.append(K(f, 0.012 * _h(i, f) * (1.0 - f / 100.0), 'LINEAR'))
            f += 3
        ks += [K(90, 0.0, 'LINEAR'), K(93, -0.035, 'BOUNCE', 'EASE_OUT'), K(100, 0.0, 'CONSTANT')]
        keys['pumpbody_%d' % i] = {'dy': ks}
    return keys, {'pressure': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(100, 1.0, 'CONSTANT')]}


def _clamps(keys, fn):
    return  # 2.126: the clamp jaws were removed from the model
    for k in range(4):
        for j in range(4):
            keys['clamp_%d_%d' % (k, j)] = {'dx': fn(k, j)}


def gen_hold():
    """Rift held open, a loop: clamped, the head and stack tops hanging and breathing slowly, each on its own beat."""
    keys = {}
    _clamps(keys, lambda k, j: [K(0, -0.2, 'CONSTANT'), K(80, -0.2, 'CONSTANT')])
    for k in range(4):
        keys['coiltop_%d' % k] = {'dy': [K(f, 0.004 * math.sin(f / 80.0 * 2 * math.pi * 4 + k * 1.57), 'LINEAR') for f in range(0, 81, 2)]}
    return keys, {}


def gen_close():
    """
    The wind-down, driven 0..1 over eight seconds: the head sinks and settles first, the stack tops come down one
    after another (each landing with a small bounce, the stack taking it), and last of all the clamps let go.
    """
    keys = {}
    _clamps(keys, lambda k, j: [K(0, -0.2, 'CONSTANT'), K(84 + 3 * k + 0.5 * j, -0.2, 'BACK', 'EASE_OUT'), K(90 + 3 * k + 0.5 * j, 0.0, 'CONSTANT'), K(100, 0.0, 'CONSTANT')])
    for k in range(4):
        f0 = 30 + 12 * k
        keys['coiltop_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'SINE', 'EASE_IN'), K(f0 + 9, -0.03, 'BOUNCE', 'EASE_OUT'), K(f0 + 18, -0.03, 'CONSTANT'), K(100, -0.03, 'CONSTANT')]}
        keys['coil_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(f0 + 9, 0.0, 'LINEAR'), K(f0 + 10, -0.025, 'BOUNCE', 'EASE_OUT'), K(f0 + 17, 0.0, 'CONSTANT'), K(100, 0.0, 'CONSTANT')]}
    return keys, {}


def gen_estop():
    """
    Emergency stop (2.122), a one-shot laid over whatever the cycle is doing: the head drops hard onto its seat, the
    stack tops slam down, every stack takes the jolt and rings, and it all eases back as the ordinary wind-down
    catches up. Starts and ends at rest.
    """
    keys = {}
    for k in range(4):
        keys['coiltop_%d' % k] = {'dy': [K(0, 0.0, 'EXPO', 'EASE_IN'), K(2 + k, -0.03, 'BOUNCE', 'EASE_OUT'), K(20, -0.025, 'SINE', 'EASE_IN_OUT'), K(62, 0.0, 'CONSTANT'), K(79, 0.0, 'CONSTANT')]}
        keys['coil_%d' % k] = {'drz': [K(0, 0.0, 'LINEAR')] + [K(f, 0.03 * _h(k + 31, f) * (1.0 - f / 26.0), 'LINEAR') for f in range(2, 26, 2)] + [K(26, 0.0, 'CONSTANT'), K(79, 0.0, 'CONSTANT')],
                               'dy': [K(0, 0.0, 'LINEAR'), K(3 + k, -0.04, 'BOUNCE', 'EASE_OUT'), K(18, 0.0, 'CONSTANT'), K(79, 0.0, 'CONSTANT')]}
    return keys, {}


def gen_strain():
    """
    Overload, driven by how far it has gone 0..1. Early: stack 1 starts to wander. Middle: the head shudders on its
    yokes and the tops jump. Late: every stack lifts off its seat against the clamps and the head and stacks lean
    toward the rift.
    """
    keys = {}
    for k in range(4):
        early = [K(f, 0.012 * _h(k, f) * (1.0 if k == 1 else 0.3) * min(1.0, f / 30.0), 'LINEAR') for f in range(0, 70, 3)]
        keys['coil_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(66 + 3 * k, 0.0, 'SINE', 'EASE_IN')] + [K(f, 0.01 + 0.05 * (f - 66) / 34.0 + 0.012 * _h(k + 3, f), 'LINEAR') for f in range(72 + 3 * k, 101, 3)],
                               'drz': early + [K(f, 0.02 * _h(k, f), 'LINEAR') for f in range(70, 101, 2)],
                               'drx': [K(0, 0.0, 'CONSTANT'), K(68, 0.0, 'SINE', 'EASE_IN_OUT'), K(100, -0.07, 'CONSTANT')]}
        keys['coiltop_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(34, 0.0, 'LINEAR')] + [K(f, 0.02 * abs(_h(k + 9, f)) * (f - 34) / 66.0, 'LINEAR') for f in range(36, 101, 2)]}
    return keys, {}


def gen_boil():
    """Boil-over, a loop: the stacks chatter and lean, the pump housings hop. Layered by weight as it worsens."""
    keys = {}
    for k in range(4):
        keys['coil_%d' % k] = {'drx': [K(f, 0.02 * _h(k, f) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 41, 2)],
                               'drz': [K(f, 0.02 * _h(k + 7, f) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 41, 2)]}
        keys['pumpbody_%d' % k] = {'dy': [K(f, 0.03 * abs(_h(k + 13, f)) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 41, 2)]}
    return keys, {}


def spire_pylons():
    """Pylon charge, driven 0..1: each mast dips under the load, springs up past its mark and rings down to a raised
    hold, one after another."""
    keys = {}
    for k in range(4):
        f0 = 3 + 24 * k
        keys['mast_%d' % k] = {'dy': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'SINE', 'EASE_IN_OUT'), K(f0 + 6, -0.22, 'SINE', 'EASE_IN_OUT'), K(f0 + 14, 0.36, 'SINE', 'EASE_IN_OUT'), K(f0 + 19, 0.2, 'SINE', 'EASE_IN_OUT'), K(f0 + 23, 0.25, 'CONSTANT')]}
    return keys, {}


def spire_iris():
    """The iris, driven 0..1: the eight petals peel open one after another round the crown, each overshooting and
    settling; closing runs it backward."""
    keys = {}
    for k in range(8):
        f0 = 2 + 8 * k
        keys['petal_%d' % k] = {'drx': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'SINE', 'EASE_IN_OUT'), K(f0 + 30, 1.29, 'SINE', 'EASE_IN_OUT'), K(f0 + 40, 1.2325, 'CONSTANT')]}
    return keys, {}


def destab_rattle():
    """Overload, a loop: the ring segments work loose on their rails, the drums hop, the legs shiver, the gimbal
    wobbles. Layered by weight, heavier as the countdown runs out."""
    keys = {}
    for i in range(8):
        keys['seg_%d' % i] = {'dx': [K(f, 0.05 * abs(_h(i, f)) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 41, 2)],
                              'drz': [K(f, 0.05 * _h(i + 20, f) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 41, 2)]}
    for k, name in enumerate(('cap_ne', 'cap_se', 'cap_sw', 'cap_nw')):
        keys[name] = {'dy': [K(f, 0.07 * abs(_h(k + 40, f)) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 41, 4)]}
    for k, leg in enumerate(('leg_left', 'leg_right')):
        keys[leg] = {'dy': [K(f, 0.012 * _h(k + 60, f) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 41, 2)]}
    keys['gimbal_outer'] = {'drx': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(10, 0.1, 'SINE', 'EASE_IN_OUT'), K(30, -0.1, 'SINE', 'EASE_IN_OUT'), K(40, 0.0, 'CONSTANT')],
                            'drz': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(7, -0.07, 'SINE', 'EASE_IN_OUT'), K(20, 0.08, 'SINE', 'EASE_IN_OUT'), K(33, -0.05, 'SINE', 'EASE_IN_OUT'), K(40, 0.0, 'CONSTANT')]}
    return keys, {}


def destab_vent():
    """VENT: every segment is thrown open at once and held while the strain dumps, the drums drop on their mounts, the
    core sags; then it all eases home."""
    keys = {'core': {'dy': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(8, -0.3, 'SINE', 'EASE_IN_OUT'), K(50, -0.25, 'SINE', 'EASE_IN_OUT'), K(79, 0.0, 'CONSTANT')]},
            'gimbal_outer': {'drx': [K(0, 0.0, 'LINEAR'), K(3, 0.12, 'ELASTIC', 'EASE_OUT'), K(50, 0.0, 'CONSTANT')]}}
    for i in range(8):
        keys['seg_%d' % i] = {'dx': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(4, 0.18, 'BOUNCE', 'EASE_OUT'), K(14, 0.16, 'LINEAR'), K(48 + i, 0.16, 'SINE', 'EASE_IN_OUT'), K(64 + i, 0.0, 'CONSTANT')]}
    for k, name in enumerate(('cap_ne', 'cap_se', 'cap_sw', 'cap_nw')):
        keys[name] = {'dy': [K(0, 0.0, 'LINEAR'), K(2 + k, -0.09, 'BOUNCE', 'EASE_OUT'), K(45, -0.07, 'SINE', 'EASE_IN_OUT'), K(70, 0.0, 'CONSTANT')]}
    return keys, {'steam': [K(0, 1.0, 'LINEAR'), K(40, 0.6, 'SINE', 'EASE_OUT'), K(70, 0.0, 'CONSTANT')]}


CLIPS['rift_generator'] = {
    'precharge': {'frames': 101, 'drive': 'coil charge', 'keys': {}, 'curves': {}},
    'burst': {'frames': 80, 'drive': 'time', 'keys': {}, 'curves': {}},
    'pumps': {'frames': 101, 'drive': 'coolant', 'keys': {}, 'curves': {}},
    'open': {'frames': 101, 'drive': 'opening charge', 'keys': {}, 'curves': {}},
    'hold': {'frames': 81, 'drive': 'time loop', 'keys': {}, 'curves': {}},
    'close': {'frames': 101, 'drive': 'closing', 'keys': {}, 'curves': {}},
    'strain': {'frames': 101, 'drive': 'overload', 'keys': {}, 'curves': {}},
    'estop': {'frames': 80, 'drive': 'time', 'keys': {}, 'curves': {}},
    'boil': {'frames': 41, 'drive': 'time loop', 'keys': {}, 'curves': {}},
}
CLIPS['rift_destabilizer']['rattle'] = {'frames': 41, 'drive': 'time loop', 'keys': {}, 'curves': {}}
CLIPS['rift_destabilizer']['vent'] = {'frames': 80, 'drive': 'time', 'keys': {}, 'curves': {}}
CLIPS['rift_spire'] = {'align': {'frames': 101, 'drive': 'alignment', 'keys': {}, 'curves': {}},
                       'pylons': {'frames': 101, 'drive': 'pylon charge', 'keys': {}, 'curves': {}},
                       'iris': {'frames': 101, 'drive': 'iris', 'keys': {}, 'curves': {}}}
# ---- 2.145: the Chrono Loom
def _lh(i, j):
    x = math.sin(i * 12.9898 + j * 78.233) * 43758.5453
    return 2.0 * (x - math.floor(x)) - 1.0


def loom_spin():
    """Driven by the spin 0..1 (frame = spin * 100), so spin-down is the same thing backward: the shuttles lean back
    hard as they are dragged up to speed and ease to a running lean, the core cradle lifts on the spindle."""
    keys = {}
    for k in range(4):
        keys['shuttle_%d' % k] = {'drz': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(28 + 4 * k, 0.38, 'SINE', 'EASE_IN_OUT'), K(100, 0.12, 'CONSTANT')]}
    keys['cradle'] = {'dy': [K(0, 0.0, 'CONSTANT'), K(20, 0.0, 'BACK', 'EASE_OUT'), K(70, 0.18, 'CONSTANT')]}
    curves = {'glow': [K(0, 0.0, 'SINE', 'EASE_IN'), K(100, 1.0, 'CONSTANT')]}
    return keys, curves


def loom_weave():
    """Driven by the weave 0..1: each shuttle in turn is thrown ahead along the track and drawn back (one pick each,
    twice round), the cradle turns an eighth, the threads are strung and twisted into the waist."""
    keys = {}
    for k in range(4):
        ks = [K(0, 0.0, 'CONSTANT')]
        for rnd in range(2):
            f = 6 + 10 * k + 40 * rnd
            ks += [K(f, 0.0, 'EXPO', 'EASE_OUT'), K(f + 5, 0.9, 'SINE', 'EASE_IN_OUT'), K(f + 16, 0.0, 'CONSTANT')]
        keys['shuttle_%d' % k] = {'dz': ks}
    keys['cradle'] = {'dry': [K(0, 0.0, 'CONSTANT'), K(10, 0.0, 'SINE', 'EASE_IN_OUT'), K(86, 0.7854, 'BACK', 'EASE_OUT'), K(100, 0.7854, 'CONSTANT')]}
    curves = {'warp': [K(0, 0.0, 'LINEAR'), K(60, 1.0, 'CONSTANT')],
              'twist': [K(0, 0.0, 'CONSTANT'), K(30, 0.0, 'SINE', 'EASE_IN_OUT'), K(88, 1.0, 'BACK', 'EASE_OUT'), K(100, 1.0, 'CONSTANT')]}
    return keys, curves


def loom_hold():
    """Holding the field, a loop: the cradle breathes, the shuttles rock against each other."""
    keys = {'cradle': {'dy': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(20, 0.05, 'SINE', 'EASE_IN_OUT'), K(60, -0.05, 'SINE', 'EASE_IN_OUT'), K(80, 0.0, 'CONSTANT')]}}
    for k in range(4):
        s = 1 if k % 2 == 0 else -1
        keys['shuttle_%d' % k] = {'drz': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(20, 0.06 * s, 'SINE', 'EASE_IN_OUT'), K(60, -0.06 * s, 'SINE', 'EASE_IN_OUT'), K(80, 0.0, 'CONSTANT')]}
    curves = {'pulse': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(40, 1.0, 'SINE', 'EASE_IN_OUT'), K(80, 0.0, 'CONSTANT')]}
    return keys, curves


def loom_relief():
    """The safety letting go: the shuttles brake (pitch forward and come level), the cradle drops and is caught,
    the pylons vent."""
    keys = {'cradle': {'dy': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(6, -0.22, 'ELASTIC', 'EASE_OUT'), K(40, 0.0, 'CONSTANT')]}}
    for k in range(4):
        keys['shuttle_%d' % k] = {'drz': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(8, -0.4, 'SINE', 'EASE_IN_OUT'), K(44, 0.0, 'CONSTANT')]}
    curves = {'vent': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(5, 1.0, 'SINE', 'EASE_IN_OUT'), K(59, 0.0, 'CONSTANT')]}
    return keys, curves


def loom_fail():
    """FAILURE. 0-20 it shudders; 20-45 the frame is dragged out of true: every pylon racks a different way, the crown
    is twisted round and pulled down, the upper ring drops and hangs askew; from 30 the shuttles are flung off the
    track one after another and fall to the platform; at 78 it snaps back, not all the way, and rings. The last frame is
    how the wreck stands until the Loom has recovered."""
    keys = {}
    rack = ((0.075, -0.05), (-0.05, -0.085), (-0.095, 0.04), (0.04, 0.07))
    for i, (rx, rz) in enumerate(rack):
        chans = {}
        for ch, amt, salt in (('drx', rx, 0), ('drz', rz, 9)):
            ks = [K(f, 0.012 * _lh(i + salt, f) * (f / 20.0) if 0 < f else 0.0, 'LINEAR') for f in range(0, 21, 2)]
            ks += [K(22, 0.0, 'EXPO', 'EASE_IN'), K(45, amt, 'SINE', 'EASE_IN_OUT'), K(62, amt * 1.12, 'SINE', 'EASE_IN_OUT'), K(78, amt * 1.2, 'ELASTIC', 'EASE_OUT'), K(110, amt * 0.22, 'CONSTANT')]
            chans[ch] = ks
        keys['pylon_%d' % i] = chans
    keys['crown'] = {'dry': [K(0, 0.0, 'CONSTANT'), K(20, 0.0, 'EXPO', 'EASE_IN'), K(45, 0.3, 'SINE', 'EASE_IN_OUT'), K(78, 0.34, 'ELASTIC', 'EASE_OUT'), K(108, 0.05, 'CONSTANT')],
                     'dy': [K(0, 0.0, 'CONSTANT'), K(20, 0.0, 'EXPO', 'EASE_IN'), K(45, -0.5, 'SINE', 'EASE_IN_OUT'), K(78, -0.55, 'BACK', 'EASE_OUT'), K(100, -0.1, 'CONSTANT')],
                     'drx': [K(0, 0.0, 'CONSTANT'), K(24, 0.0, 'EXPO', 'EASE_IN'), K(45, 0.08, 'SINE', 'EASE_IN_OUT'), K(78, 0.09, 'ELASTIC', 'EASE_OUT'), K(108, 0.015, 'CONSTANT')]}
    keys['ring_hi'] = {'drx': [K(f, 0.08 * _lh(31, f) * (f / 20.0) if 0 < f else 0.0, 'LINEAR') for f in range(0, 21, 2)]
                       + [K(22, 0.0, 'EXPO', 'EASE_IN'), K(40, 0.45, 'BOUNCE', 'EASE_OUT'), K(78, 0.45, 'ELASTIC', 'EASE_OUT'), K(112, 0.12, 'CONSTANT')],
                       'drz': [K(0, 0.0, 'CONSTANT'), K(22, 0.0, 'EXPO', 'EASE_IN'), K(40, 0.2, 'SINE', 'EASE_IN_OUT'), K(78, 0.22, 'ELASTIC', 'EASE_OUT'), K(112, 0.04, 'CONSTANT')],
                       'dy': [K(0, 0.0, 'CONSTANT'), K(22, 0.0, 'QUAD', 'EASE_IN'), K(36, -1.6, 'BOUNCE', 'EASE_OUT'), K(78, -1.6, 'BACK', 'EASE_OUT'), K(100, -0.4, 'CONSTANT')]}
    keys['ring_lo'] = {'drz': [K(0, 0.0, 'CONSTANT'), K(26, 0.0, 'EXPO', 'EASE_IN'), K(45, -0.28, 'SINE', 'EASE_IN_OUT'), K(78, -0.3, 'ELASTIC', 'EASE_OUT'), K(112, -0.06, 'CONSTANT')],
                       'dy': [K(0, 0.0, 'CONSTANT'), K(26, 0.0, 'QUAD', 'EASE_IN'), K(40, -0.5, 'BOUNCE', 'EASE_OUT'), K(78, -0.5, 'BACK', 'EASE_OUT'), K(100, -0.1, 'CONSTANT')]}
    keys['cradle'] = {'dx': [K(f, 0.05 * _lh(50, f) if 0 < f < 78 else 0.0, 'LINEAR') for f in range(0, 81, 2)],
                      'dz': [K(f, 0.05 * _lh(51, f) if 0 < f < 78 else 0.0, 'LINEAR') for f in range(0, 81, 2)],
                      'dy': [K(0, 0.0, 'CONSTANT'), K(78, 0.0, 'EXPO', 'EASE_OUT'), K(84, -0.5, 'CONSTANT')]}
    for k in range(4):
        f0 = 30 + 4 * k
        keys['shuttle_%d' % k] = {
            'dx': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'QUAD', 'EASE_OUT'), K(f0 + 22, 0.45, 'SINE', 'EASE_OUT'), K(f0 + 34, 0.5, 'CONSTANT')],
            'dy': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'QUAD', 'EASE_OUT'), K(f0 + 6, 0.8, 'QUAD', 'EASE_IN'), K(f0 + 22, -11.42, 'QUAD', 'EASE_OUT'),
                   K(f0 + 27, -10.9, 'QUAD', 'EASE_IN'), K(f0 + 32, -11.42, 'CONSTANT')],
            'drz': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'LINEAR'), K(f0 + 22, math.pi * 3, 'CONSTANT')],
            'dry': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'LINEAR'), K(f0 + 22, 0.9 * (1 if k % 2 else -1), 'SINE', 'EASE_OUT'), K(f0 + 32, 1.2 * (1 if k % 2 else -1), 'CONSTANT')]}
    curves = {'tear': [K(0, 0.0, 'SINE', 'EASE_IN'), K(20, 0.15, 'EXPO', 'EASE_IN'), K(45, 1.0, 'LINEAR'), K(78, 1.0, 'EXPO', 'EASE_OUT'), K(100, 0.2, 'CONSTANT')],
              'flash': [K(0, 0.0, 'CONSTANT'), K(77, 0.0, 'LINEAR'), K(79, 1.0, 'EXPO', 'EASE_OUT'), K(100, 0.0, 'CONSTANT')],
              'threads': [K(0, 1.0, 'LINEAR'), K(20, 1.0, 'LINEAR'), K(42, 0.0, 'CONSTANT')]}
    return keys, curves


CLIPS['chrono_loom'] = {'spin': {'frames': 101, 'drive': 'spin', 'keys': {}, 'curves': {}},
                        'weave': {'frames': 101, 'drive': 'weave', 'keys': {}, 'curves': {}},
                        'hold': {'frames': 81, 'drive': 'loop', 'keys': {}, 'curves': {}},
                        'relief': {'frames': 60, 'drive': 'time', 'keys': {}, 'curves': {}},
                        'fail': {'frames': 140, 'drive': 'time', 'keys': {}, 'curves': {}}}


AUTHORS = {('rift_generator', 'estop'): gen_estop, ('rift_generator', 'hold'): gen_hold, ('rift_generator', 'close'): gen_close, ('rift_generator', 'strain'): gen_strain, ('rift_generator', 'pumps'): gen_pumps, ('rift_generator', 'open'): gen_open, ('rift_generator', 'boil'): gen_boil, ('rift_spire', 'pylons'): spire_pylons, ('rift_spire', 'iris'): spire_iris, ('rift_destabilizer', 'rattle'): destab_rattle, ('rift_destabilizer', 'vent'): destab_vent, ('rift_generator', 'precharge'): gen_precharge, ('rift_generator', 'burst'): gen_burst, ('rift_spire', 'align'): spire_align}
AUTHORS.update({('chrono_loom', 'spin'): loom_spin, ('chrono_loom', 'weave'): loom_weave, ('chrono_loom', 'hold'): loom_hold, ('chrono_loom', 'relief'): loom_relief, ('chrono_loom', 'fail'): loom_fail})


# ---- 2.150: the Courier launch tube (tools/courier_tube_model.py). Each clip is driven by how far its step has got,
#      so a step run backward (unloading, making safe) is the same movement in reverse.
TUBE_CRADLE_X, TUBE_DOOR = 2.6, 1.45


def tube_load():
    """LOAD, frame = ticks into the step (100): the OUT door slides up its rails, the carriage rolls the canister
    along the bed into the chamber and stops with a nudge, the door comes down, the lock collar turns a sixteenth
    with a little overshoot so its stripes meet the breech's, and the gold flag rises out of the shoulder."""
    keys = {
        'door_out': {'dy': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(18, TUBE_DOOR, 'CONSTANT'), K(62, TUBE_DOOR, 'SINE', 'EASE_IN'), K(80, 0.0, 'BOUNCE', 'EASE_OUT'), K(86, 0.0, 'CONSTANT')]},
        'carriage_out': {'dx': [K(0, 0.0, 'CONSTANT'), K(20, 0.0, 'SINE', 'EASE_IN_OUT'), K(58, TUBE_CRADLE_X, 'BACK', 'EASE_OUT'), K(64, TUBE_CRADLE_X, 'CONSTANT')]},
        'lock': {'dry': [K(0, 0.0, 'CONSTANT'), K(82, 0.0, 'BACK', 'EASE_OUT'), K(96, -math.pi / 8, 'CONSTANT')]},
        'flag': {'dy': [K(0, 0.0, 'CONSTANT'), K(90, 0.0, 'BACK', 'EASE_OUT'), K(100, 0.42, 'CONSTANT')]},
    }
    curves = {'lamp': [K(0, 0.0, 'CONSTANT'), K(56, 0.0, 'LINEAR'), K(62, 1.0, 'CONSTANT')]}
    return keys, curves


def tube_petals():
    """The muzzle petals, frame = opening x 100: 0 shut to a point, 50 armed (swung clear of the bore), 100 catching
    (wide, a funnel). They go one after another round the muzzle, each stopping with a small bounce."""
    keys = {}
    for k in range(4):
        a, b = 4 + 5 * k, 30 + 5 * k
        keys['petal_%d' % k] = {'drz': [K(0, 0.0, 'CONSTANT'), K(a, 0.0, 'SINE', 'EASE_IN_OUT'), K(b, -1.047, 'BACK', 'EASE_OUT'), K(50, -1.047, 'CONSTANT'),
                                        K(50 + a, -1.047, 'SINE', 'EASE_IN_OUT'), K(50 + b, -1.745, 'BACK', 'EASE_OUT'), K(100, -1.745, 'CONSTANT')]}
    return keys, {}


def tube_recoil():
    """The shot, 20 frames a second from the moment it leaves: the barrel is driven down into its sleeve in a tenth of
    a second and comes back up slowly on the buffers; the flag drops. flash is the muzzle's light, ring the vapour."""
    keys = {
        'barrel': {'dy': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(2, -0.4, 'SINE', 'EASE_IN_OUT'), K(70, 0.0, 'CONSTANT')]},
    }
    curves = {'flash': [K(0, 1.0, 'EXPO', 'EASE_OUT'), K(14, 0.0, 'CONSTANT')],
              'ring': [K(0, 0.0, 'SINE', 'EASE_OUT'), K(34, 1.0, 'CONSTANT')],
              'line': [K(0, 0.0, 'LINEAR'), K(6, 1.0, 'CONSTANT'), K(12, 1.0, 'SINE', 'EASE_IN'), K(44, 0.0, 'CONSTANT')]}
    return keys, curves


def tube_catch():
    """An arrival, from the bell (frame = ticks since CATCH_OPEN began; 110 of lead-in, then the seat at 110): the IN
    door opens, the empty carriage rolls into the chamber and the door shuts, all while the parcel is on its way down.
    At 110 the canister drops onto it, sinks the buffer a third of a block and is pushed back up; then the door opens
    again, the carriage draws it out to the IN cradle and the door shuts."""
    X = -TUBE_CRADLE_X
    S = 110
    keys = {
        'carriage_in': {'dx': [K(0, 0.0, 'CONSTANT'), K(22, 0.0, 'SINE', 'EASE_IN_OUT'), K(60, X, 'BACK', 'EASE_OUT'), K(66, X, 'CONSTANT'),
                               K(S + 38, X, 'SINE', 'EASE_IN_OUT'), K(S + 76, 0.0, 'BACK', 'EASE_OUT'), K(S + 84, 0.0, 'CONSTANT')]},
        'can_in': {'dy': [K(0, 2.4, 'CONSTANT'), K(S, 2.4, 'QUAD', 'EASE_IN'), K(S + 3, -0.3, 'SINE', 'EASE_IN_OUT'), K(S + 14, 0.0, 'CONSTANT')]},
        'door_in': {'dy': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(18, TUBE_DOOR, 'CONSTANT'), K(64, TUBE_DOOR, 'SINE', 'EASE_IN'), K(82, 0.0, 'CONSTANT'),
                           K(S + 18, 0.0, 'SINE', 'EASE_IN_OUT'), K(S + 36, TUBE_DOOR, 'CONSTANT'), K(S + 78, TUBE_DOOR, 'SINE', 'EASE_IN'), K(S + 94, 0.0, 'CONSTANT')]},
    }
    curves = {'lamp': [K(0, 0.0, 'CONSTANT'), K(S - 1, 0.0, 'LINEAR'), K(S, 1.0, 'CONSTANT'), K(S + 40, 1.0, 'LINEAR'), K(S + 50, 0.0, 'CONSTANT')]}
    return keys, curves


def tube_misfire():
    """MISFIRE (OVERRIDE on). 0-40 the tube rattles in its sleeve, harder and harder; at 40 it breaks: the barrel slams
    to the bottom of its travel and stays, one petal is knocked wide, the others stop at odd angles, the fourth
    collar's cover springs open on its hinge. The last frame is how the wreck stands until it is RESET."""
    keys = {
        'barrel': {'dx': [K(f, 0.05 * _lh(71, f) * (f / 40.0) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 42, 2)],
                   'dz': [K(f, 0.05 * _lh(72, f) * (f / 40.0) if 0 < f < 40 else 0.0, 'LINEAR') for f in range(0, 42, 2)],
                   'dy': [K(0, 0.0, 'CONSTANT'), K(40, 0.0, 'EXPO', 'EASE_OUT'), K(43, -0.55, 'BOUNCE', 'EASE_OUT'), K(56, -0.5, 'CONSTANT')]},
        'cover_3': {'drx': [K(0, 0.0, 'CONSTANT'), K(41, 0.0, 'BACK', 'EASE_OUT'), K(52, -1.9, 'CONSTANT')]},
    }
    for k, amt in enumerate((0.55, -1.15, 0.3, 0.8)):      # added to the armed position: one flung wide, the rest slump
        keys['petal_%d' % k] = {'drz': [K(0, 0.0, 'CONSTANT'), K(40, 0.0, 'EXPO', 'EASE_OUT'), K(44 + 2 * k, amt, 'ELASTIC', 'EASE_OUT'), K(60, amt, 'CONSTANT')]}
    curves = {'streak': [K(0, 0.0, 'CONSTANT'), K(39, 0.0, 'LINEAR'), K(41, 1.0, 'EXPO', 'EASE_OUT'), K(58, 0.0, 'CONSTANT')],
              'needle': [K(0, 0.0, 'SINE', 'EASE_IN'), K(40, 1.0, 'CONSTANT')]}
    return keys, curves


CLIPS['courier_tube'] = {'load': {'frames': 101, 'drive': 'load', 'keys': {}, 'curves': {}},
                         'petals': {'frames': 101, 'drive': 'petals', 'keys': {}, 'curves': {}},
                         'recoil': {'frames': 81, 'drive': 'time', 'keys': {}, 'curves': {}},
                         'catch': {'frames': 207, 'drive': 'time', 'keys': {}, 'curves': {}},
                         'misfire': {'frames': 61, 'drive': 'time', 'keys': {}, 'curves': {}}}
AUTHORS.update({('courier_tube', 'load'): tube_load, ('courier_tube', 'petals'): tube_petals, ('courier_tube', 'recoil'): tube_recoil,
                ('courier_tube', 'catch'): tube_catch, ('courier_tube', 'misfire'): tube_misfire})

# ---- 2.153: the Ward Pylon (tools/ward_pylon_model.py). The model is authored with the link arm UP in its clip and
#      the crown seated, so "link" starts by hanging the arm. "trip" and "burn" are played ON TOP of link = 100 and
#      end with arm and crown exactly where link frame 0 has them. Keep these four numbers in step with the model.
WARD_HANG = math.radians(147)      # arm turned about its hinge (drz): down and outward, 33 degrees from straight down
WARD_RISE = 0.75                   # the crown's travel up the neck
WARD_PIN = -0.46                   # the locking pin's slide across the clip (dz)
WARD_PRONG = math.radians(15)      # each horn prong's swing for INTRUDERS


def ward_link():
    """LINK, frame = progress x 100 (0 out of the ring, 100 in); run backward it is the controlled shut-down.
    0-30 the arm swings up from hanging, slows just short of the clip and is pressed home (no rebound). 30-70 the
    crown runs up the neck, a hair past its mark and back. 70-100 nothing moves: 'line' is the light being strung."""
    keys = {
        'arm': {'drz': [K(0, WARD_HANG, 'SINE', 'EASE_IN_OUT'), K(23, 0.09, 'SINE', 'EASE_IN_OUT'), K(30, 0.0, 'CONSTANT')]},
        'crown': {'dy': [K(0, 0.0, 'CONSTANT'), K(30, 0.0, 'SINE', 'EASE_IN_OUT'), K(63, WARD_RISE + 0.035, 'SINE', 'EASE_IN_OUT'), K(70, WARD_RISE, 'CONSTANT')]},
    }
    curves = {'line': [K(0, 0.0, 'CONSTANT'), K(70, 0.0, 'LINEAR'), K(100, 1.0, 'CONSTANT')]}
    return keys, curves


def ward_trip():
    """TRIP, 20 frames a second, on top of link = 100. The crown drops its whole travel in four frames and lands with
    a small jolt; the arm is let go, falls outward, reaches its stop at frame 8 (the clack) and bounces twice on the
    hinge; the two collars swing half a radian apart, one after the other, and settle slack. 'whip' is the lines
    letting go (the snap in the sound is at its end, frame 16)."""
    H = WARD_HANG
    keys = {
        'arm': {'drz': [K(0, 0.0, 'QUAD', 'EASE_IN'), K(8, H, 'QUAD', 'EASE_OUT'), K(12, H - 0.34, 'QUAD', 'EASE_IN'), K(16, H, 'QUAD', 'EASE_OUT'),
                        K(19, H - 0.1, 'QUAD', 'EASE_IN'), K(22, H, 'CONSTANT')]},
        'crown': {'dy': [K(0, 0.0, 'QUAD', 'EASE_IN'), K(4, -WARD_RISE, 'SINE', 'EASE_OUT'), K(6, -WARD_RISE + 0.03, 'SINE', 'EASE_IN'), K(8, -WARD_RISE, 'CONSTANT')]},
        'collar_lo': {'dry': [K(0, 0.0, 'CONSTANT'), K(2, 0.0, 'SINE', 'EASE_IN_OUT'), K(20, 0.56, 'SINE', 'EASE_IN_OUT'), K(30, 0.47, 'SINE', 'EASE_IN_OUT'), K(38, 0.5, 'CONSTANT')]},
        'collar_hi': {'dry': [K(0, 0.0, 'CONSTANT'), K(5, 0.0, 'SINE', 'EASE_IN_OUT'), K(24, -0.57, 'SINE', 'EASE_IN_OUT'), K(33, -0.47, 'SINE', 'EASE_IN_OUT'), K(40, -0.5, 'CONSTANT')]},
    }
    curves = {'whip': [K(0, 1.0, 'LINEAR'), K(16, 0.0, 'CONSTANT')]}
    return keys, curves


def ward_intruders():
    """INTRUDERS, frame = progress x 20: each horn's two prongs swing apart, the lower horn a little ahead of the upper."""
    keys = {}
    for tag, a, b in (('lo', 0, 16), ('hi', 4, 20)):
        for sfx, sgn in (('a', -1.0), ('b', 1.0)):
            keys['horn_%s_%s' % (tag, sfx)] = {'dry': [K(0, 0.0, 'CONSTANT'), K(a, 0.0, 'SINE', 'EASE_IN_OUT'), K(b, sgn * WARD_PRONG, 'CONSTANT')]}
    return keys, {}


def ward_hold():
    """HOLD, frame = progress x 10: the locking pin slides across the clip in front of the arm's blade. 'lamp' comes
    up as it lands (for the red lamp, if the renderer wants it)."""
    keys = {'pin': {'dz': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(10, WARD_PIN, 'CONSTANT')]}}
    return keys, {'lamp': [K(0, 0.0, 'CONSTANT'), K(7, 0.0, 'LINEAR'), K(10, 1.0, 'CONSTANT')]}


def ward_shudder():
    """Load above three-quarters, a loop: the crown trembles on the neck. Whole cycles only, so the last frame is the
    first; layer it by weight."""
    w = 2 * math.pi / 20.0
    keys = {'crown': {'dx': [K(f, 0.022 * math.sin(2 * w * f) + 0.012 * math.sin(5 * w * f), 'LINEAR') for f in range(21)],
                      'dz': [K(f, 0.02 * math.sin(3 * w * f) + 0.012 * math.sin(4 * w * f), 'LINEAR') for f in range(21)]}}
    return keys, {}


def ward_burn():
    """BURN-OUT (only with HOLD thrown), 20 frames a second, on top of link = 100 and hold = 10. 0-4: the relief flap
    is blown open on its hinge, the arm is thrown down through the sheared pin, a little past its stop and back, the
    crown drops and seats at frame 4 (the clang). After that the flap bounces and jams half open, the pin falls and
    comes to rest across the hinge bracket, and the collars swing to two different angles and sag. The last frame is
    how the wreck stands: arm and crown as link frame 0 has them."""
    H = WARD_HANG
    keys = {
        'flap': {'drz': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(4, 1.3, 'SINE', 'EASE_IN_OUT'), K(9, 0.3, 'SINE', 'EASE_IN_OUT'), K(14, 0.85, 'SINE', 'EASE_IN_OUT'),
                         K(19, 0.42, 'SINE', 'EASE_IN_OUT'), K(24, 0.62, 'SINE', 'EASE_IN_OUT'), K(30, 0.55, 'CONSTANT')]},
        'arm': {'drz': [K(0, 0.0, 'QUAD', 'EASE_IN'), K(4, H + 0.11, 'SINE', 'EASE_IN_OUT'), K(9, H - 0.3, 'QUAD', 'EASE_IN'), K(13, H, 'QUAD', 'EASE_OUT'),
                        K(16, H - 0.09, 'QUAD', 'EASE_IN'), K(19, H, 'CONSTANT')]},
        'crown': {'dy': [K(0, 0.0, 'QUAD', 'EASE_IN'), K(4, -WARD_RISE, 'SINE', 'EASE_OUT'), K(6, -WARD_RISE + 0.04, 'SINE', 'EASE_IN'), K(8, -WARD_RISE, 'CONSTANT')]},
        # the pin: knocked out at frame 1, falls 2.2 blocks, lands across the two ears of the hinge bracket at 13, hops once
        'pin': {'dy': [K(0, 0.0, 'CONSTANT'), K(1, 0.0, 'QUAD', 'EASE_IN'), K(13, -2.185, 'QUAD', 'EASE_OUT'), K(15, -2.09, 'QUAD', 'EASE_IN'), K(17, -2.185, 'CONSTANT')],
                'dx': [K(0, 0.0, 'CONSTANT'), K(1, 0.0, 'SINE', 'EASE_OUT'), K(5, -0.05, 'SINE', 'EASE_IN_OUT'), K(13, 0.02, 'CONSTANT')],
                'drx': [K(0, 0.0, 'CONSTANT'), K(1, 0.0, 'SINE', 'EASE_IN_OUT'), K(6, -0.5, 'SINE', 'EASE_IN_OUT'), K(11, 0.3, 'SINE', 'EASE_IN_OUT'), K(15, 0.0, 'CONSTANT')],
                'dry': [K(0, 0.0, 'CONSTANT'), K(13, 0.0, 'SINE', 'EASE_OUT'), K(17, 0.1, 'CONSTANT')]},
        'collar_lo': {'dry': [K(0, 0.0, 'CONSTANT'), K(1, 0.0, 'SINE', 'EASE_IN_OUT'), K(14, 0.95, 'SINE', 'EASE_IN_OUT'), K(23, 0.8, 'SINE', 'EASE_IN_OUT'), K(31, 0.86, 'CONSTANT')],
                      'drz': [K(0, 0.0, 'CONSTANT'), K(3, 0.0, 'SINE', 'EASE_IN_OUT'), K(12, -0.07, 'CONSTANT')]},
        'collar_hi': {'dry': [K(0, 0.0, 'CONSTANT'), K(3, 0.0, 'SINE', 'EASE_IN_OUT'), K(19, -0.45, 'SINE', 'EASE_IN_OUT'), K(28, -0.33, 'SINE', 'EASE_IN_OUT'), K(37, -0.38, 'CONSTANT')],
                      'drz': [K(0, 0.0, 'CONSTANT'), K(5, 0.0, 'SINE', 'EASE_IN_OUT'), K(15, 0.05, 'CONSTANT')]},
    }
    curves = {'streak': [K(0, 0.0, 'LINEAR'), K(2, 1.0, 'EXPO', 'EASE_OUT'), K(14, 0.0, 'CONSTANT')]}
    return keys, curves


def ward_mend():
    """RESET of a burnt pylon, 20 frames a second, on top of link = 0 with HOLD off. Frame 0 is the wreck exactly as
    the last frame of 'burn' leaves it (which was on link = 100 and hold = 10, so the pin starts WARD_PIN across);
    the last frame is a sound pylon out of the ring. In turn: the pin is lifted back to the clip and drawn out, the
    relief flap is pressed shut, the two collars are squared up."""
    keys = {
        'pin': {'dy': [K(0, -2.185, 'SINE', 'EASE_IN_OUT'), K(13, 0.0, 'CONSTANT')],
                'dx': [K(0, 0.02, 'SINE', 'EASE_IN_OUT'), K(13, 0.0, 'CONSTANT')],
                'dry': [K(0, 0.1, 'SINE', 'EASE_IN_OUT'), K(8, 0.0, 'CONSTANT')],
                'dz': [K(0, WARD_PIN, 'CONSTANT'), K(13, WARD_PIN, 'SINE', 'EASE_IN_OUT'), K(20, 0.0, 'CONSTANT')]},
        'flap': {'drz': [K(0, 0.55, 'CONSTANT'), K(9, 0.55, 'SINE', 'EASE_IN_OUT'), K(21, -0.02, 'SINE', 'EASE_IN_OUT'), K(24, 0.0, 'CONSTANT')]},
        'collar_lo': {'dry': [K(0, 0.86, 'CONSTANT'), K(20, 0.86, 'SINE', 'EASE_IN_OUT'), K(34, 0.0, 'CONSTANT')],
                      'drz': [K(0, -0.07, 'CONSTANT'), K(20, -0.07, 'SINE', 'EASE_IN_OUT'), K(28, 0.0, 'CONSTANT')]},
        'collar_hi': {'dry': [K(0, -0.38, 'CONSTANT'), K(26, -0.38, 'SINE', 'EASE_IN_OUT'), K(40, 0.0, 'CONSTANT')],
                      'drz': [K(0, 0.05, 'CONSTANT'), K(26, 0.05, 'SINE', 'EASE_IN_OUT'), K(34, 0.0, 'CONSTANT')]},
    }
    return keys, {}


def ward_wake():
    """2.159 (owner: "a more animated startup process"): MAINS reaches a dark pylon. 20 frames a second, on link = 0.
    A self-test, each move once, nothing bouncing: the relief flap breathes, the two vanes sweep one way and the
    other and come back square, the crown lifts a hand's breadth on its neck and seats again, and the hanging arm
    is drawn a little toward the clip and let back. The lights (in the renderer) follow the same beats."""
    H = 0.0
    keys = {
        'flap': {'drz': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(5, 0.3, 'SINE', 'EASE_IN_OUT'), K(11, 0.0, 'CONSTANT')]},
        'collar_lo': {'dry': [K(0, 0.0, 'CONSTANT'), K(6, 0.0, 'SINE', 'EASE_IN_OUT'), K(14, 0.7, 'SINE', 'EASE_IN_OUT'), K(24, -0.5, 'SINE', 'EASE_IN_OUT'), K(31, 0.0, 'CONSTANT')]},
        'collar_hi': {'dry': [K(0, 0.0, 'CONSTANT'), K(9, 0.0, 'SINE', 'EASE_IN_OUT'), K(17, -0.7, 'SINE', 'EASE_IN_OUT'), K(27, 0.5, 'SINE', 'EASE_IN_OUT'), K(34, 0.0, 'CONSTANT')]},
        'crown': {'dy': [K(0, 0.0, 'CONSTANT'), K(14, 0.0, 'SINE', 'EASE_IN_OUT'), K(22, 0.16, 'SINE', 'EASE_IN_OUT'), K(30, 0.0, 'CONSTANT')]},
        'arm': {'drz': [K(0, 0.0, 'CONSTANT'), K(24, 0.0, 'SINE', 'EASE_IN_OUT'), K(31, -0.22, 'SINE', 'EASE_IN_OUT'), K(39, 0.0, 'CONSTANT')]},
    }
    # 'test' runs 0..1 through the clip: the lamp test climbs the tower with it
    return keys, {'test': [K(0, 0.0, 'LINEAR'), K(40, 1.0, 'CONSTANT')]}


CLIPS['ward_pylon'] = {'link': {'frames': 101, 'drive': 'link', 'keys': {}, 'curves': {}},
                       'trip': {'frames': 41, 'drive': 'time', 'keys': {}, 'curves': {}},
                       'intruders': {'frames': 21, 'drive': 'intruders', 'keys': {}, 'curves': {}},
                       'hold': {'frames': 11, 'drive': 'hold', 'keys': {}, 'curves': {}},
                       'shudder': {'frames': 21, 'drive': 'time loop', 'keys': {}, 'curves': {}},
                       'burn': {'frames': 41, 'drive': 'time', 'keys': {}, 'curves': {}},
                       'mend': {'frames': 41, 'drive': 'time', 'keys': {}, 'curves': {}},
                       'wake': {'frames': 41, 'drive': 'time', 'keys': {}, 'curves': {}}}
AUTHORS.update({('ward_pylon', 'link'): ward_link, ('ward_pylon', 'trip'): ward_trip, ('ward_pylon', 'intruders'): ward_intruders,
                ('ward_pylon', 'hold'): ward_hold, ('ward_pylon', 'shudder'): ward_shudder, ('ward_pylon', 'burn'): ward_burn,
                ('ward_pylon', 'mend'): ward_mend, ('ward_pylon', 'wake'): ward_wake})


# ---- 2.163: the Rift Gate, rebuilt (tools/rift_gate_model.py; the brief is docs/references/rift_gate_revamp_sheet.md,
#      section 3). Authored pose = dead and sealed. 20 frames a second. Nothing here uses BOUNCE, ELASTIC or BACK (or
#      BEZIER, which can overshoot): every part goes to its place once and stops. The index ring, the pinions, the fans
#      and the pump shafts are turned by the renderer and have NO tracks (curves 'turn', 'slew' and 'fan' carry them).
#      Layering: power, link, open, clear, vent and safety are driven by progress and add up. 'break' is played on top
#      of power = 100, link = 240, open = 240, safety = 10 (NOT clear, NOT vent: booms and semaphore arms stand as
#      authored, down and level). 'recover' is played on top of power = 100 ALONE: its frame 0 carries what link = 240,
#      open = 240, safety = 10 and break = 80 add up to, and its last frame is all zeros.
#      The numbers come from the model script itself, so the two cannot drift apart.
import rift_gate_model as _G

GATE_GAP = _G.SHOE_GAP             # a shoe's travel in to the index ring (dx, negative is in)
GATE_PIN = _G.PIN_DROP             # a locking pin's drop (dy, negative is down through the shoe)
GATE_CAP = _G.CAP_RISE             # each capacitor stage's rise out of the one below (dy)
GATE_UNF = _G.EMIT_UNF             # emit_0..3's unfold (drz, +); emit_4..7 are their mirrors (emit_k uses GATE_UNF[min(k, 7-k)])
GATE_HOLDS = _G.EMIT_HOLDS         # the arms' hold pose (drz) for emit_0..3 (4..7 mirrored), tips on the membrane's edge
GATE_BOOM = math.pi / 2            # booms raised upright (drz, + on all four)
GATE_SEMA = _G.SEMA_DROP
GATE_AJAR, GATE_WIDE, GATE_HANG = _G.VANE_AJAR, _G.VANE_WIDE, _G.VANE_HANG
GATE_BAR = _G.BAR_TRAVEL
GATE_BAR_SHEAR = (1.64, -0.08, 0.14)     # break: bar knocked back past its park (dz), dropped (dy), leaning (drx)
GATE_HANG_A, GATE_HANG_PIVOT, GATE_HANG_S = 0.42, 0.62, -0.14   # the let-go shoe: droop, pivot (the gaiter's mouth), where it stops on its ram
GATE_SHOE_HITS = (72, 148, 228)    # link: the frame each pair lands on the ring (the clack); pins drop 4 frames later
GATE_ARM_HANG = (1.7, 0.9)         # break: emit_1 and emit_6 thrown back (dry, toward the back face) and hanging (drz on top of the hold)
GATE_SLAM = 30                     # break: the slam (arms snap home, the top cap stages drop, the ring jams)
GATE_VANES = ['vane_%s_%d' % (s, k) for s in 'lr' for k in range(6)]


def _gate_unf(k):
    return GATE_UNF[min(k, 7 - k)]


def _gate_hold(k):
    return GATE_HOLDS[min(k, 7 - k)]


def _gate_hang(a, s):
    """A shoe slid s along its ram (net: 0 drawn back, -GATE_GAP seated) and drooped by a about the gaiter: (dx, dy, drz)."""
    p = GATE_HANG_PIVOT
    return p + (s - p) * math.cos(a), (s - p) * math.sin(a), a


def _ease(f, f0, f1):
    k = min(1.0, max(0.0, (f - f0) / float(f1 - f0)))
    return 0.5 - 0.5 * math.cos(math.pi * k)


def gate_power():
    """MAIN POWER, frame = progress x 100 (five seconds); backward it is the power-down. The capacitor stacks rise a
    stage at a time (left stage k over 8+12k .. 20+12k, the right four frames behind); 'caps' lights the ring on each
    stage as it seats (6 x caps = how many are lit). 'fan' spins the fans up (30-90). The twelve vanes make their one
    test movement in turn (left k from 50+3k, right k from 52+3k: out to 0.45 rad, back to ajar, 17 frames each, all
    still by 84). 'strips': the lamp strips climbing, 0 until 4, 1 at 96."""
    keys = {}
    seats = []
    for si, side in enumerate('lr'):
        for k in range(3):
            f0 = 8 + 12 * k + (4 if side == 'r' else 0)
            keys['cap_%s_%d' % (side, k)] = {'dy': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'SINE', 'EASE_IN_OUT'), K(f0 + 12, GATE_CAP[k], 'CONSTANT')]}
            seats.append(f0 + 12)
        for k in range(6):
            f0 = 50 + 3 * k + 2 * si
            keys['vane_%s_%d' % (side, k)] = {'drz': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'SINE', 'EASE_IN_OUT'), K(f0 + 6, 0.45, 'SINE', 'EASE_IN_OUT'),
                                                      K(f0 + 17, GATE_AJAR, 'CONSTANT')]}
    caps = [K(0, 0.0, 'CONSTANT')]
    for i, s in enumerate(sorted(seats)):
        caps += [K(s - 1, i / 6.0, 'SINE', 'EASE_IN_OUT'), K(s + 2, (i + 1) / 6.0, 'CONSTANT')]
    curves = {'strips': [K(0, 0.0, 'CONSTANT'), K(4, 0.0, 'LINEAR'), K(96, 1.0, 'CONSTANT')],
              'fan': [K(0, 0.0, 'CONSTANT'), K(30, 0.0, 'SINE', 'EASE_IN_OUT'), K(90, 1.0, 'CONSTANT')],
              'caps': caps}
    return keys, curves


def gate_link():
    """LINK, frame = progress x 240 (twelve seconds); backward it is the release. 'turn' (the index ring's angle as a
    fraction of its bearing): 0 to 0.6 over 4-56, back to 0.3 over 84-132, on to 1 over 160-212. After each stop a pair
    of shoes drives in over 12 frames, speeding up into the ring (HITS 72, 148, 228: pair 0+3, 1+4, 2+5); that pair's
    pins drop over the six frames from four after the hit; inset_p lights over the eight frames after the hit."""
    keys, curves = {}, {}
    for p, hit in enumerate(GATE_SHOE_HITS):
        for n in (p, p + 3):
            keys['shoe_%d' % n] = {'dx': [K(0, 0.0, 'CONSTANT'), K(hit - 12, 0.0, 'QUAD', 'EASE_IN'), K(hit, -GATE_GAP, 'CONSTANT')]}
            keys['pin_%d' % n] = {'dy': [K(0, 0.0, 'CONSTANT'), K(hit + 4, 0.0, 'QUAD', 'EASE_IN'), K(hit + 10, -GATE_PIN, 'CONSTANT')]}
        curves['inset_%d' % p] = [K(0, 0.0, 'CONSTANT'), K(hit, 0.0, 'LINEAR'), K(hit + 8, 1.0, 'CONSTANT')]
    curves['turn'] = [K(0, 0.0, 'CONSTANT'), K(4, 0.0, 'SINE', 'EASE_IN_OUT'), K(56, 0.6, 'CONSTANT'), K(84, 0.6, 'SINE', 'EASE_IN_OUT'),
                      K(132, 0.3, 'CONSTANT'), K(160, 0.3, 'SINE', 'EASE_IN_OUT'), K(212, 1.0, 'CONSTANT')]
    return keys, curves


def gate_open():
    """OPEN, frame = progress x 240 (twelve seconds); backward it is the seal. The eight emitter arms unfold one after
    another round the ring (emit_k over 10+8k .. 24+8k) until each points at the middle; 'charge' 80-120; the beams
    fire at 120 ('beam' up by 124, held to 150, gone by 165); 'spark' 122-134; 'zip' 134-154; 'rip' 154-184; 'flood'
    178-214 with 'billow' 0, 1 at 188, 0 at 206; 'depth' 196-236; 'veins' 206-236. Over 190-220 the arms ease back
    to the hold pose (emit_k over 190+2k .. 206+2k), their tips on the membrane's edge."""
    keys = {}
    for k in range(8):
        u = _gate_unf(k)
        keys['emit_%d' % k] = {'drz': [K(0, 0.0, 'CONSTANT'), K(10 + 8 * k, 0.0, 'SINE', 'EASE_IN_OUT'), K(24 + 8 * k, u, 'CONSTANT'),
                                       K(190 + 2 * k, u, 'SINE', 'EASE_IN_OUT'), K(206 + 2 * k, _gate_hold(k), 'CONSTANT')]}
    curves = {'charge': [K(0, 0.0, 'CONSTANT'), K(80, 0.0, 'QUAD', 'EASE_IN'), K(120, 1.0, 'CONSTANT')],
              'beam': [K(0, 0.0, 'CONSTANT'), K(120, 0.0, 'QUAD', 'EASE_OUT'), K(124, 1.0, 'CONSTANT'), K(150, 1.0, 'SINE', 'EASE_IN_OUT'), K(165, 0.0, 'CONSTANT')],
              'spark': [K(0, 0.0, 'CONSTANT'), K(122, 0.0, 'QUAD', 'EASE_OUT'), K(134, 1.0, 'CONSTANT')],
              'zip': [K(0, 0.0, 'CONSTANT'), K(134, 0.0, 'SINE', 'EASE_IN_OUT'), K(154, 1.0, 'CONSTANT')],
              'rip': [K(0, 0.0, 'CONSTANT'), K(154, 0.0, 'SINE', 'EASE_IN_OUT'), K(184, 1.0, 'CONSTANT')],
              'flood': [K(0, 0.0, 'CONSTANT'), K(178, 0.0, 'SINE', 'EASE_IN_OUT'), K(214, 1.0, 'CONSTANT')],
              'billow': [K(0, 0.0, 'CONSTANT'), K(178, 0.0, 'SINE', 'EASE_IN_OUT'), K(188, 1.0, 'SINE', 'EASE_IN_OUT'), K(206, 0.0, 'CONSTANT')],
              'depth': [K(0, 0.0, 'CONSTANT'), K(196, 0.0, 'SINE', 'EASE_IN_OUT'), K(236, 1.0, 'CONSTANT')],
              'veins': [K(0, 0.0, 'CONSTANT'), K(206, 0.0, 'SINE', 'EASE_IN_OUT'), K(236, 1.0, 'CONSTANT')]}
    return keys, curves


def gate_clear():
    """The way cleared, frame = progress x 30; backward it is the way shut. Front booms rise upright over 0-22, back
    booms over 3-25; both semaphore arms drop over 8-26, speeding up into their stops (HIT, the bell, 26)."""
    keys = {}
    for fb, f0 in (('f', 0), ('b', 3)):
        for lr in 'lr':
            # (review 2.163 B1) no leading hold key when the move starts on frame 0: it would win and snap the boom up at the end
            keys['boom_%s_%s' % (fb, lr)] = {'drz': ([] if f0 == 0 else [K(0, 0.0, 'CONSTANT')]) + [K(f0, 0.0, 'SINE', 'EASE_IN_OUT'), K(f0 + 22, GATE_BOOM, 'CONSTANT')]}
    for s in 'fb':
        keys['sema_' + s] = {'drz': [K(0, 0.0, 'CONSTANT'), K(8, 0.0, 'QUAD', 'EASE_IN'), K(26, GATE_SEMA, 'CONSTANT')]}
    return keys, {}


def gate_vent():
    """Easing off, frame = progress x 20, on top of power = 100: the vanes go from ajar to wide in turn, top first."""
    keys = {}
    for si, side in enumerate('lr'):
        for k in range(6):
            f0 = 2 * k + si
            keys['vane_%s_%d' % (side, k)] = {'drz': ([] if f0 == 0 else [K(0, 0.0, 'CONSTANT')]) + [K(f0, 0.0, 'SINE', 'EASE_IN_OUT'), K(f0 + 9, GATE_WIDE - GATE_AJAR, 'CONSTANT')]}
    return keys, {}


def gate_safety():
    """SAFETY off, frame = progress x 10: each locking bar slides across its vane bank (home by 8); 'lamp' 7-10."""
    keys = {'bar_l': {'dz': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(8, GATE_BAR, 'CONSTANT')]},
            'bar_r': {'dz': [K(0, 0.0, 'SINE', 'EASE_IN_OUT'), K(8, GATE_BAR, 'CONSTANT')]}}
    return keys, {'lamp': [K(0, 0.0, 'CONSTANT'), K(7, 0.0, 'LINEAR'), K(10, 1.0, 'CONSTANT')]}


def gate_break():
    """THE BREAK (only with SAFETY off), 20 frames a second, on top of power = 100, link = 240, open = 240, safety = 10.
    HIT 0, the crack: pin_1 is shot back up (0-2), shoe_1 slips back along its ram (2-5) and droops off the ring (6-24).
    emit_1 and emit_6 are thrown back toward the back face (1-8) and hang (8-22, sagging a little more to 50). The
    bars are knocked back past their park (2-9), drop out of the upper rail and lean; the twelve vanes are blown open
    and hang wide (4-13). 'tear' 1 to 0 over 0-20. 'slew': the ring runs away a third of a turn, faster and faster
    (2-30). HIT 30, the slam: the six other arms snap back into their pockets (26-30), the two top capacitor stages
    drop (25-30) and the ring jams. Still after 30 but for the two hanging arms' sag."""
    out = GATE_GAP + GATE_HANG_S
    hang = [(f, _gate_hang(GATE_HANG_A * _ease(f, 6, 24), GATE_HANG_S)) for f in range(6, 25)]
    keys = {'pin_1': {'dy': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(2, GATE_PIN, 'CONSTANT')]},
            'shoe_1': {'dx': [K(0, 0.0, 'CONSTANT'), K(2, 0.0, 'EXPO', 'EASE_OUT'), K(5, out, 'CONSTANT')] + [K(f, GATE_GAP + h[0], 'LINEAR') for f, h in hang[:-1]] + [K(24, GATE_GAP + hang[-1][1][0], 'CONSTANT')],
                       'dy': [K(0, 0.0, 'CONSTANT')] + [K(f, h[1], 'LINEAR') for f, h in hang[:-1]] + [K(24, hang[-1][1][1], 'CONSTANT')],
                       'drz': [K(0, 0.0, 'CONSTANT')] + [K(f, h[2], 'LINEAR') for f, h in hang[:-1]] + [K(24, hang[-1][1][2], 'CONSTANT')]}}
    sag, back = GATE_ARM_HANG
    for k, sg in ((1, 1.0), (6, -1.0)):
        keys['emit_%d' % k] = {'dry': [K(0, 0.0, 'CONSTANT'), K(1, 0.0, 'EXPO', 'EASE_OUT'), K(8, sg * back, 'CONSTANT')],
                               'drz': [K(0, 0.0, 'CONSTANT'), K(8, 0.0, 'QUAD', 'EASE_IN_OUT'), K(22, sag - 0.15, 'SINE', 'EASE_OUT'), K(50, sag, 'CONSTANT')]}
    for k in (0, 2, 3, 4, 5, 7):
        keys['emit_%d' % k] = {'drz': [K(0, 0.0, 'CONSTANT'), K(GATE_SLAM - 4, 0.0, 'QUAD', 'EASE_IN'), K(GATE_SLAM, -_gate_hold(k), 'CONSTANT')]}
    for side in 'lr':
        keys['cap_%s_2' % side] = {'dy': [K(0, 0.0, 'CONSTANT'), K(GATE_SLAM - 5, 0.0, 'QUAD', 'EASE_IN'), K(GATE_SLAM, -GATE_CAP[2], 'CONSTANT')]}
        dz, dy, drx = GATE_BAR_SHEAR
        keys['bar_' + side] = {'dz': [K(0, 0.0, 'CONSTANT'), K(2, 0.0, 'EXPO', 'EASE_OUT'), K(9, dz, 'CONSTANT')],
                               'dy': [K(0, 0.0, 'CONSTANT'), K(5, 0.0, 'QUAD', 'EASE_IN'), K(10, dy, 'CONSTANT')],
                               'drx': [K(0, 0.0, 'CONSTANT'), K(5, 0.0, 'SINE', 'EASE_IN_OUT'), K(13, drx, 'CONSTANT')]}
        for k in range(6):
            f0 = 4 + (k % 3)
            keys['vane_%s_%d' % (side, k)] = {'drz': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'QUAD', 'EASE_OUT'), K(f0 + 7, GATE_HANG - GATE_AJAR, 'CONSTANT')]}
    curves = {'slew': [K(0, 0.0, 'CONSTANT'), K(2, 0.0, 'QUAD', 'EASE_IN'), K(GATE_SLAM, 1.0, 'CONSTANT')],
              'tear': [K(0, 1.0, 'QUAD', 'EASE_IN'), K(20, 0.0, 'CONSTANT')]}
    return keys, curves


def gate_recover():
    """RESET of a broken gate, 20 frames a second, on top of power = 100 ALONE. Frame 0 is the wreck exactly as 'break'
    leaves it on its four base clips; frame 200 is a sound gate, powered, not linked, everything at 0.
    4-32 the two hanging arms are lifted back into the plane (4-18) and folded home (14-32). 24-36 shoe_1 is squared
    up on its ram, 36-40 drawn back to its stop (HIT 40). Then the others let go in the reverse of the order they went
    on, each pin lifting before its shoe: pins 2+5 44-50, shoes 2+5 50-58 (HIT 50); pin 4 56-62, shoe 4 62-70 (HIT 62);
    pins 0+3 68-74, shoes 0+3 74-82 (HIT 74). 86-150 the index ring rolls back ('slew' and 'turn' both 1 to 0).
    120-152 the vanes pull in to ajar, lowest first. 140-150 the bars are stood up, 152-160 slid home (HIT 160).
    162-176 (left) and 166-180 (right) the top capacitor stages rise again. 'caps': dark until 150, the four lower rings
    back by 160, then each top ring as its stage seats (176, 180). 'strips': 0 until 160, 1 at 196."""
    G = -GATE_GAP
    hang0 = _gate_hang(GATE_HANG_A, GATE_HANG_S)
    sq = [(f, _gate_hang(GATE_HANG_A * (1.0 - _ease(f, 24, 36)), GATE_HANG_S)) for f in range(24, 37)]
    d0 = G + GATE_GAP + hang0[0]          # link's -GAP plus break's last dx
    keys = {'shoe_1': {'dx': [K(0, d0, 'CONSTANT')] + [K(f, h[0], 'LINEAR') for f, h in sq[:-1]] + [K(36, GATE_HANG_S, 'SINE', 'EASE_IN_OUT'), K(40, 0.0, 'CONSTANT')],
                       'dy': [K(0, hang0[1], 'CONSTANT')] + [K(f, h[1], 'LINEAR') for f, h in sq[:-1]] + [K(36, 0.0, 'CONSTANT')],
                       'drz': [K(0, hang0[2], 'CONSTANT')] + [K(f, h[2], 'LINEAR') for f, h in sq[:-1]] + [K(36, 0.0, 'CONSTANT')]},
            'pin_1': {'dy': [K(0, -GATE_PIN + GATE_PIN, 'CONSTANT')]}}
    del keys['pin_1']
    for pins, shoes, f0 in (((2, 5), (2, 5), 44), ((4,), (4,), 56), ((0, 3), (0, 3), 68)):
        for n in pins:
            keys['pin_%d' % n] = {'dy': [K(0, -GATE_PIN, 'CONSTANT'), K(f0, -GATE_PIN, 'SINE', 'EASE_IN_OUT'), K(f0 + 6, 0.0, 'CONSTANT')]}
        for n in shoes:
            keys['shoe_%d' % n] = {'dx': [K(0, G, 'CONSTANT'), K(f0 + 6, G, 'QUAD', 'EASE_OUT'), K(f0 + 14, 0.0, 'CONSTANT')]}
    sag, back = GATE_ARM_HANG
    for k, sg in ((1, 1.0), (6, -1.0)):
        keys['emit_%d' % k] = {'dry': [K(0, sg * back, 'CONSTANT'), K(4, sg * back, 'SINE', 'EASE_IN_OUT'), K(18, 0.0, 'CONSTANT')],
                               'drz': [K(0, _gate_hold(k) + sag, 'CONSTANT'), K(14, _gate_hold(k) + sag, 'SINE', 'EASE_IN_OUT'), K(32, 0.0, 'CONSTANT')]}
    dz, dy, drx = GATE_BAR + GATE_BAR_SHEAR[0], GATE_BAR_SHEAR[1], GATE_BAR_SHEAR[2]
    for si, side in enumerate('lr'):
        keys['bar_' + side] = {'dz': [K(0, dz, 'CONSTANT'), K(152, dz, 'QUAD', 'EASE_IN'), K(160, 0.0, 'CONSTANT')],
                               'dy': [K(0, dy, 'CONSTANT'), K(140, dy, 'SINE', 'EASE_IN_OUT'), K(150, 0.0, 'CONSTANT')],
                               'drx': [K(0, drx, 'CONSTANT'), K(140, drx, 'SINE', 'EASE_IN_OUT'), K(150, 0.0, 'CONSTANT')]}
        for k in range(6):
            f0 = 120 + 3 * (5 - k) + si
            keys['vane_%s_%d' % (side, k)] = {'drz': [K(0, GATE_HANG - GATE_AJAR, 'CONSTANT'), K(f0, GATE_HANG - GATE_AJAR, 'SINE', 'EASE_IN_OUT'), K(f0 + 16, 0.0, 'CONSTANT')]}
        f0 = 162 + 4 * si
        keys['cap_%s_2' % side] = {'dy': [K(0, -GATE_CAP[2], 'CONSTANT'), K(f0, -GATE_CAP[2], 'SINE', 'EASE_IN_OUT'), K(f0 + 14, 0.0, 'CONSTANT')]}
    back_c = [K(0, 1.0, 'CONSTANT'), K(86, 1.0, 'SINE', 'EASE_IN_OUT'), K(150, 0.0, 'CONSTANT')]
    curves = {'slew': list(back_c), 'turn': list(back_c),
              'strips': [K(0, 0.0, 'CONSTANT'), K(160, 0.0, 'LINEAR'), K(196, 1.0, 'CONSTANT')],
              'caps': [K(0, 0.0, 'CONSTANT'), K(150, 0.0, 'SINE', 'EASE_IN_OUT'), K(160, 4 / 6.0, 'CONSTANT'), K(175, 4 / 6.0, 'SINE', 'EASE_IN_OUT'),
                       K(178, 5 / 6.0, 'CONSTANT'), K(179, 5 / 6.0, 'SINE', 'EASE_IN_OUT'), K(182, 1.0, 'CONSTANT')]}
    return keys, curves


CLIPS['rift_gate'] = {'power': {'frames': 101, 'drive': 'power', 'keys': {}, 'curves': {}},
                      'link': {'frames': 241, 'drive': 'link', 'keys': {}, 'curves': {}},
                      'open': {'frames': 241, 'drive': 'open', 'keys': {}, 'curves': {}},
                      'clear': {'frames': 31, 'drive': 'clear', 'keys': {}, 'curves': {}},
                      'vent': {'frames': 21, 'drive': 'vent', 'keys': {}, 'curves': {}},
                      'safety': {'frames': 11, 'drive': 'safety', 'keys': {}, 'curves': {}},
                      'break': {'frames': 81, 'drive': 'time', 'keys': {}, 'curves': {}},
                      'recover': {'frames': 201, 'drive': 'time', 'keys': {}, 'curves': {}}}
AUTHORS.update({('rift_gate', 'power'): gate_power, ('rift_gate', 'link'): gate_link, ('rift_gate', 'open'): gate_open,
                ('rift_gate', 'clear'): gate_clear, ('rift_gate', 'vent'): gate_vent, ('rift_gate', 'safety'): gate_safety,
                ('rift_gate', 'break'): gate_break, ('rift_gate', 'recover'): gate_recover})



# ---- 2.170: the supersized Rift Gate (tools/rift_gate_large_model.py; docs/references/supersized_gate_notes.md). The
#      same eight clips, the same frame counts, the same hit frames (so the gate's sound cues and the renderer's frames
#      hold for both sizes), its own model's travels (the small gate's times 13/7). The block entity plays every one
#      of them 1.5 times slower for this gate (RiftGateBlockEntity.SLOW: a frame is 1.5 ticks). On top of the slower
#      playback, the weight: the big masses start slower (CUBIC rather than SINE where a heavy part sets off), and
#      the heaviest ones carry on a little past where they stop and settle back once, with no second swing: the
#      capacitor stages sink under the load as they seat; the index ring coasts past each stop (1% of the step) and
#      is drawn back; the emitter arms carry past their unfold; the booms past upright; the semaphore arms rebound
#      once off their stops; the vanes swing past ajar and wide. Shoes and pins strike hard stops: a shoe recoils a
#      hair off the ring and is driven home again. Still no BOUNCE, ELASTIC, BACK or BEZIER: every overshoot is a key
#      of its own, so it is exactly as big as written. The small gate's clips above are untouched.
import rift_gate_large_model as _GL

GL_GAP, GL_PIN, GL_CAP = _GL.SHOE_GAP, _GL.PIN_DROP, _GL.CAP_RISE
GL_UNF, GL_HOLDS = _GL.EMIT_UNF, _GL.EMIT_HOLDS
GL_BAR = _GL.BAR_TRAVEL
GL_NV = _GL.N_VANE
GL_BAR_SHEAR = (1.64 * _GL.S, -0.08 * _GL.S, 0.14)
GL_HANG_A, GL_HANG_PIVOT, GL_HANG_S = 0.42, 0.62 * _GL.S, -0.14 * _GL.S
GL_SINK = 0.035 * _GL.S          # how far a capacitor stack sinks as a stage seats under it
GL_ARM_OVER = 0.045              # an emitter arm carries past its unfold (rad)
GL_BOOM_OVER = 0.035             # a boom carries past upright (rad)
GL_SEMA_BACK = 0.06              # a semaphore arm's rebound off its stop (rad)
GL_VANE_OVER = 0.05              # a vane swings past where it comes to rest (rad)
GL_RECOIL = 0.04 * _GL.S         # a shoe's recoil off the ring


def _gl_unf(k):
    return GL_UNF[min(k, 7 - k)]


def _gl_hold(k):
    return GL_HOLDS[min(k, 7 - k)]


def _gl_hang(a, s):
    p = GL_HANG_PIVOT
    return p + (s - p) * math.cos(a), (s - p) * math.sin(a), a


def _gl_vk(k):
    """The small gate's vane k (0..5, top first) for the large gate's vane k (0..9): the timing slot it takes."""
    return k * 5.0 / (GL_NV - 1)


def gl_power():
    """As gate_power, heavier. Stage k rises over the same window with a CUBIC start and seats on the same frame;
    the stack then sinks GL_SINK under it and comes back (seat + 2 .. seat + 7). The ten vanes a side make their test
    swing in the small gate's six slots (spread over them), swing back past ajar and settle."""
    keys = {}
    seats = []
    for si, side in enumerate('lr'):
        for k in range(3):
            f0 = 8 + 12 * k + (4 if side == 'r' else 0)
            ks = [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'CUBIC', 'EASE_IN_OUT'), K(f0 + 12, GL_CAP[k], 'SINE', 'EASE_OUT')]
            # the sink: only the stage that has just seated carries the load; the dip is in its own track
            ks += [K(f0 + 14, GL_CAP[k] - GL_SINK, 'SINE', 'EASE_IN_OUT'), K(f0 + 19, GL_CAP[k], 'CONSTANT')]
            keys['cap_%s_%d' % (side, k)] = {'dy': ks}
            seats.append(f0 + 12)
        for k in range(GL_NV):
            f0 = 50 + 3 * _gl_vk(k) + 2 * si
            keys['vane_%s_%d' % (side, k)] = {'drz': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'CUBIC', 'EASE_IN_OUT'), K(f0 + 6, 0.45, 'SINE', 'EASE_IN_OUT'),
                                                      K(f0 + 13, GATE_AJAR - GL_VANE_OVER, 'SINE', 'EASE_IN_OUT'), K(f0 + 18, GATE_AJAR, 'CONSTANT')]}
    caps = [K(0, 0.0, 'CONSTANT')]
    for i, s in enumerate(sorted(seats)):
        caps += [K(s - 1, i / 6.0, 'SINE', 'EASE_IN_OUT'), K(s + 2, (i + 1) / 6.0, 'CONSTANT')]
    curves = {'strips': [K(0, 0.0, 'CONSTANT'), K(4, 0.0, 'LINEAR'), K(96, 1.0, 'CONSTANT')],
              'fan': [K(0, 0.0, 'CONSTANT'), K(30, 0.0, 'CUBIC', 'EASE_IN_OUT'), K(90, 1.0, 'CONSTANT')],
              'caps': caps}
    return keys, curves


def gl_link():
    """As gate_link, heavier. The index ring coasts past each of its three stops by 1% of that move and is drawn back
    (56 -> 58 -> 64, 132 -> 134 -> 140, 212 -> 214 -> 222). Each pair of shoes hits on the same frame (72, 148, 228)
    with a QUART start, recoils GL_RECOIL off the ring over two frames and is driven home again by hit + 4, when the
    pins begin to drop (as before, hit + 4 .. hit + 10)."""
    keys, curves = {}, {}
    for p, hit in enumerate(GATE_SHOE_HITS):
        for n in (p, p + 3):
            keys['shoe_%d' % n] = {'dx': [K(0, 0.0, 'CONSTANT'), K(hit - 12, 0.0, 'QUART', 'EASE_IN'), K(hit, -GL_GAP, 'SINE', 'EASE_OUT'),
                                          K(hit + 1.5, -GL_GAP + GL_RECOIL, 'QUAD', 'EASE_IN'), K(hit + 4, -GL_GAP, 'CONSTANT')]}
            keys['pin_%d' % n] = {'dy': [K(0, 0.0, 'CONSTANT'), K(hit + 4, 0.0, 'QUAD', 'EASE_IN'), K(hit + 10, -GL_PIN, 'CONSTANT')]}
        curves['inset_%d' % p] = [K(0, 0.0, 'CONSTANT'), K(hit, 0.0, 'LINEAR'), K(hit + 8, 1.0, 'CONSTANT')]
    curves['turn'] = [K(0, 0.0, 'CONSTANT'), K(4, 0.0, 'CUBIC', 'EASE_IN_OUT'), K(56, 0.6, 'SINE', 'EASE_OUT'), K(58, 0.606, 'SINE', 'EASE_IN_OUT'),
                      K(64, 0.6, 'CONSTANT'), K(84, 0.6, 'CUBIC', 'EASE_IN_OUT'), K(132, 0.3, 'SINE', 'EASE_OUT'), K(134, 0.297, 'SINE', 'EASE_IN_OUT'),
                      K(140, 0.3, 'CONSTANT'), K(160, 0.3, 'CUBIC', 'EASE_IN_OUT'), K(212, 1.0, 'SINE', 'EASE_OUT'), K(214, 1.007, 'SINE', 'EASE_IN_OUT'),
                      K(222, 1.0, 'CONSTANT')]
    return keys, curves


def gl_open():
    """As gate_open, heavier: each arm unfolds with a CUBIC start over the same window (10+8k .. 24+8k: it latches on
    the same frame), carries GL_ARM_OVER past and settles back by 31+8k; the fold to the hold pose is the same. The
    effect curves are the small gate's, frame for frame."""
    keys, curves = gate_open()
    for k in range(8):
        u = _gl_unf(k)
        keys['emit_%d' % k] = {'drz': [K(0, 0.0, 'CONSTANT'), K(10 + 8 * k, 0.0, 'CUBIC', 'EASE_IN_OUT'), K(24 + 8 * k, u + GL_ARM_OVER, 'SINE', 'EASE_IN_OUT'),
                                       K(31 + 8 * k, u, 'CONSTANT'), K(190 + 2 * k, u, 'SINE', 'EASE_IN_OUT'), K(206 + 2 * k, _gl_hold(k), 'CONSTANT')]}
    return keys, curves


def gl_clear():
    """As gate_clear, heavier: the lattice booms rise with a CUBIC start, carry GL_BOOM_OVER past upright and settle
    (front 0-22-28, back 3-25-30); the semaphore arms drop into their stops on 26 (the bell) and rebound once."""
    keys = {}
    for fb, f0 in (('f', 0), ('b', 3)):
        for lr in 'lr':
            keys['boom_%s_%s' % (fb, lr)] = {'drz': ([] if f0 == 0 else [K(0, 0.0, 'CONSTANT')]) + [K(f0, 0.0, 'CUBIC', 'EASE_IN_OUT'),
                                             K(f0 + 22, GATE_BOOM + GL_BOOM_OVER, 'SINE', 'EASE_IN_OUT'), K(min(30, f0 + 28), GATE_BOOM, 'CONSTANT')]}
    for s in 'fb':
        keys['sema_' + s] = {'drz': [K(0, 0.0, 'CONSTANT'), K(8, 0.0, 'QUAD', 'EASE_IN'), K(26, GATE_SEMA, 'SINE', 'EASE_OUT'),
                                     K(28, GATE_SEMA - GL_SEMA_BACK, 'SINE', 'EASE_IN'), K(30, GATE_SEMA, 'CONSTANT')]}
    return keys, {}


def gl_vent():
    """As gate_vent, the ten vanes a side in the small gate's six slots, each swinging past wide and settling."""
    keys = {}
    for si, side in enumerate('lr'):
        for k in range(GL_NV):
            f0 = 2 * _gl_vk(k) + si
            keys['vane_%s_%d' % (side, k)] = {'drz': ([] if f0 == 0 else [K(0, 0.0, 'CONSTANT')]) + [K(f0, 0.0, 'CUBIC', 'EASE_IN_OUT'),
                                              K(min(19.0, f0 + 8), GATE_WIDE - GATE_AJAR + GL_VANE_OVER, 'SINE', 'EASE_IN_OUT'), K(20, GATE_WIDE - GATE_AJAR, 'CONSTANT')]}
    return keys, {}


def gl_safety():
    """As gate_safety: each bar slides home by 8 and knocks back a hair off its stop (9) before it settles (10)."""
    keys = {'bar_%s' % s: {'dz': [K(0, 0.0, 'CUBIC', 'EASE_IN_OUT'), K(8, GL_BAR, 'SINE', 'EASE_OUT'), K(9, GL_BAR + 0.03, 'SINE', 'EASE_IN_OUT'), K(10, GL_BAR, 'CONSTANT')]}
            for s in 'lr'}
    return keys, {'lamp': [K(0, 0.0, 'CONSTANT'), K(7, 0.0, 'LINEAR'), K(10, 1.0, 'CONSTANT')]}


def gl_break():
    """As gate_break with the large gate's travels; the slam (30) is followed by the dropped top stages settling (a
    sink of GL_SINK and back by 38). Its last frame is what gl_recover's frame 0 carries."""
    out = GL_GAP + GL_HANG_S
    hang = [(f, _gl_hang(GL_HANG_A * _ease(f, 6, 24), GL_HANG_S)) for f in range(6, 25)]
    keys = {'pin_1': {'dy': [K(0, 0.0, 'EXPO', 'EASE_OUT'), K(2, GL_PIN, 'CONSTANT')]},
            'shoe_1': {'dx': [K(0, 0.0, 'CONSTANT'), K(2, 0.0, 'EXPO', 'EASE_OUT'), K(5, out, 'CONSTANT')] + [K(f, GL_GAP + h[0], 'LINEAR') for f, h in hang[:-1]] + [K(24, GL_GAP + hang[-1][1][0], 'CONSTANT')],
                       'dy': [K(0, 0.0, 'CONSTANT')] + [K(f, h[1], 'LINEAR') for f, h in hang[:-1]] + [K(24, hang[-1][1][1], 'CONSTANT')],
                       'drz': [K(0, 0.0, 'CONSTANT')] + [K(f, h[2], 'LINEAR') for f, h in hang[:-1]] + [K(24, hang[-1][1][2], 'CONSTANT')]}}
    sag, back = GATE_ARM_HANG
    for k, sg in ((1, 1.0), (6, -1.0)):
        keys['emit_%d' % k] = {'dry': [K(0, 0.0, 'CONSTANT'), K(1, 0.0, 'EXPO', 'EASE_OUT'), K(8, sg * back, 'CONSTANT')],
                               'drz': [K(0, 0.0, 'CONSTANT'), K(8, 0.0, 'QUAD', 'EASE_IN_OUT'), K(22, sag - 0.15, 'SINE', 'EASE_OUT'), K(50, sag, 'CONSTANT')]}
    for k in (0, 2, 3, 4, 5, 7):
        keys['emit_%d' % k] = {'drz': [K(0, 0.0, 'CONSTANT'), K(GATE_SLAM - 4, 0.0, 'QUAD', 'EASE_IN'), K(GATE_SLAM, -_gl_hold(k), 'CONSTANT')]}
    for side in 'lr':
        keys['cap_%s_2' % side] = {'dy': [K(0, 0.0, 'CONSTANT'), K(GATE_SLAM - 5, 0.0, 'QUAD', 'EASE_IN'), K(GATE_SLAM, -GL_CAP[2], 'SINE', 'EASE_OUT'),
                                          K(GATE_SLAM + 3, -GL_CAP[2] - GL_SINK, 'SINE', 'EASE_IN_OUT'), K(GATE_SLAM + 8, -GL_CAP[2], 'CONSTANT')]}
        dz, dy, drx = GL_BAR_SHEAR
        keys['bar_' + side] = {'dz': [K(0, 0.0, 'CONSTANT'), K(2, 0.0, 'EXPO', 'EASE_OUT'), K(9, dz, 'CONSTANT')],
                               'dy': [K(0, 0.0, 'CONSTANT'), K(5, 0.0, 'QUAD', 'EASE_IN'), K(10, dy, 'CONSTANT')],
                               'drx': [K(0, 0.0, 'CONSTANT'), K(5, 0.0, 'SINE', 'EASE_IN_OUT'), K(13, drx, 'CONSTANT')]}
        for k in range(GL_NV):
            f0 = 4 + (k % 3)
            keys['vane_%s_%d' % (side, k)] = {'drz': [K(0, 0.0, 'CONSTANT'), K(f0, 0.0, 'QUAD', 'EASE_OUT'), K(f0 + 7, GATE_HANG - GATE_AJAR, 'CONSTANT')]}
    curves = {'slew': [K(0, 0.0, 'CONSTANT'), K(2, 0.0, 'QUAD', 'EASE_IN'), K(GATE_SLAM, 1.0, 'CONSTANT')],
              'tear': [K(0, 1.0, 'QUAD', 'EASE_IN'), K(20, 0.0, 'CONSTANT')]}
    return keys, curves


def gl_recover():
    """As gate_recover with the large gate's travels and ten vanes a side (lowest first, in the small gate's slots);
    the index ring rolls back with a CUBIC start and coasts 1% past its mark before it settles (150 -> 152 -> 158)."""
    G_ = -GL_GAP
    hang0 = _gl_hang(GL_HANG_A, GL_HANG_S)
    sq = [(f, _gl_hang(GL_HANG_A * (1.0 - _ease(f, 24, 36)), GL_HANG_S)) for f in range(24, 37)]
    d0 = G_ + GL_GAP + hang0[0]
    keys = {'shoe_1': {'dx': [K(0, d0, 'CONSTANT')] + [K(f, h[0], 'LINEAR') for f, h in sq[:-1]] + [K(36, GL_HANG_S, 'SINE', 'EASE_IN_OUT'), K(40, 0.0, 'CONSTANT')],
                       'dy': [K(0, hang0[1], 'CONSTANT')] + [K(f, h[1], 'LINEAR') for f, h in sq[:-1]] + [K(36, 0.0, 'CONSTANT')],
                       'drz': [K(0, hang0[2], 'CONSTANT')] + [K(f, h[2], 'LINEAR') for f, h in sq[:-1]] + [K(36, 0.0, 'CONSTANT')]}}
    for pins, shoes, f0 in (((2, 5), (2, 5), 44), ((4,), (4,), 56), ((0, 3), (0, 3), 68)):
        for n in pins:
            keys['pin_%d' % n] = {'dy': [K(0, -GL_PIN, 'CONSTANT'), K(f0, -GL_PIN, 'SINE', 'EASE_IN_OUT'), K(f0 + 6, 0.0, 'CONSTANT')]}
        for n in shoes:
            keys['shoe_%d' % n] = {'dx': [K(0, G_, 'CONSTANT'), K(f0 + 6, G_, 'QUAD', 'EASE_OUT'), K(f0 + 14, 0.0, 'CONSTANT')]}
    sag, back = GATE_ARM_HANG
    for k, sg in ((1, 1.0), (6, -1.0)):
        keys['emit_%d' % k] = {'dry': [K(0, sg * back, 'CONSTANT'), K(4, sg * back, 'SINE', 'EASE_IN_OUT'), K(18, 0.0, 'CONSTANT')],
                               'drz': [K(0, _gl_hold(k) + sag, 'CONSTANT'), K(14, _gl_hold(k) + sag, 'SINE', 'EASE_IN_OUT'), K(32, 0.0, 'CONSTANT')]}
    dz, dy, drx = GL_BAR + GL_BAR_SHEAR[0], GL_BAR_SHEAR[1], GL_BAR_SHEAR[2]
    for si, side in enumerate('lr'):
        keys['bar_' + side] = {'dz': [K(0, dz, 'CONSTANT'), K(152, dz, 'QUAD', 'EASE_IN'), K(160, 0.0, 'CONSTANT')],
                               'dy': [K(0, dy, 'CONSTANT'), K(140, dy, 'SINE', 'EASE_IN_OUT'), K(150, 0.0, 'CONSTANT')],
                               'drx': [K(0, drx, 'CONSTANT'), K(140, drx, 'SINE', 'EASE_IN_OUT'), K(150, 0.0, 'CONSTANT')]}
        for k in range(GL_NV):
            f0 = 120 + 3 * (5 - _gl_vk(k)) + si
            keys['vane_%s_%d' % (side, k)] = {'drz': [K(0, GATE_HANG - GATE_AJAR, 'CONSTANT'), K(f0, GATE_HANG - GATE_AJAR, 'SINE', 'EASE_IN_OUT'), K(f0 + 16, 0.0, 'CONSTANT')]}
        f0 = 162 + 4 * si
        keys['cap_%s_2' % side] = {'dy': [K(0, -GL_CAP[2], 'CONSTANT'), K(f0, -GL_CAP[2], 'CUBIC', 'EASE_IN_OUT'), K(f0 + 14, 0.0, 'SINE', 'EASE_OUT'),
                                          K(f0 + 16, -GL_SINK, 'SINE', 'EASE_IN_OUT'), K(f0 + 21, 0.0, 'CONSTANT')]}
    back_c = [K(0, 1.0, 'CONSTANT'), K(86, 1.0, 'CUBIC', 'EASE_IN_OUT'), K(150, 0.0, 'SINE', 'EASE_OUT'), K(152, -0.007, 'SINE', 'EASE_IN_OUT'), K(158, 0.0, 'CONSTANT')]
    curves = {'slew': list(back_c), 'turn': list(back_c),
              'strips': [K(0, 0.0, 'CONSTANT'), K(160, 0.0, 'LINEAR'), K(196, 1.0, 'CONSTANT')],
              'caps': [K(0, 0.0, 'CONSTANT'), K(150, 0.0, 'SINE', 'EASE_IN_OUT'), K(160, 4 / 6.0, 'CONSTANT'), K(175, 4 / 6.0, 'SINE', 'EASE_IN_OUT'),
                       K(178, 5 / 6.0, 'CONSTANT'), K(179, 5 / 6.0, 'SINE', 'EASE_IN_OUT'), K(182, 1.0, 'CONSTANT')]}
    return keys, curves


CLIPS['rift_gate_large'] = {name: dict(spec, keys={}, curves={}) for name, spec in CLIPS['rift_gate'].items()}
AUTHORS.update({('rift_gate_large', 'power'): gl_power, ('rift_gate_large', 'link'): gl_link, ('rift_gate_large', 'open'): gl_open,
                ('rift_gate_large', 'clear'): gl_clear, ('rift_gate_large', 'vent'): gl_vent, ('rift_gate_large', 'safety'): gl_safety,
                ('rift_gate_large', 'break'): gl_break, ('rift_gate_large', 'recover'): gl_recover})

CHANNELS = ('dx', 'dy', 'dz', 'drx', 'dry', 'drz')


def bake(name, clip, keys, curves):
    scene = bpy.context.scene
    for ob in list(bpy.data.objects):
        bpy.data.objects.remove(ob, do_unlink=True)
    frames = clip['frames']
    tracks, out_curves = {}, {}

    def fcurve_for(ob, prop, ks):
        ob[prop] = 0.0
        for f, v, interp, ease in ks:
            ob[prop] = float(v)
            ob.keyframe_insert(data_path='["%s"]' % prop, frame=f)
        fc = next(c for c in ob.animation_data.action.fcurves if c.data_path == '["%s"]' % prop) \
            if hasattr(ob.animation_data.action, 'fcurves') else None
        if fc is None:
            # Blender 5 slotted actions: find the curve through the channelbag
            act = ob.animation_data.action
            for layer in act.layers:
                for strip in layer.strips:
                    for bag in strip.channelbags:
                        for c in bag.fcurves:
                            if c.data_path == '["%s"]' % prop:
                                fc = c
        for kp, (f, v, interp, ease) in zip(sorted(fc.keyframe_points, key=lambda p: p.co.x), sorted(ks, key=lambda q: q[0])):
            kp.interpolation = interp
            if ease != 'AUTO':
                kp.easing = ease
            if interp == 'ELASTIC':
                # Blender's elastic bounce size is absolute (0.8 by default); 0 makes it follow the size of the move
                kp.amplitude = 0.0
                kp.period = 3.0
        fc.update()
        return fc

    for node, chans in keys.items():
        ob = bpy.data.objects.new(node, None)
        scene.collection.objects.link(ob)
        fcs = {ch: fcurve_for(ob, ch, ks) for ch, ks in chans.items()}
        data = []
        for f in range(frames):
            for ch in CHANNELS:
                data.append(round(fcs[ch].evaluate(f), 5) if ch in fcs else 0.0)
        tracks[node] = data
    for cname, ks in curves.items():
        ob = bpy.data.objects.new('curve_' + cname, None)
        scene.collection.objects.link(ob)
        fc = fcurve_for(ob, 'v', ks)
        out_curves[cname] = [round(fc.evaluate(f), 5) for f in range(frames)]
    return {'frames': frames, 'drive': clip['drive'], 'tracks': tracks, 'curves': out_curves}


def main(src, dst):
    model = json.load(open(src))
    base = dst.replace('\\', '/').split('/')[-1].split('.')[0]
    specs = CLIPS.get(base, {})
    if not specs:
        json.dump(model, open(dst, 'w'))
        print(base, 'no clips')
        return
    model['clips'] = {}
    for cname, clip in specs.items():
        if base == 'rift_destabilizer' and cname in ('startup', 'stall', 'slam', 'drop'):
            keys, curves = {'startup': destab_startup, 'stall': destab_stall, 'slam': destab_slam, 'drop': destab_drop}[cname]()
        elif (base, cname) in AUTHORS:
            keys, curves = AUTHORS[(base, cname)]()
        else:
            keys, curves = clip['keys'], clip['curves']
        model['clips'][cname] = bake(base, clip, keys, curves)
        print(base, cname, len(model['clips'][cname]['tracks']), 'tracks', len(model['clips'][cname]['curves']), 'curves')
    json.dump(model, open(dst, 'w'))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
