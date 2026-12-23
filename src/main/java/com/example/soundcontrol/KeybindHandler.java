package com.example.soundcontrol;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

public class KeybindHandler {
    private static KeyBinding keyReloadSound;
    private static KeyBinding keyOpenPlayer;
    private static boolean openKeyWasDown;

    public static void register() {
        keyReloadSound = new KeyBinding(translate("key.soundcontrolplayer.reload", "Reload Sound Engine"),
                Keyboard.KEY_F8, translate("key.categories.soundcontrolplayer", "Sound Control & Player"));
        keyOpenPlayer = new KeyBinding(translate("key.soundcontrolplayer.music_gui", "Open Music Player"),
                Keyboard.KEY_M, translate("key.categories.soundcontrolplayer", "Sound Control & Player"));
        ClientRegistry.registerKeyBinding(keyReloadSound);
        ClientRegistry.registerKeyBinding(keyOpenPlayer);
    }

    private static String translate(String key, String fallback) {
        return I18n.hasKey(key) ? I18n.format(key) : fallback;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null && mc.currentScreen == null) return;

        if (keyReloadSound.isPressed() && mc.currentScreen == null) {
            SoundReloader.reloadSoundSystem(true);
        }

        // isPressed() depends on Minecraft's key-press queue, which some title-screen
        // and child-menu screens consume before the client tick. Poll the registered
        // binding's physical state and detect a fresh press instead. This keeps user
        // key rebinding working and also works with no player/world loaded.
        boolean openKeyDown = keyOpenPlayer.isKeyDown();
        boolean openPressed = openKeyDown && !openKeyWasDown;
        openKeyWasDown = openKeyDown;
        if (openPressed && !(mc.currentScreen instanceof GuiChat)
                && !(mc.currentScreen instanceof MusicPlayerGui)) {
            mc.displayGuiScreen(new MusicPlayerGui());
        }
    }
}
