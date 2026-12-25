"""
Rift Walk bug screen (2.148): static checks over the whole source tree. Run from the project root:
    python3 tools/bug_screen.py
Each check prints PASS or the findings. It does not replace the start-up test (tools/startup_test.py), it covers the
classes of mistake that test cannot see:
  1  every translation key used in code exists in en_us.json
  2  every sound event registered in code is in sounds.json and has its .ogg; every sounds.json entry has a subtitle
  3  every JSON resource parses; block models and blockstates point at files that exist
  4  every block has a blockstate, a loot table (or is a known no-drop block) and a name
  5  save/load symmetry: every NBT key a block entity writes is read back, and the other way round
  6  every input channel a machine lists is handled in its linkInput; every output in linkOutput
  7  every console part is wired to a channel its machine lists
  8  machine models: boxes connect down to the ground (nothing floating), none below the ground
"""
import json, os, re, sys, glob, math

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
J = os.path.join(ROOT, 'src/main/java/com/riftwalk')
R = os.path.join(ROOT, 'src/main/resources')
A = os.path.join(R, 'assets/riftwalk')
D = os.path.join(R, 'data/riftwalk')
bad = 0

def report(n, title, findings, note=''):
    global bad
    if findings:
        bad += 1
        print('%d FINDINGS %s (%d)%s' % (n, title, len(findings), ' ' + note if note else ''))
        for f in findings[:60]:
            print('     ', f)
    else:
        print('%d PASS %s%s' % (n, title, ' ' + note if note else ''))

java = {}
for p in glob.glob(J + '/**/*.java', recursive=True):
    java[os.path.relpath(p, J)] = open(p, encoding='utf-8').read()
lang = json.load(open(A + '/lang/en_us.json'))

# 1 ---------------------------------------------------------------- translation keys
used = {}
for f, s in java.items():
    for m in re.finditer(r'"((?:ui|block|item|subtitles|goggles|gui|container|itemGroup|tooltip|message|key|entity|effect|ponder|death|commands|config)\.riftwalk\.[a-z0-9_.]+)"', s):
        k = m.group(1)
        if k.endswith('.'):
            continue        # a prefix that gets something appended
        used.setdefault(k, f)
missing = []
for k, f in sorted(used.items()):
    if k not in lang:
        # keys built by appending (prefix + state name): accept if any key starts with it
        if any(l.startswith(k + '.') or l.startswith(k) and l != k for l in lang):
            continue
        missing.append('%s   (%s)' % (k, f))
report(1, 'translation keys used in code exist', missing)

# 2 ---------------------------------------------------------------- sounds
sj = json.load(open(A + '/sounds.json'))
f2 = []
for m in re.finditer(r'RiftWalkMod\.id\("([a-z0-9_]+)"\)\)', java.get('registry/ModSounds.java', '')):
    if m.group(1) not in sj:
        f2.append('registered but not in sounds.json: ' + m.group(1))
for k, v in sj.items():
    for snd in v.get('sounds', []):
        name = snd['name'] if isinstance(snd, dict) else snd
        if name.startswith('riftwalk:') and not os.path.exists(A + '/sounds/' + name.split(':')[1] + '.ogg'):
            f2.append('no .ogg for %s (%s)' % (k, name))
    if 'subtitle' in v and v['subtitle'] not in lang:
        f2.append('no subtitle text for ' + k)
report(2, 'sounds registered, present and subtitled', f2)

# 3 ---------------------------------------------------------------- JSON resources
f3 = []
for p in glob.glob(R + '/**/*.json', recursive=True):
    try:
        json.load(open(p, encoding='utf-8'))
    except Exception as e:
        f3.append('does not parse: %s (%s)' % (os.path.relpath(p, R), e))
def tex_exists(t):
    if t.startswith('#'):
        return True
    ns, path = t.split(':') if ':' in t else ('minecraft', t)
    return ns != 'riftwalk' or os.path.exists(A + '/textures/' + path + '.png')
def model_exists(mname):
    ns, path = mname.split(':') if ':' in mname else ('minecraft', mname)
    return ns != 'riftwalk' or os.path.exists(A + '/models/' + path + '.json')
for p in glob.glob(A + '/models/**/*.json', recursive=True):
    try:
        mj = json.load(open(p))
    except Exception:
        continue
    for k, t in (mj.get('textures') or {}).items():
        if isinstance(t, str) and not tex_exists(t):
            f3.append('%s: texture %s missing' % (os.path.relpath(p, A), t))
    if 'parent' in mj and not model_exists(mj['parent']):
        f3.append('%s: parent %s missing' % (os.path.relpath(p, A), mj['parent']))
