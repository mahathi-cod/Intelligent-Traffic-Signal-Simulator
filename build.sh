#!/usr/bin/env sh
# Builds TrafficSimulator.jar (works in Git Bash / Linux / macOS).
set -e
cd "$(dirname "$0")"

JAVAC=javac
JAR=jar
if ! command -v javac >/dev/null 2>&1; then
    for d in "/c/Program Files/Eclipse Adoptium"/jdk-*; do
        JAVAC="$d/bin/javac"
        JAR="$d/bin/jar"
    done
fi

rm -rf out
mkdir -p out
echo "Compiling..."
"$JAVAC" -encoding UTF-8 -d out -sourcepath src src/com/jayanagar/traffic/Main.java
"$JAR" --create --file TrafficSimulator.jar --main-class com.jayanagar.traffic.Main -C out .
echo "Build OK: TrafficSimulator.jar"
