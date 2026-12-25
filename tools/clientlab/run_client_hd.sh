#!/bin/bash
LOG=$1; shift
cd /home/claude/client/game
pgrep -f "Xvfb :78" >/dev/null || (Xvfb :78 -screen 0 2560x1440x24 -nolisten tcp >/dev/null 2>&1 &)
sleep 1
export DISPLAY=:78 LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=2 MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450 ALSOFT_DRIVERS=null
python3 - "$@" <<'PY' > "$LOG" 2>&1 &
import json,sys,os
cmd=json.load(open('/home/claude/client/cmd_hd.json'))+sys.argv[1:]
os.execvp(cmd[0],cmd)
PY
