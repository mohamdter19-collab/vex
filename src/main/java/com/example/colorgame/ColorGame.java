package com.example.colorgame;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ColorGame implements ModInitializer {
    // مدة الجولة بالثواني
    private static final int ROUND_SECONDS = 60;
    // الألوان المستخدمة (احذف الصعبة إذا بدك)
    private static final String[] COLORS = {"green", "brown", "gray", "yellow", "white", "red", "black"};

    private final Random random = new Random();
    private boolean running = false;
    private String target = null;
    private int ticks = 0;

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) ->
            dispatcher.register(Commands.literal("colorgame")
                .then(Commands.literal("start").executes(ctx -> {
                    running = true;
                    newRound(ctx.getSource().getServer());
                    return 1;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    running = false;
                    run(ctx.getSource().getServer(), "title @a actionbar {text:\"Color game stopped\"}");
                    return 1;
                }))));

        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> running = false);
    }

    private void tick(MinecraftServer server) {
        if (!running) return;
        ticks--;
        if (ticks <= 0) {
            check(server);
            newRound(server);
        } else if (ticks % 20 == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                String under = colorUnder(player);
                String mark = under.equals(target) ? "OK" : "NO";
                run(server, "title " + player.getScoreboardName() + " actionbar {text:\""
                    + target.toUpperCase() + " | " + (ticks / 20) + "s | you: " + under + " " + mark + "\"}");
            }
        }
    }

    private void newRound(MinecraftServer server) {
        String next;
        do {
            next = COLORS[random.nextInt(COLORS.length)];
        } while (next.equals(target));
        target = next;
        ticks = ROUND_SECONDS * 20;

        String chat = switch (target) {
            case "brown" -> "gold";
            case "black" -> "dark_gray";
            default -> target;
        };
        run(server, "title @a title {text:\"" + target.toUpperCase() + "\",color:\"" + chat + "\",bold:true}");
    }

    private void check(MinecraftServer server) {
        List<String> losers = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
            if (!colorUnder(player).equals(target)) losers.add(player.getScoreboardName());
        }
        for (String name : losers) {
            run(server, "execute as " + name + " at @s run tp @s ~ -200 ~");
        }
    }

    // يحدد لون البلوك تحت اللاعب من لونه على الخريطة
    private String colorUnder(ServerPlayer player) {
        var level = player.level();
        BlockPos pos = player.getOnPos();
        var state = level.getBlockState(pos);
        if (state.isAir()) return "none";

        int rgb = state.getMapColor(level, pos).col;
        if (rgb == 0) return "none";
        float[] hsv = Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
        float hue = hsv[0] * 360, sat = hsv[1], val = hsv[2];

        if (val < 0.2f) return "black";
        if (sat < 0.15f) return val > 0.75f ? "white" : "gray";
        if (hue < 15 || hue >= 345) return "red";
        if (hue < 45) return val < 0.7f ? "brown" : "orange";
        if (hue < 70) return val < 0.6f ? "brown" : "yellow";
        if (hue < 170) return "green";
        if (hue < 260) return "blue";
        return "purple";
    }

    private void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(
            server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
