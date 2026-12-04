// SPDX-License-Identifier: AGPL-3.0-only
package me.cortex.voxy.commonImpl;

/** Avoid starting the mod to query allocation-debug settings in the standalone test. */
public final class VoxyCommon {
    public static boolean isVerificationFlagOn(String name) { return false; }
    public static boolean isVerificationFlagOn(String name, boolean fallback) { return false; }
}
