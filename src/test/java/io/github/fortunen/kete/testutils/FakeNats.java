package io.github.fortunen.kete.testutils;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.UnaryOperator;

// Knows as much of the NATS protocol as a client needs to log in and to send requests to JetStream

public final class FakeNats implements AutoCloseable {

	private static final String LINE_END = "\r\n";

	public record Message(String subject, String headers, byte[] body) {}

	private volatile String login;
	private final ServerSocket serverSocket;
	private final UnaryOperator<String> answers;
	private final List<Message> messages = new CopyOnWriteArrayList<>();
	private final Set<Socket> openConnections = ConcurrentHashMap.newKeySet();

	// answers: subject of a request -> body of its answer, or null for a server that stays silent

	public FakeNats(UnaryOperator<String> answers) throws IOException {
		this.answers = answers;
		serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
		Thread.ofPlatform().daemon().start(this::accept);
	}

	public String getUrl() {
		return "nats://" + serverSocket.getInetAddress().getHostAddress() + ":" + serverSocket.getLocalPort();
	}

	// the JSON text that the client logged in with

	public String getLogin() {
		return login;
	}

	public List<Message> getMessages() {
		return List.copyOf(messages);
	}

	private void accept() {
		while (!serverSocket.isClosed()) {
			try {

				var connection = serverSocket.accept();

				openConnections.add(connection);
				Thread.ofPlatform().daemon().start(() -> serve(connection));

			} catch (IOException exception) {
				return;
			}
		}
	}

	private void serve(Socket connection) {
		try (connection) {

			var subscription = "";
			var output = connection.getOutputStream();
			var input = new BufferedInputStream(connection.getInputStream());

			write(output, "INFO {\"server_id\":\"fake\",\"version\":\"2.12.0\",\"host\":\"127.0.0.1\",\"port\":" + serverSocket.getLocalPort() + ",\"headers\":true,\"jetstream\":true,\"max_payload\":1048576}");

			for (var line = readLine(input); !line.isEmpty(); line = readLine(input)) {

				var words = line.split(" ");

				switch (words[0]) {
					case "CONNECT" -> login = line.substring("CONNECT ".length());
					case "PING" -> write(output, "PONG");
					case "SUB" -> subscription = words[words.length - 1];
					case "PUB" -> receive(input, output, words, 0, subscription);
					case "HPUB" -> receive(input, output, words, Integer.parseInt(words[words.length - 2]), subscription);
					default -> {
						// nothing that needs an answer
					}
				}
			}

		} catch (IOException exception) {
			// the client dropped the connection
		} finally {
			openConnections.remove(connection);
		}
	}

	// PUB subject [reply-to] length, or HPUB subject [reply-to] length-of-headers length

	private void receive(InputStream input, OutputStream output, String[] words, int headersLength, String subscription) throws IOException {

		var subject = words[1];
		var hasReplyTo = words.length == (headersLength == 0 ? 4 : 5);
		var headers = new String(input.readNBytes(headersLength), StandardCharsets.UTF_8);
		var body = input.readNBytes(Integer.parseInt(words[words.length - 1]) - headersLength);

		readLine(input);
		messages.add(new Message(subject, headers, body));

		var answer = hasReplyTo ? answers.apply(subject) : null;

		if (answer != null) {
			write(output, "MSG " + words[2] + " " + subscription + " " + answer.getBytes(StandardCharsets.UTF_8).length + LINE_END + answer);
		}
	}

	private static String readLine(InputStream input) throws IOException {

		var line = new ByteArrayOutputStream();

		for (var next = input.read(); next != -1 && next != '\n'; next = input.read()) {
			if (next != '\r') {
				line.write(next);
			}
		}

		return line.toString(StandardCharsets.UTF_8);
	}

	private static void write(OutputStream output, String text) throws IOException {
		output.write((text + LINE_END).getBytes(StandardCharsets.UTF_8));
		output.flush();
	}

	@Override
	public void close() throws IOException {
		serverSocket.close();
		for (var connection : openConnections) {
			connection.close();
		}
	}
}
