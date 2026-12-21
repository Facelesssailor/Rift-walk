#!/bin/bash
# usage: run_client.sh <log> [extra game args]   -- starts Xvfb :77 and the client on it
LOG=$1; shift
cd /home/claude/client/game
pgrep -f "Xvfb :77" >/dev/null || (Xvfb :77 -screen 0 854x480x24 -nolisten tcp >/dev/null 2>&1 &)
sleep 1
export DISPLAY=:77 LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=2 MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450 ALSOFT_DRIVERS=null
python3 - "$@" <<'PY' > "$LOG" 2>&1 &
import json,subprocess,sys,os
cmd=json.load(open('/home/claude/client/cmd.json'))+sys.argv[1:]
os.execvp(cmd[0],cmd)
PY
echo started
