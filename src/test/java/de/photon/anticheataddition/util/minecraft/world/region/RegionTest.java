package de.photon.anticheataddition.util.minecraft.world.region;

import de.photon.anticheataddition.Dummy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RegionTest
{
    private final World world = mock(World.class);
    private final Region region = new Region(world, -10, -20, 10, 20);

    @Test
    void parseValidatesWorldAndFiniteCoordinates()
    {
        Dummy.mockEnvironment();
        when(Bukkit.getWorld("region_test")).thenReturn(world);
        final var parsed = Region.parseRegion("  region_test   -5.5  -6\t5 6  ");
        assertTrue(parsed.isInsideRegion(new Location(world, -5.25, 0, 0)));
        for (String invalid : new String[]{"missing_world 0 0 1 1", "region_test 1 2 3", "region_test 1 2 3 4 5",
                                           "region_test 0 0 NaN 1", "region_test 0 0 1 Infinity", "region_test a 0 1 1"}) {
            assertThrows(IllegalArgumentException.class, () -> Region.parseRegion(invalid));
        }
    }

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
