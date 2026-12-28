package io.github.fortunen.kete.integrationtests.stompdestination;

import static org.awaitility.Awaitility.await;

import java.net.Socket;
import java.time.Duration;
import java.util.HashMap;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.SSLSocketFactory;

import org.apache.activemq.transport.stomp.StompConnection;
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

import io.github.fortunen.kete.Constants;
import io.github.fortunen.kete.EventMessage;
import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.destinations.stomp.StompDestination;
import io.github.fortunen.kete.destinations.stomp.StompDestinationConfig;

public class TestBase {

	protected static final byte[] EMPTY_BYTES = new byte[0];
	protected static final String USERNAME = "admin";
	protected static final String PASSWORD = "admin";
	protected static final int STOMP_PORT = 61613;
	protected static final int STOMPS_PORT = 61614;

	protected GenericContainer<?> container;
	protected StompDestination destination;
	protected StompDestinationConfig config;

	@BeforeEach
	void setUp() {
		destination = new StompDestination();
		config = new StompDestinationConfig();
	}

	@AfterEach
	void tearDown() throws Exception {
		cleanUpContainer();
		if (destination != null) {
			try {
				destination.close();
			} catch (Exception e) {
				// ignore
			}
		}
	}

	protected void configureDestination(MapConfiguration mapConfig) {
		mapConfig.setProperty(Constants.KIND, "stomp");
		config.setConfiguration(mapConfig);
		config.initialize();
		destination.setConfig(config);
	}

	@SuppressWarnings("resource")
	protected GenericContainer<?> startActiveMq() throws Exception {

		cleanUpContainer();

		container = new GenericContainer<>(DockerImageName.parse("apache/activemq-classic:6.1.6"))
			.withExposedPorts(STOMP_PORT, 61616);

		container.start();

		waitForStompReady();

		return container;
	}

	// decodes the headers as STOMP wants it, without mercy: it drops a plain colon and refuses an unknown escape sequence

	@SuppressWarnings("resource")
	protected GenericContainer<?> startArtemis() throws Exception {

		cleanUpContainer();

		container = new GenericContainer<>(DockerImageName.parse("apache/activemq-artemis:2.40.0-alpine"))
			.withExposedPorts(STOMP_PORT)
			.withEnv("ARTEMIS_USER", USERNAME)
			.withEnv("ARTEMIS_PASSWORD", PASSWORD);

		container.start();

		waitForStompReady(USERNAME, PASSWORD);

		return container;
	}

	protected void startWithServerOnlyTLS(TlsMaterial tls) throws Exception {
		startActiveMqWithTls(tls, false);
	}

	protected void startWithClientAndServerTLS(TlsMaterial tls) throws Exception {
		startActiveMqWithTls(tls, true);
	}

	@SuppressWarnings("resource")
	private void startActiveMqWithTls(TlsMaterial tls, boolean requireClientAuth) throws Exception {

		cleanUpContainer();

		if (tls == null) {
			throw new IllegalArgumentException("TLS material cannot be null");
		}

		if (!tls.isEnabled()) {
			throw new IllegalArgumentException("TLS must be enabled");
		}

		// Create ActiveMQ XML config with STOMP+SSL connector
		var activeMqXml = createActiveMqXml(tls.getKeyStorePassword(), tls.getTrustStorePassword(), requireClientAuth);
		var keyStoreBytes = tls.getServerKeyStoreBytes();
		var trustStoreBytes = tls.getTrustStoreBytes();

		container = new GenericContainer<>(DockerImageName.parse("apache/activemq-classic:6.1.6"))
			.withExposedPorts(STOMP_PORT, STOMPS_PORT, 61616)
			.withCopyToContainer(Transferable.of(activeMqXml, 0777), "/opt/apache-activemq/conf/activemq.xml")
			.withCopyToContainer(Transferable.of(keyStoreBytes, 0777), "/opt/apache-activemq/conf/keystore.jks")
			.withCopyToContainer(Transferable.of(trustStoreBytes, 0777), "/opt/apache-activemq/conf/truststore.jks");

		container.start();

		waitForStompReady();
		waitForStompsReady();
	}

