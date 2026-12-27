package de.photon.anticheataddition.util.visibility;

import de.photon.anticheataddition.util.log.Log;
import org.bukkit.entity.Player;

import java.util.Set;

/** Disjoint sets for one observer. Bukkit owns entity tracking, ACA only tracks its own hides. */
record VisibilityState(Set<Player> fullyHidden, Set<Player> equipmentHidden)
{
    static final VisibilityState EMPTY = new VisibilityState(Set.of(), Set.of());

    boolean isEmpty()
    {
        return fullyHidden.isEmpty() && equipmentHidden.isEmpty();
    }

    void excludeUnavailable(Player observer, VisibilityState previous)
    {
        fullyHidden.removeIf(player -> !previous.canHide(observer, player));
        equipmentHidden.removeIf(player -> fullyHidden.contains(player) || !previous.canHide(observer, player));
    }

    private boolean canHide(Player observer, Player player)
    {
        // canSee is also false for our own hides. Skip other plugins' hides and retry next cycle.
        return !player.equals(observer) && (fullyHidden.contains(player) || observer.canSee(player));
    }

    boolean contains(Player player)
    {
        return fullyHidden.contains(player) || equipmentHidden.contains(player);
    }

    boolean remove(Player player)
    {
        return fullyHidden.remove(player) || equipmentHidden.remove(player);
    }

    void applyChanges(Player observer, VisibilityState previous, VisibilityProvider provider)
    {
        for (Player player : fullyHidden) {
            if (previous.fullyHidden.contains(player)) continue;
            provider.hidePlayer(observer, player);
            VisibilityProvider.restoreTablistEntry(observer, player);
            Log.finest(() -> "Player " + player.getName() + " has been fully hidden from " + observer.getName());
        }

        for (Player player : previous.fullyHidden) {
            if (fullyHidden.contains(player)) continue;
            provider.showPlayer(observer, player);
            Log.finest(() -> "Player " + player.getName() + " has been revealed to " + observer.getName());
        }

        for (Player player : equipmentHidden) {
            if (previous.equipmentHidden.contains(player) || !observer.canSee(player)) continue;
            provider.hideEquipment(observer, player);
            Log.finest(() -> "Player " + player.getName() + "'s equipment has been hidden from " + observer.getName());
        }

        for (Player player : previous.equipmentHidden) {
            if (contains(player) || !observer.canSee(player)) continue;
            provider.showEquipment(observer, player);
            Log.finest(() -> "Player " + player.getName() + "'s equipment has been revealed to " + observer.getName());
        }
    }
}
