package com.teslicek.txversionspoof.harness;

import com.teslicek.txversionspoof.ClientboundTranslator;
import com.teslicek.txversionspoof.SpoofSession;
import com.teslicek.txversionspoof.SpoofSettings;
import com.teslicek.txversionspoof.mixin.ConnectionAccessor;
import com.teslicek.txversionspoof.rewrite.RegistryReplay;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientRegistryLayer;
import net.minecraft.client.multiplayer.KnownPacksManager;
import net.minecraft.client.multiplayer.RegistryDataCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.ServerConnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.configuration.ClientConfigurationPacketListener;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.minecraft.network.protocol.configuration.ClientboundSelectKnownPacks;
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.login.ClientLoginPacketListener;
import net.minecraft.network.protocol.login.ClientboundApplyOptionsPacket;
import net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket;
import net.minecraft.network.protocol.login.ClientboundSetupCompressionPacket;
import net.minecraft.network.protocol.login.ConnectionOptionsPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.network.protocol.login.ServerboundOptionsAppliedPacket;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.server.packs.repository.KnownPack;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

public final class Harness implements PreLaunchEntrypoint {

    private static final String TARGET          = "txversionspoof.harness";
    private static final String NAME            = "TxHarness";
    private static final long   PLAY_SECONDS    = 25;
    private static final long   TIMEOUT_SECONDS = 60;
    private static final long   TICK_MILLIS     = 50;
    private static final float  CHUNKS_PER_TICK = 25.0F;
    private static final long   SCRIPT_DELAY    = 3;
    private static final int    NO_COMPRESSION  = -1;
    private static final boolean FULL_DATA      = Boolean.getBoolean("txversionspoof.harness.fullData");
    private static final String  REPLAY         = System.getProperty("txversionspoof.harness.replay", "");
    private static final String  STRIP          = System.getProperty("txversionspoof.harness.strip", "");
    private static final String[] MIXIN_TARGETS = {
        "net.minecraft.client.Minecraft",
        "net.minecraft.client.multiplayer.ClientLevel",
        "net.minecraft.client.multiplayer.ClientPacketListener",
        "net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl",
        "net.minecraft.client.multiplayer.MultiPlayerGameMode",
        "net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen"
    };
    private static final String[] COMMANDS = {
        "gamemode survival",
        "give @s minecraft:diamond_sword[enchantments={sharpness:5},custom_name='Harness',lore=['line'],damage=5] 1",
        "give @s minecraft:bundle[bundle_contents=[{id:\"minecraft:stone\",count:3}]] 1",
        "give @s minecraft:crossbow[charged_projectiles=[{id:\"minecraft:arrow\",count:1}]] 1",
        "give @s minecraft:shulker_box[container=[{slot:0,item:{id:\"minecraft:dirt\",count:5}},{slot:4,item:{id:\"minecraft:cobblestone\",count:2}}]] 1",
        "give @s minecraft:goat_horn[instrument=\"minecraft:ponder_goat_horn\"] 1",
        "give @s minecraft:stick[jukebox_playable=\"minecraft:cat\"] 1",
        "give @s minecraft:diamond_chestplate[trim={material:\"minecraft:gold\",pattern:\"minecraft:coast\"}] 1",
        "give @s minecraft:decorated_pot[pot_decorations=[\"minecraft:angler_pottery_sherd\",\"minecraft:brick\",\"minecraft:brick\",\"minecraft:danger_pottery_sherd\"]] 1",
        "give @s minecraft:apple[consumable={consume_seconds:1.0,on_consume_effects:[{type:\"minecraft:teleport_randomly\",diameter:8.0}]}] 1",
        "give @s minecraft:stick[death_protection={death_effects:[{type:\"minecraft:teleport_randomly\",diameter:4.0}]}] 1",
        "give @s minecraft:stick[damage_resistant={types:\"#minecraft:is_fire\"}] 1",
        "give @s minecraft:shield[blocks_attacks={bypassed_by:\"#minecraft:bypasses_shield\"}] 1",
        "give @s minecraft:stick[provides_banner_patterns=\"#minecraft:pattern_item/globe\"] 1",
        "give @s minecraft:stick[provides_trim_material=\"minecraft:gold\"] 1",
        "give @s minecraft:chicken_spawn_egg[chicken/variant=\"minecraft:cold\"] 1",
        "give @s minecraft:stick[damage_type=\"minecraft:arrow\"] 1",
        "give @s minecraft:stick[swing_animation={type:\"stab\",duration:10}] 1",
        "give @s minecraft:filled_map[map_color=123] 1",
        "give @s minecraft:stick[use_remainder={id:\"minecraft:dirt\",count:1}] 1",
        "summon minecraft:zombie ~3 ~ ~ {NoAI:1b}",
        "summon minecraft:villager ~3 ~ ~2 {NoAI:1b}",
        "summon minecraft:cat ~-3 ~ ~ {NoAI:1b}",
        "summon minecraft:chicken ~-3 ~ ~2 {NoAI:1b}",
        "summon minecraft:slime ~ ~ ~4 {NoAI:1b,Size:2}",
        "summon minecraft:enderman ~ ~ ~-4 {NoAI:1b,carriedBlockState:{Name:\"minecraft:oak_log\",Properties:{axis:\"x\"}}}",
        "summon minecraft:falling_block ~ ~10 ~ {BlockState:{Name:\"minecraft:red_sand\"},NoGravity:1b}",
        "summon minecraft:item_display ~ ~2 ~ {item:{id:\"minecraft:diamond\",count:1}}",
        "summon minecraft:block_display ~ ~2 ~1 {block_state:{Name:\"minecraft:oak_stairs\",Properties:{facing:\"east\"}}}",
        "summon minecraft:text_display ~ ~3 ~ {text:'Harness'}",
        "summon minecraft:area_effect_cloud ~ ~ ~ {custom_particle:{type:\"minecraft:block\",block_state:\"minecraft:diamond_ore\"},Duration:200}",
        "summon minecraft:item ~1 ~1 ~1 {Item:{id:\"minecraft:bundle\",count:1,components:{\"minecraft:bundle_contents\":[{id:\"minecraft:dirt\",count:2}]}}}",
        "summon minecraft:armor_stand ~2 ~ ~-2",
        "setblock ~2 ~ ~2 minecraft:red_bed[facing=north,part=foot]",
        "setblock ~4 ~ ~4 minecraft:oak_sign{front_text:{messages:['\"a\"','\"b\"','\"c\"','\"d\"']}}",
        "setblock ~5 ~ ~5 minecraft:chest{Items:[{Slot:0b,id:\"minecraft:stone\",count:1}]}",
        "fill ~-2 ~-1 ~-2 ~2 ~-1 ~2 minecraft:water",
        "particle minecraft:block{block_state:\"minecraft:stone\"} ~ ~1 ~ 0.5 0.5 0.5 0 10",
        "particle minecraft:item{item:\"minecraft:diamond\"} ~ ~1 ~ 0.5 0.5 0.5 0 10",
        "particle minecraft:dust{color:[1.0,0.0,0.0],scale:1.0} ~ ~1 ~ 0.5 0.5 0.5 0 10",
        "team add harness",
        "team modify harness color red",
        "team join harness @s",
        "effect give @s minecraft:speed 10 1",
        "title @s title \"Harness\"",
        "time set 6000",
        "give @s minecraft:diamond_helmet[equippable={slot:\"head\",equip_sound:\"minecraft:intentionally_empty\"}] 1",
        "give @s minecraft:stick[tooltip_display={hidden_components:[\"minecraft:damage\"]}] 1",
        "summon minecraft:zombie_villager ~-3 ~ ~-3 {NoAI:1b}",
        "setblock ~6 ~ ~6 minecraft:jukebox[has_record=true]",
        "particle minecraft:current_down ~ ~1 ~ 0 0 0 0 1",
        "particle minecraft:bubble_column_up ~ ~1 ~ 0 0 0 0 1",
        "particle minecraft:item_snowball ~ ~1 ~ 0 0 0 0 1",
        "playsound minecraft:intentionally_empty master @s",
        "setblock ~3 ~2 ~-3 minecraft:dispenser[facing=up]{Items:[{Slot:0b,id:\"minecraft:arrow\",count:5}]}",
        "setblock ~3 ~1 ~-3 minecraft:redstone_block",
        "fillbiome ~-12 ~-8 ~-12 ~12 ~8 ~12 minecraft:desert",
        "summon minecraft:tnt ~ ~ ~6 {fuse:1}"
    };

