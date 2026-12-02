package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.jspecify.annotations.Nullable;

public interface ModelPartTree {

    void txoptimizations$renderFrom(PoseStack.Pose pose, VertexConsumer buffer, @Nullable GpuCubeDraw draw, @Nullable ModelReplay replay, int lightCoords, int overlayCoords, int color);

    void txoptimizations$renderInto(PoseStack.Pose pose, GpuCubeBatch batch, ModelReplay replay, int generation, int lightCoords, int overlayCoords, int color);

    int txoptimizations$splitWeight();
}
