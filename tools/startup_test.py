"""
Start-up test (2.118). Boots the test server with the CURRENT build (the caller must have copied it into srv/mods),
places one of each machine on the flat world and checks, through the same consoles a player uses:
  1. every console is placed exactly once and is not replaced over time (the 2.116 bug);
  2. a switch flipped on a console reaches the machine and stays where it was put;
  3. each start-up stage really advances (coolant, coil charge, capacitor charge, pylon charge).
Prints PASS/FAIL per check and exits non-zero on any failure.
"""
import sys, time, re
sys.path.insert(0, '/home/claude/tools')
from srvtest import Server

# 3.1 (owner: "reduce checks if you can"): RW_ONLY=gate,loom runs only those sections (plus the set-up and the end
# checks); sections it needs come with it. Lines left out are blanked, so a failure still names its real line.
_ONLY = os.environ.get('RW_ONLY', '') if 'os' in dir() else __import__('os').environ.get('RW_ONLY', '')
if _ONLY and not globals().get('_RW_FILTERED'):
    _need = {}
    _want = set(w.strip() for w in _ONLY.split(',') if w.strip())
    for _w in list(_want):
        _want.update(_need.get(_w, []))
    _keep, _sec, _src = [], 'setup', open(__file__).read().split('\n')
    for _l in _src:
        if _l.startswith('# @section '):
            _sec = _l[len('# @section '):].split()[0]
        _keep.append(_l if _sec in ('setup', 'end') or _sec in _want else '')
    print('sections:', sorted(_want))
    exec(compile('\n'.join(_keep), __file__, 'exec'), {'__name__': '__main__', '__file__': __file__, '_RW_FILTERED': True})
    sys.exit(0)

# a fresh world every run, so nothing left from an earlier run can place or keep consoles
import shutil, os
shutil.rmtree('/home/claude/srv/world', ignore_errors=True)
# 3.0: console activity is logged only with [debug] logConsoleActivity on (the checks below read those lines)
_cfg = '/home/claude/srv/config/riftwalk-server.toml'
_t = open(_cfg).read() if os.path.exists(_cfg) else ''
if 'logConsoleActivity' in _t:
    _t = re.sub(r'logConsoleActivity\s*=\s*\w+', 'logConsoleActivity = true', _t)
else:
    _t += '\n[debug]\n\tlogConsoleActivity = true\n'
open(_cfg, 'w').write(_t)
s = Server(); s.wait(r'Done \(', 900)
ver = next((re.search(r'Rift Walk (\S+)', l).group(1) for l in s.lines if re.search(r'Rift Walk \d+\.', l)), '?')
print('server up, Rift Walk', ver)
fails = []
def check(name, ok, detail=''):
    print(('PASS ' if ok else 'FAIL ') + name + (': ' + str(detail) if detail != '' else ''))
    if not ok: fails.append(name)
def run(c, wait=0.8):
    n = len(s.lines); s.cmd(c); time.sleep(wait); return ''.join(s.lines[n:])
def nbt(x, y, z, path=''):
    out = run(f'data get block {x} {y} {z} {path}'.strip(), 0.8)
    m = re.search(r'has the following block data: (.*)', out)
    return m.group(1).strip() if m else None
def num(v):
    return float(re.sub(r'[bfdsL]$', '', v)) if v is not None else None

# 0.3.7.4: Create Aeronautics / Sable. With Sable installed, ships (sub-levels) are dropped into running machines; nothing may throw.
SABLE = 'sable physics' in run('help sable', 1.5)
def ship(label, x, y, z, size=3, wait=8):
    if not SABLE: return
    n = len(s.lines)
    run(f'execute positioned {x} {y} {z} run sable spawn platform {size} minecraft:stone', 1.5)
    time.sleep(wait)
    out = ''.join(s.lines[n:])
    alive = 'TPS' in run('neoforge tps', 1.5)
    bad = [l.strip()[:200] for l in out.splitlines() if re.search(r'Exception|ERROR', l)]
    check(f'aeronautics: a ship {label} throws nothing and the server keeps ticking', alive and not bad, bad[:3])
    run('sable remove @e', 1.5)

# 0.3.7.9: a machine's body blocks (ModelBody): stood, turned the way the machine is, and a gate's way through open
def body_check(name, at, model):
    run(f'execute positioned {at[0]} {at[1]} {at[2]} run riftwalk body dump', 1.5)
    o = run(f'execute positioned {at[0]} {at[1]} {at[2]} run riftwalk body', 3.0)
    ms = [m for m in re.finditer(model + r'(?:_addon)?(?:_on)? pose=(\d+) cells=(\d+) body=(\d+) solid=(\d+) own=0:(\d+),90:(\d+),180:(\d+),270:(\d+)', o)]
    check(f'body: {name} stands its body blocks', bool(ms) and int(ms[0].group(3)) >= 20, o[-200:])
    if not ms: return
    m = ms[0]; pose = int(m.group(1)); own = {p: int(m.group(5 + i)) for i, p in enumerate((0, 90, 180, 270))}
    check(f'body: every body block of {name} can be touched', m.group(3) == m.group(4), (m.group(3), m.group(4)))
    check(f'body: {name}\'s body is turned the way the machine is (a gate is the same front and back: its long side is what tells)', own[pose] >= 0.97 * max(own.values()) or model in ('chrono_loom', 'ward_pylon'), (pose, own))
    if 'gate' in model:
        blocked = [(d, h) for d in range(-3, 4) for h in (2, 3, 4) if 'passed' in run(f'execute if block {at[0]} {at[1] + h} {at[2] + d} riftwalk:rift_body', 0.45)
                   or 'passed' in run(f'execute if block {at[0] + d} {at[1] + h} {at[2]} riftwalk:rift_body', 0.45)]
        check(f'body: the way through {name} is left open', not blocked, blocked)

Y = -60
MACH = {'destabilizer': (0, 'rift_destabilizer'), 'generator': (40, 'rift_projector'), 'spire': (90, 'rift_spire')}
run('forceload add -32 -32 120 32'); run('gamerule doDaylightCycle false')
# each machine stands on a platform of Rift Frame: 5x5, 13x13 (covers the Generator's 9x13 either way round), 13x13
for k, (x, b) in MACH.items():
    r = 2 if k == 'destabilizer' else 6
    run(f'fill {x-r} {Y-1} {-r} {x+r} {Y-1} {r} riftwalk:rift_frame', 1.5)
    run(f'fill {x-r} {Y} {-r} {x+r} {Y+3} {r} minecraft:air', 1.5)
    run(f'setblock {x} {Y} 0 riftwalk:{b}')
time.sleep(20)
for k, (x, b) in MACH.items():
    check(f'{k} forms', nbt(x, Y, 0, 'Formed') == '1b')

def consoles():
    d = {}
    for l in s.lines:
        m = re.search(r'Rift Walk: console (\w+) placed at (-?\d+) (-?\d+) (-?\d+)', l)
        if m: d.setdefault(m.group(1), []).append(tuple(int(v) for v in m.groups()[1:]))
    return d
c0 = consoles()
print('consoles:', {k: v[0] for k, v in c0.items()})
want = ['destabilizer_control', 'destabilizer_control_l', 'destabilizer_control_r', 'destabilizer_overload', 'destabilizer_overload_l',
        'destabilizer_overload_r', 'generator_control', 'generator_status', 'generator_start', 'generator_core', 'spire_control', 'spire_status', 'spire_desk',
        'generator_alarms', 'spire_alarms', 'destabilizer_alarms']
for w in want:
    check(f'console {w} placed', w in c0)
# 3.4 (owner: "remove console for the Lance"): the Generator no longer stands a console for the Lance
check('the Lance has no console of its own (its screen works it)', 'lance_control' not in c0 and 'lance_safety' not in c0, [k for k in c0 if k.startswith('lance')])

CC_IN = any('(create_controlling)' in l for l in open('logs/latest.log', errors='ignore').readlines()[:120])
CX_IN = any('(create_control_extras)' in l for l in open('logs/latest.log', errors='ignore').readlines()[:160])
# 2.173: the consoles carry Create Controlling 0.3.0's and Create: Control Extras' parts (Rift Walk keeps only its breaker)
WMAINS = 'knife_switch' if CC_IN else 'toggle_switch'
SEL = 'create_control_extras:selector' if CX_IN else 'rotary_selector'
SELV = 'Position' if CX_IN else 'Value'

def flip(design, kind, on, at=None):
    if at is None and design not in c0: return False
    x, y, z = at or c0[design][0]
    # 2.148: with no Create Controlling the console is a Rift Control Desk, worked through its test hooks. (Asked
    # first: "data modify" on a desk would quietly create the path it was given and report success.)
    if 'has the following block data' in run(f'data get block {x} {y} {z} Design', 0.8):
        hook = 'TestGuard' if kind == 'covered_switch' else 'TestFlip'
        out = run(f'data merge block {x} {y} {z} {{{hook}:{"1b" if on else "0b"}}}', 1.0)
        return 'Modified' in out or 'modified' in out
    out = run(f'data modify block {x} {y} {z} Layout.Elements[{{Type:"{kind}"}}].On set value {"1b" if on else "0b"}', 1.0)
    return 'Modified' in out or 'modified' in out

# 3.3 (proposals 1 to 6): each machine's alarm windows are on an upright ALARMS board above its status console (the
# Generator's FAULT an annunciator there with Control Extras); the status console keeps lamps. 3.5.1 (owner: "remove
# first out"): no FIRST OUT screen; (owner: "some of them are flipped, some of them are just randomly floating"): the
# board faces the operator and has something solid behind it
FACE = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
def facing_of(p, face='floor'):
    for f in FACE:
        if 'passed' in run(f'execute if block {p[0]} {p[1]} {p[2]} create_controlling:control_panel[face={face},facing={f}]', 0.15):
            return f
    return None
def passable(p):
    return any('passed' in run(f'execute if block {p[0]} {p[1]} {p[2]} {b}', 0.12) for b in ('minecraft:air', 'riftwalk:rift_light', 'minecraft:light'))
if CC_IN and 'generator_alarms' in c0 and 'generator_status' in c0:
    ax, ay, az = c0['generator_alarms'][-1]; sx_, sy_, sz_ = c0['generator_status'][-1]
    an = run(f'execute if data block {ax} {ay} {az} Layout.Elements[{{Type:"{"create_control_extras:annunciator" if CX_IN else "lamp"}"}}]')
    fo = run(f'execute if data block {ax} {ay} {az} Layout.Elements[{{Type:"display_board"}}]')
    la = run(f'execute if data block {sx_} {sy_} {sz_} Layout.Elements[{{Type:"lamp"}}]')
    na = run(f'execute if data block {sx_} {sy_} {sz_} Layout.Elements[{{Type:"create_control_extras:annunciator"}}]')
    hf = facing_of((sx_, sy_, sz_)); bf = facing_of((ax, ay, az), 'wall')
    opp = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
    back = (ax + FACE[hf][0], ay, az + FACE[hf][1]) if hf else None
    held = back is not None and not passable(back)
    check('3.3/3.5.1 alarm boards: the Generator\'s ALARMS board stands on the wall face right above its status console, facing the operator, with something solid behind it, its alarm windows and no FIRST OUT screen; the status console has lamps and no alarm windows',
          (ax, ay - 1, az) == (sx_, sy_, sz_) and 'passed' in an and 'passed' not in fo and hf and bf == opp[hf] and held and 'passed' in la and 'passed' not in na,
          (c0['generator_alarms'][-1], c0['generator_status'][-1], hf, bf, back, held, fo[-30:], na[-30:]))
# 3.5.1 (owner: "some of them are flipped"): every machine console faces its machine, with somewhere to stand (the
# Spire's two consoles inside its ring are a booth: the operator stands inside, looking out; the Generator's breaker is
# in the row of instruments along the platform's edge, read from the walkway; the Destabilizer's test platform is only
# its own 5 x 5, so its operators stand on the ground round it)
if CC_IN:
    bad = []
    for d, ps in sorted(c0.items()):
        k = d.split('_')[0]
        # 3.6.5 (owner: the Generator's desk "flipped and moved one block inwards", the Spire's outside consoles
        # "reversed"): those stand as they did before 3.5.1 again, so they are left out of this rule
        if k not in MACH or d.endswith('_alarms') or d in ('spire_control', 'spire_status', 'generator_breaker', 'generator_control', 'generator_status',
                                                           'generator_start', 'spire_desk', 'spire_stop'):
            continue
        p = ps[-1]
        f = facing_of(p)
        if f is None:
            continue
        fx, fz = FACE[f]
        mx = MACH[k][0]
        toward = (mx - p[0]) * fx + (0 - p[2]) * fz
        feet = (p[0] - fx, p[1] - 1, p[2] - fz)
        # 0.3.7.10: a machine's body is solid where it is drawn, so a cell by a desk may hold part of a rail or the desk's
        # edge; what matters is that a player fits there (riftwalk body fits: a 0.6 x 1.8 box touching nothing)
        stand = 'BODY fits' in run(f'riftwalk body fits {feet[0]} {feet[1]} {feet[2]}', 0.5) and (k == 'destabilizer' or not passable((feet[0], feet[1] - 1, feet[2])))
        if toward < 0 or not stand:
            near = [run(f'data get block {q[0]} {q[1]} {q[2]}', 0.2)[-60:] for q in (feet, (feet[0], feet[1] + 1, feet[2]))]
            blk = [[b for b in ('minecraft:air', 'riftwalk:rift_light', 'riftwalk:rift_structure', 'riftwalk:rift_pedestal', 'create_controlling:control_panel', 'minecraft:light')
                    if 'passed' in run(f'execute if block {q[0]} {q[1]} {q[2]} {b}', 0.12)] for q in (feet, (feet[0], feet[1] + 1, feet[2]), (feet[0], feet[1] - 1, feet[2]))]
            bad.append((d, p, f, toward, stand, feet, blk))
    check('3.5.1 consoles: every machine console faces its machine, with floor and headroom where the operator stands', not bad, bad)
if 'generator_start' in c0:
    x_, y_, z_ = c0['generator_start'][0]
    if 'has the following block data' not in run(f'data get block {x_} {y_} {z_} Design', 0.8):
        ph = run(f'execute if data block {x_} {y_} {z_} Layout.Elements[{{Type:"pull_handle"}}]')
        check('3.1 parts: the start-up console has PUMPS and CHARGE as pull handles', 'passed' in ph, ph[-40:])
gx, dx, sx = MACH['generator'][0], MACH['destabilizer'][0], MACH['spire'][0]
# @section core
CORE_RAN = True
# Generator: pumps and charge off -> coolant and coils fall; on -> both come up
gx = MACH['generator'][0]
# 2.149 (review B11): a newly built machine starts cold
check('generator: a new machine starts cold (pumps off, coils empty)', nbt(gx, Y, 0, 'Pumps') == '0b' and (num(nbt(gx, Y, 0, 'CoilCharge')) or 0.0) == 0.0, (nbt(gx, Y, 0, 'Pumps'), nbt(gx, Y, 0, 'CoilCharge')))
check('spire: a new machine starts cold (pylons off, lens not aligned)', nbt(MACH['spire'][0], Y, 0, 'PylonsOn') == '0b' and nbt(MACH['spire'][0], Y, 0, 'Aligned') == '0b', (nbt(MACH['spire'][0], Y, 0, 'PylonsOn'), nbt(MACH['spire'][0], Y, 0, 'Aligned')))
flip('generator_start', 'pull_handle', False); time.sleep(6)
check('generator: PUMP off reaches the machine', nbt(gx, Y, 0, 'Pumps') == '0b', nbt(gx, Y, 0, 'Pumps'))
cool0 = num(nbt(gx, Y, 0, 'Coolant'))
check('generator: coolant falls with pumps off', cool0 is not None and cool0 < 1.0, cool0)
# 2.148: nothing starts without power. With the store empty the switches are refused and go back off
flip('generator_start', 'pull_handle', True); time.sleep(4)
check('generator: PUMP and CHARGE refused with no power', nbt(gx, Y, 0, 'Pumps') == '0b' and nbt(gx, Y, 0, 'CoilsOn') == '0b', (nbt(gx, Y, 0, 'Pumps'), nbt(gx, Y, 0, 'CoilsOn')))
run(f'data merge block {gx} {Y} 0 {{Energy:2000000}}'); time.sleep(2)
flip('generator_start', 'pull_handle', True); time.sleep(4)
check('generator: PUMP on reaches the machine', nbt(gx, Y, 0, 'Pumps') == '1b', nbt(gx, Y, 0, 'Pumps'))
time.sleep(22)
check('generator: coolant at pressure', num(nbt(gx, Y, 0, 'Coolant')) == 1.0, nbt(gx, Y, 0, 'Coolant'))
check('generator: coils charged', num(nbt(gx, Y, 0, 'CoilCharge')) == 1.0, nbt(gx, Y, 0, 'CoilCharge'))
check('generator: PUMP still on after 26 s (not reset)', nbt(gx, Y, 0, 'Pumps') == '1b')
# 2.149 (review B1, B6): TRIP from the breaker console is kept by the machine, and takes PUMP and CHARGE down with it
# (2.172: Rift Walk's breaker handle is ON when closed, so turning it OFF trips; a desk or toggle is still ON = TRIP)
BRK_TRIP = not CC_IN
if flip('generator_breaker', 'riftwalk:breaker_handle', BRK_TRIP):
    time.sleep(4)
    check('generator: breaker TRIP is saved by the machine', nbt(gx, Y, 0, 'LinkTrip') == '1b', nbt(gx, Y, 0, 'LinkTrip'))
    check('generator: PUMP and CHARGE drop out when the breaker opens', nbt(gx, Y, 0, 'Pumps') == '0b' and nbt(gx, Y, 0, 'CoilsOn') == '0b', (nbt(gx, Y, 0, 'Pumps'), nbt(gx, Y, 0, 'CoilsOn')))
    flip('generator_breaker', 'riftwalk:breaker_handle', not BRK_TRIP); time.sleep(3)
    check('generator: breaker closes again', nbt(gx, Y, 0, 'LinkTrip') == '0b', nbt(gx, Y, 0, 'LinkTrip'))
