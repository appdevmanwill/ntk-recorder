# NTK Recorder
**[Product and downloads](https://appdevmanwill.github.io/ntk-recorder/product.html)** | **[Open the browser recorder](https://appdevmanwill.github.io/ntk-recorder/)** | **[Download Windows EXE](https://github.com/exponentialdegree/ntk-recorder/releases/download/v0.1.0-native-portable.7/NTK-Recorder-Native-Windows-x64.exe)** | **[Download Android APK](https://github.com/appdevmanwill/ntk-recorder/releases/download/v0.1.0-android-preview.1/NTK-Recorder-Android-Preview-1.apk)** | **[Self-host web ZIP](https://appdevmanwill.github.io/ntk-recorder/NTK-Recorder-Web-Preview.zip)**

## Pick your edition
- **Web:** Open the Level Desk. Choose **Settings > Record test tone** to try without microphone access, then **Stop and save**. Download the original WAV and the cleaned WAV if cleanup ran. Short takes, optional local browser recovery, and browser-dependent extra formats. No account or launcher required.
- **Windows 10/11 x64:** Download and open the existing portable EXE directly. No installer. The build is unsigned, so Windows may show a warning; check its [official release notes and checksum](https://github.com/exponentialdegree/ntk-recorder/releases/tag/v0.1.0-native-portable.7).
- **Android 8 or later:** Download [Android Preview 1](https://github.com/appdevmanwill/ntk-recorder/releases/tag/v0.1.0-android-preview.1). This is a native app, not the web version in a wrapper. Try the test tone before granting microphone access. Record, pause, play and export an original WAV or cleaned WAV. This signed preview was verified in the Android emulator; real phone and USB/Line In testing is still pending.
- **Host the web app:** Extract the web ZIP and upload its files to an HTTPS static host. See SELF-HOST.md in the ZIP. No backend or database is needed.

## Build from source, with or without an AI assistant
- **Web:** Start with the web ZIP or [Pages source](https://github.com/appdevmanwill/ntk-recorder/tree/gh-pages). No compiler is needed to serve the files.
- **Windows:** Use the [Preview 7 native Win32 source](https://github.com/appdevmanwill/ntk-recorder/tree/v0.1.0-native-portable.7/native-windows), not the old wrapper.
- **Android:** Use the [Android Preview 1 source and build guide](https://github.com/appdevmanwill/ntk-recorder/tree/v0.1.0-android-preview.1/android-native). The public APK is signed; a local APK signed with a different key cannot update it in place.
- **Example to give your AI:** "Open the build guide for my edition. Show me how to run a test tone locally and save the result. Do not publish anything."

## Historical browser studio
The notes below describe the earlier Python-powered studio. They do not describe the current static browser edition, native portable EXE, or Android APK.

# NTK Recorder | Church Audio Workspace

A browser interface with a small local launcher. Audio is written in short chunks to your hard drive while recording; it is not stored in the browser and does not upload.

## Start on Windows

1. Extract the ZIP to a normal folder.
2. Install Python 3.10+ if necessary, then double-click **Start-NTK-Recorder.cmd**. Keep the launcher and recorder tab open. Allow microphone access when you choose **Record** or **Inputs → Test microphone**.
3. **Record → Save a demo take** tests audio, disk and export without using your microphone. The output path is shown in **Settings** (normally Music → NTK Recordings).
4. Optional: install a trusted build of FFmpeg and put its executable on PATH, then restart the launcher. With the applicable encoders available, **MP3 128 kbps** is the default. MP3 rates: 64/96/128/160/192/224/256/320 kbps. Other choices: WAV, AAC (.m4a), OGG/Vorbis and FLAC. WAV is the fallback when FFmpeg isn't installed. WAV is written during the take and kept as a safety copy; compressed outputs are created on the same drive after you stop. APE is not implemented.
5. For a custom folder, run `py -3 recorder.py --open --folder "D:\Recordings"` from the extracted directory. On Linux/macOS the entry point is `python3 recorder.py --open`.

## Phone, tablet, desktop and Mini mode

**Settings → Window layout → Auto** follows the available width as you resize. **Phone**, **Tablet** and **Desktop** let you try the layouts; the interface never widens a small screen. On narrow windows the menu becomes a horizontally scrollable row. The private hosted preview is for the layout, audio demo and mixer demo, not microphone recording to a phone's files.

**Mini mode** keeps recording status, timer, meter and controls. In a desktop browser with Document Picture-in-Picture (for example Chrome), it opens a small always-on-top window. Drag its title bar anywhere on your desktop. **Expand** or closing the floating window returns to the recorder; neither stops the take. Keep the original tab and launcher open. If a browser blocks pop-outs, drag the **Move** grip inside the page. Keyboard: focus the grip and use arrow keys (Shift for larger steps, Home to reset). A native Windows app and actual phone recording are not included.

## At a church

- For separate control of lead, translator, backing singers, drums and instruments, ask the sound operator for separate USB input channels and how they are numbered. In **Inputs**, select **Separate mixer channels** and assign those channels. Test this on the church's equipment before you rely on it. Some Windows drivers and browsers expose only one mixed feed.
- Live mixer presets change the saved **mono mix**. **Voice Priority** brings the band down as the selected focus mic speaks. **Lead Only** and **Lead + Backing** need separate inputs. The sample-channel demo lets you hear the faders change before connecting equipment.
- A single mixed feed may be recorded as-is, or with the EQ and generator-hum filter. This version does not separate already-mixed sounds or save untouched separate inputs. Generator cleanup is for steady 50 Hz hum and related tones, not every generator sound.
- **Visualizers:** level meters with peak hold, waveform, spectrum bars, spectrogram and circular spectrum. The display does not change the recording.
- Keep the page open while recording. If closing a take was interrupted, **Settings → Close interrupted take** keeps the WAV confirmed on disk and clears the active session. Do not open two recording tabs in the same launcher.

## Verification

`python -m unittest -v` checks incremental WAV writes and recovery, request scope, format validation and optional real compressed codecs (with FFmpeg and ffprobe). This prototype has been browser-tested with the synthetic demo, including pause, resume and saving while in Mini mode. A physical church USB desk and the owner's Windows hardware have not been tested.
