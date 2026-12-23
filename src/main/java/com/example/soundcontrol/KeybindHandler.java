package com.example.soundcontrol;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

public class KeybindHandler {
    private static KeyBinding keyReloadSound;
    private static KeyBinding keyOpenPlayer;

    public static void register() {
        keyReloadSound = new KeyBinding(translate("key.soundcontrolplayer.reload", "Reload Sound Engine"),
                Keyboard.KEY_F8, translate("key.categories.soundcontrolplayer", "Sound Control & Player"));
        keyOpenPlayer = new KeyBinding(translate("key.soundcontrolplayer.music_gui", "Open Music Player"),
                Keyboard.KEY_M, translate("key.categories.soundcontrolplayer", "Sound Control & Player"));
        ClientRegistry.registerKeyBinding(keyReloadSound);
        ClientRegistry.registerKeyBinding(keyOpenPlayer);
    }

    private static String translate(String key, String fallback) {
        return I18n.hasKey(key) ? key : fallback;
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen == null && keyReloadSound.isPressed()) {
            SoundReloader.reloadSoundSystem(true);
        }
        // Allow opening from inventories/menus, but never steal M from chat or the player GUI itself.
        boolean openPressed = keyOpenPlayer.isPressed();
        if (openPressed && !(mc.currentScreen instanceof GuiChat)
                && !(mc.currentScreen instanceof MusicPlayerGui)) {
            mc.displayGuiScreen(new MusicPlayerGui());
        }
    }
}
