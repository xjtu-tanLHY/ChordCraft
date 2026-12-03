# ChordCraft for Android

Standalone Android port of **ChordCraft** — Guitar Score & Tablature Studio powered by TuxGuitar's pure-Java score engine, Gervill SoftSynthesizer playback, and AI-assisted arrangement/composition.

## Requirements

- **JDK**: Java 17 (Temurin / OpenJDK 17)
- **Android SDK**: API Level 35 (`compileSdk 35`, `targetSdk 35`, `minSdk 24`)
- **Gradle**: 8.9 (via `./gradlew`)
- **Android Gradle Plugin**: 8.7.3

## Project Structure

- `app/src/main/java/app/tuxguitar/` — Pure-Java TuxGuitar core (`TuxGuitar-lib`, `TuxGuitar-editor-utils`, `TuxGuitar-gm-utils`), format plugins (`gtp`, `gpx`, `ptb`, `midi`, `compat`, `ascii`, `lilypond`), and Android transport/MIDI.
- `app/src/main/java/com/chordcraft/android/`
  - `core/` — `ChordCraftDocumentStore`, `ChordCraftDemoSong`, `ChordCraftFileService`
  - `canvas/` — Dark-mode `ScoreCanvasView`, `AndroidPainter`, `AndroidResourceFactory`
  - `audio/` — `ChordCraftPlaybackBridge` (Gervill `SoftSynthesizer` + `AudioTrack`)
  - `ai/` — AI provider client, prompts, chord/tab/theory tools
  - `i18n/` & `ui/` — macOS Frosted Glass Dark UI kit & bilingual EN/zh-CN localization
- `app/src/main/assets/soundbank-lightweight/` — Lightweight General MIDI SoundFont banks.
- `app/src/main/resources/META-INF/` — Merged `TGPlugin` service descriptors.

## Build

```bash
./gradlew assembleDebug
```
