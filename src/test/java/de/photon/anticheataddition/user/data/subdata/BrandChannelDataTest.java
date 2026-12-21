package de.photon.anticheataddition.user.data.subdata;

import de.photon.anticheataddition.Dummy;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.util.pluginmessage.ACAByteBufUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BrandChannelDataTest
{
    @BeforeAll
    static void setup()
    {
        Dummy.mockAntiCheatAddition();
    }

    private static void assertBrand(String channel, byte[] payload, String expected)
    {
        final var data = new BrandChannelData();
        final var player = Dummy.mockPlayer();
        final var user = mock(User.class);
        when(user.getBrandChannelData()).thenReturn(data);
        try (var users = mockStatic(User.class)) {
            users.when(() -> User.getUser(player)).thenReturn(user);
            new BrandChannelData.BrandChannelMessageListener().onPluginMessageReceived(channel, player, payload);
        }
        assertEquals(expected, data.listBrandChannelMessages());
        assertTrue(data.hasBrandChannelMessage(expected));
    }

    @Test
    void removesOnlyTheLengthPrefix()
    {
        for (String brand : new String[] { "", "vanilla", "1234567890", "x".repeat(33), "ä🍵", "ä".repeat(64), "a".repeat(16384) }) {
            assertBrand("minecraft:brand", ACAByteBufUtil.encodeStrings(brand), brand);
        }
        assertBrand("MC|Brand", ACAByteBufUtil.encodeStrings("Forge"), "Forge");
    }

    @Test
    void preservesRawBrandsEvenWhenTheFirstByteLooksLikeAShorterLength()
    {
        for (String brand : new String[] { "", "vanilla", "ä🍵", "!" + "x".repeat(34) }) {
            assertBrand("MC|Brand", brand.getBytes(StandardCharsets.UTF_8), brand);
        }
    }

    @Test
    void incompletePrefixesFallBackToRawUtf8()
    {
        final byte[] truncated = { (byte) 0x80 };
        assertBrand("minecraft:brand", truncated, new String(truncated, StandardCharsets.UTF_8));
    }
}
