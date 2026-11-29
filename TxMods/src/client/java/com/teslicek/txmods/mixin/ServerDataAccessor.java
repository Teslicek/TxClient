package com.teslicek.txmods.mixin;

import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerData.class)
public interface ServerDataAccessor {

    @Accessor("acceptedCodeOfConduct")
    int txmods$getAcceptedCodeOfConduct();

    @Accessor("acceptedCodeOfConduct")
    void txmods$setAcceptedCodeOfConduct(int acceptedCodeOfConduct);
}
