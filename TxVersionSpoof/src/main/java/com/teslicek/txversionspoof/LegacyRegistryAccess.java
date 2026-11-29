package com.teslicek.txversionspoof;

import io.netty.buffer.ByteBuf;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import org.jspecify.annotations.Nullable;

public final class LegacyRegistryAccess implements RegistryAccess.Frozen {

    private final RegistryAccess.Frozen                                 delegate;
    private final Map<ResourceKey<? extends Registry<?>>, Registry<?>> views = new HashMap<>();

    public LegacyRegistryAccess(RegistryAccess.Frozen delegate) {
        this.delegate = delegate;

        LegacyTables.get().registries().forEach((key, remap) -> delegate.lookup(key).ifPresent(registry -> this.views.put(key, view(registry, remap))));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E> Optional<Registry<E>> lookup(ResourceKey<? extends Registry<? extends E>> key) {
        Registry<?> view = this.views.get(key);

        if (view != null)
            return Optional.of((Registry<E>) view);

        return this.delegate.lookup(key);
    }

    @Override
    public Stream<RegistryAccess.RegistryEntry<?>> registries() {
        return this.delegate.registries().map(this::viewEntry);
    }

    @Override
    public RegistryAccess.Frozen freeze() {
        return this;
    }

    public RegistryAccess.Frozen current() {
        return this.delegate;
    }

    public static boolean isLegacy(ByteBuf buffer) {
        return buffer instanceof RegistryFriendlyByteBuf registryBuffer && registryBuffer.registryAccess() instanceof LegacyRegistryAccess;
    }

    @SuppressWarnings("unchecked")
    private <T> RegistryAccess.RegistryEntry<T> viewEntry(RegistryAccess.RegistryEntry<T> entry) {
        Registry<?> view = this.views.get(entry.key());

        if (view == null)
            return entry;

        return new RegistryAccess.RegistryEntry<>(entry.key(), (Registry<T>) view);
    }

    @SuppressWarnings("unchecked")
    private static <T> Registry<T> view(Registry<T> registry, IdRemap remap) {
        return (Registry<T>) Proxy.newProxyInstance(Registry.class.getClassLoader(), new Class<?>[] { Registry.class }, new View<>(registry, remap));
    }

    private static final class View<T> implements InvocationHandler {

        private final Registry<T>    registry;
        private final IdRemap        remap;
        private final IdMap<Holder<T>> holders;

        private View(Registry<T> registry, IdRemap remap) {
            this.registry = registry;
            this.remap    = remap;
            this.holders  = new HolderView();
        }

        @Override
        @SuppressWarnings("unchecked")
        public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
            Class<?>[] parameters = method.getParameterTypes();

            return switch (method.getName()) {
                case "getId" -> this.legacyId((T) arguments[0]);
                case "getIdOrThrow" -> this.legacyIdOrThrow((T) arguments[0]);
                case "byId" -> this.value((int) arguments[0]);
                case "byIdOrThrow" -> this.valueOrThrow((int) arguments[0]);
                case "get" -> parameters.length == 1 && parameters[0] == int.class ? this.reference((int) arguments[0]) : this.delegate(method, arguments);
                case "size" -> this.remap.legacySize();
                case "asHolderIdMap" -> this.holders;
                case "iterator" -> throw new UnsupportedOperationException("Iterating " + this.registry.key().identifier() + " in " + LegacyVersion.NAME + " id order is not supported");
                default -> this.delegate(method, arguments);
            };
        }

        private Object delegate(Method method, Object[] arguments) throws Throwable {
            try {
                return method.invoke(this.registry, arguments);
            } catch (InvocationTargetException exception) {
                throw exception.getCause();
            }
        }

        private int legacyId(@Nullable T value) {
            int current = this.registry.getId(value);

            return current == IdMap.DEFAULT ? IdMap.DEFAULT : this.remap.toLegacyOrMissing(current);
        }

        private int legacyIdOrThrow(T value) {
            int legacy = this.legacyId(value);

            if (legacy == IdMap.DEFAULT)
                throw new IllegalArgumentException(LegacyVersion.NAME + " has no " + this.registry.key().identifier() + " id for " + value);

            return legacy;
        }

        private @Nullable T value(int legacy) {
            int current = this.remap.toCurrentOrMissing(legacy);

            return current == IdRemap.MISSING ? null : this.registry.byId(current);
        }

        private T valueOrThrow(int legacy) {
            T value = this.value(legacy);

            if (value == null)
                throw new IllegalArgumentException("No " + this.registry.key().identifier() + " for " + LegacyVersion.NAME + " id " + legacy);

            return value;
        }

        private Optional<Holder.Reference<T>> reference(int legacy) {
            int current = this.remap.toCurrentOrMissing(legacy);

            return current == IdRemap.MISSING ? Optional.empty() : this.registry.get(current);
        }

        private final class HolderView implements IdMap<Holder<T>> {

            @Override
            public int getId(Holder<T> holder) {
                return View.this.legacyId(holder.value());
            }

            @Override
            public @Nullable Holder<T> byId(int id) {
                return View.this.reference(id).orElse(null);
            }

            @Override
            public int size() {
                return View.this.remap.legacySize();
            }

            @Override
            public Iterator<Holder<T>> iterator() {
                throw new UnsupportedOperationException("Iterating " + View.this.registry.key().identifier() + " in " + LegacyVersion.NAME + " id order is not supported");
            }
        }
    }
}
