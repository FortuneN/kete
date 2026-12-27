package io.github.fortunen.kete.destinations.zeromq;

import java.util.Locale;

import org.zeromq.SocketType;

import io.github.fortunen.kete.DestinationConfig;
import io.github.fortunen.kete.utils.ConfigurationUtils;
import io.github.fortunen.kete.utils.TemplateUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.github.fortunen.kete.utils.ZeroMQUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = {"curveServerKey", "curvePublicKey", "curveSecretKey"})
public class ZeroMQDestinationConfig extends DestinationConfig {

	public static final String PUSH = ZeroMQUtils.PUSH;
	public static final String BIND = ZeroMQUtils.BIND;
	public static final String CURVE = "curve";
	public static final String LINGER = "linger";
	public static final int DEFAULT_LINGER = 1000;
	public static final String CONNECT = ZeroMQUtils.CONNECT;
	public static final String PUBLISH = ZeroMQUtils.PUBLISH;
	public static final String ENVELOPE = "envelope";
	public static final String ENDPOINT = "endpoint";
	public static final String SOCKET_TYPE = "socket-type";
	public static final String DEFAULT_SOCKET_TYPE = PUBLISH;
	public static final String DEFAULT_CONNECTION_MODE = CONNECT;
	public static final String CONNECTION_MODE = "connection-mode";
	public static final String SEND_HIGH_WATER_MARK = "send-high-water-mark";
	public static final String SEND_TIMEOUT_SECONDS = "send-timeout-seconds";

	private int linger;
	private String endpoint;
	private String envelope;
	private String socketType;
	private boolean hasEnvelope;
	private boolean curveEnabled;
	private byte[] curveServerKey;
	private byte[] curvePublicKey;
	private byte[] curveSecretKey;
	private String connectionMode;
	private int sendHighWaterMark;
	private SocketType socketTypeValue;
	private boolean isEnvelopeTemplated;
	private boolean hasSendHighWaterMark;
	private int sendTimeoutSeconds;
	private boolean hasSendTimeout;

	@Override
	@SneakyThrows
	protected void doInitialize() {

		// endpoint

		endpoint = ValidationUtils.requireNonBlank(configuration.getString(ENDPOINT, "").trim(), ENDPOINT + " is required");

		// socket type

		socketType = configuration.getString(SOCKET_TYPE, DEFAULT_SOCKET_TYPE).trim().toUpperCase(Locale.ROOT);

		ValidationUtils.requireTrue(socketType.equals(PUBLISH) || socketType.equals(PUSH), SOCKET_TYPE + " must be one of : " + PUBLISH + " or " + PUSH);

		socketTypeValue = ZeroMQUtils.getSocketType(socketType);

		// connection mode

		connectionMode = configuration.getString(CONNECTION_MODE, DEFAULT_CONNECTION_MODE).trim().toUpperCase(Locale.ROOT);

		ValidationUtils.requireTrue(connectionMode.equals(BIND) || connectionMode.equals(CONNECT), CONNECTION_MODE + " must be one of : " + BIND + " or " + CONNECT);

		// linger (milliseconds to wait for pending messages on close, -1 = infinite, 0 = discard immediately)

		linger = ValidationUtils.requireGreaterThan(configuration.getInt(LINGER, DEFAULT_LINGER), -2, LINGER + " must be -1 or greater");

		// send-high-water-mark (0 = unlimited, maps to ZMQ_SNDHWM)

		if (configuration.containsKey(SEND_HIGH_WATER_MARK)) {
			sendHighWaterMark = ValidationUtils.requireNonNegative(configuration.getInt(SEND_HIGH_WATER_MARK, 1000), SEND_HIGH_WATER_MARK + " must be non-negative");
			hasSendHighWaterMark = true;
		}

		// send-timeout-seconds (maps to ZMQ_SNDTIMEO; 0 = fail immediately when the message cannot be queued)

		if (configuration.containsKey(SEND_TIMEOUT_SECONDS)) {
			sendTimeoutSeconds = ValidationUtils.requireNonNegative(configuration.getInt(SEND_TIMEOUT_SECONDS, 0), SEND_TIMEOUT_SECONDS + " must be non-negative");
			hasSendTimeout = true;
		}

		// authentication-type

		if (hasAuthenticationType) {

			ValidationUtils.requireTrue(authenticationType.equals(CURVE), AUTHENTICATION_TYPE + " must be one of: curve");

			var curveKeys = ZeroMQUtils.loadCurveKeys(ConfigurationUtils.getSubSet(configuration, CURVE));

			curveEnabled = true;
			curveServerKey = curveKeys.serverKey();
			curvePublicKey = curveKeys.publicKey();
			curveSecretKey = curveKeys.secretKey();
		}

		// envelope (optional, PUBLISH only)

		var envelopeStr = configuration.getString(ENVELOPE, "").trim();

		if (ValidationUtils.isNotBlank(envelopeStr)) {
			ValidationUtils.requireTrue(socketType.equals(PUBLISH), ENVELOPE + " is only valid for socket-type: " + PUBLISH);
			envelope = envelopeStr;
			hasEnvelope = true;
			isEnvelopeTemplated = TemplateUtils.containsTemplate(envelope);
		}
	}
}
