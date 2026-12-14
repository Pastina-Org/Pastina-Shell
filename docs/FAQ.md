# Frequently asked questions

[All guides](README.md) · [Troubleshooting](TROUBLESHOOTING.md)

### Do I need Termux running?

No. Pastina runs its own server. It does not automatically read your old Termux installation. Use [migration](data/migration.md) to move it.

### Can I use Pastina offline?

The server runs on your phone. Remote chat, speech providers, model downloads and release checks need network access. For a local setup, choose a supported [local language model](models/local.md), [Whisper](audio/dictation.md) and [Pocket TTS](audio/voices.md). Confirm each feature separately.

### Does a backup include my API keys?

A normal Marinara restore can omit credentials. A full project archive can contain keys and private content. Keep both the archive and its password private. See [backup types](data/backups.md).

### Will Block affect every chat with this character?

No. It disables autonomous messages for the conversation that generated the notification. Use [Mute](notifications/chat.md#reply-mute-or-block) to keep receiving messages quietly.

### Does continuing calls keep my microphone on all day?

The option lets an existing call continue when you switch apps. Hang up from the notification to end it. See [call controls](calls/README.md#switch-apps-during-a-call).

### Does opening the console grant Mari access?

No. [Mari’s Bash access](development/tools.md#let-professor-mari-run-a-command) has a separate switch. A server restart turns it off.

### Can I keep using my current engine but update the APK?

Yes. The startup skip preference controls engine checks. Pastina has [separate APK update controls](UPGRADING.md). Back up your edits before changing either version.

### Why does Mari describe a different dock position?

The bundled guide uses the saved settings when Pastina publishes it. Apply your changes and ask Mari to read the installed guide again. A model may answer from older conversation context. The public handbook describes the defaults.
