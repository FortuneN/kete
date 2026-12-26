package io.github.fortunen.kete.unittests.utils.validationutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import io.github.fortunen.kete.utils.ValidationUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class tryClose_ObjectTests {

	private final List<LogRecord> logRecords = new CopyOnWriteArrayList<>();
	private final Logger logger = Logger.getLogger(ValidationUtils.class.getName());
	private final Handler logHandler = new Handler() {

		@Override
		public void publish(LogRecord logRecord) {
			logRecords.add(logRecord);
		}

		@Override
		public void flush() {}

		@Override
		public void close() {}
	};

	@BeforeEach
	public void setUp() throws Exception {

		// the close method of a class is looked up once and then cached for the whole JVM

		var cache = ValidationUtils.class.getDeclaredField("CLOSE_METHOD_CACHE");
		cache.setAccessible(true);
		((Map<?, ?>) cache.get(null)).clear();
		logger.addHandler(logHandler);
	}

	@AfterEach
	public void tearDown() {
		logger.removeHandler(logHandler);
	}

	@Test
	public void shouldCloseObjectWithCloseMethod() {

		// arrange

		var closed = new boolean[]{false};
		var resource = new Object() {
			@SuppressWarnings("unused")
			public void close() {
				closed[0] = true;
			}
		};

		// act

		ValidationUtils.tryClose(resource, "testResource");

		// assert

		assertThat(closed[0]).isTrue();
	}

	@Test
	public void shouldNotThrowWhenResourceIsNull() {

		// arrange

		Object resource = null;

		// act & assert

		assertThatCode(() -> {
			ValidationUtils.tryClose(resource, "nullResource");
		}).doesNotThrowAnyException();
	}

	@Test
	public void shouldNotThrowWhenObjectHasNoCloseMethod() {

		// arrange

		var resource = new Object();

		// act & assert

		assertThatCode(() -> {
			ValidationUtils.tryClose(resource, "noCloseResource");
		}).doesNotThrowAnyException();
	}

	@Test
	public void shouldNotThrowWhenCloseMethodThrowsException() {

		// arrange

		var resource = new Object() {
			@SuppressWarnings("unused")
			public void close() {
				throw new RuntimeException("Close failed");
			}
		};

		// act & assert

		assertThatCode(() -> {
			ValidationUtils.tryClose(resource, "failingResource");
		}).doesNotThrowAnyException();
	}

	@Test
	public void shouldHandleStringAsResource() {

		// arrange

		var resource = "test string";

		// act & assert

		assertThatCode(() -> {
			ValidationUtils.tryClose(resource, "stringResource");
		}).doesNotThrowAnyException();
	}

	@Test
	public void shouldWarnWhenCloseMethodIsNotAccessible() {

		// arrange

		var resource = (Object) Stream.of("event");

		// act

		ValidationUtils.tryClose(resource, "testResource");

		// assert

		assertThat(logRecords).singleElement().satisfies(logRecord -> {
			assertThat(logRecord.getMessage()).isEqualTo("Failed to close testResource");
			assertThat(logRecord.getThrown()).isInstanceOf(IllegalAccessException.class);
		});
	}
}
