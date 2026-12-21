package de.photon.anticheataddition.util.pluginmessage.labymod;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPluginMessage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.photon.anticheataddition.util.pluginmessage.ACAByteBufUtil;
import de.photon.anticheataddition.util.pluginmessage.MessageChannel;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import org.bukkit.entity.Player;

@UtilityClass
public class LabyProtocolUtil
{
    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    private static final byte[] permissions = getBytesToSend("PERMISSIONS", LabyModPermission.getPermissionsJson().toString());
    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    private static final byte[] voiceChatDisabled = getBytesToSend("voicechat", "{\"allowed\":false}");

    /**
     * Send a tablist server banner to LabyMod.
     *
     * @param player   Minecraft Client
     * @param imageUrl the url of the image that shall be displayed on the client's tablist
     */
    public static void sendServerBanner(Player player, String imageUrl)
    {
        final var object = new JsonObject();
        object.addProperty("url", imageUrl); // Url of the image
        sendLabyModMessage(player, "server_banner", object);
    }

    /**
     * Sends the permission message to the player.
     *
     * @see <a href="https://docs.labymod.net/pages/server/moderation/permissions/">https://docs.labymod.net/pages/server/moderation/permissions/</a>
     */
    public static void sendPermissionMessage(Player player)
    {
        // PacketEvents exposes the payload to other listeners. Keep the cached bytes private.
        sendPayload(player, getPermissions().clone());
    }

    /**
     * Just send this packet if the player joins the server to disallow the voice chat for the entire server.
     */
    public static void disableVoiceChat(Player player)
    {
        sendPayload(player, getVoiceChatDisabled().clone());
    }

    /**
     * Send a message to LabyMod
     *
     * @param player         Minecraft Client
     * @param key            LabyMod message key
     * @param messageContent json object content
     */
    public static void sendLabyModMessage(Player player, String key, JsonElement messageContent)
    {
        sendPayload(player, getBytesToSend(key, messageContent.toString()));
    }

    private static void sendPayload(Player player, byte[] payload)
    {
        final var channel = MessageChannel.LABYMOD_CHANNEL.getChannel().orElseThrow(() -> new IllegalStateException("LabyMod channel not found"));
        final var messageWrapper = new WrapperPlayServerPluginMessage(channel, payload);
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, messageWrapper);
    }

    /**
     * Gets the bytes that are required to send the given message
     *
     * @param messageKey      the message's key
     * @param messageContents the message's contents
     * @return the byte array that should be the payload
     */
    public static byte[] getBytesToSend(String messageKey, String messageContents)
    {
        return ACAByteBufUtil.encodeStrings(messageKey, messageContents);
    }
}
