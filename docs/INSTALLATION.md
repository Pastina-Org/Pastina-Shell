# Install Pastina Shell

[All guides](README.md) · [Moving from another installation](data/migration.md)

## Before downloading

Use an ARM64 device running Android 9 or later. Update Android System WebView if available. The APK is roughly 450 MB. Allow several GB free for extraction, updates and backups, plus space for any speech or language models you download.

You do not need root, Termux, a separate Node.js installation or a second device. A remote model provider may require an account and may bill for requests.

## Install the APK

1. Open [Pastina Shell Releases](https://github.com/jaymangii/Pastina-Shell/releases). Choose a stable release and expand **Assets**. If no APK is listed, there is no packaged download for that release.
2. Download the file named `Pastina-Shell-<number>.apk`. The source archives contain code. The `.sha256` file contains the checksum.
3. Open the APK from Downloads. If Android asks, allow the browser or file manager you used to install apps from this source. Return to the installer and tap **Install**.
4. Open Pastina. Existing users should see an update prompt from Android during installation. If Android refuses an upgrade, [check the signature and version first](TROUBLESHOOTING.md#android-refuses-an-apk).

## Choose the first screen

| What you have | What to choose |
| --- | --- |
| Nothing to import | **Start with a fresh Marinara Engine** |
| A backup downloaded from Marinara or a pre-Bash backup | Start fresh, then restore inside Marinara |
| A full project from Pastina, Termux or a computer | **Import a full Marinara ZIP** and follow the [migration guide](data/migration.md) |

Let the first setup finish. Pastina extracts the bundled engine and starts the local server. A check for a newer engine can also download files. If you reach the recovery screen, [save existing data before retrying](data/backups.md#recover-when-marinara-wont-start).

## Get a first reply

Open Marinara’s **Connections** and configure the provider and model you intend to use, or [download a local model](models/local.md). Create a character or import a card. Open a chat, select a model connection for that chat and send a short message. Verify text works before setting up Calls.

Swipe inward from the bottom edge for the [utility dock](settings/dock.md). You can leave microphone, camera, screen sharing, notifications and Mari’s Bash access off until you use those features.

Before moving your real chats, make a small change, reopen Pastina and confirm it stayed. Then [export a backup](data/backups.md) outside the app.
