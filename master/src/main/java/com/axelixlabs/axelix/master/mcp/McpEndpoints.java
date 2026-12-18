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
package com.axelixlabs.axelix.master.mcp;

/**
 * Class that holds all MCP Endpoints supported by the Axelix Master.
 *
 * @author Mikhail Polivakha
 */
public final class McpEndpoints {

    private McpEndpoints() {}

    // Mcp endpoint names start
    public static final String BEANS_FEED_TOOL_NAME = "getInstanceBeans";
    public static final String ENVIRONMENT_FEED_TOOL_NAME = "getInstanceEnvironment";
    public static final String CONFIG_PROPS_FEED_TOOL_NAME = "getInstanceConfigProps";
    public static final String CONDITIONS_FEED_TOOL_NAME = "getInstanceConditions";
    public static final String SCHEDULED_TASKS_FEED_TOOL_NAME = "getInstanceScheduledTasks";
    public static final String SCHEDULED_TASK_HISTORY_TOOL_NAME = "getScheduledTaskExecutionHistory";
    public static final String EXECUTE_SCHEDULED_TASK_TOOL_NAME = "executeScheduledTask";
    public static final String WALLBOARD_TOOL_NAME = "getInstances";
    public static final String CACHES_FEED_TOOL_NAME = "getAllCaches";
    public static final String CLEAR_ALL_CACHES_TOOL_NAME = "clearAllCaches";
    public static final String CACHE_KEY_EXISTS_TOOL_NAME = "cacheKeyExists";
    public static final String EVICT_CACHE_ENTRY_TOOL_NAME = "evictCacheEntry";
    public static final String CLEAR_SPECIFIC_CACHE_TOOL_NAME = "clearSpecificCacheEntity";
    public static final String TRANSACTIONS_PROFILE_TOOL_NAME = "getApplicationTransactionsProfile";
    public static final String ENTITIES_PROFILE_TOOL_NAME = "getApplicationEntitiesProfile";
    public static final String LOG_ENTRIES_TAIL_TOOL_NAME = "getInstanceLogs";
    public static final String QUARTZ_SCHEDULERS_TOOL_NAME = "getInstanceQuartzSchedulers";
    public static final String QUARTZ_JOBS_TOOL_NAME = "getInstanceQuartzJobs";
    public static final String QUARTZ_EXECUTION_HISTORY_TOOL_NAME = "getQuartzJobExecutionHistory";
    public static final String DELETE_QUARTZ_EXECUTION_HISTORY_TOOL_NAME = "deleteQuartzJobExecutionHistory";
    public static final String EXECUTE_QUARTZ_JOB_TOOL_NAME = "executeQuartzJob";
    public static final String EXECUTE_QUARTZ_TRIGGER_TOOL_NAME = "executeQuartzTrigger";
    public static final String PAUSE_QUARTZ_JOB_TOOL_NAME = "pauseQuartzJob";
    public static final String RESUME_QUARTZ_JOB_TOOL_NAME = "resumeQuartzJob";
    public static final String PAUSE_QUARTZ_TRIGGER_TOOL_NAME = "pauseQuartzTrigger";
    public static final String RESUME_QUARTZ_TRIGGER_TOOL_NAME = "resumeQuartzTrigger";
    public static final String MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION_TOOL_NAME = "modifyQuartzTriggerCronExpression";
    public static final String MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME = "modifyQuartzTriggerInterval";
    public static final String VALIDATE_QUARTZ_CRON_EXPRESSION_TOOL_NAME = "validateQuartzCronExpression";
    public static final String VALIDATE_QUARTZ_TRIGGER_PARAMETERS_TOOL_NAME = "validateQuartzTriggerParameters";
    // Mcp endpoint names end

