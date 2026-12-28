package io.github.fortunen.kete.unittests.utils.soaputils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.SoapUtils;

public class getContentTypeTests {

	@Test
	public void shouldReturnTheContentTypeOfEachVersion() {

		// act

		var soap11 = SoapUtils.getContentType("1.1");
		var soap12 = SoapUtils.getContentType("1.2");

		// assert

		assertThat(soap11).isEqualTo("text/xml");
		assertThat(soap12).isEqualTo("application/soap+xml");
	}

	@Test
	public void shouldTreatAnyOtherVersionAsSoap11() {

		for (var version : new String[] { null, "", " ", "1", "1.20", " 1.2", "2.0" }) {

			// act

			var contentType = SoapUtils.getContentType(version);

			// assert

			assertThat(contentType).as(version).isEqualTo("text/xml");
		}
	}
}
