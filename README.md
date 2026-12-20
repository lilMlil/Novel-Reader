# Novel Reader

Android 8.0+ (API 26). Reads a selected visual novel dialogue box over other apps, including games that draw text directly onto a surface. The UI is in English. Russian and English select recognition and speech.

## Install on a phone

1. Open [Android debug](https://github.com/lilMlil/Novel-Reader/actions/workflows/debug.yml) while signed into GitHub. Select a successful main run and download **Novel-Reader-debug** from Artifacts.
2. Extract the ZIP, open **app-debug.apk**, and allow installation from that file manager if Android prompts. You can turn this permission off afterwards. Alternatively use `adb install -r app-debug.apk` over USB.
3. Different CI runs can use different debug signing keys. If Android rejects an update for a signature mismatch, uninstall the old debug build first. This clears profiles.
4. In Android text-to-speech settings, install the offline Russian or English voice and play a sample in airplane mode. The game and reader can both play audio. Lower game volume if needed.

## Read a game

* Launch Novel Reader, enter a game profile name, choose the language, and adjust speed and pitch. Reuse exactly the same profile to restore a box. Stop before changing profiles.
* Press **Start**, permit drawing over apps, return to the reader, and allow notifications. Approve sharing the **entire screen**. Android may require fresh consent each time.
* Open the game. Drag ☰ away from the dialogue, tap **Area**, then drag diagonally across just the text. A tap cancels. Set a separate box for portrait and landscape. Repeat Area to replace it.
* Tap ☰ to collapse or expand. Ⅱ pauses capture and stops speech. ▶ resumes detection. ↻ replays the last stable line. Use **Stop** on the overlay, main screen or notification before switching to sensitive content.
* Turn on **Reader panel** for white text on a dark background. With sentence pauses enabled, yellow marks the current sentence. With splitting off, the whole utterance is highlighted. Set the gap to zero for sentence highlighting without extra silence.
* Speaker detection accepts a leading label like `Анна: Привет!`. The switch either raises the label pitch or removes the label. Unmarked names are ordinary text.

## Build and test

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME or configure sdk.dir in local.properties. Android Studio can import the project root. The first build needs internet for Gradle, Google Maven, Maven Central and the Tesseract4Android AAR from JitPack.

```sh
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use gradlew.bat on Windows. Dependency versions are in gradle/libs.versions.toml. Every push runs the tests and assembles the debug APK.

### Device checks by stage

1. Launch from the icon. Check the language chips, speed and pitch sliders.
2. Start, grant permissions and switch apps. Drag and collapse the controls. Stop from the notification and check that all overlays disappear.
3. Select a region in each orientation. Also try a tap to cancel, screen off/on and revoking projection from Android. After revocation, restart from the launcher.
4. In airplane mode, try English and Russian on light and dark dialogue boxes. Stage four used temporary on-screen messages. In the complete app enable Reader panel to inspect recognition.
5. Advance while speech is playing. Confirm replacement after two matching readings, silence on unchanged text, and manual replay. Try slow typewriter text.
6. Enable the panel, enlarge both fonts, adjust sentence pauses and toggle speaker names. Restart with the same profile, then try another profile to verify that areas stay separate.

## Privacy and limitations

* No account, analytics integration or internet permission. Android MediaProjection delivers full display buffers. Only selected pixels are copied for OCR. The app saves settings and normalized rectangles in DataStore, never screenshots or dialogue. Use a trusted system TTS engine. Only voices advertised as installed and offline are selected.
* Full-screen sharing continues across apps. Foreground package names are unavailable with the requested permissions. Profiles are manual and do not restrict capture to a particular game. Pause before leaving a game. Some games block overlays or screen capture, and protected surfaces may appear black.
* English uses bundled ML Kit Latin. Russian uses Tesseract with bundled rus+eng data. The tessdata_fast files come from Debian tesseract-ocr-rus and tesseract-ocr-eng. Apache 2.0 license and notices are in app/src/main/assets.
* Grayscale, contrast, inversion and local thresholding help with changing backgrounds. Decorative fonts, noisy artwork, overlapping controls and very small letters can still confuse OCR. Keep controls outside the box. Leave room above or below for the panel.
* Sampling targets about three frames per second, slowing to about one when unchanged. Recognition speed depends on the device and region size. Two equal readings can still catch a long mid-line pause. Identical consecutive dialogue is suppressed even after a blank. Use replay when needed.
* Android or the device vendor may stop capture on lock or process death. The service never reuses a grant or silently restarts sharing. Start again if the notification disappears.
