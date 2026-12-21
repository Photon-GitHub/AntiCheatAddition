package de.photon.anticheataddition.util.minecraft.world.region;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class WorldGuardRegionUtilTest
{
    @Test
    void onlyExplicitPvpDenialsCreateSafeZones()
    {
        final var world = mock(World.class);
        final var adapted = mock(com.sk89q.worldedit.world.World.class);
        final var worldGuard = mock(WorldGuard.class, RETURNS_DEEP_STUBS);
        final var manager = mock(RegionManager.class);
        when(worldGuard.getPlatform().getRegionContainer().get(adapted)).thenReturn(manager);

        final var denied = new ProtectedCuboidRegion("denied", BlockVector3.at(0, 0, 0), BlockVector3.at(5, 5, 5));
        final var allowed = new ProtectedCuboidRegion("allowed", BlockVector3.at(10, 0, 0), BlockVector3.at(15, 5, 5));
        final var unset = new ProtectedCuboidRegion("unset", BlockVector3.at(20, 0, 0), BlockVector3.at(25, 5, 5));
        denied.setFlag(Flags.PVP, StateFlag.State.DENY);
        allowed.setFlag(Flags.PVP, StateFlag.State.ALLOW);
        when(manager.getRegions()).thenReturn(Map.of("denied", denied, "allowed", allowed, "unset", unset));

        try (var guard = mockStatic(WorldGuard.class); var adapter = mockStatic(BukkitAdapter.class)) {
            guard.when(WorldGuard::getInstance).thenReturn(worldGuard);
            adapter.when(() -> BukkitAdapter.adapt(world)).thenReturn(adapted);
            assertEquals(Set.of(new Region(world, 0, 0, 5, 5)), WorldGuardRegionUtil.loadNoPVPRegions(Set.of(world)));
        }
    }
}
