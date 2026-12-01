package com.teslicek.txoptimizations;

import it.unimi.dsi.fastutil.HashCommon;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;

public final class DrawScratch {

    public static final int NOT_FOUND = -1;

    private static final int INITIAL_CAPACITY = 64;

    private RenderType[]              typeKeys    = new RenderType[INITIAL_CAPACITY];
    private StagedVertexBuffer.Draw[] typeDraws   = new StagedVertexBuffer.Draw[INITIAL_CAPACITY];
    private int[]                     typeStamps  = new int[INITIAL_CAPACITY];
    private PreparedRenderType[]      indexKeys   = new PreparedRenderType[INITIAL_CAPACITY];
    private int[]                     indexValues = new int[INITIAL_CAPACITY];
    private int[]                     indexStamps = new int[INITIAL_CAPACITY];
    private int                       stamp       = 1;
    private Object                    owner;
    private boolean                   indexed;
    private int                       typeSize;
    private int                       indexSize;

    public void claim(Object group) {
        if (this.owner == group)
            return;

        this.owner     = group;
        this.indexed   = false;
        this.typeSize  = 0;
        this.indexSize = 0;
        this.stamp ++;

        if (this.stamp != 0)
            return;

        Arrays.fill(this.typeStamps, 0);
        Arrays.fill(this.indexStamps, 0);
        this.stamp = 1;
    }

    public StagedVertexBuffer.Draw draw(RenderType type) {
        int mask = this.typeKeys.length - 1;

        for (int slot = HashCommon.mix(System.identityHashCode(type)) & mask; this.typeStamps[slot] == this.stamp; slot = slot + 1 & mask) {
            if (this.typeKeys[slot] == type)
                return this.typeDraws[slot];
        }

        return null;
    }

    public void putDraw(RenderType type, StagedVertexBuffer.Draw draw) {
        if ((this.typeSize + 1) * 2 > this.typeKeys.length)
            this.growTypes();

        int mask = this.typeKeys.length - 1;
        int slot = HashCommon.mix(System.identityHashCode(type)) & mask;

        while (this.typeStamps[slot] == this.stamp) {
            if (this.typeKeys[slot] == type)
                throw new IllegalStateException("The draw of " + type + " was stored twice in one group");

            slot = slot + 1 & mask;
        }

        this.typeKeys[slot]   = type;
        this.typeDraws[slot]  = draw;
        this.typeStamps[slot] = this.stamp;
        this.typeSize ++;
    }

    public boolean indexed() {
        return this.indexed;
    }

    public void index(List<PreparedRenderType> types) {
        if (this.indexed)
            throw new IllegalStateException("The prepared render types of this group were already indexed");

        this.indexed = true;

        for (int position = 0; position < types.size(); position ++)
            this.addIndex(types.get(position), position);
    }

    public int position(PreparedRenderType type) {
        int mask = this.indexKeys.length - 1;

        for (int slot = HashCommon.mix(type.hashCode()) & mask; this.indexStamps[slot] == this.stamp; slot = slot + 1 & mask) {
            if (this.indexKeys[slot].equals(type))
                return this.indexValues[slot];
        }

        return NOT_FOUND;
    }

    public void addIndex(PreparedRenderType type, int position) {
        if ((this.indexSize + 1) * 2 > this.indexKeys.length)
            this.growIndex();

        int mask = this.indexKeys.length - 1;
        int slot = HashCommon.mix(type.hashCode()) & mask;

        while (this.indexStamps[slot] == this.stamp) {
            if (this.indexKeys[slot].equals(type))
                return;

            slot = slot + 1 & mask;
        }

        this.indexKeys[slot]   = type;
        this.indexValues[slot] = position;
        this.indexStamps[slot] = this.stamp;
        this.indexSize ++;
    }

    private void growTypes() {
        RenderType[]              keys   = this.typeKeys;
        StagedVertexBuffer.Draw[] draws  = this.typeDraws;
        int[]                     stamps = this.typeStamps;

        this.typeKeys   = new RenderType[keys.length * 2];
        this.typeDraws  = new StagedVertexBuffer.Draw[keys.length * 2];
        this.typeStamps = new int[keys.length * 2];
        this.typeSize   = 0;

        for (int slot = 0; slot < keys.length; slot ++) {
            if (stamps[slot] == this.stamp)
                this.putDraw(keys[slot], draws[slot]);
        }
    }

    private void growIndex() {
        PreparedRenderType[] keys   = this.indexKeys;
        int[]                values = this.indexValues;
        int[]                stamps = this.indexStamps;

        this.indexKeys   = new PreparedRenderType[keys.length * 2];
        this.indexValues = new int[keys.length * 2];
        this.indexStamps = new int[keys.length * 2];
        this.indexSize   = 0;

        for (int slot = 0; slot < keys.length; slot ++) {
            if (stamps[slot] == this.stamp)
                this.addIndex(keys[slot], values[slot]);
        }
    }
}
