package io.github.fortunen.kete.unittests.utils.avroutils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import org.apache.avro.generic.GenericData;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AvroUtils;

public class setMapIfPresentTests {

	@Test
	public void shouldSetACopyOfTheMap() {

		// arrange

		var record = new GenericData.Record(AvroUtils.findSchema("Event"));
		var map = Map.of("k1", "v1", "k2", "v2");

		// act

		AvroUtils.setMapIfPresent(record, "details", map);

		// assert

		assertThat(record.get("details")).isEqualTo(map).isNotSameAs(map);
	}

	@Test
	public void shouldLeaveOutEntriesWithoutValue() {

		// arrange

		var record = new GenericData.Record(AvroUtils.findSchema("Event"));
		var map = new HashMap<String, String>();
		map.put("k1", "v1");
		map.put("k2", null);

		// act

		AvroUtils.setMapIfPresent(record, "details", map);

		// assert

		assertThat(record.get("details")).isEqualTo(Map.of("k1", "v1"));
		assertThat(map).containsKey("k2");
	}

	@Test
	public void shouldSkipWhenMapIsNull() {

		// arrange

		var record = new GenericData.Record(AvroUtils.findSchema("Event"));

		// act

		AvroUtils.setMapIfPresent(record, "details", null);

		// assert

		assertThat(record.get("details")).isNull();
	}

	@Test
	public void shouldSkipWhenTheSchemaHasNoSuchField() {

		// arrange

		var record = new GenericData.Record(AvroUtils.findSchema("Event"));

		// act

		AvroUtils.setMapIfPresent(record, "unknown", Map.of("k1", "v1"));

		// assert

		assertThat(record).isEqualTo(new GenericData.Record(AvroUtils.findSchema("Event")));
	}
}
