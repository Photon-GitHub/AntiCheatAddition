package de.photon.anticheataddition.util.visibility;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.EventManager;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.settings.PacketEventsSettings;
import com.github.retrooper.packetevents.util.LogManager;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.modules.ModuleLoader;
import de.photon.anticheataddition.modules.additions.esp.Esp;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.util.config.ServerSettings;
import io.netty.buffer.Unpooled;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VisibilityTest
{
    private final Player observer = mock(Player.class);
    private final Player watched = mock(Player.class);
    private final PlayerManager players = mock(PlayerManager.class);
    private final ServerManager server = mock(ServerManager.class);
    private PacketEventsAPI<?> previous;
    private PlayerVisibility visibility;
    private PacketListenerAbstract listener;

    @BeforeEach
    void setup()
    {
        Dummy.mockAntiCheatAddition();
        previous = PacketEvents.getAPI();
        final var api = mock(PacketEventsAPI.class);
        final var log = mock(LogManager.class);
        final var events = mock(EventManager.class);
        when(api.getEventManager()).thenReturn(events);
        final var netty = previous.getNettyManager();
        when(api.getNettyManager()).thenReturn(netty);
        when(api.getSettings()).thenReturn(new PacketEventsSettings());
        when(api.getLogManager()).thenReturn(log);
        when(server.getVersion()).thenReturn(ServerVersion.V_26_4);
        when(api.getServerManager()).thenReturn(server);
        when(api.getPlayerManager()).thenReturn(players);
        PacketEvents.setAPI(api);

        when(observer.getUniqueId()).thenReturn(UUID.randomUUID());
        when(observer.canSee(watched)).thenReturn(true);
        when(watched.getUniqueId()).thenReturn(UUID.randomUUID());
        when(watched.getEntityId()).thenReturn(17);
        when(watched.getName()).thenReturn("Alice");
        when(watched.getPlayerListName()).thenReturn("Alice");
        when(watched.getGameMode()).thenReturn(org.bukkit.GameMode.ADVENTURE);
        when(players.getPing(watched)).thenReturn(32);
        final var inventory = mock(PlayerInventory.class);
        when(watched.getInventory()).thenReturn(inventory);

        visibility = new PlayerVisibility(de.photon.anticheataddition.ServerVersion.ACTIVE);
        listener = listener(visibility);
    }

    @AfterEach
    void restore()
    {
        PacketEvents.setAPI(previous);
    }

    @Test
    void respectsVanishAndRechecksWhenVisibleAgain()
    {
        when(observer.canSee(watched)).thenReturn(false);
        visibility.setHidden(observer, targets(watched), targets());
        visibility.reset(observer);
        verify(observer, never()).hidePlayer(any(), any());
        verify(observer, never()).showPlayer(any(), any());
        verifyNoInteractions(players);

        when(observer.canSee(watched)).thenReturn(true);
        visibility.setHidden(observer, targets(watched), targets());
        visibility.setHidden(observer, targets(watched), targets());
        verify(observer).hidePlayer(AntiCheatAddition.getInstance(), watched);
        visibility.resetAll();
        verify(observer).showPlayer(AntiCheatAddition.getInstance(), watched);
        final var sent = ArgumentCaptor.forClass(WrapperPlayServerPlayerInfoUpdate.class);
        verify(players).sendPacket(eq(observer), sent.capture());
        final var info = sent.getValue().getEntries().getFirst();
        assertTrue(info.getGameProfile().getTextureProperties().isEmpty());
        assertNull(info.getDisplayName());
        assertTrue(info.isListed());
    }

    @Test
    void restoresLoginTexturesAndFormattedTablistData()
    {
        final var user = mock(com.github.retrooper.packetevents.protocol.player.User.class);
        final var skin = new TextureProperty("textures", "image", "signature");
        final var profile = new UserProfile(watched.getUniqueId(), "Alice", List.of(skin));
        when(user.getProfile()).thenReturn(profile);
        when(players.getUser(watched)).thenReturn(user);
        when(watched.getPlayerListName()).thenReturn("§aAdmin");
        when(watched.getPlayerListOrder()).thenReturn(5);
        VisibilityProvider.restoreTablistEntry(observer, watched);
        final var sent = ArgumentCaptor.forClass(WrapperPlayServerPlayerInfoUpdate.class);
        verify(players).sendPacket(eq(observer), sent.capture());
        final var entry = sent.getValue().getEntries().getFirst();
        assertEquals(List.of(skin), entry.getGameProfile().getTextureProperties());
        assertEquals(GameMode.ADVENTURE, entry.getGameMode());
        assertEquals(32, entry.getLatency());
        assertEquals(5, entry.getListOrder());
        assertEquals(Component.text("Admin", NamedTextColor.GREEN), entry.getDisplayName());
        assertTrue(sent.getValue().getActions().containsAll(EnumSet.of(
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LATENCY, WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_DISPLAY_NAME, WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LIST_ORDER)));
    }

    @Test
    void legacyTablistAllowsMissingSkin()
    {
        when(server.getVersion()).thenReturn(ServerVersion.V_1_12_2);
        VisibilityProvider.restoreTablistEntry(observer, watched);
        final var sent = ArgumentCaptor.forClass(WrapperPlayServerPlayerInfo.class);
        verify(players).sendPacket(eq(observer), sent.capture());
        final var entry = sent.getValue().getPlayerDataList().getFirst();
        assertTrue(entry.getUserProfile().getTextureProperties().isEmpty());
        assertEquals(GameMode.ADVENTURE, entry.getGameMode());
        assertEquals(32, entry.getPing());
    }

    @Test
    void transitionsBetweenEquipmentAndFullHiding()
    {
        final var plugin = AntiCheatAddition.getInstance();
        doAnswer(inv -> { when(observer.canSee(watched)).thenReturn(false); return null; }).when(observer).hidePlayer(plugin, watched);
        doAnswer(inv -> { when(observer.canSee(watched)).thenReturn(true); return null; }).when(observer).showPlayer(plugin, watched);
        final var helmet = mock(org.bukkit.inventory.ItemStack.class);
        when(watched.getInventory().getItem(org.bukkit.inventory.EquipmentSlot.HEAD)).thenReturn(helmet);
        visibility.setHidden(observer, targets(), targets(watched));
        visibility.setHidden(observer, targets(), targets(watched));
        visibility.setHidden(observer, targets(watched), targets());
        visibility.setHidden(observer, targets(), targets(watched));
        visibility.resetAll();
        final var order = inOrder(observer);
        order.verify(observer).sendEquipmentChange(eq(watched), argThat(map -> map.size() == 6 && !map.containsValue(helmet)));
        order.verify(observer).hidePlayer(plugin, watched);
        order.verify(observer).showPlayer(plugin, watched);
        order.verify(observer).sendEquipmentChange(eq(watched), argThat(map -> map.size() == 6 && !map.containsValue(helmet)));
        order.verify(observer).sendEquipmentChange(eq(watched), argThat(map -> map.size() == 6 && map.containsValue(helmet)));
        verify(observer, times(3)).sendEquipmentChange(eq(watched), anyMap());
    }

    @Test
    void quitRemovesBothDirections()
    {
        final var other = mock(Player.class);
        when(other.getUniqueId()).thenReturn(UUID.randomUUID());
        when(other.canSee(watched)).thenReturn(true);
        when(watched.canSee(observer)).thenReturn(true);
        visibility.setHidden(observer, targets(), targets(watched));
        visibility.setHidden(other, targets(watched), targets());
        visibility.setHidden(watched, targets(), targets(observer));
        final var quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(watched);
        visibility.onQuit(quit);
        visibility.resetAll();
        verify(other, never()).showPlayer(any(), any());
        verify(observer, times(1)).sendEquipmentChange(eq(watched), anyMap());
        verify(watched, times(1)).sendEquipmentChange(eq(observer), anyMap());
        assertEquipment(listener, observer, 17, false);
        assertEquipment(listener, other, 17, false);
        assertEquipment(listener, watched, 0, false);
    }

    @Test
    @SuppressWarnings("deprecation") // Verify the single-argument methods available on 1.8.8.
    void version188OnlyHidesPlayers()
    {
        when(server.getVersion()).thenReturn(ServerVersion.V_1_8);
        final var visibility = new PlayerVisibility(de.photon.anticheataddition.ServerVersion.MC18);
        final var listener = listener(visibility);
        visibility.setHidden(observer, targets(), targets(watched));
        visibility.resetAll();
        verifyNoInteractions(players);
        assertEquipment(listener, observer, 17, false);
        verify(observer, never()).sendEquipmentChange(any(), anyMap());

        visibility.setHidden(observer, targets(watched), targets());
        assertEquipment(listener, observer, 17, true);
        visibility.resetAll();
        verify(observer).hidePlayer(watched);
        verify(observer).showPlayer(watched);
    }

    @Test
    void legacyEquipmentSerializesOnePlayerSlotPerPacket()
    {
        when(server.getVersion()).thenReturn(ServerVersion.V_1_12_2);
        final var visibility = new PlayerVisibility(de.photon.anticheataddition.ServerVersion.MC112);
        visibility.setHidden(observer, targets(), targets(watched));
        visibility.reset(observer);
        final var sent = ArgumentCaptor.forClass(WrapperPlayServerEntityEquipment.class);
        verify(players, times(12)).sendPacket(eq(observer), sent.capture());
        for (int start : new int[] { 0, 6 }) {
            final var slots = EnumSet.noneOf(EquipmentSlot.class);
            for (var packet : sent.getAllValues().subList(start, start + 6)) {
                final var buf = Unpooled.buffer();
                try {
                    packet.setBuffer(buf);
                    packet.write();
                    assertEquals(17, buf.readByte());
                    assertEquals(1, packet.getEquipment().size());
                    slots.add(packet.getEquipment().getFirst().getSlot());
                } finally {
                    buf.release();
                }
            }
            assertEquals(EnumSet.of(EquipmentSlot.MAIN_HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HELMET,
                                    EquipmentSlot.CHEST_PLATE, EquipmentSlot.LEGGINGS, EquipmentSlot.BOOTS), slots);
        }
    }

    @Test
    void delayedEmptyPacketsPassWhileMixedAndNonemptyUpdatesAreBlocked()
    {
        visibility.setHidden(observer, targets(), targets(watched));
        final var item = mock(ItemStack.class);
        final var empty = new Equipment(EquipmentSlot.HELMET, ItemStack.EMPTY);
        final var occupied = new Equipment(EquipmentSlot.BOOTS, item);
        assertEquipment(listener, observer, 17, false, empty);
        assertEquipment(listener, observer, 17, true, empty, occupied);
        assertEquipment(listener, observer, 17, true, occupied);
        visibility.reset(observer);
        assertEquipment(listener, observer, 17, false, occupied);
    }

    @Test
    void filtersOnlyForTheIntendedObserverAndMode()
    {
        final var other = mock(Player.class);
        when(other.getUniqueId()).thenReturn(UUID.randomUUID());
        when(other.canSee(watched)).thenReturn(true);

        visibility.setHidden(observer, targets(observer, watched), targets(watched));
        verify(observer, never()).sendEquipmentChange(any(), anyMap());
        verify(observer, never()).hidePlayer(any(), eq(observer));
        assertEquipment(listener, observer, 17, true);
        assertEquipment(listener, other, 17, false);
        assertEquipment(listener, observer, 18, false);

        visibility.setHidden(other, targets(), targets(watched));
        assertEquipment(listener, other, 17, true);
        final var pickup = new WrapperPlayServerCollectItem(42, 17, 1);
        verify(send(listener, observer, pickup)).setCancelled(true);
        verify(send(listener, other, pickup), never()).setCancelled(true);
        verify(send(listener, observer, new WrapperPlayServerCollectItem(17, 42, 1)), never()).setCancelled(true);
        verify(send(listener, observer, new WrapperPlayServerAttachEntity(42, 17, true))).setCancelled(true);
        verify(send(listener, observer, new WrapperPlayServerEntitySoundEffect(null, null, 17, 1f, 1f, 0L))).setCancelled(true);

        visibility.reset(observer);
        assertEquipment(listener, observer, 17, false);
        assertEquipment(listener, other, 17, true);
        visibility.resetAll();
        assertEquipment(listener, other, 17, false);
    }

    @Test
    void leavesTrackedUpdatesAndCleanupToBukkit()
    {
        visibility.setHidden(observer, targets(watched), targets());
        for (var type : List.of(PacketType.Play.Server.DESTROY_ENTITIES, PacketType.Play.Server.PLAYER_INFO_UPDATE,
                                PacketType.Play.Server.ENTITY_RELATIVE_MOVE, PacketType.Play.Server.ENTITY_METADATA,
                                PacketType.Play.Server.BLOCK_BREAK_ANIMATION, PacketType.Play.Server.DAMAGE_EVENT)) {
            final var event = mock(PacketSendEvent.class);
            when(event.getPacketType()).thenReturn(type);
            listener.onPacketSend(event);
            verify(event, never()).getUser();
            verify(event, never()).setCancelled(true);
        }
    }

    @Test
    void removesOnlyHiddenPassengersAndPreservesTheVehicleUpdate()
    {
        visibility.setHidden(observer, targets(watched), targets());
        final var packet = new WrapperPlayServerSetPassengers(33, new int[] { 11, 17, 13 });
        final var event = send(listener, observer, packet);
        final var rewritten = ArgumentCaptor.forClass(WrapperPlayServerSetPassengers.class);
        verify(event).setLastUsedWrapper(rewritten.capture());
        verify(event).markForReEncode(true);
        verify(event, never()).setCancelled(true);
        assertArrayEquals(new int[] { 11, 13 }, rewritten.getValue().getPassengers());
        assertArrayEquals(new int[] { 11, 17, 13 }, packet.getPassengers());
        assertPayload(rewritten.getValue(), new WrapperPlayServerSetPassengers(33, new int[] { 11, 13 }));

        final var dismount = send(listener, observer, new WrapperPlayServerSetPassengers(33, new int[0]));
        verify(dismount, never()).markForReEncode(true);
        verify(dismount, never()).setCancelled(true);
        verify(send(listener, observer, new WrapperPlayServerSetPassengers(17, new int[] { 11 }))).setCancelled(true);
    }

    @Test
    void switchesPacketFilterBeforeBukkitSendsEquipment()
    {
        visibility.setHidden(observer, targets(watched), targets());
        doAnswer(invocation -> {
            assertEquipment(listener, observer, 17, true);
            return null;
        }).when(observer).showPlayer(AntiCheatAddition.getInstance(), watched);
        visibility.setHidden(observer, targets(), targets(watched));
        doAnswer(invocation -> {
            assertEquipment(listener, observer, 17, false);
            return null;
        }).when(observer).sendEquipmentChange(eq(watched), anyMap());
        visibility.reset(observer);
    }

    @Test
    void packetThreadNeverSeesAGapBetweenEquipmentAndFullHiding() throws Exception
    {
        final var packet = new WrapperPlayServerEntityEquipment(17, List.of(new Equipment(EquipmentSlot.HELMET, mock(ItemStack.class))));
        final var event = packetEvent(observer, packet);
        visibility.setHidden(observer, targets(), targets(watched));
        final var started = new CountDownLatch(1);
        final var reader = new FutureTask<Void>(() -> {
            started.countDown();
            for (int i = 0; i < 250; i++) listener.onPacketSend(event);
            return null;
        });
        Thread.startVirtualThread(reader);
        started.await();
        for (int i = 0; i < 50; i++) {
            visibility.setHidden(observer, targets(watched), targets());
            visibility.setHidden(observer, targets(), targets(watched));
        }
        reader.get();
        verify(event, times(250)).setCancelled(true);
        verify(event, never()).getPlayer();
    }

    @Test
    void respawnRefreshesIdsWhileTheSamePlayersRemainHidden()
    {
        visibility.setHidden(observer, targets(), targets(watched));
        final var respawn = mock(PlayerRespawnEvent.class);
        when(respawn.getPlayer()).thenReturn(watched);
        when(watched.getEntityId()).thenReturn(18);
        visibility.onRespawn(respawn);
        assertEquipment(listener, observer, 17, false);
        assertEquipment(listener, observer, 18, true);
        verify(observer, times(1)).sendEquipmentChange(eq(watched), anyMap());
    }

    @Test
    void disablingRestoresVisibilityAndReactivationSchedulesOnlyOneTask()
    {
        final var plugin = AntiCheatAddition.getInstance();
        final var previousScheduler = Bukkit.getScheduler();
        final var worlds = Bukkit.getWorlds();
        final var settings = plugin.getServerSettings();
        final var enabled = plugin.getConfig().getBoolean("Esp.enabled");
        final var scheduler = mock(BukkitScheduler.class);
        final var first = mock(BukkitTask.class);
        final var second = mock(BukkitTask.class);
        final var world = mock(World.class);
        final var serverSettings = mock(ServerSettings.class);
        when(serverSettings.get(ServerSettings.PLAYER_TRACKING_RANGE)).thenReturn(64);
        when(serverSettings.get(ServerSettings.PLAYER_TRACKING_RANGE, world)).thenReturn(64);
        when(Bukkit.getScheduler()).thenReturn(scheduler);
        when(Bukkit.getWorlds()).thenReturn(List.of(world));
        when(world.getPlayers()).thenReturn(List.of(observer));
        when(plugin.getServerSettings()).thenReturn(serverSettings);
        plugin.getConfig().set("Esp.enabled", true);
        final var esp = Esp.INSTANCE;
        final var cycle = ArgumentCaptor.forClass(Runnable.class);
        when(scheduler.runTaskTimer(eq(plugin), cycle.capture(), eq(100L), eq(Esp.ESP_INTERVAL_TICKS))).thenReturn(first, second);
        try {
            esp.activate();
            verify(plugin).registerListener(PlayerVisibility.INSTANCE);
            final var events = PacketEvents.getAPI().getEventManager();
            verify(events).registerListener(any(VisibilityPacketListener.class));
            PlayerVisibility.INSTANCE.setHidden(observer, targets(watched), targets());
            // The observer acquires bypass before the next cycle.
            final var bypassed = mock(User.class);
            when(bypassed.getPlayer()).thenReturn(observer);
            when(bypassed.isBypassed(esp.getBypassPermission())).thenReturn(true);
            try (var users = mockStatic(User.class, CALLS_REAL_METHODS)) {
                users.when(() -> User.getUser(observer)).thenReturn(bypassed);
                cycle.getValue().run();
            }
            verify(observer).showPlayer(plugin, watched);
            PlayerVisibility.INSTANCE.setHidden(observer, targets(watched), targets());
            esp.deactivate();
            verify(first).cancel();
            verify(observer, times(2)).showPlayer(plugin, watched);
            esp.activate();
            esp.activate();
            PlayerVisibility.INSTANCE.setHidden(observer, targets(), targets(watched));
            final var shutdown = mock(AntiCheatAddition.class);
            when(shutdown.getServerSettings()).thenReturn(serverSettings);
            when(shutdown.getLogger()).thenReturn(mock(java.util.logging.Logger.class));
            doCallRealMethod().when(shutdown).onDisable();
            shutdown.onDisable();
            final var order = inOrder(observer, PacketEvents.getAPI());
            order.verify(observer, times(2)).sendEquipmentChange(eq(watched), anyMap());
            order.verify(PacketEvents.getAPI()).terminate();
            verify(second).cancel();
            verify(events, times(2)).unregisterListener(any(VisibilityPacketListener.class));
            verify(scheduler, times(2)).runTaskTimer(eq(plugin), any(Runnable.class), eq(100L), eq(Esp.ESP_INTERVAL_TICKS));
        } finally {
            esp.deactivate();
            plugin.getConfig().set("Esp.enabled", enabled);
            when(plugin.getServerSettings()).thenReturn(settings);
            when(Bukkit.getScheduler()).thenReturn(previousScheduler);
            when(Bukkit.getWorlds()).thenReturn(worlds);
        }
    }

    private static void assertPayload(PacketWrapper<?> actual, PacketWrapper<?> expected)
    {
        final var actualBuffer = Unpooled.buffer();
        final var expectedBuffer = Unpooled.buffer();
        try {
            actual.setBuffer(actualBuffer);
            actual.write();
            expected.setBuffer(expectedBuffer);
            expected.write();
            assertEquals(expectedBuffer, actualBuffer);
        } finally {
            actualBuffer.release();
            expectedBuffer.release();
        }
    }

    private static HashSet<Player> targets(Player... players)
    {
        return new HashSet<>(List.of(players));
    }

    private static PacketListenerAbstract listener(PlayerVisibility visibility)
    {
        final var builder = mock(ModuleLoader.Builder.class);
        visibility.addListeners(builder);
        final var listener = ArgumentCaptor.forClass(PacketListenerAbstract.class);
        verify(builder).addPacketListeners(listener.capture());
        verify(builder).addListeners(visibility);
        return listener.getValue();
    }

    private static PacketSendEvent send(PacketListenerAbstract listener, Player recipient, PacketWrapper<?> packet)
    {
        final var event = packetEvent(recipient, packet);
        listener.onPacketSend(event);
        return event;
    }

    private static PacketSendEvent packetEvent(Player recipient, PacketWrapper<?> packet)
    {
        final var event = mock(PacketSendEvent.class, RETURNS_DEEP_STUBS);
        final var uuid = recipient.getUniqueId();
        when(event.getUser().getUUID()).thenReturn(uuid);
        when(event.getServerVersion()).thenReturn(packet.getServerVersion());
        when(event.getPacketType()).thenReturn(packet.getPacketTypeData().getPacketType());
        doReturn(packet).when(event).getLastUsedWrapper();
        return event;
    }

    private static void assertEquipment(PacketListenerAbstract listener, Player recipient, int id, boolean cancelled, Equipment... entries)
    {
        final var items = entries.length == 0 ? List.of(new Equipment(EquipmentSlot.HELMET, mock(ItemStack.class))) : List.of(entries);
        final var event = send(listener, recipient, new WrapperPlayServerEntityEquipment(id, items));
        verify(event, times(cancelled ? 1 : 0)).setCancelled(true);
    }
}
