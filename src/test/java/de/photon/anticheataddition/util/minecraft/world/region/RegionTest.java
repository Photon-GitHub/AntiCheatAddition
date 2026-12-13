package de.photon.anticheataddition.util.minecraft.world.region;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class RegionTest
{
    private final World world = mock(World.class);
    private final Region region = new Region(world, -10, -20, 10, 20);

    @Test
    void horizontalRegionIncludesPositionsAboveAtAndBelowZero()
    {
        for (double y : new double[]{-64, -0.5, 0, 0.5, 320}) {
            assertTrue(region.isInsideRegion(new Location(world, 0, y, 0)), "Excluded height " + y);
        }
    }

    @Test
    void horizontalEdgesAndOutsidePositionsRemainExcluded()
    {
        for (double y : new double[]{-64, 64}) {
            for (double x : new double[]{-11, -10, 10, 11}) {
                assertFalse(region.isInsideRegion(new Location(world, x, y, 0)));
            }
            for (double z : new double[]{-21, -20, 20, 21}) {
                assertFalse(region.isInsideRegion(new Location(world, 0, y, z)));
            }
        }
    }

    @Test
    void positionsInAnotherWorldRemainExcluded()
    {
        final var otherWorld = mock(World.class);
        assertFalse(region.isInsideRegion(new Location(otherWorld, 0, 64, 0)));
        assertFalse(region.isInsideRegion(new Location(otherWorld, 0, -64, 0)));
    }
}
