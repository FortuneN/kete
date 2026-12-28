package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.errors.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.KafkaUtils;

@SuppressWarnings("unchecked")
public class sendTests {

	private KafkaProducer<String, byte[]> producer;
	private CompletableFuture<RecordMetadata> acknowledgement;
	private ProducerRecord<String, byte[]> producerRecord;

	@BeforeEach
	void setUp() {
		producer = mock(KafkaProducer.class);
		acknowledgement = new CompletableFuture<>();
		producerRecord = new ProducerRecord<>("events", new byte[0]);
		when(producer.send(producerRecord)).thenReturn(acknowledgement);
	}

	@Test
	public void shouldReturnOnlyAfterTheBrokerAcknowledgedTheRecord() throws Exception {

		// arrange

		var failure = new AtomicReference<Throwable>();
		var sender = Thread.ofPlatform().daemon().start(() -> failure.set(catchThrowable(() -> KafkaUtils.send(producer, producerRecord))));

		// act

		await().atMost(Duration.ofSeconds(5)).until(() -> sender.getState() == Thread.State.WAITING || !sender.isAlive());
		var returnedBefore = !sender.isAlive();
		acknowledgement.complete(null);
		sender.join(5_000);

		// assert

		assertThat(returnedBefore).isFalse();
		assertThat(sender.isAlive()).isFalse();
		assertThat(failure.get()).isNull();
		verify(producer).send(producerRecord);
	}

	@Test
	public void shouldFailWhenTheBrokerDoesNotAcknowledgeTheRecord() {

		// arrange

		var failure = new TimeoutException("Expiring 1 record(s) for events-0");
		acknowledgement.completeExceptionally(failure);

		// act

		var thrown = catchThrowable(() -> KafkaUtils.send(producer, producerRecord));

		// assert

		assertThat(thrown).isInstanceOf(ExecutionException.class);
		assertThat(thrown.getCause()).isSameAs(failure);
	}

	@Test
	public void shouldPassOnWhyTheProducerRefusesTheRecord() {

		// arrange

		var failure = new SerializationException("Can't convert value");
		when(producer.send(producerRecord)).thenThrow(failure);

		// act

		var thrown = catchThrowable(() -> KafkaUtils.send(producer, producerRecord));

		// assert

		assertThat(thrown).isSameAs(failure);
	}

	@Test
	public void shouldThrowWhenProducerNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.send(null, producerRecord));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("producer is required");
	}
}
