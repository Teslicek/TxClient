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
import com.teslicek.txmods.voicechat.VoiceActivation;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class TxModsConfig {

    public static final int OFFHAND_MIN_CPS             = 4;
    public static final int OFFHAND_MAX_CPS             = 50;
    public static final int HAND_SIZE_MIN               = 0;
    public static final int HAND_SIZE_MAX               = 100;
    public static final int PING_TARGET_MIN             = 0;
    public static final int PING_TARGET_MAX             = 999;
    public static final int VOICE_VOLUME_MAX            = 200;
    public static final int VOICE_MICROPHONE_VOLUME_MAX = 300;
    public static final int VOICE_THRESHOLD_MIN         = -90;
    public static final int VOICE_THRESHOLD_MAX         = 0;

    private static final Gson GSON      = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH      = FabricLoader.getInstance().getConfigDir().resolve("txmods.json");
    private static final Path TEMPORARY = PATH.resolveSibling("txmods.json.tmp");

    private static final List<String> RETIRED_TWEAKS = List.of("FORCE_VULKAN");

    private static Data             data   = new Data();
    private static boolean          loaded = false;
    private static volatile boolean fullbrightActive;

    private TxModsConfig() {
    }

    public static void load() {
        if (loaded)
            return;

        loaded = true;

        if (!Files.exists(PATH)) {
            completeTweaks();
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
        data.voiceChat.validate();
        data.serverPacks.replaceAll((pack, choice) -> new ServerPackChoice(choice.enabled(), Math.max(0, choice.depth())));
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
        if (!loaded)
            throw new IllegalStateException("TxMods config was read before it was loaded");

        return fullbrightActive;
    }

    public static void setFullbright(boolean enabled) {
        data.fullbright = enabled;
        refreshFullbright();
        save();
    }

    private static void refreshFullbright() {
        fullbrightActive = enabled(Tweak.FULLBRIGHT) && data.fullbright;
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

    public static VoiceChatSettings voiceChat() {
        return data.voiceChat;
    }

    public static void setVoiceMicrophone(String microphone) {
        data.voiceChat.microphone = microphone;
        save();
    }

    public static void setVoiceSpeaker(String speaker) {
        data.voiceChat.speaker = speaker;
        save();
    }

    public static void setVoiceVolume(int volume) {
        data.voiceChat.volume = Mth.clamp(volume, 0, VOICE_VOLUME_MAX);
        save();
    }

    public static void setVoiceMicrophoneVolume(int volume) {
        data.voiceChat.microphoneVolume = Mth.clamp(volume, 0, VOICE_MICROPHONE_VOLUME_MAX);
        save();
    }

    public static void setVoiceActivation(VoiceActivation activation) {
        data.voiceChat.activation = activation;
        save();
    }

    public static void setVoiceThreshold(int threshold) {
        data.voiceChat.threshold = Mth.clamp(threshold, VOICE_THRESHOLD_MIN, VOICE_THRESHOLD_MAX);
        save();
    }

    public static void setVoiceMuted(boolean muted) {
        data.voiceChat.muted = muted;
        save();
    }

    public static void setVoiceDeafened(boolean deafened) {
        data.voiceChat.deafened = deafened;
        save();
    }

    public static VoicePlayer voicePlayer(UUID player) {
        return data.voiceChat.players.getOrDefault(player, VoicePlayer.DEFAULT);
    }

    public static void setVoicePlayerVolume(UUID player, int volume) {
        setVoicePlayer(player, new VoicePlayer(Mth.clamp(volume, 0, VOICE_VOLUME_MAX), voicePlayer(player).muted()));
    }

    public static void setVoicePlayerMuted(UUID player, boolean muted) {
        setVoicePlayer(player, new VoicePlayer(voicePlayer(player).volume(), muted));
    }

    private static void setVoicePlayer(UUID player, VoicePlayer voice) {
        if (voice.equals(VoicePlayer.DEFAULT))
            data.voiceChat.players.remove(player);
        else
            data.voiceChat.players.put(player, voice);

        save();
    }

    public static ServerPackChoice serverPack(UUID pack) {
        return data.serverPacks.getOrDefault(pack, ServerPackChoice.TOP);
    }

    public static void setServerPack(UUID pack, ServerPackChoice choice) {
        if (choice.equals(ServerPackChoice.TOP))
            data.serverPacks.remove(pack);
        else
            data.serverPacks.put(pack, choice);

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
        refreshFullbright();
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
        refreshFullbright();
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
        public VoiceChatSettings           voiceChat           = new VoiceChatSettings();
        public Map<UUID, ServerPackChoice> serverPacks         = new HashMap<>();
    }

    public static final class VoiceChatSettings {
        public volatile String                               microphone       = "";
        public volatile String                               speaker          = "";
        public volatile int                                  volume           = 100;
        public volatile int                                  microphoneVolume = 100;
        public volatile VoiceActivation                      activation       = VoiceActivation.PUSH_TO_TALK;
        public volatile int                                  threshold        = -50;
        public volatile boolean                              muted;
        public volatile boolean                              deafened;
        public volatile ConcurrentHashMap<UUID, VoicePlayer> players          = new ConcurrentHashMap<>();

        public void validate() {
            if (microphone == null || speaker == null || activation == null || players == null)
                throw new IllegalStateException("TxMods config " + PATH + " holds voice chat settings without a microphone, speaker, player list or known activation; known activations are " + Arrays.toString(VoiceActivation.values()));

            volume           = Mth.clamp(volume, 0, VOICE_VOLUME_MAX);
            microphoneVolume = Mth.clamp(microphoneVolume, 0, VOICE_MICROPHONE_VOLUME_MAX);
            threshold        = Mth.clamp(threshold, VOICE_THRESHOLD_MIN, VOICE_THRESHOLD_MAX);
            players.replaceAll((player, voice) -> new VoicePlayer(Mth.clamp(voice.volume(), 0, VOICE_VOLUME_MAX), voice.muted()));
        }
    }

    public record VoicePlayer(int volume, boolean muted) {

        public static final VoicePlayer DEFAULT = new VoicePlayer(100, false);
    }

    public record ServerPackChoice(boolean enabled, int depth) {

        public static final ServerPackChoice TOP = new ServerPackChoice(true, 0);
        public static final ServerPackChoice OFF = new ServerPackChoice(false, 0);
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
