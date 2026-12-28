package io.github.fortunen.kete.unittests.utils.gcpcloudtasksutils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.google.cloud.tasks.v2.LocationName;

import io.github.fortunen.kete.utils.GcpCloudTasksUtils;

public class getLocationPathTests {

	@Test
	public void shouldNameTheLocationTheWayGoogleDoes() {

		// act

		var result = GcpCloudTasksUtils.getLocationPath("my-project", "europe-west1");

		// assert

		assertThat(result).isEqualTo("projects/my-project/locations/europe-west1");
		assertThat(LocationName.parse(result)).isEqualTo(LocationName.of("my-project", "europe-west1"));
	}

	@Test
	public void shouldKeepAProjectOfAnOrganisation() {

		// act

		var result = GcpCloudTasksUtils.getLocationPath("example.com:my-project", "us-central1");

		// assert

		assertThat(result).isEqualTo("projects/example.com:my-project/locations/us-central1");
	}
}
