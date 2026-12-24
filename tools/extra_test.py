#!/usr/bin/env python3
"""Extra checks for the full check list (23 Dec): things the main run does not reach.
Destabilizer emergency stop and rival fields, Generator brown-out, every operator command, every item id, a config
switch (Spire disabled), and the ward and control room across a server restart."""
import sys, re, time, os, shutil, json
sys.path.insert(0, '/home/claude/tools')
from srvtest import Server
CFG = '/home/claude/srv/config/riftwalk-server.toml'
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
def plat(p, r, block):
    run(f'fill {p[0]-r} {p[1]-1} {p[2]-r} {p[0]+r} {p[1]-1} {p[2]+r} riftwalk:rift_frame', 1.2); run(f'setblock {p[0]} {p[1]} {p[2]} riftwalk:{block}')
Y = -60
D = (0, Y, 0); D2 = (0, Y, 40); G = (40, Y, 0); SP = (90, Y, 0); W = (0, Y, 90); RC = (40, Y + 3, -60)
run('forceload add -32 -100 120 110'); run('gamerule doDaylightCycle false'); run('gamerule doMobSpawning false')
plat(D, 2, 'rift_destabilizer'); plat(D2, 2, 'rift_destabilizer'); plat(G, 6, 'rift_projector'); plat(SP, 6, 'rift_spire')
for dx, dz in ((-8, -8), (8, -8), (8, 8), (-8, 8)): run(f'setblock {W[0]+dx} {Y} {W[2]+dz} riftwalk:ward_pylon', 0.4)
run(f'setblock {W[0]} {Y} {W[2]} riftwalk:ward_console'); time.sleep(25)
def up(d):
    run(f'data merge block {d[0]} {d[1]} {d[2]} {{Energy:2000000}}', 0.4); link(d, 'open', 15, 2); link(d, 'caps', 15); link(d, 'ignite', 15, 0.5)

# 1 Destabilizer emergency stop
up(D); time.sleep(36)
check('destabilizer: running before the emergency stop', nbt(D, 'On') == '1b' and nbt(D, 'Strength').startswith('1.0'), (nbt(D, 'On'), nbt(D, 'Strength')))
link(D, 'estop', 15, 4); e1 = (nbt(D, 'On'), nbt(D, 'EStop'))
check('destabilizer: emergency stop drops the field and stamps the stop', e1[0] == '0b' and e1[1] not in ('', '0L'), e1)
link(D, 'estop', 0, 1); link(D, 'ignite', 0, 1); link(D, 'ignite', 15, 4)
check('destabilizer: locked out straight after an emergency stop (IGNITE refused)', nbt(D, 'On') == '0b', nbt(D, 'On'))

# 2 two Destabilizers in reach of each other
# rivals are fields of owners who are not allied: machines placed by command have no owner, so each is given one
time.sleep(70); link(D, 'ignite', 0, 1)
run(f'data merge block {D[0]} {D[1]} {D[2]} {{Owner:[I;1,1,1,1]}}'); run(f'data merge block {D2[0]} {D2[1]} {D2[2]} {{Owner:[I;2,2,2,2]}}')
up(D); up(D2); time.sleep(38); _c0 = (nbt(D, 'Collapsed'), nbt(D2, 'Collapsed'))
r = (nbt(D, 'On'), nbt(D2, 'On'), nbt(D, 'Rival'), nbt(D2, 'Rival'))
check('destabilizers 40 apart with different owners: they see each other as rivals, or one has already gone down', r[2] not in ('', '0L') or r[3] not in ('', '0L') or '0b' in r[:2], r)
time.sleep(25); r2 = (nbt(D, 'On'), nbt(D2, 'On'), nbt(D, 'Collapsed'), nbt(D2, 'Collapsed'), nbt(D, 'Strain'), nbt(D2, 'Strain'))
print('NOTE rivals after 60 s:', r2)
check('destabilizers 40 apart: the fight ends with one down, or both carrying strain', '0b' in r2[:2] or any(v not in ('', '0.0f') for v in r2[4:]), r2)
if os.environ.get('RW_EXTRA_ONLY') == 'destab':
    s.cmd('stop'); time.sleep(10); print('RESULT:', 'ALL PASS' if not fails else f'{len(fails)} FAILED: {fails}'); sys.exit(0)
link(D2, 'ignite', 0, 2); run(f'setblock {D2[0]} {D2[1]} {D2[2]} minecraft:air', 3)

# 3 Generator brown-out
link(D, 'ignite', 0, 1); time.sleep(3); up(D); run(f'data merge block {G[0]} {G[1]} {G[2]} {{Energy:2000000}}', 0.4)
link(G, 'pumps', 15); link(G, 'precharge', 15, 30)
run(f'data merge block {G[0]} {G[1]} {G[2]} {{TargetDim:"minecraft:overworld",TX:3040.5d,TY:80.0d,TZ:0.5d}}', 0.6); link(G, 'open', 15, 2)
gs = ''
for _ in range(40):
    gs = nbt(G, 'State')
    if gs == '"OPEN"': break
    time.sleep(2)
check('generator: open before the brown-out', gs == '"OPEN"', (gs, nbt(G, 'Status'), nbt(D, 'On')))
run(f'data merge block {G[0]} {G[1]} {G[2]} {{Energy:0}}', 12); b1 = (nbt(G, 'State'), nbt(G, 'Status'))
time.sleep(25); b2 = (nbt(G, 'State'), nbt(G, 'Status'))
check('generator: with its store emptied the rift is let go (status: ruptured), with no meltdown', b2[0] != '"OPEN"' and 'meltdown' not in b2[1], (b1, b2))

