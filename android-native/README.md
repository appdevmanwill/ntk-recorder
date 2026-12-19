# NTK Recorder | Android Preview 1

A native Android Level Desk for Android 8.0 or later. It uses Android's AudioRecord, not a website, a browser wrapper or a network service. The app has no Internet permission. Recorded audio is kept inside the app until you export a WAV through Android's file picker.

## First try
1. Install the signed APK from the AppDevManwill GitHub release. Android may ask you to allow installs from the app you used to open the file. Only install from the official release; turn that install permission back off afterwards.
2. Open NTK Recorder. Go to **Settings → Record test tone** first; this does not use the microphone.
3. Try **Pause**, **Resume**, and **Stop and save**. Play the take, then choose **Export original WAV** or **Export cleaned WAV**. Choose a folder you can find again, such as Downloads.
4. For a real take, press **Record** and allow microphone access. Connect USB audio before starting if you use an adapter. Settings can show devices Android exposes; physical routes differ by phone.
5. Play or export earlier files from **Recording files**. Leaving the app stops and saves any audio already captured. Download or export important recordings; uninstalling removes recordings still in the app.

Use **Learn generator hum** for about two seconds of steady noise with no speech or music. Start a new take after learning. The original WAV keeps the selected gain and is not passed through cleanup. A cleaned WAV is available if cleanup ran. The notch filter targets steady noise near 50 Hz, not every background sound. If input stops, the app attempts to close the take; on next launch it attempts to repair valid interrupted WAV files.

## Preview limits
Foreground takes up to two minutes. The Android Mini layout is compact within the app. This preview does not provide floating always-on-top, headphone monitoring, background recording, MP3/AAC/Ogg, or built-in cloud sync. Phone/USB input, noise handling on your device, permissions and interruptions still need the owner's real-device check. Not a Play Store release.

## Build and test
The app uses plain Java and official Android SDK build tools, with no Gradle plugin or third-party runtime. On Windows, use a JDK, PowerShell, Android SDK platform (default android-37.1) and build tools (default 36.1.0). See build.ps1 for version overrides. The original project source and existing Windows/web builds are independent.

- Run `.\build.ps1 -TestOnly` for synthetic PCM, WAV and recovery tests.
- For a signed local build, set `NTK_ANDROID_KEYSTORE` and `NTK_ANDROID_KEYPASS` for your own release key with alias recorder, then run `.\build.ps1`. Find the APK and SHA256SUMS.txt under build/. Never commit your key or passphrase. A build signed with another key cannot update the official APK in place.
- Real-device verification is still pending: microphone permission, record/pause/resume, playback, export, and optional USB/Line In.


