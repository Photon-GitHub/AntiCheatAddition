package de.photon.anticheataddition.util.minecraft.world;

import de.photon.anticheataddition.Dummy;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class OcclusionUtilTest
{
    private World world;
    private Block block;

    @BeforeAll
    static void setupEnvironment()
    {
        Dummy.mockAntiCheatAddition();
    }

    @BeforeEach
    void setupBlocks()
    {
        world = mock(World.class);
        block = mock(Block.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(block);
        when(block.isEmpty()).thenReturn(true);
    }

    @Test
    void mutatingTheInputDoesNotChangePreviouslyCachedCoordinates()
    {
        final var location = new Location(world, 1.2, 64, 0.5);
        assertFalse(OcclusionUtil.isOccludingLocation(location));
        location.setX(2.2);
        assertFalse(OcclusionUtil.isOccludingLocation(location));
        assertFalse(OcclusionUtil.isOccludingLocation(new Location(world, 1.2, 64, 0.5)));

        verify(world, times(1)).getBlockAt(1, 64, 0);
        verify(world, times(1)).getBlockAt(2, 64, 0);
        verify(block, times(2)).isEmpty();
    }

    @Test
    void fractionalPositionsAndRotationsInOneBlockShareAnEntry()
    {
        assertFalse(OcclusionUtil.isOccludingLocation(new Location(world, 0.1, 64.1, 0.1)));
        assertFalse(OcclusionUtil.isOccludingLocation(new Location(world, 0.9, 64.9, 0.9, 90, 45)));

        verify(world, times(1)).getBlockAt(0, 64, 0);
        verify(block, times(1)).isEmpty();
    }

    @Test
    void worldsAndNeighboringBlocksRemainDistinctWithFlooredCoordinates()
    {
        final var otherWorld = mock(World.class);
        when(otherWorld.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(block);

        assertFalse(OcclusionUtil.isOccludingLocation(new Location(world, -0.2, -0.2, -0.2)));
        assertFalse(OcclusionUtil.isOccludingLocation(new Location(world, 0, -0.2, -0.2)));
        assertFalse(OcclusionUtil.isOccludingLocation(new Location(otherWorld, -0.2, -0.2, -0.2)));

        verify(world).getBlockAt(-1, -1, -1);
        verify(world).getBlockAt(0, -1, -1);
        verify(otherWorld).getBlockAt(-1, -1, -1);
        verify(block, times(3)).isEmpty();
    }
}