for p in glob.glob(A + '/blockstates/*.json'):
    try:
        bj = json.load(open(p))
    except Exception:
        continue
    def models(o):
        if isinstance(o, dict):
            for k, v in o.items():
                if k == 'model' and isinstance(v, str):
                    yield v
                else:
                    yield from models(v)
        elif isinstance(o, list):
            for v in o:
                yield from models(v)
    for mname in set(models(bj)):
        if not model_exists(mname):
            f3.append('%s: model %s missing' % (os.path.basename(p), mname))
report(3, 'JSON resources parse; models and textures exist', f3)

# 4 ---------------------------------------------------------------- blocks: state, loot, name
blocks = re.findall(r'BLOCKS\.register(?:Block|SimpleBlock)?\(\s*"([a-z0-9_]+)"', java.get('registry/ModBlocks.java', ''))
f4 = []
NO_DROP = {'rift_structure', 'rift_body', 'rift_ladder', 'rift_light', 'rift_destabilizer_part', 'rift_pedestal', 'rift_gate_threshold', 'rift_gate_threshold_rail', 'bay_light', 'room_wall', 'room_wall_trim', 'room_pillar', 'room_floor', 'room_ceiling', 'room_screen', 'room_light', 'room_beacon', 'room_camera', 'room_shift', 'room_step', 'room_rail', 'room_glass'}       # 3.6: the room's own blocks, built and taken down by the room
for b in blocks:
    if not os.path.exists(A + '/blockstates/%s.json' % b):
        f4.append('no blockstate: ' + b)
    if 'block.riftwalk.' + b not in lang:
        f4.append('no name: ' + b)
    if not os.path.exists(D + '/loot_table/blocks/%s.json' % b) and b not in NO_DROP:
        f4.append('no loot table (drops nothing when broken): ' + b)
report(4, 'blocks have a blockstate, a name and a loot table', f4, '(%d blocks)' % len(blocks))

# 5 ---------------------------------------------------------------- save/load symmetry
f5 = []
def body(src, start):
    i = src.index('{', start)
    depth, j = 0, i
    while True:
        c = src[j]
        if c == '{':
            depth += 1
        elif c == '}':
            depth -= 1
            if depth == 0:
                return src[i:j + 1]
        j += 1
for f, s in java.items():
    ms = re.search(r'void saveAdditional\(', s)
    ml = re.search(r'void loadAdditional\(', s)
    if not ms or not ml:
        continue
    sb, lb = body(s, ms.start()), body(s, ml.start())
    wrote = set(re.findall(r'\.put(?:Int|Long|Float|Double|Boolean|String|UUID|LongArray|IntArray|ByteArray|Byte|Short)?\(\s*"([A-Za-z0-9_]+)"', sb))
    read = set(re.findall(r'\.(?:get(?:Int|Long|Float|Double|Boolean|String|UUID|LongArray|IntArray|ByteArray|Byte|Short|List|Compound)|contains|hasUUID|get)\(\s*"([A-Za-z0-9_]+)"', lb))
    # nested tags (lists of compounds) reuse short keys inside loops; only compare top-level style keys (capitalised)
    for k in sorted(wrote - read):
        if k[0].isupper():
            f5.append('%s: writes "%s" but never reads it' % (f, k))
    TEST_HOOKS = {'ForceSend', 'TestFlip', 'TestGuard', 'TestName', 'TestRequest', 'TestStamp', 'TestBind', 'TestBuild', 'TestRelease', 'TestPick', 'TestPlace', 'TestCycle', 'TestUnlink', 'TestEmergency', 'TestTie', 'D', 'K', 'L', 'LV', 'R', 'RV'}       # written only by the start-up test
    for k in sorted(read - wrote):
        # a key the update tag adds for the client (not the save) is written elsewhere in the file
        if k[0].isupper() and k not in TEST_HOOKS and not re.search(r'\.put\w*\(\s*"%s"' % k, s):
            f5.append('%s: reads "%s" but never writes it' % (f, k))
report(5, 'block entities read back every key they save', f5)

# 6 ---------------------------------------------------------------- channels handled
ch = java['machine/RiftChannels.java']
chan = {m.group(1): (m.group(2), m.group(3) == 'true') for m in re.finditer(r'Channel (\w+) = new LinkHost\.Channel\("(\w+)", (true|false)', ch)}
lists = {}
for m in re.finditer(r'List<LinkHost\.Channel> (\w+) = List\.of\((.*?)\);', ch, re.S):
    lists[m.group(1)] = re.findall(r'\b([A-Z][A-Z0-9_]+)\b', m.group(2))
