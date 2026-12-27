package io.github.fortunen.kete.utils;

import java.net.Socket;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import javax.net.SocketFactory;
import javax.net.ssl.SSLSocket;

import org.apache.activemq.transport.stomp.StompConnection;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import lombok.SneakyThrows;

public final class StompUtils {

	private StompUtils() {}

	public static final String RECEIPT_ACTION = "RECEIPT";
	public static final String RECEIPT_HEADER = "receipt";
	public static final String ACCEPTED_VERSIONS = "1.1,1.2";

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

		headers.put("heart-beat", (heartBeatOutgoingSeconds * 1000) + "," + (heartBeatIncomingSeconds * 1000));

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

		socket.setSoTimeout(readTimeoutSeconds * 1000);

		if (socket instanceof SSLSocket sslSocket && tls.isVerifyHostname()) {

			var parameters = sslSocket.getSSLParameters();

			parameters.setEndpointIdentificationAlgorithm("HTTPS");
			sslSocket.setSSLParameters(parameters);
		}

		return socket;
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

		var frame = new StringBuilder("SEND\n").append("destination:").append(destination).append('\n');

		for (var header : headers.entrySet()) {
			frame.append(header.getKey()).append(':').append(header.getValue()).append('\n');
		}

		frame.append('\n');

		connection.sendFrame(frame.toString(), Arrays.copyOf(body, body.length + 1));
	}

	@SneakyThrows
	public static void requireReceipt(StompConnection connection) {

		ValidationUtils.requireNonNull(connection, "connection is required");

		var receipt = connection.receive();

		ValidationUtils.requireTrue(RECEIPT_ACTION.equals(receipt.getAction()), "STOMP receipt failed: " + receipt.getAction());
	}
}