    private final Report                report     = new Report();
    private final RegistryDataCollector collector  = new RegistryDataCollector();
    private final AtomicLong            playStart  = new AtomicLong();
    private final AtomicInteger         threshold  = new AtomicInteger(NO_COMPRESSION);
    private final Deque<Runnable>       script     = new ArrayDeque<>();
    private volatile ChunkCheck         chunks;
    private volatile int                zombie;
    private KnownPacksManager           knownPacks;
    private Connection                  connection;

    @Override
    public void onPreLaunch() {
        String target = System.getProperty(TARGET);

        if (target == null)
            throw new IllegalStateException("The harness run needs -D" + TARGET + "=host:port");

        int code;

        try {
            code = this.run(target);
        } catch (Throwable throwable) {
            throwable.printStackTrace(System.out);
            code = 2;
        }

        System.out.println("[harness] exit " + code);
        Runtime.getRuntime().halt(code);
    }

    private int run(String target) throws InterruptedException, ClassNotFoundException, IOException {
        for (String mixinTarget : MIXIN_TARGETS)
            Class.forName(mixinTarget, false, Harness.class.getClassLoader());

        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        SpoofSettings.setEnabled(true);

        if (!REPLAY.isEmpty()) {
            System.out.println("[harness] replay entries differing from 26.4 vanilla: " + RegistryReplay.replay(Path.of(REPLAY), RegistryCheck::diff));
            return 0;
        }

        String host = target.substring(0, target.lastIndexOf(':'));
        int    port = Integer.parseInt(target.substring(target.lastIndexOf(':') + 1));

        this.connection = Connection.connectToServer(new InetSocketAddress(host, port), EventLoopGroupHolder.remote(false), null);
        this.connection.runOnceConnected(connected -> ((ConnectionAccessor) connected).txversionspoof$channel().pipeline().addBefore("packet_handler", "harness_errors", new ChannelInboundHandlerAdapter() {
            @Override
            public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
                cause.printStackTrace(System.out);
                context.fireExceptionCaught(cause);
            }
        }));
        this.connection.initiateServerboundPlayConnection(ServerConnectionDetails.plain(new InetSocketAddress(host, port)), this.loginListener());

