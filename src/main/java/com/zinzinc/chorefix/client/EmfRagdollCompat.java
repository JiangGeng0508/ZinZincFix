// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;

/** Temporarily uses EMF's preserved vanilla skeleton for the native ragdoll path. */
public final class EmfRagdollCompat {
    private static final Field CUBES = field(ModelPart.class, "cubes");
    private static final Field CHILDREN = field(ModelPart.class, "children");
    private static final ThreadLocal<State> ACTIVE = new ThreadLocal<>();
    private static final ClassValue<List<Field>> MODEL_FIELDS = new ClassValue<>() {
        protected List<Field> computeValue(Class<?> modelClass) {
            List<Field> fields = new ArrayList<>();
            for (Class<?> type = modelClass; type != null && type != Object.class; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || !ModelPart.class.isAssignableFrom(field.getType())) continue;
                    field.setAccessible(true); fields.add(field);
                }
            }
            return List.copyOf(fields);
        }
    };
    private static final ClassValue<Method[]> AGEABLE_ENTRIES = new ClassValue<>() {
        protected Method[] computeValue(Class<?> type) {
            return new Method[] {modelMethod(type, "headParts"), modelMethod(type, "bodyParts")};
        }
    };
    private static final ClassValue<Method> ROOT_PART_ACCESSOR = new ClassValue<>() {
        protected Method computeValue(Class<?> type) { return modelMethod(type, "part"); }
    };

    private EmfRagdollCompat() {}

    public static boolean isEmptyLeaf(ModelPart part) {
        return children(part).isEmpty() && (part.skipDraw || ((List<?>) get(CUBES, part)).isEmpty());
    }

    public static boolean isScopedRoot(Object root) {
        State state = ACTIVE.get();
        return state != null && state.parts.containsKey(root);
    }

    public static List<?> extractionRoots(EntityModel<?> model, List<?> roots) {
        if (!(model instanceof AgeableListModel<?>) || ACTIVE.get() == null) return roots;
        try {
            Set<ModelPart> renderEntries = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Method getter : AGEABLE_ENTRIES.get(model.getClass()))
                for (Object entry : (Iterable<?>) getter.invoke(model)) renderEntries.add((ModelPart) entry);
            List<Object> result = new ArrayList<>();
            for (Object root : roots) {
                Object part = ROOT_PART_ACCESSOR.get(root.getClass()).invoke(root);
                // EMF injects an extra model-root field. It contains all vanilla
                // children, but isn't an AgeableListModel render entry. Treating
                // it as the extraction root bypasses head/body baby transforms.
                if (Holder.API.root.isInstance(part) && isScopedRoot(part) && !renderEntries.contains(part)) continue;
                result.add(root);
            }
            return List.copyOf(result);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException("Could not resolve ragdoll ageable roots", failure); }
    }

    public static Object open(EntityModel<?> model) {
        Api api = Holder.API;
        Set<ModelPart> parts = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<ModelPart> roots = Collections.newSetFromMap(new IdentityHashMap<>());
        try {
            for (Field field : MODEL_FIELDS.get(model.getClass())) collect((ModelPart) field.get(model), parts, roots, api);
            // The active custom tree can omit vanilla limbs. Save those too,
            // before switching to the preserved skeleton.
            for (ModelPart root : List.copyOf(roots)) {
                collect(root, parts, roots, api);
                for (Object part : (Iterable<?>) api.allVanilla.invoke(root))
                    collect((ModelPart) part, parts, roots, api);
            }
            Object session = api.session.newInstance(Map.of(), Map.of(), !roots.isEmpty());
            if (roots.isEmpty()) return session;
            var eyes = EmfRagdollEyes.capture(model);
            State state = ACTIVE.get();
            if (state == null) { state = new State(); ACTIVE.set(state); }
            List<ModelPart> held = new ArrayList<>();
            try {
                for (ModelPart part : parts) {
                    Saved saved = state.parts.get(part);
                    if (saved == null) { saved = new Saved(part, api); state.parts.put(part, saved); }
                    saved.references++;
                    held.add(part);
                }
                for (ModelPart root : roots) api.variant.invoke(root, 0);
                // Detached vanilla fields may not belong to a traversed root.
                for (ModelPart part : parts)
                    if (api.stateful.isInstance(part)) api.variant.invoke(part, 0);
                eyes.attach(model);
                state.sessions.put(session, held);
                return session;
            } catch (Throwable failure) {
                release(state, held);
                throw failure;
            }
        } catch (Throwable failure) {
            throw new IllegalStateException("Could not enter the preserved EMF ragdoll skeleton", failure);
        }
    }

    public static void close(Object session) {
        State state = ACTIVE.get();
        if (state == null) return;
        List<ModelPart> held = state.sessions.remove(session);
        if (held != null) release(state, held);
    }

    private static void release(State state, List<ModelPart> held) {
        // Native ragdoll rendering closes overlapping model/layer scopes in
        // forward order. Restore shared parts only when the last scope closes.
        for (ModelPart part : held) {
            Saved saved = state.parts.get(part);
            if (--saved.references == 0) { saved.restore(); state.parts.remove(part); }
        }
        if (state.parts.isEmpty() && state.sessions.isEmpty()) ACTIVE.remove();
    }

    private static void collect(ModelPart part, Set<ModelPart> parts, Set<ModelPart> roots, Api api) throws ReflectiveOperationException {
        if (part == null || !parts.add(part)) return;
        if (api.root.isInstance(part)) roots.add(part);
        else if (api.stateful.isInstance(part)) {
            ModelPart root = (ModelPart) api.getRoot.invoke(part);
            if (root != null) roots.add(root);
        }
        for (ModelPart child : children(part).values()) collect(child, parts, roots, api);
    }

    @SuppressWarnings("unchecked")
    static Map<String, ModelPart> children(ModelPart part) { return (Map<String, ModelPart>) get(CHILDREN, part); }

    @SuppressWarnings("unchecked")
    static List<ModelPart.Cube> cubes(ModelPart part) { return (List<ModelPart.Cube>) get(CUBES, part); }

    static void setCubes(ModelPart part, List<ModelPart.Cube> cubes) { set(CUBES, part, cubes); }

    static List<ModelPart> renderEntries(EntityModel<?> model) {
        if (!(model instanceof AgeableListModel<?>)) return List.of();
        try {
            List<ModelPart> entries = new ArrayList<>();
            for (Method getter : AGEABLE_ENTRIES.get(model.getClass()))
                for (Object part : (Iterable<?>) getter.invoke(model)) entries.add((ModelPart) part);
            return entries;
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }

    private static Field field(Class<?> type, String name) {
        try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field; }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Missing model field " + type.getName() + "." + name, failure); }
    }

    private static Method modelMethod(Class<?> modelClass, String name) {
        for (Class<?> type = modelClass; type != null && type != Object.class; type = type.getSuperclass()) {
            try { Method method = type.getDeclaredMethod(name); method.setAccessible(true); return method; }
            catch (NoSuchMethodException ignored) { }
        }
        throw new IllegalStateException("Missing model method " + modelClass.getName() + "." + name);
    }

    private static Object get(Field field, Object owner) {
        try { return field.get(owner); }
        catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
    }

    private static void set(Field field, Object owner, Object value) {
        try { field.set(owner, value); }
        catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
    }

    private static final class State {
        final IdentityHashMap<ModelPart, Saved> parts = new IdentityHashMap<>();
        final IdentityHashMap<Object, List<ModelPart>> sessions = new IdentityHashMap<>();
    }

    private static final class Saved {
        final ModelPart part;
        final Api api;
        final Object cubes, children, texture, animation, variant;
        final PartPose initial;
        final float x, y, z, xRot, yRot, zRot, xScale, yScale, zScale;
        final boolean visible, skipDraw;
        int references;

        Saved(ModelPart part, Api api) {
            this.part = part; this.api = api;
            cubes = get(CUBES, part); children = get(CHILDREN, part); initial = part.getInitialPose();
            x = part.x; y = part.y; z = part.z; xRot = part.xRot; yRot = part.yRot; zRot = part.zRot;
            xScale = part.xScale; yScale = part.yScale; zScale = part.zScale;
            visible = part.visible; skipDraw = part.skipDraw;
            variant = api.stateful.isInstance(part) ? get(api.currentVariant, part) : null;
            texture = api.emfPart.isInstance(part) ? get(api.texture, part) : null;
            animation = api.root.isInstance(part) ? get(api.animation, part) : null;
        }

        void restore() {
            set(CUBES, part, cubes); set(CHILDREN, part, children); part.setInitialPose(initial);
            part.x = x; part.y = y; part.z = z; part.xRot = xRot; part.yRot = yRot; part.zRot = zRot;
            part.xScale = xScale; part.yScale = yScale; part.zScale = zScale;
            part.visible = visible; part.skipDraw = skipDraw;
            if (variant != null) set(api.currentVariant, part, variant);
            if (api.emfPart.isInstance(part)) set(api.texture, part, texture);
            if (api.root.isInstance(part)) set(api.animation, part, animation);
        }
    }

    private record Api(Class<?> stateful, Class<?> root, Class<?> emfPart, Method variant, Method getRoot,
                       Method allVanilla, Field currentVariant, Field texture, Field animation, Constructor<?> session) {
        static Api load() {
            try {
                Class<?> stateful = Class.forName("traben.entity_model_features.models.parts.EMFModelPartWithState");
                Class<?> root = Class.forName("traben.entity_model_features.models.parts.EMFModelPartRoot");
                Class<?> part = Class.forName("traben.entity_model_features.models.parts.EMFModelPart");
                Class<?> session = Class.forName("dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat$Session");
                Constructor<?> constructor = session.getDeclaredConstructor(Map.class, Map.class, boolean.class);
                constructor.setAccessible(true);
                return new Api(stateful, root, part, stateful.getMethod("setVariantStateTo", int.class),
                        part.getMethod("getRoot"), root.getMethod("getAllVanillaPartsEMF"), field(stateful, "currentModelVariant"),
                        field(part, "textureOverride"), field(root, "animation"), constructor);
            } catch (ReflectiveOperationException failure) { throw new IllegalStateException("Unsupported EMF ragdoll state API", failure); }
        }
    }

    private static final class Holder { static final Api API = Api.load(); }
}
