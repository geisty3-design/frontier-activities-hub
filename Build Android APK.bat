@echo off
cd /d "%~dp0android"
echo Building Frontier Activities Hub signed Release APK...
gradle testDebugUnitTest assembleRelease
echo.
echo Signed APK ready at: android\app\build\outputs\apk\release\app-release.apk
pause
