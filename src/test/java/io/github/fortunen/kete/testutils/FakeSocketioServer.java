package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SSLContext;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;

import lombok.SneakyThrows;

// Knows as much of Socket.IO over HTTP as one client needs to connect to a namespace, to send events and to leave.
// The client asks for news with a GET that is answered when there are some, and sends its own packets with a POST

public final class FakeSocketioServer implements AutoCloseable {

	public record Handshake(String path, String query, Headers headers) {}

	private static final String NO_NEWS = "6";
	private static final String CLOSE = "1";
	private static final String CONNECT = "40";
	private static final String END_OF_PACKET = "\u001E";
	private static final String OPEN = "0{\"sid\":\"connection-1\",\"upgrades\":[],\"pingInterval\":25000,\"pingTimeout\":20000,\"maxPayload\":1000000}";

	private final String scheme;
	private final HttpServer server;
	private final boolean acceptsNamespaces;
	private final AtomicInteger failures = new AtomicInteger();
	private final BlockingQueue<String> news = new LinkedBlockingQueue<>();
	private final BlockingQueue<String> packets = new LinkedBlockingQueue<>();
	private final BlockingQueue<Handshake> handshakes = new LinkedBlockingQueue<>();
	private final ExecutorService executor = Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory());

	public FakeSocketioServer() throws IOException {
		this(true, null);
	}

	public FakeSocketioServer(boolean acceptsNamespaces, SSLContext sslContext) throws IOException {

		var address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);

		if (sslContext == null) {
			server = HttpServer.create(address, 0);
		} else {
			var httpsServer = HttpsServer.create(address, 0);
			httpsServer.setHttpsConfigurator(new HttpsConfigurator(sslContext));
			server = httpsServer;
		}

		this.scheme = sslContext == null ? "http" : "https";
		this.acceptsNamespaces = acceptsNamespaces;

		server.setExecutor(executor);
		server.createContext("/", this::handle);
		server.start();
	}

	public String getUrl() {
		return scheme + "://127.0.0.1:" + server.getAddress().getPort();
	}

	// the next connections are answered with an error

	public void failNextConnections(int count) {
		failures.set(count);
	}

	public void hangUp() {
		news.add(CLOSE);
	}

	// null when nothing comes

	public Handshake takeHandshake() throws InterruptedException {
		return handshakes.poll(5, TimeUnit.SECONDS);
	}

	public String takePacket() throws InterruptedException {
		return packets.poll(5, TimeUnit.SECONDS);
	}

	@SneakyThrows
	private void handle(HttpExchange exchange) {
		try (exchange) {

			var query = exchange.getRequestURI().getRawQuery();

			if ("POST".equals(exchange.getRequestMethod())) {

				for (var packet : new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).split(END_OF_PACKET)) {
					receive(packet);
				}

				answer(exchange, 200, "ok");

			} else if (query.contains("sid=")) {

				var packet = news.poll(20, TimeUnit.SECONDS);

				answer(exchange, 200, packet == null ? NO_NEWS : packet);

			} else if (failures.getAndDecrement() > 0) {

				answer(exchange, 503, "starting");

			} else {

				handshakes.add(new Handshake(exchange.getRequestURI().getPath(), query, exchange.getRequestHeaders()));
				answer(exchange, 200, OPEN);
			}
		}
	}

	private void receive(String packet) {

		packets.add(packet);

		if (packet.startsWith(CONNECT) && acceptsNamespaces) {
			news.add(packet + "{\"sid\":\"socket-1\"}");
		} else if (packet.equals(CLOSE)) {
			news.add(NO_NEWS);
		}
	}

	private static void answer(HttpExchange exchange, int status, String text) throws IOException {

		var bytes = text.getBytes(StandardCharsets.UTF_8);

		exchange.sendResponseHeaders(status, bytes.length);
		exchange.getResponseBody().write(bytes);
	}

	@Override
	public void close() {
		server.stop(0);
		executor.shutdownNow();
	}
}
