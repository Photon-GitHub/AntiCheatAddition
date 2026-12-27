package de.photon.anticheataddition.modules.additions.informationhider;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.enchantment.Enchantment;
import com.github.retrooper.packetevents.protocol.item.enchantment.type.EnchantmentTypes;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.settings.PacketEventsSettings;
import com.github.retrooper.packetevents.util.LogManager;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.user.User;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnchantmentHiderTest
{
    @Test
    void hidesEnchantmentsAcrossProtocolVersions()
    {
        Dummy.mockAntiCheatAddition();
        final var previous = PacketEvents.getAPI();
        final var api = mock(com.github.retrooper.packetevents.PacketEventsAPI.class);
        final var server = mock(ServerManager.class);
        final var players = mock(PlayerManager.class);
        final var netty = previous.getNettyManager();
        when(api.getNettyManager()).thenReturn(netty);
        when(api.getPlayerManager()).thenReturn(players);
        when(api.getServerManager()).thenReturn(server);
        when(api.getSettings()).thenReturn(new PacketEventsSettings());
        final var log = mock(LogManager.class);
        when(api.getLogManager()).thenReturn(log);
        PacketEvents.setAPI(api);
        try {
            // Model the equipment packet before ViaVersion translates it for the client.
            check(server, players, ServerVersion.V_1_12_2, ServerVersion.V_26_4);
            check(server, players, ServerVersion.V_1_21_5, ServerVersion.V_1_12_2);
            check(server, players, ServerVersion.V_26_4, ServerVersion.V_26_4);
        } finally {
            PacketEvents.setAPI(previous);
        }
    }

    private static void check(ServerManager server, PlayerManager players, ServerVersion wire, ServerVersion client)
    {
        when(server.getVersion()).thenReturn(wire);
        final var user = mock(User.class);
        final var player = mock(org.bukkit.entity.Player.class);
        when(user.getPlayer()).thenReturn(player);
        when(players.getClientVersion(player)).thenReturn(client.toClientVersion());
        final var sword = ItemStack.builder().type(ItemTypes.DIAMOND_SWORD).amount(1).build();
        sword.setEnchantments(List.of(Enchantment.builder().type(EnchantmentTypes.SHARPNESS).level(4).build()));
        final var packet = new WrapperPlayServerEntityEquipment(17, List.of(new Equipment(EquipmentSlot.MAIN_HAND, sword)));
        packet.setClientVersion(client.toClientVersion());
        final var item = roundTrip(packet);
        assertEquals(wire.toClientVersion(), item.getVersion());
        assertEquals(EnchantmentTypes.SHARPNESS, item.getEnchantments().getFirst().getType());

        EnchantmentHider.INSTANCE.hideInformation(user, packet, 17, item);
        final var result = roundTrip(packet);
        assertEquals(ItemTypes.DIAMOND_SWORD, result.getType());
        final var enchantments = result.getEnchantments();
        assertEquals(1, enchantments.size());
        assertEquals(EnchantmentTypes.INFINITY_ARROWS, enchantments.getFirst().getType());
        assertEquals(1, enchantments.getFirst().getLevel());
    }

    private static ItemStack roundTrip(WrapperPlayServerEntityEquipment packet)
    {
        final var buffer = Unpooled.buffer();
        try {
            packet.setBuffer(buffer);
            packet.write();
            packet.read();
            assertFalse(buffer.isReadable());
            return packet.getEquipment().getFirst().getItem();
        } finally {
            buffer.release();
        }
    }
}
