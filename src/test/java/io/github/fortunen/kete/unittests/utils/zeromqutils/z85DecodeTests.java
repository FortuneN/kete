package io.github.fortunen.kete.unittests.utils.zeromqutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.zeromq.ZMQ;

import io.github.fortunen.kete.utils.ZeroMQUtils;

public class z85DecodeTests {

	@Test
	public void shouldDecodeTheKeyOfTheSpecification() {

		// act

		var decoded = ZeroMQUtils.z85Decode("JTKVSB%%)wK0E.X)V>+}o?pNmC{O&4W4b!Ni{Lh6");

		// assert - the client key in RFC 32 of ZeroMQ

		assertThat(HexFormat.of().formatHex(decoded)).isEqualTo("8e0bdd697628b91d8f245587ee95c5b04d48963f79259877b49cd9063aead3b7");
	}

	@Test
	public void shouldDecodeTheLowestAndTheHighestKey() {

		// arrange

		var highest = new byte[32];
		Arrays.fill(highest, (byte) 0xFF);

		// act

		var decodedLowest = ZeroMQUtils.z85Decode("0".repeat(40));
		var decodedHighest = ZeroMQUtils.z85Decode("%nSc0".repeat(8));

		// assert

		assertThat(decodedLowest).containsExactly(new byte[32]);
		assertThat(decodedHighest).containsExactly(highest);
	}

	@Test
	public void shouldUndoTheEncodingOfTheLibrary() {

		// arrange - every character of the alphabet appears in the 1000 keys

		var random = new Random(85);

		for (var i = 0; i < 1000; i++) {

			var key = new byte[32];
			random.nextBytes(key);

			// act

			var decoded = ZeroMQUtils.z85Decode(ZMQ.Curve.z85Encode(key));

			// assert

			assertThat(decoded).containsExactly(key);
		}
	}

	@Test
	public void shouldNameACharacterThatZ85DoesNotHave() {

		for (var character : new char[] { ' ', '"', '\'', ',', ';', '\\', '_', '`', '|', '~', '\n', '\u00F6', '\u0660' }) {

			for (var position : new int[] { 0, 4, 5, 39 }) {

				// arrange

				var encoded = new StringBuilder("0".repeat(40));
				encoded.setCharAt(position, character);

				// act

				var thrown = catchThrowable(() -> ZeroMQUtils.z85Decode(encoded.toString()));

				// assert

				assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Invalid Z85 character: " + character);
			}
		}
	}

	@Test
	public void shouldRequireFortyCharacters() {

		for (var length : new int[] { 0, 35, 39, 41, 45, 80 }) {

			// act

			var thrown = catchThrowable(() -> ZeroMQUtils.z85Decode("0".repeat(length)));

			// assert

			assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Z85-encoded key must be exactly 40 characters, got " + length);
		}
	}

	@Test
	public void shouldThrowWhenEncodedNull() {

		// act

		var thrown = catchThrowable(() -> ZeroMQUtils.z85Decode(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("encoded is required");
	}
}
