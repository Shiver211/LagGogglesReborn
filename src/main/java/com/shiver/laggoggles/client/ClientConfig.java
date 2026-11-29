package com.shiver.laggoggles.client;

import com.shiver.laggoggles.util.ColorBlindMode;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;

public final class ClientConfig {
    public static int GRADIENT_MAXED_OUT_AT_MICROSECONDS = 25;
    public static int GRADIENT_MAXED_OUT_AT_NANOSECONDS_FPS = 50_000;
    public static int MINIMUM_AMOUNT_OF_MICROSECONDS_THRESHOLD = 1;
    public static ColorBlindMode COLORS = ColorBlindMode.GREEN_TO_RED;

    private static final String CATEGORY = Configuration.CATEGORY_GENERAL;

    private static Configuration configuration;

    private ClientConfig() {
    }

    static void load(File file) {
        configuration = new Configuration(file);
        sync();
    }

    public static Configuration getConfiguration() {
        return configuration;
    }

    public static void sync() {
        GRADIENT_MAXED_OUT_AT_MICROSECONDS = integer(
                "GRADIENT_MAXED_OUT_AT_MICROSECONDS",
                "world_gradient",
                25,
                1,
                "Microseconds per tick at which the world-lag gradient is fully saturated.");
        GRADIENT_MAXED_OUT_AT_NANOSECONDS_FPS = integer(
                "GRADIENT_MAXED_OUT_AT_NANOSECONDS_FPS",
                "fps_gradient",
                50_000,
                1,
                "Nanoseconds per frame at which the FPS-lag gradient is fully saturated.");
        MINIMUM_AMOUNT_OF_MICROSECONDS_THRESHOLD = integer(
                "MINIMUM_AMOUNT_OF_MICROSECONDS_THRESHOLD",
                "threshold",
                1,
                0,
                "Minimum microseconds per tick to keep in newly received world scan results.");

        ColorBlindMode[] modes = ColorBlindMode.values();
        String[] choices = new String[modes.length];
        String[] display = new String[modes.length];
        for (int i = 0; i < modes.length; i++) {
            choices[i] = modes[i].name();
            display[i] = "laggoggles.config.palette." + choices[i];
        }

        Property palette = configuration.get(
                CATEGORY,
                "COLORS",
                ColorBlindMode.GREEN_TO_RED.name(),
                "Heat gradient from lowest to highest impact.",
                choices);
        palette.setLanguageKey("laggoggles.config.palette").setValidValuesDisplay(display);
        try {
            COLORS = ColorBlindMode.valueOf(palette.getString());
        } catch (IllegalArgumentException ignored) {
            COLORS = ColorBlindMode.GREEN_TO_RED;
            palette.set(COLORS.name());
        }

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    private static int integer(String name, String language, int value, int min, String comment) {
        return Math.max(
                min,
                configuration.get(CATEGORY, name, value, comment, min, Integer.MAX_VALUE)
                        .setLanguageKey("laggoggles.config." + language)
                        .getInt(value));
    }
}
