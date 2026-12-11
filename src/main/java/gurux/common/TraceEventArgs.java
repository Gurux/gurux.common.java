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

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.logging.Level;
import java.util.logging.Logger;

import gurux.common.enums.TraceTypes;

/**
 * Describes media trace output. Data and dates are retained by reference except
 * when the byte-range constructor copies its input. Callers coordinate access.
 * 
 * @author Gurux Ltd.
 */
public class TraceEventArgs {
    /**
     * Time stamp when data is send or received.
     */
    private java.util.Date timestamp = new java.util.Date(0);
    /**
     * Trace type.
     */
    private TraceTypes traceType;
    /**
     * Send or received data.
     */
    private Object traceData;

    /**
     * Creates a trace event with the current time and supplied data reference.
     * 
     * @param type
     *             Trace type.
     * @param data
     *             Send or received data.
     */
    public TraceEventArgs(final TraceTypes type, final Object data) {
        setTimestamp(new java.util.Date());
        setType(type);
        setData(data);
    }

    /**
     * Creates a trace event with the current time and a copy of a byte range.
     * 
     * @param type
     *               Trace type.
     * @param data
     *               Send or received data.
     * @param index
     *               Index where data copy is started.
     * @param length
     *               How many bytes are included to data.
     * @throws NullPointerException if data is null.
     * @throws NegativeArraySizeException if length is negative.
     * @throws IndexOutOfBoundsException if the range lies outside data.
     */
    public TraceEventArgs(final TraceTypes type, final byte[] data,
            final int index, final int length) {
        setTimestamp(new java.util.Date());
        setType(type);
        byte[] tmp = new byte[length];
        System.arraycopy(data, index, tmp, 0, length);
        setData(tmp);
    }

    /**
     * Get time stamp.
     * 
     * @return Time stamp.
     */
    public final java.util.Date getTimestamp() {
        return timestamp;
    }

    /**
     * Set time stamp.
     * 
     * @param value
     *              new time stamp.
     */
    public final void setTimestamp(final java.util.Date value) {
        timestamp = value;
    }

    /**
     * Get is data send or received and type of trace.
     * 
     * @return Trace type.
     */
    public final TraceTypes getType() {
        return traceType;
    }

    /**
     * Set is data send or received and type of trace.
     * 
     * @param value
     *              Trace type.
     */
    public final void setType(final TraceTypes value) {
        traceType = value;
    }

    /**
     * Get received or send data.
     * 
     * @return Sent or received data.
     */
    public final Object getData() {
        return traceData;
    }

    /**
     * Set received or send data.
     * 
     * @param value
     *              Sent or received data.
     */
    public final void setData(final Object value) {
        traceData = value;
    }

    /**
     * Convert data to string.
     * 
     * @param ascii
     *              Is content get as ASCII or hex string.
     * @return Content of data as string.
     */
    public final String dataToString(final boolean ascii) {
        if (getData() == null) {
            return "";
        }
        if (getData() instanceof byte[]) {
            byte[] bytes = (byte[]) getData();
            if (ascii) {
                try {
                    return new String(bytes, "ASCII");
                } catch (Exception ex) {
                    Logger.getLogger(TraceEventArgs.class.getName())
                            .log(Level.SEVERE, null, ex);
                }
            }
            return GXCommon.bytesToHex(bytes);
        }
        return String.valueOf(getData());
    }

    /**
     * Formats the timestamp, trace type, and hexadecimal trace data.
     * @return Formatted event description.
     * @throws NullPointerException if the timestamp or trace type is null.
     */
    @Override
    public final String toString() {
        DateFormat df = new SimpleDateFormat("HH:mm:ss");
        return df.format(getTimestamp()) + "\t" + getType().toString() + "\t"
                + dataToString(false);
    }
}