package com.teslicek.txoptimizations;

import java.util.List;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.joml.Matrix4f;

public final class SubmitTouch {

    private static int sink;

    private SubmitTouch() {
    }

    public static int model(List<ModelFeatureRenderer.Submit<?>> submits, int index) {
        int size = submits.size();
        int sum  = 0;

        if (index + 3 < size)
            sum += submits.get(index + 3).lightCoords();

        if (index + 2 < size) {
            ModelFeatureRenderer.Submit<?> submit = submits.get(index + 2);

            sum += submit.pose().pose() == null ? 1 : 0;

            if (submit.state() instanceof EntityRenderState state)
                sum += (int) Double.doubleToRawLongBits(state.x);
        }

        if (index + 1 < size)
            sum += matrix(submits.get(index + 1).pose().pose());

        return sum;
    }

    public static int item(List<ItemFeatureRenderer.Submit> submits, int index) {
        int size = submits.size();
        int sum  = 0;

        if (index + 3 < size)
            sum += submits.get(index + 3).lightCoords();

        if (index + 2 < size) {
            ItemFeatureRenderer.Submit submit = submits.get(index + 2);

            sum += submit.pose().pose() == null ? 1 : 0;
            sum += submit.quads().size() + submit.tintLayers().length;
        }

        if (index + 1 < size)
            sum += matrix(submits.get(index + 1).pose().pose());

        return sum;
    }

    public static void publish(int sum) {
        sink += sum;
    }

    private static int matrix(Matrix4f matrix) {
        return Float.floatToRawIntBits(matrix.m00()) ^ Float.floatToRawIntBits(matrix.m33());
    }
}
