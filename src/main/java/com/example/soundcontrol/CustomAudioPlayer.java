package com.example.soundcontrol;

import javazoom.spi.mpeg.sampled.file.MpegAudioFileReader;
import javazoom.spi.vorbis.sampled.file.VorbisAudioFileReader;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.Line;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/** Plays both user files and bundled Minecraft music outside Minecraft's Master channel. */
public final class CustomAudioPlayer {
    private static final ExecutorService LOADER = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "SoundControl-custom-audio");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicLong REQUEST = new AtomicLong();
    private static volatile SourceDataLine line;
    private static volatile boolean loading;
    private static volatile boolean playing;
    private static volatile boolean failed;
    private static volatile float volume = 1.0F;

    private CustomAudioPlayer() {}

    public static synchronized void play(final File file) {
        if (file == null || !file.isFile()) {
            failed = true;
            loading = false;
            playing = false;
            SoundControlMod.LOGGER.warn("Audio file does not exist: {}", file);
            return;
        }
        final long request = beginRequest();
        LOADER.submit(() -> {
            try {
                AudioInputStream source = openStream(new BufferedInputStream(new java.io.FileInputStream(file)), file.getName());
                streamToDevice(source, request, file.toString());
            } catch (Exception e) {
                markFailed(request, file.toString(), e);
            }
        });
    }

    /** Plays a Minecraft resource stream without routing it through SoundHandler/Master volume. */
    public static synchronized void play(final InputStream input, final String description) {
        if (input == null) {
            failed = true;
            loading = false;
            playing = false;
            SoundControlMod.LOGGER.warn("Audio resource stream is null: {}", description);
            return;
        }
        final long request = beginRequest();
        LOADER.submit(() -> {
            try {
                AudioInputStream source = openStream(new BufferedInputStream(input), description);
                streamToDevice(source, request, description);
            } catch (Exception e) {
                markFailed(request, description, e);
            }
        });
    }

    private static long beginRequest() {
        long request = REQUEST.incrementAndGet();
        closeLine();
        failed = false;
        playing = false;
        loading = true;
        return request;
    }

    /** Select codecs explicitly: Java Sound's global SPI discovery is unreliable in Forge's classloader. */
    private static AudioInputStream openStream(InputStream input, String description) throws Exception {
        String lower = description == null ? "" : description.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".ogg")) {
            return new VorbisAudioFileReader().getAudioInputStream(input);
        }
        if (lower.endsWith(".mp3")) {
            return new MpegAudioFileReader().getAudioInputStream(input);
        }
        return AudioSystem.getAudioInputStream(input);
    }

    private static void streamToDevice(AudioInputStream source, long request, String description) {
        SourceDataLine openedLine = null;
        try (AudioInputStream original = source) {
            AudioFormat base = original.getFormat();
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                    base.getSampleRate(), 16, base.getChannels(), base.getChannels() * 2,
                    base.getSampleRate(), false);
            AudioInputStream decoded = original;
            boolean alreadyPcm16 = AudioFormat.Encoding.PCM_SIGNED.equals(base.getEncoding())
                    && base.getSampleSizeInBits() == 16 && base.getChannels() > 0
                    && base.getFrameSize() == base.getChannels() * 2;
            if (!alreadyPcm16) {
                decoded = AudioSystem.getAudioInputStream(pcm, original);
            }
            try (AudioInputStream audio = decoded == original ? null : decoded) {
                AudioInputStream playback = decoded;
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, playback.getFormat());
                Line candidate = AudioSystem.getLine(info);
                openedLine = (SourceDataLine) candidate;
                openedLine.open(playback.getFormat(), 65536);
                synchronized (CustomAudioPlayer.class) {
                    if (request != REQUEST.get()) {
                        openedLine.close();
                        return;
                    }
                    line = openedLine;
                    applyVolume();
                    openedLine.start();
                    loading = false;
                    playing = true;
                }
                byte[] buffer = new byte[16384];
                int count;
                while (request == REQUEST.get() && (count = playback.read(buffer, 0, buffer.length)) != -1) {
                    int offset = 0;
                    while (offset < count && request == REQUEST.get()) {
                        offset += openedLine.write(buffer, offset, count - offset);
                    }
                }
                if (request == REQUEST.get()) {
                    openedLine.drain();
                    playing = false;
                    line = null;
                }
                openedLine.stop();
                openedLine.close();
            }
        } catch (Exception e) {
            if (openedLine != null) {
                try { openedLine.stop(); } catch (Throwable ignored) {}
                try { openedLine.close(); } catch (Throwable ignored) {}
            }
            markFailed(request, description, e);
        } finally {
            if (request == REQUEST.get()) {
                loading = false;
                playing = false;
                if (line == openedLine) line = null;
            }
        }
    }

    private static void markFailed(long request, String description, Exception e) {
        if (request == REQUEST.get()) {
            failed = true;
            loading = false;
            playing = false;
        }
        SoundControlMod.LOGGER.warn("Could not play audio: {}", description, e);
    }

    public static synchronized void stop() {
        REQUEST.incrementAndGet();
        loading = false;
        playing = false;
        failed = false;
        closeLine();
    }

    private static void closeLine() {
        SourceDataLine old = line;
        line = null;
        if (old != null) {
            try { old.stop(); } catch (Throwable ignored) {}
            try { old.flush(); } catch (Throwable ignored) {}
            try { old.close(); } catch (Throwable ignored) {}
        }
    }

    public static boolean isLoading() { return loading; }
    public static boolean hasFailed() { return failed; }
    public static boolean isPlaying() { return playing && line != null && line.isOpen(); }

    public static synchronized void setVolume(float value) {
        volume = Math.max(0.0F, Math.min(1.0F, value));
        applyVolume();
    }

    private static void applyVolume() {
        SourceDataLine current = line;
        if (current == null || !current.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
        FloatControl gain = (FloatControl) current.getControl(FloatControl.Type.MASTER_GAIN);
        float db = volume <= 0.0001F ? gain.getMinimum() : (float) (20.0 * Math.log10(volume));
        gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
    }
}
