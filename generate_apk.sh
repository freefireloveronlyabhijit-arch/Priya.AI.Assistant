#!/bin/bash
echo "Building Release APK..."
./gradlew assembleRelease

echo "Copying APK to workspace root..."
cp app/build/outputs/apk/release/app-release.apk ./app-release.apk

echo "Done! The APK is now available in the project files as 'app-release.apk'."
