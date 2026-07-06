#!/bin/bash
# Clean and build release APK
echo "Cleaning project..."
./gradlew clean

echo "Building release APK..."
./gradlew assembleRelease

echo "Build finished! APK is located at:"
echo "app/build/outputs/apk/release/app-release.apk"
