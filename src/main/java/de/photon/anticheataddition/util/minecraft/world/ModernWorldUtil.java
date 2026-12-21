package de.photon.anticheataddition.util.minecraft.world;

import com.google.common.base.Preconditions;
import de.photon.anticheataddition.ServerVersion;
import de.photon.anticheataddition.util.minecraft.world.material.MaterialUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;
import java.util.Set;

final class ModernWorldUtil implements WorldUtil
{
    @Override
    public boolean isNext(Block a, Block b, Set<BlockFace> faces)
    {
        Preconditions.checkNotNull(a, "Tried to check whether null block is next to another block.");
        Preconditions.checkNotNull(b, "Tried to check whether null block is next to another block.");
        Preconditions.checkNotNull(faces, "Tried to check whether block is next to another block at null faces.");
        return a.getWorld().getUID().equals(b.getWorld().getUID()) && faces.contains(a.getFace(b));
    }

    @Override
    public long countBlocksAround(Block block, Set<BlockFace> faces, Set<Material> ignored)
    {
        Preconditions.checkNotNull(block, "Tried to count surrounding blocks of null block.");
        Preconditions.checkNotNull(faces, "Tried to count surrounding blocks of block at null faces.");
        Preconditions.checkNotNull(ignored, "Tried to count surrounding blocks with null ignored materials (use empty set).");

        return faces.stream()
                    .map(block::getRelative)
                    // Actual block there, not air.
                    .filter(b -> !b.isEmpty())
                    // Ignored materials.
                    .filter(b -> !ignored.contains(b.getType()))
                    .count();
    }

    @Override
    public List<Block> getBlocksAround(Block block, Set<BlockFace> faces, Set<Material> ignored)
    {
        Preconditions.checkNotNull(block, "Tried to get surrounding blocks of null block.");
        Preconditions.checkNotNull(faces, "Tried to get surrounding blocks of block at null faces.");
        Preconditions.checkNotNull(ignored, "Tried to get surrounding blocks with null ignored materials (use empty set).");

        return faces.stream()
                    .map(block::getRelative)
                    // Actual block there, not air.
                    .filter(b -> !b.isEmpty())
                    // Ignored materials.
                    .filter(b -> !ignored.contains(b.getType()))
                    .toList();
    }

    @Override
    public boolean inSameWorld(Location locationOne, Location locationTwo)
    {
        Preconditions.checkNotNull(locationOne, "Tried to check world state of null location 1.");
        Preconditions.checkNotNull(locationTwo, "Tried to check world state of null location 2.");
        return Preconditions.checkNotNull(locationOne.getWorld(), "NULL world in same world comparison (one)").getUID()
                            .equals(Preconditions.checkNotNull(locationTwo.getWorld(), "NULL world in same world comparison (two)").getUID());
    }

    @Override
    public boolean isChunkLoaded(Location location)
    {
        Preconditions.checkNotNull(location, "Tried to check chunks in null location.");
        Preconditions.checkNotNull(location.getWorld(), "Tried to check chunks null world of a location.");
        return isChunkLoaded(location.getWorld(), location.getBlockX(), location.getBlockZ());
    }

    @Override
    public boolean isChunkLoaded(World world, int blockX, int blockZ)
    {
        Preconditions.checkNotNull(world, "Tried to check chunks in null world.");
        return world.isChunkLoaded(blockX >> 4, blockZ >> 4);
    }

