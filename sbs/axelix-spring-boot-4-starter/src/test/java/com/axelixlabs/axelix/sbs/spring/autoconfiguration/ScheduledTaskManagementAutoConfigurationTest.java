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
package com.axelixlabs.axelix.sbs.spring.autoconfiguration;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Mono;

import org.springframework.boot.LazyInitializationBeanFactoryPostProcessor;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementContextAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.micrometer.observation.autoconfigure.ObservationAutoConfiguration;
import org.springframework.boot.micrometer.observation.autoconfigure.ScheduledTasksObservationAutoConfiguration;
import org.springframework.boot.servlet.autoconfigure.actuate.web.ServletManagementContextAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.tomcat.autoconfigure.actuate.web.server.TomcatServletManagementContextAutoConfiguration;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.SimpleApplicationEventMulticaster;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.config.TaskManagementConfigUtils;
import org.springframework.scheduling.config.TriggerTask;

import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskExecution;
import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskLaunchType;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockReleaseRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.AxelixScheduledAnnotationBeanPostProcessor;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.AxelixScheduledTasksEndpoint;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.IntervalBasedTaskRescheduler;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.ScheduledAnnotationRunnable;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.ScheduledTaskExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.ScheduledTaskService;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.ScheduledTasksAssembler;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.TaskRescheduler;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.TaskSchedulerProvider;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.TriggerBasedTaskRescheduler;

import static net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock.InterceptMode.PROXY_METHOD;
import static net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock.InterceptMode.PROXY_SCHEDULER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

/**
 * Integration tests for {@link ScheduledTaskManagementAutoConfiguration}
 *
 * @since 10.02.2026
 * @author Nikita Kirillov
 * @author Dmitry Kiselev
 * @author Vyacheslav Yanin
 * @author Dmitry Mazurov
 */
class ScheduledTaskManagementAutoConfigurationTest {

    private static final String ASYNC_TASK_ID = AsynchronousSchedulingConfig.class.getName() + ".tick#fixedRate0";

    private static final String ENDPOINT_EXPOSURE_PROPERTY =
            "management.endpoints.web.exposure.include=axelix-scheduled-tasks";
    private static final String TASK_SCHEDULER_BEAN_NAME = "taskScheduler";
    private static final String SPRING_BOOT_SCHEDULER_THREAD_PREFIX = "scheduling-";
    private static final String USER_TASK_SCHEDULER_BEAN_NAME = "userTaskScheduler";
    private static final String QUALIFIED_SCHEDULER_BEAN_NAME = "qualifiedScheduler";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withPropertyValues(ENDPOINT_EXPOSURE_PROPERTY)
            .withUserConfiguration(EnableSchedulingConfig.class)
            .withConfiguration(AutoConfigurations.of(
                    TaskSchedulingAutoConfiguration.class,
                    TaskExecutionAutoConfiguration.class,
                    ScheduledTaskManagementAutoConfiguration.class));

    @Test
    void shouldCreateAllBeansInDefaultScenario() {
        // given: ApplicationContextRunner configured with required properties and scheduling enabled

        // when
        contextRunner.run(context -> {
            // then
            assertThat(context).hasSingleBean(ScheduledTaskService.class);
            assertThat(context).hasSingleBean(ScheduledTasksAssembler.class);
            assertThat(context).hasSingleBean(AxelixScheduledTasksEndpoint.class);
            assertThat(context).hasSingleBean(ScheduledTaskExecutionHistory.class);

            assertThat(context).getBeans(TaskRescheduler.class).hasSize(2);
            assertThat(context).hasSingleBean(IntervalBasedTaskRescheduler.class);
            assertThat(context).hasSingleBean(TriggerBasedTaskRescheduler.class);

            // Axelix resources must not make the Spring Boot's own infrastructure beans back off
            assertThat(context).hasSingleBean(ThreadPoolTaskExecutor.class);
            assertThat(context).hasSingleBean(ThreadPoolTaskScheduler.class);
            assertThat(context).hasBean(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME);
            assertThat(context).hasBean(TASK_SCHEDULER_BEAN_NAME);
        });
    }

    @Test
    void shouldNotActivateAutoConfiguration_withoutRequiredProperty() {
        // given
        new ApplicationContextRunner()
                .withUserConfiguration(EnableSchedulingConfig.class)
                .withConfiguration(AutoConfigurations.of(
                        TaskSchedulingAutoConfiguration.class,
                        TaskExecutionAutoConfiguration.class,
                        ScheduledTaskManagementAutoConfiguration.class))
                // when
                .run(context -> {
                    // then
                    assertThat(context).doesNotHaveBean(ScheduledTaskManagementAutoConfiguration.class);
                    assertThat(context).doesNotHaveBean(ScheduledTaskService.class);
                    assertThat(context).doesNotHaveBean(AxelixScheduledTasksEndpoint.class);
                    assertThat(context).doesNotHaveBean(ScheduledTaskExecutionHistory.class);
                    assertThat(context).hasSingleBean(ThreadPoolTaskExecutor.class);
                    assertThat(context).hasSingleBean(ThreadPoolTaskScheduler.class);
                    assertThat(context).hasBean(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME);
                    assertThat(context).hasBean(TASK_SCHEDULER_BEAN_NAME);
                });
    }

    @Test
    void shouldCreateReschedulers_whenSchedulingNotEnabled() {
        // given
        new ApplicationContextRunner()
                .withPropertyValues(ENDPOINT_EXPOSURE_PROPERTY)
                .withConfiguration(AutoConfigurations.of(ScheduledTaskManagementAutoConfiguration.class))
                // when
                .run(context -> {
                    // then
                    // read path is available even without @EnableScheduling
                    assertThat(context).hasSingleBean(ScheduledTaskService.class);
                    assertThat(context).hasSingleBean(ScheduledTasksAssembler.class);
                    assertThat(context).hasSingleBean(AxelixScheduledTasksEndpoint.class);
                    assertThat(context).doesNotHaveBean(ThreadPoolTaskExecutor.class);
                    assertThat(context).doesNotHaveBean(ThreadPoolTaskScheduler.class);
                    assertThat(context)
                            .doesNotHaveBean(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME);
                    assertThat(context).doesNotHaveBean(TASK_SCHEDULER_BEAN_NAME);

                    // reschedulers take the scheduler of the application lazily, so they are
                    // created even without @EnableScheduling
                    assertThat(context).getBeans(TaskRescheduler.class).hasSize(2);
                    assertThat(context).hasSingleBean(IntervalBasedTaskRescheduler.class);
                    assertThat(context).hasSingleBean(TriggerBasedTaskRescheduler.class);

                    // there is no registrar without @EnableScheduling, so the scheduler is not available
                    TaskSchedulerProvider provider = context.getBean(TaskSchedulerProvider.class);
                    assertThatThrownBy(provider::getTaskScheduler).isInstanceOf(IllegalStateException.class);
                });
    }

