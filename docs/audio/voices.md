# Spoken replies and Pocket TTS

[All guides](../README.md) · [Calls](../calls/README.md) · [Dictation](dictation.md)

Use your existing voice provider in Marinara or run Pocket TTS on the phone. Voice output works without microphone access. Recording a new voice requires it.

## Connect the local service

1. Open Pastina’s **Microphone → Local Pocket TTS → Download model**. Allow about 98 MB for voice resources.
2. Enable the local server and copy its server address. It includes an access token. Keep it out of screenshots, chat messages and issue reports.
3. In Marinara’s **Connections**, configure the **PocketTTS** audio account with that address. In **Jobs → Voice**, select that service.
4. Open the gear for **Voice settings → Who speaks**. Refresh the voice list and choose the built-in **loona** voice under **Shared voice**. Tap **Preview**.

If you only see voice IDs, speed and playback options, you are already in Voice settings. Go back to Connections to change the service. Switching providers can leave old IDs selected. Choose a voice from the new list.

## Add a sample

Use a voice you have permission to use. A quiet clip with one clear speaker is easier to reproduce than a mix of voices and music.

| Source | Action in Local Pocket TTS |
| --- | --- |
| WAV | **Import voice** and choose a 16-bit PCM WAV lasting 1–30 seconds |
| MP3 or MP4 | **Import voice** and select the file. Pastina uses up to the first 30 seconds of audio |
| Microphone | Enable microphone access, choose **Record voice**, then **Start** when ready. **Pause** releases the mic. **Resume** continues the clip. **Stop** opens the naming prompt |

## Assign or replace a voice

Refresh the voice list in Marinara. Use **Shared voice** for a common voice, or **Character and persona voices → Add voice** to assign one to a particular speaker. Check the individual assignment if changing the shared voice has no effect.

**Manage voices** lets you rename a sample, copy its ID or delete it. Replace assignments that point to deleted samples. To stop local synthesis, disable the local server and choose another Voice service if needed.

If preview works but a call stays silent, try typed input and [check the chat connection](../calls/README.md). If only a custom sample fails, preview loona again before changing server settings.
