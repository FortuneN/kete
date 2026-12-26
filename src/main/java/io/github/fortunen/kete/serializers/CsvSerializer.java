package io.github.fortunen.kete.serializers;

import java.util.Map;

import org.keycloak.events.Event;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.AuthDetails;

import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializerBase;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.utils.CsvUtils;
import io.github.fortunen.kete.utils.JsonUtils;
import io.github.fortunen.kete.utils.ValidationUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "csv", scope = Component.SINGLETON)
public class CsvSerializer extends Serializer {

	// a CSV cell cannot hold an object, so details and authDetails are written as JSON text

	private static final CsvMapper MAPPER = CsvMapper.builder()
		.addModule(new SimpleModule()
			.addSerializer(String.class, new TextSerializer())
			.addSerializer(Map.class, new JsonTextSerializer(Map.class))
			.addSerializer(AuthDetails.class, new JsonTextSerializer(AuthDetails.class)))
		.build();

	private static final ObjectWriter EVENT_WRITER = MAPPER.writerFor(Event.class).with(MAPPER.schemaFor(Event.class).withHeader());
	private static final ObjectWriter ADMIN_EVENT_WRITER = MAPPER.writerFor(AdminEvent.class).with(MAPPER.schemaFor(AdminEvent.class).withHeader());

	private String contentType = "text/csv";

	@Override
	@SneakyThrows
	public byte[] serialize(Event event) {

		ValidationUtils.requireNonNull(event, "event is required");

		return EVENT_WRITER.writeValueAsBytes(event);
	}

	@Override
	@SneakyThrows
	public byte[] serialize(AdminEvent adminEvent) {

		ValidationUtils.requireNonNull(adminEvent, "adminEvent is required");

		return ADMIN_EVENT_WRITER.writeValueAsBytes(adminEvent);
	}

	private static final class TextSerializer extends ToStringSerializerBase {

		private static final long serialVersionUID = 1L;

		private TextSerializer() {
			super(String.class);
		}

		@Override
		public String valueToString(Object value) {
			return CsvUtils.replaceInvalidCharacters((String) value);
		}
	}

	private static final class JsonTextSerializer extends ToStringSerializerBase {

		private static final long serialVersionUID = 1L;

		private JsonTextSerializer(Class<?> type) {
			super(type);
		}

		@Override
		public String valueToString(Object value) {
			return CsvUtils.replaceInvalidCharacters(JsonUtils.toJson(value));
		}
	}
}
