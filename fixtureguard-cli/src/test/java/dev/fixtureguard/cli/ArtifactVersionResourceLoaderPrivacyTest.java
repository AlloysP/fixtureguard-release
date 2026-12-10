package dev.fixtureguard.cli;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;

public final class ArtifactVersionResourceLoaderPrivacyTest {
    public void testLoaderRemainsPackagePrivateFieldFreeAndStatic()
            throws Exception {
        Class<ArtifactVersionResourceLoader> type =
                ArtifactVersionResourceLoader.class;
        CliTestSupport.assertFalse(
                Modifier.isPublic(type.getModifiers()),
                "resource loader became public");
        CliTestSupport.assertTrue(
                Modifier.isFinal(type.getModifiers()),
                "resource loader stopped being final");
        CliTestSupport.assertEquals(
                0, type.getDeclaredFields().length, "resource loader retained state");
        CliTestSupport.assertEquals(
                1,
                type.getDeclaredConstructors().length,
                "resource loader constructor inventory changed");
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            CliTestSupport.assertTrue(
                    Modifier.isPrivate(constructor.getModifiers()),
                    "resource loader constructor became accessible");
        }
        CliTestSupport.assertEquals(
                3,
                type.getDeclaredMethods().length,
                "resource loader method inventory changed");
        for (Method method : type.getDeclaredMethods()) {
            CliTestSupport.assertTrue(
                    Modifier.isStatic(method.getModifiers()),
                    "resource loader retained instance behavior");
            CliTestSupport.assertFalse(
                    Modifier.isPublic(method.getModifiers()),
                    "resource loader exposed public API");
        }
    }

    public void testLoaderBytecodeUsesOnlyTheExactClasspathResourceAndDecoder()
            throws Exception {
        String bytecode = classBytes(ArtifactVersionResourceLoader.class);

        for (String required : new String[] {
            "dev/fixtureguard/cli/artifact-version.txt",
            "getResources",
            "openStream",
            "readAllBytes",
            "UTF_8",
            "newDecoder",
            "REPORT",
            "onMalformedInput",
            "onUnmappableCharacter",
            "InvalidArtifactVersionException"
        }) {
            CliTestSupport.assertTrue(
                    bytecode.contains(required),
                    "resource loader lost required bounded behavior");
        }

        for (String forbidden : new String[] {
            "getResourceAsStream",
            "java/nio/file/Files",
            "java/lang/System",
            "getenv",
            "getProperty",
            "MANIFEST",
            "pom.xml",
            ".git",
            "unknown",
            "HttpClient",
            "Socket",
            "URLConnection.getContent",
            "Logger",
            "PrintStream",
            "getMessage",
            "getLocalizedMessage",
            "getCause",
            "getSuppressed",
            "getStackTrace",
            "printStackTrace",
            "arraycopy",
            "copyOf",
            "trim",
            "strip",
            "normalize"
        }) {
            CliTestSupport.assertFalse(
                    bytecode.contains(forbidden),
                    "resource loader contains a forbidden fallback or inspection");
        }
    }

    private static String classBytes(Class<?> type) throws Exception {
        try (InputStream input =
                type.getResourceAsStream(type.getSimpleName() + ".class")) {
            CliTestSupport.assertTrue(
                    input != null, "production class resource is unavailable");
            return new String(
                    input.readAllBytes(), StandardCharsets.ISO_8859_1);
        }
    }
}
