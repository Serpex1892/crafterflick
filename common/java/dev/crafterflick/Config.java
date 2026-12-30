package dev.crafterflick;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saved to config/crafterflick.json after every change. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("crafterflick.json");

    /** true = this slot should be switched off. Slots 0-8, left to right, top to bottom. */
    public boolean[] disabled = new boolean[9];
    /** 1 (slow) to 10 (as fast as possible). */
    public int speed = 7;

    /** Last selection, and the world + dimension it belongs to. */
    public String world;
    public int[] a;
    public int[] b;

    public static Config load() {
        Config config = null;
        if (Files.exists(FILE)) {
            try {
                config = GSON.fromJson(Files.readString(FILE), Config.class);
            } catch (IOException | RuntimeException e) {
                CrafterFlick.LOGGER.warn("Could not read {}, using defaults", FILE, e);
            }
        }
        if (config == null) config = new Config();
        if (config.disabled == null || config.disabled.length != 9) config.disabled = new boolean[9];
        if (config.a != null && config.a.length != 3) config.a = null;
        if (config.b != null && config.b.length != 3) config.b = null;
        config.speed = Math.max(1, Math.min(10, config.speed));
        return config;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            CrafterFlick.LOGGER.warn("Could not save {}", FILE, e);
        }
    }
}
