package io.github.fortunen.kete.unittests.utils.soaputils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.SoapUtils;

public class getNamespaceTests {

	@Test
	public void shouldReturnTheNamespaceOfEachVersion() {

		// act

		var soap11 = SoapUtils.getNamespace("1.1");
		var soap12 = SoapUtils.getNamespace("1.2");

		// assert

		assertThat(soap11).isEqualTo("http://schemas.xmlsoap.org/soap/envelope/");
		assertThat(soap12).isEqualTo("http://www.w3.org/2003/05/soap-envelope");
	}

	@Test
	public void shouldTreatAnyOtherVersionAsSoap11() {

		for (var version : new String[] { null, "", " ", "1", "1.20", " 1.2", "2.0" }) {

			// act

			var namespace = SoapUtils.getNamespace(version);

			// assert

			assertThat(namespace).as(version).isEqualTo("http://schemas.xmlsoap.org/soap/envelope/");
		}
	}
}
