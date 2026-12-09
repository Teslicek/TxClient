package com.teslicek.txoptimizations;

import java.util.List;
import org.jspecify.annotations.Nullable;

public final class SkyboxifyHandOff {

    private static @Nullable Submits current;

    private SkyboxifyHandOff() {
    }

    public static void register(Submits submits) {
        current = submits;
    }

    public static void handOff() {
        if (current != null)
            current.txoptimizations$handOff();
    }

    public interface Submits {

        void txoptimizations$handOff();

        List<Object> txoptimizations$rendering();
    }
}
