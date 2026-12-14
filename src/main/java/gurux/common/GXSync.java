// --------------------------------------------------------------------------
// Gurux Ltd
//
// Copyright (c) Gurux Ltd.
//
// This file is part of Gurux Device Framework.
//
// Commit: $Format:%H$
// Date:   $Format:%cI$
//
// This software is available under either of the following licenses:
//
// 1. GNU General Public License, version 2 only (GPL-2.0-only).
//    See the LICENSE file included with this distribution.
//
// 2. A commercial license granted by Gurux Ltd under a separate written
//    agreement. Use under this option requires a valid commercial license
//    and is governed by the terms of that agreement.
//
// If you have not obtained a commercial license from Gurux Ltd,
// use of this software is governed by GPL-2.0-only.
//
// Commercial licensing: https://www.gurux.fi/
//
// SPDX-License-Identifier: GPL-2.0-only OR LicenseRef-Gurux-Commercial
// --------------------------------------------------------------------------

package gurux.common;

import java.lang.ref.PhantomReference;
import java.lang.ref.ReferenceQueue;
import java.util.HashSet;
import java.util.Set;

/**
 * Legacy media ownership token. Close it explicitly, preferably with
 * try-with-resources. A reference queue also handles abandoned legacy tokens.
 */
public class GXSync implements IGXAsyncMedia.SynchronousScope {
    /** Abandoned tokens awaiting cleanup on Java 8. */
    private static final ReferenceQueue<GXSync> QUEUE = new ReferenceQueue<>();
    /** Keeps cleanup records reachable without retaining their tokens. */
    private static final Set<Ownership> LIVE = new HashSet<>();
    /** True while an idle-expiring cleanup worker is active, guarded by LIVE. */
    private static boolean draining;
    /** This token's exactly-once release record. */
    private final Ownership ownership;

    /**
     * Acquires one legacy ownership share.
     * @param value shared counter containing at least one element
     * @throws NullPointerException if the counter is null
     * @throws ArrayIndexOutOfBoundsException if the counter is empty
     */
    public GXSync(final int[] value) {
        synchronized (value) {
            ++value[0];
        }
        ownership = new Ownership(this, value);
        synchronized (LIVE) {
            LIVE.add(ownership);
            if (!draining) {
                draining = true;
                GXMediaWorkers.CLEANUP.execute(GXSync::drain);
            }
        }
    }

    /** Releases this share immediately. Repeated calls have no effect. */
    @Override
    public final void close() {
        ownership.release();
    }

    /** Reclaims forgotten legacy tokens until no outstanding shares remain. */
    private static void drain() {
        while (true) {
            synchronized (LIVE) {
                if (LIVE.isEmpty()) {
                    draining = false;
                    return;
                }
            }
            try {
                Ownership item = (Ownership) QUEUE.remove(1000);
                if (item != null) {
                    item.release();
                }
            } catch (InterruptedException ex) {
                // A shared daemon must continue servicing outstanding tokens.
            }
        }
    }

    /** Holds only the shared counter after a token becomes unreachable. */
    private static final class Ownership extends PhantomReference<GXSync> {
        /** Legacy array used by the owning media. */
        private final int[] count;

        /**
         * Registers a release record.
         * @param token owner whose lifetime is tracked
         * @param counter shared counter
         */
        Ownership(final GXSync token, final int[] counter) {
            super(token, QUEUE);
            count = counter;
        }

        /** Arbitrates explicit and reference-queue release. */
        void release() {
            synchronized (LIVE) {
                if (!LIVE.remove(this)) {
                    return;
                }
            }
            clear();
            synchronized (count) {
                --count[0];
            }
        }
    }
}
