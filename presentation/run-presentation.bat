@echo off
setlocal EnableExtensions
chcp 65001 >nul 2>&1
title One Cainta Console - Presentation
cd /d "%~dp0"

set "JAR=%~dp0OneCaintaConsole.jar"
set "JAVA_EXE="

if not exist "%JAR%" (
    echo [ERROR] OneCaintaConsole.jar is missing from this folder.
    echo Copy the whole presentation folder, not just the .bat file.
    echo.
    pause
    exit /b 1
)

rem 1) Portable runtime shipped with this folder
if exist "%~dp0runtime\bin\java.exe" set "JAVA_EXE=%~dp0runtime\bin\java.exe"
if not defined JAVA_EXE if exist "%~dp0jre\bin\java.exe" set "JAVA_EXE=%~dp0jre\bin\java.exe"
if not defined JAVA_EXE if exist "%~dp0jdk\bin\java.exe" set "JAVA_EXE=%~dp0jdk\bin\java.exe"

rem 2) JAVA_HOME
if not defined JAVA_EXE if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not defined JAVA_EXE if defined JAVA_HOME if exist "%JAVA_HOME%\jre\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\jre\bin\java.exe"

rem 3) PATH, but ignore the Windows Store java.exe alias
if not defined JAVA_EXE for %%J in (java.exe) do if not defined JAVA_EXE set "JAVA_EXE=%%~$PATH:J"
if defined JAVA_EXE echo %JAVA_EXE% | findstr /i "WindowsApps" >nul && set "JAVA_EXE="

rem 4) Common install folders
if not defined JAVA_EXE call :find_common

rem 5) Make sure the candidate actually runs
if defined JAVA_EXE (
    "%JAVA_EXE%" -version >nul 2>&1
    if errorlevel 1 set "JAVA_EXE="
)
if not defined JAVA_EXE call :find_common

if defined JAVA_EXE goto :run

:no_java
echo.
echo No usable Java runtime was found on this PC.
echo.
echo Options:
echo   1. Copy a portable JRE into "%~dp0runtime" so that
echo      "%~dp0runtime\bin\java.exe" exists.
echo   2. Connect to the internet and let this script download a
echo      temporary Temurin JRE 8 into %%TEMP%% (about 40 MB).
echo   3. Install Java 8 or newer, then run this script again.
echo.
set "ANSWER="
set /p "ANSWER=Download a temporary Java runtime now? (y/n): "
if /i not "%ANSWER%"=="y" goto :no_java_exit

call :download_jre
if not defined JAVA_EXE goto :no_java_exit

:run
echo.
echo Using Java: "%JAVA_EXE%"
echo Starting One Cainta Console...
echo.
"%JAVA_EXE%" -Dfile.encoding=UTF-8 -jar "%JAR%"
set "RC=%ERRORLEVEL%"
echo.
if not "%RC%"=="0" (
    echo The program exited with code %RC%.
    echo If this is an "UnsupportedClassVersionError", install Java 8 or newer.
)
pause
exit /b %RC%

:no_java_exit
echo.
echo No Java runtime was started. The program cannot run yet.
echo.
pause
exit /b 1

:download_jre
set "ARCH=x64"
if /i "%PROCESSOR_ARCHITECTURE%"=="x86" set "ARCH=x86"
set "ZIP=%TEMP%\onecainta-jre.zip"
set "DIR=%TEMP%\onecainta-jre"
echo.
echo Downloading Temurin JRE 8 (%ARCH%)...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest -Uri 'https://api.adoptium.net/v3/binary/latest/8/ga/windows/%ARCH%/jre/hotspot/normal/eclipse?project=jdk' -OutFile '%ZIP%'"
if errorlevel 1 goto :download_failed
if exist "%DIR%" rmdir /s /q "%DIR%"
powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -LiteralPath '%ZIP%' -DestinationPath '%DIR%' -Force"
if errorlevel 1 goto :download_failed
for /f "delims=" %%J in ('dir /b /s "%DIR%\java.exe" 2^>nul') do if not defined JAVA_EXE set "JAVA_EXE=%%J"
if not defined JAVA_EXE goto :download_failed
echo Using temporary Java: "%JAVA_EXE%"
exit /b 0

:download_failed
echo.
echo The download or extraction failed.
echo Check the internet connection, or copy a JRE into "%~dp0runtime".
exit /b 1

:find_common
for /d %%D in ("C:\Program Files\Java\jre*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files\Java\jdk*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files\Eclipse Adoptium\jre*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files\Microsoft\jdk*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files\Zulu\zulu*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files\Amazon Corretto\jdk*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files (x86)\Java\jre*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("C:\Program Files (x86)\Java\jdk*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("%LOCALAPPDATA%\Programs\Eclipse Adoptium\jdk*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
for /d %%D in ("%LOCALAPPDATA%\Programs\Microsoft\jdk*") do if not defined JAVA_EXE if exist "%%~D\bin\java.exe" set "JAVA_EXE=%%~D\bin\java.exe"
exit /b 0
