"""
Z-Anatomy Blender 5.3.1 Headless Export Pipeline
Exports each anatomical system to GLB with organic PBR textures, smooth normals,
box-projected UVs, smart decimation, and preserved Z-Anatomy node/mesh names.

Usage:
  blender -b Startup.blend --python tools/blender_pipeline/export_z_anatomy.py -- \
    --gender male --system iskelet --out C:/temp_anatomy/export_raw --textures C:/temp_anatomy/textures
"""
import argparse
import json
import os
import sys
import bmesh
import bpy

SYSTEM_SPECS = {
    "iskelet": {
        "collections": ["1: Skeletal system"],
        "template": "bone",
        "decimate_ratio": 0.15,
    },
    "eklem": {
        "collections": ["3: Joints"],
        "template": "tendon",
        "decimate_ratio": 0.14,
    },
    "kas": {
        "collections": ["4: Muscular system"],
        "template": "muscle",
        "decimate_ratio": 0.10,
    },
    "dolasim": {
        "collections": ["5: Cardiovascular system"],
        "template": "organ",
        "decimate_ratio": 0.18,
    },
    "lenf": {
        "collections": ["6: Lymphoid organs"],
        "template": "organ",
        "decimate_ratio": 0.25,
    },
    "sinir": {
        "collections": ["7: Nervous system & Sense organs"],
        "template": "organ",
        "decimate_ratio": 0.18,
    },
    "ic-organlar": {
        "collections": ["8: Visceral systems"],
        "template": "organ",
        "decimate_ratio": 0.15,
    },
    "deri": {
        "collections": ["9: Regions of human body"],
        "template": "skin",
        "decimate_ratio": 0.25,
    },
}

SKIP_SUFFIXES = (".j", ".t", ".g", "-profile", ".profile")


def parse_args():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    parser = argparse.ArgumentParser()
    parser.add_argument("--blend", default="", help="Optional info label")
    parser.add_argument("--gender", choices=["male", "female"], default="male")
    parser.add_argument("--system", default="all", help="System key or 'all'")
    parser.add_argument("--out", default=r"C:\temp_anatomy\export_raw")
    parser.add_argument("--textures", default=r"C:\temp_anatomy\textures")
    parser.add_argument("--import-glb", default="", help="Re-process an existing GLB instead of blend collections")
    return parser.parse_args(argv)


def load_image(path):
    name = os.path.basename(path)
    if name in bpy.data.images:
        return bpy.data.images[name]
    img = bpy.data.images.load(path)
    img.colorspace_settings.name = "Non-Color"
    return img


def get_or_create_pbr_material(name, base_color, tex_dir, prefix, roughness_val, coat_weight=0.0, alpha=1.0):
    if name in bpy.data.materials:
        return bpy.data.materials[name]

    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()

    out_node = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    nt.links.new(bsdf.outputs["BSDF"], out_node.inputs["Surface"])

    bsdf.inputs["Base Color"].default_value = (*base_color, 1.0)
    if "Alpha" in bsdf.inputs:
        bsdf.inputs["Alpha"].default_value = alpha
    if alpha < 0.99:
        mat.blend_method = "BLEND" if hasattr(mat, "blend_method") else "OPAQUE"

    if "Coat Weight" in bsdf.inputs and coat_weight > 0.0:
        bsdf.inputs["Coat Weight"].default_value = coat_weight
        if "Coat Roughness" in bsdf.inputs:
            bsdf.inputs["Coat Roughness"].default_value = 0.15

    tex_coord = nt.nodes.new("ShaderNodeTexCoord")
    mapping = nt.nodes.new("ShaderNodeMapping")
    mapping.inputs["Scale"].default_value = (4.0, 4.0, 4.0)
    nt.links.new(tex_coord.outputs["UV"], mapping.inputs["Vector"])

    normal_path = os.path.join(tex_dir, f"{prefix}_normal.png")
    rough_path = os.path.join(tex_dir, f"{prefix}_roughness.png")

    if os.path.exists(normal_path):
        tex_n = nt.nodes.new("ShaderNodeTexImage")
        tex_n.image = load_image(normal_path)
        nmap = nt.nodes.new("ShaderNodeNormalMap")
        nmap.inputs["Strength"].default_value = 0.65
        nt.links.new(mapping.outputs["Vector"], tex_n.inputs["Vector"])
        nt.links.new(tex_n.outputs["Color"], nmap.inputs["Color"])
        nt.links.new(nmap.outputs["Normal"], bsdf.inputs["Normal"])

    if os.path.exists(rough_path):
        tex_r = nt.nodes.new("ShaderNodeTexImage")
        tex_r.image = load_image(rough_path)
        nt.links.new(mapping.outputs["Vector"], tex_r.inputs["Vector"])
        nt.links.new(tex_r.outputs["Color"], bsdf.inputs["Roughness"])
    else:
        bsdf.inputs["Roughness"].default_value = roughness_val

    return mat


