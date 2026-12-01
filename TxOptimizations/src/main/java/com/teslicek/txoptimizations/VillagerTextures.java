package com.teslicek.txoptimizations;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public record VillagerTextures(boolean typeHatVisible, Identifier type, @Nullable Identifier profession, @Nullable Identifier level) {
}
