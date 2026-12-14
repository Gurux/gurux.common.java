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

import gurux.common.enums.TraceLevel;

/**
 * Common interface for all Media components.
 * <p>
 * Using this interface GXCommunication library enables communication with
 * different medias.
 * </p>
 * 
 * @author Gurux Ltd.
 */
public interface IGXMedia {

    /**
     * Start to listen media events.
     * 
     * @param listener
     *            Listener class.
     */
    void addListener(IGXMediaListener listener);

    /**
     * Stop to listen media events.
     * 
     * @param listener
     *            Listener class.
     */
    void removeListener(IGXMediaListener listener);

    /**
     * Copies the content of the media to target media.
     * 
     * @param target
     *            Target media.
     */
    void copy(Object target);

    /**
     * Returns name of the media. Media name is used to identify media
     * connection, so two different media connection can not return same media
     * name.
     * 
     * @return Media name.
     */
    String getName();

    /**
     * Trace level of the IGXMedia.
     * 
     * @return Trace level.
     * @see IGXMediaListener#onTrace
     */
    TraceLevel getTrace();

    /**
     * Set new trace level.
     * 
     * @param value
     *            Trace level.
     */
    void setTrace(TraceLevel value);

    /**
     * Opens the media.
     * 
     * @throws Exception
     *             Occurred exception.
     */
    void open() throws Exception;

    /**
     * Checks if the connection is established.
     * 
     * @return True, if the connection is established.
     */
    boolean isOpen();

    /**
     * Closes the active connection.
     * 
     * @see IGXMedia#open open
     */
    void close();

    /**
     * Sends data asynchronously. No reply from the receiver, whether or not the
     * operation was successful, is expected.
     * 
     * @param data
     *            Data to send to the device.
     * @param receiver
     *            Media depend information of the receiver (optional).
     * @throws Exception
     *             Occurred exception.
     * @see IGXMedia#receive receive
     */
    void send(Object data, String receiver) throws Exception;

    /**
     * Returns media type as a string.
     * 
     * @return Type of the media.
     */
    String getMediaType();

    /**
     * Get media settings.
     * 
     * @return Media settings as a XML string.
     */
    String getSettings();

    /**
     * Set media settings.
     * 
     * @param value
     *            Media settings as a XML string.
     */
    void setSettings(String value);

    /**
     * Acquires a legacy monitor for buffered replies. Leaving a synchronized
     * block does not close the token. On asynchronous media prefer
     * {@link IGXAsyncMedia#beginSynchronous()} with try-with-resources.
     *
     * @return legacy monitor, explicitly closeable on {@link GXMediaBase}
     */
    Object getSynchronous();

    /**
     * Checks whether buffered synchronous mode is active. Media implementations
     * implement this original accessor to report their current buffering state.
     * 
     * @return true when synchronous mode is active
     */
    boolean getIsSynchronous();

    /**
     * Returns the synchronous state through the original accessor.
     *
     * @return the state reported by {@link #getIsSynchronous()}
     */
    default boolean isSynchronous() {
        return getIsSynchronous();
    }

    /**
     * Waits for more reply data After SendSync if whole packet is not received
     * yet.
     * 
     * @param <T>
     *            Media type.
     * @param args
     *            Receive data arguments.
     * @return True, if the send operation was successful.
     * @see IGXMedia#send send
     * @see IGXMedia#isSynchronous isSynchronous
     */
    <T> boolean receive(ReceiveParameters<T> args);

    /**
     * Resets synchronous buffer.
     */
    void resetSynchronousBuffer();

    /**
     * Sent byte count.
     * 
     * @return Bytes sent.
     * @see IGXMedia#getBytesReceived() getBytesReceived()
     * @see IGXMedia#resetByteCounters() resetByteCounters()
     */
    long getBytesSent();

    /**
     * Received byte count.
     * 
     * @return Bytes received.
     * @see IGXMedia#getBytesSent() getBytesSent()
     * @see IGXMedia#resetByteCounters() resetByteCounters()
     */
    long getBytesReceived();

    /**
     * Resets BytesReceived and BytesSent counters.
     * 
     * @see IGXMedia#getBytesSent() getBytesSent()
     * @see IGXMedia#getBytesReceived() getBytesReceived()
     */
    void resetByteCounters();

    /**
     * Validate Media settings for connection open. Returns table of media
     * properties that must be set before media is valid to open.
     */
    void validate();

    /**
     * Get used end of packet.
     * 
     * @return Used end of packet.
     */
    Object getEop();

    /**
     * Set End of packet.
     * 
     * @param value
     *            Used end of packet.
     */
    void setEop(Object value);

    /**
     * Get visible controls on the properties dialog.
     * 
     * @return Visible controls.
     */
    int getConfigurableSettings();

    /**
     * Set visible controls on the properties dialog.
     * 
     * @param value
     *            Visible controls.
     */
    void setConfigurableSettings(int value);

    /**
     * Shows the media Properties dialog.
     * 
     * @param parent
     *            Parent window.
     * @return Returns true if user has accepted changes.
     */
    boolean properties(javax.swing.JFrame parent);
}
