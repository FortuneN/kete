package io.github.fortunen.kete.testutils;

import org.testcontainers.images.builder.Transferable;
import org.testcontainers.kafka.KafkaContainer;

import com.github.dockerjava.api.command.InspectContainerResponse;

// KafkaContainer runs its start script as soon as the file exists. When Docker is still writing it, the container exits
// with "Text file busy", so this one waits for a second file that is copied after the script

public class KafkaTestContainer extends KafkaContainer {

	protected static final String START_SCRIPT = "/tmp/testcontainers_start.sh";

	private static final String READY_FILE = "/tmp/testcontainers_start.ready";

	public KafkaTestContainer(String imageName) {
		super(imageName);
		withCommand("sh", "-c", "while [ ! -f " + READY_FILE + " ]; do sleep 0.1; done; " + START_SCRIPT);
	}

	@Override
	protected void containerIsStarting(InspectContainerResponse containerInfo) {
		copyStartScript(containerInfo);
		copyFileToContainer(Transferable.of(""), READY_FILE);
	}

	protected void copyStartScript(InspectContainerResponse containerInfo) {
		super.containerIsStarting(containerInfo);
	}
}
