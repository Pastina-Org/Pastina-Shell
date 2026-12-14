# Developer tools

[All guides](../README.md) · [Backups](../data/backups.md) · [Build the Android app](builds.md)

Open the dock’s **angle brackets**. These controls operate on the local installation. Editing the installed engine does not modify the Pastina GitHub repository.

<img src="../../screenshots/dev-tools.jpg" width="290" alt="Pastina Developer tools menu">

## Let Professor Mari run a command

Ask Mari what command she needs and why. She can often read a guide or inspect files through structured tools without Bash.

1. Choose **Professor Mari’s Bash access → Enable**. Stay in Pastina while it creates and verifies a backup. If you cancel, leave during preparation or the backup fails, Bash stays off.
2. Ask Mari to run the specific command. For a harmless check, ask her to use Bash to run `pwd` and report the result. A successful command should show the engine directory.
3. Tap the same switch and disable access when finished. A server restart resets the grant. Revoking it cannot undo commands already run.

With Bash enabled, Mari can use Pastina’s permissions to read or change files, including chats, saved keys and local backups, and send data over the network. Android still isolates other apps’ private storage. Keep [an external backup](../data/backups.md) before major edits.

## Use your own console

**Bash console** starts in the engine directory. **Send** runs a line and **Last** recalls the previous command. The working directory persists within that session. Opening the console leaves Mari’s permission unchanged. Use the file browser for editing because full-screen terminal programs need an interactive terminal.

For example, inspect the installed project and its packages.

```bash
pwd
ls packages
```

## Edit source and apply changes

Open **Browse and edit source**, navigate into a folder, filter names and open a UTF-8 file up to 1 MiB. Save the file and keep an external copy. Edits under `dist` can disappear on rebuild.

| What changed | Use |
| --- | --- |
| A package needs activating, or a reload of the current compiled files is enough | **Restart Marinara** |
| Shared or server source under `packages/shared/src` or `packages/server/src` | **Build and restart → Restart With Rebuild** |
| Client interface source under `packages/client/src` | **Build and restart → Recompile, Rebuild, and Restart** |
| Android Java, the dock or bundled integrations | [Build a new Pastina APK](builds.md) |

Finish transfers and generations and save drafts first. Each restart reloads the WebView and skips the engine update. The interface build reuses installed stylesheets. A rebuild does not install extra dependencies or perform a full type check. For failures, find the first relevant error in **Logs → Build log**.

## Logs and diagnostics

Use **Logs** to search, **Copy all** for a short log or **Save .txt** for longer output. See [which log to choose](../TROUBLESHOOTING.md#report-a-problem). **Copy device information** is available without unlocking developer diagnostics.

Maintainer diagnostics include package status, guide publication, browser dictation, speech activity, notification layouts, away message history, local inference and recovery checks. The autonomous message test can create real messages and incur provider charges. Stop it from its notification. The recovery drill intentionally interrupts startup once.

## Where Mari gets her instructions

The APK includes [five templates](../../guide/). Pastina fills in device settings and publishes four articles under `docs/pastina-shell/` inside the installed engine plus a skill under `packages/server/dist/assets/mari-skills/`. These are generated copies. Edit the templates and rebuild the APK for permanent changes. Public documentation lives separately in this repository’s [docs folder](../README.md).
