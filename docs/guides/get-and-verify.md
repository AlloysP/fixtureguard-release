# Get and verify FixtureGuard 1.0.0

FixtureGuard `1.0.0` uses two channels: the CLI JAR in the `FixtureGuard 1.0.0`
GitHub Release of `AlloysP/fixtureguard-release` (tag `v1.0.0`), and the Maven
plugin on Maven Central. Both need Java 21.

## CLI

Download `fixtureguard-cli-1.0.0.jar` and `fixtureguard-cli-1.0.0.jar.sha256`
from that release, for example with the GitHub CLI:

```text
gh release download v1.0.0 --repo AlloysP/fixtureguard-release --pattern 'fixtureguard-cli-1.0.0.jar*'
```

Check the SHA-256 and verify the immutable release and the JAR against
GitHub's release attestation:

```text
sha256sum --check fixtureguard-cli-1.0.0.jar.sha256
gh release verify v1.0.0 --repo AlloysP/fixtureguard-release
gh release verify-asset v1.0.0 fixtureguard-cli-1.0.0.jar --repo AlloysP/fixtureguard-release
```

On macOS, use `shasum -a 256 --check fixtureguard-cli-1.0.0.jar.sha256` for
the checksum step.

Then run it with Java 21, using the [README](../../README.md) command forms after `java -jar`:

```text
java -jar fixtureguard-cli-1.0.0.jar version
java -jar fixtureguard-cli-1.0.0.jar check --config fixtureguard.yml
```

No installed `fixtureguard` command, launcher, or package-manager channel is
provided.

## Maven

The plugin coordinates are `dev.fixtureguard:fixtureguard-maven-plugin:1.0.0`.
Maven resolves the plugin, its `fixtureguard-core` dependency, and the
`fixtureguard-parent` POM from Central; core and parent are not a supported
Java library or parent API. Use only
the supported lifecycle binding or direct invocation in the
[Maven plugin contract](../reference/maven-plugin.md).

## Rebuild from source

To rebuild the `1.0.0` artifacts, check out tag `v1.0.0` of
`AlloysP/fixtureguard-release` and run the checked-in Maven Wrapper with Java
21 and the explicit `1.0.0` version projection:

```text
./mvnw -B -ntp -Pfirst-ga-candidate -Drevision=1.0.0 -DskipTests clean package
```

`-DskipTests` skips the tests because they check the development version
`0.1.0-SNAPSHOT`, not the projected `1.0.0`.

The CLI JAR is written to `fixtureguard-cli/target/fixtureguard-cli-1.0.0.jar`.
The build pins its output timestamp for reproducible output. Built with the
same Java 21 toolchain, the JAR's SHA-256 should match the published checksum
file.
