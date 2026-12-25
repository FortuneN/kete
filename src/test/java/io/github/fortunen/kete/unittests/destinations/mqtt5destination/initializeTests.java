package io.github.fortunen.kete.unittests.destinations.mqtt5destination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.paho.mqttv5.client.MqttClient;
import org.eclipse.paho.mqttv5.client.MqttConnectionOptions;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.mqtt5.Mqtt5Destination;
import io.github.fortunen.kete.destinations.mqtt5.Mqtt5DestinationConfig;

public class initializeTests {

	@Test
	public void shouldLimitTheWaitOnlyWhileConnecting() throws Exception {

		// arrange

		var clientArguments = new ArrayList<List<?>>();
		var config = mock(Mqtt5DestinationConfig.class);
		var connectOptions = new MqttConnectionOptions();
		var destination = new Mqtt5Destination();

		destination.setConfig(config);
		when(config.getClientIdPrefix()).thenReturn("kete");
		when(config.getConnectionTimeoutSeconds()).thenReturn(10);
		when(config.getUrl()).thenReturn("tcp://broker:1883");
		when(config.getConnectOptions()).thenReturn(connectOptions);
		when(config.getClientIdCounter()).thenReturn(new AtomicInteger(4));

		try (var clients = mockConstruction(MqttClient.class, (client, context) -> clientArguments.add(context.arguments()))) {

			// act

			destination.doInitialize();

			// assert

			var client = clients.constructed().getFirst();
			var inOrder = inOrder(client);

			assertThat(destination.getClient()).isSameAs(client);
			assertThat(clientArguments.getFirst()).asList().startsWith("tcp://broker:1883", "kete-5");
			inOrder.verify(client).setTimeToWait(30_000);
			inOrder.verify(client).connect(connectOptions);
			inOrder.verify(client).setTimeToWait(-1);
		}
	}
}
