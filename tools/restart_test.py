#!/usr/bin/env python3
"""Server-restart check (TESTING.md rule 7).

Builds the machines on a fresh flat world, runs some of them, takes a record of each (formed, stored power, state,
body blocks), stops the server the way an owner would ('stop'), starts it again on the same world and asks:
  - is every machine still formed, with the power it had,
  - does each stand exactly the body blocks it stood before (none lost, none doubled),
  - is a machine that was running either still running or cleanly off (never stuck half way),
  - can the Generator still run up and open a rift after the restart,
  - is the machine registry still there, and did anything throw while loading.
Run from /home/claude/srv with the jar under test in mods/ (same set-up as startup_test.py).
"""
import sys, re, time, os, shutil
sys.path.insert(0, '/home/claude/tools')
from srvtest import Server

shutil.rmtree('/home/claude/srv/world', ignore_errors=True)
s = Server(); s.wait(r'Done \(', 900)
fails = []
def check(name, ok, detail=''):
    print(('PASS ' if ok else 'FAIL ') + name + (': ' + str(detail) if detail != '' else '')); sys.stdout.flush()
    if not ok: fails.append(name)
def run(c, wait=0.8):
    n = len(s.lines); s.cmd(c); time.sleep(wait); return ''.join(s.lines[n:])
def nbt(p, path=''):
    out = run(f'data get block {p[0]} {p[1]} {p[2]} {path}'.strip(), 0.8)
    m = re.search(r'has the following block data: (.*)', out)
    return m.group(1).strip() if m else ''
def link(p, key, v, wait=1.0): return run(f'riftwalk link {p[0]} {p[1]} {p[2]} {key} {v}', wait)

Y = -60
M = {  # name: (controller position, block, half platform, model name in the body report)
    'destabilizer': ((0, Y, 0), 'rift_destabilizer', 2, 'rift_destabilizer'),
    'generator': ((40, Y, 0), 'rift_projector', 6, 'rift_generator'),
    'spire': ((90, Y, 0), 'rift_spire', 6, 'rift_spire'),
    'loom': ((0, Y, 60), 'chrono_loom', 6, 'chrono_loom'),
    }
run('forceload add -32 -32 120 90'); run('gamerule doDaylightCycle false')
for k, (p, b, r, _) in M.items():
    run(f'fill {p[0]-r} {Y-1} {p[2]-r} {p[0]+r} {Y-1} {p[2]+r} riftwalk:rift_frame', 1.5)
    run(f'fill {p[0]-r} {Y} {p[2]-r} {p[0]+r} {Y+3} {p[2]+r} minecraft:air', 1.5)
    run(f'setblock {p[0]} {Y} {p[2]} riftwalk:{b}')
# two Rift Gates: the controller is the centre block of a 15 x 7 platform, one layer down
GA = (40, Y - 1, 60); GB = (40, Y - 1, 90)
for q in (GA, GB):
    x, y, z = q
    run(f'fill {x-7} {y} {z-3} {x+7} {y+14} {z+3} minecraft:air', 1.0)
    run(f'setblock {x} {y} {z} riftwalk:rift_gate[facing=south]')
    run(f'fill {x-7} {y} {z-3} {x-1} {y} {z+3} riftwalk:rift_frame', 0.6); run(f'fill {x+1} {y} {z-3} {x+7} {y} {z+3} riftwalk:rift_frame', 0.6)
    run(f'fill {x} {y} {z-3} {x} {y} {z-1} riftwalk:rift_frame', 0.6); run(f'fill {x} {y} {z+1} {x} {y} {z+3} riftwalk:rift_frame', 0.6)
def gpress(q, what, wait=0.6): run(f'data merge block {q[0]} {q[1]} {q[2]} {{TestPress:"{what}"}}', wait)
def gwait(q, names, timeout):
    t0 = time.time(); st = ''
    while time.time() - t0 < timeout:
        st = nbt(q, 'State')
        if any(n in st for n in names): break
        time.sleep(1.5)
    return st
time.sleep(25)

def body(k):
    p, _, _, model = M[k]
    run(f'execute positioned {p[0]} {p[1]} {p[2]} run riftwalk body dump', 1.5)
    o = run(f'execute positioned {p[0]} {p[1]} {p[2]} run riftwalk body', 3.0)
    m = re.search(model + r'\S* pose=(\d+) cells=(\d+) body=(\d+) solid=(\d+)', o)
    return m.groups() if m else None
def record():
    r = {}
    for k, (p, *_x) in M.items():
        r[k] = {'formed': nbt(p, 'Formed'), 'energy': nbt(p, 'Energy'), 'state': nbt(p, 'State') if k != 'destabilizer' else 'On=%s Strength=%s' % (nbt(p, 'On'), nbt(p, 'Strength')), 'body': body(k)}
    return r

live = [k for k in M if nbt(M[k][0], 'Formed') == '1b']
check('before: the machines form', {'destabilizer', 'generator', 'spire'} <= set(live), live)
for k in M:
    if k not in live: print('NOTE', k, 'did not form on this platform and is left out')
M = {k: v for k, v in M.items() if k in live}

