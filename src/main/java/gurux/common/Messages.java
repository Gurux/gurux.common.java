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

import java.text.MessageFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;

/**
 * Formats complete localized resource messages for Common and other components.
 * Static {@link #get(String, Object...)} reads Common's bundled messages. Use
 * {@link #forBundle(String, ClassLoader)} for a component-owned resource bundle.
 * Instances are immutable and may be shared between threads. Each call creates
 * its own formatter and uses the current display locale unless one is supplied.
 *
 * <p>Locale candidates fall back to the component's base bundle, without trying
 * the JVM's default locale as a second language. The base bundle should provide
 * English messages. Bundle lookup uses ResourceBundle's standard cache. Instances
 * retain their class loader, so release them when unloading a component.</p>
 */
public final class Messages {
    /** Common's English bundle and locale-specific variants. */
    private static final Messages COMMON = new Messages("gurux.common.Messages",
            Messages.class.getClassLoader());
    /** Fully qualified bundle base name owned by the component. */
    private final String baseName;
    /** Loader used to find the component's resource bundles. */
    private final ClassLoader loader;

    /**
     * Creates an immutable resource formatter.
     * @param baseName fully qualified bundle name, without locale or extension
     * @param loader loader that owns the component resources
     * @throws NullPointerException if baseName or loader is null
     * @throws IllegalArgumentException if baseName is empty or whitespace
     */
    private Messages(final String baseName, final ClassLoader loader) {
        this.baseName = Objects.requireNonNull(baseName, "baseName");
        this.loader = Objects.requireNonNull(loader, "loader");
        if (baseName.trim().isEmpty()) {
            throw new IllegalArgumentException(get("InvalidBundleName"));
        }
    }

    /**
     * Creates a formatter using the current thread's context class loader.
     * If absent, uses the loader that loaded Messages. No resources are loaded
     * until formatting; subsequent context-loader changes do not affect this instance.
     * @param baseName fully qualified component bundle name, without locale or extension
     * @return thread-safe formatter for that component's resources
     * @throws NullPointerException if baseName is null
     * @throws IllegalArgumentException if baseName is empty or whitespace
     */
    public static Messages forBundle(final String baseName) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) {
            loader = Messages.class.getClassLoader();
        }
        return forBundle(baseName, loader);
    }

    /**
     * Creates a formatter using an explicit component class loader. For example,
     * pass the loader of GXSerial to read resources from its JAR. Lookup is lazy;
     * the loader must remain usable while this formatter is in use.
     * @param baseName fully qualified component bundle name, without locale or extension
     * @param loader nonnull loader that can find the component's bundles
     * @return thread-safe formatter for that component's resources
     * @throws NullPointerException if baseName or loader is null
     * @throws IllegalArgumentException if baseName is empty or whitespace
     */
    public static Messages forBundle(final String baseName, final ClassLoader loader) {
        return new Messages(baseName, loader);
    }

    /**
     * Formats a Common resource entry using the current display locale.
     * @param key resource identifier, never a translated fragment
     * @param arguments values for numbered MessageFormat placeholders
     * @return localized Common message, falling back to its English base entry
     * @throws java.util.MissingResourceException if the bundle or key is missing
     * @throws IllegalArgumentException if a resource has an invalid format
     * @throws NullPointerException if key is null
     */
    public static String get(final String key, final Object... arguments) {
        return COMMON.format(key, arguments);
    }

    /**
     * Formats a component entry using the current display locale at call time.
     * @param key resource identifier within this component's bundle
     * @param arguments values for numbered MessageFormat placeholders
     * @return localized message, falling back to this component's base entry
     * @throws java.util.MissingResourceException if the bundle or key is missing
     * @throws IllegalArgumentException if a resource has an invalid format
     * @throws NullPointerException if key is null
     */
    public String format(final String key, final Object... arguments) {
        return format(Locale.getDefault(Locale.Category.DISPLAY), key, arguments);
    }

    /**
     * Formats a component entry using an explicit locale for both lookup and values.
     * Missing resources or invalid patterns are reported rather than silently
     * returning a key. MessageFormat apostrophes must be doubled in resource text.
     * @param locale language and number/date formatting locale
     * @param key resource identifier within this component's bundle
     * @param arguments values for numbered MessageFormat placeholders
     * @return localized message, falling back to this component's base entry
     * @throws java.util.MissingResourceException if the bundle or key is missing
     * @throws IllegalArgumentException if a resource has an invalid format
     * @throws NullPointerException if locale or key is null
     */
    public String format(final Locale locale, final String key, final Object... arguments) {
        Objects.requireNonNull(locale, "locale");
        Objects.requireNonNull(key, "key");
        ResourceBundle bundle = ResourceBundle.getBundle(baseName, locale, loader,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT));
        return new MessageFormat(bundle.getString(key), locale).format(arguments);
    }
}
