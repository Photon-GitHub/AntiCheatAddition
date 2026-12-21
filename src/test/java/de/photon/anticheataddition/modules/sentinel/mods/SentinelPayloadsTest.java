package de.photon.anticheataddition.modules.sentinel.mods;

import de.photon.anticheataddition.Dummy;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class SentinelPayloadsTest
{
    @BeforeAll
    static void setup()
    {
        Dummy.mockAntiCheatAddition();
    }

    // Compare with the old Netty encoders, excluding unwritten backing array capacity.
    private static void assertPayload(ByteBuf previous, byte[] actual)
    {
        try {
            final byte[] expected = new byte[previous.readableBytes()];
            previous.readBytes(expected);
            assertArrayEquals(expected, actual);
        } finally {
            previous.release();
        }
    }

    @Test
    void fiveZigRegistration()
    {
        assertPayload(Unpooled.buffer().writeInt(4), FiveZigSentinel.MESSAGE);
    }

    @Test
    void betterSprinting()
    {
        for (boolean disable : new boolean[]{false, true}) {
            assertPayload(Unpooled.buffer().writeByte(disable ? 1 : 2), BetterSprintingSentinel.encodeToggle(disable));
        }
        for (int mask = 0; mask < 4; mask++) {
            final boolean boost = (mask & 1) != 0;
            final boolean allDirs = (mask & 2) != 0;
            assertPayload(Unpooled.buffer().writeByte(0).writeBoolean(!boost).writeBoolean(!allDirs),
                          BetterSprintingSentinel.encodeSettings(boost, allDirs));
        }
    }

    @Test
    void schematica()
    {
        for (int mask = 0; mask < 8; mask++) {
            final boolean printer = (mask & 1) != 0;
            final boolean save = (mask & 2) != 0;
            final boolean load = (mask & 4) != 0;
            assertPayload(Unpooled.buffer().writeByte(0).writeBoolean(!printer).writeBoolean(!save).writeBoolean(!load),
                          SchematicaSentinel.encodeCapabilities(printer, save, load));
        }
    }
}
