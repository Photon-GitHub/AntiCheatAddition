package de.photon.anticheataddition.util.minecraft.ping;

import com.github.retrooper.packetevents.PacketEvents;
import org.bukkit.entity.Player;

final class LegacyPingProvider implements PingProvider
{
    @Override
    public int getPing(final Player player)
    {
        // PacketEvents returns -1 when the legacy ping is unavailable.
        return Math.max(0, PacketEvents.getAPI().getPlayerManager().getPing(player));
    }
}
