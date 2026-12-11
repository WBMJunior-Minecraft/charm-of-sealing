package net.wbmjunior.charmofsealing.compat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.CharmOfSealing;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads Curios slots, so a charm worn in a Curios slot works like one in the inventory. Curios is
 * optional: this uses its public API by reflection (CuriosApi.getCuriosInventory(entity), then
 * getCurios() for each slot type and getStacks() for its items), so the mod neither needs Curios to
 * build nor to run. Without Curios every call returns nothing.
 */
public final class CuriosAccess {
    /** One Curios slot. Reads and writes go straight to the entity. */
    public interface SlotRef {
        String type();

        ItemStack get();

        void set(ItemStack stack);
    }

    private static Method getCuriosInventory;
    private static boolean warned;
    private static final Map<String, Method> METHODS = new ConcurrentHashMap<>();

    private CuriosAccess() {}

    /** Looks for Curios. Called once by the loader module after mods have loaded. */
    public static void init() {
        if (CharmOfSealing.platform == null || !CharmOfSealing.platform.isModLoaded("curios")) return;
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            getCuriosInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
            CharmOfSealing.LOG.info("Curios found, a charm in a Curios slot works too");
        } catch (ReflectiveOperationException | LinkageError e) {
            CharmOfSealing.LOG.warn("Curios is installed but its API wasn't found, so Curios slots are ignored", e);
        }
    }

    public static boolean available() {
        return getCuriosInventory != null;
    }

    /** Every Curios slot this entity has. Empty without Curios or if Curios's API isn't what we expect. */
    public static List<SlotRef> slots(LivingEntity entity) {
        if (getCuriosInventory == null) return List.of();
        try {
            return read(entity);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                CharmOfSealing.LOG.warn("Couldn't read Curios slots, so they are ignored", e);
            }
            return List.of();
        }
    }

    private static List<SlotRef> read(LivingEntity entity) throws ReflectiveOperationException {
        Object result = getCuriosInventory.invoke(null, entity);
        Object handler = result instanceof Optional<?> optional ? optional.orElse(null) : result;
        List<SlotRef> slots = new ArrayList<>();
        if (handler == null) return slots;
        Map<?, ?> curios = (Map<?, ?>) call(handler, "getCurios");
        for (Map.Entry<?, ?> entry : curios.entrySet()) {
            String type = String.valueOf(entry.getKey());
            Object stacks = call(entry.getValue(), "getStacks");
            int size = (Integer) call(stacks, "getSlots");
            Method get = method(stacks.getClass(), "getStackInSlot", int.class);
            Method set = method(stacks.getClass(), "setStackInSlot", int.class, ItemStack.class);
            for (int i = 0; i < size; i++) slots.add(new Slot(type, stacks, i, get, set));
        }
        return slots;
    }

    private record Slot(String type, Object stacks, int index, Method getter, Method setter) implements SlotRef {
        @Override
        public ItemStack get() {
            ItemStack stack = (ItemStack) invoke(getter, stacks, index);
            return stack == null ? ItemStack.EMPTY : stack;
        }

        @Override
        public void set(ItemStack stack) {
            invoke(setter, stacks, index, stack);
        }
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        return method(target.getClass(), name).invoke(target);
    }

    private static Object invoke(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * A public method of a public class or interface that the object's class has, so it can be called even
     * when the class itself is private to Curios.
     */
    private static Method method(Class<?> type, String name, Class<?>... params) throws NoSuchMethodException {
        String key = type.getName() + "#" + name + "/" + params.length;
        Method cached = METHODS.get(key);
        if (cached != null) return cached;
        Deque<Class<?>> queue = new ArrayDeque<>();
        Set<Class<?>> seen = new HashSet<>();
        queue.add(type);
        while (!queue.isEmpty()) {
            Class<?> current = queue.poll();
            if (!seen.add(current)) continue;
            if (Modifier.isPublic(current.getModifiers())) {
                try {
                    Method method = current.getMethod(name, params);
                    if (Modifier.isPublic(method.getDeclaringClass().getModifiers())) {
                        METHODS.put(key, method);
                        return method;
                    }
                } catch (NoSuchMethodException ignored) {
                    // Keep looking in the supertypes.
                }
            }
            if (current.getSuperclass() != null) queue.add(current.getSuperclass());
            queue.addAll(List.of(current.getInterfaces()));
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }
}
