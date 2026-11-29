package com.teslicek.txoptimizations;

import java.util.Collection;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.submit.SubmitNode;

public interface TypedFeatureGroups {

    void txoptimizations$acceptTypedGroup(FeatureRendererType<?> featureType, Collection<? extends SubmitNode> submits, boolean strictlyOrdered);
}
