import re, sys, collections
errs = open('/tmp/errs.txt').read().splitlines()
by = collections.defaultdict(list)
for e in errs:
    m = re.match(r'(.*\.java):(\d+): error: (.*)', e)
    if m: by[m.group(1)].append((int(m.group(2)), m.group(3)))
fixed = 0
for f, lst in by.items():
    L = open(f).read().split('\n')
    for ln, msg in sorted(set(lst), reverse=True):
        s = L[ln - 1]
        m = re.match(r'incompatible types: Object cannot be converted to (\w+)$', msg)
        fe = re.match(r'(\s*for \()([\w.<>\[\], ]+?) (\w+) : (.+)\) \{$', s)
        if m and fe:
            t = fe.group(2)
            L[ln - 1] = '%s%s %s : (java.lang.Iterable<%s>)(Object)(%s)) {' % (fe.group(1), t, fe.group(3), t, fe.group(4)); fixed += 1; continue
        m2 = re.match(r'incompatible types: (\w+Mixin) cannot be converted to (\w+)$', msg)
        if m2:
            n = re.sub(r'\((\w+)\)\s*this\b', lambda mm: '(%s)(Object)this' % mm.group(1) if mm.group(1) == m2.group(2) else mm.group(0), s)
            if n != s: L[ln - 1] = n; fixed += 1; continue
    open(f, 'w').write('\n'.join(L))
print("fixed", fixed)
