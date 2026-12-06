package com.teslicek.txoptimizations.mixin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = PalettedContainer.class, priority = 999)
public abstract class PalettedContainerDetectorMixin {

    @Unique
    private static final ThreadingDetector FREE = new ThreadingDetector("PalettedContainer");

    @Unique
    private static final ThreadingDetector LOCKED = new ThreadingDetector("PalettedContainer");

    @Unique
    private static final VarHandle DETECTOR = txoptimizations$detectorHandle();

    @Redirect(method = "<init>*", at = @At(value = "NEW", target = "(Ljava/lang/String;)Lnet/minecraft/util/ThreadingDetector;"), require = 3)
    private ThreadingDetector txoptimizations$noDetector(String name) {
        return FREE;
    }

    @Overwrite
    public void acquire() {
        PalettedContainer<?> self = (PalettedContainer<?>) (Object) this;

        if (DETECTOR.compareAndSet(self, FREE, LOCKED))
            return;

        this.txoptimizations$inflate().checkAndLock();
    }

    @Overwrite
    public void release() {
        PalettedContainer<?> self = (PalettedContainer<?>) (Object) this;

        if (DETECTOR.compareAndSet(self, LOCKED, FREE))
            return;

        this.txoptimizations$inflate().checkAndUnlock();
    }

    @Unique
    private ThreadingDetector txoptimizations$inflate() {
        PalettedContainer<?> self = (PalettedContainer<?>) (Object) this;

        while (true) {
            ThreadingDetector current = (ThreadingDetector) DETECTOR.getVolatile(self);

            if (current != FREE && current != LOCKED)
                return current;

            ThreadingDetector inflated = new ThreadingDetector("PalettedContainer");

            if (current == LOCKED)
                inflated.checkAndLock();

            if (DETECTOR.compareAndSet(self, current, inflated))
                return inflated;
        }
    }

    @Unique
    private static VarHandle txoptimizations$detectorHandle() {
        try {
            return MethodHandles.lookup().findVarHandle(PalettedContainer.class, "threadingDetector", ThreadingDetector.class);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("PalettedContainer.threadingDetector not found", exception);
        }
    }
}
