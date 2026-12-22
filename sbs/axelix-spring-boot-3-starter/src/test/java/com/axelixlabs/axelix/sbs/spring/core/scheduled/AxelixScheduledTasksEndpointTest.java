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
package com.axelixlabs.axelix.sbs.spring.core.scheduled;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ConcurrentTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.test.context.TestPropertySource;

import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskCronExpressionModifyRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskDisableRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskEnableRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskExecuteRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskIntervalModifyRequest;
import com.axelixlabs.axelix.common.domain.http.HttpMethod;
import com.axelixlabs.axelix.sbs.spring.core.IgnoreTestContextArchitecture;
import com.axelixlabs.axelix.sbs.spring.core.auth.JwtAuthTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.AxelixScheduledTasksEndpointTest.AxelixScheduledTasksEndpointTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.reschedule.IntervalBasedTaskRescheduler;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.reschedule.TaskRescheduler;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.reschedule.TriggerBasedTaskRescheduler;
import com.axelixlabs.axelix.sbs.spring.core.utils.TestRestTemplateBuilder;
import com.axelixlabs.axelix.sbs.spring.core.utils.auth.ProtectedEndpointTests;

import static com.axelixlabs.axelix.sbs.spring.core.IgnoreTestContextArchitecture.POTENTIAL_CONTEXT_MUTATION;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.TREATING_NULL_AS_ABSENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

