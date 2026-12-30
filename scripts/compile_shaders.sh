#!/usr/bin/env bash
set -euo pipefail

MATC_BIN="${MATC_BIN:-matc}"
OUT_DIR="app/src/main/assets/materials"
mkdir -p "$OUT_DIR"

for mat in shaders/*.mat; do
  base="$(basename "$mat" .mat)"
  echo "Compiling $mat -> $OUT_DIR/$base.filamat"
  "$MATC_BIN" -p mobile -a opengl -a vulkan -o "$OUT_DIR/$base.filamat" "$mat"
done
echo "Done."
