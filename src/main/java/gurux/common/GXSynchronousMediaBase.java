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

import java.lang.reflect.Type;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import gurux.common.enums.TraceLevel;

/**
 * Owned, bounded receive storage with atomic search and consumption.
 * A byte array EOP is one pattern; Object arrays contain alternative patterns.
 * Count is the minimum packet length with EOP. WaitTime zero polls, -1 waits
 * indefinitely. Only one receive examines data at a time. Async waits do not
 * occupy a thread. Returned payloads own their storage.
 *
 * <p>New instances accept data for compatibility with existing media. New media
 * should call open and close with the connection lifecycle. Future cancellation
 * preserves unread bytes. Do not modify receive parameters until completion.</p>
 */
public class GXSynchronousMediaBase {
    /** Default unread storage limit, in bytes. */
    private static final int DEFAULT_MAXIMUM_SIZE = 16 * 1024 * 1024;
    /** Shared daemon scheduler for receive deadlines; it never runs application callbacks. */
    private static final ScheduledThreadPoolExecutor TIMEOUTS = createTimeouts();
    /** Monitor protecting storage, pending-reader state and connection generation. */
    private final Object sync = new Object();
    /** Largest permitted unread byte count for this connection buffer. */
    private final int maximumSize;
    /** Minimum capacity allocated on the first accepted nonempty append. */
    private final int initialSize;
    /** Shared empty storage used until input arrives; never written to. */
    private static final byte[] EMPTY_BUFFER = new byte[0];
    /** Owned storage, initially empty; unread bytes start at start. */
    private byte[] buffer = EMPTY_BUFFER;
    /** Offset of the first unread byte in buffer. */
    private int start;
    /** Number of unread bytes in buffer. */
    private int length;
    /** Connection generation used to invalidate reads after lifecycle changes. */
    private long generation;
    /** Whether input is ignored and receive operations return false. */
    private boolean closed;
    /** Transport failure delivered exceptionally to pending readers, or null. */
    private RuntimeException exception;
    /** Optional diagnostic level retained for compatibility with legacy media. */
    private TraceLevel trace;
    /** FIFO of receive operations; only the first pending operation examines data. */
    private final List<Pending<?>> readers = new ArrayList<Pending<?>>();

