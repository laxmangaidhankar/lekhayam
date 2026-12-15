<#
.SYNOPSIS
  Downloads build dependencies and model files listed in tools/checksums.txt into .\models\ (git-ignored).
.EXAMPLE
  powershell -File tools\fetch_models.ps1 -SherpaOnly   # just the sherpa-onnx AAR needed to compile the app
  powershell -File tools\fetch_models.ps1               # AAR + every model that has a URL
  powershell -File tools\fetch_models.ps1 -PrintHashes  # print SHA-256 of downloaded models to pin in checksums.txt
#>
param([switch]$SherpaOnly, [switch]$PrintHashes)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$sherpaVersion = "2.0.4"
$aar = Join-Path $root "android\app\libs\sherpa-onnx-$sherpaVersion.aar"

if (-not (Test-Path $aar)) {
    New-Item -ItemType Directory -Force (Split-Path $aar) | Out-Null
    Write-Host "Downloading sherpa-onnx $sherpaVersion AAR..."
    Invoke-WebRequest "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaVersion/sherpa-onnx-$sherpaVersion.aar" -OutFile $aar
}
if ($SherpaOnly) { return }

$models = Join-Path $root "models"
$lines = Get-Content (Join-Path $PSScriptRoot "checksums.txt") | Where-Object { $_ -and -not $_.StartsWith("#") }
foreach ($line in $lines) {
    $parts = $line -split "\s+"
    $sha = $parts[0]; $rel = $parts[1]; $url = $parts[2]
    $dest = Join-Path $models $rel
    if ($PrintHashes) {
        if (Test-Path $dest) { "{0}  {1}" -f (Get-FileHash $dest -Algorithm SHA256).Hash.ToLower(), $rel }
        continue
    }
    if (Test-Path $dest) {
        # A file left by a broken download must not count as "ok": check its hash when one is pinned.
        if ($sha -eq "-" -or (Get-FileHash $dest -Algorithm SHA256).Hash.ToLower() -eq $sha) { Write-Host "ok       $rel"; continue }
        Write-Host "bad hash $rel (partial download?), fetching again"
        Remove-Item $dest
    }
    if ($url -eq "-" -or -not $url) { Write-Host "MANUAL   $rel  (see ml/asr/README.md, ml/currency/README.md, README.md#models)"; continue }
    New-Item -ItemType Directory -Force (Split-Path $dest) | Out-Null
    Write-Host "download $rel"
    Invoke-WebRequest $url -OutFile $dest
    if ($sha -ne "-") {
        $got = (Get-FileHash $dest -Algorithm SHA256).Hash.ToLower()
        if ($got -ne $sha) { Remove-Item $dest; throw "Checksum mismatch for $rel" }
    }
}
