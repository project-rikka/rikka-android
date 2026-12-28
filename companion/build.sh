#!/usr/bin/env bash
# Builds Rikka's own part of the system, small programs that need Android's framework, into the file given.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
tools="$(ls -d "$ANDROID_HOME"/build-tools/* | sort --version-sort | tail -1)"
platform="$(ls -d "$ANDROID_HOME"/platforms/android-[0-9]* | sort --version-sort | tail -1)/android.jar"
work="$(mktemp -d)"
javac -source 17 -target 17 -classpath "$platform" -d "$work" $(find "$here/java" -name '*.java')
"$tools/d8" --release --min-api 36 --lib "$platform" --output "$1" $(find "$work" -name '*.class')
