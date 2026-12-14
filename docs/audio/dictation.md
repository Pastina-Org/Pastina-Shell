# Speech recognition and local Whisper

[All guides](../README.md) · [Calls](../calls/README.md) · [Spoken replies](voices.md)

Dictation converts your speech to text. The character’s voice service handles playback separately. Grant microphone access in the dock and Android before testing speech.

## Pick a call input mode

| Mode | Where your input goes |
| --- | --- |
| Browser speech recognition | Pastina connects the WebView to Android’s speech recognition service. That service may use the internet |
| Mic recording + Local Whisper | Records a clip. A configured speech server can be used first, even with a downloaded local model |
| Manual system dictation | Focuses the call input so you can use your keyboard’s dictation or type |
| Provider-native audio/video | Sends supported media to the conversation model. Check your provider’s capabilities |

Select the mode in **Chat Settings → Agents → Calls** with **Call Audio Pipeline** enabled.

## Use Whisper on the phone

1. In **Connections → On this device → Local speech model**, download a model such as Whisper Tiny. Wait for **Downloaded**.
2. In **Dictation settings**, enable **Speech-to-text microphone**. Keep a private copy of your existing service settings if you plan to switch back.
3. Clear **Server URL** and save. The model name in the remote provider field is separate from the downloaded model.
4. Select **Mic recording + Local Whisper** in Calls. Say a short, distinctive phrase and check the transcript.

To isolate local transcription, try dictating with the network off after downloading the model. A remote chat model or voice may still fail offline. Judge this check by the transcript alone.

## Use a speech API again

Restore the provider’s transcription URL, key and model in **Dictation settings**. Use **Test**, then try a short recording. The call mode can stay on **Mic recording + Local Whisper**. A downloaded model alone does not force local processing.

## No transcript

If browser recognition fails, check that Android has a speech recognition service enabled. Try manual input to isolate the chat model. If only Whisper fails, confirm the download, check free space and inspect **Developer tools → Logs → Live server log**. For an error mentioning ONNX or sharp, include the Pastina build and engine version in a report. Desktop package installation instructions may not apply to the Android runtime.
