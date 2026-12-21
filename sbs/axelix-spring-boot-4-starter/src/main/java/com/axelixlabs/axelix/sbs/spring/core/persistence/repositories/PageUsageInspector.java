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

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjIntConsumer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.aop.support.AopUtils;
import org.springframework.asm.ClassReader;
import org.springframework.asm.ClassVisitor;
import org.springframework.asm.Label;
import org.springframework.asm.MethodVisitor;
import org.springframework.asm.Opcodes;
import org.springframework.asm.SpringAsmInfo;
import org.springframework.asm.Type;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.data.domain.Page;
import org.springframework.util.ClassUtils;

import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryScanner.Caller;

/** Recognizes direct {@code repository.query(...).getContent()} calls in dependent Spring beans. */
final class PageUsageInspector {
    private static final Logger log = LoggerFactory.getLogger(PageUsageInspector.class);

    static Map<Method, List<Caller>> inspect(
            ConfigurableListableBeanFactory beans, String beanName, Class<?> type, List<Method> methods) {
        Map<String, Method> pages = new HashMap<>();
        for (Method method : methods) {
            if (method.getReturnType() == Page.class) {
                pages.put(method.getName() + Type.getMethodDescriptor(method), method);
            }
        }
        Map<Method, List<Caller>> callers = new HashMap<>();
        if (pages.isEmpty()) {
            return callers;
        }
        for (String name : beans.getDependentBeans(beanName)) {
            Object bean = beans.getSingleton(name);
            if (bean == null) {
                continue;
            }
            Class<?> caller = ClassUtils.getUserClass(AopUtils.getTargetClass(bean));
            try (InputStream input = caller.getResourceAsStream("/" + Type.getInternalName(caller) + ".class")) {
                if (input != null) {
                    new Instructions(input).inspect(caller, Type.getInternalName(type), pages, callers);
                }
            } catch (IOException | RuntimeException e) {
                log.debug("Cannot read repository caller {}", caller, e);
            }
        }
        return callers;
    }

    private static final class Instructions extends ClassReader {
        private int instruction;

        private Instructions(InputStream input) throws IOException {
            super(input);
        }

        // Count every instruction, including stores, pops and branches which visitMethodInsn never sees.
        @Override
        protected void readBytecodeInstructionOffset(int offset) {
            instruction++;
        }

        void inspect(Class<?> caller, String repository, Map<String, Method> pages, Map<Method, List<Caller>> callers) {
            ClassVisitor visitor = new ClassVisitor(SpringAsmInfo.ASM_VERSION) {
                @Override
                public MethodVisitor visitMethod(
                        int access, String name, String descriptor, String signature, String[] exceptions) {
                    return watchCalls(
                            repository,
                            pages,
                            (method, line) -> callers.computeIfAbsent(method, key -> new ArrayList<>())
                                    .add(new Caller(caller.getName(), name, line)));
                }
            };
            accept(visitor, SKIP_FRAMES);
        }

        private MethodVisitor watchCalls(
                String repository, Map<String, Method> pages, ObjIntConsumer<Method> onContent) {
            return new MethodVisitor(SpringAsmInfo.ASM_VERSION) {
                private @Nullable Method page;
                private int expected;
                private int line = -1;

                @Override
                public void visitLineNumber(int number, Label start) {
                    line = number;
                }

                @Override
                public void visitLabel(Label label) {
                    page = null;
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean isInterface) {
                    if (page != null
                            && instruction == expected
                            && owner.equals(Type.getInternalName(Page.class))
                            && method.equals("getContent")
                            && desc.equals("()Ljava/util/List;")) {
                        onContent.accept(page, line);
                    }
                    page = opcode == Opcodes.INVOKEINTERFACE && owner.equals(repository)
                            ? pages.get(method + desc)
                            : null;
                    expected = instruction + 1;
                }
            };
        }
    }
}
