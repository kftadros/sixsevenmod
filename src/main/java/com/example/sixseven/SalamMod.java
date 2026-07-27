package com.example.sixseven;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public class SalamMod implements ModInitializer {

    private static final Pattern SALAM_WORD = Pattern.compile("(?i)\\bsalam\\b");

    private static final double ANTHEM_TOTAL_SECONDS = 24.02;
    private static final double FREEZE_START_SECONDS = 13.5;

    private static final int TICKS_PER_SECOND = 20;
    private static final int ANTHEM_TOTAL_TICKS = (int) Math.round(ANTHEM_TOTAL_SECONDS * TICKS_PER_SECOND);
    private static final int FREEZE_START_TICK = (int) Math.round(FREEZE_START_SECONDS * TICKS_PER_SECOND);

    private static final String BEAT_WORD = "يعيش";

    private static final double[] BEAT_SECONDS = {16.5, 19.5, 22.9, 23.4, 23.9};
    private static final int[] BEAT_TICKS = new int[BEAT_SECONDS.length];

    static {
        for (int i = 0; i < BEAT_SECONDS.length; i++) {
            BEAT_TICKS[i] = (int) Math.round(BEAT_SECONDS[i] * TICKS_PER_SECOND);
        }
    }

    private static long currentTick = 0;
    private static long anthemStartTick = -1;

    private static final Map<UUID, FrozenState> FROZEN = new HashMap<>();

    private static final String HATTA_TEXTURE_VALUE =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWU0YzU0ZDJjY2QzMmFlM2IzNmY1YmQwZTE0MmExMzYzZWY4MjFkMTgyNTU1YjRlMmNiNzY4MzY5NThiMjMyYyJ9fX0=";

    private static ItemStack createHattaHead() {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        GameProfile profile = new GameProfile(UUID.randomUUID(), "hatta");
        profile.getProperties().put("textures", new Property("textures", HATTA_TEXTURE_VALUE));
        ProfileComponent component = new ProfileComponent(Optional.empty(), Optional.empty(), profile.getProperties(), profile);
        head.set(DataComponentTypes.PROFILE, component);
        return head;
    }

    private static final class FrozenState {
        final Vec3d position;
        final ItemStack originalHead;
        int ticksRemaining;

        FrozenState(Vec3d position, ItemStack originalHead, int ticksRemaining) {
            this.position = position;
            this.originalHead = originalHead;
            this.ticksRemaining = ticksRemaining;
        }
    }

    @Override
    public void onInitialize() {
        registerCommand();

        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            if (sender == null) {
                return;
            }
            String content = message.getContent().getString();

            if (SALAM_WORD.matcher(content).find()) {
                MinecraftServer server = sender.getServer();
                if (server != null) {
                    server.execute(() -> triggerAnthem(server));
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            currentTick++;

            if (anthemStartTick >= 0) {
                long elapsed = currentTick - anthemStartTick;

                if (elapsed == FREEZE_START_TICK) {
                    int remainingTicks = ANTHEM_TOTAL_TICKS - FREEZE_START_TICK;
                    for (ServerPlayerEntity onlinePlayer : server.getPlayerManager().getPlayerList()) {
                        ItemStack originalHead = onlinePlayer.getEquippedStack(EquipmentSlot.HEAD).copy();
                        FROZEN.put(onlinePlayer.getUuid(), new FrozenState(onlinePlayer.getPos(), originalHead, remainingTicks));
                        onlinePlayer.equipStack(EquipmentSlot.HEAD, createHattaHead());
                    }
                }

                for (int beatTick : BEAT_TICKS) {
                    if (elapsed == beatTick) {
                        for (ServerPlayerEntity onlinePlayer : server.getPlayerManager().getPlayerList()) {
                            Text fakeChat = Text.literal("<" + onlinePlayer.getName().getString() + "> " + BEAT_WORD);
                            server.getPlayerManager().broadcast(fakeChat, viewer -> fakeChat, false);
                        }
                        break;
                    }
                }
                if (elapsed > ANTHEM_TOTAL_TICKS) {
                    anthemStartTick = -1;
                }
            }

            if (FROZEN.isEmpty()) {
                return;
            }
            FROZEN.entrySet().removeIf(entry -> {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
                if (player == null) {
                    return true;
                }
                FrozenState state = entry.getValue();
                if (state.ticksRemaining <= 0) {
                    player.equipStack(EquipmentSlot.HEAD, state.originalHead);
                    player.sendMessage(Text.literal("You may move again.").formatted(Formatting.GREEN));
                    return true;
                }
                player.requestTeleport(state.position.x, state.position.y, state.position.z);
                state.ticksRemaining--;
                return false;
            });
        });
    }

    private void registerCommand() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("salam")
                        .executes(context -> {
                            triggerAnthem(context.getSource().getServer());
                            return 1;
                        })
                        .then(CommandManager.literal("cancel")
                                .requires(source -> source.hasPermissionLevel(2))
                                .executes(context -> {
                                    cancelAnthem(context.getSource().getServer());
                                    return 1;
                                }))));
    }

    private void triggerAnthem(MinecraftServer server) {
        Text announcement = Text.literal("Now playing: Taboor by Omar Abdallat.")
                .formatted(Formatting.GOLD);
        server.getPlayerManager().broadcast(announcement, viewer -> announcement, false);

        anthemStartTick = currentTick;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            player.playSoundToPlayer(SixtySevenSounds.JORDAN_ANTHEM, SoundCategory.MUSIC, SixtySevenConfig.getVolume(), 1.0F);
        }
    }

    private void cancelAnthem(MinecraftServer server) {
        anthemStartTick = -1;

        for (Map.Entry<UUID, FrozenState> entry : FROZEN.entrySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player != null) {
                player.equipStack(EquipmentSlot.HEAD, entry.getValue().originalHead);
                player.sendMessage(Text.literal("You may move again.").formatted(Formatting.GREEN));
            }
        }
        FROZEN.clear();

        Identifier soundId = Identifier.of("sixsevenmod", "jordan_anthem");
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            player.networkHandler.sendPacket(new StopSoundS2CPacket(soundId, SoundCategory.MUSIC));
        }

        Text cancelText = Text.literal("The anthem has been cancelled.").formatted(Formatting.RED);
        server.getPlayerManager().broadcast(cancelText, viewer -> cancelText, false);
    }
}
