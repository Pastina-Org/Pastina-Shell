# Local language models

[All guides](../README.md) · [Whisper for speech input](../audio/dictation.md) · [Pocket TTS for output](../audio/voices.md)

Pastina includes an Android ARM64 CPU build of llama.cpp. Marinara manages model downloads and decides which features can use them. The APK does not include language model weights.

## Download and load

1. In Marinara’s on-device model controls, choose **Auto** or **System** for the llama.cpp runtime. A different backend may request another runtime.
2. Choose a small supported model. Check available storage and memory. Keep the app in the foreground during the first download.
3. Wait for installation, then load the model. The file lives in the private `data/models` directory. Loading requires additional memory for the conversation context.
4. Try a short request in a supported feature. Use **Developer tools → Logs → Local model log** to see whether the model loaded and accepted work.

You do not need to grant Professor Mari Bash access. A model shown as installed may still be unavailable for a particular chat type.

## Interpret a long wait

| Log or symptom | Meaning |
| --- | --- |
| Model loaded and listening | The runtime started. This does not guarantee the next request fits |
| Prompt processing with increasing token counts | The model is reading context before generating an answer |
| Readiness probe timed out | Startup or a warm-up request took too long. Compare the live server and model logs |
| Reply budget reduced or prompt trimmed | The assembled input left little room for output |

A short greeting to Professor Mari can include thousands of tokens of instructions and tools. For a slow first response, try a smaller context or a simpler task. If available, compare Classic with Pi. A small model may miss documentation even when Mari’s guide is installed. Use a connection suited to long prompts for extensive workspace tasks.

A missing local model entry in a roleplay selector does not establish a failed download. Check which jobs Marinara supports before reinstalling.
