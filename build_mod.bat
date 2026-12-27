@echo off
title Nocturne Core - Build Final JAR
cd /d "%~dp0"

if not exist "gradlew.bat" goto no_gradle

echo Building final .jar file...
call gradlew.bat build
if errorlevel 1 goto build_fail

echo.
echo [SUCCESS] The compiled mod is in: build\libs\
pause
exit /b 0

:no_gradle
echo [ERROR] gradlew.bat was not found in this folder.
pause
exit /b 1

:build_fail
echo.
echo [ERROR] Build failed. Check the error output above.
pause
exit /b 1