// TODO: Revisit this test design.
/**
 * Integration tests for {@link AxelixScheduledTasksEndpoint}
 *
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 * @author Sergey Cherkasov
 * @author Dmitry Mazurov
 * @since 14.10.2025
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {"management.endpoints.web.exposure.include=axelix-scheduled-tasks"})
@Import({AxelixScheduledTasksEndpointTestConfiguration.class, JwtAuthTestConfiguration.class})
@IgnoreTestContextArchitecture(reason = POTENTIAL_CONTEXT_MUTATION)
class AxelixScheduledTasksEndpointTest {

    // Cron
    private static final String CRON_TASK_ID =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testCronTask#cron0";
    private static final String CRON_TASK_ID_FOR_MODIFY =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testCronTaskForModify#cron0";

    // FixedDelay
    private static final String FIXED_DELAY_TASK_ID =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testFixedDelayTask#fixedDelay0";
    private static final String FIXED_DELAY_TASK_ID_FOR_MODIFY =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testFixedDelayTaskForModify#fixedDelay0";
    private static final String FIXED_DELAY_TASK_ID_FOR_EXECUTE =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testFixedDelayTaskForExecute#fixedDelay0";

    // FixedRate
    private static final String FIXED_RATE_TASK_ID =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testFixedRateTask#fixedRate0";
    private static final String FIXED_RATE_TASK_ID_FOR_MODIFY =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testFixedRateTaskForModify#fixedRate0";
    private static final String FIXED_RATE_TASK_ID_FOR_EXECUTE =
            AxelixScheduledTasksEndpointTestConfiguration.class.getName() + ".testFixedRateTaskForExecute#fixedRate0";

    // Custom
    private static final String CUSTOM_TASK_ID =
            AxelixScheduledTasksEndpointTestConfiguration.CustomTestTask.class.getName();

    private static final String CUSTOM_TRIGGER = "CustomTestTrigger";

    private static final String NON_EXISTENT_TASK_ID = "com.example.NonExistentTask.doWork";

    private static volatile boolean cronFlag = false;

    private static volatile boolean fixedDelayFlag = false;

    private static volatile boolean fixedRateFlag = false;

    private static volatile boolean manualFixedDelayFlag = false;

    private static volatile boolean manualFixedRateFlag = false;

    private static volatile boolean customTaskFlag = false;

    @Autowired
    private TestRestTemplateBuilder restTemplate;

    @Test
    void reportsDeclaredTimeZoneForEachCronAnnotation() {
        String tasks = getScheduledTasks();
        assertThatJson(tasks).node("cron").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(CRON_TASK_ID_FOR_MODIFY);
            assertThatJson(task).node("timeZone").isEqualTo("Asia/Tokyo");
            assertThatJson(task).node("timeZoneExplicit").isEqualTo(true);
        });
        assertThatJson(tasks).node("cron").isArray().anySatisfy(task -> {
            assertThatJson(task)
                    .node("runnable.target")
                    .isEqualTo(AxelixScheduledTasksEndpointTestConfiguration.class.getName()
                            + ".testCronTaskForModify#cron1");
            assertThatJson(task)
                    .node("timeZone")
                    .isEqualTo(ZoneId.systemDefault().getId());
            assertThatJson(task).node("timeZoneExplicit").isEqualTo(false);
        });
    }

    @Test
    void shouldEnableDisabledTask_testCronTask() throws InterruptedException {
        String taskId = CRON_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        cronFlag = false;
        Thread.sleep(1200);
        assertThat(cronFlag).isFalse();

        assertThatJson(getScheduledTasks()).node("cron").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task)
                    .node("runnable.className")
                    .isEqualTo(AxelixScheduledTasksEndpointTestConfiguration.class.getName());
            assertThatJson(task).node("runnable.methodName").isEqualTo("testCronTask");
            assertThatJson(task)
                    .node("timeZone")
                    .isEqualTo(ZoneId.systemDefault().getId());
            assertThatJson(task).node("timeZoneExplicit").isEqualTo(false);
            assertThatJson(task).node("enabled").isEqualTo(false);
        });
    }

    @Test
    void shouldForceRescheduleEnabledTask_testCronTask() throws InterruptedException {
        String taskId = CRON_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        cronFlag = false;
        Thread.sleep(1200);
        assertThat(cronFlag).isFalse();

        assertThatJson(getScheduledTasks()).node("cron").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(false);
        });

        enableScheduledTask(taskId);
        await().atMost(Duration.ofSeconds(5)).until(() -> cronFlag);

        assertThatJson(getScheduledTasks()).node("cron").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(true);
        });
    }

    @Test
    void shouldEnableDisabledTask_testFixedDelayTask() throws InterruptedException {
        String taskId = FIXED_DELAY_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        fixedDelayFlag = false;
        Thread.sleep(200);
        assertThat(fixedDelayFlag).isFalse();

        assertThatJson(getScheduledTasks()).node("fixedDelay").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(false);
        });
    }

    @Test
    void shouldForceRescheduleEnabledTask_testFixedDelayTask() throws InterruptedException {
        String taskId = FIXED_DELAY_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        fixedDelayFlag = false;
        Thread.sleep(200);
        assertThat(fixedDelayFlag).isFalse();

        assertThatJson(getScheduledTasks()).node("fixedDelay").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(false);
        });

        enableScheduledTask(taskId);
        await().atMost(Duration.ofSeconds(5)).until(() -> fixedDelayFlag);

        assertThatJson(getScheduledTasks()).node("fixedDelay").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(true);
        });
    }

    @Test
    void shouldEnableDisabledTask_testFixedRateTask() throws InterruptedException {
        String taskId = FIXED_RATE_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        fixedRateFlag = false;
        Thread.sleep(200);
        assertThat(fixedRateFlag).isFalse();

        assertThatJson(getScheduledTasks()).node("fixedRate").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(false);
        });
    }

    @Test
    void shouldForceRescheduleEnabledTask_testFixedRateTask() throws InterruptedException {
        String taskId = FIXED_RATE_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        fixedRateFlag = false;
        Thread.sleep(200);
        assertThat(fixedRateFlag).isFalse();

        assertThatJson(getScheduledTasks()).node("fixedRate").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(false);
        });

        enableScheduledTask(taskId);
        await().atMost(Duration.ofSeconds(5)).until(() -> fixedRateFlag);

        assertThatJson(getScheduledTasks()).node("fixedRate").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(taskId);
            assertThatJson(task).node("enabled").isEqualTo(true);
        });
    }

    @Test
    void shouldEnableDisabledTask_customTestTask() throws InterruptedException {
        String taskId = CUSTOM_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        customTaskFlag = false;
        Thread.sleep(200);
        assertThat(customTaskFlag).isFalse();

        assertThatJson(getScheduledTasks())
                .node("custom")
                .isArray()
                .allSatisfy(task -> assertThatJson(task).node("runnable.target").isNotEqualTo(taskId));
    }

    @Test
    void shouldForceRescheduleEnabledTask_customTestTask() throws InterruptedException {
        String taskId = CUSTOM_TASK_ID;

        forceDisableTask(taskId);
        Thread.sleep(200);
        customTaskFlag = false;
        Thread.sleep(200);
        assertThat(customTaskFlag).isFalse();

        assertThatJson(getScheduledTasks())
                .node("custom")
                .isArray()
                .allSatisfy(task -> assertThatJson(task).node("runnable.target").isNotEqualTo(taskId));

        enableScheduledTask(taskId);
        await().atMost(Duration.ofSeconds(5)).until(() -> customTaskFlag);

        assertThatJson(getScheduledTasks())
                .node("custom")
                .isArray()
                .allSatisfy(task -> assertThatJson(task).node("runnable.target").isNotEqualTo(taskId));
    }

    @Test
    void shouldModifyCronExpression_testCronTask() {
        String newCronExpression = "*/5 * * * * *";

        ScheduledTaskCronExpressionModifyRequest request = new ScheduledTaskCronExpressionModifyRequest()
                .trigger(CRON_TASK_ID_FOR_MODIFY)
                .cronExpression(newCronExpression);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/cron-expression",
                        defaultJsonEntity(request),
                        Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.NO_CONTENT, ResponseEntity::getStatusCode);
        assertThatJson(getScheduledTasks()).node("cron").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(CRON_TASK_ID_FOR_MODIFY);
            assertThatJson(task).node("expression").isEqualTo(newCronExpression);
            assertThatJson(task).node("timeZone").isEqualTo("Asia/Tokyo");
            assertThatJson(task).node("timeZoneExplicit").isEqualTo(true);
        });
    }

    @Test
    void shouldReturnBadRequest_modifyCronExpressionForCronTask_toInvalidValue() {
        // language=json
        String request = """
            {
              "trigger" : "%s",
              "cronExpression": "invalid value"
            }
            """.formatted(CRON_TASK_ID_FOR_MODIFY);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/cron-expression",
                        defaultJsonEntity(request),
                        Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @Test
    void shouldModifyInterval_testFixedDelay() {
        Long newInterval = 555555L;

        ScheduledTaskIntervalModifyRequest request = new ScheduledTaskIntervalModifyRequest()
                .trigger(FIXED_DELAY_TASK_ID_FOR_MODIFY)
                .interval(newInterval);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/interval", defaultJsonEntity(request), Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.NO_CONTENT, ResponseEntity::getStatusCode);
        assertThatJson(getScheduledTasks()).node("fixedDelay").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(FIXED_DELAY_TASK_ID_FOR_MODIFY);
            assertThatJson(task).node("interval").isEqualTo(newInterval);
        });
    }

    @Test
    void shouldReturnBadRequest_modifyIntervalForFixedDelay_toInvalidValue() {
        // language=json
        String request = """
                {
                  "trigger" : "%s",
                  "interval": "invalid value"
                }
                """.formatted(FIXED_DELAY_TASK_ID_FOR_MODIFY);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/interval", defaultJsonEntity(request), Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @Test
    void shouldModifyInterval_testFixedRate() {
        Long newInterval = 777777L;

        ScheduledTaskIntervalModifyRequest request = new ScheduledTaskIntervalModifyRequest()
                .trigger(FIXED_RATE_TASK_ID_FOR_MODIFY)
                .interval(newInterval);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/interval", defaultJsonEntity(request), Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.NO_CONTENT, ResponseEntity::getStatusCode);
        assertThatJson(getScheduledTasks()).node("fixedRate").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(FIXED_RATE_TASK_ID_FOR_MODIFY);
            assertThatJson(task).node("interval").isEqualTo(newInterval);
        });
    }

    @Test
    void shouldReturnBadRequest_modifyIntervalForFixedRate_toInvalidValue() {
        // language=json
        String request = """
                {
                  "trigger" : "%s",
                  "interval": "invalid value"
                }
                """.formatted(FIXED_RATE_TASK_ID_FOR_MODIFY);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/interval", defaultJsonEntity(request), Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @Test
    void shouldExecuteWithDisableTask_testFixedDelay() {
        // given.
        manualFixedDelayFlag = false;
        forceDisableTask(FIXED_DELAY_TASK_ID_FOR_EXECUTE);
        ScheduledTaskExecuteRequest request =
                new ScheduledTaskExecuteRequest().trigger(FIXED_DELAY_TASK_ID_FOR_EXECUTE);

        // when.
        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity("/actuator/axelix-scheduled-tasks/execute", defaultJsonEntity(request), Void.class);

        // then.
        assertThat(response).isNotNull().returns(HttpStatus.NO_CONTENT, ResponseEntity::getStatusCode);
        assertThatJson(getScheduledTasks()).node("fixedDelay").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(FIXED_DELAY_TASK_ID_FOR_EXECUTE);
            assertThatJson(task).node("interval").isEqualTo(2000000000);
            assertThatJson(task).node("enabled").isEqualTo(false);
            assertThatJson(task)
                    .when(TREATING_NULL_AS_ABSENT)
                    .node("nextExecutionTime")
                    .isAbsent();
        });
        await().atMost(Duration.ofSeconds(5)).until(() -> manualFixedDelayFlag);
    }

    @Test
    void shouldExecuteTask_testFixedRate() {
        // given.
        manualFixedRateFlag = false;
        ScheduledTaskExecuteRequest request = new ScheduledTaskExecuteRequest().trigger(FIXED_RATE_TASK_ID_FOR_EXECUTE);

        // when.
        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity("/actuator/axelix-scheduled-tasks/execute", defaultJsonEntity(request), Void.class);

        // then.
        assertThat(response).isNotNull().returns(HttpStatus.NO_CONTENT, ResponseEntity::getStatusCode);
        assertThatJson(getScheduledTasks()).node("fixedRate").isArray().anySatisfy(task -> {
            assertThatJson(task).node("runnable.target").isEqualTo(FIXED_RATE_TASK_ID_FOR_EXECUTE);
            assertThatJson(task).node("interval").isEqualTo(2000000000);
            assertThatJson(task).node("enabled").isEqualTo(true);
            assertThatJson(task)
                    .node("nextExecutionTime")
                    .isNumber()
                    .satisfies(value -> assertThat(value.longValueExact())
                            .isBetween(
                                    System.currentTimeMillis()
                                            + Duration.ofDays(1).toMillis(),
                                    System.currentTimeMillis() + 2000000000L));
        });
        await().atMost(Duration.ofSeconds(5)).until(() -> manualFixedRateFlag);
    }

    @Test
    void shouldReturnBadRequest_enableForNonExistentTask() {
        // language=json
        String request = """
                {
                  "trigger": "%s"
                }
                """.formatted(NON_EXISTENT_TASK_ID);

        // when
        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity("/actuator/axelix-scheduled-tasks/enable", defaultJsonEntity(request), Void.class);

        // then
        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @Test
    void shouldReturnBadRequest_disableForNonExistentTask() {
        // language=json
        String request = """
                {
                  "trigger": "%s"
                }
                """.formatted(NON_EXISTENT_TASK_ID);

        // when
        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity("/actuator/axelix-scheduled-tasks/disable", defaultJsonEntity(request), Void.class);

        // then
        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @Test
    void shouldReturnBadRequest_executeForNonExistentTask() {
        // language=json
        String request = """
                {
                  "trigger": "%s"
                }
                """.formatted(NON_EXISTENT_TASK_ID);

        // when
        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity("/actuator/axelix-scheduled-tasks/execute", defaultJsonEntity(request), Void.class);

        // then
        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @Test
    void shouldReturnBadRequest_modifyCronExpressionForNonExistentTask() {
        // given
        // language=json
        String request = """
                {
                  "trigger": "%s",
                  "cronExpression": "*/5 * * * * *"
                }
                """.formatted(NON_EXISTENT_TASK_ID);

        // when
        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/cron-expression",
                        defaultJsonEntity(request),
                        Void.class);

        // then
        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @Test
    void shouldReturnBadRequest_modifyIntervalForNonExistentTask() {
        // language=json
        String request = """
                {
                  "trigger": "%s",
                  "interval": 555555
                }
                """.formatted(NON_EXISTENT_TASK_ID);

        // when
        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/modify/interval", defaultJsonEntity(request), Void.class);

        // then
        assertThat(response).isNotNull().returns(HttpStatus.BAD_REQUEST, ResponseEntity::getStatusCode);
    }

    @ProtectedEndpointTests(method = HttpMethod.GET, path = "/actuator/axelix-scheduled-tasks/shedlock?taskId=test")
    void shedLockReadRequiresAuthentication() {}

    @ProtectedEndpointTests(method = HttpMethod.POST, path = "/actuator/axelix-scheduled-tasks/shedlock/release")
    void shedLockReleaseRequiresAuthentication() {}

    @ProtectedEndpointTests(method = HttpMethod.GET, path = "/actuator/axelix-scheduled-tasks")
    void negativeAuthTests() {}

    private void enableScheduledTask(String target) {
        ScheduledTaskEnableRequest request = new ScheduledTaskEnableRequest().trigger(target);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity("/actuator/axelix-scheduled-tasks/enable", defaultJsonEntity(request), Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.NO_CONTENT, ResponseEntity::getStatusCode);
    }

    private void forceDisableTask(String targetScheduledTask) {
        ScheduledTaskDisableRequest request = new ScheduledTaskDisableRequest().trigger(targetScheduledTask);

        ResponseEntity<Void> response = restTemplate
                .asMaster()
                .postForEntity(
                        "/actuator/axelix-scheduled-tasks/disable?force=true", defaultJsonEntity(request), Void.class);

        assertThat(response).isNotNull().returns(HttpStatus.NO_CONTENT, ResponseEntity::getStatusCode);
    }

    private String getScheduledTasks() {
        ResponseEntity<String> response =
                restTemplate.asMaster().getForEntity("/actuator/axelix-scheduled-tasks", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        return response.getBody();
    }

    private <T> HttpEntity<T> defaultJsonEntity(T request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(request, headers);
    }

    @TestConfiguration
    @EnableScheduling
    static class AxelixScheduledTasksEndpointTestConfiguration implements SchedulingConfigurer {

        @Bean
        static AxelixScheduledAnnotationProcessorRegistrar axelixScheduledAnnotationProcessorRegistrar() {
            return new AxelixScheduledAnnotationProcessorRegistrar();
        }

        @Bean
        static ScheduledTaskExecutionHistory scheduledTaskExecutionHistory() {
            return new ScheduledTaskExecutionHistory();
        }

        @Bean
        public TaskScheduler taskScheduler() {
            return new ConcurrentTaskScheduler();
        }

        @Bean
        TaskSchedulerProvider testTaskSchedulerProvider(TaskScheduler taskScheduler) {
            return () -> taskScheduler;
        }

        @Bean
        TaskRescheduler testTriggerBasedTaskRescheduler(TaskSchedulerProvider taskSchedulerProvider) {
            return new TriggerBasedTaskRescheduler(taskSchedulerProvider);
        }

        @Bean
        TaskRescheduler testIntervalBasedTaskRescheduler(TaskSchedulerProvider taskSchedulerProvider) {
            return new IntervalBasedTaskRescheduler(taskSchedulerProvider);
        }

        @Bean
        public ScheduledTaskService scheduledTaskService(
                ScheduledAnnotationBeanPostProcessor processor,
                List<TaskRescheduler> taskReschedulers,
                TaskSchedulerProvider taskSchedulerProvider) {
            return new ScheduledTaskService(List.of(processor), taskReschedulers, taskSchedulerProvider);
        }

        @Bean
        public ScheduledTasksAssembler serviceScheduledTasksAssembler(ScheduledTaskService service) {
            return new DefaultScheduledTasksAssembler(service);
        }

        @Bean
        public AxelixScheduledTasksEndpoint scheduledTasksEndpointExtension(
                ScheduledTaskService service,
                ScheduledTasksAssembler scheduledTasksAssembler,
                ObjectProvider<ShedLockService> shedLock) {
            return new AxelixScheduledTasksEndpoint(service, scheduledTasksAssembler, shedLock);
        }

        // Cron tasks
        @Scheduled(cron = "*/1 * * * * *")
        public void testCronTask() {
            cronFlag = true;
        }

        @Scheduled(cron = "*/2 * * * * *", zone = "${test.scheduler.zone:Asia/Tokyo}")
        @Scheduled(cron = "0 0 0 * * *", zone = "${test.empty.zone:}")
        public void testCronTaskForModify() {}

        // FixedDelay tasks
        @Scheduled(fixedDelay = 100)
        public void testFixedDelayTask() {
            fixedDelayFlag = true;
        }

        @Scheduled(fixedDelay = 20000000)
        public void testFixedDelayTaskForModify() {}

        @Scheduled(fixedDelay = 2000000000, initialDelay = 2000000000)
        public void testFixedDelayTaskForExecute() {
            manualFixedDelayFlag = true;
        }

        // FixedRate tasks
        @Scheduled(fixedRate = 100, initialDelay = 50)
        public void testFixedRateTask() {
            fixedRateFlag = true;
        }

        @Scheduled(fixedRate = 20000000)
        public void testFixedRateTaskForModify() {}

        @Scheduled(fixedRate = 2000000000, initialDelay = 2000000000)
        public void testFixedRateTaskForExecute() {
            manualFixedRateFlag = true;
        }

        // Custom task
        @Override
        public void configureTasks(ScheduledTaskRegistrar registrar) {
            registrar.addTriggerTask(new CustomTestTask(), new CustomTestTrigger());
        }

        static class CustomTestTask implements Runnable {
            @Override
            public void run() {
                customTaskFlag = true;
            }

            @Override
            public String toString() {
                return CUSTOM_TASK_ID;
            }
        }

        static class CustomTestTrigger implements Trigger {
            @Override
            @Nullable
            public Instant nextExecution(@NonNull TriggerContext triggerContext) {
                return Instant.now().plusMillis(100);
            }

            @Override
            public String toString() {
                return CUSTOM_TRIGGER;
            }
        }
    }
}
