package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import io.github.fortunen.kete.TlsMaterial;

// Accepts one TLS connection with the server certificate of the given material, keeps the first bytes the client sends and hangs up.
// The bytes only arrive when the client accepts the certificate

public final class TlsServer implements AutoCloseable {

	private static final int MAX_WAIT_SECONDS = 10;

	private final ServerSocket serverSocket;
	private final CompletableFuture<byte[]> firstBytes = new CompletableFuture<>();

	public TlsServer(TlsMaterial tls, int length) throws IOException {
		serverSocket = tls.getServerKeyStoreSSLContext().getServerSocketFactory().createServerSocket(0, 0, InetAddress.getLoopbackAddress());
		Thread.ofPlatform().daemon().start(() -> serve(length));
	}

	public static TlsMaterial createTls(String serverHostName) {
		return TlsMaterial.builder().withEnabled(true).withServerHostNames(new String[] { serverHostName }).build();
	}

	public String getHost() {
		return serverSocket.getInetAddress().getHostAddress();
	}

	public int getPort() {
		return serverSocket.getLocalPort();
	}

	// empty when the client has refused the certificate

	public byte[] getFirstBytes() throws Exception {
		return firstBytes.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS);
	}

	private void serve(int length) {
		try (var connection = serverSocket.accept()) {
			firstBytes.complete(connection.getInputStream().readNBytes(length));
		} catch (IOException exception) {
			firstBytes.complete(new byte[0]);
		}
	}

	@Override
	public void close() throws IOException {
		serverSocket.close();
	}
}
