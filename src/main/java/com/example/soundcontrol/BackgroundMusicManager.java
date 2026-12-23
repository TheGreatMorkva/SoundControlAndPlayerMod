package com.example.soundcontrol;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

public final class BackgroundMusicManager {
    public static final BackgroundMusicManager INSTANCE = new BackgroundMusicManager();

    public enum LoopMode {
        OFF("Off"), LOOP_ONE("Loop Single"), LOOP_ALL("Loop Playlist"), SHUFFLE("Shuffle");
        public final String label;
        LoopMode(String label) { this.label = label; }
        public LoopMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private final List<ResourceLocation> tracks = new ArrayList<ResourceLocation>();
    private final Random random = new Random();
    private ISound currentSound;
    private ResourceLocation currentTrack;
    private boolean playing;
    private LoopMode loopMode = LoopMode.LOOP_ALL;
    private float volume = 1.0F;
    private boolean suppressVanillaMusic = true;
    private int startGraceTicks;
    private boolean currentSoundObserved;
    private boolean currentIsCustom;
    private final Map<ResourceLocation, File> customFiles = new HashMap<ResourceLocation, File>();

    private BackgroundMusicManager() {}

    public void refreshTracks() {
        Set<ResourceLocation> found = new TreeSet<ResourceLocation>(
                Comparator.comparing(ResourceLocation::toString));
        for (SoundEvent event : ForgeRegistries.SOUND_EVENTS.getValuesCollection()) {
            ResourceLocation id = event.getRegistryName();
            if (id != null && isMusicOrRecord(id)) found.add(id);
        }

        // Include sounds.json entries even when a mod did not register a Forge SoundEvent.
        try {
            net.minecraft.client.audio.SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
            java.lang.reflect.Field registryField = handler.getClass().getDeclaredField("soundRegistry");
            registryField.setAccessible(true);
            Object registry = registryField.get(handler);
            java.lang.reflect.Method getKeys = registry.getClass().getMethod("getKeys");
            Object keys = getKeys.invoke(registry);
            if (keys instanceof Iterable) {
                for (Object key : (Iterable<?>) keys) {
                    if (key instanceof ResourceLocation && isMusicOrRecord((ResourceLocation) key)) {
                        found.add((ResourceLocation) key);
                    }
                }
            }
        } catch (Throwable first) {
            try {
                net.minecraft.client.audio.SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
                java.lang.reflect.Field registryField =
                        handler.getClass().getDeclaredField("field_147697_e");
                registryField.setAccessible(true);
                Object registry = registryField.get(handler);
                java.lang.reflect.Method getKeys = registry.getClass().getMethod("getKeys");
                Object keys = getKeys.invoke(registry);
                if (keys instanceof Iterable) {
                    for (Object key : (Iterable<?>) keys) {
                        if (key instanceof ResourceLocation && isMusicOrRecord((ResourceLocation) key)) {
                            found.add((ResourceLocation) key);
                        }
                    }
                }
            } catch (Throwable second) {
                SoundControlMod.LOGGER.debug("Could not inspect SoundHandler sound registry", second);
            }
        }
        customFiles.clear();
        File customDir = getCustomMusicDirectory();
        File[] files = customDir.listFiles();
        if (files != null) {
            java.util.Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
            int customIndex = 0;
            for (File file : files) {
                if (file.isFile() && isSupportedCustomFile(file)) {
                    String stableId = Integer.toHexString(file.getName().toLowerCase(Locale.ROOT).hashCode());
                    ResourceLocation customId = new ResourceLocation("soundcontrolplayer", "custom_" + stableId);
                    customIndex++;
                    customFiles.put(customId, file);
                    found.add(customId);
                }
            }
        }
        tracks.clear();
        tracks.addAll(found);
    }

