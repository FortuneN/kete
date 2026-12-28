package io.github.fortunen.kete.unittests.utils.pulsarutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.apache.pulsar.client.api.CompressionType;
import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.PulsarClientException;
import org.apache.pulsar.client.api.PulsarClientException.AuthorizationException;
import org.apache.pulsar.client.api.PulsarClientException.ProducerBusyException;
import org.apache.pulsar.client.api.PulsarClientException.ProducerFencedException;
import org.apache.pulsar.client.api.PulsarClientException.TopicDoesNotExistException;
import org.apache.pulsar.client.api.Schema;
import org.apache.pulsar.client.impl.ProducerBuilderImpl;
import org.apache.pulsar.client.impl.PulsarClientImpl;
import org.apache.pulsar.client.impl.conf.ProducerConfigurationData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.PulsarUtils;

@SuppressWarnings("unchecked")
public class createProducerTests {

	private static final String TOPIC = "persistent://public/default/events";
	private static final String UNIQUE_ENDING = "-[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}";

	private PulsarClientImpl client;
	private Producer<byte[]> producer;
	private Deque<PulsarClientException> refusals;
	private List<ProducerConfigurationData> requests;

	// the builder is the real one: only the connection to the broker behind it is replaced

	@BeforeEach
	void setUp() {
		refusals = new ArrayDeque<>();
		requests = new ArrayList<>();
		producer = mock(Producer.class);
		client = mock(PulsarClientImpl.class);
		when(client.newProducer()).thenAnswer(invocation -> new ProducerBuilderImpl<>(client, Schema.BYTES));
		when(client.applyNoMemoryLimitProducerDefaults(any())).thenAnswer(invocation -> invocation.getArgument(0));
		when(client.createProducerAsync(any(), any(), any())).thenAnswer(invocation -> {
			requests.add(invocation.getArgument(0, ProducerConfigurationData.class).clone());
			return refusals.isEmpty() ? CompletableFuture.completedFuture(producer) : CompletableFuture.failedFuture(refusals.remove());
		});
	}

	private ProducerConfigurationData createLibraryDefaults() throws PulsarClientException {

		client.newProducer().topic(TOPIC).create();

		return requests.removeLast();
	}

	private static PulsarUtils.ProducerSettings withName(String producerName) {
		return new PulsarUtils.ProducerSettings(producerName, CompressionType.LZ4, false, 1_000, TimeUnit.MILLISECONDS, null, true, 1_000, null);
	}

	@Test
	public void shouldKeepTheValuesOfTheLibraryForWhatIsNotConfigured() throws Exception {

		// arrange

		var expected = createLibraryDefaults();
		expected.setCompressionType(CompressionType.LZ4);
		expected.setBatchingEnabled(false);
		expected.setBatchingMaxPublishDelayMicros(1_000, TimeUnit.MILLISECONDS);
		expected.setBlockIfQueueFull(true);
		expected.setMaxPendingMessages(1_000);

		// act

		var result = PulsarUtils.createProducer(client, TOPIC, withName(null));

		// assert

		assertThat(result).isSameAs(producer);
		assertThat(requests).containsExactly(expected);
		assertThat(requests.getFirst().getProducerName()).isNull();
	}

	@Test
	public void shouldUseEverySettingThatIsConfigured() throws Exception {

		// arrange

		var settings = new PulsarUtils.ProducerSettings("keycloak é", CompressionType.ZSTD, true, 3, TimeUnit.SECONDS, 50, false, 7, 11);
		var expected = createLibraryDefaults();
		expected.setProducerName("keycloak é");
		expected.setCompressionType(CompressionType.ZSTD);
		expected.setBatchingEnabled(true);
		expected.setBatchingMaxPublishDelayMicros(3, TimeUnit.SECONDS);
		expected.setBatchingMaxMessages(50);
		expected.setBlockIfQueueFull(false);
		expected.setMaxPendingMessages(7);
		expected.setSendTimeoutMs(11, TimeUnit.SECONDS);

		// act

		var result = PulsarUtils.createProducer(client, TOPIC, settings);

		// assert

		assertThat(result).isSameAs(producer);
		assertThat(requests).containsExactly(expected);
	}

