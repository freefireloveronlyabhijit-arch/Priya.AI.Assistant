@echo off
echo Cleaning project...
call gradlew.bat clean

echo Building release APK...
call gradlew.bat assembleRelease

echo Build finished! APK is located at:
echo app\build\outputs\apk\release\app-release.apk