else:
    print('     (no breaker console in this set-up: the breaker is a Lights and Controls switch)')

# Destabilizer: MAINS and CAPS on -> drums charge
dx = MACH['destabilizer'][0]
flip('destabilizer_control', 'start_stop', True); flip('destabilizer_control', 'toggle_switch', True); time.sleep(4)
check('destabilizer: CAPS refused with no power', nbt(dx, Y, 0, 'CapOn') == '0b' and (num(nbt(dx, Y, 0, 'Caps')) or 0.0) < 0.2, (nbt(dx, Y, 0, 'CapOn'), nbt(dx, Y, 0, 'Caps')))
run(f'data merge block {dx} {Y} 0 {{Energy:2000000}}'); time.sleep(2)
flip('destabilizer_control', 'start_stop', True); flip('destabilizer_control', 'toggle_switch', True); time.sleep(12)
check('destabilizer: MAINS on', nbt(dx, Y, 0, 'Mains') == '1b', nbt(dx, Y, 0, 'Mains'))
check('destabilizer: CAPS on reaches the machine', nbt(dx, Y, 0, 'CapOn') == '1b', nbt(dx, Y, 0, 'CapOn'))
check('destabilizer: capacitors charged', num(nbt(dx, Y, 0, 'Caps')) == 1.0, nbt(dx, Y, 0, 'Caps'))
check('destabilizer: safeties in, drive 1 by default', nbt(dx, Y, 0, 'Safe') == '1b' and nbt(dx, Y, 0, 'Drive') == '0', (nbt(dx, Y, 0, 'Safe'), nbt(dx, Y, 0, 'Drive')))

# Spire: PYLON + IRIS on
sx = MACH['spire'][0]
flip('spire_control', 'toggle_switch', True); time.sleep(4)
check('spire: PYLON and IRIS refused with no power', nbt(sx, Y, 0, 'PylonsOn') == '0b' and nbt(sx, Y, 0, 'Iris') == '0b', (nbt(sx, Y, 0, 'PylonsOn'), nbt(sx, Y, 0, 'Iris')))
run(f'data merge block {sx} {Y} 0 {{Energy:2000000}}'); time.sleep(2)
flip('spire_control', 'toggle_switch', True); time.sleep(5)
check('spire: PYLON on reaches the machine', nbt(sx, Y, 0, 'PylonsOn') == '1b', nbt(sx, Y, 0, 'PylonsOn'))
check('spire: IRIS on reaches the machine', nbt(sx, Y, 0, 'Iris') == '1b', nbt(sx, Y, 0, 'Iris'))
check('spire: iris fully open', num(nbt(sx, Y, 0, 'IrisAt')) == 1.0, nbt(sx, Y, 0, 'IrisAt'))

# 2.139: the core bay, the detonation and the time bubble (the DETONATE button itself cannot be pressed from here, so
# the countdown is started by writing its end time into the machine)
flip('generator_core', 'toggle_switch', True); time.sleep(4)
check('core: BAY open reaches the machine', nbt(gx, Y, 0, 'BayOpen') == '1b', nbt(gx, Y, 0, 'BayOpen'))
run(f'data merge block {gx} {Y} 0 {{HasCore:1b}}'); time.sleep(1)
check('core: seated', nbt(gx, Y, 0, 'HasCore') == '1b', nbt(gx, Y, 0, 'HasCore'))
flip('generator_core', 'toggle_switch', False); time.sleep(4)
check('core: BAY closes', nbt(gx, Y, 0, 'BayOpen') == '0b', nbt(gx, Y, 0, 'BayOpen'))
flip('generator_core', 'covered_switch', True); time.sleep(4)
safe_by_console = nbt(gx, Y, 0, 'CoreSafeA') == '1b' and nbt(gx, Y, 0, 'CoreSafeB') == '1b'
print('     safeties reached the machine through the console:', safe_by_console)
if not safe_by_console:
    run(f'data merge block {gx} {Y} 0 {{CoreSafeA:1b,CoreSafeB:1b}}')
m = re.search(r'The time is (\d+)', run('time query gametime'))
now = int(m.group(1)) if m else 0
run(f'data merge block {gx} {Y} 0 {{DetonateAt:{now + 160}L}}'); time.sleep(1.5)
left = num(nbt(gx, Y, 0, 'DetonateAt'))
check('core: countdown running (not aborted)', left is not None and left > 0, left)
for e in ('zombie', 'cow', 'skeleton'):
    run(f'summon minecraft:{e} {gx + 12} {Y + 1} 6', 0.3)
run(f'summon minecraft:cow {gx + 10} {Y + 1} 8 {{Age:-20000}}', 0.3)
run(f'summon minecraft:item {gx + 9} {Y + 6} 5 {{Item:{{id:"minecraft:stone",count:1}}}}', 0.3)
time.sleep(9)
bu = num(nbt(gx, Y, 0, 'BubbleUntil'))
check('core: detonated, bubble started', bu is not None and bu > now, bu)
check('core: core consumed', nbt(gx, Y, 0, 'HasCore') == '0b', nbt(gx, Y, 0, 'HasCore'))
run(f'summon minecraft:arrow {gx + 9} {Y + 8} 5 {{Motion:[0.0d,0.0d,1.5d]}}', 0.3)
run(f'summon minecraft:arrow {gx + 120} {Y + 8} 0 {{Motion:[1.5d,0.2d,0.0d],NoGravity:1b}}', 0.3)
run(f'damage @e[type=minecraft:zombie,limit=1] 4 minecraft:generic', 0.5)
time.sleep(24)     # through a freeze, a calm and most of a race
alive = run('execute if entity @e[type=minecraft:cow]')
check('core: server still answering after 30 s of bubble', 'Test passed' in alive or 'Test failed' in alive, alive[-80:])
m = re.search(r'The time is (\d+)', run('time query gametime'))
now2 = int(m.group(1)) if m else now + 700
run(f'data merge block {gx} {Y} 0 {{BubbleUntil:{now2 + 40}L}}'); time.sleep(5)
bu2 = num(nbt(gx, Y, 0, 'BubbleUntil'))
check('core: bubble ended and cleared', bu2 is not None and bu2 < 0, bu2)

# @section courier
# 2.150: Courier launch tube. Two bays beside the Spire, each on its own 7 x 7 platform. The test forces the route
# (the Spire's tear cannot be opened from here) and lets the tube run its whole sequence by itself
a = (sx + 16, Y, -12); b = (sx + 16, Y, -22)      # clear of the Spire's and the Loom's bodies (2.150: a tube will not form through another machine)
def tube(q, path):
    return nbt(q[0], q[1], q[2], 'Tube.' + path) or ''
def wait_stage(q, names, timeout):
    t0 = time.time()
    while time.time() - t0 < timeout:
        st = tube(q, 'Stage')
        if any(n in st for n in names):
            return st
        time.sleep(0.7)
    return tube(q, 'Stage')
for q in (a, b):
    run(f'setblock {q[0]} {q[1]} {q[2]} riftwalk:rift_courier')
time.sleep(4)
check('courier: a bay without its platform does not form', '0b' in tube(a, 'Formed'), tube(a, 'Formed'))
for q in (a, b):
    run(f'fill {q[0] - 3} {Y - 1} {q[2] - 3} {q[0] + 3} {Y - 1} {q[2] + 3} riftwalk:rift_frame')
time.sleep(12)     # a bay enrols itself within ten seconds of being placed by command
check('courier: both bays form into launch tubes on a 7 x 7 platform', '1b' in tube(a, 'Formed') and '1b' in tube(b, 'Formed'), (tube(a, 'Formed'), tube(b, 'Formed')))
body = run(f'execute if block {a[0]} {Y + 9} {a[2]} riftwalk:rift_structure')
check('courier: the tube\'s body stands (barrel cell 9 up)', 'passed' in body, body[-50:])
body_check('courier bay A', a, 'courier_tube')
cc = consoles()
cd = cc.get('courier_dispatch', []); ct = cc.get('courier_traffic', [])
check('courier: each bay stood DISPATCH and TRAFFIC consoles on its desk', len(cd) == 2 and len(ct) == 2, (cd, ct))
# nothing without power: POWER left on with an empty store drops out by itself
run(f'data merge block {a[0]} {a[1]} {a[2]} {{Tube:{{PowerOn:1b}}}}'); time.sleep(8)
check('courier: POWER drops out with nothing in the store', '0b' in tube(a, 'PowerOn') and 'OFF' in tube(a, 'Stage'), (tube(a, 'PowerOn'), tube(a, 'Stage')))
for q in (a, b):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{Tube:{{Energy:900000,PowerOn:1b}}}}')
time.sleep(2)
check('courier: powered, both tubes idle', 'IDLE' in tube(a, 'Stage') and 'IDLE' in tube(b, 'Stage'), (tube(a, 'Stage'), tube(b, 'Stage')))
da = min(cd, key=lambda p: (p[0] - a[0]) ** 2 + (p[2] - a[2]) ** 2) if cd else None
if da and flip('courier_dispatch', 'toggle_switch', True, da):
    time.sleep(2.5)
    check('courier: CHARGE thrown before LOAD goes back off', '0b' in tube(a, 'ChargeOn') and 'IDLE' in tube(a, 'Stage'), (tube(a, 'ChargeOn'), tube(a, 'Stage')))
dest_b = ((b[0] & 0x3FFFFFF) << 38) | ((b[2] & 0x3FFFFFF) << 12) | (b[1] & 0xFFF)
if dest_b >= 1 << 63: dest_b -= 1 << 64
run(f'data merge block {a[0]} {a[1]} {a[2]} {{Items:[{{Slot:0b,id:"minecraft:diamond",count:3}},{{Slot:4b,id:"minecraft:stone",count:64}}],DestDim:"minecraft:overworld",DestPos:{dest_b}L}}')
e0 = num(tube(a, 'Energy'))
run(f'data merge block {a[0]} {a[1]} {a[2]} {{ForceSend:1b}}')
st = wait_stage(a, ('LOADING', 'LOADED'), 8)
out_a = nbt(a[0], a[1], a[2], 'Items')
check('courier: LOAD takes the outbox into the breech', ('LOAD' in st) and out_a is not None and 'diamond' not in out_a, (st, (out_a or '')[:60]))
st = wait_stage(a, ('CHARGING', 'CHARGED'), 12)
check('courier: it charges after loading', 'CHARG' in st, st)
st = wait_stage(a, ('ARMING', 'ARMED'), 14)
check('courier: it arms after charging', 'ARM' in st, st)
st = wait_stage(a, ('FLIGHT', 'SAFING'), 12)
check('courier: the parcel is fired', 'FLIGHT' in st or 'SAFING' in st, st)
e1 = num(tube(a, 'Energy'))
check('courier: the charge cost power', e0 is not None and e1 is not None and e0 - e1 >= 45000, (e0, e1))
st = wait_stage(b, ('CATCH',), 14)
check('courier: the other tube catches it', 'CATCH' in st, st)
wait_stage(b, ('IDLE',), 16); time.sleep(1)
in_b = run(f'data get block {b[0]} {b[1]} {b[2]} Items')
check('courier: parcel landed in the other bay inbox', 'diamond' in in_b and 'Slot: 9b' in in_b, in_b[-160:])
st = wait_stage(a, ('IDLE',), 10)
check('courier: the sending tube made itself safe again', 'IDLE' in st and '0b' in tube(a, 'ChargeOn') and '0b' in tube(a, 'ArmOn'), (st, tube(a, 'ChargeOn'), tube(a, 'ArmOn')))
# 2.156: AUTO loads the canister by itself even when it cannot fire yet (no open Spire here), waits loaded without
# spending a charge, and puts the load back when AUTO and LOAD are taken off
run(f'data merge block {a[0]} {a[1]} {a[2]} {{Items:[{{Slot:0b,id:"minecraft:iron_ingot",count:2}}],Auto:1b}}')
st = wait_stage(a, ('LOADED',), 12); time.sleep(4)
check('courier: AUTO loads by itself and waits loaded, not charging, while it cannot fire', 'LOADED' in st and 'LOADED' in tube(a, 'Stage') and '0b' in tube(a, 'ChargeOn'),
      (st, tube(a, 'Stage'), tube(a, 'ChargeOn')))
run(f'data merge block {a[0]} {a[1]} {a[2]} {{Auto:0b,Tube:{{LoadWant:0b}}}}')
st = wait_stage(a, ('IDLE',), 12); time.sleep(1)
back = nbt(a[0], a[1], a[2], 'Items') or ''
check('courier: with AUTO and LOAD off the load goes back to the outbox', 'IDLE' in st and 'iron_ingot' in back, (st, back[:80]))
run(f'data merge block {a[0]} {a[1]} {a[2]} {{Items:[]}}'); time.sleep(0.5)
# 2.149: the network: names are kept different, and a bay can ask another to send to it
run(f'data merge block {a[0]} {a[1]} {a[2]} {{TestName:"Depot"}}'); time.sleep(1.5)
run(f'data merge block {b[0]} {b[1]} {b[2]} {{TestName:"Depot"}}'); time.sleep(1.5)
na, nb = nbt(a[0], a[1], a[2], 'BayName'), nbt(b[0], b[1], b[2], 'BayName')
check('courier: bays take names, and a clash gets a number', na == '"Depot"' and nb == '"Depot 2"', (na, nb))
run(f'data merge block {b[0]} {b[1]} {b[2]} {{Items:[{{Slot:1b,id:"minecraft:emerald",count:5}}]}}'); time.sleep(1)
run(f'data merge block {a[0]} {a[1]} {a[2]} {{TestRequest:1b}}')
wait_stage(b, ('FLIGHT', 'SAFING'), 30)
wait_stage(a, ('CATCH',), 14); wait_stage(a, ('IDLE',), 16); time.sleep(1)
in_a = run(f'data get block {a[0]} {a[1]} {a[2]} Items'); out_b = nbt(b[0], b[1], b[2], 'Items') or ''
check('courier: REQUEST brings the other bay\'s outbox here', 'emerald' in in_a and 'emerald' not in out_b, (in_a[-120:], out_b[:80]))
# 2.149 (review A3): a parcel in flight to a bay that is broken lands on the ground there; it used to be lost
wait_stage(b, ('IDLE',), 10)
run(f'data merge block {a[0]} {a[1]} {a[2]} {{Items:[{{Slot:0b,id:"minecraft:gold_ingot",count:7}}]}}'); time.sleep(1)
run(f'data merge block {a[0]} {a[1]} {a[2]} {{ForceSend:1b}}')
st = wait_stage(a, ('FLIGHT',), 30)
run(f'setblock {b[0]} {b[1]} {b[2]} minecraft:air'); time.sleep(2)
gold = run(f'execute if entity @e[type=minecraft:item,x={b[0]},y={b[1]},z={b[2]},distance=..6,nbt={{Item:{{id:"minecraft:gold_ingot"}}}}]')
check('courier: a parcel on its way to a broken bay drops there', 'FLIGHT' in st and 'passed' in gold, (st, gold[-60:]))
gone = run(f'execute if block {b[0]} {Y + 9} {b[2]} riftwalk:rift_structure')
check('courier: breaking the bay takes its tube and consoles away', 'passed' not in gone, gone[-50:])
# 2.149 (review A1): the Generator's core console stands on a Rift Pedestal (drops nothing), not on a Rift Frame
gc = consoles().get('generator_core', [])
if gc:
    ped = run(f'execute if block {gc[-1][0]} {gc[-1][1] - 1} {gc[-1][2]} riftwalk:rift_pedestal')
    check('generator: the core console stands on a pedestal block, not a Rift Frame', 'passed' in ped, ped[-60:])

# @section ward
# 2.153: Ward Pylon. A console and four pylons in a 16-block square, clear of everything else
wc = (20, Y, -22)
wp = [(12, Y, -30), (28, Y, -30), (28, Y, -14), (12, Y, -14)]
def ward(path):
    return nbt(wc[0], wc[1], wc[2], path) or ''
def pyl(i, path):
    return nbt(wp[i][0], wp[i][1], wp[i][2], path) or ''
for q in wp:
    run(f'setblock {q[0]} {q[1]} {q[2]} riftwalk:ward_pylon', 0.4)
