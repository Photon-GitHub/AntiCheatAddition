package de.photon.anticheataddition.modules.additions.esp;

import com.github.davidmoten.rtreemulti.Entry;
import com.github.davidmoten.rtreemulti.RTree;
import com.github.davidmoten.rtreemulti.geometry.Point;
import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.modules.Module;
import de.photon.anticheataddition.modules.ModuleLoader;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.util.log.Log;
import de.photon.anticheataddition.util.visibility.PlayerVisibility;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.stream.Collectors;

import static de.photon.anticheataddition.util.config.ServerSettings.PLAYER_TRACKING_RANGE;

public final class Esp extends Module
{
    public static final Esp INSTANCE = new Esp();

    public static final long ESP_INTERVAL_TICKS = Esp.INSTANCE.loadLong(".interval_ticks", 2L);
    private static final boolean ONLY_FULL_HIDE = Esp.INSTANCE.loadBoolean(".only_full_hide", false);

    private static final int MAX_TRACKING_RANGE = PLAYER_TRACKING_RANGE.fallback();

    private volatile BukkitTask task;

    private Esp()
    {
        super("Esp");
    }

    @Override
    protected ModuleLoader createModuleLoader()
    {
        final var builder = ModuleLoader.builder(this);
        PlayerVisibility.INSTANCE.addListeners(builder);
        return builder.build();
    }

    @Override
    protected void enable()
    {
        // ---------------------------------------------------- Auto-configuration ----------------------------------------------------- //
        final var settings = AntiCheatAddition.getInstance().getServerSettings();
        final int defaultTrackingRange = settings.get(PLAYER_TRACKING_RANGE);
        final var playerTrackingRanges = new HashMap<World, Integer>();
        for (World world : Bukkit.getWorlds()) {
            final int range = settings.get(PLAYER_TRACKING_RANGE, world);
            if (range < MAX_TRACKING_RANGE) playerTrackingRanges.put(world, range);
        }

        Log.info(() -> "ESP | Default player tracking range: " + defaultTrackingRange);
        Log.info(() -> "ESP | OnlyFullHide: " + ONLY_FULL_HIDE);

        // ----------------------------------------------------------- Task ------------------------------------------------------------ //

        task = Bukkit.getScheduler().runTaskTimer(AntiCheatAddition.getInstance(), () -> {
            for (World world : Bukkit.getWorlds()) {
                final int playerTrackingRange = playerTrackingRanges.getOrDefault(world, defaultTrackingRange);

                final var worldPlayers = new ArrayList<Player>();
                for (Player player : world.getPlayers()) {
                    // This observer may have acquired bypass since the previous cycle.
                    if (User.isUserInvalid(User.getUser(player), this)) PlayerVisibility.INSTANCE.reset(player);
                    else worldPlayers.add(player);
                }

                if (worldPlayers.isEmpty()) continue;

                // Create the entries upfront to avoid creating the tree multiple times.
                final List<Entry<Player, Point>> entries = worldPlayers.stream()
                                                                       .map(User::rTreeEntryFromPlayer)
                                                                       // No .toList() as the list needs to be mutable.
                                                                       .collect(Collectors.toCollection(ArrayList::new));

                // Create the RTree for the world.
                RTree<Player, Point> rTree = RTree.dimensions(3).create(entries);

                processWorldRTree(playerTrackingRange, worldPlayers, rTree);
            }
        }, 100, ESP_INTERVAL_TICKS);
    }

    private static void processWorldRTree(int playerTrackingRange, Collection<Player> worldPlayers, RTree<Player, Point> rTree)
    {
        for (final var observerNode : rTree.entries()) {
            final var observer = observerNode.value();
            final var observerPoint = observerNode.geometry();
            final var observerLoc = observer.getLocation();

            // Special case for creative and spectator mode observers to make sure that they can see all players.
            if (!User.inAdventureOrSurvivalMode(observer)) {
                Log.finest(() -> "ESP | Observer: " + observer.getName() + " | In creative or spectator mode, no hidden players.");
                PlayerVisibility.INSTANCE.reset(observer);
                continue;
            }

            final Set<Player> equipHiddenPlayers = HashSet.newHashSet(worldPlayers.size());
            final Set<Player> fullHiddenPlayers = new HashSet<>(worldPlayers);

            // Blindness and darkness are already handled by canSee.
            for (final var watchedNode : rTree.search(observerPoint, playerTrackingRange)) {
                final Player watched = watchedNode.value();

                // Either of the two players is not in adventure or survival mode (observer is already checked above)
                if (!User.inAdventureOrSurvivalMode(watched)
                    // Less than 1 block distance (removes the player themselves and any very close player)
                    || observerLoc.distanceSquared(watched.getLocation()) < 1
                    || watched.isDead()
                    || CanSee.canSee(observer, watched)) {
                    // No hiding case
                    fullHiddenPlayers.remove(watched);
                } else if (!ONLY_FULL_HIDE && !watched.isSneaking()) {
                    // Equip hiding
                    fullHiddenPlayers.remove(watched);
                    equipHiddenPlayers.add(watched);
                }
                // Full hiding (due to the default adding to fullHiddenPlayers.)
            }

            Log.finest(() -> "ESP | Observer: " + observer.getName() +
                             " | FULL: " + fullHiddenPlayers.stream().map(Player::getName).collect(Collectors.joining(", ")) +
                             " | EQUIP: " + equipHiddenPlayers.stream().map(Player::getName).collect(Collectors.joining(", ")));

            PlayerVisibility.INSTANCE.setHidden(observer, fullHiddenPlayers, equipHiddenPlayers);
        }
    }

    @Override
    protected void disable()
    {
        if (task != null) {
            task.cancel();
            task = null;
        }
        PlayerVisibility.INSTANCE.resetAll();
    }
}

