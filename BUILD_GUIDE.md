# SHUNYX OS — Build Guide

## 1. Development Environment
- **JDK**: Java 17 or Java 21 (verified with JDK 21.0.10)
- **Gradle**: `9.5.1` (included via `./gradlew`)
- **Android Gradle Plugin (AGP)**: `9.2.1` (built-in Kotlin enabled; do not add `org.jetbrains.kotlin.android`)
- **Kotlin Compose Plugin**: `2.2.10`
- **Android SDK**:
  - `compileSdk = 36`
  - `minSdk = 26` (Android 8.0)
  - `targetSdk = 36`

## 2. Setting Up Android SDK
1. Install Android Studio or Android SDK Command-Line Tools.
2. Install SDK Platform 36 (`platforms;android-36`) and Android SDK Build-Tools.
3. Either set `ANDROID_HOME` or create `local.properties` at the project root:
   ```properties
   sdk.dir=/Users/<your-user>/Library/Android/sdk
   ```

## 3. Build Commands
From the project root:

```bash
# Run JVM unit tests
./gradlew :app:testDebugUnitTest

# Run Android Lint
./gradlew :app:lintDebug

# Build Debug APK
./gradlew :app:assembleDebug

# Build Release APK (unsigned unless signingConfig is configured)
./gradlew :app:assembleRelease
```

- **Debug APK Output**: `app/build/outputs/apk/debug/app-debug.apk`
- **Release APK Output**: `app/build/outputs/apk/release/app-release-unsigned.apk` (until signed)

## 4. Production Release Signing
No signing keys or passwords are stored in the repository. To sign a production release:
1. Generate a private keystore:
   ```bash
   keytool -genkeypair -v -keystore shunyx-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias shunyx
   ```
2. Store `shunyx-release.jks` and `keystore.properties` **outside** version control (never commit passwords or `.jks` files).
3. Configure `signingConfigs.create("release")` in `app/build.gradle.kts` reading from `keystore.properties` or environment variables, then run `./gradlew :app:assembleRelease`.

## 5. Troubleshooting
- **`SDK location not found`**: Ensure `ANDROID_HOME` is set or `local.properties` contains a valid `sdk.dir` with `platforms/android-36`.
- **`Cannot add extension with name 'kotlin'`**: Do not apply `org.jetbrains.kotlin.android`; AGP 9.2.1 provides built-in Kotlin support.
