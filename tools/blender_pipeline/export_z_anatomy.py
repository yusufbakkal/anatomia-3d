"""
Z-Anatomy / HuBMAP Blender 4.x Headless Export Pipeline
Supports both male and female source .blend files and emits exact ModelAssetProvider filenames.

Usage:
  blender --background Startup.blend --python tools/blender_pipeline/export_z_anatomy.py -- --gender male --out build_assets
  blender --background FemaleAtlas.blend --python tools/blender_pipeline/export_z_anatomy.py -- --gender female --out build_assets
"""
import argparse
import json
import os
import sys
import bpy

SYSTEM_COLLECTIONS = {
    "skeleton": ["1: Skeletal system", "Skeletal"],
    "joints_ligaments": ["3: Joints", "Joints"],
    "muscles": ["4: Muscular system", "Muscular"],
    "arteries": ["5: Cardiovascular", "Arteries"],
    "veins": ["5: Cardiovascular", "Veins"],
    "lymphatics": ["6: Lymphoid", "Lymph"],
    "cns": ["7: Nervous", "Central"],
    "pns": ["7: Nervous", "Peripheral"],
    "sensory": ["7: Nervous", "Sense"],
    "visceral": ["8: Visceral", "Visceral"],
    "reproductive": ["8: Visceral", "Genital", "Reproductive"],
    "integumentary_contour": ["Skin", "Integument"],
}

LOD_RATIOS = {
    "lod0": 0.65,  # High-Poly for HIGH/ULTRA quality or isolated inspection
    "lod1": 0.22,  # Mobile interactive budget (450K-650K tris total)
}


def parse_args():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    parser = argparse.ArgumentParser()
    parser.add_argument("--gender", choices=["male", "female"], default="male")
    parser.add_argument("--out", default="build_assets")
    return parser.parse_args(argv)


def collect_meshes_for_system(keywords):
    result = []
    for obj in bpy.data.objects:
        if obj.type != "MESH":
            continue
        col_names = " ".join(c.name for c in obj.users_collection)
        if any(k.lower() in col_names.lower() or k.lower() in obj.name.lower() for k in keywords):
            result.append(obj)
    return result


def count_triangles(objs):
    total = 0
    for obj in objs:
        for poly in obj.data.polygons:
            total += max(0, len(poly.vertices) - 2)
    return total


def export_glb(objs, out_path, decimate_ratio):
    bpy.ops.object.select_all(action="DESELECT")
    temp_mods = []
    for obj in objs:
        obj.hide_viewport = False
        obj.hide_set(False)
        obj.select_set(True)
        # Preserve small delicate structures (ossicles, fine nerves, small vessels)
        if decimate_ratio < 0.99 and len(obj.data.polygons) > 600:
            mod = obj.modifiers.new(name="AnatomiaLOD", type="DECIMATE")
            mod.ratio = decimate_ratio
            temp_mods.append((obj, mod))

    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format="GLB",
        use_selection=True,
        export_apply=True,
        export_yup=True,
        export_normals=True,
        export_tangents=True,
        export_materials="EXPORT",
        export_texcoords=True,
        export_draco_mesh_compression_enable=False,
    )

    for obj, mod in temp_mods:
        obj.modifiers.remove(mod)


def main():
    args = parse_args()
    metadata = []
    report = []
    for sys_id, keywords in SYSTEM_COLLECTIONS.items():
        objs = collect_meshes_for_system(keywords)
        if not objs:
            continue
        base_name = f"reproductive_{args.gender}" if sys_id == "reproductive" else sys_id
        for lod_name, ratio in LOD_RATIOS.items():
            out_glb = os.path.join(args.out, "raw_glb", args.gender, f"{base_name}_{lod_name}.glb")
            export_glb(objs, out_glb, ratio)
            size_bytes = os.path.getsize(out_glb) if os.path.exists(out_glb) else 0
            report.append({
                "file": f"models/{args.gender}/{base_name}_{lod_name}.glb",
                "meshes": len(objs),
                "triangles_source": count_triangles(objs),
                "decimate_ratio": ratio,
                "size_bytes": size_bytes,
            })
        for obj in objs:
            metadata.append({
                "nodeId": f"{args.gender}_{obj.name.lower().replace(' ', '_').replace('.', '_')}",
                "rawMeshName": obj.name,
                "systemId": sys_id,
                "latinName": obj.name,
                "turkishName": obj.name,
                "englishName": obj.name,
                "regionId": "thorax",
                "depthLayer": 1,
            })

    os.makedirs(args.out, exist_ok=True)
    meta_path = os.path.join(args.out, f"anatomy_metadata_{args.gender}.json")
    with open(meta_path, "w", encoding="utf-8") as f:
        json.dump(metadata, f, ensure_ascii=False, indent=2)
    report_path = os.path.join(args.out, f"export_report_{args.gender}.json")
    with open(report_path, "w", encoding="utf-8") as f:
        json.dump(report, f, ensure_ascii=False, indent=2)
    print(f"Exported {len(metadata)} nodes ({args.gender}) -> {meta_path}")


if __name__ == "__main__":
    main()
