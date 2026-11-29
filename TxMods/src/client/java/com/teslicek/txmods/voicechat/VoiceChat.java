package com.teslicek.txmods.voicechat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxMinimapHud;
import com.teslicek.txmods.TxModsConfig;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class VoiceChat {

    private static final Logger                        LOGGER            = LogUtils.getLogger();
    private static final Identifier                    REGISTER          = Identifier.withDefaultNamespace("register");
    private static final Identifier                    REQUEST_SECRET    = Identifier.fromNamespaceAndPath("voicechat", "request_secret");
    private static final Identifier                    SECRET            = Identifier.fromNamespaceAndPath("voicechat", "secret");
    private static final Identifier                    UPDATE_STATE      = Identifier.fromNamespaceAndPath("voicechat", "update_state");
    private static final Identifier                    STATE             = Identifier.fromNamespaceAndPath("voicechat", "state");
    private static final Identifier                    STATES            = Identifier.fromNamespaceAndPath("voicechat", "states");
    private static final Identifier                    REMOVE_STATE      = Identifier.fromNamespaceAndPath("voicechat", "remove_state");
    private static final List<Identifier>              INCOMING          = List.of(SECRET, STATE, STATES, REMOVE_STATE);
    private static final Set<Identifier>               CHANNELS          = Set.of(REGISTER, REQUEST_SECRET, SECRET, UPDATE_STATE, STATE, STATES, REMOVE_STATE);
    private static final boolean                       SIMPLE_VOICE_CHAT = FabricLoader.getInstance().isModLoaded("voicechat");
    private static final long                          ANSWER_MILLIS     = 5000;
    private static final long                          TALKING_MILLIS    = 300;
    private static final Map<UUID, VoicePackets.State> PLAYERS           = new HashMap<>();
    private static final Map<UUID, Long>               HEARD             = new ConcurrentHashMap<>();

    private static KeyMapping settingsKey;
    private static KeyMapping pushToTalkKey;
    private static KeyMapping muteKey;
    private static KeyMapping deafenKey;

    private static volatile @Nullable VoiceConnection connection;
    private static volatile @Nullable VoiceCapture    capture;
    private static volatile @Nullable VoicePlayback   playback;
    private static volatile @Nullable Listener        listener;
    private static volatile Map<UUID, Vec3>           speakers  = Map.of();
    private static volatile boolean                   pushToTalk;
    private static VoicePackets.@Nullable Secret      serverSecret;
    private static @Nullable Component                problem;
    private static long                               requested = -1;
    private static boolean                            nameTagIcons;

    private VoiceChat() {
    }

    public static void register() {
        settingsKey   = TxModsClient.key("key.txmods.voice_chat", InputConstants.KEY_V);
        pushToTalkKey = TxModsClient.key("key.txmods.voice_push_to_talk", InputConstants.KEY_CAPSLOCK);
        muteKey       = TxModsClient.key("key.txmods.voice_mute", InputConstants.UNKNOWN.getValue());
        deafenKey     = TxModsClient.key("key.txmods.voice_deafen", InputConstants.UNKNOWN.getValue());
    }

    public static boolean claims(Identifier id) {
        return !SIMPLE_VOICE_CHAT && CHANNELS.contains(id);
    }

    static boolean receives(Identifier id) {
        return INCOMING.contains(id);
    }

    public static void onEndClientTick(Minecraft client) {
        boolean     enabled  = enabled();
        boolean     settings = consumeClicks(settingsKey);
        boolean     mute     = consumeClicks(muteKey);
        boolean     deafen   = consumeClicks(deafenKey);
        ClientLevel level    = client.level;

        pushToTalk = enabled && pushToTalkKey.isDown();

        if (!enabled)
            return;

        if (settings)
            VoiceChatScreen.open(client);

        if (mute) {
            setMuted(!TxModsConfig.voiceChat().muted);
            TxModsClient.overlayToggle(client, "Microphone", !TxModsConfig.voiceChat().muted);
        }

        if (deafen) {
            setDeafened(!TxModsConfig.voiceChat().deafened);
            TxModsClient.overlayToggle(client, "Voice chat sound", !TxModsConfig.voiceChat().deafened);
        }

        if (connection != null && level != null)
            speakers = positions(level);
    }

    public static void onJoin(ClientPacketListener listener) {
        stop();

        if (enabled() && !listener.getConnection().isMemoryConnection())
            request(listener);
    }

    public static void restart(Minecraft client) {
        ClientPacketListener current = client.getConnection();
        VoicePackets.Secret  secret  = serverSecret;

        close();
        problem = null;
        refreshNameTagIcons();

        if (!enabled() || current == null || current.getConnection().isMemoryConnection())
            return;

        if (secret == null)
            request(current);
        else
            connect(secret);
    }

    public static void retry(Minecraft client) {
        VoiceConnection current = connection;

        if (current == null || !current.connected()) {
            restart(client);

            return;
        }

        closeCapture();
        closePlayback();
        problem = null;
        reconcile();
    }

    public static void receive(VoicePayload payload) {
        try {
            handle(payload.id(), payload.data());
        }
        catch (RuntimeException error) {
            close();
            report("Voice chat could not use the " + payload.data().length + " byte " + payload.id() + " packet from the server", error);
        }

        refreshNameTagIcons();
    }

    public static void stop() {
        close();
        PLAYERS.clear();
        HEARD.clear();
        refreshNameTagIcons();
        serverSecret = null;
        problem      = null;
        requested    = -1;
        speakers     = Map.of();
        listener     = null;
    }

    public static void listen(Camera camera) {
        if (connection == null)
            return;

        Vector3fc forward = camera.forwardVector();
        Vector3f  up      = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation());
        Entity    entity  = camera.entity();

        listener = new Listener(camera.position(), new float[] {forward.x(), forward.y(), forward.z(), up.x(), up.y(), up.z()}, entity == null ? null : entity.getUUID());
    }

    public static void setMuted(boolean muted) {
        TxModsConfig.setVoiceMuted(muted);
    }

    public static void setDeafened(boolean deafened) {
        TxModsConfig.setVoiceDeafened(deafened);
        reconcile();

        VoiceConnection current = connection;

        if (current != null && current.connected())
            sendState();
    }

    public static void restartMicrophone() {
        closeCapture();
        problem = null;
        reconcile();
    }

    public static void restartSpeaker() {
        closePlayback();
        problem = null;
        reconcile();
    }

    public static float microphoneLevel() {
        VoiceCapture current = capture;

        return current == null ? VoiceCapture.SILENCE_DB : current.level();
    }

    public static Component status() {
        VoiceConnection current = connection;

        if (!enabled())
            return Component.translatable("txmods.voice.status.off").withStyle(ChatFormatting.GRAY);

        if (problem != null)
            return problem.copy().withStyle(ChatFormatting.RED);

        if (current == null && requested < 0)
            return Component.translatable("txmods.voice.status.not_playing").withStyle(ChatFormatting.GRAY);

        if (unanswered())
            return Component.translatable("txmods.voice.status.unavailable").withStyle(ChatFormatting.GRAY);

        if (current == null)
            return Component.translatable("txmods.voice.status.waiting").withStyle(ChatFormatting.YELLOW);

        String address = current.endpoint().host() + ":" + current.endpoint().port();

        if (!current.connected())
            return Component.translatable("txmods.voice.status.connecting", address, current.attempts(), VoiceConnection.MAX_ATTEMPTS).withStyle(ChatFormatting.YELLOW);

        return Component.translatable("txmods.voice.status.connected", address).withStyle(ChatFormatting.GREEN);
    }

    public static boolean retryable() {
        return enabled() && (problem != null || unanswered());
    }

    public static @Nullable Identifier hudIcon() {
        VoiceConnection current = connection;

        if (current == null || !enabled())
            return null;

        if (!current.connected())
            return VoiceIcon.DISCONNECTED.sprite();

        if (TxModsConfig.voiceChat().deafened)
            return VoiceIcon.DEAFENED.sprite();

        VoiceCapture mic = capture;

        if (TxModsConfig.voiceChat().muted || mic == null)
            return VoiceIcon.MUTED.sprite();

        return mic.talking() ? VoiceIcon.TALKING.sprite() : null;
    }

    static List<VoicePackets.State> players(LocalPlayer self) {
        return PLAYERS.values().stream()
                .filter(state -> !state.disconnected() && tracked(self, state.player()))
                .sorted(Comparator.comparing(VoicePackets.State::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    static VoiceIcon playerIcon(VoicePackets.State state) {
        if (TxModsConfig.voicePlayer(state.player()).muted())
            return VoiceIcon.MUTED;

        if (state.disabled())
            return VoiceIcon.DEAFENED;

        Long heard = HEARD.get(state.player());

        return heard != null && Util.getMillis() - heard < TALKING_MILLIS ? VoiceIcon.TALKING : VoiceIcon.IDLE;
    }

    public static Component nameTag(UUID player, Component name) {
        if (!nameTagIcons)
            return name;

        VoicePackets.State state = PLAYERS.get(player);

        if (state == null || state.disconnected())
            return name;

        return Component.empty().append(name).append(playerIcon(state).suffix());
    }

    static boolean pushToTalk() {
        return pushToTalk;
    }

    static @Nullable Listener listener() {
        return listener;
    }

    static @Nullable Vec3 speakerPosition(UUID player) {
        return speakers.get(player);
    }

    static void established(VoiceConnection source) {
        Minecraft.getInstance().execute(() -> {
            if (source != connection)
                return;

            sendState();
            reconcile();
        });
    }

    static void lost(VoiceConnection source) {
        Minecraft client = Minecraft.getInstance();

        client.execute(() -> {
            if (source != connection)
                return;

            serverSecret = null;
            restart(client);
        });
    }

    static void failed(Object source, String message, Throwable error) {
        Minecraft.getInstance().execute(() -> {
            if (source != connection && source != capture && source != playback)
                return;

            if (source == capture)
                closeCapture();
            else if (source == playback)
                closePlayback();
            else
                close();

            report(message, error);
        });
    }

    private static void report(String message, Throwable error) {
        LOGGER.error(message, error);
        problem = Component.literal(message + ": " + error.getMessage());
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.translatable("txmods.voice.failed", problem).withStyle(ChatFormatting.RED));
    }

    private static boolean enabled() {
        return TxModsConfig.enabled(Tweak.VOICE_CHAT) && !SIMPLE_VOICE_CHAT && Util.getPlatform() == Util.OS.WINDOWS;
    }

    private static void refreshNameTagIcons() {
        nameTagIcons = enabled() && !PLAYERS.isEmpty();
    }

    private static boolean tracked(LocalPlayer self, UUID player) {
        Player other = self.level().getPlayerByUUID(player);

        return other != null && TxMinimapHud.tracks(self, other);
    }

    private static boolean unanswered() {
        return connection == null && requested >= 0 && Util.getMillis() - requested > ANSWER_MILLIS;
    }

    private static void request(ClientPacketListener listener) {
        listener.send(new ServerboundCustomPayloadPacket(new VoicePayload(REGISTER, VoicePackets.register(INCOMING))));
        listener.send(new ServerboundCustomPayloadPacket(new VoicePayload(REQUEST_SECRET, VoicePackets.requestSecret())));
        requested = Util.getMillis();
    }

    private static void connect(VoicePackets.Secret secret) {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();

        if (listener == null)
            throw new IllegalStateException("Voice chat secret arrived without a server connection");

        close();
        problem    = null;
        connection = new VoiceConnection(secret, VoicePackets.endpoint(secret.host(), host(listener.getConnection().getRemoteAddress()), secret.port()), VoiceChat::sound);
        reconcile();
    }

    private static void handle(Identifier id, byte[] data) {
        if (id.equals(SECRET))
            secret(VoicePackets.secret(data));
        else if (id.equals(STATES))
            replacePlayers(VoicePackets.states(data));
        else if (id.equals(STATE))
            addPlayer(VoicePackets.state(data));
        else if (id.equals(REMOVE_STATE))
            PLAYERS.remove(VoicePackets.removedState(data));
        else
            throw new IllegalStateException("Voice chat got a packet on the unexpected channel " + id);
    }

    private static void secret(VoicePackets.Secret secret) {
        serverSecret = secret;

        if (enabled())
            connect(secret);
    }

    private static void replacePlayers(List<VoicePackets.State> states) {
        PLAYERS.clear();
        states.forEach(VoiceChat::addPlayer);
    }

    private static void addPlayer(VoicePackets.State state) {
        PLAYERS.put(state.player(), state);
    }

    private static void sound(VoicePackets.Sound sound) {
        if (sound.opus().length == 0)
            HEARD.remove(sound.sender());
        else
            HEARD.put(sound.sender(), Util.getMillis());

        VoicePlayback current = playback;

        if (current != null && !TxModsConfig.voicePlayer(sound.sender()).muted())
            current.offer(sound);
    }

    private static void sendState() {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();

        if (listener != null)
            listener.send(new ServerboundCustomPayloadPacket(new VoicePayload(UPDATE_STATE, VoicePackets.updateState(TxModsConfig.voiceChat().deafened))));
    }

    private static void reconcile() {
        VoiceConnection current = connection;

        if (current == null)
            return;

        if (TxModsConfig.voiceChat().deafened) {
            closeCapture();
            closePlayback();

            return;
        }

        if (playback == null)
            playback = new VoicePlayback();

        if (capture == null && current.connected())
            capture = new VoiceCapture(current);
    }

    private static void close() {
        VoiceConnection current = connection;

        connection = null;
        closeCapture();
        closePlayback();

        if (current != null)
            current.close();
    }

    private static void closeCapture() {
        VoiceCapture current = capture;

        capture = null;

        if (current != null)
            current.close();
    }

    private static void closePlayback() {
        VoicePlayback current = playback;

        playback = null;

        if (current != null)
            current.close();
    }

    private static Map<UUID, Vec3> positions(ClientLevel level) {
        Map<UUID, Vec3> positions = new HashMap<>();

        for (AbstractClientPlayer player : level.players())
            positions.put(player.getUUID(), player.getEyePosition());

        return positions;
    }

    private static String host(SocketAddress address) {
        if (!(address instanceof InetSocketAddress inet))
            throw new IllegalStateException("Voice chat needs a network connection, but the server address is " + address);

        return inet.getAddress() == null ? inet.getHostString() : inet.getAddress().getHostAddress();
    }

    private static boolean consumeClicks(KeyMapping key) {
        boolean clicked = false;

        while (key.consumeClick())
            clicked = true;

        return clicked;
    }

    record Listener(Vec3 position, float[] orientation, @Nullable UUID entity) {
    }
}
