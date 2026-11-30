@echo off
setlocal
cd /d "%~dp0"

rem Usage:  run.bat            -> GUI
rem         run.bat --console  -> console menu version

set "JAVA=java"
where java >nul 2>nul
if errorlevel 1 (
    for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-*") do set "JAVA=%%D\bin\java.exe"
)

if not exist TrafficSimulator.jar call build.bat || exit /b 1
"%JAVA%" -Dsun.java2d.d3d=true -jar TrafficSimulator.jar %*
