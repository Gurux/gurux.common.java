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

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Isolates transport work, shutdown and deadlines from application executors. */
final class GXMediaWorkers {
    /** Blocking transport actions never queue behind another connection. */
    static final Executor IO = pool("media-io");
    /** Closing a transport must progress even when its I/O worker is blocked. */
    static final Executor CLEANUP = pool("media-close");
    /** User continuations must never delay the deadline scheduler. */
    static final Executor COMPLETIONS = pool("media-completion");

    /** Utility class. */
    private GXMediaWorkers() {
    }

    /**
     * Creates daemon workers on demand with no pending task queue.
     * @param name diagnostic thread name
     * @return pool that releases idle workers after one second
     */
    private static Executor pool(final String name) {
        return new ThreadPoolExecutor(0, Integer.MAX_VALUE, 1, TimeUnit.SECONDS,
                new SynchronousQueue<Runnable>(), task -> {
                    Thread worker = new Thread(task, name);
                    worker.setDaemon(true);
                    return worker;
                });
    }

    /**
     * Waits for an asynchronous operation outside lifecycle locks, preserving checked errors.
     * @param result operation future owned by this caller
     * @throws Exception if the operation fails or interruption requests cancellation
     */
    static void await(final CompletableFuture<Void> result) throws Exception {
        try {
            result.get();
        } catch (InterruptedException error) {
            result.cancel(true);
            Thread.currentThread().interrupt();
            throw error;
        } catch (java.util.concurrent.ExecutionException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new CompletionException(cause);
        }
    }
}
