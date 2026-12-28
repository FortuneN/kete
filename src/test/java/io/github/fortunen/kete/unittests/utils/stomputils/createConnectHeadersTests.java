package io.github.fortunen.kete.unittests.utils.stomputils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.StompUtils;

public class createConnectHeadersTests {

	@Test
	public void shouldUseEverySetting() {

		// act

		var headers = StompUtils.createConnectHeaders("alice", "secret", "events", 10, 20);

		// assert

		assertThat(headers).isEqualTo(Map.of("login", "alice", "passcode", "secret", "accept-version", "1.1,1.2", "host", "events", "heart-beat", "10000,20000"));
	}

	@Test
	public void shouldLeaveOutWhatIsNotConfigured() {

		for (var blank : new String[] { null, "", " \t" }) {

			// act

			var headers = StompUtils.createConnectHeaders(blank, blank, blank, 0, 0);

			// assert - zero says that no heart-beats are sent and none are wanted

			assertThat(headers).isEqualTo(Map.of("accept-version", "1.1,1.2", "heart-beat", "0,0"));
		}
	}

	@Test
	public void shouldSendEachCredentialWithoutTheOther() {

		// act

		var withLogin = StompUtils.createConnectHeaders("alice", "", "", 0, 30);
		var withPasscode = StompUtils.createConnectHeaders("", "secret", "", 30, 0);

		// assert

		assertThat(withLogin).isEqualTo(Map.of("login", "alice", "accept-version", "1.1,1.2", "heart-beat", "0,30000"));
		assertThat(withPasscode).isEqualTo(Map.of("passcode", "secret", "accept-version", "1.1,1.2", "heart-beat", "30000,0"));
	}

	// STOMP does not escape the headers of this one frame, for brokers that only know version 1.0

	@Test
	public void shouldPassOnCredentialsUnchanged() {

		// arrange

		var hostile = " \u00DF\u0130\uD83D\uDE00\"'\\%2F:@/${realm}";

		// act

		var headers = StompUtils.createConnectHeaders("u" + hostile, "p" + hostile, "v" + hostile, 0, 0);

		// assert

		assertThat(headers).containsEntry("login", "u" + hostile).containsEntry("passcode", "p" + hostile).containsEntry("host", "v" + hostile);
	}

	@Test
	public void shouldNotOverflowWithTheLongestHeartBeats() {

		// act

		var headers = StompUtils.createConnectHeaders("", "", "", 2_147_484, Integer.MAX_VALUE);

		// assert

		assertThat(headers).containsEntry("heart-beat", "2147483647,2147483647");
	}
}
