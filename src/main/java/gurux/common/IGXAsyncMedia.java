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

/**
 * Extends IGXMedia with asynchronous connection and data operations.
 *
 * <p>Connection lifecycle changes are serialized. Sends wait asynchronously for
 * their destination's writer. Receives remain independent. Opening an already open
 * media is a no-op; a second concurrent open fails with IllegalStateException.
 * Close cancels an in-progress open, waits for cleanup and finishes background
 * connection work before completing. Repeated and concurrent closes safely
 * complete with the connection closed. Raise OPENING before acquiring resources
 * and OPEN before successful completion. Failed opens clean up and return to
 * CLOSED. Shutdown raises CLOSING then CLOSED. Never invoke listeners while
 * holding internal lifecycle locks.</p>
 *
 * <p>Java cancellation is expressed through the returned future's cancel method.
 * Implementations must connect cancellation to their underlying operation;
 * CompletableFuture alone does not cancel I/O. Await completion through a
 * continuation, or get/join on a worker thread, to observe failures.</p>
 */
public interface IGXAsyncMedia extends IGXMedia {
    /** Opens the media; completion means it is ready for use.
     * Cancellation requests abort and cleanup of the connection attempt.
     * @return cancellable future completing with null when ready; concurrent
     * opens or transport failures complete it exceptionally */
    CompletableFuture<Void> openAsync();

    /** Closes the connection, cancels pending opens and releases resources.
     * Cancellation of the returned future must not interrupt required cleanup.
     * @return future completing with null after shutdown, or exceptionally if
     * shutdown fails */
    CompletableFuture<Void> closeAsync();

    /** Sends bytes to the default or specified destination. Do not modify data
     * until completion. Cancellation support depends on the transport; partial
     * transmission may already have occurred.
     * @param data bytes to transmit
     * @param receiver transport destination, or null for the default
     * @return future completing with null when transmission finishes, or
     * exceptionally on transport failure; completion does not represent a reply */
    CompletableFuture<Void> sendAsync(byte[] data, String receiver);

    /** Sends to the default destination.
     * @param data bytes to transmit
     * @return future completing with null after transmission or exceptionally
     * on transport failure */
    default CompletableFuture<Void> sendAsync(byte[] data) {
        return sendAsync(data, null);
    }

    /** Enables buffered receives across asynchronous continuations. Call before
     * sending a request; close the scope after the entire request/reply exchange.
     * The scope can be closed from another thread and must close idempotently.
     * This is a buffering scope, not ownership of a Java monitor. Applications
     * must serialize request/reply exchanges sharing one protocol connection.
     * @return scope releasing buffered receive mode on close */
    SynchronousScope beginSynchronous();

    /** Receives a buffered packet; enable beginSynchronous before sending.
     * Count, EOP, Peek and AllData follow ReceiveParameters. Zero wait polls and
     * -1 waits indefinitely. Timeout preserves unread bytes unless AllData
     * returns a partial reply; cancellation preserves them. Closing returns false
     * without consuming partial data. Old readers cannot consume reopened data.
     * Transport failures complete exceptionally. Starting on a closed media
     * fails with IllegalStateException. Only byte[] and UTF-8 String are supported.
     * Do not modify args until completion.
     * @param <T> byte[] or String
     * @param args conditions and accumulated reply
     * @return future completing with true on a complete packet or false on
     * timeout or closure; transport errors complete it exceptionally. Cancel
     * cancels this receive without closing the connection
     * @throws IllegalStateException if the media is closed
     * @throws IllegalArgumentException if receive conditions are invalid
     * @throws UnsupportedOperationException if the reply type is unsupported */
    <T> CompletableFuture<Boolean> receiveAsync(ReceiveParameters<T> args);

    /** Buffered receive lifetime that can be closed without checked exceptions. */
    interface SynchronousScope extends AutoCloseable {
        /** Releases this scope exactly once, from any thread. */
        @Override void close();
    }


    /**
     * Opens with a deadline. Expiry requests acquisition cleanup.
     * @param timeout positive duration
     * @param unit duration unit
     * @return future completing with null when ready, or exceptionally on invalid
     * arguments, transport failure or TimeoutException. Await closeAsync before retrying.
     */
    default CompletableFuture<Void> openAsync(long timeout, java.util.concurrent.TimeUnit unit) {
        return GXDeadline.start(this::openAsync, timeout, unit);
    }

    /**
     * Bounds the caller's wait for shutdown. Cleanup continues after cancellation or expiry.
     * @param timeout positive duration
     * @param unit duration unit
     * @return future completing with null after shutdown or exceptionally on invalid
     * arguments, shutdown failure or TimeoutException
     */
    default CompletableFuture<Void> closeAsync(long timeout, java.util.concurrent.TimeUnit unit) {
        return GXDeadline.start(this::closeAsync, timeout, unit);
    }

    /**
     * Sends with a deadline. Waiting for the writer counts toward the deadline.
     * Interrupting active I/O may close the session. Partial transmission is possible.
     * @param data bytes to send
     * @param receiver destination or null for the default
     * @param timeout positive duration
     * @param unit duration unit
     * @return future completing with null on transmission or exceptionally on invalid
     * arguments, transport failure or TimeoutException
     */
    default CompletableFuture<Void> sendAsync(byte[] data, String receiver, long timeout,
            java.util.concurrent.TimeUnit unit) {
        return GXDeadline.start(() -> sendAsync(data, receiver), timeout, unit);
    }

    /**
     * Sends to the default destination with the same cancellation rules as
     * {@link #sendAsync(byte[], String, long, java.util.concurrent.TimeUnit)}.
     * @param data bytes to send
     * @param timeout positive duration
     * @param unit duration unit
     * @return future completing with null on transmission or exceptionally on failure or expiry
     */
    default CompletableFuture<Void> sendAsync(byte[] data, long timeout, java.util.concurrent.TimeUnit unit) {
        return sendAsync(data, null, timeout, unit);
    }

    /**
     * Receives like {@link #receiveAsync(ReceiveParameters)} with immediate validation
     * failures also delivered through the future. Use the parameter wait time for
     * polling, finite waits or indefinite waits. Cancellation preserves buffered bytes.
     * @param <T> byte array or UTF-8 string
     * @param args receive conditions and reply storage
     * @return future completing with true for a packet, false on timeout or closure,
     * or exceptionally for invalid conditions, a closed start or transport failure
     */
    default <T> CompletableFuture<Boolean> receiveResultAsync(ReceiveParameters<T> args) {
        try {
            return receiveAsync(args);
        } catch (RuntimeException error) {
            CompletableFuture<Boolean> failed = new CompletableFuture<>();
            failed.completeExceptionally(error);
            return failed;
        }
    }
}
