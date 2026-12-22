package de.photon.anticheataddition;

import de.photon.anticheataddition.exception.UnknownMinecraftException;
import de.photon.anticheataddition.util.datastructure.SetUtil;
import de.photon.anticheataddition.util.protocol.MetadataPositionIndex;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

@Getter
public enum ServerVersion
{

    // As we compare the versions these MUST be sorted.
    MC18("1.8.8", true, new MetadataPositionIndex(6, 9, 10)),
    MC19("1.9", false, null),
    MC110("1.10", false, null),
    MC111("1.11.2", false, null),
    MC112("1.12.2", true, new MetadataPositionIndex(7, 10, 13)),
    MC113("1.13", false, null),
    MC114("1.14", false, null),
    MC115("1.15.2", false, null),
    MC116("1.16.5", false, null),
    MC117("1.17.1", false, null),
    MC118("1.18.2", false, null),
    MC119("1.19.4", false, null),
    MC120("1.20", false, new MetadataPositionIndex(9, 12, 17)),
    MC121_5("1.21.5", true, new MetadataPositionIndex(9, 12, 17)),
    MC121_8("1.21.8", true, new MetadataPositionIndex(9, 12, 17)),
    MC121_10("1.21.10", true, new MetadataPositionIndex(9, 12, 16)),
    MC121_11("1.21.11", true, new MetadataPositionIndex(9, 12, 16)),
    MC26_1("26.1", true, new MetadataPositionIndex(9, 12, 16)),
    MC26_2("26.2", true, new MetadataPositionIndex(9, 12, 16)),
    MC26_3("26.3", true, new MetadataPositionIndex(9, 12, 16)),
    MC26_4("26.4", true, new MetadataPositionIndex(9, 12, 16));

    public static final Set<ServerVersion> ALL_SUPPORTED_VERSIONS = MC18.getSupVersionsFrom();
    public static final Set<ServerVersion> LEGACY_PLUGIN_MESSAGE_VERSIONS = MC112.getSupVersionsTo();
    public static final ServerVersion NEW_EVENT_VERSION = MC114;
    public static final Set<ServerVersion> NON_188_VERSIONS = MC19.getSupVersionsFrom();

    /**
     * The server version of the currently running {@link Bukkit} instance.
     */
    @NotNull
    public static final ServerVersion ACTIVE = EnumSet.allOf(ServerVersion.class)
                                                      .stream()
                                                      .filter(serverVersion -> Bukkit.getBukkitVersion().startsWith(serverVersion.getVersionOutputString()))
                                                      .findFirst()
                                                      .orElseThrow(UnknownMinecraftException::new);

    /**
     * This is the string that is searched for on startup.
     * If a minor version like 1.18.2 is specified, servers with 1.18 and 1.18.1 will be considered as unsupported.
     */
    private final String versionOutputString;

    /**
     * Whether AntiCheatAddition still supports that version.
     * If this is false any server of that version will get an error on startup.
     */
    private final boolean supported;

    /**
     * The relevant entity metadata indices for the Minecraft protocol versions.
     */
    private final MetadataPositionIndex metadataPositionIndex;

    ServerVersion(String versionOutputString, boolean supported, MetadataPositionIndex metadataPositionIndex)
    {
        if (supported && metadataPositionIndex == null)
            throw new IllegalArgumentException("MetadataPositionIndex must not be null if the version is supported.");

        this.versionOutputString = versionOutputString;
        this.supported = supported;
        this.metadataPositionIndex = metadataPositionIndex;
    }

    /**
     * Checks if the active server version is equal to or earlier than this version.
     */
    public boolean activeIsEarlierOrEqual()
    {
        return this.compareTo(ACTIVE) >= 0;
    }

    /**
     * Checks if the active server version is equal to or later than this version.
     */
    public boolean activeIsLaterOrEqual()
    {
        return this.compareTo(ACTIVE) <= 0;
    }

    // Lazy getters (using Lombok) to avoid loading errors and unnecessary computation.
    /**
     * All supported versions that came before (or equal to) this Minecraft server version.
     */
    @Getter(lazy = true) private final Set<ServerVersion> supVersionsTo = getSupportedVersions(version -> this.compareTo(version) >= 0);

    /**
     * All supported versions that came after (or equal to) this Minecraft server version.
     */
    @Getter(lazy = true) private final Set<ServerVersion> supVersionsFrom = getSupportedVersions(version -> this.compareTo(version) <= 0);

    /**
     * Shorthand for activeServerVersion == MC18.
     * Checks if the current ServerVersion is Minecraft 1.8.8.
     */
    public static boolean is18()
    {
        return ACTIVE == MC18;
    }

    /**
     * Checks whether the current server version is included in a set of supported server versions.
     *
     * @param supportedServerVersions the {@link Set} of supported server versions of the module
     * @return true if the active server version is included in the provided set, false otherwise.
     */
    public static boolean containsActive(Set<ServerVersion> supportedServerVersions)
    {
        return supportedServerVersions.contains(ACTIVE);
    }

    private static Set<ServerVersion> getSupportedVersions(Predicate<ServerVersion> filter)
    {
        return EnumSet.allOf(ServerVersion.class).stream()
                      .filter(ServerVersion::isSupported)
                      .filter(filter)
                      .collect(SetUtil.toImmutableEnumSet(ServerVersion.class));
    }
}
