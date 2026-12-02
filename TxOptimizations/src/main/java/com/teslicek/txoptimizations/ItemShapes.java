package com.teslicek.txoptimizations;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;

public record ItemShapes(List<BakedQuad> quads, int generation, int[] shapes, int[] starts, RenderType[] renderTypes, RenderType[] glintRenderTypes, int[] tints, int[] emissions) {

    public static ItemShapes of(List<BakedQuad> quads) {
        ItemShapesSlot slot = (ItemShapesSlot) (Object) quads.getFirst();
        ItemShapes     memo = slot.txoptimizations$itemShapes();

        if (memo != null && memo.generation == GpuCubes.generation() && (memo.quads == quads || sameQuads(memo.quads, quads)))
            return memo;

        memo = read(quads);
        slot.txoptimizations$setItemShapes(memo);

        return memo;
    }

    private static boolean sameQuads(List<BakedQuad> kept, List<BakedQuad> quads) {
        int size = quads.size();

        if (kept.size() != size)
            return false;

        for (int index = 0; index < size; index ++) {
            if (kept.get(index) != quads.get(index))
                return false;
        }

        return true;
    }

    private static ItemShapes read(List<BakedQuad> quads) {
        int[]                        shapes    = new int[quads.size()];
        List<BakedQuad.MaterialInfo> materials = new ArrayList<>();
        List<Integer>                starts    = new ArrayList<>();

        for (int index = 0; index < shapes.length; index ++) {
            BakedQuad quad = quads.get(index);

            shapes[index] = ((GpuCube) (Object) quad).txoptimizations$gpuIndex();

            if (materials.isEmpty() || materials.getLast() != quad.materialInfo()) {
                materials.add(quad.materialInfo());
                starts.add(index);
            }
        }

        int          count            = materials.size();
        int[]        segmentStarts    = new int[count + 1];
        RenderType[] renderTypes      = new RenderType[count];
        RenderType[] glintRenderTypes = new RenderType[count];
        int[]        tints            = new int[count];
        int[]        emissions        = new int[count];

        for (int segment = 0; segment < count; segment ++) {
            BakedQuad.MaterialInfo material = materials.get(segment);

            segmentStarts[segment]    = starts.get(segment);
            renderTypes[segment]      = material.itemRenderType();
            glintRenderTypes[segment] = material.itemGlintRenderType();
            tints[segment]            = material.isTinted() ? material.tintIndex() : -1;
            emissions[segment]        = material.lightEmission();
        }

        segmentStarts[count] = shapes.length;

        return new ItemShapes(quads, GpuCubes.generation(), shapes, segmentStarts, renderTypes, glintRenderTypes, tints, emissions);
    }
}
