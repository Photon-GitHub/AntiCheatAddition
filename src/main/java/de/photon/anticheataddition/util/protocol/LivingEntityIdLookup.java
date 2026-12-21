package de.photon.anticheataddition.util.protocol;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnLivingEntity;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.util.log.Log;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.jspecify.annotations.NonNull;

import javax.annotation.Nullable;

public final class LivingEntityIdLookup
{
    // Track at most 1 million entities
    private static final long MAXIMUM_CACHE_CAPACITY = 1 << 20;
    private static final int INITIAL_CACHE_CAPACITY = 1 << 11;
    private static final long INITIAL_CACHING_DELAY = 20L * 5L;

    public static final LivingEntityIdLookup INSTANCE = new LivingEntityIdLookup();

    private final Cache<Integer, EntityType> entityTypeCache = CacheBuilder.newBuilder().initialCapacity(INITIAL_CACHE_CAPACITY).concurrencyLevel(2).maximumSize(MAXIMUM_CACHE_CAPACITY).build();


    private LivingEntityIdLookup()
    {
        PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract()
        {
            @Override
            public void onPacketSend(@NonNull PacketSendEvent event)
            {
                final var type = event.getPacketType();
                // SPAWN_ENTITY includes mobs since 1.19 and players since 1.20.2.
                if (type == PacketType.Play.Server.SPAWN_ENTITY && event.getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_19)) {
                    final var wrapper = new WrapperPlayServerSpawnEntity(event);
                    if (EntityTypes.isTypeInstanceOf(wrapper.getEntityType(), EntityTypes.LIVINGENTITY)) {
                        cacheEntityId(wrapper.getEntityId(), wrapper.getEntityType());
                    }
                } else if (type == PacketType.Play.Server.SPAWN_PLAYER) {
                    cacheEntityId(new WrapperPlayServerSpawnPlayer(event).getEntityId(), EntityTypes.PLAYER);
                } else if (type == PacketType.Play.Server.SPAWN_LIVING_ENTITY) {
                    final WrapperPlayServerSpawnLivingEntity wrapper = new WrapperPlayServerSpawnLivingEntity(event);
                    cacheEntityId(wrapper.getEntityId(), wrapper.getEntityType());
                }
            }
        });

        // Do not immediately loop through all entities to cache them, as Bukkit may not have loaded all entities yet which leads to connection errors when players try to join.
        Bukkit.getScheduler().runTaskLater(AntiCheatAddition.getInstance(), this::cacheAllEntities, INITIAL_CACHING_DELAY);
    }

    private void cacheAllEntities()
    {
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) cacheEntity(entity);
        }
    }

    private void cacheEntity(LivingEntity entity)
    {
        cacheEntityId(entity.getEntityId(), SpigotConversionUtil.fromBukkitEntityType(entity.getType()));
    }

    private void cacheEntityId(int entityId, EntityType entityType)
    {
        if (entityType == null) {
            Log.fine(() -> "Attempted to cache null entityType: Entity ID " + entityId);
            return;
        }

        entityTypeCache.put(entityId, entityType);
    }

    /**
     * Gets the EntityType from a valid entityId of a living entity.
     */
    @Nullable
    public EntityType getEntityType(int entityId)
    {
        return entityTypeCache.getIfPresent(entityId);
    }
}