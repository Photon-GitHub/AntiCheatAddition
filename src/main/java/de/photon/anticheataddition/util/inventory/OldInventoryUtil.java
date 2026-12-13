package de.photon.anticheataddition.util.inventory;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Optional;

/** Inventory mapping for Java Edition 1.9 through 1.19. */
sealed class OldInventoryUtil implements InventoryUtil permits ModernInventoryUtil
{
    @Override
    public List<ItemStack> getHandContents(final Player player)
    {
        return List.of(player.getInventory().getItemInMainHand(), player.getInventory().getItemInOffHand());
    }

    @Override
    public Optional<SlotLocation> locateSlot(int rawSlot, final Inventory topInventory)
    {
        // Invalid slot (including the -999 outside raw slot constant)
        if (rawSlot < 0) return Optional.empty();

        switch (topInventory.getType()) {
            case CHEST, ENDER_CHEST, BARREL, SHULKER_BOX -> {
                /*
                 * 0                         -                       8
                 *
                 * 9                         -                       17
                 *
                 * 18                        -                       26
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 27                        -                       35
                 *
                 * 36                        -                       44
                 *
                 * 45                        -                       53
                 * ------------------------------------------------------
                 * 54                        -                       62
                 */
                // There are custom chest sizes (from 0 to 54!)
                final int size = topInventory.getSize();
                final int row = rawSlot / 9;
                if (rawSlot < size) return SlotLocation.opOf(rawSlot % 9, row);
                return InventoryUtil.lowerInventoryLocation(size, rawSlot);
            }
            case DISPENSER, DROPPER -> {
                // Dispenser and Dropper have the same layout
                /*
                 *                   0       1       2
                 *
                 *                   3       4       5
                 *
                 *                   6       7       8
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 9                         -                       17
                 *
                 * 18                        -                       26
                 *
                 * 27                        -                       35
                 * ------------------------------------------------------
                 * 36                        -                       44
                 */
                // In the dispenser - part
                final int row = rawSlot / 3;
                if (rawSlot < 9) return SlotLocation.opOf(4D + rawSlot % 3, row);
                return InventoryUtil.lowerInventoryLocation(9, rawSlot);
            }
            case FURNACE, BLAST_FURNACE, SMOKER -> {
                /*
                 *                 0
                 *
                 *                                    2
                 *
                 *                 1
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 3                         -                       11
                 *
                 * 12                        -                       20
                 *
                 * 21                        -                       29
                 * ------------------------------------------------------
                 * 30                        -                       38
                 */
                return switch (rawSlot) {
                    case 0 -> SlotLocation.opOf(2.5, 0);
                    case 1 -> SlotLocation.opOf(2.5, 2);
                    case 2 -> SlotLocation.opOf(6, 1);
                    default -> InventoryUtil.lowerInventoryLocation(3, rawSlot);
                };
            }
            case WORKBENCH -> {
                /*
                 *          1       2       3
                 *
                 *          4       5       6            0
                 *
                 *          7       8       9
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 10                        -                       18
                 *
                 * 19                        -                       27
                 *
                 * 28                        -                       36
                 * ------------------------------------------------------
                 * 37                        -                       45
                 */
                return switch (rawSlot) {
                    case 0 -> SlotLocation.opOf(6.5D, 1D);
                    case 1, 2, 3 -> SlotLocation.opOf(rawSlot + 0.25, 0D);
                    case 4, 5, 6 -> SlotLocation.opOf(rawSlot - 3 + 0.25, 1D);
                    case 7, 8, 9 -> SlotLocation.opOf(rawSlot - 6 + 0.25, 2D);
                    default -> InventoryUtil.lowerInventoryLocation(10, rawSlot);
                };
            }
            case ENCHANTING -> {
                /*
                 *
                 *
                 *    0    1
                 *
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 2                         -                       10
                 *
                 * 11                        -                       19
                 *
                 * 20                        -                       28
                 * ------------------------------------------------------
                 * 29                        -                       37
                 */
                return switch (rawSlot) {
                    case 0 -> SlotLocation.opOf(0.4, 2.6);
                    case 1 -> SlotLocation.opOf(1.5, 2.6);
                    default -> InventoryUtil.lowerInventoryLocation(2, rawSlot);
                };
            }
            case MERCHANT -> {
                /*
                 *
                 *
                 *       0           1                      2
                 *
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 3                         -                       11
                 *
                 * 12                        -                       20
                 *
                 * 21                        -                       29
                 * ------------------------------------------------------
                 * 30                        -                       38
                 */
                return switch (rawSlot) {
                    case 0 -> SlotLocation.opOf(1.5, 1);
                    case 1 -> SlotLocation.opOf(3, 1);
                    case 2 -> SlotLocation.opOf(6.3, 1);
                    default -> InventoryUtil.lowerInventoryLocation(3, rawSlot);
                };
            }
            case SMITHING -> {
                return locateSmithingSlot(rawSlot);
            }
            case ANVIL -> {
                /*
                 *
                 *
                 *       0                 1                      2
                 *
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 3                         -                       11
                 *
                 * 12                        -                       20
                 *
                 * 21                        -                       29
                 * ------------------------------------------------------
                 * 30                        -                       38
                 */
                return locateAnvilSlot(rawSlot);
            }
            case BEACON -> {
                /*
                 *
                 *
                 *                                        0
                 *
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 1                         -                       9
                 *
                 * 10                        -                       18
                 *
                 * 19                        -                       27
                 * ------------------------------------------------------
                 * 28                        -                       36
                 */
                if (rawSlot == 0) return SlotLocation.opOf(5.5, 2);
                return InventoryUtil.lowerInventoryLocation(1, rawSlot);
            }
            case HOPPER -> {
                /*
                 *
                 *
                 *           0       1       2       3       4
                 *
                 *
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 5                         -                       13
                 *
                 * 14                        -                       22
                 *
                 * 23                        -                       31
                 * ------------------------------------------------------
                 * 32                        -                       40
                 */
                if (rawSlot <= 4) return SlotLocation.opOf(2D + rawSlot, 1D);
                return InventoryUtil.lowerInventoryLocation(5, rawSlot);
            }
            case BREWING -> {
                /*
                 *      4                    3
                 *
                 *
                 *                     0           2
                 *                           1
                 * ------------------------------------------------------
                 * ------------------------------------------------------
                 * 5                         -                       13
                 *
                 * 14                        -                       22
                 *
                 * 23                        -                       31
                 * ------------------------------------------------------
                 * 32                        -                       40
                 */
                return switch (rawSlot) {
                    case 0 -> SlotLocation.opOf(5.3, 1.5);
                    case 1 -> SlotLocation.opOf(4, 2);
                    case 2 -> SlotLocation.opOf(2.6, 1.5);
                    case 3 -> SlotLocation.opOf(4, 0);
                    case 4 -> SlotLocation.opOf(0.5, 0);
                    default -> InventoryUtil.lowerInventoryLocation(5, rawSlot);
                };
            }
            /*
             *      0
             *
             *                                          2
             *      1
             *
             * ------------------------------------------------------
             * ------------------------------------------------------
             * 5                         -                       13
             *
             * 14                        -                       22
             *
             * 23                        -                       31
             * ------------------------------------------------------
             * 32                        -                       40
             */
            case CARTOGRAPHY -> {
                return switch (rawSlot) {
                    case 0 -> SlotLocation.opOf(0.5, 0);
                    case 1 -> SlotLocation.opOf(0.5, 2);
                    case 2 -> SlotLocation.opOf(7.5, 1.3);
                    default -> InventoryUtil.lowerInventoryLocation(3, rawSlot);
                };
            }
            /*
             *                 0
             *
             *                 1                         2
             *
             *
             * ------------------------------------------------------
             * ------------------------------------------------------
             * 5                         -                       13
             *
             * 14                        -                       22
             *
             * 23                        -                       31
             * ------------------------------------------------------
             * 32                        -                       40
             */
            case GRINDSTONE -> {
                return switch (rawSlot) {
                    case 0 -> SlotLocation.opOf(2.3, 0);
                    case 1 -> SlotLocation.opOf(2.3, 1);
                    case 2 -> SlotLocation.opOf(6.6, 0.6);
                    default -> InventoryUtil.lowerInventoryLocation(3, rawSlot);
                };
            }
            case CRAFTING, PLAYER -> {
                /* Player Inventory
                 * 5
                 * 6                            1   2
                 *                                         ->      0
                 * 7                            3   4
                 *
                 * 8                       45
                 * ------------------------------------------------------
                 * 9                         -                       17
                 *
                 * 18                        -                       26
                 *
                 * 27                        -                       35
                 * ------------------------------------------------------
                 * 36                        -                       44
                 * */
                return switch (rawSlot) {
                    // Crafting slots
                    case 0 -> SlotLocation.opOf(7.5, 1.5);
                    case 1 -> SlotLocation.opOf(4.5, 1);
                    case 2 -> SlotLocation.opOf(5.5, 1);
                    case 3 -> SlotLocation.opOf(4.5, 2);
                    case 4 -> SlotLocation.opOf(5.5, 2);
                    // Armor slots.
                    case 5, 6, 7, 8 -> SlotLocation.opOf(0D, rawSlot - 5D);
                    // Shield slot.
                    case 45 -> SlotLocation.opOf(3.6D, 3);
                    default -> InventoryUtil.lowerInventoryLocation(9, rawSlot);
                };
            }
            default -> {
                // CREATIVE (false positives), and a few rare inventories (like looms).
                return Optional.empty();
            }
        }
    }

    /**
     * Maps a nonnegative raw slot in a smithing view. The original smithing table uses the same
     * two inputs, result slot and player inventory offsets as an anvil.
     */
    Optional<SlotLocation> locateSmithingSlot(int rawSlot)
    {
        return locateAnvilSlot(rawSlot);
    }

    /** Maps inputs 0–1, result 2, and the player inventory starting at raw slot 3. */
    private static Optional<SlotLocation> locateAnvilSlot(int rawSlot)
    {
        return switch (rawSlot) {
            case 0 -> SlotLocation.opOf(1, 1.5);
            case 1 -> SlotLocation.opOf(3.6, 1.5);
            case 2 -> SlotLocation.opOf(7, 1.5);
            default -> InventoryUtil.lowerInventoryLocation(3, rawSlot);
        };
    }
}
