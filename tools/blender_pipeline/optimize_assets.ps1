param(
    [string]$InDir = "build_assets\raw_glb",
    [ValidateSet("male", "female")]
    [string]$Gender = "male"
)
$ErrorActionPreference = "Stop"

$srcDir = Join-Path $InDir $Gender
$coreOut = "asset_pack_core\src\main\assets\models\$Gender"
$sysOut = "asset_pack_systems\src\main\assets\models\$Gender"
$hdOut = "asset_pack_hd\src\main\assets\models\$Gender"
New-Item -ItemType Directory -Force -Path $coreOut, $sysOut, $hdOut | Out-Null

Get-ChildItem -Path $srcDir -Filter "*.glb" | ForEach-Object {
    $dest = if ($_.Name -like "*_lod0.glb") {
        Join-Path $hdOut $_.Name
    } elseif ($_.Name -eq "skeleton_lod1.glb") {
        Join-Path $coreOut $_.Name
    } else {
        Join-Path $sysOut $_.Name
    }
    Write-Host "Optimizing $($_.FullName) -> $dest (Meshopt + KTX2/ASTC)"
    & gltfpack -i $_.FullName -o $dest -cc -kn -km -tc
}
Write-Host "PAD distribution complete for $Gender."
