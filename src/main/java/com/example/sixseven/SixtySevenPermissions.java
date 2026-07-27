package com.example.sixseven;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class SixtySevenPermissions {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sixsevenmod_blocked.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Set<UUID> BLOCKED = load();

    private SixtySevenPermissions() {
    }

    public static boolean isBlocked(UUID playerId) {
        return BLOCKED.contains(playerId);
    }

    public static void block(UUID playerId) {
        BLOCKED.add(playerId);
        save();
    }

    public static void unblock(UUID playerId) {
        BLOCKED.remove(playerId);
        save();
    }

    public static Set<UUID> getBlocked() {
        return BLOCKED;
    }

    private static Set<UUID> load() {
        if (!Files.exists(FILE)) {
            return new HashSet<>();
        }
        try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            UUID[] ids = GSON.fromJson(reader, UUID[].class);
            Set<UUID> set = new HashSet<>();
            if (ids != null) {
                for (UUID id : ids) {
                    set.add(id);
                }
            }
            return set;
        } catch (IOException e) {
            return new HashSet<>();
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                GSON.toJson(BLOCKED, writer);
            }
        } catch (IOException e) {
        }
    }
}
