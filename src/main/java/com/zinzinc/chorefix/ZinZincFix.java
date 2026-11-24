// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.fml.common.Mod;

/** NeoForge entry point; compatibility hooks register through mixins and event subscribers. */
@Mod(ZinZincFix.MODID)
public final class ZinZincFix {
    public static final String MODID = "zinzincfix";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ZinZincFix() {}
}
