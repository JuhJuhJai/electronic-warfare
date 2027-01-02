package ew.engine.resolver.info;

import ew.engine.cards.effects.ChangeDetail;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/// The search shared by {@link ChangeInfo}, {@link EventInfo}, and {@link ChangeDetail}, whose {@code as}, {@code allAs}, and {@code has} use this.
/// Looks inside of any of those three, a List, and an Optional. Anything else is only checked itself.
/// <p>This is called constantly, so each record's components are only looked at once per class searched for. After that, only the
/// components which could have that class are read. (e.g. nothing is read when looking for an EffectInstance in a record of a CardInstance)</p>
public final class Accessors {
    private Accessors() { }

    /// Every sealed interface whose records are looked inside.
    private static final List<Class<?>> SEARCHED = List.of(ChangeInfo.class, EventInfo.class, ChangeDetail.class);

    /// For each info record, the accessors of the components worth reading for each class searched for.
    private static final ClassValue<Map<Class<?>, MethodHandle[]>> ACCESSORS = new ClassValue<>() {
        @Override protected Map<Class<?>, MethodHandle[]> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };

    /// @param value the object being checked
    /// @param type the class to find
    /// @param found the list every match is added to, which may include {@code value}
    public static <T> void search(Object value, Class<T> type, List<T> found) {
        if (type.isInstance(value)) found.add(type.cast(value));

        if (isSearched(value)) {
            for (MethodHandle accessor : accessorsFor(value.getClass(), type)) search(read(accessor, value), type, found);
        } else if (value instanceof List<?> list) {
            for (Object o : list) search(o, type, found);
        } else if (value instanceof Optional<?> opt && opt.isPresent()) search(opt.get(), type, found);
    }

    /// @param value the object being checked
    /// @param type the class to find
    /// @return the first match, which may be {@code value}.
    public static <T> Optional<T> searchFirst(Object value, Class<T> type) { return Optional.ofNullable(firstOrNull(value, type)); }

    /// Only makes an Optional once, rather than for everything checked.
    private static <T> T firstOrNull(Object value, Class<T> type) {
        if (type.isInstance(value)) return type.cast(value);

        if (isSearched(value)) {
            for (MethodHandle accessor : accessorsFor(value.getClass(), type)) {
                final T found = firstOrNull(read(accessor, value), type);
                if (found != null) return found;
            }
        } else if (value instanceof List<?> list) {
            for (Object o : list) {
                final T found = firstOrNull(o, type);
                if (found != null) return found;
            }
        } else if (value instanceof Optional<?> opt && opt.isPresent()) return firstOrNull(opt.get(), type);
        return null;
    }

    private static boolean isSearched(Object value) {
        return value instanceof ChangeInfo || value instanceof EventInfo || value instanceof ChangeDetail;
    }

    private static Object read(MethodHandle accessor, Object record) {
        try {
            return (Object) accessor.invokeExact(record);
        } catch (Throwable e) {
            throw new IllegalArgumentException("Could not read: " + record.getClass().getSimpleName(), e);
        }
    }

    private static MethodHandle[] accessorsFor(Class<?> record, Class<?> type) {
        final Map<Class<?>, MethodHandle[]> byType = ACCESSORS.get(record);
        final MethodHandle[] known = byType.get(type);
        if (known != null) return known;

        final List<MethodHandle> accessors = new ArrayList<>(); // In declaration order
        for (RecordComponent component : record.getRecordComponents()) {
            if (!mayHave(component.getGenericType(), type, new HashSet<>())) continue;
            try {
                accessors.add(MethodHandles.lookup().unreflect(component.getAccessor())
                    .asType(MethodType.methodType(Object.class, Object.class)));
            } catch (IllegalAccessException e) {
                throw new IllegalArgumentException("Could not read: " + record.getSimpleName(), e);
            }
        }
        final MethodHandle[] result = accessors.toArray(MethodHandle[]::new);
        byType.put(type, result);
        return result;
    }

    /// @return whether something declared as {@code declared} could be, or have, a {@code type}. True whenever it's not certain.
    /// @param checked the records already being checked, since a record can have itself.
    private static boolean mayHave(Type declared, Class<?> type, Set<Class<?>> checked) {
        final Class<?> raw;
        switch (declared) {
            case Class<?> c -> raw = MethodType.methodType(c).wrap().returnType(); // int -> Integer
            case ParameterizedType p -> raw = (Class<?>) p.getRawType();
            case WildcardType w -> { return mayHave(w.getUpperBounds()[0], type, checked); }
            default -> { return true; }
        }
        if (mayBeBoth(raw, type)) return true;
        // What's in it
        if (raw == List.class || raw == Optional.class)
            return !(declared instanceof ParameterizedType p) || mayHave(p.getActualTypeArguments()[0], type, checked);
        if (raw.isRecord() && SEARCHED.stream().anyMatch(i -> i.isAssignableFrom(raw))) {
            if (!checked.add(raw)) return false; // Already being checked
            for (RecordComponent component : raw.getRecordComponents())
                if (mayHave(component.getGenericType(), type, checked)) return true;
            return false;
        }
        // Something declared more broadly could be one of those.
        return SEARCHED.stream().anyMatch(i -> mayBeBoth(raw, i)) || mayBeBoth(raw, List.class) || mayBeBoth(raw, Optional.class);
    }

    /// @return whether an object could be an instance of both classes.
    private static boolean mayBeBoth(Class<?> a, Class<?> b) {
        if (a.isAssignableFrom(b) || b.isAssignableFrom(a)) return true;
        if (Modifier.isFinal(a.getModifiers()) || Modifier.isFinal(b.getModifiers())) return false;
        if (a.isSealed()) {
            for (Class<?> permitted : a.getPermittedSubclasses()) if (mayBeBoth(permitted, b)) return true;
            return false;
        }
        if (b.isSealed()) return mayBeBoth(b, a);
        return a.isInterface() || b.isInterface();
    }
}
