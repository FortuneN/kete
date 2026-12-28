package io.github.fortunen.kete.unittests.utils.pulsarutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.pulsar.client.api.PulsarClient;
import org.apache.pulsar.client.api.PulsarClientException;
import org.apache.pulsar.client.api.PulsarClientException.AuthenticationException;
import org.apache.pulsar.client.api.PulsarClientException.AuthorizationException;
import org.apache.pulsar.client.api.PulsarClientException.ConnectException;
import org.apache.pulsar.client.api.PulsarClientException.LookupException;
import org.apache.pulsar.client.api.PulsarClientException.NotFoundException;
import org.apache.pulsar.client.api.PulsarClientException.TopicDoesNotExistException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.PulsarUtils;

@SuppressWarnings("unchecked")
public class verifyConnectionTests {

	private static final String TEMPLATED_TOPIC = "persistent://${realmLowerCase}/ns-${kindLowerCase}/${eventTypeLowerCase}-events";

	private PulsarClient client;

	@BeforeEach
	void setUp() {
		client = mock(PulsarClient.class);
	}

	private void answerWith(CompletableFuture<List<String>> answer) {
		when(client.getPartitionsForTopic(anyString(), anyBoolean())).thenReturn(answer);
	}

	@Test
	public void shouldAskForTheTopicAndWaitAsLongAsAsked() throws Exception {

		// arrange

		var answer = mock(CompletableFuture.class);
		answerWith(answer);

		// act

		PulsarUtils.verifyConnection(client, "persistent://public/default/events", false, 7);

		// assert

		verify(client).getPartitionsForTopic("persistent://public/default/events", true);
		verify(answer).get(7, TimeUnit.SECONDS);
	}

	@Test
	public void shouldNotTouchTheNameOfATopicThatIsNotTemplated() {

		// arrange

		answerWith(CompletableFuture.completedFuture(List.of()));

		// act

		PulsarUtils.verifyConnection(client, TEMPLATED_TOPIC, false, 7);

		// assert

		verify(client).getPartitionsForTopic(TEMPLATED_TOPIC, true);
	}

	// the broker would refuse the name with the placeholders in it

	@Test
	public void shouldAskForAStandInNameWhenTheTopicIsTemplated() throws Exception {

		// arrange

		var answer = mock(CompletableFuture.class);
		answerWith(answer);

		// act

		PulsarUtils.verifyConnection(client, TEMPLATED_TOPIC, true, 7);

		// assert

		verify(client).getPartitionsForTopic("persistent://kete/ns-kete/kete-events", true);
		verify(answer).get(7, TimeUnit.SECONDS);
	}

	@Test
	public void shouldAcceptThatTheStandInTopicCannotBeUsed() {

		for (var refusal : List.of(new TopicDoesNotExistException("no topic"), new NotFoundException("no namespace"), new AuthorizationException("not allowed"))) {

			// arrange

			answerWith(CompletableFuture.failedFuture(refusal));

			// act

			var thrown = catchThrowable(() -> PulsarUtils.verifyConnection(client, TEMPLATED_TOPIC, true, 7));

			// assert

			assertThat(thrown).as(refusal.getMessage()).isNull();
		}
	}

	@Test
	public void shouldFailWhenTheRealTopicCannotBeUsed() {

		for (var refusal : List.of(new TopicDoesNotExistException("no topic"), new NotFoundException("no namespace"), new AuthorizationException("not allowed"))) {

			// arrange

			answerWith(CompletableFuture.failedFuture(refusal));

			// act

			var thrown = catchThrowable(() -> PulsarUtils.verifyConnection(client, "events", false, 7));

			// assert

			assertThat(thrown).isInstanceOf(ExecutionException.class);
			assertThat(thrown.getCause()).isSameAs(refusal);
		}
	}

	@Test
	public void shouldFailForEveryTopicWhenTheAnswerSaysNothingAboutIt() {

		for (var failure : List.of(new AuthenticationException("bad token"), new ConnectException("refused"), new LookupException("lookup failed"), new PulsarClientException("other"), new IllegalStateException("closed"))) {
			for (var isTopicTemplated : new boolean[] { true, false }) {

				// arrange

				answerWith(CompletableFuture.failedFuture(failure));

				// act

				var thrown = catchThrowable(() -> PulsarUtils.verifyConnection(client, TEMPLATED_TOPIC, isTopicTemplated, 7));

				// assert

				assertThat(thrown).isInstanceOf(ExecutionException.class);
				assertThat(thrown.getCause()).isSameAs(failure);
			}
		}
	}

	@Test
	public void shouldGiveUpWhenThereIsNoAnswerInTime() {

		for (var isTopicTemplated : new boolean[] { true, false }) {

			// arrange

			answerWith(new CompletableFuture<>());

			// act

			var thrown = catchThrowable(() -> PulsarUtils.verifyConnection(client, TEMPLATED_TOPIC, isTopicTemplated, 0));

			// assert

			assertThat(thrown).isInstanceOf(TimeoutException.class);
		}
	}

	@Test
	public void shouldThrowWhenClientNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.verifyConnection(null, "events", false, 7));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("client is required");
	}
}
