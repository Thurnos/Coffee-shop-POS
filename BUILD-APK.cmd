@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0run-windows.ps1" -BuildOnly %*
set "RC=%ERRORLEVEL%"
echo.
if not "%RC%"=="0" echo Operation failed. Review the error above.
pause
exit /b %RC%
