// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import java.io.IOException;
import java.util.function.Consumer;

public interface ReplayRecoveryActions {
    void zinzincfix$tryRecover(Consumer<Float> progress) throws IOException;
}
