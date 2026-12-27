package io.github.fortunen.kete.testutils;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

// Knows as much of MQTT as logging in needs: it gives every CONNECT packet the prepared answer and keeps all packets.
// Without an answer it hangs up as soon as the CONNECT packet has arrived; otherwise that is left to the client

public final class FakeMqttServer implements AutoCloseable {

	public static final int CONNECT = 1;
	public static final int DISCONNECT = 14;
	public static final Packet END_OF_CONNECTION = new Packet(0, new byte[0]);

	public static final byte[] ACCEPTED_MQTT3 = { 0x20, 2, 0, 0 };
	public static final byte[] ACCEPTED_MQTT5 = { 0x20, 3, 0, 0, 0 };
	public static final byte[] NOT_AUTHORIZED_MQTT3 = { 0x20, 2, 0, 5 };
	public static final byte[] NOT_AUTHORIZED_MQTT5 = { 0x20, 3, 0, (byte) 0x87, 0 };

	private static final int CONTENT_BITS = 0x7F;
	private static final int CONTINUATION_BIT = 0x80;
	private static final int MAX_WAIT_SECONDS = 10;

	public record Packet(int type, byte[] content) {}

	private final byte[] answer;
	private final ServerSocket serverSocket;
	private final Set<Socket> connections = ConcurrentHashMap.newKeySet();
	private final BlockingQueue<Packet> packets = new LinkedBlockingQueue<>();

	public FakeMqttServer(byte... answer) throws IOException {
		this.answer = answer;
		serverSocket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
		Thread.ofPlatform().daemon().start(this::accept);
	}

	public String getUrl() {
		return "tcp://127.0.0.1:" + serverSocket.getLocalPort();
	}

	// the next packet that has not been taken yet; END_OF_CONNECTION when either side has hung up

	public Packet takePacket() throws InterruptedException {

		var packet = packets.poll(MAX_WAIT_SECONDS, TimeUnit.SECONDS);

		if (packet == null) {
			throw new IllegalStateException("the client has sent nothing for " + MAX_WAIT_SECONDS + " seconds");
		}

		return packet;
	}

	public void dropConnections() throws IOException {
		for (var connection : connections) {
			connection.close();
		}
	}

	private void accept() {
		while (!serverSocket.isClosed()) {
			try {

				var connection = serverSocket.accept();

				connections.add(connection);
				Thread.ofPlatform().daemon().start(() -> serve(connection));

			} catch (IOException exception) {
				return;
			}
		}
	}

	private void serve(Socket connection) {
		try (connection) {

			var input = new DataInputStream(connection.getInputStream());

			for (var type = input.read(); type >= 0; type = input.read()) {

				var packet = new Packet(type >> 4, input.readNBytes(readLength(input)));

				packets.add(packet);

				if (packet.type() == CONNECT && answer.length == 0) {
					return;
				}

				if (packet.type() == CONNECT) {
					connection.getOutputStream().write(answer);
				}
			}

		} catch (IOException exception) {
			// the client dropped the connection
		} finally {
			connections.remove(connection);
			packets.add(END_OF_CONNECTION);
		}
	}

	// seven bits per byte, the lowest first

	private static int readLength(DataInputStream input) throws IOException {

		var length = 0;

		for (var shift = 0; ; shift += 7) {

			var part = input.readUnsignedByte();

			length |= (part & CONTENT_BITS) << shift;

			if ((part & CONTINUATION_BIT) == 0) {
				return length;
			}
		}
	}

	@Override
	public void close() throws IOException {
		serverSocket.close();
		dropConnections();
	}
}
