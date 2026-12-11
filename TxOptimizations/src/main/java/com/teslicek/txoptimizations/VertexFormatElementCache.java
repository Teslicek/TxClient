package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.VertexFormatElement;

public interface VertexFormatElementCache {

    VertexFormatElement[] txoptimizations$getBufferElements();

    void txoptimizations$setBufferElements(VertexFormatElement[] elements);

    VertexFormatElement txoptimizations$getPositionElement();
}
