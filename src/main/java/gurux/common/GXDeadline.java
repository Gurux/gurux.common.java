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

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/** Links caller cancellation and a positive time budget to one transport operation.
 * @param <T> underlying result type
 */
final class GXDeadline<T> extends CompletableFuture<T> {
    /** One daemon clock for all media. Completed operations remove their alarms. */
    private static final ScheduledThreadPoolExecutor CLOCK = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "gurux-deadlines");
        thread.setDaemon(true);
        return thread;
    });
    static {
        CLOCK.setRemoveOnCancelPolicy(true);
    }

    /** Original future, which owns the transport cancellation hook. */
    private final CompletableFuture<T> source;
    /** Selects exactly one of expiry, cancellation and natural completion. */
    private final AtomicBoolean decided = new AtomicBoolean();
    /** Expiry task removed on early completion. */
    private final ScheduledFuture<?> alarm;

    /**
     * Starts valid requests and converts immediate validation errors to failed futures.
     * @param <V> underlying result type
     * @param start operation factory
     * @param timeout positive duration
     * @param unit duration unit
     * @return linked future completing with the original result or a timeout or validation failure
     */
    static <V> CompletableFuture<V> start(final Supplier<CompletableFuture<V>> start,
            final long timeout, final TimeUnit unit) {
        try {
            if (timeout <= 0 || unit == null) {
                throw new IllegalArgumentException(Messages.get("InvalidOperationTimeout"));
            }
            return new GXDeadline<>(start.get(), timeout, unit);
        } catch (RuntimeException error) {
            CompletableFuture<V> failed = new CompletableFuture<>();
            failed.completeExceptionally(error);
            return failed;
        }
    }

    /**
     * Arms cancellation without running user continuations on the clock thread.
     * @param work admitted operation
     * @param timeout positive duration
     * @param unit duration unit
     */
    private GXDeadline(final CompletableFuture<T> work, final long timeout, final TimeUnit unit) {
        source = work;
        alarm = CLOCK.schedule(() -> {
            if (decided.compareAndSet(false, true)) {
                GXMediaWorkers.COMPLETIONS.execute(() -> {
                    try {
                        source.cancel(true);
                    } finally {
                        completeExceptionally(new TimeoutException(Messages.get("OperationTimedOut")));
                    }
                });
            }
        }, timeout, unit);
        source.whenComplete((value, error) -> {
            if (decided.compareAndSet(false, true)) {
                alarm.cancel(false);
                if (error == null) {
                    complete(value);
                } else {
                    completeExceptionally(error);
                }
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public boolean cancel(final boolean interrupt) {
        if (!decided.compareAndSet(false, true)) {
            return false;
        }
        alarm.cancel(false);
        source.cancel(interrupt);
        return super.cancel(interrupt);
    }
}
