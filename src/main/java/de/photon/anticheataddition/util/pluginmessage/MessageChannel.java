package de.photon.anticheataddition.util.pluginmessage;

import com.google.common.base.Preconditions;
import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.ServerVersion;
import lombok.EqualsAndHashCode;
import org.bukkit.Bukkit;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Optional;

@EqualsAndHashCode
public final class MessageChannel
{
    public static final MessageChannel EMPTY = new MessageChannel(null);

    public static final MessageChannel MC_BRAND_CHANNEL = MessageChannel.of("minecraft", "brand", "MC|Brand");
    public static final MessageChannel LABYMOD_CHANNEL = MessageChannel.of("labymod3", "main", "LMC");
    public static final MessageChannel SCHEMATICA_CHANNEL = MessageChannel.ofLegacy("schematica");
    public static final MessageChannel BETTER_SPRINTING_CHANNEL = MessageChannel.of("bsm", "settings", "BSM");

    private final String channel;

    private MessageChannel(String channel)
    {
        this.channel = channel;
    }

    @NotNull
    public static MessageChannel of(final String channel)
    {
        final int separator = channel.indexOf(':');

        // Seperator does not exist -> Legacy
        if (separator < 0) return ofLegacy(channel);

        // Ensure that it is a proper key.
        Preconditions.checkArgument(separator == channel.lastIndexOf(':'), "Expected only one ':' separator.");
        final String prefix = channel.substring(0, separator);
        final String key = channel.substring(separator + 1);

        Preconditions.checkArgument(!prefix.isBlank() && !key.isBlank(), "Expected a namespace and a channel key.");
        final String legacyName = switch (prefix) {
            case "minecraft" -> "MC|" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
            case "px" -> "PX|" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
            case "wdl" -> "WDL|" + key.toUpperCase(Locale.ROOT);
            default -> prefix + ':' + key;
        };
        return MessageChannel.of(prefix, key, legacyName);
    }

    @NotNull
    public static MessageChannel of(final String prefix, final String key, final String legacyName)
    {
        if (ServerVersion.containsActive(ServerVersion.LEGACY_PLUGIN_MESSAGE_VERSIONS)) return ofLegacy(legacyName);
        if (prefix == null || key == null) return EMPTY;
        Preconditions.checkArgument(prefix.matches("[a-z0-9._-]+") && key.matches("[a-z0-9._/-]+"), "Invalid namespace or key. Use lowercase Minecraft identifiers.");
        return new MessageChannel(prefix + ':' + key);
    }

    @NotNull
    public static MessageChannel ofLegacy(final String legacyName)
    {
        if (legacyName == null) return EMPTY;
        Preconditions.checkArgument(!legacyName.isBlank(), "Channel name cannot be blank.");
        return ServerVersion.containsActive(ServerVersion.LEGACY_PLUGIN_MESSAGE_VERSIONS) ? new MessageChannel(legacyName) : EMPTY;
    }

    /**
     * Returns the channel name, or an empty {@link Optional} if this server version does not support it.
     */
    public Optional<String> getChannel()
    {
        return Optional.ofNullable(channel);
    }

    /**
     * Registers the incoming channel for a certain {@link PluginMessageListener}
     */
    public void registerIncomingChannel(final PluginMessageListener listener)
    {
        this.getChannel().ifPresent(channel -> Bukkit.getMessenger().registerIncomingPluginChannel(AntiCheatAddition.getInstance(), channel, listener));
    }

    /**
     * Unregisters the incoming channel for a certain {@link PluginMessageListener}
     */
    public void unregisterIncomingChannel(final PluginMessageListener listener)
    {
        this.getChannel().ifPresent(channel -> Bukkit.getMessenger().unregisterIncomingPluginChannel(AntiCheatAddition.getInstance(), channel, listener));
    }

    /**
     * Registers the outgoing channel for this plugin.
     */
    public void registerOutgoingChannel()
    {
        this.getChannel().ifPresent(channel -> Bukkit.getMessenger().registerOutgoingPluginChannel(AntiCheatAddition.getInstance(), channel));
    }

    /**
     * Unregisters the outgoing channel for this plugin.
     */
    public void unregisterOutgoingChannel()
    {
        this.getChannel().ifPresent(channel -> Bukkit.getMessenger().unregisterOutgoingPluginChannel(AntiCheatAddition.getInstance(), channel));
    }
}
