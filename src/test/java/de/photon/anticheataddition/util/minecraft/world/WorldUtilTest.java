package de.photon.anticheataddition.util.minecraft.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class WorldUtilTest
{
    private final World world = mock(World.class);

    private Location at(double x, double z)
    {
        return new Location(world, x, 64, z);
    }

    @Test
    void emptyFacesStillRequireIgnoredMaterials()
    {
        final var block = mock(Block.class);
        assertThrows(NullPointerException.class, () -> WorldUtil.INSTANCE.countBlocksAround(block, Set.of(), null));
        assertThrows(NullPointerException.class, () -> WorldUtil.INSTANCE.getBlocksAround(block, Set.of(), null));
    }

    @Test
    void entityWorldComparisonDoesNotFetchLocations()
    {
        final var first = mock(Entity.class);
        final var second = mock(Entity.class);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(first.getWorld()).thenReturn(world);
        when(second.getWorld()).thenReturn(world);
        assertTrue(WorldUtil.INSTANCE.inSameWorld(first, second));
        verify(first, never()).getLocation();
        verify(second, never()).getLocation();
    }

    @Test
    void sameChunkAndVerticalRaysOnlyCheckTheStartingChunk()
    {
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.isChunkLoaded(-1, 0)).thenReturn(true);
        assertTrue(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(at(-0.2, 0), at(-0.1, 0)));
        assertTrue(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(at(-16, 0), new Location(world, -16, -64, 0)));
        verify(world, times(2)).isChunkLoaded(anyInt(), anyInt());
    }

    @Test
    void diagonalCrossesThinSliceOfIntermediateChunkInBothDirections()
    {
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.isChunkLoaded(0, -1)).thenReturn(false);
        final var a = at(-1, -1.00001);
        final var b = at(1, 1);
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(a, b));
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(b, a));
    }

    @Test
    void exactInteriorCornersCheckBothNeighbors()
    {
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        assertTrue(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(at(-1, 1), at(1, -1)));
        verify(world).isChunkLoaded(-1, 0);
        verify(world).isChunkLoaded(0, 0);
        verify(world).isChunkLoaded(-1, -1);
        verify(world).isChunkLoaded(0, -1);
        verify(world, times(4)).isChunkLoaded(anyInt(), anyInt());
    }

    @Test
    void endpointCornersRequireBothNeighborsInEitherDirection()
    {
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        final var inside = at(15, 15);
        final var corner = at(16, 16);
        assertTrue(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(inside, corner));
        assertTrue(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(corner, inside));

        when(world.isChunkLoaded(1, 0)).thenReturn(false);
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(inside, corner));
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(corner, inside));

        when(world.isChunkLoaded(1, 0)).thenReturn(true);
        when(world.isChunkLoaded(0, 1)).thenReturn(false);
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(inside, corner));
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(corner, inside));
    }

    @Test
    void invalidCoordinatesDoNotStartTraversal()
    {
        when(world.getUID()).thenReturn(UUID.randomUUID());
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(at(Double.NaN, 0), at(32, 32)));
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(at(0, 0), at(0, Double.POSITIVE_INFINITY)));
        verify(world, never()).isChunkLoaded(anyInt(), anyInt());
    }

    @Test
    void unloadedEndpointStopsTravelAtTheBoundary()
    {
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.isChunkLoaded(1, 0)).thenReturn(false);
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(at(-16, 0), at(16, 0)));
        verify(world, times(3)).isChunkLoaded(anyInt(), anyInt());
        clearInvocations(world);
        assertFalse(WorldUtil.INSTANCE.areChunksLoadedBetweenLocations(at(16, 0), at(-16, 0)));
        verify(world, times(1)).isChunkLoaded(anyInt(), anyInt());
    }
}