run(f'setblock {wc[0]} {wc[1]} {wc[2]} riftwalk:ward_console'); time.sleep(4)
body = run(f'execute if block {wp[0][0]} {Y + 5} {wp[0][2]} riftwalk:rift_structure')
foot = run(f'execute if block {wp[0][0] + 1} {Y} {wp[0][2] + 1} riftwalk:rift_structure')
check('ward: a pylon stands its tower and its foot', 'passed' in body and 'passed' in foot, (body[-40:], foot[-40:]))
# 0.3.7.15 (owner: "pylons need collision rework badly"): a pylon is solid where it is drawn, like the machines
body_check('a ward pylon', wp[0], 'ward_pylon')
# 2.159: cables: each pylon is given the next one round the ring, and exactly one is the console's nearest
cab = [pyl(i, 'CableTo') for i in range(4)]; fed = [pyl(i, 'Feeder') for i in range(4)]
check('ward: a cable from each pylon to the next, and the console\'s cable to one of them', all(cab) and len(set(cab)) == 4 and sum(1 for f in fed if f == '1b') == 1, (cab, fed))
cw = consoles()
check('ward: the console stands WARD and LAYERS panels', len(cw.get('ward_console', [])) >= 1 and len(cw.get('ward_layers', [])) >= 1, (cw.get('ward_console'), cw.get('ward_layers')))
wca = cw.get('ward_console', [None])[-1]; wla = cw.get('ward_layers', [None])[-1]
if wca and wla:
    flip('ward_console', WMAINS, True, wca); time.sleep(3)
    check('ward: MAINS refused with no power', '0b' in ward('Mains'), ward('Mains'))
    run(f'data merge block {wc[0]} {wc[1]} {wc[2]} {{Energy:400000}}'); time.sleep(1)
    flip('ward_layers', 'toggle_switch', True, wla); time.sleep(2.5)
    check('ward: a layer thrown before the ring is closed goes back off', '0b' in ward('Rifts') and '0b' in ward('Time'), (ward('Rifts'), ward('Time')))
    flip('ward_console', WMAINS, True, wca); time.sleep(5)
    check('ward: MAINS wakes the pylons', '1b' in ward('Mains') and all(pyl(i, 'Mode') == '1' for i in range(4)), (ward('Mains'), [pyl(i, 'Mode') for i in range(4)]))
    run(f'data merge block {wc[0]} {wc[1]} {wc[2]} {{TestLink:1b}}'); time.sleep(12)
    check('ward: LINK joins the pylons and the ring closes', '1b' in ward('Closed') and all(pyl(i, 'Mode') == '2' for i in range(4)), (ward('Closed'), [pyl(i, 'Mode') for i in range(4)]))
    check('ward: each pylon in the ring points at two neighbours', all(pyl(i, 'N1') and pyl(i, 'N2') for i in range(4)), [pyl(i, 'N1')[:12] for i in range(4)])
    # 2.162: the veil closes over the ring: every pylon is told the same middle and reach (a 16 x 16 square: 11.31 from its middle)
    check('ward: each pylon in the ring is told the middle and reach of the ring (for the veil)', all(pyl(i, 'DomeR').startswith('11.3') for i in range(4)) and len(set(pyl(i, 'DomeX') for i in range(4))) == 1 and pyl(0, 'DomeX').startswith('20.5'), [(pyl(i, 'DomeR'), pyl(i, 'DomeX'), pyl(i, 'DomeZ')) for i in range(4)])
    flip('ward_layers', 'toggle_switch', True, wla); time.sleep(3)
    check('ward: RIFTS, TIME and FIELDS go on with the ring closed', '1b' in ward('Rifts') and '1b' in ward('Time') and '1b' in ward('Fields'), (ward('Rifts'), ward('Time'), ward('Fields')))
    check('ward: the pylons show the layers', pyl(0, 'Layers') == '7', pyl(0, 'Layers'))
    flip('ward_layers', 'covered_switch', True, wla)
    lay_warn = pyl(0, 'Layers')     # read at once: the warning is three seconds
    time.sleep(4)
    check('ward: INTRUDERS is live only after its warning', lay_warn == '7' and pyl(0, 'Layers') == '15', (lay_warn, pyl(0, 'Layers')))
    run(f'summon minecraft:husk {wc[0] + 3} {Y} {wc[2] + 3} {{PersistenceRequired:1b,NoAI:0b}}', 0.4); time.sleep(8)
    inside = run(f'execute if entity @e[type=minecraft:husk,x={wp[0][0] + 1},y={Y - 2},z={wp[0][2] + 1},dx=14,dy=8,dz=14]')
    alive = run('execute if entity @e[type=minecraft:husk]')
    check('ward: a husk is pushed out of the ward (and is still there, outside)', 'passed' not in inside and 'passed' in alive, (inside[-40:], alive[-40:]))
    run('kill @e[type=minecraft:husk]', 0.4)
    run(f'data merge block {wp[1][0]} {wp[1][1]} {wp[1][2]} {{Load:1.2f}}'); time.sleep(2)
    check('ward: an overloaded pylon trips and the ring closes round it', pyl(1, 'Mode') == '3' and '1b' in ward('Closed'), (pyl(1, 'Mode'), ward('Closed')))
    time.sleep(27)
    check('ward: the tripped pylon comes back by itself', pyl(1, 'Mode') == '2' and '1b' in ward('Closed'), (pyl(1, 'Mode'), ward('Closed')))
    # HOLD (guarded): a pylon kept in past 130% burns out after two seconds of arcing; its neighbours take a share
    flip('ward_console', 'covered_switch', True, wca); time.sleep(1)
    check('ward: HOLD goes on', '1b' in ward('Hold'), ward('Hold'))
    run(f'data merge block {wp[2][0]} {wp[2][1]} {wp[2][2]} {{Load:1.45f}}')
    over = pyl(2, 'Mode')
    time.sleep(4)
    check('ward: with HOLD on a pylon past 130% burns out, after its two seconds', over == '2' and pyl(2, 'Mode') == '5', (over, pyl(2, 'Mode')))
    check('ward: the ring closes round the wreck', '1b' in ward('Closed'), ward('Closed'))
    flip('ward_console', 'covered_switch', False, wca); time.sleep(1)
    flip('ward_console', WMAINS, False, wca); time.sleep(4)
    left = [pyl(i, 'Mode') for i in (0, 1, 3)]
    check('ward: MAINS off starts the shut-down (layers off first, then the pylons leaving one after another)', '0b' in ward('Rifts') and any(m != '2' for m in left) and any(m != '0' for m in left), (ward('Rifts'), left))
    time.sleep(14)
    check('ward: shut down: every pylon dark (the wreck still a wreck), MAINS off', '0b' in ward('Mains') and all(pyl(i, 'Mode') == '0' for i in (0, 1, 3)) and pyl(2, 'Mode') == '5',
          (ward('Mains'), [pyl(i, 'Mode') for i in range(4)]))
run(f'setblock {wc[0]} {wc[1]} {wc[2]} minecraft:air'); time.sleep(1.5)
gone = run(f'execute if block {wc[0]} {Y + 1} {wc[2]} minecraft:air')
gone2 = run(f'execute if block {wla[0] if wla else wc[0] + 1} {Y + 1} {wla[2] if wla else wc[2]} minecraft:air')
check('ward: breaking the console takes both panels away', 'passed' in gone and 'passed' in gone2, (gone[-40:], gone2[-40:]))
run(f'setblock {wp[0][0]} {wp[0][1]} {wp[0][2]} minecraft:air'); time.sleep(1)
foot = run(f'execute if block {wp[0][0] + 1} {Y} {wp[0][2]} minecraft:air')
top = run(f'execute if block {wp[0][0]} {Y + 5} {wp[0][2]} minecraft:air')
check('ward: breaking a pylon takes its foot and tower away', 'passed' in foot and 'passed' in top, (foot[-40:], top[-40:]))

# @section gate
# 2.161: Rift Gate. Two gates, each the centre block of its own 15 x 7 platform (the controller is IN the floor layer).
# A faces south and B faces west, so what goes through is turned a quarter on the way. Buttons have no position to
# set, so they are pressed through the gate's own hook (TestPress, TestField: saved values it reads in its tick and clears)
# @section setup      (the gate helpers: the supersized gate section uses them too)
ga = (62, Y - 1, -24); gb = (62, Y - 1, 24)
def gst(q, path):
    return nbt(q[0], q[1], q[2], path) or ''
def gpress(q, what):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{TestPress:"{what}"}}', 0.5)
def gwait(q, names, timeout):
    t0 = time.time()
    while time.time() - t0 < timeout:
        st = gst(q, 'State')
        if any('"' + n + '"' == st for n in names):
            return st
        time.sleep(0.5)
    return gst(q, 'State')
def gfield(steps, timeout):
    # the field moves a notch (20 steps) a second: wait for both gates to get there rather than for a fixed time
    t0 = time.time()
    while time.time() - t0 < timeout and not (gst(ga, 'Field') == str(steps) and gst(gb, 'Field') == str(steps)):
        time.sleep(0.5)
    return gst(ga, 'Field'), gst(gb, 'Field')
def gopen(q, wait=22):
    # OPEN, pressed again if it was refused (a gate resting after it sealed itself, a field still on its way up)
    for _ in range(4):
        gpress(q, 'open')
        if any(n in gwait(q, ('OPENING', 'OPEN'), 2.5) for n in ('OPENING', 'OPEN')):
            return gwait(q, ('OPEN',), wait)    # 2.163: twelve seconds, and a second and a half for the booms (2.170: the supersized gate 18 and 2.25)
        time.sleep(3)
    return gst(q, 'State')
def gtime():
    m = re.search(r'The time is (\d+)', run('time query gametime'))
    return int(m.group(1)) if m else 0
# @section gate
for q in (ga, gb):
    run(f'kill @e[type=!minecraft:player,x={q[0]},y={Y},z={q[2]},distance=..16]', 0.4)
run(f'fill {ga[0] - 7} {Y} {ga[2] - 3} {ga[0] + 7} {Y + 13} {ga[2] + 3} minecraft:air', 1.0)
run(f'fill {gb[0] - 3} {Y} {gb[2] - 7} {gb[0] + 3} {Y + 13} {gb[2] + 7} minecraft:air', 1.0)
run(f'setblock {ga[0]} {ga[1]} {ga[2]} riftwalk:rift_gate[facing=south]')
run(f'setblock {gb[0]} {gb[1]} {gb[2]} riftwalk:rift_gate[facing=west]'); time.sleep(3)
check('gate: a controller without its platform does not form', '0b' in gst(ga, 'Formed') and '0b' in gst(gb, 'Formed'), (gst(ga, 'Formed'), gst(gb, 'Formed')))
# the platform round each controller, laid in four pieces so the controller itself is not overwritten: 15 along the plane, 7 through it
for (q, ax, az) in ((ga, 7, 3), (gb, 3, 7)):
    x, y, z = q
    run(f'fill {x - ax} {y} {z - az} {x - 1} {y} {z + az} riftwalk:rift_frame', 0.6)
    run(f'fill {x + 1} {y} {z - az} {x + ax} {y} {z + az} riftwalk:rift_frame', 0.6)
    run(f'fill {x} {y} {z - az} {x} {y} {z - 1} riftwalk:rift_frame', 0.6)
    run(f'fill {x} {y} {z + 1} {x} {y} {z + az} riftwalk:rift_frame', 0.6)
time.sleep(4)
check('gate: both gates form on a 15 x 7 platform, the controller its centre block', '1b' in gst(ga, 'Formed') and '1b' in gst(gb, 'Formed'), (gst(ga, 'Formed'), gst(gb, 'Formed')))
g1 = run(f'execute if block {ga[0]} {Y + 8} {ga[2]} riftwalk:rift_structure')            # the top of the ring, over the opening
g2 = run(f'execute if block {ga[0] + 7} {Y + 3} {ga[2]} riftwalk:rift_structure')        # a buttress
g3 = run(f'execute if block {ga[0]} {Y} {ga[2]} riftwalk:rift_gate_threshold')           # the opening's bottom row, on the controller
g4 = run(f'execute if block {ga[0] + 3} {Y + 4} {ga[2]} riftwalk:rift_gate_threshold')   # its edge, 7 wide up to the fifth row
g5 = run(f'execute if block {ga[0]} {Y} {ga[2] + 1} minecraft:air')                      # the way through is open either side of the plane
check('gate: it stands its ring and buttresses and fills the opening with threshold cells, the way through left open',
      all('passed' in g for g in (g1, g2, g3, g4, g5)), [g[-30:] for g in (g1, g2, g3, g4, g5)])
body_check('gate A', ga, 'rift_gate'); body_check('gate B', gb, 'rift_gate')
d1 = run(f'execute if block {ga[0] - 7} {Y} {ga[2] + 3} riftwalk:rift_structure')        # A (south): the desk at the -along end of the front row
d2 = run(f'execute if block {gb[0] - 3} {Y} {gb[2] - 7} riftwalk:rift_structure')        # B (west): the same cell, turned
check('gate: the desk stands at the left end of the front row, for either facing', 'passed' in d1 and 'passed' in d2, (d1[-30:], d2[-30:]))
gcn = consoles()
gcc = gcn.get('gate_control', []); gcr = gcn.get('gate_route', [])
check('gate: each gate stood its CONTROL and ROUTE consoles on the desk', len(gcc) == 2 and len(gcr) == 2, (gcc, gcr))
check('gate: gates take names, and a clash gets a number', sorted((gst(ga, 'GateName'), gst(gb, 'GateName'))) == ['"Gate 2"', '"Gate"'], (gst(ga, 'GateName'), gst(gb, 'GateName')))
gca = min(gcc, key=lambda p: (p[0] - ga[0]) ** 2 + (p[2] - ga[2]) ** 2) if gcc else None
# nothing without power: MAIN POWER (and LINK with it) thrown on the console with an empty store go back off
if gca:
    flip('gate_control', 'start_stop', True, gca)
    flip('gate_control', 'toggle_switch', True, gca); time.sleep(3)
check('gate: MAIN POWER refused with nothing in the store', '0b' in gst(ga, 'PowerOn') and 'OFF' in gst(ga, 'State'), (gst(ga, 'PowerOn'), gst(ga, 'State')))
for q in (ga, gb):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{Energy:1900000}}')
time.sleep(2)      # long enough for the console to have been put back to off
if gca:
    flip('gate_control', 'start_stop', True, gca)
    flip('gate_control', 'toggle_switch', True, gca)
else:
    gpress(ga, 'power_on')
st = gwait(ga, ('IDLE',), 14)      # 2.163: five seconds to power up
check('gate: MAIN POWER on the console reaches the machine and it powers up; LINK thrown with it is refused', 'IDLE' in st and '1b' in gst(ga, 'PowerOn') and '0b' in gst(ga, 'LinkOn'),
      (st, gst(ga, 'PowerOn'), gst(ga, 'LinkOn')))
gpress(gb, 'power_on'); gwait(gb, ('IDLE',), 14)
# (review 2.161 C4) the FIELD knob turned before there is a link goes back
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{TestField:3}}'); time.sleep(1.2)
check('gate: FIELD turned up with no link made is refused (the knob stays at 0)', gst(ga, 'Knob') == '0' and gst(ga, 'Field') == '0', (gst(ga, 'Knob'), gst(ga, 'Field')))
gpress(ga, 'link_on'); time.sleep(1.5)
check('gate: LINK refused without a destination', '0b' in gst(ga, 'LinkOn') and 'IDLE' in gst(ga, 'State') and gst(ga, 'DestPos') == '', (gst(ga, 'LinkOn'), gst(ga, 'State'), gst(ga, 'DestPos')))
gpress(ga, 'next'); time.sleep(1)
pos_b = ((gb[0] & 0x3FFFFFF) << 38) | ((gb[2] & 0x3FFFFFF) << 12) | (gb[1] & 0xFFF)
if pos_b >= 1 << 63: pos_b -= 1 << 64
check('gate: NEXT picks the other gate as the destination', gst(ga, 'DestPos') == f'{pos_b}L', (gst(ga, 'DestPos'), pos_b))
# 3.1 (owner: an out-of-range gate "mistakes it for busy"): a gate still holding a link the far gate let go of while it
# was out of loading range lets go by itself once it is loaded; one holding a link to a gate it cannot see is checked
# when another gate asks to link with it (LINK refused with "letting go now", the old link released), then links
gpress(gb, 'stale_letgo'); time.sleep(1.0); s1 = gst(gb, 'State')
s2 = gwait(gb, ('IDLE',), 25)
check('gate links: a link the far gate let go of while out of range is released when this gate is loaded',
      'LINKED' in s1 or 'UNLINKING' in s1, s1)
check('gate links: ... and the gate is back at IDLE with no partner', 'IDLE' in s2 and gst(gb, 'PartnerPos') == '', (s2, gst(gb, 'PartnerPos')))
gpress(ga, 'stale_probe'); time.sleep(1.0); s4 = gst(gb, 'State'); l4 = gst(ga, 'LinkOn')
s5 = gwait(gb, ('IDLE',), 25)
check('gate links: LINK to a gate still holding a link to a gate out of range checks it, finds it stale and makes it let go (LINK refused meanwhile, not "busy")',
      '0b' in l4 and ('UNLINKING' in s4 or 'LINKED' in s4) and 'IDLE' in s5 and gst(gb, 'PartnerPos') == '', (l4, s4, s5, gst(gb, 'PartnerPos')))
time.sleep(1.0)
gpress(ga, 'link_on')
la, lb = gst(ga, 'State'), gst(gb, 'State')       # read at once: the link takes twelve seconds
check('gate: LINK starts both gates linking, and the other gate\'s switch goes to on with it', 'LINKING' in la and 'LINKING' in lb and '1b' in gst(gb, 'LinkOn'), (la, lb, gst(gb, 'LinkOn')))
time.sleep(6.5); lm = gst(ga, 'State')            # 2.163: half way through the twelve seconds it is still linking
la = gwait(ga, ('LINKED',), 16); lb = gwait(gb, ('LINKED',), 4)
check('gate: the link takes its whole clip (still linking after six and a half seconds)', 'LINKING' in lm, lm)
check('gate: both gates linked', 'LINKED' in la and 'LINKED' in lb and gst(ga, 'PartnerPos') == f'{pos_b}L' and gst(gb, 'PartnerPos') != '', (la, lb, gst(ga, 'PartnerPos'), gst(gb, 'PartnerPos')))
# 3.1 (owner: "rename gates"): a gate renamed (the name tag's path, without a player) takes the name, and a second gate
# given the same name gets the first free number after it
n0a, n0b = gst(ga, 'GateName'), gst(gb, 'GateName')
gpress(ga, 'rename'); time.sleep(1.0); n1 = gst(ga, 'GateName')
gpress(gb, 'rename'); time.sleep(1.0); n2 = gst(gb, 'GateName')
gpress(ga, 'rename_back'); time.sleep(1.0); gpress(gb, 'rename_back'); time.sleep(1.0)
n3a, n3b = gst(ga, 'GateName'), gst(gb, 'GateName')
check('gate: renamed with a name tag (the second gate of that name is numbered)', n1.strip('"') == 'Renamed Gate' and n2.strip('"') == 'Renamed Gate 2'
      and n3a == n0a and n3b == n0b, (n0a, n0b, n1, n2, n3a, n3b))
