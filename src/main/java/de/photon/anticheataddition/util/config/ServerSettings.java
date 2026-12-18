package de.photon.anticheataddition.util.config;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads server settings at startup. Older Paper versions still store some keys in spigot.yml.
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class ServerSettings
{
    public static final Global<Boolean> BUNGEE_CORD = new Global<>("settings.bungeecord", "proxies.bungee-cord.enabled", Boolean.class, false);
    public static final PerWorld<Integer> PLAYER_TRACKING_RANGE = new PerWorld<>("entity-tracking-range.players", "entities.tracking-range.player", Integer.class, 139);

    public record Global<T>(String spigotPath, String paperPath, Class<T> type, T fallback) {}

    /**
     * Spigot paths are relative to {@code world-settings.<world>}, Paper paths to the root of paper-world.yml.
     */
    public record PerWorld<T>(String spigotPath, String paperPath, Class<T> type, T fallback) {}

    private final boolean paper;
    private final ConfigurationRepresentation spigot;
    private final ConfigurationRepresentation paperGlobal;
    private final ConfigurationRepresentation paperDefaults;
    private final Map<File, YamlConfiguration> paperWorlds = new HashMap<>();

    public ServerSettings()
    {
        this("Paper".equals(Bukkit.getName()),
             Configs.SPIGOT.getConfigurationRepresentation(),
             Configs.PAPER_GLOBAL.getConfigurationRepresentation(),
             Configs.PAPER_WORLD_DEFAULTS.getConfigurationRepresentation());
    }

    public <T> T get(Global<T> key)
    {
        final T value = paper ? read(paperGlobal.getYamlConfiguration(), key.paperPath(), key.type(), null) : null;
        if (value != null) return value;
        return read(spigot.getYamlConfiguration(), key.spigotPath(), key.type(), key.fallback());
    }

    public <T> T get(PerWorld<T> key)
    {
        return get(key, null);
    }

    /**
     * Resolve the default and override from the same platform, even if an old spigot.yml is still present.
     */
    public <T> T get(PerWorld<T> key, @Nullable World world)
    {
        // Do not directly check for paper as older paper version still use the spigot.yml
        final T paperDefault = paper ? read(paperDefaults.getYamlConfiguration(), key.paperPath(), key.type(), null) : null;
        if (paperDefault != null) {
            if (world == null) return paperDefault;

            final var file = new File(world.getWorldFolder(), "paper-world.yml");
            final var config = paperWorlds.computeIfAbsent(file, YamlConfiguration::loadConfiguration);
            return read(config, key.paperPath(), key.type(), paperDefault);
        }

        final var config = spigot.getYamlConfiguration();
        final T defaultValue = read(config, "world-settings.default." + key.spigotPath(), key.type(), key.fallback());
        if (world == null) return defaultValue;
        return read(config, "world-settings." + world.getName() + "." + key.spigotPath(), key.type(), defaultValue);
    }

    private static <T> T read(YamlConfiguration config, String path, Class<T> type, T fallback)
    {
        final var value = config.get(path);
        return type.isInstance(value) ? type.cast(value) : fallback;
    }
}
