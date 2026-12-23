# Run after :desktop:createDistributable. Uses the project-local JDK and WiX only.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$dist = Join-Path $root 'sources/desktop/build/compose/binaries/main/app/WattingTask'
$cfg = Get-Content "$dist/app/WattingTask.cfg" -Raw
if ($cfg -notmatch 'app-version=(\d+\.\d+\.\d+)') { throw 'Missing application version' }
$version = $Matches[1]
$work = New-Item -ItemType Directory -Path (Join-Path $root ('.local/setup-' + [guid]::NewGuid()))
$out = New-Item -ItemType Directory -Force -Path (Join-Path $root 'out')
$wix = Join-Path $root 'build/wix311'
# Keep the uninstaller out of the portable ZIP.
$image = Join-Path $work.FullName 'WattingTask'
Copy-Item -LiteralPath $dist -Destination $image -Recurse -Force
$uninstall = 'Uninstall-WattingTask.cmd'
Copy-Item -LiteralPath "$PSScriptRoot/$uninstall" -Destination $image
$previous = @{}
try {
    foreach ($name in 'PATH','TEMP','TMP','JAVA_TOOL_OPTIONS') {
        $previous[$name] = [Environment]::GetEnvironmentVariable($name,'Process')
    }
    $env:PATH = "$wix;$env:PATH"
    $env:TEMP = "$root\.local\tmp"
    $env:TMP = $env:TEMP
    $env:JAVA_TOOL_OPTIONS = "-Duser.home=`"$root\.local\home`" -Djava.io.tmpdir=`"$env:TEMP`" -XX:-UsePerfData"
    & "$root/.local/jdk/bin/jpackage.exe" --type exe --name WattingTask --app-version $version --vendor WattingTask --app-image $image --icon "$root/sources/desktop/WattingTask.ico" --resource-dir "$PSScriptRoot/installer" --win-per-user-install --win-dir-chooser --install-dir 'WattingTask Client' --win-menu --win-menu-group WattingTask --win-shortcut --win-upgrade-uuid '84703bf1-1139-4c1a-a2f5-749a65215a22' --dest $work.FullName --temp "$work/temp" --verbose *> "$work/build.log"
    if ($LASTEXITCODE) { throw "Installer build failed. See $work/build.log" }
    $msi = @(Get-ChildItem "$work/temp" -Recurse -Filter "WattingTask-$version.msi")
    if ($msi.Count -ne 1) { throw "Expected one embedded MSI in $work/temp" }
    & "$wix/dark.exe" -nologo -x "$work/extracted" $msi[0].FullName -o "$work/setup.wxs" *> "$work/check.log"
    if ($LASTEXITCODE) { throw "MSI verification failed. See $work/check.log" }
    [xml]$xml = Get-Content "$work/setup.wxs" -Raw -Encoding UTF8
    $label = '记事簿'
    if ($xml.Wix.Product.Name -ne $label -or $xml.SelectNodes("//*[local-name()='Shortcut' and @Name='$label']").Count -lt 2) {
        throw 'Unexpected application or shortcut display name'
    }
    if ($xml.Wix.Product.Package.Platform -ne 'x64' -or $xml.Wix.Product.Version -ne $version) { throw 'Wrong platform or version' }
    if ($xml.SelectSingleNode("//*[local-name()='RemoveFolderEx']")) { throw 'Unsafe recursive clean-up rule' }
    # WiX decompiles built-in dialogs as UIRef. Inspect the actual MSI controls.
    $installer = New-Object -ComObject WindowsInstaller.Installer
    $db = $installer.OpenDatabase($msi[0].FullName,0)
    $view = $db.OpenView("SELECT * FROM ``Control`` WHERE ``Dialog_``='InstallDirDlg'")
    $view.Execute()
    $controls = while ($row=$view.Fetch()) { $row.StringData(2) }
    $view.Close()
    if ('ChangeFolder' -notin $controls -or 'Folder' -notin $controls) { throw 'Missing installation directory controls' }
    $entry = $xml.SelectSingleNode("//*[local-name()='Directory' and @Id='INSTALLDIR']/*[local-name()='Component']/*[local-name()='File' and @Name='$uninstall']")
    if (!$entry -or (Get-FileHash -LiteralPath $entry.Source).Hash -ne (Get-FileHash "$PSScriptRoot/$uninstall").Hash) {
        throw 'Missing or modified uninstaller in installation directory'
    }
    Copy-Item -LiteralPath $entry.Source -Destination "$out/$uninstall" -Force
    $files = Get-ChildItem "$work/extracted/File" -File | Get-FileHash | ForEach-Object Hash
    $expected = Get-ChildItem $dist -Recurse -Force -File | Where-Object Name -ne '.jpackage.xml' | Get-FileHash | ForEach-Object Hash
    if (Compare-Object $expected $files | Where-Object SideIndicator -eq '<=') { throw 'Missing or modified application file' }
    $base = "$out/WattingTask-$version-Windows-x64"
    Copy-Item "$work/WattingTask-$version.exe" "$base-Setup.exe" -Force
    Copy-Item $msi[0].FullName "$base.msi" -Force
    Get-FileHash "$base-Setup.exe","$base.msi" | Format-List
} finally {
    foreach ($name in $previous.Keys) { [Environment]::SetEnvironmentVariable($name,$previous[$name],'Process') }
}


