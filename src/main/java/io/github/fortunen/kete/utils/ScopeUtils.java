package io.github.fortunen.kete.utils;

import java.util.LinkedHashMap;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.apache.commons.lang3.reflect.MethodUtils;
import org.keycloak.Config.Scope;

import io.github.fortunen.kete.Constants;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class ScopeUtils {

	private ScopeUtils() {}

	private static final String GET_CONFIG = "getConfig";
	private static final String GET_PROPERTY_NAMES = "getPropertyNames";
	private static final String KEYCLOAK_CONFIGURATION = "org.keycloak.quarkus.runtime.configuration.Configuration";
	private static final String MICROPROFILE_CONFIG_PROVIDER = "org.eclipse.microprofile.config.ConfigProvider";
	private static final String PROPERTY_NAME_PREFIX = "kc.spi-events-listener--" + Constants.ID + "--";

	// keycloak deprecated Scope.getPropertyNames in 26.3 and will remove it, so the places that list the same names are tried in turn
	// a source is skipped only when it is missing or fails: an empty answer is an answer

	public static Set<String> getPropertyNames(Scope scope, ClassLoader classLoader) {

		ValidationUtils.requireNonNull(scope, "scope is required");
		ValidationUtils.requireNonNull(classLoader, "classLoader is required");

		var sources = new LinkedHashMap<String, Callable<Set<String>>>();

		sources.put("keycloak scope", () -> getPropertyNamesFromScope(scope));
		sources.put("keycloak configuration", () -> getPropertyNamesFromKeycloak(classLoader));
		sources.put("microprofile configuration", () -> getPropertyNamesFromMicroProfile(classLoader));

		for (var source : sources.entrySet()) {
			try {

				var propertyNames = source.getValue().call();
				log.debug("{} property names listed by the {}", propertyNames.size(), source.getKey());
				return propertyNames;

			} catch (Exception | LinkageError error) {
				log.debug("Property names not listed by the " + source.getKey(), error);
			}
		}

		return Set.of();
	}

	private static Set<String> getPropertyNamesFromScope(Scope scope) throws ReflectiveOperationException {

		return toSet(MethodUtils.invokeMethod(scope, true, GET_PROPERTY_NAMES), "");
	}

	private static Set<String> getPropertyNamesFromKeycloak(ClassLoader classLoader) throws ReflectiveOperationException {

		return toSet(MethodUtils.invokeStaticMethod(classLoader.loadClass(KEYCLOAK_CONFIGURATION), GET_PROPERTY_NAMES), PROPERTY_NAME_PREFIX);
	}

	private static Set<String> getPropertyNamesFromMicroProfile(ClassLoader classLoader) throws ReflectiveOperationException {

		var config = MethodUtils.invokeStaticMethod(classLoader.loadClass(MICROPROFILE_CONFIG_PROVIDER), GET_CONFIG);

		return toSet(MethodUtils.invokeMethod(config, true, GET_PROPERTY_NAMES), PROPERTY_NAME_PREFIX);
	}

	private static Set<String> toSet(Object propertyNames, String prefix) {

		var iterable = (Iterable<?>) ValidationUtils.requireNonNull(propertyNames, "propertyNames are required");

		return StreamSupport.stream(iterable.spliterator(), false)
			.map(Object::toString)
			.filter(propertyName -> propertyName.startsWith(prefix))
			.collect(Collectors.toSet());
	}
}
