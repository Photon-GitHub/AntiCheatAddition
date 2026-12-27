package de.photon.anticheataddition.modules.checks.inventory;

import de.photon.anticheataddition.modules.ViolationModule;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.util.violationlevels.Flag;
import de.photon.anticheataddition.util.violationlevels.ViolationLevelManagement;
import de.photon.anticheataddition.util.violationlevels.ViolationManagement;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;

public final class InventoryUseItem extends ViolationModule implements Listener
{
    public static final InventoryUseItem INSTANCE = new InventoryUseItem();

    private final int cancelVl = loadInt(".cancel_vl", 10);

    private InventoryUseItem()
    {
        super("Inventory.parts.UseItem");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event)
    {
        // A server can open a menu while a right-click is still in flight. Require a player
        // interaction inside it first. Hotbar-only actions can also happen without a menu.
        if (event.getRawSlot() < 0 || event.getSlotType() == InventoryType.SlotType.QUICKBAR || event.getAction() == InventoryAction.NOTHING || event.getAction() == InventoryAction.UNKNOWN) return;

        final var user = User.getUser(event.getWhoClicked().getUniqueId());
        if (user != null && user.inAdventureOrSurvivalMode()) user.getData().bool.inventoryItemMoved = true;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUseItem(PlayerInteractEvent event)
    {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        // Bukkit can pre-cancel block interaction while still allowing the held item.
        if (!event.hasItem() || event.useItemInHand() == Event.Result.DENY) return;

        final var user = User.getUser(event.getPlayer());
        if (!User.isUserInvalid(user, this)
            && user.hasOpenInventory()
            // False positive when right clicking a stack while the server opens an inventory
            && user.getData().bool.inventoryItemMoved
            && user.inAdventureOrSurvivalMode()) {
            getManagement().flag(Flag.of(user)
                                     .setAddedVl(10)
                                     .setCancelAction(cancelVl, () -> event.setCancelled(true))
                                     .setDebug(() -> "Inventory-Debug | Player: " + event.getPlayer().getName() + " used " + event.getMaterial() + " before closing the inventory."));
        }
    }

    @Override
    protected ViolationManagement createViolationManagement()
    {
        return ViolationLevelManagement.builder(this).emptyThresholdManagement().withDecay(160, 2).build();
    }
}
