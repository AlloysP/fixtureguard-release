package dev.fixtureguard.maven;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.io.File;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class MavenRawValueLeakageEvidenceTest {
    private static final String EVIDENCE_FAILURE =
            "FixtureGuard Maven privacy evidence failed";
    private static final Instant RUN_INSTANT = Instant.parse("2032-06-30T23:59:59Z");
    private static final LocalDate RUN_DATE = LocalDate.parse("2032-06-30");

    @TempDir Path temporaryDirectory;

    @Test
    void deliberateTestOnlyRendererLeakTriggersCategoryOnlyPositiveControl() {
        String marker = RawValueLeakageAssertions.commonMarker();
        RecordingLog log = new RecordingLog();

        runWithoutFailure(() -> MavenCheckExecution.execute(
                marker + "/fixtureguard.yml",
                project(temporaryDirectory),
                log,
                () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                (path, date) -> cleanReport(),
                report -> ("fixtureguard.text.v1 outcome=clean " + marker + "\n")
                        .getBytes(UTF_8)));

        require(log.infoMessages.size() == 1);
        require(log.infoMessages.getFirst().contains(marker));
        AssertionError detected = capture(
                AssertionError.class,
                () -> RawValueLeakageAssertions.assertAbsent(
                        marker, log.infoMessages, log.toString()));
        assertCategoryOnlyEvidenceFailure(detected);

        Object inputBearingTraversalFailure = new Object() {
            @Override
            public String toString() {
                throw inputBearingFailure(marker);
            }
        };
        AssertionError traversal = capture(
                AssertionError.class,
                () -> RawValueLeakageAssertions.assertAbsent(
                        marker, inputBearingTraversalFailure));
        assertCategoryOnlyEvidenceFailure(traversal);

        byte[] markerBytes = RawValueLeakageAssertions.commonMarkerBytes();
        byte[] leakingBytes = ("prefix-" + marker).getBytes(UTF_8);
        try {
            AssertionError binary = capture(
                    AssertionError.class,
                    () -> RawValueLeakageAssertions.assertAbsent(
                            markerBytes, leakingBytes));
            assertCategoryOnlyEvidenceFailure(binary);
        } finally {
            java.util.Arrays.fill(markerBytes, (byte) 0);
            java.util.Arrays.fill(leakingBytes, (byte) 0);
        }
    }

    @Test
    void completeCanonicalLogsAndWaiverOutcomesExcludeRuntimeInput() {
        String marker = RawValueLeakageAssertions.commonMarker();
        List<CanonicalReportV1> reports = List.of(
                cleanReport(),
                report(EvaluatedFinding.WaiverState.ACTIVE),
                report(EvaluatedFinding.WaiverState.UNWAIVED),
                report(EvaluatedFinding.WaiverState.EXPIRED));

        for (CanonicalReportV1 report : reports) {
            RecordingLog log = new RecordingLog();
            AtomicReference<Path> observedPath = new AtomicReference<>();
            AtomicReference<LocalDate> observedDate = new AtomicReference<>();
            Throwable observedFailure = null;
            try {
                MavenCheckExecution.execute(
                        marker + "/fixtureguard.yml",
                        project(temporaryDirectory),
                        log,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> {
                            observedPath.set(path);
                            observedDate.set(date);
                            return report;
                        },
                        CanonicalReportV1TextRenderer::render);
            } catch (Throwable failure) {
                observedFailure = failure;
            }

            byte[] rendered = CanonicalReportV1TextRenderer.render(report);
            RawValueLeakageAssertions.assertAbsent(
                    marker,
                    report.toString(),
                    report.findings(),
                    rendered,
                    log.infoMessages,
                    observedFailure);
            require(observedPath.get() != null
                    && observedPath.get().toString().contains(marker));
            require(RUN_DATE.equals(observedDate.get()));
            require(canonicalLines(rendered).equals(log.infoMessages));
            require(log.nonInfoCalls == 0);
            require(log.infoAttempts == log.infoMessages.size());
            if (report.isClean()) {
                require(observedFailure == null);
            } else {
                require(observedFailure instanceof MojoFailureException);
                require("FixtureGuard findings detected."
                        .equals(observedFailure.getMessage()));
                require(observedFailure.getCause() == null);
                require(observedFailure.getSuppressed().length == 0);
            }
        }
    }

    @Test
    void mappedConfigurationAndToolFailuresDiscardInputBearingData() {
        String marker = RawValueLeakageAssertions.commonMarker();

        RecordingLog invalidLog = new RecordingLog();
        MojoFailureException invalid = capture(
                MojoFailureException.class,
                () -> MavenCheckExecution.execute(
                        marker + "\u0000",
                        project(temporaryDirectory),
                        invalidLog,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> cleanReport(),
                        CanonicalReportV1TextRenderer::render));
        assertSafeMojo(
                marker,
                invalid,
                "fixtureguard.diagnostic.v1 category=invalid-configuration",
                invalidLog);

        FixtureSelectionException inputBearingMappedFailure =
                fixtureSelectionFailure(FixtureSelectionError.INVALID_WAIVER, marker);
        RecordingLog mappedLog = new RecordingLog();
        MojoFailureException mapped = capture(
                MojoFailureException.class,
                () -> MavenCheckExecution.execute(
                        marker + "/fixtureguard.yml",
                        project(temporaryDirectory),
                        mappedLog,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> {
                            throw inputBearingMappedFailure;
                        },
                        CanonicalReportV1TextRenderer::render));
        assertSafeMojo(
                marker,
                mapped,
                "fixtureguard.diagnostic.v1 category=invalid-waiver",
                mappedLog);

        RuntimeException reportSource = inputBearingFailure(marker);
        RecordingLog reportLog = new RecordingLog();
        MojoExecutionException reportFailure = capture(
                MojoExecutionException.class,
                () -> MavenCheckExecution.execute(
                        marker + "/fixtureguard.yml",
                        project(temporaryDirectory),
                        reportLog,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> {
                            throw reportSource;
                        },
                        CanonicalReportV1TextRenderer::render));
        assertSafeMojo(
                marker,
                reportFailure,
                "fixtureguard.diagnostic.v1 category=tool-failure",
                reportLog);

        RuntimeException rendererSource = inputBearingFailure(marker);
        RecordingLog rendererLog = new RecordingLog();
        MojoExecutionException rendererFailure = capture(
                MojoExecutionException.class,
                () -> MavenCheckExecution.execute(
                        marker + "/fixtureguard.yml",
                        project(temporaryDirectory),
                        rendererLog,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> cleanReport(),
                        report -> {
                            throw rendererSource;
                        }));
        assertSafeMojo(
                marker,
                rendererFailure,
                "fixtureguard.diagnostic.v1 category=tool-failure",
                rendererLog);

        RecordingLog transportLog = new RecordingLog();
        transportLog.infoFailure = inputBearingFailure(marker);
        MojoExecutionException logFailure = capture(
                MojoExecutionException.class,
                () -> MavenCheckExecution.execute(
                        marker + "/fixtureguard.yml",
                        project(temporaryDirectory),
                        transportLog,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> cleanReport(),
                        CanonicalReportV1TextRenderer::render));
        transportLog.infoFailure = null;
        assertSafeMojo(
                marker,
                logFailure,
                "fixtureguard.diagnostic.v1 category=tool-failure",
                transportLog);
        require(transportLog.infoAttempts == 1);
        require(transportLog.infoMessages.isEmpty());
    }

    @Test
    void representativeExecutionIsAmbientIndependent() {
        String marker = RawValueLeakageAssertions.commonMarker();
        CanonicalReportV1 report = report(EvaluatedFinding.WaiverState.ACTIVE);
        AmbientResult baseline = ambientExecution(
                marker, temporaryDirectory.resolve("baseline"), report);

        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String originalWorkingDirectory = System.getProperty("user.dir");
        String originalAmbient = System.getProperty("fixtureguard.privacy.ambient");
        AmbientResult changed;
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Chatham"));
            System.setProperty(
                    "user.dir", temporaryDirectory.resolve("alternate-working").toString());
            System.setProperty("fixtureguard.privacy.ambient", "changed");
            changed = ambientExecution(
                    marker, temporaryDirectory.resolve("alternate-basedir"), report);
        } catch (Throwable failure) {
            RawValueLeakageAssertions.assertAbsent(marker, failure);
            throw evidenceFailure();
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            restoreProperty("user.dir", originalWorkingDirectory);
            restoreProperty("fixtureguard.privacy.ambient", originalAmbient);
        }

        RawValueLeakageAssertions.assertAbsent(
                marker, baseline.lines(), changed.lines());
        require(baseline.lines().equals(changed.lines()));
        require(baseline.lines().equals(
                canonicalLines(CanonicalReportV1TextRenderer.render(report))));
        require(RUN_DATE.equals(baseline.date()));
        require(RUN_DATE.equals(changed.date()));
        require(baseline.configurationPath().toString().contains(marker));
        require(changed.configurationPath().toString().contains(marker));
        require(!baseline.configurationPath().equals(changed.configurationPath()));
    }

    private AmbientResult ambientExecution(
            String marker, Path basedir, CanonicalReportV1 report) {
        RecordingLog log = new RecordingLog();
        AtomicReference<Path> observedPath = new AtomicReference<>();
        AtomicReference<LocalDate> observedDate = new AtomicReference<>();
        runWithoutFailure(() -> MavenCheckExecution.execute(
                marker + "/fixtureguard.yml",
                project(basedir),
                log,
                () -> Clock.fixed(RUN_INSTANT, ZoneOffset.ofHours(9)),
                (path, date) -> {
                    observedPath.set(path);
                    observedDate.set(date);
                    return report;
                },
                CanonicalReportV1TextRenderer::render));
        RawValueLeakageAssertions.assertAbsent(marker, log.infoMessages);
        require(log.nonInfoCalls == 0);
        return new AmbientResult(
                List.copyOf(log.infoMessages), observedPath.get(), observedDate.get());
    }

    private static void assertSafeMojo(
            String marker,
            Throwable failure,
            String expectedMessage,
            RecordingLog log) {
        RawValueLeakageAssertions.assertAbsent(
                marker,
                failure,
                failure.toString(),
                log.infoMessages,
                log.toString());
        require(expectedMessage.equals(failure.getMessage()));
        require(failure.getCause() == null);
        require(failure.getSuppressed().length == 0);
        require(log.nonInfoCalls == 0);
    }

    private static void assertCategoryOnlyEvidenceFailure(AssertionError failure) {
        require(RawValueLeakageAssertions.FAILURE_CATEGORY.equals(failure.getMessage()));
        require(failure.getCause() == null);
        require(failure.getSuppressed().length == 0);
    }

    private static RuntimeException inputBearingFailure(String marker) {
        IllegalStateException failure = new IllegalStateException(marker);
        failure.initCause(new IllegalArgumentException(marker));
        failure.addSuppressed(new IllegalStateException(marker));
        return failure;
    }

    private static CanonicalReportV1 cleanReport() {
        return CanonicalReportV1.create(List.of());
    }

    private static CanonicalReportV1 report(EvaluatedFinding.WaiverState waiverState) {
        try {
            Constructor<SafeFinding> safeConstructor =
                    SafeFinding.class.getDeclaredConstructor(
                            String.class,
                            String.class,
                            String.class,
                            int.class,
                            int.class,
                            String.class,
                            String.class);
            safeConstructor.setAccessible(true);
            SafeFinding safe = safeConstructor.newInstance(
                    "email",
                    "error",
                    "fixtures/example.txt",
                    1,
                    1,
                    "fgfp1:" + "a".repeat(64),
                    "Potential email candidate");
            Constructor<EvaluatedFinding> evaluatedConstructor =
                    EvaluatedFinding.class.getDeclaredConstructor(
                            SafeFinding.class, EvaluatedFinding.WaiverState.class);
            evaluatedConstructor.setAccessible(true);
            return CanonicalReportV1.create(List.of(
                    evaluatedConstructor.newInstance(safe, waiverState)));
        } catch (ReflectiveOperationException failure) {
            throw evidenceFailure();
        }
    }

    private static FixtureSelectionException fixtureSelectionFailure(
            FixtureSelectionError error, String path) {
        try {
            Constructor<FixtureSelectionException> constructor =
                    FixtureSelectionException.class.getDeclaredConstructor(
                            FixtureSelectionError.class, String.class);
            constructor.setAccessible(true);
            return constructor.newInstance(error, path);
        } catch (ReflectiveOperationException failure) {
            throw evidenceFailure();
        }
    }

    private static MavenProject project(Path basedir) {
        MavenProject project = new MavenProject();
        project.setFile(new File(basedir.toFile(), "pom.xml"));
        return project;
    }

    private static List<String> canonicalLines(byte[] rendered) {
        String text = new String(rendered, UTF_8);
        require(text.endsWith("\n"));
        return List.of(text.substring(0, text.length() - 1).split("\n", -1));
    }

    private static <T extends Throwable> T capture(
            Class<T> expectedType, ThrowingAction action) {
        try {
            action.run();
        } catch (Throwable failure) {
            if (!expectedType.isInstance(failure)) {
                throw evidenceFailure();
            }
            return expectedType.cast(failure);
        }
        throw evidenceFailure();
    }

    private static void runWithoutFailure(ThrowingAction action) {
        try {
            action.run();
        } catch (Throwable failure) {
            throw evidenceFailure();
        }
    }

    private static void restoreProperty(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw evidenceFailure();
        }
    }

    private static AssertionError evidenceFailure() {
        return new AssertionError(EVIDENCE_FAILURE);
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }

    private record AmbientResult(
            List<String> lines, Path configurationPath, LocalDate date) {}

    private static final class RecordingLog implements Log {
        private final List<String> infoMessages = new ArrayList<>();
        private int infoAttempts;
        private RuntimeException infoFailure;
        private int nonInfoCalls;

        @Override
        public boolean isDebugEnabled() {
            return false;
        }

        @Override
        public void debug(CharSequence content) {
            nonInfoCalls++;
        }

        @Override
        public void debug(CharSequence content, Throwable error) {
            nonInfoCalls++;
        }

        @Override
        public void debug(Throwable error) {
            nonInfoCalls++;
        }

        @Override
        public boolean isInfoEnabled() {
            return true;
        }

        @Override
        public void info(CharSequence content) {
            infoAttempts++;
            if (infoFailure != null) {
                throw infoFailure;
            }
            infoMessages.add(content.toString());
        }

        @Override
        public void info(CharSequence content, Throwable error) {
            nonInfoCalls++;
        }

        @Override
        public void info(Throwable error) {
            nonInfoCalls++;
        }

        @Override
        public boolean isWarnEnabled() {
            return false;
        }

        @Override
        public void warn(CharSequence content) {
            nonInfoCalls++;
        }

        @Override
        public void warn(CharSequence content, Throwable error) {
            nonInfoCalls++;
        }

        @Override
        public void warn(Throwable error) {
            nonInfoCalls++;
        }

        @Override
        public boolean isErrorEnabled() {
            return false;
        }

        @Override
        public void error(CharSequence content) {
            nonInfoCalls++;
        }

        @Override
        public void error(CharSequence content, Throwable error) {
            nonInfoCalls++;
        }

        @Override
        public void error(Throwable error) {
            nonInfoCalls++;
        }
    }
}
