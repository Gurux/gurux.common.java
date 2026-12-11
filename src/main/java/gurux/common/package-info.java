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

/**
 * Provides shared utility classes and media-related interfaces for Gurux
 * components. {@link gurux.common.Messages} formats localized messages for Common
 * and component-owned resource bundles. {@link gurux.common.IGXMedia} describes concrete transports;
 * {@link gurux.common.IGXAsyncMedia} adds an optional asynchronous contract.
 * {@link gurux.common.GXSynchronousMediaBase} owns one connection's receive bytes
 * and assembles packets using {@link gurux.common.ReceiveParameters}.
 *
 * <p>Common does not open a transport. Applications must supply an implementation
 * and serialize complete protocol exchanges sharing a connection. Buffer receive
 * operations support byte-array and UTF-8 string replies. Mutable receive
 * parameters must belong exclusively to one pending operation.</p>
 *
 * @since 1.0
 */
package gurux.common;
