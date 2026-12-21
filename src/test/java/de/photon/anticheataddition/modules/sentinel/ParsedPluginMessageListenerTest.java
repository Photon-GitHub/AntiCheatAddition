package de.photon.anticheataddition.modules.sentinel;

import de.photon.anticheataddition.Dummy;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ParsedPluginMessageListenerTest
{
    @Test
    void onlyMinecraftBrandChannelsStripTheLengthPrefix()
    {
        final var received = new ArrayList<String>();
        final ParsedPluginMessageListener listener = (_, _, message) -> received.add(message);
        final var player = Dummy.mockPlayer();
        final String raw = "\007vanilla";
        final byte[] payload = raw.getBytes(StandardCharsets.UTF_8);

        listener.onPluginMessageReceived("minecraft:brand", player, payload);
        listener.onPluginMessageReceived("MC|Brand", player, payload);
        listener.onPluginMessageReceived("lc:brand", player, payload);

        assertEquals(List.of("vanilla", "vanilla", raw), received);
    }
}
