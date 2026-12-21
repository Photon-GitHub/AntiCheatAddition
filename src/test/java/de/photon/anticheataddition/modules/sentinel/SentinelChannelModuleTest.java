package de.photon.anticheataddition.modules.sentinel;

import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.Dummy;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SentinelChannelModuleTest
{
    @Test
    void invalidAndUnsupportedChannelsDoNotPreventOtherRegistrations()
    {
        Dummy.mockAntiCheatAddition();
        final var plugin = AntiCheatAddition.getInstance();
        final var config = plugin.getConfig();
        final var path = "Sentinel.Custom.TestChannels";
        config.set(path + ".enabled", true);
        config.set(path + ".commands", List.of());
        config.set(path + ".containsAll", List.of());
        config.set(path + ".containsAny", List.of());
        config.set(path + ".incoming_channels", List.of("a:", "minecraft:test", "example:" + "x".repeat(80),
                                                       "MC|Brand", "minecraft:brand", "example:ok", "example:ok"));
        try {
            final var loader = new SentinelChannelModule("Custom.TestChannels").getModuleLoader();
            assertTrue(loader.load());
            try {
                assertEquals(Set.of("minecraft:brand", "example:ok"), Bukkit.getMessenger().getIncomingChannels(plugin));
            } finally {
                loader.unload();
            }
            assertTrue(Bukkit.getMessenger().getIncomingChannels(plugin).isEmpty());
        } finally {
            config.set(path, null);
        }
    }
}
