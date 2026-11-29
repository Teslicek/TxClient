package com.teslicek.txoptimizations;

import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.AbstractPackMetadataResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.apache.commons.io.IOUtils;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

public class FastFilePackResources extends AbstractPackMetadataResources implements PackResources {

    public static final Logger LOGGER = LogUtils.getLogger();

    private ZipEntry[] sortedEntries = new ZipEntry[0];
    private Map<String, Set<String>> namespaces = new HashMap<>();
    private ZipFile zipFile;
    private final List<String> prefixStack;
    private final Set<String> overlays;
    private volatile boolean fileTreeIndexed;

    public FastFilePackResources(PackLocationInfo packLocationInfo, ZipFile zipFile, List<String> overlays) {
        super(packLocationInfo);
        this.zipFile = zipFile;
        this.overlays = new HashSet<>(overlays);
        this.prefixStack = new ArrayList<>(overlays.size() + 1);

        for (int i = overlays.size() - 1; i >= 0; i--)
            this.prefixStack.add(overlays.get(i) + "/");

        this.prefixStack.add("");
    }

    private void ensureFileTree() {
        if (this.fileTreeIndexed)
            return;

        synchronized (this) {
            if (this.fileTreeIndexed)
                return;

            if (this.zipFile == null) {
                this.fileTreeIndexed = true;

                return;
            }

            ArrayList<ZipEntry>             files   = new ArrayList<>(8192);
            Enumeration<? extends ZipEntry> entries = this.zipFile.entries();

            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String   path  = entry.getName();

                if (entry.isDirectory()) {
                    this.indexNamespace(path.substring(0, path.length() - 1));
                    continue;
                }

                this.indexNamespace(path);
                files.add(entry);
            }

            files.sort(Comparator.comparing(ZipEntry::getName));

            this.sortedEntries   = files.toArray(new ZipEntry[0]);
            this.fileTreeIndexed = true;
        }
    }

    private void indexNamespace(String path) {
        int s0 = path.indexOf('/');

        if (s0 < 1)
            return;

        String first = path.substring(0, s0);
        boolean firstIsOverlay = this.overlays.contains(first);

        String dirFolder;
        int nsLeft;
        int nsRight;

        if (firstIsOverlay) {
            int s1 = path.indexOf('/', s0 + 1);

            if (s1 <= s0 + 1)
                return;

            dirFolder = path.substring(s0 + 1, s1);
            int s2 = path.indexOf('/', s1 + 1);

            if (s2 <= s1 + 1)
                return;

            nsLeft = s1 + 1;
            nsRight = s2;
        } else {
            dirFolder = first;
            int s1 = path.indexOf('/', s0 + 1);

            if (s1 <= s0 + 1)
                return;

            nsLeft = s0 + 1;
            nsRight = s1;
        }

        String namespace = path.substring(nsLeft, nsRight);

        if (!Identifier.isValidNamespace(namespace)) {
            LOGGER.warn("Non [a-z0-9_.-] character in namespace {} in pack {}, ignoring", namespace, this.zipFile);
            return;
        }

        this.namespaces.computeIfAbsent(dirFolder, s -> new HashSet<>()).add(namespace);
    }

    @Override
    @Nullable
    public IoSupplier<InputStream> getRootResource(String... parts) {
        return this.getResource(String.join("/", parts));
    }

    @Override
    @Nullable
    public IoSupplier<InputStream> getResource(PackType packType, Identifier resourceLocation) {
        for (String prefix : this.prefixStack) {
            IoSupplier<InputStream> supplier = this.getResource(prefix + packType.getDirectory() + "/" + resourceLocation.getNamespace() + "/" + resourceLocation.getPath());

            if (supplier != null)
                return supplier;
        }

        return null;
    }

    @Nullable
    private IoSupplier<InputStream> getResource(String path) {
        if (this.zipFile == null)
            return null;

        ZipEntry entry = this.zipFile.getEntry(path);

        if (entry == null)
            return null;

        return IoSupplier.create(this.zipFile, entry);
    }

    @Override
    public void listResources(PackType packType, String namespace, String path, ResourceOutput resourceOutput) {
        this.ensureFileTree();

        String folder = packType.getDirectory() + "/" + namespace + "/";

        if (this.prefixStack.size() == 1) {
            this.listRange(this.prefixStack.getFirst() + folder, namespace, path, resourceOutput);

            return;
        }

        HashMap<Identifier, IoSupplier<InputStream>> scratch = HashMap.newHashMap(2048);

        for (String prefix : this.prefixStack)
            this.listRange(prefix + folder, namespace, path, scratch::putIfAbsent);

        scratch.forEach(resourceOutput);
    }

    private void listRange(String namespacePrefix, String namespace, String path, BiConsumer<Identifier, IoSupplier<InputStream>> output) {
        ZipEntry[] entries   = this.sortedEntries;
        String     dirPrefix = namespacePrefix + path + "/";
        int        from      = lowerBound(entries, dirPrefix);
        int        to        = lowerBound(entries, dirPrefix + Character.MAX_VALUE);

        for (int i = from; i < to; i ++) {
            ZipEntry   entry    = entries[i];
            String     rlPath   = entry.getName().substring(namespacePrefix.length());
            Identifier location = Identifier.tryBuild(namespace, rlPath);

            if (location == null) {
                LOGGER.warn("Invalid path in datapack: {}:{}, ignoring", namespace, rlPath);
                continue;
            }

            output.accept(location, IoSupplier.create(this.zipFile, entry));
        }
    }

    private static int lowerBound(ZipEntry[] sorted, String key) {
        int low  = 0;
        int high = sorted.length;

        while (low < high) {
            int middle = (low + high) >>> 1;

            if (sorted[middle].getName().compareTo(key) < 0)
                low = middle + 1;
            else
                high = middle;
        }

        return low;
    }

    @Override
    public Set<String> getNamespaces(PackType packType) {
        this.ensureFileTree();

        Map<String, Set<String>> map = this.namespaces;

        if (map == null)
            return Set.of();

        return map.getOrDefault(packType.getDirectory(), Collections.emptySet());
    }

    @Override
    public void close() {
        if (this.zipFile == null)
            return;

        IOUtils.closeQuietly(this.zipFile);
        this.zipFile = null;
        this.namespaces = null;
        this.sortedEntries = new ZipEntry[0];
        this.fileTreeIndexed = false;
    }
}
