[CmdletBinding()]
param([switch]$Offline)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location -LiteralPath $root
try {
    & .\scripts\build.ps1 -PrepareOnly -Offline:$Offline
    $keys = Join-Path $root '.local\signing'
    $secret = Join-Path $keys 'password.secret'
    $store = Join-Path $keys 'watting.p12'
    New-Item -Path $keys -ItemType Directory -Force | Out-Null
    if (!(Test-Path -LiteralPath $store)) {
        if (!(Test-Path -LiteralPath $secret)) {
            $bytes = [byte[]]::new(36)
            $random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
            $random.GetBytes($bytes)
            $random.Dispose()
            [System.IO.File]::WriteAllText($secret,[Convert]::ToBase64String($bytes))
        }
        & .\.local\jdk\bin\keytool.exe -J-XX:-UsePerfData "-J-Duser.home=$root\.local\home" "-J-Djava.io.tmpdir=$root\.local\tmp" -genkeypair -keystore $store -storetype PKCS12 -storepass:file $secret -keypass:file $secret -alias watting -keyalg RSA -keysize 3072 -validity 12000 -dname 'CN=WattingTask Personal'
        if ($LASTEXITCODE) { throw 'Could not create the personal signing key.' }
    }
    if (!(Test-Path -LiteralPath $secret)) { throw 'Restore password.secret from your private backup.' }
    & .\scripts\build.ps1 -Offline:$Offline -Tasks ':shared:desktopTest',':desktop:test',':desktop:createDistributable',':androidApp:assembleRelease'
    $apk = Join-Path $root 'sources\androidApp\build\outputs\apk\release\androidApp-release.apk'
    & .\.local\jdk\bin\java.exe -XX:-UsePerfData "-Duser.home=$root\.local\home" "-Djava.io.tmpdir=$root\.local\tmp" -jar .local\sdk\build-tools\35.0.0\lib\apksigner.jar verify --verbose $apk
    if ($LASTEXITCODE) { throw 'APK signature verification failed.' }
    New-Item -ItemType Directory -Force -Path 'out' | Out-Null
    Copy-Item -LiteralPath $apk -Destination 'out\WattingTask-Android.apk' -Force
    tar.exe -a -cf out\WattingTask-Windows-x64.zip -C sources\desktop\build\compose\binaries\main\app WattingTask
    if ($LASTEXITCODE) { throw 'Windows ZIP failed.' }
    Get-FileHash -LiteralPath 'out\WattingTask-Android.apk','out\WattingTask-Windows-x64.zip' | Format-List
} finally { Pop-Location }
