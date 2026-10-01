package com.teslicek.txmods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.teslicek.txmods.account.LauncherAccounts;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class TxModsConfig {

    public static final int OFFHAND_MIN_CPS = 4;
    public static final int OFFHAND_MAX_CPS = 50;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("txmods.json");
    private static final Path LEGACY_OFFHAND_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("txmods_offhand_place_clicker.json");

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
                Data parsed = GSON.fromJson(reader, Data.class);

                if (parsed == null)
                    throw new IllegalStateException("TxMods config deserialized to null");

                parsed.clamp();
                data = parsed;
            }
            catch (IOException error) {
                throw new IllegalStateException("Failed to read TxMods config", error);
            }
        }
        else if (Files.exists(LEGACY_OFFHAND_PATH)) {
            migrateLegacyOffhandConfig();
        }

        save();
    }

    public static void save() {
        if (!loaded)
            throw new IllegalStateException("TxMods config save before load");

        data.clamp();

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

        if (configured != null && !configured.isBlank())
            configuredDir = Path.of(configured);

        return LauncherAccounts.locate(configuredDir, Minecraft.getInstance().gameDirectory.toPath());
    }

    public static void applyOffhandPlaceClicker(boolean enabled, int minCps, int maxCps) {
        data.offhandPlaceClicker.enabled = enabled;
        data.offhandPlaceClicker.minCps  = minCps;
        data.offhandPlaceClicker.maxCps  = maxCps;
        data.offhandPlaceClicker.clamp();
        save();
    }

    private static void migrateLegacyOffhandConfig() {
        try (Reader reader = Files.newBufferedReader(LEGACY_OFFHAND_PATH)) {
            OffhandPlaceClickerSettings legacy = GSON.fromJson(reader, OffhandPlaceClickerSettings.class);

            if (legacy == null)
                throw new IllegalStateException("Legacy offhand place clicker config deserialized to null");

            legacy.clamp();
            data.offhandPlaceClicker.enabled = legacy.enabled;
            data.offhandPlaceClicker.minCps  = legacy.minCps;
            data.offhandPlaceClicker.maxCps  = legacy.maxCps;
        }
        catch (IOException error) {
            throw new IllegalStateException("Failed to migrate legacy offhand place clicker config", error);
        }

        try {
            Files.deleteIfExists(LEGACY_OFFHAND_PATH);
        }
        catch (IOException error) {
            throw new IllegalStateException("Failed to delete legacy offhand place clicker config", error);
        }
    }

    public static final class Data {
        public boolean                     fullbright           = true;
        public boolean                     antiAfk              = true;
        public boolean                     blockOutlines        = true;
        public boolean                     tntHologram          = true;
        public Boolean                     minimap              = Boolean.TRUE;
        public OffhandPlaceClickerSettings offhandPlaceClicker  = new OffhandPlaceClickerSettings();
        public AccountSwitcherSettings     accountSwitcher      = new AccountSwitcherSettings();

        public void clamp() {
            if (minimap == null)
                minimap = Boolean.TRUE;

            if (accountSwitcher == null)
                accountSwitcher = new AccountSwitcherSettings();

            accountSwitcher.clamp();
            offhandPlaceClicker.clamp();
        }
    }

    public static final class AccountSwitcherSettings {
        /** TxLauncher's or Prism Launcher's data folder, when the game wasn't started from it. */
        public String launcherDirectory = "";

        public void clamp() {
            if (launcherDirectory == null)
                launcherDirectory = "";
        }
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
