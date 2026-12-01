package com.teslicek.txoptimizations;

import java.util.List;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.jspecify.annotations.Nullable;

public final class ItemQuadSplits {

    private static @Nullable ItemQuadSplit current;

    private ItemQuadSplits() {
    }

    public static void begin(ItemQuadSplit split) {
        current = split;
    }

    public static void end() {
        current = null;
    }

    public static List<BakedQuad> translucent(ItemQuads quads) {
        ItemQuadSplit split = current;

        return split != null && split.txoptimizations$splitQuads() == quads ? split.txoptimizations$translucent() : quads.translucent();
    }

    public static List<BakedQuad> solid(ItemQuads quads) {
        ItemQuadSplit split = current;

        return split != null && split.txoptimizations$splitQuads() == quads ? split.txoptimizations$solid() : quads.solid();
    }

    public static boolean isEmpty(List<?> list) {
        ItemQuadSplit split = current;

        if (split == null)
            return list.isEmpty();

        if (list == split.txoptimizations$translucent())
            return !split.txoptimizations$hasTranslucent();

        if (list == split.txoptimizations$solid())
            return !split.txoptimizations$hasSolid();

        return list.isEmpty();
    }
}
