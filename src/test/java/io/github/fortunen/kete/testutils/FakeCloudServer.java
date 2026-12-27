package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.net.ssl.SSLPeerUnverifiedException;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsExchange;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;

import io.github.fortunen.kete.TlsMaterial;

// Stands in for the web service of a cloud provider, on 127.0.0.1: keeps every request and gives all of them the same answer

public final class FakeCloudServer implements AutoCloseable {

	// the server hangs up instead of answering

	public static final int NO_ANSWER = 0;

	// the client name is the one in its certificate, or null when it showed none

	public record Request(String method, String target, Headers headers, byte[] body, String clientName) {

		public String header(String name) {
			return headers.getFirst(name);
		}

		public String text() {
			return new String(body, StandardCharsets.UTF_8);
		}
	}

	private final int status;
	private final String answer;
	private final HttpServer server;
	private final String contentType;
	private final List<Request> requests = new CopyOnWriteArrayList<>();

	public FakeCloudServer(int status, String contentType, String answer) throws IOException {
		this(HttpServer.create(createAddress(), 0), status, contentType, answer);
	}

	public FakeCloudServer(TlsMaterial tls, int status, String contentType, String answer) throws IOException {
		this(createHttpsServer(tls), status, contentType, answer);
	}

	private FakeCloudServer(HttpServer server, int status, String contentType, String answer) {
		this.server = server;
		this.status = status;
		this.answer = answer;
		this.contentType = contentType;
		server.createContext("/", this::handle);
		server.start();
	}

	private static InetSocketAddress createAddress() {
		return new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
	}

	private static HttpsServer createHttpsServer(TlsMaterial tls) throws IOException {

		var server = HttpsServer.create(createAddress(), 0);

		server.setHttpsConfigurator(new HttpsConfigurator(tls.getServerKeyStoreSSLContext()) {
			@Override
			public void configure(HttpsParameters httpsParameters) {
				var parameters = getSSLContext().getDefaultSSLParameters();
				parameters.setWantClientAuth(true);
				httpsParameters.setSSLParameters(parameters);
			}
		});

		return server;
	}

	public String getUrl() {
		return (server instanceof HttpsServer ? "https" : "http") + "://127.0.0.1:" + server.getAddress().getPort();
	}

	public List<Request> getRequests() {
		return requests;
	}

	private void handle(HttpExchange exchange) throws IOException {
		try (exchange) {

			requests.add(new Request(exchange.getRequestMethod(), exchange.getRequestURI().toString(), exchange.getRequestHeaders(), exchange.getRequestBody().readAllBytes(), getClientName(exchange)));

			if (status == NO_ANSWER) {
				return;
			}

			var body = answer.getBytes(StandardCharsets.UTF_8);

			exchange.getResponseHeaders().set("Content-Type", contentType);
			exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
			exchange.getResponseBody().write(body);
		}
	}

	private static String getClientName(HttpExchange exchange) {
		try {
			return exchange instanceof HttpsExchange httpsExchange ? httpsExchange.getSSLSession().getPeerPrincipal().getName() : null;
		} catch (SSLPeerUnverifiedException exception) {
			return null;
		}
	}

	@Override
	public void close() {
		server.stop(0);
	}
}
