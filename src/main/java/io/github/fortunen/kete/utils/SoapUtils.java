package io.github.fortunen.kete.utils;

import java.nio.charset.StandardCharsets;

public final class SoapUtils {

	private SoapUtils() {}

	public static final String VERSION_11 = "1.1";
	public static final String VERSION_12 = "1.2";
	public static final String ACTION_HEADER = "SOAPAction";
	public static final String SOAP_11_CONTENT_TYPE = "text/xml";
	public static final String SOAP_12_CONTENT_TYPE = "application/soap+xml";
	public static final String SOAP_11_NAMESPACE = "http://schemas.xmlsoap.org/soap/envelope/";
	public static final String SOAP_12_NAMESPACE = "http://www.w3.org/2003/05/soap-envelope";

	public static String getNamespace(String version) {
		return VERSION_12.equals(version) ? SOAP_12_NAMESPACE : SOAP_11_NAMESPACE;
	}

	public static String getContentType(String version) {
		return VERSION_12.equals(version) ? SOAP_12_CONTENT_TYPE : SOAP_11_CONTENT_TYPE;
	}

	public static byte[] createEnvelope(String namespace, byte[] body) {

		ValidationUtils.requireNonNull(body, "body is required");

		var envelope = "<soap:Envelope xmlns:soap=\"" + namespace + "\">"
			+ "<soap:Body>"
			+ new String(body, StandardCharsets.UTF_8)
			+ "</soap:Body>"
			+ "</soap:Envelope>";

		return envelope.getBytes(StandardCharsets.UTF_8);
	}
}
