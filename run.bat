@echo off
setlocal
cd /d "%~dp0"

set "JAVA=java"
where java >nul 2>nul
if errorlevel 1 (
    if exist "C:\Users\DELL\.jdks\openjdk-25.0.2\bin\java.exe" (
        set "JAVA=C:\Users\DELL\.jdks\openjdk-25.0.2\bin\java.exe"
    ) else (
        echo [ERROR] Java runtime not found. Install OpenJDK or add java to PATH.
        pause
        exit /b 1
    )
)

if not exist "out\MelodyXPlayer.class" (
    call build.bat
    if errorlevel 1 exit /b 1
)

start "" "%JAVA%" -cp "out;lib\jlayer-1.0.1.jar" MelodyXPlayer
endlocal
