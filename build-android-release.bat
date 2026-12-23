@echo off
setlocal

set "TARGET_DIR=%~1"
if "%TARGET_DIR%"=="" (
    set /p "TARGET_DIR=Enter target folder (default: G:\DSpotBuild\Android): "
)
if "%TARGET_DIR%"=="" (
    set "TARGET_DIR=G:\DSpotBuild\Android"
)

echo.
echo Building D-Spot Android Release APK...
call "%~dp0gradlew.bat" :androidApp:assembleRelease --console=plain
if errorlevel 1 (
    echo.
    echo [ERROR] Android Release build failed!
    pause
    exit /b 1
)

set "APK_DIR=%~dp0androidApp\build\outputs\apk\release"
if not exist "%APK_DIR%\*.apk" (
    echo.
    echo [ERROR] Release APK not found at "%APK_DIR%"
    pause
    exit /b 1
)

echo.
echo Copying Android Release APK to "%TARGET_DIR%"...
if not exist "%TARGET_DIR%" mkdir "%TARGET_DIR%"
copy /Y "%APK_DIR%\*.apk" "%TARGET_DIR%\" >nul
if errorlevel 1 (
    echo.
    echo [ERROR] Copy failed!
    pause
    exit /b 1
)

echo.
echo [SUCCESS] Android Release APK copied to "%TARGET_DIR%"
pause

