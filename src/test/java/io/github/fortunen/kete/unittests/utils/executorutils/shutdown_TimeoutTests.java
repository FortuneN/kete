package io.github.fortunen.kete.unittests.utils.executorutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.fortunen.kete.utils.ExecutorUtils;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

public class shutdown_TimeoutTests {

	@Test
	public void shouldNotThrowWhenExecutorServiceIsNull() {

		// act & assert

		assertThatCode(() -> ExecutorUtils.shutdown(null, 5, "test"))
			.doesNotThrowAnyException();
	}

	@Test
	public void shouldShutdownExecutorService() {

		// arrange

		ExecutorService executor = ExecutorUtils.createService();

		// act

		ExecutorUtils.shutdown(executor, 5, "test executor");

		// assert

		assertThat(executor.isShutdown()).isTrue();
	}

	@Test
	public void shouldTerminateExecutorService() throws Exception {

		// arrange

		ExecutorService executor = ExecutorUtils.createService();

		// act

		ExecutorUtils.shutdown(executor, 5, "test executor");

		// assert

		assertThat(executor.isTerminated()).isTrue();
	}

	@Test
	public void shouldHandleAlreadyShutdownExecutor() {

		// arrange

		ExecutorService executor = ExecutorUtils.createService();
		executor.shutdownNow();

		// act & assert

		assertThatCode(() -> ExecutorUtils.shutdown(executor, 5, "already shutdown"))
			.doesNotThrowAnyException();
	}

	@Test
	public void shouldForceShutdownWhenTasksOutliveTheGracePeriod() throws Exception {

		// arrange

		ExecutorService executor = ExecutorUtils.createService();
		var interrupted = new AtomicBoolean(false);
		var started = new CountDownLatch(1);
		var blocker = new CountDownLatch(1);

		executor.submit(() -> {
			started.countDown();
			try {
				blocker.await();
			} catch (InterruptedException e) {
				interrupted.set(true);
			}
		});

		started.await(5, TimeUnit.SECONDS);

		// act

		ExecutorUtils.shutdown(executor, 1, "blocked executor");

		// assert

		assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
		assertThat(interrupted).isTrue();
	}

	@Test
	public void shouldWaitForRunningTasksToComplete() throws Exception {

		// arrange

		ExecutorService executor = ExecutorUtils.createService();
		var taskCompleted = new AtomicBoolean(false);

		executor.submit(() -> {
			try {
				Thread.sleep(100);
				taskCompleted.set(true);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});

		// act

		ExecutorUtils.shutdown(executor, 5, "test executor");

		// assert

		assertThat(executor.isTerminated()).isTrue();
	}

	@Test
	public void shouldForceShutdownAndStayInterruptedWhenInterruptedWhileWaiting() {

		// arrange

		ExecutorService executor = ExecutorUtils.createService();

		executor.submit(() -> new CountDownLatch(1).await(5, TimeUnit.SECONDS));

		// act

		Thread.currentThread().interrupt();
		ExecutorUtils.shutdown(executor, 5, "interrupted executor");
		var interrupted = Thread.interrupted();

		// assert

		assertThat(interrupted).isTrue();
		assertThat(executor.isShutdown()).isTrue();
	}

	@Test
	public void shouldStayInterruptedWhenForcingTheShutdownFails() throws Exception {

		// arrange

		var executor = mock(ExecutorService.class);
		when(executor.awaitTermination(5, TimeUnit.SECONDS)).thenThrow(new InterruptedException());
		when(executor.shutdownNow()).thenThrow(new IllegalStateException("not allowed"));

		// act

		ExecutorUtils.shutdown(executor, 5, "test");
		var interrupted = Thread.interrupted();

		// assert

		assertThat(interrupted).isTrue();
		verify(executor).shutdownNow();
	}

	@Test
	public void shouldNotThrowWhenTheShutdownIsRefused() {

		// arrange

		var executor = mock(ExecutorService.class);
		doThrow(new SecurityException("not allowed")).when(executor).shutdown();

		// act & assert

		assertThatCode(() -> ExecutorUtils.shutdown(executor, 5, "test")).doesNotThrowAnyException();
	}
}
