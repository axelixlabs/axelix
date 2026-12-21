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
package com.axelixlabs.axelix.sbs.spring.core.persistence.repositories;

import java.util.Objects;

/** An application call site. The line number is -1 when the class has no line number information. */
public final class Caller {

    private final String className;
    private final String methodName;
    private final int line;

    public Caller(String className, String methodName, int line) {
        this.className = className;
        this.methodName = methodName;
        this.line = line;
    }

    public String className() {
        return className;
    }

    public String methodName() {
        return methodName;
    }

    public int line() {
        return line;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Caller)) {
            return false;
        }
        Caller that = (Caller) other;
        return Objects.equals(className, that.className)
                && Objects.equals(methodName, that.methodName)
                && line == that.line;
    }

    @Override
    public int hashCode() {
        return Objects.hash(className, methodName, line);
    }

    @Override
    public String toString() {
        return "Caller[className=" + className + ", methodName=" + methodName + ", line=" + line + "]";
    }
}
