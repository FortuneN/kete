package io.github.fortunen.kete.unittests.utils.zeromqutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.zeromq.ZMQ;

import io.github.fortunen.kete.utils.ZeroMQUtils;

public class loadCurveKeysTests {

	private static final byte[] SERVER_KEY = createKey(32, 1);
	private static final byte[] PUBLIC_KEY = createKey(32, 2);
	private static final byte[] SECRET_KEY = createKey(32, 3);
	private static final String[] NAMES = { "server-key", "public-key", "secret-key" };

	@TempDir
	private Path directory;

	private static byte[] createKey(int length, int content) {

		var key = new byte[length];

		Arrays.fill(key, (byte) content);

		return key;
	}

	private String write(String name, byte[] content) throws Exception {
		return Files.write(directory.resolve(name), content).toString();
	}

	private String write(String name, String content) throws Exception {
		return Files.writeString(directory.resolve(name), content).toString();
	}

	private static Map<String, Object> createValues(String kind, String serverKey, String publicKey, String secretKey) {
		return new HashMap<>(Map.of("loader.kind", kind, "server-key", serverKey, "public-key", publicKey, "secret-key", secretKey));
	}

	private static ZeroMQUtils.CurveKeys load(Map<String, Object> values) {
		return ZeroMQUtils.loadCurveKeys(new MapConfiguration(values));
	}

	private static void assertKeys(ZeroMQUtils.CurveKeys keys) {
		assertThat(keys.serverKey()).containsExactly(SERVER_KEY);
		assertThat(keys.publicKey()).containsExactly(PUBLIC_KEY);
		assertThat(keys.secretKey()).containsExactly(SECRET_KEY);
	}

	@Test
	public void shouldLoadInlineKeys() {

		// arrange

		var values = createValues(" z85-inline ", " " + ZMQ.Curve.z85Encode(SERVER_KEY) + " ", ZMQ.Curve.z85Encode(PUBLIC_KEY) + "\n", "\t" + ZMQ.Curve.z85Encode(SECRET_KEY));

		// act

		var keys = load(values);

		// assert

		assertKeys(keys);
	}

	@Test
	public void shouldLoadZ85KeysFromFiles() throws Exception {

		// arrange

		var values = createValues("z85-file-path",
			write("server key.txt", ZMQ.Curve.z85Encode(SERVER_KEY)),
			write("public.txt", ZMQ.Curve.z85Encode(PUBLIC_KEY) + "\r\n"),
			write("secret.txt", "\n " + ZMQ.Curve.z85Encode(SECRET_KEY) + " \n"));

		// act

		var keys = load(values);

		// assert

		assertKeys(keys);
	}

	@Test
	public void shouldLoadBinaryKeysFromFiles() throws Exception {

		// arrange

		var values = createValues("binary-file-path", write("server.key", SERVER_KEY), write("public.key", PUBLIC_KEY), write("secret.key", SECRET_KEY));

		// act

		var keys = load(values);

		// assert

		assertKeys(keys);
	}

	@Test
	public void shouldNameTheBinaryKeyOfTheWrongLength() throws Exception {

		for (var length : new int[] { 0, 31, 33, 40 }) {

			for (var name : NAMES) {

				// arrange

				var values = createValues("binary-file-path", write("server.key", SERVER_KEY), write("public.key", PUBLIC_KEY), write("secret.key", SECRET_KEY));
				values.put(name, write("wrong.key", createKey(length, 4)));

				// act

				var thrown = catchThrowable(() -> load(values));

				// assert

				assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("curve." + name + " must be 32 bytes");
			}
		}
	}

	@Test
	public void shouldNameTheMissingKey() {

		for (var kind : new String[] { "z85-inline", "z85-file-path", "binary-file-path" }) {

			for (var name : NAMES) {

				// arrange

				var withoutKey = createValues(kind, "a", "b", "c");
				var withBlankKey = createValues(kind, "a", "b", "c");
				withoutKey.remove(name);
				withBlankKey.put(name, " ");

				// act

				var thrownWithout = catchThrowable(() -> load(withoutKey));
				var thrownWithBlank = catchThrowable(() -> load(withBlankKey));

				// assert

				assertThat(thrownWithout).isInstanceOf(IllegalStateException.class).hasMessage("curve." + name + " is required");
				assertThat(thrownWithBlank).isInstanceOf(IllegalStateException.class).hasMessage("curve." + name + " is required");
			}
		}
	}

	@Test
	public void shouldRequireTheLoaderKind() {

		// act

		var missing = catchThrowable(() -> load(Map.of("server-key", "a")));
		var blank = catchThrowable(() -> load(Map.of("loader.kind", " ")));

		// assert

		assertThat(missing).isInstanceOf(IllegalStateException.class).hasMessage("curve.loader.kind is required when authentication-type is 'curve'");
		assertThat(blank).isInstanceOf(IllegalStateException.class).hasMessage("curve.loader.kind is required when authentication-type is 'curve'");
	}

	@Test
	public void shouldRejectAnyOtherLoaderKind() {

		for (var kind : new String[] { "z85", "Z85-INLINE", "file", "${kind}" }) {

			// act

			var thrown = catchThrowable(() -> load(createValues(kind, "a", "b", "c")));

			// assert

			assertThat(thrown).as(kind).isInstanceOf(IllegalStateException.class).hasMessage("curve.loader.kind must be one of: z85-inline, z85-file-path, binary-file-path");
		}
	}

	@Test
	public void shouldPassOnWhyAKeyCannotBeDecoded() throws Exception {

		// arrange

		var key = ZMQ.Curve.z85Encode(PUBLIC_KEY);

		// act

		var inline = catchThrowable(() -> load(createValues("z85-inline", key, key.substring(1), key)));
		var empty = write("empty.txt", " \n");
		var file = catchThrowable(() -> load(createValues("z85-file-path", empty, empty, empty)));

		// assert

		assertThat(inline).isInstanceOf(IllegalStateException.class).hasMessage("Z85-encoded key must be exactly 40 characters, got 39");
		assertThat(file).isInstanceOf(IllegalStateException.class).hasMessage("Z85-encoded key must be exactly 40 characters, got 0");
	}

	@Test
	public void shouldNameTheFileThatDoesNotExist() {

		for (var kind : new String[] { "z85-file-path", "binary-file-path" }) {

			// arrange

			var path = directory.resolve("missing.key").toString();

			// act

			var thrown = catchThrowable(() -> load(createValues(kind, path, path, path)));

			// assert

			assertThat(thrown).isInstanceOf(NoSuchFileException.class).hasMessageContaining("missing.key");
		}
	}

	@Test
	public void shouldThrowWhenCurveConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> ZeroMQUtils.loadCurveKeys(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("curveConfiguration is required");
	}
}
