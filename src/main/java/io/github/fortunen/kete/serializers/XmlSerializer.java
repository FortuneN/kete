package io.github.fortunen.kete.serializers;

import org.keycloak.events.Event;
import org.keycloak.events.admin.AdminEvent;

import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializerBase;
import com.fasterxml.jackson.dataformat.xml.XmlFactory;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.xml.XmlNameProcessor;

import io.github.fortunen.kete.Component;
import io.github.fortunen.kete.Serializer;
import io.github.fortunen.kete.utils.ValidationUtils;
import io.github.fortunen.kete.utils.XmlUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.SneakyThrows;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(callSuper = true)
@Component(name = "xml", scope = Component.SINGLETON)
public class XmlSerializer extends Serializer {

	// Keycloak copies what users type into events, so values and detail names can hold characters XML does not allow

	private static final XmlMapper MAPPER = XmlMapper.builder(XmlFactory.builder().xmlNameProcessor(new ElementNameProcessor()).build())
		.addModule(new SimpleModule().addSerializer(String.class, new TextSerializer()))
		.build();

	private static final ObjectWriter EVENT_WRITER = MAPPER.writerFor(Event.class);
	private static final ObjectWriter ADMIN_EVENT_WRITER = MAPPER.writerFor(AdminEvent.class);

	private String contentType = "application/xml";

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
			return XmlUtils.replaceInvalidCharacters((String) value);
		}
	}

	private static final class ElementNameProcessor implements XmlNameProcessor {

		private static final long serialVersionUID = 1L;

		@Override
		public void encodeName(XmlName name) {
			name.localPart = XmlUtils.toElementName(name.localPart);
		}

		@Override
		public void decodeName(XmlName name) {
			// events are only written
		}
	}
}
