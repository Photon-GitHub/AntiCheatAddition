package de.photon.anticheataddition.modules.sentinel.mods;

import com.google.common.io.ByteStreams;
import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.modules.ModuleLoader;
import de.photon.anticheataddition.modules.sentinel.SentinelModule;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.util.pluginmessage.MessageChannel;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class SchematicaSentinel extends SentinelModule implements Listener
{
    public static final SchematicaSentinel INSTANCE = new SchematicaSentinel();

    private final byte[] sentMessage;

    private SchematicaSentinel()
    {
        super("Schematica");
        this.sentMessage = encodeCapabilities(
                loadBoolean(".disable.printer", true),
                loadBoolean(".disable.save", true),
                loadBoolean(".disable.load", false));
    }

    // The client expects allowed features, while ACA configures disabled features.
    static byte[] encodeCapabilities(boolean disablePrinter, boolean disableSave, boolean disableLoad)
    {
        final var data = ByteStreams.newDataOutput();
        data.writeByte(0);
        data.writeBoolean(!disablePrinter);
        data.writeBoolean(!disableSave);
        data.writeBoolean(!disableLoad);
        return data.toByteArray();
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event)
    {
        final var user = User.getUser(event.getPlayer());
        if (User.isUserInvalid(user, this)) return;

        MessageChannel.SCHEMATICA_CHANNEL.getChannel().ifPresent(schematicaChannel -> {
            if (user.getPlayer().getListeningPluginChannels().contains(schematicaChannel)) {
                detection(user.getPlayer());
                user.getPlayer().sendPluginMessage(AntiCheatAddition.getInstance(), schematicaChannel, sentMessage);
            }
        });
    }

    @Override
    protected ModuleLoader createModuleLoader()
    {
        return ModuleLoader.builder(this)
                           .addOutgoingMessageChannel(MessageChannel.SCHEMATICA_CHANNEL)
                           .build();
    }
}
