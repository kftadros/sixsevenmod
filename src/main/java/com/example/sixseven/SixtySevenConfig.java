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

public final class SixtySevenConfig {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sixsevenmod_config.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Data {
        float volume = 4.0F;
    }

    private static final Data DATA = load();

    private SixtySevenConfig() {
    }

    public static float getVolume() {
        return DATA.volume;
    }

    public static void setVolume(float volume) {
        DATA.volume = volume;
        save();
    }

    private static Data load() {
        if (!Files.exists(FILE)) {
            return new Data();
        }
        try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            return loaded != null ? loaded : new Data();
        } catch (IOException e) {
            return new Data();
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                GSON.toJson(DATA, writer);
            }
        } catch (IOException e) {
        }
    }
}
