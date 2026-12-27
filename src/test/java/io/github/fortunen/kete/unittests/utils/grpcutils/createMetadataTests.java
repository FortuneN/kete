package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.Metadata;

public class createMetadataTests {

	private static EventMessage createMessage(String contentType) {
		return new EventMessage("my-realm", "evt-001", new byte[0], "USER_CREATE", contentType, "USER", "ADMIN_EVENT", "CREATE", Constants.SUCCESS);
	}

	private static Iterable<String> getValues(Metadata metadata, String name) {
		return metadata.getAll(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER));
	}

	@Test
	public void shouldDescribeTheEvent() {

		// act

		var metadata = GrpcUtils.createMetadata(createMessage("application/json"), Set.of());

		// assert

		assertThat(metadata.keys()).containsExactlyInAnyOrder("eventkind", "eventtype", "contenttype");
		assertThat(getValues(metadata, "eventkind")).containsExactly("ADMIN_EVENT");
		assertThat(getValues(metadata, "eventtype")).containsExactly("USER_CREATE");
		assertThat(getValues(metadata, "contenttype")).containsExactly("application/json");
	}

	@Test
	public void shouldAddTheCustomHeaders() {

		// arrange

		var customHeaders = Set.of(Map.entry("X-Source", "keycloak \"25\"; a=b"), Map.entry("x-empty", ""));

		// act

		var metadata = GrpcUtils.createMetadata(createMessage("application/json"), customHeaders);

		// assert

		assertThat(metadata.keys()).containsExactlyInAnyOrder("x-source", "x-empty", "eventkind", "eventtype", "contenttype");
		assertThat(getValues(metadata, "x-source")).containsExactly("keycloak \"25\"; a=b");
		assertThat(getValues(metadata, "x-empty")).containsExactly("");
	}

	@Test
	public void shouldSendEveryValueOfAHeaderThatIsWrittenInTwoWays() {

		// arrange

		var customHeaders = new LinkedHashSet<>(List.of(Map.entry("X-Source", "1"), Map.entry("x-source", "2")));

		// act

		var metadata = GrpcUtils.createMetadata(createMessage("application/json"), customHeaders);

		// assert

		assertThat(getValues(metadata, "x-source")).containsExactly("1", "2");
	}

	@Test
	public void shouldRejectANameThatGrpcDoesNotAllow() {

		for (var name : new String[] { "", "x source", "x-s\u00F6urce", "x-source-bin" }) {

			// act

			var thrown = catchThrowable(() -> GrpcUtils.createMetadata(createMessage("application/json"), Set.of(Map.entry(name, "1"))));

			// assert

			assertThat(thrown).as(name).isInstanceOf(IllegalArgumentException.class);
		}
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMetadata(null, Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMetadata(createMessage("application/json"), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}

	@Test
	public void shouldThrowWhenTheEventHasNoContentType() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMetadata(createMessage(null), Set.of()));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
