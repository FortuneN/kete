package io.github.fortunen.kete.unittests.utils.websocketutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.protocols.Protocol;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.WebSocketUtils;

public class createDraftTests {

	@Test
	public void shouldOfferEverySubprotocolInTheGivenOrder() {

		// act

		var draft = WebSocketUtils.createDraft("kete.v2,kete.v1");

		// assert

		assertThat(draft.getKnownProtocols()).containsExactly(new Protocol("kete.v2"), new Protocol("kete.v1"));
	}

	@Test
	public void shouldLeaveOutSpacesAndEmptyEntries() {

		// act

		var draft = WebSocketUtils.createDraft(" kete.v2 ,, \t, kete.v1,");

		// assert

		assertThat(draft.getKnownProtocols()).containsExactly(new Protocol("kete.v2"), new Protocol("kete.v1"));
	}

	@Test
	public void shouldOtherwiseBehaveLikeTheDraftOfTheLibrary() {

		// arrange

		var libraryDraft = new Draft_6455();

		// act

		var draft = WebSocketUtils.createDraft("kete.v1");

		// assert

		assertThat(draft.getMaxFrameSize()).isEqualTo(libraryDraft.getMaxFrameSize());
		assertThat(draft.getKnownExtensions()).hasSameSizeAs(libraryDraft.getKnownExtensions());
		assertThat(draft.getKnownExtensions().get(0)).hasSameClassAs(libraryDraft.getKnownExtensions().get(0));
	}

	@Test
	public void shouldCreateNoDraftWithoutSubprotocol() {

		for (var subprotocols : new String[] { null, "", " \t", ",", " , ,\t" }) {

			// act

			var draft = WebSocketUtils.createDraft(subprotocols);

			// assert

			assertThat(draft).isNull();
		}
	}
}
