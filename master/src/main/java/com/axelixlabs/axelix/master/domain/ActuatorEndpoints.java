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
package com.axelixlabs.axelix.master.domain;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import com.axelixlabs.axelix.common.domain.http.HttpMethod;

/**
 * Represents all possible {@link ActuatorEndpoint Axelix actuator endpoints} that are being used in the system.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 */
public class ActuatorEndpoints implements Iterable<ActuatorEndpoint> {

    private static final Set<ActuatorEndpoint> ENDPOINTS = new HashSet<>();

    private static final ActuatorEndpoints INSTANCE = new ActuatorEndpoints();

    /**
     * NOTE: Spring Actuator shows warnings for endpoint IDs containing dots or hyphens,
     * but they remain functionally valid. The WARNING_PATTERN [.-]+ triggers alerts
     * while VALID_PATTERN still permits these characters.
     * <p>
     * This appears to be a code style recommendation rather than a technical limitation,
     * and it seems to us that this will not affect anything.
     * Our endpoints with hyphens work correctly despite the warnings.
     */
    // spotless:off

    // Beans
    public static final ActuatorEndpoint GET_BEANS = endpoint("/axelix-beans", HttpMethod.GET);

    // Caches
    public static final ActuatorEndpoint CACHE_KEY_EXISTS =
            endpoint("/axelix-caches/{cacheManagerName}/{cacheName}/entries", HttpMethod.GET);
    public static final ActuatorEndpoint EVICT_CACHE_ENTRY =
            endpoint("/axelix-caches/{cacheManagerName}/{cacheName}/entries", HttpMethod.DELETE);
    public static final ActuatorEndpoint CLEAR_SINGLE_CACHE =
            endpoint("/axelix-caches/{cacheManagerName}/{cacheName}/clear", HttpMethod.DELETE);
    public static final ActuatorEndpoint CLEAR_ALL_CACHES = endpoint("/axelix-caches/clear", HttpMethod.DELETE);
    public static final ActuatorEndpoint GET_ALL_CACHES = endpoint("/axelix-caches", HttpMethod.GET);
    public static final ActuatorEndpoint GET_SINGLE_CACHE =
            endpoint("/axelix-caches/{cacheManagerName}/{cacheName}", HttpMethod.GET);
    public static final ActuatorEndpoint ENABLE_CACHE =
            endpoint("/axelix-caches/{cacheManagerName}/{cacheName}/enable", HttpMethod.POST);
    public static final ActuatorEndpoint DISABLE_CACHE =
            endpoint("/axelix-caches/{cacheManagerName}/{cacheName}/disable", HttpMethod.POST);

    // Conditions
    public static final ActuatorEndpoint GET_CONDITIONS = endpoint("/axelix-conditions", HttpMethod.GET);

    // Dependencies (SBOM). Since 1.3 the starters report the SBOM on self-registration or auto discovery,
    // the endpoint is read only for the dependency analysis of a single instance, so it keeps working for 1.2 starters.
    // To be removed in 1.6, once 1.2 starters fall out of the compatibility window.
    @Deprecated(forRemoval = true, since = "1.3")
    public static final ActuatorEndpoint GET_DEPENDENCIES_SBOM = endpoint("/axelix-dependencies", HttpMethod.GET);

    // @ConfigurationProperties beans
    public static final ActuatorEndpoint GET_CONFIG_PROPS = endpoint("/axelix-configprops", HttpMethod.GET);

    // Environment
    public static final ActuatorEndpoint GET_ALL_ENV_PROPERTIES = endpoint("/axelix-env", HttpMethod.GET);

    // Heap Dump
    public static final ActuatorEndpoint GET_HEAP_DUMP = endpoint("/axelix-heap-dump", HttpMethod.GET);

    // Details
    public static final ActuatorEndpoint GET_DETAILS = endpoint("/axelix-details", HttpMethod.GET);

    // Gc Log File
    public static final ActuatorEndpoint GET_STATUS_GC_LOGGING = endpoint("/axelix-gc/log/status", HttpMethod.GET);
    public static final ActuatorEndpoint GET_GC_LOG_FILE = endpoint("/axelix-gc/log/file", HttpMethod.GET);
    public static final ActuatorEndpoint GC_TRIGGER = endpoint("/axelix-gc/trigger", HttpMethod.POST);
    public static final ActuatorEndpoint ENABLE_GC_LOGGING = endpoint("/axelix-gc/log/enable", HttpMethod.POST);
    public static final ActuatorEndpoint DISABLE_GC_LOGGING = endpoint("/axelix-gc/log/disable", HttpMethod.POST);

    // Loggers
    public static final ActuatorEndpoint GET_ALL_LOGGERS = endpoint("/axelix-loggers", HttpMethod.GET);
    public static final ActuatorEndpoint GET_ONE_LOGGER = endpoint("/axelix-loggers/logger/{name}", HttpMethod.GET);
    public static final ActuatorEndpoint GET_LOGGER_GROUP = endpoint("/axelix-loggers/group/{name}", HttpMethod.GET);
    public static final ActuatorEndpoint SET_ONE_LOGGER =
            endpoint("/axelix-loggers/logger/{name}/change-level", HttpMethod.POST);
    public static final ActuatorEndpoint SET_FOR_LOGGER_GROUP =
            endpoint("/axelix-loggers/group/{name}/change-level", HttpMethod.POST);
    public static final ActuatorEndpoint RESET_FOR_LOGGER =
            endpoint("/axelix-loggers/logger/{name}/reset", HttpMethod.POST);

