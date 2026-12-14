# Pastina Shell on Android

## Find the taskbar or move the dock

Pastina Shell runs Marinara Engine inside the Android app. You do not need a separate Termux process.

{{dock}} {{reveal}} The icons open Developer tools, Microphone, Camera, Notifications, Screen sharing and Dock settings. The sliders icon opens Dock settings. Choose Bottom, Top, Left or Right, set Hide after inactivity and Show draggable handle, then tap Apply. When available, the handle slides along the docked edge. Android navigation gestures can intercept edge swipes. Start just inside the edge.

## Microphone, camera, speech and Calls

Tap the microphone for voice input or the camera for video. Confirm Enable and respond to Android's permission dialog. If Android blocks a repeat prompt, check Dock settings → App permissions. Disabling capture can reload the page, so save unfinished work. TTS playback alone needs no microphone. Dictation depends on an installed recognition service.

Calls is a Conversation feature package. Install it through Agents → Agent Organizer. If a restart is requested, use Developer tools → Restart server and WebView. Check Developer tools → Diagnostics → Calls package status for registration and readiness errors.

Finish the setup wizard in a Conversation chat with a character, then open Chat Settings → Agents → Calls. Enable Audio/Video Calls to show the button and Call Audio Pipeline to start calls. Roleplay chats do not expose this feature. Camera and screen input depend on the selected provider and call settings. Tap the monitor to allow sharing requests. Android requires consent for each capture. Stop with the system control or dock. Sharing is experimental, includes no system audio and can expose sensitive content to the provider.

## Notifications

Tap the bell and enable notifications. In Marinara notification settings, select Mobile App separately for background replies and generation completions. Test while the app is unfocused. Check Android notification settings if alerts remain silent. The app and server must still be running. Android can suspend background activity. The optional ntfy service is separate.

## Files, gallery, character cards and lorebooks

Use Marinara's import or attachment button and select the document or photo with the Android file picker. No broad gallery access is needed. Camera permission is for live capture. For an export choose a folder and filename in the save picker. Private chat storage is separate from exported copies. Uninstalling can erase the private copy.

## Local speech tools

Tap the Microphone icon for microphone permission and Local Pocket TTS. Download and enable the optional Pocket TTS model, then copy its private server address into the PocketTTS audio account in Marinara. Import a 16-bit PCM WAV of 1–30 seconds, or pick an MP3 or MP4 and Pastina will use the first 30 seconds of its audio. To record a clip, enable the microphone, open Record voice, and tap Start when ready. Pause frees the microphone until Resume. Stop opens the naming prompt. Manage voices lets you rename, delete or copy a custom voice's ID. Refresh Marinara's voice list to see changes. Deleting a voice requires changing any chat assignment that used it.

For built-in transcription, download Whisper Tiny from Connections → On this device → Local speech model. In a Conversation Call, select Mic recording + Local Whisper. Pastina uses the bundled ONNX WebAssembly engine when the installed Marinara build is compatible. The model is separate from Pocket TTS.
