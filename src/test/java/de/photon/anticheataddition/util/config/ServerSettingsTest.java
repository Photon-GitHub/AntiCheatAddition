package de.photon.anticheataddition.util.config;

import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static de.photon.anticheataddition.util.config.ServerSettings.BUNGEE_CORD;
import static de.photon.anticheataddition.util.config.ServerSettings.PLAYER_TRACKING_RANGE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServerSettingsTest
{
    @TempDir Path root;

    private ServerSettings settings(boolean paper)
    {
        return new ServerSettings(paper, config("spigot.yml"), config("paper-global.yml"), config("paper-world-defaults.yml"));
    }

    private ConfigurationRepresentation config(String name)
    {
        return new ConfigurationRepresentation(root.resolve(name).toFile());
    }

    private World world(String name)
    {
        final var world = mock(World.class);
        when(world.getName()).thenReturn(name);
        when(world.getWorldFolder()).thenReturn(root.resolve(name).toFile());
        return world;
    }

    private void writeSpigotConfig() throws IOException
    {
        Files.writeString(root.resolve("spigot.yml"), """
                settings:
                  bungeecord: true
                world-settings:
                  default:
                    entity-tracking-range:
                      players: 48
                  arena:
                    entity-tracking-range:
                      players: 64
                """);
    }

    private void writePaperConfig() throws IOException
    {
        Files.writeString(root.resolve("paper-global.yml"), "proxies:\n  bungee-cord:\n    enabled: false\n");
        Files.writeString(root.resolve("paper-world-defaults.yml"), "entities:\n  tracking-range:\n    player: 128\n");
        Files.writeString(Files.createDirectory(root.resolve("arena")).resolve("paper-world.yml"), "entities:\n  tracking-range:\n    player: 96\n");
    }

    @Test
    void spigotIgnoresLeftoverPaperFiles() throws IOException
    {
        writeSpigotConfig();
        writePaperConfig();
        final var settings = settings(false);
        assertTrue(settings.get(BUNGEE_CORD));
        assertEquals(48, settings.get(PLAYER_TRACKING_RANGE));
        assertEquals(64, settings.get(PLAYER_TRACKING_RANGE, world("arena")));
        assertEquals(48, settings.get(PLAYER_TRACKING_RANGE, world("world")));
    }

    @Test
    void olderPaperUsesSpigotSettings() throws IOException
    {
        writeSpigotConfig();
        Files.writeString(root.resolve("paper-global.yml"), "proxies:\n  bungee-cord:\n    online-mode: false\n");
        Files.writeString(root.resolve("paper-world-defaults.yml"), "entities: {}\n");
        final var settings = settings(true);
        assertTrue(settings.get(BUNGEE_CORD));
        assertEquals(48, settings.get(PLAYER_TRACKING_RANGE));
        assertEquals(64, settings.get(PLAYER_TRACKING_RANGE, world("arena")));
    }

    @Test
    void paperUsesDimensionOverridesAndIgnoresStaleSpigotSettings() throws IOException
    {
        writeSpigotConfig();
        writePaperConfig();
        final var settings = settings(true);
        assertFalse(settings.get(BUNGEE_CORD));
        assertEquals(128, settings.get(PLAYER_TRACKING_RANGE));
        assertEquals(96, settings.get(PLAYER_TRACKING_RANGE, world("arena")));
        Files.writeString(root.resolve("arena/paper-world.yml"), "_version: 33\n");
        assertEquals(128, settings(true).get(PLAYER_TRACKING_RANGE, world("arena")));
    }

    @Test
    void paperWorksWithoutSpigotFile() throws IOException
    {
        writePaperConfig();
        Files.writeString(root.resolve("paper-global.yml"), "proxies:\n  bungee-cord:\n    enabled: true\n");
        final var settings = settings(true);
        assertTrue(settings.get(BUNGEE_CORD));
        assertEquals(128, settings.get(PLAYER_TRACKING_RANGE));
        assertEquals(128, settings.get(PLAYER_TRACKING_RANGE, world("other")));
    }

    @Test
    void additionalKeysResolveIndependentlyAndUseTypedFallbacks() throws IOException
    {
        final var message = new ServerSettings.Global<>("messages.join", "join", String.class, "welcome");
        final var enabled = new ServerSettings.PerWorld<>("enabled", "feature.enabled", Boolean.class, false);
        Files.writeString(root.resolve("spigot.yml"), "messages: {join: hello}\nworld-settings: {default: {enabled: true}}\n");
        Files.writeString(root.resolve("paper-global.yml"), "join: 42\n");
        Files.writeString(root.resolve("paper-world-defaults.yml"), "feature: {enabled: false}\n");
        Files.writeString(Files.createDirectory(root.resolve("arena")).resolve("paper-world.yml"), "feature: {enabled: true}\n");

        final var settings = settings(true);
        assertEquals("hello", settings.get(message));
        assertFalse(settings.get(enabled));
        assertTrue(settings.get(enabled, world("arena")));
        assertEquals(139, settings.get(PLAYER_TRACKING_RANGE));
    }
}
