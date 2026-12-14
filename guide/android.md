# Pastina Shell on Android

## Find the taskbar or move the dock

Pastina Shell runs Marinara Engine inside the Android app. You do not need a separate Termux process.

{{dock}} {{reveal}} The icons open Developer tools, Microphone, Camera, Notifications, Screen sharing and Dock settings. The sliders icon opens Dock settings. Choose Bottom, Top, Left or Right, set Hide after inactivity and Show draggable handle, then tap Apply. When available, the handle slides along the docked edge. Android navigation gestures can intercept edge swipes. Start just inside the edge.

To change the dock and menus, choose a swatch or type a six-digit hex color such as #243449. Check the preview and tap Apply. Default color restores the original shade. Change the chat theme inside Marinara. Pastina adjusts Android's bottom navigation bar to the page or the visible bottom dock.

## Pastina app updates

On builds with the app updater, Pastina checks GitHub Releases when it opens before starting Marinara. This check needs an internet connection and a public repository; network errors do not block startup. Choose **Open GitHub** to download and install the APK yourself. To use the built-in installer, enable **Allow Pastina to download and open APK updates** in Dock settings, tap Apply, then choose **Use Pastina** when offered. Automatic downloads are a separate opt-in. Pastina checks the APK checksum and signing key before handing it to Android.

Dock settings can enable automatic APK downloads. This only downloads the file; Android still asks you to approve installation. On first use, Android may ask you to allow Pastina to request app installs. Pastina cannot silently install an update.

The hidden Pastina developer tools can switch between Stable and Development builds. Development builds come from the `dev` branch and require a signed `dev-latest` release. Switching channels installs a newer APK; it does not change the running APK's source tree. Android will not install a lower version code, so switching back may require waiting for a newer stable release.

## Microphone, camera, speech and Calls

Tap the microphone for voice input or the camera for video. Confirm Enable and respond to Android's permission dialog. If Android blocks a repeat prompt, check Dock settings → App permissions. Disabling capture can reload the page, so save unfinished work. TTS playback alone needs no microphone. Dictation depends on an installed recognition service.

Calls is a Conversation feature package. Install it through Agents → Agent Organizer. If a restart is requested, use Developer tools → Restart Marinara. If it remains pending, check Developer tools → Logs → Live server log for package errors.

Finish the setup wizard in a Conversation chat with a character, then open Chat Settings → Agents → Calls. Enable Audio/Video Calls to show the button and Call Audio Pipeline to start calls. Roleplay chats do not expose this feature. Camera and screen input depend on the selected provider and call settings. Tap the monitor to allow sharing requests. Android requires consent for each capture. Stop with the system control or dock. Sharing is experimental, includes no system audio and can expose sensitive content to the provider.

## Continue a call when switching apps

Enable microphone and notification access from the dock. Under Microphone → Continue call when switching apps, tap Turn on. The optional first-switch unmute respects manual mute. Start a call, then switch apps. Use the ongoing notification to mute, unmute or hang up. This feature applies to an active call. The chat popup setting controls a different notification category.

The microphone glow indicates input activity. Allow a pause for silence detection, then time for transcription, generation and playback. If typed or spoken input produces no reply, check the chat's saved model connection and Developer tools → Logs → Live server log before changing speech settings. If Pastina detects Marinara's “has no connection; the call cannot answer” server message, it explains that Calls may fail when the chat uses Main and asks you to select a specific model connection in the chat settings. This is a Marinara Calls limitation; Pastina only surfaces the log message. Check the saved model if a temporary override seems ignored. If text arrives silently, check the in-call speaker's Character volume and mute, then the Voice job and character assignment. A successful voice preview only tests synthesis. See models.md for dictation and voices.

## Notifications

### Why aren't my notifications showing up as popups?

If replies appear in the notification shade but never pop up, tap the dock bell → Chat popups · Android settings. This opens Android's Marinara replies category directly. On Samsung, select Alert if needed and turn on Show as pop-up. Other phones may call this Pop on screen. Check Do Not Disturb if banners are still suppressed. Try a new chat reply while another app is open. Android decides whether to display a banner. This shortcut is available even with Customizable notifications off and does not set call or system alert behavior.

### No notification at all, including overnight or away messages

Enable Notifications under the bell and allow Android's permission. In Marinara's notification settings, select Mobile App for background conversation replies and separately for generation completions. For away messages, also check that autonomous messages are enabled for that conversation. Test with Pastina unfocused. Check the Marinara replies category and the bell's Muted chats list. A timed mute may still be active even if you turn customization off.

Pastina can pick up autonomous replies from the server while the WebView is in the background. Returning to the app can refresh stale chat data. A message in history alone cannot establish that Android received an alert. Force stopping Pastina stops its local server. If alerts fail only after long idle periods, check Android's battery and background restrictions for Pastina. The optional ntfy service is separate.

### Message previews, character portraits and name first

Bell → Customizable notifications → Enable lets Pastina build chat alerts from saved server messages. Under Message appearance, toggle Character portrait, Message preview and Character name first independently. Anyone who sees a notification may see its details. Turn off preview to hide message text. Android controls the final layout and badge.

### Reply, Mute and Block

Expand a customized chat alert to see available actions. Reply works from the popup or notification shade for supported private chats. Keep the server running. If the alert reports an error, check the chat before resending to avoid duplicates. Check its model connection for generation errors. A busy chat may need to finish its current turn first.

Mute silences notifications for this chat while messages can still arrive. Bell → Notification mute duration defaults to 8 hours. Choose 1 hour, 8 hours, 24 hours or Forever. Use Mute active chat to choose a duration now. Open Muted chats and tap an entry to unmute it.

Block disables autonomous messages for the conversation that sent the alert. It leaves other chats with that character alone. Look for the confirmation toast. If the change fails or you want to reverse it, open that conversation's settings and check Autonomous messages. Use Mute instead if you only want quiet alerts.

## Files, gallery, character cards and lorebooks

Use Marinara's import or attachment button and select the document or photo with the Android file picker. No broad gallery access is needed. Camera permission is for live capture. For an export choose a folder and filename in the save picker. Private chat storage is separate from exported copies. Uninstalling can erase the private copy.

## Local speech tools

Tap the Microphone icon for microphone permission and Local Pocket TTS. Download and enable the optional Pocket TTS model, then copy its private server address into the PocketTTS audio account in Marinara. Import a 16-bit PCM WAV of 1–30 seconds, or pick an MP3 or MP4 and Pastina will use the first 30 seconds of its audio. To record a clip, enable the microphone, open Record voice, and tap Start when ready. Pause frees the microphone until Resume. Stop opens the naming prompt. Manage voices lets you rename, delete or copy a custom voice's ID. Refresh Marinara's voice list to see changes. Deleting a voice requires changing any chat assignment that used it.

For built-in transcription, download Whisper Tiny from Connections → On this device → Local speech model. In a Conversation Call, select Mic recording + Local Whisper. Pastina uses the bundled ONNX WebAssembly engine when the installed Marinara build is compatible. The model is separate from Pocket TTS.
