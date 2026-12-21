import json,os,sys
MC='/home/claude/client/mc'; GAME='/home/claude/client/game'
nf=json.load(open(f'{MC}/versions/neoforge-21.1.265/neoforge-21.1.265.json')); va=json.load(open(f'{MC}/versions/1.21.1/1.21.1.json'))
def libs(j):
    out=[]
    for l in j['libraries']:
        ok=True
        for r in l.get('rules',[]):
            osn=r.get('os',{}).get('name')
            if r['action']=='allow' and osn and osn!='linux': ok=False
        a=l.get('downloads',{}).get('artifact')
        if ok and a: out.append(f"{MC}/libraries/{a['path']}")
    return out
cp=libs(nf)+libs(va)+[f'{MC}/versions/neoforge-21.1.265/neoforge-21.1.265.jar']
seen=set(); cp=[c for c in cp if not (c in seen or seen.add(c))]
missing=[c for c in cp if not os.path.exists(c)]
sub={'${library_directory}':f'{MC}/libraries','${classpath_separator}':':','${version_name}':'neoforge-21.1.265','${natives_directory}':f'{GAME}/natives','${launcher_name}':'rw','${launcher_version}':'1','${classpath}':':'.join(cp),
     '${auth_player_name}':sys.argv[1] if len(sys.argv)>1 else 'Tester','${game_directory}':GAME,'${assets_root}':f'{MC}/assets','${assets_index_name}':va['assetIndex']['id'],'${auth_uuid}':'00000000-0000-0000-0000-000000000001','${auth_access_token}':'0',
     '${clientid}':'0','${auth_xuid}':'0','${user_type}':'legacy','${version_type}':'release','${resolution_width}':'854','${resolution_height}':'480'}
def args(lst):
    out=[]
    for a in lst:
        if isinstance(a,str):
            for k,v in sub.items(): a=a.replace(k,v)
            out.append(a)
    return out
jvm=args(va['arguments']['jvm'])+args(nf['arguments'].get('jvm',[]))
game=args(va['arguments']['game'])+args(nf['arguments'].get('game',[]))
extra=sys.argv[2:]
print('missing',len(missing),missing[:3],file=sys.stderr)
cmd=['java','-Xmx3200m','-Xms1g','-Dorg.lwjgl.util.NoChecks=false']+jvm+[nf['mainClass']]+game+['--width','854','--height','480']+extra
open('/home/claude/client/cmd.json','w').write(json.dumps(cmd))
print(len(cmd), nf['mainClass'])
