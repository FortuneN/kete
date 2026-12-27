package io.github.fortunen.kete.testutils;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

import javax.net.ssl.SSLContext;

import org.java_websocket.WebSocket;
import org.java_websocket.drafts.Draft;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.DefaultSSLWebSocketServerFactory;
import org.java_websocket.server.WebSocketServer;

import lombok.SneakyThrows;

// Accepts every connection and keeps how it was opened, what it sent and how it was closed

public final class RecordingWebSocketServer implements AutoCloseable {

	public record Handshake(String path, TreeMap<String, String> headers) {}

	private static final long REMINDER_INTERVAL_MILLIS = 20;

	private final Server server;
	private final UnaryOperator<String> answers;
	private final CountDownLatch started = new CountDownLatch(1);
	private final ScheduledExecutorService reminder = Executors.newSingleThreadScheduledExecutor();
	private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
	private final BlockingQueue<Integer> closeCodes = new LinkedBlockingQueue<>();
	private final BlockingQueue<Handshake> handshakes = new LinkedBlockingQueue<>();

	public RecordingWebSocketServer() {
		this(message -> null, null, new Draft_6455());
	}

	// a message without answer is one for which the answers return null

	@SneakyThrows
	public RecordingWebSocketServer(UnaryOperator<String> answers, SSLContext sslContext, Draft draft) {

		this.answers = answers;
		this.server = new Server(draft);

		if (sslContext != null) {
			server.setWebSocketFactory(new DefaultSSLWebSocketServerFactory(sslContext));
		}

		server.setDaemon(true);
		server.start();
		started.await(5, TimeUnit.SECONDS);
		reminder.scheduleWithFixedDelay(this::remindToWrite, REMINDER_INTERVAL_MILLIS, REMINDER_INTERVAL_MILLIS, TimeUnit.MILLISECONDS);
	}

	public int getPort() {
		return server.getPort();
	}

	// null when nothing comes

	public Handshake takeHandshake() throws InterruptedException {
		return handshakes.poll(5, TimeUnit.SECONDS);
	}

	public String takeMessage() throws InterruptedException {
		return messages.poll(5, TimeUnit.SECONDS);
	}

	public Integer takeCloseCode() throws InterruptedException {
		return closeCodes.poll(5, TimeUnit.SECONDS);
	}

	public int getOpenConnections() {
		return server.getConnections().size();
	}

	public void send(String message) {
		server.broadcast(message);
	}

	// ends every connection from the side of the server

	public void hangUp(int code, String reason) {
		for (var connection : List.copyOf(server.getConnections())) {
			connection.close(code, reason);
		}
	}

	@Override
	@SneakyThrows
	public void close() {
		try {
			server.stop(1000);
		} finally {
			reminder.shutdownNow();
		}
	}

	// Java-WebSocket's server can forget to write when it is told to while it handles a message (seen
	// about once in 100000 answers): the answer then waits until something else is written

	private void remindToWrite() {
		for (var connection : List.copyOf(server.getConnections())) {
			if (connection.hasBufferedData()) {
				server.onWriteDemand(connection);
			}
		}
	}

	private final class Server extends WebSocketServer {

		private Server(Draft draft) {
			super(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 1, List.of(draft));
		}

		@Override
		public void onStart() {
			started.countDown();
		}

		@Override
		public void onOpen(WebSocket connection, ClientHandshake handshake) {

			var headers = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);

			handshake.iterateHttpFields().forEachRemaining(name -> headers.put(name, handshake.getFieldValue(name)));
			handshakes.add(new Handshake(handshake.getResourceDescriptor(), headers));
		}

		@Override
		public void onMessage(WebSocket connection, String message) {

			var answer = answers.apply(message);

			messages.add(message);

			if (answer != null) {
				connection.send(answer);
			}
		}

		@Override
		public void onMessage(WebSocket connection, ByteBuffer message) {
			onMessage(connection, StandardCharsets.UTF_8.decode(message).toString());
		}

		@Override
		public void onClose(WebSocket connection, int code, String reason, boolean remote) {
			closeCodes.add(code);
		}

		@Override
		public void onError(WebSocket connection, Exception exception) {}
	}
}
