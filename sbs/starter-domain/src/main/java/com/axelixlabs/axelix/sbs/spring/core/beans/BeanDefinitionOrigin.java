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
package com.axelixlabs.axelix.sbs.spring.core.beans;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Describes where a bean definition comes from.
 *
 * @author Mahendra M R
 */
public final class BeanDefinitionOrigin {

    @Nullable
    private final String className;

    @Nullable
    private final String factoryMethodName;

    @Nullable
    private final String resourceDescription;

    /**
     * @param className           the class that declares the factory method or, if there is none, the class of the bean.
     *                            {@code null} if the definition does not reveal it.
     * @param factoryMethodName   the method that creates the bean, or {@code null} if there is none.
     * @param resourceDescription the resource the definition was read from, e.g. an XML file. {@code null} if it is
     *                            unknown, and for {@code @Bean} methods, since their class already identifies them.
     */
    public BeanDefinitionOrigin(
            @Nullable String className, @Nullable String factoryMethodName, @Nullable String resourceDescription) {
        this.className = className;
        this.factoryMethodName = factoryMethodName;
        this.resourceDescription = resourceDescription;
    }

    @Nullable
    public String getClassName() {
        return className;
    }

    @Nullable
    public String getFactoryMethodName() {
        return factoryMethodName;
    }

    @Nullable
    public String getResourceDescription() {
        return resourceDescription;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) {
            return true;
        }
        if (obj == null || obj.getClass() != this.getClass()) {
            return false;
        }
        var that = (BeanDefinitionOrigin) obj;
        return Objects.equals(this.className, that.className)
                && Objects.equals(this.factoryMethodName, that.factoryMethodName)
                && Objects.equals(this.resourceDescription, that.resourceDescription);
    }

    @Override
    public int hashCode() {
        return Objects.hash(className, factoryMethodName, resourceDescription);
    }

    @Override
    public String toString() {
        return "BeanDefinitionOrigin[" + "className="
                + className + ", " + "factoryMethodName="
                + factoryMethodName + ", " + "resourceDescription="
                + resourceDescription + ']';
    }
}
