# Troubleshooting Pastina

[All guides](README.md) · [Frequently asked questions](FAQ.md)

Start with the symptom. Keep private data in place while diagnosing. Clearing app storage removes the local server files, chats and internal backups.

## Android refuses an APK

Check your CPU architecture, Android version and available space against [installation requirements](INSTALLATION.md). If Android blocks the source, grant permission to the app opening the APK. If the package conflicts with an existing installation, check whether it came from another signer or has a lower version code. Keep the installed copy until you have a verified external backup.

## No update appears

Check [Releases](https://github.com/jaymangii/Pastina-Shell/releases) for a newer numbered APK. An updated README, new commit or prerelease does not update the stable channel. If the page works but the check does not, retry on a working connection. See [APK and engine updates](UPGRADING.md) for the two separate controls.

## The dock disappeared

Swipe inward from the configured edge starting just inside Android’s gesture area. Tap the handle if visible. If it keeps happening, enable the handle or disable hiding in [Dock settings](settings/dock.md).

## Startup fails after an edit or update

Export a recovery archive and save its password. Try **Retry without updating**. Look for the first failed operation in the update or build log. Correct the source and use the [appropriate rebuild](development/tools.md#edit-source-and-apply-changes). If a restart cannot repair missing files, [restore a known working project](data/backups.md#recover-when-marinara-wont-start).

## Calls cannot answer

Try typed input during the call. If it also fails, search **Live server log** for `has no connection; the call cannot answer`. Marinara Calls can return no reply when the chat uses **Main**. Select a specific saved model connection in that conversation, then retry. The call summary connection handles a different task.

If text succeeds but speech fails, [check dictation](audio/dictation.md). If text arrives without audio, [check voice assignments](audio/voices.md). For a missing button, [activate the Calls package](calls/README.md).

## Missing notifications

- **Visible in the shade only** — Open **Bell → Chat popups · Android settings** and check the reply category and Do Not Disturb.
- **Only one conversation is silent** — Check **Muted chats**. If no away message was generated, check Autonomous messages in that conversation.
- **Only overnight** — Check Android battery restrictions and whether the local server was still running. Compare the message time with the server restart time. A message in history alone does not prove an alert reached Android.
- **Reply delivery uncertain** — Open the conversation before sending again. Check its model connection and whether a previous generation was busy.

See [notification setup](notifications/chat.md) for the separate Android and Marinara switches.

## A ZIP is rejected

Confirm the [backup type](data/backups.md#choose-a-backup). A full project goes to Pastina. A pre-Bash export goes to Marinara. Use the password from that exact export. For a version mismatch or several data folders, review [migration compatibility](data/migration.md#read-the-import-summary).

## Report a problem

Open **Developer tools → Logs** and choose the log closest to the failure.

| Log | Look for |
| --- | --- |
| Live server | Calls, transcription, package activation, server exits and request errors |
| Local model | Model loading, memory pressure and prompt processing |
| Update | Engine release download or staging errors |
| Build | Compilation errors after source edits |

Use **Copy device information** and include the Pastina build, engine version, device, Android version, exact steps, approximate time and expected result. Share only a short redacted excerpt. Remove private text, keys, cookies, tokenized URLs and identifying paths. Never attach a recovery ZIP or password.

[Report a Pastina bug or request a feature](https://github.com/jaymangii/Pastina-Shell/issues/new/choose). If you already know it happens in Marinara outside Pastina, use [Marinara Engine issues](https://github.com/Pasta-Devs/Marinara-Engine/issues). If unsure, say which environment you used.