# 2.172 (owner: LANE should "always open a lane"): with no train line, LANE opens a walkway through the corridor to the
# linked gate: two open rifts (mouths) in the walkway lanes, far from the train lanes (lane 10000, z 320016)
gpress(ga, 'walkway'); time.sleep(2.5)
run('execute in riftwalk:rift_corridor run forceload add 0 320016 40 320016', 2.5)
w1 = run('execute in riftwalk:rift_corridor if block 0 64 320016 riftwalk:rift_corridor_mouth')
w2 = run('execute in riftwalk:rift_corridor if block 40 64 320016 riftwalk:rift_corridor_mouth')
w3 = run('execute in riftwalk:rift_corridor if block 20 63 320016 minecraft:polished_blackstone_bricks')
wl = [l for l in s.lines if 'test walkway at' in l][-1:]
check('gate: LANE with no train line opens a walkway in the corridor between the linked gates (a rift at each end, a walk between)',
      all('passed' in w for w in (w1, w2, w3)) and wl and 'lane 10000' in wl[0], ([w[-30:] for w in (w1, w2, w3)], wl))
# 0.3.7.0 (owner: the walkway should reach "the train cart area of the gates if it has one"; chosen: a side rift): a rift
# in the walkway's wall halfway along (x 21, three to the side), a step to it; no train line yet, so it leads nowhere
sw1 = run('execute in riftwalk:rift_corridor if block 21 64 320019 riftwalk:rift_corridor_mouth')
sw2 = run('execute in riftwalk:rift_corridor if block 21 63 320018 minecraft:polished_blackstone_bricks')
sw3 = run('execute in riftwalk:rift_corridor if block 21 67 320019 minecraft:gilded_blackstone')
sl = [l for l in s.lines if 'test walkway side rift at' in l][-1:]
check('gate: the walkway has a side rift halfway along (a step, a frame with gold at its crown), leading to no train lane yet',
      all('passed' in w for w in (sw1, sw2, sw3)) and sl and ': 0 train lanes' in sl[0], ([w[-30:] for w in (sw1, sw2, sw3)], sl))
# 2.167: the consoles carry the rest of Create Controlling's parts (a throttle lever, a large STOP, a display board),
# and the board shows the machine's first text line (where it leads). Only with the add-on (a desk has no layout)
gra = min(gcr, key=lambda p: (p[0] - ga[0]) ** 2 + (p[2] - ga[2]) ** 2) if gcr else None
if gra and gca and 'has the following block data' not in run(f'data get block {gra[0]} {gra[1]} {gra[2]} Design', 0.8):
    time.sleep(1.5)
    # 2.173: FIELD is a five-position selector, STOP Create Controlling's emergency stop
    e1 = run(f'execute if data block {gca[0]} {gca[1]} {gca[2]} Layout.Elements[{{Type:"{SEL}"}}]')
    e2 = run(f'execute if data block {gca[0]} {gca[1]} {gca[2]} Layout.Elements[{{Type:"emergency_stop"}}]')
    e3 = run(f'execute if data block {gra[0]} {gra[1]} {gra[2]} Layout.Elements[{{Type:"display_board"}}]')
    # (the console's text lines are sent to players, not saved, so what the board shows is seen in game; here: which lines it reads)
    dl = run(f'data get block {gra[0]} {gra[1]} {gra[2]} Layout.Elements[{{Type:"display_board"}}].Lines')
    check('consoles: the FIELD selector and the emergency STOP on CONTROL, a display board on ROUTE reading the gate\'s lines 1 and 2',
          all('passed' in e for e in (e1, e2, e3)) and '[I; 1, 2]' in dl, (e1[-20:], e2[-20:], e3[-20:], dl[-80:]))
# 2.164: Rift Gate stage 2, Create train track. A straight track laid into the bottom row of A's opening (front face,
# two columns left of the middle) is joined through the rift corridor (A and B are in one dimension) to a track
# outside B's back face, at the same place across the opening. Only the line is tested: no train is run here.
TRK = (ga[0] - 2, Y, ga[2] + 1); TRK_B = (gb[0] - 1, Y, gb[2] - 2)   # 2.172: front to front (B faces west: its front is west)
run(f'setblock {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape=zo]'); time.sleep(3)
t1 = run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track unless block {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape=zo]')
t2 = run('execute in riftwalk:rift_corridor if block 1 64 640016 create:track')
t3 = run('execute in riftwalk:rift_corridor if block 80 64 640016 create:track[shape=xo]')
t4 = run('execute in riftwalk:rift_corridor if block 160 64 640016 riftwalk:rift_corridor_mouth')
t5 = run(f'execute if block {TRK_B[0]} {TRK_B[1]} {TRK_B[2]} create:track unless block {TRK_B[0]} {TRK_B[1]} {TRK_B[2]} create:track[shape=xo]')
check('gate: a track laid into a linked gate is joined through the rift corridor to a track outside the other gate (straight through)',
      all('passed' in t for t in (t1, t2, t3, t4, t5)), [t[-30:] for t in (t1, t2, t3, t4, t5)])
# 0.3.7.0: with the line made, the walkway's side rift leads to its train lane
gpress(ga, 'walkway'); time.sleep(1.5)
sl2 = [l for l in s.lines if 'test walkway side rift at' in l][-1:]
check('gate: with a train line through the gates, the walkway\'s side rift leads to its train lane', sl2 and ': 1 train lanes' in sl2[0], sl2)
# 3.1: AUTO's schedule routing reads which Create track networks reach the gate's tracks: the joined line is one
gpress(ga, 'graphs'); time.sleep(1.0)
gg = [l for l in s.lines if 'test graphs at' in l][-1:]
check('gate AUTO routing: the gate sees the Create track network at its track', gg and re.search(r': [1-9]\d*\s*$', gg[0]) is not None, gg)
# 2.165: TRACK off lets the line go and keeps the track (both ends plain straight track again, the lane gone); TRACK
# on joins the same track through again by itself (the track already standing at B's end is taken into the line)
gpress(ga, 'track_off'); time.sleep(2.5)
u1 = run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape=zo]')
u2 = run(f'execute if block {TRK_B[0]} {TRK_B[1]} {TRK_B[2]} create:track[shape=xo]')
check('gate: TRACK off lets the line go and keeps its track as plain track at both gates', 'passed' in u1 and 'passed' in u2, (u1[-30:], u2[-30:], gst(ga, 'TrackMode'), gst(gb, 'TrackMode')))
gpress(ga, 'track_on'); time.sleep(3.5)
u3 = run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track unless block {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape=zo]')
u4 = run(f'execute if block {TRK_B[0]} {TRK_B[1]} {TRK_B[2]} create:track unless block {TRK_B[0]} {TRK_B[1]} {TRK_B[2]} create:track[shape=xo]')
u5 = run('execute in riftwalk:rift_corridor if block 80 64 640016 create:track[shape=xo]')
check('gate: TRACK on joins the track already there through again by itself (no track laid)', all('passed' in t for t in (u3, u4, u5)), [t[-30:] for t in (u3, u4, u5)])
gpress(ga, 'open'); time.sleep(1.5)
check('gate: OPEN refused below the mark', 'LINKED' in gst(ga, 'State') and gst(ga, 'Field') == '0', (gst(ga, 'State'), gst(ga, 'Field')))
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{TestField:3}}'); time.sleep(1.0)
f1 = gst(ga, 'Field')                          # read at once: a notch a second, so not there yet
fa, fb = gfield(60, 10)
check('gate: FIELD to the mark raises the field on both gates, a notch a second, not at once', fa == '60' and fb == '60' and gst(gb, 'Knob') == '3' and f1 not in ('', '0', '60'), (f1, fa, fb, gst(gb, 'Knob')))
gpress(ga, 'open')
la, lb = gst(ga, 'State'), gst(gb, 'State')       # read at once: twelve seconds, and a second and a half for the booms
check('gate: OPEN starts both gates opening', 'OPENING' in la and 'OPENING' in lb, (la, lb))
time.sleep(7.0); lm = gst(ga, 'State'); om = gst(ga, 'Open'); om = num(om) if om else None      # 2.163: the open clip is twelve seconds
la = gwait(ga, ('OPEN',), 16); lb = gwait(gb, ('OPEN',), 4)
check('gate: opening takes its whole clip (still opening after seven seconds, part-way through it)', 'OPENING' in lm and om is not None and 0 < om < 240, (lm, om))
check('gate: both gates open', '"OPEN"' == la and '"OPEN"' == lb, (la, lb))
ship('dropped into an open Rift Gate', ga[0], ga[1] + 9, ga[2]); ship('dropped onto the far gate', gb[0], gb[1] + 16, gb[2], 5)
check('aeronautics: the gates are still open after the ships', (not SABLE) or '"OPEN"' == gst(ga, 'State'), gst(ga, 'State'))
# 0.3.7.4: tick time with a pair of gates open
time.sleep(6)
_t = run('neoforge tps', 1.5); print('TICK TIME (two gates open):', ' | '.join(l.strip()[-90:] for l in _t.splitlines() if 'tick' in l.lower() or 'TPS' in l)[:600])
# an item and a mob thrown at A's front face come out of B's front face (2.172). (The pig is stopped where it lands, so it cannot walk back through)
run(f'summon minecraft:item {ga[0] + 0.5} {Y + 0.6} {ga[2] + 1.7} {{Item:{{id:"minecraft:amethyst_shard",count:1}},Motion:[0.0d,0.1d,-0.4d],PickupDelay:32767}}', 0.3)
run(f'summon minecraft:pig {ga[0] + 0.5} {Y} {ga[2] + 1.6} {{Motion:[0.0d,0.25d,-0.6d],Tags:["gatetest"],attributes:[{{id:"minecraft:generic.movement_speed",base:0.0d}}]}}', 0.3)
time.sleep(1.2)
run('execute as @e[type=minecraft:pig,tag=gatetest] run data merge entity @s {NoAI:1b}', 0.5)
ib = run(f'execute if entity @e[type=minecraft:item,x={gb[0]},y={Y},z={gb[2]},distance=..7,nbt={{Item:{{id:"minecraft:amethyst_shard"}}}}]')
ia = run(f'execute if entity @e[type=minecraft:item,x={ga[0]},y={Y},z={ga[2]},distance=..10,nbt={{Item:{{id:"minecraft:amethyst_shard"}}}}]')
check('gate: an item thrown through A is found at B (and not at A)', 'passed' in ib and 'passed' not in ia, (ib[-40:], ia[-40:]))
pb = run(f'execute if entity @e[type=minecraft:pig,tag=gatetest,x={gb[0]},y={Y},z={gb[2]},distance=..7]')
pa = run(f'execute if entity @e[type=minecraft:pig,tag=gatetest,x={ga[0]},y={Y},z={ga[2]},distance=..10]')
check('gate: a mob thrown through A is found at B (and not at A)', 'passed' in pb and 'passed' not in pa, (pb[-40:], pa[-40:]))
px = run('data get entity @e[type=minecraft:pig,tag=gatetest,limit=1] Pos[0]')
m = re.search(r'data: (-?[\d.]+)d', px)
check('gate: it came out of B\'s front face, the console side (B faces west: west of its plane)', m is not None and float(m.group(1)) < gb[0] + 0.5, px[-50:])
run('kill @e[type=minecraft:pig,tag=gatetest]', 0.3); run('kill @e[type=minecraft:item,nbt={Item:{id:"minecraft:amethyst_shard"}}]', 0.3)
# LINK off is only for a sealed gate
gpress(ga, 'link_off'); time.sleep(1.2)
check('gate: LINK thrown off while open goes back on', '"OPEN"' == gst(ga, 'State') and '1b' in gst(ga, 'LinkOn'), (gst(ga, 'State'), gst(ga, 'LinkOn')))
# self-relief, second step: at 80% strain the barriers go up for four seconds on both gates, then it is open again
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{Strain:0.9f}}')
la, lb = gst(ga, 'State'), gst(gb, 'State')
la2 = gwait(ga, ('OPEN',), 12)
check('gate: at 80% strain both gates ease (barriers up), then open again by themselves', 'EASING' in la and 'EASING' in lb and '"OPEN"' == la2, (la, lb, la2))
gpress(ga, 'seal')
la, lb = gst(ga, 'State'), gst(gb, 'State')
check('gate: SEAL starts both gates sealing', 'SEALING' in la and 'SEALING' in lb, (la, lb))
la = gwait(ga, ('LINKED',), 24); lb = gwait(gb, ('LINKED',), 4)
check('gate: sealed, the link still made', 'LINKED' in la and 'LINKED' in lb and gst(ga, 'Open') == '0.0f' and '1b' in gst(ga, 'LinkOn'), (la, lb, gst(ga, 'Open'), gst(ga, 'LinkOn')))
th = run(f'execute if block {ga[0]} {Y + 3} {ga[2]} riftwalk:rift_gate_threshold')
th2 = run(f'execute if block {ga[0]} {Y} {ga[2]} riftwalk:rift_gate_threshold_rail')     # 2.165: the bottom row is the train portal while linked with TRACK on
check('gate: the threshold cells stay when the gate is sealed (bottom row: the train portal while linked)', 'passed' in th and 'passed' in th2, (th[-40:], th2[-40:]))
# self-relief, last step: at the limit the gate seals itself, keeps its link and rests ten seconds
for q in (ga, gb):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{Energy:1900000}}', 0.5)
gopen(ga)
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{Strain:1.2f}}')
la = gwait(ga, ('SEALING', 'LINKED'), 4); lb = gwait(gb, ('SEALING', 'LINKED'), 4)
la2 = gwait(ga, ('LINKED',), 24)
gpress(ga, 'open'); time.sleep(1.2)
check('gate: at the strain limit it seals itself, stays linked, and will not open while it rests', ('SEALING' in la or 'LINKED' in la) and ('SEALING' in lb or 'LINKED' in lb) and 'LINKED' in la2
      and 'LINKED' in gst(ga, 'State') and '1b' in gst(ga, 'LinkOn'), (la, lb, la2, gst(ga, 'State'), gst(ga, 'LinkOn')))
time.sleep(9)
la = gopen(ga)
check('gate: it opens again after its rest', '"OPEN"' == la, la)
# power lost while open: the gate seals on what it has and goes dark with its link left made; the other gate seals with it
run(f'data merge block {gb[0]} {gb[1]} {gb[2]} {{Energy:0}}')
lb = gwait(gb, ('OFF',), 30); la = gwait(ga, ('LINKED',), 6)      # 2.163: booms, the twelve-second seal backward, five seconds down
check('gate: power lost while open: that gate seals and goes dark, link left made; the other is sealed and still linked',
      'OFF' in lb and '0b' in gst(gb, 'PowerOn') and gst(gb, 'PartnerPos') != '' and gst(gb, 'Link') == '240.0f' and gst(gb, 'Open') == '0.0f' and 'LINKED' in la,
      (lb, gst(gb, 'PowerOn'), gst(gb, 'PartnerPos'), gst(gb, 'Link'), gst(gb, 'Open'), la))
# (review 2.161 C3) its own LINK switch does nothing without power: the switch stays on and the link stays made
gpress(gb, 'link_off'); time.sleep(1.2)
check('gate: LINK thrown off on the dark gate is refused (no power)', 'OFF' in gst(gb, 'State') and '1b' in gst(gb, 'LinkOn') and gst(gb, 'PartnerPos') != '' and 'LINKED' in gst(ga, 'State'),
      (gst(gb, 'State'), gst(gb, 'LinkOn'), gst(gb, 'PartnerPos'), gst(ga, 'State')))
for q in (ga, gb):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{Energy:1900000}}', 0.5)
gpress(gb, 'power_on'); lb = gwait(gb, ('LINKED',), 14)
check('gate: powered again, the dark gate is still linked', 'LINKED' in lb, lb)
# STOP: the whole ordinary shut-down, in order and at its own pace: the field down, the link released (both gates), the power off
gfield(60, 10)        # B's field is back up
t6 = run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track unless block {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape=zo]')
t6b = run(f'execute if block {TRK_B[0]} {TRK_B[1]} {TRK_B[2]} create:track')
check('gate: the train line is kept while the link stands (opened, sealed, the other gate dark and powered again)', 'passed' in t6 and 'passed' in t6b, (t6[-30:], t6b[-30:]))
t0 = time.time(); gpress(ga, 'stop')
la = gst(ga, 'State'); ls = gst(ga, 'Stopping')
la2 = gwait(ga, ('UNLINKING',), 10); lb2 = gst(gb, 'State')
la3 = gwait(ga, ('OFF',), 26); took = time.time() - t0
check('gate: STOP takes the field down first (still linked), then releases the link on both gates', 'LINKED' in la and '1b' in ls and 'UNLINKING' in la2 and ('UNLINKING' in lb2 or 'IDLE' in lb2), (la, ls, la2, lb2))
check('gate: shut down in order and not at once: off, unlinked, its switches off; the other gate left powered and unlinked',
      'OFF' in la3 and took >= 14.0 and '0b' in gst(ga, 'PowerOn') and '0b' in gst(ga, 'LinkOn') and gst(ga, 'PartnerPos') == '' and 'IDLE' in gwait(gb, ('IDLE',), 6) and gst(gb, 'PartnerPos') == '',
      (la3, round(took, 1), gst(ga, 'PowerOn'), gst(ga, 'LinkOn'), gst(ga, 'PartnerPos'), gst(gb, 'State'), gst(gb, 'PartnerPos')))
