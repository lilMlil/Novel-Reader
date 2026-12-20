# Novel Reader

**Personal use only. Do not publish commercially.**

Android 8.0+ (API 26), arm64-v8a only. Reads a selected visual novel dialogue box over other apps, including games that draw text directly onto a surface. The UI is in English. Russian and English select recognition and speech.

## Russian neural voices on the phone

The default is Android system TTS. Keep a Russian offline system voice installed for fallback. The following voices run locally after a one-time download. They are separate from the optional Android network voices.

| Choice | Download | Runtime |
| --- | ---: | --- |
| Silero v4_ru · Aidar, Baya, Kseniya, Xenia, Eugene | 28.0 MB shared | ONNX Runtime Android, 24 kHz |
| Piper Denis · ru_RU medium | 67.2 MB | sherpa-onnx VITS, 22.05 kHz |
| Piper Dmitri · ru_RU medium | 67.2 MB | sherpa-onnx VITS, 22.05 kHz |

1. Stop screen sharing. Open **Voice models** and download the desired model. Keep the app open. Allow about 160 MB free per Piper installation for the temporary archive and extracted data. Cancel removes partial data once pending network reads return. A failed transfer can be retried. After process death, retry to replace abandoned temporary files.
2. Go back, select **Русский**, open **Speech**, select a voice and tap **Test voice**. Change Speed and compare. RTF is synthesis time divided by audio duration, excluding initial model loading. Above 1.0, playback can stall. Try a different model or switch to Android system TTS.
3. Enable airplane mode, test the voice again and read several lines in a game. Advance mid-sentence to check interruption. Stop sharing, delete the selected download, then try the same profile to check Android fallback.
4. **Licenses** on the main screen works offline. Removing the app deletes all downloaded voices.

### Implementation and limitations

* This is the Coqui/VITS-style option using lightweight **Piper** VITS models with Russian eSpeak NG phonemization. No XTTS, Coqui checkpoint, voice cloning or remote synthesis is involved.
* All engines clean OCR and apply dictionary entries before synthesis. Russian neural voices expand unsigned integers up to 999999 in the nominative. Longer numbers and leading zeros are spoken digit by digit. Dates, fractions, grammatical cases, abbreviations and mixed-language dialogue may need manual corrections.
* In Silero spell ё explicitly and place a combining acute after the stressed vowel in a dictionary replacement, e.g. замо́к. The adapter converts it to the model's stress token. Piper relies on its phonemizer. Neural voices use native punctuation, the speed slider and the clarity speed multiplier. Pitch adjustment, raised speaker pitch and extra intra-sentence silence are Android TTS features.
* The app always synthesizes short sentences for neural playback, with a 160-character bound before dictionary expansion. The pause switch controls extra silence. The next sentence is synthesized while AudioTrack streams the current one. Replacing a line cancels playback and queued work. An already executing native call can finish before the next inference starts, and its old result is discarded.
* Models install under private no-backup storage after SHA-256 validation. Missing models, unsupported input and recoverable synthesis errors trigger offline Android TTS. Native crashes, low memory or missing Android voice data can still interrupt playback. No physical device benchmark is included.
* [Silero export instructions and attribution](models/README.md). The upstream catalog provides a Torch package. The project hosts a separately downloadable converted graph in models/, outside APK assets. The Gradle task verifies the upstream sherpa AAR and removes its duplicate runtime. The Microsoft Android library matches the native ORT 1.17.1 symbol version.

## Licenses and credits

Personal use only. Do not distribute this application commercially. License terms belong to the respective upstream owners. Check redistribution and source obligations before sharing builds.

