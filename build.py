#!/usr/bin/env python3
"""Offline build for Rift Walk (no Gradle or Maven downloads needed).

Compiles src/main/java with javac against the jars already on this PC
(CurseForge's Minecraft libraries + the doom instance's mods), then packs
the classes and src/main/resources into build/riftwalk-<version>.jar.

Windows:  py build.py
Linux:    python3 build.py --libraries /path/to/libraries --mods /path/to/mods

Needs a Java 21 JDK (javac). It is found via JAVA_HOME, then PATH.
"""
import argparse, os, re, shutil, subprocess, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
HOME = Path.home()
DEF_LIBS = HOME / "curseforge/minecraft/Install/libraries"
DEF_MODS = HOME / "curseforge/minecraft/Instances/doom/mods"
# These three need FTB Chunks / FTB Teams / Open Parties and Claims to compile.
# Their original compiled classes ship in libs/riftwalk-compat-prebuilt.jar instead.
PREBUILT = {"FtbChunksProvider.java", "FtbTeamsProvider.java", "OpacProvider.java"}

def find_javac():
    exe = "javac.exe" if os.name == "nt" else "javac"
    jh = os.environ.get("JAVA_HOME")
    if jh and (Path(jh) / "bin" / exe).exists():
        return str(Path(jh) / "bin" / exe)
    w = shutil.which("javac")
    if w: return w
    sys.exit("No javac found. Install a Java 21 JDK (e.g. Temurin 21) and set JAVA_HOME.")

def version():
    toml = (ROOT / "src/main/resources/META-INF/neoforge.mods.toml").read_text(encoding="utf-8")
    m = re.search(r'^\s*version\s*=\s*"([^"]+)"', toml, re.M)
    return m.group(1) if m else "dev"

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--libraries", default=str(DEF_LIBS))
    ap.add_argument("--mods", default=str(DEF_MODS))
    a = ap.parse_args()
    libs, mods = Path(a.libraries), Path(a.mods)
    cp, missing = [], []
    for rel in (ROOT / "classpath-libraries.txt").read_text().split():
        p = libs / rel
        (cp if p.exists() else missing).append(str(p))
    for name in (ROOT / "classpath-mods.txt").read_text().split():
        p = mods / name
        if p.exists(): cp.append(str(p))
        else:
            # same mod, different version installed?  match by name prefix
            stem = re.split(r"[-_]\d", name)[0]
            alt = sorted(mods.glob(stem + "*.jar"))
            (cp.append(str(alt[-1])) if alt else missing.append(str(p)))
    cp += [str(p) for p in sorted((ROOT / "libs").glob("*.jar"))]
    if missing:
        print("Not found (skipped):\n  " + "\n  ".join(missing))
    out = ROOT / "build"
    cls = out / "classes"
    shutil.rmtree(cls, ignore_errors=True); cls.mkdir(parents=True)
    srcs = [str(p) for p in (ROOT / "src/main/java").rglob("*.java") if p.name not in PREBUILT]
    argfile = out / "sources.txt"
    argfile.write_text("\n".join('"' + s.replace("\\", "/") + '"' for s in srcs), encoding="utf-8")
    cmd = [find_javac(), "-proc:none", "-nowarn", "-encoding", "UTF-8", "--release", "21",
           "-d", str(cls), "-cp", os.pathsep.join(cp), "@" + str(argfile)]
    print(f"Compiling {len(srcs)} files...")
    r = subprocess.run(cmd)
    if r.returncode: sys.exit("javac failed")
    jar = out / f"riftwalk-1.21.1-{version()}.jar"
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as z:
        res = ROOT / "src/main/resources"
        for p in sorted(res.rglob("*")):
            if p.is_file(): z.write(p, p.relative_to(res).as_posix())
        for p in sorted(cls.rglob("*.class")):
            z.write(p, p.relative_to(cls).as_posix())
        with zipfile.ZipFile(ROOT / "libs/riftwalk-compat-prebuilt.jar") as pre:
            for n in pre.namelist():
                if n.endswith(".class"): z.writestr(n, pre.read(n))
    print("Built", jar)

if __name__ == "__main__":
    main()
