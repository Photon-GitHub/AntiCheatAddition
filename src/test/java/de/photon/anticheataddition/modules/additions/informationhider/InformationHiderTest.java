package de.photon.anticheataddition.modules.additions.informationhider;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InformationHiderTest
{
    private final ServerManager server = mock(ServerManager.class);
    private final PlayerManager players = mock(PlayerManager.class);
    private PacketEventsAPI<?> previous;

    @BeforeEach
    void setup()
    {
        Dummy.mockAntiCheatAddition();
        previous = PacketEvents.getAPI();
        final var api = mock(PacketEventsAPI.class);
        final var netty = previous.getNettyManager();
        when(api.getNettyManager()).thenReturn(netty);
        when(api.getPlayerManager()).thenReturn(players);
        when(api.getServerManager()).thenReturn(server);
        when(api.getSettings()).thenReturn(new PacketEventsSettings());
        final var log = mock(LogManager.class);
        when(api.getLogManager()).thenReturn(log);
        PacketEvents.setAPI(api);
    }

    @AfterEach
    void restore()
    {
        PacketEvents.setAPI(previous);
    }

    @Test
    void preservesLegacyVariantsWhileHidingCountsAndDurability()
    {
        for (var version : List.of(ServerVersion.V_1_8, ServerVersion.V_1_12_2)) {
            when(server.getVersion()).thenReturn(version);
            checkLegacyItem(35, 32, 14, 14); // Red wool
            checkLegacyItem(322, 3, 1, 1); // Enchanted golden apple
            checkLegacyItem(276, 1, 40, 1561); // Damaged diamond sword
            checkLegacyItem(276, 1, 0, 0);
            if (version == ServerVersion.V_1_8) checkLegacyItem(373, 1, 8194, 8194); // Swiftness potion
        }
    }

    private static void checkLegacyItem(int id, int count, int data, int expectedData)
    {
        // Use the original numeric ID and data so modern item mappings cannot mask a variant change.
        final var packet = new WrapperPlayServerEntityEquipment(17, List.of());
        final var buffer = Unpooled.buffer();
        try {
            buffer.writeByte(17); // Entity ID
            if (packet.getServerVersion() == ServerVersion.V_1_8) buffer.writeShort(0);
            else buffer.writeByte(0); // Main hand changed from short to VarInt in 1.9.
            buffer.writeShort(id).writeByte(count).writeShort(data).writeByte(0);
            packet.setBuffer(buffer);
            packet.read();
            final var item = packet.getEquipment().getFirst().getItem();
            final var user = mock(User.class);
            DurabilityHider.INSTANCE.hideInformation(user, packet, 17, item);
            ItemCountHider.INSTANCE.hideInformation(user, packet, 17, item);

            buffer.clear();
            packet.write();
            assertEquals(17, buffer.readByte());
            assertEquals(0, packet.getServerVersion() == ServerVersion.V_1_8 ? buffer.readShort() : buffer.readByte());
            assertEquals(id, buffer.readUnsignedShort());
            assertEquals(1, buffer.readByte());
            assertEquals(expectedData, buffer.readUnsignedShort());
            assertEquals(0, buffer.readByte()); // No NBT
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test
    void hidesEnchantmentsAcrossProtocolVersions()
    {
        // Model the equipment packet before ViaVersion translates it for the client.
        checkEnchantments(ServerVersion.V_1_8, ServerVersion.V_1_8);
        checkEnchantments(ServerVersion.V_1_8, ServerVersion.V_26_4);
        checkEnchantments(ServerVersion.V_1_12_2, ServerVersion.V_26_4);
        checkEnchantments(ServerVersion.V_1_21_5, ServerVersion.V_1_12_2);
        checkEnchantments(ServerVersion.V_26_4, ServerVersion.V_26_4);
    }

    private void checkEnchantments(ServerVersion wire, ServerVersion client)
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
