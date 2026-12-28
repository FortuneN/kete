package io.github.fortunen.kete.utils;

import java.net.Socket;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.net.SocketFactory;
import javax.net.ssl.SSLSocket;

import org.apache.activemq.transport.stomp.Stomp;
import org.apache.activemq.transport.stomp.StompConnection;
import org.apache.activemq.transport.stomp.StompFrame;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class StompUtils {

	private StompUtils() {}

	public static final String RECEIPT_ACTION = "RECEIPT";
	public static final String RECEIPT_HEADER = "receipt";
	public static final String ACCEPTED_VERSIONS = "1.1,1.2";
	public static final String CONNECTED_ACTION = "CONNECTED";

	private static final String ESCAPE_SEQUENCE = "\\\\[\\\\cnr]";

	public static HashMap<String, String> createConnectHeaders(String username, String password, String virtualHost, int heartBeatOutgoingSeconds, int heartBeatIncomingSeconds) {

		var headers = new HashMap<String, String>();

		if (ValidationUtils.isNotBlank(username)) {
			headers.put("login", username);
		}

		if (ValidationUtils.isNotBlank(password)) {
			headers.put("passcode", password);
		}

		headers.put("accept-version", ACCEPTED_VERSIONS);

		if (ValidationUtils.isNotBlank(virtualHost)) {
			headers.put("host", virtualHost);
		}

		headers.put("heart-beat", TimeUtils.toMillis(heartBeatOutgoingSeconds) + "," + TimeUtils.toMillis(heartBeatIncomingSeconds));

		return headers;
	}

	public static SocketFactory createSocketFactory(TlsMaterial tls) {

		ValidationUtils.requireNonNull(tls, "tls is required");

		return tls.isEnabled() ? tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory() : SocketFactory.getDefault();
	}

	@SneakyThrows
	public static Socket openSocket(SocketFactory socketFactory, String host, int port, int readTimeoutSeconds, TlsMaterial tls) {

		ValidationUtils.requireNonNull(socketFactory, "socketFactory is required");

		var socket = socketFactory.createSocket(host, port);

		socket.setSoTimeout(TimeUtils.toMillis(readTimeoutSeconds));

		if (socket instanceof SSLSocket sslSocket && tls.isVerifyHostname()) {

			var parameters = sslSocket.getSSLParameters();

			parameters.setEndpointIdentificationAlgorithm("HTTPS");
			sslSocket.setSSLParameters(parameters);
		}

		return socket;
	}

	// the connect() of the client forgets which version the broker has chosen, and the headers of the events depend on it

	@SneakyThrows
	public static void connect(StompConnection connection, HashMap<String, String> headers) {

		ValidationUtils.requireNonNull(connection, "connection is required");
		ValidationUtils.requireNonNull(headers, "headers is required");

		connection.sendFrame(new StompFrame(Stomp.Commands.CONNECT, headers).format());

		var answer = connection.receive();

		ValidationUtils.requireTrue(CONNECTED_ACTION.equals(answer.getAction()), () -> new IllegalStateException("STOMP connection refused: " + describe(answer)));

		connection.setVersion(answer.getHeaders().getOrDefault(Stomp.Headers.Connected.VERSION, Stomp.V1_0));
	}

	public static Map<String, String> createHeaders(EventMessage message, Set<Map.Entry<String, String>> customHeaders, boolean isReceiptEnabled) {

		ValidationUtils.requireNonNull(message, "message is required");
		ValidationUtils.requireNonNull(customHeaders, "customHeaders is required");

		var headers = new HashMap<String, String>();

		for (var entry : customHeaders) {
			headers.put(entry.getKey(), entry.getValue());
		}

		headers.put("content-type", message.contentType());
		headers.put("content-length", String.valueOf(message.eventBody().length));
		headers.put(Constants.MESSAGE_HEADER_EVENT_KIND, message.kind());
		headers.put(Constants.MESSAGE_HEADER_EVENT_TYPE, message.eventType());

		if (isReceiptEnabled) {
			headers.put(RECEIPT_HEADER, message.eventId());
		}

		return headers;
	}

	// the body goes out as raw bytes under content-length so binary and compressed payloads arrive intact
	// (StompConnection.send() would decode them as text); the frame ends with the STOMP NUL byte

	@SneakyThrows
	public static void send(StompConnection connection, String destination, Map<String, String> headers, byte[] body) {

		ValidationUtils.requireNonNull(connection, "connection is required");
		ValidationUtils.requireNonNull(headers, "headers is required");
		ValidationUtils.requireNonNull(body, "body is required");

		var version = connection.getVersion();
		var frame = new StringBuilder("SEND\n").append("destination:").append(escape(destination, version)).append('\n');

		for (var header : headers.entrySet()) {
			frame.append(escape(header.getKey(), version)).append(':').append(escape(header.getValue(), version)).append('\n');
		}

		frame.append('\n');

		connection.sendFrame(frame.toString(), Arrays.copyOf(body, body.length + 1));
	}

	@SneakyThrows
	public static void requireReceipt(StompConnection connection) {

		ValidationUtils.requireNonNull(connection, "connection is required");

		var receipt = connection.receive();

		ValidationUtils.requireTrue(RECEIPT_ACTION.equals(receipt.getAction()), () -> new IllegalStateException("STOMP receipt failed: " + describe(receipt)));
	}

	// STOMP 1.0 knows no escaping, and 1.1 none for a carriage return

	private static String escape(String text, String version) {

		if (Stomp.V1_0.equals(version)) {
			return text;
		}

		var escaped = (isEscaped(text) ? text : text.replace("\\", "\\\\")).replace(":", "\\c").replace("\n", "\\n");

		return Stomp.V1_2.equals(version) ? escaped.replace("\r", "\\r") : escaped;
	}

	// settings that were escaped by hand, because the broker needs it, have to keep working: either only the backslashes are doubled, or the colons are escaped as well

	private static boolean isEscaped(String text) {
		return !text.replace("\\\\", "").contains("\\") || !text.contains(":") && !text.replaceAll(ESCAPE_SEQUENCE, "").contains("\\");
	}

	// brokers give the reason in the message header, in the body or in both; ActiveMQ adds a whole stack trace to the body

	private static String describe(StompFrame frame) {

		if (!Stomp.Responses.ERROR.equals(frame.getAction())) {
			return frame.getAction();
		}

		return Stream.of(frame.getAction(), frame.getHeaders().get(Stomp.Headers.Error.MESSAGE), frame.getBody().strip().lines().findFirst().orElse(""))
			.filter(ValidationUtils::isNotBlank)
			.distinct()
			.collect(Collectors.joining(" : "));
	}
}
