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
 * Internal JNI bindings for native serial-port operations.
 * <p>
 * Callers must load a compatible native library before invoking these methods,
 * own the returned handles, and coordinate access and closure of each port.
 * Reads and writes can block according to the native timeout implementation.
 * Native implementations determine platform-specific errors and concurrency
 * guarantees. This class is intended for Gurux media implementations.
 * Original method names are the recommended JNI API and are not deprecated.
 * Boolean-name aliases remain available as Java wrappers for compatibility.
 * </p>
 *
 * @author Gurux Ltd.
 */
public final class NativeCode {

        /**
         * Prevents construction of this static JNI utility class.
         */
        private NativeCode() {

        }

        /**
         * Returns available serial ports.
         *
         * @return Collection of available serial port names.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native String[] getPortNames();

        /**
         * Open serial port.
         *
         * @param port
         *                Name of serial port.
         * @param closing
         *                Output array receiving the native close-event handle; keep
         *                it for subsequent read and close operations.
         * @return Serial port handle.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int openSerialPort(String port, long[] closing);

        /**
         * Close serial port.
         *
         * @param hComPort
         *                 Handle to the serial port to close.
         * @param closing
         *                 Handle to the event that is used when connection to the
         *                 serial
         *                 port is closed.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void closeSerialPort(long hComPort, long closing);

        /**
         * Get baud rate.
         *
         * @param hComPort
         *                 Handle to the serial port
         * @return Current baud rate.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int getBaudRate(long hComPort);

        /**
         * Set baud rate.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 Baud rate.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setBaudRate(long hComPort, int value);

        /**
         * Get data bits.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Amount of data bits.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int getDataBits(long hComPort);

        /**
         * Set amount of data bits.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 Amount of data bits.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setDataBits(long hComPort, int value);

        /**
         * Get parity.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Parity.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int getParity(long hComPort);

        /**
         * Set parity.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 parity.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setParity(long hComPort, int value);

        /**
         * Get stop bits.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Amount of stop bits.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int getStopBits(long hComPort);

        /**
         * Set stop bits.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 Amount of stop bits.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setStopBits(long hComPort, int value);

        /**
         * Get break state.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Is serial port in break state.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native boolean getBreakState(long hComPort);

        /**
         * Set break state.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 Is serial port in break state.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setBreakState(long hComPort, boolean value);

        /**
         * Get Request To Send state.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return True if RTS is set.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native boolean getRtsEnable(long hComPort);

        /**
         * Set Request To Send state.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 Is RTS set.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setRtsEnable(long hComPort, boolean value);

        /**
         * Is Data Terminal ready set.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return True, if DTR is set.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native boolean getDtrEnable(long hComPort);

        /**
         * Is Data Terminal ready set.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 True, if DTR is set.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setDtrEnable(long hComPort, boolean value);

        /**
         * Gets the Data Set Ready holding flag.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return True, if DSR holding is set.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native boolean getDsrHolding(long hComPort);

        /**
         * Returns amount of bytes to read.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Amount of bytes to read.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int getBytesToRead(long hComPort);

        /**
         * Returns amount of bytes to write.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Amount of bytes to write.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int getBytesToWrite(long hComPort);

        /**
         * Read data from serial port to the buffer.
         *
         * @param hComPort
         *                    Handle to the serial port.
         * @param readTimeout
         *                    Native read timeout passed unchanged to the platform binding.
         * @param closing
         *                    Handle to the event that is used when connection to the
         *                    serial
         *                    port is closed.
         * @return Bytes returned by the native read operation.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native byte[] read(long hComPort, int readTimeout,
                        long closing);

        /**
         * Write data to the serial port.
         *
         * @param hComPort
         *                     Handle to the serial port.
         * @param data
         *                     Data to write.
         * @param writeTimeout
         *                     Native write timeout passed unchanged to the platform binding.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void write(long hComPort, byte[] data,
                        int writeTimeout);

        /**
         * Returns Clear To Send holding flag.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return State of CTS.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native boolean getCtsHolding(long hComPort);

        /**
         * Gets the state of the Carrier Detect line for the port.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Whether the carrier-detect line is asserted.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native boolean getCDHolding(long hComPort);

        /**
         * Gets the handshaking protocol for serial port transmission of data.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @return Handshake.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native int getHandshake(long hComPort);

        /**
         * Sets the handshaking protocol for serial port transmission of data.
         *
         * @param hComPort
         *                 Handle to the serial port.
         * @param value
         *                 Handshake.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static native void setHandshake(long hComPort, int value);

        /**
         * Gets whether the port is in the break state.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @return Whether the break state is active.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static boolean isBreakState(final long serialPortHandle) {
                return getBreakState(serialPortHandle);
        }
        /**
         * Gets whether Request To Send (RTS) is enabled.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @return Whether RTS is enabled.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static boolean isRtsEnabled(final long serialPortHandle) {
                return getRtsEnable(serialPortHandle);
        }
        /**
         * Gets whether Data Terminal Ready (DTR) is enabled.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @return Whether DTR is enabled.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static boolean isDtrEnabled(final long serialPortHandle) {
                return getDtrEnable(serialPortHandle);
        }

        /**
         * Gets the Data Set Ready (DSR) holding flag.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @return Whether DSR holding is set.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static boolean isDsrHolding(final long serialPortHandle) {
                return getDsrHolding(serialPortHandle);
        }

        /**
         * Gets the Clear To Send (CTS) holding flag.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @return Whether CTS holding is set.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static boolean isCtsHolding(final long serialPortHandle) {
                return getCtsHolding(serialPortHandle);
        }

        /**
         * Gets the Carrier Detect (CD) line state.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @return Whether the carrier-detect line is asserted.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static boolean isCdHolding(final long serialPortHandle) {
                return getCDHolding(serialPortHandle);
        }

        /**
         * Sets whether Request To Send (RTS) is enabled.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @param enabled Whether to enable the line.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static void setRtsEnabled(final long serialPortHandle, final boolean enabled) {
                setRtsEnable(serialPortHandle, enabled);
        }

        /**
         * Sets whether Data Terminal Ready (DTR) is enabled.
         *
         * @param serialPortHandle Handle of the open serial port.
         * @param enabled Whether to enable the line.
         * @throws UnsatisfiedLinkError
         *         If the compatible native library or binding is unavailable.
         */
        public static void setDtrEnabled(final long serialPortHandle, final boolean enabled) {
                setDtrEnable(serialPortHandle, enabled);
        }

}
