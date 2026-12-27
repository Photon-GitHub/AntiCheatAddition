package de.photon.anticheataddition.util.visibility;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.entity.Player;

import java.util.List;

/** Use the shared hiding API across 1.8.8 and early 1.12.2 builds. Only 1.12.2 uses equipment updates. */
@SuppressWarnings("deprecation")
final class LegacyVisibilityProvider implements VisibilityProvider
{
    @Override
    public void hidePlayer(Player observer, Player watched)
    {
        observer.hidePlayer(watched);
    }

    @Override
    public void showPlayer(Player observer, Player watched)
    {
        observer.showPlayer(watched);
    }

    @Override
    public void hideEquipment(Player observer, Player watched)
    {
        sendEquipment(observer, watched, EquipmentSlot.MAIN_HAND, null);
        sendEquipment(observer, watched, EquipmentSlot.OFF_HAND, null);
        sendEquipment(observer, watched, EquipmentSlot.HELMET, null);
        sendEquipment(observer, watched, EquipmentSlot.CHEST_PLATE, null);
        sendEquipment(observer, watched, EquipmentSlot.LEGGINGS, null);
        sendEquipment(observer, watched, EquipmentSlot.BOOTS, null);
    }

    @Override
    public void showEquipment(Player observer, Player watched)
    {
        final var inventory = watched.getInventory();
        sendEquipment(observer, watched, EquipmentSlot.MAIN_HAND, inventory.getItemInMainHand());
        sendEquipment(observer, watched, EquipmentSlot.OFF_HAND, inventory.getItemInOffHand());
        sendEquipment(observer, watched, EquipmentSlot.HELMET, inventory.getHelmet());
        sendEquipment(observer, watched, EquipmentSlot.CHEST_PLATE, inventory.getChestplate());
        sendEquipment(observer, watched, EquipmentSlot.LEGGINGS, inventory.getLeggings());
        sendEquipment(observer, watched, EquipmentSlot.BOOTS, inventory.getBoots());
    }

    private static void sendEquipment(Player observer, Player watched, EquipmentSlot slot, org.bukkit.inventory.ItemStack stack)
    {
        // Before 1.16 exactly one slot is allowed per packet.
        final var item = stack == null ? ItemStack.EMPTY : SpigotConversionUtil.fromBukkitItemStack(stack);
        final var wrapper = new WrapperPlayServerEntityEquipment(watched.getEntityId(), List.of(new Equipment(slot, item)));
        PacketEvents.getAPI().getPlayerManager().sendPacket(observer, wrapper);
    }
}
