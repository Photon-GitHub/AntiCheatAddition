package de.photon.anticheataddition.user;

import de.photon.anticheataddition.user.data.subdata.InventoryTimingData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.function.DoubleSupplier;

import static org.junit.jupiter.api.Assertions.*;

final class InventoryTimingDataTest
{
    private final InventoryTimingData timing = new InventoryTimingData();
    private long now = TimeUnit.SECONDS.toNanos(1);

    @Test
    void timestampsAreSingleUseAndAmbiguousOrLateArrivalsAreDiscarded()
    {
        assertEquals(0, timing.takeArrival(now));
        timing.receive(now);
        assertEquals(now, timing.takeArrival(now + 50_000_000));
        assertEquals(1, timing.getClickNumber());
        assertEquals(0, timing.takeArrival(now + 51_000_000));

        timing.receive(now);
        timing.receive(now + 1);
        assertEquals(0, timing.takeArrival(now + 2));
        timing.receive(now);
        assertEquals(0, timing.takeArrival(now + 151_000_000));
        timing.receive(now);
        assertEquals(now, timing.takeArrival(now + 1));
        assertEquals(5, timing.getClickNumber());
    }

    private boolean add(double millis)
    {
        final long from = now;
        now += Math.round(millis * 1_000_000);
        return timing.record(from, now);
    }

    /** Permute the same evenly spaced values without creating a trend or alternating pattern. */
    private boolean window(int base, int step)
    {
        final var random = new Random(43);
        final var values = new ArrayList<Integer>();
        for (int i = 0; i < 80; ++i) values.add(base + step * i);
        Collections.shuffle(values, random);
        for (int i = 0; i < 79; ++i) assertFalse(add(values.get(i)));
        return add(values.getLast());
    }

    @Test
    void confirmationRequiresStableBaseAndSpread()
    {
        assertFalse(window(90, 1));
        assertFalse(window(220, 1));
        assertFalse(window(141, 3));
        assertTrue(window(141, 3));
        assertFalse(window(400, 1));
        assertFalse(window(400, 1));
    }

    @Test
    void missingTimingsDoNotCountAndIdleTimeClearsEvidence()
    {
        assertFalse(window(80, 2));
        for (int i = 0; i < 160; ++i) {
            assertFalse(timing.record(0, now));
            assertFalse(timing.record(now, 0));
        }
        assertTrue(window(80, 2));
        now += TimeUnit.SECONDS.toNanos(11);
        assertFalse(window(80, 2));
        assertFalse(add(11_000));
        assertFalse(window(80, 2));
        timing.reset();
        assertFalse(window(80, 2));
    }

    @Test
    void fixedDelaysTrendsAndAlternationAreNotIndependentUniformNoise()
    {
        for (int i = 0; i < 240; ++i) assertFalse(add(150));
        for (int i = 0; i < 240; ++i) assertFalse(add(100 + i % 80));
        for (int i = 0; i < 240; ++i) assertFalse(add(i % 2 == 0 ? 100 : 200));
    }

    /** Each trial starts without history and contains exactly two independent windows. */
    private int confirmations(DoubleSupplier sample)
    {
        int matches = 0;
        for (int trial = 0; trial < 500; ++trial) {
            timing.reset();
            for (int i = 0; i < 160; ++i) {
                if (add(Math.max(1, sample.getAsDouble()))) matches++;
            }
        }
        return matches;
    }

    @Test
    void separatesUniformNoiseFromOtherDistributionsAtTheSameScale()
    {
        final var random = new Random(24353);
        // All three continuous distributions have the same theoretical mean and variance.
        assertTrue(confirmations(() -> random.nextDouble(100, 300)) > 400);
        assertTrue(confirmations(() -> random.nextGaussian(200, 200 / Math.sqrt(12))) < 5);
        assertTrue(confirmations(() -> 200 + (random.nextDouble() - random.nextDouble()) * Math.sqrt(20_000)) < 25);
        assertTrue(confirmations(() -> random.nextInt(2, 7) * 50) > 300);
        assertTrue(confirmations(() -> Math.round(random.nextGaussian(4, 1)) * 50) < 5);
    }
}
