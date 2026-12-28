package io.github.fortunen.kete.unittests.utils.awsutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.AwsUtils;

public class createAttributesTests {

	private static final Function<String, String> CREATE_ATTRIBUTE = value -> "<" + value + ">";

	private EventMessage createMessage(String kind, String eventType, String contentType) {
		return new EventMessage("master", "event-1", new byte[0], eventType, contentType, "USER", kind, "CREATE", Constants.SUCCESS);
	}

	@Test
	public void shouldAddTheAttributesOfTheEvent() {

		// arrange

		var message = createMessage(Constants.EVENT, "LOGIN", "application/json");

		// act

		var result = AwsUtils.createAttributes(message, Map.of("environment", "production"), CREATE_ATTRIBUTE);

		// assert

		assertThat(result).isEqualTo(Map.of("environment", "production", "eventkind", "<EVENT>", "eventtype", "<LOGIN>", "contenttype", "<application/json>"));
	}

	@Test
	public void shouldPreferTheAttributesOfTheEventToStaticOnes() {

		// arrange

		var message = createMessage(Constants.ADMIN_EVENT, "USER_CREATE", "application/xml");
		var staticAttributes = Map.of("eventkind", "forged", "eventtype", "forged", "contenttype", "forged");

		// act

		var result = AwsUtils.createAttributes(message, staticAttributes, CREATE_ATTRIBUTE);

		// assert

		assertThat(result).isEqualTo(Map.of("eventkind", "<ADMIN_EVENT>", "eventtype", "<USER_CREATE>", "contenttype", "<application/xml>"));
	}

	@Test
	public void shouldNotCarryAttributesOfOneEventOverToTheNext() {

		// arrange

		var staticAttributes = new HashMap<>(Map.of("environment", "production"));

		// act

		var first = AwsUtils.createAttributes(createMessage(Constants.EVENT, "LOGIN", "application/json"), staticAttributes, CREATE_ATTRIBUTE);
		var second = AwsUtils.createAttributes(createMessage(Constants.EVENT, "LOGOUT", "application/json"), staticAttributes, CREATE_ATTRIBUTE);

		// assert

		assertThat(staticAttributes).isEqualTo(Map.of("environment", "production"));
		assertThat(first).containsEntry("eventtype", "<LOGIN>");
		assertThat(second).containsEntry("eventtype", "<LOGOUT>");
	}

	@Test
	public void shouldThrowWhenTheMessageIsNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.createAttributes(null, Map.of(), CREATE_ATTRIBUTE));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenTheStaticAttributesAreNull() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.createAttributes(createMessage(Constants.EVENT, "LOGIN", "application/json"), null, CREATE_ATTRIBUTE));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("staticAttributes is required");
	}

	@Test
	public void shouldThrowWhenThereIsNoFactory() {

		// act

		var thrown = catchThrowable(() -> AwsUtils.createAttributes(createMessage(Constants.EVENT, "LOGIN", "application/json"), Map.of(), null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(NullPointerException.class);
	}
}
