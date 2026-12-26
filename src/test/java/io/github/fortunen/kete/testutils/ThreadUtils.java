package io.github.fortunen.kete.testutils;

import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.function.IntPredicate;

import lombok.SneakyThrows;

public final class ThreadUtils {

	private static final int THREADS = 16;
	private static final int REPETITIONS = 500;

	private ThreadUtils() {}

	// Keycloak's threads share one serializer and one matcher: runs the check on many threads at the same moment and counts the wrong answers

	@SneakyThrows
	public static int countWrongAnswers(IntPredicate check) {

		var barrier = new CyclicBarrier(THREADS);
		var tasks = new ArrayList<Callable<Integer>>();

		for (var thread = 0; thread < THREADS; thread++) {

			var offset = thread;

			tasks.add(() -> {

				barrier.await();

				var wrong = 0;

				for (var repetition = 0; repetition < REPETITIONS; repetition++) {
					if (!check.test(offset + repetition)) {
						wrong++;
					}
				}

				return wrong;
			});
		}

		try (var executor = Executors.newFixedThreadPool(THREADS)) {

			var wrong = 0;

			for (var result : executor.invokeAll(tasks)) {
				wrong += result.get();
			}

			return wrong;
		}
	}
}
