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

package gurux.common.enums;

/**
 * Defines trace output verbosity levels.
 * 
 * @author Gurux Ltd.
 */
public enum TraceLevel {
    /**
        * Disables all tracing and debugging output.
     */
    OFF,

    /**
    * Outputs error messages only.
     */
    ERROR,

    /**
    * Outputs warning and error messages.
     */
    WARNING,

    /**
    * Outputs informational, warning, and error messages.
     */
    INFO,

    /**
     * Outputs all available tracing, including verbose debug messages.
     */
    VERBOSE;
}