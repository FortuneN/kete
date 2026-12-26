package io.github.fortunen.kete.unittests.utils.certificateutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.fortunen.kete.utils.CertificateUtils;
import java.math.BigInteger;
import java.security.cert.X509Certificate;
import javax.security.auth.x500.X500Principal;
import okhttp3.tls.HeldCertificate;
import org.junit.jupiter.api.Test;

public class generateCertificateAliasTests {

	@Test
	public void shouldGenerateAliasFromCommonName() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("my-server").build();

		// act

		var result = CertificateUtils.generateCertificateAlias(cert.certificate(), 0);

		// assert

		assertThat(result)
			.as("Should generate alias from CN")
			.isEqualTo("my-server-0");
	}

	@Test
	public void shouldLowercaseCommonName() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("My-Server").build();

		// act

		var result = CertificateUtils.generateCertificateAlias(cert.certificate(), 0);

		// assert

		assertThat(result)
			.as("Should lowercase the CN")
			.isEqualTo("my-server-0");
	}

	@Test
	public void shouldReplaceSpecialCharactersWithDashes() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("*.example.com").build();

		// act

		var result = CertificateUtils.generateCertificateAlias(cert.certificate(), 0);

		// assert

		assertThat(result)
			.as("Should replace non-alphanumeric with dashes")
			.isEqualTo("--example-com-0");
	}

	@Test
	public void shouldReplaceSpacesWithDashes() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("My Test Server").build();

		// act

		var result = CertificateUtils.generateCertificateAlias(cert.certificate(), 0);

		// assert

		assertThat(result)
			.as("Should replace spaces with dashes")
			.isEqualTo("my-test-server-0");
	}

	@Test
	public void shouldAppendIndex() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("server").build();

		// act

		var result0 = CertificateUtils.generateCertificateAlias(cert.certificate(), 0);
		var result1 = CertificateUtils.generateCertificateAlias(cert.certificate(), 1);
		var result5 = CertificateUtils.generateCertificateAlias(cert.certificate(), 5);

		// assert

		assertThat(result0).isEqualTo("server-0");
		assertThat(result1).isEqualTo("server-1");
		assertThat(result5).isEqualTo("server-5");
	}

	@Test
	public void shouldFallbackToSerialNumberWhenNoCn() {

		// arrange

		var certificate = mock(X509Certificate.class);
		when(certificate.getSerialNumber()).thenReturn(BigInteger.valueOf(255));
		when(certificate.getSubjectX500Principal()).thenReturn(new X500Principal("OU=Events, O=Example"));

		// act

		var result = CertificateUtils.generateCertificateAlias(certificate, 3);

		// assert

		assertThat(result).isEqualTo("cert-ff-3");
	}

	@Test
	public void shouldHandleDotSeparatedCn() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("www.example.com").build();

		// act

		var result = CertificateUtils.generateCertificateAlias(cert.certificate(), 2);

		// assert

		assertThat(result)
			.as("Should replace dots with dashes")
			.isEqualTo("www-example-com-2");
	}

	@Test
	public void shouldHandleSingleCharacterCn() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("a").build();

		// act

		var result = CertificateUtils.generateCertificateAlias(cert.certificate(), 0);

		// assert

		assertThat(result)
			.as("Should handle single character CN")
			.isEqualTo("a-0");
	}

	@Test
	public void shouldThrowForNullCertificate() {

		// act

		var thrown = catchThrowable(() -> CertificateUtils.generateCertificateAlias(null, 0));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("certificate is required");
	}

	@Test
	public void shouldLowercaseTheLetterIInEveryLanguage() {

		// arrange

		var cert = new HeldCertificate.Builder().commonName("ISSUING").build();

		// act

		var result = CertificateUtils.generateCertificateAlias(cert.certificate(), 0);

		// assert

		assertThat(result).isEqualTo("issuing-0");
	}
}
