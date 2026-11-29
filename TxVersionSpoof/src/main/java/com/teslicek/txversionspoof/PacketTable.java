package com.teslicek.txversionspoof;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.List;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.resources.Identifier;

public final class PacketTable {

    private final String                    name;
    private final Identifier[]              legacyTypes;
    private final Object2IntMap<Identifier> legacyIds  = new Object2IntOpenHashMap<>();
    private final Object2IntMap<Identifier> currentIds = new Object2IntOpenHashMap<>();
    private final Identifier[]              currentTypes;

    PacketTable(String name, List<Identifier> legacy, ProtocolInfo.Details current) {
        this.name        = name;
        this.legacyTypes = legacy.toArray(Identifier[]::new);

        this.legacyIds.defaultReturnValue(IdRemap.MISSING);
        this.currentIds.defaultReturnValue(IdRemap.MISSING);

        for (int id = 0; id < this.legacyTypes.length; id ++)
            this.legacyIds.put(this.legacyTypes[id], id);

        current.listPackets((type, id) -> this.currentIds.put(type.id(), id));

        this.currentTypes = new Identifier[this.currentIds.size()];

        this.currentIds.forEach((type, id) -> this.currentTypes[id] = type);
    }

    public Identifier legacyType(int id) {
        if (id < 0 || id >= this.legacyTypes.length)
            throw new IllegalStateException("Unknown " + LegacyVersion.NAME + " " + this.name + " packet id " + id);

        return this.legacyTypes[id];
    }

    public int legacyId(Identifier type) {
        int id = this.legacyIds.getInt(type);

        if (id == IdRemap.MISSING)
            throw new IllegalStateException(LegacyVersion.NAME + " has no " + this.name + " packet " + type);

        return id;
    }

    public Identifier currentType(int id) {
        if (id < 0 || id >= this.currentTypes.length)
            throw new IllegalStateException("Unknown " + this.name + " packet id " + id);

        return this.currentTypes[id];
    }

    public int currentId(Identifier type) {
        int id = this.currentIds.getInt(type);

        if (id == IdRemap.MISSING)
            throw new IllegalStateException("This client has no " + this.name + " packet " + type);

        return id;
    }
}
