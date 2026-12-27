package de.photon.anticheataddition.modules.checks.inventory;

import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.user.data.DataUpdaterEvents;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryUseItemTest
{
    private final Player player = mock(Player.class);
    private PluginManager previous;
    private InventoryUseItem check;

    @BeforeEach
    void setup()
    {
        Dummy.mockAntiCheatAddition();
        previous = Bukkit.getPluginManager();
        final var manager = mock(PluginManager.class);
        when(Bukkit.getPluginManager()).thenReturn(manager);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        new User(player);
        check = InventoryUseItem.INSTANCE;
    }

    @AfterEach
    void cleanup()
    {
        when(Bukkit.getPluginManager()).thenReturn(previous);
        final var quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(player);
        new User.UserListener().onQuit(quit);
    }

    @Test
    void blocksUseAfterSwappingAnInventoryItemIntoTheSelectedSlot()
    {
        click(InventoryAction.HOTBAR_SWAP, InventoryType.SlotType.CONTAINER);
        verify(use(Action.RIGHT_CLICK_AIR, EquipmentSlot.HAND)).setCancelled(true);
        assertEquals(10, check.getManagement().getVL(player.getUniqueId()));
    }

    @Test
    void blocksOffhandUseUntilCloseWithoutATimingPenalty()
    {
        click(InventoryAction.MOVE_TO_OTHER_INVENTORY, InventoryType.SlotType.CONTAINER);
        verify(use(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.OFF_HAND)).setCancelled(true);
        final var close = mock(InventoryCloseEvent.class);
        when(close.getPlayer()).thenReturn(player);
        DataUpdaterEvents.INSTANCE.onInventoryClose(close);
        verify(use(Action.RIGHT_CLICK_AIR, EquipmentSlot.OFF_HAND), never()).setCancelled(true);
        assertEquals(10, check.getManagement().getVL(player.getUniqueId()));
    }

    @Test
    void openingAMenuOrUsingTheHotbarAloneDoesNotCount()
    {
        final var open = mock(InventoryOpenEvent.class);
        when(open.getPlayer()).thenReturn(player);
        DataUpdaterEvents.INSTANCE.onInventoryOpen(open);
        click(InventoryAction.NOTHING, InventoryType.SlotType.CONTAINER);
        click(InventoryAction.HOTBAR_SWAP, InventoryType.SlotType.QUICKBAR);
        verify(use(Action.RIGHT_CLICK_AIR, EquipmentSlot.HAND), never()).setCancelled(true);
        click(InventoryAction.PICKUP_ALL, InventoryType.SlotType.CONTAINER);
        DataUpdaterEvents.INSTANCE.onInventoryOpen(open);
        verify(use(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND), never()).setCancelled(true);
        assertEquals(0, check.getManagement().getVL(player.getUniqueId()));
    }

    @Test
    void exemptsLeftClicksBypassAndCreative()
    {
        click(InventoryAction.PICKUP_ALL, InventoryType.SlotType.CONTAINER);
        use(Action.LEFT_CLICK_BLOCK, EquipmentSlot.HAND);
        when(player.hasPermission(check.getBypassPermission())).thenReturn(true);
        use(Action.RIGHT_CLICK_AIR, EquipmentSlot.HAND);
        when(player.hasPermission(check.getBypassPermission())).thenReturn(false);
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        use(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND);
        assertEquals(0, check.getManagement().getVL(player.getUniqueId()));
    }

    private void click(InventoryAction action, InventoryType.SlotType type)
    {
        final var event = mock(InventoryClickEvent.class);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getAction()).thenReturn(action);
        when(event.getSlotType()).thenReturn(type);
        when(event.getRawSlot()).thenReturn(type == InventoryType.SlotType.QUICKBAR ? 36 : 9);
        DataUpdaterEvents.INSTANCE.onInventoryClick(event);
        check.onInventoryClick(event);
    }

    private PlayerInteractEvent use(Action action, EquipmentSlot hand)
    {
        final var event = mock(PlayerInteractEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getAction()).thenReturn(action);
        when(event.getHand()).thenReturn(hand);
        when(event.hasItem()).thenReturn(true);
        when(event.useItemInHand()).thenReturn(Event.Result.DEFAULT);
        check.onUseItem(event);
        return event;
    }
}