    // Logs
    public static final ActuatorEndpoint GET_LOG_ENTRIES_TAIL = endpoint("/axelix-logs", HttpMethod.GET);

    // Metadata
    public static final ActuatorEndpoint METADATA = endpoint("/axelix-metadata", HttpMethod.GET);

    // Ping
    public static final ActuatorEndpoint PING = endpoint("/axelix-ping", HttpMethod.GET);

    // Metric
    public static final ActuatorEndpoint GET_METRIC_GROUPS = endpoint("/axelix-metrics", HttpMethod.GET);
    public static final ActuatorEndpoint GET_SINGLE_METRIC = endpoint("/axelix-metrics/{metric.name}", HttpMethod.GET);

    // Quartz
    public static final ActuatorEndpoint GET_QUARTZ_SCHEDULERS = endpoint("/axelix-quartz", HttpMethod.GET);
    public static final ActuatorEndpoint GET_QUARTZ_JOBS = endpoint("/axelix-quartz/jobs", HttpMethod.POST);
    public static final ActuatorEndpoint EXECUTE_QUARTZ_JOB = endpoint("/axelix-quartz/execute", HttpMethod.POST);
    public static final ActuatorEndpoint EXECUTE_QUARTZ_TRIGGER =
            endpoint("/axelix-quartz/executeTrigger", HttpMethod.POST);
    public static final ActuatorEndpoint PAUSE_QUARTZ_JOB = endpoint("/axelix-quartz/pauseJob", HttpMethod.POST);
    public static final ActuatorEndpoint RESUME_QUARTZ_JOB = endpoint("/axelix-quartz/resumeJob", HttpMethod.POST);
    public static final ActuatorEndpoint PAUSE_QUARTZ_TRIGGER =
            endpoint("/axelix-quartz/pauseTrigger", HttpMethod.POST);
    public static final ActuatorEndpoint RESUME_QUARTZ_TRIGGER =
            endpoint("/axelix-quartz/resumeTrigger", HttpMethod.POST);
    public static final ActuatorEndpoint MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION =
            endpoint("/axelix-quartz/modify/cron-expression", HttpMethod.POST);
    public static final ActuatorEndpoint MODIFY_QUARTZ_TRIGGER_INTERVAL =
            endpoint("/axelix-quartz/modify/interval", HttpMethod.POST);
    public static final ActuatorEndpoint VALIDATE_QUARTZ_CRON_EXPRESSION =
            endpoint("/axelix-quartz/validateCronExpression", HttpMethod.POST);

    public static final ActuatorEndpoint VALIDATE_QUARTZ_TRIGGER_PARAMETERS =
            endpoint("/axelix-quartz/validateTriggerParameters", HttpMethod.POST);

    // Spring Batch
    public static final ActuatorEndpoint GET_SPRING_BATCH_JOBS = endpoint("/axelix-spring-batch", HttpMethod.GET);

    // @Scheduled tasks
    public static final ActuatorEndpoint GET_SCHEDULED_TASKS = endpoint("/axelix-scheduled-tasks", HttpMethod.GET);
    public static final ActuatorEndpoint MODIFY_CRON_EXPRESSION_SCHEDULED_TASK =
            endpoint("/axelix-scheduled-tasks/modify/cron-expression", HttpMethod.POST);
    public static final ActuatorEndpoint MODIFY_INTERVAL_SCHEDULED_TASK =
            endpoint("/axelix-scheduled-tasks/modify/interval", HttpMethod.POST);
    public static final ActuatorEndpoint ENABLE_SCHEDULED_TASK =
            endpoint("/axelix-scheduled-tasks/enable", HttpMethod.POST);
    public static final ActuatorEndpoint DISABLE_SCHEDULED_TASK =
            endpoint("/axelix-scheduled-tasks/disable", HttpMethod.POST);
    public static final ActuatorEndpoint RELEASE_SHEDLOCK =
            endpoint("/axelix-scheduled-tasks/shedlock/release", HttpMethod.POST);
    public static final ActuatorEndpoint EXECUTE_SCHEDULED_TASK =
            endpoint("/axelix-scheduled-tasks/execute", HttpMethod.POST);

    // Thread Dump
    public static final ActuatorEndpoint GET_THREAD_DUMP = endpoint("/axelix-thread-dump", HttpMethod.GET);
    public static final ActuatorEndpoint THREAD_DUMP_ENABLE_CONTENTION_MONITORING =
            endpoint("/axelix-thread-dump/enable", HttpMethod.POST);
    public static final ActuatorEndpoint THREAD_DUMP_DISABLE_CONTENTION_MONITORING =
            endpoint("/axelix-thread-dump/disable", HttpMethod.POST);

    public static ActuatorEndpoint endpoint(String path, HttpMethod method) {
        var endpoint = ActuatorEndpoint.of(path, method);
        ENDPOINTS.add(endpoint);
        return endpoint;
    }

    public static ActuatorEndpoints getInstance() {
        return INSTANCE;
    }

    private ActuatorEndpoints() {}

    @Override
    public Iterator<ActuatorEndpoint> iterator() {
        return ENDPOINTS.iterator();
    }
}
