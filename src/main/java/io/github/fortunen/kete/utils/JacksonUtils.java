package io.github.fortunen.kete.utils;

import java.io.IOException;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializerBase;

public final class JacksonUtils {

	private JacksonUtils() {}

	// a login attempt can put half a character into an event: CBOR, CSV, Smile and TOML refuse the whole event because of it, and YAML swallows the next letter

	public static Module createReadableTextModule() {

		return new SimpleModule()
			.addSerializer(String.class, new TextSerializer())
			.addKeySerializer(String.class, new NameSerializer());
	}

	private static final class TextSerializer extends ToStringSerializerBase {

		private static final long serialVersionUID = 1L;

		private TextSerializer() {
			super(String.class);
		}

		@Override
		public String valueToString(Object value) {
			return TextUtils.replaceLoneSurrogates((String) value);
		}
	}

	private static final class NameSerializer extends StdSerializer<String> {

		private static final long serialVersionUID = 1L;

		private NameSerializer() {
			super(String.class);
		}

		@Override
		public void serialize(String name, JsonGenerator generator, SerializerProvider provider) throws IOException {
			generator.writeFieldName(TextUtils.replaceLoneSurrogates(name));
		}
	}
}
