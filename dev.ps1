<#
Cherry Realms (Androminion) developer launcher (Windows, command line only).

  .\dev.ps1 build                        Build the debug APK
  .\dev.ps1 release <version>            Build the signed release APK, e.g. .\dev.ps1 release 11.0b
                                         (the key is named by signing.properties in local.properties)
  .\dev.ps1 emulator                     Start the Android emulator (creates it the first time)
  .\dev.ps1 run                          Build, install and launch on the emulator or a USB phone
  .\dev.ps1 log                          Follow the app's log (Ctrl+C to stop)
  .\dev.ps1 shot [name]                  Save a screenshot to build\screenshots
  .\dev.ps1 sim [type] [games] [AIs...]  Play AI-only games on the PC, no device needed
                                         e.g. .\dev.ps1 sim Random-Base2E 20 Sarah Earl
                                         (Random = all sets; Random-<Expansion> = one set)

Add -Device <serial> when more than one device is connected (see .\dev.ps1 devices).

JAVA_HOME and the Android SDK are set for this script only; system settings are not changed.
#>
param(
    [Parameter(Position = 0)]
    [ValidateSet('help', 'build', 'release', 'emulator', 'devices', 'run', 'log', 'shot', 'sim')]
    [string]$Command = 'help',

    [Parameter(Position = 1, ValueFromRemainingArguments = $true)]
    [string[]]$Rest = @(),

    [string]$Device
)

$ErrorActionPreference = 'Stop'

$Package = 'com.mehtank.androminion'
$Activity = "$Package/.activities.MenuActivity"
$AvdName = 'androminion'
$AvdImage = 'system-images;android-36;google_apis;x86_64'
$Apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\CherryRealms_develop.apk'

if ($Command -eq 'help') {
    (Get-Content $PSCommandPath -Raw) -replace '(?s)^<#\r?\n(.*?)#>.*$', '$1'
    return
}

$jdk = Get-ChildItem "$env:USERPROFILE\.jdks" -Directory -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -match '17' } | Sort-Object Name | Select-Object -Last 1
if (-not $jdk) { throw "JDK 17 not found in $env:USERPROFILE\.jdks" }

$sdk = "$env:LOCALAPPDATA\Android\Sdk"
if (-not (Test-Path $sdk)) { throw "Android SDK not found in $sdk" }

$adb = "$sdk\platform-tools\adb.exe"
$adbArgs = @()
if ($Device) { $adbArgs = @('-s', $Device) }

function Assert-Success([string]$What) {
    if ($LASTEXITCODE -ne 0) { throw "$What failed (exit code $LASTEXITCODE)" }
}

function Invoke-Gradle([string[]]$Tasks) {
    # Gradle writes warnings to stderr; with redirected output PowerShell 5.1 would treat those as fatal.
    $ErrorActionPreference = 'Continue'
    & "$PSScriptRoot\gradlew.bat" -p $PSScriptRoot @Tasks
    Assert-Success "Gradle $Tasks"
}

# An adb server started by another adb version (e.g. C:\platform-tools on PATH) drops the connection
# when files are copied. Warn instead of killing it, because another tool may be using it.
$otherAdb = Get-Process adb -ErrorAction SilentlyContinue | Where-Object { $_.Path -and $_.Path -ne $adb }
if ($otherAdb -and $Command -in 'run', 'log', 'shot', 'devices') {
    Write-Warning "adb is already running from $($otherAdb[0].Path). If the device goes offline, run: & '$adb' kill-server"
}

$saved = @{ JAVA_HOME = $env:JAVA_HOME; ANDROID_HOME = $env:ANDROID_HOME; VERSION_NAME = $env:VERSION_NAME }
$env:JAVA_HOME = $jdk.FullName
$env:ANDROID_HOME = $sdk
try {
    switch ($Command) {
        'build' {
            Invoke-Gradle @('assembleDebug')
            "APK: $Apk"
        }
        'release' {
            if (-not $Rest.Count) { throw 'Give the version name, e.g. .\dev.ps1 release 11.0b' }
            $version = $Rest[0]
            $env:VERSION_NAME = $version # see app\build.gradle
            Invoke-Gradle @('assembleRelease')
            $release = Join-Path $PSScriptRoot "app\build\outputs\apk\release\CherryRealms_$version.apk"
            $buildTools = Get-ChildItem "$sdk\build-tools" -Directory | Sort-Object Name | Select-Object -Last 1
            & "$($buildTools.FullName)\apksigner.bat" verify --verbose --print-certs $release
            Assert-Success 'Checking the signature'
            "APK: $release"
            "SHA-256: $((Get-FileHash $release -Algorithm SHA256).Hash)"
        }
        'devices' {
            & $adb devices -l
        }
        'emulator' {
            $avds = & "$sdk\emulator\emulator.exe" -list-avds
            if ($avds -notcontains $AvdName) {
                'no' | & "$sdk\cmdline-tools\latest\bin\avdmanager.bat" create avd -n $AvdName -k $AvdImage -d pixel_7
                Assert-Success 'Creating the emulator'
            }
            Start-Process "$sdk\emulator\emulator.exe" -ArgumentList '-avd', $AvdName
            'Emulator starting. The first boot takes longer.'
        }
        'run' {
            Invoke-Gradle @('assembleDebug')
            & $adb @adbArgs install -r $Apk
            Assert-Success 'Install'
            & $adb @adbArgs shell am start -n $Activity
            Assert-Success 'Launch'
        }
        'log' {
            $appPid = & $adb @adbArgs shell pidof $Package
            if (-not $appPid) { throw 'The app is not running. Start it with .\dev.ps1 run' }
            & $adb @adbArgs logcat "--pid=$("$appPid".Trim())"
        }
        'shot' {
            $name = if ($Rest.Count) { $Rest[0] } else { Get-Date -Format 'yyyyMMdd-HHmmss' }
            $dir = Join-Path $PSScriptRoot 'build\screenshots'
            New-Item -ItemType Directory -Force $dir | Out-Null
            $file = Join-Path $dir "$name.png"
            # The connection can drop for a moment right after an install
            & $adb @adbArgs wait-for-device
            # Through cmd, because PowerShell 5.1 would corrupt the binary output
            cmd /c "`"$adb`" $adbArgs exec-out screencap -p > `"$file`""
            Assert-Success 'Screenshot'
            $file
        }
        'sim' {
            $type = if ($Rest.Count -ge 1) { $Rest[0] } else { 'Random' }
            $games = if ($Rest.Count -ge 2) { [int]$Rest[1] } else { 10 }
            $ais = if ($Rest.Count -ge 3) { $Rest[2..($Rest.Count - 1)] } else { @('Sarah', 'Earl') }
            Invoke-Gradle @('-q', ':vdom:classes')
            $players = $ais | ForEach-Object { "com.vdom.players.VDomPlayer$_" }
            # The engine only prints results with -test. Keep the summary, errors and stack traces.
            & "$env:JAVA_HOME\bin\java.exe" -cp "$PSScriptRoot\vdom\build\classes\java\main" com.vdom.core.Game -test "-type$type" "-count$games" @players |
                Where-Object { $_ -match ' games .*%|turns=|ERROR|Exception|^\s+at ' }
            Assert-Success 'Simulation'
        }
    }
}
finally {
    $env:JAVA_HOME = $saved.JAVA_HOME
    $env:ANDROID_HOME = $saved.ANDROID_HOME
    $env:VERSION_NAME = $saved.VERSION_NAME
}
