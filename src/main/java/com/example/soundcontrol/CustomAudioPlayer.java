package com.example.soundcontrol;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/** Plays user files independently from Minecraft's sounds.json registry. */
public final class CustomAudioPlayer {
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SoundControl-custom-audio");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicLong REQUEST = new AtomicLong();
    private static volatile Clip clip;
    private static volatile boolean loading;
    private static volatile boolean failed;
    private static volatile float volume = 1.0F;

    private CustomAudioPlayer() {}

    public static synchronized void play(final File file) {
        final long request = REQUEST.incrementAndGet();
        closeClip();
        failed = false;
        loading = true;
        LOADER.submit(() -> {
            Clip created = null;
            try (AudioInputStream source = AudioSystem.getAudioInputStream(file)) {
                AudioFormat base = source.getFormat();
                AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                        base.getSampleRate(), 16, base.getChannels(), base.getChannels() * 2,
                        base.getSampleRate(), false);
                try (AudioInputStream decoded = AudioSystem.getAudioInputStream(pcm, source)) {
                    DataLine.Info info = new DataLine.Info(Clip.class, pcm);
                    created = (Clip) AudioSystem.getLine(info);
                    created.open(decoded);
                }
                synchronized (CustomAudioPlayer.class) {
                    if (request != REQUEST.get()) {
                        created.close();
                        return;
                    }
                    clip = created;
                    applyVolume();
                    created.start();
                }
            } catch (Exception e) {
                if (request == REQUEST.get()) failed = true;
                SoundControlMod.LOGGER.warn("Could not play custom audio file: {}", file, e);
                if (created != null) created.close();
            } finally {
                if (request == REQUEST.get()) loading = false;
            }
        });
    }

    public static synchronized void stop() {
        REQUEST.incrementAndGet();
        loading = false;
        failed = false;
        closeClip();
    }

    private static void closeClip() {
        Clip old = clip;
        clip = null;
        if (old != null) {
            old.stop();
            old.flush();
            old.close();
        }
    }

    public static boolean isLoading() { return loading; }
    public static boolean hasFailed() { return failed; }
    public static boolean isPlaying() {
        Clip current = clip;
        return current != null && current.isRunning();
    }

    public static synchronized void setVolume(float value) {
        volume = Math.max(0.0F, Math.min(1.0F, value));
        applyVolume();
    }

    private static void applyVolume() {
        Clip current = clip;
        if (current == null || !current.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
        FloatControl gain = (FloatControl) current.getControl(FloatControl.Type.MASTER_GAIN);
        float db = volume <= 0.0001F ? gain.getMinimum()
                : (float) (20.0 * Math.log10(volume));
        gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
    }
}
