package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;

// Knows as much of the TDS protocol as a login without TLS needs: it answers the first message, keeps the second one and accepts it when it is a login

public final class FakeSqlserver implements AutoCloseable {

	public static final byte LOGIN = 0x10;
	public static final byte PRE_LOGIN = 0x12;
	public static final byte ENCRYPTION_ON = 1;
	public static final byte ENCRYPTION_NOT_SUPPORTED = 2;

	private static final byte RESPONSE = 0x04;
	private static final int HEADER_LENGTH = 8;
	private static final byte ENCRYPTION_OPTION = 1;
	private static final byte END_OF_OPTIONS = (byte) 0xFF;

	public record Message(byte type, byte[] content) {}

	// the client has hung up

	private static final Message NO_MESSAGE = new Message((byte) 0, new byte[0]);

	private final ServerSocket serverSocket;
	private final CompletableFuture<Message> firstMessage = new CompletableFuture<>();
	private final CompletableFuture<Message> secondMessage = new CompletableFuture<>();

	public FakeSqlserver(byte encryption) throws IOException {
		serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
		Thread.ofPlatform().daemon().start(() -> serve(encryption));
	}

	public int getPort() {
		return serverSocket.getLocalPort();
	}

	// what the client asks for in its first message: 0 is a connection without encryption, 1 is one with

	public byte getRequestedEncryption() {

		var content = ByteBuffer.wrap(firstMessage.join().content());

		for (var option = content.get(); option != END_OF_OPTIONS; option = content.get()) {

			var offset = content.getShort();

			content.getShort();

			if (option == ENCRYPTION_OPTION) {
				return content.get(offset);
			}
		}

		throw new IllegalStateException("the client did not send an encryption option");
	}

	public Message getSecondMessage() {
		return secondMessage.join();
	}

	private void serve(byte encryption) {
		try (var connection = serverSocket.accept()) {

			firstMessage.complete(readMessage(connection.getInputStream()));
			writeResponse(connection, createPreLoginResponse(encryption));

			var message = readMessage(connection.getInputStream());

			if (message.type() == LOGIN) {
				writeResponse(connection, createLoginResponse());
			}

			secondMessage.complete(message);

			if (message.type() == LOGIN) {
				connection.getInputStream().read();
			}

		} catch (IOException exception) {
			firstMessage.completeExceptionally(exception);
			secondMessage.completeExceptionally(exception);
		}
	}

	private static Message readMessage(InputStream input) throws IOException {

		var header = input.readNBytes(HEADER_LENGTH);

		if (header.length < HEADER_LENGTH) {
			return NO_MESSAGE;
		}

		return new Message(header[0], input.readNBytes(ByteBuffer.wrap(header).getShort(2) - HEADER_LENGTH));
	}

	private static void writeResponse(Socket connection, byte[] content) throws IOException {
		connection.getOutputStream().write(ByteBuffer.allocate(HEADER_LENGTH + content.length)
			.put(RESPONSE).put((byte) 1).putShort((short) (HEADER_LENGTH + content.length)).putShort((short) 0).put((byte) 1).put((byte) 0).put(content).array());
	}

	private static byte[] createPreLoginResponse(byte encryption) {
		return ByteBuffer.allocate(18)
			.put((byte) 0).putShort((short) 11).putShort((short) 6)
			.put(ENCRYPTION_OPTION).putShort((short) 17).putShort((short) 1)
			.put(END_OF_OPTIONS)
			.put(new byte[] { 16, 0, 0, 0, 0, 0 })
			.put(encryption)
			.array();
	}

	private static byte[] createLoginResponse() {
		return ByteBuffer.allocate(26).order(ByteOrder.LITTLE_ENDIAN)
			.put((byte) 0xAD).putShort((short) 10).put((byte) 1).put(new byte[] { 0x74, 0, 0, 4 }).put((byte) 0).put(new byte[] { 16, 0, 0, 0 })
			.put((byte) 0xFD).putShort((short) 0).putShort((short) 0).putLong(0)
			.array();
	}

	@Override
	public void close() throws IOException {
		serverSocket.close();
	}
}
