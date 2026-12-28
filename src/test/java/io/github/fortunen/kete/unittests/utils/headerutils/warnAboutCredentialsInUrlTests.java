package io.github.fortunen.kete.unittests.utils.headerutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

import io.github.fortunen.kete.utils.HeaderUtils;

public class warnAboutCredentialsInUrlTests {

	@Test
	public void shouldSayWhatToUseInsteadWithoutTheCredentials() {

		for (var url : new String[] { "https://alice:secret@api.example/events", "ws://alice@api.example", "http://:secret@api.example" }) {

			// arrange

			var log = mock(Logger.class);

			// act

			HeaderUtils.warnAboutCredentialsInUrl(URI.create(url), "the other setting", log);

			// assert

			verify(log).warn("The user name and password in 'url' are not sent. Use {}", "the other setting");
			verifyNoMoreInteractions(log);
		}
	}

	@Test
	public void shouldSayNothingAboutAUrlWithoutCredentials() {

		// arrange

		var log = mock(Logger.class);

		// act

		HeaderUtils.warnAboutCredentialsInUrl(URI.create("https://api.example/@events?user=alice:secret@home"), "the other setting", log);

		// assert

		verifyNoInteractions(log);
	}

	@Test
	public void shouldThrowWhenAnArgumentIsNull() {

		// act

		var withoutUrl = catchThrowable(() -> HeaderUtils.warnAboutCredentialsInUrl(null, "the other setting", mock(Logger.class)));
		var withoutLog = catchThrowable(() -> HeaderUtils.warnAboutCredentialsInUrl(URI.create("https://api.example"), "the other setting", null));

		// assert

		assertThat(withoutUrl).isInstanceOf(IllegalStateException.class).hasMessage("url is required");
		assertThat(withoutLog).isInstanceOf(IllegalStateException.class).hasMessage("log is required");
	}
}
