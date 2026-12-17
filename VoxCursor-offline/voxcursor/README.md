# VoxCursor

Hands-free cursor for Android. Say `left`, `right`, `up`, `down`, `tap`, `swipe left`, `double tap`,
`long press`, `center`, `back`, `home`, and chain them: `left down`, `move up twice and tap`,
`go left a little`.

Speech recognition is **offline** (Vosk). No Gemini, no Firebase, no API key, no account.
The only internet use is a one-time ~40 MB download of the voice model.

## Install

**Code on the Go:** unzip, open the folder, press Play.

**Android Studio:** Open the folder, let Gradle sync, press Run.

**GitHub (no IDE):** create a GitHub repo, upload these files, open the Actions tab, run
"Build APK", then download the `VoxCursor-debug-apk` artifact and install the .apk on your phone.

## First run

1. Open the app, tap **Download model** (or **Import model file** with
   `vosk-model-small-en-us-0.15.zip` from alphacephei.com/vosk/models).
2. Turn on the VoxCursor accessibility service (the app has a button for it).
   If the switch is greyed out: Settings > Apps > VoxCursor > three-dot menu >
   **Allow restricted settings**, then try again.
3. Choose Microphone or Device Audio and tap Start. Listening continues while you use other apps.

## Notes

- Device Audio captures sound that other apps play. Some apps (calls, DRM video, apps that opt
  out) cannot be captured. It needs Android 10 or newer.
- English only for now. Other languages need a different Vosk model.