    @Test // GH-1726
    void shouldRescheduleOnApplicationScheduler_whenApplicationUsesSpringBootScheduler() {
        contextRunner.run(context -> assertReschedulesOnThread(context, SPRING_BOOT_SCHEDULER_THREAD_PREFIX));
    }

    @Test // GH-1726
    void shouldRescheduleOnApplicationScheduler_whenLazyInitializationIsEnabled() {
        contextRunner
                .withInitializer(context ->
                        context.addBeanFactoryPostProcessor(new LazyInitializationBeanFactoryPostProcessor()))
                .run(context -> assertReschedulesOnThread(context, SPRING_BOOT_SCHEDULER_THREAD_PREFIX));
    }

    @Test // GH-1726
    void shouldRescheduleOnApplicationScheduler_whenUserDeclaresTaskScheduler() {
        // given: the user declares own TaskScheduler

        contextRunner
                .withUserConfiguration(ThreadPoolTaskSchedulerConfig.class)
                // when
                .run(context -> {
                    // then
                    assertThat(context).hasSingleBean(ThreadPoolTaskScheduler.class);
                    assertThat(context).hasBean(USER_TASK_SCHEDULER_BEAN_NAME);
                    assertThat(context).doesNotHaveBean(TASK_SCHEDULER_BEAN_NAME);

                    assertReschedulesOnThread(context, USER_TASK_SCHEDULER_BEAN_NAME + "-");
                });
    }

    @Test // GH-1726
    void shouldRescheduleOnQualifiedScheduler_whenScheduledAnnotationSpecifiesScheduler() {
        // given: there are two schedulers, so it is the qualifier of @Scheduled that decides, not the default

        new ApplicationContextRunner()
                .withPropertyValues(ENDPOINT_EXPOSURE_PROPERTY)
                .withUserConfiguration(QualifiedSchedulerConfig.class)
                .withConfiguration(AutoConfigurations.of(
                        TaskSchedulingAutoConfiguration.class,
                        TaskExecutionAutoConfiguration.class,
                        ScheduledTaskManagementAutoConfiguration.class))
                // when
                .run(context -> {
                    assertThat(context).doesNotHaveBean(TASK_SCHEDULER_BEAN_NAME);
                    assertThat(context)
                            .doesNotHaveBean(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME);

                    BlockingQueue<String> executions = context.getBean(QualifiedSchedulerConfig.class).executionThreads;

                    assertReschedulesOnThread(context, executions, QUALIFIED_SCHEDULER_BEAN_NAME + "-");
                });
    }

    @Test // GH-1726
    void shouldExecuteOnApplicationScheduler_whenApplicationUsesSpringBootScheduler() {
        contextRunner.run(context -> assertExecutesOnThread(context, SPRING_BOOT_SCHEDULER_THREAD_PREFIX));
    }

    @Test // GH-1726
    void shouldExecuteOnApplicationScheduler_whenUserDeclaresTaskScheduler() {
        // given: the user declares own TaskScheduler

        contextRunner
                .withUserConfiguration(ThreadPoolTaskSchedulerConfig.class)
                // when
                .run(context -> assertExecutesOnThread(context, USER_TASK_SCHEDULER_BEAN_NAME + "-"));
    }

    @Test // GH-1726
    void shouldExecuteOnQualifiedScheduler_whenScheduledAnnotationSpecifiesScheduler() {
        // given: there are two schedulers, so it is the qualifier of @Scheduled that decides, not the default

        new ApplicationContextRunner()
                .withPropertyValues(ENDPOINT_EXPOSURE_PROPERTY)
                .withUserConfiguration(QualifiedSchedulerConfig.class)
                .withConfiguration(AutoConfigurations.of(
                        TaskSchedulingAutoConfiguration.class,
                        TaskExecutionAutoConfiguration.class,
                        ScheduledTaskManagementAutoConfiguration.class))
                // when
                .run(context -> {
                    BlockingQueue<String> executions = context.getBean(QualifiedSchedulerConfig.class).executionThreads;

                    assertExecutesOnThread(context, executions, QUALIFIED_SCHEDULER_BEAN_NAME + "-");
                });
    }

    @Test // GH-1497
    void shouldCancelAllManagedTasksWhenContextCloses() {
        contextRunner.run(context -> {
            ScheduledTaskService service = context.getBean(ScheduledTaskService.class);

            Collection<ScheduledAnnotationRunnable> snapshot = new ArrayList<>(service.getAll());

            assertThat(snapshot).isNotEmpty();
            for (ScheduledAnnotationRunnable task : snapshot) {
                assertThat(task.isEnabled()).isTrue();
            }

            context.close();

            for (ScheduledAnnotationRunnable task : snapshot) {
                assertThat(task.isEnabled()).isFalse();
            }
        });
    }

    @Test
    void shouldRegisterSeparateTaskForEveryRepeatableScheduledAnnotation() {
        contextRunner.withUserConfiguration(RepeatableSchedulingConfig.class).run(context -> {
            // then
            assertThat(context.getBean(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME))
                    .isInstanceOf(AxelixScheduledAnnotationBeanPostProcessor.class);

            String jobs = RepeatableSchedulingConfig.class.getName();
            assertThat(context.getBean(ScheduledTaskService.class).getAll())
                    .filteredOn(task -> task.getId().startsWith(jobs))
                    .extracting(
                            ScheduledAnnotationRunnable::getId,
                            task -> task.getTask().getClass())
                    .containsExactlyInAnyOrder(
                            tuple(jobs + ".cronAndFixedDelay#cron0", CronTask.class),
                            tuple(jobs + ".cronAndFixedDelay#fixedDelay0", FixedDelayTask.class),
                            tuple(jobs + ".twoCrons#cron0", CronTask.class),
                            tuple(jobs + ".twoCrons#cron1", CronTask.class),
                            tuple(jobs + ".single#fixedRate0", FixedRateTask.class));

            assertThat(context.getBean(ScheduledTaskService.class)
                            .find(jobs + ".twoCrons#cron1")
                            .orElseThrow()
                            .getTask())
                    .isInstanceOfSatisfying(
                            CronTask.class,
                            task -> assertThat(task.getExpression()).isEqualTo("0 0 3 * * *"));
        });
    }

