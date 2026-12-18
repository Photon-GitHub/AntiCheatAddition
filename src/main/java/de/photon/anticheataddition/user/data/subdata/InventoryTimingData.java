package de.photon.anticheataddition.user.data.subdata;

import lombok.Getter;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/**
 * Per-player timing for Inventory.Statistical. Only the packet handoff crosses threads.
 * The synchronous inventory check owns the samples and the previous window's evidence.
 */
public final class InventoryTimingData
{
    private static final long MAX_PACKET_AGE = TimeUnit.MILLISECONDS.toNanos(150);
    private static final long MAX_PAUSE = TimeUnit.SECONDS.toNanos(10);
    private static final int WINDOW_SIZE = 56;

    public enum Match { NONE, INITIAL, CONFIRMED }

    private int receivedClicks;
    private long pendingArrival;
    private boolean ambiguous;

    // Snapshot on the server thread. Even packets skipped by the inventory filters count.
    @Getter private int clickNumber;

    private double[] delays;
    private int count;
    private long lastArrival;
    private double previousMean;
    private double previousDeviation;

    /** Record arrival before the server batches clicks into ticks. No packet contents are needed. */
    public synchronized void receive(long now)
    {
        ambiguous = pendingArrival != 0 && now - pendingArrival <= MAX_PACKET_AGE;
        pendingArrival = now;
        ++receivedClicks;
    }

    /**
     * Consume the pending timestamp once per Bukkit click, even if the click will be skipped.
     * Discard stale timestamps and bursts that cannot be matched unambiguously.
     */
    public synchronized long takeArrival(long now)
    {
        clickNumber = receivedClicks;
        final long arrival = pendingArrival;
        pendingArrival = 0;
        final long age = now - arrival;
        return ambiguous || age < 0 || age > MAX_PACKET_AGE ? 0 : arrival;
    }

    /** Discard both incomplete samples and prior matches after a break in activity. */
    public void reset()
    {
        count = 0;
        lastArrival = 0;
        previousDeviation = 0;
    }

    /**
     * Records one pair of adjacent, accepted clicks in the same inventory.
     * Missing or ambiguous packet times break adjacency. Never substitute a tick timestamp.
     *
     * @return a first match, a confirmation of the preceding window, or NONE for incomplete or rejected samples
     */
    public Match record(long from, long to)
    {
        if (from == 0 || to == 0) return Match.NONE;
        if (lastArrival != 0 && (from - lastArrival < 0 || from - lastArrival > MAX_PAUSE)) reset();
        final long elapsed = to - from;
        if (elapsed <= 0 || elapsed > MAX_PAUSE) {
            reset();
            return Match.NONE;
        }

        lastArrival = to;
        if (delays == null) delays = new double[WINDOW_SIZE];
        delays[count++] = elapsed / 1_000_000.0;
        if (count < WINDOW_SIZE) return Match.NONE;
        count = 0;

        double sum = 0;
        for (double delay : delays) sum += delay;
        final double mean = sum / WINDOW_SIZE;
        double squared = 0;
        for (double delay : delays) squared += (delay - mean) * (delay - mean);
        final double deviation = Math.sqrt(squared / WINDOW_SIZE);

        // Restrict the check to rapid interaction. Nearly constant delays belong to AverageHeuristic.
        if (mean > 350 || deviation < 10 || !matchesUniformNoise(mean, deviation)) {
            previousDeviation = 0;
            return Match.NONE;
        }

        // A fixed delay with the same amount of noise should keep both its center and spread.
        final boolean confirmed = previousDeviation > 0 &&
                                  Math.abs(mean - previousMean) <= 0.6 * previousDeviation &&
                                  deviation <= 1.5 * previousDeviation && previousDeviation <= 1.5 * deviation;
        previousMean = mean;
        previousDeviation = deviation;
        return confirmed ? Match.CONFIRMED : Match.INITIAL;
    }

    /**
     * Standardize by mean and population deviation so different base delays and noise widths
     * use the same reference. Keep the tails intact. Trimming them makes bell-shaped samples
     * look artificially uniform. The cutoffs are empirical tolerances, not significance levels.
     */
    private boolean matchesUniformNoise(double mean, double deviation)
    {
        double previous = 0;
        double lagProduct = 0;
        double fourthMoment = 0;
        for (int i = 0; i < WINDOW_SIZE; ++i) {
            final double z = (delays[i] - mean) / deviation;
            // A standardized uniform distribution ends at +/-sqrt(3). Allow some arrival jitter.
            if (Math.abs(z) > 2.15) return false;
            lagProduct += previous * z;
            fourthMoment += z * z * z * z;
            previous = z;
        }

        // Reject strong trends or alternation, and heavy tails (uniform kurtosis is 1.8).
        if (Math.abs(lagProduct) > 0.31 * WINDOW_SIZE || fourthMoment > 2.15 * WINDOW_SIZE) return false;

        // Some clients choose an integer number of ticks. Their delays form separate groups
        // even at packet precision, so use the frequency of each tick count in that case.
        if (matchesUniformTicks()) return true;

        // Compare every order statistic with the midpoint of its equal-probability interval.
        // This rejects gaps and clusters even when the moments look plausible.
        Arrays.sort(delays);
        double squaredError = 0;
        for (int i = 0; i < WINDOW_SIZE; ++i) {
            final double expected = Math.sqrt(3) * ((2.0 * i + 1) / WINDOW_SIZE - 1);
            final double error = (delays[i] - mean) / deviation - expected;
            squaredError += error * error;
        }
        return squaredError <= WINDOW_SIZE * 0.155 * 0.155;
    }

    /**
     * Require at least four consecutive whole-tick choices and fairly even counts.
     * The chi-squared distance is a shape tolerance, not a p-value. Limit this model
     * to clicks within 15 ms of a tick boundary to avoid rounding continuous noise into it.
     */
    private boolean matchesUniformTicks()
    {
        final int[] counts = new int[16];
        int min = counts.length;
        int max = 0;
        for (double delay : delays) {
            final int ticks = (int) Math.round(delay / 50);
            if (ticks < 1 || ticks >= counts.length || Math.abs(delay - ticks * 50) > 15) return false;
            counts[ticks]++;
            min = Math.min(min, ticks);
            max = Math.max(max, ticks);
        }

        final int choices = max - min + 1;
        if (choices < 4) return false;
        final double expected = (double) WINDOW_SIZE / choices;
        double chiSquared = 0;
        for (int ticks = min; ticks <= max; ++ticks) {
            if (counts[ticks] == 0) return false;
            final double difference = counts[ticks] - expected;
            chiSquared += difference * difference / expected;
        }
        return chiSquared <= 2.25 * (choices - 1);
    }
}
