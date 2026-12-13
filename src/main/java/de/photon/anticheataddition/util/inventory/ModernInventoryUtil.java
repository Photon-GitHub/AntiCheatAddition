package de.photon.anticheataddition.util.inventory;

import java.util.Optional;

/** Inventory layouts for Java Edition 1.20 and later. */
final class ModernInventoryUtil extends OldInventoryUtil
{
    /**
     * Maps the template, equipment and material inputs at raw slots 0–2, the result at slot 3,
     * and the player inventory starting at raw slot 4.
     */
    @Override
    Optional<SlotLocation> locateSmithingSlot(int rawSlot)
    {
        return switch (rawSlot) {
            case 0, 1, 2 -> SlotLocation.opOf(rawSlot, 1.5);
            case 3 -> SlotLocation.opOf(5, 1.5);
            default -> InventoryUtil.lowerInventoryLocation(4, rawSlot);
        };
    }
}
