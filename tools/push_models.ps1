<#
.SYNOPSIS
  Pushes .\models\** to the phone: /sdcard/Android/data/com.dhandrishti.app/files/models/
.NOTES
  The app must create the model folders itself (it does on every start). Folders made by `adb shell mkdir`
  belong to the shell user and on Android 11+ the app cannot read inside them. So this script:
    1. removes a shell-owned models folder left by older versions of this script,
    2. starts the app so it creates models/asr/mr, asr/hi, vision, llm,
    3. pushes the files into those folders.
#>
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$models = Join-Path $root "models"
$pkg = "com.dhandrishti.app"
$remote = "/sdcard/Android/data/$pkg/files/models"
if (-not (Test-Path $models)) { throw "No .\models folder. Run tools\fetch_models.ps1 first." }

$owner = (adb shell "stat -c %U $remote 2>/dev/null").Trim()
if ($owner -eq "shell") {
    Write-Host "Removing shell-owned $remote (the app cannot read it)"
    adb shell rm -rf $remote | Out-Null
}
Write-Host "Starting the app so it creates its model folders..."
adb shell am force-stop $pkg | Out-Null
adb shell am start -n "$pkg/.MainActivity" | Out-Null
Start-Sleep -Seconds 4
$check = (adb shell "ls -d $remote/asr/mr 2>/dev/null").Trim()
if (-not $check) { throw "The app did not create $remote/asr/mr. Install the latest build and open it once, then retry." }

Get-ChildItem $models -Recurse -File | ForEach-Object {
    $rel = $_.FullName.Substring($models.Length + 1).Replace("\", "/")
    Write-Host "push $rel ($([math]::Round($_.Length / 1MB, 1)) MB)"
    adb push $_.FullName "$remote/$rel" | Out-Null
}
adb shell am force-stop $pkg | Out-Null
Write-Host "Done. Open the app, pick Marathi or Hindi in Settings, then Start capturing."
