package de.photon.anticheataddition.util.protocol;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.settings.PacketEventsSettings;
import com.github.retrooper.packetevents.util.LogManager;
import de.photon.anticheataddition.Dummy;
import io.netty.buffer.Unpooled;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LivingEntityIdLookupTest
{
    @Test
    void tracksLivingSpawnsAcrossProtocolChanges()
    {
        Dummy.mockAntiCheatAddition();
        final var api = PacketEvents.getAPI();
        final var scheduler = Bukkit.getScheduler();
        final var settings = api.getSettings();
        final var previousLog = api.getLogManager();
        final var log = mock(LogManager.class);
        when(api.getLogManager()).thenReturn(log);
        final var previousServer = api.getServerManager();
        final var server = mock(ServerManager.class);
        when(server.getVersion()).thenReturn(ServerVersion.V_26_4);
        when(api.getServerManager()).thenReturn(server);
        final var mockScheduler = mock(BukkitScheduler.class);
        when(Bukkit.getScheduler()).thenReturn(mockScheduler);
        when(api.getSettings()).thenReturn(new PacketEventsSettings());
        try {
            final var lookup = LivingEntityIdLookup.INSTANCE;
            final var listener = ArgumentCaptor.forClass(PacketListenerAbstract.class);
            verify(api.getEventManager(), atLeastOnce()).registerListener(listener.capture());

            spawn(listener.getValue(), ServerVersion.V_1_18, PacketType.Play.Server.SPAWN_LIVING_ENTITY, 1, EntityTypes.ZOMBIE);
            spawn(listener.getValue(), ServerVersion.V_1_19, PacketType.Play.Server.SPAWN_PLAYER, 2, EntityTypes.PLAYER);
            spawn(listener.getValue(), ServerVersion.V_1_19, PacketType.Play.Server.SPAWN_ENTITY, 3, EntityTypes.COW);
            spawn(listener.getValue(), ServerVersion.V_1_20_2, PacketType.Play.Server.SPAWN_ENTITY, 4, EntityTypes.PLAYER);
            spawn(listener.getValue(), ServerVersion.V_26_4, PacketType.Play.Server.SPAWN_ENTITY, 5, EntityTypes.ARROW);
            spawn(listener.getValue(), ServerVersion.V_26_4, PacketType.Play.Server.SPAWN_ENTITY, 6, EntityTypes.PLAYER);

            assertSame(EntityTypes.ZOMBIE, lookup.getEntityType(1));
            assertSame(EntityTypes.PLAYER, lookup.getEntityType(2));
            assertSame(EntityTypes.COW, lookup.getEntityType(3));
            assertSame(EntityTypes.PLAYER, lookup.getEntityType(4));
            assertNull(lookup.getEntityType(5));
            assertSame(EntityTypes.PLAYER, lookup.getEntityType(6));
        } finally {
            when(Bukkit.getScheduler()).thenReturn(scheduler);
            when(api.getSettings()).thenReturn(settings);
            when(api.getLogManager()).thenReturn(previousLog);
            when(api.getServerManager()).thenReturn(previousServer);
        }
    }

    private static void spawn(PacketListenerAbstract listener, ServerVersion version, PacketType.Play.Server packet, int id, EntityType type)
    {
        final var event = mock(PacketSendEvent.class, RETURNS_DEEP_STUBS);
        when(event.getServerVersion()).thenReturn(version);
        when(event.getPacketType()).thenReturn(packet);
        final var buf = Unpooled.buffer();
        try {
            when(event.getByteBuf()).thenReturn(buf);
            ByteBufHelper.writeVarInt(buf, id);
            buf.writeZero(16); // UUID
            if (packet != PacketType.Play.Server.SPAWN_PLAYER) ByteBufHelper.writeVarInt(buf, type.getId(version.toClientVersion()));
            buf.writeZero(24); // position
            // Rotation, optional object data and velocity (compressed since 1.21.9).
            if (packet == PacketType.Play.Server.SPAWN_PLAYER) buf.writeZero(2);
            else if (packet == PacketType.Play.Server.SPAWN_LIVING_ENTITY) buf.writeZero(9);
            else buf.writeZero(version.isNewerThanOrEquals(ServerVersion.V_1_21_9) ? 5 : 10);
            listener.onPacketSend(event);
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }
}
