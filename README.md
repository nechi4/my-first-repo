# Nkt AI

**Record audio, transcribe speech to text, summarize meeting notes.**

Nkt AI makes meetings, lectures, interviews and calls more productive by recording,
transcribing (with speaker labels), summarizing and letting you ask questions about a
conversation — all from one Android app. Supported languages: **English, French, Romanian
and Spanish**.

## Features

- **One-tap recording**, unlimited length, continues in the background and with the screen locked (foreground service).
- **Accurate transcription with speaker labels** ("Speaker 1", "Speaker 2", …).
- **AI-powered summaries**: overview, bullet key points, action items.
- **Ask AI**: ask free-form questions about a transcript ("What were the key action items?").
- **Smart search**: filter a transcript by keyword, each line shows its timestamp.
- **Import**: PDF (text extracted and summarized), audio, and video files.
- **Best-effort phone call recording**, including a Bluetooth-headset-aware path (see limits below).
- **Multi-language UI**: English, French, Romanian, Spanish (`values-fr`, `values-ro`, `values-es`).
- **Private by design**: recordings and API keys never leave the device except to the one
  transcription provider you configure.

## Architecture

Kotlin + Jetpack Compose, MVVM, Hilt for DI.

```
app/src/main/java/com/nktai/app/
├── data/
│   ├── local/          Room entities, DAOs, AppDatabase
│   ├── remote/assemblyai/  Retrofit client + DTOs for the AssemblyAI API
│   └── repository/     RecordingRepository, SettingsRepository, FileImportRepository, mappers
├── domain/
│   ├── model/           Recording, TranscriptSegment, Summary, ActionItem, SpokenLanguage…
│   └── transcription/    TranscriptionEngine interface + two implementations (see below)
├── service/
│   ├── RecordingService       foreground mic recording (locked screen / background)
│   ├── CallRecordingService   best-effort call recording
│   └── PhoneStateReceiver     detects calls, starts/stops CallRecordingService
├── ui/
│   ├── screens/          home, record, detail (transcript/summary/ask-AI tabs), import, settings
│   ├── navigation/       bottom-nav + NavHost
│   └── theme/
└── di/                   Hilt modules (network, database)
```

### One AI provider, three features

