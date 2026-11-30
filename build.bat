@echo off
setlocal
cd /d "%~dp0"

rem ---- locate a JDK (PATH first, then the default Temurin install folder) ----
set "JAVAC=javac"
set "JAR=jar"
where javac >nul 2>nul
if errorlevel 1 (
    for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-*") do (
        set "JAVAC=%%D\bin\javac.exe"
        set "JAR=%%D\bin\jar.exe"
    )
)

if exist out rmdir /s /q out
mkdir out

echo Compiling...
"%JAVAC%" -encoding UTF-8 -d out -sourcepath src src\com\jayanagar\traffic\Main.java
if errorlevel 1 (
    echo Build FAILED.
    exit /b 1
)

"%JAR%" --create --file TrafficSimulator.jar --main-class com.jayanagar.traffic.Main -C out .
if errorlevel 1 (
    echo Packaging FAILED.
    exit /b 1
)
echo Build OK: TrafficSimulator.jar
