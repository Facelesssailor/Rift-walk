import subprocess, threading, time, re, os, sys, shutil, json
SRV="/home/claude/srv"
class Server:
    def __init__(self):
        self.lines=[]; subprocess.run(["pkill","-9","-f","bootstraplauncher"]); time.sleep(1)
        self.p=subprocess.Popen([SRV+"/run.sh"],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
        self.log=open(SRV+"/test.log","w"); threading.Thread(target=self._r,daemon=True).start()
    def _r(self):
        for l in self.p.stdout: self.lines.append(l); self.log.write(l); self.log.flush()
    def wait(self,pat,timeout=600,since=0):
        t0=time.time(); rx=re.compile(pat)
        while time.time()-t0<timeout:
            for i in range(since,len(self.lines)):
                if rx.search(self.lines[i]): return self.lines[i]
            if self.p.poll() is not None: raise RuntimeError("server exited")
            time.sleep(0.2)
        raise TimeoutError(pat)
    def cmd(self,c,expect=None,timeout=120):
        n=len(self.lines); self.p.stdin.write(c+"\n"); self.p.stdin.flush()
        return self.wait(expect,timeout,n) if expect else time.sleep(0.05)