    public static final McpEndpoint BEANS_FEED = new DefaultMcpEndpoint(BEANS_FEED_TOOL_NAME);
    public static final McpEndpoint ENVIRONMENT = new DefaultMcpEndpoint(ENVIRONMENT_FEED_TOOL_NAME);
    public static final McpEndpoint CONFIG_PROPS = new DefaultMcpEndpoint(CONFIG_PROPS_FEED_TOOL_NAME);
    public static final McpEndpoint CONDITIONS = new DefaultMcpEndpoint(CONDITIONS_FEED_TOOL_NAME);
    public static final McpEndpoint SCHEDULED_TASKS = new DefaultMcpEndpoint(SCHEDULED_TASKS_FEED_TOOL_NAME);
    public static final McpEndpoint SCHEDULED_TASK_HISTORY = new DefaultMcpEndpoint(SCHEDULED_TASK_HISTORY_TOOL_NAME);
    public static final McpEndpoint EXECUTE_SCHEDULED_TASK = new DefaultMcpEndpoint(EXECUTE_SCHEDULED_TASK_TOOL_NAME);
    public static final McpEndpoint WALLBOARD = new DefaultMcpEndpoint(WALLBOARD_TOOL_NAME);
    public static final McpEndpoint ALL_CACHES = new DefaultMcpEndpoint(CACHES_FEED_TOOL_NAME);
    public static final McpEndpoint CLEAR_ALL_CACHES = new DefaultMcpEndpoint(CLEAR_ALL_CACHES_TOOL_NAME);
    public static final McpEndpoint CACHE_KEY_EXISTS = new DefaultMcpEndpoint(CACHE_KEY_EXISTS_TOOL_NAME);
    public static final McpEndpoint EVICT_CACHE_ENTRY = new DefaultMcpEndpoint(EVICT_CACHE_ENTRY_TOOL_NAME);
    public static final McpEndpoint CLEAR_SPECIFIC_CACHE = new DefaultMcpEndpoint(CLEAR_SPECIFIC_CACHE_TOOL_NAME);
    public static final McpEndpoint TRANSACTIONS_PROFILE = new DefaultMcpEndpoint(TRANSACTIONS_PROFILE_TOOL_NAME);
    public static final McpEndpoint ENTITIES_PROFILE = new DefaultMcpEndpoint(ENTITIES_PROFILE_TOOL_NAME);
    public static final McpEndpoint LOG_ENTRIES_TAIL = new DefaultMcpEndpoint(LOG_ENTRIES_TAIL_TOOL_NAME);
    public static final McpEndpoint QUARTZ_SCHEDULERS = new DefaultMcpEndpoint(QUARTZ_SCHEDULERS_TOOL_NAME);
    public static final McpEndpoint QUARTZ_JOBS = new DefaultMcpEndpoint(QUARTZ_JOBS_TOOL_NAME);
    public static final McpEndpoint QUARTZ_EXECUTION_HISTORY =
            new DefaultMcpEndpoint(QUARTZ_EXECUTION_HISTORY_TOOL_NAME);
    public static final McpEndpoint DELETE_QUARTZ_EXECUTION_HISTORY =
            new DefaultMcpEndpoint(DELETE_QUARTZ_EXECUTION_HISTORY_TOOL_NAME);
    public static final McpEndpoint EXECUTE_QUARTZ_JOB = new DefaultMcpEndpoint(EXECUTE_QUARTZ_JOB_TOOL_NAME);
    public static final McpEndpoint EXECUTE_QUARTZ_TRIGGER = new DefaultMcpEndpoint(EXECUTE_QUARTZ_TRIGGER_TOOL_NAME);
    public static final McpEndpoint PAUSE_QUARTZ_JOB = new DefaultMcpEndpoint(PAUSE_QUARTZ_JOB_TOOL_NAME);
    public static final McpEndpoint RESUME_QUARTZ_JOB = new DefaultMcpEndpoint(RESUME_QUARTZ_JOB_TOOL_NAME);
    public static final McpEndpoint PAUSE_QUARTZ_TRIGGER = new DefaultMcpEndpoint(PAUSE_QUARTZ_TRIGGER_TOOL_NAME);
    public static final McpEndpoint RESUME_QUARTZ_TRIGGER = new DefaultMcpEndpoint(RESUME_QUARTZ_TRIGGER_TOOL_NAME);
    public static final McpEndpoint MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION =
            new DefaultMcpEndpoint(MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION_TOOL_NAME);
    public static final McpEndpoint MODIFY_QUARTZ_TRIGGER_INTERVAL =
            new DefaultMcpEndpoint(MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME);
    public static final McpEndpoint VALIDATE_QUARTZ_CRON_EXPRESSION =
            new DefaultMcpEndpoint(VALIDATE_QUARTZ_CRON_EXPRESSION_TOOL_NAME);
    public static final McpEndpoint VALIDATE_QUARTZ_TRIGGER_PARAMETERS =
            new DefaultMcpEndpoint(VALIDATE_QUARTZ_TRIGGER_PARAMETERS_TOOL_NAME);
}
