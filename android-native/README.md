# NTK Recorder | Android Preview 2

Native Android Level Desk for Android 8 or later. It uses AudioRecord and MediaStore, not a web wrapper. It has no Internet permission.

## Get started
1. Install the signed APK from the official release. If updating from Preview 1, install over the current app. Uninstalling would remove old app-private recordings.
2. Open **Settings > Record test tone** to try a short take without granting microphone access. To record your voice, tap **Record** and grant microphone access.
3. During a take, **Save live copy** makes another original WAV from audio already buffered without ending the take. **Stop and save** finishes the full take.
4. On Android 10+, new WAVs save directly to **Phone storage > Music > NTK Recorder**. For Android 8/9 or if shared storage isn't available, the app keeps the WAV in Recorder storage. An original WAV is always kept when possible; a cleaned WAV is saved when cleanup ran. Existing private recordings are not moved.
5. **Recording files** shows the location and your takes. **Open phone folder** opens Android's picker; Android controls the exact folder view. **Manage** a take to play, rename, or confirm deletion. Old private recordings appear as **Recorder storage**.

Use **Learn generator hum** for two seconds with no speech or music. The original WAV uses the selected gain but not the cleanup filter. Cleanup reduces steady hum, not every background sound. If the app closes unexpectedly, it attempts to repair interrupted private WAVs on its next launch.

## Preview limits
Foreground takes up to two minutes, WAV only. Mini stays inside the app. No network, cloud sync, background capture or headphone monitoring. Physical mic and USB/Line In verification depends on the actual phone.

## Rebuild
Use a JDK, PowerShell, Android SDK platform android-37.1 and tools 36.1.0 (or select installed compatible versions in build.ps1). Run build.ps1 -TestOnly for deterministic PCM, WAV and recovery tests. For a signed build, set NTK_ANDROID_KEYSTORE and NTK_ANDROID_KEYPASS with alias recorder and run build.ps1. Never commit the key. The official APK and checksum are published separately.

