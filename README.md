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
