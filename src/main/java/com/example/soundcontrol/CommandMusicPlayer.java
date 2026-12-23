package com.example.soundcontrol;

import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

public class CommandMusicPlayer extends CommandBase {
    @Override public String getName() { return "musicplayer"; }
    @Override public String getUsage(ICommandSender sender) { return "/musicplayer"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override public void run() {
                Minecraft.getMinecraft().displayGuiScreen(new MusicPlayerGui());
            }
        });
    }
}