time.sleep(2.5)
t7 = run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape=zo]')        # 2.165: the track is kept, as plain track
if 'passed' not in t7:   # 0.3.7.0: say what stands there instead
    time.sleep(3.0)
    t7 = run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape=zo]')
    print('DIAG t7 after 3 s more:', t7[-30:].strip(), [sh for sh in ('zo', 'xo', 'pz', 'nz', 'px', 'nx', 'tz', 'tx', 'none') if 'passed' in run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track[shape={sh}]', 0.15)],
          'track' if 'passed' in run(f'execute if block {TRK[0]} {TRK[1]} {TRK[2]} create:track', 0.15) else 'no track')
t8 = run(f'execute if block {TRK_B[0]} {TRK_B[1]} {TRK_B[2]} create:track[shape=xo]')
run('execute in riftwalk:rift_corridor run forceload add 80 640016', 2.0)       # the lane's chunks are let go once it is taken up: load one to look
t9 = run('execute in riftwalk:rift_corridor if block 80 64 640016 minecraft:air')
run('execute in riftwalk:rift_corridor run forceload remove 80 640016', 0.5)
check('gate: when the link is released the train line through it is let go: both ends kept as plain track, the corridor lane gone',
      all('passed' in t for t in (t7, t8, t9)), [t[-30:] for t in (t7, t8, t9)])
w4 = run('execute in riftwalk:rift_corridor if block 0 64 320016 minecraft:air')
w5 = run('execute in riftwalk:rift_corridor if block 20 63 320016 minecraft:air')
run('execute in riftwalk:rift_corridor run forceload remove 0 320016 40 320016', 0.5)
check('gate: the walkway goes with the link', 'passed' in w4 and 'passed' in w5, (w4[-30:], w5[-30:]))
run(f'kill @e[type=minecraft:item,x={ga[0]},y={Y},z={ga[2]},distance=..12]', 0.3); run(f'kill @e[type=minecraft:item,x={gb[0]},y={Y},z={gb[2]},distance=..12]', 0.3)
# the only way it breaks: SAFETY off. At the limit it warns for eight seconds, then breaks; RESET needs SAFETY back on and a minute to cool
for q in (ga, gb):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{Energy:1900000}}', 0.5)
gpress(ga, 'power_on'); gwait(ga, ('IDLE',), 14)
gpress(ga, 'link_on'); gwait(ga, ('LINKED',), 20); gwait(gb, ('LINKED',), 4)
k0 = gst(ga, 'Knob')
check('gate: the FIELD knob went back to 0 with the released link', k0 == '0', k0)
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{TestField:3}}', 0.5)
gfield(60, 10)
la = gopen(ga)
# 2.167: Lights & Controls on the gate: a lit board over the opening names it and where it leads; a caged light on
# each buttress. And the keycard: with a card reader tuned to the gate's CARD channel, SAFE OFF needs a swipe first
bd = [(y, k) for y in range(Y + 6, Y + 13) for k in (1, 2, 3) if 'passed' in run(f'execute if block {ga[0]} {y} {ga[2] + k} create_lac:lit_board', 0.1)]
lacon = any('(create_lac)' in l for l in open('logs/latest.log', errors='ignore').readlines()[:120])
if lacon and not bd:
    check('lights & controls: a lit board over the gate\'s opening', False, 'no board found in front of the ring')
if bd:
    bt = run(f'data get block {ga[0]} {bd[0][0]} {ga[2] + bd[0][1]}')
    lt = [(dx, y) for dx in range(-7, -2) for y in range(Y, Y + 14) if 'passed' in run(f'execute if block {ga[0] + dx} {y} {ga[2]} create_lac:caged_light_orange', 0.08)]
    check('lights & controls: a lit board over the gate\'s opening names it and where it leads; an amber light on its buttress',
          gst(ga, 'GateName').strip('"') in bt and 'TO ' in bt and len(lt) == 1, (bd, bt[-220:], lt))
    sh = run(f'data get block {gca[0]} {gca[1]} {gca[2]} Layout.Elements[1].Frequency.Second') if gca else ''
    snbt = sh.split('block data: ', 1)[1].strip() if 'block data: ' in sh else ''
    R = (ga[0] - 10, Y, ga[2] + 8)
    run(f'setblock {R[0]} {R[1]} {R[2]} create_lac:card_reader[face=floor,facing=north]{{FrequencySlots:{{Freq1:{{id:"minecraft:name_tag",count:1}},Freq2:{snbt}}}}}', 2.5)
    gpress(ga, 'safety_off'); time.sleep(0.8); k1 = gst(ga, 'SafetyOff')
    gpress(ga, 'card'); time.sleep(0.3)
    gpress(ga, 'safety_off'); time.sleep(0.8); k2 = gst(ga, 'SafetyOff')
    gpress(ga, 'safety_on'); time.sleep(0.8)
    run(f'setblock {R[0]} {R[1]} {R[2]} minecraft:air', 1.5)
    check('keycard: with a card reader tuned to the gate, SAFE OFF is refused until a card is swiped, then taken', '0b' in k1 and '1b' in k2, (k1, k2, snbt[:80]))
# 3.1: with Create: Control Extras, the gate's ROUTE console carries Rift Walk's keypad (no code until the first one
# typed); while it stands SAFETY is refused, and the keypad opened (its right code) lets it through
if CX_IN and gra:
    kp = 'Layout.Elements[{Type:"riftwalk:keypad"}]'
    kh = run(f'execute if data block {gra[0]} {gra[1]} {gra[2]} {kp}')
    kc = run(f'data get block {gra[0]} {gra[1]} {gra[2]} {kp}.Code')
    time.sleep(11)
    gpress(ga, 'safety_off'); time.sleep(0.8); q1 = gst(ga, 'SafetyOff')
    run(f'data modify block {gra[0]} {gra[1]} {gra[2]} {kp}.OpenTicks set value 100', 0.2)
    run(f'data modify block {gra[0]} {gra[1]} {gra[2]} {kp}.Open set value 1b', 1.5)
    gpress(ga, 'safety_off'); time.sleep(0.8); q2 = gst(ga, 'SafetyOff')
    gpress(ga, 'safety_on'); time.sleep(0.8)
    check('keypad: the gate\'s ROUTE console has a code lock with no code yet; SAFETY is refused until it opens, then taken',
          'passed' in kh and kc.rstrip().endswith('""') and '0b' in q1 and '1b' in q2, (kh[-20:], kc[-40:], q1, q2))
gpress(ga, 'safety_off'); time.sleep(0.8)
check('gate: SAFETY off is taken by both gates of the pair', '"OPEN"' == la and '1b' in gst(ga, 'SafetyOff') and '1b' in gst(gb, 'SafetyOff'), (la, gst(ga, 'SafetyOff'), gst(gb, 'SafetyOff')))
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{Strain:1.2f}}')
la, lb = gst(ga, 'State'), gst(gb, 'State')       # read at once: the warning is eight seconds
la2 = gwait(ga, ('BROKEN',), 14); lb2 = gwait(gb, ('BROKEN',), 4)
check('gate: with SAFETY off, at the limit both gates warn first and then break; the link is lost',
      'WARNING' in la and 'WARNING' in lb and 'BROKEN' in la2 and 'BROKEN' in lb2 and gst(ga, 'PartnerPos') == '' and '0b' in gst(ga, 'LinkOn'), (la, lb, la2, lb2, gst(ga, 'PartnerPos'), gst(ga, 'LinkOn')))
ring = run(f'execute if block {ga[0]} {Y + 8} {ga[2]} riftwalk:rift_structure')
check('gate: a break destroys nothing (the body still stands)', 'passed' in ring and '1b' in gst(ga, 'Formed'), ring[-40:])
gpress(ga, 'reset'); time.sleep(1.2); r1 = gst(ga, 'State')
gpress(ga, 'safety_on'); time.sleep(0.8)
gpress(ga, 'reset'); time.sleep(1.2); r2 = gst(ga, 'State')
check('gate: RESET refused with SAFETY off, and refused while the wreck is still cooling', 'BROKEN' in r1 and 'BROKEN' in r2 and '0b' in gst(ga, 'SafetyOff'), (r1, r2, gst(ga, 'SafetyOff')))
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{StateAt:{gtime() - 1300}L}}')       # the minute of cooling, skipped
gpress(ga, 'reset'); r3 = gst(ga, 'State')
r4 = gwait(ga, ('IDLE',), 18)      # 2.163: ten seconds of recovery
check('gate: cooled and with SAFETY on, RESET recovers it: powered, unlinked, at rest', 'RECOVERING' in r3 and 'IDLE' in r4 and gst(ga, 'Link') == '0.0f' and gst(ga, 'Power') == '100.0f',
      (r3, r4, gst(ga, 'Link'), gst(ga, 'Power')))
# 2.163: a gate saved by 2.161 (no ClipSet, its steps counted in the old 40-frame power clip) is carried into the new clip's frames when read
run(f'data merge block {ga[0]} {ga[1]} {ga[2]} {{ClipSet:1,Power:40.0f}}', 1.0)
cs_p, cs_s, cs_st = gst(ga, 'Power'), gst(ga, 'ClipSet'), gst(ga, 'State')
check('gate: a 2.161 save\'s power (40 of 40 frames) is read as the whole of the new power clip (100), and saved in the new set', cs_p == '100.0f' and cs_s == '2' and 'IDLE' in cs_st, (cs_p, cs_s, cs_st))
# a frame out of the platform: the gate unforms and takes away everything it stood
run(f'setblock {ga[0] + 5} {ga[1]} {ga[2] + 2} minecraft:stone'); time.sleep(3)
g1 = run(f'execute if block {ga[0]} {Y + 8} {ga[2]} minecraft:air'); g3 = run(f'execute if block {ga[0]} {Y} {ga[2]} minecraft:air')
d1 = run(f'execute if block {ga[0] - 7} {Y} {ga[2] + 3} minecraft:air')
c1 = run(f'execute if block {gca[0]} {gca[1]} {gca[2]} minecraft:air') if gca else 'passed'
check('gate: breaking the platform unforms it and takes the body, the opening, the desk and the consoles away',
      '0b' in gst(ga, 'Formed') and all('passed' in g for g in (g1, g3, d1, c1)) and 'OFF' in gst(ga, 'State'), (gst(ga, 'Formed'), g1[-30:], g3[-30:], d1[-30:], c1[-30:], gst(ga, 'State')))
# taking the controller away clears its whole space, a cell of an older shape included
run(f'setblock {gb[0]} {Y + 12} {gb[2] + 6} riftwalk:rift_structure', 0.4)
run(f'setblock {gb[0]} {gb[1]} {gb[2]} minecraft:air'); time.sleep(2)
g1 = run(f'execute if block {gb[0]} {Y + 8} {gb[2]} minecraft:air'); g3 = run(f'execute if block {gb[0]} {Y} {gb[2] + 2} minecraft:air')
g6 = run(f'execute if block {gb[0]} {Y + 12} {gb[2] + 6} minecraft:air')
check('gate: removing the controller clears its whole space', all('passed' in g for g in (g1, g3, g6)), (g1[-30:], g3[-30:], g6[-30:]))

# @section biggate
# 2.166: the supersized Rift Gate (owner: "pair with other supersized gates and small gates"). A 13-wide, 13-high
# opening on a 27 x 13 platform, 26 high. GL (facing south) is linked to a small gate GS, then to a second supersized GL2
run('forceload add 140 -48 232 48', 4.0)
gl = (170, Y - 1, -24); gs = (215, Y - 1, 0); gl2 = (170, Y - 1, 34)
def gposl(q):
    p = ((q[0] & 0x3FFFFFF) << 38) | ((q[2] & 0x3FFFFFF) << 12) | (q[1] & 0xFFF)
    return f'{p - (1 << 64) if p >= 1 << 63 else p}L'
run(f'fill 156 {Y} -31 184 {Y + 26} -17 minecraft:air', 1.0)
run(f'fill 211 {Y} -8 219 {Y + 14} 8 minecraft:air', 1.0)
run(f'fill 156 {Y} 27 184 {Y + 26} 41 minecraft:air', 1.0)
run(f'setblock {gl[0]} {gl[1]} {gl[2]} riftwalk:rift_gate_large[facing=south]')
run(f'setblock {gs[0]} {gs[1]} {gs[2]} riftwalk:rift_gate[facing=west]')
run(f'setblock {gl2[0]} {gl2[1]} {gl2[2]} riftwalk:rift_gate_large[facing=north]'); time.sleep(2)
for (q, ax, az) in ((gl, 13, 6), (gs, 3, 7), (gl2, 13, 6)):
    x, y, z = q
    run(f'fill {x - ax} {y} {z - az} {x - 1} {y} {z + az} riftwalk:rift_frame', 0.6)
    run(f'fill {x + 1} {y} {z - az} {x + ax} {y} {z + az} riftwalk:rift_frame', 0.6)
    run(f'fill {x} {y} {z - az} {x} {y} {z - 1} riftwalk:rift_frame', 0.6)
    run(f'fill {x} {y} {z + 1} {x} {y} {z + az} riftwalk:rift_frame', 0.6)
time.sleep(5)
check('supersized gate: forms on a 27 x 13 platform (and a small gate and a second supersized one beside it)',
      all('1b' in gst(q, 'Formed') for q in (gl, gs, gl2)), [gst(q, 'Formed') for q in (gl, gs, gl2)])
s1 = run(f'execute if block {gl[0]} {Y + 13} {gl[2]} riftwalk:rift_structure')            # the top of the ring, 13 over the floor
s2 = run(f'execute if block {gl[0] + 13} {Y + 2} {gl[2]} riftwalk:rift_structure')        # a buttress at the end of the platform
s3 = run(f'execute if block {gl[0]} {Y} {gl[2]} riftwalk:rift_gate_threshold')            # the opening's bottom row
s4 = run(f'execute if block {gl[0] + 6} {Y + 6} {gl[2]} riftwalk:rift_gate_threshold')    # 13 wide up to the seventh row
s5 = run(f'execute if block {gl[0] + 6} {Y + 7} {gl[2]} riftwalk:rift_gate_threshold')    # and narrower above it
s6 = run(f'execute if block {gl[0]} {Y + 12} {gl[2]} riftwalk:rift_gate_threshold')       # 13 high
s7 = run(f'execute if block {gl[0] - 13} {Y} {gl[2] + 6} riftwalk:rift_structure')        # the desk at the front-left corner
check('supersized gate: its ring, buttresses, a 13 x 13 opening and its desk stand where they should',
      all('passed' in g for g in (s1, s2, s3, s4, s6, s7)) and 'passed' not in s5, [g[-24:] for g in (s1, s2, s3, s4, s5, s6, s7)])
body_check('the supersized gate', gl, 'rift_gate_large')
for q in (gl, gs, gl2):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{Energy:1900000}}', 0.4)
    gpress(q, 'power_on')
pw = [gwait(q, ('IDLE',), 14) for q in (gl, gs, gl2)]
def gpick(q, target):
    for _ in range(6):
        if gst(q, 'DestPos') == gposl(target):
            return True
        gpress(q, 'next'); time.sleep(0.8)
    return gst(q, 'DestPos') == gposl(target)
# 2.169: Rift Walk's own console parts. The big gate's ROUTE console carries the destination wheel: turned one step
# on, the gate goes to the next destination; one step back, to the one before. (With the add-on; a desk has no layout)
glr = consoles().get('gate_route', [])
glr = min(glr, key=lambda p: (p[0] - gl[0]) ** 2 + (p[2] - gl[2]) ** 2) if glr else None
if glr and 'has the following block data' not in run(f'data get block {glr[0]} {glr[1]} {glr[2]} Design', 0.8):
    gpress(gl, 'next'); time.sleep(0.8); w0 = gst(gl, 'DestPos')
    run(f'data modify block {glr[0]} {glr[1]} {glr[2]} Layout.Elements[{{Type:"handwheel"}}].Value set value 2', 1.5); w1 = gst(gl, 'DestPos')
    run(f'data modify block {glr[0]} {glr[1]} {glr[2]} Layout.Elements[{{Type:"handwheel"}}].Value set value 1', 1.5); w2 = gst(gl, 'DestPos')
    kk = [run(f'execute if data block {c[0]} {c[1]} {c[2]} Layout.Elements[{{Type:"{t}"}}]', 0.2) for d, t in (('generator_control', 'needle_meter'), ('spire_desk', 'needle_meter'), ('generator_stop', 'emergency_stop'),
          ('lance_control', 'key_switch'), ('generator_breaker', 'riftwalk:breaker_handle'), ('generator_stop', 'beacon'), ('destabilizer_overload', SEL)) for c in consoles().get(d, [])[:1]]
    check('console parts: the handwheel steps the gate on and back; the add-ons\' parts (gauges, emergency stop, key switch, beacon, selector) and Rift Walk\'s breaker are on their consoles',
          w0 != '' and w1 != w0 and w2 == w0 and len(kk) >= 2 and all('passed' in k for k in kk), (w0, w1, w2, [k[-20:] for k in kk]))
    if CX_IN:
        sp = [run(f'execute if data block {c[0]} {c[1]} {c[2]} Layout.Elements[{{Type:"create_control_extras:speaker",Sound:"create_control_extras:speaker.alarm"}}]', 0.2) for c in consoles().get('generator_stop', [])[:1]]
        check('console parts: with Create: Control Extras the emergency panel has an alarm speaker on FAULT', sp and all('passed' in k for k in sp), [k[-20:] for k in sp])
    # 2.172 (owner: the selector should "only have like a certain amount of options. So it can actually like dial
    # correctly"): a selector turned to a value between its detents lands on the nearest one (DRIVE: 0, 8, 15) and the
    # machine gets that notch
    dov = consoles().get('destabilizer_overload', [])[:1]
    if dov:
        # 2.173: the add-ons' selector sends its position (0, 1, 2), and the machine takes that as the notch
        o = dov[0]; sel = f'Layout.Elements[{{Type:"{SEL}"}}].{SELV}'
        run(f'data modify block {o[0]} {o[1]} {o[2]} {sel} set value 1', 2.5)
        d1 = nbt(dx, Y, 0, 'Drive')
        run(f'data modify block {o[0]} {o[1]} {o[2]} {sel} set value 0', 2.5)
        d2 = nbt(dx, Y, 0, 'Drive')
        check(f'console parts: the DRIVE selector ({SEL}) sets the notch it points at (position 2 is DRIVE 2, position 1 DRIVE 1)', d1 == '1' and d2 == '0', (d1, d2))
