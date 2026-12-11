package dev.fixtureguard.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Privacy-safe structural assertions shared by the real-Maven Invoker cases. */
public final class InvokerAssertions {
    private static final Pattern EXECUTION = Pattern.compile(
            "(?m)^\\[INFO] --- fixtureprivacylint:[^: ]+:check \\([^)]*\\) @ ([^ ]+) ---$");
    private static final Pattern DESCRIPTOR_PROBE_EXECUTION = Pattern.compile(
            "(?m)^\\[INFO] --- descriptor-probe:[^: ]+:probe \\([^)]*\\) @ ([^ ]+) ---$");
    private static final Pattern D019_LINE = Pattern.compile(
            "(?m)^\\[INFO] ((?:fixtureguard\\.text\\.v1 outcome=(?:clean|failing)|finding .*))$");
    private static final String RUNTIME_INPUT_PROPERTY = "privacy.runtimeInput";
    private static final String STRUCTURAL_FAILURE =
            "Invoker structural verification failed";
    private static final String PRIVACY_FAILURE =
            "Invoker privacy report verification failed";

    private InvokerAssertions() {}

    public static boolean createFifo(File file) {
        file.getParentFile().mkdirs();
        file.delete();
        try {
            Process process = new ProcessBuilder("mkfifo", file.getAbsolutePath()).start();
            return process.waitFor() == 0;
        } catch (IOException failure) {
            throw new AssertionError("Invoker nonregular-input setup failed");
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Invoker nonregular-input setup interrupted");
        }
    }

