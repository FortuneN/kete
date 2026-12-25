package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

// Accepts connections and reads what it is sent, but never answers: a frozen broker, or a firewall or proxy in front of a dead one

public final class SilentServer implements AutoCloseable {

	private final ServerSocket serverSocket;
	private final AtomicInteger acceptedConnections = new AtomicInteger();
	private final Set<Socket> openConnections = ConcurrentHashMap.newKeySet();

	public SilentServer() throws IOException {
		serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
		Thread.ofPlatform().daemon().start(this::accept);
	}

	public String getHost() {
		return serverSocket.getInetAddress().getHostAddress();
	}

	public int getPort() {
		return serverSocket.getLocalPort();
	}

	public int getAcceptedConnections() {
		return acceptedConnections.get();
	}

	public int getOpenConnections() {
		return openConnections.size();
	}

	private void accept() {
		while (!serverSocket.isClosed()) {
			try {

				var connection = serverSocket.accept();

				openConnections.add(connection);
				acceptedConnections.incrementAndGet();
				Thread.ofPlatform().daemon().start(() -> readUntilClosed(connection));

			} catch (IOException exception) {
				return;
			}
		}
	}

	private void readUntilClosed(Socket connection) {
		try (connection) {
			connection.getInputStream().transferTo(OutputStream.nullOutputStream());
		} catch (IOException exception) {
			// the client dropped the connection
		} finally {
			openConnections.remove(connection);
		}
	}

	@Override
	public void close() throws IOException {
		serverSocket.close();
		for (var connection : openConnections) {
			connection.close();
		}
	}
}
