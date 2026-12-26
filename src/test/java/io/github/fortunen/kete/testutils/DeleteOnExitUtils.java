package io.github.fortunen.kete.testutils;

import java.io.File;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import lombok.SneakyThrows;
import net.bytebuddy.agent.ByteBuddyAgent;

// Java has no public way to ask which files File.deleteOnExit() will delete, so this reads the list inside java.io

public final class DeleteOnExitUtils {

	private DeleteOnExitUtils() {}

	@SneakyThrows
	public static boolean isDeletedOnExit(Path path) {

		var javaBase = File.class.getModule();
		var testModule = DeleteOnExitUtils.class.getModule();

		ByteBuddyAgent.install().redefineModule(javaBase, Set.of(), Map.of(), Map.of("java.io", Set.of(testModule)), Set.of(), Map.of());

		var files = Class.forName("java.io.DeleteOnExitHook").getDeclaredField("files");
		files.setAccessible(true);

		return ((Set<?>) files.get(null)).contains(path.toFile().getPath());
	}
}
