package io.github.fortunen.kete.unittests.utils.templateutils;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.TemplateUtils;
import org.junit.jupiter.api.Test;

class clearCacheTests {

	@Test
	void shouldForgetEarlierResults() {

		// arrange

		var message = new EventMessage("master", "event-1", new byte[0], "LOGIN", "application/json", "", Constants.EVENT, "", Constants.SUCCESS);
		var first = TemplateUtils.substitute("events-${eventTypeLowerCase}", message);
		var cached = TemplateUtils.substitute("events-${eventTypeLowerCase}", message);

		// act

		TemplateUtils.clearCache();

		// assert

		var afterClearing = TemplateUtils.substitute("events-${eventTypeLowerCase}", message);
		assertThat(cached).isSameAs(first);
		assertThat(afterClearing).isEqualTo("events-login").isNotSameAs(first);
	}
}
