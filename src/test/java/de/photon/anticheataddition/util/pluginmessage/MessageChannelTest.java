package de.photon.anticheataddition.util.pluginmessage;

import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.ServerVersion;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mockStatic;

class MessageChannelTest
{
    @BeforeAll
    static void setup()
    {
        Dummy.mockEnvironment();
        // Initialize constants with the normal server version before mocking legacy support.
        assertEquals("minecraft:brand", MessageChannel.MC_BRAND_CHANNEL.getChannel().orElseThrow());
    }

    @Test
    void modernChannels()
    {
        assertEquals(MessageChannel.MC_BRAND_CHANNEL, MessageChannel.of("minecraft:brand"));
        assertEquals("example:some/key", MessageChannel.of("example", "some/key", "example" + ':' + "some/key").getChannel().orElseThrow());
        assertTrue(MessageChannel.of("MC|Brand").getChannel().isEmpty());
        assertTrue(MessageChannel.of(null, null, "BSprint").getChannel().isEmpty());
    }

    @Test
    void legacyChannels()
    {
        try (var version = mockStatic(ServerVersion.class)) {
            version.when(() -> ServerVersion.containsActive(ServerVersion.LEGACY_PLUGIN_MESSAGE_VERSIONS)).thenReturn(true);
            assertEquals(MessageChannel.of("MC|Brand"), MessageChannel.of("minecraft:brand"));
            assertEquals("PX|Version", MessageChannel.of("px:version").getChannel().orElseThrow());
            assertEquals("WDL|INIT", MessageChannel.of("wdl:init").getChannel().orElseThrow());
            assertEquals("the5zigmod:5zig_reg", MessageChannel.of("the5zigmod:5zig_reg").getChannel().orElseThrow());
            assertTrue(MessageChannel.of("example", "main", null).getChannel().isEmpty());
        }
    }

    @Test
    void malformedNames()
    {
        for (String name : new String[]{"", " ", ":", ":key", "prefix:", "a:b:", "a:b:c", "a:Key", "a b:c", "a:b|"}) {
            assertThrows(IllegalArgumentException.class, () -> MessageChannel.of(name), name);
        }
    }
}
