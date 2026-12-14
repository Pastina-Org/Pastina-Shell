# Update Pastina and Marinara

[All guides](README.md) · [Backups](data/backups.md) · [Builds and channels](development/builds.md)

| What changes? | Where to look |
| --- | --- |
| Pastina APK, Android controls, packaged runtimes and Mari’s Pastina guides | GitHub Releases or **Dock settings → Check for Pastina updates** on builds with the updater |
| Marinara Engine, its server and web interface | Engine startup countdown and **Skip updates on startup** |
| A package asking for activation | **Developer tools → Restart Marinara** |

## Install an APK yourself

The built-in app updater is included in Build 51. If your copy predates it, visit [Releases](https://github.com/jaymangii/Pastina-Shell/releases) directly for your first upgrade.

1. When Pastina offers an update, choose **Open GitHub**. **Later** continues startup with your installed build.
2. Under **Assets**, download the newer APK. Open it from Downloads and approve Android’s update prompt.
3. Reopen Pastina and use **Developer tools → Copy device information** to check the installed build. Confirm your chats are present.

Install over the existing copy to retain app storage. If Android refuses the update, avoid uninstalling until you have an external backup. A build signed with another key cannot replace your installation in place.

## Let Pastina handle the download

Both download options start off. Checking for releases contacts GitHub before engine startup. It does not grant installation access.

1. Open **Sliders → Allow Pastina to download and open APK updates**. Leave automatic downloads off if you want to decide for each release. Tap **Apply**.
2. Reopen the sliders menu and tap **Check for Pastina updates**. When a compatible release is available, choose **Use Pastina**. You can still choose **Open GitHub**.
3. Pastina checks the APK against the published SHA-256 file, the installed app’s signing certificate, package name and version. If verification succeeds, tap **Install**.
4. On first use Android may ask you to allow installations from Pastina. Return to the installer and approve the update.

**Automatically download Pastina APK updates** starts the download when a newer eligible release is detected. Allow several hundred MB, including on mobile data. Android still asks before installation. Choosing **Later** after verification discards that download. To return to manual downloads, clear the in-app option and tap **Apply**.

If a release lacks a matching checksum, use the GitHub page to inspect the assets. If verification fails, stop and check the release before retrying. An unavailable release feed can also leave a check with no offer. The local Build 50 test used an included copy of Build 51 and did not exercise GitHub downloads.

## Control the engine update

During the three-second countdown, **Skip this update check** keeps your installed engine for one launch. Look for **Skipping update**. If you miss the window, let startup finish. To pause future engine checks, use **Sliders → Skip updates on startup**, confirm and tap **Apply**. While paused, **Check for updates this time** makes a one-time exception.

A newer engine can replace edits and download hundreds of MB. Save changes outside the app first. Pausing also delays bug and security fixes. Clear the checkbox and apply when ready. The previous engine copy cannot undo data migrations.

A full ZIP import skips only its first engine check. Developer restart and rebuild commands also skip the engine check for that restart. These controls operate independently from APK downloads.
