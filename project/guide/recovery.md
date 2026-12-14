# Pastina Shell updates and recovery

## Preserve local edits with skip-update

Normal startup checks for newer stable engine releases. It can download hundreds of megabytes. A newer release replaces the active engine tree and can displace local edits. Back up edits separately. Pastina keeps the preceding engine for recovery, but this does not undo data migrations.

{{dock}} {{reveal}} Tap the sliders icon, check Skip updates on startup, confirm the warning and tap Apply. Skipping can leave known security bugs unfixed. Uncheck and apply to resume normal checks. Skip this update check on the startup screen applies once. Tap within the three-second countdown. If skipping is already enabled, Check for updates this time does the reverse. Restart and rebuild from Developer tools skip the check once. There is no need to run git pull or a Termux launcher. The Android shell itself is updated by installing a compatible signed APK.

## Backups and recovery ZIP

For a normal backup, open Marinara settings, find Backup and Export and choose Download Backup. Select a private destination in the Android picker. Keep copies outside the app before changing versions.

If startup fails, choose Export pre-Bash backup directly on the Pastina Shell recovery screen. Select Latest or Previous by date and size and save the ZIP somewhere private. This works without a running server or WebView. If the latest copy is damaged, try the previous one. Select the encrypted ZIP directly in Marinara’s backup import and enter its password once you have a working installation. Export before uninstalling or clearing data. No pre-Bash copy exists until a backup has been created.

Export recovery ZIP is a separate option. The recovery export stops the server and writes an AES-encrypted ZIP with a one-time password. It can contain chats, keys, private source and logs. Never publish it. User content is under files/data. Check recovery.txt for omissions. Use Restore from ZIP on the recovery screen. For matching releases Pastina restores the client, server and shared source, installs fresh dependencies and rebuilds. Older releases can import data only. Save the password separately.

## Troubleshoot a failed startup

Check Developer tools → Logs → Live server log, Build log or Update log according to the failing step. If offline, retry without updating. For a failed edit, correct the source and rebuild. Record the exact action, Android version, Pastina build, engine version and a short redacted error. Remove secrets, private text and file paths before sharing. Distinguish Android host problems from engine problems before filing an issue.

## First launch and migration

For a regular Marinara backup, choose Start with a fresh Marinara Engine and restore inside Marinara. An encrypted pre-Bash export also belongs in Marinara's importer. Choose that ZIP directly and let Pastina decrypt it. Standard restores can omit saved provider credentials, so check your connections afterwards.

Use Import a full Marinara ZIP → Continue with ZIP for project source edits or large installations where regular restore times out. On the recovery screen, start with Restore from ZIP. Choose only trusted projects because their code runs locally.

- Pastina Native Backup opens the picker for a full project export. Create one while running via Developer tools → Backups → Export full Marinara ZIP. Finish calls and transfers first. Save drafts before the restart.
- Termux ZIP offers a downloadable script and copyable commands. Stop Marinara first. Grant storage access, install zip and run the commands in order in the same session. They expect Marinara-Engine under the Termux home folder and copy the ZIP to Downloads/marinara-repo/marinara-repo.zip. Keep this unencrypted copy private.
- PC ZIP accepts the entire Marinara project folder compressed on the computer. Include the active data folder. Transfer by USB or use trusted private storage.

## Passwords and compatibility

When exporting from Pastina, reveal and copy the generated password or save its text file separately before leaving the screen. For an encrypted import, paste the matching password or tap Use password file and choose a single-line text file. If rejected, check that the password belongs to this export. No external unzip app is required.

Compare the archive with the engine bundled in the APK. Matching versions can restore the client, server and shared source. Older archives with recognized data can restore data only. A newer archive needs an APK bundling a compatible release. Mixed package versions or multiple data folders can prevent import. Read the confirmation before replacing current data. A source-only restore can keep existing data.

The first launch after import skips the update check once. Your normal startup preference applies afterwards. Keep a separate copy of source edits or choose Skip updates on startup before the next launch. For a failed start, save recovery exports first. Retry without updating starts the installed version. Retry normally follows the usual startup path.
