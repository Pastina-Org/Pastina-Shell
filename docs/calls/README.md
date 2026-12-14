# Conversation Calls

[All guides](../README.md) · [Dictation](../audio/dictation.md) · [Voices](../audio/voices.md)

A call needs a working chat model, a way to submit your words and a voice for audible replies. Configure them in that order. A voice preview only confirms the last part.

## Enable Calls in a conversation

1. In Marinara, open **Agents → Agent Organizer** and install **Calls**. This is a Conversation feature package. It may not appear as a conventional agent.
2. If prompted, open Pastina’s angle brackets and choose **Restart Marinara**. Refreshing the page alone does not restart the server.
3. Open a **Conversation** chat with a character and finish setup. Roleplay chats do not offer this control.
4. In the chat’s model selector, explicitly select and save a working model connection. Some versions of Calls cannot use **Main** when the chat has no saved connection. A temporary override may also be ignored.
5. Open **Chat Settings → Agents → Calls**. Enable **Audio/Video Calls** for the button and **Call Audio Pipeline** for audio. Choose an [input mode](../audio/dictation.md) and configure [voice output](../audio/voices.md).

Start a call and try a short typed sentence. If it gets a reply, try speaking. Allow a pause after speaking for recording to stop, then time for transcription, generation and playback.

## Switch apps during a call

<p align="center"><img src="../../screenshots/persist-call.gif" width="320" alt="Using call controls while another app is open"></p>

Enable **Microphone** and **Notifications** in the dock. Open **Microphone → Continue call when switching apps → Turn on**. This setting applies while a call is active. Enabling it by itself does not start recording.

Start the call in Pastina, then switch apps. The ongoing notification lets you mute, unmute or hang up. Listening means the call is waiting for speech. Speaking indicates detected activity. Responding indicates playback. There can be a gap while the server is preparing a reply. Manual mute is useful in a noisy room.

If you granted notification access during a call, return to Pastina and switch away again. If there is still no notification, confirm the call is active and check Android’s notification permission. Chat popup settings apply to chat messages separately.

## Share the camera or screen

Enable **Camera and screen input** in Calls. Use the dock camera for live camera access or the monitor for screen sharing, then start the corresponding capture in the call. Approve Android’s capture prompt and select what you want to share. End sharing with the system control or the dock.

Screen capture can show notifications and other private content to the selected provider. It does not capture system audio. Support for video depends on the provider, model, accepted recording format and Calls version. A successful voice call does not establish video compatibility.

## Find the point where a call stopped

| What you observe | Next check |
| --- | --- |
| No call button | Conversation mode, package activation and Audio/Video Calls |
| Microphone glows but there is no transcript | [Input mode, server URL and recognition service](../audio/dictation.md) |
| Even typed input gets no answer | Check the chat’s saved connection and [live server log](../TROUBLESHOOTING.md#calls-cannot-answer) |
| The character replies in text but stays silent | Character volume, mute, Voice job and assigned voice |
| It works only in the foreground | Check the ongoing notification, background option and Android battery restrictions |
