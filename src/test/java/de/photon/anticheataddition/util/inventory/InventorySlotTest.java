package de.photon.anticheataddition.util.inventory;

import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.modules.checks.inventory.InventoryMultiInteraction;
import de.photon.anticheataddition.user.data.DataUpdaterEvents;
import de.photon.anticheataddition.user.data.batch.InventoryBatch;
import org.bukkit.Bukkit;
import org.bukkit.Registry;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventorySlotTest
{
    @BeforeAll
    static void setup()
    {
        Dummy.mockAntiCheatAddition();
        // The current Bukkit API resolves InventoryType's menu constants through server registries.
        when(Bukkit.getRegistry(any())).thenAnswer(call -> mock(Registry.class, invocation ->
                invocation.getMethod().getName().equals("getOrThrow") ? mock(MenuType.Typed.class) : Answers.RETURNS_DEFAULTS.answer(invocation)));
        InventoryType.values();
    }

    private static Inventory inventory(InventoryType type, int size)
    {
        final var inventory = mock(Inventory.class);
        when(inventory.getType()).thenReturn(type);
        when(inventory.getSize()).thenReturn(size);
        return inventory;
    }

    @Test
    void chestViewUsesChestLayoutForLowerInventoryClicks()
    {
        final var top = inventory(InventoryType.CHEST, 27);
        assertEquals(1, InventoryUtil.distanceBetweenSlots(45, 46, top).orElseThrow(), 1e-9);
        assertEquals(Math.hypot(2.6, 4.75), InventoryUtil.distanceBetweenSlots(45, 46, inventory(InventoryType.PLAYER, 41)).orElseThrow(), 1e-9);
        assertEquals(new InventoryUtil.SlotLocation(0, 5.5), InventoryUtil.INSTANCE.locateSlot(45, top).orElseThrow());
        assertEquals(1.5, InventoryUtil.distanceBetweenSlots(18, 27, top).orElseThrow(), 1e-9);
    }

    @Test
    void batchUsesTheTopInventoryEvenWhenTheClickedInventoryIsThePlayerInventory()
    {
        final var top = inventory(InventoryType.CHEST, 27);
        final var event = mock(InventoryClickEvent.class);
        final var bottom = inventory(InventoryType.PLAYER, 41);
        when(event.getInventory()).thenReturn(top);
        when(event.getClickedInventory()).thenReturn(bottom);
        when(event.getRawSlot()).thenReturn(45);
        when(event.getClick()).thenReturn(ClickType.LEFT);
        final var click = InventoryBatch.InventoryClick.fromClickEvent(event);
        assertSame(top, click.inventory());
        assertEquals(new InventoryUtil.SlotLocation(0, 5.5), click.slotLocation());
        verify(event, never()).getView();
    }

    @Test
    void chestSizesKeepTheirOwnLowerInventoryOffsets()
    {
        for (InventoryUtil util : List.of(new ModernInventoryUtil(), new OldInventoryUtil(), new LegacyInventoryUtil())) {
            for (int size : new int[]{9, 27, 54}) {
                final var top = inventory(InventoryType.CHEST, size);
                assertEquals(new InventoryUtil.SlotLocation(0, 3.5), util.locateSlot(size, top).orElseThrow());
                assertEquals(new InventoryUtil.SlotLocation(0, 6.75), util.locateSlot(size + 27, top).orElseThrow());
            }
        }
    }

    @Test
    void craftingArmorAndOffhandKeepTheStandaloneLayout()
    {
        final var top = inventory(InventoryType.CRAFTING, 5);
        assertEquals(new InventoryUtil.SlotLocation(4.5, 1), InventoryUtil.INSTANCE.locateSlot(1, top).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(0, 0), InventoryUtil.INSTANCE.locateSlot(5, top).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(3.6, 3), InventoryUtil.INSTANCE.locateSlot(45, top).orElseThrow());
        assertTrue(InventoryUtil.INSTANCE.locateSlot(-999, top).isEmpty());
        assertTrue(InventoryUtil.INSTANCE.locateSlot(0, inventory(InventoryType.CREATIVE, 0)).isEmpty());
    }

    @Test
    void anvilAndOriginalSmithingUseThreeTopSlots()
    {
        final var old = new OldInventoryUtil();
        final var oldSmithing = inventory(InventoryType.SMITHING, 3);
        assertEquals(new InventoryUtil.SlotLocation(7, 1.5), old.locateSlot(2, oldSmithing).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(0, 3.5), old.locateSlot(3, oldSmithing).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(0, 6.75), old.locateSlot(30, oldSmithing).orElseThrow());

        final var anvil = inventory(InventoryType.ANVIL, 3);
        assertEquals(old.locateSlot(2, anvil), InventoryUtil.INSTANCE.locateSlot(2, anvil));
        assertEquals(old.locateSlot(3, anvil), InventoryUtil.INSTANCE.locateSlot(3, anvil));
    }

    @Test
    void smithingWithTemplateUsesFourTopSlots()
    {
        final var util = InventoryUtil.INSTANCE;
        final var top = inventory(InventoryType.SMITHING, 4);
        assertEquals(new InventoryUtil.SlotLocation(0, 1.5), util.locateSlot(0, top).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(1, 1.5), util.locateSlot(1, top).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(2, 1.5), util.locateSlot(2, top).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(5, 1.5), util.locateSlot(3, top).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(0, 3.5), util.locateSlot(4, top).orElseThrow());
        assertEquals(new InventoryUtil.SlotLocation(0, 6.75), util.locateSlot(31, top).orElseThrow());
    }

    @Test
    void rawSlotHistoryIsClearedWhenOpeningOrClosingAnInventory()
    {
        final var user = Dummy.mockUser();
        final var view = mock(InventoryView.class);
        final var click = mock(InventoryClickEvent.class);
        when(click.getWhoClicked()).thenReturn(user.getPlayer());
        when(click.getView()).thenReturn(view);
        when(click.getRawSlot()).thenReturn(27);
        final var open = mock(InventoryOpenEvent.class);
        when(open.getPlayer()).thenReturn(user.getPlayer());
        final var close = mock(InventoryCloseEvent.class);
        when(close.getPlayer()).thenReturn(user.getPlayer());
        final var events = DataUpdaterEvents.INSTANCE;

        events.onInventoryClick(click);
        assertSame(view, user.getData().object.lastInventorySlot.view());
        assertEquals(27, user.getData().object.lastInventorySlot.rawSlot());
        events.onInventoryOpen(open);
        assertNull(user.getData().object.lastInventorySlot);
        events.onInventoryClick(click);
        events.onInventoryClose(close);
        assertNull(user.getData().object.lastInventorySlot);
    }

    @Test
    void multiInteractionOnlyChecksTwoClicksFromTheSameView()
    {
        final var user = Dummy.mockUser();
        final var firstView = mock(InventoryView.class);
        final var firstClick = mock(InventoryClickEvent.class);
        when(firstClick.getWhoClicked()).thenReturn(user.getPlayer());
        when(firstClick.getView()).thenReturn(firstView);
        when(firstClick.getRawSlot()).thenReturn(27);
        DataUpdaterEvents.INSTANCE.onInventoryClick(firstClick);

        final var secondView = mock(InventoryView.class);
        final var secondClick = mock(InventoryClickEvent.class);
        when(secondClick.getWhoClicked()).thenReturn(user.getPlayer());
        when(secondClick.getRawSlot()).thenReturn(28);
        when(secondClick.getView()).thenReturn(secondView);
        InventoryMultiInteraction.INSTANCE.onInventoryClick(secondClick);
        verify(secondClick, never()).getClickedInventory();

        when(secondClick.getView()).thenReturn(firstView);
        InventoryMultiInteraction.INSTANCE.onInventoryClick(secondClick);
        verify(secondClick).getClickedInventory();
    }

    @Test
    void workbenchColumnsAlignAcrossRowsInBothAdapters()
    {
        final var workbench = inventory(InventoryType.WORKBENCH, 10);
        for (InventoryUtil util : List.of(new ModernInventoryUtil(), new OldInventoryUtil(), new LegacyInventoryUtil())) {
            for (int column = 0; column < 3; column++) {
                for (int row = 0; row < 3; row++) {
                    assertEquals(new InventoryUtil.SlotLocation(1.25 + column, row), util.locateSlot(1 + row * 3 + column, workbench).orElseThrow());
                }
            }
        }
    }
}
