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

/**
 * Auto reset event is used to wait until there is new data received from the
 * media. A successful wait consumes the signal. Interruption returns false
 * without restoring the interrupt flag. Signaling and waiting share a monitor.
 * 
 * @author Gurux Ltd.
 *
 */
public class AutoResetEvent {
    /**
     * Monitor is used for synchronize class.
     */
    private final Object monitor = new Object();

    /**
     * Is new data received.
     */
    private volatile boolean isOpen = false;

    /**
     * Constructor.
     * 
     * @param open
     *             Is current state set.
     */
    public AutoResetEvent(final boolean open) {
        isOpen = open;
    }

    /**
     * Wait until event occurs.
     * 
     * @return True when signaled; false if interrupted.
     */
    public final boolean waitOne() {
        synchronized (monitor) {
            while (!isOpen) {
                try {
                    monitor.wait();
                } catch (InterruptedException ex) {
                    return false;
                }
            }
            isOpen = false;
            return true;
        }
    }

    /**
     * Wait until event occurs.
     * 
     * @param timeout
     *                Wait time in milliseconds; zero waits without a time limit.
     * @return True when signaled before the elapsed timeout check; false on timeout or interruption.
     * @throws IllegalArgumentException if timeout is negative and waiting is required.
     */
    public final boolean waitOne(final long timeout) {
        synchronized (monitor) {
            boolean ret = true;
            long t = System.currentTimeMillis();
            while (!isOpen) {
                try {
                    monitor.wait(timeout);
                } catch (InterruptedException ex) {
                    return false;
                }
                // Check for timeout
                if (System.currentTimeMillis() - t >= timeout) {
                    ret = false;
                    break;
                }
            }
            isOpen = false;
            return ret;
        }
    }

    /**
     * Set synchronized object value.
     */
    public final void set() {
        synchronized (monitor) {
            isOpen = true;
            monitor.notify();
        }
    }

    /**
     * Reset synchronized object value.
     */
    public final void reset() {
        isOpen = false;
    }
}