@echo off
cd /d "%~dp0"
adb install -r "android\app\build\outputs\apk\release\app-release.apk"
pause
