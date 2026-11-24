// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaymod;

import com.zinzinc.chorefix.client.ReplayRecoveryActions;
import java.io.IOException;
import java.util.function.Consumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.replaymod.core.gui.RestoreReplayGui", remap = false)
public interface RestoreReplayGuiAccessor extends ReplayRecoveryActions {
    @Override
    @Invoker("tryRecover")
    void zinzincfix$tryRecover(Consumer<Float> progress) throws IOException;
}
