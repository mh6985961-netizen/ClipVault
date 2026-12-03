param(
    [string]$Label = "session"
)

$ErrorActionPreference = "Stop"
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$pkg = "com.aistudio.clipvault.kvxrmp"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$sessionName = "${Label}_${timestamp}"
$sessionDir = Join-Path $scriptDir "sessions\$sessionName"
New-Item -ItemType Directory -Path $sessionDir -Force | Out-Null

# Verify device
$devices = & $adb devices | Select-String "\tdevice$"
if (-not $devices) {
    throw "No authorized ADB device connected."
}

# Record pre-session state & reset gfxinfo counters
& $adb shell dumpsys gfxinfo $pkg reset | Out-Null
& $adb shell dumpsys meminfo $pkg | Out-File -FilePath (Join-Path $sessionDir "meminfo_before.txt") -Encoding utf8
& $adb shell dumpsys battery | Out-File -FilePath (Join-Path $sessionDir "battery_before.txt") -Encoding utf8
& $adb shell "cat /sys/class/thermal/thermal_zone*/type /sys/class/thermal/thermal_zone*/temp 2>/dev/null" | Out-File -FilePath (Join-Path $sessionDir "thermal_before.txt") -Encoding utf8

# Start logcat in background (tail from now)
$logcatPath = Join-Path $sessionDir "logcat.txt"
$logcatProc = Start-Process -FilePath $adb -ArgumentList @("logcat", "-v", "threadtime", "-T", "1") -RedirectStandardOutput $logcatPath -NoNewWindow -PassThru

# Push perfetto config & start in background
$remoteCfg = "/data/local/tmp/clipvault_perfetto.pbtx"
$remoteTrace = "/data/misc/perfetto-traces/clipvault_trace.perfetto-trace"
& $adb push (Join-Path $scriptDir "perfetto_config.pbtx") $remoteCfg | Out-Null
& $adb shell "rm -f $remoteTrace" | Out-Null

$perfettoPid = (& $adb shell "cat $remoteCfg | perfetto --txt -c - -o $remoteTrace --background").Trim()
if (-not ($perfettoPid -match '^\d+$')) {
    Stop-Process -Id $logcatProc.Id -Force -ErrorAction SilentlyContinue
    throw "Failed to start Perfetto. Output: $perfettoPid"
}

$meta = @{
    sessionName = $sessionName
    sessionDir = $sessionDir
    package = $pkg
    startedAt = (Get-Date).ToString("o")
    perfettoPid = [int]$perfettoPid
    logcatPid = $logcatProc.Id
    remoteTrace = $remoteTrace
}
$meta | ConvertTo-Json | Out-File -FilePath (Join-Path $scriptDir "active_session.json") -Encoding utf8
$meta | ConvertTo-Json | Out-File -FilePath (Join-Path $sessionDir "session.json") -Encoding utf8

Write-Output "PROFILING_STARTED session=$sessionName perfettoPid=$perfettoPid logcatPid=$($logcatProc.Id) dir=$sessionDir"
