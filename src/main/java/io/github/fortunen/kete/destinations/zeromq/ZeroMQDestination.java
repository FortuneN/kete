package io.github.fortunen.kete.destinations.zeromq;

import org.zeromq.ZContext;
import org.zeromq.ZMQ.Socket;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.github.fortunen.kete.utils.ZeroMQUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "zeromq")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class ZeroMQDestination extends Destination<ZeroMQDestinationConfig> {

	private Socket socket;
	private String envelope;
	private ZContext context;
	private boolean hasEnvelope;
	private boolean isEnvelopeTemplated;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		hasEnvelope = config.isHasEnvelope();

		if (hasEnvelope) {
			envelope = config.getEnvelope();
			isEnvelopeTemplated = config.isEnvelopeTemplated();
		}

		// socket

		context = new ZContext(1);
		socket = context.createSocket(config.getSocketTypeValue());
		ZeroMQUtils.configureSocket(socket, config.getLinger(), config.isHasSendHighWaterMark() ? config.getSendHighWaterMark() : null, config.isHasSendTimeout() ? config.getSendTimeoutSeconds() : null);

		if (config.isCurveEnabled()) {
			ZeroMQUtils.useCurve(socket, new ZeroMQUtils.CurveKeys(config.getCurveServerKey(), config.getCurvePublicKey(), config.getCurveSecretKey()));
		}

		// verify connection

		ZeroMQUtils.open(socket, config.getConnectionMode(), config.getEndpoint());
	}

	@Override
	public boolean isHealthy() {
		return true; // ZeroMQ sockets expose no connection-state probe; failures surface on send
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualEnvelope = isEnvelopeTemplated ? TemplateUtils.substitute(envelope, message) : envelope;

		ZeroMQUtils.send(socket, hasEnvelope ? actualEnvelope : null, message.eventBody());
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(socket, "socket");
		ValidationUtils.tryClose(context, "context");
	}
}
