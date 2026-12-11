/*
 * Copyright (C) 2025-2026 Axelix Labs
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package com.axelixlabs.axelix.master.api.external;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The annotation that signals that this field is indeed required, and it will always be present, but only since
 * a given version of Axelix starter.
 *
 * <p>The field is {@code @Nullable} only while the starters older than that version are still within the
 * compatibility window. Once the window has passed, the build fails (see {@code checkNullabilityWindow}) until
 * {@code @Nullable} is removed. This annotation has served its purpose by then, so it should be removed as well.
 *
 * @author Mikhail Polivakha
 */
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.SOURCE)
public @interface RequiredSince {

    /**
     * Version of Axelix starter components since which this field is actually required.
     */
    String value();
}