    public File getCustomMusicDirectory() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "config/SoundControlAndPlayer/music");
        if (!dir.exists() && !dir.mkdirs()) SoundControlMod.LOGGER.warn("Could not create custom music directory: {}", dir);
        return dir;
    }

    private boolean isSupportedCustomFile(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return name.endsWith(".ogg") || name.endsWith(".mp3") || name.endsWith(".wav");
    }

    public File getCustomFile(ResourceLocation id) { return customFiles.get(id); }

    private boolean isMusicOrRecord(ResourceLocation id) {
        String path = id.getResourcePath().toLowerCase(Locale.ROOT);
        return path.startsWith("music.") || path.startsWith("music/")
                || path.contains(".music.") || path.contains("/music/")
                || path.startsWith("record.") || path.startsWith("records.")
                || path.startsWith("records/") || path.contains("record")
                || path.contains("disc") || path.contains("soundtrack")
                || path.contains("bgm");
    }

    public List<ResourceLocation> getTracks() {
        if (tracks.isEmpty()) refreshTracks();
        return Collections.unmodifiableList(tracks);
    }

    public void play(ResourceLocation id) {
        if (id == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.client.audio.SoundHandler handler = mc.getSoundHandler();
        if (handler == null) return;

        // Repeated clicks on the already-playing row must not create another sound source.
        if (playing && id.equals(currentTrack)) {
            if (currentIsCustom ? (CustomAudioPlayer.isPlaying() || CustomAudioPlayer.isLoading())
                    : currentSound != null && handler.isSoundPlaying(currentSound)) return;
        }

        stop();
        File customFile = customFiles.get(id);
        if (customFile != null) {
            currentTrack = id;
            currentIsCustom = true;
            currentSound = null;
            playing = true;
            currentSoundObserved = true;
            CustomAudioPlayer.setVolume(volume);
            CustomAudioPlayer.play(customFile);
            return;
        }
        currentIsCustom = false;
        SoundEvent event = ForgeRegistries.SOUND_EVENTS.getValue(id);
        ResourceLocation soundName = event == null ? id : event.getSoundName();
        SoundCategory category = id.getResourcePath().toLowerCase(Locale.ROOT).startsWith("music.")
                || id.getResourcePath().toLowerCase(Locale.ROOT).startsWith("music/")
                ? SoundCategory.MUSIC : SoundCategory.RECORDS;

        currentTrack = id;
        currentSound = new PositionedSoundRecord(soundName, category,
                volume, 1.0F, false, 0, ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F);
        currentSoundObserved = false;
        handler.playSound(currentSound);
        playing = true;
        startGraceTicks = 20;
    }

    public void stop() {
        CustomAudioPlayer.stop();
        currentIsCustom = false;
        Minecraft mc = Minecraft.getMinecraft();
        if (currentSound != null && mc.getSoundHandler() != null) {
            mc.getSoundHandler().stopSound(currentSound);
        }
        currentSound = null;
        currentSoundObserved = false;
        startGraceTicks = 0;
        playing = false;
    }

    public void playNext() {
        List<ResourceLocation> list = getTracks();
        if (list.isEmpty()) return;
        if (loopMode == LoopMode.SHUFFLE && list.size() > 1) {
            ResourceLocation next = list.get(random.nextInt(list.size()));
            if (next.equals(currentTrack)) next = list.get((list.indexOf(next) + 1) % list.size());
            play(next);
            return;
        }
        int index = currentTrack == null ? -1 : list.indexOf(currentTrack);
        if (index + 1 >= list.size() && loopMode == LoopMode.OFF) {
            stop();
        } else {
            play(list.get((index + 1) % list.size()));
        }
    }

    public void playPrevious() {
        List<ResourceLocation> list = getTracks();
        if (list.isEmpty()) return;
        int index = currentTrack == null ? 0 : list.indexOf(currentTrack);
        play(list.get((index <= 0 ? list.size() : index) - 1));
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !playing) return;

        // Minecraft 1.12 pauses SoundHandler sources when the vanilla pause screen
        // is opened. Keep the selected music source alive while a pausing GUI is up.
        // This is deliberately limited to periods when our own player is active.
        Minecraft client = Minecraft.getMinecraft();
        if (!currentIsCustom && currentSound != null && client.currentScreen != null
                && client.currentScreen.doesGuiPauseGame()) {
            try {
                client.getSoundHandler().resumeSounds();
            } catch (Throwable ignored) {
                // Some Forge mappings expose pause/resume differently; playback
                // monitoring below will still detect a genuinely stopped source.
            }
        }

        if (currentIsCustom) {
            if (CustomAudioPlayer.isLoading() || CustomAudioPlayer.isPlaying()) return;
            if (CustomAudioPlayer.hasFailed()) {
                SoundControlMod.LOGGER.warn("Custom music playback failed; stopping instead of skipping: {}", currentTrack);
                stop();
                return;
            }
            onCurrentTrackFinished();
            return;
        }
        if (currentSound == null) return;
        if (startGraceTicks > 0) {
            startGraceTicks--;
            return;
        }
        boolean soundIsPlaying = Minecraft.getMinecraft().getSoundHandler().isSoundPlaying(currentSound);
        if (soundIsPlaying) {
            currentSoundObserved = true;
            return;
        }

        // A missing/invalid sounds.json entry must not be mistaken for a finished song;
        // otherwise the playlist races through failed entries and can start several tracks.
        if (!currentSoundObserved) {
            SoundControlMod.LOGGER.warn("Music track did not start: {}", currentTrack);
            currentSound = null;
            playing = false;
            return;
        }
        onCurrentTrackFinished();
    }

    private void onCurrentTrackFinished() {
        if (loopMode == LoopMode.OFF) {
            currentSound = null;
            currentIsCustom = false;
            playing = false;
        } else if (loopMode == LoopMode.LOOP_ONE) {
            play(currentTrack);
        } else {
            playNext();
        }
    }

    @SubscribeEvent
    public void onPlaySound(PlaySoundEvent event) {
        if (playing && suppressVanillaMusic && event.getSound() != null
                && event.getSound() != currentSound
                && event.getSound().getCategory() == SoundCategory.MUSIC) {
            event.setResultSound(null);
        }
    }

    public boolean isPlaying() { return playing; }
    public ResourceLocation getCurrentTrack() { return currentTrack; }
    public LoopMode getLoopMode() { return loopMode; }
    public void cycleLoopMode() { loopMode = loopMode.next(); }
    public float getVolume() { return volume; }
    public void setVolume(float value) {
        // Apply to the next start. Restarting on every slider movement caused rapid
        // stop/start requests and could leave overlapping sources in SoundSystem.
        volume = Math.max(0.0F, Math.min(1.0F, value));
        if (currentIsCustom) CustomAudioPlayer.setVolume(volume);
    }
    public boolean isSuppressVanillaMusic() { return suppressVanillaMusic; }
    public void toggleSuppressVanillaMusic() { suppressVanillaMusic = !suppressVanillaMusic; }
}
