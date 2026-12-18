package de.photon.anticheataddition.user.data.batch;

import com.google.common.eventbus.EventBus;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.util.datastructure.batch.Batch;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/**
 * Groups each player's accepted inventory clicks into non-overlapping batches of 15.
 * A click in a different top inventory breaks the timing sequence without starting a new batch.
 */
public final class InventoryBatch extends Batch<InventoryBatch.InventoryClick>
{
    public static final EventBus INVENTORY_BATCH_EVENTBUS = new EventBus();

    public InventoryBatch(@NotNull User user)
    {
        super(INVENTORY_BATCH_EVENTBUS, user, 15);
    }

    /**
     * @param time         Bukkit click time in milliseconds for AverageHeuristic
     * @param arrivalNanos monotonic packet timestamp for Statistical, or zero when unavailable
     * @param clickNumber  packet sequence number before Bukkit click filtering
     * @param inventory    top inventory of the view, even for clicks in the player's lower inventory
     */
    public record InventoryClick(long time, @NotNull Inventory inventory, long arrivalNanos, int clickNumber)
    {
        public InventoryClick(long time, Inventory inventory)
        {
            this(time, inventory, 0, 0);
        }

        /** Records an accepted click without resolving its slot layout. */
        public static InventoryClick fromClickEvent(@NotNull final InventoryClickEvent event, long arrivalNanos, int clickNumber)
        {
            return new InventoryClick(System.currentTimeMillis(), event.getInventory(), arrivalNanos, clickNumber);
        }
    }
}
