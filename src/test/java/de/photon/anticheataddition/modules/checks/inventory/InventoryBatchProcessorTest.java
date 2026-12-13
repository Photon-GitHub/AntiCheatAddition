package de.photon.anticheataddition.modules.checks.inventory;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.events.ViolationEvent;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.user.data.batch.InventoryBatch.InventoryClick;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

final class InventoryBatchProcessorTest
{
    private final org.bukkit.inventory.Inventory top = mock(org.bukkit.inventory.Inventory.class);
    private final org.bukkit.inventory.Inventory other = mock(org.bukkit.inventory.Inventory.class);
    private final List<ViolationEvent> flags = new ArrayList<>();
    private final Random random = new Random(137);
    private long arrival;
    private int clickNumber;
    private PluginManager previousManager;
    private User user;
    private InventoryBatchProcessor processor;

    @BeforeAll
    static void setup()
    {
        Dummy.mockAntiCheatAddition();
    }

    @BeforeEach
    void enableChecks()
    {
        final var player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        user = new User(player);

        // Capture the proposed VL without accumulating it or triggering commands.
        previousManager = Bukkit.getPluginManager();
        final var manager = mock(PluginManager.class);
        when(Bukkit.getPluginManager()).thenReturn(manager);
        doAnswer(call -> {
            final ViolationEvent flag = call.getArgument(0);
            flags.add(flag);
            flag.setCancelled(true);
            return null;
        }).when(manager).callEvent(any(ViolationEvent.class));

        InventoryAverageHeuristic.INSTANCE.activate();
        InventoryStatistical.INSTANCE.activate();
        processor = new InventoryBatchProcessor(Dummy.mockViolationModule("Inventory"));
        processor.enable();
        arrival = System.nanoTime();
    }

    @AfterEach
    void disableChecks()
    {
        processor.disable();
        InventoryStatistical.INSTANCE.deactivate();
        InventoryAverageHeuristic.INSTANCE.deactivate();
        when(Bukkit.getPluginManager()).thenReturn(previousManager);
    }

    @Test
    void onlyAdjacentClicksInTheSameInventoryContribute()
    {
        final var clicks = List.of(new InventoryClick(100, top), new InventoryClick(120, top),
                                   new InventoryClick(150, other), new InventoryClick(140, other),
                                   new InventoryClick(160, top), new InventoryClick(160, top));
        assertArrayEquals(new long[]{20, 10, 0}, InventoryBatchProcessor.clickDelays(clicks));
        assertEquals(0, InventoryBatchProcessor.clickDelays(List.of()).length);
        assertEquals(0, InventoryBatchProcessor.clickDelays(List.of(clicks.getFirst())).length);
    }

    /** Fill the rest of the 15-click batch with inventory changes that produce no delays. */
    private void submit(long... delays)
    {
        final var batch = user.getInventoryBatch();
        long time = 0;
        batch.addDataPoint(new InventoryClick(time, top));
        for (long delay : delays) {
            time += delay;
            batch.addDataPoint(new InventoryClick(time, top));
        }
        for (int i = 0; i < 14 - delays.length; ++i) {
            batch.addDataPoint(new InventoryClick(++time, i % 2 == 0 ? other : top));
        }
    }

    @Test
    void averageNeedsEightDelaysBeforeTrimmingAndResetsMissesOnShortBatchesAndFlags()
    {
        final var misses = user.getData().counter.inventoryAverageHeuristicsMisclicks;
        misses.increment();
        submit(50, 50, 50, 50, 50, 50, 50);
        assertTrue(flags.isEmpty());
        assertEquals(0, misses.getCounter());

        misses.increment();
        submit(50, 50, 50, 500, 50, 50, 50, 500);
        assertEquals(1, flags.size());
        assertEquals(InventoryAverageHeuristic.INSTANCE.getModuleId(), flags.getFirst().getModuleId());
        assertEquals(70, flags.getFirst().getVl());
        assertEquals(0, misses.getCounter());
    }

    @Test
    void bukkitDelaysAloneCannotFlagStatisticalAndUnflaggedAverageKeepsMisses()
    {
        final var misses = user.getData().counter.inventoryAverageHeuristicsMisclicks;
        misses.increment();
        for (int i = 0; i < 20; ++i) submit(10, 20, 30, 40, 50, 60, 70, 80, 90, 100);
        assertTrue(flags.isEmpty());
        assertEquals(1, misses.getCounter());
    }

