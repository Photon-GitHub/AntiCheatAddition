package de.photon.anticheataddition.util.pluginmessage;

import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import com.github.retrooper.packetevents.netty.buffer.UnpooledByteBufAllocationHelper;
import lombok.experimental.UtilityClass;

import java.nio.charset.StandardCharsets;

@UtilityClass
public final class ACAByteBufUtil
{
    private static final int MAX_STRING_LENGTH = Short.MAX_VALUE;
    private static final int MAX_STRING_BYTES = MAX_STRING_LENGTH * 3;

    public static byte[] encodeStrings(String... strings)
    {
        final var buf = UnpooledByteBufAllocationHelper.buffer();
        try {
            for (String value : strings) writeString(buf, value);
            return toArray(buf);
        } finally {
            ByteBufHelper.release(buf);
        }
    }

    public static String readFirstString(byte[] payload)
    {
        final var buf = UnpooledByteBufAllocationHelper.wrappedBuffer(payload);
        try {
            return readString(buf);
        } finally {
            ByteBufHelper.release(buf);
        }
    }

    public static void writeString(Object buf, String s)
    {
        writeByteArray(buf, s.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads a string from the given byte buffer
     *
     * @param buf the byte buffer the string should be read from
     * @return the string read
     */
    public static String readString(Object buf)
    {
        final int length = ByteBufHelper.readVarInt(buf);

        if (length < 0) throw new IllegalArgumentException("String len smaller than zero.");
        if (length > MAX_STRING_BYTES) throw new IllegalArgumentException("Cannot receive string longer than " + MAX_STRING_BYTES + " bytes (got " + length + " bytes)");
        if (length > ByteBufHelper.readableBytes(buf)) throw new IndexOutOfBoundsException("Truncated string.");

        final var value = ByteBufHelper.toString(buf, ByteBufHelper.readerIndex(buf), length, StandardCharsets.UTF_8);
        ByteBufHelper.skipBytes(buf, length);
        return value;
    }

    public static void writeByteArray(Object buf, byte[] bytes)
    {
        ByteBufHelper.writeVarInt(buf, bytes.length);
        ByteBufHelper.writeBytes(buf, bytes);
    }

    /** Copies the readable bytes without advancing the reader index. */
    public static byte[] toArray(Object buf)
    {
        return ByteBufHelper.copyBytes(buf);
    }

    public static byte[] readArray(Object buf)
    {
        return readArray(buf, ByteBufHelper.readableBytes(buf));
    }

    public static byte[] readArray(Object buf, int limit)
    {
        if (limit < 0) throw new IllegalArgumentException("Byte array limit smaller than zero.");

        final int len = ByteBufHelper.readVarInt(buf);

        if (len < 0) throw new IllegalArgumentException("Byte array len smaller than zero.");

        final int available = Math.min(limit, ByteBufHelper.readableBytes(buf));
        if (len > available) throw new IllegalArgumentException("Cannot receive byte array longer than " + available + " (got " + len + " bytes)");

        final byte[] ret = new byte[len];
        ByteBufHelper.readBytes(buf, ret);
        return ret;
    }
}
