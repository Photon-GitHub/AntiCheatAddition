package de.photon.anticheataddition.util.minecraft.world;

import de.photon.anticheataddition.Dummy;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        block = mock(Block.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(block);
        when(block.isEmpty()).thenReturn(true);
    }

    @Test
    void zeroLengthRayDoesNotReadBlocks()
    {
        final var position = new Location(world, 15.5, 64, 5);
        assertFalse(OcclusionUtil.isRayOccluded(position, position));
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
    }

    @Test
    void shortRaySamplesMidpointAndPreservesDisplacement()
    {
        final var start = new Location(world, 15.5, 64, 5);
        final var end = new Location(world, 15.6, 64, 5);
        final var between = end.toVector().subtract(start.toVector());
        final var original = between.clone();
        assertFalse(OcclusionUtil.isRayOccluded(start, between, end));
        assertEquals(original, between);
        verify(world).getBlockAt(15, 64, 5);
        verify(world, times(1)).getBlockAt(anyInt(), anyInt(), anyInt());
        verify(world, never()).isChunkLoaded(1, 0);
    }

    @Test
    void unloadedIntermediateChunkPreventsAllBlockReads()
    {
        when(world.isChunkLoaded(1, 0)).thenReturn(false);
        assertFalse(OcclusionUtil.isRayOccluded(new Location(world, 1, 64, 2), new Location(world, 34, 64, 2)));
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
    }

    @Test
    void chunkUnloadedAfterTraversalIsNotRead()
    {
        when(world.isChunkLoaded(0, 0)).thenReturn(true, false);
        assertFalse(OcclusionUtil.isRayOccluded(new Location(world, 1, 64, 2), new Location(world, 3, 64, 2)));
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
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
        when(otherWorld.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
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
