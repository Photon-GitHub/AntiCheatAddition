package de.photon.anticheataddition.util.mathematics;

import com.github.retrooper.packetevents.protocol.world.BoundingBox;
import com.google.common.base.Preconditions;
import de.photon.anticheataddition.util.minecraft.world.material.MaterialUtil;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

import static org.bukkit.util.NumberConversions.floor;

@RequiredArgsConstructor
@Getter
public enum Hitbox
{
    /**
     * The normal hitbox of a player
     */
    PLAYER(0.3D, 0.3D, 1.8D),
    /**
     * The hitbox of a sneaking player
     */
    SNEAKING_PLAYER(0.3D, 0.3D, 1.65D),
    /**
     * A hitbox that covers the whole body (which is partially outside the normal hitbox)
     */
    ESP_PLAYER(0.5, 0.5, 1.8D),
    /**
     * A hitbox that covers the whole body (which is partially outside the normal hitbox)while the player is sneaking
     */
    ESP_SNEAKING_PLAYER(0.5, 0.5, 1.65D);

    private final double offsetX;
    private final double offsetZ;
    private final double height;

    public static HitboxLocation espHitboxLocationOf(Player player)
    {
        return new HitboxLocation(player.isSneaking() ? ESP_SNEAKING_PLAYER : ESP_PLAYER, player.getLocation());
    }

    public static HitboxLocation hitboxLocationOf(Player player)
    {
        return new HitboxLocation(player.isSneaking() ? SNEAKING_PLAYER : PLAYER, player.getLocation());
    }

    public record HitboxLocation(@NotNull Hitbox hitbox, @NotNull Location location) implements Iterable<Location>
    {
        public Location[] getEspLocations()
        {
            final boolean cullX = location.getBlockX() == floor(location.getX() + hitbox.offsetX) && location.getBlockX() == floor(location.getX() - hitbox.offsetX);
            final boolean cullZ = location.getBlockZ() == floor(location.getZ() + hitbox.offsetZ) && location.getBlockZ() == floor(location.getZ() - hitbox.offsetZ);
            final World world = location.getWorld();

            final double x = location.getX();

            final double lowerY = location.getY();
            final double upperY = lowerY + hitbox.height;

            final double z = location.getZ();

            if (cullX && cullZ) return new Location[]{
                    new Location(world, x, lowerY, z),
                    new Location(world, x, upperY, z)
            };
            else if (cullX) return new Location[]{
                    new Location(world, x, lowerY, z + hitbox.offsetZ),
                    new Location(world, x, lowerY, z - hitbox.offsetZ),
                    new Location(world, x, upperY, z + hitbox.offsetZ),
                    new Location(world, x, upperY, z - hitbox.offsetZ)
            };
            else if (cullZ) return new Location[]{
                    new Location(world, x + hitbox.offsetX, lowerY, z),
                    new Location(world, x - hitbox.offsetX, lowerY, z),
                    new Location(world, x + hitbox.offsetX, upperY, z),
                    new Location(world, x - hitbox.offsetX, upperY, z)
            };

            return new Location[]{
                    // Lower corners
                    new Location(world, x + hitbox.offsetX, lowerY, z + hitbox.offsetZ),
                    new Location(world, x - hitbox.offsetX, lowerY, z + hitbox.offsetZ),
                    new Location(world, x + hitbox.offsetX, lowerY, z - hitbox.offsetZ),
                    new Location(world, x - hitbox.offsetX, lowerY, z - hitbox.offsetZ),

                    // Upper corners
                    new Location(world, x + hitbox.offsetX, upperY, z + hitbox.offsetZ),
                    new Location(world, x - hitbox.offsetX, upperY, z + hitbox.offsetZ),
                    new Location(world, x + hitbox.offsetX, upperY, z - hitbox.offsetZ),
                    new Location(world, x - hitbox.offsetX, upperY, z - hitbox.offsetZ)
            };
        }

        /**
         * Constructs a {@link BoundingBox} based on this {@link HitboxLocation}.
         */
        public BoundingBox createBoundingBox()
        {
            return new BoundingBox(
                    location.getX() - this.hitbox.offsetX, location.getY(), location.getZ() - this.hitbox.offsetZ,
                    location.getX() + this.hitbox.offsetX, location.getY() + this.hitbox.height, location.getZ() + this.hitbox.offsetZ
            );
        }

        /**
         * Checks whether any {@link Block}s that are partially inside this {@link HitboxLocation} are liquids as defined in {@link MaterialUtil#getLiquids()}
         */
        public boolean isInLiquids()
        {
            return anyMaterialMatches(MaterialUtil.INSTANCE::isLiquid);
        }

        /**
         * Looks up each block at most once and stops at the first matching material.
         */
        public boolean anyMaterialMatches(Predicate<Material> predicate)
        {
            final var world = Preconditions.checkNotNull(location.getWorld(), "Tried to get blocks from null world.");

            for (var position : getPartiallyIncludedLocations()) {
                if (predicate.test(world.getBlockAt(position).getType())) return true;
            }
            return false;
        }

        /**
         * Enumerates block coordinates without loading blocks from the world.
         */
        public List<Location> getPartiallyIncludedLocations()
        {
            final var locations = new ArrayList<Location>(12);
            final var world = location.getWorld();

            final int minX = floor(location.getX() - hitbox.offsetX);
            final int maxX = floor(location.getX() + hitbox.offsetX);
            final int minY = floor(location.getY());
            final int maxY = floor(location.getY() + hitbox.height);
            final int minZ = floor(location.getZ() - hitbox.offsetZ);
            final int maxZ = floor(location.getZ() + hitbox.offsetZ);

            // Iterate over all the blocks inside the hitbox.
            // Note: <= is used as min and max can be the same block, which should be included.
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    for (int z = minZ; z <= maxZ; ++z) {
                        locations.add(new Location(world, x, y, z));
                    }
                }
            }
            return locations;
        }

        @NotNull
        @Override
        public Iterator<Location> iterator()
        {
            return getPartiallyIncludedLocations().iterator();
        }
    }
}
