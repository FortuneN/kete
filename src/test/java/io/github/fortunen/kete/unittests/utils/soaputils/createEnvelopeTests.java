package io.github.fortunen.kete.unittests.utils.soaputils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.SoapUtils;

public class createEnvelopeTests {

	private static final String NAMESPACE = "http://www.w3.org/2003/05/soap-envelope";

	@Test
	public void shouldPutTheBodyIntoTheEnvelopeAsItIs() {

		// arrange

		var body = "<event a='1'>\r\n\t<name>\u65E5\u672C &amp; \uD83D\uDE00</name>\n</event>".getBytes(StandardCharsets.UTF_8);

		// act

		var envelope = SoapUtils.createEnvelope(NAMESPACE, body);

		// assert

		assertThat(new String(envelope, StandardCharsets.UTF_8)).isEqualTo(
			"<soap:Envelope xmlns:soap=\"http://www.w3.org/2003/05/soap-envelope\"><soap:Body>"
			+ "<event a='1'>\r\n\t<name>\u65E5\u672C &amp; \uD83D\uDE00</name>\n</event>"
			+ "</soap:Body></soap:Envelope>");
	}

	@Test
	public void shouldBeReadableAsSoap() throws Exception {

		// arrange

		var factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);

		for (var version : new String[] { "1.1", "1.2" }) {

			var namespace = SoapUtils.getNamespace(version);

			// act

			var envelope = SoapUtils.createEnvelope(namespace, "<event>j\u00F6rg</event>".getBytes(StandardCharsets.UTF_8));

			// assert

			var root = factory.newDocumentBuilder().parse(new ByteArrayInputStream(envelope)).getDocumentElement();
			var body = root.getFirstChild();
			assertThat(root.getNamespaceURI()).isEqualTo(namespace);
			assertThat(root.getLocalName()).isEqualTo("Envelope");
			assertThat(root.getChildNodes().getLength()).isEqualTo(1);
			assertThat(body.getNamespaceURI()).isEqualTo(namespace);
			assertThat(body.getLocalName()).isEqualTo("Body");
			assertThat(body.getChildNodes().getLength()).isEqualTo(1);
			assertThat(body.getFirstChild().getNamespaceURI()).isNull();
			assertThat(body.getFirstChild().getLocalName()).isEqualTo("event");
			assertThat(body.getFirstChild().getTextContent()).isEqualTo("j\u00F6rg");
		}
	}

	@Test
	public void shouldAcceptAnEmptyBody() {

		// act

		var envelope = SoapUtils.createEnvelope(NAMESPACE, new byte[0]);

		// assert

		assertThat(new String(envelope, StandardCharsets.UTF_8)).isEqualTo("<soap:Envelope xmlns:soap=\"http://www.w3.org/2003/05/soap-envelope\"><soap:Body></soap:Body></soap:Envelope>");
	}

	@Test
	public void shouldThrowWhenBodyNull() {

		// act

		var thrown = catchThrowable(() -> SoapUtils.createEnvelope(NAMESPACE, null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("body is required");
	}
}
