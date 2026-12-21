package de.photon.anticheataddition.util.minecraft.world.region;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import lombok.experimental.UtilityClass;
import org.bukkit.World;

import java.util.HashSet;
import java.util.Set;

/**
 * Utility class for interacting with WorldGuard to fetch specific types of regions from multiple worlds.
 * This class leverages the WorldGuard API to filter and translate regions based on specific flags.
 * Also, this class is used to isolate the WorldGuard API imports from the rest of the codebase to allow not using WorldGuard.
 */
@UtilityClass
public class WorldGuardRegionUtil
{
    /**
     * Loads WorldGuard regions that explicitly deny PvP.
     *
     * @param enabledWorlds the set of worlds to check for PvP-disabled regions.
     * @return a set of {@link Region} objects representing areas where PvP is disabled.
     */
    public static Set<Region> loadNoPVPRegions(Set<World> enabledWorlds)
    {
        final Set<Region> regions = new HashSet<>();
        final var regionContainer = WorldGuard.getInstance().getPlatform().getRegionContainer();

        for (World world : enabledWorlds) {
            final var regionManager = regionContainer.get(BukkitAdapter.adapt(world));
            if (regionManager == null) continue;

            for (var region : regionManager.getRegions().values()) {
                if (region.getFlag(Flags.PVP) == StateFlag.State.DENY) regions.add(toACARegion(world, region));
            }
        }
        return Set.copyOf(regions);
    }

    /**
     * Converts a WorldGuard {@link ProtectedRegion} into a {@link Region} object specific to this application.
     *
     * @param world  the world in which the region exists.
     * @param region the WorldGuard region to convert.
     * @return a {@link Region} object with coordinates adapted to AntiCheatAddition's needs.
     */
    public static Region toACARegion(World world, ProtectedRegion region)
    {
        final var min = region.getMinimumPoint();
        final var max = region.getMaximumPoint();
        return new Region(world, min.x(), min.z(), max.x(), max.z());
    }
}
