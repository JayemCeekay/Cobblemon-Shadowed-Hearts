package com.jayemceekay.shadowedhearts.integration;

import com.cobblemon.mod.common.battles.runner.ShowdownService;
import com.cobblemon.mod.common.battles.runner.graal.GraalShowdownService;
import dev.architectury.platform.Platform;
import org.jetbrains.annotations.Nullable;

import java.lang.module.ModuleDescriptor.Version;

/** Supported SOS interpreters reserve a wild partner slot and send out the responder in a turn dispatch. */
public final class CraterSosCompatibility {
    public static final String MOD_ID = "sosencounters";
    public static final String ASYMMETRIC_MOD_ID = "asymmetricbattles";
    private static final Version ASYMMETRIC_152 = Version.parse("1.5.2");
    private static final Version ASYMMETRIC_153 = Version.parse("1.5.3");
    private static final Version SOS_133 = Version.parse("1.3.3");
    private static final String SUPPORTED_PAIRS = "Use Asymmetric Battles 1.5.1 with SOS Encounters 1.3.0 or 1.3.2, "
            + "or Asymmetric Battles 1.5.3 or 1.5.4 with SOS Encounters 1.3.3 or 1.3.4.";
    private static volatile boolean simulatorReady;

    private CraterSosCompatibility() {}

    public static boolean hasDimensionBlacklist(@Nullable String sosVersion) {
        return "1.3.4".equals(release(sosVersion));
    }

    public static boolean supports(@Nullable String asymmetricVersion, @Nullable String sosVersion) {
        String sos = release(sosVersion);
        return switch (release(asymmetricVersion)) {
            case "1.5.1" -> "1.3.0".equals(sos) || "1.3.2".equals(sos);
            case "1.5.3", "1.5.4" -> "1.3.3".equals(sos) || "1.3.4".equals(sos);
            default -> false;
        };
    }

    /** Called by each loader at startup, including when optional add-ons are absent. */
    public static @Nullable String incompatibilityReason(@Nullable String asymmetricVersion, @Nullable String sosVersion) {
        Version asymmetric = parsedRelease(asymmetricVersion);
        if (ASYMMETRIC_152.equals(asymmetric)) {
            return "Shadowed Hearts is incompatible with Asymmetric Battles " + asymmetricVersion + ". "
                    + (sosVersion == null ? "Use Asymmetric Battles 1.5.1, 1.5.3, or 1.5.4." : SUPPORTED_PAIRS);
        }
        if (sosVersion == null) return null;
        if (asymmetricVersion == null) {
            return "SOS Encounters " + sosVersion + " requires Asymmetric Battles. " + SUPPORTED_PAIRS;
        }
        Version sos = parsedRelease(sosVersion);
        if (asymmetric == null || sos == null) return null;
        if (asymmetric.compareTo(ASYMMETRIC_153) >= 0 && sos.compareTo(SOS_133) < 0) {
            return "SOS Encounters " + sosVersion + " can stall battles with Asymmetric Battles " + asymmetricVersion
                    + ". " + SUPPORTED_PAIRS;
        }
        if (asymmetric.compareTo(ASYMMETRIC_152) < 0 && sos.compareTo(SOS_133) >= 0) {
            return "SOS Encounters " + sosVersion + " needs a newer Asymmetric Battles API than " + asymmetricVersion
                    + ". " + SUPPORTED_PAIRS;
        }
        return null;
    }

    private static String release(@Nullable String version) {
        if (version == null) return "";
        int metadata = version.indexOf('+');
        return metadata < 0 ? version : version.substring(0, metadata);
    }

    private static @Nullable Version parsedRelease(@Nullable String version) {
        if (version == null) return null;
        try {
            return Version.parse(release(version));
        } catch (IllegalArgumentException unknownVersion) {
            return null;
        }
    }

    public static boolean installed() {
        return supports(installedVersion(ASYMMETRIC_MOD_ID), installedVersion(MOD_ID));
    }

    public static void validateInstalledPair() {
        String reason = incompatibilityReason(installedVersion(ASYMMETRIC_MOD_ID), installedVersion(MOD_ID));
        if (reason != null) throw new IllegalStateException(reason);
    }

    private static @Nullable String installedVersion(String modId) {
        return Platform.getOptionalMod(modId).map(mod -> mod.getVersion()).orElse(null);
    }

    public static void setSimulatorReady(boolean ready) {
        simulatorReady = ready;
    }

    public static boolean available() {
        return simulatorReady && ShowdownService.Companion.getService() instanceof GraalShowdownService;
    }
}
