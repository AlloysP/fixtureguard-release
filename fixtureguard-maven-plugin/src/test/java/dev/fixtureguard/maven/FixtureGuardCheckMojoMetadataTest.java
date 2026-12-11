package dev.fixtureguard.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

final class FixtureGuardCheckMojoMetadataTest {
    @Test
    void exposesExactlyOnePublicFinalMojoApi() {
        assertTrue(Modifier.isPublic(FixtureGuardCheckMojo.class.getModifiers()));
        assertTrue(Modifier.isFinal(FixtureGuardCheckMojo.class.getModifiers()));
        List<Method> publicDeclared = Arrays.stream(
                        FixtureGuardCheckMojo.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicDeclared.size());
        assertEquals("execute", publicDeclared.getFirst().getName());

        Map<String, Class<?>> fields = Arrays.stream(
                        FixtureGuardCheckMojo.class.getDeclaredFields())
                .collect(Collectors.toMap(Field::getName, Field::getType));
        assertEquals(
                Map.of("config", String.class, "project", MavenProject.class),
                fields);
        for (Field field : FixtureGuardCheckMojo.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertFalse(Modifier.isStatic(field.getModifiers()));
        }
        assertFalse(Modifier.isPublic(MavenCheckExecution.class.getModifiers()));
        assertTrue(Modifier.isFinal(MavenCheckExecution.class.getModifiers()));
        assertFalse(Modifier.isPublic(MavenDiagnosticV1.class.getModifiers()));
        assertTrue(Modifier.isFinal(MavenDiagnosticV1.class.getModifiers()));
    }

    @Test
    void generatedDescriptorAndHelpMetadataContainOnlyCheck() throws Exception {
        Document descriptor = resource("META-INF/maven/plugin.xml");
        Document help = resource(
                "META-INF/maven/io.github.alloysp/fixtureprivacylint-maven-plugin/plugin-help.xml");

        assertDescriptor(descriptor, true);
        assertDescriptor(help, false);
    }

    private static void assertDescriptor(Document document, boolean full) {
        NodeList mojos = document.getElementsByTagName("mojo");
        assertEquals(1, mojos.getLength());
        Element mojo = (Element) mojos.item(0);
        assertEquals("check", text(mojo, "goal"));
        assertEquals("verify", text(mojo, "phase"));
        assertEquals("true", text(mojo, "aggregator"));
        assertEquals("true", text(mojo, "threadSafe"));
        assertEquals("true", text(mojo, "requiresProject"));
        assertEquals("false", text(mojo, "requiresOnline"));
        assertEquals("false", text(mojo, "requiresDirectInvocation"));
        assertEquals("false", text(mojo, "requiresReports"));
        assertEquals(
                "dev.fixtureguard.maven.FixtureGuardCheckMojo",
                text(mojo, "implementation"));
        assertEquals(0, document.getElementsByTagName("executeGoal").getLength());
        assertEquals(0, document.getElementsByTagName("executePhase").getLength());
        assertEquals(0, document.getElementsByTagName("executeLifecycle").getLength());
        Set<String> parameterNames = childElements(mojo, "parameters", "parameter")
                .stream()
                .map(parameter -> text(parameter, "name"))
                .collect(Collectors.toSet());
        assertTrue(parameterNames.contains("config"));
        if (full) {
            assertEquals(Set.of("config", "project"), parameterNames);
            assertEquals(0, document.getElementsByTagName("requiresDependencyResolution")
                    .getLength());
            assertEquals(0, document.getElementsByTagName("requiresDependencyCollection")
                    .getLength());
            assertEquals("21", text(document.getDocumentElement(), "requiredJavaVersion"));
            assertEquals("3.9.16", text(document.getDocumentElement(), "requiredMavenVersion"));
            List<Element> dependencies = childElements(
                    document.getDocumentElement(), "dependencies", "dependency");
            assertEquals(
                    Set.of("io.github.alloysp:fixtureprivacylint-core", "org.snakeyaml:snakeyaml-engine"),
                    dependencies.stream()
                            .map(dependency -> text(dependency, "groupId")
                                    + ":"
                                    + text(dependency, "artifactId"))
                            .collect(Collectors.toSet()));
        }
        Element configParameter = childElements(mojo, "parameters", "parameter")
                .stream()
                .filter(parameter -> "config".equals(text(parameter, "name")))
                .findFirst()
                .orElseThrow();
        assertEquals("false", text(configParameter, "required"));
        assertEquals("true", text(configParameter, "editable"));
        assertEquals("java.lang.String", text(configParameter, "type"));
        Element configuration = (Element) mojo.getElementsByTagName("configuration").item(0);
        Element config = (Element) configuration.getElementsByTagName("config").item(0);
        assertEquals("${fixtureprivacylint.config}", config.getTextContent().trim());
        assertEquals("java.lang.String", config.getAttribute("implementation"));

        if (full) {
            Element projectParameter = childElements(mojo, "parameters", "parameter")
                    .stream()
                    .filter(parameter -> "project".equals(text(parameter, "name")))
                    .findFirst()
                    .orElseThrow();
            assertEquals("true", text(projectParameter, "required"));
            assertEquals("false", text(projectParameter, "editable"));
            assertEquals(
                    "org.apache.maven.project.MavenProject",
                    text(projectParameter, "type"));
            Element project =
                    (Element) configuration.getElementsByTagName("project").item(0);
            assertEquals("${project}", project.getAttribute("default-value"));
        }
    }

    private static Document resource(String name) throws Exception {
        try (InputStream stream = FixtureGuardCheckMojoMetadataTest.class
                .getClassLoader()
                .getResourceAsStream(name)) {
            assertNotNull(stream, name);
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(stream);
        }
    }

    private static List<Element> childElements(
            Element parent, String containerName, String memberName) {
        Element container = (Element) parent.getElementsByTagName(containerName).item(0);
        NodeList members = container.getElementsByTagName(memberName);
        return java.util.stream.IntStream.range(0, members.getLength())
                .mapToObj(index -> (Element) members.item(index))
                .toList();
    }

    private static String text(Element parent, String name) {
        return parent.getElementsByTagName(name).item(0).getTextContent().trim();
    }
}
