@echo off
title Nocturne - Package GitHub Release v1.0.0
cd /d "%~dp0"

if not exist "gradlew.bat" goto no_gradle

echo [1/3] Syncing NocturneAbyss shader pack into repository folder...
if exist "run\shaderpacks\NocturneAbyss\shaders" goto sync_from_run
if exist "shaderpack\NocturneAbyss\shaders" goto skip_sync
echo [WARN] NocturneAbyss shader folder not found in run\shaderpacks or shaderpack\.
goto build_step

:sync_from_run
if not exist "shaderpack" mkdir "shaderpack"
if exist "shaderpack\NocturneAbyss" rmdir /s /q "shaderpack\NocturneAbyss"
xcopy /e /i /y "run\shaderpacks\NocturneAbyss" "shaderpack\NocturneAbyss" >nul
echo       Synced run\shaderpacks\NocturneAbyss -^> shaderpack\NocturneAbyss
goto build_step

:skip_sync
echo       Using existing shaderpack\NocturneAbyss

:build_step
echo.
echo [2/3] Compiling Nocturne Core JAR...
call gradlew.bat build
if errorlevel 1 goto build_fail

echo.
echo [3/3] Packaging release artifacts in release\...
if exist "release" rmdir /s /q "release"
mkdir "release"

for %%F in (build\libs\*.jar) do (
    echo %%~nxF | findstr /i "sources" >nul
    if errorlevel 1 copy /y "%%F" "release\" >nul
)

if exist "shaderpack\NocturneAbyss\shaders" (
    powershell -NoProfile -Command "Compress-Archive -Path 'shaderpack\NocturneAbyss' -DestinationPath 'release\NocturneAbyss-v2.3.zip' -Force"
)

echo.
echo [SUCCESS] Release files ready inside: release\
dir /b "release"
echo.
echo You can now commit and push shaderpack\ + src\ to GitHub,
echo and upload the files from release\ to GitHub Releases.
pause
exit /b 0

:no_gradle
echo [ERROR] gradlew.bat was not found in this folder.
pause
exit /b 1

:build_fail
echo.
echo [ERROR] Gradle build failed. Check the output above.
pause
exit /b 1