| Component | Terms and source |
| --- | --- |
| Silero Team v4_ru | [Upstream documentation](https://pypi.org/project/silero/) lists CC BY-NC 4.0 for non-base TTS models. [Converted model](models/README.md) under CC BY-NC-SA 4.0. |
| Piper ru_RU Denis and Dmitri medium | [Piper collection](https://huggingface.co/rhasspy/piper-voices) declares MIT. [Denis](https://huggingface.co/rhasspy/piper-voices/blob/main/ru/ru_RU/denis/medium/MODEL_CARD) and [Dmitri](https://huggingface.co/rhasspy/piper-voices/blob/main/ru/ru_RU/dmitri/medium/MODEL_CARD) list CC0 datasets and Lessac fine-tuning. Neither card grants a separate weight-specific license. CC0 applies to recordings. Models packaged by [sherpa-onnx](https://k2-fsa.github.io/sherpa/onnx/tts/). |
| [ONNX Runtime Android](https://onnxruntime.ai/) 1.17.1 | Microsoft, MIT |
| [sherpa-onnx](https://k2-fsa.github.io/sherpa/onnx/) 1.12.20 | k2-fsa, Apache 2.0. The associated [eSpeak NG](https://espeak-ng.org/) phonemizer and data have GPL-3.0-or-later obligations and individual data notices. |
| [Commons Compress](https://commons.apache.org/proper/commons-compress/) 1.27.1, Commons IO, Codec and Lang | Apache 2.0 |
| Google ML Kit Latin OCR and bundled model | [Google ML Kit terms](https://developers.google.com/ml-kit/terms) |
| Tesseract4Android, Tesseract, tessdata_fast Russian and English | Apache 2.0. See app/src/main/assets/tessdata-notice.txt and Apache-2.0.txt. Leptonica uses BSD 2-Clause, libpng the PNG license and JPEG libraries their IJG / libjpeg-turbo terms. |
| Kotlin, coroutines, AndroidX Activity, Compose Material 3, DataStore, Gradle and Android Gradle Plugin | Apache 2.0. Android SDK and system TTS voices have provider-specific terms. |
| JUnit 4 (tests) | EPL 1.0 |
| Export tooling only | Python PSF license, PyTorch and NumPy BSD 3-Clause, ONNX Apache 2.0, ONNX Runtime MIT |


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

The system engine uses Android TTS for its offline and network voices. The engine handles network access under its own permissions. To add a provider, implement `SpeechProvider` and supply an online `ProviderFactory` when constructing `Speech`. Providers must stop pending playback on interruption, release resources on close and deliver highlights on the main thread.

### Voice checks on a phone

Test two voices, restart the app and confirm the last selection. Compare the sample with clarity on and off, then try changing Анна in the dictionary. Test offline in airplane mode. If the engine offers network voices, test one with internet enabled and switch back. In a game, advance during a pause and check that the previous line does not resume.

## Build and test

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME or configure sdk.dir in local.properties. Android Studio can import the project root. The first build needs internet for Gradle, Google Maven, Maven Central, the Tesseract4Android AAR from JitPack and the pinned sherpa-onnx Android release.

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

* This build targets arm64 devices. Native ONNX Runtime 1.17.1 uses 4 KB alignment. Devices enforcing 16 KB pages without compatibility mode may fail to install or load it.

* Android grants the INTERNET permission at installation without a runtime prompt. OCR runs on the device and online speech is off by default. Android MediaProjection delivers full display buffers. Only selected pixels are copied for OCR. Voice downloads contact the selected model host. No dialogue is needed for downloads. The app saves settings, pronunciation entries and normalized rectangles in DataStore, never screenshots or dialogue. Use a trusted system TTS engine. The system offline mode selects only voices advertised as installed and local. Network synthesis is optional and handled by the selected engine.
* Full-screen sharing continues across apps. Foreground package names are unavailable with the requested permissions. Profiles are manual and do not restrict capture to a particular game. Pause before leaving a game. Some games block overlays or screen capture, and protected surfaces may appear black.
* English uses bundled ML Kit Latin. Russian uses Tesseract with bundled rus+eng data. The tessdata_fast files come from Debian tesseract-ocr-rus and tesseract-ocr-eng. Apache 2.0 license and notices are in app/src/main/assets.
* Grayscale, contrast, inversion and local thresholding help with changing backgrounds. Decorative fonts, noisy artwork, overlapping controls and very small letters can still confuse OCR. Keep controls outside the box. Leave room above or below for the panel.
* Sampling targets about three frames per second, slowing to about one when unchanged. Recognition speed depends on the device and region size. Two equal readings can still catch a long mid-line pause. Identical consecutive dialogue is suppressed even after a blank. Use replay when needed.
* Android or the device vendor may stop capture on lock or process death. The service never reuses a grant or silently restarts sharing. Start again if the notification disappears.
