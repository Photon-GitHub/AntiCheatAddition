package de.photon.anticheataddition.util.minecraft.tps;

import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.util.datastructure.statistics.MovingLongStatistics;
import org.bukkit.Bukkit;

/**
 * This util provides methods to get information from the server that is usually hidden.
 */
final class ModernTPSProvider implements TPSProvider
{
    private static final int RESOLUTION = 40;

    // Start at 20 TPS with 50 ms per tick, expressed in nanoseconds.
    private final MovingLongStatistics tickIntervals = new MovingLongStatistics(RESOLUTION, 50_000_000L);
    private long lastTick = System.nanoTime();

    public ModernTPSProvider()
    {
        Bukkit.getScheduler().runTaskTimer(AntiCheatAddition.getInstance(), () -> {
            final long curr = System.nanoTime();
            // Add the tick time difference as a data point.
            tickIntervals.add(curr - this.lastTick);
            this.lastTick = curr;
        }, 1L, 1L);
    }

    @Override
    public double getTPS()
    {
        final double averageNanos = tickIntervals.getAverage();
        return averageNanos <= 0 ? 20.0 : Math.min(1_000_000_000D / averageNanos, 20.0);
    }
}
