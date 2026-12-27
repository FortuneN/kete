package io.github.fortunen.kete.utils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.apache.commons.configuration2.MapConfiguration;
import org.zeromq.SocketType;
import org.zeromq.ZMQ;
import org.zeromq.ZMQ.Socket;

import lombok.SneakyThrows;

public final class ZeroMQUtils {

	private ZeroMQUtils() {}

	public static final String PUSH = "PUSH";
	public static final String BIND = "BIND";
	public static final int CURVE_KEY_BYTES = 32;
	public static final String CONNECT = "CONNECT";
	public static final String PUBLISH = "PUBLISH";
	public static final int CURVE_KEY_CHARACTERS = 40;
	public static final String CURVE_LOADER_KIND = "loader.kind";

	private static final String Z85_CHARACTERS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ.-:+=^!/*?&<>()[]{}@%$#";

	public record CurveKeys(byte[] serverKey, byte[] publicKey, byte[] secretKey) {}

	public static SocketType getSocketType(String socketType) {
		return PUBLISH.equals(socketType) ? SocketType.PUB : SocketType.PUSH;
	}

	@SneakyThrows
	public static CurveKeys loadCurveKeys(MapConfiguration curveConfiguration) {

		ValidationUtils.requireNonNull(curveConfiguration, "curveConfiguration is required");

		var loaderKind = ValidationUtils.requireNonBlank(curveConfiguration.getString(CURVE_LOADER_KIND, "").trim(), "curve.loader.kind is required when authentication-type is 'curve'");

		ValidationUtils.requireTrue(loaderKind.equals("z85-inline") || loaderKind.equals("z85-file-path") || loaderKind.equals("binary-file-path"), "curve.loader.kind must be one of: z85-inline, z85-file-path, binary-file-path");

		var serverKey = ValidationUtils.requireNonBlank(curveConfiguration.getString("server-key", "").trim(), "curve.server-key is required");
		var publicKey = ValidationUtils.requireNonBlank(curveConfiguration.getString("public-key", "").trim(), "curve.public-key is required");
		var secretKey = ValidationUtils.requireNonBlank(curveConfiguration.getString("secret-key", "").trim(), "curve.secret-key is required");

		if (loaderKind.equals("z85-inline")) {
			return new CurveKeys(z85Decode(serverKey), z85Decode(publicKey), z85Decode(secretKey));
		}

		if (loaderKind.equals("z85-file-path")) {
			return new CurveKeys(
				z85Decode(Files.readString(Path.of(serverKey)).trim()),
				z85Decode(Files.readString(Path.of(publicKey)).trim()),
				z85Decode(Files.readString(Path.of(secretKey)).trim()));
		}

		var keys = new CurveKeys(Files.readAllBytes(Path.of(serverKey)), Files.readAllBytes(Path.of(publicKey)), Files.readAllBytes(Path.of(secretKey)));

		ValidationUtils.requireTrue(keys.serverKey().length == CURVE_KEY_BYTES, "curve.server-key must be 32 bytes");
		ValidationUtils.requireTrue(keys.publicKey().length == CURVE_KEY_BYTES, "curve.public-key must be 32 bytes");
		ValidationUtils.requireTrue(keys.secretKey().length == CURVE_KEY_BYTES, "curve.secret-key must be 32 bytes");

		return keys;
	}

	public static byte[] z85Decode(String encoded) {

		ValidationUtils.requireNonNull(encoded, "encoded is required");
		ValidationUtils.requireTrue(encoded.length() == CURVE_KEY_CHARACTERS, "Z85-encoded key must be exactly 40 characters, got " + encoded.length());

		var decoded = new byte[CURVE_KEY_BYTES];

		// five characters hold four bytes

		for (var i = 0; i < 8; i++) {

			long value = 0;

			for (var j = 0; j < 5; j++) {

				var index = Z85_CHARACTERS.indexOf(encoded.charAt(i * 5 + j));

				ValidationUtils.requireTrue(index >= 0, "Invalid Z85 character: " + encoded.charAt(i * 5 + j));

				value = value * 85 + index;
			}

			decoded[i * 4] = (byte) ((value >> 24) & 0xFF);
			decoded[i * 4 + 1] = (byte) ((value >> 16) & 0xFF);
			decoded[i * 4 + 2] = (byte) ((value >> 8) & 0xFF);
			decoded[i * 4 + 3] = (byte) (value & 0xFF);
		}

		return decoded;
	}

	// the high-water mark and the send timeout are optional (null): ZeroMQ then keeps its own

	public static void configureSocket(Socket socket, int linger, Integer sendHighWaterMark, Integer sendTimeoutSeconds) {

		ValidationUtils.requireNonNull(socket, "socket is required");
		ValidationUtils.requireTrue(socket.setLinger(linger), "failed to set linger");

		if (ValidationUtils.isNotNull(sendHighWaterMark)) {
			ValidationUtils.requireTrue(socket.setSndHWM(sendHighWaterMark), "failed to set send-high-water-mark");
		}

		if (ValidationUtils.isNotNull(sendTimeoutSeconds)) {
			ValidationUtils.requireTrue(socket.setSendTimeOut((int) TimeUnit.SECONDS.toMillis(sendTimeoutSeconds)), "failed to set send-timeout-seconds");
		}
	}

	public static void useCurve(Socket socket, CurveKeys keys) {

		ValidationUtils.requireNonNull(socket, "socket is required");
		ValidationUtils.requireNonNull(keys, "keys is required");

		socket.setCurvePublicKey(keys.publicKey());
		socket.setCurveSecretKey(keys.secretKey());
		socket.setCurveServerKey(keys.serverKey());
	}

	public static void open(Socket socket, String connectionMode, String endpoint) {

		ValidationUtils.requireNonNull(socket, "socket is required");

		if (BIND.equals(connectionMode)) {
			ValidationUtils.requireTrue(socket.bind(endpoint), "failed to bind to " + endpoint);
		} else {
			ValidationUtils.requireTrue(socket.connect(endpoint), "failed to connect to " + endpoint);
		}
	}

	// the envelope is optional (null)

	public static void send(Socket socket, String envelope, byte[] body) {

		ValidationUtils.requireNonNull(socket, "socket is required");

		if (ValidationUtils.isNotNull(envelope)) {
			ValidationUtils.requireTrue(socket.send(envelope.getBytes(StandardCharsets.UTF_8), ZMQ.SNDMORE), "failed to send envelope");
		}

		ValidationUtils.requireTrue(socket.send(body), "failed to send message");
	}
}
