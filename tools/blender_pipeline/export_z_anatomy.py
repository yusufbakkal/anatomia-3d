"""
Z-Anatomy Blender 4.x Headless Export Pipeline
Usage:
  blender --background Startup.blend --python tools/blender_pipeline/export_z_anatomy.py -- --out build_assets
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
    "reproductive_male": ["8: Visceral", "Genital"],
    "integumentary_contour": ["Skin", "Integument"],
}

LOD_RATIOS = {
    "lod0": 0.65,  # High-Poly isolated view
    "lod1": 0.22,  # Interactive mobile 450K-650K tri budget
}


def parse_args():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    parser = argparse.ArgumentParser()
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


def export_glb(objs, out_path, decimate_ratio):
    bpy.ops.object.select_all(action="DESELECT")
    temp_mods = []
    for obj in objs:
        obj.hide_viewport = False
        obj.hide_set(False)
        obj.select_set(True)
        if decimate_ratio < 0.99 and len(obj.data.polygons) > 300:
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
    for sys_id, keywords in SYSTEM_COLLECTIONS.items():
        objs = collect_meshes_for_system(keywords)
        if not objs:
            continue
        for lod_name, ratio in LOD_RATIOS.items():
            out_glb = os.path.join(args.out, "raw_glb", f"{sys_id}_{lod_name}.glb")
            export_glb(objs, out_glb, ratio)
        for obj in objs:
            metadata.append({
                "nodeId": obj.name.lower().replace(" ", "_").replace(".", "_"),
                "rawMeshName": obj.name,
                "systemId": sys_id,
                "latinName": obj.name,
                "turkishName": obj.name,
                "englishName": obj.name,
                "regionId": "thorax",
                "depthLayer": 1,
            })

    meta_path = os.path.join(args.out, "anatomy_metadata_exported.json")
    os.makedirs(args.out, exist_ok=True)
    with open(meta_path, "w", encoding="utf-8") as f:
        json.dump(metadata, f, ensure_ascii=False, indent=2)
    print(f"Exported {len(metadata)} node records -> {meta_path}")


if __name__ == "__main__":
    main()
