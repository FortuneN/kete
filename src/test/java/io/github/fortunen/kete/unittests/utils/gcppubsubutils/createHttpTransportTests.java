package io.github.fortunen.kete.unittests.utils.gcppubsubutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import javax.net.ssl.SSLException;

import org.junit.jupiter.api.Test;

import com.google.api.client.http.GenericUrl;
import com.google.api.client.http.HttpResponse;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;

import io.github.fortunen.kete.TlsMaterial;
import io.github.fortunen.kete.testutils.RecordingHttpServer;
import io.github.fortunen.kete.utils.GcpPubSubUtils;

public class createHttpTransportTests {

	private TlsMaterial createTls(String serverHostName) {
		return TlsMaterial.builder().withEnabled(true).withKeyPassword("changeit").withServerHostNames(new String[] { serverHostName }).build();
	}

	private HttpResponse get(HttpTransport transport, RecordingHttpServer server) throws Exception {
		return transport.createRequestFactory().buildGetRequest(new GenericUrl(server.getUrl())).execute();
	}

	@Test
	public void shouldTrustTheTrustStoreAndPresentTheClientCertificate() throws Exception {

		// arrange

		var tls = createTls("127.0.0.1");

		try (var server = new RecordingHttpServer(tls, 200, "application/json", "{}")) {

			// act

			var result = GcpPubSubUtils.createHttpTransport(tls);

			// assert

			assertThat(result).isInstanceOf(NetHttpTransport.class);
			assertThat(get(result, server).parseAsString()).isEqualTo("{}");
			assertThat(server.getRequests()).hasSize(1);
			assertThat(server.getRequests().getFirst().clientName()).isEqualTo("CN=Test Client");
		}
	}

	@Test
	public void shouldNotTrustAServerThatIsNotInTheTrustStore() throws Exception {

		// arrange

		try (var server = new RecordingHttpServer(createTls("127.0.0.1"), 200, "application/json", "{}")) {

			var transport = GcpPubSubUtils.createHttpTransport(createTls("127.0.0.1"));

			// act

			var thrown = catchThrowable(() -> get(transport, server));

			// assert

			assertThat(thrown).isInstanceOf(SSLException.class);
			assertThat(server.getRequests()).isEmpty();
		}
	}

	@Test
	public void shouldNotTrustACertificateForAnotherHost() throws Exception {

		// arrange

		var tls = createTls("pubsub.example");

		try (var server = new RecordingHttpServer(tls, 200, "application/json", "{}")) {

			var transport = GcpPubSubUtils.createHttpTransport(tls);

			// act

			var thrown = catchThrowable(() -> get(transport, server));

			// assert

			assertThat(thrown).isInstanceOf(SSLException.class);
			assertThat(server.getRequests()).isEmpty();
		}
	}

	@Test
	public void shouldUseTheAuthoritiesOfJavaWhenTlsIsNotEnabled() throws Exception {

		// arrange

		var transport = GcpPubSubUtils.createHttpTransport(TlsMaterial.builder().build());

		try (var plainServer = new RecordingHttpServer(200, "application/json", "{}"); var tlsServer = new RecordingHttpServer(createTls("127.0.0.1"), 200, "application/json", "{}")) {

			// act

			var response = get(transport, plainServer);
			var thrown = catchThrowable(() -> get(transport, tlsServer));

			// assert

			assertThat(transport).isInstanceOf(NetHttpTransport.class);
			assertThat(response.parseAsString()).isEqualTo("{}");
			assertThat(thrown).isInstanceOf(SSLException.class);
			assertThat(tlsServer.getRequests()).isEmpty();
		}
	}

	@Test
	public void shouldThrowWhenTheTlsMaterialIsNull() {

		// act

		var thrown = catchThrowable(() -> GcpPubSubUtils.createHttpTransport(null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("tls is required");
	}
}
