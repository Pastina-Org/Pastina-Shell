# Pastina Shell updates and recovery

## Preserve local edits with skip-update

Normal startup checks for newer stable engine releases. It can download hundreds of megabytes. A newer release replaces the active engine tree and can displace local edits. Back up edits separately. Pastina keeps the preceding engine for recovery, but this does not undo data migrations.

{{dock}} {{reveal}} Tap the sliders icon, check Skip updates on startup, confirm the warning and tap Apply. Skipping can leave known security bugs unfixed. Uncheck and apply to resume normal checks. Skip this update check on the startup screen is temporary. Restart and rebuild from Developer tools skip the check once. There is no need to run git pull or a Termux launcher. The Android shell itself is updated by installing a compatible signed APK.

## Backups and recovery ZIP

For a normal backup, open Marinara settings, find Backup and Export and choose Download Backup. Select a private destination in the Android picker. Keep copies outside the app before changing versions.

If startup fails, choose Export pre-Bash backup directly on the Pastina Shell recovery screen. Select Latest or Previous by date and size and save the ZIP somewhere private. This works without a running server or WebView. If the latest copy is damaged, try the previous one. Select the encrypted ZIP directly in Marinara’s backup import and enter its password once you have a working installation. Export before uninstalling or clearing data. No pre-Bash copy exists until a backup has been created.

Export recovery ZIP is a separate option. The recovery export stops the server and writes an AES-encrypted ZIP with a one-time password. It can contain chats, keys, private source and logs. Never publish it. User content is under files/data. Check recovery.txt for omissions. Use Restore from ZIP on the recovery screen. For matching releases Pastina restores the client, server and shared source, installs fresh dependencies and rebuilds. Older releases can import data only. Save the password separately.

## Troubleshoot a failed startup

Check Developer tools → Logs → Live server log, Build log or Update log according to the failing step. If offline, retry without updating. For a failed edit, correct the source and rebuild. Record the exact action, Android version, Pastina build, engine version and a short redacted error. Remove secrets, private text and file paths before sharing. Distinguish Android host problems from engine problems before filing an issue.
