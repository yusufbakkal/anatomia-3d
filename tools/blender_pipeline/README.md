# Z-Anatomy Blender 4.x -> Filament / Play Asset Delivery Pipeline

1. **Blender Export:** `blender --background Startup.blend --python tools/blender_pipeline/export_z_anatomy.py -- --out build_assets`
2. **Meshopt + KTX2/ASTC Sıkıştırma & PAD Dağıtımı:**
   - Windows: `pwsh tools/blender_pipeline/optimize_assets.ps1`
   - Linux/macOS: `bash tools/blender_pipeline/optimize_assets.sh`
   - Gereksinimler: `gltfpack` (meshoptimizer) ve `toktx` (KTX-Software).
3. **Shader Derleme (Opsiyonel Özel `.filamat`):**
   - `scripts/compile_shaders.ps1` veya `scripts/compile_shaders.sh` (`matc` Filament tools ile).
4. **Lisans:** Z-Anatomy (CC BY-SA 4.0) ve BodyParts3D (CC BY-SA 2.1 JP) atıfları `ATTRIBUTION.md` ve uygulama içi Ayarlar/Lisans penceresinde zorunludur.
