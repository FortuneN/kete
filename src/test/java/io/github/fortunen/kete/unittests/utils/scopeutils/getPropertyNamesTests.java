package io.github.fortunen.kete.unittests.utils.scopeutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.keycloak.Config.Scope;

import io.github.fortunen.kete.utils.ScopeUtils;

class getPropertyNamesTests {

	private static final String KEYCLOAK = "org.keycloak.quarkus.runtime.configuration.Configuration";
	private static final String MICROPROFILE = "org.eclipse.microprofile.config.ConfigProvider";

	public static class KeycloakConfiguration {

		public static Iterable<String> getPropertyNames() {
			return List.of("kc.spi-events-listener--kete--from-keycloak", "kc.spi-events-listener--email--enabled", "kc.db");
		}
	}

	public static class BrokenKeycloakConfiguration {

		public static Iterable<String> getPropertyNames() {
			throw new IllegalStateException("not ready");
		}
	}

	public static class MicroProfileConfig {

		public Iterable<String> getPropertyNames() {
			return List.of("kc.spi-events-listener--kete--from-microprofile", "quarkus.http.port");
		}
	}

	public static class MicroProfileConfigProvider {

		public static MicroProfileConfig getConfig() {
			return new MicroProfileConfig();
		}
	}

	private static ClassLoader classLoaderWith(Map<String, Class<?>> classes) {

		return new ClassLoader(null) {

			@Override
			public Class<?> loadClass(String name) throws ClassNotFoundException {

				if (!classes.containsKey(name)) {
					throw new ClassNotFoundException(name);
				}

				return classes.get(name);
			}
		};
	}

	private static Scope scopeWithoutPropertyNames() {

		var scope = mock(Scope.class);
		when(scope.getPropertyNames()).thenThrow(new NoSuchMethodError());

		return scope;
	}

	@Test
	void shouldThrowWhenScopeIsNull() {

		// arrange

		var classLoader = classLoaderWith(Map.of());

		// act & assert

		assertThatThrownBy(() -> ScopeUtils.getPropertyNames(null, classLoader))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("scope is required");
	}

	@Test
	void shouldThrowWhenClassLoaderIsNull() {

		// arrange

		var scope = mock(Scope.class);

		// act & assert

		assertThatThrownBy(() -> ScopeUtils.getPropertyNames(scope, null))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("classLoader is required");
	}

	@Test
	void shouldUseScopeFirst() {

		// arrange

		var scope = mock(Scope.class);
		when(scope.getPropertyNames()).thenReturn(Set.of("from-scope"));

		var classLoader = classLoaderWith(Map.of(KEYCLOAK, KeycloakConfiguration.class, MICROPROFILE, MicroProfileConfigProvider.class));

		// act

		var result = ScopeUtils.getPropertyNames(scope, classLoader);

		// assert

		assertThat(result).containsExactly("from-scope");
	}

	@Test
	void shouldAcceptEmptyAnswerFromScope() {

		// arrange

		var scope = mock(Scope.class);
		when(scope.getPropertyNames()).thenReturn(Set.of());

		var classLoader = classLoaderWith(Map.of(KEYCLOAK, KeycloakConfiguration.class, MICROPROFILE, MicroProfileConfigProvider.class));

		// act

		var result = ScopeUtils.getPropertyNames(scope, classLoader);

		// assert

		assertThat(result).isEmpty();
	}

	@Test
	void shouldUseKeycloakConfigurationWhenScopeDoesNotListNames() {

		// arrange

		var scope = scopeWithoutPropertyNames();
		var classLoader = classLoaderWith(Map.of(KEYCLOAK, KeycloakConfiguration.class, MICROPROFILE, MicroProfileConfigProvider.class));

		// act

		var result = ScopeUtils.getPropertyNames(scope, classLoader);

		// assert

		assertThat(result).containsExactly("kc.spi-events-listener--kete--from-keycloak");
	}

	@Test
	void shouldUseMicroProfileWhenKeycloakConfigurationIsMissing() {

		// arrange

		var scope = scopeWithoutPropertyNames();
		var classLoader = classLoaderWith(Map.of(MICROPROFILE, MicroProfileConfigProvider.class));

		// act

		var result = ScopeUtils.getPropertyNames(scope, classLoader);

		// assert

		assertThat(result).containsExactly("kc.spi-events-listener--kete--from-microprofile");
	}

	@Test
	void shouldUseMicroProfileWhenKeycloakConfigurationFails() {

		// arrange

		var scope = scopeWithoutPropertyNames();
		var classLoader = classLoaderWith(Map.of(KEYCLOAK, BrokenKeycloakConfiguration.class, MICROPROFILE, MicroProfileConfigProvider.class));

		// act

		var result = ScopeUtils.getPropertyNames(scope, classLoader);

		// assert

		assertThat(result).containsExactly("kc.spi-events-listener--kete--from-microprofile");
	}

	@Test
	void shouldReturnEmptyWhenNoSourceListsNames() {

		// arrange

		var scope = scopeWithoutPropertyNames();
		var classLoader = classLoaderWith(Map.of());

		// act

		var result = ScopeUtils.getPropertyNames(scope, classLoader);

		// assert

		assertThat(result).isEmpty();
	}
}
