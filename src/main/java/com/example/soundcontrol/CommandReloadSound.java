package com.example.soundcontrol;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

public class CommandReloadSound extends CommandBase {
    @Override public String getName() { return "reloadsound"; }
    @Override public String getUsage(ICommandSender sender) { return "/reloadsound"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        SoundReloader.reloadSoundSystem(true);
    }
}