        if (!STRIP.isEmpty())
            this.connection.runOnceConnected(connected -> this.strip(((ConnectionAccessor) connected).txversionspoof$channel()));

        this.connection.send(new ServerboundHelloPacket(NAME, UUIDUtil.createOfflinePlayerUUID(NAME)));

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);

        while (!this.report.disconnection().isDone() && System.nanoTime() < deadline) {
            this.connection.tick();

            long start = this.playStart.get();

            if (start != 0 && System.nanoTime() - start > TimeUnit.SECONDS.toNanos(PLAY_SECONDS))
                break;

            if (start != 0 && System.nanoTime() - start > TimeUnit.SECONDS.toNanos(SCRIPT_DELAY) && !this.script.isEmpty())
                this.script.poll().run();

            Thread.sleep(TICK_MILLIS);
        }

        this.report.print();

        if (this.chunks != null)
            this.chunks.print();

        if (this.report.disconnection().isDone()) {
            System.out.println("[harness] disconnected in " + this.report.disconnection().join());
            return 1;
        }

        if (this.playStart.get() == 0) {
            System.out.println("[harness] never reached play");
            return 1;
        }

        this.connection.disconnect(Component.literal("Harness finished"));
        System.out.println("[harness] stayed in play for " + PLAY_SECONDS + " seconds");

        return 0;
    }

    private void strip(Channel channel) {
        Set<ResourceKey<? extends Registry<?>>> registries = Arrays.stream(STRIP.split(",")).<ResourceKey<? extends Registry<?>>>map(id -> ResourceKey.createRegistryKey(Identifier.parse(id))).collect(Collectors.toUnmodifiableSet());

        channel.pipeline().addBefore(ClientboundTranslator.NAME, RegistryStrip.NAME, new RegistryStrip(SpoofSession.of(channel), registries));
    }

    private ClientLoginPacketListener loginListener() {
        return new ListenerProxy<>(ClientLoginPacketListener.class, ConnectionProtocol.LOGIN, this.report)
            .<ClientboundSetupCompressionPacket>on("handleCompression", packet -> this.threshold.set(packet.compressionThreshold()))
            .<ClientboundApplyOptionsPacket>on("handleEnableOptions", packet -> {
                if (!ConnectionOptionsPacket.isCompression(packet.options()) || ConnectionOptionsPacket.isEncryption(packet.options()))
                    throw new IllegalStateException("Harness only applies compression, the server asked for options " + packet.options());

                this.connection.setupInboundCompression(this.threshold.get(), false);
                this.connection.send(ServerboundOptionsAppliedPacket.INSTANCE);
                this.connection.setupOutboundCompression(this.threshold.get());
            })
            .<ClientboundLoginFinishedPacket>on("handleLoginFinished", packet -> {
                this.connection.setupInboundProtocol(ConfigurationProtocols.CLIENTBOUND, this.configurationListener());
                this.connection.send(ServerboundLoginAcknowledgedPacket.INSTANCE);
                this.connection.setupOutboundProtocol(ConfigurationProtocols.SERVERBOUND);
                this.connection.send(new ServerboundClientInformationPacket(ClientInformation.createDefault()));
            })
            .create();
    }

    private ClientConfigurationPacketListener configurationListener() {
        return new ListenerProxy<>(ClientConfigurationPacketListener.class, ConnectionProtocol.CONFIGURATION, this.report)
            .<ClientboundKeepAlivePacket>on("handleKeepAlive", packet -> this.connection.send(new ServerboundKeepAlivePacket(packet.getId())))
            .<ClientboundPingPacket>on("handlePing", packet -> this.connection.send(new ServerboundPongPacket(packet.getId())))
            .<ClientboundSelectKnownPacks>on("handleSelectKnownPacks", packet -> {
                this.knownPacks = new KnownPacksManager();
                List<KnownPack> selected = this.knownPacks.trySelectingPacks(packet.knownPacks());

                this.connection.send(new ServerboundSelectKnownPacks(FULL_DATA ? List.of() : selected));
            })
            .<ClientboundRegistryDataPacket>on("handleRegistryData", packet -> this.collector.appendContents(packet.registry(), packet.entries()))
            .<ClientboundUpdateTagsPacket>on("handleUpdateTags", packet -> this.collector.appendTags(packet.tags()))
            .on("handleConfigurationFinished", packet -> this.enterPlay())
            .create();
    }

    private void enterPlay() {
        RegistryAccess.Frozen registries;

        try (CloseableResourceManager resources = this.knownPacks.createResourceManager()) {
            registries = this.collector.collectGameRegistries(resources, ClientRegistryLayer.createRegistryAccess().compositeAccess(), false);
            System.out.println("[harness] registry entries differing from 26.4 vanilla: " + RegistryCheck.compare(registries, resources));
        }

        SpoofSession   session = SpoofSession.of(((ConnectionAccessor) this.connection).txversionspoof$channel());
        RegistryAccess legacy  = session.bindRegistries(registries);

        this.connection.setupInboundProtocol(GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(legacy)), this.playListener());
        this.connection.send(ServerboundFinishConfigurationPacket.INSTANCE);
        this.connection.setupOutboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(legacy), new GameProtocols.Context() {
            @Override
            public boolean hasInfiniteMaterials() {
                return true;
            }

            @Override
            public boolean canUseCommandBlocks() {
                return true;
            }
        }));
        this.chunks = new ChunkCheck(registries);

        for (String command : COMMANDS)
            this.script.add(() -> this.connection.send(new ServerboundChatCommandPacket(command)));

        this.script.add(() -> this.connection.send(ServerboundPunchPacket.INSTANCE));
        this.script.add(() -> this.connection.send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 1, 0.0F, 0.0F)));
        this.script.add(() -> this.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, BlockPos.ZERO, Direction.UP, 2)));
        this.script.add(() -> this.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, BlockPos.ZERO, Direction.UP, 3)));
        this.script.add(() -> this.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.CHANGE_DESTROY_DIRECTION, BlockPos.ZERO, Direction.NORTH, 4)));
        this.script.add(this::hitZombie);
        this.playStart.set(System.nanoTime());
    }

    private void hitZombie() {
        if (this.zombie == 0)
            throw new IllegalStateException("The summoned zombie never arrived");

        this.connection.send(new ServerboundInteractPacket(this.zombie, InteractionHand.MAIN_HAND, Vec3.ZERO, false));
        this.connection.send(new ServerboundAttackPacket(this.zombie));
        this.connection.send(ServerboundPunchPacket.INSTANCE);
    }

    private ClientGamePacketListener playListener() {
        return new ListenerProxy<>(ClientGamePacketListener.class, ConnectionProtocol.PLAY, this.report)
            .<ClientboundKeepAlivePacket>on("handleKeepAlive", packet -> this.connection.send(new ServerboundKeepAlivePacket(packet.getId())))
            .<ClientboundPingPacket>on("handlePing", packet -> this.connection.send(new ServerboundPongPacket(packet.getId())))
            .on("handleLogin", packet -> this.connection.send(new ServerboundPlayerLoadedPacket()))
            .<ClientboundPlayerPositionPacket>on("handleMovePlayer", packet -> this.connection.send(new ServerboundAcceptTeleportationPacket(packet.id(), packet.change().position().x, packet.change().position().y, packet.change().position().z, packet.change().yRot(), packet.change().xRot())))
            .<ClientboundLevelChunkWithLightPacket>on("handleLevelChunkWithLight", packet -> this.chunks.check(packet))
            .<ClientboundAddEntityPacket>on("handleAddEntity", packet -> {
                if (packet.getType() == EntityTypes.ZOMBIE)
                    this.zombie = packet.getId();
            })
            .<ClientboundContainerSetSlotPacket>on("handleContainerSetSlot", packet -> System.out.println("[harness] slot " + packet.getSlot() + " " + packet.getItem() + " " + packet.getItem().getComponentsPatch()))
            .<ClientboundChunkBatchFinishedPacket>on("handleChunkBatchFinished", packet -> this.connection.send(new ServerboundChunkBatchReceivedPacket(CHUNKS_PER_TICK)))
            .create();
    }
}
