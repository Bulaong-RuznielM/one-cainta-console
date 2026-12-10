@echo off
REM ============================================================
REM  One Cainta Console - compile and run (single file)
REM  Requires JDK 8+ (javac and java on PATH)
REM ============================================================
setlocal
chcp 65001 >nul 2>&1
cd /d "%~dp0"

if not exist out mkdir out

echo Compiling...
javac -encoding UTF-8 -d out OneCaintaConsole.java
if errorlevel 1 (
    echo.
    echo Build failed. Install a JDK 8 or newer and make sure javac is on your PATH.
    echo.
    pause
    exit /b 1
)

echo Starting One Cainta Console...
echo.
java -Dfile.encoding=UTF-8 -cp out OneCaintaConsole
