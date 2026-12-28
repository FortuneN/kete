package io.github.fortunen.kete.unittests.utils.mqtt5utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.eclipse.paho.mqttv5.common.packet.UserProperty;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.testutils.HostileTextUtils;
import io.github.fortunen.kete.utils.Mqtt5Utils;

public class createStaticUserPropertiesTests {

	@Test
	public void shouldTakeOverEveryHeader() {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();
		customHeaders.put("X-Source", "keycloak");
		customHeaders.put("X-Environment", "production");

		// act

		var userProperties = Mqtt5Utils.createStaticUserProperties(customHeaders.entrySet());

		// assert

		assertThat(userProperties).containsExactly(new UserProperty("X-Source", "keycloak"), new UserProperty("X-Environment", "production"));
	}

	@Test
	public void shouldKeepNamesAndValuesUnchanged() {

		// arrange

		var customHeaders = new LinkedHashMap<String, String>();

		for (var text : HostileTextUtils.createTexts()) {
			customHeaders.put(text, text);
		}

		// act

		var userProperties = Mqtt5Utils.createStaticUserProperties(customHeaders.entrySet());

		// assert

		assertThat(userProperties).extracting(UserProperty::getKey).containsExactlyElementsOf(customHeaders.keySet());
		assertThat(userProperties).extracting(UserProperty::getValue).containsExactlyElementsOf(customHeaders.values());
	}

	@Test
	public void shouldReturnNoPropertiesWhenThereAreNoHeaders() {

		// act

		var userProperties = Mqtt5Utils.createStaticUserProperties(Set.of());

		// assert

		assertThat(userProperties).isEmpty();
	}

	@Test
	public void shouldNotFollowLaterChangesOfTheConfiguredHeaders() {

		// arrange

		var customHeaders = new LinkedHashMap<>(Map.of("X-Source", "keycloak"));
		var userProperties = Mqtt5Utils.createStaticUserProperties(customHeaders.entrySet());

		// act

		customHeaders.put("X-Source", "changed");
		customHeaders.put("X-Environment", "production");

		// assert

		assertThat(userProperties).containsExactly(new UserProperty("X-Source", "keycloak"));
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> Mqtt5Utils.createStaticUserProperties(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
