package com.teslicek.txoptimizations;

import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.jspecify.annotations.Nullable;

public final class ModelCopies {

    private static final String                  MINECRAFT     = "net.minecraft.";
    private static final Set<Class<?>>           SHAREABLE     = Set.of(ModelPart.class, ModelPart[].class, List.class, KeyframeAnimation.class, Function.class, String.class);
    private static final Layout                  UNSUPPORTED   = new Layout(false, new Field[0]);
    private static final Map<Source, List<Pair>> SOURCES       = new EnumMap<>(Source.class);

    private static final ClassValue<Reference[]> FIELDS = new ClassValue<>() {
        @Override
        protected Reference[] computeValue(Class<?> type) {
            return walkedFields(type);
        }
    };

    private static final ClassValue<Layout> LAYOUTS = new ClassValue<>() {
        @Override
        protected Layout computeValue(Class<?> type) {
            return layout(type);
        }
    };

    private static Map<ModelPart, ModelPart> parts = Map.of();

    private ModelCopies() {
    }

    public static <T> CompletableFuture<T> build(Supplier<T> copies) {
        return CompletableFuture.supplyAsync(copies, task -> Thread.ofPlatform().daemon().name("TxOptimizations Model Copies").start(task));
    }

    public static void replace(Source source, Object originals, CompletableFuture<?> copies) {
        RenderSystem.assertOnRenderThread();

        List<Pair> current  = new Walk().pair(originals, copies.join());
        List<Pair> previous = SOURCES.put(source, current);

        if (previous != null) {
            for (Pair pair : previous) {
                ((ModelTwin) pair.original).txoptimizations$setTwin(null, false);
                ((ModelTwin) pair.copy).txoptimizations$setTwin(null, false);
            }
        }

        for (Pair pair : current) {
            link(pair.original, pair.copy, false);
            link(pair.copy, pair.original, true);
        }

        int count = 0;

        for (List<Pair> pairs : SOURCES.values()) {
            for (Pair pair : pairs)
                count += pair.originals.length;
        }

        Map<ModelPart, ModelPart> byPart = new IdentityHashMap<>(count);

        for (List<Pair> pairs : SOURCES.values()) {
            for (Pair pair : pairs) {
                for (int index = 0; index < pair.originals.length; index ++) {
                    if (byPart.put(pair.copies[index], pair.originals[index]) != null)
                        throw new IllegalStateException("A part of " + describe(pair.original) + " belongs to two copied models");
                }
            }
        }

        parts = byPart;
    }

    public static <M extends Model<?>> M mainModel(M model) {
        if (!RenderThreadStack.isMain())
            return model;

        ModelTwin twin  = (ModelTwin) model;
        Model<?>  other = twin.txoptimizations$twin();

        if (other == null) {
            RenderWorker.awaitFromMain();

            return model;
        }

        if (twin.txoptimizations$isCopy())
            return model;

        @SuppressWarnings("unchecked")
        M copy = (M) other;

        return copy;
    }

    public static Model<?> submittedModel(Model<?> model) {
        if (!RenderThreadStack.isMain())
            return model;

        ModelTwin twin = (ModelTwin) model;

        if (twin.txoptimizations$isCopy())
            return twin.txoptimizations$twin();

        if (model.getClass() != Model.Simple.class)
            return model;

        ModelPart part = parts.get(model.root());

        return part == null ? model : new Model.Simple(part, model.renderType());
    }

    private static void link(Model<?> model, Model<?> twin, boolean copy) {
        ModelTwin link = (ModelTwin) model;

        if (link.txoptimizations$twin() != null)
            throw new IllegalStateException("Model " + describe(model) + " was copied twice");

        link.txoptimizations$setTwin(twin, copy);
    }

    private static Reference[] walkedFields(Class<?> type) {
        List<Reference> fields = new ArrayList<>();

        for (Class<?> level = type; level != null && level.getName().startsWith(MINECRAFT); level = level.getSuperclass()) {
            for (Field field : level.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.getType().isPrimitive())
                    fields.add(new Reference(accessible(field), "." + field.getName()));
            }
        }

