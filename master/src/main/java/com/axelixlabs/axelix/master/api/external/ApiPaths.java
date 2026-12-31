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

import com.axelixlabs.axelix.master.domain.instance.Instance;

/**
 * Constant class that holds the paths to the APIs that Axelix Master exposes
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 */
public final class ApiPaths {

    private ApiPaths() {}

    public static final class SettingsApi {

        /**
         * Endpoint to retrieve the master settings (authentication options, MCP availability, licensing).
         */
        public static final String SETTINGS = "/settings";
    }

    public static final class UsersApi {

        public static final String LOGIN = "/users/login";

        public static final String CURRENT_USER = "/users/me";

        public static final String LOGOUT = "/users/logout";

        /**
         * Endpoint to retrieve the feed of managed users.
         */
        public static final String USERS_FEED = "/users/feed";

        /**
         * Endpoint to retrieve a managed user's profile, authorities and available roles.
         */
        public static final String USER_PROFILE = "/users/{userId}/profile";

        /**
         * Endpoint to retrieve how many users hold each persisted role.
         */
        public static final String ROLE_USER_COUNTS = "/users/role-counts";
    }

    public static final class RolesApi {

        /**
         * Endpoint to retrieve the feed of the roles.
         */
        public static final String ROLES_FEED = "/roles/feed";
    }

    public static final class UsersManagementApi {

        /**
         * Endpoint to create a new managed user.
         */
        public static final String USERS_CREATE = "/users-management/create";

        /**
         * Endpoint to delete a managed user.
         */
        public static final String USERS_DELETE = "/users-management/delete";

        /**
         * Endpoint to update a managed user.
         */
        public static final String USERS_UPDATE = "/users-management/update";

        /**
         * Endpoint to change the status of one or more managed users.
         */
        public static final String USERS_STATUS = "/users-management/status";
    }

    public static final class OAuth2Api {

        public static final String CALLBACK = "/oauth2/callback";
    }

    public static final class InstancesApi {

        public static final String GRID = "/applications/grid";

        /**
         * Endpoint to retrieve all the instances of the application that the given instance belongs to,
         * including the given instance itself.
         */
        public static final String SIBLINGS = "/applications/siblings/{instanceId}";
    }

    public static final class BeansApi {

        /**
         * The Beans Feed used in the single instance
         */
        public static final String FEED = "/beans/feed/{instanceId}";
    }

    public static final class EnvironmentApi {

        /**
         * Environment feed for a single instance, providing all environment properties.
         */
        public static final String FEED = "/env/feed/{instanceId}";
    }

    public static final class StateExportApi {

        /**
         * Endpoint to export the state of the given application instance.
         */
        public static final String INSTANCE_ID = "/export-state/{instanceId}";
    }

    public static final class ConditionsApi {

        /**
         * Instance id for conditions Endpoint.
         */
        public static final String FEED = "/conditions/feed/{instanceId}";
    }

    public static final class ConfigPropsApi {

        /**
         * The Config-props Feed used in the single instance
         */
        public static final String FEED = "/configprops/feed/{instanceId}";
    }

    public static final class DashboardApi {

        /**
         * Endpoint to retrieve the aggregated persistence problems (N + 1, in-memory pagination) across the ecosystem.
         */
        public static final String PERSISTENCE = "/dashboard/persistence";

        /**
         * Endpoint to retrieve the aggregated dependency health (applications and libraries per support status)
         * across the ecosystem.
         */
        public static final String DEPENDENCIES = "/dashboard/dependencies";

        /**
         * Endpoint to retrieve a page of the libraries used across the ecosystem, each with its version distribution.
         */
        public static final String DEPENDENCIES_LIBRARIES = "/dashboard/dependencies/libraries";

        /** A page of applications resolving a specific library. */
        public static final String DEPENDENCIES_LIBRARY_APPLICATIONS = DEPENDENCIES_LIBRARIES + "/applications";

        /**
         * Endpoint to retrieve the fleet-wide Spring Boot / Spring Framework version portfolio.
         */
        public static final String SPRING_PORTFOLIO = "/dashboard/spring-portfolio";

        public static final String SPRING_PORTFOLIO_APPLICATIONS = SPRING_PORTFOLIO + "/applications";

        /**
         * Endpoint to retrieve the fleet-wide languages profile (Java releases, JDK builds and Kotlin adoption).
         */
        public static final String LANGUAGES = "/dashboard/languages";

        public static final String LANGUAGES_APPLICATIONS = LANGUAGES + "/applications";
    }

    public static final class LoggersApi {

        /**
         * Loggers endpoint with instance ID.
         */
        public static final String INSTANCE_ID = "/loggers/{instanceId}";

        /**
         * Endpoint to retrieve a specific logger by name from an instance.
         */
        public static final String LOGGER_NAME = "/loggers/{instanceId}/logger/{loggerName}";

        /**
         * Endpoint to change a specific logger by name across instances.
         */
        public static final String LOGGER_BULK_CHANGE = "/loggers/logger";

