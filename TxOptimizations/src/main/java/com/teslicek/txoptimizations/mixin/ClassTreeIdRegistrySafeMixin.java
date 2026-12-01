package com.teslicek.txoptimizations.mixin;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.util.ClassTreeIdRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ClassTreeIdRegistry.class, priority = 999)
public abstract class ClassTreeIdRegistrySafeMixin {

    @Unique
    private volatile Reference2IntOpenHashMap<Class<?>> txoptimizations$lastIds = txoptimizations$emptyIds();

    @Overwrite
    public int getLastIdFor(Class<?> clazz) {
        Reference2IntOpenHashMap<Class<?>> ids = this.txoptimizations$lastIds;
        int                                id  = ids.getInt(clazz);

        if (id != ClassTreeIdRegistry.NO_ID_VALUE)
            return id;

        Class<?> superclass = clazz;

        while ((superclass = superclass.getSuperclass()) != Object.class) {
            int newId = ids.getInt(superclass);

            if (newId != ClassTreeIdRegistry.NO_ID_VALUE)
                return newId;
        }

        return ClassTreeIdRegistry.NO_ID_VALUE;
    }

    @Overwrite
    public int define(Class<?> clazz) {
        synchronized (this) {
            int                                id     = this.getLastIdFor(clazz);
            int                                nextId = id == ClassTreeIdRegistry.NO_ID_VALUE ? 0 : id + 1;
            Reference2IntOpenHashMap<Class<?>> ids    = new Reference2IntOpenHashMap<>(this.txoptimizations$lastIds);

            ids.defaultReturnValue(ClassTreeIdRegistry.NO_ID_VALUE);
            ids.put(clazz, nextId);
            this.txoptimizations$lastIds = ids;

            return nextId;
        }
    }

    @Unique
    private static Reference2IntOpenHashMap<Class<?>> txoptimizations$emptyIds() {
        Reference2IntOpenHashMap<Class<?>> ids = new Reference2IntOpenHashMap<>();

        ids.defaultReturnValue(ClassTreeIdRegistry.NO_ID_VALUE);

        return ids;
    }
}
