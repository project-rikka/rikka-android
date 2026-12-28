#!/usr/bin/env bash
# Builds the app Rikka tries its Android support with, into the file given.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
tools="$(ls -d "$ANDROID_HOME"/build-tools/* | sort --version-sort | tail -1)"
platform="$(ls -d "$ANDROID_HOME"/platforms/android-[0-9]* | sort --version-sort | tail -1)/android.jar"
work="$(mktemp -d)"
mkdir "$work/raw"
ffmpeg -loglevel error -f lavfi -i testsrc2=size=320x240:rate=30 -f lavfi -i sine=frequency=330 -t 5 \
    -c:v libx264 -pix_fmt yuv420p -c:a aac "$work/raw/clip.mp4"
"$tools/aapt2" compile -o "$work" "$work/raw/clip.mp4"
"$tools/aapt2" compile --dir "$here/res" -o "$work/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest "$here/AndroidManifest.xml" -o "$work/bare.apk" "$work/resources.zip" "$work/raw_clip.mp4.flat"
javac -source 17 -target 17 -classpath "$platform" -d "$work/classes" $(find "$here/java" -name '*.java')
"$tools/d8" --release --min-api 26 --lib "$platform" --output "$work" $(find "$work/classes" -name '*.class')
(cd "$work" && zip --quiet bare.apk classes.dex)
"$tools/zipalign" -f 4 "$work/bare.apk" "$work/aligned.apk"
keytool -genkeypair -keystore "$work/key" -storepass probe-key -alias probe -keyalg RSA -keysize 2048 -validity 10000 -dname CN=probe
"$tools/apksigner" sign --ks "$work/key" --ks-pass pass:probe-key --out "$1" "$work/aligned.apk"
