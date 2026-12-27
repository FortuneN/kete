package io.github.fortunen.kete.destinations.natsjetstream;

import java.util.Map;
import java.util.Set;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.NatsUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.nats.client.Connection;
import io.nats.client.JetStream;
import io.nats.client.Nats;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@Component(name = "nats-jetstream")
@EqualsAndHashCode(callSuper = true)
public class NatsJetStreamDestination extends Destination<NatsJetStreamDestinationConfig> {

	private String subject;
	private JetStream jetStream;
	private Connection connection;
	private boolean isSubjectTemplated;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		subject = config.getSubject();
		isSubjectTemplated = config.isSubjectTemplated();
		customHeadersEntrySet = config.getCustomHeadersEntrySet();

		// verify connection and stream

		connection = Nats.connect(config.getNatsOptions());
		ValidationUtils.requireTrue(NatsUtils.isConnected(connection), "failed to connect to NATS server");
		NatsUtils.requireStream(connection, config.getStream());
		jetStream = NatsUtils.createJetStream(connection, config.getPublishTimeout());
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(connection) && ValidationUtils.isNotNull(jetStream) && NatsUtils.isConnected(connection);
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualSubject = isSubjectTemplated ? TemplateUtils.substitute(subject, message) : subject;

		NatsUtils.publish(jetStream, actualSubject, NatsUtils.createHeaders(message, customHeadersEntrySet), message.eventBody());
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(connection, "connection");
	}
}
