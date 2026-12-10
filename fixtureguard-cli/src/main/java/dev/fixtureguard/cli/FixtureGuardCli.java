package dev.fixtureguard.cli;

import java.io.FileDescriptor;
import java.io.FileOutputStream;

/** The sole class-name-runnable FixtureGuard process entry point. */
public final class FixtureGuardCli {
    private FixtureGuardCli() {}

    public static void main(String[] arguments) {
        RuntimeOutputTransport.ByteChannel stdout =
                new OutputStreamByteChannel(
                        new FileOutputStream(FileDescriptor.out));
        RuntimeOutputTransport.ByteChannel stderr =
                new OutputStreamByteChannel(
                        new FileOutputStream(FileDescriptor.err));

        int exit =
                CallerSuppliedInvocationCoordinator.coordinate(
                        arguments, stdout, stderr);
        System.exit(exit);
    }
}
