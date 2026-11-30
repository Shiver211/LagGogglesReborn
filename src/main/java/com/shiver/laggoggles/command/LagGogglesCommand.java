package com.shiver.laggoggles.command;

import com.shiver.laggoggles.LagGoggles;
import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.profiler.ProfileResult;
import com.shiver.laggoggles.server.ServerProfiling;
import com.shiver.laggoggles.util.Perms;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class LagGogglesCommand extends CommandBase {
    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        // help 对所有人开放；start / dump 单独用与网络请求相同的权限检查。
        return true;
    }

    @Override
    public String getName() {
        return "laggoggles";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/" + getName() + " help";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 2 && args[0].equalsIgnoreCase("start")) {
            ServerProfiling.start(server, sender, parseInt(args[1]), false);
        } else if (args.length == 1 && args[0].equalsIgnoreCase("dump")) {
            dump(sender);
        } else {
            help(sender);
        }
    }

    private void help(ICommandSender sender) {
        say(sender, TextFormatting.GRAY + "Running LagGoggles version: " + TextFormatting.GREEN + LagGoggles.VERSION);
        String url = "https://minecraft.curseforge.com/projects/laggoggles";
        TextComponentString link = new TextComponentString(TextFormatting.BLUE + url);
        link.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url));
        sender.sendMessage(link);
        say(sender, "");
        say(sender, "Available arguments:");
        say(sender, getUsage(sender));
        say(sender, "/" + getName() + " start <seconds>");
        say(sender, "/" + getName() + " dump");
    }

    private static void dump(ICommandSender sender) throws CommandException {
        ProfileResult result = ServerProfiling.requestResult(sender);
        EntityPlayerMP player = Perms.getPlayer(sender);
        if (player != null) {
            result = Perms.getResultFor(player, result);
        }

        say(sender, "Total ticks: " + result.getTickCount());
        say(sender, "Total time: " + result.getTotalTime() / 1_000_000_000L + " seconds");
        say(sender, "TPS: " + Math.round(result.getTPS() * 100D) / 100D);

        List<ObjectData> sorted = new ArrayList<>(result.getData());
        sorted.sort(Comparator.comparingLong(
                (ObjectData data) -> data.<Long>getValue(ObjectData.Entry.NANOS)).reversed());
        long ticks = Math.max(1, result.getTickCount());
        section(sender, sorted, ticks, "ENTITIES", ObjectData.Type.ENTITY);
        section(sender, sorted, ticks, "TILE ENTITIES", ObjectData.Type.TILE_ENTITY);
        section(sender, sorted, ticks, "BLOCKS", ObjectData.Type.BLOCK);
        section(sender, sorted, ticks, "EVENTS", ObjectData.Type.EVENT_BUS_LISTENER);
        title(sender, "END");
        say(sender, "Results printed, copy your log.");
    }

    private static void section(ICommandSender sender, List<ObjectData> sorted, long ticks,
                                String title, ObjectData.Type type) {
        title(sender, title);
        boolean found = false;
        for (ObjectData data : sorted) {
            if (data.type == type) {
                say(sender, data.<Long>getValue(ObjectData.Entry.NANOS) / ticks / 1000 + " micro-s/t: " + data);
                found = true;
            }
        }
        if (!found) {
            say(sender, "None");
        }
    }

    private static void title(ICommandSender sender, String title) {
        say(sender, TextFormatting.GREEN + "---[ " + title + " ]---");
    }

    private static void say(ICommandSender sender, String message) {
        sender.sendMessage(new TextComponentString(message));
    }
}
