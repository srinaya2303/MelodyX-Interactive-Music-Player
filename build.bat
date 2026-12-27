@echo off
setlocal
cd /d "%~dp0"

set "JAVAC=javac"
where javac >nul 2>nul
if errorlevel 1 (
    if exist "C:\Users\DELL\.jdks\openjdk-25.0.2\bin\javac.exe" (
        set "JAVAC=C:\Users\DELL\.jdks\openjdk-25.0.2\bin\javac.exe"
    ) else (
        echo [ERROR] JDK not found. Install OpenJDK or add javac to PATH.
        pause
        exit /b 1
    )
)

if not exist out mkdir out
echo Compiling MelodyX source files...
"%JAVAC%" -cp "lib\jlayer-1.0.1.jar" -d out src\*.java
if errorlevel 1 (
    echo [ERROR] Compilation failed.
    pause
    exit /b 1
)

echo [OK] Build complete! Run run.bat to launch MelodyX.
endlocal
