package com.teslicek.txoptimizations.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.stream.Collectors;
import com.sun.management.OperatingSystemMXBean;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.debug.DebugEntrySystemSpecs;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

final class ProfileContext {

    private ProfileContext() {
    }

    static String capture(Minecraft minecraft) {
        return format(snapshot(minecraft));
    }

    static Snapshot snapshot(Minecraft minecraft) {
        ClientLevel level   = minecraft.level;
        Options     options = minecraft.options;
        Object[]    world   = null;

        if (level != null && minecraft.player != null) {
            BlockPos position = minecraft.player.blockPosition();

            world = new Object[] {level.dimension().identifier(), position.getX(), position.getY(), position.getZ(), level.getEntityCount(), level.players().size(), minecraft.particleEngine.countParticles()};
        }

        Object[] debug  = {onOff(minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES)), onOff(minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_BORDERS)), onOff(minecraft.debugEntries.isOverlayVisible())};
        Object[] values = {
            options.renderDistance().get(), options.simulationDistance().get(), options.entityDistanceScaling().get() * 100.0, options.framerateLimit().get(), onOff(options.enableVsync().get()), onOff(options.fullscreen().get()),
            minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(), minecraft.getWindow().getGuiScale(), options.graphicsPreset().get(), options.particles().get(), options.cloudStatus().get(), options.cloudRange().get(), options.weatherRadius().get(),
            onOff(options.improvedTransparency().get()), options.textureFiltering().get(), options.mipmapLevels().get(), options.biomeBlendRadius().get(), onOff(options.entityShadows().get()), options.chunkSectionFadeInTime().get(), options.prioritizeChunkUpdates().get()
        };

        return new Snapshot(Instant.now(), ManagementFactory.getRuntimeMXBean().getUptime(), scene(minecraft), world, debug, values, RenderSystem.getDevice().getDeviceInfo());
    }

    static String format(Snapshot snapshot) {
        StringBuilder context = new StringBuilder();
        DeviceInfo    device  = snapshot.device();
        MemoryUsage   heap    = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();

        context.append("Build: ").append(BuildInfo.describe()).append(System.lineSeparator());
        context.append(String.format(Locale.ROOT, "Captured: %s, game uptime %.1f s%n", OffsetDateTime.ofInstant(snapshot.captured(), ZoneId.systemDefault()), snapshot.uptimeMillis() / 1000.0));
        context.append(String.format(Locale.ROOT, "System: %s %s (%s), CPU %s, %d MB RAM%n", System.getProperty("os.name"), System.getProperty("os.version"), System.getProperty("os.arch"), DebugEntrySystemSpecs.getCpuInfo(), ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getTotalMemorySize() >> 20));
        context.append("Mods: ").append(FabricLoader.getInstance().getAllMods().stream().filter(mod -> mod.getContainingMod().isEmpty()).map(mod -> mod.getMetadata().getId() + " " + mod.getMetadata().getVersion().getFriendlyString()).sorted().collect(Collectors.joining(", "))).append(System.lineSeparator());
        context.append("Scene: ").append(snapshot.scene());

        if (snapshot.world() != null)
            context.append(String.format(Locale.ROOT, ", %s at %d %d %d, %d entities loaded (%d players), particles %s", snapshot.world()));

        context.append(String.format(Locale.ROOT, "%nDebug: hitboxes %s, chunk borders %s, F3 overlay %s%n", snapshot.debug()));
        context.append(String.format(Locale.ROOT, "Options: render distance %d, simulation distance %d, entity distance %.0f%%, frame limit %d, vsync %s, fullscreen %s, window %dx%d, GUI scale %d, graphics %s, particles %s, clouds %s (range %d), weather radius %d, improved transparency %s, texture filtering %s, mipmaps %d, biome blend %d, entity shadows %s, chunk fade %.2f s, chunk updates %s%n", snapshot.options()));
        context.append(String.format(Locale.ROOT, "GPU: %s (%s, %s), driver %s%n", device.name(), device.vendorName(), device.backendName(), device.driverInfo()));
        context.append(String.format(Locale.ROOT, "JVM: %s %s, %d cores, GC %s, heap %d MB used of %d MB committed, %d MB max, flags %s%n",
            System.getProperty("java.vm.name"), Runtime.version(), Runtime.getRuntime().availableProcessors(),
            ManagementFactory.getGarbageCollectorMXBeans().stream().map(GarbageCollectorMXBean::getName).collect(Collectors.joining(", ")),
            heap.getUsed() >> 20, heap.getCommitted() >> 20, heap.getMax() >> 20,
            ManagementFactory.getRuntimeMXBean().getInputArguments().stream().filter(argument -> argument.startsWith("-X")).collect(Collectors.joining(" "))));

        return context.toString();
    }

    record Snapshot(Instant captured, long uptimeMillis, String scene, Object @Nullable [] world, Object[] debug, Object[] options, DeviceInfo device) {
    }

    private static String scene(Minecraft minecraft) {
        ServerData server = minecraft.getCurrentServer();

        if (minecraft.getSingleplayerServer() != null)
            return "singleplayer world " + minecraft.getSingleplayerServer().getWorldData().getLevelName();

        if (server != null)
            return "server " + server.name + " (" + server.ip + ")";

        return "no world";
    }

    private static String onOff(boolean value) {
        return value ? "on" : "off";
    }
}
