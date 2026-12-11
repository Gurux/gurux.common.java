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
 * Retains a shared media ownership counter until finalization. The caller owns
 * the array and coordinates concurrent access. Finalization timing is unspecified.
 * 
 * @author Gurux Ltd.
 */
public class GXSync {
    /**
     * Synchronize count.
     */
    private int[] count;

    /**
     * Retains the supplied counter and increments its first element.
     * 
     * @param value
     *              Shared owner counter containing at least one element.
     * @throws NullPointerException if value is null.
     * @throws ArrayIndexOutOfBoundsException if value is empty.
     */
    public GXSync(final int[] value) {
        count = value;
        ++count[0];
    }

    /**
     * Decrements the shared ownership counter during finalization.
     *
     * @throws Throwable if superclass finalization fails.
     */
    @Override
    protected final void finalize() throws Throwable {
        --count[0];
        super.finalize(); // not necessary if extending Object.
    }
}
