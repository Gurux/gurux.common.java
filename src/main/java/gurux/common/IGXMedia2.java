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
 * Common interface for all Media components.
 * <p>
 * Using this interface GXCommunication library enables communication with
 * different medias.
 * </p>
 * 
 * @author Gurux Ltd.
 */
public interface IGXMedia2 extends IGXMedia {
    /**
     * Gets the delay before received data is handled.
     *
     * @return How long data from the media is waited before received data is
     *         handled.
     */
    int getReceiveDelay();

    /**
     * Sets the delay before received data is handled.
     *
     * @param value
     *              How long data from the media is waited before received data is
     *              handled.
     */
    void setReceiveDelay(int value);

    /**
     * Gets the wait time for asynchronous messages.
     *
     * @return Wait time for asynchronous messages.
     */
    int getAsyncWaitTime();

    /**
     * Sets the wait time for asynchronous messages.
     *
     * @param value
     *              Wait time for asynchronous messages.
     */
    void setAsyncWaitTime(int value);

    /**
     * Gets the implementation-specific asynchronous message wait handle.
     *
     * @return Wait handle for asynchronous messages. It's null if asynchronous
     *         messages is not used.
     */
    Object getAsyncWaitHandle();
}