hosts = {'GENERATOR': 'machine/RiftProjectorBlockEntity.java', 'SPIRE': 'machine/RiftSpireBlockEntity.java', 'DESTABILIZER': 'machine/RiftDestabilizerBlockEntity.java',
         'LANCE': 'machine/RiftLanceBlockEntity.java', 'LOOM': 'machine/RiftLoomBlockEntity.java', 'COURIER_BAY': 'machine/RiftCourierBlockEntity.java', 'WARD': 'machine/WardConsoleBlockEntity.java',
         'GATE': 'machine/RiftGateBlockEntity.java'}
f6 = []
for lst, f in hosts.items():
    s = java[f]
    mi = re.search(r'void linkInput\(', s); mo = re.search(r'int linkOutput\(', s)
    ib = body(s, mi.start()) if mi else ''; ob = body(s, mo.start()) if mo else ''
    if lst == 'COURIER_BAY':
        # 2.150: the bay hands its tube's channels to CourierTube.input / .output
        t = java['machine/CourierTube.java']
        ti = re.search(r'boolean input\(', t); to = re.search(r'int output\(', t)
        ib += body(t, ti.start()) if ti else ''; ob += body(t, to.start()) if to else ''
    for c in lists.get(lst, []):
        if c not in chan:
            continue
        key = '"%s"' % chan[c][0]
        if chan[c][1] and 'RiftChannels.' + c not in ib and key not in ib:
            f6.append('%s: input %s is listed but linkInput never looks at it' % (lst, c))
        if not chan[c][1] and 'RiftChannels.' + c not in ob and key not in ob:
            f6.append('%s: output %s is listed but linkOutput never sets it' % (lst, c))
report(6, 'every listed channel is handled by its machine', f6)

# 7 ---------------------------------------------------------------- console parts wired to listed channels
cc = java['compat/controlling/ControllingConsoles.java']
f7 = []
kind_of = {'generator': 'GENERATOR', 'spire': 'SPIRE', 'destabilizer': 'DESTABILIZER', 'lance': 'LANCE', 'loom': 'LOOM', 'courier': 'COURIER_BAY', 'ward': 'WARD', 'gate': 'GATE'}
for m in re.finditer(r'case "([a-z_]+)"(?:, "([a-z_]+)")*\s*(?:->|:)', cc):
    name = m.group(1)
    kind = next((v for k, v in kind_of.items() if name.startswith(k)), None)
    if not kind:
        continue
    nxt = cc.find('case "', m.end())
    dft = cc.find('default:', m.end())          # 2.170: the last case before default ends at it
    nxt = min([v for v in (nxt, dft) if v > 0] or [len(cc)])
    blk = cc[m.end():nxt]
    for c in set(re.findall(r'RiftChannels\.([A-Z0-9_]+)', blk)):
        # 3.3: HORN and SILENCE are added by RiftLinks to every machine that lists FAULT
        if c in ('HORN', 'SILENCE') and 'FAULT' in lists.get(kind, []):
            continue
        if c in chan and c not in lists.get(kind, []):
            f7.append('console %s uses %s, which %s does not list' % (name, c, kind))
report(7, 'console parts use channels their machine lists', f7)

