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

package gurux.io;

/**
 * Specifies flow-control protocol options for serial communication.
 *
 * @author Gurux Ltd.
 */
public enum Handshake {
    /**
     * No flow control is used.
     */
    NONE,

    /**
     * Uses XON/XOFF software flow control.
     * <p>
     * XOFF is sent to pause transmission and XON is sent to resume it.
     * </p>
     */
    XON_XOFF,

    /**
     * Uses Request-to-Send (RTS) hardware flow control.
     */
    REQUEST_TO_SEND,

    /**
     * Uses both RTS hardware flow control and XON/XOFF software flow control.
     */
    REQUEST_TO_SEND_XON_XOFF
}
