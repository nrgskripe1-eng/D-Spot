@echo off
setlocal

set "TARGET_DIR=%~1"
if "%TARGET_DIR%"=="" (
    set /p "TARGET_DIR=Enter target folder (default: G:\DSpotBuild): "
)
if "%TARGET_DIR%"=="" (
    set "TARGET_DIR=G:\DSpotBuild"
)

echo.
echo Building D-Spot portable executable...
call "%~dp0gradlew.bat" :desktopApp:createDistributable --console=plain
if errorlevel 1 (
    echo.
    echo [ERROR] Build failed!
    pause
    exit /b 1
)

set "SRC_DIR=%~dp0desktopApp\build\compose\binaries\main\app"
if not exist "%SRC_DIR%" (
    echo.
    echo [ERROR] Desktop build output not found at "%SRC_DIR%"
    pause
    exit /b 1
)

echo.
echo Copying Desktop portable build to "%TARGET_DIR%"...
if not exist "%TARGET_DIR%" mkdir "%TARGET_DIR%"
robocopy "%SRC_DIR%" "%TARGET_DIR%" /MIR /NFL /NDL /NJH /NJS
if errorlevel 8 (
    echo.
    echo [ERROR] Desktop copy failed!
    pause
    exit /b 1
)

echo.
echo [SUCCESS] Desktop: "%TARGET_DIR%\D-Spot\D-Spot.exe"
pause