    public static boolean verify(File basedir) {
        try {
            Properties expected = new Properties();
            try (var input = Files.newInputStream(
                    new File(basedir, "expectations.properties").toPath())) {
                expected.load(input);
            }
            String log = verifiedLog(basedir, expected);
            require(log.contains("Apache Maven 3.9.16"), "Maven version evidence");

            Map<String, Integer> executions = new HashMap<>();
            Matcher matcher = EXECUTION.matcher(log);
            while (matcher.find()) {
                executions.merge(matcher.group(1), 1, Integer::sum);
            }
            int expectedTotal = 0;
            for (String key : expected.stringPropertyNames()) {
                if (key.startsWith("execution.")) {
                    String artifact = key.substring("execution.".length());
                    int count = integer(expected, key);
                    expectedTotal += count;
                    require(executions.getOrDefault(artifact, 0) == count,
                            "execution count evidence");
                }
            }
            require(executions.values().stream().mapToInt(Integer::intValue).sum()
                            == expectedTotal,
                    "unexpected execution evidence");

            Map<String, Integer> probeExecutions = new HashMap<>();
            matcher = DESCRIPTOR_PROBE_EXECUTION.matcher(log);
            while (matcher.find()) {
                probeExecutions.merge(matcher.group(1), 1, Integer::sum);
            }
            int expectedProbeTotal = 0;
            for (String key : expected.stringPropertyNames()) {
                if (key.startsWith("probeExecution.")) {
                    String artifact = key.substring("probeExecution.".length());
                    int count = integer(expected, key);
                    expectedProbeTotal += count;
                    require(probeExecutions.getOrDefault(artifact, 0) == count,
                            "descriptor-probe execution evidence");
                }
            }
            require(probeExecutions.values().stream().mapToInt(Integer::intValue).sum()
                            == expectedProbeTotal,
                    "unexpected descriptor-probe evidence");

            exact(log, "[INFO] fixtureguard.text.v1 outcome=clean",
                    integer(expected, "text.clean"), "clean result evidence");
            exact(log, "[INFO] fixtureguard.text.v1 outcome=failing",
                    integer(expected, "text.failing"), "failing result evidence");
            exact(log, "waiverState=\"unwaived\"",
                    integer(expected, "finding.unwaived"), "unwaived evidence");
            exact(log, "waiverState=\"active\"",
                    integer(expected, "finding.active"), "active-waiver evidence");
            exact(log, "waiverState=\"expired\"",
                    integer(expected, "finding.expired"), "expired-waiver evidence");
            exact(log, "FixtureGuard findings detected.",
                    integer(expected, "failure.findings"), "findings failure evidence");
            for (String token : new String[] {
                    "invalid-configuration", "invalid-waiver", "unavailable-input",
                    "invalid-input", "unsupported-input", "incomplete-input",
                    "no-supported-input", "tool-failure"
            }) {
                exact(log, "fixtureguard.diagnostic.v1 category=" + token,
                        integer(expected, "diagnostic." + token),
                        "diagnostic evidence");
            }

            if (expected.containsKey("d019.lines")) {
                List<String> actualLines = new ArrayList<>();
                int lastLineEnd = -1;
                matcher = D019_LINE.matcher(log);
                while (matcher.find()) {
                    actualLines.add(matcher.group(1));
                    lastLineEnd = matcher.end();
                }
                int expectedLines = integer(expected, "d019.lines");
                require(actualLines.size() == expectedLines,
                        "complete D019 line-count evidence");
                for (int index = 0; index < expectedLines; index++) {
                    require(actualLines.get(index).equals(
                                    expected.getProperty("d019.line." + index)),
                            "exact ordered D019 line evidence");
                }
                if (integer(expected, "failure.findings") > 0) {
                    require(lastLineEnd >= 0
                                    && log.indexOf(
                                                    "FixtureGuard findings detected.",
                                                    lastLineEnd)
                                            >= lastLineEnd,
                            "findings failure follows complete D019 report evidence");
                }
            }

            if (expected.containsKey("effective.checkGoals")) {
                String effective = Files.readString(
                        new File(basedir, "target/effective-pom.xml").toPath(),
                        StandardCharsets.UTF_8);
                exact(effective, "<goal>check</goal>",
                        integer(expected, "effective.checkGoals"),
                        "existing effective-model goal evidence");
            }

            for (String project : new String[] {"root", "child-a", "child-b"}) {
                String key = "effective." + project + ".checkGoals";
                if (!expected.containsKey(key)) {
                    continue;
                }
                File projectDirectory = "root".equals(project)
                        ? basedir
                        : new File(basedir, project);
                String artifactId = projectArtifactId(
                        new File(projectDirectory, "pom.xml"));
                int actualGoals = fixtureGuardCheckGoals(
                        new File(projectDirectory, "target/effective-pom.xml"),
                        artifactId);
                require(actualGoals == integer(expected, key),
                        "per-project effective-model goal evidence");
            }
            return true;
        } catch (AssertionError failure) {
            throw new AssertionError(STRUCTURAL_FAILURE);
        } catch (Error fatal) {
            throw fatal;
        } catch (Throwable failure) {
            throw new AssertionError(STRUCTURAL_FAILURE);
        }
    }

