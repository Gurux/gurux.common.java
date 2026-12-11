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
 * This class is used to save command line parameters.
 */
public class GXCmdParameter {
    /** Creates an empty option without a missing-value indication. */
    public GXCmdParameter() {
    }

    /**
     * Command line parameter tag.
     */
    private char tag;

    /**
     * Command line parameter value.
     */
    private String parameter;

    /**
     * Parameter is missing.
     */
    private boolean missing;

    /**
     * Gets the option tag.
     *
     * @return Command line parameter tag.
     */
    public final char getTag() {
        return tag;
    }

    /**
     * Sets the option tag.
     *
     * @param value
     *              Command line parameter tag.
     */
    public final void setTag(final char value) {
        tag = value;
    }

    /**
     * Gets the optional value.
     *
     * @return Command line parameter value.
     */
    public final String getValue() {
        return parameter;
    }

    /**
     * Sets the option value.
     *
     * @param value
     *              Command line parameter value.
     */
    public final void setValue(final String value) {
        parameter = value;
    }

    /**
     * Reports whether a required value is missing.
     *
     * @return Parameter is missing.
     */
    public final boolean isMissing() {
        return missing;
    }

    /**
     * Sets whether a required value is missing.
     *
     * @param value
     *              Parameter is missing.
     */
    public final void setMissing(boolean value) {
        missing = value;
    }

    /**
     * Formats the option or its missing-value message.
     *
     * @return Command line parameter as a string.
     */
    @Override
    public String toString() {
        if (isMissing()) {
            return Messages.get("MissingParameter", getTag());
        }
        if (getValue() == null) {
            return (new Character(getTag())).toString();
        }
        return getTag() + "=" + getValue();
    }
}
