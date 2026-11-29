package com.teslicek.txmods.packs;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.TxModsConfig.ServerPackChoice;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

public final class ServerPacks {

    private static final PackSelectionConfig MOVABLE = new PackSelectionConfig(false, Pack.Position.TOP, false);

    private static final Map<String, ServerPackChoice> PLACED = new HashMap<>();

    private static boolean changed = false;

    private ServerPacks() {
    }

    public static PackSelectionConfig selection(PackSelectionConfig vanilla) {
        return TxModsConfig.enabled(Tweak.SERVER_PACK_CONTROL) ? MOVABLE : vanilla;
    }

    public static boolean movable(Pack pack) {
        return pack.selectionConfig() == MOVABLE;
    }

    public static void place(PackRepository repository, List<Pack> selected, Map<String, Pack> available) {
        if (repository != Minecraft.getInstance().getResourcePackRepository())
            return;

        PLACED.keySet().retainAll(available.keySet());

        List<Pack> arriving = available.values().stream().filter(pack -> movable(pack) && !PLACED.containsKey(pack.getId())).toList();

        for (Pack pack : arriving)
            PLACED.put(pack.getId(), TxModsConfig.serverPack(uuid(pack)));

        arriving.stream()
            .filter(pack -> PLACED.get(pack.getId()).enabled())
            .sorted(Comparator.comparingInt(pack -> PLACED.get(pack.getId()).depth()))
            .forEach(pack -> insert(selected, pack, PLACED.get(pack.getId()).depth()));
    }

    public static void remember(PackRepository repository) {
        if (repository != Minecraft.getInstance().getResourcePackRepository())
            return;

        List<Pack> selected = List.copyOf(repository.getSelectedPacks());

        for (Pack pack : repository.getAvailablePacks()) {
            if (!movable(pack))
                continue;

            ServerPackChoice placed = PLACED.get(pack.getId());

            if (placed == null)
                throw new IllegalStateException("Server pack " + pack.getId() + " is available but was never placed; placed packs: " + PLACED);

            int              index  = selected.indexOf(pack);
            ServerPackChoice choice = index < 0 ? ServerPackChoice.OFF : new ServerPackChoice(true, selected.size() - 1 - index);

            if (choice.equals(placed))
                continue;

            PLACED.put(pack.getId(), choice);
            TxModsConfig.setServerPack(uuid(pack), choice);
            changed = true;
        }
    }

    public static boolean takeChange() {
        boolean taken = changed;

        changed = false;

        return taken;
    }

    private static void insert(List<Pack> selected, Pack pack, int depth) {
        int bottom = 0;

        while (bottom < selected.size() && selected.get(bottom).isFixedPosition())
            bottom ++;

        selected.add(Math.max(bottom, selected.size() - depth), pack);
    }

    private static UUID uuid(Pack pack) {
        String id = pack.getId();

        return UUID.fromString(id.substring(id.lastIndexOf('/') + 1));
    }
}
