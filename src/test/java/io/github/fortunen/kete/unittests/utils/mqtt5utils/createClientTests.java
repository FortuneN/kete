package io.github.fortunen.kete.unittests.utils.mqtt5utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.Mqtt5Utils;

public class createClientTests {

	@Test
	public void shouldCreateAClientThatIsNotConnected() throws Exception {

		// act

		var client = Mqtt5Utils.createClient("ssl://broker.example:8883", "kete-1");

		// assert

		assertThat(client.getServerURI()).isEqualTo("ssl://broker.example:8883");
		assertThat(client.getClientId()).isEqualTo("kete-1");
		assertThat(client.isConnected()).isFalse();
		assertThat(client.getTimeToWait()).isEqualTo(-1);

		// cleanup

		client.close();
	}

	// without a store in memory the client creates a folder with its id in the working directory of Keycloak

	@Test
	public void shouldNotWriteToTheDisk() throws Exception {

		// arrange

		var clientId = UUID.randomUUID().toString().replace("-", "");

		// act

		var client = Mqtt5Utils.createClient("tcp://broker.example:1883", clientId);

		// assert

		try (var files = Files.list(Path.of("").toAbsolutePath())) {
			assertThat(files).noneMatch(file -> file.getFileName().toString().startsWith(clientId));
		}

		// cleanup

		client.close();
	}

	@Test
	public void shouldPassOnThatTheUrlCannotBeUsed() {

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.createClient("ftp://broker.example:21", "kete-1"));

		// assert

		assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ftp");
	}
}
