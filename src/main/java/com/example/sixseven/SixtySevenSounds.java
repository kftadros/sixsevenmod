package com.example.sixseven;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class SixtySevenSounds {

    private SixtySevenSounds() {
    }

    public static final SoundEvent SIXTY_SEVEN = register("sixty_seven");
    public static final SoundEvent JORDAN_ANTHEM = register("jordan_anthem");

    private static SoundEvent register(String id) {
        Identifier identifier = Identifier.of("sixsevenmod", id);
        return Registry.register(Registries.SOUND_EVENT, identifier, SoundEvent.of(identifier));
    }

    public static void initialize() {
    }
}
