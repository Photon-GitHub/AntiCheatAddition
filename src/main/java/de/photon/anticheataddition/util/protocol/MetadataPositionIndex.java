package de.photon.anticheataddition.util.protocol;

import com.google.common.base.Preconditions;

public record MetadataPositionIndex(int healthIndex, int arrowsInEntityIndex, int skinPartsIndex)
{
    public MetadataPositionIndex
    {
        Preconditions.checkArgument(healthIndex >= 0 && arrowsInEntityIndex >= 0 && skinPartsIndex >= 0, "Tried to create MetadataPositionIndex with negative index.");
        Preconditions.checkArgument(healthIndex != arrowsInEntityIndex && healthIndex != skinPartsIndex && arrowsInEntityIndex != skinPartsIndex, "Metadata indices must be distinct.");
    }
}
