package io.github.fortunen.kete.unittests.destinationconfigs.zeromqdestinationconfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.zeromq.SocketType;

import io.github.fortunen.kete.destinations.zeromq.ZeroMQDestinationConfig;

public class initializeTests {

	// =========================================================================
	// Required Fields - Endpoint
	// =========================================================================

	@Test
	public void shouldThrowWhenEndpointIsMissing() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("endpoint is required");
	}

	@Test
	public void shouldThrowWhenEndpointIsEmpty() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", ""
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("endpoint is required");
	}

	@Test
	public void shouldThrowWhenEndpointIsBlank() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "   "
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("endpoint is required");
	}

	// =========================================================================
	// Socket Type
	// =========================================================================

	@Test
	public void shouldDefaultSocketTypeToPublish() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getSocketType()).isEqualTo(ZeroMQDestinationConfig.PUBLISH);
		assertThat(config.getSocketTypeValue()).isEqualTo(SocketType.PUB);
	}

	@Test
	public void shouldAcceptPushSocketType() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"socket-type", "PUSH"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getSocketType()).isEqualTo(ZeroMQDestinationConfig.PUSH);
		assertThat(config.getSocketTypeValue()).isEqualTo(SocketType.PUSH);
	}

	@Test
	public void shouldAcceptPublishSocketType() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"socket-type", "PUBLISH"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getSocketType()).isEqualTo(ZeroMQDestinationConfig.PUBLISH);
		assertThat(config.getSocketTypeValue()).isEqualTo(SocketType.PUB);
	}

	@Test
	public void shouldAcceptSocketTypeCaseInsensitively() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"socket-type", "push"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getSocketType()).isEqualTo(ZeroMQDestinationConfig.PUSH);
		assertThat(config.getSocketTypeValue()).isEqualTo(SocketType.PUSH);
	}

	@Test
	public void shouldThrowWhenSocketTypeIsInvalid() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"socket-type", "INVALID"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("socket-type must be one of : PUBLISH or PUSH");
	}

	@Test
	public void shouldTrimSocketType() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"socket-type", "  PUSH  "
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getSocketType()).isEqualTo(ZeroMQDestinationConfig.PUSH);
	}

	// =========================================================================
	// Connection Mode
	// =========================================================================

	@Test
	public void shouldDefaultConnectionModeToConnect() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionMode()).isEqualTo(ZeroMQDestinationConfig.CONNECT);
	}

	@Test
	public void shouldAcceptBindConnectionMode() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"connection-mode", "BIND"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionMode()).isEqualTo(ZeroMQDestinationConfig.BIND);
	}

	@Test
	public void shouldAcceptConnectConnectionMode() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"connection-mode", "CONNECT"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionMode()).isEqualTo(ZeroMQDestinationConfig.CONNECT);
	}

	@Test
	public void shouldAcceptConnectionModeCaseInsensitively() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"connection-mode", "bind"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionMode()).isEqualTo(ZeroMQDestinationConfig.BIND);
	}

	@Test
	public void shouldThrowWhenConnectionModeIsInvalid() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"connection-mode", "INVALID"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("connection-mode must be one of : BIND or CONNECT");
	}

	@Test
	public void shouldTrimConnectionMode() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"connection-mode", "  BIND  "
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getConnectionMode()).isEqualTo(ZeroMQDestinationConfig.BIND);
	}

	// =========================================================================
	// Linger
	// =========================================================================

	@Test
	public void shouldNotFlagSendTimeoutWhenNotConfigured() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isHasSendTimeout()).isFalse();
	}

	@Test
	public void shouldAcceptCustomSendTimeout() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"send-timeout-seconds", "5"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isHasSendTimeout()).isTrue();
		assertThat(config.getSendTimeoutSeconds()).isEqualTo(5);
	}

	@Test
	public void shouldThrowWhenSendTimeoutIsNegative() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"send-timeout-seconds", "-1"
		)));

		// act

		var thrown = catchThrowable(config::initialize);

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("send-timeout-seconds must be non-negative");
	}

	@Test
	public void shouldDefaultLingerTo1000() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getLinger()).isEqualTo(ZeroMQDestinationConfig.DEFAULT_LINGER);
	}

	@Test
	public void shouldAcceptCustomLinger() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("kind", "zeromq");
		map.put("endpoint", "tcp://localhost:5555");
		map.put("linger", 5000);
		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getLinger()).isEqualTo(5000);
	}

	@Test
	public void shouldAcceptLingerOfZero() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("kind", "zeromq");
		map.put("endpoint", "tcp://localhost:5555");
		map.put("linger", 0);
		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getLinger()).isEqualTo(0);
	}

	@Test
	public void shouldAcceptLingerOfNegativeOne() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("kind", "zeromq");
		map.put("endpoint", "tcp://localhost:5555");
		map.put("linger", -1);
		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getLinger()).isEqualTo(-1);
	}

	@Test
	public void shouldThrowWhenLingerIsLessThanNegativeOne() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("kind", "zeromq");
		map.put("endpoint", "tcp://localhost:5555");
		map.put("linger", -2);
		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("linger must be -1 or greater");
	}

	// =========================================================================
	// Successful Initialization - Full Configuration
	// =========================================================================

	@Test
	public void shouldInitializeWithMinimalConfiguration() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getEndpoint()).isEqualTo("tcp://localhost:5555");
		assertThat(config.getSocketType()).isEqualTo(ZeroMQDestinationConfig.PUBLISH);
		assertThat(config.getSocketTypeValue()).isEqualTo(SocketType.PUB);
		assertThat(config.getConnectionMode()).isEqualTo(ZeroMQDestinationConfig.CONNECT);
		assertThat(config.getLinger()).isEqualTo(ZeroMQDestinationConfig.DEFAULT_LINGER);
	}

	@Test
	public void shouldInitializeWithFullConfiguration() {

		// arrange

		var map = new HashMap<String, Object>();
		map.put("kind", "zeromq");
		map.put("endpoint", "tcp://localhost:5555");
		map.put("socket-type", "PUSH");
		map.put("connection-mode", "BIND");
		map.put("linger", 3000);
		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(map));

		// act

		config.initialize();

		// assert

		assertThat(config.getEndpoint()).isEqualTo("tcp://localhost:5555");
		assertThat(config.getSocketType()).isEqualTo(ZeroMQDestinationConfig.PUSH);
		assertThat(config.getSocketTypeValue()).isEqualTo(SocketType.PUSH);
		assertThat(config.getConnectionMode()).isEqualTo(ZeroMQDestinationConfig.BIND);
		assertThat(config.getLinger()).isEqualTo(3000);
	}

	@Test
	public void shouldTrimEndpoint() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "  tcp://localhost:5555  "
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.getEndpoint()).isEqualTo("tcp://localhost:5555");
	}

	// =========================================================================
	// Send High Water Mark
	// =========================================================================

	@Test
	public void shouldNotFlagSendHighWaterMarkWhenNotConfigured() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isHasSendHighWaterMark()).isFalse();
	}

	@Test
	public void shouldAcceptUnlimitedSendHighWaterMark() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"send-high-water-mark", 0
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isHasSendHighWaterMark()).isTrue();
		assertThat(config.getSendHighWaterMark()).isZero();
	}

	// =========================================================================
	// Envelope
	// =========================================================================

	@Test
	public void shouldThrowWhenEnvelopeIsSetForPushSocket() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"socket-type", "PUSH",
			"envelope", "keycloak"
		)));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("envelope is only valid for socket-type: PUBLISH");
	}

	// =========================================================================
	// CURVE (keys are the published test keys of libzmq's zmq_curve manual page)
	// =========================================================================

	private static final String SERVER_KEY_Z85 = "Yne@$w-vo<fVvi]a<NY6T1ed:M$fCG*[IaLV{hID";
	private static final String PUBLIC_KEY_Z85 = "rq:rM>}U?@Lns47E1%kR.o@n%FcmmsL/@{H8]yf7";
	private static final String SECRET_KEY_Z85 = "JTKVSB%%)wK0E.X)V>+}o?pNmC{O&4W4b!Ni{Lh6";

	private static final byte[] SERVER_KEY = HexFormat.of().parseHex("BB88471D65E2659B30C55A5321CEBB5AAB2B70A398645C26DCA2B2FCB43FC518");
	private static final byte[] PUBLIC_KEY = HexFormat.of().parseHex("54FCBA24E93249969316FB617C872BB0C1D1FF14800427C594CBFACF1BC2D652");
	private static final byte[] SECRET_KEY = HexFormat.of().parseHex("8E0BDD697628B91D8F245587EE95C5B04D48963F79259877B49CD9063AEAD3B7");

	@TempDir
	Path directory;

	private static ZeroMQDestinationConfig curveConfig(String loaderKind, Object serverKey, Object publicKey, Object secretKey) {

		var configMap = new HashMap<String, Object>();
		configMap.put("kind", "zeromq");
		configMap.put("endpoint", "tcp://localhost:5555");
		configMap.put("authentication-type", "curve");
		configMap.put("curve.loader.kind", loaderKind);
		configMap.put("curve.server-key", serverKey.toString());
		configMap.put("curve.public-key", publicKey.toString());
		configMap.put("curve.secret-key", secretKey.toString());

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(configMap));

		return config;
	}

	private static void assertPublishedKeys(ZeroMQDestinationConfig config) {
		assertThat(config.isCurveEnabled()).isTrue();
		assertThat(config.getCurveServerKey()).isEqualTo(SERVER_KEY);
		assertThat(config.getCurvePublicKey()).isEqualTo(PUBLIC_KEY);
		assertThat(config.getCurveSecretKey()).isEqualTo(SECRET_KEY);
	}

	@Test
	public void shouldDecodeInlineCurveKeys() {

		// arrange

		var config = curveConfig("z85-inline", SERVER_KEY_Z85, PUBLIC_KEY_Z85, SECRET_KEY_Z85);

		// act

		config.initialize();

		// assert

		assertPublishedKeys(config);
	}

	@Test
	public void shouldDecodeCurveKeysFromZ85Files() throws Exception {

		// arrange

		var serverKeyPath = Files.writeString(directory.resolve("server.key"), SERVER_KEY_Z85 + "\n");
		var publicKeyPath = Files.writeString(directory.resolve("client.key"), PUBLIC_KEY_Z85 + "\r\n");
		var secretKeyPath = Files.writeString(directory.resolve("client.key_secret"), SECRET_KEY_Z85);
		var config = curveConfig("z85-file-path", serverKeyPath, publicKeyPath, secretKeyPath);

		// act

		config.initialize();

		// assert

		assertPublishedKeys(config);
	}

	@Test
	public void shouldReadCurveKeysFromBinaryFiles() throws Exception {

		// arrange

		var serverKeyPath = Files.write(directory.resolve("server.key"), SERVER_KEY);
		var publicKeyPath = Files.write(directory.resolve("client.key"), PUBLIC_KEY);
		var secretKeyPath = Files.write(directory.resolve("client.key_secret"), SECRET_KEY);
		var config = curveConfig("binary-file-path", serverKeyPath, publicKeyPath, secretKeyPath);

		// act

		config.initialize();

		// assert

		assertPublishedKeys(config);
	}

	@Test
	public void shouldThrowWhenBinaryCurveKeyIsNot32Bytes() throws Exception {

		var goodPath = Files.write(directory.resolve("good.key"), PUBLIC_KEY);
		var shortPath = Files.write(directory.resolve("short.key"), new byte[31]);

		for (var name : List.of("server-key", "public-key", "secret-key")) {

			// arrange

			var config = curveConfig("binary-file-path", goodPath, goodPath, goodPath);
			config.getConfiguration().setProperty("curve." + name, shortPath.toString());

			// act

			var thrown = catchThrowable(() -> config.initialize());

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("curve." + name + " must be 32 bytes");
		}
	}

	@Test
	public void shouldThrowWhenZ85KeyIsNot40Characters() {

		for (var key : List.of(PUBLIC_KEY_Z85.substring(5), PUBLIC_KEY_Z85 + "00000")) {

			// arrange

			var config = curveConfig("z85-inline", SERVER_KEY_Z85, key, SECRET_KEY_Z85);

			// act

			var thrown = catchThrowable(() -> config.initialize());

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Z85-encoded key must be exactly 40 characters, got " + key.length());
		}
	}

	@Test
	public void shouldThrowWhenZ85KeyHasInvalidCharacter() {

		// arrange

		var config = curveConfig("z85-inline", SERVER_KEY_Z85, PUBLIC_KEY_Z85, SECRET_KEY_Z85.replace('!', '~'));

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Invalid Z85 character: ~");
	}

	@Test
	public void shouldThrowWhenCurveKeyIsMissing() {

		for (var loaderKind : List.of("z85-inline", "z85-file-path", "binary-file-path")) {
			for (var name : List.of("server-key", "public-key", "secret-key")) {

				// arrange

				var config = curveConfig(loaderKind, SERVER_KEY_Z85, PUBLIC_KEY_Z85, SECRET_KEY_Z85);
				config.getConfiguration().clearProperty("curve." + name);

				// act

				var thrown = catchThrowable(() -> config.initialize());

				// assert

				assertThat(thrown).as(loaderKind).isInstanceOf(IllegalStateException.class).hasMessage("curve." + name + " is required");
			}
		}
	}

	@Test
	public void shouldThrowWhenCurveLoaderKindIsUnknown() {

		// arrange

		var config = curveConfig("z85", SERVER_KEY_Z85, PUBLIC_KEY_Z85, SECRET_KEY_Z85);

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("curve.loader.kind must be one of: z85-inline, z85-file-path, binary-file-path");
	}

	@Test
	public void shouldThrowWhenAuthenticationTypeIsUnknown() {

		// arrange

		var config = curveConfig("z85-inline", SERVER_KEY_Z85, PUBLIC_KEY_Z85, SECRET_KEY_Z85);
		config.getConfiguration().setProperty("authentication-type", "plain");

		// act

		var thrown = catchThrowable(() -> config.initialize());

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("authentication-type must be one of: curve");
	}

	@Test
	public void shouldAcceptEnvelopeForPublishSocket() {

		// arrange

		var config = new ZeroMQDestinationConfig();
		config.setConfiguration(new MapConfiguration(Map.of(
			"kind", "zeromq",
			"endpoint", "tcp://localhost:5555",
			"socket-type", "publish",
			"envelope", "events.${realmLowerCase}"
		)));

		// act

		config.initialize();

		// assert

		assertThat(config.isHasEnvelope()).isTrue();
		assertThat(config.isEnvelopeTemplated()).isTrue();
		assertThat(config.getEnvelope()).isEqualTo("events.${realmLowerCase}");
	}
}
