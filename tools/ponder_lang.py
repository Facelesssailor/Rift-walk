"""
2.148: Ponder reads its scene texts from the lang file (riftwalk.ponder.<scene>.header / .text_N), which overrides the
text in the code, so the two must be kept the same. This rewrites those lang entries from RiftPonderPlugin.java.
    python3 tools/ponder_lang.py
"""
import json, os, re
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
src = open(os.path.join(ROOT, 'src/main/java/com/riftwalk/compat/ponder/RiftPonderPlugin.java'), encoding='utf-8').read()
lp = os.path.join(ROOT, 'src/main/resources/assets/riftwalk/lang/en_us.json')
lang = json.load(open(lp, encoding='utf-8'))
for k in [k for k in lang if k.startswith('riftwalk.ponder.')]:
    del lang[k]
new = {}
parts = re.split(r'\n   private static void (\w+)\(SceneBuilder', src)
for body in parts[2::2]:
    m = re.search(r'\.title\("(\w+)",\s*"((?:[^"\\]|\\.)*)"\)', body)
    if not m:
        continue
    end = body.find('markAsFinished')
    body = body[:end if end > 0 else len(body)]
    scene = m.group(1)
    new['riftwalk.ponder.%s.header' % scene] = m.group(2)
    # 0.3.7.0: and the say(...) helper's text (its first string argument), in the order the scene shows them
    found = [m.group(1) if m.group(1) is not None else m.group(2)
             for m in re.finditer(r'\.text\(\s*"((?:[^"\\]|\\.)*)"\s*\)|\bsay\([^"]*?"((?:[^"\\]|\\.)*)"', body)]
    for i, t in enumerate(found, 1):
        new['riftwalk.ponder.%s.text_%d' % (scene, i)] = t.replace('\\"', '"')
    print(scene, sum(1 for k in new if k.startswith('riftwalk.ponder.%s.text' % scene)), 'texts')
out = dict(new); out.update(lang)            # ponder keys first, as before
json.dump(out, open(lp, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)
