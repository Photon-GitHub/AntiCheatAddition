package de.photon.anticheataddition.util.visibility;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.util.adventure.AdventureSerializer;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate.Action;
import de.photon.anticheataddition.util.minecraft.ping.PingProvider;
import org.bukkit.entity.Player;

import java.util.EnumSet;

/**
 * Version-specific Bukkit operations. No observer state is kept here.
 */
sealed interface VisibilityProvider permits LegacyVisibilityProvider, ModernVisibilityProvider
{
    void hidePlayer(Player observer, Player watched);

    void showPlayer(Player observer, Player watched);

    void hideEquipment(Player observer, Player watched);

    void showEquipment(Player observer, Player watched);

    /**
     * Restore the tablist entry removed by hidePlayer, using the login profile without blocking on Mojang.
     */
    static void restoreTablistEntry(Player observer, Player watched)
    {
        final var api = PacketEvents.getAPI();
        final var playerManager = api.getPlayerManager();
        final var user = playerManager.getUser(watched);
        final var profile = new UserProfile(watched.getUniqueId(), watched.getName());
        if (user != null) profile.getTextureProperties().addAll(user.getProfile().getTextureProperties());

        final var mode = GameMode.valueOf(watched.getGameMode().name());
        final int ping = PingProvider.getPing(watched);
        final var listName = watched.getPlayerListName();
        // Leave the default name unset so the client can apply scoreboard team formatting.
        final var displayName = watched.getName().equals(listName) ? null : AdventureSerializer.serializer().fromLegacy(listName);

        final PacketWrapper<?> wrapper;
        if (api.getServerManager().getVersion().isNewerThanOrEquals(ServerVersion.V_1_21_5)) {
            final var playerInfo = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(profile, true, ping, mode, displayName, null);
            playerInfo.setListOrder(watched.getPlayerListOrder());
            final var actions = EnumSet.of(Action.ADD_PLAYER, Action.UPDATE_LISTED, Action.UPDATE_LATENCY, Action.UPDATE_GAME_MODE, Action.UPDATE_DISPLAY_NAME, Action.UPDATE_LIST_ORDER);
            wrapper = new WrapperPlayServerPlayerInfoUpdate(actions, playerInfo);
        } else {
            final var data = new WrapperPlayServerPlayerInfo.PlayerData(displayName, profile, mode, ping);
            wrapper = new WrapperPlayServerPlayerInfo(WrapperPlayServerPlayerInfo.Action.ADD_PLAYER, data);
        }
        playerManager.sendPacket(observer, wrapper);
    }
}
