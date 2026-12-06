package com.teslicek.txoptimizations.mixin;

import java.io.InputStream;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Resource.class)
public interface ResourceStreamAccessor {

    @Accessor("streamSupplier")
    IoSupplier<InputStream> txoptimizations$streamSupplier();

    @Mutable
    @Accessor("streamSupplier")
    void txoptimizations$setStreamSupplier(IoSupplier<InputStream> streamSupplier);
}
