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

## Tune Russian speech

1. Choose **Русский**, then open **Engine**. The first choice follows the system default. Android supplies the list of installed engines. When there is only one, links to Google Speech Services and RHVoice appear below it. Install Russian voice data in the engine's settings, then return to Novel Reader.
2. Open **Voice**. Auto picks the highest quality rating reported by the selected engine. Compare voices with **Test voice** before sharing your screen. The preview uses the same pitch, speed, dictionary and pauses as game dialogue. The app remembers voice names separately for each engine choice, language and offline/online mode in DataStore. An unavailable offline voice falls back to Auto.
3. Enable **Clarity mode · Russian**. At speed 1.0, speech runs at 0.85×. The speed slider still applies. Internal commas, dashes and ellipses insert 140, 220 and 360 ms of silence respectively. These pauses use Android's silent utterances independently of the sentence pause slider. Decimal commas and hyphenated words stay together.
4. Under **Pronunciation dictionary**, enter a word and its spoken spelling. For example, try replacing `Анна` with `А́нна` and press **Test voice**. Tap an entry to edit it or **Remove** to delete it. Matching ignores case, uses whole words and runs once. Replacements can contain multiple words. Stress mark support varies by engine. The reader panel keeps the original spelling.
5. The app joins OCR line breaks, repairs hyphenated line wraps, removes stray symbols and collapses punctuation runs before comparing frames. This can lose meaningful symbols or join a genuine compound across a line break.

### Optional network synthesis

**Online neural voice (requires internet)** is off by default. Turn it on and select a compatible network voice. The engine may send text, including dictionary replacements, to its provider. Avoid using this mode with sensitive content. Switching engines returns to offline mode. If no network voice is available, choose another engine or disable this option. Android reports network requirements but does not certify whether a voice uses neural synthesis. Check the engine's documentation.

The default implementation uses Android TTS for both modes. The engine handles network access under its own permissions. To add a provider, implement `SpeechProvider` and supply an online `ProviderFactory` when constructing `Speech`. Providers must stop pending playback on interruption, release resources on close and deliver highlights on the main thread.

### Voice checks on a phone

Test two voices, restart the app and confirm the last selection. Compare the sample with clarity on and off, then try changing Анна in the dictionary. Test offline in airplane mode. If the engine offers network voices, test one with internet enabled and switch back. In a game, advance during a pause and check that the previous line does not resume.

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

* Android grants the INTERNET permission at installation without a runtime prompt. OCR runs on the device and online speech is off by default. Android MediaProjection delivers full display buffers. Only selected pixels are copied for OCR. The app saves settings, pronunciation entries and normalized rectangles in DataStore, never screenshots or dialogue. Use a trusted system TTS engine. Offline mode selects only voices advertised as installed and local. Network synthesis is optional and handled by the selected engine.
* Full-screen sharing continues across apps. Foreground package names are unavailable with the requested permissions. Profiles are manual and do not restrict capture to a particular game. Pause before leaving a game. Some games block overlays or screen capture, and protected surfaces may appear black.
* English uses bundled ML Kit Latin. Russian uses Tesseract with bundled rus+eng data. The tessdata_fast files come from Debian tesseract-ocr-rus and tesseract-ocr-eng. Apache 2.0 license and notices are in app/src/main/assets.
* Grayscale, contrast, inversion and local thresholding help with changing backgrounds. Decorative fonts, noisy artwork, overlapping controls and very small letters can still confuse OCR. Keep controls outside the box. Leave room above or below for the panel.
* Sampling targets about three frames per second, slowing to about one when unchanged. Recognition speed depends on the device and region size. Two equal readings can still catch a long mid-line pause. Identical consecutive dialogue is suppressed even after a blank. Use replay when needed.
* Android or the device vendor may stop capture on lock or process death. The service never reuses a grant or silently restarts sharing. Start again if the notification disappears.
