# Components and sources

The Android shell is built from the files in [project](../project). The split runtime includes the engine snapshot and prebuilt dependencies. See the [README](../README.md) for extraction instructions. Keep the original license files with redistributed components.

| Component | Source and notices |
| --- | --- |
| Marinara Engine 2.5.3 | [Pasta-Devs](https://github.com/Pasta-Devs/Marinara-Engine), AGPL-3.0. The bundled engine archive contains the project files. |
| Android userland and Node.js | [Termux package repository](https://packages.termux.dev/apt/termux-main/), [build recipes and source references](https://github.com/termux/termux-packages). See [package versions and hashes](../project/runtime.json) and the licenses inside the runtime. |
| llama.cpp | [Android ARM64 release b10188](https://github.com/ggml-org/llama.cpp/releases/tag/b10188), MIT. See [staging script](../project/llama.py) and the bundled licenses for llama.cpp and GNU which. |
| esbuild for Android ARM64 | [esbuild 0.28.2](https://github.com/evanw/esbuild/tree/v0.28.2), MIT. |
| ZIP encryption | [Zip4j](https://github.com/srikanth-lingala/zip4j), Apache-2.0. |
| Voice runtime | [sherpa-onnx 1.13.8](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v1.13.8), Apache-2.0, with [ONNX Runtime](https://github.com/microsoft/onnxruntime), MIT. [Dependency sources and hashes](../project/pocket-build.sh). |
| Optional Pocket TTS model | [Kyutai](https://github.com/kyutai-labs/pocket-tts), CC BY 4.0 as distributed in the INT8 model archive. See [download details](../project/PocketTts.java). |
| Archive handling | [JavaScript dependencies](THIRD-PARTY.txt) and the Apache Commons license and notice files in this directory. |

Optional downloads can have separate terms. Check the license shipped with each model before distributing it.
