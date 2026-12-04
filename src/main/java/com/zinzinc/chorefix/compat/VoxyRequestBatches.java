// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Reject a whole malformed readback; never clamp its count into potentially invalid payload. */
public final class VoxyRequestBatches {
    private static final Logger LOGGER = LoggerFactory.getLogger(VoxyRequestBatches.class);
    private static final AtomicLong DISCARDED = new AtomicLong();

    private VoxyRequestBatches() {}

    public static int validatedCount(int count, long bytes) {
        if (count >= 0 && bytes >= 8L + count * 8L) return count;
        // A missing header is outside this recovery path. Keep Voxy's original
        // failure rather than pretending an undersized allocation is usable.
        if (bytes < 8) return count;
        long discarded = DISCARDED.incrementAndGet();
        if (discarded == 1 || discarded % 256 == 0) {
            LOGGER.warn("Discarding malformed Voxy node request batch: count={}, bytes={}, discarded={}; expired GPU requests will retry",
                    count, bytes, discarded);
        }
        return 0;
    }
}
