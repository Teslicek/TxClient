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

    private static final Path   FILE    = FabricLoader.getInstance().getConfigDir().resolve("txversionspoof.properties");
    private static final String ENABLED = "enabled";

    private static volatile boolean enabled = load();

    private SpoofSettings() {
    }

    public static boolean enabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;

        Properties properties = new Properties();

        properties.setProperty(ENABLED, Boolean.toString(value));

        try (Writer writer = Files.newBufferedWriter(FILE)) {
            properties.store(writer, "TxVersionSpoof");
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to save " + FILE, exception);
        }
    }

    private static boolean load() {
        if (!Files.exists(FILE))
            return false;

        Properties properties = new Properties();

        try (Reader reader = Files.newBufferedReader(FILE)) {
            properties.load(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read " + FILE, exception);
        }

        String value = properties.getProperty(ENABLED);

        if (!"true".equals(value) && !"false".equals(value))
            throw new IllegalStateException(FILE + " has " + ENABLED + "=" + value + " instead of true or false");

        return Boolean.parseBoolean(value);
    }
}
