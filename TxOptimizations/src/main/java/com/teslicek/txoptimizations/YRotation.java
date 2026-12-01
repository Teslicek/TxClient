package com.teslicek.txoptimizations;

import org.joml.Math;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class YRotation {

    private static final int ROTATION_ONLY = Matrix4fc.PROPERTY_AFFINE | Matrix4fc.PROPERTY_ORTHONORMAL;
    private static final int KEPT          = ~(Matrix4fc.PROPERTY_PERSPECTIVE | Matrix4fc.PROPERTY_IDENTITY | Matrix4fc.PROPERTY_TRANSLATION);

    private YRotation() {
    }

    public static void rotate(Matrix4f pose, Matrix3f normal, float angle) {
        float sin = Math.sin(angle);
        float cos = Math.cosFromSin(sin, angle);

        rotate(pose, sin, cos);
        rotate(normal, sin, cos);
    }

    private static void rotate(Matrix4f matrix, float sin, float cos) {
        int properties = matrix.properties();

        if ((properties & Matrix4fc.PROPERTY_IDENTITY) != 0) {
            matrix.set(cos, 0.0F, -sin, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, sin, 0.0F, cos, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F).assume(ROTATION_ONLY);
            return;
        }

        if ((properties & Matrix4fc.PROPERTY_TRANSLATION) != 0) {
            matrix.set(cos, 0.0F, -sin, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, sin, 0.0F, cos, 0.0F, matrix.m30(), matrix.m31(), matrix.m32(), 1.0F).assume(ROTATION_ONLY);
            return;
        }

        float m00 = matrix.m00();
        float m01 = matrix.m01();
        float m02 = matrix.m02();
        float m03 = matrix.m03();
        float m20 = matrix.m20();
        float m21 = matrix.m21();
        float m22 = matrix.m22();
        float m23 = matrix.m23();

        matrix.m00(Math.fma(m00, cos, m20 * -sin)).m01(Math.fma(m01, cos, m21 * -sin)).m02(Math.fma(m02, cos, m22 * -sin)).m03(Math.fma(m03, cos, m23 * -sin));
        matrix.m20(Math.fma(m00, sin, m20 * cos)).m21(Math.fma(m01, sin, m21 * cos)).m22(Math.fma(m02, sin, m22 * cos)).m23(Math.fma(m03, sin, m23 * cos));
        matrix.assume(properties & KEPT);
    }

    private static void rotate(Matrix3f matrix, float sin, float cos) {
        float m00 = matrix.m00;
        float m01 = matrix.m01;
        float m02 = matrix.m02;

        matrix.m00 = m00 * cos + matrix.m20 * -sin;
        matrix.m01 = m01 * cos + matrix.m21 * -sin;
        matrix.m02 = m02 * cos + matrix.m22 * -sin;
        matrix.m20 = m00 * sin + matrix.m20 * cos;
        matrix.m21 = m01 * sin + matrix.m21 * cos;
        matrix.m22 = m02 * sin + matrix.m22 * cos;
    }
}
