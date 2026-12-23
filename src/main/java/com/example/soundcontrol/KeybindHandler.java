package com.example.soundcontrol;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

public class KeybindHandler {
    private static KeyBinding keyReloadSound;
    private static KeyBinding keyOpenPlayer;

    public static void register() {
        keyReloadSound = new KeyBinding("key.soundcontrolplayer.reload",
                Keyboard.KEY_F8, "key.categories.soundcontrolplayer");
        keyOpenPlayer = new KeyBinding("key.soundcontrolplayer.music_gui",
                Keyboard.KEY_M, "key.categories.soundcontrolplayer");
        ClientRegistry.registerKeyBinding(keyReloadSound);
        ClientRegistry.registerKeyBinding(keyOpenPlayer);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null) return;
        if (keyReloadSound.isPressed()) SoundReloader.reloadSoundSystem(true);
        if (keyOpenPlayer.isPressed()) mc.displayGuiScreen(new MusicPlayerGui());
    }
}
