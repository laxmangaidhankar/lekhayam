<#
.SYNOPSIS
  Pushes .\models\** to the phone: /sdcard/Android/data/com.dhandrishti.app/files/models/
  Install and open the app once first so Android creates its files folder.
#>
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$models = Join-Path $root "models"
$remote = "/sdcard/Android/data/com.dhandrishti.app/files/models"
if (-not (Test-Path $models)) { throw "No .\models folder. Run tools\fetch_models.ps1 first." }
Get-ChildItem $models -Recurse -File | ForEach-Object {
    $rel = $_.FullName.Substring($models.Length + 1).Replace("\", "/")
    $dir = [System.IO.Path]::GetDirectoryName("$remote/$rel").Replace("\", "/")
    adb shell mkdir -p "$dir" | Out-Null
    Write-Host "push $rel ($([math]::Round($_.Length / 1MB, 1)) MB)"
    adb push $_.FullName "$remote/$rel" | Out-Null
}
Write-Host "Done. Open Settings → Models in the app to verify."