    public static boolean verifyGlobalPrivacyReports(File basedir) {
        List<byte[]> prohibitedValues = new ArrayList<>();
        List<Path> runtimeInputs = new ArrayList<>();
        try {
            prohibitedValues.add(RawValueLeakageAssertions.commonMarkerBytes());

            Path invokerProjects = basedir.toPath()
                    .toAbsolutePath()
                    .normalize()
                    .getParent();
            require(invokerProjects != null, PRIVACY_FAILURE);
            for (String project : new String[] {
                    "active-waiver", "expired-waiver", "unwaived-finding"
            }) {
                Path projectDirectory = invokerProjects.resolve(project);
                Properties expected = loadProperties(
                        projectDirectory.resolve("expectations.properties"));
                require(expected.containsKey(RUNTIME_INPUT_PROPERTY), PRIVACY_FAILURE);
                Path runtimeInput = runtimeInputPath(
                        projectDirectory, expected.getProperty(RUNTIME_INPUT_PROPERTY));
                runtimeInputs.add(runtimeInput);
                prohibitedValues.add(loadRuntimeInput(runtimeInput));
            }

            Path target = invokerProjects.getParent();
            require(target != null, PRIVACY_FAILURE);
            Path module = target.getParent();
            require(module != null, PRIVACY_FAILURE);
            Path repository = module.getParent();
            require(repository != null, PRIVACY_FAILURE);

            scanTree(target.resolve("invoker-reports"), prohibitedValues);
            scanNamedFiles(invokerProjects, "build.log", prohibitedValues);
            scanNamedReportDirectories(invokerProjects, prohibitedValues);

            for (Path buildTarget : new Path[] {
                    repository.resolve("target"),
                    repository.resolve("fixtureguard-core/target"),
                    repository.resolve("fixtureguard-cli/target"),
                    repository.resolve("fixtureguard-maven-plugin/target")
            }) {
                scanTree(buildTarget.resolve("surefire-reports"), prohibitedValues);
                scanTree(buildTarget.resolve("failsafe-reports"), prohibitedValues);
            }
            return true;
        } catch (AssertionError failure) {
            throw new AssertionError(PRIVACY_FAILURE);
        } catch (Error fatal) {
            throw fatal;
        } catch (Throwable failure) {
            throw new AssertionError(PRIVACY_FAILURE);
        } finally {
            zero(prohibitedValues);
            deleteRuntimeInputs(runtimeInputs);
        }
    }

    private static String verifiedLog(File basedir, Properties expected)
            throws IOException {
        Path buildLog = new File(basedir, "build.log").toPath();
        byte[] logBytes = Files.readAllBytes(buildLog);
        try {
            if (expected.containsKey(RUNTIME_INPUT_PROPERTY)) {
                Path runtimeInput = runtimeInputPath(
                        basedir.toPath(), expected.getProperty(RUNTIME_INPUT_PROPERTY));
                byte[] prohibited = loadRuntimeInput(runtimeInput);
                try {
                    RawValueLeakageAssertions.assertAbsent(prohibited, logBytes);
                    scanTree(basedir.toPath().resolve("target"), List.of(prohibited));
                } finally {
                    Arrays.fill(prohibited, (byte) 0);
                }
            }
            return new String(logBytes, StandardCharsets.UTF_8);
        } finally {
            Arrays.fill(logBytes, (byte) 0);
        }
    }

    private static Path runtimeInputPath(Path basedir, String relativePath) {
        require(relativePath != null && !relativePath.isEmpty(), PRIVACY_FAILURE);
        Path root = basedir.toAbsolutePath().normalize();
        Path input = root.resolve(relativePath).normalize();
        require(input.startsWith(root), PRIVACY_FAILURE);
        return input;
    }

    private static byte[] loadRuntimeInput(Path input) throws IOException {
        byte[] framed = Files.readAllBytes(input);
        try {
            require(framed.length > 1 && framed[framed.length - 1] == '\n',
                    PRIVACY_FAILURE);
            for (int index = 0; index < framed.length - 1; index++) {
                require(framed[index] != '\n' && framed[index] != '\r',
                        PRIVACY_FAILURE);
            }
            return Arrays.copyOf(framed, framed.length - 1);
        } finally {
            Arrays.fill(framed, (byte) 0);
        }
    }

    private static Properties loadProperties(Path path) throws IOException {
        Properties properties = new Properties();
        try (var input = Files.newInputStream(path)) {
            properties.load(input);
        }
        return properties;
    }

