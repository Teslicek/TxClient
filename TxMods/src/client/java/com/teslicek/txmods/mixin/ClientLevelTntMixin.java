package com.teslicek.txmods.mixin;

import com.teslicek.txmods.tnt.TrackedTnt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelTntMixin implements TrackedTnt {

    @Unique
    private final List<PrimedTnt> txmods$trackedTnt = new ArrayList<>();

    @Inject(method = "addEntity", at = @At("TAIL"))
    private void txmods$trackTnt(Entity entity, CallbackInfo info) {
        if (!(entity instanceof PrimedTnt tnt))
            return;

        this.txmods$trackedTnt.remove(tnt);
        this.txmods$trackedTnt.add(tnt);
    }

    @Override
    public List<PrimedTnt> txmods$pruneTrackedTnt() {
        ClientLevel     level   = (ClientLevel) (Object) this;
        List<PrimedTnt> tracked = this.txmods$trackedTnt;

        for (int index = tracked.size() - 1; index >= 0; index --) {
            PrimedTnt tnt = tracked.get(index);

            if (level.getEntity(tnt.getId()) != tnt)
                tracked.remove(index);
        }

        return tracked;
    }
}
