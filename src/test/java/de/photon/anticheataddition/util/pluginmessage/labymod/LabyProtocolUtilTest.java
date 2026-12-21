package de.photon.anticheataddition.util.pluginmessage.labymod;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPluginMessage;
import de.photon.anticheataddition.Dummy;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LabyProtocolUtilTest
{
    @Test
    void sendsIndependentCopiesOfConfiguredPayloads()
    {
        Dummy.mockAntiCheatAddition("src/test/resources/labyModPermissionTest.yml");
        final var api = PacketEvents.getAPI();
        final var previousServer = api.getServerManager();
        final var previousPlayers = api.getPlayerManager();
        final var server = mock(ServerManager.class);
        final var players = mock(PlayerManager.class);
        when(server.getVersion()).thenReturn(ServerVersion.V_1_21_11);
        when(api.getServerManager()).thenReturn(server);
        when(api.getPlayerManager()).thenReturn(players);
        try {
            final var player = Dummy.mockPlayer();
            for (int i = 0; i < 2; i++) {
                LabyProtocolUtil.sendPermissionMessage(player);
                LabyProtocolUtil.disableVoiceChat(player);
            }
            final var packets = ArgumentCaptor.forClass(WrapperPlayServerPluginMessage.class);
            verify(players, times(4)).sendPacket(eq(player), packets.capture());
            final var sent = packets.getAllValues();
            assertEquals("labymod3:main", sent.getFirst().getChannelName());
            assertArrayEquals(LabyProtocolUtil.getBytesToSend("PERMISSIONS", LabyModPermission.getPermissionsJson().toString()), sent.get(0).getData());
            assertArrayEquals(LabyProtocolUtil.getBytesToSend("voicechat", "{\"allowed\":false}"), sent.get(1).getData());
            for (int i = 0; i < 2; i++) {
                assertNotSame(sent.get(i).getData(), sent.get(i + 2).getData());
                assertArrayEquals(sent.get(i).getData(), sent.get(i + 2).getData());
            }
        } finally {
            when(api.getServerManager()).thenReturn(previousServer);
            when(api.getPlayerManager()).thenReturn(previousPlayers);
        }
    }
}
