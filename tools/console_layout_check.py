import re,sys
SZ={'t_lever':(4,4),'start_stop':(3,5),'pull_handle':(3,3),'riftwalk:keypad':(4,6),'handwheel':(5,5),'key_switch':(2,2),'emergency_stop':(4,4),'knife_switch':(3,6),'cx_selector':(7,7),'cx_telegraph':(6,6),'beacon':(3,3),'cx_speaker':(4,4),'riftwalk:knife_switch':(3,4),'riftwalk:plunger':(3,3),'riftwalk:selector':(4,4),'riftwalk:telegraph':(4,4),'riftwalk:beacon':(2.5,2.5),'riftwalk:drum_counter':(6,2),'riftwalk:destination_wheel':(6,4),'riftwalk:strain_dial':(6,5),'riftwalk:rift_scope':(6,5),'riftwalk:arming_key':(3,3),'riftwalk:mushroom_stop':(5,5),'riftwalk:breaker_handle':(3,5),'large_button':(5,5),'latching_button':(3,3),'analog_lever':(3,4),'slider_h':(8,1.5),'large_lamp':(4,4),'bar_meter_v':(2,6),'button':(3,3),'toggle_switch':(2,3),'covered_switch':(2,3),'knob':(4,4),'lamp':(2,2),'needle_meter':(6,5),'bar_meter':(6,2),'nixie':(6,4)}
def tw(t): return sum(4 if c in 'I ' else (2 if c in '.,!:' else 6) for c in t)/9+0.4
src=open(sys.argv[1]).read()
body=src[src.index('switch (var2) {', src.index('private static CompoundTag design(')):src.index('CompoundTag var9 = new CompoundTag();')]
cases=re.split(r'\n\s+(?:case "|default:)', body)
allok=True
import re as _re
def _variants(c):
    # 2.169: designs with Rift Walk's own parts carry both forms (if PartsFlag.ownParts() {...} else {...}): check each.
    # 2.173: likewise designs with Create: Control Extras' parts (if (extras()) {...} else {...}, or with no else)
    out=[('',c)]
    for key,names in (('PartsFlag.ownParts()',(' [own parts]',' [add-on parts]')),('extras()',(' [extras]',' [no extras]'))):
        nxt=[]
        for tag,v in out:
            if 'if ('+key+')' not in v: nxt.append((tag,v)); continue
            pe=_re.compile(r'if \('+_re.escape(key)+r'\) \{(.*?)\n\s*\} else \{(.*?)\n\s*\}', _re.S)
            pn=_re.compile(r'if \('+_re.escape(key)+r'\) \{(.*?)\n\s*\}(?! else)', _re.S)
            a=pn.sub(lambda m: m.group(1), pe.sub(lambda m: m.group(1), v)); b=pn.sub('', pe.sub(lambda m: m.group(2), v))
            nxt+= [(tag+names[0],a),(tag+names[1],b)]
        out=nxt
    return out
_cases=[]
for c in cases[1:]:
    for tag,v in _variants(c): _cases.append((tag,v))
