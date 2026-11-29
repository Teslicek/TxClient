package com.teslicek.txmods.modlist;

import java.util.Comparator;
import java.util.Locale;

public enum ModSorting {
    ASCENDING,
    DESCENDING,
    HAS_UPDATE;

    private static final Comparator<ModInfo> BY_NAME = Comparator.comparing(mod -> mod.translatedName().toLowerCase(Locale.ROOT));

    public Comparator<ModInfo> comparator() {
        return switch (this) {
            case ASCENDING -> BY_NAME;
            case DESCENDING -> BY_NAME.reversed();
            case HAS_UPDATE -> (first, second) -> 0;
        };
    }
}
