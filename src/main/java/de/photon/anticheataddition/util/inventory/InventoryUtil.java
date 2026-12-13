package de.photon.anticheataddition.util.inventory;

import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.ServerVersion;
import de.photon.anticheataddition.util.mathematics.MathUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Maps raw slots in Bukkit inventory views and provides version-specific inventory operations. */
public sealed interface InventoryUtil permits LegacyInventoryUtil, OldInventoryUtil
{
    /** Selects the layout and hand API for the server running the plugin. */
    InventoryUtil INSTANCE = ServerVersion.is18() ? new LegacyInventoryUtil()
                                                  : (ServerVersion.MC120.activeIsLaterOrEqual() ? new ModernInventoryUtil() : new OldInventoryUtil());

    /**
     * Maps a raw slot into the lower player grid and accounts for the gap above the hotbar.
     *
     * @param startSlot the first raw slot in the player grid
     * @param rawSlot   the raw slot to locate
     */
    static Optional<SlotLocation> lowerInventoryLocation(int startSlot, int rawSlot)
    {
        final int normalizedSlot = rawSlot - startSlot;
        final int x = normalizedSlot % 9;
        // 3.5 is the normal (tested) distance.
        final int row = normalizedSlot / 9;
        double y = row + 3.5D;

        // Hotbar handling.
        if (normalizedSlot >= 27) y += 0.25D;
        return SlotLocation.opOf(x, y);
    }

    /**
     * Checks if an {@link Inventory} is empty.
     */
    static boolean isInventoryEmpty(Inventory inventory)
    {
        for (ItemStack content : inventory.getContents()) {
            if (content != null) return false;
        }
        return true;
    }

    /**
     * This schedules an {@link Inventory} update to be executed synchronously in the next server tick
     *
     * @param player the {@link Player} who's {@link Inventory} should be updated.
     */
    static void syncUpdateInventory(Player player)
    {
        Bukkit.getScheduler().runTask(AntiCheatAddition.getInstance(), player::updateInventory);
    }

    /**
     * Gets the content of the main hand for version 1.8.8 or the content of both hands in higher versions.
     *
     * @return an {@link List} which contains all the {@link ItemStack}s a player has: 1 in MC 1.8.8 and 2 in higher versions.
     */
    List<ItemStack> getHandContents(final Player player);

    /**
     * Calculates the screen distance between two raw slots in the same inventory view.
     *
     * @param rawSlotOne   the first raw slot
     * @param rawSlotTwo   the second raw slot
     * @param topInventory the top inventory defining the raw-slot layout
     *
     * @return the distance between the two slots, or empty if locating the slots failed.
     */
    static OptionalDouble distanceBetweenSlots(final int rawSlotOne, final int rawSlotTwo, @NotNull final Inventory topInventory)
    {
        final var first = INSTANCE.locateSlot(rawSlotOne, topInventory);
        final var second = INSTANCE.locateSlot(rawSlotTwo, topInventory);

        return first.isPresent() && second.isPresent() ? OptionalDouble.of(first.get().distance(second.get())) : OptionalDouble.empty();
    }

    /**
     * Locates a slot in either half of the inventory screen, using the upper-left corner as the
     * coordinate origin. The top inventory determines the layout and the lower grid's raw-slot offset.
     * Horse, donkey and mule inventories are unsupported.
     *
     * @param rawSlot      the view-wide slot number from {@link org.bukkit.event.inventory.InventoryClickEvent#getRawSlot()}
     * @param topInventory the upper inventory from {@link org.bukkit.event.inventory.InventoryEvent#getInventory()}
     *
     * @return the coordinates of a slot, or empty if it is invalid or unsupported.
     *
     * @see <a href="https://wiki.vg/Inventory">https://wiki.vg/Inventory</a>
     */
    Optional<SlotLocation> locateSlot(int rawSlot, final Inventory topInventory);

    record SlotLocation(double x, double y)
    {
        public static final SlotLocation DUMMY = new SlotLocation(0, 0);

        static Optional<SlotLocation> opOf(double x, double y)
        {
            return Optional.of(new SlotLocation(x, y));
        }

        public double distance(SlotLocation other)
        {
            return MathUtil.fastHypot(x - other.x, y - other.y);
        }
    }
}
