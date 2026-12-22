package com.teslicek.txversionspoof;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class SpoofSettings {

    private static final Path   FILE     = FabricLoader.getInstance().getConfigDir().resolve("txversionspoof.properties");
    private static final String ENABLED  = "enabled";
    private static final String MOVEMENT = "movement";

    private static volatile boolean enabled;
    private static volatile boolean movement;

    static {
        Properties properties = load();

        enabled  = read(properties, ENABLED, false);
        movement = read(properties, MOVEMENT, true);
    }

    private SpoofSettings() {
    }

    public static boolean enabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
        save();
    }

    public static boolean movement() {
        return movement;
    }

    public static void setMovement(boolean value) {
        movement = value;
        save();
    }

    private static void save() {
        Properties properties = new Properties();

        properties.setProperty(ENABLED, Boolean.toString(enabled));
        properties.setProperty(MOVEMENT, Boolean.toString(movement));

        try (Writer writer = Files.newBufferedWriter(FILE)) {
            properties.store(writer, "TxVersionSpoof");
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to save " + FILE, exception);
        }
    }

    private static Properties load() {
        Properties properties = new Properties();

        if (!Files.exists(FILE))
            return properties;

        try (Reader reader = Files.newBufferedReader(FILE)) {
            properties.load(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read " + FILE, exception);
        }

        return properties;
    }

    private static boolean read(Properties properties, String key, boolean unset) {
        String value = properties.getProperty(key);

        if (value == null)
            return unset;

        if (!"true".equals(value) && !"false".equals(value))
            throw new IllegalStateException(FILE + " has " + key + "=" + value + " instead of true or false");

        return Boolean.parseBoolean(value);
    }
}
