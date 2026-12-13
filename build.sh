#!/bin/bash
set -e

chmod +x ./gradlew
./gradlew assembleRelease "$@"
cp -f build/outputs/apk/release/AirBuds-release.apk AirBuds.apk
echo "Successfully built AirBuds.apk (Compose Release)!"
