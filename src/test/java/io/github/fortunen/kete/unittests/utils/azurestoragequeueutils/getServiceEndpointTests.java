package io.github.fortunen.kete.unittests.utils.azurestoragequeueutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;

import com.azure.storage.queue.QueueClientBuilder;

import io.github.fortunen.kete.utils.AzureStorageQueueUtils;

public class getServiceEndpointTests {

	@Test
	public void shouldBuildTheEndpointFromTheAccount() {

		// act

		var result = AzureStorageQueueUtils.getServiceEndpoint("DefaultEndpointsProtocol=http;AccountName=events;AccountKey=c2VjcmV0;EndpointSuffix=core.chinacloudapi.cn");

		// assert

		assertThat(result).isEqualTo("http://events.queue.core.chinacloudapi.cn");
	}

	@Test
	public void shouldUseHttpsAndThePublicCloudByDefault() {

		// act

		var result = AzureStorageQueueUtils.getServiceEndpoint("AccountName=events;AccountKey=c2VjcmV0");

		// assert

		assertThat(result).isEqualTo("https://events.queue.core.windows.net");
	}

	@Test
	public void shouldPreferAQueueEndpointToTheAccount() {

		// act

		var result = AzureStorageQueueUtils.getServiceEndpoint("DefaultEndpointsProtocol=https;AccountName=devstoreaccount1;AccountKey=c2VjcmV0;QueueEndpoint=http://azurite:10001/devstoreaccount1");

		// assert

		assertThat(result).isEqualTo("http://azurite:10001/devstoreaccount1");
	}

	@Test
	public void shouldNotNeedAnAccountNextToAQueueEndpoint() {

		// act

		var result = AzureStorageQueueUtils.getServiceEndpoint("QueueEndpoint=https://events.queue.core.windows.net;SharedAccessSignature=sv=2024-08-04&ss=q&sig=a%3D");

		// assert

		assertThat(result).isEqualTo("https://events.queue.core.windows.net");
	}

	@Test
	public void shouldNameTheEndpointThatTheClientOfAzureSendsTo() {

		for (var connectionString : new String[] {
			"AccountName=events;AccountKey=c2VjcmV0",
			"DefaultEndpointsProtocol=http;AccountName=events;AccountKey=c2VjcmV0",
			"DefaultEndpointsProtocol=https;AccountName=events;AccountKey=c2VjcmV0;EndpointSuffix=core.usgovcloudapi.net",
			"AccountName=events;AccountKey=c2VjcmV0;BlobEndpoint=https://blob.example;QueueEndpoint=http://127.0.0.1:10001/events" }) {

			// arrange

			var client = new QueueClientBuilder().connectionString(connectionString).queueName("keycloak").buildClient();

			// act

			var result = AzureStorageQueueUtils.getServiceEndpoint(connectionString);

			// assert

			assertThat(result + "/keycloak").isEqualTo(client.getQueueUrl());
		}
	}

	@Test
	public void shouldThrowWhenThereIsNeitherAnAccountNorAQueueEndpoint() {

		for (var connectionString : new String[] { "", ";", "DefaultEndpointsProtocol=https;AccountKey=c2VjcmV0", "BlobEndpoint=https://events.blob.core.windows.net" }) {

			// act

			var thrown = catchThrowable(() -> AzureStorageQueueUtils.getServiceEndpoint(connectionString));

			// assert

			assertThat(thrown).as(connectionString).isExactlyInstanceOf(IllegalStateException.class).hasMessage("connection-string must contain AccountName or QueueEndpoint");
		}
	}

	@Test
	public void shouldThrowWhenTheConnectionStringIsNull() {

		// act

		var thrown = catchThrowable(() -> AzureStorageQueueUtils.getServiceEndpoint(null));

		// assert

		assertThat(thrown).isExactlyInstanceOf(IllegalStateException.class).hasMessage("connectionString is required");
	}
}