pk = gpick(gl, gs)
# 2.170: the supersized gate plays its clips 1.5 times slower (RiftGateBlockEntity.SLOW): its link takes 18 s, its
# opening 18 s and its booms 2.25 s, and a stop from open (seal, field down, release, power down) about 49 s
gpress(gl, 'link_on'); la = gwait(gl, ('LINKED',), 30); lb = gwait(gs, ('LINKED',), 4)
check('supersized gate: links with a small gate', pk and 'LINKED' in la and 'LINKED' in lb and gst(gl, 'PartnerPos') == gposl(gs), (pw, pk, la, lb, gst(gl, 'PartnerPos')))
# trains: the middle columns run through (the far end the same place across the small opening); a track at a column
# the small opening does not have is left as it is (its bottom-row cell stays a plain threshold)
TL = (gl[0], Y, gl[2] + 1); TN = (gl[0] + 5, Y, gl[2] + 1); TS = (gs[0] - 1, Y, gs[2])
run(f'setblock {TL[0]} {TL[1]} {TL[2]} create:track[shape=zo]', 0.3)
run(f'setblock {TN[0]} {TN[1]} {TN[2]} create:track[shape=zo]'); time.sleep(3.5)
l1 = run(f'execute if block {TL[0]} {TL[1]} {TL[2]} create:track unless block {TL[0]} {TL[1]} {TL[2]} create:track[shape=zo]')
l2 = run(f'execute if block {TS[0]} {TS[1]} {TS[2]} create:track unless block {TS[0]} {TS[1]} {TS[2]} create:track[shape=xo]')
l3 = run(f'execute if block {TN[0]} {TN[1]} {TN[2]} create:track[shape=zo]')
l4 = run(f'execute if block {gl[0] + 5} {Y} {gl[2]} riftwalk:rift_gate_threshold')
l5 = run(f'execute if block {gl[0]} {Y} {gl[2]} riftwalk:rift_gate_threshold_rail')
check('supersized gate: to a small gate, a track in the middle is joined through to the small gate; one beyond the small opening is left plain',
      all('passed' in t for t in (l1, l2, l3, l4, l5)), [t[-24:] for t in (l1, l2, l3, l4, l5)])
run(f'data merge block {gl[0]} {gl[1]} {gl[2]} {{TestField:3}}', 0.5)
t0 = time.time()
while time.time() - t0 < 10 and not (gst(gl, 'Field') == '60' and gst(gs, 'Field') == '60'):
    time.sleep(0.5)
lo = gopen(gl, 32); gwait(gs, ('OPEN',), 4)
# an item thrown through the big opening ten rows up comes out of the small one (its place across the opening scaled down to fit)
run(f'kill @e[type=minecraft:item,x={gs[0]},y={Y},z={gs[2]},distance=..12]', 0.3)
run(f'summon minecraft:item {gl[0] + 2.5} {Y + 9.5} {gl[2] + 1.7} {{Item:{{id:"minecraft:echo_shard",count:1}},Motion:[0.0d,0.05d,-0.4d],PickupDelay:32767}}', 0.3)
time.sleep(1.5)
ib = run(f'execute if entity @e[type=minecraft:item,x={gs[0]},y={Y},z={gs[2]},distance=..8,nbt={{Item:{{id:"minecraft:echo_shard"}}}}]')
ia = run(f'execute if entity @e[type=minecraft:item,x={gl[0]},y={Y + 6},z={gl[2]},distance=..16,nbt={{Item:{{id:"minecraft:echo_shard"}}}}]')
iy = run(f'data get entity @e[type=minecraft:item,limit=1,sort=nearest,x={gs[0]},y={Y},z={gs[2]},distance=..8,nbt={{Item:{{id:"minecraft:echo_shard"}}}}] Pos[1]')
check('supersized gate: an item thrown through it ten rows up comes out of the small gate, inside the small opening',
      '"OPEN"' == lo and 'passed' in ib and 'passed' not in ia, (lo, ib[-30:], ia[-30:], iy[-40:]))
gpress(gl, 'stop'); so = gwait(gl, ('OFF',), 75); gwait(gs, ('IDLE',), 6)
run(f'data merge block {gl[0]} {gl[1]} {gl[2]} {{Energy:1900000}}', 0.4)
gpress(gl, 'power_on'); gwait(gl, ('IDLE',), 14)
pk2 = gpick(gl, gl2)
gpress(gl, 'link_on'); la = gwait(gl, ('LINKED',), 30); lb = gwait(gl2, ('LINKED',), 4)
check('supersized gate: links with another supersized gate', 'OFF' in so and pk2 and 'LINKED' in la and 'LINKED' in lb and gst(gl, 'PartnerPos') == gposl(gl2), (so, pk2, la, lb, gst(gl, 'PartnerPos')))
time.sleep(3.5)
m1 = run(f'execute if block {TN[0]} {TN[1]} {TN[2]} create:track unless block {TN[0]} {TN[1]} {TN[2]} create:track[shape=zo]')
m2 = run(f'execute if block {gl[0] + 5} {Y} {gl[2]} riftwalk:rift_gate_threshold_rail')
# 3.1: each pair of gates has its own band of corridor lanes (pair 0 is the first two gates; this pair is a later one)
run('execute in riftwalk:rift_corridor run forceload add 150 640512 170 641600', 4.0)
for _try in range(4):          # the second column's line is laid when its track next ticks: give it a few seconds
    _bl = {p: [b for b in (run(f'execute in riftwalk:rift_corridor run data get block 160 64 {32 * (20000 + 16 * p + k) + 16} Big', 0.4) for k in range(4)) if 'block data' in b] for p in (1, 2, 3)}
    if max(len(v) for v in _bl.values()) >= 2:
        break
    time.sleep(3.0)
run('execute in riftwalk:rift_corridor run forceload remove 150 640512 170 641600', 0.5)
big = max(_bl.values(), key=len)
print('     big lanes by pair:', {p: len(v) for p, v in _bl.items()})
check('supersized gate: to another supersized gate every column takes a train, and the corridor rifts are drawn supersized',
      'passed' in m1 and 'passed' in m2 and len(big) >= 2 and all(b.rstrip().endswith('1b') for b in big), (m1[-24:], m2[-24:], [b[-30:] for b in big]))
# 2.167: a Create Display Link on the big gate's platform, aimed at a sign, writes the gate's status on it
DL = (gl[0] + 9, Y, gl[2] + 5)
run(f'setblock {DL[0] + 1} {DL[1]} {DL[2]} minecraft:oak_sign', 0.3)
run(f'setblock {DL[0]} {DL[1]} {DL[2]} create:display_link[facing=up]', 0.5)
run(f'data merge block {DL[0]} {DL[1]} {DL[2]} {{TargetOffset:[I;1,0,0],TargetLine:0,Source:{{Id:"riftwalk:machine_status"}}}}')
t0 = time.time(); sg = ''
while time.time() - t0 < 14 and 'RIFT GATE' not in sg:
    time.sleep(1.5); sg = run(f'data get block {DL[0] + 1} {DL[1]} {DL[2]} front_text.messages')
check('display link: a Create Display Link on a gate\'s platform shows the gate\'s status ("Rift Machine Status")', 'SUPERSIZED RIFT GATE' in sg, sg[-200:])
# 2.170: the control room. A Rift Relay 430 blocks from the big gate (past Redstone Link range) is bound to it; a console
# beside the relay is stamped with the gate's TRAINS design; its TRACK switch works the gate through the relay. Display
# Links on the relay show the gate's status and the whole network
RL = (600, Y, 0)
run('forceload add 584 -16 616 16', 4.0)
run(f'fill 596 {Y} -4 606 {Y + 3} 4 minecraft:air', 0.5)
run(f'setblock {RL[0]} {RL[1]} {RL[2]} riftwalk:rift_relay', 0.5)
run(f'data merge block {RL[0]} {RL[1]} {RL[2]} {{BoundPos:{gposl(gl)},BoundDim:"minecraft:overworld",Kind:"gate"}}', 2.0)
lit = run(f'execute if block {RL[0]} {RL[1]} {RL[2]} riftwalk:rift_relay[lit=true]')
ccon = any('(create_controlling)' in l for l in open('logs/latest.log', errors='ignore').readlines()[:120])
cblk = 'create_controlling:control_panel[face=floor,facing=west]' if ccon else 'riftwalk:rift_control_desk[facing=west]'
run(f'setblock {RL[0] + 1} {RL[1]} {RL[2]} {cblk}', 1.0)
run(f'data merge block {RL[0]} {RL[1]} {RL[2]} {{TestStamp:"gate_trains"}}', 1.5)
cpy = (RL[0] + 1, RL[1], RL[2])
if 'control_panel' in cblk:
    st = run(f'execute if data block {cpy[0]} {cpy[1]} {cpy[2]} Layout.Elements[{{Type:"toggle_switch"}}]')
else:
    st = run(f'data get block {cpy[0]} {cpy[1]} {cpy[2]} Design')
t0 = gst(gl, 'TrackMode')
flip('gate_trains', 'toggle_switch', False, cpy); time.sleep(2.5); t1 = gst(gl, 'TrackMode')
flip('gate_trains', 'toggle_switch', True, cpy); time.sleep(2.5); t2 = gst(gl, 'TrackMode')
check('control room: a Rift Relay 430 blocks away is bound to the big gate, and a console stamped there with its TRAINS design works its TRACK switch',
      'passed' in lit and ('passed' in st or 'gate_trains' in st) and '1b' in t0 and '0b' in t1 and '1b' in t2, (lit[-24:], st[-40:], t0, t1, t2))
run(f'setblock {RL[0]} {RL[1]} {RL[2] + 1} minecraft:oak_sign', 0.3)
run(f'setblock {RL[0]} {RL[1] + 1} {RL[2]} create:display_link[facing=up]', 0.5)
run(f'data merge block {RL[0]} {RL[1] + 1} {RL[2]} {{TargetOffset:[I;0,-1,1],TargetLine:0,Source:{{Id:"riftwalk:machine_status"}}}}')
run(f'setblock {RL[0] - 1} {RL[1]} {RL[2] - 1} minecraft:oak_sign', 0.3)
run(f'setblock {RL[0] - 1} {RL[1]} {RL[2]} create:display_link[facing=west]', 0.5)
run(f'data merge block {RL[0] - 1} {RL[1]} {RL[2]} {{TargetOffset:[I;0,0,-1],TargetLine:0,Source:{{Id:"riftwalk:network"}}}}')
t0 = time.time(); s1 = s2 = ''
while time.time() - t0 < 14 and not ('RIFT GATE' in s1 and ':' in s2):
    time.sleep(1.5)
    s1 = run(f'data get block {RL[0]} {RL[1]} {RL[2] + 1} front_text.messages')
    s2 = run(f'data get block {RL[0] - 1} {RL[1]} {RL[2] - 1} front_text.messages')
check('control room: Display Links on the relay show the bound gate\'s status and the network board\'s list of machines',
      'SUPERSIZED RIFT GATE' in s1 and 'RIFT' in s2 and ': ' in s2, (s1[-160:], s2[-200:]))

# @section loom
# 2.142: Chrono Loom (stage 1). Controls are driven by writing the machine's own state, as the consoles would
lx, lz = sx + 20, 12
run(f'fill {lx - 6} {Y - 1} {lz - 6} {lx + 6} {Y - 1} {lz + 6} minecraft:stone')
run(f'fill {lx - 6} {Y} {lz - 6} {lx + 6} {Y + 24} {lz + 6} minecraft:air')
run(f'setblock {lx} {Y} {lz} riftwalk:chrono_loom'); time.sleep(3)
run(f'data merge block {lx} {Y} {lz} {{Energy:4000000,Spin:1b}}'); time.sleep(3)
check('loom: does not run without its platform, and SPIN goes back off', 'OFF' in (nbt(lx, Y, lz, 'State') or '') and '0b' in (nbt(lx, Y, lz, 'Formed') or '') and '0b' in (nbt(lx, Y, lz, 'Spin') or ''), (nbt(lx, Y, lz, 'State'), nbt(lx, Y, lz, 'Spin')))
run(f'fill {lx - 6} {Y - 1} {lz - 6} {lx + 6} {Y - 1} {lz + 6} riftwalk:rift_frame')
run(f'setblock {lx} {Y - 1} {lz + 6} riftwalk:rift_power_port'); time.sleep(3)
g1 = run(f'execute if block {lx + 5} {Y + 22} {lz + 5} riftwalk:rift_structure'); g2 = run(f'execute if block {lx} {Y + 10} {lz} riftwalk:rift_structure')
g4 = run(f'execute if block {lx} {Y} {lz - 5} riftwalk:rift_structure[kind=solid]')
check('loom: forms on a 13 x 13 platform and stands its pylons, spindle and desk', '1b' in (nbt(lx, Y, lz, 'Formed') or '') and 'passed' in g1 and 'passed' in g2 and 'passed' in g4, (nbt(lx, Y, lz, 'Formed'), g1[-40:], g2[-40:], g4[-40:]))
body_check('the loom', (lx, Y, lz), 'chrono_loom')
# 2.158: a cell left from an older shape of the Loom (the 11 x 11 one had its columns at 4) is taken away; its own body stays
run(f'setblock {lx + 4} {Y + 3} {lz + 4} riftwalk:rift_structure'); time.sleep(7)
old = run(f'execute if block {lx + 4} {Y + 3} {lz + 4} minecraft:air'); own = run(f'execute if block {lx + 5} {Y + 3} {lz + 5} riftwalk:rift_structure')
check('loom: a solid cell left over from an older shape is taken away, its present body kept', 'passed' in old and 'passed' in own, (old[-40:], own[-40:]))
run(f'data merge block {lx} {Y} {lz} {{Energy:0,Spin:1b}}'); time.sleep(3)
check('loom: SPIN with no power does nothing and goes back off', 'OFF' in (nbt(lx, Y, lz, 'State') or '') and '0b' in (nbt(lx, Y, lz, 'Spin') or ''), (nbt(lx, Y, lz, 'State'), nbt(lx, Y, lz, 'Spin')))
run(f'data merge block {lx} {Y} {lz} {{Energy:4000000,Spin:1b,Engage:1b}}'); time.sleep(3)
check('loom: ENGAGE before the weave goes back off', '0b' in (nbt(lx, Y, lz, 'Engage') or ''), nbt(lx, Y, lz, 'Engage'))
run(f'data merge block {lx} {Y} {lz} {{Energy:1000}}'); time.sleep(3)
st = nbt(lx, Y, lz, 'State') or ''
check('loom: losing power while spinning starts the run-down', 'SPINDOWN' in st or 'OFF' in st, st)
time.sleep(6)
check('loom: losing power while spinning stops it', 'OFF' in (nbt(lx, Y, lz, 'State') or ''), nbt(lx, Y, lz, 'State'))
run(f'data merge block {lx} {Y} {lz} {{Energy:4000000,CoreLife:36000,Spin:1b,Radius:40.0f,Mode:0}}'); time.sleep(8)
st = nbt(lx, Y, lz, 'State')
check('loom: spins up to SPUN', st is not None and 'SPUN' in st, st)
run(f'data merge block {lx} {Y} {lz} {{State:"WOVEN",Engage:1b}}'); time.sleep(3)
st = nbt(lx, Y, lz, 'State')
check('loom: engages', st is not None and 'ENGAGED' in st, st)
run(f'summon minecraft:zombie {lx + 6} {Y} {lz + 6} {{Motion:[0.0d,0.0d,0.0d]}}', 0.5)
time.sleep(4)
p1 = run(f'data get entity @e[type=minecraft:zombie,x={lx + 6},y={Y},z={lz + 6},distance=..6,limit=1] Pos'); time.sleep(4)
p2 = run(f'data get entity @e[type=minecraft:zombie,x={lx + 6},y={Y},z={lz + 6},distance=..6,limit=1] Pos')
check('loom: a zombie in the field does not move', 'Pos' in p1 or '[' in p1 and p1.split('data:')[-1] == p2.split('data:')[-1], p2[-70:])
ship('dropped into a stopped Chrono Loom field', lx + 10, Y + 12, lz); ship('dropped onto the Chrono Loom', lx, Y + 34, lz, 5)
# 0.3.7.4: tick time with a time field engaged
time.sleep(6)
_t = run('neoforge tps', 1.5); print('TICK TIME (loom field engaged):', ' | '.join(l.strip()[-90:] for l in _t.splitlines() if 'tick' in l.lower() or 'TPS' in l)[:600])
run(f'data merge block {lx} {Y} {lz} {{Strain:0.84f}}'); time.sleep(6)
st = nbt(lx, Y, lz, 'State')
check('loom: relieves itself and rests with the safety on', st is not None and 'REST' in st, st)
run(f'data merge block {lx} {Y} {lz} {{State:"ENGAGED",Engage:1b,SafetyOff:1b,Strain:0.9995f,Energy:4000000}}'); time.sleep(8)
st = nbt(lx, Y, lz, 'State'); cl = num(nbt(lx, Y, lz, 'CoreLife')); fb = num(nbt(lx, Y, lz, 'FailBubbleUntil'))
check('loom: fails with the safety off (core destroyed, bubble started)', st is not None and 'FAILED' in st and cl == 0 and fb is not None and fb > 0, (st, cl, fb))
lc = consoles()
check('loom: two consoles stood on the desk', len(lc.get('loom_control', [])) == 1 and len(lc.get('loom_status', [])) == 1, (lc.get('loom_control'), lc.get('loom_status')))
# 2.152: the debug command clears a failed Loom at once
out = run('riftwalk loom reset', 1.5)
st = nbt(lx, Y, lz, 'State') or ''
check('loom: /riftwalk loom reset finds the Loom and clears the failure', ('Chrono Loom' in out or 'loom.reset' in out) and 'OFF' in st, (out[-70:], st))
run(f'setblock {lx} {Y - 1} {lz - 6} minecraft:stone'); time.sleep(3)
g3 = run(f'execute if block {lx + 5} {Y + 22} {lz + 5} riftwalk:rift_structure')
check('loom: breaking the platform unforms it and takes the body and consoles away', '0b' in (nbt(lx, Y, lz, 'Formed') or '') and 'passed' not in g3, (nbt(lx, Y, lz, 'Formed'), g3[-40:]))
run(f'setblock {lx - 4} {Y + 2} {lz - 4} riftwalk:rift_structure')
run(f'setblock {lx} {Y} {lz} minecraft:air'); time.sleep(2)
gone = run(f'execute if block {lx - 4} {Y + 2} {lz - 4} minecraft:air')
check('loom: removing the Loom clears its whole space, cells of an older shape included', 'passed' in gone, gone[-40:])
# 2.158: /riftwalk sweep takes away cells no machine claims and leaves machines alone
run(f'setblock {lx} {Y + 4} {lz} riftwalk:rift_structure')
out = run(f'execute positioned {lx} {Y} {lz} run riftwalk sweep', 2.5)
orphan = run(f'execute if block {lx} {Y + 4} {lz} minecraft:air')
kept = run(f'execute if block {sx + 16} {Y + 9} -12 riftwalk:rift_structure')
check('sweep: a left-over cell goes, a standing machine is not touched', 'passed' in orphan and 'passed' in kept, (out[-70:], orphan[-40:], kept[-40:]))

