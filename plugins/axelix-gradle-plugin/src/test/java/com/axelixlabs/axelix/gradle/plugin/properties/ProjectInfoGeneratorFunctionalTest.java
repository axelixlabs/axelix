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
package com.axelixlabs.axelix.gradle.plugin.properties;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.gradle.plugin.AbstractAxelixPluginFunctionalTest;
import com.axelixlabs.axelix.gradle.plugin.GradleProjectFixtures;

import static com.axelixlabs.axelix.gradle.plugin.properties.ProjectInfoGenerator.GENERATE_TASK_NAME;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional tests for {@link ProjectInfoGenerator}.
 *
 * @author Nikita Kirillov
 * @author Aleksei Ermakov
 */
class ProjectInfoGeneratorFunctionalTest extends AbstractAxelixPluginFunctionalTest {

    private static final String PROPERTIES_PATH = "META-INF/axelix-info.properties";

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void generatesBuildAndGitInfoTogether(String gradleVersion) throws IOException, InterruptedException {
        // given.
        setupProject("properties/build-info.gradle.kts");
        initGitRepository();

        // when.
        BuildResult result =
                createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();

        // then.
        assertThat(result.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertGitBuildProperties(loadProperties(), true);
    }

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void writesBuildInfoOnlyWhenNotInsideAGitRepository(String gradleVersion) throws IOException {
        // given. group/version are set, but no git repository initialized.
        setupProject("properties/build-info.gradle.kts");

        // when.
        BuildResult result =
                createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();

        // then.
        assertThat(result.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertGitBuildProperties(loadProperties(), false);
    }

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void generatesProjectInfoWithAnEmptyGroupWhenGroupIsNotSet(String gradleVersion) throws IOException {
        // given.
        setupProject("properties/no-group.gradle.kts");

        // when. generating project info succeeds even though group is unset.
        BuildResult result =
                createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();

        // then. it warns and falls back to an empty group id.
        assertThat(result.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.getOutput()).contains("'group' is not set");
        assertThat(loadProperties().getProperty("build.group")).isNotNull().isEmpty();
    }

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void packagesProjectInfoIntoBootJar(String gradleVersion) throws IOException, InterruptedException {
        // given.
        setupProject("properties/build-info.gradle.kts");
        initGitRepository();

        // when.
        BuildResult result =
                createRunner(gradleVersion, "bootJar", "--stacktrace").build();

        // then.
        assertThat(result.task(":bootJar").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertGitBuildProperties(loadPropertiesFromJar(), true);
    }

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void packagesProjectInfoIntoPlainJarWhenTheresNoBootJarTask(String gradleVersion)
            throws IOException, InterruptedException {
        // given. no Spring Boot plugin applied, so only the standard 'jar' task exists.
        setupProject("properties/plain-jar-build-info.gradle.kts");
        initGitRepository();

        // when. the 'build' lifecycle task, not a task we name explicitly.
        BuildResult result =
                createRunner(gradleVersion, "build", "--stacktrace").build();

        // then.
        assertThat(result.task(":jar").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertGitBuildProperties(loadPropertiesFromJar(), true);
    }

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void writesProjectInfoIntoMainResourcesSoItIsOnTheClasspathWithoutPackaging(String gradleVersion)
            throws IOException, InterruptedException {
        // given. consumers like 'test' or 'bootRun' run off build/resources/main directly, never
        // touching the packaged jar.
        setupProject("properties/build-info.gradle.kts");
        initGitRepository();

        // when.
        BuildResult result =
                createRunner(gradleVersion, "processResources", "--stacktrace").build();

        // then.
        assertThat(result.task(":processResources").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertGitBuildProperties(loadPropertiesFromMainResources(), true);
    }

    @ParameterizedTest // GH-1729
    @MethodSource("gradleVersionsUnderTest")
    void generatesGitInfoFromLinkedWorktree(String gradleVersion) throws IOException, InterruptedException {
        assertWorktreeProperties(gradleVersion, false);
    }

    @ParameterizedTest // GH-1729
    @MethodSource("gradleVersionsUnderTest")
    void generatesGitInfoFromDetachedWorktreeWithAbsoluteCommonDir(String gradleVersion)
            throws IOException, InterruptedException {
        assertWorktreeProperties(gradleVersion, true);
    }

    private void assertWorktreeProperties(String gradleVersion, boolean detached)
            throws IOException, InterruptedException {
        // given.
        setupProject("properties/build-info.gradle.kts");
        initGitRepository();
        Path mainProjectDir = projectDir;
        Path worktree = mainProjectDir.resolve("linked-worktree");
        runGit("worktree", "add", "-b", "worktree-test", worktree.toString());
        projectDir = worktree;
        runGit(
                "-c",
                "user.name=Worktree User",
                "-c",
                "user.email=worktree@example.com",
                "commit",
                "--allow-empty",
                "-m",
                "worktree commit");
        runGit("pack-refs", "--all");
        String expectedCommit = runGit("rev-parse", "HEAD");
        String expectedTime = runGit("show", "-s", "--format=%cI", "HEAD");
        if (detached) {
            runGit("checkout", "--detach");
            Path gitDir = Path.of(runGit("rev-parse", "--absolute-git-dir"));
            Files.writeString(
                    gitDir.resolve("commondir"), mainProjectDir.resolve(".git").toString());
        }

        // when.
        BuildResult result =
                createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();

        // then.
        assertThat(result.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        Properties properties = loadProperties();
        assertThat(properties.getProperty("build.name")).isEqualTo("axelix-plugin-test");
        assertThat(properties.getProperty("git.commit.id")).isEqualTo(expectedCommit);
        assertThat(properties.getProperty("git.commit.id.abbrev")).isEqualTo(expectedCommit.substring(0, 7));
        assertThat(properties.getProperty("git.branch")).isEqualTo(detached ? expectedCommit : "worktree-test");
        assertThat(properties.getProperty("git.commit.user.name")).isEqualTo("Worktree User");
        assertThat(properties.getProperty("git.commit.user.email")).isEqualTo("worktree@example.com");
        assertThat(OffsetDateTime.parse(properties.getProperty("git.commit.time")))
                .isEqualTo(OffsetDateTime.parse(expectedTime));

        // given. a new commit must invalidate the generated properties on the next build.
        runGit("commit", "--allow-empty", "-m", "another worktree commit");
        String nextCommit = runGit("rev-parse", "HEAD");

        // when.
        BuildResult nextBuild =
                createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();

        // then.
        assertThat(nextBuild.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(loadProperties().getProperty("git.commit.id")).isEqualTo(nextCommit);
    }

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void regeneratesGitInfoWhenOnlyPackedRefsChange(String gradleVersion) throws IOException, InterruptedException {
        // given.
        setupProject("properties/build-info.gradle.kts");
        initGitRepository();

        assertGitInfoIsRegeneratedWhenOnlyPackedRefsChange(gradleVersion);
    }

    @ParameterizedTest
    @MethodSource("gradleVersionsUnderTest")
    void regeneratesGitInfoWhenOnlyPackedRefsChangeInLinkedWorktree(String gradleVersion)
            throws IOException, InterruptedException {
        // given.
        setupProject("properties/build-info.gradle.kts");
        initGitRepository();
        Path worktree = projectDir.resolve("linked-worktree");
        runGit("worktree", "add", "-b", "worktree-test", worktree.toString());
        projectDir = worktree;

        assertGitInfoIsRegeneratedWhenOnlyPackedRefsChange(gradleVersion);
    }

    private void assertGitInfoIsRegeneratedWhenOnlyPackedRefsChange(String gradleVersion)
            throws IOException, InterruptedException {
        // given. the branch lives in packed-refs only, there is no loose ref for it.
        runGit("pack-refs", "--all");
        createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();
        assertThat(loadProperties().getProperty("git.commit.id")).isEqualTo(runGit("rev-parse", "HEAD"));

        // when.
        BuildResult unchangedBuild =
                createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();

        // then.
        assertThat(unchangedBuild.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.UP_TO_DATE);

        // given. the new commit is packed right away, so HEAD and the refs directory look exactly.
        runGit("commit", "--allow-empty", "-m", "packed commit");
        runGit("pack-refs", "--all");
        String packedCommit = runGit("rev-parse", "HEAD");

        // when.
        BuildResult nextBuild =
                createRunner(gradleVersion, GENERATE_TASK_NAME, "--stacktrace").build();

        // then.
        assertThat(nextBuild.task(":" + GENERATE_TASK_NAME).getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(loadProperties().getProperty("git.commit.id")).isEqualTo(packedCommit);
    }

    private void setupProject(String buildGradleFixture) throws IOException {
        writeFile("settings.gradle", "rootProject.name = 'axelix-plugin-test'\n");
        String buildFileName = buildGradleFixture.endsWith(".kts") ? "build.gradle.kts" : "build.gradle";
        writeFile(buildFileName, GradleProjectFixtures.loadContent(buildGradleFixture));
    }

    private Properties loadProperties() throws IOException {
        Path infoFile = projectDir.resolve("build/generated/axelix-info/" + PROPERTIES_PATH);
        assertThat(infoFile).exists();
        Properties properties = new Properties();
        try (InputStream inputStream = Files.newInputStream(infoFile)) {
            properties.load(inputStream);
        }
        return properties;
    }

    private Properties loadPropertiesFromMainResources() throws IOException {
        Path infoFile = projectDir.resolve("build/resources/main/" + PROPERTIES_PATH);
        assertThat(infoFile).exists();
        Properties properties = new Properties();
        try (InputStream inputStream = Files.newInputStream(infoFile)) {
            properties.load(inputStream);
        }
        return properties;
    }

    private Properties loadPropertiesFromJar() throws IOException {
        Path jar = projectDir.resolve("build/libs/axelix-plugin-test-1.2.3.jar");
        assertThat(jar).exists();

        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry(PROPERTIES_PATH);
            assertThat(entry).isNotNull();

            Properties properties = new Properties();
            try (InputStream in = zip.getInputStream(entry)) {
                properties.load(in);
            }
            return properties;
        }
    }

    private void assertGitBuildProperties(Properties properties, boolean hasGitInfo) {
        assertThat(properties.getProperty("build.group")).isEqualTo("com.example");
        assertThat(properties.getProperty("build.name")).isEqualTo("axelix-plugin-test");
        assertThat(properties.getProperty("build.version")).isEqualTo("1.2.3");
        assertThat(properties.getProperty("build.time")).isNotBlank();

        if (hasGitInfo) {
            assertThat(properties.getProperty("git.commit.id")).hasSize(40);
            assertThat(properties.getProperty("git.commit.id.abbrev")).hasSize(7);
            assertThat(properties.getProperty("git.branch")).isNotBlank();
            assertThat(properties.getProperty("git.commit.user.name")).isEqualTo("Test User");
            assertThat(properties.getProperty("git.commit.user.email")).isEqualTo("test@example.com");
            assertThat(properties.getProperty("git.commit.time")).isNotBlank();

        } else {
            assertThat(properties.getProperty("git.commit.id")).isNull();
            assertThat(properties.getProperty("git.commit.id.abbrev")).isNull();
            assertThat(properties.getProperty("git.branch")).isNull();
            assertThat(properties.getProperty("git.commit.user.name")).isNull();
            assertThat(properties.getProperty("git.commit.user.email")).isNull();
            assertThat(properties.getProperty("git.commit.time")).isNull();
        }
    }
}
