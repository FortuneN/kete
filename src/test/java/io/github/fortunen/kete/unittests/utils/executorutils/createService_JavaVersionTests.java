package io.github.fortunen.kete.unittests.utils.executorutils;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fortunen.kete.utils.ExecutorUtils;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

public class createService_JavaVersionTests {

	@Test
	public void shouldRunTasksOnPlatformThreadsOnJava21() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService(21);

		// act

		var thread = executor.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isFalse();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldRunTasksOnPlatformThreadsOnJava23() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService(23);

		// act

		var thread = executor.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isFalse();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldRunTasksOnVirtualThreadsOnJava24() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService(24);

		// act

		var thread = executor.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isTrue();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldRunTasksOnVirtualThreadsOnJava25() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService(25);

		// act

		var thread = executor.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isTrue();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldRunTasksOnDaemonThreadsOnJava21() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService(21);

		// act

		var thread = executor.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isDaemon()).isTrue();

		// cleanup

		executor.shutdownNow();
	}

	@Test
	public void shouldNotPassInheritableThreadLocalsToTasksOnJava21() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService(21);
		var threadLocal = new InheritableThreadLocal<String>();

		threadLocal.set("submitter");

		// act

		var value = executor.submit(() -> threadLocal.get()).get();

		// assert

		assertThat(value).isNull();

		// cleanup

		threadLocal.remove();
		executor.shutdownNow();
	}

	@Test
	public void shouldRunTasksWhileOtherTasksBlockInsideSynchronizedOnJava21() throws Exception {

		// arrange

		var executor = ExecutorUtils.createService(21);
		var blockingTaskCount = Runtime.getRuntime().availableProcessors();
		var entered = new CountDownLatch(blockingTaskCount);
		var release = new CountDownLatch(1);

		for (var index = 0; index < blockingTaskCount; index++) {
			var monitor = new Object();
			executor.submit(() -> {
				synchronized (monitor) {
					entered.countDown();
					return release.await(30, TimeUnit.SECONDS);
				}
			});
		}

		entered.await(10, TimeUnit.SECONDS);

		// act

		executor.execute(release::countDown);

		var released = release.await(10, TimeUnit.SECONDS);

		// assert

		assertThat(released).isTrue();

		// cleanup

		executor.shutdownNow();
	}
}
