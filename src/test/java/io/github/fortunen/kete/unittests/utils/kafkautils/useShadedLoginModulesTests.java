package io.github.fortunen.kete.unittests.utils.kafkautils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.utils.KafkaUtils;

public class useShadedLoginModulesTests {

	// a text in a class file: type 1, two bytes for its length, the text

	private static final Pattern RELOCATED_BY_THE_BUILD = Pattern.compile("\\x01..org\\.apache\\.kafka", Pattern.DOTALL);

	private static Properties withLoginModule(Object jaasConfig) {

		var producerConfiguration = new Properties();
		producerConfiguration.put("sasl.jaas.config", jaasConfig);

		return producerConfiguration;
	}

	private static boolean containsTextThatTheBuildRelocates(Class<?> type) throws IOException {
		try (var stream = type.getResourceAsStream(type.getSimpleName() + ".class")) {
			return RELOCATED_BY_THE_BUILD.matcher(new String(stream.readAllBytes(), StandardCharsets.ISO_8859_1)).find();
		}
	}

	@Test
	public void shouldUseTheLoginModuleInsideTheJarOfKete() {

		// arrange

		var producerConfiguration = withLoginModule("org.apache.kafka.common.security.plain.PlainLoginModule required username=\"user\" password=\"secret\";");

		// act

		KafkaUtils.useShadedLoginModules(producerConfiguration);

		// assert

		assertThat(producerConfiguration).isEqualTo(Map.of("sasl.jaas.config", "kete.org.apache.kafka.common.security.plain.PlainLoginModule required username=\"user\" password=\"secret\";"));
	}

	@Test
	public void shouldRenameEveryKafkaClassAndNothingElse() {

		// arrange

		var producerConfiguration = withLoginModule("\n org.apache.kafka.common.security.scram.ScramLoginModule required\r\n username=\"$1\\\\\" password=\"é日本 org-apache-kafka.x\" handler=\"org.apache.kafka.Handler\";");

		// act

		KafkaUtils.useShadedLoginModules(producerConfiguration);

		// assert

		assertThat(producerConfiguration).isEqualTo(Map.of("sasl.jaas.config", "\n kete.org.apache.kafka.common.security.scram.ScramLoginModule required\r\n username=\"$1\\\\\" password=\"é日本 org-apache-kafka.x\" handler=\"kete.org.apache.kafka.Handler\";"));
	}

	@Test
	public void shouldKeepLoginModulesThatNeedNoOtherName() {

		for (var jaasConfig : List.of(
			"kete.org.apache.kafka.common.security.plain.PlainLoginModule required;",
			"software.amazon.msk.auth.iam.IAMLoginModule required;",
			"com.sun.security.auth.module.Krb5LoginModule required principal=\"kafka@EXAMPLE\";",
			"org.apache.kafka",
			"",
			"  "
		)) {

			// arrange

			var producerConfiguration = withLoginModule(jaasConfig);

			// act

			KafkaUtils.useShadedLoginModules(producerConfiguration);

			// assert

			assertThat(producerConfiguration).isEqualTo(Map.of("sasl.jaas.config", jaasConfig));
		}
	}

	// the documentation asks for the shaded name in every other setting

	@Test
	public void shouldRenameClassesInNoOtherSetting() {

		// arrange

		var producerConfiguration = new Properties();
		producerConfiguration.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");

		// act

		KafkaUtils.useShadedLoginModules(producerConfiguration);

		// assert

		assertThat(producerConfiguration).isEqualTo(Map.of("key.serializer", "org.apache.kafka.common.serialization.StringSerializer"));
	}

	@Test
	public void shouldIgnoreALoginModuleThatIsNotText() {

		// arrange

		var producerConfiguration = withLoginModule(42);

		// act

		KafkaUtils.useShadedLoginModules(producerConfiguration);

		// assert

		assertThat(producerConfiguration).isEqualTo(Map.of("sasl.jaas.config", 42));
	}

	// the build renames every text that starts with the package of Kafka: written out, the prefix to look for would become the
	// one to replace it with, and nothing would be renamed any more. Only the finished jar shows that, so look at the class file

	@Test
	public void shouldNotContainThePrefixAsATextThatTheBuildWouldRename() throws IOException {

		// act

		var isInKafkaUtils = containsTextThatTheBuildRelocates(KafkaUtils.class);
		var isInThisTest = containsTextThatTheBuildRelocates(useShadedLoginModulesTests.class);

		// assert - this test contains such texts and shows that the search finds them

		assertThat(isInThisTest).isTrue();
		assertThat(isInKafkaUtils).isFalse();
	}

	@Test
	public void shouldThrowWhenProducerConfigurationNull() {

		// act

		var thrown = catchThrowable(() -> KafkaUtils.useShadedLoginModules(null));

		// assert

		assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("producerConfiguration is required");
	}
}
