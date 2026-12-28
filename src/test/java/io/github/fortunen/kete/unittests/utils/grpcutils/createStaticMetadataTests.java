package io.github.fortunen.kete.unittests.utils.grpcutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.GrpcUtils;
import io.grpc.Metadata;

public class createStaticMetadataTests {

	private static Iterable<String> getValues(Metadata metadata, String name) {
		return metadata.getAll(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER));
	}

	@Test
	public void shouldContainTheCustomHeaders() {

		// act

		var metadata = GrpcUtils.createStaticMetadata(Set.of(Map.entry("X-Source", "keycloak \"25\"; a=b"), Map.entry("x-empty", ""), Map.entry("a_b.c-1", "2")));

		// assert

		assertThat(metadata.keys()).containsExactlyInAnyOrder("x-source", "x-empty", "a_b.c-1");
		assertThat(getValues(metadata, "x-source")).containsExactly("keycloak \"25\"; a=b");
		assertThat(getValues(metadata, "x-empty")).containsExactly("");
		assertThat(getValues(metadata, "a_b.c-1")).containsExactly("2");
	}

	@Test
	public void shouldKeepEveryValueOfAHeaderThatIsWrittenInTwoWays() {

		// arrange

		var customHeaders = new LinkedHashSet<>(List.of(Map.entry("X-Source", "1"), Map.entry("x-source", "2")));

		// act

		var metadata = GrpcUtils.createStaticMetadata(customHeaders);

		// assert

		assertThat(getValues(metadata, "x-source")).containsExactly("1", "2");
	}

	@Test
	public void shouldBeEmptyWithoutCustomHeaders() {

		// act

		var metadata = GrpcUtils.createStaticMetadata(Set.of());

		// assert

		assertThat(metadata.keys()).isEmpty();
	}

	@Test
	public void shouldNameTheHeaderThatGrpcDoesNotAllow() {

		for (var name : new String[] { "", "x source", "x-s\u00F6urce", "x-source-bin", "x-source:", "x\nsource" }) {

			// act

			var thrown = catchThrowable(() -> GrpcUtils.createStaticMetadata(Set.of(Map.entry(name, "secret"))));

			// assert

			assertThat(thrown).as(name).isInstanceOf(IllegalStateException.class).hasMessageStartingWith("the header '" + name + "' cannot be sent: ").hasMessageNotContaining("secret").hasCauseInstanceOf(IllegalArgumentException.class);
		}
	}

	@Test
	public void shouldThrowWhenCustomHeadersNull() {

		// act

		var thrown = catchThrowable(() -> GrpcUtils.createStaticMetadata(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("customHeaders is required");
	}
}
