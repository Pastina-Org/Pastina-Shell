const fs = require("node:fs");
const path = require("node:path");
const { createRequire, registerHooks } = require("node:module");
const { pathToFileURL } = require("node:url");

module.exports = function installWhisperBridge(serverRoot) {
    const serverRequire = createRequire(path.join(serverRoot, "package.json"));
    let sidecarUrl, transformerUrl, speechSource, transformerSource, common;
    try {
        const sidecar = path.join(serverRoot, "dist", "services", "sidecar", "sidecar-speech.service.js");
        const transformerCjs = serverRequire.resolve("@huggingface/transformers");
        const transformer = path.join(path.dirname(transformerCjs), "transformers.node.mjs");
        const local = createRequire(transformer);
        common = pathToFileURL(createRequire(local.resolve("onnxruntime-web")).resolve("onnxruntime-common")).href;
        const moduleFile = local.resolve("onnxruntime-web/ort-wasm-simd-threaded.mjs");
        const binaryFile = local.resolve("onnxruntime-web/ort-wasm-simd-threaded.wasm");
        if (!fs.existsSync(moduleFile) || !fs.existsSync(binaryFile)) return false;
        sidecarUrl = pathToFileURL(fs.realpathSync(sidecar)).href;
        transformerUrl = pathToFileURL(fs.realpathSync(transformer)).href + "?pastina-whisper";
        speechSource = fs.readFileSync(sidecar, "utf8");
        transformerSource = fs.readFileSync(transformer, "utf8");

        const patches = [
            ['import sharp from "sharp";', 'const sharp = () => { throw new Error("Image processing is unavailable in the Pastina speech worker."); };'],
            ['requireFromHere("onnxruntime-node")', 'requireFromHere("onnxruntime-web")'],
            ['} else if (apis.IS_NODE_ENV) {\n  ONNX = onnx_node_default;', '} else if (false) {\n  ONNX = onnx_node_default;'],
            ['ONNX = ort_webgpu_bundle_min_exports;', 'ONNX = onnx_node_default;'],
            ['var ONNX_ENV = ONNX?.env;', "var ONNX_ENV = ONNX?.env;\n" +
                "ONNX_ENV.wasm.numThreads = 1;\n" +
                "ONNX_ENV.wasm.wasmPaths = " + JSON.stringify({
                    mjs: pathToFileURL(moduleFile).href,
                    wasm: pathToFileURL(binaryFile).href,
                }) + ";"],
        ];
        const speechPatches = [
            ['return !isLite && hasNativeOnnxRuntimeBinding();', 'return true;'],
            ['available: !runtime.liteMode && runtime.bindingFound,', 'available: true,'],
            ['bindingFound: Boolean(expectedBindingPath && existsSync(expectedBindingPath)),', 'backend: "wasm",\n    bindingFound: Boolean(expectedBindingPath && existsSync(expectedBindingPath)),'],
            ['import("@huggingface/transformers")', 'import(' + JSON.stringify(transformerUrl) + ')'],
            ['env.useBrowserCache = false;', 'env.useBrowserCache = false;\n      env.useWasmCache = false;'],
            ['dtype: "q8",', 'dtype: "q8",\n        device: "wasm",'],
        ];
        for (const [from, to] of patches) {
            if (!transformerSource.includes(from)) return false;
            transformerSource = transformerSource.replace(from, to);
        }
        for (const [from, to] of speechPatches) {
            if (!speechSource.includes(from)) return false;
            speechSource = speechSource.replace(from, to);
        }
    } catch (error) {
        console.warn("[Pastina] Local Whisper runtime is unavailable:", error.code || error.name);
        return false;
    }
    registerHooks({
        resolve(specifier, context, next) {
            if (context.parentURL === transformerUrl && specifier === "onnxruntime-common")
                return { url: common, shortCircuit: true };
            return next(specifier, context);
        },
        load(url, context, next) {
            if (url === sidecarUrl) return { format: "module", source: speechSource, shortCircuit: true };
            if (url === transformerUrl) return { format: "module", source: transformerSource, shortCircuit: true };
            return next(url, context);
        },
    });
    return true;
};
