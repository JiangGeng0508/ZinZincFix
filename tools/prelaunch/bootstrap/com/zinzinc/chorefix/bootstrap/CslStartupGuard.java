// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.bootstrap;

/** Bootstrap-only guard: no Minecraft or runtime mod classes may be referenced here. */
public final class CslStartupGuard {
    private CslStartupGuard() {}

    public static boolean hasNeoForgeErrors() {
        try {
            Class<?> loader = Class.forName("net.neoforged.fml.loading.FMLLoader", false,
                    CslStartupGuard.class.getClassLoader());
            Object list = loader.getMethod("getLoadingModList").invoke(null);
            return list != null && Boolean.TRUE.equals(list.getClass().getMethod("hasErrors").invoke(list));
        } catch (ClassNotFoundException forgeOrOtherLoader) {
            return false;
        } catch (ReflectiveOperationException unsupportedLoader) {
            System.err.println("ZinZincFix: could not inspect NeoForge loading status: " + unsupportedLoader);
            return false;
        }
    }
}
