package com.teslicek.txversionspoof;

import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntFunction;

public final class IdRemap {

    public static final int MISSING = -1;

    private final String name;
    private final int[]  legacyToCurrent;
    private final int[]  currentToLegacy;

    private IdRemap(String name, int[] legacyToCurrent, int currentSize) {
        this.name            = name;
        this.legacyToCurrent = legacyToCurrent;
        this.currentToLegacy = new int[currentSize];

        Arrays.fill(this.currentToLegacy, MISSING);

        for (int legacy = 0; legacy < legacyToCurrent.length; legacy ++) {
            int current = legacyToCurrent[legacy];

            if (current == MISSING)
                continue;

            if (this.currentToLegacy[current] != MISSING)
                throw new IllegalStateException(name + " maps two legacy ids to current id " + current);

            this.currentToLegacy[current] = legacy;
        }
    }

    public int legacySize() {
        return this.legacyToCurrent.length;
    }

    public int toCurrentOrMissing(int legacy) {
        if (legacy < 0 || legacy >= this.legacyToCurrent.length)
            return MISSING;

        return this.legacyToCurrent[legacy];
    }

    public int toLegacyOrMissing(int current) {
        if (current < 0 || current >= this.currentToLegacy.length)
            return MISSING;

        return this.currentToLegacy[current];
    }

    public int toCurrent(int legacy) {
        int current = this.toCurrentOrMissing(legacy);

        if (current == MISSING)
            throw new IllegalStateException(this.name + " has no current id for legacy id " + legacy);

        return current;
    }

    public int toLegacy(int current) {
        int legacy = this.toLegacyOrMissing(current);

        if (legacy == MISSING)
            throw new IllegalStateException(this.name + " has no legacy id for current id " + current);

        return legacy;
    }

    public static <T> IdRemap of(String name, List<T> legacyEntries, ToIntFunction<T> currentId, int currentSize) {
        int[] legacyToCurrent = new int[legacyEntries.size()];

        for (int legacy = 0; legacy < legacyToCurrent.length; legacy ++)
            legacyToCurrent[legacy] = currentId.applyAsInt(legacyEntries.get(legacy));

        return new IdRemap(name, legacyToCurrent, currentSize);
    }
}
