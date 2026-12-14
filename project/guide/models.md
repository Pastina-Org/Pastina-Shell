# Local models and llama.cpp in Pastina Shell

## Built-in model downloads

Pastina Shell bundles the Android ARM64 CPU version of llama.cpp b10188. The model weights are separate. Select Auto or System for the llama.cpp runtime in Marinara. A GPU-specific runtime or an alternative backend may trigger a different download. No Termux install or Bash permission is required.

Start with a small compatible GGUF model. Leave Pastina in the foreground for the first download. The model files live in the private data/models folder. A completed download and a successful model load are separate checks. If a download disappears, check storage, connectivity and logs before retrying. Do not assume that an interrupted transfer means the device cannot run the model.

## Test the local runtime

{{dock}} {{reveal}} For ordinary use, try a short prompt and check the logs below. If the hidden developer menu is already unlocked, tap Developer tools → Pastina diagnostics → Check llama.cpp. This checks the executable and loads its libraries. An empty accelerator list is normal for the CPU build. The test does not run inference. After choosing a model, generate a short reply to test its weights and memory requirements.

Open Developer tools → Logs → Local model log for inference startup errors or Live server log for download and application errors. Share only short redacted excerpts. If Auto cannot locate the runtime, try System and check again. A new engine version may require a newer Pastina release. Pastina updates its native executable through the APK, independent of engine updates.

## Local inference diagnostic

Developer tools → Pastina diagnostics → Local inference diagnostic (hidden developer menu) checks process counts, memory, CPU, Android thermal status where supported and power saver. When exactly one recognized server is running and idle it tries a short fixed prompt without Mari. It may replace the cached prompt. Unknown readings appear as a question mark. No visible process can also mean the server stopped or Android restricted visibility. Multiple processes alone do not establish that any process is orphaned.

## Slow replies from Professor Mari

A short question can include thousands of tokens of instructions, tools and workspace context. In Local model log, prompt processing measures input work before the first reply token. Compare a short standalone generation with a Mari request. If only Mari stalls, try Classic instead of Pi or use a larger provider connection. A CPU-only startup warning alone does not establish a failure.

## Dictation and local Whisper versus an API

The microphone glow indicates activity. Browser speech recognition uses the Android speech service, which may need a network connection. Enable microphone access in the dock and Android. For recorded speech, Mic recording + Local Whisper can use the configured speech server first and fall back to local transcription. A downloaded model alone does not prove it was used.

For a local-only test, save your current provider details privately, download a local speech model, clear the Server URL in Dictation settings and use Mic recording + Local Whisper. Restore the URL to use the API again. Paste no keys into chat. For a model loading error, check Live server log and the installed Pastina version before attempting dependency changes.

## Pocket TTS and character voices

Open the dock microphone → Local Pocket TTS → Download model (about 98 MB). Enable local server if needed. Copy server address into the PocketTTS audio account in Marinara. Keep this address private because it contains an access token. Disable local server here when finished.

In Connections → Jobs → Voice, select the voice service. Use the gear for Voice settings → Who speaks. Choose a Shared voice or assign a character under Character and persona voices. Refresh the list after changes. Try the built-in loona voice to distinguish a server issue from a missing custom voice. Preview checks synthesis. Calls also needs a working model connection, enabled speech output and audible Character volume.

Use Import voice for WAV, MP3 or MP4, or Record voice for live microphone capture. See android.md for clip limits and recording controls. Manage voices lets you rename a custom voice, copy its ID or delete it. Update any assignments that used a deleted voice.
