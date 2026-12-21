package de.photon.anticheataddition.util.pluginmessage;

import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.util.pluginmessage.labymod.LabyProtocolUtil;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ACAByteBufUtilTest
{
    private final ByteBuf buffer = Unpooled.buffer();

    @BeforeAll
    static void setup()
    {
        Dummy.mockEnvironment();
    }

    @AfterEach
    void release()
    {
        buffer.release();
    }

    @Test
    void consecutiveStringsUseUtf8ByteLengths()
    {
        buffer.writeBytes(LabyProtocolUtil.getBytesToSend("INFO", "ä🍵"));
        assertEquals(4, buffer.getByte(0));
        assertEquals("INFO", ACAByteBufUtil.readString(buffer));
        assertEquals(6, buffer.getByte(buffer.readerIndex()));
        assertEquals("ä🍵", ACAByteBufUtil.readString(buffer));
        assertFalse(buffer.isReadable());
    }

    @Test
    void varIntBoundary()
    {
        ACAByteBufUtil.writeString(buffer, "");
        ACAByteBufUtil.writeString(buffer, "a".repeat(127));
        ACAByteBufUtil.writeString(buffer, "ä".repeat(64));
        assertEquals("", ACAByteBufUtil.readString(buffer));
        assertEquals(127, buffer.getUnsignedByte(buffer.readerIndex()));
        assertEquals("a".repeat(127), ACAByteBufUtil.readString(buffer));
        assertEquals(0x8001, buffer.getUnsignedShort(buffer.readerIndex()));
        assertEquals("ä".repeat(64), ACAByteBufUtil.readString(buffer));
    }

    @Test
    void invalidStringLengths()
    {
        buffer.writeByte(0x80);
        assertThrows(IndexOutOfBoundsException.class, () -> ACAByteBufUtil.readString(buffer));
        buffer.clear();
        ByteBufHelper.writeVarInt(buffer, -1);
        assertThrows(IllegalArgumentException.class, () -> ACAByteBufUtil.readString(buffer));
        ByteBufHelper.writeVarInt(buffer.clear(), Short.MAX_VALUE * 3 + 1);
        assertThrows(IllegalArgumentException.class, () -> ACAByteBufUtil.readString(buffer));
        buffer.clear().writeByte(2).writeByte(42);
        assertThrows(IndexOutOfBoundsException.class, () -> ACAByteBufUtil.readString(buffer));
    }

    @Test
    void copyingOnlyReadableBytesDoesNotConsumeOrShareThem()
    {
        buffer.writeBytes(new byte[] { 1, 2, 3 }).skipBytes(1);
        final var copy = ACAByteBufUtil.toArray(buffer);
        assertArrayEquals(new byte[] { 2, 3 }, copy);
        assertArrayEquals(ByteBufHelper.copyBytes(buffer), copy);
        copy[0] = 0;
        assertEquals(2, buffer.readByte());
    }

    @Test
    void arrayLimitsAndTruncation()
    {
        ACAByteBufUtil.writeByteArray(buffer, new byte[] { 1, 2 });
        assertArrayEquals(new byte[] { 1, 2 }, ACAByteBufUtil.readArray(buffer, 2));
        buffer.resetReaderIndex();
        assertThrows(IllegalArgumentException.class, () -> ACAByteBufUtil.readArray(buffer, 1));
        buffer.clear().writeByte(2).writeByte(1);
        assertThrows(IllegalArgumentException.class, () -> ACAByteBufUtil.readArray(buffer));
    }
}
