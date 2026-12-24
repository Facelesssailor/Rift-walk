#!/usr/bin/env python3
"""Page screenshots: each machine alone on a levelled site in a natural world, run to its working state, shot from
four corners at golden hour, sunset and night. Needs the client lab (see docs/TESTING.md). Holds test.lock.

  python3 showcase.py <riftwalk jar> [site ...]        sites: gen spire gates ward loom
Stills go to /home/claude/client/shots/show/<name>.png. About 15 minutes a site on two cores."""
import math, os, re, shutil, subprocess, sys, time

SRV = '/home/claude/srv'; OUT = '/home/claude/client/shots/show'; LOCK = '/home/claude/logs/test.lock'
jar = sys.argv[1]; want = sys.argv[2:] or ['gen', 'spire', 'gates', 'ward', 'loom']
if os.path.exists(LOCK): sys.exit('test.lock held')
open(LOCK, 'w').close(); os.makedirs(OUT, exist_ok=True)
subprocess.run('pkill -9 -f bootstraplauncher', shell=True); time.sleep(1)
for f in os.listdir(SRV + '/mods'):
    if f.startswith('riftwalk') or f.startswith('rw'): os.remove(f'{SRV}/mods/{f}')
shutil.copy(jar, SRV + '/mods/rw310.jar')
for f in os.listdir('/home/claude/client/game/mods'): os.remove('/home/claude/client/game/mods/' + f)
for f in os.listdir(SRV + '/mods'): shutil.copy(f'{SRV}/mods/{f}', '/home/claude/client/game/mods/')
props = open(SRV + '/server.properties').read(); shutil.copy(SRV + '/server.properties', SRV + '/server.properties.flat')
p2 = re.sub(r'level-type=.*', 'level-type=minecraft\\:normal', props); p2 = re.sub(r'level-seed=.*', 'level-seed=8423159', p2)
p2 = re.sub(r'generator-settings=.*', 'generator-settings={}', p2); p2 = re.sub(r'view-distance=.*', 'view-distance=10', p2)
open(SRV + '/server.properties', 'w').write(p2)
shutil.rmtree(SRV + '/world', ignore_errors=True)
log = open('/home/claude/client/shots/show_server.log', 'w')
srv = subprocess.Popen(['bash', SRV + '/run2.sh'], cwd=SRV, stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT, text=True)

def lines(): return open('/home/claude/client/shots/show_server.log').read()
def cmd(c, wait=0.6):
    n = len(lines()); srv.stdin.write(c + '\n'); srv.stdin.flush(); time.sleep(wait); return lines()[n:]
def until(pat, timeout):
    t0 = time.time()
    while time.time() - t0 < timeout:
        if re.search(pat, lines()): return True
        time.sleep(2)
    return False
def nbt(p, path):
    m = re.search(r'block data: (.*)', cmd(f'data get block {p[0]} {p[1]} {p[2]} {path}', 0.8)); return m.group(1).strip() if m else ''
def wait_nbt(p, path, vals, timeout):
    t0 = time.time()
    while time.time() - t0 < timeout:
        v = nbt(p, path)
        if any(x in v for x in vals): return v
        time.sleep(1)
    return nbt(p, path)
def link(p, key, v, wait=1.0): return cmd(f'riftwalk link {p[0]} {p[1]} {p[2]} {key} {v}', wait)

