package io.github.fortunen.kete.testutils;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import javax.net.ssl.SSLSocket;

import io.github.fortunen.kete.TlsMaterial;

// Knows as much of the PostgreSQL protocol as one login without a password needs, and accepts every statement after it without doing anything

public final class FakePostgresql implements AutoCloseable {

	private static final int TLS_REQUEST = 80877103;
	private static final byte[] READY = createMessage('Z', "I");
	private static final byte[] STATEMENT_DONE = createMessage('C', "SET\0");
	private static final byte[] LOGGED_IN = createMessage('R', "\0\0\0\0");

	public record Login(boolean encrypted, boolean hasClientCertificate, String settings) {}

	private final TlsMaterial tls;
	private final ServerSocket serverSocket;
	private final CompletableFuture<Login> login = new CompletableFuture<>();

	// without TLS material, the server only accepts connections without TLS

	public FakePostgresql(TlsMaterial tls) throws IOException {
		this.tls = tls;
		this.serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
		Thread.ofPlatform().daemon().start(this::serve);
	}

	public int getPort() {
		return serverSocket.getLocalPort();
	}

	public Login getLogin() {
		return login.join();
	}

	private void serve() {
		try (var connection = serverSocket.accept()) {

			var first = readContent(new DataInputStream(connection.getInputStream()));

			if (ByteBuffer.wrap(first).getInt() == TLS_REQUEST) {
				connection.getOutputStream().write('S');
				serveEncrypted(connection);
			} else {
				serveClient(connection, first, false, false);
			}

		} catch (IOException exception) {
			login.completeExceptionally(exception);
		}
	}

	private void serveEncrypted(Socket connection) throws IOException {
		try (var encrypted = (SSLSocket) tls.getServerKeyStoreSSLContext().getSocketFactory().createSocket(connection, null, true)) {

			encrypted.setWantClientAuth(true);

			var first = readContent(new DataInputStream(encrypted.getInputStream()));

			serveClient(encrypted, first, true, hasClientCertificate(encrypted));
		}
	}

	private static boolean hasClientCertificate(SSLSocket connection) {
		try {
			return connection.getSession().getPeerCertificates().length > 0;
		} catch (IOException exception) {
			return false;
		}
	}

	private void serveClient(Socket connection, byte[] first, boolean encrypted, boolean hasClientCertificate) throws IOException {

		var output = connection.getOutputStream();
		var input = new DataInputStream(connection.getInputStream());

		write(output, LOGGED_IN, createMessage('S', "server_version\00017.0\0"), createMessage('S', "client_encoding\0UTF8\0"), createMessage('S', "standard_conforming_strings\0on\0"), READY);
		login.complete(new Login(encrypted, hasClientCertificate, new String(first, Integer.BYTES, first.length - Integer.BYTES, StandardCharsets.UTF_8)));

		for (var type = input.read(); type != -1; type = input.read()) {

			readContent(input);

			switch (type) {
				case 'P' -> write(output, createMessage('1', ""));
				case 'B' -> write(output, createMessage('2', ""));
				case 'D' -> write(output, createMessage('n', ""));
				case 'E' -> write(output, STATEMENT_DONE);
				case 'Q' -> write(output, STATEMENT_DONE, READY);
				case 'S' -> write(output, READY);
				default -> { }
			}
		}
	}

	private static byte[] readContent(DataInputStream input) throws IOException {
		return input.readNBytes(input.readInt() - Integer.BYTES);
	}

	private static byte[] createMessage(char type, String content) {

		var bytes = content.getBytes(StandardCharsets.UTF_8);

		return ByteBuffer.allocate(1 + Integer.BYTES + bytes.length).put((byte) type).putInt(Integer.BYTES + bytes.length).put(bytes).array();
	}

	private static void write(OutputStream output, byte[]... messages) throws IOException {
		for (var message : messages) {
			output.write(message);
		}
	}

	@Override
	public void close() throws IOException {
		serverSocket.close();
	}
}
