package io.github.fortunen.kete.unittests.certificateloaders.pemfilepathcertificateloader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.fortunen.kete.certificateloaders.PemFilePathCertificateLoader;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import okhttp3.tls.HeldCertificate;
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class loadKeyStoreTests {

	private final List<LogRecord> logRecords = new CopyOnWriteArrayList<>();
	private final Logger logger = Logger.getLogger(PemFilePathCertificateLoader.class.getName());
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
	public void setUp() {
		logger.addHandler(logHandler);
	}

	@AfterEach
	public void tearDown() {
		logger.removeHandler(logHandler);
	}

	@TempDir
	Path tempDir;

	@Test
	public void shouldLoadCertificateIntoKeyStore() throws Exception {

		// arrange - create a PEM certificate file

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert")
			.build();
		var pemFile = tempDir.resolve("cert.pem");
		Files.writeString(pemFile, heldCert.certificatePem());

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "password".toCharArray());

		// assert

		assertThat(keyStore.containsAlias("key-0"))
			.as("KeyStore should contain the certificate with alias 'key-0'")
			.isTrue();

		assertThat(keyStore.getCertificate("key-0"))
			.as("Certificate should be loaded into KeyStore")
			.isNotNull();

		assertThat(keyStore.isCertificateEntry("key-0"))
			.as("Entry should be a certificate entry")
			.isTrue();
	}

	@Test
	public void shouldLoadCertificateWithDefaultAlias() throws Exception {

		// arrange

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert")
			.build();
		var pemFile = tempDir.resolve("cert-default.pem");
		Files.writeString(pemFile, heldCert.certificatePem());

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "password".toCharArray());

		// assert

		assertThat(keyStore.containsAlias("key-0"))
			.as("KeyStore should contain the certificate with default alias 'key-0'")
			.isTrue();
	}

	@Test
	public void shouldLoadCertificateWithPrivateKey() throws Exception {

		// arrange - create PEM file with both certificate and private key

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert-with-key")
			.build();
		var pemContent = heldCert.certificatePem() + "\n" + heldCert.privateKeyPkcs8Pem();
		var pemFile = tempDir.resolve("cert-with-key.pem");
		Files.writeString(pemFile, pemContent);

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "password".toCharArray());

		// assert

		assertThat(keyStore.containsAlias("key"))
			.as("KeyStore should contain the key entry with alias 'key'")
			.isTrue();

		assertThat(keyStore.isKeyEntry("key"))
			.as("Entry should be a key entry (not just certificate)")
			.isTrue();

		assertThat(keyStore.getKey("key", "password".toCharArray()))
			.as("Private key should be retrievable")
			.isNotNull();
	}

	@Test
	public void shouldLoadMultipleCertificates() throws Exception {

		// arrange - create PEM file with multiple certificates

		var cert1 = new HeldCertificate.Builder().commonName("cert1").build();
		var cert2 = new HeldCertificate.Builder().commonName("cert2").build();
		var pemContent = cert1.certificatePem() + "\n" + cert2.certificatePem();
		var pemFile = tempDir.resolve("multi-cert.pem");
		Files.writeString(pemFile, pemContent);

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "password".toCharArray());

		// assert

		assertThat(keyStore.containsAlias("key-0"))
			.as("KeyStore should contain first certificate")
			.isTrue();

		assertThat(keyStore.containsAlias("key-1"))
			.as("KeyStore should contain second certificate")
			.isTrue();
	}

	@Test
	public void shouldThrowWhenFileDoesNotExist() throws Exception {

		// arrange

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", "/nonexistent/path/cert.pem"));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		var thrown = catchThrowable(() -> loader.loadKeyStore(keyStore, "password".toCharArray()));

		// assert

		assertThat(thrown)
			.as("Should throw exception when file does not exist")
			.isInstanceOf(NoSuchFileException.class);
	}

	@Test
	public void shouldHandleInvalidPemContentGracefully() throws Exception {

		// arrange - create file with invalid PEM content

		var pemFile = tempDir.resolve("invalid.pem");
		Files.writeString(pemFile, "this is not a valid PEM content");

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "password".toCharArray());

		// assert - no certificates loaded when PEM is invalid

		assertThat(keyStore.size())
			.as("KeyStore should be empty when no valid certificates found")
			.isZero();
	}

	@Test
	public void shouldWorkWithNullPassword() throws Exception {

		// arrange

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert")
			.build();
		var pemFile = tempDir.resolve("cert-null-pwd.pem");
		Files.writeString(pemFile, heldCert.certificatePem());

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, null);

		// assert

		assertThat(keyStore.containsAlias("key-0"))
			.as("KeyStore should contain the certificate even with null password")
			.isTrue();
	}

	@Test
	public void shouldHandleEmptyPassword() throws Exception {

		// arrange

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert")
			.build();
		var pemContent = heldCert.certificatePem() + "\n" + heldCert.privateKeyPkcs8Pem();
		var pemFile = tempDir.resolve("cert-empty-pwd.pem");
		Files.writeString(pemFile, pemContent);

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, new char[0]);

		// assert

		assertThat(keyStore.containsAlias("key"))
			.as("KeyStore should contain the key entry even with empty password")
			.isTrue();
	}

	@Test
	public void shouldHandleWhitespacePassword() throws Exception {

		// arrange

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert")
			.build();
		var pemContent = heldCert.certificatePem() + "\n" + heldCert.privateKeyPkcs8Pem();
		var pemFile = tempDir.resolve("cert-whitespace-pwd.pem");
		Files.writeString(pemFile, pemContent);

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "   ".toCharArray());

		// assert

		assertThat(keyStore.containsAlias("key"))
			.as("KeyStore should contain the key entry even with whitespace password")
			.isTrue();
	}

	@Test
	public void shouldWarnWhenThePrivateKeyHasNoCertificate() throws Exception {

		// arrange

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert")
			.build();
		var pemFile = tempDir.resolve("client.pem");
		Files.writeString(pemFile, heldCert.privateKeyPkcs8Pem());

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "password".toCharArray());

		// assert

		assertThat(keyStore.size()).isZero();
		assertThat(logRecords).hasSize(1);
		assertThat(logRecords.get(0).getLevel()).isEqualTo(Level.WARNING);
		assertThat(logRecords.get(0).getMessage()).isEqualTo("The private key in '" + pemFile + "' is ignored, because its certificate is not in the same file");
	}

	@Test
	public void shouldNotWarnWhenThePrivateKeyHasItsCertificate() throws Exception {

		// arrange

		var heldCert = new HeldCertificate.Builder()
			.commonName("test-cert")
			.build();
		var pemFile = tempDir.resolve("client.pem");
		Files.writeString(pemFile, heldCert.privateKeyPkcs8Pem() + "\n" + heldCert.certificatePem());

		var loader = new PemFilePathCertificateLoader();
		var config = new MapConfiguration(Map.of("path", pemFile.toString()));
		loader.setConfiguration(config);
		loader.initialize();

		var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());

		// act

		loader.loadKeyStore(keyStore, "password".toCharArray());

		// assert

		assertThat(keyStore.isKeyEntry("key")).isTrue();
		assertThat(logRecords).isEmpty();
	}
}
