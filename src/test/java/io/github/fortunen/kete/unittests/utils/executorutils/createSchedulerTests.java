package io.github.fortunen.kete.unittests.utils.executorutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.utils.ExecutorUtils;
import org.junit.jupiter.api.Test;

public class createSchedulerTests {

	@Test
	public void shouldRunTasksOnThreadWithTheGivenName() throws Exception {

		// arrange

		var scheduler = ExecutorUtils.createScheduler("test-scheduler");

		// act

		var thread = scheduler.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.getName()).isEqualTo("test-scheduler");

		// cleanup

		scheduler.shutdownNow();
	}

	@Test
	public void shouldUseVirtualThreadsOnlyWhenTheRunningJavaIs24OrLater() throws Exception {

		// arrange

		var scheduler = ExecutorUtils.createScheduler("test-scheduler");
		var expected = Runtime.version().feature() >= 24;

		// act

		var thread = scheduler.submit(() -> Thread.currentThread()).get();

		// assert

		assertThat(thread.isVirtual()).isEqualTo(expected);

		// cleanup

		scheduler.shutdownNow();
	}

	@Test
	public void shouldThrowWhenNameIsNull() {

		// act

		var thrown = catchThrowable(() -> ExecutorUtils.createScheduler(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}

	@Test
	public void shouldThrowWhenNameIsBlank() {

		// act

		var thrown = catchThrowable(() -> ExecutorUtils.createScheduler("   "));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("name is required");
	}
}
