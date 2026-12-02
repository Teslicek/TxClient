package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix3fc;
import org.joml.Matrix4fc;

public final class PoseBits {

    private PoseBits() {
    }

    public static boolean same(PoseStack.Pose first, PoseStack.Pose second) {
        return first == second || first.trustedNormals == second.trustedNormals && same(first.pose(), second.pose()) && same(first.normal(), second.normal());
    }

    public static boolean same(Matrix4fc first, Matrix4fc second) {
        if (first.properties() != second.properties() || Float.floatToRawIntBits(first.m30()) != Float.floatToRawIntBits(second.m30()) || Float.floatToRawIntBits(first.m31()) != Float.floatToRawIntBits(second.m31()) || Float.floatToRawIntBits(first.m32()) != Float.floatToRawIntBits(second.m32()))
            return false;

        return (Float.floatToRawIntBits(first.m00()) ^ Float.floatToRawIntBits(second.m00()) | Float.floatToRawIntBits(first.m01()) ^ Float.floatToRawIntBits(second.m01()) | Float.floatToRawIntBits(first.m02()) ^ Float.floatToRawIntBits(second.m02()) | Float.floatToRawIntBits(first.m03()) ^ Float.floatToRawIntBits(second.m03())
            | Float.floatToRawIntBits(first.m10()) ^ Float.floatToRawIntBits(second.m10()) | Float.floatToRawIntBits(first.m11()) ^ Float.floatToRawIntBits(second.m11()) | Float.floatToRawIntBits(first.m12()) ^ Float.floatToRawIntBits(second.m12()) | Float.floatToRawIntBits(first.m13()) ^ Float.floatToRawIntBits(second.m13())
            | Float.floatToRawIntBits(first.m20()) ^ Float.floatToRawIntBits(second.m20()) | Float.floatToRawIntBits(first.m21()) ^ Float.floatToRawIntBits(second.m21()) | Float.floatToRawIntBits(first.m22()) ^ Float.floatToRawIntBits(second.m22()) | Float.floatToRawIntBits(first.m23()) ^ Float.floatToRawIntBits(second.m23())
            | Float.floatToRawIntBits(first.m30()) ^ Float.floatToRawIntBits(second.m30()) | Float.floatToRawIntBits(first.m31()) ^ Float.floatToRawIntBits(second.m31()) | Float.floatToRawIntBits(first.m32()) ^ Float.floatToRawIntBits(second.m32()) | Float.floatToRawIntBits(first.m33()) ^ Float.floatToRawIntBits(second.m33())) == 0;
    }

    public static boolean same(Matrix3fc first, Matrix3fc second) {
        return (Float.floatToRawIntBits(first.m00()) ^ Float.floatToRawIntBits(second.m00()) | Float.floatToRawIntBits(first.m01()) ^ Float.floatToRawIntBits(second.m01()) | Float.floatToRawIntBits(first.m02()) ^ Float.floatToRawIntBits(second.m02())
            | Float.floatToRawIntBits(first.m10()) ^ Float.floatToRawIntBits(second.m10()) | Float.floatToRawIntBits(first.m11()) ^ Float.floatToRawIntBits(second.m11()) | Float.floatToRawIntBits(first.m12()) ^ Float.floatToRawIntBits(second.m12())
            | Float.floatToRawIntBits(first.m20()) ^ Float.floatToRawIntBits(second.m20()) | Float.floatToRawIntBits(first.m21()) ^ Float.floatToRawIntBits(second.m21()) | Float.floatToRawIntBits(first.m22()) ^ Float.floatToRawIntBits(second.m22())) == 0;
    }
}
