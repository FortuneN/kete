package io.github.fortunen.kete.utils;

import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class ExecutorUtils {

	// from java 24 a virtual thread that blocks inside synchronized no longer pins its carrier thread (jep 491)

	private static final int FIRST_JAVA_VERSION_WITHOUT_VIRTUAL_THREAD_PINNING = 24;

	private ExecutorUtils() {}

	public static ExecutorService createService() {
		return createService(Runtime.version().feature());
	}

	public static ExecutorService createService(int javaVersion) {

		if (javaVersion >= FIRST_JAVA_VERSION_WITHOUT_VIRTUAL_THREAD_PINNING) {
			return Executors.newVirtualThreadPerTaskExecutor();
		}

		// below java 24, client libraries that block inside synchronized (kafka's client registration logging through keycloak's console handler) pin every carrier thread and stall all delivery

		return Executors.newCachedThreadPool(createPlatformThreadBuilder().factory());
	}

	public static ScheduledExecutorService createScheduler(String name) {
		return createScheduler(name, Runtime.version().feature());
	}

	public static ScheduledExecutorService createScheduler(String name, int javaVersion) {

		ValidationUtils.requireNonBlank(name, "name is required");

		if (javaVersion >= FIRST_JAVA_VERSION_WITHOUT_VIRTUAL_THREAD_PINNING) {
			return Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().name(name).factory());
		}

		return Executors.newSingleThreadScheduledExecutor(createPlatformThreadBuilder().name(name).factory());
	}

	private static Thread.Builder.OfPlatform createPlatformThreadBuilder() {

		// pooled threads outlive the task that created them, so they must not carry that task's inheritable thread locals into later deliveries

		return Thread.ofPlatform().daemon().inheritInheritableThreadLocals(false);
	}

	public static <T> void forEach(ExecutorService executor, Collection<T> items, Consumer<T> action) {

		ValidationUtils.requireNonNull(executor, "executor is required");
		ValidationUtils.requireNonNull(items, "items is required");
		ValidationUtils.requireNonNull(action, "action is required");

		var futures = items.stream()
			.map(item -> CompletableFuture.runAsync(() -> action.accept(item), executor))
			.toArray(CompletableFuture[]::new);

		CompletableFuture.allOf(futures).join();
	}

	public static <T> void forEach(ExecutorService executor, T[] items, Consumer<T> action) {

		ValidationUtils.requireNonNull(executor, "executor is required");
		ValidationUtils.requireNonNull(items, "items is required");
		ValidationUtils.requireNonNull(action, "action is required");

		forEach(executor, Arrays.asList(items), action);
	}

	public static void execute(ExecutorService executor, Runnable task) {

		ValidationUtils.requireNonNull(executor, "executor is required");
		ValidationUtils.requireNonNull(task, "task is required");

		executor.execute(task);
	}

	public static void shutdown(ExecutorService executorService, long timeoutSeconds, String context) {

		if (ValidationUtils.isNull(executorService)) {
			return;
		}

		try {

			executorService.shutdown();

			if (!executorService.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
				// in-flight event forwarding may be abandoned at this point; make it visible
				log.warn(context + " did not terminate gracefully within " + timeoutSeconds + " seconds, forcing shutdown");
				executorService.shutdownNow();
			}

		} catch (InterruptedException exception) {

			log.debug("Interrupted while waiting for " + context + " to terminate", exception);

			try {
				executorService.shutdownNow();
			} catch (Exception shutdownException) {
				log.debug("Failed to force shutdown " + context, shutdownException);
			}

			try {
				Thread.currentThread().interrupt();
			} catch (SecurityException securityException) {
				log.debug("Failed to interrupt current thread", securityException);
			}

		} catch (Exception exception) {
			log.debug("Failed to shutdown " + context, exception);
		}
	}

	public static void shutdown(ExecutorService executorService, String context) {

		if (ValidationUtils.isNull(executorService)) {
			return;
		}

		shutdown(executorService, 30, context);
	}
}