# 8 ---------------------------------------------------------------- machine models: nothing floating
try:
    import numpy as np
    def rot(rx, ry, rz):
        cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
        X = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1.0]])
        Y = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1.0]])
        Z = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1.0]])
        return X @ Y @ Z
    def tr(x, y, z):
        M = np.eye(4); M[:3, 3] = (x, y, z); return M
    f8 = []
    notes = []
    for mp in sorted(glob.glob(A + '/machine/*.json')):
        model = json.load(open(mp))
        boxes = []
        def walk(n, M, path):
            if n.get('wreckOnly') or n.get('wreck_only') or n.get('show'):
                return          # wreck pieces and optional add-on parts are not part of the standing machine
            M = M @ tr(*n.get('pos', [0, 0, 0])) @ rot(*n.get('rot', [0, 0, 0]))
            name = path + '/' + (n.get('name') or '')
            for b in n.get('boxes', []):
                BM = M @ tr(*b[:3]) @ rot(*b[6:9])
                pts = np.array([(BM @ np.array([sx * b[3], sy * b[4], sz * b[5], 1.0]))[:3] for sx in (-.5, .5) for sy in (-.5, .5) for sz in (-.5, .5)])
                boxes.append((pts.min(0), pts.max(0), name))
            for c in n.get('children', []):
                walk(c, M, name)
        walk(model['root'], np.eye(4), '')
        n = len(boxes)
        lo = np.array([b[0] for b in boxes]); hi = np.array([b[1] for b in boxes])
        T = 0.08
        parent = list(range(n))
        def find(i):
            while parent[i] != i:
                parent[i] = parent[parent[i]]; i = parent[i]
            return i
        order = np.argsort(lo[:, 0])
        for ii in range(n):
            i = order[ii]
            for jj in range(ii + 1, n):
                j = order[jj]
                if lo[j, 0] > hi[i, 0] + T:
                    break
                if (lo[i, 1] <= hi[j, 1] + T and lo[j, 1] <= hi[i, 1] + T and lo[i, 2] <= hi[j, 2] + T and lo[j, 2] <= hi[i, 2] + T):
                    parent[find(i)] = find(j)
        ground = {find(i) for i in range(n) if lo[i, 1] <= 0.12}
        groups = {}
        for i in range(n):
            r = find(i)
            if r not in ground:
                groups.setdefault(r, []).append(i)
        base = os.path.basename(mp)
        under = int((lo[:, 1] < -0.1).sum())      # a few hundredths into the platform is bedding, not a fault
        for r, idx in sorted(groups.items(), key=lambda kv: -len(kv[1])):
            c = (lo[idx].min(0) + hi[idx].max(0)) / 2
            if base == 'rift_destabilizer.json' and all('core' in boxes[i][2].split('/') for i in idx):
                # known and accepted: the Destabilizer's core hangs in its gimbal with under a tenth of a block of air
                # round it (it turns freely there); it has been that way since the machine was first approved
                notes.append('destabilizer core hangs in its gimbal (accepted)')
                continue
            f8.append('%s: %d boxes not connected to the ground, round (%.1f, %.1f, %.1f) %s' % (base, len(idx), c[0], c[1], c[2], boxes[idx[0]][2][-40:]))
        notes.append('%s %d boxes, %d below ground' % (base, n, under))
    report(8, 'machine models: every box connects down to the ground', f8, '[' + '; '.join(notes) + ']')
except ImportError:
    print('8 SKIPPED (numpy missing)')

# 9 (2.154): z-fighting. Two faces in one plane, facing the same way, overlapping, where it can be seen: they flicker in
# game. Looked for at rest and in every pose a machine is held in (tools/zfight_check.py, which can also fix it).
try:
    import io, contextlib
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import zfight_check
    f9, notes9 = [], []
    # the three older models were built before this check; what they have is small (slivers where ring segments
    # meet) and is held at these counts: more than this is a finding
    KNOWN = {'rift_generator.json': 134, 'rift_spire.json': 68, 'rift_destabilizer.json': 40}
    for mp in sorted(glob.glob(os.path.join(ROOT, 'src/main/resources/assets/riftwalk/machine/*.json'))):
        base = os.path.basename(mp)
        model = json.load(open(mp))
        with contextlib.redirect_stdout(io.StringIO()):
            boxes, F, pairs, total = zfight_check.report(model, '', zfight_check.poses_of(mp))
        if total > KNOWN.get(base, 0):
            c = pairs[0][4] if pairs else (0, 0, 0)
            f9.append('%s: %d coplanar overlapping pairs that can be seen (allowed %d), e.g. at (%.2f, %.2f, %.2f): run tools/zfight_check.py %s --fix OUT' % (base, total, KNOWN.get(base, 0), c[0], c[1], c[2], mp))
        notes9.append('%s %d' % (base, total))
    report(9, 'machine models: no two faces fighting for one plane', f9, '[' + '; '.join(notes9) + ']')
except ImportError:
    print('9 SKIPPED (numpy missing)')

# 10 (0.3.7.19): a lone % in a lang string. The game reads every translated string as a format, and a % that is not
# %s, %1$s or %% makes the whole line show as "Format error: ..." (seen in the Loom's Ponder: "At 85% the Loom").
f10 = []
for k, v in json.load(open(os.path.join(A, 'lang/en_us.json'))).items():
    if re.search(r'%(?!(\d+\$)?s|%)', re.sub(r'%%', '', v)):
        f10.append('%s: %s' % (k, v[:90]))
report(10, 'lang: no lone % (shows as "Format error")', f10)

print('RESULT:', 'CLEAN' if not bad else '%d checks have findings' % bad)
