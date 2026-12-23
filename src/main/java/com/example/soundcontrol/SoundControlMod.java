package com.example.soundcontrol;

import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = SoundControlMod.MODID, name = SoundControlMod.NAME, version = SoundControlMod.VERSION,
        clientSideOnly = true, acceptableRemoteVersions = "*")
public class SoundControlMod {
    public static final String MODID = "soundcontrolplayer";
    public static final String NAME = "Sound Control & Music Player";
    public static final String VERSION = "1.0.0";
    public static final Logger LOGGER = LogManager.getLogger(MODID);

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        KeybindHandler.register();
        KeybindHandler keybindHandler = new KeybindHandler();
        // ClientTickEvent is posted on the FML event bus (including title/menu screens).
        FMLCommonHandler.instance().bus().register(keybindHandler);
        FMLCommonHandler.instance().bus().register(BackgroundMusicManager.INSTANCE);
        // PlaySoundEvent is a Forge bus event; keep this registration for audio exclusivity.
        MinecraftForge.EVENT_BUS.register(BackgroundMusicManager.INSTANCE);
        ClientCommandHandler.instance.registerCommand(new CommandReloadSound());
        ClientCommandHandler.instance.registerCommand(new CommandMusicPlayer());
        BackgroundMusicManager.INSTANCE.refreshTracks();
        LOGGER.info("{} initialized", NAME);
    }
}
