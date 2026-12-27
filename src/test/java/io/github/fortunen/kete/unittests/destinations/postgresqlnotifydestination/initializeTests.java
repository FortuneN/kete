package io.github.fortunen.kete.unittests.destinations.postgresqlnotifydestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestination;
import io.github.fortunen.kete.destinations.postgresqlnotify.PostgresqlNotifyDestinationConfig;
import io.github.fortunen.kete.utils.PostgresqlUtils;

public class initializeTests {

	private static final PostgresqlUtils.ConnectionMaterial MATERIAL = new PostgresqlUtils.ConnectionMaterial("jdbc:postgresql://localhost:5432/events", new Properties(), null);

	@Test
	public void shouldConnectWithTheSettingsOfTheConfig() {

		// arrange

		var connection = mock(Connection.class);
		var config = mock(PostgresqlNotifyDestinationConfig.class);
		when(config.getChannel()).thenReturn("channel-${realmLowerCase}");
		when(config.isChannelTemplated()).thenReturn(true);
		when(config.getCommandTimeoutSeconds()).thenReturn(7);
		when(config.getConnectionMaterial()).thenReturn(MATERIAL);

		var destination = new PostgresqlNotifyDestination();
		destination.setConfig(config);

		// act

		try (var postgresqlUtils = mockStatic(PostgresqlUtils.class)) {
			postgresqlUtils.when(() -> PostgresqlUtils.connect(MATERIAL)).thenReturn(connection);
			destination.initialize();
		}

		// assert

		assertThat(destination.getConnection()).isSameAs(connection);
		assertThat(destination.getChannel()).isEqualTo("channel-${realmLowerCase}");
		assertThat(destination.isChannelTemplated()).isTrue();
		assertThat(destination.getCommandTimeoutSeconds()).isEqualTo(7);
	}

	@Test
	public void shouldThrowWhenConfigNull() {

		// act

		var thrown = catchThrowable(() -> new PostgresqlNotifyDestination().doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("config is required");
	}
}
