package dev.fixtureguard.cli;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.UUID;

public final class FixturePrivacyLintCliSubprocessTest {
    private static final String FINGERPRINT =
            "fgfp1:b2307c00d806fbc6b0ffd588ffe05899b"
                    + "d9bcba09f493175e35b8624101313e3";
    private static final String CLEAN_TEXT =
            "fixtureguard.text.v1 outcome=clean\n";
    private static final String CLEAN_JSON =
            "{\"schema\":\"fixtureguard.report.v1\",\"findings\":[]}\n";
    private static final String CLEAN_SARIF =
            "{\"version\":\"2.1.0\",\"$schema\":"
                    + "\"https://docs.oasis-open.org/sarif/sarif/v2.1.0/"
                    + "errata01/os/schemas/sarif-schema-2.1.0.json\","
                    + "\"runs\":[{\"tool\":{\"driver\":{\"name\":"
                    + "\"FixtureGuard\",\"rules\":[],\"isComprehensive\":"
                    + "false,\"properties\":{\"fixtureguardSarifMapping\":"
                    + "\"fixtureguard.sarif.v1\"}}},\"newlineSequences\":["
                    + "\"\\r\\n\",\"\\r\",\"\\n\"],\"columnKind\":"
                    + "\"unicodeCodePoints\",\"results\":[]}]}\n";
    private static final String FAILING_TEXT =
            "fixtureguard.text.v1 outcome=failing\n"
                    + "finding detectorId=\"email\" severity=\"error\""
                    + " path=\"fixtures/input.txt\" line=1 column=1"
                    + " fingerprint=\"" + FINGERPRINT + "\""
                    + " waiverState=\"unwaived\""
                    + " message=\"Potential email candidate\"\n";
    private static final String FAILING_JSON =
            "{\"schema\":\"fixtureguard.report.v1\",\"findings\":[{"
                    + "\"detectorId\":\"email\",\"severity\":\"error\","
                    + "\"path\":\"fixtures/input.txt\",\"line\":1,"
                    + "\"column\":1,\"fingerprint\":\"" + FINGERPRINT + "\","
                    + "\"waiverState\":\"unwaived\",\"message\":"
                    + "\"Potential email candidate\"}]}\n";
    private static final String FAILING_SARIF =
            "{\"version\":\"2.1.0\",\"$schema\":"
                    + "\"https://docs.oasis-open.org/sarif/sarif/v2.1.0/"
                    + "errata01/os/schemas/sarif-schema-2.1.0.json\","
                    + "\"runs\":[{\"tool\":{\"driver\":{\"name\":"
                    + "\"FixtureGuard\",\"rules\":[{\"id\":\"email\","
                    + "\"shortDescription\":{\"text\":"
                    + "\"Potential email candidate\"},\"defaultConfiguration\":"
                    + "{\"enabled\":true,\"level\":\"error\"}}],"
                    + "\"isComprehensive\":false,\"properties\":{"
                    + "\"fixtureguardSarifMapping\":\"fixtureguard.sarif.v1\"}}},"
                    + "\"newlineSequences\":[\"\\r\\n\",\"\\r\",\"\\n\"],"
                    + "\"columnKind\":\"unicodeCodePoints\",\"results\":[{"
                    + "\"ruleId\":\"email\",\"ruleIndex\":0,\"level\":\"error\","
                    + "\"message\":{\"text\":\"Potential email candidate\"},"
                    + "\"locations\":[{\"physicalLocation\":{"
                    + "\"artifactLocation\":{\"uri\":\"fixtures/input.txt\"},"
                    + "\"region\":{\"startLine\":1,\"startColumn\":1,"
                    + "\"endColumn\":1}}}],\"partialFingerprints\":{"
                    + "\"fixtureguard/fgfp/v1\":\"" + FINGERPRINT + "\"},"
                    + "\"suppressions\":[],\"properties\":{"
                    + "\"fixtureguardWaiverState\":\"unwaived\"}}]}]}\n";

    public void testVersionByClassNameHasExactExitAndBytes()
            throws Exception {
        ProcessResult result = run("version");

        CliTestSupport.assertEquals(
                0, result.exit(), "version subprocess exit changed");
        CliTestSupport.assertBytes(
                "fixtureguard.version.v1 artifactVersion=0.1.0-SNAPSHOT\n",
                result.stdout(),
                "version subprocess stdout changed");
        CliTestSupport.assertEquals(
                0,
                result.stderr().length,
                "version subprocess produced stderr");
    }

