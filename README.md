# AndroidINC HelloApp

This repository contains an Android app that displays white text "hello" in the middle of the screen.

## Build the APK locally

1. Install Android Studio and the Android SDK.
2. Open this project in Android Studio.
3. Build > Generate Signed Bundle / APK...

## GitHub Actions CI/CD

The `.github/workflows/android-release.yml` file will automatically build the `.apk` file on every push to `main`, on `v*` tags, or when run manually from the Actions tab. It uploads the APK as a workflow artifact and, on `main`/tags, attaches it to a GitHub Release.

## Features

- Simple Android app
- White "hello" text centered on a black background
- Built with Kotlin and Material Components
