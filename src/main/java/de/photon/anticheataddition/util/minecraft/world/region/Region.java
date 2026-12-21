package de.photon.anticheataddition.util.minecraft.world.region;

import com.github.retrooper.packetevents.protocol.world.BoundingBox;
import com.google.common.base.Preconditions;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

public record Region(@NotNull World world, @NotNull BoundingBox regionBox)
{
    public Region
    {
        Preconditions.checkNotNull(world, "Tried to define region with unknown world");
    }

    public Region(final World world, final double x1, final double z1, final double x2, final double z2)
    {
        this(world, new BoundingBox(x1, Double.NEGATIVE_INFINITY, z1,
                                    x2, Double.POSITIVE_INFINITY, z2));
    }

    /**
     * Parses a {@link Region} from a {@link String} of the following format:
     * [affected_world] [x1] [z1] [x2] [z2]
     */
    public static Region parseRegion(@NotNull final String stringToParse)
    {
        final String[] parts = stringToParse.strip().split("\\s+");
        Preconditions.checkArgument(parts.length == 5, "Expected a world and four coordinates.");
        final World world = Bukkit.getWorld(parts[0]);
        Preconditions.checkArgument(world != null, "Unknown world %s.", parts[0]);

        return new Region(world, coordinate(parts[1]), coordinate(parts[2]), coordinate(parts[3]), coordinate(parts[4]));
    }

    private static double coordinate(String value)
    {
        final double coordinate = Double.parseDouble(value);
        Preconditions.checkArgument(Double.isFinite(coordinate), "Invalid coordinate %s.", value);
        return coordinate;
    }

    /**
     * Determines whether a {@link Location} is inside this {@link Region}
     *
     * @param location the {@link Location} that should be checked if it lies inside this {@link Region}
     * @return if the given {@link Location} is inside this {@link Region}.
     */
    public boolean isInsideRegion(@NotNull final Location location)
    {
        return this.world.equals(location.getWorld()) && regionBox.contains(location.getX(), location.getY(), location.getZ());
    }
}
