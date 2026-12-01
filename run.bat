@echo off
REM ============================================================
REM  One Cainta Console - compile and run
REM  Requires JDK 8+ (javac and java on PATH)
REM ============================================================
setlocal
cd /d "%~dp0"

if not exist out mkdir out

echo Compiling...
javac -d out -sourcepath src src\onecainta\Main.java
if errorlevel 1 (
    echo.
    echo Build failed. Install a JDK 8 or newer and make sure javac is on your PATH.
    echo.
    pause
    exit /b 1
)

echo Starting One Cainta Console...
echo.
java -cp out onecainta.Main
