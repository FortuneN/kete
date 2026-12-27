package io.github.fortunen.kete.unittests.destinations.sqlserverservicebrokerdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestination;
import io.github.fortunen.kete.destinations.sqlserverservicebroker.SqlserverServiceBrokerDestinationConfig;
import io.github.fortunen.kete.utils.SqlserverUtils;

public class initializeTests {

	private static final SqlserverUtils.ConnectionMaterial MATERIAL = new SqlserverUtils.ConnectionMaterial(new Properties(), null, false);

	@Test
	public void shouldConnectWithTheSettingsOfTheConfig() {

		// arrange

		var connection = new SqlserverUtils.OpenConnection(mock(Connection.class), null);
		var config = mock(SqlserverServiceBrokerDestinationConfig.class);
		when(config.getContract()).thenReturn("my-contract");
		when(config.getFromService()).thenReturn("keycloak");
		when(config.isToServiceTemplated()).thenReturn(true);
		when(config.isMessageTypeTemplated()).thenReturn(true);
		when(config.getMessageType()).thenReturn("${kindLowerCase}");
		when(config.getToService()).thenReturn("events-${realmLowerCase}");
		when(config.getCommandTimeoutSeconds()).thenReturn(7);
		when(config.getConnectionMaterial()).thenReturn(MATERIAL);

		var destination = new SqlserverServiceBrokerDestination();
		destination.setConfig(config);

		// act

		try (var sqlserverUtils = mockStatic(SqlserverUtils.class)) {
			sqlserverUtils.when(() -> SqlserverUtils.connect(MATERIAL)).thenReturn(connection);
			destination.initialize();
		}

		// assert

		assertThat(destination.getConnection()).isSameAs(connection);
		assertThat(destination.getContract()).isEqualTo("my-contract");
		assertThat(destination.getFromService()).isEqualTo("keycloak");
		assertThat(destination.getToService()).isEqualTo("events-${realmLowerCase}");
		assertThat(destination.isToServiceTemplated()).isTrue();
		assertThat(destination.getMessageType()).isEqualTo("${kindLowerCase}");
		assertThat(destination.isMessageTypeTemplated()).isTrue();
		assertThat(destination.getCommandTimeoutSeconds()).isEqualTo(7);
	}

	@Test
	public void shouldThrowWhenConfigNull() {

		// act

		var thrown = catchThrowable(() -> new SqlserverServiceBrokerDestination().doInitialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("config is required");
	}
}
