set -eu
mkdir -p pocket lib/arm64-v8a
fetch_pocket_dependency(){
 file=$1
 url=$2
 digest=$3
 if ! test -f "pocket/$file"; then
  curl -fsSL --retry 2 "$url" -o "pocket/$file.tmp"
  mv "pocket/$file.tmp" "pocket/$file"
 fi
 printf '%s  %s\n' "$digest" "pocket/$file" | sha256sum -c -
}
fetch_pocket_dependency pocket-runtime.aar https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-static-link-onnxruntime-1.13.8.aar b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471
fetch_pocket_dependency kotlin-stdlib-2.2.21.jar https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.2.21/kotlin-stdlib-2.2.21.jar 6558a3d233da56a20934b32159f9db5f86ed5816ef098f78a2c223dc6abb79dd
fetch_pocket_dependency commons-compress-1.28.0.jar https://repo.maven.apache.org/maven2/org/apache/commons/commons-compress/1.28.0/commons-compress-1.28.0.jar e1522945218456f3649a39bc4afd70ce4bd466221519dba7d378f2141a4642ca
fetch_pocket_dependency commons-io-2.20.0.jar https://repo.maven.apache.org/maven2/commons-io/commons-io/2.20.0/commons-io-2.20.0.jar df90bba0fe3cb586b7f164e78fe8f8f4da3f2dd5c27fa645f888100ccc25dd72
fetch_pocket_dependency commons-lang3-3.18.0.jar https://repo.maven.apache.org/maven2/org/apache/commons/commons-lang3/3.18.0/commons-lang3-3.18.0.jar 4eeeae8d20c078abb64b015ec158add383ac581571cddc45c68f0c9ae0230720
unzip -p pocket/pocket-runtime.aar classes.jar >pocket/pocket-api.jar
unzip -p pocket/pocket-runtime.aar jni/arm64-v8a/libsherpa-onnx-jni.so >lib/arm64-v8a/libsherpa-onnx-jni.so
