@echo off
setlocal

set "PROJECT_DIR=%~dp0"
if exist "%PROJECT_DIR%gradlew.bat" goto project_ready

rem Allow this launcher to be copied to G:\DSpotBuild and still build the C: project.
set "PROJECT_DIR=C:\Users\Admin\Documents\D-Spot\"
if exist "%PROJECT_DIR%gradlew.bat" goto project_ready

echo ERROR: Could not find gradlew.bat beside this launcher or at:
echo C:\Users\Admin\Documents\D-Spot
pause
exit /b 1

:project_ready
set "GRADLE_USER_HOME=G:\Gradle"
set "TEMP=G:\DSpotTemp"
set "TMP=G:\DSpotTemp"
set "INIT_SCRIPT=G:\Gradle\dspot-build-on-g.init.gradle"
set "PROJECT_CACHE=G:\DSpotBuild\.gradle"
set "LOG_DIR=G:\DSpotBuild\logs"

if not exist "G:\." (
    echo ERROR: G: drive is not available.
    pause
    exit /b 1
)

if not exist "G:\Gradle" mkdir "G:\Gradle"
if not exist "G:\DSpotTemp" mkdir "G:\DSpotTemp"
if not exist "G:\DSpotBuild" mkdir "G:\DSpotBuild"
if not exist "%LOG_DIR%" mkdir "%LOG_DIR%"

if not exist "%INIT_SCRIPT%" (
    echo ERROR: Missing build output redirect script:
    echo %INIT_SCRIPT%
    pause
    exit /b 1
)

pushd "%PROJECT_DIR%"
if errorlevel 1 (
    echo ERROR: Could not open project folder:
    echo %PROJECT_DIR%
    pause
    exit /b 1
)

echo Project: %PROJECT_DIR%

echo ========================================
echo Building D-Spot Android release on G:
echo ========================================
call "%PROJECT_DIR%gradlew.bat" --init-script "%INIT_SCRIPT%" --project-cache-dir "%PROJECT_CACHE%" --no-daemon --max-workers=1 --no-watch-fs :androidApp:assembleRelease > "%LOG_DIR%\android-release.log" 2>&1
if errorlevel 1 goto android_failed

echo Android release build completed.
echo APK output: G:\DSpotBuild\androidApp\outputs\apk\release

echo.
echo ========================================
echo Building D-Spot desktop distribution on G:
echo ========================================
call "%PROJECT_DIR%gradlew.bat" --init-script "%INIT_SCRIPT%" --project-cache-dir "%PROJECT_CACHE%" --no-daemon --max-workers=1 --no-watch-fs :desktopApp:packageDistributionForCurrentOS > "%LOG_DIR%\desktop-distribution.log" 2>&1
if errorlevel 1 goto desktop_failed

echo Desktop distribution build completed.
echo Portable app: G:\DSpotBuild\desktopApp\compose\binaries\main\app\D-Spot
echo MSI installer: G:\DSpotBuild\desktopApp\compose\binaries\main\msi

echo.
echo Both builds completed successfully.
popd
pause
exit /b 0

:android_failed
echo.
echo Android build failed. See:
echo %LOG_DIR%\android-release.log
popd
pause
exit /b 1

:desktop_failed
echo.
echo Desktop build failed. See:
echo %LOG_DIR%\desktop-distribution.log
popd
pause
exit /b 1
