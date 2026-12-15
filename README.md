<p align="center"><img src="project/pastina.webp" width="104" alt="Pastina Shell logo"></p>

# Pastina Shell

[User guide](docs/README.md) · [Installation](docs/INSTALLATION.md) · [Updates](docs/UPGRADING.md) · [Troubleshooting](docs/TROUBLESHOOTING.md) · [FAQ](docs/FAQ.md)

Run [Marinara Engine](https://github.com/Pasta-Devs/Marinara-Engine) on an Android phone with one app. Pastina starts a local Node.js server, opens Marinara in a WebView, and keeps your project and chats in the app’s private storage. You can use it without installing Termux or running a separate server.

Pastina is an independent Android project. This build targets **ARM64 phones running Android 9 or later** and includes Marinara Engine 2.5.3. A current Android System WebView is recommended. The APK is about 450 MB because it includes the engine and native runtimes. Allow several GB for installation, backups and optional models.

## Android Communication Features
Pastina has optional bridges to android that you can turn on in settings which let you use SMS-like features with your bots, such as keeping your calls going while you switch to other apps and creating notifications that you can reply to inline. You can mute notifications for any chat for a specified time, and using the block button disables autonomous messages for that chat without having to open the app. All Pastina android features are created from Pastina itself, with no changes to Marinara's source code.
<table>
  <tr>
    <td><img src="screenshots/persist-call.gif" alt="Persistent call" width="320"></td>
    <td><img src="screenshots/popup-reply.gif" alt="Popup reply" width="320"></td>
    <td><img src="screenshots/reply-block.gif" alt="Blocking" width="320"></td>
  </tr>
  <tr>
    <td align="center">Persistent call</td>
    <td align="center">Popup reply</td>
    <td align="center">Blocking</td>
  </tr>
</table>

## Mari Compatibility
<p align="center">
  <img src="screenshots/mari-ball-knowledge.jpg" alt="Mari recognizing Pastina Shell" width="420">
</p>
Mari gets provided the docs for Pastina in this shell, so you can ask her questions and get help with setup and troubleshooting!
Pastina is also the only app with Bash access for Mari, so she can write you personal add-ons or whatever else you need her to do. It is off by default, and if you turn it on a backup of your Marinara is created automatically. If the backup fails to create, she won't be given access.

## Install from a release

1. Open **Releases** on this repository and download the latest **Pastina-Shell-…apk** asset. GitHub’s automatic source archives are for developers.
2. Open the APK. If prompted, allow installation from the browser or file manager you used. Tap **Install**.
3. Choose **Start with a fresh Marinara Engine** or **Import a full Marinara ZIP**. For a regular Marinara backup, start fresh and use Marinara’s own backup importer.
4. Configure a model connection in Marinara or try a supported local model. Remote providers may require credentials and charge for use.

Install subsequent signed releases over your copy to keep data. Export a backup and save its password before uninstalling or clearing app storage. Android removes the private project and local backups when you clear data.

## Using Pastina

Swipe inward from the bottom edge or tap the handle to reveal the dock. The sliders open dock settings. Choose a different edge, drag the handle along it, turn off auto-hide, or enter a custom hex color. The Android navigation bar follows the active interface. Device software controls the final appearance.

| Feature | How to use it |
| --- | --- |
| Calls across apps | Install Conversation Calls in Marinara, restart the server and set up speech input and output. Enable the microphone and notifications in Pastina, then choose **Continue call when switching apps** in the microphone menu. Start a call before leaving the app. Mute or hang up from the ongoing notification. |
| Camera and screen sharing | Grant access when needed. Start sharing in a call with a compatible provider and model. Android asks which screen or app to share. |
| Dictation | Use Android speech recognition, a compatible transcription service, or download a local Whisper model in Marinara. Clear the remote dictation server URL to use the downloaded model. Android speech services may use a network connection. |
| Local voices | Open **Microphone → Local Pocket TTS** to download voice resources, manage samples, record a voice or import audio. Select the local service in Marinara. Use voices you have permission to use. |
| Background conversations | In Pastina’s Notifications menu, enable **Keep Marinara running**. Leave autonomous messages enabled in the desired chats. The local server can continue after removing Pastina from Recents. This uses extra battery and may incur API charges. **Stop and exit** ends the current session. Disable the setting to prevent automatic activation on future launches. |
| Chat alerts | Enable notifications in Pastina and the corresponding **Mobile app** alerts in Marinara. Choose **Customizable notifications** for previews, portraits, name-first titles, inline replies and chat controls. Mute individual conversations or disable autonomous messages for a chat. |
| Local inference | Pastina includes the CPU version of llama.cpp. Model weights download separately. Small models suit short requests. Long Professor Mari prompts can take several minutes. |
| File transfers | Use Android’s file picker for characters, lorebooks, images and exports. Choose individual files without granting broad gallery access. |

Android can suspend or end background processes. Away messages need a running server. Mobile alerts control notification delivery. Inline replies and Block require an open WebView. Android power management may delay network access. Notification content can be visible on the lock screen. Remote AI, voice and transcription services receive the content you send them.

## Backups and recovery

- **Marinara backup** works for routine transfers. Restore it through Marinara. You may need to re-enter API keys.
- **Developer tools → Backups → Export full Marinara ZIP** pauses the server, saves an encrypted recovery archive and restarts. Keep the generated password separately. Pastina can read the password from the saved text file.
- **Pre-Bash backups** are verified Marinara backups created before Professor Mari receives shell access. Pastina keeps two. Select an exported backup directly in Marinara’s importer and enter the password when Pastina prompts.
- **Restore from ZIP** on the recovery screen accepts Pastina recovery archives and supported full Termux or PC project folders. Use a full folder when you need source edits or a large restore times out. Stop the original server before copying. The import wizard includes Termux commands and a downloadable script. Transfer private data securely.

Only import projects you trust. Matching releases restore client, server and shared source and rebuild with Android dependencies. Older projects can import recognized data only. Newer versions require a compatible Pastina release. Keep a separate copy of external data, custom dependencies, generated files and edits outside the supported source folders. A restore can replace existing data.

## Updates and developer tools

Pastina checks for stable Marinara releases on normal startup. Tap **Skip this update check** during the countdown to keep the installed version once. Imports skip the first check. Updates can replace source edits. Save a copy before updating, or use **Dock settings → Skip updates on startup** while working. Pastina checks GitHub Releases when it opens and offers newer signed APKs. Choose **Open GitHub** to download and install the APK yourself. To use the built-in installer, enable **Allow Pastina to download and open APK updates** in Dock settings, tap Apply, then choose **Use Pastina** when offered. Automatic downloads are a separate opt-in. Android still asks you to approve installation. Hidden Pastina developer tools can switch between stable and signed development builds.

- **Restart Marinara** restarts the server and reloads the interface.
- **Build and restart → Restart With Rebuild** applies server and shared source edits.
- **Build and restart → Recompile, Rebuild, and Restart** also compiles React and TypeScript interface edits. It reuses the installed stylesheets.
- **Bash console** opens a local shell. Professor Mari’s Bash access is a separate opt-in permission that resets on server restart. Commands can change private files, read saved keys and send data over the network. Review commands before granting access.

## Build the APK from source

Use Linux x86-64, JDK 21, Bash, curl, OpenSSL, GNU coreutils, findutils, tar, gzip, zip and unzip. Allow about 4 GB of working space. For Debian or Ubuntu with JDK 21 available, install prerequisites with

```bash
sudo apt-get install openjdk-21-jdk-headless curl ca-certificates openssl coreutils findutils tar gzip zip unzip
```

Clone the repository or extract the complete source ZIP. In the folder containing this README, run

```bash
bash build.sh
```

The first build downloads pinned Android build tools, Android API 35 and the Eclipse Java compiler. The script checks SHA-256 hashes, extracts the runtime parts, compiles the Java source, packages resources and the WebView bridge, and signs and verifies the APK. Find the APK and checksum in **out/**.

On first use, the script generates a private signing key and password under **.signing/**. Back up both files privately. Reuse the same pair for every update. A locally signed build needs its own matching signature for upgrades. Never commit the signing directory.

### Development builds and in-app updates

The `dev` branch is the development line. To publish its current signed test build, open **Actions → Development APK**, select the `dev` branch, and run the workflow. It replaces the `dev-latest` prerelease with the current APK and SHA-256 file. The app's hidden Pastina developer tools can select Development builds and install that release.

The workflow requires two repository Actions secrets containing the signing key used by the installed APK:

- `PASTINA_SIGNING_KEY_BASE64`: Base64 encoding of `.signing/signing.p12`.
- `PASTINA_SIGNING_KEY_PASSWORD`: the contents of `.signing/password`.

Never add either value to the repository. A different key cannot update an existing installation. Dev APK version codes increase with workflow runs; set each stable release's version code above the highest dev build before publishing it. In-app release checks require this repository to be public.

### Project layout

- **[docs/](docs/README.md)** contains the public user handbook.
- **[guide/](guide/)** contains the templates Pastina installs for Professor Mari.

- **project/** contains Android Java sources, resources, the WebView bridge, Node.js integration, recovery and compiler scripts.
- **runtime/** contains the pinned engine, native ARM64 executables, Java dependencies and notices in numbered parts. Keep every part together. The build automatically joins them. Each part is under 23 MiB.
- **project/ui.gz** supplies packaged dependencies for on-device interface builds. **project/zip4j.jar** handles encrypted archives.
- **notices/** contains third-party notices and component information.

The standard build compiles Pastina against packaged dependencies. It uses prebuilt Node.js, llama.cpp, speech libraries and the staged Marinara distribution. To inspect the engine source and dependencies separately, run

```bash
mkdir -p .build/inspect
cat runtime/part-* | tar -xzf - -C .build/inspect
unzip -q .build/inspect/assets/engine.zip -d .build/inspect/engine
```

## Screenshots
<p align="center">
  <img src="screenshots/dock-bottom.jpg" alt="Dock at bottom" width="240">
  <img src="screenshots/dock-left.jpg" alt="Dock on the left" width="240">
  <img src="screenshots/dock-top.jpg" alt="Dock at top" width="240">
  <img src="screenshots/doc-right.jpg" alt="Dock at right" width="240">
</p>
<p>You can change the location of the utility doc. It hides itself after a few seconds of inactivity. There are also settings for changing its color and removing the handle.</p>

<p align="center">
  <img src="screenshots/camera-permission.jpg" alt="Camera permission" width="240">
  <img src="screenshots/mic-subnav.jpg" alt="Microphone submenu" width="240">
  <img src="screenshots/notif-subnav.jpg" alt="Notification submenu" width="240">
</p>
<p>No android features are enabled by default. You can manually toggle them or choose not to use them at all.</p>

## Report an issue

Open **Developer tools → Copy device information**. Include that text, what you expected, what happened and the shortest steps that reproduce it. For background issues, mention whether the screen was locked and whether the app was reopened. Include only relevant, redacted lines from **Developer tools → Logs**. Keep passwords, API keys, chat content and recovery archives private.

## License and credits

Pastina Shell and Marinara Engine use the GNU Affero General Public License v3. See [LICENSE](LICENSE) and [component notices](notices/COMPONENTS.md). Third-party software and optional models retain their own licenses.
