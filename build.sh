#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
mkdir -p .build/tools .signing out
root=$PWD
tools=$root/.build/tools
fetch(){
    if [[ ! -f "$tools/$1" ]]; then
        curl -fsSL --retry 3 "$2" -o "$tools/$1.tmp"
        mv "$tools/$1.tmp" "$tools/$1"
    fi
}
fetch ecj.jar https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar
fetch android.jar https://raw.githubusercontent.com/Sable/android-platforms/master/android-35/android.jar
fetch b.zip https://dl.google.com/android/repository/build-tools_r35_linux.zip
(cd "$tools" && sha256sum -c "$root/tools.sha256")
sha256sum -c runtime/checksums.sha256
work=$(mktemp -d "$root/.build/run-XXXXXXXX")
trap 'rm -rf "$work"' EXIT
cat runtime/part-* | tar -xzf - -C "$work"
cd "$work"
unzip -qo "$tools/b.zip"
ln -s "$tools/android.jar" android.jar
ln -s "$tools/ecj.jar" ecj.jar
ln -s "$root/project" project
mkdir -p classes dex res/drawable-nodpi assets/guide
export TMPDIR=$work
if [[ ! -f "$root/.signing/signing.p12" ]]; then
    if [[ -e "$root/.signing/password" ]]; then
        echo 'Restore the missing signing.p12 before building.' >&2
        exit 1
    fi
    openssl rand -hex 24 > "$root/.signing/password"
    keytool -genkeypair -alias local -keyalg RSA -keysize 3072 -validity 10000 -keystore "$root/.signing/signing.p12" -storepass:file "$root/.signing/password" -dname "CN=Pastina Shell"
fi
cp -R project/res/. res/
cp project/pastina.webp res/drawable-nodpi/pastina.webp
cp "$root"/docs/pastina-shell/*.md assets/guide/
pocket_jars=(project/zip4j.jar pocket/*.jar)
pocket_cp=$(IFS=:; printf '%s' "${pocket_jars[*]}")
java -jar ecj.jar -8 -proc:none -cp "android.jar:$pocket_cp" -d classes project/*.java
java -cp android-15/lib/d8.jar com.android.tools.r8.D8 --min-api 28 --lib android.jar --output dex $(find classes -name '*.class') "${pocket_jars[@]}"
android-15/aapt package -f -M project/AndroidManifest.xml -S res -I android.jar -F raw.apk
cp dex/classes.dex .
cp project/ui.gz project/client.cjs project/whisper.cjs project/probe.cjs project/rebuild.cjs project/start.cjs project/gateway.mjs project/bridge.js project/update.cjs project/tar.cjs assets/
for file in dex/classes*.dex; do cp "$file" .; done
zip -q -0 raw.apk classes*.dex
zip -q -0 raw.apk assets/ui.gz assets/client.cjs assets/engine.zip assets/package-dependency.zip assets/llama/* assets/guide/*.md assets/whisper.cjs assets/probe.cjs assets/rebuild.cjs assets/start.cjs assets/gateway.mjs assets/bridge.js assets/update.cjs assets/tar.cjs classes.dex
zip -q -1 raw.apk lib/arm64-v8a/*.so
android-15/zipalign -f 4 raw.apk aligned.apk
rm raw.apk
version=$(sed -n 's/.*android:versionCode="\([0-9]*\)".*/\1/p' project/AndroidManifest.xml)
apk="$root/out/Pastina-Shell-$version.apk"
java -jar android-15/lib/apksigner.jar sign --ks "$root/.signing/signing.p12" --ks-pass "file:$root/.signing/password" --out "$apk" aligned.apk
java -jar android-15/lib/apksigner.jar verify --verbose --print-certs "$apk"
cd "$root/out"
sha256sum "$(basename "$apk")" > "$(basename "$apk").sha256"
echo "Built $apk"
