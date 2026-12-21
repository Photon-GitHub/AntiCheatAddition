package de.photon.anticheataddition.modules.sentinel;

import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;

public interface ParsedPluginMessageListener extends PluginMessageListener
{
    @Override
    default void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message)
    {
        final String decoded = switch (channel) {
            case "minecraft:brand", "MC|Brand" -> decodeBrand(message);
            default -> new String(message, StandardCharsets.UTF_8);
        };
        onPluginMessageReceived(channel, player, decoded);
    }

    private static String decodeBrand(byte[] message)
    {
        // A Minecraft string has a VarInt byte length. Only strip it if it covers the entire
        // remaining payload, since some clients send the brand as plain UTF-8 instead.
        int length = 0;
        // Even the largest Minecraft string (32767 * 3 bytes) fits a three-byte VarInt.
        for (int i = 0; i < message.length && i < 3; i++) {
            final byte current = message[i];
            length |= (current & 0x7F) << (7 * i);
            if (current < 0) continue;

            final int offset = i + 1;
            if (length == message.length - offset) return new String(message, offset, length, StandardCharsets.UTF_8);
            break;
        }
        return new String(message, StandardCharsets.UTF_8);
    }

    void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, @NotNull String message);
}
