package io.github.fortunen.kete.testutils;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.concurrent.ThreadLocalRandom;

// The operating system and Docker give out ports from 32768 upwards. A test that frees a port and needs it again later
// must use a lower one: a container of another test, or a client that is reconnecting, can take any port of theirs

public final class PortUtils {

	private static final int LOWEST_PORT = 20_000;
	private static final int HIGHEST_PORT = 29_999;
	private static final int MAX_ATTEMPTS = 100;

	private PortUtils() {}

	public static int findFreePort() {

		for (var attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {

			var port = ThreadLocalRandom.current().nextInt(LOWEST_PORT, HIGHEST_PORT + 1);

			if (isFree(port)) {
				return port;
			}
		}

		throw new IllegalStateException("no free port between " + LOWEST_PORT + " and " + HIGHEST_PORT);
	}

	private static boolean isFree(int port) {
		try (var socket = new ServerSocket(port)) {
			return socket.isBound();
		} catch (IOException exception) {
			return false;
		}
	}
}
