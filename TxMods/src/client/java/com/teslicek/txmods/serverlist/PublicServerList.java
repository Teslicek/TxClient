package com.teslicek.txmods.serverlist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Util;
import net.minecraft.util.thread.ConsecutiveExecutor;

public final class PublicServerList extends ServerList {

    private static final ConsecutiveExecutor IO_EXECUTOR = new ConsecutiveExecutor(Util.backgroundExecutor(), "txmods-public-servers-io");

    private final Path file;

    private boolean dirty;

    public PublicServerList(Minecraft minecraft, Path file) {
        super(minecraft);
        this.file = file;
    }

    public boolean exists() {
        return Files.exists(this.file);
    }

    @Override
    public void load() {
        if (this.size() != 0)
            throw new IllegalStateException("Public server list loaded twice");

        try {
            CompoundTag tag = NbtIo.read(this.file);

            if (tag == null)
                throw new IllegalStateException("Public server list file is empty: " + this.file);

            for (Tag server : tag.getListOrEmpty("servers"))
                this.add(ServerData.read((CompoundTag) server), false);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read public server list " + this.file, exception);
        }
    }

    @Override
    public void save() {
        this.dirty = true;
    }

    public void flush() {
        if (!this.dirty)
            return;

        this.dirty = false;

        ListTag servers = new ListTag();

        for (int index = 0; index < this.size(); index ++)
            servers.add(this.get(index).write());

        CompoundTag tag = new CompoundTag();

        tag.put("servers", servers);
        IO_EXECUTOR.schedule(() -> this.write(tag));
    }

    private void write(CompoundTag tag) {
        try {
            Path directory = this.file.getParent();
            Path temporary = Files.createTempFile(directory, "servers_public", ".dat");

            NbtIo.write(tag, temporary);
            Util.safeReplaceFile(this.file, temporary, directory.resolve(this.file.getFileName() + "_old"));
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to write public server list " + this.file, exception);
        }
    }
}