        /**
         * Endpoint to retrieve a specific logger group by name from an instance.
         */
        public static final String GROUP_NAME = "/loggers/{instanceId}/group/{groupName}";

        /**
         * Endpoint to change the logging level of a logger group by its name across instances.
         */
        public static final String LOGGER_GROUP_BULK_CHANGE = "/loggers/group";

        /**
         * Endpoint to reset the logging level of a logger by its name across instances.
         */
        public static final String LOGGER_BULK_RESET = "/loggers/logger/reset";
    }

    public static final class GcLogFileApi {

        /**
         * GcLogfile endpoint with instance ID.
         */
        public static final String INSTANCE_ID = "/garbage-collector/logs/{instanceId}/file";

        /**
         * GC logging status endpoint with instance ID.
         */
        public static final String STATUS_GC_LOGGING = "/garbage-collector/logs/{instanceId}/status";

        /**
         * Manual GC trigger endpoint with instance ID.
         */
        public static final String TRIGGER_GC = "/garbage-collector/{instanceId}/trigger";

        /**
         * Enable GC logging endpoint with instance ID.
         */
        public static final String ENABLE_GC_LOGGING = "/garbage-collector/logs/{instanceId}/enable";

        /**
         * Disable GC logging endpoint with instance ID.
         */
        public static final String DISABLE_GC_LOGGING = "/garbage-collector/logs/{instanceId}/disable";
    }

    public static final class HeapDumpApi {

        /**
         * Heap-dump endpoint with instance ID.
         */
        public static final String INSTANCE_ID = "/heapdump/{instanceId}";
    }

    public static final class CachesApi {

        /**
         * Endpoint to clear all caches across instances.
         */
        public static final String CACHE_BULK_CLEAR_ALL = "/caches/clear";

        /**
         * Endpoint for evicting a cache entry by key.
         */
        public static final String CACHE_ENTRIES = "/caches/cache/entries";

        public static final String CACHE_KEY_EXISTS = CACHE_ENTRIES + "/exists";

        /**
         * Endpoint to clear a specific cache across instances.
         */
        public static final String CACHE_BULK_CLEAR_CACHE = "/caches/cache/clear";

        /**
         * Caches endpoint with instance ID.
         */
        public static final String INSTANCE_ID = "/caches/{instanceId}";

        /**
         * Endpoint to retrieve a specific cache by name from an instance.
         */
        public static final String CACHE_NAME = "/caches/{instanceId}/cache/{cacheName}";

        /**
         * Endpoint to enable a specific cache in a cache manager.
         */
        public static final String BULK_ENABLE_CACHE = "/caches/cache/enable";

        /**
         * Endpoint to disable a specific cache in a cache manager.
         */
        public static final String BULK_DISABLE_CACHE = "/caches/cache/disable";
    }

    public static final class MetricsApi {

        /**
         * Retrieve metrics within a given {@link Instance}.
         */
        public static final String INSTANCE_ID = "/metrics/{instanceId}";

        /**
         * Retrieve a given metric within a given {@link Instance}.
         */
        public static final String METRIC_NAME = "/metrics/{instanceId}/{metric}";
    }

    public static final class QuartzApi {

        /**
         * Endpoint to retrieve available Quartz schedulers of an instance.
         */
        public static final String SCHEDULERS = "/quartz/{instanceId}";

        /**
         * Endpoint to retrieve or delete execution history for a Quartz job.
         */
        public static final String EXECUTION_HISTORY = "/quartz/{instanceId}/history";

        /**
         * Endpoint to retrieve Quartz job metadata for a scheduler.
         */
        public static final String JOBS = "/quartz/{instanceId}/jobs";

        /**
         * Endpoint to request an immediate Quartz job execution.
         */
        public static final String EXECUTE_JOB = "/quartz/{instanceId}/execute";

        /**
         * Endpoint to request a manual execution using a Quartz trigger's parameters.
         */
        public static final String EXECUTE_TRIGGER = "/quartz/{instanceId}/executeTrigger";

        /**
         * Endpoint to validate Quartz trigger parameter overrides.
         */
        public static final String VALIDATE_TRIGGER_PARAMETERS = "/quartz/{instanceId}/validateTriggerParameters";

        /**
         * Endpoint to pause all triggers associated with a Quartz job.
         */
        public static final String PAUSE_JOB = "/quartz/{instanceId}/pauseJob";

        /**
         * Endpoint to resume all triggers associated with a Quartz job.
         */
        public static final String RESUME_JOB = "/quartz/{instanceId}/resumeJob";

        /**
         * Endpoint to pause a Quartz trigger.
         */
        public static final String PAUSE_TRIGGER = "/quartz/{instanceId}/pauseTrigger";

        /**
         * Endpoint to resume a Quartz trigger.
         */
        public static final String RESUME_TRIGGER = "/quartz/{instanceId}/resumeTrigger";

        /**
         * Endpoint to modify a Quartz CronTrigger expression.
         */
        public static final String MODIFY_TRIGGER_CRON_EXPRESSION = "/quartz/{instanceId}/modify/cron-expression";

