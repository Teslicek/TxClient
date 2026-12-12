package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import java.util.Optional;

public final class PipelineCopy {

    private PipelineCopy() {
    }

    public static RenderPipeline.Snippet of(RenderPipeline vanilla, DepthStencilState depth) {
        ColorTargetState[] targets = vanilla.getColorTargetStates().toArray(new ColorTargetState[0]);

        return new RenderPipeline.Snippet(vanilla.getShaders(), Optional.of(vanilla.getShaderDefines()), Optional.of(vanilla.getBindGroupLayouts()), targets, targets.length, Optional.of(depth), Optional.of(vanilla.getPolygonMode()), Optional.of(vanilla.isCull()), vanilla.getVertexFormatBindings().toArray(new VertexFormat[0]), Optional.of(vanilla.getPrimitiveTopology()), vanilla.pushConstantSize());
    }
}