for tag,c in _cases:
    name=(c.split('"')[0] if '"' in c[:40] else 'default')+tag; R=[]; T=[]
    import math
    sn=lambda v: math.floor(v*2+0.5)/2
    cl=lambda v,w: min(max(sn(v),1.0),max(1.0,15-w))
    def part(n,x,y,t): w,d=SZ[t]; R.append((n,cl(x,w),cl(y,d),w,d))
    def under(n,cx,y,text): w=tw(text); T.append((n,cl(cx-w/2,w),cl(y,1),w,1,text))
    for m in re.finditer(r'var4\.(\w+)\(([^;]*)\);',c):
        f=m.group(1); a=[t.strip() for t in m.group(2).split(',')]
        num=lambda s: float(s.rstrip('F'))
        if f=='title': w=max(tw(a[0].strip('"')),6); T.append(('title',cl(8-w/2,w),1,w,1,a[0]))
        elif f=='lampInv': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'lamp'); under(a[0],x+1,y+2.15,a[-1].strip('"'))
        elif f=='arrow': x,y=num(a[1]),num(a[2]); SZ['arrow']=(1,1); part(a[0],x,y+0.5,'arrow')
        elif f=='header':
            y=num(a[1]); t=a[-1].strip('"'); SZ['hdr'+a[0]]=(max(4.0,len(t)*0.62),1); part(a[0],8-max(4.0,len(t)*0.62)/2,y,'hdr'+a[0])
        elif f=='alarm':
            x,y=num(a[1]),num(a[2])
            if __import__('os').environ.get('ALARM')=='lamp': part(a[0],x,y,'lamp'); under(a[0],x+1,y+2.15,a[-1].strip('"'))
            else: SZ['ann']=(4,2); part(a[0],x-1,(num(a[3]) if a[3].strip().endswith('F') else y),'ann')
        elif f=='lamp': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'lamp'); under(a[0],x+1,y+2.15,a[-1].strip('"'))
        elif f in('toggle','guarded'): x,y=num(a[1]),num(a[2]); part(a[0],x,y,'toggle_switch'); under(a[0],x+1,y+3.15,a[-1].strip('"'))
        elif f=='stop': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'button'); under(a[0],x+1.5,y+3.15,'STOP')
        elif f=='button': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'button'); under(a[0],x+1.5,y+3.15,a[5].strip('"'))
        elif f=='needle': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'needle_meter'); under(a[0],x+3,y+5.15,a[-1].strip('"'))
        elif f=='bar': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'bar_meter'); under(a[0],x+3,y+2.15,a[-1].strip('"'))
        elif f=='knob': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'knob'); under(a[0],x+2,y+4.15,a[-1].strip('"'))
        elif f=='nixie': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'nixie'); under(a[0],x+3,y+4.15,a[-1].strip('"'))
        elif f=='lever': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'analog_lever'); under(a[0],x+1.5,y+4.15,a[-1].strip('"'))
        elif f=='slider': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'slider_h'); under(a[0],x+4,y+1.65,a[-1].strip('"'))
        elif f=='big': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'large_button'); under(a[0],x+2.5,y+5.15,a[5].strip('"'))
        elif f=='latch': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'latching_button'); under(a[0],x+1.5,y+3.15,a[-1].strip('"'))
        elif f=='bigLamp': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'large_lamp'); under(a[0],x+2,y+4.15,a[-1].strip('"'))
        elif f=='vbar': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'bar_meter_v'); under(a[0],x+1,y+6.15,a[-1].strip('"'))
        elif f=='wheel': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'handwheel'); under(a[0],x+2.5,y+5.15,a[-1].strip('"'))
        elif f in('dial','scope'): x,y=num(a[1]),num(a[2]); part(a[0],x,y,'needle_meter'); under(a[0],x+3,y+5.15,a[-1].strip('"'))
        elif f=='key': x,y=num(a[1]),num(a[2]); part(a[0],x+0.5,y+0.5,'key_switch'); under(a[0],x+1.5,y+2.65,a[-1].strip('"'))
        elif f in('mushroom','bigStop'): x,y=num(a[1]),num(a[2]); part(a[0],x+0.5,y+0.5,'emergency_stop')
        elif f=='knife': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'knife_switch'); under(a[0],x+1.5,y+6.15,a[-1].strip('"'))
        elif f=='plunger': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'button'); under(a[0],x+1.5,y+3.15,a[-2].strip('"'))
        elif f=='selector': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'cx_selector'); under(a[0],x+3.5,y+7.15,a[-1].strip('"'))
        elif f=='throttle': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'cx_telegraph'); (under(a[0],x+3,y+6.15,a[-1].strip('"')) if a[-1].strip('"') else None)
        elif f=='beacon': x,y=num(a[1]),num(a[2]); part(a[0],x-0.25,y-0.25,'beacon'); under(a[0],x+1.25,y+2.9,a[-1].strip('"'))
        elif f=='counter': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'bar_meter'); under(a[0],x+3,y+2.15,a[-1].strip('"'))
        elif f in('graph','tank'):
            x,y,w,d=num(a[1]),num(a[2]),int(a[4]),int(a[5]); SZ[f+a[0]]=(w,d); part(a[0],x,y,f+a[0]); under(a[0],x+w/2,y+d+0.15,a[-1].strip('"'))
        elif f=='speaker': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'cx_speaker'); under(a[0],x+2,y+4.15,a[-1].strip('"'))
        elif f=='keypad': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'riftwalk:keypad')
        elif f=='startStop': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'start_stop'); under(a[0],x+1.5,y+5.15,a[-1].strip('"'))
        elif f=='pull': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'pull_handle'); under(a[0],x+1.5,y+3.15,a[-1].strip('"'))
        elif f=='segment':
            x,y,n=num(a[1]),num(a[2]),int(a[3]); SZ['seg'+a[0]]=(2*n+1,4); part(a[0],x,y,'seg'+a[0]); under(a[0],x+(2*n+1)/2,y+4.15,a[-1].strip('"'))
        elif f=='breaker': x,y=num(a[1]),num(a[2]); part(a[0],x,y,'riftwalk:breaker_handle'); under(a[0],x+1.5,y+5.15,a[-1].strip('"'))
        elif f=='strip':
            x,y,n=num(a[1]),num(a[2]),int(a[3]); w=0.5+2.5*n; SZ['strip%d'%n]=(w,4); part(a[0],x,y,'strip%d'%n); under(a[0],x+w/2,y+4.15,a[-1].strip('"'))
        elif f=='screen':
            x,y,n=num(a[1]),num(a[2]),int(a[3]); SZ['screen%d'%n]=(n,6); part(a[0],x,y,'screen%d'%n)
        else: print('??',f)
    bad=[]
    for n,x,y,w,d in R:
        if x<1-1e-6 or y<1-1e-6 or x+w>15+1e-6 or y+d>15+1e-6: bad.append(f'OUT {n}')
    for n,x,y,w,d,t in T:
        # text extent (label rect minus the 0.2 margins); the rect itself may be clamped by <=0.1 harmlessly
        if x+0.2<1-0.05 or x+w-0.2>15+0.05 or y+1>15+0.05: bad.append(f'TEXT OUT {n} {t} {x:.2f}..{x+w:.2f} y{y:.2f}')
    items=[(n,x,y,w,d) for n,x,y,w,d in R]+[(n+'_txt',x+0.2,y,w-0.4,1) for n,x,y,w,d,t in T]
    for i in range(len(items)):
        for j in range(i+1,len(items)):
            n,x,y,w,d=items[i]; m,x2,y2,w2,d2=items[j]
            if x<x2+w2-0.1 and x2<x+w-0.1 and y<y2+d2-0.05 and y2<y+d-0.05: bad.append(f'OVL {n} & {m}')
    print(f'{name:26s}', 'OK' if not bad else bad); allok&=not bad
    if len(sys.argv)>2 and name in sys.argv[2:]:
        g=[['.']*32 for _ in range(32)]
        for i,(n,x,y,w,d) in enumerate(R):
            ch=chr(65+i%26)
            for yy in range(int(y*2),int((y+d)*2)):
                for xx in range(int(x*2),int((x+w)*2)):
                    if 0<=yy<32 and 0<=xx<32: g[yy][xx]=ch if g[yy][xx]=='.' else '#'
        for n,x,y,w,d,t in T:
            for yy in range(int(y*2),int((y+1)*2)):
                for xx in range(int((x+0.2)*2),int((x+w-0.2)*2)):
                    if 0<=yy<32 and 0<=xx<32: g[yy][xx]='-' if g[yy][xx]=='.' else '#'
        print('\n'.join(''.join(r) for r in g)); print(' '.join(f'{chr(65+i%26)}={n}' for i,(n,*_) in enumerate(R)))