    private static void scanNamedFiles(
            Path root, String fileName, List<byte[]> prohibitedValues)
            throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.filter(candidate -> Files.isRegularFile(
                                    candidate, LinkOption.NOFOLLOW_LINKS))
                    .filter(candidate -> fileName.equals(
                            candidate.getFileName().toString()))
                    .toList()) {
                scanFile(path, prohibitedValues);
            }
        }
    }

    private static void scanNamedReportDirectories(
            Path root, List<byte[]> prohibitedValues) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        List<Path> reportDirectories;
        try (Stream<Path> paths = Files.walk(root)) {
            reportDirectories = paths.filter(candidate -> Files.isDirectory(
                                    candidate, LinkOption.NOFOLLOW_LINKS))
                    .filter(candidate -> {
                        String name = candidate.getFileName().toString();
                        return "surefire-reports".equals(name)
                                || "failsafe-reports".equals(name);
                    })
                    .toList();
        }
        for (Path reportDirectory : reportDirectories) {
            scanTree(reportDirectory, prohibitedValues);
        }
    }

    private static void scanTree(Path root, List<byte[]> prohibitedValues)
            throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.filter(candidate -> Files.isRegularFile(
                                    candidate, LinkOption.NOFOLLOW_LINKS))
                    .toList()) {
                scanFile(path, prohibitedValues);
            }
        }
    }

    private static void scanFile(Path path, List<byte[]> prohibitedValues)
            throws IOException {
        byte[] content = Files.readAllBytes(path);
        try {
            for (byte[] prohibited : prohibitedValues) {
                RawValueLeakageAssertions.assertAbsent(prohibited, content);
            }
        } finally {
            Arrays.fill(content, (byte) 0);
        }
    }

    private static void zero(List<byte[]> values) {
        for (byte[] value : values) {
            if (value != null) {
                Arrays.fill(value, (byte) 0);
            }
        }
        values.clear();
    }

    private static void deleteRuntimeInputs(List<Path> inputs) {
        boolean complete = true;
        for (Path input : inputs) {
            try {
                complete &= Files.deleteIfExists(input);
            } catch (IOException | RuntimeException failure) {
                complete = false;
            }
        }
        inputs.clear();
        if (!complete) {
            throw new AssertionError(PRIVACY_FAILURE);
        }
    }

    private static int integer(Properties properties, String key) {
        return Integer.parseInt(properties.getProperty(key, "0"));
    }

    private static String projectArtifactId(File pom) throws IOException {
        return directChildText(parseXml(pom).getDocumentElement(), "artifactId");
    }

    private static int fixtureGuardCheckGoals(File effectivePom, String artifactId)
            throws IOException {
        NodeList projects = parseXml(effectivePom).getElementsByTagNameNS("*", "project");
        for (int projectIndex = 0; projectIndex < projects.getLength(); projectIndex++) {
            Element project = (Element) projects.item(projectIndex);
            if (!artifactId.equals(directChildText(project, "artifactId"))) {
                continue;
            }
            int count = 0;
            NodeList plugins = project.getElementsByTagNameNS("*", "plugin");
            for (int pluginIndex = 0; pluginIndex < plugins.getLength(); pluginIndex++) {
                Element plugin = (Element) plugins.item(pluginIndex);
                if (!"fixtureprivacylint-maven-plugin".equals(
                        directChildText(plugin, "artifactId"))) {
                    continue;
                }
                NodeList goals = plugin.getElementsByTagNameNS("*", "goal");
                for (int goalIndex = 0; goalIndex < goals.getLength(); goalIndex++) {
                    if ("check".equals(goals.item(goalIndex).getTextContent().trim())) {
                        count++;
                    }
                }
            }
            return count;
        }
        throw new IllegalStateException("effective-model project evidence");
    }

    private static String directChildText(Element parent, String localName) {
        NodeList children = parent.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node child = children.item(index);
            if (child instanceof Element element
                    && localName.equals(element.getLocalName())) {
                return element.getTextContent().trim();
            }
        }
        return "";
    }

    private static Document parseXml(File file) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder().parse(file);
        } catch (ParserConfigurationException | SAXException failure) {
            throw new IOException("effective-model XML evidence unavailable");
        }
    }

    private static void exact(
            String value, String needle, int expected, String category) {
        int actual = 0;
        int offset = 0;
        while ((offset = value.indexOf(needle, offset)) >= 0) {
            actual++;
            offset += needle.length();
        }
        require(actual == expected, category);
    }

    private static void require(boolean condition, String category) {
        if (!condition) {
            throw new IllegalStateException(category);
        }
    }
}
