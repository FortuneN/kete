package io.github.fortunen.kete.integrationtests.sqlserverservicebrokerdestination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Duration;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.commons.configuration2.MapConfiguration;
import org.apache.commons.pool2.impl.GenericObjectPool;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.awaitility.core.ConditionTimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.Destination;
import io.github.fortunen.kete.DestinationPooledObjectFactory;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.testutils.PortUtils;
import io.github.fortunen.kete.testutils.SqlserverTestContainer;
import io.github.fortunen.kete.utils.DestinationUtils;

// Broker-outage resilience: while the broker is down the destination must report
// unhealthy (so the pool stops serving it), and once the broker returns publishing
// must resume without restarting anything - either via the client's own reconnect
// or via the pool culling the dead instance and creating a fresh one.

public class isHealthyTests {

	private SqlserverTestContainer broker;
	private GenericObjectPool<Destination<?>> pool;

	@AfterEach
	void cleanUp() {

		if (pool != null) {
			try { pool.close(); } catch (Exception exception) { /* ignore */ }
			pool = null;
		}

		if (broker != null) {
			try { broker.stop(); } catch (Exception exception) { /* ignore */ }
			broker = null;
		}
	}

	private void startBroker(int hostPort) throws SQLException {
		broker = new SqlserverTestContainer().withFixedHostPort(hostPort);
		broker.start();
		broker.awaitReady();
		broker.createServices("test-service");
	}

	private GenericObjectPool<Destination<?>> createPool(int hostPort) {

		var map = new HashMap<String, Object>();
		map.put("kind", "sqlserver-service-broker");
		map.put("host", "127.0.0.1");
		map.put("port", hostPort);
		map.put("database", SqlserverTestContainer.DATABASE);
		map.put("username", SqlserverTestContainer.USERNAME);
		map.put("password", SqlserverTestContainer.PASSWORD);
		map.put("from-service", SqlserverTestContainer.FROM_SERVICE);
		map.put("to-service", "test-service");

		var destinationConfig = DestinationUtils.createDestinationConfig(new MapConfiguration(map));
		destinationConfig.initialize();

		var factory = new DestinationPooledObjectFactory();
		factory.setDestinationConfig(destinationConfig);

		var poolConfig = new GenericObjectPoolConfig<Destination<?>>();
		poolConfig.setMaxTotal(2);
		poolConfig.setTestOnBorrow(true);

		return new GenericObjectPool<>(factory, poolConfig);
	}

	private static EventMessage createLoginMessage(String eventId) {
		return new EventMessage("test-realm", eventId, "{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8), "LOGIN", "application/json", null, Constants.EVENT, null, null);
	}

	private Destination<?> awaitSuccessfulSend(String eventIdPrefix, Duration timeout) {

		var attempt = new AtomicInteger();
		var lastUsed = new AtomicReference<Destination<?>>();
		var lastError = new AtomicReference<Exception>();

		try {
			await().atMost(timeout).pollInterval(Duration.ofSeconds(2)).until(() -> {
			Destination<?> destination = null;
			try {
				destination = pool.borrowObject();
				destination.send(createLoginMessage(eventIdPrefix + "-" + attempt.incrementAndGet()));
				pool.returnObject(destination);
				lastUsed.set(destination);
				return true;
			} catch (Exception exception) {
				lastError.set(exception);
				if (destination != null) {
					try { pool.invalidateObject(destination); } catch (Exception ignored) { }
				}
				return false;
			}
			});
		} catch (ConditionTimeoutException timeoutException) {
			throw new AssertionError("no successful send within " + timeout + "; last error: " + lastError.get(), lastError.get());
		}

		return lastUsed.get();
	}

	@Test
	public void shouldReportUnhealthyDuringBrokerOutageAndResumeAfterRestart() throws Exception {

		// arrange - broker on a fixed host port so clients can reconnect after restart

		var hostPort = PortUtils.findFreePort();

		startBroker(hostPort);
		pool = createPool(hostPort);

		var first = awaitSuccessfulSend("evt-baseline", Duration.ofMinutes(2));

		assertThat(first.isHealthy()).isTrue();

		// act - kill the broker; the idle instance must report unhealthy

		broker.stop();
		broker = null;

		await().atMost(Duration.ofMinutes(2)).pollInterval(Duration.ofSeconds(1)).until(() -> !first.isHealthy());

		startBroker(hostPort);

		// assert - publishing resumes: the pool replaces the instance

		awaitSuccessfulSend("evt-resumed", Duration.ofMinutes(2));
	}
}
