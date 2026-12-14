# Local models and llama.cpp in Pastina Shell

## Built-in model downloads

Pastina Shell bundles the Android ARM64 CPU version of llama.cpp b10188. The model weights are separate. Select Auto or System for the llama.cpp runtime in Marinara. A GPU-specific runtime or an alternative backend may trigger a different download. No Termux install or Bash permission is required.

Start with a small compatible GGUF model. Leave Pastina in the foreground for the first download. The model files live in the private data/models folder. A completed download and a successful model load are separate checks. If a download disappears, check storage, connectivity and logs before retrying. Do not assume that an interrupted transfer means the device cannot run the model.

## Test the local runtime

{{dock}} {{reveal}} Tap Developer tools → Diagnostics → Check llama.cpp. This checks the executable and loads its libraries. An empty accelerator list is normal for the CPU build. The test does not run inference. After choosing a model, generate a short reply to test its weights and memory requirements.

Open Developer tools → Logs → Local model log for inference startup errors or Live server log for download and application errors. Share only short redacted excerpts. If Auto cannot locate the runtime, try System and check again. A new engine version may require a newer Pastina release. Pastina updates its native executable through the APK, independent of engine updates.

## Local inference diagnostic

Developer tools → Diagnostics → Local inference diagnostic checks process counts, memory, CPU, Android thermal status where supported and power saver. When exactly one recognized server is running and idle it tries a short fixed prompt without Mari. It may replace the cached prompt. Unknown readings appear as a question mark. No visible process can also mean the server stopped or Android restricted visibility. Multiple processes alone do not establish that any process is orphaned.
