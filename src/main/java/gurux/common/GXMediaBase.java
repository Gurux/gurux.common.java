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

import gurux.common.enums.MediaState;
import gurux.common.enums.TraceLevel;
import gurux.common.enums.TraceTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Shared media lifecycle, ordered writes and synchronous reply buffering. */
public abstract class GXMediaBase implements IGXAsyncMedia, AutoCloseable {
    /** Creates an idle media instance. */
    protected GXMediaBase() {
    }

    /** Buffer owned by the current connection. */
    protected volatile ReceiveBuffer syncBase;

    /** Keeps late reads from a closed connection out of the next session's statistics. */
    public static final class ReceiveBuffer extends GXSynchronousMediaBase {
        /** All bytes read, including data dispatched directly to listeners. */
        private final AtomicLong received = new AtomicLong();

        /**
         * Creates an empty session buffer.
         * @param size initial capacity in bytes
         */
        public ReceiveBuffer(final int size) {
            super(size);
        }

        /**
         * Records bytes read by a transport worker.
         * @param count bytes read
         */
        public void record(final int count) {
            received.addAndGet(count);
        }
    }

    /** {@inheritDoc} */
    @Override
    public final long getBytesReceived() {
        return syncBase.received.get();
    }

    /** {@inheritDoc} */
    @Override
    public final void resetByteCounters() {
        resetBytesSent();
        syncBase.received.set(0);
    }

    /**
     * Notify that property has changed.
     *
     * @param info
     *            Name of changed property.
     */
    protected final void notifyPropertyChanged(final String info) {
        runCallback(() -> {
            for (IGXMediaListener listener : listeners) {
                listener.onPropertyChanged(this, new PropertyChangedEventArgs(info));
            }
        });
    }

    /**
     * Reports a transport error and its optional trace.
     *
     * @param ex
     *            Occurred error.
     */
    protected final void dispatchError(final RuntimeException ex) {
        runCallback(() -> {
            for (IGXMediaListener listener : listeners) {
                listener.onError(this, ex);
                if (getTrace().ordinal() >= TraceLevel.ERROR.ordinal()) {
                    listener.onTrace(this, new TraceEventArgs(TraceTypes.ERROR, ex));
                }
            }
        });
    }

    /**
     * Notify clients from new data received.
     *
     * @param e
     *            Received event argument.
     */
    protected final void dispatchReceived(final ReceiveEventArgs e) {
        runCallback(() -> {
            for (IGXMediaListener listener : listeners) {
                listener.onReceived(this, e);
            }
        });
    }

    /**
     * Notify clients from trace events.
     *
     * @param e
     *            Trace event argument.
     */
    protected final void dispatchTrace(final TraceEventArgs e) {
        runCallback(() -> {
            for (IGXMediaListener listener : listeners) {
                listener.onTrace(this, e);
            }
        });
    }

    /**
     * Reports a media state transition.
     *
     * @param state
     *            New media state.
     */
    protected final void notifyMediaStateChange(final MediaState state) {
        runCallback(() -> {
            for (IGXMediaListener listener : listeners) {
                if (getTrace().ordinal() >= TraceLevel.ERROR.ordinal()) {
                    listener.onTrace(this, new TraceEventArgs(TraceTypes.INFO, state));
                }
                listener.onMediaStateChange(this, new MediaStateEventArgs(state));
            }
        });
    }

    /** Listeners can register or unregister while a callback runs. */
    protected final List<IGXMediaListener> listeners = new CopyOnWriteArrayList<>();
    /** Legacy monitor ownership shared with GXSync. */
    private final int[] synchronous = new int[1];
    /** Explicit scopes can be released from any thread. */
    private final AtomicInteger synchronousScopes = new AtomicInteger();
    /** Successfully transmitted bytes across independent destinations. */
    private final AtomicLong bytesSent = new AtomicLong();
    /** Operations belonging to this media instance. */
    private final Operations asyncOperations = new Operations(() -> {
        openTransport();
        return null;
    }, this::closeTransport, this::isOpen,
            () -> mediaMessage("ConcurrentOpen"), () -> mediaMessage("AsyncQueueFull"),
            () -> mediaMessage("MediaClosed"));