        return fields.toArray(Reference[]::new);
    }

    private static Layout layout(Class<?> type) {
        List<Field> references = new ArrayList<>();

        for (Class<?> level = type; level != Model.class; level = level.getSuperclass()) {
            for (Field field : level.getDeclaredFields()) {
                int      modifiers = field.getModifiers();
                Class<?> kind      = field.getType();

                if (Modifier.isStatic(modifiers))
                    continue;

                if (kind.isPrimitive())
                    continue;

                if (!Modifier.isFinal(modifiers) || (!kind.isEnum() && !SHAREABLE.contains(kind)))
                    return UNSUPPORTED;

                references.add(accessible(field));
            }
        }

        return new Layout(true, references.toArray(Field[]::new));
    }

    private static boolean walked(Object value) {
        if (value instanceof ModelPart)
            return false;

        if (value instanceof Model<?> || value instanceof Object[] || value instanceof List<?> || value instanceof Map<?, ?>)
            return true;

        Class<?> type = value.getClass();

        return type.getName().startsWith(MINECRAFT) && !type.isHidden();
    }

    private static boolean within(@Nullable Object value, Set<ModelPart> tree) {
        if (value instanceof ModelPart part)
            return tree.contains(part);

        if (value instanceof ModelPart[] array)
            return tree.containsAll(Arrays.asList(array));

        if (value instanceof List<?> list)
            return tree.containsAll(list);

        return true;
    }

    private static void pairParts(ModelPart original, ModelPart copy, List<ModelPart> originals, List<ModelPart> copies, Step step, ArrayDeque<String> names) {
        if (original == copy)
            throw new IllegalStateException(partPath(step, names) + " shares a model part with its copy");

        if (original.cubes.size() != copy.cubes.size() || !original.children.keySet().equals(copy.children.keySet()))
            throw new IllegalStateException(partPath(step, names) + " is built differently in its copy");

        for (int index = 0; index < original.cubes.size(); index ++) {
            if (original.cubes.get(index) == copy.cubes.get(index))
                throw new IllegalStateException(partPath(step, names) + " shares a model cube with its copy");
        }

        originals.add(original);
        copies.add(copy);

        for (Map.Entry<String, ModelPart> child : original.children.entrySet()) {
            names.addLast(child.getKey());
            pairParts(child.getValue(), copy.children.get(child.getKey()), originals, copies, step, names);
            names.removeLast();
        }
    }

    private static String partPath(Step step, ArrayDeque<String> names) {
        StringBuilder path = new StringBuilder(step.path());

        for (String name : names)
            path.append('/').append(name);

        return path.toString();
    }

    private static Field accessible(Field field) {
        field.setAccessible(true);

        return field;
    }

    private static @Nullable Object read(Field field, Object owner) {
        try {
            return field.get(owner);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot read " + field + " of " + describe(owner), exception);
        }
    }

    private static String describe(Object object) {
        return object.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(object));
    }

    public enum Source {
        ENTITIES,
        BLOCK_ENTITIES
    }

    private record Reference(Field field, String label) {
    }

    private record Step(@Nullable Object original, @Nullable Object copy, @Nullable Step parent, String label) {

        private String path() {
            return this.parent == null ? this.label : this.parent.path() + this.label;
        }
    }

    private record Layout(boolean supported, Field[] references) {

        private boolean holdsOnly(Model<?> model, Set<ModelPart> tree) {
            for (Field field : this.references) {
                if (!within(read(field, model), tree))
                    return false;
            }

            return true;
        }
    }

    private record Pair(Model<?> original, Model<?> copy, ModelPart[] originals, ModelPart[] copies) {
    }

    private static final class Walk {

        private final Map<Object, Object> forward  = new IdentityHashMap<>();
        private final Map<Object, Object> backward = new IdentityHashMap<>();
        private final ArrayDeque<Step>    pending  = new ArrayDeque<>();
        private final ArrayDeque<String>  names    = new ArrayDeque<>();
        private final List<Pair>          pairs    = new ArrayList<>();

        private List<Pair> pair(Object originals, Object copies) {
            this.pending.push(new Step(originals, copies, null, "renderers"));

            while (!this.pending.isEmpty())
                this.visit(this.pending.pop());

            return this.pairs;
        }

        private void visit(Step step) {
            Object original = step.original();
            Object copy     = step.copy();

            if (original == null || copy == null) {
                if (original != copy)
                    throw new IllegalStateException("Copied renderers differ at " + step.path() + ": " + (original == null ? "null" : describe(original)) + " against " + (copy == null ? "null" : describe(copy)));

                return;
            }

            Class<?> type = original.getClass();

            if (!walked(original) || !this.link(original, copy, step) || original == copy)
                return;

            if (type != copy.getClass())
                throw new IllegalStateException("Copied renderers differ at " + step.path() + ": " + type.getName() + " against " + copy.getClass().getName());

            if (original instanceof Model<?> model) {
                if (type.getName().startsWith(MINECRAFT))
                    this.pairModel(model, (Model<?>) copy, step);

                return;
            }

            if (original instanceof Object[] array) {
                this.pushAll(array, (Object[]) copy, step);

                return;
            }

            if (original instanceof List<?> list) {
                this.pushAll(list.toArray(), ((List<?>) copy).toArray(), step);

                return;
            }

            if (original instanceof Map<?, ?> map) {
                this.pushValues(map, (Map<?, ?>) copy, step);

                return;
            }

            for (Reference field : FIELDS.get(type))
                this.pending.push(new Step(read(field.field(), original), read(field.field(), copy), step, field.label()));
        }

        private boolean link(Object original, Object copy, Step step) {
            Object known = this.forward.get(original);

            if (known != null) {
                if (known != copy)
                    throw new IllegalStateException(step.path() + " reaches " + describe(original) + " paired with another copy");

                return false;
            }

            if (this.backward.containsKey(copy) || original != copy && (this.forward.containsKey(copy) || this.backward.containsKey(original)))
                throw new IllegalStateException(step.path() + " pairs " + describe(original) + " with " + describe(copy) + " inconsistently");

            this.forward.put(original, copy);
            this.backward.put(copy, original);

            return true;
        }

        private void pushAll(Object[] originals, Object[] copies, Step step) {
            if (originals.length != copies.length)
                throw new IllegalStateException("Copied renderers differ at " + step.path() + ": " + originals.length + " elements against " + copies.length);

            for (int index = 0; index < originals.length; index ++)
                this.pending.push(new Step(originals[index], copies[index], step, "[" + index + "]"));
        }

        private void pushValues(Map<?, ?> originals, Map<?, ?> copies, Step step) {
            if (originals.size() != copies.size())
                return;

            for (Object key : originals.keySet()) {
                if (!copies.containsKey(key))
                    return;
            }

            int index = 0;

            for (Map.Entry<?, ?> entry : originals.entrySet()) {
                this.pending.push(new Step(entry.getValue(), copies.get(entry.getKey()), step, "{" + index + "}"));
                index ++;
            }
        }

        private void pairModel(Model<?> original, Model<?> copy, Step step) {
            List<ModelPart> originals = new ArrayList<>();
            List<ModelPart> copies    = new ArrayList<>();

            pairParts(original.root(), copy.root(), originals, copies, step, this.names);

            Layout layout = LAYOUTS.get(original.getClass());

            if (!layout.supported())
                return;

            Object originalClaimant = original.getClass() == Model.Simple.class ? null : original;
            Object copyClaimant     = original.getClass() == Model.Simple.class ? null : copy;

            for (int index = 0; index < originals.size(); index ++) {
                if (((ModelPartOwner) (Object) originals.get(index)).txoptimizations$owner() != originalClaimant || ((ModelPartOwner) (Object) copies.get(index)).txoptimizations$owner() != copyClaimant)
                    return;
            }

            Set<ModelPart> tree = Collections.newSetFromMap(new IdentityHashMap<>());

            tree.addAll(originals);

            if (!layout.holdsOnly(original, tree))
                return;

            this.pairs.add(new Pair(original, copy, originals.toArray(ModelPart[]::new), copies.toArray(ModelPart[]::new)));
        }
    }
}
