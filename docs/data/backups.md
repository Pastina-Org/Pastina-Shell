# Files, backups and crash recovery

[All guides](../README.md) · [Import a project](migration.md) · [Before changing source](../development/tools.md)

## Transfer individual files

Use Marinara’s attachment or import control, then select a file in Android’s document picker. You can attach an existing photo without granting access to your whole gallery. For a character card with an embedded lorebook, check both libraries after import. Export the character and lorebook separately from their respective menus if you want two independent copies.

For a download, choose a destination and filename in the Android save dialog. Keep important exports outside Pastina. Closing or force stopping the app leaves private files in place. Clearing storage or uninstalling removes them.

## Choose a backup

| What you need | Create it | Restore it |
| --- | --- | --- |
| Move everyday Marinara data | Marinara settings → **Backup and Export → Download Backup** | Marinara’s backup importer |
| Undo data changes made after enabling Bash | Pastina takes a snapshot before granting access. Export it from **Developer tools → Backups → Export pre-Bash backup** | Marinara’s importer, with Pastina handling the encrypted wrapper |
| Recover a broken engine or preserve supported source edits | **Developer tools → Backups → Export full Marinara ZIP** | Pastina’s **Restore from ZIP** or first launch |

A normal Marinara restore can omit provider keys. Check your connections afterwards. Pre-Bash snapshots are data backups and exclude engine source edits and downloaded models. Pastina keeps the two latest verified snapshots in private storage. Export one before another two grants replace it.

## Save an encrypted export

Finish calls, generations and transfers. Save drafts. A full export pauses the server and restarts it afterwards. Reveal the generated password and copy it or save the password text file before leaving the dialog. Keep it separately from the ZIP. Each export has its own password.

Select the encrypted file directly when restoring. Paste its password or choose **Use password file** and select the matching single-line text file. If the password fails, check the export date and file size before trying another password. You do not need an external unzip app.

The full archive may contain private conversations, API keys, logs and source code. Keep it private even if encrypted. A regular download from Marinara does not automatically receive Pastina’s export password.

## Recover when Marinara won’t start

1. On the recovery screen, use **Export recovery ZIP** before replacing anything. Save the password. If Bash was enabled, also export **Latest** or **Previous** under **Export pre-Bash backup**. Neither action requires the chat UI.
2. Try **Retry without updating**. If it works, export a normal backup and inspect [the relevant log](../TROUBLESHOOTING.md). A retry alone cannot restore deleted files.
3. For damaged engine files, choose **Restore from ZIP** and a known working [full project](migration.md). Check the replacement summary before confirming. A fresh archive of the broken state can preserve data but may contain the same damage.
4. If the server starts and only your data is missing, restore the appropriate data backup inside Marinara. Check a recent chat, a character, a lorebook and a provider connection before deleting any copies.

If you inspect a decrypted recovery archive manually, see `recovery.txt` for omissions and `files/data` for user data. Keep the original export intact.
