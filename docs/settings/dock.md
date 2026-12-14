# Utility dock and permissions

[All guides](../README.md) · [Chat notifications](../notifications/chat.md) · [Calls](../calls/README.md)

The narrow row of controls belongs to Pastina. It stays available when you change Marinara’s theme or layout. Start with an inward swipe just inside the bottom edge. If you see a small handle, tap it.

<p align="center">
<img src="../../screenshots/dock-bottom.jpg" width="22%" alt="Dock below the chat">
<img src="../../screenshots/dock-top.jpg" width="22%" alt="Dock above the chat">
<img src="../../screenshots/dock-left.jpg" width="22%" alt="Left dock">
<img src="../../screenshots/doc-right.jpg" width="22%" alt="Right dock">
</p>

## Make the dock easier to reach

1. Tap **Sliders**. Choose Bottom, Top, Left or Right.
2. Leave **Hide after inactivity** enabled for more chat space. Turn on **Show draggable handle** if edge swipes conflict with Android navigation. Drag the handle along the edge to clear a button underneath it.
3. Pick a swatch or enter a six-digit color such as `#243449`. Check the preview. **Default color** restores the original shade.
4. Tap **Apply**. Reveal it by swiping inward from the new edge.

The color applies to the dock and its menus. Adjust the chat theme in Marinara. Pastina also adjusts the Android navigation bar to follow the page or a visible bottom dock.

## What each control allows

| Control | When to use it |
| --- | --- |
| Angle brackets | [Developer tools](../development/tools.md), logs, backups, the console and Mari’s separate Bash switch |
| Microphone | Capture speech, record a voice, configure [Pocket TTS](../audio/voices.md) or continue an active call across apps |
| Camera | Share live camera input with a supported call provider |
| Bell | Allow Android alerts, open popup settings, adjust message details and manage muted conversations |
| Monitor | Allow a screen capture request. Android asks which content to share each time |
| Sliders | Dock appearance, Android app permissions and [update preferences](../UPGRADING.md) |

<p align="center">
<img src="../../screenshots/dock-options.jpg" width="29%" alt="Dock preferences">
<img src="../../screenshots/camera-permission.jpg" width="29%" alt="Camera consent">
<img src="../../screenshots/mic-subnav.jpg" width="29%" alt="Microphone options">
</p>

## Change a permission later

Select the relevant icon, confirm **Enable** and respond to Android if prompted. Pastina’s switch and Android’s permission both have to allow capture. If you denied a request and no prompt appears, use **Sliders → App permissions**. Android may expire a one-time grant.

Save drafts before turning off capture because the page may reload. Listening to synthesized speech needs no microphone. To attach an existing photo, use the [file picker](../data/backups.md) without granting camera access.
