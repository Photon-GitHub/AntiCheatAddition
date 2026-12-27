package de.photon.anticheataddition.util.protocol;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.modules.Module;
import de.photon.anticheataddition.user.User;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PacketAdapterBuilderTest
{
    private final Module module = mock(Module.class);
    private final PacketReceiveEvent receive = mock(PacketReceiveEvent.class);
    private final PacketSendEvent send = mock(PacketSendEvent.class);

    @BeforeAll
    static void setup()
    {
        Dummy.mockAntiCheatAddition();
    }

    @Test
    void allCallbackCombinationsRespectOrderAndBypass()
    {
        when(receive.getPacketType()).thenReturn(PacketType.Play.Client.PLAYER_ROTATION);
        when(send.getPacketType()).thenReturn(PacketType.Play.Server.ENTITY_METADATA);
        when(module.getBypassPermission()).thenReturn("test.bypass");
        final var valid = mock(User.class);
        final var bypassed = mock(User.class);
        final var player = Dummy.mockPlayer();
        when(valid.getPlayer()).thenReturn(player);
        when(bypassed.getPlayer()).thenReturn(player);
        when(bypassed.isBypassed("test.bypass")).thenReturn(true);

        try (var users = mockStatic(User.class, CALLS_REAL_METHODS)) {
            for (User user : new User[] { valid, bypassed, null }) {
                users.when(() -> User.getUser(receive)).thenReturn(user);
                users.when(() -> User.getUser(send)).thenReturn(user);
                for (int mask = 1; mask < 16; mask++) {
                    final var builder = PacketAdapterBuilder.of(module, receive.getPacketType(), send.getPacketType());
                    final var calls = new StringBuilder();
                    if ((mask & 1) != 0) builder.onReceivingRaw(e -> calls.append('R'));
                    if ((mask & 2) != 0) builder.onReceiving((e, u) -> calls.append('r'));
                    if ((mask & 4) != 0) builder.onSendingRaw(e -> calls.append('S'));
                    if ((mask & 8) != 0) builder.onSending((e, u) -> calls.append('s'));

                    final var listener = (PacketListenerAbstract) builder.build();
                    listener.onPacketReceive(receive);
                    listener.onPacketSend(send);
                    final String expected = ((mask & 1) != 0 ? "R" : "") + ((mask & 2) != 0 && user == valid ? "r" : "")
                                          + ((mask & 4) != 0 ? "S" : "") + ((mask & 8) != 0 && user == valid ? "s" : "");
                    assertEquals(expected, calls.toString(), "Callback mask " + mask);
                }
            }
        }
    }

    @Test
    void builtListenerKeepsOriginalTypesAndCallbacks()
    {
        final var types = new HashSet<PacketTypeCommon>(Set.of(PacketType.Play.Client.PLAYER_ROTATION));
        final var calls = new StringBuilder();
        final var builder = PacketAdapterBuilder.of(module, types).onReceivingRaw(e -> calls.append('A'));
        final var first = (PacketListenerAbstract) builder.build();
        types.clear();
        final var second = (PacketListenerAbstract) builder.onReceivingRaw(e -> calls.append('B')).build();
        when(receive.getPacketType()).thenReturn(PacketType.Play.Client.PLAYER_ROTATION);
        first.onPacketReceive(receive);
        second.onPacketReceive(receive);
        when(receive.getPacketType()).thenReturn(PacketType.Play.Client.PLAYER_POSITION);
        first.onPacketReceive(receive);
        assertEquals("AB", calls.toString());
    }

    @Test
    void rejectsNullCallbacks()
    {
        final var builder = PacketAdapterBuilder.of(module, PacketType.Play.Client.PLAYER_ROTATION);
        assertThrows(NullPointerException.class, () -> builder.onReceiving(null));
        assertThrows(NullPointerException.class, () -> builder.onSending(null));
        assertThrows(NullPointerException.class, () -> builder.onReceivingRaw(null));
        assertThrows(NullPointerException.class, () -> builder.onSendingRaw(null));
    }

    @Test
    void onlyAnInterruptedWaitSetsTheInterruptFlag()
    {
        final var previous = Bukkit.getScheduler();
        final var scheduler = mock(BukkitScheduler.class);
        when(Bukkit.getScheduler()).thenReturn(scheduler);
        try {
            final Callable<Boolean> task = () -> true;
            final var cancelled = new CompletableFuture<Boolean>();
            cancelled.cancel(false);
            when(scheduler.callSyncMethod(any(), same(task)))
                    .thenReturn(CompletableFuture.failedFuture(new IllegalStateException()))
                    .thenReturn(cancelled)
                    .thenReturn(new CompletableFuture<>());

            assertFalse(PacketAdapterBuilder.checkSync(task));
            assertFalse(Thread.currentThread().isInterrupted());
            assertFalse(PacketAdapterBuilder.checkSync(task));
            assertFalse(Thread.currentThread().isInterrupted());
            Thread.currentThread().interrupt();
            assertFalse(PacketAdapterBuilder.checkSync(1, TimeUnit.SECONDS, task));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
            when(Bukkit.getScheduler()).thenReturn(previous);
        }
    }
}
