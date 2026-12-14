set -e
upstream/.pnpm/@esbuild+linux*/node_modules/@esbuild/linux-x64/bin/esbuild upstream/packages/client/src/main.tsx upstream/packages/client/src/workers/weather-effects.worker.ts --bundle --minify --splitting --format=esm --target=es2022 --outdir=uiwork --jsx=automatic --loader:.css=empty --define:import.meta.env.DEV=false --define:import.meta.env.VITE_MARINARA_LITE='"true"' --define:__MARINARA_BUILD_COMMIT__='null' --metafile=uimeta.json --log-level=error
python3 project/client-pack.py
cp assets/ui.gz project/ui.gz
