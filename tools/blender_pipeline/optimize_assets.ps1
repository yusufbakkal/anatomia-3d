param([string]$InDir = "build_assets\raw_glb")
$ErrorActionPreference = "Stop"

$coreOut = "asset_pack_core\src\main\assets\models\male"
$sysOut = "asset_pack_systems\src\main\assets\models\male"
$hdOut = "asset_pack_hd\src\main\assets\models\male"
New-Item -ItemType Directory -Force -Path $coreOut, $sysOut, $hdOut | Out-Null

Get-ChildItem -Path $InDir -Filter "*.glb" | ForEach-Object {
    $dest = if ($_.Name -like "*_lod0.glb") {
        Join-Path $hdOut $_.Name
    } elseif ($_.Name -eq "skeleton_lod1.glb") {
        Join-Path $coreOut $_.Name
    } else {
        Join-Path $sysOut $_.Name
    }
    Write-Host "Optimizing $($_.FullName) -> $dest"
    & gltfpack -i $_.FullName -o $dest -cc -kn -km -tc
}
Write-Host "PAD asset distribution complete."