    @Test
    void shouldDisableOnlyTheTaskOfTheGivenRepeatableScheduledAnnotation() {
        contextRunner.withUserConfiguration(RepeatableSchedulingConfig.class).run(context -> {
            String jobs = RepeatableSchedulingConfig.class.getName();
            ScheduledTaskService service = context.getBean(ScheduledTaskService.class);

            // when
            context.getBean(ScheduledTaskService.class).disableTask(jobs + ".twoCrons#cron1", false);

            // then
            assertThat(service.find(jobs + ".twoCrons#cron1").orElseThrow().isEnabled())
                    .isFalse();
            assertThat(service.find(jobs + ".twoCrons#cron0").orElseThrow().isEnabled())
                    .isTrue();
        });
    }

    @Test
    void shouldKeepTheIdOfTheRepeatableScheduledAnnotationTaskWhenRescheduled() {
        contextRunner.withUserConfiguration(RepeatableSchedulingConfig.class).run(context -> {
            String jobs = RepeatableSchedulingConfig.class.getName();
            ScheduledTaskService service = context.getBean(ScheduledTaskService.class);

            // when
            context.getBean(ScheduledTaskService.class).modifyCronExpression(jobs + ".twoCrons#cron1", "0 0 4 * * *");

            // then
            assertThat(service.find(jobs + ".twoCrons#cron1").orElseThrow().getTask())
                    .isInstanceOfSatisfying(
                            CronTask.class,
                            task -> assertThat(task.getExpression()).isEqualTo("0 0 4 * * *"));
            assertThat(service.find(jobs + ".twoCrons#cron1").orElseThrow().getId())
                    .isEqualTo(jobs + ".twoCrons#cron1");
            assertThat(service.find(jobs + ".twoCrons#cron0").orElseThrow().getTask())
                    .isInstanceOfSatisfying(
                            CronTask.class,
                            task -> assertThat(task.getExpression()).isEqualTo("0 0 2 * * *"));
        });
    }

    @Test
    void shouldRecordTheExecutionsOfScheduledTasks() {
        contextRunner.withUserConfiguration(RecordedSchedulingConfig.class).run(context -> {
            String jobs = RecordedSchedulingConfig.class.getName();

            // when: the tasks run right after the start

            // then
            assertThat(awaitExecutions(context, jobs + ".succeeding#fixedDelay0", 1))
                    .singleElement()
                    .satisfies(execution -> {
                        assertThat(execution.getSuccess()).isTrue();
                        assertThat(execution.getStartedAt()).isNotBlank();
                        assertThat(execution.getDurationMillis()).isNotNegative();
                        assertThat(execution.getErrorType()).isNull();
                        assertThat(execution.getErrorMessage()).isNull();
                    });
            assertThat(awaitExecutions(context, jobs + ".failing#fixedDelay0", 1))
                    .singleElement()
                    .satisfies(execution -> {
                        assertThat(execution.getSuccess()).isFalse();
                        assertThat(execution.getErrorType()).isEqualTo("IllegalStateException");
                        assertThat(execution.getErrorMessage()).isEqualTo("boom");
                    });
        });
    }

    @Test
    void shouldRecordTheExecutionsOfReactiveScheduledTasksWhenTheirPublishersComplete() {
        contextRunner
                .withConfiguration(AutoConfigurations.of(
                        ObservationAutoConfiguration.class, ScheduledTasksObservationAutoConfiguration.class))
                .withUserConfiguration(ReactiveSchedulingConfig.class)
                .run(ScheduledTaskManagementAutoConfigurationTest::assertRecordsTheReactiveExecutions);
    }

    @Test
    void shouldRecordTheExecutionsOfReactiveScheduledTasksWithoutTheObservationRegistryOfTheApplication() {
        contextRunner
                .withUserConfiguration(ReactiveSchedulingConfig.class)
                .run(ScheduledTaskManagementAutoConfigurationTest::assertRecordsTheReactiveExecutions);
    }

    @Test
    void shouldRecordTheExecutionOfOneTimeTask() {
        contextRunner.withUserConfiguration(RecordedSchedulingConfig.class).run(context -> {
            String jobs = RecordedSchedulingConfig.class.getName();

            // when: the task runs once right after the start

            // then
            assertThat(awaitExecutions(context, jobs + ".once#oneTime0", 1))
                    .singleElement()
                    .satisfies(execution -> assertThat(execution.getSuccess()).isTrue());
        });
    }

    @Test
    void shouldRecordTheExecutionsOfEveryRepeatableScheduledAnnotationOnce() {
        contextRunner.withUserConfiguration(RepeatableSchedulingConfig.class).run(context -> {
            String jobs = RepeatableSchedulingConfig.class.getName();

            // when: the interval tasks run right after the start, the cron ones do not run at all

            // then
            assertThat(awaitExecutions(context, jobs + ".cronAndFixedDelay#fixedDelay0", 1))
                    .hasSize(1);
            assertThat(awaitExecutions(context, jobs + ".single#fixedRate0", 1)).hasSize(1);
            assertThat(executionsOf(context, jobs + ".cronAndFixedDelay#cron0")).isEmpty();
        });
    }

    @Test
    void shouldRecordTheManualExecutionOfScheduledTask() {
        contextRunner.withUserConfiguration(RecordedSchedulingConfig.class).run(context -> {
            String taskId = RecordedSchedulingConfig.class.getName() + ".succeeding#fixedDelay0";
            ScheduledTaskService service = context.getBean(ScheduledTaskService.class);
            assertThat(awaitExecutions(context, taskId, 1)).hasSize(1);
            service.disableTask(taskId, false);

            // when
            service.executeScheduledTask(taskId);

            // then
            assertThat(awaitExecutions(context, taskId, 2))
                    .extracting(ScheduledTaskExecution::getLaunchType)
                    .containsExactly(ScheduledTaskLaunchType.SCHEDULED, ScheduledTaskLaunchType.MANUAL);
        });
    }

    @Test
    void shouldRecordTheManualExecutionOfReactiveScheduledTask() {
        contextRunner.withUserConfiguration(ReactiveSchedulingConfig.class).run(context -> {
            String taskId = ReactiveSchedulingConfig.class.getName() + ".succeeding#fixedRate0";
            assertThat(awaitExecutions(context, taskId, 1)).hasSize(1);

            // when
            context.getBean(ScheduledTaskService.class).executeScheduledTask(taskId);

            // then
            assertThat(awaitExecutions(context, taskId, 2))
                    .extracting(ScheduledTaskExecution::getLaunchType)
                    .containsExactly(ScheduledTaskLaunchType.SCHEDULED, ScheduledTaskLaunchType.MANUAL);
        });
    }

