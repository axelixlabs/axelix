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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.FactoryBean;
import org.springframework.context.support.GenericApplicationContext;

import com.axelixlabs.axelix.common.contract.beans.Bean;
import com.axelixlabs.axelix.common.contract.beans.BeansFeed;
import com.axelixlabs.axelix.sbs.spring.core.conditions.DefaultConditionalBeanRefBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * @author Vitaly Kolesnikov
 */
class DefaultBeansFeedBuilderTest {

    @Test // GH-2144
    void includesBeansWhoseTypeCannotBeResolved() {
        try (GenericApplicationContext context = new GenericApplicationContext()) {
            // given.
            context.registerBean("unknownType", UnknownTypeFactoryBean.class);
            context.registerBean("knownType", String.class, () -> "value");
            context.refresh();
            BeanMetaInfoExtractor extractor =
                    new DefaultBeanMetaInfoExtractor(context, new DefaultConditionalBeanRefBuilder());
            BeansFeedBuilder builder = new DefaultBeansFeedBuilder(extractor, context);

            // when.
            BeansFeed feed = builder.buildBeansFeed();

            // then.
            assertThat(feed.getBeans())
                    .extracting(Bean::getBeanName, Bean::getClassName)
                    .contains(tuple("unknownType", "Unknown"), tuple("knownType", String.class.getName()));
        }
    }

    static class UnknownTypeFactoryBean<T> implements FactoryBean<T> {

        @Override
        public T getObject() {
            throw new AssertionError("The bean should not be instantiated to build the report");
        }

        @Override
        public @Nullable Class<?> getObjectType() {
            return null;
        }
    }
}
