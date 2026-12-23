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
        tracks.clear();
        tracks.addAll(found);
    }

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
        SoundEvent event = ForgeRegistries.SOUND_EVENTS.getValue(id);
        if (event == null) {
            event = new SoundEvent(id);
        }
        stop();
        currentTrack = id;
        currentSound = new PositionedSoundRecord(event.getSoundName(), SoundCategory.RECORDS,
                volume, 1.0F, false, 0, ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F);
        Minecraft.getMinecraft().getSoundHandler().playSound(currentSound);
        playing = true;
        startGraceTicks = 10;
    }

    public void stop() {
        Minecraft mc = Minecraft.getMinecraft();
        if (currentSound != null && mc.getSoundHandler() != null) {
            mc.getSoundHandler().stopSound(currentSound);
        }
        currentSound = null;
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
        if (event.phase != TickEvent.Phase.END || !playing || currentSound == null) return;
        if (startGraceTicks > 0) {
            startGraceTicks--;
            return;
        }
        if (!Minecraft.getMinecraft().getSoundHandler().isSoundPlaying(currentSound)) {
            if (loopMode == LoopMode.OFF) {
                playing = false;
                currentSound = null;
            } else if (loopMode == LoopMode.LOOP_ONE) {
                play(currentTrack);
            } else {
                playNext();
            }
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
        volume = Math.max(0.0F, Math.min(1.0F, value));
        if (playing && currentTrack != null) play(currentTrack);
    }
    public boolean isSuppressVanillaMusic() { return suppressVanillaMusic; }
    public void toggleSuppressVanillaMusic() { suppressVanillaMusic = !suppressVanillaMusic; }
}
