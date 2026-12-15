"""
Rift Walk machine models -> Blender.

Loads a machine model (assets/riftwalk/machine/*.json: a tree of nodes, each with pos/rot and boxes
[cx, cy, cz, w, h, d, rx, ry, rz, material, order?, hiddenFaceMask?]) and rebuilds it in Blender exactly the
way MachineModel.buildMesh/bakeMeshes and the renderers' drawNode do: node = translate(pos) * rotXYZ(rot),
box = translate(c) * rotXYZ(r) * scale(w, h, d), faces tiled once per block (four times on thin boxes)
from a 4 x 8 tile atlas. Materials at or past glow_from (except 15, glass) are emissive, as in game.

Usage, with the bpy module (pip install bpy) or inside Blender:
  python3 machine_blend.py MODEL.json ATLAS.png OUT_PREFIX [--views iso,iso2,front,side,back,top,low] [--mc]
                           [--close "x,y,z,dist,yawdeg,pitchdeg;..."] [--blend] [--res 1100] [--samples 48]
  blender -b -P machine_blend.py -- MODEL.json ATLAS.png OUT_PREFIX --views none --blend
  --glb also exports OUT_PREFIX.glb, which any Blender (File > Import > glTF) can open.
  --mc renders with Minecraft-style flat face shading instead of lit materials; --blend also saves OUT_PREFIX.blend
  with the atlas packed in. For vanilla block models pass "blocks:a.json@0,0,0+b.json@0,1,0" as MODEL and the
  assets/riftwalk folder as ATLAS.
"""
import json, math, os, sys, argparse
import bpy
from mathutils import Matrix, Vector

TILE_U, TILE_V = 0.25, 0.125
# faces: normal, then four corners (v0, v1 = v0 + down edge, v2, v3 = v0 + across edge), same order as MachineModel.FACES
FACES = [
    (0, 1, 0, -.5, .5, -.5, -.5, .5, .5, .5, .5, .5, .5, .5, -.5),
    (0, -1, 0, -.5, -.5, .5, -.5, -.5, -.5, .5, -.5, -.5, .5, -.5, .5),
    (0, 0, -1, .5, .5, -.5, .5, -.5, -.5, -.5, -.5, -.5, -.5, .5, -.5),
    (0, 0, 1, -.5, .5, .5, -.5, -.5, .5, .5, -.5, .5, .5, .5, .5),
    (-1, 0, 0, -.5, .5, -.5, -.5, -.5, -.5, -.5, -.5, .5, -.5, .5, .5),
    (1, 0, 0, .5, .5, .5, .5, -.5, .5, .5, -.5, -.5, .5, .5, -.5),
]

def axis(v):
    return 0 if abs(v[0]) > .5 else (1 if abs(v[1]) > .5 else 2)

