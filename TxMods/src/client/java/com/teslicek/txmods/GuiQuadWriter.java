package com.teslicek.txmods;

import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

public interface GuiQuadWriter {

    void txmods$addGuiQuad(Matrix3x2fc pose, Vector2f corner, float x0, float y0, float x1, float y1, float u0, float u1, float v0, float v1, int color);
}
