@echo off
title Nocturne Core - Launch Client
cd /d "%~dp0"

if not exist "gradlew.bat" goto no_gradle

echo Checking Java version...
java -version
if errorlevel 1 goto no_java

echo.
echo Compiling and launching Minecraft Client with Nocturne Core...
call gradlew.bat runClient
if errorlevel 1 goto build_fail

echo.
echo Session ended.
pause
exit /b 0

:no_gradle
echo [ERROR] gradlew.bat was not found in this folder.
echo Extract this ZIP into E:\DEV\NocturneProject alongside build.gradle.
pause
exit /b 1

:no_java
echo.
echo [ERROR] Java not found in PATH. Install Eclipse Temurin JDK 25 from adoptium.net.
pause
exit /b 1

:build_fail
echo.
echo [ERROR] Launch failed. Copy or screenshot the error above to fix it.
pause
exit /b 1
