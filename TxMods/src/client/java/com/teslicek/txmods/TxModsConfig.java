package com.teslicek.txmods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.teslicek.txmods.account.LauncherAccounts;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class TxModsConfig {

    public static final int OFFHAND_MIN_CPS = 4;
    public static final int OFFHAND_MAX_CPS = 50;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("txmods.json");

    private static Data    data   = new Data();
    private static boolean loaded = false;

    private TxModsConfig() {
    }

    public static void load() {
        if (loaded)
            return;

        loaded = true;

        if (Files.exists(PATH)) {
            try (Reader reader = Files.newBufferedReader(PATH)) {
                JsonElement tree = JsonParser.parseReader(reader);

                rejectNulls(tree, PATH.getFileName().toString());
                data = GSON.fromJson(tree, Data.class);
            }
            catch (IOException error) {
                throw new IllegalStateException("Failed to read TxMods config", error);
            }
        }

        save();
    }

    public static void save() {
        if (!loaded)
            throw new IllegalStateException("TxMods config save before load");

        data.offhandPlaceClicker.clamp();

        try {
            Files.createDirectories(PATH.getParent());

            try (Writer writer = Files.newBufferedWriter(PATH)) {
                GSON.toJson(data, writer);
            }
        }
        catch (IOException error) {
            throw new IllegalStateException("Failed to write TxMods config", error);
        }
    }

    public static boolean fullbright() {
        return data.fullbright;
    }

    public static void setFullbright(boolean enabled) {
        data.fullbright = enabled;
        save();
    }

    public static boolean antiAfk() {
        return data.antiAfk;
    }

    public static void setAntiAfk(boolean enabled) {
        data.antiAfk = enabled;
        save();
    }

    public static boolean minimap() {
        return data.minimap;
    }

    public static void setMinimap(boolean enabled) {
        data.minimap = enabled;
        save();
    }

    public static boolean blockOutlines() {
        return data.blockOutlines;
    }

    public static void setBlockOutlines(boolean enabled) {
        data.blockOutlines = enabled;
        save();
    }

    public static boolean tntHologram() {
        return data.tntHologram;
    }

    public static boolean noFog() {
        return data.noFog;
    }

    public static boolean offhandPlaceClickerEnabled() {
        return data.offhandPlaceClicker.enabled;
    }

    public static int offhandPlaceClickerMinCps() {
        return data.offhandPlaceClicker.minCps;
    }

    public static int offhandPlaceClickerMaxCps() {
        return data.offhandPlaceClicker.maxCps;
    }

    public static Path launcherAccountsFile() {
        String configured    = data.accountSwitcher.launcherDirectory;
        Path   configuredDir = null;

        if (!configured.isBlank())
            configuredDir = Path.of(configured);

        return LauncherAccounts.locate(configuredDir, Minecraft.getInstance().gameDirectory.toPath());
    }

    public static void applyOffhandPlaceClicker(boolean enabled, int minCps, int maxCps) {
        data.offhandPlaceClicker.enabled = enabled;
        data.offhandPlaceClicker.minCps  = minCps;
        data.offhandPlaceClicker.maxCps  = maxCps;
        save();
    }

    private static void rejectNulls(JsonElement element, String path) {
        if (element.isJsonNull())
            throw new IllegalStateException("TxMods config has a null value at " + path);

        if (!element.isJsonObject())
            return;

        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet())
            rejectNulls(entry.getValue(), path + "." + entry.getKey());
    }

    public static final class Data {
        public boolean                     fullbright          = true;
        public boolean                     antiAfk             = true;
        public boolean                     blockOutlines       = true;
        public boolean                     tntHologram         = true;
        public boolean                     noFog               = true;
        public boolean                     minimap             = true;
        public OffhandPlaceClickerSettings offhandPlaceClicker = new OffhandPlaceClickerSettings();
        public AccountSwitcherSettings     accountSwitcher     = new AccountSwitcherSettings();
    }

    public static final class AccountSwitcherSettings {
        public String launcherDirectory = "";
    }

    public static final class OffhandPlaceClickerSettings {
        public boolean enabled = true;
        public int     minCps  = 4;
        public int     maxCps  = 50;

        public void clamp() {
            minCps = Mth.clamp(minCps, OFFHAND_MIN_CPS, OFFHAND_MAX_CPS);
            maxCps = Mth.clamp(maxCps, OFFHAND_MIN_CPS, OFFHAND_MAX_CPS);

            if (minCps > maxCps) {
                int swap = minCps;
                minCps   = maxCps;
                maxCps   = swap;
            }
        }
    }
}