def resolve_material_for_object(obj_name, system_key, template, tex_dir):
    lower = obj_name.lower()
    if template == "bone":
        return get_or_create_pbr_material("Mat_Bone_PBR", (0.86, 0.82, 0.74), tex_dir, "bone", 0.72, 0.0)
    if template == "muscle":
        return get_or_create_pbr_material("Mat_Muscle_PBR", (0.58, 0.16, 0.14), tex_dir, "muscle", 0.42, 0.15)
    if template == "tendon":
        return get_or_create_pbr_material("Mat_Tendon_PBR", (0.82, 0.80, 0.75), tex_dir, "tendon", 0.50, 0.0)
    if template == "skin":
        return get_or_create_pbr_material("Mat_Skin_PBR", (0.76, 0.58, 0.48), tex_dir, "organ", 0.55, 0.0, alpha=0.35)

    # Organ / vessel / nerve / lymph sub-colors
    if system_key == "dolasim":
        if any(k in lower for k in ("vein", "vena", "venous", "sinus", "azygos", "jugular", "saphen", "cava")):
            return get_or_create_pbr_material("Mat_Vein_PBR", (0.14, 0.28, 0.62), tex_dir, "organ", 0.25, 0.35)
        return get_or_create_pbr_material("Mat_Artery_PBR", (0.72, 0.12, 0.14), tex_dir, "organ", 0.25, 0.35)
    if system_key == "sinir":
        return get_or_create_pbr_material("Mat_Nerve_PBR", (0.85, 0.72, 0.24), tex_dir, "organ", 0.25, 0.35)
    if system_key == "lenf":
        return get_or_create_pbr_material("Mat_Lymph_PBR", (0.24, 0.62, 0.36), tex_dir, "organ", 0.25, 0.35)
    return get_or_create_pbr_material("Mat_Organ_PBR", (0.66, 0.28, 0.26), tex_dir, "organ", 0.25, 0.35)


def ensure_box_uvs(mesh):
    if mesh.uv_layers:
        return
    bm = bmesh.new()
    bm.from_mesh(mesh)
    uv_layer = bm.loops.layers.uv.new("UVMap")
    for face in bm.faces:
        n = face.normal
        ax, ay, az = abs(n.x), abs(n.y), abs(n.z)
        for loop in face.loops:
            co = loop.vert.co
            if az >= ax and az >= ay:
                u, v = co.x, co.y
            elif ax >= ay and ax >= az:
                u, v = co.y, co.z
            else:
                u, v = co.x, co.z
            loop[uv_layer].uv = (u * 2.0, v * 2.0)
    bm.to_mesh(mesh)
    bm.free()


def collect_system_objects(collection_names):
    seen = set()
    objs = []
    for cname in collection_names:
        col = bpy.data.collections.get(cname)
        if not col:
            continue
        for obj in col.all_objects:
            if obj.name in seen:
                continue
            if obj.type not in ("MESH", "CURVE"):
                continue
            if obj.name.lower().endswith(SKIP_SUFFIXES):
                continue
            seen.add(obj.name)
            objs.append(obj)
    return objs


