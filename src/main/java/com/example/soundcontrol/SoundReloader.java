package com.example.soundcontrol;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;

public final class SoundReloader {
    private SoundReloader() {}

    public static void reloadSoundSystem(boolean chat) {
        Minecraft mc = Minecraft.getMinecraft();
        try {
            BackgroundMusicManager.INSTANCE.stop();
            SoundHandler handler = mc.getSoundHandler();
            if (handler == null) throw new IllegalStateException("SoundHandler is unavailable");

            SoundManager manager = ReflectionHelper.getPrivateValue(
                    SoundHandler.class, handler, "sndManager", "field_147694_f");
            if (manager != null) {
                manager.stopAllSounds();
                cleanupSoundSystem(manager);
            }

            // SoundHandler reloads the sound registry and asks SoundManager to recreate its backend.
            handler.onResourceManagerReload(mc.getResourceManager());
            BackgroundMusicManager.INSTANCE.refreshTracks();

            if (chat && mc.player != null) {
                mc.player.sendMessage(new TextComponentString(
                        TextFormatting.GREEN + "[SoundControl] Звуковой движок перезагружен!"));
            }
        } catch (Throwable error) {
            SoundControlMod.LOGGER.error("Unable to reload Minecraft sound system", error);
            if (chat && mc.player != null) {
                mc.player.sendMessage(new TextComponentString(
                        TextFormatting.RED + "[SoundControl] Не удалось перезагрузить звук: "
                                + error.getClass().getSimpleName()));
            }
        }
    }

    private static void cleanupSoundSystem(SoundManager manager) throws Exception {
        Field systemField = findField(SoundManager.class, "sndSystem", "field_148620_e");
        Object system = systemField.get(manager);
        if (system != null) {
            try {
                system.getClass().getMethod("cleanup").invoke(system);
            } catch (NoSuchMethodException ignored) {
                SoundControlMod.LOGGER.warn("SoundSystem cleanup method was not found");
            }
        }
        Field loadedField = findField(SoundManager.class, "loaded", "field_148617_f");
        loadedField.setBoolean(manager, false);
    }

    private static Field findField(Class<?> type, String... names) throws NoSuchFieldException {
        for (String name : names) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(type.getName());
    }
}
