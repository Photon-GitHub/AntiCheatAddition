package de.photon.anticheataddition.util.pluginmessage.labymod;

import de.photon.anticheataddition.Dummy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabyModPermissionTest
{
    @BeforeAll
    static void setup()
    {
        Dummy.mockAntiCheatAddition("src/test/resources/labyModPermissionTest.yml");
    }

    @Test
    void configuredDisabledFeaturesAreNotAllowed()
    {
        final var permissions = LabyModPermission.getPermissionsJson();
        assertFalse(permissions.get("CROSSHAIR_SYNC").getAsBoolean());
        assertFalse(permissions.get("GUI_ALL").getAsBoolean());
    }

    @Test
    void configuredAllowedFeaturesAreAllowed()
    {
        final var permissions = LabyModPermission.getPermissionsJson();
        assertTrue(permissions.get("IMPROVED_LAVA").getAsBoolean());
        assertTrue(permissions.get("CHAT").getAsBoolean());
    }

    @Test
    void missingSettingsPreserveClientPermissionDefaults()
    {
        final var permissions = LabyModPermission.getPermissionsJson();
        assertFalse(permissions.get("RANGE").getAsBoolean());
        assertTrue(permissions.get("BLOCKBUILD").getAsBoolean());
    }
}
