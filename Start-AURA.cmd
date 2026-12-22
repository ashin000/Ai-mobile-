@echo off
setlocal
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
  py -3.12 -m venv .venv || goto failed
)
".venv\Scripts\python.exe" -c "import PIL, pyautogui, mcp, cryptography, tkinter" 2>nul
if errorlevel 1 (
  ".venv\Scripts\python.exe" -m pip install -r companion\requirements.txt || goto failed
)
echo Enter your private Wi-Fi IPv4 from ipconfig, or press Enter for desktop only.
set "AURA_IP="
set /p "AURA_IP=IP: "
".venv\Scripts\python.exe" -c "import os,sys; sys.path.insert(0,'companion'); import overlay,aura; overlay.run(os.getenv('AURA_IP'),aura.serve,aura.ask,aura.DB)" || goto failed
exit /b 0
:failed
echo Check Python 3.12, pip and network access above.
pause
exit /b 1
