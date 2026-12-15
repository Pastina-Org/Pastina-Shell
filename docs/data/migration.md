# Move an installation to Pastina

[All guides](../README.md) · [Backup comparison](backups.md)

Most migrations use **Start with a fresh Marinara Engine** and the backup importer inside Marinara. This also applies to an encrypted pre-Bash backup. Choose a full project ZIP to preserve supported source edits or when a large regular restore times out.

## Start the full ZIP importer

On first launch select **Import a full Marinara ZIP → Continue with ZIP**. If startup failed, use **Restore from ZIP**. Import only projects you trust because their code runs inside Pastina. Export any existing data first.

### Pastina Native Backup

Choose this for a full project exported by Pastina. Select the encrypted ZIP and supply the matching password or password file. The menu label refers to Pastina’s full export. A ZIP from Marinara’s own Backup and Export page belongs in Marinara.

### Termux ZIP

Stop Marinara first. On the **Termux ZIP** page you can download the helper script or copy commands individually. These commands expect the project at `~/Marinara-Engine`. Keep the same Termux session open throughout. Move any older `marinara-repo.zip` out of the destination first.

Grant Termux access to shared storage and accept Android’s prompt.

```bash
termux-setup-storage
```

If you saved the script in Downloads, run it now and skip the remaining manual commands.

```bash
bash "$HOME/storage/downloads/pastina-export.txt"
```

For manual export, install ZIP support.

```bash
pkg install -y zip
```

Create the archive in the Termux home directory. This excludes installed dependencies, Git history and compiled output. If the command fails, stop and check the project path and available space.

```bash
cd "$HOME" && test -f Marinara-Engine/packages/server/src/index.ts && zip -r -y -q -MM "$HOME/marinara-repo-$$.zip" Marinara-Engine -x '*/node_modules/*' '*/.pnpm/*' '*/.git/*' '*/dist/*'
```

Create the destination and copy the finished archive.

```bash
mkdir -p "$HOME/storage/downloads/marinara-repo"
cp "$HOME/marinara-repo-$$.zip" "$HOME/storage/downloads/marinara-repo/marinara-repo.zip"
```

Return to Pastina’s Termux ZIP page and select **Downloads → marinara-repo → marinara-repo.zip**. The archive is unencrypted. After checking your migration and securing a backup, remove temporary copies from shared storage and Termux.

### PC ZIP

Stop the server on the computer. In the file manager, compress the entire Marinara project folder. Confirm it includes the active data folder. If data lives elsewhere, preserve it separately before proceeding. Transfer the ZIP by USB or use a private account with a storage provider you trust. On the phone choose **PC ZIP** and select the file.

## Read the import summary

Pastina compares the project with the engine bundled in the APK. A matching version can restore client, server and shared source and rebuild with Android dependencies. An older project may offer data only. A newer project may require a newer Pastina APK. Mixed versions or several possible data directories can prevent import.

Keep copies of custom dependencies, generated files and edits outside supported source folders. If the summary offers only data and you need source, cancel before replacing anything.

The first start after import skips one engine update. Before the next start, save your edits separately or [pause engine updates](../UPGRADING.md). Check chats, connections and custom changes before retiring the original installation.

## If imported source fails to start

Pastina checks the server schema exports before switching installations. If a referenced source file is missing, or the imported build fails to start, select **Retry with another ZIP** to choose a corrected archive. With recognized data in a matching version, **Build from clean source** rebuilds bundled Marinara and restores the archived data. Custom source files remain in the original ZIP. Keep it if you need to recover those changes.

Termux can run the downloaded text file directly. If Android added another extension or a number, use the exact saved filename in the Bash command.
