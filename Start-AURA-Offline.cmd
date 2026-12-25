@echo off
setlocal
cd /d "%~dp0"
set "AURA_OFFLINE=1"
if not exist ".venv\Scripts\python.exe" goto setup
".venv\Scripts\python.exe" -c "import PIL, mcp, cryptography, tkinter, pydantic" 2>nul
if errorlevel 1 goto setup
call Start-AURA.cmd
exit /b %errorlevel%
:setup
echo Offline launch never installs packages. Run Start-AURA.cmd once with internet to prepare this folder.
pause
exit /b 1
