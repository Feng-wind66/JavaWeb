@echo off
setlocal
cd /d "%~dp0"
if exist ".env" for /f "tokens=1,2 delims==" %%A in (.env) do if /i "%%A"=="GRADE_PORT" if not defined GRADE_PORT set "GRADE_PORT=%%B"
if not defined GRADE_PORT set "GRADE_PORT=8080"
docker info >nul 2>&1
if errorlevel 1 (
  echo Start Docker Desktop in Linux container mode and try again.
  pause
  exit /b 1
)
docker compose up -d --build --wait
if errorlevel 1 (
  echo Startup failed. See the logs below.
  docker compose logs --tail 50
  pause
  exit /b 1
)
start "" "http://127.0.0.1:%GRADE_PORT%/"
echo Run docker compose down to stop the application and keep your data.
pause
