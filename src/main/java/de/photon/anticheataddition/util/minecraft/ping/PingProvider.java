package de.photon.anticheataddition.util.minecraft.ping;

import com.github.retrooper.packetevents.PacketEvents;
import lombok.experimental.UtilityClass;
import org.bukkit.entity.Player;

@UtilityClass
public final class PingProvider
{
    /**
     * Gets the server-reported ping of a {@link Player}.
     *
     * @return the player's ping in milliseconds, or 0 if unavailable.
     */
    public static int getPing(Player player)
    {
        // PacketEvents returns -1 when the legacy ping is unavailable.
        return Math.max(0, PacketEvents.getAPI().getPlayerManager().getPing(player));
    }

    /**
     * Checks if a player's ping is at most maxPing or the maxPing is negative.
     *
     * @param maxPing the maximum ping a player may have to make this method return true.
     *                A negative ping will always return true.
     */
    public static boolean atMostMaxPing(Player player, int maxPing)
    {
        return maxPing < 0 || getPing(player) <= maxPing;
    }
}