    /**
     * Creates a daemon scheduler that removes canceled deadlines immediately.
     * @return shared deadline executor; callbacks only recheck receive state
     */
    private static ScheduledThreadPoolExecutor createTimeouts() {
        ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, task -> {
            Thread thread = new Thread(task, "gurux-receive-timeouts");
            thread.setDaemon(true);
            return thread;
        });
        executor.setRemoveOnCancelPolicy(true);
        return executor;
    }

    /** Creates lazily allocated storage with 4096 initial bytes and a 16 MiB limit. */
    public GXSynchronousMediaBase() { this(4096); }

    /** Creates storage with a default unread limit of at least the initial capacity.
     * @param bufferSize minimum first allocation, also the minimum maximum capacity
     * @throws IllegalArgumentException if bufferSize is not positive
     */
    public GXSynchronousMediaBase(final int bufferSize) {
        this(bufferSize, Math.max(bufferSize, DEFAULT_MAXIMUM_SIZE));
    }

    /** Creates storage with an explicit unread byte limit. Storage is allocated
     * on the first accepted nonempty append and retained across lifecycle changes.
     * @param bufferSize minimum capacity allocated when data first arrives
     * @param maximumSize maximum unread byte count
     * @throws IllegalArgumentException if initial size is not positive or exceeds maximumSize
     */
    public GXSynchronousMediaBase(final int bufferSize, final int maximumSize) {
        if (bufferSize <= 0 || maximumSize < bufferSize) {
            throw new IllegalArgumentException(Messages.get("InvalidReceiveCapacity"));
        }
        initialSize = bufferSize;
        this.maximumSize = maximumSize;
    }

    /** Starts a new connection, clearing unread data and errors. */
    public final void open() {
        synchronized (sync) {
            ++generation;
            closed = false;
            exception = null;
            start = length = 0;
            process();
        }
    }

    /** Invalidates all pending readers, preserving unread bytes. */
    public final void close() {
        synchronized (sync) {
            closed = true;
            ++generation;
            process();
        }
    }

    /** Clears unread data and invalidates pending readers. */
    public final void resetReceivedSize() {
        synchronized (sync) {
            start = length = 0;
            ++generation;
            process();
        }
    }

    /** Compatibility notification: restart active EOP searches. */
    public final void resetLastPosition() {
        synchronized (sync) {
            for (Pending<?> reader : readers) { Arrays.fill(reader.scanned, 0); }
        }
    }

    /** Compatibility notification; appendData already wakes pending receives. */
    public final void setReceived() {
        synchronized (sync) { process(); }
    }

    /** Returns the monitor used by legacy media to coordinate storage access.
     * @return the buffer monitor used by legacy media */
    public final Object getSync() { return sync; }
    /** Returns the currently recorded transport failure.
     * @return stored transport error */
    public final RuntimeException getException() {
        synchronized (sync) { return exception; }
    }
    /** Records a transport error and wakes readers; null clears the error.
     * @param value transport failure */
    public final void setException(final RuntimeException value) {
        synchronized (sync) { exception = value; process(); }
    }
    /** Returns the optional diagnostic level.
     * @return current trace level */
    public final TraceLevel getTrace() { synchronized (sync) { return trace; } }
    /** Sets the diagnostic level retained for legacy media.
     * @param value trace level */
    public final void setTrace(final TraceLevel value) { synchronized (sync) { trace = value; } }
    /** Returns the number of unread bytes under the storage monitor.
     * @return unread byte count */
    public int getReceivedSize() { synchronized (sync) { return length; } }
    /** Copies unread bytes without consuming them.
     * @return an owned copy of unread bytes */
    public byte[] getReceivedData() {
        synchronized (sync) { return Arrays.copyOfRange(buffer, start, start + length); }
    }

    /** Copies a source range into owned storage and wakes pending receives.
     * Data received while closed is ignored. Exceeding capacity throws without
     * changing stored data.
     * @param data source bytes
     * @param index source offset
     * @param count number of bytes
     * @throws NullPointerException if data is null
     * @throws IndexOutOfBoundsException if the source range is invalid
     * @throws IllegalStateException if unread data would exceed the capacity
     */
    public final void appendData(final byte[] data, final int index, final int count) {
        Objects.requireNonNull(data, "data");
        if (index < 0 || count < 0 || index > data.length - count) {
            throw new IndexOutOfBoundsException(Messages.get("InvalidSourceRange"));
        }
        if (count == 0) { return; }
        synchronized (sync) {
            if (closed) { return; }
            if (count > maximumSize - length) {
                throw new IllegalStateException(Messages.get("ReceiveCapacityExceeded"));
            }
            int required = length + count;
            if (required > buffer.length) {
                int capacity = (int) Math.min(maximumSize,
                        Math.max(initialSize, Math.max((long) required, 2L * buffer.length)));
                byte[] next = new byte[capacity];
                System.arraycopy(buffer, start, next, 0, length);
                buffer = next;
                start = 0;
            } else if (start > buffer.length - required) {
                System.arraycopy(buffer, start, buffer, 0, length);
                start = 0;
            }
            System.arraycopy(data, index, buffer, start + length, count);
            length = required;
            process();
        }
    }

    /** Waits synchronously using the same receive engine.
     * @param <T> byte[] or UTF-8 String
     * @param args receive conditions and accumulated reply
     * Do not call while holding the buffer monitor or on a UI event thread.
     *
     * @return true if packet conditions were met, false on timeout or closure
     * @throws NullPointerException if args is null
     * @throws IllegalArgumentException if receive conditions, timeout or EOP are invalid
     * @throws UnsupportedOperationException if the reply type is unsupported
     * @throws CompletionException if the waiting thread is interrupted; its interrupt flag is restored
     * @throws RuntimeException if a recorded transport failure is delivered
     */
    public final <T> boolean receive(final ReceiveParameters<T> args) {
        CompletableFuture<Boolean> future = receiveAsync(args);
        try {
            return future.get();
        } catch (InterruptedException ex) {
            future.cancel(false);
            Thread.currentThread().interrupt();
            throw new CompletionException(ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException) { throw (RuntimeException) cause; }
            if (cause instanceof Error) { throw (Error) cause; }
            throw new CompletionException(cause);
        }
    }

    /**
     * Receives without blocking a waiting thread. Timeout includes waiting behind
     * other readers. Timeout preserves unread bytes unless AllData returns a
     * partial reply; cancellation always preserves them. Close, open and reset
     * invalidate pending reads (false, no partial reply). Errors fault the future.
     * Peek leaves returned bytes unread. Count is reset only when a reply is returned.
     * Validation errors are thrown before the operation is queued.
     *
     * @param <T> byte[] or UTF-8 String
     * @param args conditions and accumulated reply; exclusively owned until completion
     * @return cancellable future completing with true when packet conditions are
     *         satisfied and false on timeout or lifecycle invalidation; transport
     *         and conversion failures complete exceptionally; cancel preserves bytes

     * @throws NullPointerException if args is null
     * @throws IllegalArgumentException if receive conditions, timeout or EOP are invalid
     * @throws UnsupportedOperationException if the reply type is unsupported
     */
    public final <T> CompletableFuture<Boolean> receiveAsync(final ReceiveParameters<T> args) {
        Objects.requireNonNull(args, "args");
        if (args.getCount() < 0 || args.getWaitTime() < -1) {
            throw new IllegalArgumentException(Messages.get("InvalidReceiveCountOrWait"));
        }
        if (args.getReplyType() != byte[].class && args.getReplyType() != String.class) {
            throw new UnsupportedOperationException(Messages.get("UnsupportedReplyType"));
        }
        byte[][] patterns = patterns(args.getEop());
        if (patterns.length == 0 && args.getCount() == 0 && !args.isAllData()) {
            throw new IllegalArgumentException(Messages.get("ReceiveConditionRequired"));
        }
        Pending<T> pending = new Pending<T>(args, patterns);
        synchronized (sync) {
            pending.connection = generation;
            readers.add(pending);
            if (pending.waitTime > 0) {
                pending.timeout = TIMEOUTS.schedule(() -> {
                    synchronized (sync) { process(); }
                }, pending.waitTime, TimeUnit.MILLISECONDS);
            }
            process();
        }
        return pending.future;
    }

    /**
     * Owns one queued receive and its incremental search state. All mutable
     * operation fields are protected by the enclosing buffer monitor.
     * @param <T> byte-array or String reply type
     */
    private final class Pending<T> {
        /** Caller-owned result destination; must not be changed until completion. */
        private final ReceiveParameters<T> args;
        /** Owned EOP alternatives prepared for this operation. */
        private final byte[][] patterns;
        /** First unscanned offset for each EOP, retaining possible fragment overlap. */
        private final int[] scanned;
        /** Precomputed KMP tables for each EOP alternative. */
        private final int[][] failures;
        /** Snapshot of the minimum requested packet length. */
        private final int count;
        /** Timeout in milliseconds, zero for polling and -1 for indefinite waiting. */
        private final int waitTime;
        /** Whether completion or timeout may return all unread bytes. */
        private final boolean allData;
        /** Whether returned bytes must remain unread. */
        private final boolean peek;
        /** Monotonic start time in nanoseconds, including time in the reader queue. */
        private final long began = System.nanoTime();
        /** Connection generation captured when the operation is queued. */
        private long connection;
        /** Whether a terminal outcome has been selected under the storage monitor. */
        private boolean done;
        /** Scheduled deadline task, or null for a poll or indefinite wait. */
        private ScheduledFuture<?> timeout;
        /** Cancellation-aware result; cancel removes the operation without consuming bytes. */
        private final CompletableFuture<Boolean> future = new CompletableFuture<Boolean>() {
            /** {@inheritDoc} Cancellation does not interrupt transport I/O. */
            @Override public boolean cancel(final boolean mayInterruptIfRunning) {
                synchronized (sync) {
                    if (done) { return false; }
                    done = true;
                    readers.remove(Pending.this);
                    if (timeout != null) { timeout.cancel(false); }
                    process();
                }
                return super.cancel(false);
            }
        };
        /**
         * Captures validated receive conditions and prepares per-pattern searches.
         * @param args result destination and immutable-for-operation conditions
         * @param patterns owned nonempty EOP patterns, or an empty array
         */
        Pending(final ReceiveParameters<T> args, final byte[][] patterns) {
            this.args = args;
            this.patterns = patterns;
            scanned = new int[patterns.length];
            failures = new int[patterns.length][];
            for (int i = 0; i != patterns.length; ++i) {
                failures[i] = failure(patterns[i]);
            }
            count = args.getCount();
            waitTime = args.getWaitTime();
            allData = args.isAllData();
            peek = args.isPeek();
        }
        /**
         * Tests the total timeout against monotonic elapsed time.
         * @return true when the finite deadline has elapsed, including a zero poll
         */
        boolean expired() {
            return waitTime >= 0 && System.nanoTime() - began >= TimeUnit.MILLISECONDS.toNanos(waitTime);
        }
        /**
         * Selects the terminal outcome and dispatches completion outside the
         * storage monitor and deadline thread. Requires the storage monitor.
         * @param result whether receive conditions were satisfied
         * @param error exceptional outcome, or null for normal Boolean completion
         */
        void finish(final boolean result, final Throwable error) {
            done = true;
            if (timeout != null) { timeout.cancel(false); }
            // Never invoke application continuations on the timeout thread or
            // while this thread holds the storage monitor (including legacy locks).
            GXMediaWorkers.COMPLETIONS.execute(() -> {
                if (error == null) {
                    future.complete(result);
                } else {
                    future.completeExceptionally(error);
                }
            });
        }
    }

    // Called with sync held. A pending head owns the reader slot until completion.
    /**
     * Evaluates queued receives while the storage monitor is held. Search,
     * conversion and consumption are atomic. Only the active head may consume
     * bytes; queued timeouts never consume partial replies. Future completions
     * are dispatched separately so user continuations cannot run under this lock.
     */
    private void process() {
        boolean active = true;
        Iterator<Pending<?>> iterator = readers.iterator();
        while (iterator.hasNext()) {
            Pending<?> reader = iterator.next();
            try {
                if (reader.connection != generation || closed) {
                    reader.finish(false, null);
                } else if (exception != null) {
                    reader.finish(false, exception);
                } else if (active) {
                    int packet = findPacket(reader);
                    boolean satisfied = packet >= 0;
                    if (satisfied || (reader.expired() && reader.allData && length != 0)) {
                        if (reader.allData) { packet = length; }
                        byte[] owned = Arrays.copyOfRange(buffer, start, start + packet);
                        Object converted = convertReply(owned, reader.args);
                        if (!reader.peek) {
                            start += packet;
                            length -= packet;
                            if (length == 0) { start = 0; }
                        }
                        reader.args.setReply(converted);
                        reader.args.setCount(0);
                        reader.finish(satisfied, null);
                    } else if (reader.expired()) {
                        reader.finish(false, null);
                    }
                } else if (reader.expired()) {
                    reader.finish(false, null);
                }
            } catch (RuntimeException ex) {
                reader.finish(false, ex);
            }
            if (reader.done) { iterator.remove(); }
            else { active = false; }
        }
    }

    /**
     * Searches unread data for the active reader, preserving EOP overlap between
     * fragments and selecting the earliest valid end among alternative patterns.
     * Requires the storage monitor and exclusive reader ownership.
     * @param reader operation whose immutable conditions determine the search
     * @return packet length including EOP, or -1 if conditions are not met
     */
    private int findPacket(final Pending<?> reader) {
        if (reader.patterns.length == 0) {
            int needed = Math.max(1, reader.count);
            return length >= needed ? needed : -1;
        }
        int packet = -1;
        for (int i = 0; i != reader.patterns.length; ++i) {
            byte[] pattern = reader.patterns[i];
            int from = Math.max(reader.scanned[i], Math.max(0, reader.count - pattern.length));
            int match = search(buffer, pattern, start + from, start + length, reader.failures[i]);
            if (match >= 0) {
                int end = match - start + pattern.length;
                if (packet < 0 || end < packet) { packet = end; }
            }
            reader.scanned[i] = Math.max(0, length - pattern.length + 1);
        }
        return packet;
    }

    /**
     * Converts an owned packet and appends it to the accumulated reply before
     * storage is consumed. UTF-8 is decoded independently for each returned packet.
     * @param bytes owned packet bytes
     * @param args validated reply type and previous accumulated reply
     * @return new byte array or String containing the accumulated reply
     * @throws ClassCastException if a caller supplied an incompatible previous reply
     * @throws ArithmeticException if the accumulated array length overflows
     */
    private static Object convertReply(final byte[] bytes, final ReceiveParameters<?> args) {
        Object previous = args.getReply();
        if (args.getReplyType() == String.class) {
            return (previous == null ? "" : (String) previous) + new String(bytes, StandardCharsets.UTF_8);
        }
        if (previous == null) { return bytes; }
        byte[] old = (byte[]) previous;
        byte[] result = Arrays.copyOf(old, Math.addExact(old.length, bytes.length));
        System.arraycopy(bytes, 0, result, old.length, bytes.length);
        return result;
    }

    /**
     * Copies an EOP or its alternatives into nonempty owned byte patterns.
     * @param eop one supported value, an Object array of alternatives, or null
     * @return owned patterns, or an empty array when no EOP is specified
     * @throws IllegalArgumentException if an alternative is empty or unsupported
     */
    private static byte[][] patterns(final Object eop) {
        if (eop == null) { return new byte[0][]; }
        Object[] alternatives = eop instanceof Object[] ? (Object[]) eop : new Object[] {eop};
        byte[][] result = new byte[alternatives.length][];
        for (int i = 0; i != result.length; ++i) {
            byte[] bytes = getAsByteArray(alternatives[i]);
            if (bytes.length == 0) { throw new IllegalArgumentException(Messages.get("EmptyEopPattern")); }
            result[i] = bytes.clone();
        }
        return result;
    }

    /** Converts supported values to bytes. Strings use UTF-8, numbers big endian.
     * @param value source value
     * @return bytes (byte[] input is returned directly)
     * @throws IllegalArgumentException if value has an unsupported type
     */
    public static byte[] getAsByteArray(final Object value) {
        if (value == null) { return new byte[0]; }
        if (value instanceof byte[]) { return (byte[]) value; }
        if (value instanceof Byte) { return new byte[] {(Byte) value}; }
        if (value instanceof Character) { return new byte[] {(byte) ((Character) value).charValue()}; }
        if (value instanceof Short) { return ByteBuffer.allocate(2).putShort((Short) value).array(); }
        if (value instanceof Integer) { return ByteBuffer.allocate(4).putInt((Integer) value).array(); }
        if (value instanceof String) { return ((String) value).getBytes(StandardCharsets.UTF_8); }
        throw new IllegalArgumentException(Messages.get("UnknownDataType", value.getClass().getName()));
    }

    /** Converts a byte array using legacy helper types.
     * @param value bytes
     * @param type target type
     * @param readBytes receives number of converted bytes
     * @return converted value
     * @throws NullPointerException if value or readBytes is null
     * @throws IllegalArgumentException if the requested type is unsupported
     * @throws java.nio.BufferUnderflowException if numeric input has too few bytes
     * @throws IndexOutOfBoundsException if readBytes has no element
     */
    public static Object byteArrayToObject(final byte[] value, final Type type, final int[] readBytes) {
        if (type == byte[].class) { readBytes[0] = value.length; return value; }
        if (type == String.class) {
            readBytes[0] = value.length;
            return new String(value, StandardCharsets.UTF_8);
        }
        ByteBuffer source = ByteBuffer.wrap(value);
        if (type == Byte.class) { readBytes[0] = 1; return source.get(); }
        if (type == Character.class) { readBytes[0] = 1; return Character.valueOf((char) source.get()); }
        if (type == Short.class) { readBytes[0] = 2; return source.getShort(); }
        if (type == Integer.class) { readBytes[0] = 4; return source.getInt(); }
        if (type == Long.class) { readBytes[0] = 8; return source.getLong(); }
        throw new IllegalArgumentException(Messages.get("InvalidObjectType"));
    }

    /** Finds a byte pattern. Count is the exclusive end offset (legacy contract).
     * @param data source bytes
     * @param pattern nonempty pattern
     * @param index first search offset
     * @param count exclusive end offset
     * @return first match offset or -1
     * @throws NullPointerException if data or pattern is null
     * @throws IllegalArgumentException if pattern is empty
     * @throws IndexOutOfBoundsException if a source offset is invalid
     */
    public static int indexOf(final byte[] data, final byte[] pattern, final int index, final int count) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(pattern, "pattern");
        if (pattern.length == 0) { throw new IllegalArgumentException(Messages.get("EmptySearchPattern")); }
        if (index < 0 || count < 0 || count > data.length) {
            throw new IndexOutOfBoundsException(Messages.get("InvalidSearchRange"));
        }
        return search(data, pattern, index, count, failure(pattern));
    }

    /**
     * Builds a KMP prefix table once for a nonempty receive pattern.
     * @param pattern nonempty bytes to match
     * @return prefix table, or null for a single-byte pattern needing no fallback
     */
    private static int[] failure(final byte[] pattern) {
        if (pattern.length == 1) { return null; }
        int[] result = new int[pattern.length];
        int matched = 0;
        for (int i = 1; i < pattern.length; ++i) {
            while (matched > 0 && pattern[matched] != pattern[i]) {
                matched = result[matched - 1];
            }
            if (pattern[matched] == pattern[i]) { ++matched; }
            result[i] = matched;
        }
        return result;
    }

    /**
     * Searches a validated range using a precomputed KMP table.
     * @param data source storage
     * @param pattern nonempty terminator to find
     * @param from first source offset to inspect, possibly beyond end
     * @param end exclusive source end offset
     * @param failure prefix table, or null for a single-byte pattern
     * @return first match offset, or -1 if the pattern does not occur
     */
    private static int search(final byte[] data, final byte[] pattern, final int from,
            final int end, final int[] failure) {
        int matched = 0;
        for (int i = from; i < end; ++i) {
            while (matched > 0 && pattern[matched] != data[i]) {
                matched = failure[matched - 1];
            }
            if (pattern[matched] == data[i]) { ++matched; }
            if (matched == pattern.length) { return i - pattern.length + 1; }
        }
        return -1;
    }
}