    public void testMalformedFormatByClassNameHasExactExitAndBytes()
            throws Exception {
        ProcessResult result =
                run(
                        "check",
                        "--config",
                        "synthetic.yml",
                        "--format",
                        "JSON");

        CliTestSupport.assertEquals(
                2, result.exit(), "malformed subprocess exit changed");
        CliTestSupport.assertEquals(
                0,
                result.stdout().length,
                "malformed subprocess produced stdout");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=malformed-usage\n",
                result.stderr(),
                "malformed subprocess diagnostic changed");
    }

    public void testEverySelectedFormatByClassNameHasExactCleanAndFailingBytes()
            throws Exception {
        Path root =
                Files.createTempDirectory(
                        "fixtureguard-cli-subprocess-");
        Path fixtures = Files.createDirectory(root.resolve("fixtures"));
        Path cleanFixture = fixtures.resolve("clean.txt");
        Path failingFixture = fixtures.resolve("input.txt");
        Path cleanConfiguration = root.resolve("fixtureguard-clean.yml");
        Path failingConfiguration = root.resolve("fixtureguard-failing.yml");
        try {
            Files.writeString(
                    cleanFixture,
                    "synthetic placeholder\n",
                    StandardCharsets.UTF_8);
            Files.writeString(
                    failingFixture,
                    new StringBuilder()
                            .append(UUID.randomUUID())
                            .append('@')
                            .append("fixture.dev")
                            .append('\n')
                            .toString(),
                    StandardCharsets.UTF_8);
            Files.writeString(
                    cleanConfiguration,
                    """
                    schema: fixtureguard.config.v1
                    paths: ["fixtures/clean.txt"]
                    detectors: [email]
                    """,
                    StandardCharsets.UTF_8);
            Files.writeString(
                    failingConfiguration,
                    """
                    schema: fixtureguard.config.v1
                    paths: ["fixtures/input.txt"]
                    detectors: [email]
                    """,
                    StandardCharsets.UTF_8);

            CheckVector[] vectors = {
                new CheckVector(null, CLEAN_TEXT, FAILING_TEXT),
                new CheckVector("text", CLEAN_TEXT, FAILING_TEXT),
                new CheckVector("json", CLEAN_JSON, FAILING_JSON),
                new CheckVector("sarif", CLEAN_SARIF, FAILING_SARIF)
            };
            CliTestSupport.assertEquals(
                    4, vectors.length, "selected-format subprocess inventory changed");
            for (CheckVector vector : vectors) {
                assertCompleteCheck(
                        checkArguments(cleanConfiguration, vector.format()),
                        0,
                        vector.cleanBytes());
                assertCompleteCheck(
                        checkArguments(failingConfiguration, vector.format()),
                        1,
                        vector.failingBytes());
            }
        } finally {
            Files.deleteIfExists(failingConfiguration);
            Files.deleteIfExists(cleanConfiguration);
            Files.deleteIfExists(failingFixture);
            Files.deleteIfExists(cleanFixture);
            Files.deleteIfExists(fixtures);
            Files.deleteIfExists(root);
        }
    }

    public void testUnavailableCheckByClassNameCannotBecomeClean()
            throws Exception {
        Path root =
                Files.createTempDirectory(
                        "fixtureguard-cli-unavailable-");
        try {
            ProcessResult result =
                    run(
                            "check",
                            "--config",
                            root.resolve("missing.yml").toString(),
                            "--format",
                            "sarif");

            CliTestSupport.assertEquals(
                    2, result.exit(), "unavailable-check subprocess exit changed");
            CliTestSupport.assertEquals(
                    0,
                    result.stdout().length,
                    "unavailable check produced stdout");
            CliTestSupport.assertBytes(
                    "fixtureguard.diagnostic.v1 category=unavailable-input path=\"missing.yml\"\n",
                    result.stderr(),
                    "unavailable-check diagnostic changed");
        } finally {
            Files.deleteIfExists(root);
        }
    }

    private static void assertCompleteCheck(
            String[] arguments, int expectedExit, String expectedStdout)
            throws Exception {
        ProcessResult result = run(arguments);

        CliTestSupport.assertEquals(
                expectedExit, result.exit(), "selected check subprocess exit changed");
        CliTestSupport.assertBytes(
                expectedStdout,
                result.stdout(),
                "selected check subprocess stdout changed");
        CliTestSupport.assertEquals(
                0,
                result.stderr().length,
                "selected check subprocess produced stderr");
    }

    private static String[] checkArguments(Path configuration, String format) {
        if (format == null) {
            return new String[] {
                "check", "--config", configuration.toString()
            };
        }
        return new String[] {
            "check",
            "--config",
            configuration.toString(),
            "--format",
            format
        };
    }

    private static ProcessResult run(String... arguments)
            throws Exception {
        String classpath =
                System.getProperty("surefire.test.class.path");
        CliTestSupport.assertTrue(
                classpath != null && !classpath.isEmpty(),
                "subprocess test classpath is unavailable");
        String java =
                Path.of(
                                System.getProperty("java.home"),
                                "bin",
                                "java")
                        .toString();
        List<String> command = new ArrayList<>();
        command.add(java);
        command.add("-cp");
        command.add(classpath);
        command.add("dev.fixtureguard.cli.FixturePrivacyLintCli");
        command.addAll(List.of(arguments));

        Process process = new ProcessBuilder(command).start();
        ExecutorService readers =
                Executors.newFixedThreadPool(2);
        try {
            Future<byte[]> stdout =
                    readers.submit(
                            () -> readAll(process.getInputStream()));
            Future<byte[]> stderr =
                    readers.submit(
                            () -> readAll(process.getErrorStream()));
            boolean completed =
                    process.waitFor(20, TimeUnit.SECONDS);
            if (!completed) {
                process.destroyForcibly();
                throw new AssertionError(
                        "CLI subprocess did not terminate");
            }
            return new ProcessResult(
                    process.exitValue(), stdout.get(), stderr.get());
        } finally {
            readers.shutdownNow();
        }
    }

    private static byte[] readAll(InputStream input) throws Exception {
        try (input) {
            return input.readAllBytes();
        }
    }

    private record ProcessResult(
            int exit, byte[] stdout, byte[] stderr) {}

    private record CheckVector(
            String format, String cleanBytes, String failingBytes) {}
}