Transcription, speaker diarization, summarization and question-answering all come from
**[AssemblyAI](https://www.assemblyai.com/)** — one API key covers everything, instead of
juggling separate services for speech-to-text and for summaries. That's `AssemblyAiTranscriptionEngine`
(`domain/transcription/AssemblyAiTranscriptionEngine.kt`): it uploads the audio, requests a
transcript with `speaker_labels` + `summarization`, polls until done, and uses AssemblyAI's
**LeMUR** (`lemur/v3/generate/task`) both to derive structured action items and to answer
free-form questions in the "Ask AI" tab.

If no API key is configured, the app falls back to `OnDeviceTranscriptionEngine`, which uses
Android's built-in `SpeechRecognizer` — free and offline, but **no speaker labels and no AI
summary/Q&A** (those genuinely require a cloud model). `RecordingRepository.activeEngine()`
picks whichever engine applies automatically.

`TranscriptionEngine` is an interface specifically so a different provider (e.g. Google Cloud
Speech-to-Text, or a self-hosted Whisper + diarization backend) can be swapped in later without
touching the UI or database layers.

### Setting up your API key

1. Create a free key at [assemblyai.com](https://www.assemblyai.com/).
2. Either:
   - Paste it in the app under **Settings → AssemblyAI API key** (stored in DataStore, on-device only, excluded from backups), or
   - For local development, add `ASSEMBLYAI_API_KEY=your_key` to `local.properties` or as a
     Gradle property, which becomes the default via `BuildConfig.ASSEMBLYAI_API_KEY_DEFAULT`.

Never commit a real key. `local.properties` and `secrets.properties` are already gitignored.

## Call recording — read this before enabling it

This is the one feature Android actively works against, and it's worth being upfront about:

- **Since Android 10, the platform blocks third-party apps from reliably capturing call audio.**
  There is no public, App-Store-safe API guaranteed to record both sides of a phone call on
  stock, non-rooted devices. Apps that claim otherwise are relying on OEM-specific behavior that
  can (and does) change between Android versions and manufacturers.
- **What Nkt AI does about it** (`CallRecordingService`): when a call starts, it always attempts
  direct capture via `MediaRecorder.AudioSource.VOICE_COMMUNICATION`. On many devices this is
  silent or blocked outright — the try/catch around it is there because that's expected, not a
  bug. In parallel, it offers a one-tap notification action, **"Switch to speaker for full call
  capture"**, which is the reliable path: once the call is on speakerphone, the phone's own mic
  picks up both voices acoustically, and any audio source can record it.
- **Bluetooth headsets (AirPods, etc.):** per how this was scoped, call recording stays *active*
  when you're on a Bluetooth headset rather than refusing to run — `detectRoute()` in
  `CallRecordingService` notices the BT device and keeps trying `VOICE_COMMUNICATION` capture
  (plus enabling SCO so the headset mic is in the loop) instead of forcing you off the headset.
  Being honest about the ceiling here: on most phones this **still only captures your own voice**,
  because the other caller's audio is routed straight to the headset and never reaches a mic
  AudioRecord can tap — there is no unprivileged Android API to intercept it. If you need both
  sides guaranteed while on a call, the notification's "switch to speaker" action is the only
  reliable option, headset or not.
- **Legal consent**: recording a call without the other party's knowledge is illegal in many
  places (this varies from one-party to two-party/all-party consent). Nkt AI requires the user to
  read and accept a consent notice (Settings → Call recording) before the feature turns on — see
  `strings.xml` → `call_recording_consent_body`. You are responsible for complying with the law in
  your jurisdiction; consider removing this feature entirely before a Play Store submission if
  you're not confident about that compliance story, since Google's Play policies on call-recording
  apps have also tightened over time.

## Localization

UI strings are in `values/` (English, default), `values-fr/`, `values-ro/`, `values-es/`.
Spoken/transcription language is chosen separately in **Settings → Spoken language** (or left on
auto-detect) and is passed to AssemblyAI as `language_code` / `language_detection`.

## Building

Requires Android Studio (Koala+) or the command line with:
- JDK 17+
- Android SDK with `platform;android-34` and matching build-tools installed, `ANDROID_HOME` set
  (or an `sdk.dir` line in a local, gitignored `local.properties`)

```
./gradlew assembleDebug
```

> **Note on this repo's dev environment:** the sandbox this project was scaffolded in has no
> Android SDK and no network access to Google's Maven repository (`dl.google.com` /
> `maven.google.com`), so a full `./gradlew assembleDebug` could not be run there to verify the
> build end-to-end. The source was written and manually reviewed carefully against current
> AndroidX/Compose/Hilt/Room APIs, but **please run a real build in Android Studio and fix
> anything that surfaces** — most likely candidates for first-build friction are library version
> bumps (`gradle/libs.versions.toml`) or a Compose API that shifted between BOM releases.

## Known limitations / next steps

- PDF export and share from the recording detail screen are wired up as strings/UI affordances
  but the actual PDF-writing and share-intent code isn't implemented yet.
- No automated tests yet (unit tests for the summarization/action-item text parsing in
  `AssemblyAiTranscriptionEngine` would be the highest-value first addition).
- The on-device fallback engine has no summary/Q&A by design (see "One AI provider" above) —
  consider adding a lightweight local LLM in a future version if fully-offline summaries matter.
- No app icon design pass — the current launcher icon is a simple placeholder mark.

## Privacy

Recordings and transcripts are stored locally (Room + app-private files). The only place data
leaves the device is the transcription/AI provider configured in Settings (AssemblyAI by
default) — see `settings_privacy_body` in each language's `strings.xml`.