try:
    assert until(r'Done \(', 900), 'server did not start'
    for c in ('gamerule doDaylightCycle false', 'gamerule doWeatherCycle false', 'weather clear', 'difficulty peaceful', 'gamerule commandModificationBlockLimit 4000000',
              'gamerule doMobSpawning false', 'gamerule randomTickSpeed 0', 'time set 11500'): cmd(c)
    m = re.search(r'is at \[(-?\d+), [^,]+, (-?\d+)\]', cmd('locate biome minecraft:plains', 6))
    PX, PZ = (int(m.group(1)), int(m.group(2))) if m else (0, 0)
    print('plains at', PX, PZ, flush=True)
    subprocess.run('/home/claude/client/run_client_hd.sh /home/claude/client/shots/show_client.log --quickPlayMultiplayer localhost:25599', shell=True)
    assert until(r'Tester joined the game', 900), 'client did not join'
    time.sleep(40); cmd('op Tester'); cmd('gamemode spectator Tester'); time.sleep(2)
    subprocess.run('python3 /home/claude/client/lab/x78.py key F1', shell=True)

    def prep(cx, cz, R, H):
        """Level a site: the ground height at its middle, a grass pad R out, clear air H up. Returns the floor's y."""
        cmd(f'forceload add {cx - R - 8} {cz - R - 8} {cx + R + 8} {cz + R + 8}', 2)
        cmd(f'tp Tester {cx} 140 {cz} 0 60', 25)
        cmd(f'execute positioned {cx} 300 {cz} positioned over world_surface run summon minecraft:marker ~ ~ ~ {{Tags:["rwh"]}}', 1)
        m = re.search(r'entity data: (-?[\d.]+)d', cmd('data get entity @e[tag=rwh,limit=1] Pos[1]', 1)); cmd('kill @e[tag=rwh]')
        F = int(float(m.group(1))) - 1 if m else 70
        if 'passed' in cmd(f'execute if block {cx} {F} {cz} minecraft:water', 0.6): F += 1
        cmd(f'fill {cx - R} {F - 12} {cz - R} {cx + R} {F - 1} {cz + R} minecraft:stone', 2)
        cmd(f'fill {cx - R} {F} {cz - R} {cx + R} {F} {cz + R} minecraft:grass_block', 1)
        y = F + 1
        while y <= F + H:
            cmd(f'fill {cx - R - 3} {y} {cz - R - 3} {cx + R + 3} {min(y + 9, F + H)} {cz + R + 3} minecraft:air', 1.5); y += 10
        cmd('kill @e[type=!minecraft:player]', 1)
        print('site', cx, cz, 'floor', F, flush=True)
        return F
    def cam(name, look, frm, t, wait=16):
        dx, dy, dz = look[0] - frm[0], look[1] - frm[1], look[2] - frm[2]
        yaw = math.degrees(math.atan2(-dx, dz)); pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
        cmd(f'time set {t}'); cmd(f'tp Tester {frm[0]:.1f} {frm[1]:.1f} {frm[2]:.1f} {yaw:.1f} {pitch:.1f}', wait)
        subprocess.run(f'DISPLAY=:78 import -window root {OUT}/{name}.png', shell=True); print('SHOT', name, flush=True)
    def ring(name, c, r, h, look_h, times=((11500, 'gold'), (12450, 'sunset'), (13600, 'dusk'))):
        for t, tn in times:
            for k, (sx, sz) in enumerate(((-1, -1), (1, -1), (1, 1), (-1, 1))):
                cam(f'{name}_{tn}_{k}', (c[0], c[1] + look_h, c[2]), (c[0] + sx * r, c[1] + h, c[2] + sz * r), t)
    def frames(x, F, z, r): cmd(f'fill {x - r} {F} {z - r} {x + r} {F} {z + r} riftwalk:rift_frame', 1)

    if 'gen' in want:        # the Rift Generator and its Destabilizer: charged, then with a rift open
        gx, gz = PX, PZ; F = prep(gx - 14, gz, 34, 34)
        d = (gx - 34, F + 1, gz); g = (gx, F + 1, gz)
        frames(d[0], F, d[2], 2); frames(g[0], F, g[2], 6)
        cmd(f'setblock {d[0]} {d[1]} {d[2]} riftwalk:rift_destabilizer'); cmd(f'setblock {g[0]} {g[1]} {g[2]} riftwalk:rift_projector', 6)
        for p in (d, g): cmd(f'data merge block {p[0]} {p[1]} {p[2]} {{Energy:2000000}}')
        link(d, 'open', 15, 2); link(d, 'caps', 15); link(g, 'pumps', 15); link(g, 'precharge', 15, 28)
        ring('generator_charged', g, 14, 9, 6, ((11500, 'gold'), (12450, 'sunset')))
        link(d, 'ignite', 15, 26)
        ring('destabilizer_field', d, 7, 5, 4, ((12450, 'sunset'),))
        cmd(f'data merge block {g[0]} {g[1]} {g[2]} {{TargetDim:"minecraft:overworld",TX:{gx + 3000}.5d,TY:80.0d,TZ:{gz}.5d}}')
        link(g, 'open', 15, 3); print('generator', wait_nbt(g, 'State', ('OPEN',), 60), nbt(g, 'Status'), flush=True); time.sleep(4)
        ring('generator_rift', g, 15, 9, 6, ((12450, 'sunset'), (13600, 'dusk')))
        ring('generator_rift_wide', (gx - 14, F + 1, gz), 30, 16, 6, ((12450, 'sunset'),))
        link(g, 'open', 0, 2); link(d, 'open', 0, 2)

    if 'spire' in want:      # the Rift Spire: standing lit, then with its tear open
        sx, sz = PX + 600, PZ; F = prep(sx, sz, 12, 70); s = (sx, F + 1, sz)
        frames(sx, F, sz, 6); cmd(f'setblock {sx} {F + 1} {sz} riftwalk:rift_spire', 8)
        cmd(f'data merge block {sx} {F + 1} {sz} {{Energy:4000000}}')
        for k in ('pylons', 'prime', 'iris', 'align', 'arm'): link(s, k, 15, 6)
        link(s, 'throttle', 15, 12)
        ring('spire_lit', s, 46, 22, 27, ((11500, 'gold'), (12450, 'sunset')))
        cmd(f'data merge block {sx} {F + 1} {sz} {{TargetDim:"minecraft:the_nether",TX:300.5d,TZ:300.5d}}', 2)
        link(s, 'open', 0); link(s, 'open', 15, 4); print('spire', wait_nbt(s, 'State', ('OPEN',), 120), nbt(s, 'Status'), flush=True); time.sleep(5)
        ring('spire_tear', s, 46, 22, 27, ((12450, 'sunset'), (13600, 'dusk')))
        ring('spire_tear_foot', s, 20, 6, 22, ((13600, 'dusk'),))
        link(s, 'open', 0, 2)

    if 'gates' in want:      # a Supersized Gate and a Rift Gate, linked to each other and open, 260 blocks apart
        ax, az = PX, PZ + 600; bx, bz = ax + 260, az
        Fa = prep(ax, az, 18, 34); Fb = prep(bx, bz, 12, 22)
        A = (ax, Fa, az); B = (bx, Fb, bz)
        cmd(f'setblock {ax} {Fa} {az} riftwalk:rift_gate_large[facing=south]'); cmd(f'setblock {bx} {Fb} {bz} riftwalk:rift_gate[facing=south]', 2)
        for (q, a_, z_) in ((A, 13, 6), (B, 7, 3)):
            x, y, z = q
            cmd(f'fill {x - a_} {y} {z - z_} {x - 1} {y} {z + z_} riftwalk:rift_frame'); cmd(f'fill {x + 1} {y} {z - z_} {x + a_} {y} {z + z_} riftwalk:rift_frame')
            cmd(f'fill {x} {y} {z - z_} {x} {y} {z - 1} riftwalk:rift_frame'); cmd(f'fill {x} {y} {z + 1} {x} {y} {z + z_} riftwalk:rift_frame')
        time.sleep(8)
        press = lambda q, w, t=0.8: cmd(f'data merge block {q[0]} {q[1]} {q[2]} {{TestPress:"{w}"}}', t)
        for q in (A, B): cmd(f'data merge block {q[0]} {q[1]} {q[2]} {{Energy:1900000}}'); press(q, 'power_on')
        print('gates', wait_nbt(A, 'State', ('IDLE',), 30), wait_nbt(B, 'State', ('IDLE',), 30), flush=True)
        for _ in range(4):
            press(A, 'next', 1.2)
            if nbt(A, 'DestPos') not in ('', '0L'): break
        press(A, 'link_on'); print('gates', wait_nbt(A, 'State', ('LINKED',), 40), nbt(A, 'DestPos'), flush=True)
        cmd(f'data merge block {A[0]} {A[1]} {A[2]} {{TestField:3}}', 1); print('gates field', wait_nbt(A, 'Field', ('60',), 20), wait_nbt(B, 'Field', ('60',), 10), flush=True)
        for _ in range(4):
            press(A, 'open', 3)
            if any(n in nbt(A, 'State') for n in ('OPENING', 'OPEN')): break
        print('gates', wait_nbt(A, 'State', ('"OPEN"',), 50), wait_nbt(B, 'State', ('"OPEN"',), 20), flush=True); time.sleep(3)
        # a gate seals itself after a few minutes: the small one is shot first when asked for alone ('gateb'), the big one otherwise
        if 'gateb' in want:
            ring('gate_open', (bx, Fb + 1, bz), 12, 7, 6, ((11500, 'gold'), (12450, 'sunset')))
        else:
            ring('biggate_open', (ax, Fa + 1, az), 21, 12, 10)

    if 'ward' in want:       # four Ward Pylons and their console, the ring closed and a layer up
        wx, wz = PX + 600, PZ + 600; F = prep(wx, wz, 16, 22); Y = F + 1
        wp = [(wx - 8, Y, wz - 8), (wx + 8, Y, wz - 8), (wx + 8, Y, wz + 8), (wx - 8, Y, wz + 8)]; wc = (wx, Y, wz)
        n0 = len(lines())
        for q in wp: cmd(f'setblock {q[0]} {q[1]} {q[2]} riftwalk:ward_pylon', 0.5)
        cmd(f'setblock {wx} {Y} {wz} riftwalk:ward_console', 5)
        cons = {}
        for mm in re.finditer(r'Rift Walk: console (\w+) placed at (-?\d+) (-?\d+) (-?\d+)', lines()[n0:]): cons[mm.group(1)] = tuple(int(v) for v in mm.groups()[1:])
        print('ward consoles', cons, flush=True)
        desk = lambda name, hook, on=True, t=2.5: cmd('data merge block %d %d %d {%s:%s}' % (*cons[name], hook, '1b' if on else '0b'), t) if name in cons else None
        cmd(f'data merge block {wx} {Y} {wz} {{Energy:400000}}', 1)
        link(wc, 'ward_mains', 15, 6); link(wc, 'ward_link', 15, 2); cmd(f'data merge block {wx} {Y} {wz} {{TestLink:1b}}', 13)
        for k in ('ward_rifts', 'ward_time', 'ward_fields'): link(wc, k, 15, 3)
        print(cmd(f'riftwalk link {wx} {Y} {wz}', 1)[-420:], flush=True)
        print('ward', nbt(wc, 'Mains'), nbt(wc, 'Layers'), flush=True)
        ring('ward_live', wc, 17, 9, 3)

    if 'loom' in want:       # the Chrono Loom, spun up and engaged
        lx, lz = PX + 1200, PZ; F = prep(lx, lz, 12, 32); Y = F + 1
        frames(lx, F, lz, 6); cmd(f'setblock {lx} {F} {lz + 6} riftwalk:rift_power_port'); cmd(f'setblock {lx} {Y} {lz} riftwalk:chrono_loom', 5)
        cmd(f'data merge block {lx} {Y} {lz} {{Energy:4000000,CoreLife:36000,Spin:1b,Radius:40.0f,Mode:0}}', 10)
        ring('loom_spun', (lx, Y, lz), 17, 12, 11, ((11500, 'gold'), (12450, 'sunset')))
        cmd(f'data merge block {lx} {Y} {lz} {{State:"WOVEN",Engage:1b}}', 5); print('loom', nbt((lx, Y, lz), 'State'), flush=True)
        ring('loom_engaged', (lx, Y, lz), 17, 12, 11, ((12450, 'sunset'), (13600, 'dusk')))
        ring('loom_engaged_outside', (lx, Y, lz), 62, 26, 14, ((12450, 'sunset'),))
finally:
    try: srv.stdin.write('stop\n'); srv.stdin.flush(); srv.wait(60)
    except Exception: pass
    subprocess.run('pkill -9 -f bootstraplauncher; pkill -f "Xvfb :78"', shell=True)
    shutil.copy(SRV + '/server.properties.flat', SRV + '/server.properties'); shutil.rmtree(SRV + '/world', ignore_errors=True)
    os.remove(LOCK); print('DONE', flush=True)
