package com.teslicek.txmods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.teslicek.txmods.account.LauncherAccounts;
import com.teslicek.txmods.modlist.LibraryVisibility;
import com.teslicek.txmods.modlist.ModSorting;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class TxModsConfig {

    public static final int OFFHAND_MIN_CPS = 4;
    public static final int OFFHAND_MAX_CPS = 50;
    public static final int HAND_SIZE_MIN   = 0;
    public static final int HAND_SIZE_MAX   = 100;
    public static final int PING_TARGET_MIN = 0;
    public static final int PING_TARGET_MAX = 999;

    private static final Gson GSON      = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH      = FabricLoader.getInstance().getConfigDir().resolve("txmods.json");
    private static final Path TEMPORARY = PATH.resolveSibling("txmods.json.tmp");

    private static final List<String> RETIRED_TWEAKS = List.of("FORCE_VULKAN");

    private static Data    data   = new Data();
    private static boolean loaded = false;

    private TxModsConfig() {
    }

    public static void load() {
        if (loaded)
            return;

        loaded = true;

        if (!Files.exists(PATH)) {
            save();

            return;
        }

        String text = read();

        try {
            JsonElement tree = JsonParser.parseString(text);

            if (!tree.isJsonObject())
                throw new IllegalStateException("TxMods config " + PATH + " does not hold a JSON object; delete it to start from defaults. Contents: " + printable(text));

            rejectNulls(tree, PATH.getFileName().toString());
            dropRetiredTweaks(tree.getAsJsonObject());
            data = GSON.fromJson(tree, Data.class);
        }
        catch (JsonParseException error) {
            throw new IllegalStateException("TxMods config " + PATH + " is not valid JSON; delete it to start from defaults. Contents: " + printable(text), error);
        }

        data.offhandPlaceClicker.clamp();
        data.handSize   = Mth.clamp(data.handSize, HAND_SIZE_MIN, HAND_SIZE_MAX);
        data.pingTarget = Mth.clamp(data.pingTarget, PING_TARGET_MIN, PING_TARGET_MAX);
        data.modList.validate();
        completeTweaks();
    }

    public static void save() {
        if (!loaded)
            throw new IllegalStateException("TxMods config save before load");

        data.offhandPlaceClicker.clamp();

        ByteBuffer bytes = ByteBuffer.wrap(GSON.toJson(data).getBytes(StandardCharsets.UTF_8));

        try {
            Files.createDirectories(PATH.getParent());

            try (FileChannel channel = FileChannel.open(TEMPORARY, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                while (bytes.hasRemaining())
                    channel.write(bytes);

                channel.force(true);
            }

            Files.move(TEMPORARY, PATH, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException error) {
            throw new IllegalStateException("Failed to write TxMods config " + PATH, error);
        }
    }

    private static String read() {
        try {
            return Files.readString(PATH);
        }
        catch (IOException error) {
            throw new IllegalStateException("Failed to read TxMods config " + PATH, error);
        }
    }

    private static String printable(String text) {
        return text.chars().mapToObj(character -> character < 0x20 && character != '\n' ? String.format("\\u%04x", character) : String.valueOf((char) character)).collect(Collectors.joining());
    }

    public static boolean enabled(Tweak tweak) {
        Boolean enabled = data.tweaks.get(tweak);

        if (enabled == null)
            throw new IllegalStateException("TxMods config has no switch for tweak " + tweak);

        return enabled;
    }

    public static boolean fullbright() {
        return enabled(Tweak.FULLBRIGHT) && data.fullbright;
    }

    public static void setFullbright(boolean enabled) {
        data.fullbright = enabled;
        save();
    }

    public static boolean antiAfk() {
        return enabled(Tweak.ANTI_AFK) && data.antiAfk;
    }

    public static void setAntiAfk(boolean enabled) {
        data.antiAfk = enabled;
        save();
    }

    public static boolean minimap() {
        return enabled(Tweak.MINIMAP) && data.minimap;
    }

    public static void setMinimap(boolean enabled) {
        data.minimap = enabled;
        save();
    }

    public static boolean blockOutlines() {
        return enabled(Tweak.BLOCK_OUTLINES) && data.blockOutlines;
    }

    public static void setBlockOutlines(boolean enabled) {
        data.blockOutlines = enabled;
        save();
    }

    public static int offhandPlaceClickerMinCps() {
        return data.offhandPlaceClicker.minCps;
    }

    public static int offhandPlaceClickerMaxCps() {
        return data.offhandPlaceClicker.maxCps;
    }

    public static int handSize() {
        return data.handSize;
    }

    public static void setHandSize(int handSize) {
        data.handSize = Mth.clamp(handSize, HAND_SIZE_MIN, HAND_SIZE_MAX);
        save();
    }

    public static int pingTarget() {
        return data.pingTarget;
    }

    public static void setPingTarget(int pingTarget) {
        data.pingTarget = Mth.clamp(pingTarget, PING_TARGET_MIN, PING_TARGET_MAX);
        save();
    }

    public static ModSorting modListSorting() {
        return data.modList.sorting;
    }

    public static void setModListSorting(ModSorting sorting) {
        data.modList.sorting = sorting;
        save();
    }

    public static LibraryVisibility modListLibraries() {
        return data.modList.libraries;
    }

    public static void setModListLibraries(LibraryVisibility libraries) {
        data.modList.libraries = libraries;
        save();
    }

    public static Path launcherAccountsFile() {
        String configured    = data.accountSwitcher.launcherDirectory;
        Path   configuredDir = null;

        if (!configured.isBlank())
            configuredDir = Path.of(configured);

        return LauncherAccounts.locate(configuredDir, Minecraft.getInstance().gameDirectory.toPath());
    }

    public static void setTweak(Tweak tweak, boolean enabled) {
        data.tweaks.put(tweak, enabled);
        save();
    }

    public static void setOffhandPlaceClickerCps(int minCps, int maxCps) {
        data.offhandPlaceClicker.minCps = minCps;
        data.offhandPlaceClicker.maxCps = maxCps;
        save();
    }

    private static void completeTweaks() {
        if (data.tweaks.containsKey(null))
            throw new IllegalStateException("TxMods config " + PATH + " switches a tweak that does not exist: " + data.tweaks.keySet() + "; known tweaks are " + Arrays.toString(Tweak.values()));

        Map<Tweak, Boolean> complete = new EnumMap<>(Tweak.class);

        for (Tweak tweak : Tweak.values())
            complete.put(tweak, data.tweaks.getOrDefault(tweak, true));

        data.tweaks = complete;
    }

    private static void dropRetiredTweaks(JsonObject root) {
        JsonElement tweaks = root.get("tweaks");

        if (tweaks == null)
            return;

        if (!tweaks.isJsonObject())
            throw new IllegalStateException("TxMods config " + PATH + " holds tweaks that are not a JSON object: " + tweaks);

        for (String retired : RETIRED_TWEAKS)
            tweaks.getAsJsonObject().remove(retired);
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
        public Map<Tweak, Boolean>         tweaks              = new EnumMap<>(Tweak.class);
        public boolean                     fullbright          = true;
        public boolean                     antiAfk             = true;
        public boolean                     blockOutlines       = true;
        public boolean                     minimap             = true;
        public OffhandPlaceClickerSettings offhandPlaceClicker = new OffhandPlaceClickerSettings();
        public int                         handSize            = HAND_SIZE_MAX;
        public int                         pingTarget          = PING_TARGET_MIN;
        public AccountSwitcherSettings     accountSwitcher     = new AccountSwitcherSettings();
        public ModListSettings             modList             = new ModListSettings();
    }

    public static final class ModListSettings {
        public ModSorting        sorting   = ModSorting.ASCENDING;
        public LibraryVisibility libraries = LibraryVisibility.WITH_CONFIG;

        public void validate() {
            if (sorting == null || libraries == null)
                throw new IllegalStateException("TxMods config " + PATH + " holds an unknown mod list sorting or library visibility; known values are " + Arrays.toString(ModSorting.values()) + " and " + Arrays.toString(LibraryVisibility.values()));
        }
    }

    public static final class AccountSwitcherSettings {
        public String launcherDirectory = "";
    }

    public static final class OffhandPlaceClickerSettings {
        public int minCps = 4;
        public int maxCps = 50;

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
