# NTK Recorder Browser Studio preview
Extract the complete ZIP and serve the files from an HTTPS static web host. For local testing, localhost is sufficient. Open index.html through the host, not as a double-clicked file. No Python service, backend, login, or database is needed in production.

The page records short takes locally using the browser's MediaRecorder format (commonly Opus/WebM, or MP4 where supported). No audio is uploaded. Takes are temporary; download before replacing them, refreshing, or closing. The two minute preview limit is intentional. The test tone does not use the microphone. This build does not provide desktop cleanup, recovery, or a native Android app. The optional self-host download link is for the public page; a self-host package does not include a nested copy of itself.

