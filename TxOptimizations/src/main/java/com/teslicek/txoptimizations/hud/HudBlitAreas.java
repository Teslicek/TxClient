package com.teslicek.txoptimizations.hud;

import net.minecraft.client.gui.navigation.ScreenRectangle;

record HudBlitAreas(float[] edges, ScreenRectangle bounds) {

    static final int          EDGES = 4;
    static final HudBlitAreas EMPTY = new HudBlitAreas(new float[0], ScreenRectangle.empty());

    static HudBlitAreas of(float[] edges) {
        if (edges.length % EDGES != 0)
            throw new IllegalStateException("HUD blit edges do not form whole areas: " + edges.length);

        if (edges.length == 0)
            return EMPTY;

        float left   = Float.MAX_VALUE;
        float top    = Float.MAX_VALUE;
        float right  = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;

        for (int index = 0; index < edges.length; index += EDGES) {
            left   = Math.min(left, edges[index]);
            top    = Math.min(top, edges[index + 1]);
            right  = Math.max(right, edges[index + 2]);
            bottom = Math.max(bottom, edges[index + 3]);
        }

        int boundsLeft   = (int) Math.floor(left);
        int boundsTop    = (int) Math.floor(top);
        int boundsRight  = (int) Math.ceil(right);
        int boundsBottom = (int) Math.ceil(bottom);

        return new HudBlitAreas(edges, new ScreenRectangle(boundsLeft, boundsTop, boundsRight - boundsLeft, boundsBottom - boundsTop));
    }

    boolean isEmpty() {
        return this.edges.length == 0;
    }
}