        /**
         * Endpoint to modify an infinitely repeating Quartz SimpleTrigger interval.
         */
        public static final String MODIFY_TRIGGER_INTERVAL = "/quartz/{instanceId}/modify/interval";

        /**
         * Endpoint to validate a Quartz cron expression using the target instance's Quartz version.
         */
        public static final String VALIDATE_CRON_EXPRESSION = "/quartz/{instanceId}/validateCronExpression";
    }

    public static final class SpringBatchApi {

        /**
         * Endpoint to retrieve Spring Batch jobs and current executions from an instance.
         */
        public static final String JOBS = "/spring-batch/{instanceId}/jobs";

        /**
         * Endpoint to retrieve Spring Batch job execution history.
         */
        public static final String EXECUTION_HISTORY = "/spring-batch/{instanceId}/history";
    }

    public static final class ScheduledTasksApi {

        /**
         * ScheduledTasks endpoint with instance ID.
         */
        public static final String INSTANCE_ID = "/scheduled-tasks/{instanceId}";

        /**
         * Endpoint returns a page of the execution history of a scheduled task.
         */
        public static final String EXECUTION_HISTORY = "/scheduled-tasks/{instanceId}/history";

        /**
         * Endpoint force-releases an active lock by name, regardless of which instance holds it.
         */
        public static final String RELEASE_SHEDLOCK = INSTANCE_ID + "/shedlock/release";

        /**
         * Endpoint allows enabling a scheduled task.
         */
        public static final String ENABLE_TASK = "/scheduled-tasks/{instanceId}/enable";

        /**
         * Endpoint allows disabling a scheduled task.
         */
        public static final String DISABLE_TASK = "/scheduled-tasks/{instanceId}/disable";
        /**
         * Endpoint allows modification of the cron expression for a scheduled task.
         */
        public static final String MODIFY_CRON_EXPRESSION = "/scheduled-tasks/{instanceId}/modify/cron-expression";
        /**
         * Endpoint validates cron expression syntax.
         */
        public static final String VALIDATE_CRON_EXPRESSION = "/scheduled-tasks/validate-cron-expression";
        /**
         * Endpoint allows modification of the interval for a scheduled task.
         */
        public static final String MODIFY_INTERVAL = "/scheduled-tasks/{instanceId}/modify/interval";
        /**
         * Endpoint allows forcing a scheduled task to execute.
         */
        public static final String EXECUTE = "/scheduled-tasks/{instanceId}/execute";
    }

    public static final class DetailsApi {

        /**
         * Details endpoint with instance ID.
         */
        public static final String INSTANCE_ID = "/details/{instanceId}";
    }

    public static final class TransactionMonitoringApi {

        public static final String INSTANCE_ID = "/transaction-monitoring/{instanceId}";
    }

    public static final class EntitiesMapApi {

        public static final String INSTANCE_ID = "/entities-map/{instanceId}";
    }

    public static final class ThreadDumpApi {

        /**
         * Thread dump endpoint with instance ID.
         */
        public static final String INSTANCE_ID = "/thread-dump/{instanceId}";

        /**
         * Endpoint allows enabling thread contention monitoring.
         */
        public static final String ENABLE_CONTENTION_MONITORING =
                "/thread-dump/{instanceId}/thread-contention-monitoring/enable";

        /**
         * Endpoint allows disabling thread contention monitoring.
         */
        public static final String DISABLE_CONTENTION_MONITORING =
                "/thread-dump/{instanceId}/thread-contention-monitoring/disable";
    }

    public static final class McpOAuth2Api {

        /**
         * OAuth2 Protected Resource Metadata endpoint.
         */
        public static final String PROTECTED_RESOURCE_METADATA = "/mcp-oauth2/.well-known/oauth-protected-resource";
    }

    public static final class DependenciesApi {

        /**
         * Endpoint to retrieve the dependency analysis of a given application instance.
         */
        public static final String INSTANCE_ID = "/dependencies/{instanceId}";

        /**
         * Endpoint to download the raw CycloneDX SBOM of a given application instance.
         */
        public static final String DOWNLOAD_SBOM = "/dependencies/{instanceId}/download";
    }

    public static final class UpgradesApi {

        /**
         * Endpoint to retrieve how far Axelix Master can be safely upgraded, given the starter versions
         * currently in use across the fleet.
         */
        public static final String MAIN = "/upgrades";

        /**
         * Endpoint to retrieve how many applications would lose compatibility if Axelix Master were
         * upgraded to a given version.
         */
        public static final String IMPACT = "/upgrades/impact";
    }

    public static final class McpToolApi {

        /**
         * The feed of MCP tools configured in the master service.
         */
        public static final String TOOLS_LIST = "/mcp/tools-feed";
    }

    public static final class InstanceProfileApi {

        /**
         * Endpoint to retrieve the profile of a given application instance: the instance itself, the number of its
         * siblings and the features it has.
         */
        public static final String PROFILE = "/instances/{instanceId}/profile";
    }
}
