package io.github.fortunen.kete.destinations.stomp;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.apache.activemq.transport.stomp.StompConnection;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.utils.StompUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "stomp")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class StompDestination extends Destination<StompDestinationConfig> {

	private String destination;
	private long lastFrameNanoTime;
	private boolean isReceiptEnabled;
	private long heartBeatOutgoingNanos;
	private StompConnection connection;
	private boolean isDestinationTemplated;
	private Set<Map.Entry<String, String>> customHeadersEntrySet;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		connection = new StompConnection();
		destination = config.getDestination();
		isReceiptEnabled = config.isReceiptEnabled();
		isDestinationTemplated = config.isDestinationTemplated();
		heartBeatOutgoingNanos = TimeUnit.SECONDS.toNanos(config.getHeartBeatOutgoingSeconds());
		customHeadersEntrySet = config.getCustomHeadersEntrySet();

		// verify connection

		connection.open(StompUtils.openSocket(config.getSocketFactory(), config.getHost(), config.getPort(), config.getReadTimeoutSeconds(), config.getTls()));
		connection.connect(config.getConnectHeaders());
		lastFrameNanoTime = System.nanoTime();
	}

	@Override
	public boolean isHealthy() {

		// StompConnection is a raw socket wrapper with no remote-state signal (Socket.isConnected latches true after a remote close); failed sends cull via the pool's invalidate path
		// the broker was promised a frame per outgoing heart-beat interval and none is sent while the connection is idle, so it may have closed a connection that was idle for longer

		return heartBeatOutgoingNanos == 0 || System.nanoTime() - lastFrameNanoTime < heartBeatOutgoingNanos;
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualDestination = isDestinationTemplated ? TemplateUtils.substitute(destination, message) : destination;
		var headers = StompUtils.createHeaders(message, customHeadersEntrySet, isReceiptEnabled);

		StompUtils.send(connection, actualDestination, headers, message.eventBody());
		lastFrameNanoTime = System.nanoTime();

		if (isReceiptEnabled) {
			StompUtils.requireReceipt(connection);
		}
	}

	@Override
	@SneakyThrows
	public void close() {
		ValidationUtils.tryClose(connection, "connection");
	}
}
