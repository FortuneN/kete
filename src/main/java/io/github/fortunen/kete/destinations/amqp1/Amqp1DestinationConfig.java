package io.github.fortunen.kete.destinations.amqp1;

import java.util.Locale;

import org.apache.qpid.jms.JmsConnectionFactory;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.Amqp1Utils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import jakarta.jms.DeliveryMode;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = {"password"})
public class Amqp1DestinationConfig extends DestinationConfig {

	public static final String TLS = "tls";
	public static final String HOST = "host";
	public static final String PORT = "port";
	public static final int MIN_PRIORITY = 0;
	public static final int MAX_PRIORITY = 9;
	public static final int DEFAULT_PRIORITY = 4;
	public static final String USERNAME = "username";
	public static final String PASSWORD = "password";
	public static final String PRIORITY = "priority";
	public static final int DEFAULT_IDLE_TIMEOUT_SECONDS = 60;
	public static final String TLS_ENABLED = TLS + ".enabled";
	public static final long DEFAULT_TIME_TO_LIVE_SECONDS = 0L;
	public static final String DELIVERY_MODE = "delivery-mode";
	public static final String TRANSPORT_TYPE = "transport-type";
	public static final String DESTINATION_NAME = "destination-name";
	public static final String DESTINATION_TYPE = "destination-type";
	public static final String IDLE_TIMEOUT_SECONDS = "idle-timeout-seconds";
	public static final String SEND_TIMEOUT_SECONDS = "send-timeout-seconds";
	public static final String TIME_TO_LIVE_SECONDS = "time-to-live-seconds";

	private int port;
	private String url;
	private String host;
	private int priority;
	private String scheme;
	private String username;
	private String password;
	private int deliveryMode;
	private boolean hasPriority;
	private String transportType;
	private long timeToLiveSeconds;
	private int idleTimeoutSeconds;
	private int sendTimeoutSeconds;
	private boolean hasSendTimeout;
	private String destinationType;
	private String queueOrTopicName;
	private String deliveryModeString;
	private boolean destinationIsQueue;
	private boolean isQueueOrTopicNameTemplated;
	private JmsConnectionFactory connectionFactory;

	@Override
	@SneakyThrows
	protected void doInitialize() {

		ValidationUtils.requireNonNull(configuration, "configuration is required");

		// host

		host = ValidationUtils.requireNonBlank(configuration.getString(HOST, "").trim(), HOST + " is required");

		// transportType

		transportType = configuration.getString(TRANSPORT_TYPE, Amqp1Utils.TRANSPORT_AMQP).trim().toLowerCase(Locale.ROOT);

		ValidationUtils.requireTrue(transportType.equals(Amqp1Utils.TRANSPORT_AMQP) || transportType.equals(Amqp1Utils.TRANSPORT_WEB_SOCKETS), TRANSPORT_TYPE + " must be 'amqp' or 'amqp-web-sockets'");

		// username

		username = configuration.getString(USERNAME, "").trim();

		// password

		password = configuration.getString(PASSWORD, "").trim();

		// queueOrTopicName

		queueOrTopicName = ValidationUtils.requireNonBlank(configuration.getString(DESTINATION_NAME, "").trim(), DESTINATION_NAME + " is required");

		// destinationType

		destinationType = configuration.getString(DESTINATION_TYPE, "queue").trim().toLowerCase(Locale.ROOT);

		ValidationUtils.requireTrue(destinationType.equals("queue") || destinationType.equals("topic"), DESTINATION_TYPE + " must be 'queue' or 'topic'");

		destinationIsQueue = destinationType.equals("queue");

		// scheme

		scheme = Amqp1Utils.getScheme(transportType, tls.isEnabled());

		// port

		port = ValidationUtils.requireValidPort(configuration.getInt(PORT, Amqp1Utils.getDefaultPort(transportType, tls.isEnabled())), PORT);

		// idleTimeoutSeconds

		if (configuration.containsKey(IDLE_TIMEOUT_SECONDS)) {
			idleTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(IDLE_TIMEOUT_SECONDS, DEFAULT_IDLE_TIMEOUT_SECONDS), IDLE_TIMEOUT_SECONDS + " must be non-negative");
		}

		// sendTimeoutSeconds (opt-in: bounds how long a synchronous send waits for the broker's acknowledgement)

		if (configuration.containsKey(SEND_TIMEOUT_SECONDS)) {
			sendTimeoutSeconds = ValidationUtils.requirePositive(configuration.getInt(SEND_TIMEOUT_SECONDS, 0), SEND_TIMEOUT_SECONDS + " must be positive");
			hasSendTimeout = true;
		}

		// deliveryMode

		deliveryModeString = configuration.getString(DELIVERY_MODE, "persistent").trim().toLowerCase(Locale.ROOT);

		ValidationUtils.requireTrue(deliveryModeString.equals("persistent") || deliveryModeString.equals("non-persistent"), DELIVERY_MODE + " must be 'persistent' or 'non-persistent'");

		deliveryMode = deliveryModeString.equals("persistent") ? DeliveryMode.PERSISTENT : DeliveryMode.NON_PERSISTENT;

		// priority

		if (configuration.containsKey(PRIORITY)) {
			priority = ValidationUtils.requireInRange(configuration.getInt(PRIORITY, DEFAULT_PRIORITY), MIN_PRIORITY, MAX_PRIORITY, PRIORITY + " must be between " + MIN_PRIORITY + " and " + MAX_PRIORITY);
			hasPriority = true;
		}

		// timeToLiveSeconds

		timeToLiveSeconds = ValidationUtils.requireNonNegative(configuration.getLong(TIME_TO_LIVE_SECONDS, DEFAULT_TIME_TO_LIVE_SECONDS), TIME_TO_LIVE_SECONDS + " must be non-negative");

		// precomputed fields

		isQueueOrTopicNameTemplated = TemplateUtils.containsTemplate(queueOrTopicName);
		url = Amqp1Utils.createUrl(scheme, host, port, configuration.containsKey(IDLE_TIMEOUT_SECONDS) ? idleTimeoutSeconds : null, hasSendTimeout ? sendTimeoutSeconds : null);
		connectionFactory = Amqp1Utils.createConnectionFactory(url, username, password, tls);
	}
}
