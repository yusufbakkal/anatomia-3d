#!/usr/bin/env bash
set -euo pipefail

IN_DIR="${1:-build_assets/raw_glb}"
CORE_OUT="asset_pack_core/src/main/assets/models/male"
SYS_OUT="asset_pack_systems/src/main/assets/models/male"
HD_OUT="asset_pack_hd/src/main/assets/models/male"

mkdir -p "$CORE_OUT" "$SYS_OUT" "$HD_OUT"

for glb in "$IN_DIR"/*.glb; do
  [ -e "$glb" ] || continue
  base="$(basename "$glb")"
  if [[ "$base" == *"_lod0.glb" ]]; then
    dest="$HD_OUT/$base"
  elif [[ "$base" == "skeleton_lod1.glb" ]]; then
    dest="$CORE_OUT/$base"
  else
    dest="$SYS_OUT/$base"
  fi
  echo "Optimizing $glb -> $dest (Meshopt + KTX2/ASTC)"
  gltfpack -i "$glb" -o "$dest" -cc -kn -km -tc
done
echo "PAD asset distribution complete."
