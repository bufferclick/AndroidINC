#!/bin/bash
# Download and run Gradle Wrapper
set -e

DIR=$(cd "$(dirname "$0")" && pwd)
GRADLE_VERSION=8.5
GRADLE_WRAPPER_JAR="gradle-wrapper-$GRADLE_VERSION.jar"
GRADLE_WRAPPER_ZIP="gradle-$GRADLE_VERSION-bin.zip"

if [ ! -f "$DIR/gradle/wrapper/$GRADLE_WRAPPER_JAR" ]; then
    echo "Downloading Gradle Wrapper $GRADLE_VERSION..."
    mkdir -p "$DIR/gradle/wrapper"
    curl -sL https://services.gradle.org/distributions/$GRADLE_WRAPPER_ZIP -o "$DIR/$GRADLE_WRAPPER_ZIP"
    unzip -q "$DIR/$GRADLE_WRAPPER_ZIP" -d "$DIR/gradle"
    rm "$DIR/$GRADLE_WRAPPER_ZIP"
fi

java -cp "$DIR/gradle/wrapper/$GRADLE_WRAPPER_JAR" org.gradle.wrapper.GradleWrapperMain "$@"
