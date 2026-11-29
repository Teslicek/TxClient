package com.teslicek.txmods.modlist;

import com.mojang.logging.LogUtils;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class ModCatalog {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static @Nullable ModCatalog instance;

    private final Map<String, ModInfo>        mods     = new LinkedHashMap<>();
    private final Map<String, ModInfo>        roots    = new LinkedHashMap<>();
    private final Map<ModInfo, List<ModInfo>> children = new LinkedHashMap<>();
    private final Set<ModInfo>                nested   = new HashSet<>();

    private ModCatalog() {
        for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
            ModInfo mod = new ModInfo(container);

            this.mods.put(mod.id(), mod);
        }

        for (ModInfo mod : this.mods.values()) {
            ModInfo ancestor = this.topAncestor(mod);

            if (ancestor == null) {
                this.roots.put(mod.id(), mod);

                continue;
            }

            this.children.computeIfAbsent(ancestor, key -> new ArrayList<>()).add(mod);
            this.nested.add(mod);
        }
    }

    public static ModCatalog get() {
        if (instance == null)
            instance = new ModCatalog();

        return instance;
    }

    public Collection<ModInfo> mods() {
        return this.mods.values();
    }

    public Collection<ModInfo> roots() {
        return this.roots.values();
    }

    public List<ModInfo> children(ModInfo parent) {
        return this.children.getOrDefault(parent, List.of());
    }

    public boolean isParent(ModInfo mod) {
        return this.children.containsKey(mod);
    }

    public boolean isChild(ModInfo mod) {
        return this.nested.contains(mod);
    }

    public String displayedCount() {
        return NumberFormat.getInstance().format(this.mods.size());
    }

    private @Nullable ModInfo topAncestor(ModInfo mod) {
        String      parentId = mod.parent();
        ModInfo     ancestor = null;
        Set<String> visited  = new HashSet<>();

        while (parentId != null) {
            ancestor = this.mods.get(parentId);

            if (ancestor == null)
                return null;

            parentId = ancestor.parent();

            if (parentId != null && !visited.add(parentId)) {
                LOGGER.warn("Mods contain each other as parents: {}", visited);

                return null;
            }
        }

        return ancestor;
    }
}
