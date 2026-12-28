# Building Echo Music

This guide explains how to build and install Echo Music yourself, without any assistant.

## 1. Install the prerequisites

You need:

- **JDK 21**
- **Android SDK** — Android Studio installs this automatically, or install the
  Android command-line tools yourself
- `git` — only if cloning the repository again

Check your Java version:

```bash
java -version
```

It must report version **21** (a different version causes errors such as
"Unsupported class file major version").

## 2. Point Gradle to your SDK

Edit `local.properties` in the project root and set `sdk.dir` to your real
SDK path, for example:

```properties
sdk.dir=/home/huy/Android/Sdk
```

> `local.properties` is machine-specific and is **not** committed to git.
> Never commit it.

Alternatively, avoid editing the file and set it for the current shell session:

```bash
export ANDROID_HOME=/home/huy/Android/Sdk
export PATH=$PATH:$ANDROID_HOME/platform-tools
```

## 3. Open the project folder

```bash
cd /home/huy/Projects/Echo-Music
chmod +x gradlew
```

## 4. Quick check (compile only)

Before building a full APK, verify your setup with a compile-only task:

```bash
./gradlew :app:compileUniversalGmsDebugKotlin
```

If this succeeds, your setup is correct.

## 5. Build the APK

```bash
./gradlew assembleUniversalGmsDebug
```

When it finishes, locate the APK:

```bash
find app/build/outputs -name "*.apk"
```

Copy the APK to your phone and install it, or install it directly over USB
(with USB debugging enabled on the phone):

```bash
./gradlew installUniversalGmsDebug
```

> Always use the **Universal GMS** variant for development builds
> (`assembleUniversalGmsDebug` / `installUniversalGmsDebug`). The app ships
> as a single GMS build variant; there is no FOSS flavor.

## 6. Run the tests (optional)

```bash
./gradlew :app:testUniversalGmsDebugUnitTest
./gradlew :core:testDebugUnitTest
```

## Alternative: build with Android Studio

1. Open Android Studio → **Open** → select the project folder
   (`/home/huy/Projects/Echo-Music`).
2. Let it sync Gradle — it picks up your SDK automatically.
3. Select the **universalGmsDebug** build variant.
4. Go to **Build → Build APK(s)**, or press **Run ▶** with your phone connected.

## Release build (optional)

Release builds need signing credentials provided as environment variables:

```bash
export STORE_PASSWORD=...
export KEY_ALIAS=...
export KEY_PASSWORD=...
./gradlew assembleUniversalGmsRelease
```

The keystore is expected at `app/keystore/release.keystore`. Never commit
keystores or real credential files.

## Troubleshooting

| Error | Cause & fix |
| --- | --- |
| `SDK location not found` | Step 2 is wrong — set a valid `sdk.dir` in `local.properties` or export `ANDROID_HOME` |
| `Unsupported class file major version` | Your Java is not 21 — install JDK 21 and point `JAVA_HOME` at it |
| `Permission denied: ./gradlew` | Run `chmod +x gradlew` (step 3) |
| Build succeeds but nothing installs | Enable USB debugging on the phone, or copy the APK from `app/build/outputs` manually |
