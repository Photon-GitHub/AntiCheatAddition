package de.photon.anticheataddition.util.datastructure;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.stream.Stream;


class SetUtilTest
{
    @Test
    void containsAny()
    {
        final var first = EnumSet.of(TestEnum.TEST1, TestEnum.TEST2);
        Assertions.assertTrue(SetUtil.containsAny(first, EnumSet.of(TestEnum.TEST2)));
        Assertions.assertFalse(SetUtil.containsAny(first, EnumSet.of(TestEnum.TEST3)));
        Assertions.assertFalse(SetUtil.containsAny(EnumSet.noneOf(TestEnum.class), first));
    }

    @Test
    void enumSetCollectorTest()
    {
        final var result = Arrays.stream(TestEnum.values()).collect(SetUtil.toImmutableEnumSet(TestEnum.class));
        Assertions.assertIterableEquals(EnumSet.allOf(TestEnum.class), result);

        Assertions.assertThrows(UnsupportedOperationException.class, () -> result.remove(TestEnum.TEST1));
        Assertions.assertThrows(UnsupportedOperationException.class, () -> result.add(TestEnum.TEST1));
    }

    @Test
    void emptyEnumSetIsUnmodifiable()
    {
        final var result = Stream.<TestEnum>empty().collect(SetUtil.toImmutableEnumSet(TestEnum.class));
        Assertions.assertTrue(result.isEmpty());
        Assertions.assertThrows(UnsupportedOperationException.class, () -> result.add(TestEnum.TEST1));
    }

    @Test
    void parallelEnumSetPreservesDeclarationOrderAndRemovesDuplicates()
    {
        final var result = Stream.of(TestEnum.TEST3, TestEnum.TEST1, TestEnum.TEST3).parallel()
                                 .collect(SetUtil.toImmutableEnumSet(TestEnum.class));
        Assertions.assertIterableEquals(EnumSet.of(TestEnum.TEST1, TestEnum.TEST3), result);
        Assertions.assertThrows(UnsupportedOperationException.class, result::clear);
    }

    @Test
    void differenceTest()
    {
        final var first = EnumSet.allOf(TestEnum.class);
        final var second = EnumSet.of(TestEnum.TEST1, TestEnum.TEST2);

        final var result = EnumSet.noneOf(TestEnum.class);
        result.addAll(SetUtil.difference(first, second));

        Assertions.assertIterableEquals(EnumSet.complementOf(second), result);
    }

    private enum TestEnum
    {
        TEST1,
        TEST2,
        TEST3,
        TEST4,
        TEST5
    }
}
