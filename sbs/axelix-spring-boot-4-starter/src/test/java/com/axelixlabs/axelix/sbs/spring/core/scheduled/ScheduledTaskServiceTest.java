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
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ConcurrentTaskScheduler;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.config.TriggerTask;
import org.springframework.test.annotation.DirtiesContext;

import com.axelixlabs.axelix.sbs.spring.core.IgnoreTestContextArchitecture;

import static com.axelixlabs.axelix.sbs.spring.core.IgnoreTestContextArchitecture.POTENTIAL_CONTEXT_MUTATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Integration tests for {@link ScheduledTaskService}
 *
 * @since 14.10.2025
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 * @author Vyacheslav Yanin
 * @author Dmitry Mazurov
 */
@SpringBootTest
@Import(ScheduledTaskServiceTest.ScheduledTaskServiceTestConfiguration.class)
@IgnoreTestContextArchitecture(reason = POTENTIAL_CONTEXT_MUTATION)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class ScheduledTaskServiceTest {

    // Cron
    private static final String CRON_TASK_ID = ScheduledTaskServiceTestConfiguration.class.getName() + ".testCronTask";
    private static final String CRON_TASK_ID_FOR_MODIFY =
            ScheduledTaskServiceTestConfiguration.class.getName() + ".testCronTaskForModify";

    // FixedDelay
    private static final String FIXED_DELAY_TASK_ID =
            ScheduledTaskServiceTestConfiguration.class.getName() + ".testFixedDelayTask";
    private static final String FIXED_DELAY_TASK_ID_FOR_MODIFY =
            ScheduledTaskServiceTestConfiguration.class.getName() + ".testFixedDelayTaskForModify";

    // FixedRate
    private static final String FIXED_RATE_TASK_ID =
            ScheduledTaskServiceTestConfiguration.class.getName() + ".testFixedRateTask";
    private static final String FIXED_RATE_TASK_ID_FOR_MODIFY =
            ScheduledTaskServiceTestConfiguration.class.getName() + ".testFixedRateTaskForModify";
    private static final String FIXED_RATE_TASK_ID_FOR_EXECUTE =
            ScheduledTaskServiceTestConfiguration.class.getName() + ".testFixedDelayTaskForExecute";

    // Custom
    private static final String CUSTOM_TASK_ID =
            ScheduledTaskServiceTestConfiguration.class.getName() + ".testCustomTask";

    @Autowired
    private ScheduledTaskService taskService;

    private static volatile boolean cronFlag = false;

    private static volatile boolean fixedDelayFlag = false;

    private static volatile boolean fixedRateFlag = false;

    private static volatile boolean fixedRateFlagForExecute = false;

    private static volatile boolean customTaskFlag = false;

    @Test
    void shouldDisabledTask_testCronTask() throws InterruptedException {
        String taskId = CRON_TASK_ID;

        taskService.disableTask(taskId, true);
        Thread.sleep(200);
        cronFlag = false;
        Thread.sleep(1200);

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();
    }

    @Test
    void shouldForceRescheduleEnabledTask_testCronTask() throws InterruptedException {
        String taskId = CRON_TASK_ID;

        taskService.disableTask(taskId, true);
        Thread.sleep(200);
        cronFlag = false;
        Thread.sleep(1200);

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();

        taskService.enableTask(taskId);
        Thread.sleep(200);

        task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isTrue();
    }

    @Test
    void shouldDisabledTask_testFixedDelayTask() throws InterruptedException {
        String taskId = FIXED_DELAY_TASK_ID;

        taskService.disableTask(taskId, false);
        Thread.sleep(200);
        fixedDelayFlag = false;
        Thread.sleep(200);

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();
    }

    @Test
    void shouldForceRescheduleEnabledTask_testFixedDelayTask() throws InterruptedException {
        String taskId = FIXED_DELAY_TASK_ID;

        taskService.disableTask(taskId, true);
        Thread.sleep(200);
        fixedDelayFlag = false;

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();

        taskService.enableTask(taskId);
        Thread.sleep(100);

        task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isTrue();
    }

    @Test
    void shouldDisabledTask_testFixedRateTask() throws InterruptedException {
        String taskId = FIXED_RATE_TASK_ID;

        taskService.disableTask(taskId, false);
        Thread.sleep(200);
        fixedRateFlag = false;
        Thread.sleep(200);

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();
    }

    @Test
    void shouldForceRescheduleEnabledTask_testFixedRateTask() throws InterruptedException {
        String taskId = FIXED_RATE_TASK_ID;

        taskService.disableTask(taskId, true);
        Thread.sleep(200);
        fixedRateFlag = false;

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();

        taskService.enableTask(taskId);
        Thread.sleep(200);

        task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isTrue();
    }

    @Test
    void shouldDisabledTask_testCustomTask() throws InterruptedException {
        String taskId = CUSTOM_TASK_ID;

        taskService.disableTask(taskId, false);
        Thread.sleep(200);
        customTaskFlag = false;
        Thread.sleep(200);

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();
    }

    @Test
    void shouldForceRescheduleEnabledTask_testCustomTask() throws InterruptedException {
        String taskId = CUSTOM_TASK_ID;

        taskService.disableTask(taskId, true);
        Thread.sleep(200);
        customTaskFlag = false;

        ScheduledAnnotationRunnable task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isFalse();

        taskService.enableTask(taskId);
        Thread.sleep(200);

        task = taskService.find(taskId).orElseThrow();
        assertThat(task.isEnabled()).isTrue();
    }

    @Test
    void shouldModifyCronExpression_testCronTask() {
        String newCronExpression = "*/5 * * * * *";

        taskService.modifyCronExpression(CRON_TASK_ID_FOR_MODIFY, newCronExpression);

        ScheduledAnnotationRunnable task =
                taskService.find(CRON_TASK_ID_FOR_MODIFY).orElseThrow();
        assertThat(((CronTask) task.getTask()).getExpression()).isEqualTo(newCronExpression);
    }

    @Test
    void shouldModifyInterval_testFixedDelay() {
        Duration newInterval = Duration.ofMillis(555555L);

        taskService.modifyInterval(FIXED_DELAY_TASK_ID_FOR_MODIFY, newInterval);

        ScheduledAnnotationRunnable task =
                taskService.find(FIXED_DELAY_TASK_ID_FOR_MODIFY).orElseThrow();
        assertThat(((IntervalTask) task.getTask()).getIntervalDuration()).isEqualTo(newInterval);
    }

    @Test
    void shouldModifyInterval_testFixedRate() {
        Duration newInterval = Duration.ofMillis(777777L);

        taskService.modifyInterval(FIXED_RATE_TASK_ID_FOR_MODIFY, newInterval);

        ScheduledAnnotationRunnable task =
                taskService.find(FIXED_RATE_TASK_ID_FOR_MODIFY).orElseThrow();
        assertThat(((IntervalTask) task.getTask()).getIntervalDuration()).isEqualTo(newInterval);
    }

    @Test
    void shouldExecuteScheduledTask_testFixedRate() {
        // given.
        fixedRateFlagForExecute = false;

        // when.
        taskService.executeScheduledTask(FIXED_RATE_TASK_ID_FOR_EXECUTE);

        // then.
        taskService.find(FIXED_RATE_TASK_ID_FOR_EXECUTE).orElseThrow();
        await().atMost(Duration.ofSeconds(5)).until(() -> fixedRateFlagForExecute);
    }

    @Test
    void shouldDiscoverAllScheduledTasks() {
        // given.
        List<String> expectedIds = List.of(
                CRON_TASK_ID,
                CRON_TASK_ID_FOR_MODIFY,
                FIXED_DELAY_TASK_ID,
                FIXED_DELAY_TASK_ID_FOR_MODIFY,
                FIXED_RATE_TASK_ID,
                FIXED_RATE_TASK_ID_FOR_MODIFY,
                FIXED_RATE_TASK_ID_FOR_EXECUTE,
                CUSTOM_TASK_ID);

        // when.
        Collection<ScheduledAnnotationRunnable> tasks = taskService.getAll();

        // then.
        assertThat(tasks)
                .extracting(ScheduledAnnotationRunnable::getId)
                .containsExactlyInAnyOrderElementsOf(expectedIds);
        assertThat(tasks).allSatisfy(task -> assertThat(task.isEnabled()).isTrue());
        expectedIds.forEach(id -> assertThat(taskService.find(id)).isPresent());
    }

    @Test
    void shouldPreserveTheDiscoveredTaskTypes() {
        // given.
        ScheduledTaskService service = taskService;

        // when.
        Collection<ScheduledAnnotationRunnable> tasks = service.getAll();

        // then.
        assertThat(tasks)
                .<Class<?>>extracting(task -> task.getTask().getClass())
                .containsOnly(CronTask.class, FixedDelayTask.class, FixedRateTask.class, TriggerTask.class);
    }

    @Test
    void shouldNotFindUnknownTask() {
        // given.
        String taskId = "unknown";

        // when.
        boolean found = taskService.find(taskId).isPresent();

        // then.
        assertThat(found).isFalse();
    }

    @Test // GH-1497
    void shouldCancelAllTasksAndClearRegistryWhenServiceCloses() {
        // given.
        List<ScheduledAnnotationRunnable> snapshot = new ArrayList<>(taskService.getAll());

        // when.
        taskService.close();

        // then.
        assertThat(snapshot)
                .isNotEmpty()
                .allSatisfy(task -> assertThat(task.isEnabled()).isFalse());
        assertThat(taskService.getAll()).isEmpty();
    }

    @TestConfiguration
    @EnableScheduling
    static class ScheduledTaskServiceTestConfiguration implements SchedulingConfigurer {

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

        // Cron
        @Scheduled(cron = "*/1 * * * * *")
        public void testCronTask() {
            cronFlag = true;
        }

        @Scheduled(cron = "*/2 * * * * *")
        public void testCronTaskForModify() {}

        // FixedDelay
        @Scheduled(fixedDelay = 100)
        public void testFixedDelayTask() {
            fixedDelayFlag = true;
        }

        @Scheduled(fixedDelay = 200)
        public void testFixedDelayTaskForModify() {}

        // FixedRate
        @Scheduled(fixedRate = 100, initialDelay = 50)
        public void testFixedRateTask() {
            fixedRateFlag = true;
        }

        @Scheduled(fixedRate = 200)
        public void testFixedRateTaskForModify() {}

        @Scheduled(fixedRate = 2000000000, initialDelay = 2000000000)
        public void testFixedDelayTaskForExecute() {
            fixedRateFlagForExecute = true;
        }

        // Custom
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
        }
    }
}
