package com.example.sixseven;

import com.mojang.brigadier.arguments.FloatArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class SixtySevenMod implements ModInitializer {

    private static final float EXPLOSION_POWER = 3.0F;
    private static final int MAX_MULTIPLIER = 10;
    private static final Pattern NUMBER_TOKEN = Pattern.compile("\\b\\d+\\b");
    private static final Random RANDOM = new Random();

    private static final String[] DEATH_MESSAGES = {
            "%s said the forbidden number and paid the price.",
            "%s just got 67'd.",
            "%s really said 67 out loud.",
            "%s exploded into exactly 67 pieces.",
            "%s should not have said that."
    };

    @Override
    public void onInitialize() {
        SixtySevenSounds.initialize();
        registerCommand();

        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            if (sender == null) {
                return;
            }
            if (SixtySevenPermissions.isBlocked(sender.getUuid())) {
                return;
            }

            String content = message.getContent().getString();
            Matcher matcher = NUMBER_TOKEN.matcher(content);
            while (matcher.find()) {
                String token = matcher.group();
                if (token.matches("(?:67)+")) {
                    int multiplier = Math.min(token.length() / 2, MAX_MULTIPLIER);

                    MinecraftServer server = sender.getServer();
                    if (server != null) {
                        server.execute(() -> explode(sender, multiplier));
                    } else {
                        explode(sender, multiplier);
                    }
                    return;
                }
            }
        });
    }

    private void registerCommand() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("sixseven")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("remove")
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .executes(context -> {
                                            ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "player");
                                            SixtySevenPermissions.block(target.getUuid());
                                            context.getSource().sendFeedback(
                                                    () -> Text.literal(target.getName().getString() + " can no longer trigger 67."),
                                                    true
                                            );
                                            return 1;
                                        })))
                        .then(CommandManager.literal("add")
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .executes(context -> {
                                            ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "player");
                                            SixtySevenPermissions.unblock(target.getUuid());
                                            context.getSource().sendFeedback(
                                                    () -> Text.literal(target.getName().getString() + " can trigger 67 again."),
                                                    true
                                            );
                                            return 1;
                                        })))
                        .then(CommandManager.literal("list")
                                .executes(context -> {
                                    Set<UUID> blockedIds = SixtySevenPermissions.getBlocked();
                                    if (blockedIds.isEmpty()) {
                                        context.getSource().sendFeedback(
                                                () -> Text.literal("No players are currently blocked from 67."), false);
                                    } else {
                                        MinecraftServer server = context.getSource().getServer();
                                        String names = blockedIds.stream()
                                                .map(id -> {
                                                    ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                                                    return p != null ? p.getName().getString() : id.toString();
                                                })
                                                .collect(Collectors.joining(", "));
                                        context.getSource().sendFeedback(
                                                () -> Text.literal("Blocked from 67: " + names), false);
                                    }
                                    return 1;
                                }))
                        .then(CommandManager.literal("volume")
                                .then(CommandManager.argument("value", FloatArgumentType.floatArg(0.0F, 10.0F))
                                        .executes(context -> {
                                            float value = FloatArgumentType.getFloat(context, "value");
                                            SixtySevenConfig.setVolume(value);
                                            context.getSource().sendFeedback(
                                                    () -> Text.literal("67 sound volume set to " + value + "."),
                                                    true
                                            );
                                            return 1;
                                        })))
                )
        );
    }

    private void explode(ServerPlayerEntity player, int multiplier) {
        ServerWorld world = player.getServerWorld();
        Vec3d pos = player.getPos();
        MinecraftServer server = player.getServer();

        if (server == null) {
            for (int i = 0; i < multiplier; i++) {
                double offsetX = (RANDOM.nextDouble() - 0.5) * 2.0;
                double offsetZ = (RANDOM.nextDouble() - 0.5) * 2.0;
                world.createExplosion(
                        null,
                        pos.x + offsetX, pos.y, pos.z + offsetZ,
                        EXPLOSION_POWER,
                        false,
                        World.ExplosionSourceType.MOB
                );
            }
            player.playSoundToPlayer(SixtySevenSounds.SIXTY_SEVEN, SoundCategory.PLAYERS, SixtySevenConfig.getVolume(), 1.0F);
            player.kill();
            return;
        }

        GameRules.BooleanRule showDeathMessages = server.getGameRules().get(GameRules.SHOW_DEATH_MESSAGES);
        boolean wasShowing = showDeathMessages.get();
        showDeathMessages.set(false, server);

        for (int i = 0; i < multiplier; i++) {
            double offsetX = (RANDOM.nextDouble() - 0.5) * 2.0;
            double offsetZ = (RANDOM.nextDouble() - 0.5) * 2.0;

            world.createExplosion(
                    null,
                    pos.x + offsetX, pos.y, pos.z + offsetZ,
                    EXPLOSION_POWER,
                    false,
                    World.ExplosionSourceType.MOB
            );
        }

        for (ServerPlayerEntity viewer : server.getPlayerManager().getPlayerList()) {
            viewer.playSoundToPlayer(SixtySevenSounds.SIXTY_SEVEN, SoundCategory.PLAYERS, SixtySevenConfig.getVolume(), 1.0F);
        }

        player.kill();

        showDeathMessages.set(wasShowing, server);

        if (wasShowing) {
            String template = DEATH_MESSAGES[RANDOM.nextInt(DEATH_MESSAGES.length)];
            String base = String.format(template, player.getName().getString());
            String suffix = multiplier > 1 ? " (x" + multiplier + ")" : "";
            Text deathText = Text.literal(base + suffix).formatted(Formatting.RED);
            server.getPlayerManager().broadcast(deathText, viewer -> deathText, false);
        }
    }
}
