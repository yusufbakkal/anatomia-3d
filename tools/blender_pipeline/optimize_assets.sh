#!/usr/bin/env bash
set -euo pipefail

IN_DIR="${1:-build_assets/raw_glb}"
GENDER="${2:-male}"
SRC_DIR="$IN_DIR/$GENDER"
CORE_OUT="asset_pack_core/src/main/assets/models/$GENDER"
SYS_OUT="asset_pack_systems/src/main/assets/models/$GENDER"
HD_OUT="asset_pack_hd/src/main/assets/models/$GENDER"

mkdir -p "$CORE_OUT" "$SYS_OUT" "$HD_OUT"

for glb in "$SRC_DIR"/*.glb; do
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
echo "PAD distribution complete for $GENDER."