    @Override
    public boolean areChunksLoadedBetweenLocations(Location one, Location two)
    {
        Preconditions.checkArgument(inSameWorld(one, two), "Tried to check chunks between worlds.");
        final var world = Preconditions.checkNotNull(one.getWorld(), "Tried to check chunks in null world.");
        final double dx = two.getX() - one.getX();
        final double dz = two.getZ() - one.getZ();
        if (!Double.isFinite(dx) || !Double.isFinite(dz)) return false;

        // Traverse the X/Z projection of the ray. Chunk columns span the entire world height.
        // Floor to block coordinates before shifting so e.g. X = -0.1 belongs to chunk -1.
        final int endX = two.getBlockX() >> 4;
        final int endZ = two.getBlockZ() >> 4;
        int x = one.getBlockX() >> 4;
        int z = one.getBlockZ() >> 4;

        // Always check the starting chunk, to cover cases with both endpoints in the same chunk.
        if (!world.isChunkLoaded(x, z)) return false;
        if (x == endX && z == endZ) return true;

        final int stepX = Integer.compare(endX, x);
        final int stepZ = Integer.compare(endZ, z);

        // Parameterize the ray as start + t * (dx, dz), where t runs from 0 to 1.
        // tx and tz are the fractions at which the ray next crosses an X or Z boundary.
        // The smaller fraction identifies the next chunk.
        // We recompute from the original start each time so rounding errors do not accumulate on long rays.
        //
        // Each iteration reduces |endX - x| + |endZ - z| by one or two.
        while (x != endX || z != endZ) {
            // Once an axis reaches its destination chunk, infinity keeps it out of the comparison.
            // This also avoids dividing by zero for axis-aligned rays.
            final double tx = x == endX ? Double.POSITIVE_INFINITY : crossingTime(one.getX(), dx, x, stepX);
            final double tz = z == endZ ? Double.POSITIVE_INFINITY : crossingTime(one.getZ(), dz, z, stepZ);
            if (tx < tz) {
                x += stepX;
            } else if (tz < tx) {
                z += stepZ;
            } else {
                // At a corner, rounding can make the ray go through either side neighbor.
                // Therefore, we check both before moving on.
                if (!world.isChunkLoaded(x + stepX, z) || !world.isChunkLoaded(x, z + stepZ)) return false;
                x += stepX;
                z += stepZ;
            }

            if (!world.isChunkLoaded(x, z)) return false;
        }
        return true;
    }

    private static double crossingTime(double start, double delta, int chunk, int step)
    {
        // Chunk c covers [16*c, 16*(c+1)). Moving forward exits at the upper edge,
        // moving backward at the lower edge. Starting on that lower edge and moving
        // backward gives t = 0, so we enter the previous chunk immediately.
        final double boundary = (step > 0 ? chunk + 1 : chunk) * 16D;
        return (boundary - start) / delta;
    }

    @Override
    public boolean areLocationsInRange(Location firstLocation, Location secondLocation, double distance)
    {
        return inSameWorld(firstLocation, secondLocation) &&
               firstLocation.distanceSquared(secondLocation) <= (distance * distance);
    }

    @Override
    public boolean isInventoryOpenable(Block block)
    {
        // The block is actually holding an inventory (and therefore is not e.g. dirt)
        if (!(block.getState() instanceof InventoryHolder)) return false;

        // Some inventory holders have no inventory screen.
        if (MaterialUtil.INSTANCE.getNonOpenableInventories().contains(block.getType())) return false;

        // Additional checks for cats and occluding blocks necessary?
        if (MaterialUtil.INSTANCE.getFreeSpaceContainers().contains(block.getType())) {
            final Block aboveBlock = block.getRelative(BlockFace.UP);

            if (ServerVersion.MC112.activeIsEarlierOrEqual()) {
                // 1.8.8 and 1.12 doesn't provide isPassable.
                // Make sure that the block above is not obstructed by blocks
                // Cannot check for cats on 1.8 and 1.12 as the server version doesn't provide the newer methods.
                return !aboveBlock.getType().isOccluding();
            } else {
                // Any occluding block above will prevent the inventory from being opened.
                return !aboveBlock.getType().isOccluding() &&
                       // No cats or ocelots sitting on the chest.
                       // Check the center of the block above with a radius of 0.5 blocks.
                       aboveBlock.getWorld().getNearbyEntities(aboveBlock.getLocation().add(0.5, 0.5, 0.5), 0.5, 0.5, 0.5, entity -> switch (entity.getType()) {
                           case CAT, OCELOT -> true;
                           default -> false;
                       }).isEmpty();
            }
        }
        return true;
    }

    @Override
    public List<LivingEntity> getLivingEntitiesAroundEntity(Entity entity, double x, double y, double z)
    {
        // Streaming here as the returned list of getNearbyEntities is unmodifiable, therefore streaming reduces code
        // complexity.
        return entity.getNearbyEntities(x, y, z).stream()
                     .filter(LivingEntity.class::isInstance)
                     .map(LivingEntity.class::cast)
                     .toList();
    }
}
