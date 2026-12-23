# SoundControlAndPlayer

Client-side Minecraft Forge 1.12.2 mod (Forge `14.23.5.2847`, Java 8).

## Build on GitHub

1. Create a GitHub repository and upload the contents of this folder to its root.
2. Open **Actions** and enable workflows if GitHub asks.
3. Push a commit, or choose **Build Minecraft Forge 1.12.2 mod → Run workflow**.
4. Download `SoundControlAndPlayer-1.12.2` from the completed workflow's **Artifacts** section.

The workflow uses Temurin Java 8 and Gradle 4.9, then runs `gradle clean build`.

## Local build

With Java 8 installed, run:

```bash
gradle clean build
```

The output JAR is written to `build/libs/`.

## Controls

- `F8` or `/reloadsound`: ask Minecraft's SoundHandler to recreate the sound backend and reload sound registrations.
- `M` or `/musicplayer`: open the music browser.
- Select a track and press **Play**. Use **Stop**, **Next**, loop mode, vanilla music suppression, and the volume bar.

## Compatibility notes

The sound backend is private in this Minecraft version, so the reload operation uses reflection and Minecraft's resource-reload hook. OpenAL/device recovery depends on the LWJGL/Paulscode backend and the operating system; a backend that cannot initialize will be reported in the log.

The track browser discovers registered `SoundEvent` entries whose registry paths indicate music, records, discs, soundtrack, or BGM. Sound events with unrelated registry paths cannot be reliably identified as music from the registry alone.

## Custom music files

The player creates this folder on first launch:

`config/SoundControlAndPlayer/music/`

Put `.ogg`, `.mp3`, or `.wav` files in that folder, then press **Refresh** in the player. Custom files are listed together with registered Minecraft/mod music. MP3 and OGG decoding codecs are bundled in the mod; WAV uses Java Sound. Custom tracks continue playing after the GUI closes and when changing dimensions.

## Playlist navigation

- Mouse wheel: scroll the track list.
- Page Up / Page Down: move by one visible page.
- Home / End: jump to the beginning/end.
- Drag the scrollbar at the right edge of the list.
- Press **M** to open the player from inventories and most other screens; chat keeps its normal text input.

Rapid track changes cancel pending custom-file loads, so a late decode cannot unexpectedly start an older selection over the new one.
