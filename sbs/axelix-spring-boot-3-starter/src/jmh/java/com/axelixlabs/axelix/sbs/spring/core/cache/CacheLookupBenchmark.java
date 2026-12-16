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
package com.axelixlabs.axelix.sbs.spring.core.cache;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;

import org.springframework.cache.Cache;
import org.springframework.cache.caffeine.CaffeineCacheManager;

import com.axelixlabs.axelix.sbs.spring.core.metrics.DefaultAxelixMetricsPublisher;

/**
 * Measures Caffeine cache lookup throughput with and without Axelix cache instrumentation.
 *
 * @author Vyacheslav Yanin
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@Threads(1)
public class CacheLookupBenchmark {

    private static final String CACHE_NAME = "products";
    private static final int KEY_COUNT = 256;
    private static final int KEY_MASK = KEY_COUNT - 1;

    @State(Scope.Benchmark)
    public static class CacheState {

        private Cache delegate;
        private EnhancedCache instrumented;
        private ProductKey[] hitKeys;
        private ProductKey[] missKeys;
        private int nextKeyIndex;

        @Setup(Level.Trial)
        public void setUp() {
            CaffeineCacheManager cacheManager = new CaffeineCacheManager(CACHE_NAME);
            cacheManager.setCaffeine(Caffeine.newBuilder().maximumSize(KEY_COUNT * 2L));
            delegate = cacheManager.getCache(CACHE_NAME);

            hitKeys = new ProductKey[KEY_COUNT];
            missKeys = new ProductKey[KEY_COUNT];
            for (int i = 0; i < KEY_COUNT; i++) {
                ProductKey key = new ProductKey("tenant-" + (i % 16), i);
                hitKeys[i] = key;
                missKeys[i] = new ProductKey("absent-tenant-" + (i % 16), i + KEY_COUNT);
                delegate.put(key, createProduct(i));
            }

            var metricsPublisher = new DefaultAxelixMetricsPublisher(new SimpleMeterRegistry());
            var enhancedCacheManager = new DefaultEnhancedCacheManager("benchmark", cacheManager, metricsPublisher);
            instrumented = enhancedCacheManager.getCache(CACHE_NAME);
        }

        private ProductKey nextHitKey() {
            return hitKeys[nextKeyIndex++ & KEY_MASK];
        }

        private ProductKey nextMissKey() {
            return missKeys[nextKeyIndex++ & KEY_MASK];
        }

        private static ProductRecord createProduct(int productId) {
            List<ProductVariant> variants = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                variants.add(new ProductVariant("variant-" + i, 19.99 + i, 100 + i));
            }

            String description =
                    ("Durable product for everyday use, with tested materials and a two-year warranty. ").repeat(16);
            return new ProductRecord("product-" + productId, description, variants);
        }
    }

    private record ProductKey(String tenantId, int productId) {}

    private record ProductRecord(String name, String description, List<ProductVariant> variants) {}

    private record ProductVariant(String sku, double price, int availableQuantity) {}

    @Benchmark
    public Cache.ValueWrapper hitWithoutAxelix(CacheState state) {
        return state.delegate.get(state.nextHitKey());
    }

    @Benchmark
    public Cache.ValueWrapper hitWithAxelix(CacheState state) {
        return state.instrumented.get(state.nextHitKey());
    }

    @Benchmark
    public Cache.ValueWrapper missWithoutAxelix(CacheState state) {
        return state.delegate.get(state.nextMissKey());
    }

    @Benchmark
    public Cache.ValueWrapper missWithAxelix(CacheState state) {
        return state.instrumented.get(state.nextMissKey());
    }
}
