package com.teslicek.txmods.modlist;

public enum LibraryVisibility {
    FALSE,
    WITH_CONFIG,
    TRUE;

    public boolean hides(ModInfo mod) {
        return switch (this) {
            case FALSE -> mod.badges().contains(ModBadge.LIBRARY);
            case WITH_CONFIG -> mod.badges().contains(ModBadge.LIBRARY) && !mod.hasConfigScreen();
            case TRUE -> false;
        };
    }
}
