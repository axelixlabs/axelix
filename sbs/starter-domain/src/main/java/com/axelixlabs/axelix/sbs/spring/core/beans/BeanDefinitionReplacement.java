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
 * A single observed case of one bean definition taking the place of another one with the same bean name.
 *
 * @author Mahendra M R
 */
public final class BeanDefinitionReplacement {

    private final String beanName;

    @Nullable
    private final BeanDefinitionOrigin original;

    private final BeanDefinitionOrigin replacement;

    /**
     * @param beanName    the name shared by both definitions.
     * @param original    the definition that was replaced, or {@code null} if it cannot be identified reliably.
     * @param replacement the definition that took its place.
     */
    public BeanDefinitionReplacement(
            String beanName, @Nullable BeanDefinitionOrigin original, BeanDefinitionOrigin replacement) {
        this.beanName = beanName;
        this.original = original;
        this.replacement = replacement;
    }

    public String getBeanName() {
        return beanName;
    }

    @Nullable
    public BeanDefinitionOrigin getOriginal() {
        return original;
    }

    public BeanDefinitionOrigin getReplacement() {
        return replacement;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) {
            return true;
        }
        if (obj == null || obj.getClass() != this.getClass()) {
            return false;
        }
        var that = (BeanDefinitionReplacement) obj;
        return Objects.equals(this.beanName, that.beanName)
                && Objects.equals(this.original, that.original)
                && Objects.equals(this.replacement, that.replacement);
    }

    @Override
    public int hashCode() {
        return Objects.hash(beanName, original, replacement);
    }

    @Override
    public String toString() {
        return "BeanDefinitionReplacement[" + "beanName="
                + beanName + ", " + "original="
                + original + ", " + "replacement="
                + replacement + ']';
    }
}
