package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLPeerUnverifiedException;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsExchange;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;

// Gives every request the same answer and keeps what it was asked

public final class RecordingHttpServer implements AutoCloseable {

	// the client certificate is null when the client sent none

	public record Request(String method, String uri, Headers headers, String body, Certificate clientCertificate) {}

	private final int status;
	private final String scheme;
	private final String answer;
	private final HttpServer server;
	private final BlockingQueue<Request> requests = new LinkedBlockingQueue<>();
	private final ExecutorService executor = Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory());

	public RecordingHttpServer(int status, String answer) throws IOException {
		this(status, answer, null);
	}

	public RecordingHttpServer(int status, String answer, SSLContext sslContext) throws IOException {

		var address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);

		this.status = status;
		this.answer = answer;
		this.scheme = sslContext == null ? "http" : "https";
		this.server = sslContext == null ? HttpServer.create(address, 0) : createHttpsServer(address, sslContext);

		server.setExecutor(executor);
		server.createContext("/", this::handle);
		server.start();
	}

	private static HttpServer createHttpsServer(InetSocketAddress address, SSLContext sslContext) throws IOException {

		var server = HttpsServer.create(address, 0);

		server.setHttpsConfigurator(new HttpsConfigurator(sslContext) {
			@Override
			public void configure(HttpsParameters parameters) {
				parameters.setWantClientAuth(true);
			}
		});

		return server;
	}

	public String getUrl() {
		return scheme + "://127.0.0.1:" + server.getAddress().getPort();
	}

	public int getRequestCount() {
		return requests.size();
	}

	// null when no request comes

	public Request takeRequest() throws InterruptedException {
		return requests.poll(5, TimeUnit.SECONDS);
	}

	private void handle(HttpExchange exchange) throws IOException {
		try (exchange) {

			var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

			requests.add(new Request(exchange.getRequestMethod(), exchange.getRequestURI().toString(), exchange.getRequestHeaders(), body, getClientCertificate(exchange)));

			var bytes = answer.getBytes(StandardCharsets.UTF_8);

			exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
			exchange.getResponseBody().write(bytes);
		}
	}

	private static Certificate getClientCertificate(HttpExchange exchange) {

		if (!(exchange instanceof HttpsExchange httpsExchange)) {
			return null;
		}

		try {
			return httpsExchange.getSSLSession().getPeerCertificates()[0];
		} catch (SSLPeerUnverifiedException exception) {
			return null;
		}
	}

	@Override
	public void close() {
		server.stop(0);
		executor.shutdownNow();
	}
}