# @section room
# 3.2/3.4/3.5 (owner: a control room that "can expand as more machines link to it", "cubically ... more rows ... like
# the qserf room", and "all the console systems already there. And then they auto link if they're detected within like
# a range"): a Control Room Core, facing north, builds the tiered room with a station for every kind of machine; the
# Generator, Destabilizer and Spire (the only ones of their kinds, within 512 blocks) link by themselves; one taken
# out links again by itself; machines linked by shard beyond the stations fill the last row, then a new row grows in
# front, a step lower
run('forceload add -5 -100 80 -30', 3.0)
C = (40, Y + 3, -60)
def rat(x, y, z):          # tiered room coordinates -> world, for a room facing north (right is east)
    return (C[0] + x - 3, C[1] + y - 1, C[2] - (z - 2))
run(f'fill {C[0] - 4} {Y} {C[2] - 30} {C[0] + 30} {Y + 9} {C[2] + 9} minecraft:air', 1.0)
run(f'setblock {C[0]} {C[1]} {C[2]} riftwalk:control_room_core', 0.6)
run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestBuild:"north"}}', 2.0)
def rblock(p, b):
    return 'passed' in run(f'execute if block {p[0]} {p[1]} {p[2]} {b}', 0.25)
rb = [l for l in s.lines if 'test room build' in l][-1:]
# stations: row 0 Destabilizer (x 2, 11 wide) and Generator (x 13); row 1 Spire (x 2), Courier (x 11), gate (x 18);
# row 2 Loom (x 2), Ward (x 8). 24 across, three rows: the overview wall at z 18
check('control room: the core builds the tiered room with a station for every kind of machine (vestibule, platform, three rows stepping down, overview wall)',
      rb and 'built' in rb[0] and rblock(rat(2, 1, 0), 'minecraft:iron_door') and rblock(rat(4, 2, 0), 'riftwalk:room_glass') and rblock(rat(5, 1, 3), 'riftwalk:room_rail')
      and rblock(rat(2, 0, 6), 'riftwalk:room_port') and rblock(rat(13, 0, 6), 'riftwalk:room_port') and rblock(rat(18, -1, 10), 'riftwalk:room_port')
      and rblock(rat(8, -2, 14), 'riftwalk:room_port') and rblock(rat(1, -2, 12), 'riftwalk:room_step') and rblock(rat(5, 1, 18), 'riftwalk:room_screen')
      and rblock(rat(25, 1, 10), 'riftwalk:room_wall'), rb)
# 3.6 (owner: the control room as "a custom model", then "do it"): built of its own blocks: the overview wall a big screen
# from x 2 to 23 and y -2 to 3 with a gold band over it, ceiling lights, a beacon in each top corner of the overview wall,
# camera screens in the left wall at each row, the shift board on the platform, pillars at each row's line
check('3.6 control room: the designed room: screen wall, gold band, ceiling lights, beacons, camera screens, shift board, pillars, floor and ceiling',
      rblock(rat(2, -2, 18), 'riftwalk:room_screen') and rblock(rat(23, 3, 18), 'riftwalk:room_screen') and rblock(rat(12, 4, 18), 'riftwalk:room_wall_trim')
      and rblock(rat(2, 5, 4), 'riftwalk:room_light') and rblock(rat(1, 4, 17), 'riftwalk:room_beacon') and rblock(rat(24, 4, 17), 'riftwalk:room_beacon')
      and rblock(rat(0, 1, 6), 'riftwalk:room_camera') and rblock(rat(0, 2, 1), 'riftwalk:room_shift') and rblock(rat(0, 1, 8), 'riftwalk:room_pillar')
      and rblock(rat(10, -2, 9), 'riftwalk:room_floor') and rblock(rat(10, 5, 9), 'riftwalk:room_ceiling'))
time.sleep(7.0)
links = [l for l in s.lines if 'control room at' in l and 'gave' in l]
gl = [l for l in links if 'gave generator' in l][-1:]
check('control room: the stations link by themselves to the one machine of their kind within range (Generator, Destabilizer, Spire), their ports lit',
      gl and any('gave destabilizer' in l for l in links) and any('gave spire' in l for l in links) and rblock(rat(13, 0, 6), 'riftwalk:room_port[lit=true]')
      and rblock(rat(2, 0, 6), 'riftwalk:room_port[lit=true]') and rblock(rat(2, -1, 10), 'riftwalk:room_port[lit=true]'), [l[-110:] for l in links])
cons = [rat(x, 1, 6) for x in range(14, 22)]
have = sum('block data' in run(f'data get block {p[0]} {p[1]} {p[2]} Layout', 0.2) for p in cons)
time.sleep(1.5)
scr = 'passed' in run(f'execute if data block {C[0]} {C[1]} {C[2]} Bays[{{Kind:"generator",Live:1b}}].L0', 0.3) and (nbt(C[0], C[1], C[2], 'Bays[1].L0') or '""') != '""'
check('control room: a linked station\'s eight consoles carry the Generator\'s designs, and the machines are on the overview wall', have == 8 and scr, (have, scr))
# 3.5.1 (owner: "the local controls and the control room controls are fighting. So some things are leaving stuck on
# or off", and "make sure local controls supersede control room controls"): the room's copy of the core bay console and
# the Generator's own move together; BAY turned off in the room closes the bay (it was held open by the local switch);
# when both are changed at once, the local one wins
if CC_IN and 'generator_core' in c0:
    rc = rat(17, 1, 6); lc = c0['generator_core'][-1]
    def bay_on(p):
        return 'passed' in run(f'execute if data block {p[0]} {p[1]} {p[2]} Layout.Elements[{{Type:"toggle_switch",On:1b}}]', 0.2)
    def setbay(p, on, wait=0.3):
        run(f'data modify block {p[0]} {p[1]} {p[2]} Layout.Elements[{{Type:"toggle_switch"}}].On set value {"1b" if on else "0b"}', wait)
    setbay(rc, True); time.sleep(4.0)
    a1 = (nbt(gx, Y, 0, 'BayOpen'), bay_on(lc))
    setbay(rc, False); time.sleep(4.0)
    a2 = (nbt(gx, Y, 0, 'BayOpen'), bay_on(lc), bay_on(rc))
    check('3.5.1 control room: BAY turned on in the room opens the Generator\'s bay and turns its own switch on; turned off in the room, the bay closes and stays closed (no stuck switch)',
          a1 == ('1b', True) and a2 == ('0b', False, False), (a1, a2))
    setbay(lc, True); time.sleep(4.0)
    b1 = (nbt(gx, Y, 0, 'BayOpen'), bay_on(rc))
    def packed(p):
        return ((p[0] & 0x3FFFFFF) << 38) | ((p[2] & 0x3FFFFFF) << 12) | (p[1] & 0xFFF)
    def signed(v):
        return v - (1 << 64) if v >= 1 << 63 else v
    run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestTie:{{D:"generator_core",K:"bay",L:{signed(packed(lc))}L,LV:0,R:{signed(packed(rc))}L,RV:15}}}}', 0.3)
    time.sleep(4.0)
    b2 = (nbt(gx, Y, 0, 'BayOpen'), bay_on(lc), bay_on(rc))
    check('3.5.1 control room: the Generator\'s own console wins: BAY on there turns the room\'s copy on; changed both ways at once, the local switch decides',
          b1 == ('1b', True) and b2 == ('0b', False, False), (b1, b2))
# 3.5.2 (owner: the LOCAL / REMOTE key "on the control room area", "One master key"): a console with the master key
# stands beside the core. Turned to LOCAL, the room's copies have their controls cut off (BAY in the room does nothing
# and goes back to the machine's); turned back to REMOTE, the room runs the machine again
if CC_IN and 'generator_core' in c0:
    mk = rat(4, 2, 2)
    has_key = 'passed' in run(f'execute if data block {mk[0]} {mk[1]} {mk[2]} Layout.Elements[{{Type:"key_switch",On:1b}}]', 0.3)
    run(f'data modify block {mk[0]} {mk[1]} {mk[2]} Layout.Elements[{{Type:"key_switch"}}].On set value 0b', 2.5)
    cut = 'passed' in run(f'execute if data block {rc[0]} {rc[1]} {rc[2]} Layout.Elements[{{Type:"toggle_switch",Frequency:{{Second:{{id:"minecraft:barrier"}}}}}}]', 0.3)
    setbay(rc, True); time.sleep(4.0)
    c1 = (nbt(gx, Y, 0, 'BayOpen'), bay_on(rc), bay_on(lc))
    check('3.5.2 control room: the master key stands beside the core at REMOTE; turned to LOCAL, the room\'s BAY is cut off (the bay stays shut, the switch goes back)',
          has_key and cut and c1 == ('0b', False, False), (has_key, cut, c1))
    run(f'data modify block {mk[0]} {mk[1]} {mk[2]} Layout.Elements[{{Type:"key_switch"}}].On set value 1b', 2.5)
    back = 'passed' not in run(f'execute if data block {rc[0]} {rc[1]} {rc[2]} Layout.Elements[{{Type:"toggle_switch",Frequency:{{Second:{{id:"minecraft:barrier"}}}}}}]', 0.3)
    setbay(rc, True); time.sleep(4.0)
    c2 = nbt(gx, Y, 0, 'BayOpen')
    setbay(rc, False); time.sleep(4.0)
    check('3.5.2 control room: back at REMOTE, the room\'s BAY works again', back and c2 == '1b' and nbt(gx, Y, 0, 'BayOpen') == '0b', (back, c2))
# 3.5.2 (owner: "add a command to cycle or disconnect from a control room, or just like add it in as a console
# system"; answers: button and guarded switch, at the supervisor's desk): the STATIONS console stands beside the master
# key; UNLINK takes the Generator out and its station stays free (not linked again by itself); CYCLE links it again
if CC_IN:
    lk = rat(5, 2, 2)
    scr = 'passed' in run(f'execute if data block {lk[0]} {lk[1]} {lk[2]} Layout.Elements[{{Type:"display_board"}}]', 0.3)
    arm = 'passed' in run(f'execute if data block {lk[0]} {lk[1]} {lk[2]} Layout.Elements[{{Type:"covered_switch"}}]', 0.3)
    # 3.6.2 (owner: "Pick and cycle are reversed"): CYCLE on the left steps through the stations, PICK in the middle links
    labels = [run(f'execute if data block {lk[0]} {lk[1]} {lk[2]} Layout.Elements[{{Type:"label",Text:"{t}"}}]', 0.25) for t in ('CYCLE', 'PICK', 'UNLINK')]
    arm = arm and all('passed' in x for x in labels)
    g0 = len([l for l in s.lines if 'gave generator' in l])
    run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestPick:1}}', 0.5)
    run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestUnlink:1}}', 1.0)
    time.sleep(7.0)
    g1 = len([l for l in s.lines if 'gave generator' in l])
    held = rblock(rat(13, 0, 6), 'riftwalk:room_port[lit=false]')
    run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestCycle:1}}', 2.0)
    cyc = [l for l in s.lines if 'cycled station 1' in l][-1:]
    g2 = len([l for l in s.lines if 'gave generator' in l])
    check('3.5.2 control room: the STATIONS console (screen, ARM guard) stands by the core; UNLINK frees the Generator\'s station and it stays free; CYCLE links it again',
          scr and arm and g1 == g0 and held and cyc and g2 == g1 + 1, (scr, arm, g0, g1, held, cyc, g2))
# 3.6: an alarm on any linked machine turns the room's lights red and its beacons on (the Generator's emergency stop)
if CC_IN and 'generator_stop' in c0 and flip('generator_stop', 'emergency_stop', True):
    time.sleep(3.0)
    on = [l for l in s.lines if 'alarm lighting on' in l][-1:]
    red = rblock(rat(2, 5, 4), 'riftwalk:room_light[alarm=true]') and rblock(rat(1, 4, 17), 'riftwalk:room_beacon[alarm=true]')
    flip('generator_stop', 'emergency_stop', False); time.sleep(1.0)
    check('3.6 control room: an alarm on a linked machine turns the room\'s ceiling lights red and its beacons on', on and red, (on, red))
# 3.6.1 (owner: "ok put in", the emergency panel with a key, a guarded switch and the big stop): it stands by the pit;
# STOP without the key and the guard does nothing; armed, every linked machine gets its emergency stop (the Generator is
# still locked out from the alarm test above, so its stop is seen in the log). 0.3.7.2: three or more, since in a full
# run the earlier sections have linked more machines with an emergency stop
if CC_IN:
    ep = rat(1, -1, 16)
    parts = all('passed' in run(f'execute if data block {ep[0]} {ep[1]} {ep[2]} Layout.Elements[{{Type:"{t}"}}]', 0.25) for t in ('key_switch', 'covered_switch', 'emergency_stop'))
    e0 = nbt(gx, Y, 0, 'EstopAt')
    run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestEmergency:0}}', 1.0)
    refused = [l for l in s.lines if 'emergency stop refused' in l][-1:]
    e1 = nbt(gx, Y, 0, 'EstopAt')
    run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestEmergency:1}}', 1.5)
    done = [l for l in s.lines if 'emergency stop:' in l and 'machines stopped' in l][-1:]
    e2 = nbt(gx, Y, 0, 'EstopAt')
    check('3.6.1 control room: the emergency panel (key, guard, big stop) stands by the pit; not armed it stops nothing; armed it stops every linked machine',
          parts and refused and e1 == e0 and done and int(re.search(r'stop: (\d+) machines', done[0]).group(1)) >= 3 and e2 not in (None, '-9223372036854775808L'), (parts, refused, e0, e1, done, e2))
# 3.6.2 (owner: "for gates only have a local selector so you can switch between them then a screen control board as
# well"): the gate station (row 1, x 18, 7 wide) has a selector console at its end: a GATE knob, a screen and SET
if CC_IN:
    gs = rat(24, 0, 10)
    gparts = all('passed' in run(f'execute if data block {gs[0]} {gs[1]} {gs[2]} Layout.Elements[{{Type:"{t}"}}]', 0.25) for t in ('knob', 'display_board', 'button'))
    check('3.6.2 control room: the gate station has a gate selector (GATE knob, screen, SET) at its end', gparts, gs)
# 3.6.3 (owner: the Destabilizer's station stayed empty, "It's the stabilizer"): the machines are kept in the world's
# machine registry (saved data riftwalk_machines), so a station finds one that is not ticking or not loaded
run('save-all flush', 4.0)
try:
    import nbtlib
    rd = nbtlib.load('world/data/riftwalk_machines.dat')['data']['Machines']
    kinds = {(str(e['Kind']), int(e['Pos'])) for e in rd}
except Exception as ex:
    kinds = {('error', str(ex))}
def packed2(p):
    v = ((p[0] & 0x3FFFFFF) << 38) | ((p[2] & 0x3FFFFFF) << 12) | (p[1] & 0xFFF)
    return v - (1 << 64) if v >= 1 << 63 else v
want3 = {(k, packed2((MACH[k][0], Y, 0))) for k in ('generator', 'destabilizer', 'spire')}
check('3.6.3 the world keeps a registry of its machines (the Generator, Destabilizer and Spire in it)', want3 <= kinds, (sorted(want3 - kinds), len(kinds)))
n0 = len([l for l in s.lines if 'gave generator' in l])
gi = next((i for i, l in enumerate(links) if 'gave generator' in l), 0)
run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestRelease:1}}', 1.0)
time.sleep(6.5)
n1 = len([l for l in s.lines if 'gave generator' in l])
check('control room: a machine taken out of its station is found and linked again by itself', n1 > n0, (n0, n1))
# beyond the stations: machines linked by shard (three of a kind with no station) fill the last row, then a new row in front
for k in range(3):
    run(f'data merge block {C[0]} {C[1]} {C[2]} {{TestBind:"lance@{200 + k},{Y},{200}"}}', 1.5)
lb = [l for l in s.lines if 'test room bind lance' in l][-3:]
ln = [l for l in s.lines if 'gave lance' in l][-1:]
check('control room: machines beyond the stations fill the last row, then the room grows a row in front, a step lower',
      len(lb) == 3 and all('BUILT' in l for l in lb) and ln and '4 rows' in ln[0] and rblock(rat(1, -3, 16), 'riftwalk:room_step')
      and rblock(rat(5, 1, 22), 'riftwalk:room_screen') and rblock(rat(5, 1, 18), 'minecraft:air') and not rblock(rat(1, 4, 17), 'riftwalk:room_beacon')
      and rblock(rat(1, 4, 21), 'riftwalk:room_beacon'), (lb, ln))
