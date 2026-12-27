package de.photon.anticheataddition.util.visibility;

import de.photon.anticheataddition.ServerVersion;
import de.photon.anticheataddition.modules.ModuleLoader;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Owns the visibility decisions made by ESP on the server thread.
 */
public final class PlayerVisibility implements Listener
{
    public static final PlayerVisibility INSTANCE = new PlayerVisibility(ServerVersion.ACTIVE);

    private final Map<Player, VisibilityState> observers = new HashMap<>();
    private final VisibilityPacketListener packets = new VisibilityPacketListener();
    private final VisibilityProvider provider;
    private final boolean equipmentSupported;

    PlayerVisibility(ServerVersion version)
    {
        provider = version.compareTo(ServerVersion.MC121_5) >= 0 ? new ModernVisibilityProvider() : new LegacyVisibilityProvider();
        equipmentSupported = version != ServerVersion.MC18;
    }

    public void addListeners(ModuleLoader.Builder builder)
    {
        builder.addListeners(this);
        builder.addPacketListeners(packets);
    }

    /**
     * Takes ownership of both fresh, mutable sets from ESP. Do not reuse them after this call.
     * Each observer has an independent view, even when two players are watching each other.
     */
    public void setHidden(Player observer, Set<Player> fullyHidden, Set<Player> equipmentHidden)
    {
        if (!equipmentSupported) equipmentHidden.clear();
        final var previous = observers.getOrDefault(observer, VisibilityState.EMPTY);
        final var next = new VisibilityState(fullyHidden, equipmentHidden);
        if (previous.equals(next)) return;

        next.excludeUnavailable(observer, previous);
        if (next.isEmpty()) {
            reset(observer);
            return;
        }

        observers.put(observer, next);
        // showPlayer can immediately send the player's real equipment.
        packets.update(observer, next);
        next.applyChanges(observer, previous, provider);
    }

    public void reset(Player observer)
    {
        final var previous = observers.remove(observer);
        if (previous == null) return;

        packets.remove(observer);
        VisibilityState.EMPTY.applyChanges(observer, previous, provider);
    }

    public void resetAll()
    {
        for (Player observer : Set.copyOf(observers.keySet())) reset(observer);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event)
    {
        final var leaving = event.getPlayer();
        observers.remove(leaving);
        packets.remove(leaving);

        // Forget the target without sending any reveal packets for a departing player.
        observers.entrySet().removeIf(entry -> {
            final var state = entry.getValue();
            if (!state.remove(leaving)) return false;
            packets.update(entry.getKey(), state);
            return state.isEmpty();
        });
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event)
    {
        // A replacement entity can have a different ID even when the player sets stay equal.
        final var player = event.getPlayer();
        observers.forEach((observer, state) -> {
            if (state.contains(player)) packets.update(observer, state);
        });
    }
}
