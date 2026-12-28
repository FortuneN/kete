package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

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

		var metadata = GrpcUtils.createMetadata(createMessage("application/json"), new Metadata());

		// assert

		assertThat(metadata.keys()).containsExactlyInAnyOrder("eventkind", "eventtype", "contenttype");
		assertThat(getValues(metadata, "eventkind")).containsExactly("ADMIN_EVENT");
		assertThat(getValues(metadata, "eventtype")).containsExactly("USER_CREATE");
		assertThat(getValues(metadata, "contenttype")).containsExactly("application/json");
	}

	@Test
	public void shouldAddTheCustomHeaders() {

		// arrange

		var staticMetadata = GrpcUtils.createStaticMetadata(Set.of(Map.entry("X-Source", "keycloak \"25\"; a=b"), Map.entry("x-empty", "")));

		// act

		var metadata = GrpcUtils.createMetadata(createMessage("application/json"), staticMetadata);

		// assert

		assertThat(metadata.keys()).containsExactlyInAnyOrder("x-source", "x-empty", "eventkind", "eventtype", "contenttype");
		assertThat(getValues(metadata, "x-source")).containsExactly("keycloak \"25\"; a=b");
		assertThat(getValues(metadata, "x-empty")).containsExactly("");
	}

	// all events of a destination share the custom headers

	@Test
	public void shouldNotChangeTheStaticMetadata() {

		// arrange

		var staticMetadata = GrpcUtils.createStaticMetadata(Set.of(Map.entry("x-source", "keycloak")));

		// act

		GrpcUtils.createMetadata(createMessage("application/json"), staticMetadata);

		var metadata = GrpcUtils.createMetadata(createMessage("text/csv"), staticMetadata);

		// assert

		assertThat(staticMetadata.keys()).containsExactly("x-source");
		assertThat(getValues(metadata, "x-source")).containsExactly("keycloak");
		assertThat(getValues(metadata, "contenttype")).containsExactly("text/csv");
	}

	@Test
	public void shouldThrowWhenMessageNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMetadata(null, new Metadata()));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("message is required");
	}

	@Test
	public void shouldThrowWhenStaticMetadataNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMetadata(createMessage("application/json"), null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("staticMetadata is required");
	}

	@Test
	public void shouldThrowWhenTheEventHasNoContentType() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createMetadata(createMessage(null), new Metadata()));

		// assert

		assertThat(thrown).isInstanceOf(NullPointerException.class);
	}
}
