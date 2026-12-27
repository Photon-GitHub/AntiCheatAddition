package de.photon.anticheataddition.util.visibility;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bukkit untracks hidden players, including their spawn, movement and metadata.
 * Equipment-only hides and packets sent for another entity or by distance bypass that protection.
 */
final class VisibilityPacketListener extends PacketListenerAbstract
{
    private static final Set<Server> FILTERED = EnumSet.of(Server.ENTITY_EQUIPMENT, Server.COLLECT_ITEM, Server.ENTITY_SOUND_EFFECT, Server.ATTACH_ENTITY, Server.SET_PASSENGERS);

    // Publish both sets together. Packet threads never read Bukkit objects or mutable server state.
    private final ConcurrentHashMap<UUID, HiddenIds> observers = new ConcurrentHashMap<>();

    void update(Player observer, VisibilityState state)
    {
        if (state.isEmpty()) remove(observer);
        else observers.put(observer.getUniqueId(), new HiddenIds(ids(state.fullyHidden()), ids(state.equipmentHidden())));
    }

    void remove(Player observer)
    {
        observers.remove(observer.getUniqueId());
    }

    private static int[] ids(Set<Player> players)
    {
        return players.stream()
                      .mapToInt(Player::getEntityId)
                      .sorted()
                      .toArray();
    }

    @Override
    public void onPacketSend(PacketSendEvent event)
    {
        if (!(event.getPacketType() instanceof Server type) || !FILTERED.contains(type) || event.isCancelled()) return;
        final var observer = event.getUser().getUUID();
        if (observer == null) return;
        final var hidden = observers.get(observer);
        if (hidden == null) return;

        if (type == Server.ENTITY_EQUIPMENT) {
            if (hidden.blocksEquipment(new WrapperPlayServerEntityEquipment(event))) event.setCancelled(true);
            return;
        }
        if (hidden.players.length == 0) return;

        switch (type) {
            case COLLECT_ITEM -> {
                // Pickups are broadcast to observers of the item, not the collector.
                if (hidden.contains(new WrapperPlayServerCollectItem(event).getCollectorEntityId())) event.setCancelled(true);
            }
            case ENTITY_SOUND_EFFECT -> {
                if (hidden.contains(new WrapperPlayServerEntitySoundEffect(event).getEntityId())) event.setCancelled(true);
            }
            case ATTACH_ENTITY -> {
                final var packet = new WrapperPlayServerAttachEntity(event);
                if (hidden.contains(packet.getAttachedId()) || hidden.contains(packet.getHoldingId())) event.setCancelled(true);
            }
            case SET_PASSENGERS -> hidden.filterPassengers(event);
        }
    }

    private record HiddenIds(int[] players, int[] equipment)
    {
        boolean contains(int id)
        {
            return Arrays.binarySearch(players, id) >= 0;
        }

        boolean blocksEquipment(WrapperPlayServerEntityEquipment packet)
        {
            if (contains(packet.getEntityId())) return true;
            if (Arrays.binarySearch(equipment, packet.getEntityId()) < 0) return false;

            // Our own clear may be queued. Only an entirely empty update is safe.
            for (var entry : packet.getEquipment()) {
                if (!entry.getItem().isEmpty()) return true;
            }
            return false;
        }

        void filterPassengers(PacketSendEvent event)
        {
            final var packet = new WrapperPlayServerSetPassengers(event);
            if (contains(packet.getEntityId())) {
                event.setCancelled(true);
                return;
            }

            final var passengers = packet.getPassengers();
            final var visible = Arrays.stream(passengers).filter(id -> !contains(id)).toArray();
            if (visible.length == passengers.length) return;
            packet.setPassengers(visible);
            event.markForReEncode(true);
        }
    }
}
