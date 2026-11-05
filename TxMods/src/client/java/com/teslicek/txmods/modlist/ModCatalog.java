package com.teslicek.txmods.modlist;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.jspecify.annotations.Nullable;

public final class ModCatalog {

    private static @Nullable ModCatalog instance;

    private final List<ModInfo> mods = new ArrayList<>();

    private ModCatalog() {
        for (ModContainer container : FabricLoader.getInstance().getAllMods())
            this.mods.add(new ModInfo(container));
    }

    public static ModCatalog get() {
        if (instance == null)
            instance = new ModCatalog();

        return instance;
    }

    public List<ModInfo> mods() {
        return this.mods;
    }

    public String displayedCount() {
        return NumberFormat.getInstance().format(this.mods.size());
    }
}
