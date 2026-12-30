$ErrorActionPreference = "Stop"
$matc = if ($env:MATC_BIN) { $env:MATC_BIN } else { "matc.exe" }
$outDir = "app\src\main\assets\materials"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

Get-ChildItem -Path "shaders" -Filter "*.mat" | ForEach-Object {
    $outFile = Join-Path $outDir "$($_.BaseName).filamat"
    Write-Host "Compiling $($_.FullName) -> $outFile"
    & $matc -p mobile -a opengl -a vulkan -o $outFile $_.FullName
}
Write-Host "Shader compilation completed."
