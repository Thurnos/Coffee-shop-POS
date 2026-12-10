#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
jar=gradle/wrapper/gradle-wrapper.jar
expected=81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f
verify() { printf '%s  %s\n' "$expected" "$1" | sha256sum -c -; }
if [ -f "$jar" ] && verify "$jar"; then exit 0; fi
trap 'rm -f "$jar.download"' EXIT
curl -fL 'https://raw.githubusercontent.com/gradle/gradle/v8.13.0/gradle/wrapper/gradle-wrapper.jar' -o "$jar.download" || curl -fL 'https://services.gradle.org/distributions/gradle-8.13-wrapper.jar' -o "$jar.download"
verify "$jar.download"
mv "$jar.download" "$jar"
