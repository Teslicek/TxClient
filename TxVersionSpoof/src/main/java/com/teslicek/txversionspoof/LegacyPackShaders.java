package com.teslicek.txversionspoof;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class LegacyPackShaders {

    private static final Logger    LOGGER  = LogUtils.getLogger();
    private static final String    SHADERS = "shaders/";
    private static final Set<UUID> SPOOFED = ConcurrentHashMap.newKeySet();

    private LegacyPackShaders() {
    }

    public static void pushed(UUID pack, boolean spoofed) {
        if (spoofed)
            SPOOFED.add(pack);
        else
            SPOOFED.remove(pack);
    }

    public static boolean spoofed(UUID pack) {
        return SPOOFED.contains(pack);
    }

    public static Pack.ResourcesSupplier withoutShaders(PackLocationInfo location, Pack.ResourcesSupplier resources) {
        LOGGER.info("Ignoring the shaders of server pack {}: the server sent it for {}, and 26.3 cannot compile shaders written for that version", location.id(), LegacyVersion.NAME);

        return new ShaderlessSupplier(resources);
    }

    private static boolean shader(Identifier id) {
        return id.getPath().startsWith(SHADERS);
    }

    private record ShaderlessSupplier(Pack.ResourcesSupplier resources) implements Pack.ResourcesSupplier {

        @Override
        public PackMetadataResources openMetadata(PackLocationInfo location) {
            return this.resources.openMetadata(location);
        }

        @Override
        public Stream<PackResources> openResources(PackLocationInfo location, Pack.Metadata metadata) {
            return this.resources.openResources(location, metadata).map(ShaderlessPack::new);
        }
    }

    private record ShaderlessPack(PackResources pack) implements PackResources {

        @Override
        public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier location) {
            return shader(location) ? null : this.pack.getResource(type, location);
        }

        @Override
        public void listResources(PackType type, String namespace, String directory, PackResources.ResourceOutput output) {
            this.pack.listResources(type, namespace, directory, (id, resource) -> {
                if (!shader(id))
                    output.accept(id, resource);
            });
        }

        @Override
        public Set<String> getNamespaces(PackType type) {
            return this.pack.getNamespaces(type);
        }

        @Override
        public PackLocationInfo location() {
            return this.pack.location();
        }

        @Override
        public @Nullable IoSupplier<InputStream> getRootResource(String... path) {
            return this.pack.getRootResource(path);
        }

        @Override
        public <T> @Nullable T getMetadataSection(MetadataSectionType<T> metadataSerializer) throws IOException {
            return this.pack.getMetadataSection(metadataSerializer);
        }

        @Override
        public void close() {
            this.pack.close();
        }
    }
}
