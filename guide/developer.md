# Pastina Shell developer tools

## How to grant Professor Mari Bash access

{{dock}} {{reveal}} Tap the angle brackets icon (Developer tools), then Professor Mari’s Bash access. If it says Off, tap Enable in the warning only if you trust the agent and content. If it says On, tapping the option offers to turn it off.

The latest setting reported by Pastina is **{{bash}}**. Bash starts off each time the server starts. Mari can normally search documentation, read files and propose edits without Bash. Ask what command is needed before granting it. Mari can use Pastina’s permissions to read or change Marinara files, chats, and saved API keys and send data over the network. This does not grant access to other apps’ private data. Turning access off cannot undo earlier commands.

## Automatic backups before Bash

When you enable Mari’s Bash access, Pastina creates and verifies a Marinara data backup first. Keep Pastina open until it finishes. If you cancel, leave the app during preparation, or the backup fails, Bash stays off. Finish any uploads and check storage before retrying. Revoking access takes effect without waiting for a backup.

Developer tools → Backups → Export pre-Bash backup lets you export either of the last two verified backups as a ZIP. Pastina compresses them in private storage. Text compresses well, but media-heavy backups can still be large. Select the encrypted ZIP directly in Marinara’s backup restore feature and enter the password when Pastina asks. Developer tools → Backups → Export full Marinara ZIP stops the server, exports a recovery archive and restarts without updating. Keep exported copies private because they can include chats and saved API keys. Pre-Bash backups exclude engine source edits and downloaded models. These local copies share Pastina’s storage permissions, so Mari can modify them with Bash enabled. Uninstalling clears them. Export a separate copy before important work.

## Bash console and source files

Developer tools → Bash console opens your own shell in the engine directory. This does not give Mari access. Send runs the typed line and Last recalls the previous one. Commands share a working directory until you close the console. Full-screen terminal editors require a terminal interface the console does not provide.

Use Browse and edit source for UTF-8 files up to 1 MiB. Select a folder, filter names and open the file. Tap Save before leaving. Shared and server TypeScript is under packages/shared/src and packages/server/src. Keep a separate copy of local changes before updating. Edits to compiled dist files are temporary.

## Restart With Rebuild

Save drafts and wait for active generations and file transfers. Choose Developer tools → Build and restart → Restart With Rebuild → Restart. Pastina compiles shared and server source locally, then starts the server and recreates the WebView. This restart skips updates. It does not compile client UI source, install new dependencies or type-check the project.

Developer tools → Restart Marinara skips compilation and updates. Use it when the compiled files are already correct. Developer tools → Build and restart → Recompile, Rebuild, and Restart activates interface changes and rebuilds server and shared code. It reuses installed stylesheets. All three reset Mari's Bash permission. For a failed build, read Developer tools → Logs → Build log, fix the first error and retry. The last working compiled files are retained on compilation failure. A failed server startup after activation triggers restoration of the previous build. Source edits remain. This does not roll back changes to data.

## Logs and diagnostics

Developer tools → Logs groups Live server log, Local model log, Update log and Build log. The live server log starts with the Node process ID and launch time. Restart Marinara waits for the old server to exit before launching another one. It skips the engine update and preserves saved data.

Use the search field to narrow down errors, Copy all for short logs or Save .txt for a longer one. For an issue report, Developer tools → Copy device information collects system and version details. Include the action, time, expected result and redacted error. Review the report before posting.

## Packages and Pastina diagnostics

If an installed package asks for a restart, use Restart Marinara first. Check the Live server log for activation errors if it stays pending. A ready Calls package can still have a missing chat connection. For silent calls, see android.md.

Pastina diagnostics is a hidden developer menu. Give ordinary users the accessible controls above. If the menu is already unlocked, it includes package activation and Calls status, guide publication status, browser dictation, background speech tracing, call notification layouts, local runtime checks, away notification history and recovery testing. The autonomous message test can generate real messages in the selected chat using its connection. Stop the test from its notification. Recovery testing deliberately interrupts startup once.

Pastina maintains its own guide templates outside the engine. It removes its published copies before updates and republishes four guides and a Mari skill at startup. If the answers seem stale, check docs/pastina-shell/android.md and the installed APK version. Updating Marinara alone cannot refresh the bundled templates.
