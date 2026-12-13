package de.photon.anticheataddition.modules.checks.inventory;

import de.photon.anticheataddition.modules.ViolationModule;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.user.data.batch.InventoryBatch;
import de.photon.anticheataddition.user.data.batch.InventoryBatch.InventoryClick;
import de.photon.anticheataddition.util.datastructure.batch.SyncBatchProcessor;
import de.photon.anticheataddition.util.mathematics.MathUtil;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Processes each completed batch synchronously for both inventory timing checks.
 * The parent owns the subscription. Each child retains its own enable setting, bypass and VL.
 */
final class InventoryBatchProcessor extends SyncBatchProcessor<InventoryClick>
{
    InventoryBatchProcessor(ViolationModule module)
    {
        super(module, Set.of(InventoryBatch.INVENTORY_BATCH_EVENTBUS));
    }

    @Override
    public void processBatch(User user, List<InventoryClick> batch)
    {
        InventoryAverageHeuristic.INSTANCE.checkDelays(user, batch);
        InventoryStatistical.INSTANCE.checkDelays(user, batch);
    }

    /**
     * Returns absolute millisecond differences between adjacent clicks in the same top inventory.
     * Switching inventories skips just that interval. Returning to an earlier inventory does
     * not connect the new click to a click before the switch.
     */
    static long[] clickDelays(List<InventoryClick> clicks)
    {
        if (clicks.size() < 2) return new long[0];

        final long[] delays = new long[clicks.size() - 1];
        int count = 0;
        var previous = clicks.getFirst();
        for (int i = 1; i < clicks.size(); ++i) {
            final var current = clicks.get(i);
            if (previous.inventory().equals(current.inventory())) {
                delays[count++] = MathUtil.absDiff(previous.time(), current.time());
            }
            previous = current;
        }
        return count == delays.length ? delays : Arrays.copyOf(delays, count);
    }
}
