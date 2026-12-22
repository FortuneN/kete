package io.github.fortunen.kete.unittests.utils.executorutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.utils.ExecutorUtils;
import org.junit.jupiter.api.Test;

public class createScheduler_JavaVersionTests {

	@Test
	public void shouldRunTasksOnNamedPlatformDaemonThreadOnJava21() throws Exception {

		// arrange

		var scheduler = ExecutorUtils.createScheduler("test-scheduler", 21);

		// act

		var thread = scheduler.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isFalse();
		assertThat(thread.isDaemon()).isTrue();
		assertThat(thread.getName()).isEqualTo("test-scheduler");

		// cleanup

		scheduler.shutdownNow();
	}

	@Test
	public void shouldRunTasksOnNamedPlatformDaemonThreadOnJava23() throws Exception {

		// arrange

		var scheduler = ExecutorUtils.createScheduler("test-scheduler", 23);

		// act

		var thread = scheduler.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isFalse();
		assertThat(thread.isDaemon()).isTrue();
		assertThat(thread.getName()).isEqualTo("test-scheduler");

		// cleanup

		scheduler.shutdownNow();
	}

	@Test
	public void shouldRunTasksOnNamedVirtualThreadOnJava24() throws Exception {

		// arrange

		var scheduler = ExecutorUtils.createScheduler("test-scheduler", 24);

		// act

		var thread = scheduler.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isTrue();
		assertThat(thread.getName()).isEqualTo("test-scheduler");

		// cleanup

		scheduler.shutdownNow();
	}

	@Test
	public void shouldNotPassInheritableThreadLocalsToTasksOnJava21() throws Exception {

		// arrange

		var threadLocal = new InheritableThreadLocal<String>();

		threadLocal.set("creator");

		var scheduler = ExecutorUtils.createScheduler("test-scheduler", 21);

		// act

		var value = scheduler.submit(() -> threadLocal.get()).get();

		// assert

		assertThat(value).isNull();

		// cleanup

		threadLocal.remove();
		scheduler.shutdownNow();
	}

	@Test
	public void shouldThrowWhenNameIsNull() {

		// act

		var thrown = catchThrowable(() -> ExecutorUtils.createScheduler(null, 21));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}

	@Test
	public void shouldThrowWhenNameIsEmpty() {

		// act

		var thrown = catchThrowable(() -> ExecutorUtils.createScheduler("", 21));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}

	@Test
	public void shouldThrowWhenNameIsBlank() {

		// act

		var thrown = catchThrowable(() -> ExecutorUtils.createScheduler("   ", 21));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}
}
