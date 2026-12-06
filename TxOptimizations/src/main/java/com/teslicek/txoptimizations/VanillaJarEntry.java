package com.teslicek.txoptimizations;

import com.teslicek.txoptimizations.mixin.ResourceStreamAccessor;
import com.teslicek.txoptimizations.mixin.VanillaPackResourcesBuilderAccessor;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

public record VanillaJarEntry(Path path) implements IoSupplier<InputStream> {

    private static final @Nullable FileSystem JAR_FILE_SYSTEM = jarFileSystem();
    private static final Map<Path, byte[]>    CONTENTS        = new ConcurrentHashMap<>();

    @Override
    public InputStream get() throws IOException {
        return Files.newInputStream(this.path);
    }

    private InputStream openRemembered() throws IOException {
        byte[] content = CONTENTS.get(this.path);

        if (content == null || !this.path.getFileSystem().isOpen())
            return new RecordingInputStream(Files.newInputStream(this.path), this.path);

        return new ByteArrayInputStream(content);
    }

    public static boolean isVanillaJarPath(Path path) {
        return path.getFileSystem() == JAR_FILE_SYSTEM;
    }

    public static void rememberContent(Resource resource) {
        ResourceStreamAccessor accessor = (ResourceStreamAccessor) resource;

        if (accessor.txoptimizations$streamSupplier() instanceof VanillaJarEntry entry)
            accessor.txoptimizations$setStreamSupplier(entry::openRemembered);
    }

    private static @Nullable FileSystem jarFileSystem() {
        Path root = VanillaPackResourcesBuilderAccessor.txoptimizations$rootDirByType().get(PackType.SERVER_DATA);

        if (root == null || root.getFileSystem().provider() != Util.ZIP_FILE_SYSTEM_PROVIDER)
            return null;

        return root.getFileSystem();
    }

    private static final class RecordingInputStream extends FilterInputStream {

        private final Path                  path;
        private final ByteArrayOutputStream copy   = new ByteArrayOutputStream();
        private boolean                     intact = true;

        private RecordingInputStream(InputStream in, Path path) {
            super(in);
            this.path = path;
        }

        @Override
        public int read() throws IOException {
            int value = this.track(this.in::read);

            if (value >= 0)
                this.copy.write(value);

            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int count = this.track(() -> this.in.read(buffer, offset, length));

            if (count > 0)
                this.copy.write(buffer, offset, count);

            return count;
        }

        @Override
        public long skip(long count) throws IOException {
            this.intact = false;

            return super.skip(count);
        }

        @Override
        public void reset() throws IOException {
            this.intact = false;
            super.reset();
        }

        private int track(IoSupplier<Integer> read) throws IOException {
            int result;

            try {
                result = read.get();
            } catch (IOException | RuntimeException e) {
                this.intact = false;

                throw e;
            }

            if (result < 0 && this.intact) {
                this.intact = false;
                CONTENTS.putIfAbsent(this.path, this.copy.toByteArray());
            }

            return result;
        }
    }
}