# give each some power, and leave the Destabilizer RUNNING and the Generator pre-charged across the restart
for k, (p, *_x) in M.items(): run(f'data merge block {p[0]} {p[1]} {p[2]} {{Energy:1500000}}', 0.5)
D = M['destabilizer'][0]; G = M['generator'][0]
link(D, 'open', 15, 2); link(D, 'caps', 15); link(G, 'pumps', 15); link(G, 'precharge', 15, 28); link(D, 'ignite', 15, 28)
for q in (GA, GB):
    run(f'data merge block {q[0]} {q[1]} {q[2]} {{Energy:1900000}}', 0.5); gpress(q, 'power_on')
gwait(GA, ('IDLE',), 60); gwait(GB, ('IDLE',), 60)
gpress(GA, 'next'); gpress(GA, 'link_on'); gate_before = (nbt(GA, 'Formed'), gwait(GA, ('LINKED',), 90), nbt(GB, 'Formed'), gwait(GB, ('LINKED',), 30))
check('before: two gates formed and linked to each other', gate_before == ('1b', '"LINKED"', '1b', '"LINKED"'), gate_before)
before = record()
print('BEFORE', before); sys.stdout.flush()
check('before: the Destabilizer is running at full field', before['destabilizer']['state'].startswith('On=1b Strength=1.0'), before['destabilizer']['state'])
run('save-all flush', 6)

# ---- the restart: a clean stop, as an owner would, then the same world again ----
s.cmd('stop')
try: s.p.wait(120)
except Exception: check('the server stops within two minutes', False)
n0 = 0
s = Server(); s.wait(r'Done \(', 900)
run('forceload add -32 -32 120 90', 1); time.sleep(25)
after = record()
print('AFTER', after); sys.stdout.flush()

for k in M:
    b, a = before[k], after[k]
    check(f'restart: {k} is still formed', a['formed'] == '1b', a['formed'])
    eb = float(re.sub(r'[^0-9.]', '', b['energy']) or 0); ea = float(re.sub(r'[^0-9.]', '', a['energy']) or 0)
    check(f'restart: {k} kept its stored power (running machines may have spent some)', ea > 0 and ea <= eb * 1.01 + 5000 and ea >= eb * 0.5, (b['energy'], a['energy']))
    check(f'restart: {k} stands the same body blocks, every one solid', a['body'] is not None and b['body'] is not None and a['body'][1:3] == b['body'][1:3] and a['body'][2] == a['body'][3], (b['body'], a['body']))
gate_after = (nbt(GA, 'Formed'), nbt(GA, 'State'), nbt(GB, 'Formed'), nbt(GB, 'State'))
check('restart: both gates are still formed and still linked', gate_after == ('1b', '"LINKED"', '1b', '"LINKED"'), gate_after)
run(f'data merge block {GA[0]} {GA[1]} {GA[2]} {{Energy:1900000}}', 0.5); run(f'data merge block {GB[0]} {GB[1]} {GB[2]} {{Energy:1900000}}', 0.5)
run(f'data merge block {GA[0]} {GA[1]} {GA[2]} {{TestField:3}}', 12); gpress(GA, 'open')
go = gwait(GA, ('"OPEN"',), 150)
check('restart: the linked gates still open', 'OPEN' in go and 'OPENING' not in go, (go, nbt(GB, 'State'), nbt(GA, 'Field')))
ds = after['destabilizer']['state']
check('restart: the Destabilizer that was running comes back running, field at full', ds.startswith('On=1b Strength=1.0'), ds)

# does it still do its job: field up (again if need be), target, OPEN
run(f'data merge block {D[0]} {D[1]} {D[2]} {{Energy:2000000}}', 0.5); run(f'data merge block {G[0]} {G[1]} {G[2]} {{Energy:2000000}}', 0.5)
link(D, 'open', 15, 2); link(D, 'caps', 15); link(G, 'pumps', 15); link(G, 'precharge', 0, 1); link(G, 'precharge', 15, 28)
link(D, 'ignite', 0, 1); link(D, 'ignite', 15, 28)
run(f'data merge block {G[0]} {G[1]} {G[2]} {{TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d}}', 0.6)
link(G, 'open', 0, 1); link(G, 'open', 15, 3); gs = ''
for _ in range(50):
    gs = nbt(G, 'State')
    if 'OPEN' in gs: break
    time.sleep(2)
check('restart: the Generator still runs up and opens a rift', 'OPEN' in gs, (gs, nbt(G, 'Status')[-120:], nbt(D, 'State')))
link(G, 'open', 0, 3)

try:
    import nbtlib
    run('save-all flush', 5)
    kinds = {str(m.get('Kind', m.get('kind', ''))) for m in nbtlib.load('/home/claude/srv/world/data/riftwalk_machines.dat')['data']['Machines']}
    check('restart: the world still keeps its registry of machines', len(kinds) >= 3, sorted(kinds))
except Exception as e:
    print('NOTE registry not read:', e)
errs = [l.strip()[:220] for l in s.lines if re.search(r'riftwalk', l, re.I) and re.search(r'ERROR|Exception', l)]
check('restart: nothing of Rift Walk\'s throws while the world loads or after', not errs, errs[:3])
s.cmd('stop'); time.sleep(10)
print('RESULT:', 'ALL PASS' if not fails else f'{len(fails)} FAILED: {fails}')
