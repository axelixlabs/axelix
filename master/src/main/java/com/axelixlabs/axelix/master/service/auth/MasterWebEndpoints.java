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
package com.axelixlabs.axelix.master.service.auth;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.domain.http.HttpMethod;
import com.axelixlabs.axelix.master.api.external.ApiPaths;
import com.axelixlabs.axelix.master.domain.auth.Authority;

/**
 * The catalog of every {@link MasterWebEndpoint Axelix Master web API endpoint} exposed to the UI. This is the
 * master-side counterpart of {@link com.axelixlabs.axelix.master.domain.ActuatorEndpoints} and the single source
 * of truth for the {@code (path, method) -> (operation code, required authority)} mapping.
 * <p>
 * Only a subset of endpoints currently carries a required {@link Authority}; the remaining endpoints (mostly reads)
 * declare a {@code null} authority, which preserves today's authorization behaviour. Every endpoint nevertheless
 * carries a stable {@code operationCode} so that operations never have to be deduced from the raw request.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
public final class MasterWebEndpoints {

    private static final Set<MasterWebEndpoint> ENDPOINTS = new LinkedHashSet<>();

    private MasterWebEndpoints() {}

    // spotless:off

    // Settings
    public static final MasterWebEndpoint SETTINGS_READ =
            register("settings", HttpMethod.GET, ApiPaths.SettingsApi.SETTINGS, null);

    // Beans
    public static final MasterWebEndpoint BEANS_READ =
            register("beans:read", HttpMethod.GET, ApiPaths.BeansApi.FEED, null);

    // Environment
    public static final MasterWebEndpoint ENVIRONMENT_READ =
            register("environment:read", HttpMethod.GET, ApiPaths.EnvironmentApi.FEED, null);

    // @ConfigurationProperties
    public static final MasterWebEndpoint CONFIG_PROPS_READ =
            register("config-props:read", HttpMethod.GET, ApiPaths.ConfigPropsApi.FEED, null);

    // Conditions
    public static final MasterWebEndpoint CONDITIONS_READ =
            register("conditions:read", HttpMethod.GET, ApiPaths.ConditionsApi.FEED, null);

    // Details
    public static final MasterWebEndpoint DETAILS_READ =
            register("details:read", HttpMethod.GET, ApiPaths.DetailsApi.INSTANCE_ID, null);

    // Instances
    public static final MasterWebEndpoint INSTANCES_READ =
            register("instances:read", HttpMethod.GET, ApiPaths.InstancesApi.GRID, null);
    public static final MasterWebEndpoint INSTANCE_SIBLINGS_READ =
            register("instances:read-siblings", HttpMethod.GET, ApiPaths.InstancesApi.SIBLINGS, null);

    // Metrics
    public static final MasterWebEndpoint METRICS_READ =
            register("metrics:read", HttpMethod.GET, ApiPaths.MetricsApi.INSTANCE_ID, null);
    public static final MasterWebEndpoint METRIC_READ_ONE =
            register("metrics:read-one", HttpMethod.GET, ApiPaths.MetricsApi.METRIC_NAME, null);

    // Loggers
    public static final MasterWebEndpoint LOGGERS_READ =
            register("loggers:read", HttpMethod.GET, ApiPaths.LoggersApi.INSTANCE_ID, null);
    public static final MasterWebEndpoint LOGGER_READ_ONE =
            register("logger:read-one", HttpMethod.GET, ApiPaths.LoggersApi.LOGGER_NAME, null);
    public static final MasterWebEndpoint LOGGER_GROUP_READ =
            register("logger-group:read", HttpMethod.GET, ApiPaths.LoggersApi.GROUP_NAME, null);
    public static final MasterWebEndpoint LOGGERS_BULK_CHANGE =
            register("loggers:change-level", HttpMethod.POST, ApiPaths.LoggersApi.LOGGER_BULK_CHANGE, null);
    public static final MasterWebEndpoint LOGGER_GROUP_CHANGE =
            register("logger-group:change-level", HttpMethod.POST, ApiPaths.LoggersApi.LOGGER_GROUP_BULK_CHANGE, null);
    public static final MasterWebEndpoint LOGGERS_BULK_RESET =
            register("logger:reset", HttpMethod.POST, ApiPaths.LoggersApi.LOGGER_BULK_RESET, null);

    // Caches
    public static final MasterWebEndpoint CACHES_READ =
            register("caches:read", HttpMethod.GET, ApiPaths.CachesApi.INSTANCE_ID, null);
    public static final MasterWebEndpoint CACHE_READ_ONE =
            register("cache:read-one", HttpMethod.GET, ApiPaths.CachesApi.CACHE_NAME, null);

    /*
    TODO:

    using codenames of authorities here is purely wrong. The authorities are NOT identified by their codename, but rather
    by an ID, so this reference is going to potentially break. We need to reference authorities by their IDs.

    The ultimate solution for the problem I guess would be to store that kind of mapping in the database.
    */
    public static final MasterWebEndpoint CACHE_ENABLE =
            register("caches:enable", HttpMethod.POST, ApiPaths.CachesApi.BULK_ENABLE_CACHE, () -> "caches:toggle");
    public static final MasterWebEndpoint CACHE_DISABLE =
            register("caches:disable", HttpMethod.POST, ApiPaths.CachesApi.BULK_DISABLE_CACHE, () -> "caches:toggle");
    public static final MasterWebEndpoint CACHE_KEY_EXISTS =
            register("caches:entries:exists", HttpMethod.POST, ApiPaths.CachesApi.CACHE_KEY_EXISTS, null);
    public static final MasterWebEndpoint CACHE_ENTRY_EVICT =
            register("caches:entries:evict", HttpMethod.DELETE, ApiPaths.CachesApi.CACHE_ENTRIES, () -> "caches:clear");
    public static final MasterWebEndpoint CACHE_CLEAR_ONE = register(
            "caches:clear-one", HttpMethod.DELETE, ApiPaths.CachesApi.CACHE_BULK_CLEAR_CACHE, () -> "caches:clear");
    public static final MasterWebEndpoint CACHES_CLEAR_ALL = register(
            "caches:clear-all", HttpMethod.DELETE, ApiPaths.CachesApi.CACHE_BULK_CLEAR_ALL, () -> "caches:clear");

    // Quartz
    public static final MasterWebEndpoint QUARTZ_SCHEDULERS_READ =
            register("quartz:schedulers:read", HttpMethod.GET, ApiPaths.QuartzApi.SCHEDULERS, null);
    public static final MasterWebEndpoint QUARTZ_EXECUTION_HISTORY_READ =
            register("quartz:read-execution-history", HttpMethod.GET, ApiPaths.QuartzApi.EXECUTION_HISTORY, null);
    public static final MasterWebEndpoint QUARTZ_EXECUTION_HISTORY_DELETE = register(
            "quartz:delete-execution-history",
            HttpMethod.DELETE,
            ApiPaths.QuartzApi.EXECUTION_HISTORY,
            () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_JOBS_READ =
            register("quartz:jobs:read", HttpMethod.POST, ApiPaths.QuartzApi.JOBS, null);
    public static final MasterWebEndpoint QUARTZ_JOB_EXECUTE =
            register("quartz:job:execute", HttpMethod.POST, ApiPaths.QuartzApi.EXECUTE_JOB, () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_TRIGGER_EXECUTE = register(
            "quartz:trigger:execute", HttpMethod.POST, ApiPaths.QuartzApi.EXECUTE_TRIGGER, () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_JOB_PAUSE =
            register("quartz:job:pause", HttpMethod.POST, ApiPaths.QuartzApi.PAUSE_JOB, () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_JOB_RESUME =
            register("quartz:job:resume", HttpMethod.POST, ApiPaths.QuartzApi.RESUME_JOB, () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_TRIGGER_PAUSE =
            register("quartz:trigger:pause", HttpMethod.POST, ApiPaths.QuartzApi.PAUSE_TRIGGER, () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_TRIGGER_RESUME =
            register("quartz:trigger:resume", HttpMethod.POST, ApiPaths.QuartzApi.RESUME_TRIGGER, () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_TRIGGER_CRON_EXPRESSION_MODIFY = register(
            "quartz:trigger:modify-cron-expression",
            HttpMethod.POST,
            ApiPaths.QuartzApi.MODIFY_TRIGGER_CRON_EXPRESSION,
            () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_TRIGGER_INTERVAL_MODIFY = register(
            "quartz:trigger:modify-interval",
            HttpMethod.POST,
            ApiPaths.QuartzApi.MODIFY_TRIGGER_INTERVAL,
            () -> "quartz:write");
    public static final MasterWebEndpoint QUARTZ_CRON_EXPRESSION_VALIDATE = register(
            "quartz:cron-expression:validate", HttpMethod.POST, ApiPaths.QuartzApi.VALIDATE_CRON_EXPRESSION, null);
    public static final MasterWebEndpoint QUARTZ_TRIGGER_PARAMETERS_VALIDATE = register(
            "quartz:trigger:validate-parameters",
            HttpMethod.POST,
            ApiPaths.QuartzApi.VALIDATE_TRIGGER_PARAMETERS,
            null);

    // Scheduled tasks
    public static final MasterWebEndpoint SCHEDULED_TASKS_READ =
            register("scheduled-tasks:read", HttpMethod.GET, ApiPaths.ScheduledTasksApi.INSTANCE_ID, null);
    public static final MasterWebEndpoint SCHEDULED_TASK_EXECUTION_HISTORY_READ = register(
            "scheduled-task:read-execution-history",
            HttpMethod.GET,
            ApiPaths.ScheduledTasksApi.EXECUTION_HISTORY,
            null);
    public static final MasterWebEndpoint SCHEDULED_TASK_EXECUTION_HISTORY_DELETE = register(
            "scheduled-task:delete-execution-history",
            HttpMethod.DELETE,
            ApiPaths.ScheduledTasksApi.EXECUTION_HISTORY,
            () -> "scheduled-tasks:write");
    public static final MasterWebEndpoint SCHEDULED_TASK_SHEDLOCK_RELEASE = register(
            "scheduled-task:release-shedlock",
            HttpMethod.POST,
            ApiPaths.ScheduledTasksApi.RELEASE_SHEDLOCK,
            () -> "scheduled-tasks:write");
    public static final MasterWebEndpoint SCHEDULED_TASK_ENABLE = register(
            "scheduled-task:enable",
            HttpMethod.POST,
            ApiPaths.ScheduledTasksApi.ENABLE_TASK,
            () -> "scheduled-tasks:write");
    public static final MasterWebEndpoint SCHEDULED_TASK_DISABLE = register(
            "scheduled-task:disable",
            HttpMethod.POST,
            ApiPaths.ScheduledTasksApi.DISABLE_TASK,
            () -> "scheduled-tasks:write");
    public static final MasterWebEndpoint SCHEDULED_TASK_EXECUTE = register(
            "scheduled-task:execute",
            HttpMethod.POST,
            ApiPaths.ScheduledTasksApi.EXECUTE,
            () -> "scheduled-tasks:write");
    public static final MasterWebEndpoint SCHEDULED_TASK_MODIFY_CRON = register(
            "scheduled-task:modify-cron-expression",
            HttpMethod.POST,
            ApiPaths.ScheduledTasksApi.MODIFY_CRON_EXPRESSION,
            () -> "scheduled-tasks:write");
    public static final MasterWebEndpoint SCHEDULED_TASK_MODIFY_INTERVAL = register(
            "scheduled-task:modify-interval",
            HttpMethod.POST,
            ApiPaths.ScheduledTasksApi.MODIFY_INTERVAL,
            () -> "scheduled-tasks:write");
    public static final MasterWebEndpoint SCHEDULED_TASK_VALIDATE_CRON = register(
            "scheduled-task:validate-cron-expression",
            HttpMethod.POST,
            ApiPaths.ScheduledTasksApi.VALIDATE_CRON_EXPRESSION,
            null);

    // Spring Batch
    public static final MasterWebEndpoint SPRING_BATCH_JOBS_READ =
            register("spring-batch:read-jobs", HttpMethod.GET, ApiPaths.SpringBatchApi.JOBS, null);
    public static final MasterWebEndpoint SPRING_BATCH_EXECUTION_HISTORY_READ = register(
            "spring-batch:read-execution-history", HttpMethod.GET, ApiPaths.SpringBatchApi.EXECUTION_HISTORY, null);

    // Garbage collector
    public static final MasterWebEndpoint GC_LOG_READ_FILE =
            register("gc-log:read-file", HttpMethod.GET, ApiPaths.GcLogFileApi.INSTANCE_ID, null);
    public static final MasterWebEndpoint GC_LOG_READ_STATUS =
            register("gc-log:read-status", HttpMethod.GET, ApiPaths.GcLogFileApi.STATUS_GC_LOGGING, null);
    public static final MasterWebEndpoint GC_TRIGGER =
            register("gc:trigger", HttpMethod.POST, ApiPaths.GcLogFileApi.TRIGGER_GC, () -> "gc:manage");
    public static final MasterWebEndpoint GC_LOG_ENABLE =
            register("gc-log:enable", HttpMethod.POST, ApiPaths.GcLogFileApi.ENABLE_GC_LOGGING, () -> "gc:manage");
    public static final MasterWebEndpoint GC_LOG_DISABLE =
            register("gc-log:disable", HttpMethod.POST, ApiPaths.GcLogFileApi.DISABLE_GC_LOGGING, () -> "gc:manage");

    // Thread dump
    public static final MasterWebEndpoint THREAD_DUMP_READ =
            register("thread-dump:read", HttpMethod.GET, ApiPaths.ThreadDumpApi.INSTANCE_ID, null);
    public static final MasterWebEndpoint THREAD_DUMP_ENABLE_CONTENTION = register(
            "thread-dump:enable-contention-monitoring",
            HttpMethod.POST,
            ApiPaths.ThreadDumpApi.ENABLE_CONTENTION_MONITORING,
            null);
    public static final MasterWebEndpoint THREAD_DUMP_DISABLE_CONTENTION = register(
            "thread-dump:disable-contention-monitoring",
            HttpMethod.POST,
            ApiPaths.ThreadDumpApi.DISABLE_CONTENTION_MONITORING,
            null);

    // Heap dump
    public static final MasterWebEndpoint HEAP_DUMP_READ =
            register("heap-dump:read", HttpMethod.GET, ApiPaths.HeapDumpApi.INSTANCE_ID, () -> "heap-dump:read");

    // Transaction monitoring
    public static final MasterWebEndpoint TRANSACTION_MONITORING_READ = register(
            "transaction-monitoring:read", HttpMethod.GET, ApiPaths.TransactionMonitoringApi.INSTANCE_ID, null);

    // Entities map
    public static final MasterWebEndpoint ENTITIES_MAP_READ =
            register("entities-map:read", HttpMethod.GET, ApiPaths.EntitiesMapApi.INSTANCE_ID, null);

    // State export
    public static final MasterWebEndpoint STATE_EXPORT =
            register("state:export", HttpMethod.POST, ApiPaths.StateExportApi.INSTANCE_ID, null);

    // Dashboard
    public static final MasterWebEndpoint DASHBOARD_READ_PERSISTENCE =
            register("dashboard:read-persistence", HttpMethod.GET, ApiPaths.DashboardApi.PERSISTENCE, null);
    public static final MasterWebEndpoint DASHBOARD_READ_SPRING_PORTFOLIO =
            register("dashboard:read-spring-portfolio", HttpMethod.GET, ApiPaths.DashboardApi.SPRING_PORTFOLIO, null);
    public static final MasterWebEndpoint DASHBOARD_READ_SPRING_PORTFOLIO_APPLICATIONS = register(
            "dashboard:read-spring-portfolio-applications",
            HttpMethod.GET,
            ApiPaths.DashboardApi.SPRING_PORTFOLIO_APPLICATIONS,
            null);
    public static final MasterWebEndpoint DASHBOARD_READ_LANGUAGES_APPLICATIONS = register(
            "dashboard:read-languages-applications",
            HttpMethod.GET,
            ApiPaths.DashboardApi.LANGUAGES_APPLICATIONS,
            null);
    public static final MasterWebEndpoint DASHBOARD_READ_LANGUAGES =
            register("dashboard:read-languages", HttpMethod.GET, ApiPaths.DashboardApi.LANGUAGES, null);
    public static final MasterWebEndpoint DASHBOARD_READ_DEPENDENCIES =
            register("dashboard:read-dependencies", HttpMethod.GET, ApiPaths.DashboardApi.DEPENDENCIES, null);
    public static final MasterWebEndpoint DASHBOARD_READ_DEPENDENCIES_LIBRARIES = register(
            "dashboard:read-dependencies-libraries",
            HttpMethod.GET,
            ApiPaths.DashboardApi.DEPENDENCIES_LIBRARIES,
            null);

    public static final MasterWebEndpoint DASHBOARD_READ_DEPENDENCIES_LIBRARY_APPLICATIONS = register(
            "dashboard:read-dependencies-library-applications",
            HttpMethod.GET,
            ApiPaths.DashboardApi.DEPENDENCIES_LIBRARY_APPLICATIONS,
            null);

    // Dependencies
    public static final MasterWebEndpoint DEPENDENCIES_READ =
            register("dependencies:read", HttpMethod.GET, ApiPaths.DependenciesApi.INSTANCE_ID, null);
    public static final MasterWebEndpoint DEPENDENCIES_DOWNLOAD_SBOM =
            register("dependencies:download-sbom", HttpMethod.GET, ApiPaths.DependenciesApi.DOWNLOAD_SBOM, null);

    // Upgrades
    public static final MasterWebEndpoint UPGRADES_READ =
            register("upgrades:read", HttpMethod.GET, ApiPaths.UpgradesApi.MAIN, null);
    public static final MasterWebEndpoint UPGRADES_READ_IMPACT =
            register("upgrades:read-impact", HttpMethod.GET, ApiPaths.UpgradesApi.IMPACT, null);

    // Instance profile
    public static final MasterWebEndpoint INSTANCE_PROFILE_READ =
            register("instance-profile:read", HttpMethod.GET, ApiPaths.InstanceProfileApi.PROFILE, null);

    // MCP
    public static final MasterWebEndpoint MCP_TOOLS_READ =
            register("mcp-tools:read", HttpMethod.GET, ApiPaths.McpToolApi.TOOLS_LIST, null);

    // MCP OAUTH2
    public static final MasterWebEndpoint MCP_OIDC_METADATA = register(
            "mcp-tools:oidc:metadata", HttpMethod.GET, ApiPaths.McpOAuth2Api.PROTECTED_RESOURCE_METADATA, null);

    // Users
    public static final MasterWebEndpoint USERS_READ =
            register("users:read", HttpMethod.GET, ApiPaths.UsersApi.USERS_FEED, () -> "users:read");
    public static final MasterWebEndpoint USERS_READ_ROLE_COUNTS =
            register("users:read-role-counts", HttpMethod.GET, ApiPaths.UsersApi.ROLE_USER_COUNTS, () -> "users:read");
    public static final MasterWebEndpoint CURRENT_USER =
            register("users:me", HttpMethod.GET, ApiPaths.UsersApi.CURRENT_USER, null);
    public static final MasterWebEndpoint USER_PROFILE =
            register("users:profile", HttpMethod.GET, ApiPaths.UsersApi.USER_PROFILE, () -> "users:read");
    public static final MasterWebEndpoint LOCAL_LOGIN =
            register("auth:login", HttpMethod.POST, ApiPaths.UsersApi.LOGIN, null);
    public static final MasterWebEndpoint LOGOUT =
            register("auth:logout", HttpMethod.POST, ApiPaths.UsersApi.LOGOUT, null);

    // Roles
    public static final MasterWebEndpoint ROLES_READ =
            register("roles:read", HttpMethod.GET, ApiPaths.RolesApi.ROLES_FEED, () -> "users:read");

    // Oidc/Oauth
    public static final MasterWebEndpoint OIDC_AUTH_COMPLETE =
            register("oidc:auth:complete", HttpMethod.GET, ApiPaths.OAuth2Api.CALLBACK, null);

    // User management
    public static final MasterWebEndpoint USER_CREATE =
            register("users:create", HttpMethod.POST, ApiPaths.UsersManagementApi.USERS_CREATE, () -> "users:manage");
    public static final MasterWebEndpoint USER_DELETE =
            register("users:delete", HttpMethod.DELETE, ApiPaths.UsersManagementApi.USERS_DELETE, () -> "users:manage");
    public static final MasterWebEndpoint USER_UPDATE =
            register("users:update", HttpMethod.PUT, ApiPaths.UsersManagementApi.USERS_UPDATE, () -> "users:manage");
    public static final MasterWebEndpoint USER_CHANGE_STATUS = register(
            "users:change-status", HttpMethod.PUT, ApiPaths.UsersManagementApi.USERS_STATUS, () -> "users:manage");

    // spotless:on

    private static MasterWebEndpoint register(
            String operationCode, HttpMethod method, String path, @Nullable Authority authority) {
        MasterWebEndpoint endpoint = MasterWebEndpoint.of(operationCode, method, path, authority);
        ENDPOINTS.add(endpoint);
        return endpoint;
    }

    /**
     * @return an immutable view of every registered master web endpoint.
     */
    public static Set<MasterWebEndpoint> oss() {
        return Collections.unmodifiableSet(ENDPOINTS);
    }
}
