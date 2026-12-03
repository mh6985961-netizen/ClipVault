$ErrorActionPreference = "Stop"
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$activePath = Join-Path $scriptDir "active_session.json"

if (-not (Test-Path $activePath)) {
    throw "No active profiling session found at $activePath"
}

$meta = Get-Content $activePath -Raw | ConvertFrom-Json
$sessionDir = $meta.sessionDir
$pkg = $meta.package
$perfettoPid = $meta.perfettoPid
$logcatPid = $meta.logcatPid
$remoteTrace = $meta.remoteTrace

# Stop Perfetto gracefully (SIGINT triggers flush and clean exit)
& $adb shell "kill -INT $perfettoPid 2>/dev/null || true" | Out-Null

# Wait up to 15s for perfetto process to exit
for ($i = 0; $i -lt 30; $i++) {
    $alive = (& $adb shell "ps -p $perfettoPid -o pid= 2>/dev/null").Trim()
    if (-not $alive) { break }
    Start-Sleep -Milliseconds 500
}

# Stop logcat
Stop-Process -Id $logcatPid -Force -ErrorAction SilentlyContinue

# Capture post-session gfxinfo, meminfo, battery, thermal
& $adb shell dumpsys gfxinfo $pkg framestats | Out-File -FilePath (Join-Path $sessionDir "gfxinfo_framestats.txt") -Encoding utf8
& $adb shell dumpsys meminfo $pkg | Out-File -FilePath (Join-Path $sessionDir "meminfo_after.txt") -Encoding utf8
& $adb shell dumpsys battery | Out-File -FilePath (Join-Path $sessionDir "battery_after.txt") -Encoding utf8
& $adb shell "cat /sys/class/thermal/thermal_zone*/type /sys/class/thermal/thermal_zone*/temp 2>/dev/null" | Out-File -FilePath (Join-Path $sessionDir "thermal_after.txt") -Encoding utf8

# Pull trace and clean up device temp files
$localTrace = Join-Path $sessionDir "trace.perfetto-trace"
& $adb pull $remoteTrace $localTrace | Out-Null
& $adb shell "rm -f $remoteTrace /data/local/tmp/clipvault_perfetto.pbtx" | Out-Null

Remove-Item $activePath -Force -ErrorAction SilentlyContinue

$traceSizeMB = if (Test-Path $localTrace) { [math]::Round((Get-Item $localTrace).Length / 1MB, 2) } else { 0 }
Write-Output "PROFILING_STOPPED session=$($meta.sessionName) traceMB=$traceSizeMB dir=$sessionDir"
