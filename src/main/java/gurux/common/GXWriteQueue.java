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

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Per-destination FIFO queues under the owning media's admission lock.
 * Only the head of each queue may own a worker.
 * @param <T> operation with stable identity
 */
final class GXWriteQueue<T> {
    /** Ordered writes for each active peer. */
    private final Map<Object, LinkedHashSet<T>> lines = new HashMap<>();
    /** Active and queued writes across all peers. */
    private int size;

    /** Creates empty queues for one media. */
    GXWriteQueue() {
    }

    /**
     * Counts outstanding writes in constant time.
     * @return total across destinations
     */
    int size() {
        return size;
    }

    /**
     * Appends a newly admitted write.
     * @param key destination
     * @param write new operation
     * @return true if this operation must be started immediately
     */
    boolean add(final Object key, final T write) {
        LinkedHashSet<T> line = lines.computeIfAbsent(key, ignored -> new LinkedHashSet<>());
        line.add(write);
        ++size;
        return line.size() == 1;
    }

    /**
     * Checks active operations without scanning waiters.
     * @param test worker ownership check
     * @return true if a current head matches
     */
    boolean anyActive(final Predicate<T> test) {
        for (LinkedHashSet<T> line : lines.values()) {
            if (test.test(line.iterator().next())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Removes an operation that has not yet been submitted.
     * @param key destination
     * @param write cancellation target
     * @return true if no worker can start this operation
     */
    boolean removeWaiting(final Object key, final T write) {
        LinkedHashSet<T> line = lines.get(key);
        if (line != null && line.iterator().next() != write && line.remove(write)) {
            --size;
            return true;
        }
        return false;
    }

    /**
     * Releases a finished head.
     * @param key destination
     * @param write retiring operation
     * @return next operation to start, or null for an idle destination
     */
    T finish(final Object key, final T write) {
        LinkedHashSet<T> line = lines.get(key);
        line.remove(write);
        --size;
        if (line.isEmpty()) {
            lines.remove(key);
            return null;
        }
        return line.iterator().next();
    }

    /**
     * Detaches all destinations before shutdown.
     * @param pending receives active and queued operations
     * @param skipped marks operations that never acquired a worker
     */
    void drain(final List<T> pending, final Consumer<T> skipped) {
        for (LinkedHashSet<T> line : lines.values()) {
            T head = line.iterator().next();
            for (T write : line) {
                pending.add(write);
                if (head != write) {
                    skipped.accept(write);
                }
            }
        }
        lines.clear();
        size = 0;
    }
}
