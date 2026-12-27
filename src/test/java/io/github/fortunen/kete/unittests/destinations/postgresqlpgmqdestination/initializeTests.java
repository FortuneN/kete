package io.github.fortunen.kete.unittests.destinations.postgresqlpgmqdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.postgresqlpgmq.PostgresqlPgmqDestination;
import io.github.fortunen.kete.destinations.postgresqlpgmq.PostgresqlPgmqDestinationConfig;
import io.github.fortunen.kete.utils.PostgresqlUtils;

public class initializeTests {

	private static final PostgresqlUtils.ConnectionMaterial MATERIAL = new PostgresqlUtils.ConnectionMaterial("jdbc:postgresql://localhost:5432/events", new Properties(), null);

	@Test
	public void shouldConnectWithTheSettingsOfTheConfig() {

		// arrange

		var connection = mock(Connection.class);
		var config = mock(PostgresqlPgmqDestinationConfig.class);
		when(config.getQueue()).thenReturn("queue-${realmLowerCase}");
		when(config.isQueueTemplated()).thenReturn(true);
		when(config.getCommandTimeoutSeconds()).thenReturn(7);
		when(config.getConnectionMaterial()).thenReturn(MATERIAL);
		when(config.getCustomHeaders()).thenReturn(Map.of("x-source", "keycloak"));

		var destination = new PostgresqlPgmqDestination();
		destination.setConfig(config);

		// act

		try (var postgresqlUtils = mockStatic(PostgresqlUtils.class)) {
			postgresqlUtils.when(() -> PostgresqlUtils.connect(MATERIAL)).thenReturn(connection);
			destination.initialize();
		}

		// assert

		assertThat(destination.getConnection()).isSameAs(connection);
		assertThat(destination.getQueue()).isEqualTo("queue-${realmLowerCase}");
		assertThat(destination.isQueueTemplated()).isTrue();
		assertThat(destination.getCommandTimeoutSeconds()).isEqualTo(7);
		assertThat(destination.getCustomHeaders()).isEqualTo(Map.of("x-source", "keycloak"));
	}

	@Test
	public void shouldThrowWhenConfigNull() {

		// act

		var thrown = catchThrowable(() -> new PostgresqlPgmqDestination().doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("config is required");
	}
}
