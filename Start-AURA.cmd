@echo off
setlocal
cd /d "%~dp0"
set "PY=.venv\Scripts\python.exe"
if not exist "%PY%" (
  if "%AURA_OFFLINE%"=="1" goto failed
  py -3.12 -m venv .venv || goto failed
)
"%PY%" -c "import PIL, mcp, cryptography, tkinter, pydantic" 2>nul
if errorlevel 1 (
  if "%AURA_OFFLINE%"=="1" goto failed
  "%PY%" -m pip install -r companion\requirements.txt || goto failed
)
"%PY%" companion\aura.py --check || goto failed
echo Install Node.js 24 LTS if Nova memory reports unavailable. No npm install needed.
echo Enter your private Wi-Fi IPv4 from ipconfig, or press Enter for desktop only.
set "AURA_IP="
set /p "AURA_IP=IP: "
"%PY%" -c "import os,sys; sys.path.insert(0,'companion'); import overlay,aura; overlay.run(os.getenv('AURA_IP'),aura.serve,aura.ask,aura.DB,aura.chat)" || goto failed
exit /b 0
:failed
echo Check Python 3.12 and the local setup above.
pause
exit /b 1
