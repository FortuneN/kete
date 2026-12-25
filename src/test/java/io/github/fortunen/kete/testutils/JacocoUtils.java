package io.github.fortunen.kete.testutils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

// JaCoCo identifies a class by a checksum of its bytes. The classes in the shaded jar differ from target/classes only in the
// names of the relocated libraries, so their execution data is valid for target/classes once it carries the checksums of those.

public final class JacocoUtils {

	private static final byte HEADER_BLOCK = 0x01;
	private static final byte SESSION_BLOCK = 0x10;
	private static final byte EXECUTION_DATA_BLOCK = 0x11;

	private static final String AGENT_ARGUMENT = "-javaagent:";
	private static final long CHECKSUM_POLYNOMIAL = 0xd800000000000000L;

	private JacocoUtils() {}

	// the agent of this JVM, so that containers are measured exactly when the tests are

	public static Optional<Path> findAgent() {
		return ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
			.filter(argument -> argument.startsWith(AGENT_ARGUMENT) && argument.contains("org.jacoco.agent"))
			.map(argument -> Path.of(argument.substring(AGENT_ARGUMENT.length(), argument.indexOf(".jar=") + ".jar".length())))
			.findFirst();
	}

	public static byte[] mapToClasses(byte[] executionData, Path classes) {

		var mapped = new ByteArrayOutputStream();

		try (var input = new DataInputStream(new ByteArrayInputStream(executionData)); var output = new DataOutputStream(mapped)) {

			while (input.available() > 0) {

				var block = input.readByte();

				output.writeByte(block);

				switch (block) {
					case HEADER_BLOCK -> output.writeInt(input.readInt());
					case SESSION_BLOCK -> {
						output.writeUTF(input.readUTF());
						output.writeLong(input.readLong());
						output.writeLong(input.readLong());
					}
					case EXECUTION_DATA_BLOCK -> {
						var checksum = input.readLong();
						var className = input.readUTF();
						var classFile = classes.resolve(className + ".class");
						output.writeLong(Files.exists(classFile) ? checksum(Files.readAllBytes(classFile)) : checksum);
						output.writeUTF(className);
						copyProbes(input, output);
					}
					default -> throw new IOException("unknown block type " + block);
				}
			}

		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}

		return mapped.toByteArray();
	}

	// the number of probes in groups of 7 bits, lowest first, then one bit per probe

	private static void copyProbes(DataInputStream input, DataOutputStream output) throws IOException {

		var probes = 0;
		var shift = 0;
		int group;

		do {
			group = input.readUnsignedByte();
			output.writeByte(group);
			probes |= (group & 0x7F) << shift;
			shift += 7;
		} while ((group & 0x80) != 0);

		output.write(input.readNBytes((probes + 7) / 8));
	}

	private static long checksum(byte[] classFile) {

		var checksum = 0L;

		for (var value : classFile) {

			var remainder = (checksum ^ value) & 0xFF;

			for (var bit = 0; bit < 8; bit++) {
				remainder = (remainder & 1) == 1 ? (remainder >>> 1) ^ CHECKSUM_POLYNOMIAL : remainder >>> 1;
			}

			checksum = (checksum >>> 8) ^ remainder;
		}

		return checksum;
	}
}