def prepare_and_export(objs, system_key, spec, out_glb, tex_dir):
    bpy.ops.object.select_all(action="DESELECT")

    # Convert CURVE objects to MESH preserving exact object names (clamp resolution first)
    curves = [o for o in objs if o.type == "CURVE"]
    if curves:
        for c in curves:
            if hasattr(c.data, "resolution_u"):
                c.data.resolution_u = min(c.data.resolution_u, 4)
            if hasattr(c.data, "bevel_resolution"):
                c.data.bevel_resolution = min(c.data.bevel_resolution, 1)
            c.hide_viewport = False
            c.hide_set(False)
            c.select_set(True)
        bpy.context.view_layer.objects.active = curves[0]
        bpy.ops.object.convert(target="MESH")
        bpy.ops.object.select_all(action="DESELECT")

    meshes = [o for o in objs if o.type == "MESH" and len(o.data.polygons) > 0]
    total_src_tris = 0
    decimate_ratio = spec["decimate_ratio"]

    for obj in meshes:
        obj.hide_viewport = False
        obj.hide_set(False)
        obj.select_set(True)

        # Shade Smooth (Blender 5.x compatible)
        for poly in obj.data.polygons:
            poly.use_smooth = True

        # Ensure UVs exist before attaching textured PBR material
        ensure_box_uvs(obj.data)

        # Assign organic PBR material
        mat = resolve_material_for_object(obj.name, system_key, spec["template"], tex_dir)
        obj.data.materials.clear()
        obj.data.materials.append(mat)

        poly_count = len(obj.data.polygons)
        total_src_tris += sum(max(0, len(p.vertices) - 2) for p in obj.data.polygons)

        # Smart Decimate: preserve small delicate structures (<= 600 polys)
        if decimate_ratio < 0.99 and poly_count > 600:
            mod = obj.modifiers.new(name="AnatomiaDecimate", type="DECIMATE")
            mod.ratio = decimate_ratio

        # Weighted Normal for clean smooth shading on organic forms
        if poly_count > 12 and "AnatomiaWN" not in obj.modifiers:
            wn = obj.modifiers.new(name="AnatomiaWN", type="WEIGHTED_NORMAL")
            wn.keep_sharp = False

    if not meshes:
        print(f"[WARN] No meshes for {system_key}")
        return {"system": system_key, "meshes": 0, "src_tris": 0, "out_bytes": 0}

    bpy.context.view_layer.objects.active = meshes[0]
    os.makedirs(os.path.dirname(out_glb), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=out_glb,
        export_format="GLB",
        use_selection=True,
        export_apply=True,
        export_yup=True,
        export_normals=True,
        export_tangents=True,
        export_materials="EXPORT",
        export_texcoords=True,
        export_image_format="AUTO",
    )
    out_bytes = os.path.getsize(out_glb) if os.path.exists(out_glb) else 0
    print(f"[EXPORT] {system_key} -> {out_glb} | meshes={len(meshes)} src_tris={total_src_tris} bytes={out_bytes}")
    return {
        "system": system_key,
        "meshes": len(meshes),
        "src_tris": total_src_tris,
        "out_bytes": out_bytes,
    }


def main():
    args = parse_args()

    if args.import_glb:
        bpy.ops.wm.read_factory_settings(use_empty=True)
        bpy.ops.import_scene.gltf(filepath=args.import_glb)
        sys_key = args.system
        spec = dict(SYSTEM_SPECS[sys_key], decimate_ratio=0.35 if sys_key != "kas" else 0.75)
        objs = [o for o in bpy.data.objects if o.type == "MESH"]
        out_glb = os.path.join(args.out, args.gender, f"{sys_key}.glb")
        prepare_and_export(objs, sys_key, spec, out_glb, args.textures)
        return

    systems = list(SYSTEM_SPECS.keys()) if args.system == "all" else [args.system]
    reports = []
    for sys_key in systems:
        spec = SYSTEM_SPECS[sys_key]
        objs = collect_system_objects(spec["collections"])
        out_glb = os.path.join(args.out, args.gender, f"{sys_key}.glb")
        reports.append(prepare_and_export(objs, sys_key, spec, out_glb, args.textures))

    rep_path = os.path.join(args.out, args.gender, f"report_{args.system}.json")
    os.makedirs(os.path.dirname(rep_path), exist_ok=True)
    with open(rep_path, "w", encoding="utf-8") as f:
        json.dump(reports, f, indent=2)


if __name__ == "__main__":
    main()
