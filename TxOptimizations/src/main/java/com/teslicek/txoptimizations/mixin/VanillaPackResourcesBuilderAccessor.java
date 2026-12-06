package com.teslicek.txoptimizations.mixin;

import java.nio.file.Path;
import java.util.Map;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResourcesBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VanillaPackResourcesBuilder.class)
public interface VanillaPackResourcesBuilderAccessor {

    @Accessor("ROOT_DIR_BY_TYPE")
    static Map<PackType, Path> txoptimizations$rootDirByType() {
        throw new AssertionError();
    }
}