	// for Pulsar, 0 means that a send never times out

	@Test
	public void shouldTakeZeroAsASendTimeout() {

		// arrange

		var settings = new PulsarUtils.ProducerSettings(null, CompressionType.NONE, false, 1, TimeUnit.SECONDS, null, true, 1, 0);

		// act

		PulsarUtils.createProducer(client, TOPIC, settings);

		// assert

		assertThat(requests).extracting(ProducerConfigurationData::getSendTimeoutMs).containsExactly(0L);
	}

	@Test
	public void shouldAddAUniqueEndingWhenTheNameIsTaken() {

		// arrange

		refusals.add(new ProducerBusyException("Producer with name 'keycloak' is already connected to topic"));

		// act

		var result = PulsarUtils.createProducer(client, TOPIC, withName("keycloak"));

		// assert

		assertThat(result).isSameAs(producer);
		assertThat(requests).hasSize(2);
		assertThat(requests.get(0).getProducerName()).isEqualTo("keycloak");
		assertThat(requests.get(1).getProducerName()).matches("keycloak" + UNIQUE_ENDING);
		requests.get(1).setProducerName("keycloak");
		assertThat(requests.get(1)).isEqualTo(requests.get(0));
	}

	@Test
	public void shouldAddAnotherEndingForEveryProducer() {

		// act

		for (var i = 0; i < 2; i++) {
			refusals.add(new ProducerBusyException("taken"));
			PulsarUtils.createProducer(client, TOPIC, withName("keycloak"));
		}

		// assert

		assertThat(requests).extracting(ProducerConfigurationData::getProducerName).filteredOn(name -> !name.equals("keycloak")).hasSize(2).doesNotHaveDuplicates();
	}

	@Test
	public void shouldFailWhenTheNameWithTheEndingIsRefusedAsWell() {

		// arrange

		refusals.add(new ProducerBusyException("first"));
		refusals.add(new ProducerBusyException("second"));

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createProducer(client, TOPIC, withName("keycloak")));

		// assert

		assertThat(thrown).isInstanceOf(ProducerBusyException.class).hasMessageContaining("second");
		assertThat(requests).hasSize(2);
	}

	// another name does not help against any other reason

	@Test
	public void shouldNotTryAnotherNameForAnyOtherReason() {

		for (var refusal : List.of(new TopicDoesNotExistException("no topic"), new AuthorizationException("not allowed"), new ProducerFencedException("fenced"))) {

			// arrange

			requests.clear();
			refusals.add(refusal);

			// act

			var thrown = catchThrowable(() -> PulsarUtils.createProducer(client, TOPIC, withName("keycloak")));

			// assert

			assertThat(thrown).isExactlyInstanceOf(refusal.getClass()).hasMessageContaining(refusal.getMessage());
			assertThat(requests).extracting(ProducerConfigurationData::getProducerName).containsExactly("keycloak");
		}
	}

	@Test
	public void shouldNotInventANameWhenNoneIsConfigured() {

		// arrange

		refusals.add(new ProducerBusyException("busy"));

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createProducer(client, TOPIC, withName(null)));

		// assert

		assertThat(thrown).isInstanceOf(ProducerBusyException.class);
		assertThat(requests).extracting(ProducerConfigurationData::getProducerName).containsExactly((String) null);
	}

	@Test
	public void shouldThrowWhenTopicBlank() {

		for (var blank : new String[] { null, "", " " }) {

			// act

			var thrown = catchThrowable(() -> PulsarUtils.createProducer(client, blank, withName(null)));

			// assert

			assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("topicName");
			assertThat(requests).isEmpty();
		}
	}

	@Test
	public void shouldThrowWhenClientNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createProducer(null, TOPIC, withName(null)));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("client is required");
	}

	@Test
	public void shouldThrowWhenSettingsNull() {

		// act

		var thrown = catchThrowable(() -> PulsarUtils.createProducer(client, TOPIC, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("settings is required");
	}
}