    /** Six batches supply exactly 80 usable delays. The last four intervals include a skipped click or inventory changes. */
    private void submitWindow()
    {
        final List<Integer> delays = new ArrayList<>();
        for (int i = 0; i < 80; ++i) delays.add(100 + 2 * i);
        Collections.shuffle(delays, random);

        final var batch = user.getInventoryBatch();
        for (int i = 0; i < 90; ++i) {
            // Filtered clicks must not turn the delay between two accepted clicks into a sample.
            final boolean skipped = i == 86;
            if (skipped) ++clickNumber;
            final int delay = skipped ? 500 : i % 15 == 0 || delays.isEmpty() ? 200 : delays.removeLast();
            arrival += delay * 1_000_000L;
            final var inventory = i > 86 && i % 2 != 0 ? other : top;
            // Give AverageHeuristic an independent, irregular tick trace to isolate the packet check.
            final long bukkitTime = 200L * i + (i % 2) * 50L;
            batch.addDataPoint(new InventoryClick(bukkitTime, inventory, arrival, ++clickNumber));
        }
    }

    @Test
    void statisticalRequiresConfirmationAcrossBatches()
    {
        submitWindow();
        assertTrue(flags.isEmpty());
        submitWindow();
        assertEquals(1, flags.size());
        assertEquals(InventoryStatistical.INSTANCE.getModuleId(), flags.getFirst().getModuleId());
        assertEquals(40, flags.getFirst().getVl());
    }

    @Test
    void statisticalBypassAndDisableDiscardEvidenceWithoutDisablingAverage()
    {
        final var statistical = InventoryStatistical.INSTANCE;
        submitWindow();
        when(user.getPlayer().hasPermission(statistical.getBypassPermission())).thenReturn(true);
        submitWindow();
        when(user.getPlayer().hasPermission(statistical.getBypassPermission())).thenReturn(false);
        submitWindow();
        statistical.deactivate();
        submitWindow();
        statistical.activate();
        submitWindow();
        assertTrue(flags.isEmpty());
        submit(50, 50, 50, 50, 50, 50, 50, 50);
        assertEquals(1, flags.size());
        assertEquals(InventoryAverageHeuristic.INSTANCE.getModuleId(), flags.getFirst().getModuleId());
    }

    @Test
    void averageBypassLeavesStatisticalActive()
    {
        when(user.getPlayer().hasPermission(InventoryAverageHeuristic.INSTANCE.getBypassPermission())).thenReturn(true);
        final var misses = user.getData().counter.inventoryAverageHeuristicsMisclicks;
        misses.increment();
        submitWindow();
        submitWindow();
        assertEquals(1, flags.size());
        assertEquals(InventoryStatistical.INSTANCE.getModuleId(), flags.getFirst().getModuleId());
        assertEquals(1, misses.getCounter());
    }

    @Test
    void packetListenerRecordsOnlyUncancelledWindowClicks()
    {
        final var manager = PacketEvents.getAPI().getEventManager();
        clearInvocations(manager);
        InventoryStatistical.INSTANCE.deactivate();
        InventoryStatistical.INSTANCE.activate();
        final var captured = ArgumentCaptor.forClass(PacketListenerCommon.class);
        verify(manager).registerListener(captured.capture());
        final var listener = (PacketListenerAbstract) captured.getValue();
        final var event = mock(PacketReceiveEvent.class);
        final var sender = mock(com.github.retrooper.packetevents.protocol.player.User.class);
        when(event.getUser()).thenReturn(sender);
        final UUID uuid = user.getPlayer().getUniqueId();
        when(sender.getUUID()).thenReturn(uuid);
        final var timing = user.getData().object.inventoryTiming;

        when(event.getPacketType()).thenReturn(PacketType.Play.Client.CLOSE_WINDOW);
        listener.onPacketReceive(event);
        assertEquals(0, timing.takeArrival(System.nanoTime()));
        when(event.getPacketType()).thenReturn(PacketType.Play.Client.CLICK_WINDOW);
        when(event.isCancelled()).thenReturn(true);
        listener.onPacketReceive(event);
        assertEquals(0, timing.takeArrival(System.nanoTime()));
        when(event.isCancelled()).thenReturn(false);
        listener.onPacketReceive(event);
        assertNotEquals(0, timing.takeArrival(System.nanoTime()));
    }
}
