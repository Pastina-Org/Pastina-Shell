# Building and distributing Pastina

[All guides](../README.md) · [Install an existing APK](../INSTALLATION.md)

## Build from a checkout

Use Linux x86-64 with JDK 21, Bash, curl, CA certificates, OpenSSL, GNU coreutils, findutils, tar, gzip, zip and unzip. Allow at least 4 GB of working space. Clone the whole repository so every numbered runtime part is present.

```bash
git clone https://github.com/jaymangii/Pastina-Shell.git
cd Pastina-Shell
bash build.sh
```

For a development checkout, run `git switch dev` before building. The build downloads pinned tools, checks hashes, unpacks the runtime, compiles the Android sources and signs the APK. Look in `out/` for the APK and its matching `.apk.sha256` file.

If a runtime checksum fails, restore the matching parts from the same checkout before rebuilding. If the guide copy fails, check that the checkout includes the root `guide/` directory. The public handbook is not a build input.

## Keep the signing identity

On first build the script can generate `.signing/signing.p12` and `.signing/password`. Back up both privately and reuse them. The checksum changes with the APK. It cannot replace either signing file. A locally signed installation needs future APKs signed with that same key.

## Stable and development channels

**main** holds stable source. **dev** is the working branch. A commit alone cannot change an installed Android app. On builds with channel selection, unlock Pastina developer tools and choose **Developer tools → Pastina build channel**. Select **Development builds** for signed test APKs or **Stable releases** to return to the regular feed.

The selection changes where Pastina checks. Android requires a newer compatible build. If the stable version is behind your development build, keep the current installation until a higher stable version ships. Back up before testing.

## Publish an update the app can find

For a stable release, choose a version code above all distributed builds, update the manifest and build from the intended commit. Attach both `Pastina-Shell-<versionCode>.apk` and `Pastina-Shell-<versionCode>.apk.sha256` to the latest published stable release. A draft or a source archive alone will not trigger the stable updater.

For a test release, the manual **Actions → Development APK** workflow runs on **dev** and publishes the **dev-latest** prerelease. It needs the existing signing key in the Actions secrets `PASTINA_SIGNING_KEY_BASE64` and `PASTINA_SIGNING_KEY_PASSWORD`. Store only the Base64-encoded keystore in the first and the password in the second. Never commit them. Check the resulting version code before the next stable release.

For a full update check, start with a lower signed build and a newer published release. Verify the GitHub link, opt-in download, Android confirmation and preservation of a test chat. An embedded test APK exercises installation but cannot verify GitHub availability.
