package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import org.testcontainers.utility.MountableFile;

import com.github.dockerjava.api.command.InspectContainerResponse;

import dasniko.testcontainers.keycloak.KeycloakContainer;

// KETE runs inside Keycloak in the end-to-end tests, out of sight of the coverage agent of the test JVM

public class MeasuredKeycloakContainer extends KeycloakContainer {

	private static final int STOP_TIMEOUT_SECONDS = 60;
	private static final String AGENT_IN_CONTAINER = "/opt/jacoco/agent.jar";
	private static final String DATA_IN_CONTAINER = "/tmp/jacoco.exec";
	private static final Path CLASSES = Path.of("target/classes");
	private static final Path EXECUTION_DATA = Path.of("target/jacoco-keycloak.exec");

	private final boolean measured;

	public MeasuredKeycloakContainer(String image) {

		super(image);

		var agent = JacocoUtils.findAgent();

		measured = agent.isPresent();

		agent.ifPresent(path -> withCopyFileToContainer(MountableFile.forHostPath(path, 0444), AGENT_IN_CONTAINER)
			.withEnv("JAVA_OPTS_APPEND", "-javaagent:" + AGENT_IN_CONTAINER + "=destfile=" + DATA_IN_CONTAINER + ",includes=io.github.fortunen.kete.*"));
	}

	// testcontainers kills the container; the agent writes its data only when the JVM shuts down

	@Override
	protected void containerIsStopping(InspectContainerResponse containerInfo) {

		super.containerIsStopping(containerInfo);

		if (!measured) {
			return;
		}

		getDockerClient().stopContainerCmd(getContainerId()).withTimeout(STOP_TIMEOUT_SECONDS).exec();
		append(copyFileFromContainer(DATA_IN_CONTAINER, input -> input.readAllBytes()));
	}

	private static synchronized void append(byte[] executionData) {
		try {
			Files.write(EXECUTION_DATA, JacocoUtils.mapToClasses(executionData, CLASSES), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}
}
