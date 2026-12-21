package de.photon.anticheataddition.util.protocol;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.google.common.base.Preconditions;
import lombok.experimental.UtilityClass;

@UtilityClass
public class PacketEventUtils
{

    /**
     * Extracts the rotation (yaw and pitch) from a packet receive event.
     *
     * @param event the packet receive event
     * @return a Rotation object containing the yaw and pitch
     * @throws IllegalStateException if the packet type is not PLAYER_POSITION_AND_ROTATION or PLAYER_ROTATION
     */
    public static Rotation getRotationFromEvent(PacketReceiveEvent event)
    {
        final var type = event.getPacketType();
        Preconditions.checkState(type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION || type == PacketType.Play.Client.PLAYER_ROTATION);

        // Both PLAYER_POSITION_AND_ROTATION and PLAYER_ROTATION inherit the rotation from FLYING.
        final var location = new WrapperPlayClientPlayerFlying(event).getLocation();
        return new Rotation(location.getYaw(), location.getPitch());
    }

    /**
     * Record class representing the rotation of a player.
     */
    public record Rotation(float yaw, float pitch) {}
}
