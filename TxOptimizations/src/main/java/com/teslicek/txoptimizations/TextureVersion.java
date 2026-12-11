package com.teslicek.txoptimizations;

public final class TextureVersion {

    private static int version;

    private TextureVersion() {
    }

    public static int get() {
        return version;
    }

    public static void change() {
        RenderWorker.awaitFromMain();
        version ++;
    }
}
