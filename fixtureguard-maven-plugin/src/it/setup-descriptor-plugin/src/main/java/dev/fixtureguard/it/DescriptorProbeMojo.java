package dev.fixtureguard.it;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;

/** Synthetic evidence that descriptor inheritance metadata does not control POM execution inheritance. */
@Mojo(
        name = "probe",
        defaultPhase = LifecyclePhase.VERIFY,
        aggregator = true,
        threadSafe = true,
        inheritByDefault = false)
public final class DescriptorProbeMojo extends AbstractMojo {
    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        getLog().info("fixtureguard.descriptor-probe.v1 outcome=executed");
    }
}
