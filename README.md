# Commakin: Grammar Checker

An Android app that finds and fixes grammar and spelling mistakes in any app. Everything runs on the phone: the app has no internet permission.

[Website](https://sameer348.github.io/Commakin-Grammar-Checker/) · [Privacy Policy](https://sameer348.github.io/Commakin-Grammar-Checker/privacy.html)

![Commakin](store/graphics/feature_graphic_1024x500.png)

## How it works

- `engine/` is a small Rust bridge around [Harper](https://github.com/Automattic/harper), with extra rules for common South Asian English mistakes and better ranking of suggestions.
- `app/` is Kotlin and Jetpack Compose: an editor, a floating comma for other apps (Accessibility Service), a text selection action and a system spell checker.

## Build and test

GitHub Actions (`apk.yml`) builds the engine for three CPU types, runs the engine and unit tests, then drives the app on Android 10 and Android 15 emulators. The release build is checked for the absence of internet permission.

```
cd engine && cargo test --release     # grammar quality
./gradlew testDebugUnitTest           # app logic; needs the .so files from CI to run the app itself
tools/ci.sh shots                     # wait for the newest cloud run and fetch its screenshots
python3 store/art/build.py            # store images
python3 store/listing_pdf.py          # store listing PDF
```

Checks English only (American, British, Canadian, Australian and Indian).