def box_quads(w, h, d, mat, mask):
    """Unit-box quads with atlas UVs, as MachineModel.buildMesh (not coarse)."""
    size = (w, h, d)
    u0, v0 = (mat % 4) * TILE_U, (mat // 4) * TILE_V
    out = []
    for fi, F in enumerate(FACES):
        if mask & (1 << fi):
            continue
        p0 = (F[3], F[4], F[5])
        down = (F[6] - F[3], F[7] - F[4], F[8] - F[5])
        across = (F[12] - F[3], F[13] - F[4], F[14] - F[5])
        a_len, d_len = size[axis(across)], size[axis(down)]
        step = 4.0 if min(a_len, d_len) < .5 else 1.0
        na = max(1, math.ceil(a_len / step - .001))
        nd = max(1, math.ceil(d_len / step - .001))
        du = min(1.0, a_len / na) * TILE_U - .004
        dv = min(1.0, d_len / nd) * TILE_V - .004
        for i in range(na):
            for j in range(nd):
                s0, s1, t0, t1 = i / na, (i + 1) / na, j / nd, (j + 1) / nd
                corners = [(s0, t0, 0, 0), (s0, t1, 0, 1), (s1, t1, 1, 1), (s1, t0, 1, 0)]
                q = []
                for s, t, cu, cv in corners:
                    pos = tuple(p0[k] + across[k] * s + down[k] * t for k in range(3))
                    uv = (u0 + .002 + du * cu, v0 + .002 + dv * cv)
                    q.append((pos, uv))
                out.append((q, (F[0], F[1], F[2])))
    return out

def rot_xyz(rx, ry, rz):
    # JOML rotationXYZ / rotateXYZ: R = Rx * Ry * Rz
    return Matrix.Rotation(rx, 4, 'X') @ Matrix.Rotation(ry, 4, 'Y') @ Matrix.Rotation(rz, 4, 'Z')

OFFSETS = {}

def collect(node, parent, out, show_wreck=False, addons=None, path="root"):
    if node.get('show') == 'wreck' and not show_wreck:
        return
    for key in ('show', 'hide'):
        v = node.get(key, '')
        if v.startswith('addon:'):
            on = addons is not None and v[6:] in addons
            if (key == 'show') != on:
                return
    p = node['pos']; r = node['rot']
    M = parent @ Matrix.Translation(Vector(p)) @ rot_xyz(*r)
    off = OFFSETS.get(node.get('name'))
    if off:
        # a baked clip pose (clip_author.py), applied exactly as the game does: translate, then rotate, in local space
        M = M @ Matrix.Translation(Vector(off[:3])) @ rot_xyz(*off[3:6])
    for bi, b in enumerate(node['boxes']):
        cx, cy, cz, w, h, d, rx, ry, rz, mat = b[:10]
        mask = int(b[11]) if len(b) > 11 else 0
        BM = M @ Matrix.Translation(Vector((cx, cy, cz))) @ rot_xyz(rx, ry, rz) @ Matrix.Diagonal((w, h, d, 1))
        out.append((BM, w, h, d, int(mat), mask, path, bi))
    for ci, c in enumerate(node['children']):
        collect(c, M, out, show_wreck, addons, f"{path}/{ci}")

# Minecraft is Y-up; Blender is Z-up. Map (x, y, z)mc -> (x, -z, y)blender.
MC2BL = Matrix(((1, 0, 0, 0), (0, 0, -1, 0), (0, 1, 0, 0), (0, 0, 0, 1)))

def build_mesh(model, name="machine", addons=None):
    boxes = []
    collect(model['root'], Matrix.Identity(4), boxes, addons=addons)
    verts, faces, uvs, mats = [], [], [], []
    for BM, w, h, d, mat, mask, path, bi in boxes:
        T = MC2BL @ BM
        for q, n in box_quads(w, h, d, mat, mask):
            base = len(verts)
            for pos, uv in q:
                verts.append(T @ Vector(pos))
                uvs.append((uv[0], 1.0 - uv[1]))
            faces.append((base, base + 1, base + 2, base + 3))
            mats.append(mat)
    me = bpy.data.meshes.new(name)
    me.from_pydata([tuple(v) for v in verts], [], faces)
    uvl = me.uv_layers.new(name="UV")
    for li, loop in enumerate(me.loops):
        uvl.data[li].uv = uvs[loop.vertex_index]
    me.polygons.foreach_set("material_index", mats)
    me.update()
    ob = bpy.data.objects.new(name, me)
    bpy.context.scene.collection.objects.link(ob)
    return ob, len(boxes)

GLOW_TINT = {10: (0.55, 0.85, 1.0), 11: (1, 1, 1), 12: (1.0, 0.7, 0.3), 13: (0.4, 0.9, 1.0), 14: (1.0, 0.25, 0.2)}

def make_mc_materials(ob, atlas_path, glow_from, nonglow=(15, 18, 20)):
    """Minecraft-like look: unlit texture times per-face shade (top 1.0, sides 0.8/0.6, bottom 0.5)."""
    img = bpy.data.images.load(atlas_path)
    for m in range(32):
        mat = bpy.data.materials.new(f"mc{m}")
        mat.use_nodes = True
        nt = mat.node_tree; ns = nt.nodes
        for n in list(ns):
            ns.remove(n)
        out = ns.new('ShaderNodeOutputMaterial')
        tex = ns.new('ShaderNodeTexImage'); tex.image = img; tex.interpolation = 'Closest'
        geo = ns.new('ShaderNodeNewGeometry')
        sep = ns.new('ShaderNodeSeparateXYZ'); nt.links.new(geo.outputs['Normal'], sep.inputs[0])
        # shade = 0.7 + 0.3*Nz - 0.1*|Nx| (Nz up in Blender); bottom faces 0.4
        ax = ns.new('ShaderNodeMath'); ax.operation = 'ABSOLUTE'; nt.links.new(sep.outputs['X'], ax.inputs[0])
        a1 = ns.new('ShaderNodeMath'); a1.operation = 'MULTIPLY_ADD'; nt.links.new(sep.outputs['Z'], a1.inputs[0]); a1.inputs[1].default_value = 0.3; a1.inputs[2].default_value = 0.7
        a2 = ns.new('ShaderNodeMath'); a2.operation = 'MULTIPLY_ADD'; nt.links.new(ax.outputs[0], a2.inputs[0]); a2.inputs[1].default_value = -0.12; nt.links.new(a1.outputs[0], a2.inputs[2])
        glow = m >= glow_from and m not in nonglow and m < 21
        mix = ns.new('ShaderNodeMix'); mix.data_type = 'RGBA'; mix.blend_type = 'MULTIPLY'; mix.inputs['Factor'].default_value = 0.0 if glow else 1.0
        nt.links.new(tex.outputs['Color'], mix.inputs['A'])
        comb = ns.new('ShaderNodeCombineXYZ')
        for k in 'XYZ':
            nt.links.new(a2.outputs[0], comb.inputs[k])
        nt.links.new(comb.outputs[0], mix.inputs['B'])
        em = ns.new('ShaderNodeEmission'); nt.links.new(mix.outputs['Result'], em.inputs['Color']); em.inputs['Strength'].default_value = 1.0
        tr = ns.new('ShaderNodeBsdfTransparent')
        mx = ns.new('ShaderNodeMixShader'); nt.links.new(tex.outputs['Alpha'], mx.inputs[0])
        nt.links.new(tr.outputs[0], mx.inputs[1]); nt.links.new(em.outputs[0], mx.inputs[2])
        nt.links.new(mx.outputs[0], out.inputs['Surface'])
        ob.data.materials.append(mat)

def make_materials(ob, atlas_path, glow_from, glow_strength=6.0):
    img = bpy.data.images.load(atlas_path)
    for m in range(32):
        mat = bpy.data.materials.new(f"mat{m}")
        mat.use_nodes = True
        nt = mat.node_tree; ns = nt.nodes
        for n in list(ns):
            ns.remove(n)
        out = ns.new('ShaderNodeOutputMaterial')
        tex = ns.new('ShaderNodeTexImage'); tex.image = img; tex.interpolation = 'Closest'
        bsdf = ns.new('ShaderNodeBsdfPrincipled')
        nt.links.new(tex.outputs['Color'], bsdf.inputs['Base Color'])
        nt.links.new(tex.outputs['Alpha'], bsdf.inputs['Alpha'])
        metal = m in (0, 2, 3, 4, 7)
        bsdf.inputs['Metallic'].default_value = 0.55 if metal else 0.0
        bsdf.inputs['Roughness'].default_value = 0.3 if m == 7 else (0.55 if metal else 0.8)
        if m >= glow_from and m not in (15, 18, 20) and m < 21:
            nt.links.new(tex.outputs['Color'], bsdf.inputs['Emission Color'])
            bsdf.inputs['Emission Strength'].default_value = glow_strength
        if m == 15:
            bsdf.inputs['Transmission Weight'].default_value = 0.6
            bsdf.inputs['Roughness'].default_value = 0.05
        nt.links.new(bsdf.outputs['BSDF'], out.inputs['Surface'])
        ob.data.materials.append(mat)

def setup_scene(res, samples, night=False):
    sc = bpy.context.scene
    for o in list(bpy.data.objects):
        bpy.data.objects.remove(o, do_unlink=True)
    sc.render.engine = 'CYCLES'
    sc.cycles.device = 'CPU'
    sc.cycles.samples = samples
    sc.cycles.use_denoising = True
    sc.render.resolution_x = res
    sc.render.resolution_y = int(res * 0.75)
    sc.render.film_transparent = False
    sc.view_settings.view_transform = 'AgX'
    sc.view_settings.look = 'AgX - Medium High Contrast'
    w = sc.world or bpy.data.worlds.new("w"); sc.world = w
    w.use_nodes = True
    bg = w.node_tree.nodes.get('Background')
    bg.inputs['Color'].default_value = (0.02, 0.025, 0.05, 1) if night else (0.42, 0.52, 0.68, 1)
    bg.inputs['Strength'].default_value = 0.6 if night else 0.9
    sun = bpy.data.lights.new("sun", 'SUN'); sun.energy = 0.6 if night else 3.2; sun.angle = math.radians(4)
    so = bpy.data.objects.new("sun", sun); sc.collection.objects.link(so)
    so.rotation_euler = (math.radians(48), math.radians(8), math.radians(35))
    # ground
    me = bpy.data.meshes.new("ground")
    s = 400
    me.from_pydata([(-s, -s, 0), (s, -s, 0), (s, s, 0), (-s, s, 0)], [], [(0, 1, 2, 3)])
    g = bpy.data.objects.new("ground", me); sc.collection.objects.link(g)
    gm = bpy.data.materials.new("groundmat"); gm.use_nodes = True
    gb = gm.node_tree.nodes.get('Principled BSDF')
    gb.inputs['Base Color'].default_value = (0.16, 0.2, 0.12, 1) if not night else (0.05, 0.06, 0.05, 1)
    gb.inputs['Roughness'].default_value = 0.95
    g.data.materials.append(gm)
    return sc

def camera(sc, target, dist, yaw, pitch, lens=50, ortho=None):
    cam = bpy.data.cameras.new("cam"); cam.lens = lens; cam.clip_end = 5000
    if ortho:
        cam.type = 'ORTHO'; cam.ortho_scale = ortho
    co = bpy.data.objects.new("cam", cam); sc.collection.objects.link(co)
    t = Vector(target)
    d = Vector((math.cos(pitch) * math.sin(yaw), -math.cos(pitch) * math.cos(yaw), math.sin(pitch)))
    co.location = t + d * dist
    co.rotation_euler = (t - co.location).to_track_quat('-Z', 'Y').to_euler()
    sc.camera = co
    return co

def bounds(ob):
    vs = [ob.matrix_world @ Vector(c) for c in ob.bound_box]
    lo = Vector((min(v.x for v in vs), min(v.y for v in vs), min(v.z for v in vs)))
    hi = Vector((max(v.x for v in vs), max(v.y for v in vs), max(v.z for v in vs)))
    return lo, hi

def render_views(ob, out, views, extra_close=None):
    sc = bpy.context.scene
    lo, hi = bounds(ob)
    c = (lo + hi) / 2
    size = max(max(hi - lo), 0.5)
    plans = {
        'front': (0.0, 0.12, 1.0), 'side': (math.pi / 2, 0.12, 1.0), 'back': (math.pi, 0.12, 1.0),
        'iso': (math.radians(35), math.radians(28), 1.0), 'iso2': (math.radians(215), math.radians(22), 1.0),
        'top': (0.0, math.radians(80), 1.0), 'low': (math.radians(20), math.radians(-6), 0.75),
    }
    done = []
    for v in views:
        if v not in plans:
            continue
        yaw, pitch, k = plans[v]
        tgt = (c.x, c.y, c.z if v != 'low' else lo.z + (hi.z - lo.z) * 0.35)
        camera(sc, tgt, size * 2.1 * k, yaw, pitch, lens=50)
        sc.render.filepath = f"{out}_{v}.png"
        bpy.ops.render.render(write_still=True)
        done.append(sc.render.filepath)
    for i, (tgt, dist, yaw, pitch) in enumerate(extra_close or []):
        camera(sc, tgt, dist, yaw, pitch, lens=40)
        sc.render.filepath = f"{out}_close{i}.png"
        bpy.ops.render.render(write_still=True)
        done.append(sc.render.filepath)
    return done

# ------------------------------------------------------------------ vanilla block models

def block_faces(fr, to):
    x1, y1, z1 = fr; x2, y2, z2 = to
    return {
        'north': [(x2, y2, z1), (x2, y1, z1), (x1, y1, z1), (x1, y2, z1)],
        'south': [(x1, y2, z2), (x1, y1, z2), (x2, y1, z2), (x2, y2, z2)],
        'west': [(x1, y2, z1), (x1, y1, z1), (x1, y1, z2), (x1, y2, z2)],
        'east': [(x2, y2, z2), (x2, y1, z2), (x2, y1, z1), (x2, y2, z1)],
        'up': [(x1, y2, z1), (x1, y2, z2), (x2, y2, z2), (x2, y2, z1)],
        'down': [(x1, y1, z2), (x1, y1, z1), (x2, y1, z1), (x2, y1, z2)],
    }

def default_uv(face, fr, to):
    x1, y1, z1 = fr; x2, y2, z2 = to
    return {'down': (x1, 16 - z2, x2, 16 - z1), 'up': (x1, z1, x2, z2), 'north': (16 - x2, 16 - y2, 16 - x1, 16 - y1),
            'south': (x1, 16 - y2, x2, 16 - y1), 'west': (z1, 16 - y2, z2, 16 - y1), 'east': (16 - z2, 16 - y2, 16 - z1, 16 - y1)}[face]

def load_block(path, assets):
    d = json.load(open(path))
    tex = dict(d.get('textures', {}))
    if 'parent' in d and 'elements' not in d:
        pass
    def resolve(ref):
        seen = 0
        while ref.startswith('#') and seen < 8:
            ref = tex.get(ref[1:], ref); seen += 1
        ns, name = ref.split(':') if ':' in ref else ('minecraft', ref)
        return os.path.join(assets, '..', ns, 'textures', name + '.png')
    return d, resolve

def build_blocks(specs, assets, name="block"):
    """specs: list of (model path, (dx, dy, dz) block offset)."""
    verts, faces, uvs, mats, matnames = [], [], [], [], []
    for path, off in specs:
        d, resolve = load_block(path, assets)
        for e in d.get('elements', []):
            fr, to = e['from'], e['to']
            R = Matrix.Identity(4)
            if 'rotation' in e:
                r = e['rotation']; o = Vector(r['origin'])
                R = Matrix.Translation(o) @ Matrix.Rotation(math.radians(r['angle']), 4, r['axis'].upper()) @ Matrix.Translation(-o)
            corners = block_faces(fr, to)
            for fname, f in e['faces'].items():
                tpath = os.path.normpath(resolve(f['texture']))
                if tpath not in matnames:
                    matnames.append(tpath)
                u1, v1, u2, v2 = f.get('uv', default_uv(fname, fr, to))
                uvq = [(u1, v1), (u1, v2), (u2, v2), (u2, v1)]
                base = len(verts)
                for (c, (u, v)) in zip(corners[fname], uvq):
                    p = R @ Vector(c)
                    p = Vector((p.x / 16 + off[0], p.y / 16 + off[1], p.z / 16 + off[2]))
                    verts.append(MC2BL @ p)
                    uvs.append((u / 16, 1 - v / 16))
                faces.append((base, base + 1, base + 2, base + 3))
                mats.append(matnames.index(tpath))
    me = bpy.data.meshes.new(name)
    me.from_pydata([tuple(v) for v in verts], [], faces)
    uvl = me.uv_layers.new(name="UV")
    for li, loop in enumerate(me.loops):
        uvl.data[li].uv = uvs[loop.vertex_index]
    me.polygons.foreach_set("material_index", mats)
    me.update()
    ob = bpy.data.objects.new(name, me)
    bpy.context.scene.collection.objects.link(ob)
    return ob, matnames

def block_materials(ob, matnames, mc=True, glow=()):
    for tp in matnames:
        mat = bpy.data.materials.new(os.path.basename(tp))
        mat.use_nodes = True
        nt = mat.node_tree; ns = nt.nodes
        for n in list(ns):
            ns.remove(n)
        out = ns.new('ShaderNodeOutputMaterial')
        tex = ns.new('ShaderNodeTexImage'); tex.image = bpy.data.images.load(tp); tex.interpolation = 'Closest'
        lit = any(g in os.path.basename(tp) for g in glow)
        if mc:
            geo = ns.new('ShaderNodeNewGeometry')
            sep = ns.new('ShaderNodeSeparateXYZ'); nt.links.new(geo.outputs['Normal'], sep.inputs[0])
            ax = ns.new('ShaderNodeMath'); ax.operation = 'ABSOLUTE'; nt.links.new(sep.outputs['X'], ax.inputs[0])
            a1 = ns.new('ShaderNodeMath'); a1.operation = 'MULTIPLY_ADD'; nt.links.new(sep.outputs['Z'], a1.inputs[0]); a1.inputs[1].default_value = 0.3; a1.inputs[2].default_value = 0.7
            a2 = ns.new('ShaderNodeMath'); a2.operation = 'MULTIPLY_ADD'; nt.links.new(ax.outputs[0], a2.inputs[0]); a2.inputs[1].default_value = -0.12; nt.links.new(a1.outputs[0], a2.inputs[2])
            mix = ns.new('ShaderNodeMix'); mix.data_type = 'RGBA'; mix.blend_type = 'MULTIPLY'; mix.inputs['Factor'].default_value = 0.0 if lit else 1.0
            nt.links.new(tex.outputs['Color'], mix.inputs['A'])
            comb = ns.new('ShaderNodeCombineXYZ')
            for k in 'XYZ':
                nt.links.new(a2.outputs[0], comb.inputs[k])
            nt.links.new(comb.outputs[0], mix.inputs['B'])
            em = ns.new('ShaderNodeEmission'); nt.links.new(mix.outputs['Result'], em.inputs['Color'])
            sh = em
        else:
            sh = ns.new('ShaderNodeBsdfPrincipled'); nt.links.new(tex.outputs['Color'], sh.inputs['Base Color'])
            if lit:
                nt.links.new(tex.outputs['Color'], sh.inputs['Emission Color']); sh.inputs['Emission Strength'].default_value = 4
        tr = ns.new('ShaderNodeBsdfTransparent')
        mx = ns.new('ShaderNodeMixShader'); nt.links.new(tex.outputs['Alpha'], mx.inputs[0])
        nt.links.new(tr.outputs[0], mx.inputs[1]); nt.links.new(sh.outputs[0], mx.inputs[2])
        nt.links.new(mx.outputs[0], out.inputs['Surface'])
        ob.data.materials.append(mat)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('model'); ap.add_argument('atlas'); ap.add_argument('out')
    ap.add_argument('--views', default='iso,front,side,top')
    ap.add_argument('--res', type=int, default=1100)
    ap.add_argument('--samples', type=int, default=48)
    ap.add_argument('--night', action='store_true')
    ap.add_argument('--blend', action='store_true')
    ap.add_argument('--mc', action='store_true', help='flat Minecraft-style shading')
    ap.add_argument('--glb', action='store_true', help='also export OUT_PREFIX.glb (opens in any Blender version)')
    ap.add_argument('--close', default='', help='semicolon list of x,y,z,dist,yawdeg,pitchdeg in MC coords')
    ap.add_argument('--keys', default='', help='comma list of addon/state keys to treat as present (show/hide nodes)')
    ap.add_argument('--clip', default='', help='clip name to pose: renders one image per frame in --clipframes')
    ap.add_argument('--clipframes', default='0')
    ap.add_argument('--glow', default='beacon,cyan,amber,green,red,readout,scope', help='block mode: emissive texture name parts')
    argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:]
    a = ap.parse_args(argv)
    sc = setup_scene(a.res, a.samples, a.night)
    if a.model.startswith('blocks:'):
        # blocks:path1@dx,dy,dz+path2@dx,dy,dz ; atlas arg is the assets/<ns> folder
        specs = []
        for part in a.model[7:].split('+'):
            path, off = part.split('@')
            specs.append((path, tuple(float(x) for x in off.split(','))))
        ob, names = build_blocks(specs, os.path.abspath(a.atlas))
        block_materials(ob, names, a.mc, tuple(a.glow.split(',')))
        print(f"{len(ob.data.polygons)} quads, {len(names)} textures")
    else:
        model = json.load(open(a.model))
        ob, n = build_mesh(model, os.path.basename(a.model).split('.')[0], addons=set(k for k in a.keys.split(',') if k))
        (make_mc_materials if a.mc else make_materials)(ob, os.path.abspath(a.atlas), model.get('glow_from', 10))
        print(f"{n} boxes, {len(ob.data.polygons)} quads")
    closes = []
    for spec in filter(None, a.close.split(';')):
        x, y, z, dist, yaw, pitch = map(float, spec.split(','))
        p = MC2BL @ Vector((x, y, z))
        closes.append(((p.x, p.y, p.z), dist, math.radians(yaw), math.radians(pitch)))
    if a.glb:
        for o in list(bpy.data.objects):
            o.select_set(o.type == 'MESH' and o.name != 'ground')
        bpy.ops.export_scene.gltf(filepath=os.path.abspath(a.out + '.glb'), export_format='GLB', use_selection=True)
    if a.blend:
        bpy.ops.file.pack_all()
        bpy.ops.wm.save_as_mainfile(filepath=os.path.abspath(a.out + '.blend'))
    if a.clip and not a.model.startswith('blocks:'):
        # pose the model at each requested clip frame and render the close views for each (QC contact sheets)
        clip = model['clips'][a.clip]
        for fr in [int(x) for x in a.clipframes.split(',')]:
            OFFSETS.clear()
            for name, data in clip['tracks'].items():
                OFFSETS[name] = data[fr * 6:fr * 6 + 6]
            bpy.data.objects.remove(ob, do_unlink=True)
            ob, n = build_mesh(model, os.path.basename(a.model).split('.')[0], addons=set(k for k in a.keys.split(',') if k))
            (make_mc_materials if a.mc else make_materials)(ob, os.path.abspath(a.atlas), model.get('glow_from', 10))
            for f in render_views(ob, a.out + '_f%03d' % fr, a.views.split(','), closes):
                print("wrote", f)
        return
    for f in render_views(ob, a.out, a.views.split(','), closes):
        print("wrote", f)

if __name__ == '__main__':
    main()
