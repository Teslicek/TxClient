package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.joml.Math;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryUtil;

public final class PaintingVertices {

    private static final float EDGE  = 0.03125F;
    private static final int   WHITE = -1;

    private PaintingVertices() {
    }

    public static boolean tryWrite(PoseStack.Pose pose, VertexConsumer buffer, int[] lightCoordsMap, int width, int height, TextureAtlasSprite front, TextureAtlasSprite back) {
        if (!NormalCache.usable() || !(buffer instanceof DirectVertexBuffer direct) || direct.txoptimizations$format() != DefaultVertexFormat.ENTITY)
            return false;

        long pointer = direct.txoptimizations$tryReserveVertices(DefaultVertexFormat.ENTITY, 8 * width * height + 8 * width + 8 * height);

        if (pointer == MemoryUtil.NULL)
            return false;

        NormalCache.select(pose);

        Matrix4fc matrix = pose.pose();
        int       north  = NormalCache.packed(pose, Direction.NORTH);
        int       south  = NormalCache.packed(pose, Direction.SOUTH);
        int       up     = NormalCache.packed(pose, Direction.UP);
        int       down   = NormalCache.packed(pose, Direction.DOWN);
        int       west   = NormalCache.packed(pose, Direction.WEST);
        int       east   = NormalCache.packed(pose, Direction.EAST);

        float  offsetX     = -width / 2.0F;
        float  offsetY     = -height / 2.0F;
        float  backU0      = back.getU0();
        float  backU1      = back.getU1();
        float  backV0      = back.getV0();
        float  backV1      = back.getV1();
        float  topBottomU0 = back.getU0();
        float  topBottomU1 = back.getU1();
        float  topBottomV0 = back.getV0();
        float  topBottomV1 = back.getV(0.0625F);
        float  leftRightU0 = back.getU0();
        float  leftRightU1 = back.getU(0.0625F);
        float  leftRightV0 = back.getV0();
        float  leftRightV1 = back.getV1();
        double deltaU      = 1.0 / width;
        double deltaV      = 1.0 / height;
        long   at          = pointer;

        for (int segmentX = 0; segmentX < width; segmentX ++) {
            for (int segmentY = 0; segmentY < height; segmentY ++) {
                float x0      = offsetX + (segmentX + 1);
                float x1      = offsetX + segmentX;
                float y0      = offsetY + (segmentY + 1);
                float y1      = offsetY + segmentY;
                int   light   = lightCoordsMap[segmentX + segmentY * width];
                float frontU0 = front.getU((float) (deltaU * (width - segmentX)));
                float frontU1 = front.getU((float) (deltaU * (width - (segmentX + 1))));
                float frontV0 = front.getV((float) (deltaV * (height - segmentY)));
                float frontV1 = front.getV((float) (deltaV * (height - (segmentY + 1))));

                at = put(at, matrix, x0, y1, frontU1, frontV0, -EDGE, light, north);
                at = put(at, matrix, x1, y1, frontU0, frontV0, -EDGE, light, north);
                at = put(at, matrix, x1, y0, frontU0, frontV1, -EDGE, light, north);
                at = put(at, matrix, x0, y0, frontU1, frontV1, -EDGE, light, north);
                at = put(at, matrix, x0, y0, backU1, backV0, EDGE, light, south);
                at = put(at, matrix, x1, y0, backU0, backV0, EDGE, light, south);
                at = put(at, matrix, x1, y1, backU0, backV1, EDGE, light, south);
                at = put(at, matrix, x0, y1, backU1, backV1, EDGE, light, south);

                if (segmentY == height - 1) {
                    at = put(at, matrix, x0, y0, topBottomU0, topBottomV0, -EDGE, light, up);
                    at = put(at, matrix, x1, y0, topBottomU1, topBottomV0, -EDGE, light, up);
                    at = put(at, matrix, x1, y0, topBottomU1, topBottomV1, EDGE, light, up);
                    at = put(at, matrix, x0, y0, topBottomU0, topBottomV1, EDGE, light, up);
                }

                if (segmentY == 0) {
                    at = put(at, matrix, x0, y1, topBottomU0, topBottomV0, EDGE, light, down);
                    at = put(at, matrix, x1, y1, topBottomU1, topBottomV0, EDGE, light, down);
                    at = put(at, matrix, x1, y1, topBottomU1, topBottomV1, -EDGE, light, down);
                    at = put(at, matrix, x0, y1, topBottomU0, topBottomV1, -EDGE, light, down);
                }

                if (segmentX == width - 1) {
                    at = put(at, matrix, x0, y0, leftRightU1, leftRightV0, EDGE, light, west);
                    at = put(at, matrix, x0, y1, leftRightU1, leftRightV1, EDGE, light, west);
                    at = put(at, matrix, x0, y1, leftRightU0, leftRightV1, -EDGE, light, west);
                    at = put(at, matrix, x0, y0, leftRightU0, leftRightV0, -EDGE, light, west);
                }

                if (segmentX == 0) {
                    at = put(at, matrix, x1, y0, leftRightU1, leftRightV0, -EDGE, light, east);
                    at = put(at, matrix, x1, y1, leftRightU1, leftRightV1, -EDGE, light, east);
                    at = put(at, matrix, x1, y1, leftRightU0, leftRightV1, EDGE, light, east);
                    at = put(at, matrix, x1, y0, leftRightU0, leftRightV0, EDGE, light, east);
                }
            }
        }

        return true;
    }

    private static long put(long at, Matrix4fc matrix, float x, float y, float u, float v, float z, int light, int normal) {
        int properties = matrix.properties();

        if ((properties & Matrix4fc.PROPERTY_IDENTITY) != 0)
            VertexBytes.putEntity(at, x, y, z, WHITE, u, v, OverlayTexture.NO_OVERLAY, light, normal);
        else if ((properties & Matrix4fc.PROPERTY_TRANSLATION) != 0)
            VertexBytes.putEntity(at, x + matrix.m30(), y + matrix.m31(), z + matrix.m32(), WHITE, u, v, OverlayTexture.NO_OVERLAY, light, normal);
        else
            VertexBytes.putEntity(at, Math.fma(matrix.m00(), x, Math.fma(matrix.m10(), y, Math.fma(matrix.m20(), z, matrix.m30()))), Math.fma(matrix.m01(), x, Math.fma(matrix.m11(), y, Math.fma(matrix.m21(), z, matrix.m31()))), Math.fma(matrix.m02(), x, Math.fma(matrix.m12(), y, Math.fma(matrix.m22(), z, matrix.m32()))), WHITE, u, v, OverlayTexture.NO_OVERLAY, light, normal);

        return at + VertexBytes.ENTITY_STRIDE;
    }
}
