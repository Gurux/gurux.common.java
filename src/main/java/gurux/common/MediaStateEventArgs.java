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

import gurux.common.enums.MediaState;

/**
 * An argument class for media state changed event.
 * 
 * @author Gurux Ltd.
 */
public class MediaStateEventArgs {
    /**
     * Media state.
     */
    private MediaState state;
    /**
     * Is connection accepted.
     */
    private boolean accept;

    /**
     * Creates an event with no state and acceptance enabled.
     */
    public MediaStateEventArgs() {
        setAccept(true);
    }

    /**
     * Creates an event for the supplied state with acceptance initially false.
     * 
     * @param mediaState
     *            New media state.
     */
    public MediaStateEventArgs(final MediaState mediaState) {
        super();
        setState(mediaState);
    }

    /**
     * State information from media state.
     * 
     * @return Media state.
     */
    public final MediaState getState() {
        return state;
    }

    /**
     * State information from media state.
     * 
     * @param value
     *            Media state.
     */
    public final void setState(final MediaState value) {
        state = value;
    }

    /**
     * Reports whether the connection is accepted.
     * 
     * @return True if the connection is accepted.
     */
    public final boolean isAccept() {
        return accept;
    }

    /**
     * Set is media connection accepted.
     * 
     * @param value
     *            Is connection accepted.
     */
    public final void setAccept(final boolean value) {
        accept = value;
    }
}