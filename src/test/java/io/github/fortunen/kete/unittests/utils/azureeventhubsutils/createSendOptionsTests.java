package io.github.fortunen.kete.unittests.utils.azureeventhubsutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.azure.messaging.eventhubs.models.SendOptions;

import io.github.fortunen.kete.utils.AzureEventHubsUtils;

public class createSendOptionsTests {

	@Test
	public void shouldLeaveThePartitionToEventHubsWhenNothingIsGiven() {

		// arrange

		var untouched = new SendOptions();

		// act

		var result = AzureEventHubsUtils.createSendOptions(null, null);

		// assert

		assertThat(result.getPartitionId()).isNull();
		assertThat(result.getPartitionKey()).isNull();
		assertThat(result).usingRecursiveComparison().isEqualTo(untouched);
	}

	@Test
	public void shouldSetOnlyThePartitionKey() {

		// act

		var result = AzureEventHubsUtils.createSendOptions("realm \u20AC", null);

		// assert

		assertThat(result.getPartitionKey()).isEqualTo("realm \u20AC");
		assertThat(result.getPartitionId()).isNull();
	}

	@Test
	public void shouldSetOnlyThePartitionId() {

		// act

		var result = AzureEventHubsUtils.createSendOptions(null, "0");

		// assert

		assertThat(result.getPartitionId()).isEqualTo("0");
		assertThat(result.getPartitionKey()).isNull();
	}

	@Test
	public void shouldNotMixUpThePartitionKeyAndThePartitionId() {

		// act

		var result = AzureEventHubsUtils.createSendOptions("master", "3");

		// assert

		assertThat(result.getPartitionKey()).isEqualTo("master");
		assertThat(result.getPartitionId()).isEqualTo("3");
	}
}
