@echo off
REM Windows wrapper: runs the bash validation script through Git Bash (installed with Git for Windows).
REM Usage: scripts\validate.cmd [quick|full|device|reset]
set "MODE=%~1"
if "%MODE%"=="" set "MODE=quick"
where bash >nul 2>nul
if errorlevel 1 (
  echo bash not found. Install Git for Windows ^(includes Git Bash^) or use WSL, then retry.
  exit /b 2
)
bash "%~dp0validate.sh" %MODE%
exit /b %errorlevel%
