@echo off
title ZVIX TRON :: PC NUKE
net session >nul 2>&1
if %errorlevel% neq 0 (
  powershell -Command "Start-Process '%~f0' -Verb RunAs"
  exit /b
)
echo ============================================
echo   ZVIX TRON - WIPING ALL NON-C DRIVES
echo ============================================
echo.
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
 "$v=Get-Volume | Where-Object {$_.DriveLetter -and $_.DriveLetter -ne 'C' -and ($_.DriveType -eq 'Fixed' -or $_.DriveType -eq 'Removable')};" ^
 "if(-not $v){Write-Host 'No target volumes.'; pause; exit};" ^
 "$v | Format-Table DriveLetter,FileSystemLabel,FileSystem,@{n='GB';e={[math]::Round($_.Size/1GB,1)}};" ^
 "foreach($x in $v){ $p=$x.DriveLetter+':'; Write-Host ('>> WIPING '+$p); Format-Volume -DriveLetter $x.DriveLetter -FileSystem NTFS -NewFileSystemLabel 'ZVIX' -Confirm:$false -Force };" ^
 "Write-Host 'DONE.'; pause"
