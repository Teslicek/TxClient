package com.teslicek.txoptimizations;

import java.util.List;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;

public interface ItemQuadSplit {

    ItemQuads txoptimizations$splitQuads();

    List<BakedQuad> txoptimizations$translucent();

    List<BakedQuad> txoptimizations$solid();

    boolean txoptimizations$hasTranslucent();

    boolean txoptimizations$hasSolid();
}
