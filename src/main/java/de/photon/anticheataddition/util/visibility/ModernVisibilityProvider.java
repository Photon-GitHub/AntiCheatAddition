package de.photon.anticheataddition.util.visibility;

import de.photon.anticheataddition.AntiCheatAddition;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;

final class ModernVisibilityProvider implements VisibilityProvider
{
    private static final ItemStack AIR_STACK = new ItemStack(Material.AIR);

    // Bukkit added single-slot updates in 1.18 and the map overload in 1.19.3.
    // Exclude non-player slots such as BODY and SADDLE.
    private static final Map<EquipmentSlot, ItemStack> HIDDEN_EQUIPMENT = Map.of(
            EquipmentSlot.HAND, AIR_STACK,
            EquipmentSlot.OFF_HAND, AIR_STACK,
            EquipmentSlot.FEET, AIR_STACK,
            EquipmentSlot.LEGS, AIR_STACK,
            EquipmentSlot.CHEST, AIR_STACK,
            EquipmentSlot.HEAD, AIR_STACK);

    @Override
    public void hidePlayer(Player observer, Player watched)
    {
        observer.hidePlayer(AntiCheatAddition.getInstance(), watched);
    }

    @Override
    public void showPlayer(Player observer, Player watched)
    {
        observer.showPlayer(AntiCheatAddition.getInstance(), watched);
    }

    @Override
    public void hideEquipment(Player observer, Player watched)
    {
        observer.sendEquipmentChange(watched, HIDDEN_EQUIPMENT);
    }

    @Override
    public void showEquipment(Player observer, Player watched)
    {
        final var inventory = watched.getInventory();
        final var equipment = new EnumMap<EquipmentSlot, ItemStack>(EquipmentSlot.class);
        for (EquipmentSlot slot : HIDDEN_EQUIPMENT.keySet()) {
            final var stack = inventory.getItem(slot);
            equipment.put(slot, stack == null ? AIR_STACK : stack);
        }
        observer.sendEquipmentChange(watched, equipment);
    }
}
