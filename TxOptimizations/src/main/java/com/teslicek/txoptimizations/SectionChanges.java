package com.teslicek.txoptimizations;

import net.minecraft.client.Minecraft;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.core.SectionPos;
import org.jspecify.annotations.Nullable;

public interface SectionChanges {

    int txoptimizations$changes();

    void txoptimizations$change();

    static SectionUpdateTracker.@Nullable SectionDirtyState state(long sectionNode) {
        SectionUpdateTracker tracker = Minecraft.getInstance().levelExtractor.sectionUpdateTracker;

        if (tracker == null)
            return null;

        SectionUpdateTracker.SectionDirtyState state = tracker.getDirtyState(sectionNode);

        if (state == null || state.getSectionNode() != sectionNode)
            return null;

        return state;
    }

    static void columnChanged(int chunkX, int chunkZ, int minSectionY, int maxSectionY) {
        for (int sectionY = minSectionY; sectionY <= maxSectionY; sectionY ++) {
            SectionUpdateTracker.SectionDirtyState state = state(SectionPos.asLong(chunkX, sectionY, chunkZ));

            if (state != null)
                ((SectionChanges) state).txoptimizations$change();
        }
    }
}