# 4 every operator command answers without throwing
n0 = len(s.lines)
for c in ('riftwalk body', 'riftwalk body dump', f'riftwalk body fits {G[0]} {Y+1} {G[2]+9}', f'riftwalk body way {G[0]} {G[1]} {G[2]}',
          f'execute positioned {G[0]} {Y} {G[2]} run riftwalk plain', f'execute positioned {G[0]} {Y} {G[2]} run riftwalk plain',
          f'riftwalk link {G[0]} {G[1]} {G[2]}', 'riftwalk loom off', 'riftwalk loom reset', 'riftwalk sweep', 'riftwalk room update', 'riftwalk room refresh', 'riftwalk room relink'):
    o = run(f'execute positioned {G[0]} {Y} {G[2]} run {c}' if not c.startswith('execute') else c, 1.5)
    bad = re.search(r'Exception|unexpected error', o)
    check(f'command "{c[:40]}" answers without throwing', not bad, o.strip()[-110:] if bad else '')

# 5 every item and block item can be made
lang = json.load(open('/home/claude/pkg/RiftWalk/src/main/resources/assets/riftwalk/lang/en_us.json'))
ids = sorted({k.split('.', 2)[2] for k in lang if re.fullmatch(r'(item|block)\.riftwalk\.[a-z0-9_]+', k)})
bad = []
for i in ids:
    o = run(f'summon minecraft:item 60 {Y+2} 30 {{Item:{{id:"riftwalk:{i}",count:1}}}}', 0.25)
    if 'Summoned' not in o: bad.append(i)
run('kill @e[type=minecraft:item]')
check(f'items: all {len(ids)} named items and blocks exist as items', len(bad) <= 0, bad[:20])

# 6 ward and control room, then a restart with the Spire switched off in the config
run(f'data merge block {W[0]} {W[1]} {W[2]} {{Energy:400000}}'); link(W, 'ward_mains', 15, 6); link(W, 'ward_link', 15, 2); run(f'data merge block {W[0]} {W[1]} {W[2]} {{TestLink:1b}}', 14)
for k in ('ward_rifts', 'ward_fields'): link(W, k, 15, 3)
wl = lambda: re.findall(r'ward_(?:ring|live|on)\s*[=:]?\s*(\d+)', run(f'riftwalk link {W[0]} {W[1]} {W[2]}', 1.2))
wb = (nbt(W, 'Mains'), wl()); print('NOTE ward before', wb, run(f'riftwalk link {W[0]} {W[1]} {W[2]}', 1.2).strip()[-260:])
run(f'fill {RC[0]-4} {RC[1]-1} {RC[2]-30} {RC[0]+30} {RC[1]+8} {RC[2]+9} minecraft:air', 1); run(f'setblock {RC[0]} {RC[1]} {RC[2]} riftwalk:control_room_core')
run(f'data merge block {RC[0]} {RC[1]} {RC[2]} {{TestBuild:"north"}}', 6)
room = lambda: (nbt(RC, 'Built'), len(re.findall(r'Kind:', nbt(RC, 'Bays'))), len(re.findall(r'Connected: 1b', nbt(RC, 'Bays'))))
rb = room(); check('control room: built with bays for the machines nearby', rb[0] == '1b' and rb[1] >= 3, rb)
run('save-all flush', 6); s.cmd('stop')
try: s.p.wait(120)
except Exception: check('the server stops within two minutes', False)
cfg = open(CFG).read(); shutil.copy(CFG, CFG + '.extra_test')
m = re.search(r'(\[riftSpire\][^\[]*?\n\s*)(\w+)( = )true', cfg)
key = m.group(2) if m else None
try:
    if m: open(CFG, 'w').write(cfg[:m.start(3)] + ' = false' + cfg[m.end():])
    s = Server(); s.wait(r'Done \(', 900); run('forceload add -32 -100 120 110', 1); time.sleep(25)
    wa = (nbt(W, 'Mains'), wl()); check('restart: the ward is still on with its ring and layers as before', wa == wb and wa[0] == '1b', (wb, wa))
    ra = room(); check('restart: the control room keeps its bays and their links', ra == rb, (rb, ra))
    run(f'data merge block {SP[0]} {SP[1]} {SP[2]} {{Energy:4000000}}')
    for k in ('pylons', 'prime', 'iris', 'align', 'arm'): link(SP, k, 15, 5)
    link(SP, 'throttle', 15, 8); run(f'data merge block {SP[0]} {SP[1]} {SP[2]} {{TargetDim:"minecraft:the_nether",TX:300.5d,TZ:300.5d}}', 1)
    link(SP, 'open', 0); link(SP, 'open', 15, 20); st = (nbt(SP, 'State'), nbt(SP, 'Status'))
    check(f'config: with [riftSpire] {key} = false the Spire refuses to run up', key is not None and st[0] == '"IDLE"', st)
    errs = [l.strip()[:200] for l in s.lines if re.search(r'riftwalk', l, re.I) and re.search(r'ERROR|Exception', l)]
    check('nothing of Rift Walk\'s throws after the restart', not errs, errs[:3])
    s.cmd('stop'); time.sleep(12)
finally:
    shutil.copy(CFG + '.extra_test', CFG); os.remove(CFG + '.extra_test')
print('RESULT:', 'ALL PASS' if not fails else f'{len(fails)} FAILED: {fails}')