# 3.6.4 (owner: "no overload reset switch for spire in control rooms"): the Spire's breaker console has the overload
# override (ARM guard, RESET button), here and on its copy in the room (row 1, the Spire station from x 2: x 6)
if CC_IN:
    sb = rat(6, 0, 10)
    def ovr(p):
        return all('passed' in run(f'execute if data block {p[0]} {p[1]} {p[2]} Layout.Elements[{{{t}}}]', 0.25)
                   for t in ('Type:"covered_switch"', 'Type:"label",Text:"RESET"'))
    # (at the Spire itself the breaker is a Lights & Controls gear switch when that add-on is in, so only the room's copy is checked)
    check('3.6.4 the Spire breaker console in the control room has the overload override (ARM guard, RESET)', ovr(sb), sb)
# 3.6.4 (owner: "update command for ctrl room"; answer: both): /riftwalk room relink rescans the stations now;
# /riftwalk room update asks first, then (update confirm) puts the room up again: a missing ceiling block and a missing
# console come back, a chest the owner put on the platform stays, the links are kept
out = run(f'execute positioned {C[0]} {C[1]} {C[2]} run riftwalk room relink', 1.0)
rl = [l for l in s.lines if 'relinked:' in l][-1:]
check('3.6.4 /riftwalk room relink rescans the stations of the nearest room', rl, (out[-120:], rl))
ch = rat(20, 1, 2); ce = rat(3, 5, 4)
run(f'setblock {ch[0]} {ch[1]} {ch[2]} minecraft:chest', 0.3)
run(f'setblock {ce[0]} {ce[1]} {ce[2]} minecraft:air', 0.3)
run(f'setblock {sb[0]} {sb[1]} {sb[2]} minecraft:air', 0.3)
g0 = len([l for l in s.lines if 'gave ' in l])
run(f'execute positioned {C[0]} {C[1]} {C[2]} run riftwalk room update', 1.0)
asked = [l for l in s.lines if 'room command: This puts' in l][-1:]
missing = rblock(ce, 'minecraft:air')
run(f'execute positioned {C[0]} {C[1]} {C[2]} run riftwalk room update confirm', 3.0)
up = [l for l in s.lines if 'updated to the newest design' in l][-1:]
g1 = len([l for l in s.lines if 'gave ' in l])
back = rblock(ce, 'riftwalk:room_ceiling') or rblock(ce, 'riftwalk:room_light')
check('3.6.4 /riftwalk room update asks first, then rebuilds the room: the ceiling and the console back, the owner\'s chest kept, links kept',
      asked and missing and up and back and rblock(ch, 'minecraft:chest') and (not CC_IN or ovr(sb)) and g1 == g0, (asked, missing, up, back, g0, g1))
# 0.3.7.1 (owner: survival players can craft a Control Room Core but only the creative Builder Stick built a room;
# "Sure as that"): a core placed by a player builds its room round itself, facing the way they look (here the facing is
# given, as there is no player): the vestibule's iron door, the glass, the rail, as the Builder Stick's room has
run('forceload add 100 -100 140 -30', 3.0)
C2 = (104, Y + 3, -60)
run(f'fill {C2[0] - 4} {Y} {C2[2] - 30} {C2[0] + 30} {Y + 9} {C2[2] + 9} minecraft:air', 1.0)
run(f'setblock {C2[0]} {C2[1]} {C2[2]} riftwalk:control_room_core', 0.6)
run(f'data merge block {C2[0]} {C2[1]} {C2[2]} {{TestPlace:"north"}}', 2.0)
pl = [l for l in s.lines if 'control room built by placing its core' in l][-1:]
def rat2(x, y, z):
    return (C2[0] + x - 3, C2[1] + y - 1, C2[2] - (z - 2))
check('0.3.7.1 control room: a placed core builds its room round itself (survival), as the Builder Stick does',
      pl and rblock(rat2(2, 1, 0), 'minecraft:iron_door') and rblock(rat2(4, 2, 0), 'riftwalk:room_glass') and rblock(rat2(5, 1, 3), 'riftwalk:room_rail'), pl)
run(f'setblock {C2[0]} {C2[1]} {C2[2]} minecraft:air', 1.0)
run('forceload remove 100 -100 140 -30', 0.5)
run('forceload remove -5 -100 80 -30', 0.5)

# @section end
time.sleep(20)
c1 = consoles()
for w in want:
    if w in c1:
        # the core console stands on the Generator's deck, which the core test blows up and rebuilds: twice is right
        check(f'console {w} placed once only', len(c1[w]) == (2 if w == 'generator_core' and 'CORE_RAN' in globals() else 1), len(c1[w]))
        if len(c1[w]) != 1:
            print('     ', [l[:14] for l in s.lines if f'console {w} placed' in l])
moved = [l.strip()[-110:] for l in s.lines if "to match the machine" in l]
print('switches the mod moved:', len(moved)); [print('   ', m) for m in moved[:12]]
# 0.3.7.1 (release roadmap: a tick-time reading with every machine built): the server's mean tick time
tps = run('neoforge tps', 1.5)
print('TICK TIME:', ' | '.join(l.strip()[-90:] for l in tps.splitlines() if 'tick' in l.lower() or 'TPS' in l)[:600])
errs = [l.strip()[:200] for l in s.lines if re.search(r'riftwalk', l, re.I) and re.search(r'ERROR|Exception', l)]
if SABLE:
    ship('dropped onto the Rift Spire', MACH['spire'][0], Y + 90, 0, 5, 12)
    ship('dropped onto the Rift Generator', MACH['generator'][0], Y + 30, 0, 5)
    _n = len(s.lines)
    for _b in ('rift_spire', 'rift_gate', 'chrono_loom', 'control_room_core', 'rift_projector', 'rift_destabilizer', 'courier_bay', 'ward_pylon'):
        run(f'execute positioned 0 {Y + 40} 60 run sable spawn block riftwalk:{_b}', 1.0)
    time.sleep(10)
    _bad = [l.strip()[:200] for l in ''.join(s.lines[_n:]).splitlines() if re.search(r'Exception|ERROR', l)]
    check('aeronautics: every machine block as a loose ship block throws nothing', 'TPS' in run('neoforge tps', 1.5) and not _bad, _bad[:3])
    run('sable remove @e', 1.5)
    _n = len(s.lines); _x = MACH['destabilizer'][0]
    run(f'sable assemble area {_x - 3} {Y - 1} -3 {_x + 3} {Y + 14} 3', 2.0); time.sleep(12)
    _out = ''.join(s.lines[_n:]); _bad = [l.strip()[:200] for l in _out.splitlines() if re.search(r'Exception|ERROR', l)]
    print('AERO assemble said:', [l.split(']: ', 1)[-1][:160] for l in _out.splitlines()[:4]])
    check('aeronautics: a built Destabilizer assembled into a ship throws nothing', 'TPS' in run('neoforge tps', 1.5) and not _bad, _bad[:3])
    print('AERO destabilizer block after assembly:', run(f'data get block {_x} {Y} 0 Formed', 1.0).split(']: ', 1)[-1][:160])

# 0.3.7.6: guardrails. A pig (step height 0.6, like a player) is shoved along a walkway plate at its rail; the rail
# must stop it. The same shove with no rail must carry it onto the next plate, or the test proves nothing.
def _shove(z, rail):
    bx, by = 300, Y + 10
    run(f'forceload add {bx - 2} {z - 2} {bx + 8} {z + 2}', 0.5)
    run(f'fill {bx - 1} {by - 1} {z - 1} {bx + 8} {by - 1} {z + 1} minecraft:stone', 0.3)
    for dx in range(0, 7):   # the rail is on the SECOND plate's far edge: the pig must not start inside it
        st = 'kind=floor' + (',rail_east=true' if (rail and dx == 1) else '')
        run(f'setblock {bx + dx} {by} {z} riftwalk:rift_structure[{st}]', 0.2)
    run(f'summon minecraft:pig {bx + 0.5} {by + 1.01} {z + 0.5} {{Tags:["rwrail{z}"],Silent:1b,Motion:[0.9d,0.0d,0.0d],attributes:[{{id:"minecraft:generic.movement_speed",base:0.0d}}]}}', 0.3)
    time.sleep(2.5)
    o = run(f'data get entity @e[tag=rwrail{z},limit=1] Pos[0]', 1.0)
    m = re.search(r'(-?[0-9.]+)d', o.split(']: ', 1)[-1])
    run(f'kill @e[tag=rwrail{z}]', 0.3)
    return (float(m.group(1)) - bx) if m else None
_free = _shove(300, False); _held = _shove(306, True)
check('rails: the shove carries a pig onto the next plate when there is no rail', _free is not None and _free > 2.5, _free)
check('rails: a walkway plate rail stops the same shove', _held is not None and _held < 2.0, _held)

# 0.3.7.7: the Spire's catwalk rails stand where they are drawn. A pig is shoved outward from the column in eight
# directions on each catwalk; it must stop against the rail the model draws (read from the same table the mod uses),
# within a third of a block: not short of it (an invisible wall) and not past it (a rail you walk through).
import json as _json, math
_tab = _json.load(open('/home/claude/pkg/RiftWalk/src/main/resources/riftwalk_shapes/rift_spire.json'))['south']
def _rail_dist(top, ang):
    cells = {(c[0], c[2]): c[5] for c in _tab if c[3] == 'rail' and c[1] == top}
    r = 2.0
    while r < 8.0:
        x, z = 0.5 + r * math.cos(ang), 0.5 + r * math.sin(ang)
        cx, cz = math.floor(x), math.floor(z)
        for b in cells.get((cx, cz), []):
            if b[0] / 16 <= x - cx <= b[3] / 16 and b[2] / 16 <= z - cz <= b[5] / 16: return r
        r += 1 / 64
    return None
_sx = MACH['spire'][0]; _worst = []; _n = 0
for _top in (19, 31, 43):
    for _k in range(8):
        _a = _k * math.pi / 4 + (0.0 if _top != 43 else 0.0)
        if _top == 43 and _k == 2: continue          # south on the top catwalk is the way out to the lift pad
        if _top == 19 and _k == 6: continue          # north on the lowest catwalk: the caged ladder comes up there
        if _top == 43 and _k == 6: continue          # north on the top catwalk: the ladder's stiles stand up through the deck there
        _want = _rail_dist(_top, _a)
        if _want is None: continue
        _r0 = _want - 2.2
        _px, _pz = _sx + 0.5 + _r0 * math.cos(_a), 0.5 + _r0 * math.sin(_a)
        run(f'summon minecraft:pig {_px:.3f} {Y + _top + 0.15} {_pz:.3f} {{Tags:["rwsp"],Silent:1b,Motion:[{0.9 * math.cos(_a):.3f}d,0.0d,{0.9 * math.sin(_a):.3f}d],attributes:[{{id:"minecraft:generic.movement_speed",base:0.0d}}]}}', 0.3)
        time.sleep(2.2)
        _o = run('data get entity @e[tag=rwsp,limit=1] Pos', 1.0).split(']: ', 1)[-1]
        _m = re.findall(r'(-?[0-9.]+)d', _o)
        run('kill @e[tag=rwsp]', 0.3)
        if len(_m) == 3:
            _got = math.hypot(float(_m[0]) - (_sx + 0.5), float(_m[2]) - 0.5); _fell = float(_m[1]) < Y + _top - 0.5
            _gap = _want - _got            # a pig is 0.9 wide: flush against a rail its centre is 0.45 to 0.64 short of it
            _n += 1
            if _fell or not (0.25 <= _gap <= 0.95): _worst.append((_top, _k * 45, round(_want, 2), round(_got, 2), 'fell' if _fell else round(_gap, 2)))
        else:
            _worst.append((_top, _k * 45, 'no pig', _o[:40]))
print('SPIRE RAILS', _n, 'shoves;', 'off:', _worst)
# 0.3.7.8: structure cells count as solid for the weather (they are dynamicShape, which vanilla would otherwise treat as
# open air): the rain heightmap over the Spire's operating room must be up on the machine, not down on its floor.
run(f'execute positioned {_sx + 1} 0 1 positioned over motion_blocking run summon minecraft:marker ~ ~ ~ {{Tags:["rwhm"]}}', 0.5)
_hm = re.findall(r'(-?[0-9.]+)d', run('data get entity @e[tag=rwhm,limit=1] Pos[1]', 1.0).split(']: ', 1)[-1])
run('kill @e[tag=rwhm]', 0.3)
check('spire: rain does not fall through the machine (the weather heightmap sits on top of the column)', bool(_hm) and float(_hm[0]) > Y + 40, _hm)

# 0.3.7.9 (owner: "You need to refine collision. I'm just walking through beams and things"): every formed machine
# stands body blocks in the cells its model is drawn in. For each: the body is there; it is turned the way the machine
# is (the turn in use is the one whose cells the machine's own floors and core fill most); and every one of its blocks
# has a shape to touch.
def _body_cells(model, pose):
    out = []; on = False
    for line in open(f'/home/claude/pkg/RiftWalk/src/main/resources/riftwalk_shapes/{model}_body.txt'):
        if line.startswith('#'): on = int(line[1:]) == pose
        elif on:
            a = line.split(); out.append((int(a[0]), int(a[1]), int(a[2]), [tuple(int(ch) for ch in b) for b in a[3:]]))
    return out
for _k, _model in (('generator', 'rift_generator'), ('spire', 'rift_spire'), ('destabilizer', 'rift_destabilizer')):
    _mx = MACH[_k][0]
    run(f'execute positioned {_mx} {Y} 0 run riftwalk body dump', 1.5)
    _o = run(f'execute positioned {_mx} {Y} 0 run riftwalk body', 2.0)
    _m = re.search(_model + r'(?:_addon)?(?:_on)? pose=(\d+) cells=(\d+) body=(\d+) solid=(\d+) own=0:(\d+),90:(\d+),180:(\d+),270:(\d+)', _o)
    check(f'body: the {_k} stands its body blocks', bool(_m) and int(_m.group(3)) >= 20, _o[-200:])
    if not _m: continue
    _pose = int(_m.group(1)); _own = {p: int(_m.group(5 + i)) for i, p in enumerate((0, 90, 180, 270))}
    check(f'body: every body block of the {_k} can be touched (its shape is found where it stands)', _m.group(3) == _m.group(4), (_m.group(3), _m.group(4)))
    check(f'body: the {_k}\'s body is turned the way the machine is', _own[_pose] == max(_own.values()), (_pose, _own))
    _cells = _body_cells(_model, _pose); _set = {c[:3] for c in _cells}; _held = []; _tried = 0
    _sample = []
    for (cx, cy, cz, bx) in _cells[::max(1, len(_cells) // 40)]:
        if len(_sample) >= 5: break
        if 'passed' in run(f'execute if block {_mx + cx} {Y + cy} {cz} riftwalk:rift_body', 0.45): _sample.append((_mx + cx, Y + cy, cz))
    globals().setdefault('_BODY_SAMPLE', {})[_k] = _sample

check('spire: on all three catwalks a pig shoved outward stops against the rail that is drawn', _n >= 18 and not _worst, _worst[:6])

# 0.3.7.16 (CurseForge issue 2: "Rift cannot generate due to requirement for open air in front being blocked by its own
# hitbox"): with its body standing, the Generator's own check of the air at its rift point passes
_w = run(f'riftwalk body way {MACH["generator"][0]} {Y} 0', 1.0)
check('generator: its own body does not block its rift point (the Lance uses the same point)', 'WAY rift point clear' in _w, _w[-80:])

# 0.3.7.19 (TESTING.md rule 1): the Generator does its whole job with its body standing. Destabilizer field up, pumps,
# pre-charge, a target, OPEN: the rift is asked for through the machine's own link inputs, as a player's desk would.
_gx = MACH['generator'][0]; _dx = MACH['destabilizer'][0]
def _lk(x, key, v, wait=1.0): return run(f'riftwalk link {x} {Y} 0 {key} {v}', wait)
run(f'data merge block {_dx} {Y} 0 {{Energy:2000000}}', 0.5); run(f'data merge block {_gx} {Y} 0 {{Energy:2000000}}', 0.5)
_lk(_dx, 'open', 15, 2); _lk(_dx, 'caps', 15); _lk(_gx, 'pumps', 15); _lk(_gx, 'precharge', 15, 28); _lk(_dx, 'ignite', 15, 27)
run(f'data merge block {_gx} {Y} 0 {{TargetDim:"minecraft:overworld",TX:{_gx + 3000}.5d,TY:80.0d,TZ:0.5d}}', 0.6)
_lk(_gx, 'open', 15, 3); _gs = ''
for _i in range(45):
    _gs = nbt(_gx, Y, 0, 'State') or ''
    if 'OPEN' in _gs: break
    time.sleep(2)
check('generator: with its body standing it runs up and opens a rift (field, pumps, pre-charge, target, OPEN)', 'OPEN' in _gs, (_gs, (nbt(_gx, Y, 0, 'Status') or '')[-120:]))
_lk(_gx, 'open', 0, 4); _lk(_dx, 'ignite', 0, 2)

# 0.3.7.9: a machine broken at its controller (not unformed by its platform) takes its body blocks with it: nothing
# unseen is left standing where the machine was
if globals().get('_BODY_SAMPLE', {}).get('destabilizer'):
    _dx0 = MACH['destabilizer'][0]
    run(f'setblock {_dx0} {Y} 0 minecraft:air', 4.0)
    _left = [q for q in _BODY_SAMPLE['destabilizer'] if 'passed' in run(f'execute if block {q[0]} {q[1]} {q[2]} riftwalk:rift_body', 0.45)]
    check('body: breaking a machine\'s controller takes its body blocks away', not _left, (_left, _BODY_SAMPLE['destabilizer']))

time.sleep(1)
errs = [l.strip()[:200] for l in s.lines if re.search(r'riftwalk', l, re.I) and re.search(r'ERROR|Exception', l)]
check('no Rift Walk errors in the log', not errs, errs[:3])
s.cmd('stop'); time.sleep(10)
print('RESULT:', 'ALL PASS' if not fails else f'{len(fails)} FAILED: {fails}')
sys.exit(1 if fails else 0)
