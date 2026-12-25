package io.github.fortunen.kete.unittests.destinations.gcppubsubdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.google.api.services.pubsub.Pubsub;
import com.google.api.services.pubsub.model.PublishRequest;
import com.google.api.services.pubsub.model.PublishResponse;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.destinations.gcppubsub.GcpPubSubDestination;
import io.github.fortunen.kete.utils.ValidationUtils;

public class sendTests {

	private static GcpPubSubDestination destination;

	@BeforeAll
	static void setUp() {
		destination = new GcpPubSubDestination();
	}

	@AfterAll
	static void tearDown() {
		ValidationUtils.tryClose(destination, "destination");
	}

	@Test
	public void shouldPublishMessageToTopic() throws Exception {

		// arrange — mock the chained call: pubsub.projects().topics().publish(fullTopicName, publishRequest).execute()

		var publishResponse = new PublishResponse().setMessageIds(List.of("msg-1"));

		var publishCall = mock(Pubsub.Projects.Topics.Publish.class);
		when(publishCall.execute()).thenReturn(publishResponse);

		var topics = mock(Pubsub.Projects.Topics.class);
		when(topics.publish(any(String.class), any(PublishRequest.class))).thenReturn(publishCall);

		var projects = mock(Pubsub.Projects.class);
		when(projects.topics()).thenReturn(topics);

		var pubsub = mock(Pubsub.class);
		when(pubsub.projects()).thenReturn(projects);

		destination.setPubsub(pubsub);
		destination.setTopic("test-topic");
		destination.setTopicTemplated(false);
		destination.setPublishTopicPrefix("projects/my-project/topics/");
		destination.setHasOrderingKey(false);
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var topicCaptor = ArgumentCaptor.forClass(String.class);
		var requestCaptor = ArgumentCaptor.forClass(PublishRequest.class);
		verify(topics).publish(topicCaptor.capture(), requestCaptor.capture());
		assertThat(topicCaptor.getValue()).isEqualTo("projects/my-project/topics/test-topic");
		var pubsubMessage = requestCaptor.getValue().getMessages().get(0);
		assertThat(pubsubMessage.getAttributes()).containsEntry(Constants.MESSAGE_HEADER_EVENT_KIND, Constants.EVENT);
		assertThat(pubsubMessage.getAttributes()).containsEntry(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
		assertThat(pubsubMessage.getAttributes()).containsEntry(Constants.MESSAGE_HEADER_CONTENT_TYPE, "application/json");
	}

	@Test
	public void shouldRejectNullMessage() {

		// act

		var thrown = catchThrowable(() -> destination.doSend(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class);
	}

	private static Pubsub.Projects.Topics useTopics(GcpPubSubDestination destination, PublishResponse response) throws Exception {

		var pubsub = mock(Pubsub.class);
		var projects = mock(Pubsub.Projects.class);
		var topics = mock(Pubsub.Projects.Topics.class);
		var publishCall = mock(Pubsub.Projects.Topics.Publish.class);

		when(pubsub.projects()).thenReturn(projects);
		when(projects.topics()).thenReturn(topics);
		when(publishCall.execute()).thenReturn(response);
		when(topics.publish(any(String.class), any(PublishRequest.class))).thenReturn(publishCall);
		destination.setPubsub(pubsub);

		return topics;
	}

	@Test
	public void shouldPublishToTemplatedTopicWithTemplatedOrderingKey() throws Exception {

		// arrange

		var destination = new GcpPubSubDestination();
		var topics = useTopics(destination, new PublishResponse().setMessageIds(List.of("msg-1")));
		destination.setTopicTemplated(true);
		destination.setTopic("events-${realmLowerCase}");
		destination.setPublishTopicPrefix("projects/my-project/topics/");
		destination.setHasOrderingKey(true);
		destination.setOrderingKeyTemplated(true);
		destination.setOrderingKey("${realmLowerCase}-${eventTypeLowerCase}");
		destination.setCustomHeadersEntrySet(Set.of());

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("my-realm", "evt-002", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var captor = ArgumentCaptor.forClass(PublishRequest.class);
		verify(topics).publish(eq("projects/my-project/topics/events-my-realm"), captor.capture());
		var pubsubMessage = captor.getValue().getMessages().get(0);
		assertThat(pubsubMessage.decodeData()).isEqualTo(body);
		assertThat(pubsubMessage.getOrderingKey()).isEqualTo("my-realm-login");
	}

	@Test
	public void shouldThrowWhenNoMessageIdIsReturned() throws Exception {

		for (var response : List.of(new PublishResponse(), new PublishResponse().setMessageIds(List.of()))) {

			// arrange

			var destination = new GcpPubSubDestination();
			useTopics(destination, response);
			destination.setTopic("test-topic");
			destination.setPublishTopicPrefix("projects/my-project/topics/");
			destination.setCustomHeadersEntrySet(Set.of());

			var body = "test-body".getBytes(StandardCharsets.UTF_8);
			var message = new EventMessage("my-realm", "evt-003", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

			// act

			var thrown = catchThrowable(() -> destination.doSend(message));

			// assert

			assertThat(thrown).isInstanceOf(IOException.class).hasMessage("GCP Pub/Sub publish failed: no message IDs returned");
		}
	}

	@Test
	public void shouldAddCustomHeadersAsAttributes() throws Exception {

		// arrange

		var publishCall = mock(Pubsub.Projects.Topics.Publish.class);
		when(publishCall.execute()).thenReturn(new PublishResponse().setMessageIds(List.of("msg-1")));
		var topics = mock(Pubsub.Projects.Topics.class);
		when(topics.publish(any(String.class), any(PublishRequest.class))).thenReturn(publishCall);
		var projects = mock(Pubsub.Projects.class);
		when(projects.topics()).thenReturn(topics);
		var pubsub = mock(Pubsub.class);
		when(pubsub.projects()).thenReturn(projects);

		destination.setPubsub(pubsub);
		destination.setTopic("test-topic");
		destination.setTopicTemplated(false);
		destination.setPublishTopicPrefix("projects/my-project/topics/");
		destination.setHasOrderingKey(false);
		destination.setCustomHeadersEntrySet(Set.of(Map.entry("x-source", "keycloak")));

		var body = "test-body".getBytes(StandardCharsets.UTF_8);
		var message = new EventMessage("test-realm", "evt-001", body, "LOGIN", "application/json", null, Constants.EVENT, null, null);

		// act

		destination.doSend(message);

		// assert

		var request = ArgumentCaptor.forClass(PublishRequest.class);
		verify(topics).publish(any(String.class), request.capture());
		assertThat(request.getValue().getMessages().get(0).getAttributes())
			.containsEntry("x-source", "keycloak")
			.containsEntry(Constants.MESSAGE_HEADER_EVENT_TYPE, "LOGIN");
	}
}
