# NTK Recorder
**[Recorder product and downloads](https://appdevmanwill.github.io/ntk-recorder/product.html)** ┬╖ **[Open the browser preview](https://appdevmanwill.github.io/ntk-recorder/)** ╬ô├╢┬╝╬ô├▓├╗ **[Download for Windows](https://github.com/exponentialdegree/ntk-recorder/releases/download/v0.1.0-native-portable.7/NTK-Recorder-Native-Windows-x64.exe)** ╬ô├╢┬╝╬ô├▓├╗ **[Get the self-host web ZIP](https://appdevmanwill.github.io/ntk-recorder/NTK-Recorder-Web-Preview.zip)**

## Pick the edition that fits
- **Try now in your browser:** Open the preview. Press **Record microphone** and allow access, or open **Settings ╬ô├Ñ├å Record test tone** to try it without your mic. Press **Stop and save**, play the take, and download the original and cleaned WAV before closing. The Level Desk follows the portable Windows design. Audio stays in the browser. This two-minute preview offers optional browser recovery, silence pause and extra formats only if your browser can encode them. The portable Windows edition still has its own recovery and format support.
- **Windows 10/11 x64:** Download the portable EXE above, then open it directly. No installer or separate Python is needed for that EXE. The existing build is unsigned. Check the file and checksum against the [official Preview 7 release](https://github.com/exponentialdegree/ntk-recorder/releases/tag/v0.1.0-native-portable.7). Its downloadable release is currently on the Exponential Degree mirror.
- **Android:** No Recorder APK has been released. The preview may work in a compatible mobile browser; it is not a native Android app.
- **Host the web preview yourself:** Download and extract the web ZIP. Upload its files to an HTTPS static host, or ask your AI assistant to help. No backend is needed for this package. See SELF-HOST.md inside the ZIP.

## Build from source, with or without an AI assistant
- **Browser:** The ready-to-serve preview files are in [the Pages branch](https://github.com/appdevmanwill/ntk-recorder/tree/gh-pages). For web customization, start with the web ZIP. No compiler is required just to run it.
- **Native Windows:** Use [the Preview 7 source and release instructions](https://github.com/appdevmanwill/ntk-recorder/tree/v0.1.0-native-portable.7/native-windows). This is the Win32 source, not the old wrapper in the historical notes below. Building requires suitable Windows development tools; downloading the EXE does not.
- **Example to give your AI:** Γò¼├┤Γö£├ºΓö¼├║Start from the NTK Recorder browser ZIP, serve it locally, and show me how to record a test tone and download the result. Do not publish anything.Γò¼├┤Γö£├ºΓö¼├æ For Windows, ask it to use the Preview 7 native-windows source and follow that edition's build guide. Do not ask it to compile an Android APK from this repo; no native Android source has been released.

## Historical browser studio
The original README is preserved below. It describes the earlier Python-powered browser studio, not the new standalone preview or the portable native EXE.

# NTK Recorder | Church Audio Workspace

A browser interface with a small local launcher. Audio is written in short chunks to your hard drive while recording; it is not stored in the browser and does not upload.

## Start on Windows

1. Extract the ZIP to a normal folder.
2. Install Python 3.10+ if necessary, then double-click **Start-NTK-Recorder.cmd**. Keep the launcher and recorder tab open. Allow microphone access when you choose **Record** or **Inputs ╬ô├▓┬╝Γö£Γöñ╬ô├╢┬úΓö£├ª╬ô├╢┬úΓö£├æ Test microphone**.
3. **Record ╬ô├▓┬╝Γö£Γöñ╬ô├╢┬úΓö£├ª╬ô├╢┬úΓö£├æ Save a demo take** tests audio, disk and export without using your microphone. The output path is shown in **Settings** (normally Music ╬ô├▓┬╝Γö£Γöñ╬ô├╢┬úΓö£├ª╬ô├╢┬úΓö£├æ NTK Recordings).
4. Optional: install a trusted build of FFmpeg and put its executable on PATH, then restart the launcher. With the applicable encoders available, **MP3 128 kbps** is the default. MP3 rates: 64/96/128/160/192/224/256/320 kbps. Other choices: WAV, AAC (.m4a), OGG/Vorbis and FLAC. WAV is the fallback when FFmpeg isn't installed. WAV is written during the take and kept as a safety copy; compressed outputs are created on the same drive after you stop. APE is not implemented.
5. For a custom folder, run `py -3 recorder.py --open --folder "D:\Recordings"` from the extracted directory. On Linux/macOS the entry point is `python3 recorder.py --open`.

## Phone, tablet, desktop and Mini mode

**Settings ╬ô├▓┬╝Γö£Γöñ╬ô├╢┬úΓö£├ª╬ô├╢┬úΓö£├æ Window layout ╬ô├▓┬╝Γö£Γöñ╬ô├╢┬úΓö£├ª╬ô├╢┬úΓö£├æ Auto** follows the available width as you resize. **Phone**, **Tablet** and **Desktop** let you try the layouts; the interface never widens a small screen. On narrow windows the menu becomes a horizontally scrollable row. The private hosted preview is for the layout, audio demo and mixer demo, not microphone recording to a phone's files.

**Mini mode** keeps recording status, timer, meter and controls. In a desktop browser with Document Picture-in-Picture (for example Chrome), it opens a small always-on-top window. Drag its title bar anywhere on your desktop. **Expand** or closing the floating window returns to the recorder; neither stops the take. Keep the original tab and launcher open. If a browser blocks pop-outs, drag the **Move** grip inside the page. Keyboard: focus the grip and use arrow keys (Shift for larger steps, Home to reset). A native Windows app and actual phone recording are not included.

## At a church

- For separate control of lead, translator, backing singers, drums and instruments, ask the sound operator for separate USB input channels and how they are numbered. In **Inputs**, select **Separate mixer channels** and assign those channels. Test this on the church's equipment before you rely on it. Some Windows drivers and browsers expose only one mixed feed.
- Live mixer presets change the saved **mono mix**. **Voice Priority** brings the band down as the selected focus mic speaks. **Lead Only** and **Lead + Backing** need separate inputs. The sample-channel demo lets you hear the faders change before connecting equipment.
- A single mixed feed may be recorded as-is, or with the EQ and generator-hum filter. This version does not separate already-mixed sounds or save untouched separate inputs. Generator cleanup is for steady 50 Hz hum and related tones, not every generator sound.
- **Visualizers:** level meters with peak hold, waveform, spectrum bars, spectrogram and circular spectrum. The display does not change the recording.
- Keep the page open while recording. If closing a take was interrupted, **Settings ╬ô├▓┬╝Γö£Γöñ╬ô├╢┬úΓö£├ª╬ô├╢┬úΓö£├æ Close interrupted take** keeps the WAV confirmed on disk and clears the active session. Do not open two recording tabs in the same launcher.

## Verification

`python -m unittest -v` checks incremental WAV writes and recovery, request scope, format validation and optional real compressed codecs (with FFmpeg and ffprobe). This prototype has been browser-tested with the synthetic demo, including pause, resume and saving while in Mini mode. A physical church USB desk and the owner's Windows hardware have not been tested.