	private String createActiveMqXml(String keyStorePassword, String trustStorePassword, boolean needClientAuth) {
		return """
			<?xml version="1.0" encoding="UTF-8"?>
			<beans xmlns="http://www.springframework.org/schema/beans"
			       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
			       xsi:schemaLocation="http://www.springframework.org/schema/beans
			                           http://www.springframework.org/schema/beans/spring-beans.xsd
			                           http://activemq.apache.org/schema/core
			                           http://activemq.apache.org/schema/core/activemq-core.xsd">

			    <bean class="org.springframework.beans.factory.config.PropertyPlaceholderConfigurer">
			        <property name="locations">
			            <value>file:${activemq.conf}/credentials.properties</value>
			        </property>
			    </bean>

			    <broker xmlns="http://activemq.apache.org/schema/core" brokerName="localhost" dataDirectory="${activemq.data}">

			        <destinationPolicy>
			            <policyMap>
			                <policyEntries>
			                    <policyEntry topic=">" />
			                    <policyEntry queue=">" />
			                </policyEntries>
			            </policyMap>
			        </destinationPolicy>

			        <managementContext>
			            <managementContext createConnector="false"/>
			        </managementContext>

			        <persistenceAdapter>
			            <kahaDB directory="${activemq.data}/kahadb"/>
			        </persistenceAdapter>

			        <sslContext>
			            <sslContext keyStore="file:${activemq.conf}/keystore.jks"
			                        keyStorePassword="%s"
			                        trustStore="file:${activemq.conf}/truststore.jks"
			                        trustStorePassword="%s"/>
			        </sslContext>

			        <transportConnectors>
			            <transportConnector name="openwire" uri="tcp://0.0.0.0:61616"/>
			            <transportConnector name="stomp" uri="stomp://0.0.0.0:%d"/>
			            <transportConnector name="stomp+ssl" uri="stomp+ssl://0.0.0.0:%d?transport.needClientAuth=%s"/>
			        </transportConnectors>

			    </broker>

			</beans>
			""".formatted(keyStorePassword, trustStorePassword, STOMP_PORT, STOMPS_PORT, needClientAuth);
	}

	protected int getStompsPort() {
		return container.getMappedPort(STOMPS_PORT);
	}

	protected void cleanUpContainer() {
		if (container != null) {
			try {
				container.stop();
			} catch (Exception e) {
				// ignore
			}
			container = null;
		}
	}

	protected int getStompPort() {
		return container.getMappedPort(STOMP_PORT);
	}

	protected void waitForStompReady() {
		waitForStompReady("", "");
	}

	protected void waitForStompReady(String username, String password) {
		var port = getStompPort();
		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> {
				try {
					var conn = new StompConnection();
					conn.open("127.0.0.1", port);
					conn.connect(username, password);
					conn.disconnect();
					conn.close();
					return true;
				} catch (Exception e) {
					return false;
				}
			});
	}

	protected void waitForStompsReady() {
		var port = getStompsPort();
		await().atMost(Duration.ofMinutes(5)).pollInterval(Duration.ofSeconds(2)).until(() -> {
				try (var socket = new Socket("127.0.0.1", port)) {
					return true;
				} catch (Exception e) {
					return false;
				}
			});
	}

	protected EventMessage createMessage(String eventId, String eventType, String contentType, byte[] eventBody) {
		return new EventMessage("test-realm", eventId, eventBody, eventType, contentType, "", "false", "", "");
	}

	protected StompSubscriber createSubscriber(String destination, int qos) throws Exception {
		return new StompSubscriber("127.0.0.1", getStompPort(), destination, null);
	}

	protected StompSubscriber createTlsSubscriber(String destination, TlsMaterial tls) throws Exception {
		var sslFactory = tls.getKeyStoreAndTrustStoreSSLContext().getSocketFactory();
		return new StompSubscriber("127.0.0.1", getStompsPort(), destination, sslFactory);
	}

	protected static class StompSubscriber implements AutoCloseable {

		private final StompConnection connection;
		private final BlockingQueue<String> receivedMessages = new LinkedBlockingQueue<>();
		private final AtomicBoolean running = new AtomicBoolean(true);
		private final Thread readerThread;

		public StompSubscriber(String host, int port, String destination, SSLSocketFactory sslFactory) throws Exception {

			connection = new StompConnection();

			if (sslFactory != null) {
				connection.open(sslFactory.createSocket(host, port));
			} else {
				connection.open(host, port);
			}

			connection.connect(USERNAME, PASSWORD);

			var headers = new HashMap<String, String>();
			headers.put("id", "sub-0");
			connection.subscribe(destination, "auto", headers);

			readerThread = new Thread(() -> {
				while (running.get()) {
					try {
						var frame = connection.receive(1000);
						if (frame != null && "MESSAGE".equals(frame.getAction())) {
							receivedMessages.offer(new String(frame.getContent()));
						}
					} catch (Exception e) {
						if (running.get()) {
							// ignore timeout
						}
					}
				}
			});
			readerThread.setDaemon(true);
			readerThread.start();
		}

		public String takeMessage(long timeout, TimeUnit unit) throws InterruptedException {
			return receivedMessages.poll(timeout, unit);
		}

		@Override
		public void close() throws Exception {
			running.set(false);
			try {
				connection.disconnect();
			} catch (Exception e) {
				// ignore
			}
			try {
				connection.close();
			} catch (Exception e) {
				// ignore
			}
		}
	}
}
