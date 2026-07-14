package com.teslicek.txmods;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class TxModsKeyBindings {

    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("txmods", "controls"));

    private TxModsKeyBindings() {
    }
}
