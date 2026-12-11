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
 * Argument class for IGXMedia data received events.
 */
public class ReceiveEventArgs {
    /**
     * Received data.
     */
    private Object receivedData;
    /**
     * Sender information.
     */
    private String senderInformation;

    /**
     * Creates an event without data or sender information.
     */
    public ReceiveEventArgs() {

    }

    /**
     * Creates an event retaining the data and sender information.
     * 
     * @param data
     *                   Received data.
     * @param senderInfo
     *                   Sender information.
     */
    public ReceiveEventArgs(final Object data, final String senderInfo) {
        setData(data);
        setSenderInfo(senderInfo);
    }

    /**
     * Get received data from the device.
     * 
     * @return Received data.
     */
    public final Object getData() {
        return receivedData;
    }

    /**
     * Set received data from the device.
     * 
     * @param value
     *              Received data.
     */
    public final void setData(final Object value) {
        receivedData = value;
    }

    /**
     * Get media depend sender information. Example sender's TCP/IP address.
     * 
     * @return Media depend sender information.
     */
    public final String getSenderInfo() {
        return senderInformation;
    }

    /**
     * Set media depend sender information. Example sender's TCP/IP address.
     * 
     * @param value
     *              Media depend sender information.
     */
    public final void setSenderInfo(final String value) {
        senderInformation = value;
    }

    /**
     * Formats the sender and data, using hexadecimal for bytes.
     * @return Formatted event description.
     */
    @Override
    public final String toString() {
        if (receivedData instanceof byte[]) {
            return senderInformation + ":"
                    + GXCommon.bytesToHex((byte[]) receivedData);
        }
        return senderInformation + ":" + String.valueOf(receivedData);
    }
}