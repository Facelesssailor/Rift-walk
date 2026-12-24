import re
src=open('/home/claude/pkg/RiftWalk/tools/startup_test.py').read()
src=src.replace("os.environ.get('RW_ONLY', '')","''")
def after(anchor, code, count=1):
    global src
    i=src.index(anchor); j=src.index('\n',i)+1
    src=src[:j]+code+src[j:]
HELP='''
import os as _os, math as _m
def _cam(name, look, frm, night=False, wait=14):
    """Tester to `frm`, looking at `look`; one still."""
    dx, dy, dz = look[0]-frm[0], look[1]-frm[1], look[2]-frm[2]
    yaw = _m.degrees(_m.atan2(-dx, dz)); pitch = -_m.degrees(_m.atan2(dy, _m.hypot(dx, dz)))
    s.cmd('time set %d' % (18500 if night else 6000)); s.cmd('weather clear')
    s.cmd(f'tp Tester {frm[0]} {frm[1]} {frm[2]} {yaw:.1f} {pitch:.1f}')
    time.sleep(wait)
    _os.system('DISPLAY=:78 import -window root /home/claude/client/shots/%s.png' % name)
    print('SHOT', name, flush=True)
def _pair(name, c, r, h, look_h, night=False):
    """Stills of something centred at c from its four corners, r out and h up, looking at look_h up; by day and by night."""
    for t, tn in ((False, 'day'), (True, 'night')):
        for k, (sx_, sz_) in enumerate(((-1, -1), (1, -1), (1, 1), (-1, 1))):
            _cam('%s_%s_%d' % (name, tn, k), (c[0], c[1] + look_h, c[2]), (c[0] + sx_ * r, c[1] + h, c[2] + sz_ * r), t, 12)
_os.system('/home/claude/client/run_client_hd.sh /home/claude/client/shots/client.log --quickPlayMultiplayer localhost:25599')
s.wait(r'Tester joined the game', 900); time.sleep(40)
s.cmd('op Tester'); s.cmd('gamemode spectator Tester'); s.cmd('difficulty peaceful'); time.sleep(2)
_os.system('python3 /home/claude/client/lab/x78.py key F1')
'''
after("s = Server(); s.wait(r'Done \\(', 900)", HELP)
after("check('generator: coils charged'", "_pair('generator', (gx, Y, 0), 14, 9, 6)\n")
after("check('destabilizer: capacitors charged'", "_pair('destabilizer', (dx, Y, 0), 6, 5, 4)\n")
after("check('spire: iris fully open'", "_pair('spire', (sx, Y, 0), 47, 20, 27)\n")
after("    check('ward: the pylons show the layers'", "    _pair('ward', (wc[0], Y, wc[2]), 17, 9, 3)\n")
after("la = gwait(ga, ('OPEN',), 16); lb = gwait(gb, ('OPEN',), 4)", "_pair('gate_open', (ga[0], Y, ga[2]), 13, 8, 6)\n")
after("lo = gopen(gl, 32); gwait(gs, ('OPEN',), 4)", "_pair('biggate_open', (gl[0], Y, gl[2]), 22, 13, 11)\n")
after("check('loom: engages'", "_pair('loom_engaged', (lx, Y, lz), 18, 13, 11)\n")
i=src.index('# @section end')
src=src[:i]+"_cam('room_a', (C[0] + 13, Y + 3, C[2] - 20), (C[0] + 13, Y + 7, C[2] + 6))\n_cam('room_b', (C[0] + 13, Y + 3, C[2] + 6), (C[0] + 13, Y + 6, C[2] - 22))\n_cam('room_out', (C[0] + 13, Y + 3, C[2] - 10), (C[0] - 14, Y + 16, C[2] + 26))\n"+src[i:]
open('/home/claude/client/shots/shots_test.py','w').write(src)
import ast; ast.parse(src); print('ok')
