import hashlib,json,re,shutil,subprocess,tarfile
from pathlib import Path
archive=Path('llama/android.tar.gz')
name='llama-b10188-bin-android-arm64.tar.gz'
digest='bab11bebc8cd9b4d28e64ac1e0341e5ea6a7cd70feedbf22b8b48ea77fae727b'
if not archive.is_file():
    subprocess.run(['curl','-fsSL','--retry','3','https://github.com/ggml-org/llama.cpp/releases/download/b10188/'+name,'-o',archive],check=True)
if hashlib.file_digest(archive.open('rb'),'sha256').hexdigest()!=digest:raise ValueError('Unexpected llama.cpp archive')
dest=Path('lib/arm64-v8a')
out=Path('assets/llama')
out.mkdir(parents=True,exist_ok=True)
strip=shutil.which('aarch64-linux-gnu-strip') or shutil.which('llvm-strip')
libs={'libmtmd.so','libllama.so','libllama-common.so','libllama-server-impl.so','libggml-base.so','libggml.so'}
with tarfile.open(archive) as tar:
    libs.update(Path(m.name).name for m in tar if m.name.startswith('llama-b10188/libggml-cpu-') and m.name.endswith('.so'))
    if len(libs)!=13:raise ValueError('Missing CPU backends')
    for src in sorted(libs|{'llama-server'}):
        target=dest/('libpastina-llama.so' if src=='llama-server' else src)
        with tar.extractfile('llama-b10188/'+src) as inp,target.open('wb') as f:shutil.copyfileobj(inp,f)
        if strip:subprocess.run([strip,'--strip-debug',target],check=True)
        elf=subprocess.check_output(['readelf','-h','-d',target],text=True)
        missing=set(re.findall(r'Shared library: \[(.*?)\]',elf))-libs-{'libc.so','libm.so','libdl.so'}
        if missing or 'AArch64' not in elf:raise ValueError((src,missing))
    (out/'LICENSE').write_bytes(tar.extractfile('llama-b10188/LICENSE').read())
shutil.copyfile('root/data/data/com.termux/files/usr/bin/which',dest/'libpastina-which.so')
shutil.copyfile('llama/which-LICENSE',out/'which-LICENSE')
record=dict(build='b10188',variant='android-arm64-cpu',platform='android',arch='arm64',assetName=name,assetSha256=digest,dependencyAssetSha256=[],directoryName='pastina-llama',serverRelativePath='llama-server',source='bundled')
(out/'runtime.json').write_text(json.dumps(record))
