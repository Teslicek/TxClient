package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.SectionChanges;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelSectionChangesMixin {

    @Inject(method = "unload(Lnet/minecraft/world/level/chunk/LevelChunk;)V", at = @At("HEAD"), require = 1)
    private void txoptimizations$changeUnloadedColumn(LevelChunk chunk, CallbackInfo ci) {
        ClientLevel level = (ClientLevel) (Object) this;
        ChunkPos    pos   = chunk.getPos();

        SectionChanges.columnChanged(pos.x(), pos.z(), level.getMinSectionY(), level.getMaxSectionY());
    }
}
