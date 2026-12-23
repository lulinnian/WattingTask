# Run in a child PowerShell process. Never modify the user profile or machine settings.
[CmdletBinding()]
param([switch]$PrepareOnly, [switch]$Offline, [string[]]$Tasks = @(':shared:desktopTest', ':desktop:createDistributable', ':androidApp:assembleDebug'))
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$local = Join-Path $root '.local'
function Initialize-PortableTool([string]$Name, [string]$Uri, [string]$Sha256, [string]$Destination, [string]$Probe) {
    $dest = Join-Path $local $Destination
    if (Test-Path -LiteralPath (Join-Path $dest $Probe)) { return }
    $zip = Join-Path $local "archives\$Name.zip"
    if (!(Test-Path -LiteralPath $zip)) {
        if ($Offline) { throw "Missing $zip" }
        curl.exe -fsSL --retry 2 --proto '=https' --proto-redir '=https' -o "$zip.part" $Uri
        if ($LASTEXITCODE) { throw "Download failed: $Name" }
        Move-Item -LiteralPath "$zip.part" -Destination $zip
    }
    if ((Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash -ne $Sha256) { throw "Hash mismatch: $zip" }
    New-Item -ItemType Directory -Force -Path $dest | Out-Null
    tar.exe -xf $zip -C $dest --strip-components 1
    if ($LASTEXITCODE -or !(Test-Path -LiteralPath (Join-Path $dest $Probe))) { throw "Extraction failed: $Name" }
}
foreach ($sub in 'archives','home','tmp','android','gradle-user','appdata','localappdata') {
    New-Item -ItemType Directory -Force -Path (Join-Path $local $sub) | Out-Null
}
Initialize-PortableTool jdk 'https://cdn.azul.com/zulu/bin/zulu21.54.201-ca-jdk21.0.13.1-win_x64.zip' '14e7a0395df4f09b508d50aa65a858650d59eb8d2221df57b4742d0830f3a3a0' 'jdk' 'bin\java.exe'
Initialize-PortableTool gradle 'https://downloads.gradle.org/distributions/gradle-8.13-bin.zip' '20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78' 'gradle' 'bin\gradle.bat'
Initialize-PortableTool platform 'https://dl.google.com/android/repository/platform-35_r02.zip' '0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0' 'sdk\platforms\android-35' 'android.jar'
Initialize-PortableTool buildtools 'https://dl.google.com/android/repository/build-tools_r35_windows.zip' '5753c679a1b90bcf6fbc9945a2ce39dfb9e74f1df0831a1e1866ae5b594326f0' 'sdk\build-tools\35.0.0' 'aapt2.exe'
if ($PrepareOnly) { return }
$vars = @{
    JAVA_HOME="$local\jdk"; ANDROID_HOME="$local\sdk"; ANDROID_SDK_ROOT="$local\sdk"
    ANDROID_USER_HOME="$local\android"; GRADLE_USER_HOME="$local\gradle-user"
    JAVA_TOOL_OPTIONS="-Duser.home=`"$local\home`" -Djava.io.tmpdir=`"$local\tmp`" -XX:-UsePerfData"
    TEMP="$local\tmp"; TMP="$local\tmp"; APPDATA="$local\appdata"; LOCALAPPDATA="$local\localappdata"
    HOME="$local\home"; USERPROFILE="$local\home"; KOTLIN_USER_HOME="$local\home\.kotlin"
    JAVA_OPTS=''; GRADLE_OPTS=''; _JAVA_OPTIONS=''; JDK_JAVA_OPTIONS=''
}
$previous = @{}
Push-Location -LiteralPath $root
try {
    foreach ($name in $vars.Keys) {
        $previous[$name]=[Environment]::GetEnvironmentVariable($name,'Process')
        [Environment]::SetEnvironmentVariable($name,$vars[$name],'Process')
    }
    $options=@('--no-daemon','--console=plain','--max-workers=4',"-Duser.home=$local\home","-Djava.io.tmpdir=$local\tmp")
    if ($Offline) { $options += '--offline' }
    if ($env:HTTPS_PROXY -and !$Offline) {
        $proxy = [uri]$env:HTTPS_PROXY
        if ($proxy.Host -and $proxy.Scheme -eq 'http') {
            $options += @("-Dhttps.proxyHost=$($proxy.Host)", "-Dhttps.proxyPort=$($proxy.Port)")
        }
    }
    & "$local\gradle\bin\gradle.bat" @options @Tasks
    if ($LASTEXITCODE) { throw "Gradle failed with exit code $LASTEXITCODE" }
} finally {
    foreach ($name in $previous.Keys) { [Environment]::SetEnvironmentVariable($name,$previous[$name],'Process') }
    Pop-Location
}
