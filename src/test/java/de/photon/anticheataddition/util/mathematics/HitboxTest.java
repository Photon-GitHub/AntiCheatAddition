package de.photon.anticheataddition.util.mathematics;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class HitboxTest
{
    private static Hitbox.HitboxLocation at(Hitbox hitbox, double x, double y, double z)
    {
        return new Hitbox.HitboxLocation(hitbox, new Location(null, x, y, z));
    }

    private static void assertBlocks(Hitbox.HitboxLocation hitbox, Set<Integer> xs, Set<Integer> ys, Set<Integer> zs)
    {
        final var expected = new HashSet<Vector>();
        for (int x : xs) for (int y : ys) for (int z : zs) expected.add(new Vector(x, y, z));
        final var actual = hitbox.getPartiallyIncludedLocations().stream().map(Location::toVector).collect(Collectors.toSet());
        assertEquals(expected, actual);
    }

    @Test
    void listingAndIteratingCoordinatesDoNotReadBlocks()
    {
        final var world = mock(World.class);
        final var box = new Hitbox.HitboxLocation(Hitbox.PLAYER, new Location(world, 0, 64.5, 0));
        final var locations = box.getPartiallyIncludedLocations();
        final var iterated = new ArrayList<Location>();
        for (var location : box) iterated.add(location);

        assertEquals(12, locations.size());
        assertEquals(locations, iterated);
        verifyNoInteractions(world);
    }

    @Test
    void unsuccessfulSearchReadsEachIncludedBlockOnce()
    {
        final var world = mock(World.class);
        final var block = mock(Block.class);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(block.getType()).thenReturn(Material.AIR);
        final var box = new Hitbox.HitboxLocation(Hitbox.PLAYER, new Location(world, 0, 64.5, 0));

        assertFalse(box.anyMaterialMatches(material -> material == Material.STONE));
        for (var location : box) {
            verify(world).getBlockAt(location);
        }
        verifyNoMoreInteractions(world);
    }

    @Test
    void materialSearchStopsAtFirstMatch()
    {
        final var world = mock(World.class);
        final var block = mock(Block.class);
        when(world.getBlockAt(new Location(world, -1, 64, -1))).thenReturn(block);
        when(block.getType()).thenReturn(Material.STONE);
        final var box = new Hitbox.HitboxLocation(Hitbox.PLAYER, new Location(world, 0, 64, 0));

        assertTrue(box.anyMaterialMatches(material -> material == Material.STONE));
        verify(world).getBlockAt(new Location(world, -1, 64, -1));
        verifyNoMoreInteractions(world);
    }

    @Test
    void positiveCoordinatesStayWithinTheirBlocks()
    {
        assertBlocks(at(Hitbox.PLAYER, 0.5, 64, 0.5), Set.of(0), Set.of(64, 65), Set.of(0));
    }

    @Test
    void zeroCrossingsIncludeBothSides()
    {
        assertBlocks(at(Hitbox.PLAYER, -0.2, 64, -0.2), Set.of(-1, 0), Set.of(64, 65), Set.of(-1, 0));
    }

    @Test
    void negativeCoordinatesUseTheOccupiedBlock()
    {
        assertBlocks(at(Hitbox.PLAYER, -1.5, 64, -1.5), Set.of(-2), Set.of(64, 65), Set.of(-2));
    }

    @Test
    void negativeHeightIncludesTheBlockBelowZero()
    {
        assertBlocks(at(Hitbox.PLAYER, 0.5, -0.2, 0.5), Set.of(0), Set.of(-1, 0, 1), Set.of(0));
    }

    @Test
    void exactHorizontalBoundariesRemainInclusive()
    {
        assertBlocks(at(Hitbox.ESP_PLAYER, 0.5, 64, 0.5), Set.of(0, 1), Set.of(64, 65), Set.of(0, 1));
        assertBlocks(at(Hitbox.ESP_PLAYER, -0.5, -2, -0.5), Set.of(-1, 0), Set.of(-2, -1), Set.of(-1, 0));
    }

    @Test
    void exactUpperHeightRemainsInclusive()
    {
        assertBlocks(at(Hitbox.PLAYER, 0.5, 0.2, 0.5), Set.of(0), Set.of(0, 1, 2), Set.of(0));
    }

    @Test
    void espKeepsCornersAcrossZero()
    {
        assertEquals(8, at(Hitbox.ESP_PLAYER, 0.2, 64, 0.2).getEspLocations().length);
        assertEquals(8, at(Hitbox.ESP_PLAYER, -0.2, 64, -0.2).getEspLocations().length);
    }

    @Test
    void espCullsAxesContainedWithinOneBlock()
    {
        assertEquals(2, at(Hitbox.PLAYER, 0.5, 64, 0.5).getEspLocations().length);
        assertEquals(2, at(Hitbox.PLAYER, -1.5, 64, -1.5).getEspLocations().length);

        final var cullX = at(Hitbox.PLAYER, -1.5, 64, -0.2).getEspLocations();
        assertEquals(4, cullX.length);
        assertTrue(Arrays.stream(cullX).allMatch(location -> location.getX() == -1.5));

        final var cullZ = at(Hitbox.PLAYER, -0.2, 64, -1.5).getEspLocations();
        assertEquals(4, cullZ.length);
        assertTrue(Arrays.stream(cullZ).allMatch(location -> location.getZ() == -1.5));
    }
}
