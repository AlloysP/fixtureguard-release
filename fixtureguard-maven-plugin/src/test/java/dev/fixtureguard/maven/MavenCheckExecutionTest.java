package dev.fixtureguard.maven;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.io.File;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class MavenCheckExecutionTest {
    private static final Instant RUN_INSTANT = Instant.parse("2032-06-30T23:59:59Z");

    @TempDir Path temporaryDirectory;

    @Test
    void rejectsMissingBlankAndInvalidConfigurationBeforeClockOrCore() {
        List<String> invalid = new ArrayList<>();
        invalid.add(null);
        invalid.add("");
        invalid.add("   \t\n");
        invalid.add("\u2003\u3000");
        invalid.add("bad\u0000path");

        for (String config : invalid) {
            AtomicInteger clocks = new AtomicInteger();
            AtomicInteger reports = new AtomicInteger();
            RecordingLog log = new RecordingLog();
            MojoFailureException failure = assertThrows(
                    MojoFailureException.class,
                    () -> MavenCheckExecution.execute(
                            config,
                            project(temporaryDirectory),
                            log,
                            () -> {
                                clocks.incrementAndGet();
                                return Clock.fixed(RUN_INSTANT, ZoneOffset.UTC);
                            },
                            (path, date) -> {
                                reports.incrementAndGet();
                                return cleanReport();
                            },
                            report -> cleanText()));
            assertEquals(
                    "fixtureguard.diagnostic.v1 category=invalid-configuration",
                    failure.getMessage());
            assertNull(failure.getCause());
            assertEquals(0, clocks.get());
            assertEquals(0, reports.get());
            assertTrue(log.infoMessages.isEmpty());
        }
    }

    @Test
    void mapsAbsoluteUnchangedAndRelativeExactlyOnceAgainstProjectBasedir()
            throws Exception {
        Path absolute = temporaryDirectory.resolve("absolute-config.yml").toAbsolutePath();
        AtomicReference<Path> observedAbsolute = new AtomicReference<>();
        runClean(
                absolute.toString(),
                project(temporaryDirectory.resolve("different-basedir")),
                (path, date) -> {
                    observedAbsolute.set(path);
                    return cleanReport();
                });
        assertEquals(absolute, observedAbsolute.get());

        String relativeText = " configs/fixtureguard.yml ";
        AtomicReference<Path> observedRelative = new AtomicReference<>();
        runClean(
                relativeText,
                project(temporaryDirectory),
                (path, date) -> {
                    observedRelative.set(path);
                    return cleanReport();
                });
        assertEquals(
                temporaryDirectory.resolve(Path.of(relativeText)),
                observedRelative.get());
        assertTrue(observedRelative.get().toString().endsWith(relativeText));
    }

    @Test
    void usesOneUtcClockInstantOneCoreCallAndSameReportForOneRender()
            throws Exception {
        CountingClock clock = new CountingClock(RUN_INSTANT);
        CanonicalReportV1 report = cleanReport();
        AtomicInteger clockSources = new AtomicInteger();
        AtomicInteger reportCalls = new AtomicInteger();
        AtomicInteger renderCalls = new AtomicInteger();
        AtomicReference<Path> pathSeen = new AtomicReference<>();
        AtomicReference<LocalDate> dateSeen = new AtomicReference<>();
        AtomicReference<CanonicalReportV1> reportSeen = new AtomicReference<>();
        RecordingLog log = new RecordingLog();

        MavenCheckExecution.execute(
                "fixtureguard.yml",
                project(temporaryDirectory),
                log,
                () -> {
                    clockSources.incrementAndGet();
                    return clock;
                },
                (path, date) -> {
                    reportCalls.incrementAndGet();
                    pathSeen.set(path);
                    dateSeen.set(date);
                    return report;
                },
                received -> {
                    renderCalls.incrementAndGet();
                    reportSeen.set(received);
                    return cleanText();
                });

        assertEquals(1, clockSources.get());
        assertEquals(1, clock.instantCalls);
        assertEquals(1, reportCalls.get());
        assertEquals(1, renderCalls.get());
        assertEquals(temporaryDirectory.resolve("fixtureguard.yml"), pathSeen.get());
        assertEquals(LocalDate.parse("2032-06-30"), dateSeen.get());
        assertSame(report, reportSeen.get());
        assertEquals(List.of("fixtureguard.text.v1 outcome=clean"), log.infoMessages);
    }

    @Test
    void logsExactCompleteCanonicalLinesInOrderBeforeFindingsFailure()
            throws Exception {
        CanonicalReportV1 report = report(EvaluatedFinding.WaiverState.UNWAIVED);
        byte[] rendered = dev.fixtureguard.core.report.CanonicalReportV1TextRenderer
                .render(report);
        RecordingLog log = new RecordingLog();

        MojoFailureException failure = assertThrows(
                MojoFailureException.class,
                () -> execute(report, rendered, log));

        assertEquals("FixtureGuard findings detected.", failure.getMessage());
        assertNull(failure.getCause());
        assertEquals(canonicalLines(rendered), log.infoMessages);
        assertFalse(log.infoMessages.stream().anyMatch(line -> line.contains("\n")));
        assertEquals(0, log.nonInfoCalls);
    }

    @Test
    void activeWaiverIsVisibleAndCleanWhileExpiredWaiverFails() throws Exception {
        CanonicalReportV1 active = report(EvaluatedFinding.WaiverState.ACTIVE);
        RecordingLog activeLog = new RecordingLog();
        execute(
                active,
                dev.fixtureguard.core.report.CanonicalReportV1TextRenderer.render(active),
                activeLog);
        assertEquals("fixtureguard.text.v1 outcome=clean", activeLog.infoMessages.get(0));
        assertTrue(activeLog.infoMessages.get(1).contains("waiverState=\"active\""));

        CanonicalReportV1 expired = report(EvaluatedFinding.WaiverState.EXPIRED);
        RecordingLog expiredLog = new RecordingLog();
        assertThrows(
                MojoFailureException.class,
                () -> execute(
                        expired,
                        dev.fixtureguard.core.report.CanonicalReportV1TextRenderer
                                .render(expired),
                        expiredLog));
        assertEquals("fixtureguard.text.v1 outcome=failing", expiredLog.infoMessages.get(0));
        assertTrue(expiredLog.infoMessages.get(1).contains("waiverState=\"expired\""));
    }

    @Test
    void mixedWaiverStatesRemainVisibleAndAnyUnwaivedFindingFails()
            throws Exception {
        CanonicalReportV1 mixed = report(
                EvaluatedFinding.WaiverState.ACTIVE,
                EvaluatedFinding.WaiverState.UNWAIVED);
        RecordingLog log = new RecordingLog();

        MojoFailureException failure = assertThrows(
                MojoFailureException.class,
                () -> execute(
                        mixed,
                        dev.fixtureguard.core.report.CanonicalReportV1TextRenderer
                                .render(mixed),
                        log));

        assertEquals("FixtureGuard findings detected.", failure.getMessage());
        assertNull(failure.getCause());
        assertEquals(3, log.infoMessages.size());
        assertEquals("fixtureguard.text.v1 outcome=failing", log.infoMessages.get(0));
        assertTrue(log.infoMessages.stream()
                .anyMatch(line -> line.contains("waiverState=\"active\"")));
        assertTrue(log.infoMessages.stream()
                .anyMatch(line -> line.contains("waiverState=\"unwaived\"")));
        assertEquals(0, log.nonInfoCalls);
    }

    @Test
    void rejectsEveryMalformedFrameBeforeFirstLog() {
        List<byte[]> malformed = List.of(
                new byte[0],
                new byte[] {(byte) 0xc3, (byte) 0x28},
                new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf, 'x', '\n'},
                "fixtureguard.text.v1 outcome=clean".getBytes(UTF_8),
                "fixtureguard.text.v1 outcome=clean\n\n".getBytes(UTF_8),
                "fixtureguard.text.v1 outcome=clean\r\n".getBytes(UTF_8),
                "fixtureguard.text.v1 outcome=clean\n\nextra\n".getBytes(UTF_8),
                "fixtureguard.text.v1 outcome=clean\nextra".getBytes(UTF_8));

        for (byte[] bytes : malformed) {
            RecordingLog log = new RecordingLog();
            MojoExecutionException failure = assertThrows(
                    MojoExecutionException.class,
                    () -> execute(cleanReport(), bytes, log));
            assertEquals(
                    "fixtureguard.diagnostic.v1 category=tool-failure",
                    failure.getMessage());
            assertNull(failure.getCause());
            assertTrue(log.infoMessages.isEmpty());
            assertEquals(0, log.nonInfoCalls);
        }
    }

    @Test
    void postLogOrdinaryFailureDoesNotRetryOrAddAnErrorLog() {
        RecordingLog log = new RecordingLog();
        log.failAtInfoCall = 2;

        MojoExecutionException failure = assertThrows(
                MojoExecutionException.class,
                () -> execute(
                        cleanReport(),
                        "fixtureguard.text.v1 outcome=clean\nsecond-line\n".getBytes(UTF_8),
                        log));

        assertEquals(
                "fixtureguard.diagnostic.v1 category=tool-failure",
                failure.getMessage());
        assertEquals(List.of("fixtureguard.text.v1 outcome=clean"), log.infoMessages);
        assertEquals(2, log.infoAttempts);
        assertEquals(0, log.nonInfoCalls);
    }

    @Test
    void mapsSafeCoreFailureWithoutReadingItsInputBearingMessage() throws Exception {
        FixtureSelectionException coreFailure = fixtureSelectionFailure(
                FixtureSelectionError.MISSING_NOMINATION,
                "fixtures/missing.json");
        RecordingLog log = new RecordingLog();

        MojoFailureException failure = assertThrows(
                MojoFailureException.class,
                () -> MavenCheckExecution.execute(
                        "fixtureguard.yml",
                        project(temporaryDirectory),
                        log,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> {
                            throw coreFailure;
                        },
                        report -> cleanText()));

        assertEquals(
                "fixtureguard.diagnostic.v1 category=unavailable-input path=\"fixtures/missing.json\"",
                failure.getMessage());
        assertNull(failure.getCause());
        assertTrue(log.infoMessages.isEmpty());
    }

    @Test
    void ordinaryFailuresCollapseButFatalErrorsPropagate() {
        RecordingLog log = new RecordingLog();
        MojoExecutionException ordinary = assertThrows(
                MojoExecutionException.class,
                () -> MavenCheckExecution.execute(
                        "fixtureguard.yml",
                        project(temporaryDirectory),
                        log,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> {
                            throw new IllegalStateException("controlled ordinary failure");
                        },
                        report -> cleanText()));
        assertEquals(
                "fixtureguard.diagnostic.v1 category=tool-failure",
                ordinary.getMessage());
        assertNull(ordinary.getCause());

        AssertionError fatal = new AssertionError("controlled fatal signal");
        AssertionError observed = assertThrows(
                AssertionError.class,
                () -> MavenCheckExecution.execute(
                        "fixtureguard.yml",
                        project(temporaryDirectory),
                        log,
                        () -> {
                            throw fatal;
                        },
                        (path, date) -> cleanReport(),
                        report -> cleanText()));
        assertSame(fatal, observed);

        MojoExecutionException rendererFailure = assertThrows(
                MojoExecutionException.class,
                () -> MavenCheckExecution.execute(
                        "fixtureguard.yml",
                        project(temporaryDirectory),
                        log,
                        () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                        (path, date) -> cleanReport(),
                        report -> {
                            throw new IllegalStateException(
                                    "controlled renderer failure");
                        }));
        assertEquals(
                "fixtureguard.diagnostic.v1 category=tool-failure",
                rendererFailure.getMessage());
        assertNull(rendererFailure.getCause());

        AssertionError logFatal = new AssertionError("controlled fatal log signal");
        RecordingLog fatalLog = new RecordingLog();
        fatalLog.fatalAtInfoCall = 1;
        fatalLog.fatal = logFatal;
        AssertionError observedLogFatal = assertThrows(
                AssertionError.class,
                () -> execute(cleanReport(), cleanText(), fatalLog));
        assertSame(logFatal, observedLogFatal);
        assertEquals(1, fatalLog.infoAttempts);
        assertTrue(fatalLog.infoMessages.isEmpty());
        assertEquals(0, fatalLog.nonInfoCalls);
    }

    @Test
    void repeatedExecutionsRetainNoCrossInvocationState() throws Exception {
        RecordingLog first = new RecordingLog();
        RecordingLog second = new RecordingLog();
        execute(cleanReport(), cleanText(), first);
        execute(cleanReport(), cleanText(), second);
        assertEquals(List.of("fixtureguard.text.v1 outcome=clean"), first.infoMessages);
        assertEquals(first.infoMessages, second.infoMessages);
    }

    private void runClean(
            String config,
            MavenProject project,
            MavenCheckExecution.ReportCreator creator)
            throws Exception {
        MavenCheckExecution.execute(
                config,
                project,
                new RecordingLog(),
                () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                creator,
                report -> cleanText());
    }

    private void execute(CanonicalReportV1 report, byte[] rendered, RecordingLog log)
            throws Exception {
        MavenCheckExecution.execute(
                "fixtureguard.yml",
                project(temporaryDirectory),
                log,
                () -> Clock.fixed(RUN_INSTANT, ZoneOffset.UTC),
                (path, date) -> report,
                ignored -> rendered);
    }

    private static MavenProject project(Path basedir) {
        MavenProject project = new MavenProject();
        project.setFile(new File(basedir.toFile(), "pom.xml"));
        return project;
    }

    private static CanonicalReportV1 cleanReport() {
        return CanonicalReportV1.create(List.of());
    }

    private static byte[] cleanText() {
        return "fixtureguard.text.v1 outcome=clean\n".getBytes(UTF_8);
    }

    private static List<String> canonicalLines(byte[] rendered) {
        String text = new String(rendered, UTF_8);
        assertTrue(text.endsWith("\n"));
        return List.of(text.substring(0, text.length() - 1).split("\n", -1));
    }

    private static CanonicalReportV1 report(
            EvaluatedFinding.WaiverState... waiverStates)
            throws Exception {
        Constructor<SafeFinding> safeConstructor = SafeFinding.class.getDeclaredConstructor(
                String.class,
                String.class,
                String.class,
                int.class,
                int.class,
                String.class,
                String.class);
        safeConstructor.setAccessible(true);
        Constructor<EvaluatedFinding> evaluatedConstructor =
                EvaluatedFinding.class.getDeclaredConstructor(
                        SafeFinding.class, EvaluatedFinding.WaiverState.class);
        evaluatedConstructor.setAccessible(true);
        List<EvaluatedFinding> findings = new ArrayList<>();
        for (int index = 0; index < waiverStates.length; index++) {
            SafeFinding safe = safeConstructor.newInstance(
                    "email",
                    "error",
                    "fixtures/example-" + index + ".json",
                    index + 1,
                    1,
                    "fgfp1:" + Integer.toHexString(index + 1).repeat(64),
                    "Potential email candidate");
            findings.add(evaluatedConstructor.newInstance(safe, waiverStates[index]));
        }
        return CanonicalReportV1.create(findings);
    }

    private static FixtureSelectionException fixtureSelectionFailure(
            FixtureSelectionError error, String path) throws Exception {
        Constructor<FixtureSelectionException> constructor =
                FixtureSelectionException.class.getDeclaredConstructor(
                        FixtureSelectionError.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(error, path);
    }

    private static final class CountingClock extends Clock {
        private final Instant instant;
        private int instantCalls;

        private CountingClock(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new AssertionError("withZone must not be called");
        }

        @Override
        public Instant instant() {
            instantCalls++;
            return instant;
        }
    }

    private static final class RecordingLog implements Log {
        private final List<String> infoMessages = new ArrayList<>();
        private int infoAttempts;
        private int failAtInfoCall = -1;
        private int fatalAtInfoCall = -1;
        private Error fatal;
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
            if (infoAttempts == failAtInfoCall) {
                throw new IllegalStateException("controlled log failure");
            }
            if (infoAttempts == fatalAtInfoCall) {
                throw fatal;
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
