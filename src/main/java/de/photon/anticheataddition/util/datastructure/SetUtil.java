package de.photon.anticheataddition.util.datastructure;

import lombok.experimental.UtilityClass;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collector;
import java.util.stream.Collectors;

@UtilityClass
public final class SetUtil
{
    /**
     * Collects into an unmodifiable EnumSet using only JDK APIs for compatibility with Minecraft 1.8's Guava.
     */
    public static <E extends Enum<E>> Collector<E, ?, Set<E>> toImmutableEnumSet(Class<E> enumType)
    {
        return Collectors.collectingAndThen(Collectors.toCollection(() -> EnumSet.noneOf(enumType)), Collections::unmodifiableSet);
    }

    /**
     * Searches for an occurrence of any element of searchFor in toBeSearched.
     */
    public static <T> boolean containsAny(Set<T> searchFor, Set<T> toBeSearched)
    {
        for (T t : searchFor) if (toBeSearched.contains(t)) return true;
        return false;
    }

    /**
     * This computes the difference of two {@link Set}s.
     * Compared to {@link com.google.common.collect.Sets#difference(Set, Set)} this actually computes the {@link Set} and does not return a view, therefore guaranteeing that
     * all computations are only performed once.
     */
    public static <T> Set<T> difference(Set<T> from, Set<T> remove)
    {
        final Set<T> result = new HashSet<>();
        for (T entity : from) {
            if (!remove.contains(entity)) result.add(entity);
        }
        return result;
    }
}
