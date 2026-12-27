package io.github.fortunen.kete.destinations.socketio;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.OAuthMaterial;
import io.github.fortunen.kete.utils.SocketIOUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.socket.client.IO;
import io.socket.client.Socket;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@Component(name = "socketio")
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
public class SocketIODestination extends Destination<SocketIODestinationConfig> {

	private Socket socket;
	private String eventName;
	private int timeoutSeconds;
	private OAuthMaterial oauth;
	private boolean isOauthEnabled;
	private boolean isEventNameTemplated;

	@Override
	@SneakyThrows
	public void doInitialize() {

		ValidationUtils.requireNonNull(config, "config is required");

		oauth = config.getOauth();
		eventName = config.getEventName();
		isOauthEnabled = config.isOauthEnabled();
		timeoutSeconds = config.getTimeoutSeconds();
		isEventNameTemplated = config.isEventNameTemplated();

		var options = config.getOptions();

		if (isOauthEnabled) {
			SocketIOUtils.addAuthorization(options, oauth);
		}

		// verify connection

		socket = IO.socket(URI.create(config.getSocketUrl()), options);
		SocketIOUtils.connect(socket, timeoutSeconds);
	}

	@Override
	public boolean isHealthy() {
		return ValidationUtils.isNotNull(socket) && socket.connected();
	}

	@Override
	@SneakyThrows
	public void doSend(EventMessage message) {

		ValidationUtils.requireNonNull(message, "message is required");

		var actualEventName = isEventNameTemplated ? TemplateUtils.substitute(eventName, message) : eventName;

		SocketIOUtils.send(socket, actualEventName, message.contentType(), new String(message.eventBody(), StandardCharsets.UTF_8));
	}

	@Override
	public void close() {
		ValidationUtils.tryClose(socket, "socket");
	}
}
