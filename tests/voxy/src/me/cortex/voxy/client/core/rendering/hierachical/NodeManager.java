// SPDX-License-Identifier: AGPL-3.0-only
package me.cortex.voxy.client.core.rendering.hierachical;

import java.util.ArrayList;
import java.util.List;

/** Only the request loop's downstream mesh generator is replaced. */
public final class NodeManager {
    public final List<Long> requests = new ArrayList<>();
    public Long failurePosition;

    public void processRequest(long position) {
        if (failurePosition != null && position == failurePosition) {
            throw new IllegalArgumentException("injected downstream failure");
        }
        requests.add(position);
    }
}