    @Test
    void shouldNotRecordTheExecutionsOfTasksRegisteredViaSchedulingConfigurer() {
        contextRunner.withUserConfiguration(SchedulingConfigurerConfig.class).run(context -> {
            BlockingQueue<String> executions = context.getBean(SchedulingConfigurerConfig.class).executions;
            String taskId = context.getBean(ScheduledTaskService.class).getAll().stream()
                    .map(ScheduledAnnotationRunnable::getId)
                    .filter(id -> !id.startsWith(EnableSchedulingConfig.class.getName()))
                    .findFirst()
                    .orElseThrow();
            assertThat(executions.poll(5, TimeUnit.SECONDS)).isNotNull();

            // when
            context.getBean(ScheduledTaskService.class).executeScheduledTask(taskId);

            // then: the task is still run manually, but none of its executions is recorded
            assertThat(executions.poll(5, TimeUnit.SECONDS)).isNotNull();
            Thread.sleep(200);
            assertThat(context.getBean(ScheduledTaskExecutionHistory.class).getExecutions())
                    .extracting(ScheduledTaskExecution::getTaskId)
                    .doesNotContain(taskId);
        });
    }

    @Test
    void shouldNotReplaceTheScheduledAnnotationProcessorDeclaredByUser() {
        new ApplicationContextRunner()
                .withPropertyValues(ENDPOINT_EXPOSURE_PROPERTY)
                .withUserConfiguration(UserScheduledAnnotationProcessorConfig.class)
                .withConfiguration(AutoConfigurations.of(ScheduledTaskManagementAutoConfiguration.class))
                .run(context -> {
                    // then
                    assertThat(context.getBean(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME))
                            .isNotInstanceOf(AxelixScheduledAnnotationBeanPostProcessor.class);

                    String taskId = UserScheduledAnnotationProcessorConfig.class.getName() + ".task";
                    assertThat(context.getBean(ScheduledTaskService.class).getAll())
                            .extracting(ScheduledAnnotationRunnable::getId)
                            .containsExactly(taskId);

                    // the task is still managed, but its executions are not recorded
                    BlockingQueue<String> executions =
                            context.getBean(UserScheduledAnnotationProcessorConfig.class).executions;
                    assertThat(executions.poll(5, TimeUnit.SECONDS)).isNotNull();
                    context.getBean(ScheduledTaskService.class).disableTask(taskId, false);
                    assertThat(context.getBean(ScheduledTaskService.class)
                                    .find(taskId)
                                    .orElseThrow()
                                    .isEnabled())
                            .isFalse();
                    assertThat(context.getBean(ScheduledTaskExecutionHistory.class)
                                    .getExecutions())
                            .isEmpty();
                });
    }

    private static void assertReschedulesOnThread(AssertableApplicationContext context, String threadNamePrefix)
            throws InterruptedException {
        assertReschedulesOnThread(
                context, context.getBean(EnableSchedulingConfig.class).executionThreads, threadNamePrefix);
    }

    private static void assertReschedulesOnThread(
            AssertableApplicationContext context, BlockingQueue<String> executions, String threadNamePrefix)
            throws InterruptedException {
        ScheduledTaskService service = context.getBean(ScheduledTaskService.class);
        ScheduledAnnotationRunnable task =
                context.getBean(ScheduledTaskService.class).getAll().iterator().next();

        // the initial run takes place on the scheduler of the application
        assertThat(executions.poll(5, TimeUnit.SECONDS)).startsWith(threadNamePrefix);

        service.modifyInterval(task.getId(), Duration.ofMillis(50));

        // the re-scheduled task keeps running on the very same scheduler
        assertThat(executions.poll(5, TimeUnit.SECONDS)).startsWith(threadNamePrefix);
    }

    private static void assertExecutesOnThread(AssertableApplicationContext context, String threadNamePrefix)
            throws InterruptedException {
        assertExecutesOnThread(
                context, context.getBean(EnableSchedulingConfig.class).executionThreads, threadNamePrefix);
    }

    private static void assertExecutesOnThread(
            AssertableApplicationContext context, BlockingQueue<String> executions, String threadNamePrefix)
            throws InterruptedException {
        ScheduledTaskService service = context.getBean(ScheduledTaskService.class);
        ScheduledAnnotationRunnable task =
                context.getBean(ScheduledTaskService.class).getAll().iterator().next();

        // the initial run takes place on the scheduler of the application
        assertThat(executions.poll(5, TimeUnit.SECONDS)).startsWith(threadNamePrefix);

        service.executeScheduledTask(task.getId());

        // the manual run takes place on the very same scheduler
        assertThat(executions.poll(5, TimeUnit.SECONDS)).startsWith(threadNamePrefix);
    }

    private static void assertRecordsTheReactiveExecutions(AssertableApplicationContext context)
            throws InterruptedException {
        String jobs = ReactiveSchedulingConfig.class.getName();

        // when: the tasks run right after the start

        // then
        assertThat(awaitExecutions(context, jobs + ".succeeding#fixedRate0", 1))
                .singleElement()
                .satisfies(execution -> {
                    assertThat(execution.getSuccess()).isTrue();
                    assertThat(execution.getDurationMillis())
                            .isGreaterThanOrEqualTo(ReactiveSchedulingConfig.DELAY_MILLIS);
                });
        assertThat(awaitExecutions(context, jobs + ".failing#fixedRate0", 1))
                .singleElement()
                .satisfies(execution -> {
                    assertThat(execution.getSuccess()).isFalse();
                    assertThat(execution.getErrorType()).isEqualTo("IllegalStateException");
                    assertThat(execution.getErrorMessage()).isEqualTo("reactive boom");
                    assertThat(execution.getDurationMillis())
                            .isGreaterThanOrEqualTo(ReactiveSchedulingConfig.DELAY_MILLIS);
                });
    }

