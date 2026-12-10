import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.EdECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Offline D027 verifier for the one Issue #152 recovery authorization. */
public final class FirstGaRecoveryAuthorizationTool {
    private static final String DECISION_COMMIT = "41d58906182dcb88f2065d21c8d9118df38b89d9";
    private static final String REPOSITORY = "AlloysP/fixtureguard";
    private static final String ANCHOR_PURPOSE = "issue-152-recovery";
    private static final String AUTHORIZATION_PURPOSE = "issue-152-delete-incident";
    private static final String KEY_ALIAS = "fixtureguard-issue-152-recovery-v1";
    private static final String INCIDENT_PATH = "SHOULD_NOT_CREATE";
    private static final String INCIDENT_MODE = "100644";
    private static final String INCIDENT_BLOB = "c1b0730e0133447badcfd47fd144e254807b06e1";
    private static final String WORKFLOW_PATH = ".github/workflows/ci.yml";
    private static final String WORKFLOW_BLOB = "6644bed27d92c05fd99bf78bce89ba4417749308";
    private static final String ZERO_OBJECT = "0000000000000000000000000000000000000000";
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]{40}");
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern LOWER_HEX_SIGNATURE = Pattern.compile("[0-9a-f]{128}");
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9._/-]+");
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+");
    private static final Pattern MODE = Pattern.compile("[0-7]{6}");
    private static final int RECORD_LIMIT = 4096;
    private static final int SPKI_LIMIT = 1024;
    private static final int GIT_SCALAR_LIMIT = 16 * 1024;
    private static final int GIT_OBJECT_LIMIT = 1024 * 1024;
    private static final int GIT_INVENTORY_LIMIT = 16 * 1024 * 1024;
    private static final Duration GIT_TIMEOUT = Duration.ofSeconds(15);

    private FirstGaRecoveryAuthorizationTool() {
    }

    public static void main(String[] arguments) {
        System.exit(verify(arguments, new ProcessGitRunner()).exitCode());
    }

    static VerificationResult verifyForTest(String[] arguments) {
        return verify(arguments, new ProcessGitRunner());
    }

    enum VerificationCategory {
        VERIFIED,
        INVOCATION,
        INPUT,
        ANCHOR_RECORD,
        AUTHORIZATION_RECORD,
        SIGNATURE_RECORD,
        PUBLIC_KEY,
        IDENTITY,
        AUTHENTICATION,
        REPOSITORY,
        PROVENANCE,
        WORKSPACE,
        TOOL
    }

    enum VerificationEnvelope {
        FULL_HISTORY,
        DEPTH_ONE_PULL_REQUEST_MERGE,
        POST_SQUASH_FULL_HISTORY,
        POST_SQUASH_DEPTH_ONE
    }

    record VerificationResult(int exitCode, VerificationCategory category,
                              VerificationEnvelope envelope) {
    }

    private static VerificationResult verify(String[] arguments, GitRunner runner) {
        try {
            VerificationEnvelope envelope = verifyComplete(arguments, runner);
            return new VerificationResult(0, VerificationCategory.VERIFIED, envelope);
        } catch (Rejected rejected) {
            return new VerificationResult(1, rejected.category, null);
        } catch (ToolFailure | RuntimeException failure) {
            return new VerificationResult(2, VerificationCategory.TOOL, null);
        }
    }

    private static VerificationEnvelope verifyComplete(String[] arguments, GitRunner runner)
            throws Rejected, ToolFailure {
        Path[] paths = parseInvocation(arguments);
        rejectRepositoryOverrides();

        Path repository = canonicalDirectory(paths[0], VerificationCategory.REPOSITORY);
        GitClient git = new GitClient(repository, runner);
        RepositoryContext context = inspectRepository(repository, git);

        InputFile anchorInput = readExternal(paths[1], RECORD_LIMIT, context);
        InputFile spkiInput = readExternal(paths[2], SPKI_LIMIT, context);
        InputFile authorizationInput = readExternal(paths[3], RECORD_LIMIT, context);
        InputFile signatureInput = readExternal(paths[4], RECORD_LIMIT, context);
        requireDistinctInputs(anchorInput, spkiInput, authorizationInput, signatureInput);

        Anchor anchor = parseAnchor(anchorInput.bytes);
        Authorization authorization = parseAuthorization(authorizationInput.bytes);
        DetachedSignature detachedSignature = parseSignature(signatureInput.bytes);
        validateIdentities(anchor, authorization, detachedSignature);
        PublicKey publicKey = validatePublicKey(spkiInput.bytes, anchor.publicKeySpkiSha256);
        verifySignature(publicKey, authorizationInput.bytes, detachedSignature.signatureHex);

        RepositorySnapshot before = snapshotRepository(context, git);
        requireWorkspaceClean(git);
        VerificationEnvelope envelope = verifyEnvelope(authorization, context, git, before);
        requireWorkspaceClean(git);
        RepositoryContext finalContext = inspectRepository(repository, git);
        if (!context.equals(finalContext)) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        RepositorySnapshot after = snapshotRepository(context, git);
        if (!before.equals(after)) {
            throw new Rejected(VerificationCategory.WORKSPACE);
        }

        revalidate(anchorInput, RECORD_LIMIT);
        revalidate(spkiInput, SPKI_LIMIT);
        revalidate(authorizationInput, RECORD_LIMIT);
        revalidate(signatureInput, RECORD_LIMIT);
        return envelope;
    }

    private static Path[] parseInvocation(String[] arguments) throws Rejected {
        if (arguments == null || arguments.length != 5) {
            throw new Rejected(VerificationCategory.INVOCATION);
        }
        Path[] result = new Path[5];
        for (int index = 0; index < arguments.length; index++) {
            String value = arguments[index];
            if (value == null || value.isEmpty() || hasControl(value)) {
                throw new Rejected(VerificationCategory.INVOCATION);
            }
            try {
                Path path = Path.of(value);
                if (!path.isAbsolute() || !path.normalize().equals(path)) {
                    throw new Rejected(VerificationCategory.INVOCATION);
                }
                result[index] = path;
            } catch (java.nio.file.InvalidPathException exception) {
                throw new Rejected(VerificationCategory.INVOCATION);
            }
        }
        return result;
    }

    private static boolean hasControl(String value) {
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) < 0x20 || value.charAt(index) == 0x7f) {
                return true;
            }
        }
        return false;
    }

    private static void rejectRepositoryOverrides() throws Rejected, ToolFailure {
        Set<String> forbidden = Set.of(
                "GIT_DIR", "GIT_WORK_TREE", "GIT_COMMON_DIR", "GIT_INDEX_FILE",
                "GIT_OBJECT_DIRECTORY", "GIT_ALTERNATE_OBJECT_DIRECTORIES",
                "GIT_REPLACE_REF_BASE", "GIT_SHALLOW_FILE", "GIT_NAMESPACE",
                "GIT_GRAFT_FILE", "GIT_QUARANTINE_PATH", "GIT_CONFIG_PARAMETERS",
                "GIT_CONFIG_COUNT");
        try {
            Map<String, String> environment = System.getenv();
            for (String name : environment.keySet()) {
                if (forbidden.contains(name)
                        || name.startsWith("GIT_CONFIG_KEY_")
                        || name.startsWith("GIT_CONFIG_VALUE_")) {
                    throw new Rejected(VerificationCategory.PROVENANCE);
                }
            }
        } catch (SecurityException exception) {
            throw new ToolFailure();
        }
    }

    private static RepositoryContext inspectRepository(Path repository, GitClient git)
            throws Rejected, ToolFailure {
        requireExact(git.required(VerificationCategory.REPOSITORY, GIT_SCALAR_LIMIT,
                        "rev-parse", "--path-format=absolute", "--show-toplevel"),
                bytes(repository + "\n"), VerificationCategory.REPOSITORY);
        requireExact(git.required(VerificationCategory.REPOSITORY, GIT_SCALAR_LIMIT,
                        "rev-parse", "--is-inside-work-tree"),
                bytes("true\n"), VerificationCategory.REPOSITORY);
        requireExact(git.required(VerificationCategory.REPOSITORY, GIT_SCALAR_LIMIT,
                        "rev-parse", "--is-bare-repository"),
                bytes("false\n"), VerificationCategory.REPOSITORY);
        requireExact(git.required(VerificationCategory.REPOSITORY, GIT_SCALAR_LIMIT,
                        "rev-parse", "--show-object-format=storage"),
                bytes("sha1\n"), VerificationCategory.REPOSITORY);

        byte[] origin = git.required(VerificationCategory.REPOSITORY, GIT_SCALAR_LIMIT,
                "config", "--local", "--no-includes", "--get-all", "remote.origin.url");
        String originText = asciiScalar(origin, VerificationCategory.REPOSITORY);
        if (!originText.equals("https://github.com/AlloysP/fixtureguard\n")
                && !originText.equals("https://github.com/AlloysP/fixtureguard.git\n")
                && !originText.equals("git@github.com:AlloysP/fixtureguard.git\n")) {
            throw new Rejected(VerificationCategory.REPOSITORY);
        }

        Path gitDirectory = gitPath(git, "--absolute-git-dir");
        Path commonDirectory = gitPath(git, "--git-common-dir");
        Path objectDirectory = gitPath(git, "--git-path", "objects");
        Path shallowPath = gitPathAllowMissing(git, "--git-path", "shallow");
        Path graftsPath = gitPathAllowMissing(git, "--git-path", "info/grafts");
        Path alternatesPath = gitPathAllowMissing(git, "--git-path", "objects/info/alternates");
        Path httpAlternatesPath = gitPathAllowMissing(git, "--git-path", "objects/info/http-alternates");
        Path sparseCheckoutPath = gitPathAllowMissing(git, "--git-path", "info/sparse-checkout");

        if (!gitDirectory.startsWith(commonDirectory) && !commonDirectory.startsWith(gitDirectory)) {
            throw new Rejected(VerificationCategory.REPOSITORY);
        }
        if (!objectDirectory.startsWith(commonDirectory)
                || !shallowPath.startsWith(commonDirectory)
                || !graftsPath.startsWith(commonDirectory)
                || !alternatesPath.startsWith(commonDirectory)
                || !httpAlternatesPath.startsWith(commonDirectory)
                || !sparseCheckoutPath.startsWith(commonDirectory)) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        requireAbsent(graftsPath, VerificationCategory.PROVENANCE);
        requireAbsent(alternatesPath, VerificationCategory.PROVENANCE);
        requireAbsent(httpAlternatesPath, VerificationCategory.PROVENANCE);
        requireAbsent(sparseCheckoutPath, VerificationCategory.PROVENANCE);
        requireNoPromisorPacks(objectDirectory);
        requireNoLocalExtension(git, "^extensions\\.");
        requireNoLocalExtension(git, "^include");
        requireNoLocalExtension(git, "^remote\\..*\\.promisor$");
        requireNoLocalKey(git, "core.sparseCheckout");
        requireNoLocalKey(git, "core.sparseCheckoutCone");
        requireNoLocalKey(git, "index.sparse");
        requireNoInProgressState(gitDirectory, commonDirectory);
        byte[] replacements = git.required(VerificationCategory.PROVENANCE, GIT_INVENTORY_LIMIT,
                "for-each-ref", "--format=%(refname)%00%(objectname)%00", "refs/replace/");
        if (replacements.length != 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        return new RepositoryContext(repository, gitDirectory, commonDirectory,
                objectDirectory, shallowPath);
    }

    private static void requireNoLocalExtension(GitClient git, String expression)
            throws Rejected, ToolFailure {
        GitOutput output = git.run(GIT_SCALAR_LIMIT,
                "config", "--local", "--no-includes", "--name-only", "--get-regexp", expression);
        if (output.unusable) {
            throw new ToolFailure();
        }
        if (output.exitCode == 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        if (output.exitCode != 1 || output.stdout.length != 0 || output.stderr.length != 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static void requireNoLocalKey(GitClient git, String key)
            throws Rejected, ToolFailure {
        GitOutput output = git.run(GIT_SCALAR_LIMIT,
                "config", "--local", "--no-includes", "--get-all", key);
        if (output.unusable) {
            throw new ToolFailure();
        }
        if (output.exitCode == 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        if (output.exitCode != 1 || output.stdout.length != 0 || output.stderr.length != 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static Path gitPath(GitClient git, String... arguments)
            throws Rejected, ToolFailure {
        Path path = gitPathAllowMissing(git, arguments);
        return canonicalDirectory(path, VerificationCategory.REPOSITORY);
    }

    private static Path gitPathAllowMissing(GitClient git, String... arguments)
            throws Rejected, ToolFailure {
        byte[] output = git.required(VerificationCategory.REPOSITORY, GIT_SCALAR_LIMIT,
                prepend("rev-parse", prepend("--path-format=absolute", arguments)));
        String value = asciiScalar(output, VerificationCategory.REPOSITORY);
        if (!value.endsWith("\n") || value.indexOf('\n') != value.length() - 1) {
            throw new Rejected(VerificationCategory.REPOSITORY);
        }
        try {
            Path path = Path.of(value.substring(0, value.length() - 1));
            if (!path.isAbsolute() || !path.normalize().equals(path)) {
                throw new Rejected(VerificationCategory.REPOSITORY);
            }
            return path;
        } catch (java.nio.file.InvalidPathException exception) {
            throw new Rejected(VerificationCategory.REPOSITORY);
        }
    }

    private static String[] prepend(String first, String[] rest) {
        String[] result = new String[rest.length + 1];
        result[0] = first;
        System.arraycopy(rest, 0, result, 1, rest.length);
        return result;
    }

    private static Path canonicalDirectory(Path path, VerificationCategory category)
            throws Rejected {
        try {
            BasicFileAttributes attributes = Files.readAttributes(path,
                    BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isDirectory() || attributes.isSymbolicLink()
                    || attributes.fileKey() == null) {
                throw new Rejected(category);
            }
            Path real = path.toRealPath();
            if (!real.equals(path)) {
                throw new Rejected(category);
            }
            return real;
        } catch (IOException | SecurityException exception) {
            throw new Rejected(category);
        }
    }

    private static void requireAbsent(Path path, VerificationCategory category)
            throws Rejected, ToolFailure {
        try {
            Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            throw new Rejected(category);
        } catch (NoSuchFileException expected) {
            return;
        } catch (Rejected rejected) {
            throw rejected;
        } catch (IOException | SecurityException exception) {
            throw new ToolFailure();
        }
    }

    private static void requireNoPromisorPacks(Path objectDirectory)
            throws Rejected, ToolFailure {
        Path packDirectory = objectDirectory.resolve("pack");
        try {
            if (!Files.exists(packDirectory, LinkOption.NOFOLLOW_LINKS)) {
                return;
            }
            try (var entries = Files.newDirectoryStream(packDirectory, "*.promisor")) {
                if (entries.iterator().hasNext()) {
                    throw new Rejected(VerificationCategory.PROVENANCE);
                }
            }
        } catch (Rejected rejected) {
            throw rejected;
        } catch (IOException | SecurityException exception) {
            throw new ToolFailure();
        }
    }

    private static void requireNoInProgressState(Path gitDirectory, Path commonDirectory)
            throws Rejected {
        Set<Path> roots = new HashSet<>();
        roots.add(gitDirectory);
        roots.add(commonDirectory);
        String[] fixedNames = {
                "index.lock", "HEAD.lock", "config.lock", "shallow.lock",
                "packed-refs.lock", "MERGE_HEAD", "CHERRY_PICK_HEAD", "REVERT_HEAD",
                "REBASE_HEAD", "BISECT_LOG", "BISECT_START", "AUTO_MERGE",
                "rebase-apply", "rebase-merge", "sequencer"
        };
        for (Path root : roots) {
            for (String name : fixedNames) {
                requireAbsentEvidence(root.resolve(name));
            }
            Path refs = root.resolve("refs");
            try {
                if (!Files.exists(refs, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }
                try (var paths = Files.walk(refs)) {
                    if (paths.anyMatch(path -> !path.equals(refs)
                            && path.getFileName().toString().endsWith(".lock"))) {
                        throw new Rejected(VerificationCategory.PROVENANCE);
                    }
                }
            } catch (Rejected rejected) {
                throw rejected;
            } catch (IOException | SecurityException exception) {
                throw new Rejected(VerificationCategory.PROVENANCE);
            }
        }
    }

    private static void requireAbsentEvidence(Path path) throws Rejected {
        try {
            Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            throw new Rejected(VerificationCategory.PROVENANCE);
        } catch (NoSuchFileException expected) {
            return;
        } catch (Rejected rejected) {
            throw rejected;
        } catch (IOException | SecurityException exception) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static InputFile readExternal(Path path, int limit, RepositoryContext context)
            throws Rejected {
        if (path.startsWith(context.root) || path.startsWith(context.gitDirectory)
                || path.startsWith(context.commonDirectory)) {
            throw new Rejected(VerificationCategory.INPUT);
        }
        try {
            Path real = path.toRealPath();
            if (!real.equals(path) || real.startsWith(context.root)
                    || real.startsWith(context.gitDirectory)
                    || real.startsWith(context.commonDirectory)) {
                throw new Rejected(VerificationCategory.INPUT);
            }
            BasicFileAttributes before = Files.readAttributes(path,
                    BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            UnixFileState unixBefore = readUnixFileState(path);
            if (!before.isRegularFile() || before.isSymbolicLink()
                    || before.fileKey() == null || before.size() < 1 || before.size() > limit
                    || unixBefore.linkCount != 1) {
                throw new Rejected(VerificationCategory.INPUT);
            }
            byte[] contents = readBounded(path, limit);
            BasicFileAttributes after = Files.readAttributes(path,
                    BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            UnixFileState unixAfter = readUnixFileState(path);
            if (!sameAttributes(before, after) || !unixBefore.equals(unixAfter)
                    || contents.length != before.size()
                    || !path.toRealPath().equals(real)) {
                throw new Rejected(VerificationCategory.INPUT);
            }
            return new InputFile(path, real, before.fileKey(), before.size(),
                    before.lastModifiedTime(), unixBefore.changeTime, contents);
        } catch (Rejected rejected) {
            throw rejected;
        } catch (IOException | SecurityException exception) {
            throw new Rejected(VerificationCategory.INPUT);
        }
    }

    private static byte[] readBounded(Path path, int limit) throws IOException {
        Set<OpenOption> options = Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
        try (SeekableByteChannel channel = Files.newByteChannel(path, options)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteBuffer buffer = ByteBuffer.allocate(1024);
            while (true) {
                int count = channel.read(buffer);
                if (count < 0) {
                    return output.toByteArray();
                }
                if (count == 0) {
                    continue;
                }
                if (output.size() + count > limit) {
                    throw new IOException();
                }
                output.write(buffer.array(), 0, count);
                buffer.clear();
            }
        }
    }

    private static boolean sameAttributes(BasicFileAttributes left, BasicFileAttributes right) {
        return right.isRegularFile() && !right.isSymbolicLink() && right.fileKey() != null
                && left.fileKey().equals(right.fileKey()) && left.size() == right.size()
                && left.lastModifiedTime().equals(right.lastModifiedTime());
    }

    private static UnixFileState readUnixFileState(Path path) throws IOException {
        Map<String, Object> values = Files.readAttributes(path, "unix:nlink,ctime",
                LinkOption.NOFOLLOW_LINKS);
        Object linkCount = values.get("nlink");
        Object changeTime = values.get("ctime");
        if (!(linkCount instanceof Number number) || !(changeTime instanceof FileTime time)) {
            throw new IOException();
        }
        return new UnixFileState(number.longValue(), time);
    }

    private static void requireDistinctInputs(InputFile... inputs) throws Rejected {
        Set<Path> paths = new HashSet<>();
        Set<Object> keys = new HashSet<>();
        for (InputFile input : inputs) {
            if (!paths.add(input.realPath) || !keys.add(input.fileKey)) {
                throw new Rejected(VerificationCategory.INPUT);
            }
        }
    }

    private static void revalidate(InputFile input, int limit) throws Rejected {
        try {
            BasicFileAttributes attributes = Files.readAttributes(input.path,
                    BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            UnixFileState unix = readUnixFileState(input.path);
            byte[] bytes = readBounded(input.path, limit);
            if (!attributes.isRegularFile() || attributes.isSymbolicLink()
                    || attributes.fileKey() == null || !attributes.fileKey().equals(input.fileKey)
                    || attributes.size() != input.size
                    || !attributes.lastModifiedTime().equals(input.modifiedTime)
                    || unix.linkCount != 1 || !unix.changeTime.equals(input.changeTime)
                    || !input.path.toRealPath().equals(input.realPath)
                    || !Arrays.equals(bytes, input.bytes)) {
                throw new Rejected(VerificationCategory.INPUT);
            }
        } catch (Rejected rejected) {
            throw rejected;
        } catch (IOException | SecurityException exception) {
            throw new Rejected(VerificationCategory.INPUT);
        }
    }

    private static Anchor parseAnchor(byte[] bytes) throws Rejected {
        String[] lines = canonicalLines(bytes, 8, VerificationCategory.ANCHOR_RECORD);
        requireLine(lines[0], "fixtureguard.recovery.anchor.v1", VerificationCategory.ANCHOR_RECORD);
        String repository = field(lines[1], "repository", TOKEN, VerificationCategory.ANCHOR_RECORD);
        String purpose = field(lines[2], "purpose", TOKEN, VerificationCategory.ANCHOR_RECORD);
        String decision = field(lines[3], "decisionCommit", OBJECT_ID, VerificationCategory.ANCHOR_RECORD);
        String bootstrap = field(lines[4], "bootstrapCommit", OBJECT_ID, VerificationCategory.ANCHOR_RECORD);
        String verifier = field(lines[5], "verifierSha256", SHA256, VerificationCategory.ANCHOR_RECORD);
        String key = field(lines[6], "publicKeySpkiSha256", SHA256, VerificationCategory.ANCHOR_RECORD);
        String alias = field(lines[7], "keyAlias", TOKEN, VerificationCategory.ANCHOR_RECORD);
        return new Anchor(repository, purpose, decision, bootstrap, verifier, key, alias);
    }

    private static Authorization parseAuthorization(byte[] bytes) throws Rejected {
        String[] lines = canonicalLines(bytes, 20, VerificationCategory.AUTHORIZATION_RECORD);
        requireLine(lines[0], "fixtureguard.recovery.authorization.v1",
                VerificationCategory.AUTHORIZATION_RECORD);
        return new Authorization(
                field(lines[1], "repository", TOKEN, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[2], "purpose", TOKEN, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[3], "decisionCommit", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[4], "bootstrapCommit", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[5], "verifierSha256", SHA256, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[6], "publicKeySpkiSha256", SHA256, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[7], "baseCommit", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[8], "baseTree", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[9], "candidateHead", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[10], "candidateTree", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[11], "authorizedChangeCount", DECIMAL, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[12], "authorizedChange0Status", TOKEN, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[13], "authorizedChange0Path", TOKEN, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[14], "authorizedChange0PriorMode", MODE, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[15], "authorizedChange0PriorBlob", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[16], "workflowPath", TOKEN, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[17], "workflowBlob", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[18], "postSquashParent", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD),
                field(lines[19], "postSquashTree", OBJECT_ID, VerificationCategory.AUTHORIZATION_RECORD));
    }

    private static DetachedSignature parseSignature(byte[] bytes) throws Rejected {
        String[] lines = canonicalLines(bytes, 3, VerificationCategory.SIGNATURE_RECORD);
        requireLine(lines[0], "fixtureguard.recovery.signature.v1",
                VerificationCategory.SIGNATURE_RECORD);
        return new DetachedSignature(
                field(lines[1], "publicKeySpkiSha256", SHA256,
                        VerificationCategory.SIGNATURE_RECORD),
                field(lines[2], "ed25519Signature", LOWER_HEX_SIGNATURE,
                        VerificationCategory.SIGNATURE_RECORD));
    }

    private static String[] canonicalLines(byte[] bytes, int lineCount,
                                            VerificationCategory category) throws Rejected {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) {
            throw new Rejected(category);
        }
        for (int index = 0; index < text.length(); index++) {
            char value = text.charAt(index);
            if (value != '\n' && (value < 0x20 || value > 0x7e)) {
                throw new Rejected(category);
            }
        }
        String[] split = text.split("\n", -1);
        if (split.length != lineCount + 1 || !split[lineCount].isEmpty()) {
            throw new Rejected(category);
        }
        return Arrays.copyOf(split, lineCount);
    }

    private static String field(String line, String name, Pattern valuePattern,
                                VerificationCategory category) throws Rejected {
        String prefix = name + "=";
        if (!line.startsWith(prefix)) {
            throw new Rejected(category);
        }
        String value = line.substring(prefix.length());
        if (!valuePattern.matcher(value).matches()) {
            throw new Rejected(category);
        }
        return value;
    }

    private static void requireLine(String actual, String expected,
                                    VerificationCategory category) throws Rejected {
        if (!actual.equals(expected)) {
            throw new Rejected(category);
        }
    }

    private static void validateIdentities(Anchor anchor, Authorization authorization,
                                           DetachedSignature signature) throws Rejected {
        if (!anchor.repository.equals(REPOSITORY)
                || !anchor.purpose.equals(ANCHOR_PURPOSE)
                || !anchor.decisionCommit.equals(DECISION_COMMIT)
                || !anchor.keyAlias.equals(KEY_ALIAS)
                || !authorization.repository.equals(REPOSITORY)
                || !authorization.purpose.equals(AUTHORIZATION_PURPOSE)
                || !authorization.decisionCommit.equals(anchor.decisionCommit)
                || !authorization.bootstrapCommit.equals(anchor.bootstrapCommit)
                || !authorization.verifierSha256.equals(anchor.verifierSha256)
                || !authorization.publicKeySpkiSha256.equals(anchor.publicKeySpkiSha256)
                || !signature.publicKeySpkiSha256.equals(anchor.publicKeySpkiSha256)
                || !authorization.authorizedChangeCount.equals("1")
                || !authorization.authorizedChange0Status.equals("D")
                || !authorization.authorizedChange0Path.equals(INCIDENT_PATH)
                || !authorization.authorizedChange0PriorMode.equals(INCIDENT_MODE)
                || !authorization.authorizedChange0PriorBlob.equals(INCIDENT_BLOB)
                || !authorization.workflowPath.equals(WORKFLOW_PATH)
                || !authorization.workflowBlob.equals(WORKFLOW_BLOB)
                || !authorization.postSquashParent.equals(authorization.baseCommit)
                || !authorization.postSquashTree.equals(authorization.candidateTree)
                || authorization.baseCommit.equals(authorization.candidateHead)
                || authorization.baseTree.equals(authorization.candidateTree)) {
            throw new Rejected(VerificationCategory.IDENTITY);
        }
    }

    private static PublicKey validatePublicKey(byte[] spki, String expectedDigest)
            throws Rejected, ToolFailure {
        try {
            KeyFactory factory = KeyFactory.getInstance("Ed25519");
            PublicKey key = factory.generatePublic(new X509EncodedKeySpec(spki));
            if (!(key instanceof EdECPublicKey edKey)
                    || !edKey.getParams().getName().equals("Ed25519")
                    || !"X.509".equals(key.getFormat())
                    || key.getEncoded() == null
                    || !Arrays.equals(spki, key.getEncoded())) {
                throw new Rejected(VerificationCategory.PUBLIC_KEY);
            }
            byte[] expected = decodeHex(expectedDigest, VerificationCategory.IDENTITY);
            byte[] actual = MessageDigest.getInstance("SHA-256").digest(spki);
            if (!MessageDigest.isEqual(expected, actual)) {
                throw new Rejected(VerificationCategory.IDENTITY);
            }
            return key;
        } catch (NoSuchAlgorithmException exception) {
            throw new ToolFailure();
        } catch (java.security.spec.InvalidKeySpecException exception) {
            throw new Rejected(VerificationCategory.PUBLIC_KEY);
        }
    }

    private static void verifySignature(PublicKey key, byte[] authorization, String signatureHex)
            throws Rejected, ToolFailure {
        byte[] signatureBytes = decodeHex(signatureHex, VerificationCategory.SIGNATURE_RECORD);
        if (signatureBytes.length != 64) {
            throw new Rejected(VerificationCategory.SIGNATURE_RECORD);
        }
        try {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(key);
            verifier.update(authorization);
            if (!verifier.verify(signatureBytes)) {
                throw new Rejected(VerificationCategory.AUTHENTICATION);
            }
        } catch (NoSuchAlgorithmException exception) {
            throw new ToolFailure();
        } catch (GeneralSecurityException exception) {
            throw new Rejected(VerificationCategory.AUTHENTICATION);
        }
    }

    private static byte[] decodeHex(String value, VerificationCategory category)
            throws Rejected {
        if ((value.length() & 1) != 0) {
            throw new Rejected(category);
        }
        byte[] output = new byte[value.length() / 2];
        for (int index = 0; index < output.length; index++) {
            int high = lowerHex(value.charAt(index * 2));
            int low = lowerHex(value.charAt(index * 2 + 1));
            if (high < 0 || low < 0) {
                throw new Rejected(category);
            }
            output[index] = (byte) ((high << 4) | low);
        }
        return output;
    }

    private static int lowerHex(char value) {
        if (value >= '0' && value <= '9') {
            return value - '0';
        }
        if (value >= 'a' && value <= 'f') {
            return value - 'a' + 10;
        }
        return -1;
    }

    private static RepositorySnapshot snapshotRepository(RepositoryContext context, GitClient git)
            throws Rejected, ToolFailure {
        String head = oneObjectId(git.required(VerificationCategory.PROVENANCE,
                GIT_SCALAR_LIMIT, "rev-parse", "--verify", "HEAD^{commit}"));
        String shallowText = asciiScalar(git.required(VerificationCategory.PROVENANCE,
                GIT_SCALAR_LIMIT, "rev-parse", "--is-shallow-repository"),
                VerificationCategory.PROVENANCE);
        if (!shallowText.equals("true\n") && !shallowText.equals("false\n")) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        boolean shallow = shallowText.equals("true\n");
        byte[] shallowBytes;
        if (shallow) {
            shallowBytes = readShallow(context.shallowPath, head);
        } else {
            requireAbsent(context.shallowPath, VerificationCategory.PROVENANCE);
            shallowBytes = new byte[0];
        }
        byte[] replacements = git.required(VerificationCategory.PROVENANCE,
                GIT_INVENTORY_LIMIT, "for-each-ref",
                "--format=%(refname)%00%(objectname)%00", "refs/replace/");
        if (replacements.length != 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        byte[] refs = git.required(VerificationCategory.PROVENANCE, GIT_INVENTORY_LIMIT,
                "for-each-ref", "--format=%(refname)%00%(objectname)%00");
        byte[] index = git.required(VerificationCategory.WORKSPACE, GIT_INVENTORY_LIMIT,
                "ls-files", "-z", "--stage");
        return new RepositorySnapshot(head, shallow, shallowBytes, refs, index);
    }

    private static byte[] readShallow(Path shallowPath, String head) throws Rejected {
        try {
            BasicFileAttributes before = Files.readAttributes(shallowPath,
                    BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!before.isRegularFile() || before.isSymbolicLink() || before.fileKey() == null
                    || before.size() > 1024) {
                throw new Rejected(VerificationCategory.PROVENANCE);
            }
            byte[] contents = readBounded(shallowPath, 1024);
            BasicFileAttributes after = Files.readAttributes(shallowPath,
                    BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!sameAttributes(before, after)
                    || !Arrays.equals(contents, bytes(head + "\n"))) {
                throw new Rejected(VerificationCategory.PROVENANCE);
            }
            return contents;
        } catch (Rejected rejected) {
            throw rejected;
        } catch (IOException | SecurityException exception) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static void requireWorkspaceClean(GitClient git) throws Rejected, ToolFailure {
        git.requiredQuiet(VerificationCategory.WORKSPACE,
                "diff-index", "--cached", "--quiet", "HEAD", "--");
        git.requiredQuiet(VerificationCategory.WORKSPACE,
                "diff-files", "--quiet", "--");
        byte[] untracked = git.required(VerificationCategory.WORKSPACE,
                GIT_INVENTORY_LIMIT, "ls-files", "-z", "--others");
        if (untracked.length != 0) {
            throw new Rejected(VerificationCategory.WORKSPACE);
        }
        byte[] index = git.required(VerificationCategory.WORKSPACE,
                GIT_INVENTORY_LIMIT, "ls-files", "-z", "--stage");
        byte[] flags = git.required(VerificationCategory.WORKSPACE,
                GIT_INVENTORY_LIMIT, "ls-files", "-z", "-v", "--cached");
        requireOrdinaryIndexFlags(flags);
        byte[] tree = git.required(VerificationCategory.WORKSPACE,
                GIT_INVENTORY_LIMIT, "ls-tree", "-rz", "--full-tree",
                "--format=%(objectmode) %(objectname)%x09%(path)", "HEAD");
        if (!Arrays.equals(normalizeIndex(index), tree)) {
            throw new Rejected(VerificationCategory.WORKSPACE);
        }
    }

    private static void requireOrdinaryIndexFlags(byte[] input) throws Rejected {
        int start = 0;
        while (start < input.length) {
            int end = indexOf(input, (byte) 0, start);
            if (end < 0 || end - start < 3 || input[start] != 'H' || input[start + 1] != ' ') {
                throw new Rejected(VerificationCategory.WORKSPACE);
            }
            start = end + 1;
        }
    }

    private static byte[] normalizeIndex(byte[] input) throws Rejected {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int start = 0;
        while (start < input.length) {
            int end = indexOf(input, (byte) 0, start);
            if (end < 0) {
                throw new Rejected(VerificationCategory.WORKSPACE);
            }
            String record = strictAscii(input, start, end, VerificationCategory.WORKSPACE);
            int tab = record.indexOf('\t');
            if (tab < 0 || !record.substring(0, tab).matches("[0-7]{6} [0-9a-f]{40} 0")) {
                throw new Rejected(VerificationCategory.WORKSPACE);
            }
            String normalized = record.substring(0, tab - 2) + record.substring(tab);
            output.writeBytes(bytes(normalized));
            output.write(0);
            start = end + 1;
        }
        return output.toByteArray();
    }

    private static VerificationEnvelope verifyEnvelope(Authorization authorization,
                                                         RepositoryContext context,
                                                         GitClient git,
                                                         RepositorySnapshot snapshot)
            throws Rejected, ToolFailure {
        String headType = objectType(git, snapshot.head);
        if (!headType.equals("commit")) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        CommitInfo head = commitInfo(git, snapshot.head);
        if (!head.tree.equals(authorization.candidateTree)) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        requireObjectType(git, authorization.candidateTree, "tree");
        requireCandidateTree(authorization, git);

        if (snapshot.head.equals(authorization.candidateHead)) {
            if (snapshot.shallow || !head.parents.equals(List.of(authorization.baseCommit))) {
                throw new Rejected(VerificationCategory.PROVENANCE);
            }
            requireFullBaseAndCandidate(authorization, git);
            requireCompleteClosure(git, authorization.candidateHead);
            return VerificationEnvelope.FULL_HISTORY;
        }

        if (snapshot.shallow && head.parents.size() == 2) {
            if (!head.parents.equals(List.of(authorization.baseCommit,
                    authorization.candidateHead))) {
                throw new Rejected(VerificationCategory.PROVENANCE);
            }
            requireHeadOnlyWalk(git, snapshot.head);
            requireMissingObject(git, authorization.baseCommit);
            requireMissingObject(git, authorization.candidateHead);
            validateDeltaIfBaseTreePresent(authorization, git);
            requireCompleteClosure(git, snapshot.head);
            return VerificationEnvelope.DEPTH_ONE_PULL_REQUEST_MERGE;
        }

        if (!head.parents.equals(List.of(authorization.baseCommit))) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        if (!snapshot.shallow) {
            requireFullBase(authorization, git);
            requireCompleteClosure(git, snapshot.head);
            validateCandidateIfPresent(authorization, git);
            return VerificationEnvelope.POST_SQUASH_FULL_HISTORY;
        }
        requireHeadOnlyWalk(git, snapshot.head);
        requireMissingObject(git, authorization.baseCommit);
        validateDeltaIfBaseTreePresent(authorization, git);
        validateCandidateIfPresent(authorization, git);
        requireCompleteClosure(git, snapshot.head);
        return VerificationEnvelope.POST_SQUASH_DEPTH_ONE;
    }

    private static void requireCandidateTree(Authorization authorization, GitClient git)
            throws Rejected, ToolFailure {
        byte[] workflow = git.required(VerificationCategory.PROVENANCE,
                GIT_SCALAR_LIMIT, "ls-tree", "-z", "--full-tree",
                "--format=%(objectmode) %(objecttype) %(objectname)%x09%(path)",
                authorization.candidateTree, "--", WORKFLOW_PATH);
        requireExact(workflow, bytes("100644 blob " + WORKFLOW_BLOB + "\t" + WORKFLOW_PATH + "\0"),
                VerificationCategory.PROVENANCE);
        requireObjectType(git, WORKFLOW_BLOB, "blob");
        byte[] incident = git.required(VerificationCategory.PROVENANCE,
                GIT_SCALAR_LIMIT, "ls-tree", "-z", "--full-tree",
                "--format=%(objectmode) %(objecttype) %(objectname)%x09%(path)",
                authorization.candidateTree, "--", INCIDENT_PATH);
        if (incident.length != 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static void requireFullBaseAndCandidate(Authorization authorization, GitClient git)
            throws Rejected, ToolFailure {
        requireFullBase(authorization, git);
        requireObjectType(git, authorization.candidateHead, "commit");
        CommitInfo candidate = commitInfo(git, authorization.candidateHead);
        if (!candidate.tree.equals(authorization.candidateTree)
                || !candidate.parents.equals(List.of(authorization.baseCommit))) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static void requireFullBase(Authorization authorization, GitClient git)
            throws Rejected, ToolFailure {
        requireObjectType(git, authorization.baseCommit, "commit");
        CommitInfo base = commitInfo(git, authorization.baseCommit);
        if (!base.tree.equals(authorization.baseTree)) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        requireObjectType(git, authorization.baseTree, "tree");
        requireExactDelta(authorization, git);
        requireCompleteClosure(git, authorization.baseCommit);
    }

    private static void requireCompleteClosure(GitClient git, String commit)
            throws Rejected, ToolFailure {
        GitOutput closure = git.run(GIT_INVENTORY_LIMIT,
                "rev-list", "--objects", "--missing=error", commit);
        requireUsableSuccess(closure, VerificationCategory.PROVENANCE, false);
    }

    private static void requireExactDelta(Authorization authorization, GitClient git)
            throws Rejected, ToolFailure {
        byte[] baseIncident = git.required(VerificationCategory.PROVENANCE,
                GIT_SCALAR_LIMIT, "ls-tree", "-z", "--full-tree",
                "--format=%(objectmode) %(objecttype) %(objectname)%x09%(path)",
                authorization.baseTree, "--", INCIDENT_PATH);
        requireExact(baseIncident, bytes("100644 blob " + INCIDENT_BLOB + "\t" + INCIDENT_PATH + "\0"),
                VerificationCategory.PROVENANCE);
        requireObjectType(git, INCIDENT_BLOB, "blob");
        byte[] delta = git.required(VerificationCategory.PROVENANCE,
                GIT_INVENTORY_LIMIT, "diff-tree", "--no-commit-id", "-r", "--no-renames",
                "--raw", "--abbrev=40", "-z", authorization.baseTree,
                authorization.candidateTree);
        byte[] expected = bytes(":" + INCIDENT_MODE + " 000000 " + INCIDENT_BLOB + " "
                + ZERO_OBJECT + " D\0" + INCIDENT_PATH + "\0");
        requireExact(delta, expected, VerificationCategory.PROVENANCE);
    }

    private static void validateDeltaIfBaseTreePresent(Authorization authorization, GitClient git)
            throws Rejected, ToolFailure {
        String type = objectType(git, authorization.baseTree);
        if (type.equals("missing")) {
            return;
        }
        if (!type.equals("tree")) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        requireExactDelta(authorization, git);
    }

    private static void validateCandidateIfPresent(Authorization authorization, GitClient git)
            throws Rejected, ToolFailure {
        String type = objectType(git, authorization.candidateHead);
        if (type.equals("missing")) {
            return;
        }
        if (!type.equals("commit")) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        CommitInfo candidate = commitInfo(git, authorization.candidateHead);
        if (!candidate.tree.equals(authorization.candidateTree)
                || !candidate.parents.equals(List.of(authorization.baseCommit))) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static void requireHeadOnlyWalk(GitClient git, String head)
            throws Rejected, ToolFailure {
        requireExact(git.required(VerificationCategory.PROVENANCE, GIT_SCALAR_LIMIT,
                        "rev-list", "--parents", "--max-count=1", "HEAD"),
                bytes(head + "\n"), VerificationCategory.PROVENANCE);
    }

    private static void requireMissingObject(GitClient git, String object)
            throws Rejected, ToolFailure {
        if (!objectType(git, object).equals("missing")) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static void requireObjectType(GitClient git, String object, String expected)
            throws Rejected, ToolFailure {
        if (!objectType(git, object).equals(expected)) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
    }

    private static String objectType(GitClient git, String object)
            throws Rejected, ToolFailure {
        byte[] output = git.requiredWithInput(VerificationCategory.PROVENANCE,
                GIT_SCALAR_LIMIT, bytes(object + "\n"), "cat-file",
                "--batch-check=%(objectname) %(objecttype)");
        String text = asciiScalar(output, VerificationCategory.PROVENANCE);
        if (text.equals(object + " missing\n")) {
            return "missing";
        }
        for (String type : List.of("blob", "commit", "tag", "tree")) {
            if (text.equals(object + " " + type + "\n")) {
                return type;
            }
        }
        throw new Rejected(VerificationCategory.PROVENANCE);
    }

    private static CommitInfo commitInfo(GitClient git, String object)
            throws Rejected, ToolFailure {
        byte[] contents = git.required(VerificationCategory.PROVENANCE,
                GIT_OBJECT_LIMIT, "cat-file", "commit", object);
        int headerEnd = findDoubleLf(contents);
        if (headerEnd < 0) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        String header = strictAscii(contents, 0, headerEnd, VerificationCategory.PROVENANCE);
        String[] lines = header.split("\n", -1);
        if (lines.length < 3 || !lines[0].startsWith("tree ")
                || !OBJECT_ID.matcher(lines[0].substring(5)).matches()) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        String tree = lines[0].substring(5);
        List<String> parents = new ArrayList<>();
        boolean metadata = false;
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index];
            if (line.startsWith("tree ")) {
                throw new Rejected(VerificationCategory.PROVENANCE);
            }
            if (line.startsWith("parent ")) {
                String parent = line.substring(7);
                if (metadata || !OBJECT_ID.matcher(parent).matches()) {
                    throw new Rejected(VerificationCategory.PROVENANCE);
                }
                parents.add(parent);
            } else {
                metadata = true;
            }
        }
        return new CommitInfo(tree, List.copyOf(parents));
    }

    private static int findDoubleLf(byte[] bytes) {
        for (int index = 0; index + 1 < bytes.length; index++) {
            if (bytes[index] == '\n' && bytes[index + 1] == '\n') {
                return index;
            }
        }
        return -1;
    }

    private static String oneObjectId(byte[] output) throws Rejected {
        String value = asciiScalar(output, VerificationCategory.PROVENANCE);
        if (!value.endsWith("\n") || value.indexOf('\n') != value.length() - 1) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        String object = value.substring(0, value.length() - 1);
        if (!OBJECT_ID.matcher(object).matches()) {
            throw new Rejected(VerificationCategory.PROVENANCE);
        }
        return object;
    }

    private static String asciiScalar(byte[] bytes, VerificationCategory category)
            throws Rejected {
        return strictAscii(bytes, 0, bytes.length, category);
    }

    private static String strictAscii(byte[] bytes, int start, int end,
                                      VerificationCategory category) throws Rejected {
        for (int index = start; index < end; index++) {
            int value = bytes[index] & 0xff;
            if (value != '\n' && value != 0 && value != '\t'
                    && (value < 0x20 || value > 0x7e)) {
                throw new Rejected(category);
            }
        }
        return new String(bytes, start, end - start, StandardCharsets.US_ASCII);
    }

    private static void requireExact(byte[] actual, byte[] expected,
                                     VerificationCategory category) throws Rejected {
        if (!Arrays.equals(actual, expected)) {
            throw new Rejected(category);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static int indexOf(byte[] input, byte target, int start) {
        for (int index = start; index < input.length; index++) {
            if (input[index] == target) {
                return index;
            }
        }
        return -1;
    }

    private static void requireUsableSuccess(GitOutput output, VerificationCategory category,
                                             boolean requireEmptyStdout)
            throws Rejected, ToolFailure {
        if (output.unusable) {
            throw new ToolFailure();
        }
        if (output.exitCode != 0 || output.stderr.length != 0
                || (requireEmptyStdout && output.stdout.length != 0)) {
            throw new Rejected(category);
        }
    }

    private record Anchor(String repository, String purpose, String decisionCommit,
                          String bootstrapCommit, String verifierSha256,
                          String publicKeySpkiSha256, String keyAlias) {
    }

    private record Authorization(String repository, String purpose, String decisionCommit,
                                 String bootstrapCommit, String verifierSha256,
                                 String publicKeySpkiSha256, String baseCommit,
                                 String baseTree, String candidateHead, String candidateTree,
                                 String authorizedChangeCount, String authorizedChange0Status,
                                 String authorizedChange0Path, String authorizedChange0PriorMode,
                                 String authorizedChange0PriorBlob, String workflowPath,
                                 String workflowBlob, String postSquashParent,
                                 String postSquashTree) {
    }

    private record DetachedSignature(String publicKeySpkiSha256, String signatureHex) {
    }

    private record InputFile(Path path, Path realPath, Object fileKey, long size,
                             FileTime modifiedTime, FileTime changeTime, byte[] bytes) {
    }

    private record UnixFileState(long linkCount, FileTime changeTime) {
    }

    private record RepositoryContext(Path root, Path gitDirectory, Path commonDirectory,
                                     Path objectDirectory, Path shallowPath) {
    }

    private record RepositorySnapshot(String head, boolean shallow, byte[] shallowBytes,
                                      byte[] refs, byte[] index) {
        @Override
        public boolean equals(Object other) {
            if (!(other instanceof RepositorySnapshot that)) {
                return false;
            }
            return head.equals(that.head) && shallow == that.shallow
                    && Arrays.equals(shallowBytes, that.shallowBytes)
                    && Arrays.equals(refs, that.refs) && Arrays.equals(index, that.index);
        }

        @Override
        public int hashCode() {
            int result = head.hashCode();
            result = 31 * result + Boolean.hashCode(shallow);
            result = 31 * result + Arrays.hashCode(shallowBytes);
            result = 31 * result + Arrays.hashCode(refs);
            return 31 * result + Arrays.hashCode(index);
        }
    }

    private record CommitInfo(String tree, List<String> parents) {
    }

    private static final class Rejected extends Exception {
        private static final long serialVersionUID = 1L;
        private final VerificationCategory category;

        private Rejected(VerificationCategory category) {
            super(null, null, false, false);
            this.category = category;
        }
    }

    private static final class ToolFailure extends Exception {
        private static final long serialVersionUID = 1L;

        private ToolFailure() {
            super(null, null, false, false);
        }
    }

    private interface GitRunner {
        GitOutput run(Path repository, List<String> arguments, byte[] input, int limit)
                throws ToolFailure;
    }

    private record GitOutput(int exitCode, byte[] stdout, byte[] stderr, boolean unusable) {
    }

    private static final class GitClient {
        private final Path repository;
        private final GitRunner runner;

        private GitClient(Path repository, GitRunner runner) {
            this.repository = repository;
            this.runner = runner;
        }

        private GitOutput run(int limit, String... arguments) throws ToolFailure {
            return runner.run(repository, List.of(arguments), new byte[0], limit);
        }

        private byte[] required(VerificationCategory category, int limit, String... arguments)
                throws Rejected, ToolFailure {
            return requiredWithInput(category, limit, new byte[0], arguments);
        }

        private byte[] requiredWithInput(VerificationCategory category, int limit, byte[] input,
                                         String... arguments) throws Rejected, ToolFailure {
            GitOutput output = runner.run(repository, List.of(arguments), input, limit);
            requireUsableSuccess(output, category, false);
            return output.stdout;
        }

        private void requiredQuiet(VerificationCategory category, String... arguments)
                throws Rejected, ToolFailure {
            GitOutput output = run(GIT_SCALAR_LIMIT, arguments);
            requireUsableSuccess(output, category, true);
        }
    }

    private static final class ProcessGitRunner implements GitRunner {
        @Override
        public GitOutput run(Path repository, List<String> arguments, byte[] input, int limit)
                throws ToolFailure {
            List<String> command = new ArrayList<>();
            command.add("git");
            command.add("--no-pager");
            command.add("--no-replace-objects");
            command.add("--literal-pathspecs");
            command.add("-c");
            command.add("core.attributesFile=/dev/null");
            command.add("-c");
            command.add("core.fsmonitor=false");
            command.add("-c");
            command.add("core.untrackedCache=false");
            command.add("-c");
            command.add("core.commitGraph=false");
            command.add("-c");
            command.add("core.fileMode=true");
            command.add("-c");
            command.add("core.trustctime=true");
            command.add("-c");
            command.add("core.checkStat=default");
            command.add("-c");
            command.add("core.symlinks=true");
            command.add("-c");
            command.add("core.ignoreCase=false");
            command.addAll(arguments);
            Process process;
            try {
                ProcessBuilder builder = new ProcessBuilder(command);
                builder.directory(repository.toFile());
                Map<String, String> environment = builder.environment();
                environment.clear();
                environment.put("LANG", "C");
                environment.put("LC_ALL", "C");
                environment.put("TZ", "UTC");
                environment.put("GIT_NO_LAZY_FETCH", "1");
                environment.put("GIT_NO_REPLACE_OBJECTS", "1");
                environment.put("GIT_OPTIONAL_LOCKS", "0");
                environment.put("GIT_TERMINAL_PROMPT", "0");
                environment.put("GIT_CONFIG_NOSYSTEM", "1");
                environment.put("GIT_CONFIG_GLOBAL", "/dev/null");
                environment.put("GIT_ATTR_NOSYSTEM", "1");
                environment.put("GIT_LITERAL_PATHSPECS", "1");
                process = builder.start();
            } catch (IOException | SecurityException exception) {
                throw new ToolFailure();
            }

            FutureTask<byte[]> stdoutTask = new FutureTask<>(
                    () -> readProcessStream(process.getInputStream(), limit));
            FutureTask<byte[]> stderrTask = new FutureTask<>(
                    () -> readProcessStream(process.getErrorStream(), limit));
            Thread stdoutThread = Thread.ofVirtual().start(stdoutTask);
            Thread stderrThread = Thread.ofVirtual().start(stderrTask);
            boolean unusable = false;
            try (OutputStream stdin = process.getOutputStream()) {
                stdin.write(input);
            } catch (IOException exception) {
                unusable = true;
            }
            try {
                if (!process.waitFor(GIT_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {
                    unusable = true;
                    process.destroyForcibly();
                    process.waitFor(2, TimeUnit.SECONDS);
                }
                stdoutThread.join(Duration.ofSeconds(2));
                stderrThread.join(Duration.ofSeconds(2));
                if (stdoutThread.isAlive() || stderrThread.isAlive()) {
                    unusable = true;
                    stdoutThread.interrupt();
                    stderrThread.interrupt();
                }
                byte[] stdout = stdoutTask.isDone() ? stdoutTask.get() : new byte[0];
                byte[] stderr = stderrTask.isDone() ? stderrTask.get() : new byte[0];
                int exitCode = process.isAlive() ? -1 : process.exitValue();
                boolean signalStyleTermination = exitCode == 137 || exitCode == 143;
                return new GitOutput(exitCode, stdout, stderr,
                        unusable || signalStyleTermination);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
                throw new ToolFailure();
            } catch (ExecutionException exception) {
                return new GitOutput(process.isAlive() ? -1 : process.exitValue(),
                        new byte[0], new byte[0], true);
            }
        }

        private static byte[] readProcessStream(InputStream stream, int limit) throws IOException {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            while (true) {
                int count = stream.read(buffer);
                if (count < 0) {
                    return output.toByteArray();
                }
                if (output.size() + count > limit) {
                    throw new IOException();
                }
                output.write(buffer, 0, count);
            }
        }
    }
}
