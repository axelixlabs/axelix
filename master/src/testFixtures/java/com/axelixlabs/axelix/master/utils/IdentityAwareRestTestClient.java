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
package com.axelixlabs.axelix.master.utils;

import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.axelixlabs.axelix.master.domain.auth.User;

/**
 * {@link RestTestClient} which has a bounded {@link User} that executes all the requests.
 *
 * @author Mikhail Polivakha
 */
public class IdentityAwareRestTestClient implements RestTestClient {

    /**
     * Test user that performs the HTTP requests.
     */
    private final User actor;

    private final RestTestClient delegate;

    public IdentityAwareRestTestClient(User actor, RestTestClient delegate) {
        this.actor = actor;
        this.delegate = delegate;
    }

    public User getActor() {
        return actor;
    }

    @Override
    public RequestHeadersUriSpec<?> get() {
        return delegate.get();
    }

    @Override
    public RequestHeadersUriSpec<?> head() {
        return delegate.head();
    }

    @Override
    public RequestBodyUriSpec post() {
        return delegate.post();
    }

    @Override
    public RequestBodyUriSpec put() {
        return delegate.put();
    }

    @Override
    public RequestBodyUriSpec patch() {
        return delegate.patch();
    }

    @Override
    public RequestHeadersUriSpec<?> delete() {
        return delegate.delete();
    }

    @Override
    public RequestHeadersUriSpec<?> options() {
        return delegate.options();
    }

    @Override
    public RequestBodyUriSpec method(HttpMethod method) {
        return delegate.method(method);
    }

    @Override
    public <B extends Builder<B>> Builder<B> mutate() {
        return delegate.mutate();
    }
}
