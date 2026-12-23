@echo off
setlocal DisableDelayedExpansion
chcp 65001 >nul
title 卸载记事簿
set "WT_CHECK=0"
if /i "%~1"=="--check" set "WT_CHECK=1"
rem Leave the installation folder and parse the entire block before MSI removes this file.
cd /d "%SystemRoot%" || exit /b 1
(
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoLogo -NoProfile -Command ^
  "$ErrorActionPreference='Stop';" ^
  "$root='HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*','HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*','HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*';" ^
  "$apps=@(Get-ItemProperty -Path $root -ErrorAction SilentlyContinue | Where-Object { $_.DisplayName -in 'WattingTask','记事簿' -and $_.Publisher -eq 'WattingTask' -and $_.WindowsInstaller -eq 1 });" ^
  "if(!$apps.Count){ Write-Host '没有找到已安装的记事簿。便携版不需要卸载。'; exit 0 };" ^
  "if($apps.Count -ne 1){ Write-Host '找到多个版本，请在 Windows 已安装的应用中选择要卸载的版本。'; exit 2 };" ^
  "$app=$apps[0]; $id=([guid]::ParseExact($app.PSChildName,'B')).ToString('B');" ^
  "Write-Host ($app.DisplayName+' '+$app.DisplayVersion+'   '+$app.InstallLocation);" ^
  "Write-Host '将调用 Windows 卸载向导。保留本地待办、设置及备份。';" ^
  "if([version]$app.DisplayVersion -lt [version]'1.2.5'){" ^
  "  if($app.InstallLocation.TrimEnd([char]92) -ne (Join-Path $env:LOCALAPPDATA 'WattingTask Client')){throw '旧版本安装路径异常，已停止卸载。'};" ^
  "  Write-Host '旧版卸载会清空上述程序目录。如果你在其中保存了个人文件，请先移出。' };" ^
  "if($env:WT_CHECK -eq '1'){Write-Host ('仅检查，未卸载。产品 ID '+$id); exit 0};" ^
  "if(Get-Process -Name WattingTask -ErrorAction SilentlyContinue){ Write-Host '请先从系统托盘退出记事簿，再运行此脚本。'; exit 3 };" ^
  "if((Read-Host '确认卸载请输入 Y 并回车，其他输入取消') -ne 'Y'){ Write-Host '已取消。'; exit 0 };" ^
  "$proc=Start-Process -FilePath (Join-Path $env:SystemRoot 'System32\msiexec.exe') -ArgumentList '/x',$id,'/norestart' -Wait -PassThru;" ^
  "switch($proc.ExitCode){0 { Write-Host '卸载完成。' } 1602 { Write-Host '已取消。' } 3010 { Write-Host '卸载完成，请稍后重启电脑。' } default { Write-Host ('卸载未完成，Windows Installer 返回码 '+$proc.ExitCode) }}; exit $proc.ExitCode"
if "%WT_CHECK%"=="1" exit /b
if errorlevel 1 (
    pause
    exit /b 1
)
pause
exit /b 0
)
