package io.github.fortunen.kete.unittests.utils.executorutils;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fortunen.kete.utils.ExecutorUtils;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

public class createServiceTests {

	@Test
	public void shouldReturnNonNullExecutorService() {

		// act

		var executor = ExecutorUtils.createService();

		// assert

		assertThat(executor).isNotNull();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldReturnExecutorThatIsNotShutdown() {

		// act

		var executor = ExecutorUtils.createService();

		// assert

		assertThat(executor.isShutdown()).isFalse();
		assertThat(executor.isTerminated()).isFalse();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldReturnExecutorThatCanExecuteTasks() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService();
		var taskExecuted = new AtomicBoolean(false);

		// act

		executor.submit(() -> taskExecuted.set(true)).get();

		// assert

		assertThat(taskExecuted.get()).isTrue();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldUseVirtualThreadsOnlyWhenTheRunningJavaIs24OrLater() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService();
		var expected = Runtime.version().feature() >= 24;

		// act

		var thread = executor.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isEqualTo(expected);

		// cleanup

		executor.shutdownNow();
	}
}