    /**
     * Returns the per-media admission limit across all destinations.
     * @return maximum active and queued writes, or zero for unlimited admission
     */
    public final int getMaxPendingWrites() {
        return asyncOperations.maxPendingWrites;
    }

    /**
     * Limits write ownership without evicting already admitted work. Excess
     * submissions fail with {@link RejectedExecutionException}.
     * @param limit maximum outstanding writes, or zero to disable the limit
     * @throws IllegalArgumentException if the limit is negative
     */
    public final void setMaxPendingWrites(final int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException(Messages.get("InvalidWriteLimit"));
        }
        asyncOperations.maxPendingWrites = limit;
    }

    /**
     * Waits for transport workers after native shutdown. Interruption is
     * restored after all workers terminate. A worker cannot join itself.
     * @param workers receiver and listener threads, including absent workers
     */
    protected static final void awaitReceiver(final Thread... workers) {
        boolean interrupted = false;
        for (Thread worker : workers) {
            if (worker != null && worker != Thread.currentThread()) {
                while (worker.isAlive()) {
                    try {
                        worker.join();
                    } catch (InterruptedException ex) {
                        interrupted = true;
                    }
                }
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Opens the underlying transport.
     * @throws Exception if setup fails
     */
    protected abstract void openTransport() throws Exception;

    /** Releases transport resources and unblocks pending I/O. */
    protected abstract void closeTransport();

    /**
     * Resolves a diagnostic using the media locale.
     * @param key message resource name
     * @return localized message
     */
    protected abstract String mediaMessage(String key);

    /**
     * Defines how concurrent opening requests are admitted.
     * @return true when callers may join a pending connection
     */
    protected boolean shareOpening() {
        return false;
    }

    /** Checks transport-specific restrictions before buffering a reply. */
    protected void validateReceive() {
    }

    /**
     * Records completed writes.
     * @param count transmitted byte count
     */
    protected final void addBytesSent(final long count) {
        bytesSent.addAndGet(count);
    }

    /** Clears the outgoing byte count. */
    protected final void resetBytesSent() {
        bytesSent.set(0);
    }

    /** {@inheritDoc} */
    @Override
    public void addListener(final IGXMediaListener listener) {
        listeners.add(listener);
    }

    /** {@inheritDoc} */
    @Override
    public void removeListener(final IGXMediaListener listener) {
        listeners.remove(listener);
    }

    /**
     * Dispatches an event with reentrant close handling.
     * @param action listener notification
     */
    protected final void runCallback(final Runnable action) {
        asyncOperations.runCallback(action);
    }

    /** {@inheritDoc} */
    @Override
    public void send(final Object data, final String target) throws Exception {
        asyncOperations.sendAndWait(() -> sendAsync(GXSynchronousMediaBase.getAsByteArray(data), target));
    }

    /**
     * Waits for legacy sends whose signature omits checked exceptions.
     * @param start operation factory
     */
    protected final void sendUnchecked(final Supplier<CompletableFuture<Void>> start) {
        asyncOperations.sendUnchecked(start);
    }

    /**
     * Queues a write on the default connection.
     * @param action transport write
     * @param <T> result type
     * @return cancellable write result
     */
    protected final <T> CompletableFuture<T> executeWrite(final Callable<T> action) {
        return asyncOperations.execute(action);
    }

    /**
     * Orders writes independently for each peer.
     * @param destination peer identity
     * @param action transport write
     * @param abort interrupts an active write to this peer
     * @param <T> result type
     * @return cancellable write result
     */
    protected final <T> CompletableFuture<T> executeWrite(final Object destination,
            final Callable<T> action, final Runnable abort) {
        return asyncOperations.execute(destination, action, abort);
    }

    /**
     * Limits the total queue and transport wait.
     * @param action transport write
     * @param timeout allowed duration
     * @param unit duration unit
     * @param <T> result type
     * @return cancellable write result
     */
    protected final <T> CompletableFuture<T> executeTimedWrite(final Callable<T> action,
            final long timeout, final TimeUnit unit) {
        return asyncOperations.executeTimed(action, timeout, unit);
    }

    /** {@inheritDoc} */
    @Override
    public final void open() throws Exception {
        GXMediaWorkers.await(openAsync());
    }

    /** {@inheritDoc} */
    @Override
    public final void close() {
        asyncOperations.closeAndWait();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final <T> boolean receive(final ReceiveParameters<T> args) {
        return syncBase.receive(args);
    }

    /** {@inheritDoc} */
    @Override
    public final long getBytesSent() {
        return bytesSent.get();
    }

    /**
     * Retains legacy buffered mode until the returned {@link GXSync} token is closed or reclaimed.
     * Leaving a Java synchronized block does not dispose this token. Prefer
     * {@link #beginSynchronous()} with try-with-resources for deterministic release.
     * @return legacy monitor token sharing this component's ownership counter
     */
    @Override
    public final Object getSynchronous() {
        return new GXSync(synchronous);
    }

    /**
     * Reports whether a legacy monitor or explicit asynchronous scope buffers replies.
     * @return true while at least one buffering scope is retained
     */
    @Override
    public final boolean isSynchronous() {
        synchronized (synchronous) {
            return synchronous[0] != 0 || synchronousScopes.get() != 0;
        }
    }

    /**
     * Returns the value using the legacy accessor.
     * @return the same value as {@link #isSynchronous()}
     * @deprecated Use {@link #isSynchronous()} instead.
     */
    @Override
    @Deprecated
    public final boolean getIsSynchronous() {
        return isSynchronous();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final void resetSynchronousBuffer() {
        final GXSynchronousMediaBase buffer = syncBase;
        synchronized (buffer.getSync()) {
            buffer.resetReceivedSize();
        }
    }

    /** {@inheritDoc} */
    @Override
    public final CompletableFuture<Void> openAsync() {
        return asyncOperations.openAsync(shareOpening());
    }

    /**
     * Requests shutdown independently of blocked outgoing work.
     * External callers wait for resource cleanup and actual worker termination.
     * A call from this media's own event callback acknowledges the request without
     * waiting for that callback to return, avoiding a worker waiting for itself.
     * Await closeAsync again outside the callback to observe final cleanup.
     * @return caller-owned future completing with null after cleanup, or after
     * request admission for a reentrant callback; failures complete exceptionally
     */
    @Override
    public final CompletableFuture<Void> closeAsync() {
        return asyncOperations.closeAsync();
    }

    /** {@inheritDoc} */
    @Override
    public final IGXAsyncMedia.SynchronousScope beginSynchronous() {
        synchronousScopes.incrementAndGet();
        AtomicBoolean released = new AtomicBoolean();
        return () -> {
            if (released.compareAndSet(false, true)) {
                synchronousScopes.decrementAndGet();
            }
        };
    }

    /** {@inheritDoc} */
    @Override
    public final <T> CompletableFuture<Boolean> receiveAsync(
            final ReceiveParameters<T> args) {
        final GXSynchronousMediaBase buffer = syncBase;
        if (!isOpen()) {
            throw new IllegalStateException(mediaMessage("MediaClosed"));
        }
        validateReceive();
        return buffer.receiveAsync(args);
    }

    /**
     * Owns asynchronous operations for one media instance. Admission locks never
     * cover I/O or future completion. An independent cleanup worker closes the transport
     * before awaiting blocked operations. Reopening is rejected until cleanup ends.
     * Each opening operation owns its cancellation; no delayed future continuation
     * is allowed to close a later session. Idle daemon workers expire automatically.
     */
    static final class Operations {
        /** Protects admission and operation ownership, never blocking transport work. */
        private final Object gate = new Object();
        /** Blocking open operation supplied by the owning media. */
        private final Callable<Void> open;
        /** Idempotent transport shutdown; must unblock its underlying I/O. */
        private final Runnable close;
        /** Reports whether the owner currently has a usable connection. */
        private final BooleanSupplier isOpen;
        /** Supplies a localized lifecycle admission error. */
        private final Supplier<String> busyMessage;
        /** Supplies a localized overlap rejection error. */
        private final Supplier<String> overlapMessage;
        /** Localized rejection when the transport has no open session. */
        private final Supplier<String> closedMessage;
        /** Optional cap across all destinations, including active writes. */
        volatile int maxPendingWrites;
        /** Connection acquisition, independent of the per-destination writers. */
        private Operation<Void> opening;
        /** Ordered waiters per connection or TCP peer. Only the first owns a worker. */
        private final GXWriteQueue<Operation<?>> writers = new GXWriteQueue<>();
        /** Identity of the session acquired by an opening operation, guarded by gate. */
        private Operation<Void> sessionOwner;
        /** Shared, noncancellable cleanup completion; guarded by gate. */
        private CompletableFuture<Void> closing;
        /** Callback nesting owned by the current application event thread. */
        private final ThreadLocal<Integer> callbackDepth = ThreadLocal.withInitial(() -> 0);

        /**
         * Creates operation ownership for a single media connection.
         * @param open blocking acquisition action
         * @param close resource shutdown action, safe after a failed acquisition
         * @param isOpen transport readiness check
         * @param busyMessage localized lifecycle error supplier
         * @param overlapMessage localized operation overlap error supplier
         * @param closedMessage localized closed connection error supplier
         */
        Operations(final Callable<Void> open, final Runnable close,
                final BooleanSupplier isOpen, final Supplier<String> busyMessage,
                final Supplier<String> overlapMessage, final Supplier<String> closedMessage) {
            this.closedMessage = closedMessage;
            this.open = open;
            this.close = close;
            this.isOpen = isOpen;
            this.busyMessage = busyMessage;
            this.overlapMessage = overlapMessage;
        }

        /**
         * Checks writer ownership under the admission lock.
         * @return true for a reentrant transport call
         */
        private boolean ownsWriter() {
            return writers.anyActive(item -> item.runner == Thread.currentThread());
        }

        /**
         * Waits for a legacy synchronous send without blocking its own writer.
         * @param start factory for the asynchronous send
         * @throws Exception if recursive submission would deadlock or transmission fails
         */
        void sendAndWait(final Supplier<CompletableFuture<Void>> start) throws Exception {
            synchronized (gate) {
                if (ownsWriter()) {
                    throw new IllegalStateException(busyMessage.get());
                }
            }
            GXMediaWorkers.await(start.get());
        }

        /**
         * Preserves unchecked send signatures for legacy modem transports.
         * @param start factory for the asynchronous send
         * @throws RuntimeException for failed transmission or interruption
         */
        void sendUnchecked(final Supplier<CompletableFuture<Void>> start) {
            try {
                sendAndWait(start);
            } catch (RuntimeException error) {
                throw error;
            } catch (Exception error) {
                throw new CompletionException(error);
            }
        }

        /**
         * Waits for owned shutdown without interrupting cleanup. Reentrant callbacks
         * only wait for admission so shutdown never waits for its own caller.
         * @throws RuntimeException if resource release fails
         */
        void closeAndWait() {
            try {
                closeAsync().join();
            } catch (CompletionException error) {
                if (error.getCause() instanceof RuntimeException) {
                    throw (RuntimeException) error.getCause();
                }
                if (error.getCause() instanceof Error) {
                    throw (Error) error.getCause();
                }
                throw error;
            }
        }

        /**
         * Admits one connection attempt, or returns a completed no-op for an open media.
         * @return cancellable future completing with null after acquisition; failures
         * complete exceptionally after cleanup, and overlapping lifecycle work fails
         */
        CompletableFuture<Void> openAsync() {
            return openAsync(false);
        }

        /**
         * Optionally joins an existing acquisition as an independent observer.
         * @param joinOpening true for transports sharing a pending handshake
         * @return future completing when ready. Cancelling an observer leaves the owner running.
         */
        CompletableFuture<Void> openAsync(final boolean joinOpening) {
            Operation<Void> operation;
            synchronized (gate) {
                if (joinOpening && opening != null && closing == null) {
                    return opening.thenApply(value -> value);
                }
                if (opening != null || closing != null) {
                    return failed(new IllegalStateException(busyMessage.get()));
                }
                if (isOpen.getAsBoolean()) {
                    return CompletableFuture.completedFuture(null);
                }
                if (writers.size() != 0) {
                    return failed(new IllegalStateException(busyMessage.get()));
                }
                operation = new Operation<>(open, true, null, null);
                sessionOwner = operation;
                opening = operation;
            }
            submit(operation);
            return operation;
        }

        /**
         * Serializes a command with other writes to this connection.
         * @param <T> result type
         * @param action blocking command
         * @return future carrying the result or failure. Cancelling a waiter skips its command.
         */
        <T> CompletableFuture<T> execute(final Callable<T> action) {
            return execute(this, action);
        }

        /**
         * Waits asynchronously for exclusive write access to one destination.
         * Other destinations and buffered receives progress independently.
         * @param <T> result type
         * @param destination stable key identifying the connection or peer
         * @param action blocking write, run only after admission
         * @return future with the result or failure. Interrupting active blocking I/O
         * may close the transport. Cancelling a waiter leaves active I/O untouched.
         */
        <T> CompletableFuture<T> execute(final Object destination, final Callable<T> action) {
            return execute(destination, action, null);
        }

        /**
         * Serializes a write with a deadline covering both admission and transmission.
         * @param <T> result type
         * @param action blocking command
         * @param timeout positive wait limit
         * @param unit duration unit
         * @return future with the result, failure or TimeoutException on expiry
         */
        <T> CompletableFuture<T> executeTimed(final Callable<T> action, final long timeout,
                final TimeUnit unit) {
            return GXDeadline.start(() -> execute(action), timeout, unit);
        }

        /**
         * Uses a destination-specific abort instead of closing unrelated connections.
         * @param <T> result type
         * @param destination stable writer key
         * @param action blocking command
         * @param abort releases only the captured peer on interruption, or null for session cleanup
         * @return future carrying the command result or failure
         */
        <T> CompletableFuture<T> execute(final Object destination, final Callable<T> action,
                final Runnable abort) {
            Operation<T> operation;
            boolean first;
            synchronized (gate) {
                if (closing != null || opening != null) {
                    return failed(new IllegalStateException(busyMessage.get()));
                }
                if (!isOpen.getAsBoolean()) {
                    return failed(new IllegalStateException(closedMessage.get()));
                }
                int limit = maxPendingWrites;
                if (limit > 0 && writers.size() >= limit) {
                    return failed(new RejectedExecutionException(overlapMessage.get()));
                }
                operation = new Operation<>(action, false, destination, abort);
                first = writers.add(destination, operation);
            }
            if (first) {
                submit(operation);
            }
            return operation;
        }

        /**
         * Closes owned resources independently of blocked transport work.
         * @return caller-owned future completing with null after cleanup and operation
         * settlement; cancelling it cannot interrupt required resource cleanup. Inside
         * an owned callback, completion acknowledges the close request without waiting
         * for that callback to return; external callers still await full cleanup
         */
        CompletableFuture<Void> closeAsync() {
            boolean reentrant = callbackDepth.get() != 0;
            synchronized (gate) {
                reentrant |= ownsWriter();
                if (opening != null && opening.runner == Thread.currentThread()) {
                    reentrant = true;
                }
            }
            CompletableFuture<Void> completion = requestClose(null);
            // A callback must return before shutdown can join the worker delivering it.
            return reentrant ? CompletableFuture.completedFuture(null) : completion.thenApply(value -> value);
        }

        /**
         * Marks application callback ownership to prevent reentrant shutdown self-waits.
         * @param action application notification, invoked without lifecycle locks
         */
        void runCallback(final Runnable action) {
            int depth = callbackDepth.get();
            callbackDepth.set(depth + 1);
            try {
                action.run();
            } finally {
                if (depth == 0) {
                    callbackDepth.remove();
                } else {
                    callbackDepth.set(depth);
                }
            }
        }

        /**
         * Schedules an operation or settles a capacity rejection without leaking owners.
         * @param operation admitted operation to submit
         */
        private void submit(final Operation<?> operation) {
            try {
                GXMediaWorkers.IO.execute(operation);
            } catch (RejectedExecutionException ex) {
                operation.finish(new RejectedExecutionException(overlapMessage.get(), ex));
            }
        }

        /**
         * Reserves cleanup before exposing cancellation to user future continuations.
         * @param expected opening/session owner, or null for unconditional shutdown
         * @return shared internal completion, never exposed directly to callers
         */
        private CompletableFuture<Void> requestClose(final Operation<?> expected) {
            final CompletableFuture<Void> completion;
            final List<Operation<?>> pending = new ArrayList<>();
            synchronized (gate) {
                if (expected != null && (expected.acquisition ? sessionOwner != expected
                        : expected.runner == null)) {
                    return CompletableFuture.completedFuture(null);
                }
                if (closing != null) {
                    return closing;
                }
                completion = new CompletableFuture<>();
                closing = completion;
                if (opening != null) {
                    pending.add(opening);
                }
                writers.drain(pending, item -> item.finished.complete(null));
            }
            for (Operation<?> item : pending) {
                item.stop();
            }
            GXMediaWorkers.CLEANUP.execute(() -> finishClose(pending, completion));
            return completion;
        }

        /**
         * Unblocks transport I/O and waits for all admitted operations to settle.
         * @param pending operations detached from the closing session
         * @param completion shared result observed by external callers
         */
        private void finishClose(final List<Operation<?>> pending,
                final CompletableFuture<Void> completion) {
            Throwable failure = closeResources(null);
            for (Operation<?> item : pending) {
                item.finished.join();
            }
            // Acquisition may publish a native handle after the initial abort.
            failure = closeResources(failure);
            synchronized (gate) {
                sessionOwner = null;
                closing = null;
            }
            for (Operation<?> item : pending) {
                item.publish(item.failure == null
                        ? new CancellationException() : item.failure);
                try {
                    item.join();
                } catch (CancellationException | CompletionException ex) {
                    // The operation has settled; its own caller observes its error.
                }
            }
            final Throwable error = failure;
            GXMediaWorkers.COMPLETIONS.execute(() -> {
                if (error == null) {
                    completion.complete(null);
                } else {
                    completion.completeExceptionally(error);
                }
            });
        }

        /**
         * Attempts resource release while retaining the first cleanup failure.
         * @param previous earlier failure, or null
         * @return first failure with later failures suppressed, or null on success
         */
        private Throwable closeResources(final Throwable previous) {
            try {
                runCallback(close);
            } catch (Throwable ex) {
                if (previous == null) {
                    return ex;
                }
                if (previous != ex) {
                    previous.addSuppressed(ex);
                }
            }
            return previous;
        }

        /**
         * Creates a future already completed exceptionally without invoking callbacks.
         * @param <T> expected result type
         * @param error reason for rejection
         * @return failed asynchronous result
         */
        private static <T> CompletableFuture<T> failed(final Throwable error) {
            CompletableFuture<T> result = new CompletableFuture<>();
            result.completeExceptionally(error);
            return result;
        }

        /** One transport operation and its actual worker lifetime, distinct from cancellation.
         * @param <T> action result type
         */
        private final class Operation<T> extends CompletableFuture<T> implements Runnable {
            /** Destination key for serialized writes, unused during acquisition. */
            private final Object destination;
            /** Optional cancellation hook bound to the exact peer being written. */
            private final Runnable abort;
            /** Blocking transport action. */
            private final Callable<T> action;
            /** Result published after the worker releases transport ownership. */
            private T value;
            /** Whether cancellation must also abort acquisition and clean the connection. */
            private final boolean acquisition;
            /** Completes only after the action can no longer touch transport resources. */
            private final CompletableFuture<Void> finished = new CompletableFuture<>();
            /** Whether cleanup or the caller requested interruption, guarded by gate. */
            private boolean stopped;
            /** Worker currently inside the action, guarded by gate. */
            private Thread runner;
            /** Actual action failure, published before finished completes. */
            private volatile Throwable failure;
            /** Selects one terminal outcome before dispatching any user continuation. */
            private final java.util.concurrent.atomic.AtomicBoolean terminalChosen =
                    new java.util.concurrent.atomic.AtomicBoolean();

            /**
             * Creates an owned transport operation.
             * @param action operation to run
             * @param acquisition true for the connection owner
             * @param destination key used to release the writer
             * @param abort optional peer shutdown action
             */
            Operation(final Callable<T> action, final boolean acquisition, final Object destination,
                    final Runnable abort) {
                this.abort = abort;
                this.destination = destination;
                this.action = action;
                this.acquisition = acquisition;
            }

            /** {@inheritDoc} */
            @Override
            public void run() {
                Throwable error = null;
                try {
                    synchronized (gate) {
                        if (stopped || closing != null) {
                            throw new CancellationException();
                        }
                        runner = Thread.currentThread();
                    }
                    value = action.call();
                    synchronized (gate) {
                        if (stopped) {
                            throw new CancellationException();
                        }
                    }
                } catch (Throwable ex) {
                    error = ex;
                } finally {
                    finish(error);
                }
            }

            /**
             * Records actual termination before any user continuation is invoked.
             * @param error action failure, or null
             */
            private void finish(final Throwable error) {
                synchronized (gate) {
                    failure = stopped ? new CancellationException() : error;
                }
                if (acquisition && error != null) {
                    requestClose(this);
                }
                Operation<?> next = null;
                boolean closingNow;
                synchronized (gate) {
                    runner = null;
                    closingNow = closing != null;
                    if (acquisition) {
                        opening = null;
                    } else if (!closingNow) {
                        next = writers.finish(destination, this);
                    }
                }
                finished.complete(null);
                if (next != null) {
                    submit(next);
                }
                if (!closingNow) {
                    publish(failure);
                }
            }

            /** Interrupts the action without running user continuations or claiming it has ended. */
            private void stop() {
                synchronized (gate) {
                    stopped = true;
                    if (runner != null) {
                        // Finish cannot hand this thread to another operation before the signal.
                        runner.interrupt();
                    }
                }
            }

            /**
             * Completes the exposed future away from lifecycle and transport workers.
             * @param error terminal failure, or null after successful completion
             */
            private void publish(final Throwable error) {
                if (!terminalChosen.compareAndSet(false, true)) {
                    return;
                }
                GXMediaWorkers.COMPLETIONS.execute(() -> {
                    if (error == null) {
                        complete(value);
                    } else {
                        completeExceptionally(error);
                    }
                });
            }

            /** {@inheritDoc} */
            @Override
            public boolean cancel(final boolean mayInterruptIfRunning) {
                if (isDone() || !terminalChosen.compareAndSet(false, true)) {
                    return false;
                }
                boolean abortPeer = false;
                if (acquisition) {
                    requestClose(this);
                } else {
                    synchronized (gate) {
                        if (writers.removeWaiting(destination, this)) {
                            finished.complete(null);
                        }
                        abortPeer = mayInterruptIfRunning && runner != null && abort != null;
                        if (mayInterruptIfRunning || runner == null) {
                            stopped = true;
                        }
                    }
                }
                if (abortPeer) {
                    GXMediaWorkers.IO.execute(abort);
                } else if (!acquisition && mayInterruptIfRunning && abort == null) {
                    requestClose(this);
                }

                return super.cancel(mayInterruptIfRunning);
            }
        }
    }

    /**
     * Appends input and delivers complete packets outside buffer locks.
     * @param buffer receive session
     * @param sender event source, or null for buffered input only
     * @param data newly read bytes
     */
    protected final void acceptInput(final ReceiveBuffer buffer, final Supplier<String> sender, final byte[] data) {
        if (buffer != syncBase || data.length == 0) {
            return;
        }
        buffer.record(data.length);
        buffer.appendData(data, 0, data.length);
        if (sender == null) {
            return;
        }
        if (getTrace() == TraceLevel.VERBOSE) {
            dispatchTrace(new TraceEventArgs(TraceTypes.RECEIVED, data));
        }
        while (buffer == syncBase && !isSynchronous() && !Thread.currentThread().isInterrupted()) {
            ReceiveParameters<byte[]> packet = new ReceiveParameters<>(byte[].class);
            packet.setWaitTime(0);
            Object terminator = getEop();
            packet.setEop(terminator);
            packet.setAllData(terminator == null);
            if (!buffer.receive(packet)) {
                break;
            }
            dispatchReceived(new ReceiveEventArgs(packet.getReply(), sender.get()));
        }
    }
}
