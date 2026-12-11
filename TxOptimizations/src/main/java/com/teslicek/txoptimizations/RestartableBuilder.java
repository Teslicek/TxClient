package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

public interface RestartableBuilder {

    boolean txoptimizations$builds(VertexFormat format, PrimitiveTopology topology);

    void txoptimizations$restart();
}
