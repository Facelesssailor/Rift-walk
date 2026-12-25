#!/usr/bin/env python3
"""Extra checks 2 (23 Dec): the Generator's cold-coil burst with the interlock bypassed, and a Spire left open with a full
store until it overloads by itself."""
import sys, re, time, shutil
sys.path.insert(0, '/home/claude/tools')
from srvtest import Server
shutil.rmtree('/home/claude/srv/world', ignore_errors=True)
s = Server(); s.wait(r'Done \(', 900); fails = []
def check(name, ok, detail=''):
    print(('PASS ' if ok else 'FAIL ') + name + (': ' + str(detail) if detail != '' else '')); sys.stdout.flush()
    if not ok: fails.append(name)
def run(c, wait=0.8):
    n = len(s.lines); s.cmd(c); time.sleep(wait); return ''.join(s.lines[n:])
def nbt(p, path=''):
    m = re.search(r'has the following block data: (.*)', run(f'data get block {p[0]} {p[1]} {p[2]} {path}'.strip(), 0.8)); return m.group(1).strip() if m else ''
def link(p, key, v, wait=1.0): return run(f'riftwalk link {p[0]} {p[1]} {p[2]} {key} {v}', wait)
Y = -60; D = (0, Y, 0); G = (40, Y, 0); SP = (90, Y, 0)
run('forceload add -32 -32 120 32'); run('gamerule doDaylightCycle false')
for p, r, b in ((D, 2, 'rift_destabilizer'), (G, 6, 'rift_projector'), (SP, 6, 'rift_spire')):
    run(f'fill {p[0]-r} {Y-1} {p[2]-r} {p[0]+r} {Y-1} {p[2]+r} riftwalk:rift_frame', 1.2); run(f'setblock {p[0]} {Y} {p[2]} riftwalk:{b}')
time.sleep(25)
# the Spire first: it is the long wait
run(f'data merge block {SP[0]} {SP[1]} {SP[2]} {{Energy:4000000}}')
for k in ('pylons', 'prime', 'iris', 'align', 'arm'): link(SP, k, 15, 5)
link(SP, 'throttle', 15, 8); run(f'data merge block {SP[0]} {SP[1]} {SP[2]} {{TargetDim:"minecraft:the_nether",TX:300.5d,TZ:300.5d}}', 1); link(SP, 'open', 0); link(SP, 'open', 15, 5)
st = ''
for _ in range(60):
    st = nbt(SP, 'State')
    if st == '"OPEN"': break
    time.sleep(2)
check('spire: open', st == '"OPEN"', st); t0 = time.time()
# meanwhile: the Generator's cold-coil burst
run(f'data merge block {D[0]} {D[1]} {D[2]} {{Energy:2000000}}'); link(D, 'open', 15, 2); link(D, 'caps', 15); link(D, 'ignite', 15, 34)
run(f'data merge block {G[0]} {G[1]} {G[2]} {{Energy:2000000,TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d}}'); link(G, 'pumps', 15, 6)
link(G, 'open', 15, 3); a = (nbt(G, 'State'), nbt(G, 'Status'), nbt(G, 'BurstAt')); link(G, 'open', 0, 2)
check('generator: cold coils with the interlock armed are refused, nothing bursts', a[0] == '"IDLE"' and a[2].startswith('-9'), a)
link(G, 'bypass_a', 15, 2); link(G, 'open', 15, 3); b = (nbt(G, 'State'), nbt(G, 'Status'), nbt(G, 'BurstAt'), nbt(G, 'CoilCharge'))
check('generator: cold coils with the interlock bypassed burst (stamped, charge dumped, no rift)', not b[2].startswith('-9') and b[0] != '"OPEN"', b)
link(G, 'open', 0, 1); link(G, 'bypass_a', 0, 1)
# the Spire, store kept full, until it overloads by itself (config: about twelve minutes on the open sky alone)
seen = []; last = ''
while time.time() - t0 < 1000:
    run(f'data merge block {SP[0]} {SP[1]} {SP[2]} {{Energy:4000000}}', 0.3)
    cur = (nbt(SP, 'State'), nbt(SP, 'Overload'), nbt(SP, 'Status'), nbt(SP, 'Burnt'))
    if cur[::2] != last:
        last = cur[::2]; seen.append((int(time.time() - t0),) + cur + (nbt(SP, 'Strain'),)); print('NOTE spire', seen[-1]); sys.stdout.flush()
    if cur[0] != '"OPEN"' and len(seen) > 1: break
    time.sleep(10)
print('NOTE spire strain at the end', nbt(SP, 'Strain'), 'after', int(time.time() - t0), 's')
check('spire: left open with a full store it overloads by itself and shuts down', any(x[2] not in ('', '0') for x in seen) and seen[-1][1] != '"OPEN"', seen[-3:])
time.sleep(20); print('NOTE spire afterwards', nbt(SP, 'State'), nbt(SP, 'Status'), nbt(SP, 'Burnt'), nbt(SP, 'Formed'))
errs = [l.strip()[:200] for l in s.lines if re.search(r'riftwalk', l, re.I) and re.search(r'ERROR|Exception', l)]
check('nothing throws', not errs, errs[:3])
s.cmd('stop'); time.sleep(10); print('RESULT:', 'ALL PASS' if not fails else f'{len(fails)} FAILED: {fails}')
