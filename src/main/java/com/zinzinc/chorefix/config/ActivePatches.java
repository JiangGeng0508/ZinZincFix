// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.config;

import java.util.Set;
import net.neoforged.fml.loading.FMLConfig;
import net.neoforged.fml.loading.FMLPaths;

/** Freeze the same configuration for Mixin selection, coremods and ordinary event handlers. */
public final class ActivePatches {
    private static final Set<Patch> DISABLED = Patch.readDisabled(FMLPaths.CONFIGDIR.get(),
            FMLPaths.GAMEDIR.get().resolve(FMLConfig.defaultConfigPath()));

    private ActivePatches() {}

    public static boolean enabled(Patch patch) {
        return !DISABLED.contains(patch);
    }
}
