package io.github.fortunen.kete.unittests.utils.avroutils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.apache.avro.SchemaBuilder;
import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.AvroUtils;

public class findNestedSchemaTests {

	@Test
	public void shouldReturnTheRecordOfAnOptionalField() {

		// arrange

		var address = SchemaBuilder.record("Address").fields().requiredString("city").endRecord();
		var person = SchemaBuilder.record("Person").fields().name("address").type().unionOf().nullType().and().type(address).endUnion().nullDefault().endRecord();

		// act

		var result = AvroUtils.findNestedSchema(person, "address");

		// assert

		assertThat(result).isEqualTo(address);
	}

	@Test
	public void shouldThrowWhenFieldIsUnknown() {

		// arrange

		var person = SchemaBuilder.record("Person").fields().optionalString("name").endRecord();

		// act

		var thrown = catchThrowable(() -> AvroUtils.findNestedSchema(person, "address"));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("Field not found in schema: address");
	}

	@Test
	public void shouldThrowWhenFieldHoldsNoRecord() {

		// arrange

		var person = SchemaBuilder.record("Person").fields().optionalString("name").endRecord();

		// act

		var thrown = catchThrowable(() -> AvroUtils.findNestedSchema(person, "name"));

		// assert

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("No record type found in union for field: name");
	}
}
