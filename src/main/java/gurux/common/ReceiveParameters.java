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


/**
 * Mutable receive conditions and reply storage for synchronous or asynchronous
 * reads. Each pending operation must own its parameters exclusively; do not
 * modify or reuse an instance until completion. Replies accumulate across
 * operations unless explicitly cleared. The shared buffer supports byte arrays
 * and UTF-8 strings.
 * 
 * @see GXSynchronousMediaBase
 * @see IGXAsyncMedia
 * @author Gurux Ltd.
 * @param <T>
 *            Data type.
 */
public class ReceiveParameters<T> {
    /**
     * Maximum wait in milliseconds; zero polls and -1 waits indefinitely.
     */
    private int waitTime;

    /**
     * Whether completion or an active timeout returns all unread bytes.
     */
    private boolean allData;
    /**
     * Accumulated reply, or null before data is returned.
     */
    private T reply;
    /**
     * Whether returned bytes remain unread in the buffer.
     */
    private boolean peek;
    /**
     * End of packet waited for.
     */
    private Object eop;
    /**
     * Requested count, also the minimum packet length when EOP is set.
     */
    private int count;
    /**
     * Runtime reply type used to convert received bytes.
     */
    private Type replyType;

    /**
     * Creates receive conditions with an indefinite wait and no packet
     * condition.
     * 
     * @param type
     *            Runtime reply type used to convert received bytes.
     */
    public ReceiveParameters(final Type type) {
        replyType = type;
        setPeek(false);
        setWaitTime(-1);
    }

    /**
     * Checks whether received bytes remain available in the receive buffer.
     * 
     * @return true to inspect bytes without consuming them
     */
    public final boolean isPeek() {
        return peek;
    }

    /**
     * Set that bytes are read from the buffer without removing.
     * 
     * @param value
     *            True, if bytes are not remove from the buffer.
     */
    public final void setPeek(final boolean value) {
        peek = value;
    }

    /**
     * The end of packet (EOP) waited for. The EOP can, for example be a single
     * byte ('0xA1'), a string ("OK") or an array of bytes. An Object[]
     * specifies alternative terminators; the earliest matching end at or beyond
     * Count completes the packet. Strings use UTF-8.
     * 
     * @return end of packet.
     */
    public final Object getEop() {
        return eop;
    }

    /**
     * The end of packet (EOP) waited for.
     * 
     * @param value
     *            End of packet.
     */
    public final void setEop(final Object value) {
        eop = value;
    }

    /**
     * Requested reply length without EOP, or minimum packet length including
     * EOP. A receive that returns data resets this value to zero; configure it
     * again before reusing these parameters for another count-based receive.
     * 
     * @return Nonnegative byte count; zero requires EOP or all-data mode.
     */
    public final int getCount() {
        return count;
    }

    /**
     * Requested reply length without EOP, or minimum packet length including
     * EOP. A receive that returns data resets this value to zero; configure it
     * again before reusing these parameters for another count-based receive.
     * 
     * @param value
     *            Nonnegative byte count; zero requires EOP or all-data mode.
     * @throws IllegalArgumentException
     *             if value is negative
     */
    public final void setCount(final int value) {
        if (value < 0) {
            throw new IllegalArgumentException(Messages.get("InvalidCount"));
        }
        count = value;
    }

    /**
     * Maximum time, in milliseconds, to wait for reply data, including time
     * queued behind another receiver. Zero polls without waiting; -1 (default)
     * waits indefinitely. Values below -1 are invalid.
     * 
     * @return Maximum wait time.
     */
    public final int getWaitTime() {
        return waitTime;
    }

    /**
     * Maximum time, in milliseconds, to wait for reply data, including time
     * queued behind another receiver. Zero polls without waiting; -1 (default)
     * waits indefinitely. Values below -1 are invalid.
     * 
     * @param value
     *            Maximum wait time.
     */
    public final void setWaitTime(final int value) {
        waitTime = value;
    }

    /**
     * Checks whether all buffered data can be returned, including a partial
     * reply when the receive times out.
     * 
     * @return true to return all available reply data
     */
    public final boolean isAllData() {
        return allData;
    }

    /**
     * Whether all unread bytes are returned when a condition is met, or as a
     * partial reply when the active receive times out. A partial timeout
     * returns false. Peek still prevents consumption; cancellation preserves
     * unread bytes.
     * 
     * @param value
     *            Is all data read from the buffer.
     */
    public final void setAllData(final boolean value) {
        allData = value;
    }

    /**
     * Returns the accumulated reply, including any previous reply supplied by
     * the caller.
     * 
     * @return Accumulated reply, or null before data is returned.
     */
    public final T getReply() {
        return reply;
    }

    /**
     * Sets or clears the accumulated reply. Pass null before an independent
     * exchange. The value must match the runtime reply type; the receive engine
     * validates conversion before consuming unread bytes.
     * 
     * @param value
     *            Accumulated reply, or null before data is returned.
     */
    @SuppressWarnings("unchecked")
    public final void setReply(final Object value) {
        reply = (T) value;
    }

    /**
     * Get reply data type.
     * 
     * @return Reply data type. Example String or byte array.
     */
    public final Type getReplyType() {
        return replyType;
    }
}
