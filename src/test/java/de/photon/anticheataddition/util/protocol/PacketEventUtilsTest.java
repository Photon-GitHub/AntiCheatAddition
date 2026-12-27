package de.photon.anticheataddition.util.protocol;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import de.photon.anticheataddition.Dummy;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PacketEventUtilsTest
{
    @Test
    void extractsBothRotationFormats()
    {
        Dummy.mockEnvironment();
        for (var version : new ServerVersion[] { ServerVersion.V_1_8, ServerVersion.V_26_4 }) {
            for (var type : new PacketType.Play.Client[] { PacketType.Play.Client.PLAYER_ROTATION, PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION }) {
                final var event = mock(PacketReceiveEvent.class, RETURNS_DEEP_STUBS);
                when(event.getPacketType()).thenReturn(type);
                when(event.getServerVersion()).thenReturn(version);
                final var buf = Unpooled.buffer();
                try {
                    when(event.getByteBuf()).thenReturn(buf);
                    if (type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION) buf.writeZero(24);
                    buf.writeFloat(370.5F).writeFloat(-42.25F).writeByte(1);
                    assertEquals(new PacketEventUtils.Rotation(370.5F, -42.25F), PacketEventUtils.getRotationFromEvent(event));
                    assertFalse(buf.isReadable());
                } finally {
                    buf.release();
                }
            }
        }
    }

    @Test
    void rejectsUnrelatedPackets()
    {
        final var event = mock(PacketReceiveEvent.class);
        when(event.getPacketType()).thenReturn(PacketType.Play.Client.PLAYER_POSITION);
        assertThrows(IllegalStateException.class, () -> PacketEventUtils.getRotationFromEvent(event));
    }
}