    private static List<ScheduledTaskExecution> awaitExecutions(
            AssertableApplicationContext context, String taskId, int count) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        List<ScheduledTaskExecution> executions = executionsOf(context, taskId);
        while (executions.size() < count && System.nanoTime() < deadline) {
            Thread.sleep(10);
            executions = executionsOf(context, taskId);
        }
        return executions;
    }

    private static List<ScheduledTaskExecution> executionsOf(AssertableApplicationContext context, String taskId) {
        return context.getBean(ScheduledTaskExecutionHistory.class).getExecutions().stream()
                .filter(execution -> execution.getTaskId().equals(taskId))
                .toList();
    }

    @Nested
    class AsynchronousEvents {

        @Test
        void shouldSeeTheOriginalScheduleAfterAsynchronousRegistration() {
            runAfterRegistration(context -> {
                // given.
                ScheduledTaskService service = context.getBean(ScheduledTaskService.class);

                // when.
                ScheduledAnnotationRunnable task = service.find(ASYNC_TASK_ID).orElseThrow();

                // then.
                assertThat(task.isEnabled()).isTrue();
            });
        }

        @Test
        void shouldCancelTheOriginalSchedule() {
            runAfterRegistration(context -> {
                // given.
                ScheduledTaskService service = context.getBean(ScheduledTaskService.class);
                BlockingQueue<Boolean> executions = context.getBean(AsynchronousSchedulingConfig.class).executions;

                // when.
                service.disableTask(ASYNC_TASK_ID, false);
                drainExecutions(context, executions);

                // then.
                assertThat(service.find(ASYNC_TASK_ID).orElseThrow().isEnabled())
                        .isFalse();
                assertThat(executions.poll()).isNull();
                await().during(Duration.ofMillis(300))
                        .atMost(Duration.ofSeconds(2))
                        .until(executions::isEmpty);
            });
        }

        @Test
        void shouldCancelTheOriginalScheduleWhenIntervalChanges() {
            runAfterRegistration(context -> {
                // given.
                ScheduledTaskService service = context.getBean(ScheduledTaskService.class);
                BlockingQueue<Boolean> executions = context.getBean(AsynchronousSchedulingConfig.class).executions;
                Duration newInterval = Duration.ofHours(1);

                // when.
                service.modifyInterval(ASYNC_TASK_ID, newInterval);
                drainExecutions(context, executions);

                // then.
                ScheduledAnnotationRunnable task = service.find(ASYNC_TASK_ID).orElseThrow();
                assertThat(task.isEnabled()).isTrue();
                assertThat(task.getTask())
                        .isInstanceOfSatisfying(
                                FixedRateTask.class,
                                schedule -> assertThat(schedule.getIntervalDuration())
                                        .isEqualTo(newInterval));
                await().during(Duration.ofMillis(300))
                        .atMost(Duration.ofSeconds(2))
                        .until(executions::isEmpty);
            });
        }

        @Test
        void shouldKeepAnExhaustedReplacementDisabled() {
            runAfterRegistration(context -> {
                // given.
                ScheduledAnnotationRunnable task = context.getBean(ScheduledTaskService.class)
                        .find(ASYNC_TASK_ID)
                        .orElseThrow();
                TriggerTask replacement = new TriggerTask(task.schedulable(), triggerContext -> null);
                TriggerBasedTaskRescheduler rescheduler = context.getBean(TriggerBasedTaskRescheduler.class);
                BlockingQueue<Boolean> executions = context.getBean(AsynchronousSchedulingConfig.class).executions;

                // when.
                rescheduler.reschedule(task, replacement);
                drainExecutions(context, executions);

                // then.
                assertThat(task.isEnabled()).isFalse();
                assertThat(task.getTask()).isSameAs(replacement);
                await().during(Duration.ofMillis(300))
                        .atMost(Duration.ofSeconds(2))
                        .until(executions::isEmpty);
            });
        }

        private void runAfterRegistration(Consumer<AssertableApplicationContext> assertions) {
            contextRunner
                    .withUserConfiguration(AsynchronousSchedulingConfig.class)
                    .run(context -> {
                        AsynchronousSchedulingConfig scheduling = context.getBean(AsynchronousSchedulingConfig.class);
                        ScheduledTaskService service = context.getBean(ScheduledTaskService.class);
                        try {
                            // Wait until Spring pauses in configureTasks(), before creating the task's future.
                            assertThat(scheduling.registrationStarted.await(5, TimeUnit.SECONDS))
                                    .isTrue();
                            // Axelix runs on another event thread. Let it discover the task while Spring is paused.
                            await().atMost(Duration.ofSeconds(5))
                                    .until(() -> service.find(ASYNC_TASK_ID).isPresent());
                        } finally {
                            // Unblock Spring so it can register the schedule and assign the future.
                            scheduling.allowRegistration.countDown();
                        }
                        ThreadPoolTaskExecutor executor = context.getBean(ThreadPoolTaskExecutor.class);
                        // Wait for the refresh listeners to finish, including Spring's task registration.
                        await().atMost(Duration.ofSeconds(5))
                                .until(() -> executor.getActiveCount() == 0
                                        && executor.getThreadPoolExecutor()
                                                .getQueue()
                                                .isEmpty());
                        // Confirm the task actually runs, then execute this test's scenario.
                        assertThat(scheduling.executions.poll(5, TimeUnit.SECONDS))
                                .isTrue();
                        assertions.accept(context);
                    });
        }

        private void drainExecutions(AssertableApplicationContext context, BlockingQueue<Boolean> executions) {
            TaskScheduler scheduler =
                    context.getBean(TaskSchedulerProvider.class).getTaskScheduler();
            try {
                scheduler.schedule(() -> {}, scheduler.getClock().instant()).get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            executions.clear();
        }
    }

    @TestConfiguration
    @EnableScheduling
    static class AsynchronousSchedulingConfig implements SchedulingConfigurer {

        private final CountDownLatch registrationStarted = new CountDownLatch(1);
        private final CountDownLatch allowRegistration = new CountDownLatch(1);
        private final BlockingQueue<Boolean> executions = new LinkedBlockingQueue<>();

        @Bean
        static ThreadPoolTaskExecutor applicationEventExecutor() {
            ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
            executor.setCorePoolSize(2);
            executor.setMaxPoolSize(2);
            return executor;
        }

        @Bean
        static SimpleApplicationEventMulticaster applicationEventMulticaster(ThreadPoolTaskExecutor executor) {
            SimpleApplicationEventMulticaster multicaster = new SimpleApplicationEventMulticaster();
            multicaster.setTaskExecutor(executor);
            return multicaster;
        }

        @Bean
        static ThreadPoolTaskScheduler taskScheduler() {
            return new ThreadPoolTaskScheduler();
        }

        @Override
        public void configureTasks(ScheduledTaskRegistrar registrar) {
            // Tell the test that Spring has reached task registration.
            registrationStarted.countDown();
            try {
                // Pause Spring here until the test lets Axelix discover the task first.
                if (!allowRegistration.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Timed out waiting for task discovery");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }

        @Scheduled(fixedRate = 50)
        public void tick() {
            executions.add(true);
        }
    }

    /**
     * Scheduling management must wait for the application's refresh, after the management child has started.
     */
    @Nested
    class SeparateManagementPort {

        private static final String TASK_ID = SchedulingConfiguration.class.getName() + ".tick#fixedRate0";

        private ConfigurableApplicationContext parentContext;

        @BeforeEach
        void startApplication() {
            parentContext = new SpringApplicationBuilder(SchedulingConfiguration.class)
                    .web(WebApplicationType.SERVLET)
                    .registerShutdownHook(false)
                    .properties(ENDPOINT_EXPOSURE_PROPERTY, "spring.task.scheduling.pool.size=1")
                    .run("--server.port=0", "--management.server.port=0");

            Integer serverPort = parentContext.getEnvironment().getProperty("local.server.port", Integer.class);
            Integer managementPort = parentContext.getEnvironment().getProperty("local.management.port", Integer.class);
            assertThat(serverPort).isPositive();
            assertThat(managementPort).isPositive().isNotEqualTo(serverPort);
        }

        @AfterEach
        void closeApplication() {
            parentContext.close();
        }

        @Test
        void shouldDiscoverEnabledTasksAfterManagementContextStarts() throws InterruptedException {
            // given.
            BlockingQueue<Boolean> executions = parentContext.getBean(SchedulingConfiguration.class).executions;
            Boolean initialExecution = executions.poll(5, TimeUnit.SECONDS);

            // when.
            ScheduledAnnotationRunnable task = parentContext
                    .getBean(ScheduledTaskService.class)
                    .find(TASK_ID)
                    .orElseThrow();

            // then.
            assertThat(initialExecution).isTrue();
            assertThat(task.isEnabled()).isTrue();
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void shouldStopExecutionsWhenTaskIsDisabled(boolean force) throws Exception {
            // given.
            BlockingQueue<Boolean> executions = parentContext.getBean(SchedulingConfiguration.class).executions;
            Boolean initialExecution = executions.poll(5, TimeUnit.SECONDS);
            ScheduledTaskService service = parentContext.getBean(ScheduledTaskService.class);
            TaskScheduler scheduler =
                    parentContext.getBean(TaskSchedulerProvider.class).getTaskScheduler();

            // when.
            service.disableTask(TASK_ID, force);
            // Wait for any in-flight execution on the single scheduler thread before clearing its results.
            scheduler.schedule(() -> {}, scheduler.getClock().instant()).get(5, TimeUnit.SECONDS);
            executions.clear();

            // then.
            assertThat(initialExecution).isTrue();
            assertThat(executions.poll(300, TimeUnit.MILLISECONDS)).isNull();
            assertThat(service.find(TASK_ID).orElseThrow().isEnabled()).isFalse();
        }

        @Test
        void shouldKeepReplacementScheduleWhenChildContextRefreshes() {
            // given.
            ScheduledTaskService service = parentContext.getBean(ScheduledTaskService.class);
            Duration newInterval = Duration.ofHours(1);
            service.modifyInterval(TASK_ID, newInterval);

            try (AnnotationConfigApplicationContext child = new AnnotationConfigApplicationContext()) {
                child.setParent(parentContext);

                // when.
                child.refresh();

                // then.
                ScheduledAnnotationRunnable task = service.find(TASK_ID).orElseThrow();
                assertThat(task.isEnabled()).isTrue();
                assertThat(task.getTask())
                        .isInstanceOfSatisfying(
                                FixedRateTask.class,
                                fixedRate -> assertThat(fixedRate.getIntervalDuration())
                                        .isEqualTo(newInterval));
            }
        }

        @TestConfiguration(proxyBeanMethods = false)
        @EnableScheduling
        @ImportAutoConfiguration({
            TomcatServletWebServerAutoConfiguration.class,
            TomcatServletManagementContextAutoConfiguration.class,
            TaskSchedulingAutoConfiguration.class,
            ManagementContextAutoConfiguration.class,
            ServletManagementContextAutoConfiguration.class,
            EndpointAutoConfiguration.class,
            WebEndpointAutoConfiguration.class,
            ScheduledTaskManagementAutoConfiguration.class
        })
        static class SchedulingConfiguration {

            private final BlockingQueue<Boolean> executions = new LinkedBlockingQueue<>();

            @Scheduled(fixedRate = 50)
            public void tick() {
                executions.add(true);
            }
        }
    }

    /**
     * Tests that the {@code @Scheduled} tasks locked by ShedLock stay locked with Axelix.
     */
    @Nested
    class ShedLock {

        private static final String[] NOT_SCHEDULED_SOON = {"locked-task.rate=PT1H", "locked-task.initial-delay=PT1H"};

        private final ApplicationContextRunner lockedTaskContextRunner =
                contextRunner.withUserConfiguration(LockedTaskConfig.class);

        private final ApplicationContextRunner jdbcTaskContextRunner = contextRunner
                .withUserConfiguration(ShedLockMethodProxyConfig.class)
                .withPropertyValues(NOT_SCHEDULED_SOON)
                .withBean(LockCounters.class)
                .withBean(LockedTask.class);

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void releasesByNameOnTheProvidersOwnTable(boolean useDbTime) throws Exception {
            // given.
            JdbcDataSource source = new JdbcDataSource();
            source.setURL("jdbc:h2:mem:" + UUID.randomUUID());
            try (var connection = source.getConnection()) {
                JdbcTemplate jdbc = new JdbcTemplate(source);
                jdbc.execute("CREATE TABLE task_locks (name VARCHAR PRIMARY KEY, locked_by VARCHAR,"
                        + " locked_at TIMESTAMP(6), lock_until TIMESTAMP(6))");
                var config = JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(jdbc)
                        .withTableName("task_locks")
                        .withLockedByValue("billing-api-02");
                if (useDbTime) {
                    config.usingDbTime();
                }
                LockProvider provider = new JdbcTemplateLockProvider(config.build());
                LockConfiguration lease =
                        new LockConfiguration(Instant.now(), "lockedTask", Duration.ofHours(1), Duration.ZERO);
                provider.lock(lease).orElseThrow();

                jdbcTaskContextRunner
                        .withBean(LockProvider.class, () -> provider)
                        .run(context -> {
                            AxelixScheduledTasksEndpoint endpoint = context.getBean(AxelixScheduledTasksEndpoint.class);
                            String id = taskId(context);
                            ShedLockState state = endpoint.getShedLock(id).getBody();
                            ShedLockReleaseRequest request = new ShedLockReleaseRequest().name(state.getName());

                            // when.
                            var result = endpoint.releaseShedLock(request);

                            // then.
                            assertThat(state.getReleaseSupported()).isTrue();
                            assertThat(state.getHeld()).isTrue();
                            assertThat(state.getName()).isEqualTo("lockedTask");
                            assertThat(state.getLockedBy()).isEqualTo("billing-api-02");
                            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
                            ShedLockState available = endpoint.getShedLock(id).getBody();
                            assertThat(available.getReleaseSupported()).isTrue();
                            assertThat(available.getHeld()).isFalse();
                            assertThat(available.getLockedBy()).isEqualTo("billing-api-02");
                            assertThat(available.getLockedAt()).isEqualTo(state.getLockedAt());
                            assertThat(provider.lock(new LockConfiguration(
                                            Instant.now(), "lockedTask", Duration.ofMinutes(1), Duration.ZERO)))
                                    .isPresent();
                        });
            }
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"  "})
        void refusesReleaseWithoutALockName(String name) {
            // given.
            LockProvider provider = new JdbcTemplateLockProvider(new JdbcDataSource());
            jdbcTaskContextRunner.withBean(LockProvider.class, () -> provider).run(context -> {
                var endpoint = context.getBean(AxelixScheduledTasksEndpoint.class);
                var request = new ShedLockReleaseRequest().name(name);

                // when.
                var response = endpoint.releaseShedLock(request);

                // then.
                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            });
        }

        @Test
        void releasesLockHeldByAnotherInstanceWithoutAMatchingLocalTask() throws Exception {
            // given.
            JdbcDataSource source = new JdbcDataSource();
            source.setURL("jdbc:h2:mem:" + UUID.randomUUID());
            try (var connection = source.getConnection()) {
                JdbcTemplate jdbc = new JdbcTemplate(source);
                jdbc.execute("CREATE TABLE shedlock (name VARCHAR PRIMARY KEY, locked_by VARCHAR,"
                        + " locked_at TIMESTAMP(6), lock_until TIMESTAMP(6))");
                LockProvider provider = new JdbcTemplateLockProvider(jdbc);
                LockProvider otherInstance =
                        new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                                .withJdbcTemplate(jdbc)
                                .withLockedByValue("other-instance")
                                .build());
                LockConfiguration lease =
                        new LockConfiguration(Instant.now(), "another.lock", Duration.ofHours(1), Duration.ZERO);
                otherInstance.lock(lease).orElseThrow();

                jdbcTaskContextRunner
                        .withBean(LockProvider.class, () -> provider)
                        .run(context -> {
                            var endpoint = context.getBean(AxelixScheduledTasksEndpoint.class);
                            var request = new ShedLockReleaseRequest().name("another.lock");

                            // when.
                            var response = endpoint.releaseShedLock(request);

                            // then.
                            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
                            assertThat(provider.lock(lease)).isPresent();
                        });
            }
        }

        @Test
        void scheduledTasksRemainAccessibleWithoutShedLockOnTheClasspath() {
            // given.
            contextRunner
                    .withClassLoader(new FilteredClassLoader("net.javacrumbs.shedlock"))
                    .run(context -> {
                        var endpoint = context.getBean(AxelixScheduledTasksEndpoint.class);
                        String id = context.getBean(ScheduledTaskService.class)
                                .getAll()
                                .iterator()
                                .next()
                                .getId();

                        // when.
                        var response = endpoint.getShedLock(id);

                        // then.
                        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
                    });
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void reportsUnsupportedProviderRegardlessOfJdbcLibraryPresence(boolean jdbcPresent) {
            // given.
            ApplicationContextRunner runner = lockedTaskContextRunner
                    .withUserConfiguration(ShedLockMethodProxyConfig.class)
                    .withPropertyValues(NOT_SCHEDULED_SOON);
            if (!jdbcPresent) {
                runner = runner.withClassLoader(
                        new FilteredClassLoader("net.javacrumbs.shedlock.provider.jdbctemplate"));
            }

            runner.run(context -> {
                // when.
                var response =
                        context.getBean(AxelixScheduledTasksEndpoint.class).getShedLock(taskId(context));

                // then.
                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(response.getBody())
                        .isEqualTo(new ShedLockState().name("lockedTask").releaseSupported(false));
                assertThat(context.getBean(LockCounters.class).lockAttempts).hasValue(0);
            });
        }

        @Test
        void refusesReleaseForUnsupportedProvider() {
            // given.
            lockedTaskContextRunner
                    .withUserConfiguration(ShedLockMethodProxyConfig.class)
                    .withPropertyValues(NOT_SCHEDULED_SOON)
                    .run(context -> {
                        var request = new ShedLockReleaseRequest().name("lockedTask");

                        // when.
                        var response = context.getBean(AxelixScheduledTasksEndpoint.class)
                                .releaseShedLock(request);

                        // then.
                        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                        assertThat(context.getBean(LockCounters.class).lockAttempts)
                                .hasValue(0);
                    });
        }

        @Test
        void shouldNotRunTheTaskLockedByAnotherInstance_withMethodProxy() {
            lockedTaskContextRunner
                    .withUserConfiguration(ShedLockMethodProxyConfig.class)
                    .run(context -> {
                        LockCounters counters = context.getBean(LockCounters.class);

                        await().atMost(Duration.ofSeconds(5)).until(() -> counters.lockAttempts.get() >= 2);

                        assertThat(counters.executions).hasValue(0);
                    });
        }

        @Test
        void shouldNotRunTheTaskLockedByAnotherInstance_withSchedulerProxy() {
            lockedTaskContextRunner
                    .withUserConfiguration(ShedLockSchedulerProxyConfig.class)
                    .run(context -> {
                        LockCounters counters = context.getBean(LockCounters.class);

                        await().atMost(Duration.ofSeconds(5))
                                .until(() -> counters.lockAttempts.get() >= 2 || counters.executions.get() >= 2);

                        assertThat(counters.executions).hasValue(0);
                    });
        }

        @Test
        void shouldNotRunTheRescheduledTaskLockedByAnotherInstance_withSchedulerProxy() {
            lockedTaskContextRunner
                    .withUserConfiguration(ShedLockSchedulerProxyConfig.class)
                    .withPropertyValues("locked-task.rate=PT1H")
                    .run(context -> {
                        LockCounters counters = context.getBean(LockCounters.class);
                        await().atMost(Duration.ofSeconds(5)).until(() -> counters.lockAttempts.get() >= 1);

                        context.getBean(ScheduledTaskService.class)
                                .modifyInterval(taskId(context), Duration.ofMillis(50));

                        await().atMost(Duration.ofSeconds(5))
                                .until(() -> counters.lockAttempts.get() >= 3 || counters.executions.get() >= 2);

                        assertThat(counters.executions).hasValue(0);
                    });
        }

        @Test
        void shouldNotRunTheManuallyLaunchedTaskLockedByAnotherInstance_withSchedulerProxy() {
            lockedTaskContextRunner
                    .withUserConfiguration(ShedLockSchedulerProxyConfig.class)
                    .withPropertyValues(NOT_SCHEDULED_SOON)
                    .run(context -> {
                        LockCounters counters = context.getBean(LockCounters.class);

                        context.getBean(ScheduledTaskService.class).executeScheduledTask(taskId(context));

                        await().atMost(Duration.ofSeconds(5))
                                .until(() -> counters.lockAttempts.get() >= 1 || counters.executions.get() >= 1);

                        assertThat(counters.executions).hasValue(0);
                    });
        }

        @Test
        void shouldLeaveTheReactiveTaskUnlockedAsWithoutAxelix_withSchedulerProxy() {
            // ShedLock does not lock the reactive tasks in this mode
            lockedTaskContextRunner
                    .withUserConfiguration(ShedLockSchedulerProxyConfig.class)
                    .withBean(ReactiveLockedTask.class)
                    .run(context -> {
                        LockCounters counters = context.getBean(LockCounters.class);

                        await().atMost(Duration.ofSeconds(5)).until(() -> counters.reactiveSubscriptions.get() >= 2);

                        assertThat(counters.reactiveLockAttempts).hasValue(0);
                    });
        }

        private String taskId(AssertableApplicationContext context) {
            return context.getBean(ScheduledTaskService.class).getAll().stream()
                    .filter(task -> task.getId().contains(LockedTask.class.getName()))
                    .findFirst()
                    .orElseThrow()
                    .getId();
        }

        @TestConfiguration
        @EnableScheduling
        @EnableSchedulerLock(interceptMode = PROXY_METHOD, defaultLockAtMostFor = "PT1M")
        static class ShedLockMethodProxyConfig {}

        @TestConfiguration
        @EnableScheduling
        @EnableSchedulerLock(interceptMode = PROXY_SCHEDULER, defaultLockAtMostFor = "PT1M")
        static class ShedLockSchedulerProxyConfig {}

        @TestConfiguration
        static class LockedTaskConfig {

            @Bean
            LockCounters counters() {
                return new LockCounters();
            }

            @Bean
            LockProvider lockProvider(LockCounters counters) {
                return lockConfiguration -> {
                    if (lockConfiguration.getName().equals(ReactiveLockedTask.LOCK_NAME)) {
                        counters.reactiveLockAttempts.incrementAndGet();
                    } else {
                        counters.lockAttempts.incrementAndGet();
                    }
                    return Optional.empty();
                };
            }

            @Bean
            LockedTask lockedTask(LockCounters counters) {
                return new LockedTask(counters);
            }
        }

        static class LockCounters {

            final AtomicInteger lockAttempts = new AtomicInteger();
            final AtomicInteger executions = new AtomicInteger();
            final AtomicInteger reactiveLockAttempts = new AtomicInteger();
            final AtomicInteger reactiveSubscriptions = new AtomicInteger();
        }

        static class ReactiveLockedTask {

            static final String LOCK_NAME = "reactiveLockedTask";

            private final LockCounters counters;

            ReactiveLockedTask(LockCounters counters) {
                this.counters = counters;
            }

            @Scheduled(fixedRate = 50)
            @SchedulerLock(name = LOCK_NAME)
            public Mono<Void> run() {
                return Mono.fromRunnable(counters.reactiveSubscriptions::incrementAndGet);
            }
        }

        public static class LockedTask {

            private final LockCounters counters;

            public LockedTask(LockCounters counters) {
                this.counters = counters;
            }

            @Scheduled(
                    fixedRateString = "${locked-task.rate:PT0.05S}",
                    initialDelayString = "${locked-task.initial-delay:PT0S}")
            @SchedulerLock(name = "lockedTask")
            public void run() {
                counters.executions.incrementAndGet();
            }
        }
    }

    @TestConfiguration
    @EnableScheduling
    static class EnableSchedulingConfig {

        final BlockingQueue<String> executionThreads = new LinkedBlockingQueue<>();

        // simulation of schedule tasks
        @Scheduled(fixedDelay = 10000)
        public void someMockTask() {
            executionThreads.add(Thread.currentThread().getName());
        }
    }

    @TestConfiguration
    static class RepeatableSchedulingConfig {

        @Scheduled(cron = "0 0 1 * * *")
        @Scheduled(fixedDelay = 100000)
        public void cronAndFixedDelay() {}

        @Scheduled(cron = "0 0 2 * * *")
        @Scheduled(cron = "0 0 3 * * *")
        public void twoCrons() {}

        @Scheduled(fixedRate = 100000)
        public void single() {}
    }

    @TestConfiguration
    static class RecordedSchedulingConfig {

        @Scheduled(fixedDelay = 100000)
        public void succeeding() {}

        @Scheduled(fixedDelay = 100000)
        public void failing() {
            throw new IllegalStateException("boom");
        }

        @Scheduled(initialDelay = 0)
        public void once() {}
    }

    @TestConfiguration
    static class ReactiveSchedulingConfig {

        static final long DELAY_MILLIS = 200;

        @Scheduled(fixedRate = 100000)
        public Mono<Void> succeeding() {
            return Mono.delay(Duration.ofMillis(DELAY_MILLIS)).then();
        }

        @Scheduled(fixedRate = 100000)
        public Mono<Void> failing() {
            return Mono.delay(Duration.ofMillis(DELAY_MILLIS))
                    .then(Mono.error(new IllegalStateException("reactive boom")));
        }
    }

    @TestConfiguration
    static class SchedulingConfigurerConfig implements SchedulingConfigurer {

        final BlockingQueue<String> executions = new LinkedBlockingQueue<>();

        @Override
        public void configureTasks(ScheduledTaskRegistrar registrar) {
            registrar.addFixedDelayTask(() -> executions.add("executed"), Duration.ofSeconds(100));
        }
    }

    @TestConfiguration
    static class UserScheduledAnnotationProcessorConfig {

        final BlockingQueue<String> executions = new LinkedBlockingQueue<>();

        @Bean(TaskManagementConfigUtils.SCHEDULED_ANNOTATION_PROCESSOR_BEAN_NAME)
        static ScheduledAnnotationBeanPostProcessor scheduledAnnotationProcessor() {
            return new ScheduledAnnotationBeanPostProcessor();
        }

        @Scheduled(fixedDelay = 100000)
        public void task() {
            executions.add("executed");
        }
    }

    @TestConfiguration
    static class ThreadPoolTaskSchedulerConfig {

        @Bean
        public ThreadPoolTaskScheduler userTaskScheduler() {
            return new ThreadPoolTaskScheduler();
        }
    }

    @TestConfiguration
    @EnableScheduling
    static class QualifiedSchedulerConfig {

        final BlockingQueue<String> executionThreads = new LinkedBlockingQueue<>();

        @Bean
        public ThreadPoolTaskScheduler qualifiedScheduler() {
            return new ThreadPoolTaskScheduler();
        }

        @Bean
        public ThreadPoolTaskScheduler otherScheduler() {
            return new ThreadPoolTaskScheduler();
        }

        // simulation of a scheduled task that is bound to the particular scheduler
        @Scheduled(scheduler = QUALIFIED_SCHEDULER_BEAN_NAME, fixedDelay = 10000)
        public void qualifiedMockTask() {
            executionThreads.add(Thread.currentThread().getName());
        }
    }
}
