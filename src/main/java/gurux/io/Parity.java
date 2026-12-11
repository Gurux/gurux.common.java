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
 * Specifies parity modes for serial communication.
 * <p>
 * Parity adds an optional error-checking bit to each transmitted character.
 * </p>
 *
 * @author Gurux Ltd.
 */
public enum Parity {
    /**
     * No parity bit is used.
     */
    NONE,
    /**
     * The parity bit is set so that the total number of set bits is odd.
     */
    ODD,
    /**
     * The parity bit is set so that the total number of set bits is even.
     */
    EVEN,
    /**
     * The parity bit is always set to {@code 1}.
     */
    MARK,
    /**
     * The parity bit is always set to {@code 0}.
     */
    SPACE;
}
