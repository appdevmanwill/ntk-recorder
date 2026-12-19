# NTK Recorder Level Desk browser preview
Extract the ZIP and serve its files over HTTPS. For local testing, use localhost. Open index.html through the host, not by double-clicking. All capture and audio processing happens in the browser; no backend is required.

Start with Settings > Record test tone. This generates 440 Hz plus 50 Hz noise and requires no microphone. For a real take, press Record, approve the microphone, and Stop and save. Download both WAV files before refreshing or leaving. The original WAV is not passed through the cleanup filter but does use the selected recording level. Learn generator hum is a browser implementation for steady tones around 50 Hz and does not save calibration audio. Audition it on your actual mixer before relying on it. Mini mode is compact within the tab, not always on top. Monitoring defaults to off; use headphones. Browser device visibility varies.

This preview is limited to two-minute WAV takes and doesn't offer native MP3/AAC/Ogg export, automatic fault/silence pause, durable recovery or a native Android app. The self-host ZIP link on the site downloads the canonical hosted package; the ZIP does not contain itself.

