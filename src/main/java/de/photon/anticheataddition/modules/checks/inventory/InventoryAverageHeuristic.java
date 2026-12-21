package de.photon.anticheataddition.modules.checks.inventory;

import de.photon.anticheataddition.modules.ViolationModule;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.user.data.batch.InventoryBatch.InventoryClick;
import de.photon.anticheataddition.util.log.Log;
import de.photon.anticheataddition.util.mathematics.DataUtil;
import de.photon.anticheataddition.util.violationlevels.Flag;
import de.photon.anticheataddition.util.violationlevels.ViolationLevelManagement;
import de.photon.anticheataddition.util.violationlevels.ViolationManagement;

import java.util.Arrays;
import java.util.List;

/** Scores fast, regular click delays while allowing for misclicks. */
public final class InventoryAverageHeuristic extends ViolationModule
{
    public static final InventoryAverageHeuristic INSTANCE = new InventoryAverageHeuristic();

    private static final int MIN_DELAYS = 8;

    private InventoryAverageHeuristic()
    {
        super("Inventory.parts.AverageHeuristic");
    }

    /**
     * Scores the Bukkit click delays after outlier removal. The score uses
     * the sum of squared deviations, so the scale depends on the number of delays.
     * Misclicks carry over when the score is too low to flag.
     */
    void checkDelays(User user, List<InventoryClick> batch)
    {
        if (!this.isEnabled() || User.isUserInvalid(user, this)) return;

        final long[] raw = InventoryBatchProcessor.clickDelays(batch);
        final var counter = user.getData().counter.inventoryAverageHeuristicsMisclicks;
        // Switching inventories too often leaves too few comparable clicks in this batch.
        if (raw.length < MIN_DELAYS) {
            counter.setToZero();
            return;
        }

        Log.finer(() -> "Inventory-Debug | Player: %s | Average-Heuristics | Raw: %s".formatted(user.getPlayer().getName(), Arrays.toString(raw)));
        final long[] delays = DataUtil.removeOutliers(2, raw);
        final long misses = counter.getCounter();
        final double averageMillis = DataUtil.average(delays);
        final double sumOfSquaredDeviations = DataUtil.sumOfSquaredDeviations(averageMillis, delays);
        final int vl = calculateVl(sumOfSquaredDeviations, averageMillis, misses);

        Log.finer(() -> "Inventory-Debug | Player: %s | Average-Heuristics | (SSD: %f | AVG: %f | MISS: %d | VL: %d)".formatted(user.getPlayer().getName(), sumOfSquaredDeviations, averageMillis, misses, vl));
        if (vl <= 0) return;

        final int addedVl = Math.min(vl, 70);
        getManagement().flag(Flag.of(user)
                                 .setAddedVl(addedVl)
                                 .setDebug(() -> "Inventory-Debug | Player: %s has constant click delays. (SSD: %f | AVG: %f | MISS: %d | VL: %d)".formatted(user.getPlayer().getName(), sumOfSquaredDeviations, averageMillis, misses, addedVl)));
        counter.setToZero();
    }

    private static int calculateVl(double sumOfSquaredDeviations, double averageMillis, long misses)
    {
        // Shorter average delays increase the weight. The curve approaches 0.5 for slow clicks.
        final double averageTicks = averageMillis / 50;
        final double weight = -1.3 * Math.tanh(0.15 * averageTicks - 1) + 1.8;
        final double score = 40000 / (sumOfSquaredDeviations + 1) * weight / (misses + 1);
        return (int) (score - 25);
    }

    @Override
    protected ViolationManagement createViolationManagement()
    {
        return ViolationLevelManagement.builder(this)
                                       .emptyThresholdManagement()
                                       .withDecay(160, 1).build();
    }
}
