# Test Patterns and Conventions

> **Framework:** JUnit 6 (Jupiter) + AssertJ + Mockito  
> **When a rule and a good test disagree:** a rule must never make a test weaker. If following it would, change the rule here in the same pull request.



##  CRITICAL RULE: ONE METHOD, ONE TEST FILE

**ABSOLUTE REQUIREMENT:** Each test file MUST test exactly ONE method (with permuted input and context setups for various scenarios).

###  CORRECT Examples:
- `getKeyStoreAndTrustStoreSSLContextTests.java` - Tests ONLY the `getKeyStoreAndTrustStoreSSLContext()` method
- `buildTests.java` - Tests ONLY the `build()` method of a builder class
- `closeTests.java` - Tests ONLY the `close()` method
- `serializeTests.java` - Tests ONLY the `serialize()` method

###  INCORRECT Examples (NEVER DO THIS):
- `sslContextTests.java` - Too generic, doesn't specify method name
- `builderTests.java` - Too generic, builder is a method not a concept
- `edgeCasesTests.java` - Too generic, edge cases belong in method-specific files
- `utilityMethodsTests.java` - Testing multiple methods in one file
- `helperTests.java` - Too vague, no specific method

###  Rule Application:
1. **Find the method name** in the source code
2. **Create test file:** `{methodName}Tests.java` (camelCase)
3. **All tests in that file** test ONLY that method
4. **Different scenarios** for the same method go in the SAME file
5. **A method with several separate concerns** may have one file for each: `{methodName}{Concern}Tests.java`. The name still starts with the method, e.g. `initializeHeadersTests` and `initializeTlsTests` for `DestinationConfig.initialize()`, or `acceptWithRetryTests` for `ProviderFactory.accept()`


###  DO NOT TEST: Constants, Abstract Classes, or Lombok-Generated Code

**RULE:** The following elements should NOT have dedicated test files:

| Element | Reason |
|---------|--------|
| **Static constants/fields** (e.g., `MIN_POOL_SIZE`, `MAX_POOL_SIZE`) | Values are self-evident; no behavior to test |
| **Abstract classes directly** | Test concrete implementations instead; each impl may have different behavior |
| **Lombok-generated constructors** (`@NoArgsConstructor`, `@AllArgsConstructor`, `@RequiredArgsConstructor`) | Auto-generated code with no custom logic |
| **Lombok-generated getters/setters** (`@Data`, `@Getter`, `@Setter`) | Auto-generated code with no custom logic |

**EXCEPTION:** Test methods that are manually written and contain validation or business logic:
```java
// This constructor SHOULD be tested - it has validation logic
public Provider(EventListenerTransaction transaction) {
    this.transaction = ValidationUtils.requireNonNull(transaction, "transaction is required");
}

// This setter SHOULD be tested - it has validation logic
public void setConfiguration(MapConfiguration configuration) {
    this.configuration = ValidationUtils.requireNonNull(configuration, "configuration is required");
    this.pattern = ValidationUtils.requireNonBlank(configuration.getString(PATTERN, ""), "pattern is required").trim();
}

// This getter SHOULD be tested - it has custom logic
@Override
public String getId() { return Constants.ID; }
```



##  CRITICAL RULE: INHERITED METHODS IN IMPLEMENTATION TESTS

**ABSOLUTE REQUIREMENT:** Inherited methods MUST be tested as part of each implementation's test folder, NOT in a separate parent-level test file.

###  CORRECT Examples:
```
matchers/globmatcher/acceptTests.java          ← Tests accept() inherited from Matcher
matchers/globmatcher/initializeTests.java      ← Tests initialize() (validates the pattern)
matchers/listmatcher/acceptTests.java          ← Same inherited method, tested per implementation
```

###  INCORRECT Examples (NEVER DO THIS):
```
matchers/acceptTests.java                      ← WRONG: Testing inherited method at parent level
serializers/getContentTypeTests.java           ← WRONG: Testing all serializers in one file
destinations/setConfigurationTests.java        ← WRONG: Parent-level test for inherited method
```

###  Rule Application:
1. **Identify inherited methods** in base class (e.g., `Matcher.accept()`, `Serializer.getContentType()`)
2. **Create test file in each implementation folder** (e.g., `globmatcher/acceptTests.java`)
3. **Test the inherited behavior** using the concrete implementation
4. **Each implementation gets its own test file** for the inherited method
5. **No parent-level test files** for methods that are inherited by implementations

###  Rationale:
- Coverage is reported per-class, so inherited methods must be exercised through each subclass
- Each implementation may have different setup/configuration requirements
- Ensures inherited behavior works correctly with each implementation's specific state



## 1. Directory Structure

### 1.1 Root Test Directory

```
src/test/java/io/github/fortunen/kete/unittests/
```

### 1.2 Package Organization Pattern

**RULE:** Test packages mirror the main source class location, with an additional folder named after the class being tested (in lowercase). Top-level classes get a folder directly under `unittests/`; classes in a sub-package get `unittests/<subpackage>/<classname>/`.

```
Main Source:                                    Test Location:
src/main/.../ProviderFactory.java       →       src/test/.../unittests/providerfactory/
src/main/.../Provider.java              →       src/test/.../unittests/provider/
src/main/.../Route.java                 →       src/test/.../unittests/route/
src/main/.../TlsMaterial.java           →       src/test/.../unittests/tlsmaterial/
src/main/.../utils/ValidationUtils.java →       src/test/.../unittests/utils/validationutils/
src/main/.../utils/RouteUtils.java      →       src/test/.../unittests/utils/routeutils/
src/main/.../destinations/http/HttpDestination.java → src/test/.../unittests/destinations/httpdestination/
src/main/.../destinations/http/HttpDestinationConfig.java → src/test/.../unittests/destinationconfigs/httpdestinationconfig/
src/main/.../serializers/JsonSerializer.java   → src/test/.../unittests/serializers/jsonserializer/
src/main/.../matchers/GlobMatcher.java          → src/test/.../unittests/matchers/globmatcher/
```

### 1.3 Folder Naming Rules

| Element | Naming Pattern |
|---------|----------------|
| Top-level category folders | lowercase plural for packages (e.g., `destinations/`, `destinationconfigs/`, `serializers/`, `matchers/`, `certificateloaders/`, `utils/`) |
| Class-under-test folder | lowercase class name (e.g., `httpdestination/`, `jsonserializer/`, `globmatcher/`, `route/`) |
| Utility class folder | lowercase class name (e.g., `validationutils/`, `templateutils/`, `retryutils/`) |

### 1.4 Complete Folder Structure

```
src/test/java/io/github/fortunen/kete/unittests/
├── certificateloaders/
│   ├── derfilebase64certificateloader/
│   ├── derfilepathcertificateloader/
│   ├── jksfilebase64certificateloader/
│   ├── jksfilepathcertificateloader/
│   ├── pemfilebase64certificateloader/
│   ├── pemfilepathcertificateloader/
│   └── ... (one folder per class)
├── contentencodings/
│   ├── deflatecontentencoding/
│   └── gzipcontentencoding/
├── contenttransferencodings/
│   └── base64contenttransferencoding/
├── destination/
├── destinationconfig/
├── destinationconfigs/
│   ├── amqp091destinationconfig/
│   ├── amqp1destinationconfig/
│   ├── awseventbridgedestinationconfig/
│   ├── awskinesisdestinationconfig/
│   ├── awssnsdestinationconfig/
│   ├── awssqsdestinationconfig/
│   └── ... (one folder per class)
├── destinationpooledobjectfactory/
├── destinations/
│   ├── amqp091destination/
│   ├── amqp1destination/
│   ├── awseventbridgedestination/
│   ├── awskinesisdestination/
│   ├── awssnsdestination/
│   ├── awssqsdestination/
│   └── ... (one folder per class)
├── eventmessage/
├── matchers/
│   ├── globmatcher/
│   ├── listmatcher/
│   ├── regexmatcher/
│   └── sqlmatcher/
├── natsauthmaterial/
├── oauthmaterial/
├── provider/
├── providerfactory/
├── route/
├── serializerroutes/
├── serializers/
│   ├── avroserializer/
│   ├── cborserializer/
│   ├── csvserializer/
│   ├── jsonserializer/
│   ├── multipartformserializer/
│   ├── propertiesserializer/
│   └── ... (one folder per class)
├── tlsmaterial/
└── utils/
    ├── awsutils/
    ├── azureutils/
    ├── base64utils/
    ├── certificateutils/
    ├── configurationutils/
    ├── destinationutils/
    └── ... (one folder per class)
```



## 2. File Naming

### 2.1 Pattern

**RULE:** `{methodName}Tests.java` (camelCase, suffix `Tests`), or `{methodName}{Concern}Tests.java` when one method has several separate concerns

### 2.2 Examples

| Method Being Tested | File Name |
|---------------------|-----------|
| `close()` | `closeTests.java` |
| `constructor` | `constructorTests.java` |
| `serialize()` | `serializeTests.java` |
| `accept()` | `acceptTests.java` |
| `initialize()` | `initializeTests.java` |
| `createService()` | `createServiceTests.java` |
| `shutdown()` | `shutdownTests.java` |
| `getKeyStoreAndTrustStoreSSLContext()` | `getKeyStoreAndTrustStoreSSLContextTests.java` |
| `requireNonNull()` | `requireNonNullTests.java` |
| `tryParseInt()` | `tryParseIntTests.java` |
| `isNullOrEmpty()` for Array | `isNullOrEmpty_ArrayTests.java` |
| `isNullOrEmpty()` for Collection | `isNullOrEmpty_CollectionTests.java` |
| `requireGreaterThan()` for int | `requireGreaterThan_intTests.java` |
| `requireGreaterThan()` for long | `requireGreaterThan_longTests.java` |
| `initialize()`, only its TLS part | `initializeTlsTests.java` |

### 2.3 Overloaded Method Naming

**RULE:** For overloaded methods, append `_{parameterType}` or `_{distinguisher}` to the file name.

```
isNullOrEmpty(Object[])       → isNullOrEmpty_ArrayTests.java
isNullOrEmpty(byte[])         → isNullOrEmpty_ByteArrayTests.java
isNullOrEmpty(Collection<?>)  → isNullOrEmpty_CollectionTests.java
isNullOrEmpty(Map<?,?>)       → isNullOrEmpty_MapTests.java
isNullOrEmpty(String)         → isNullOrEmpty_StringTests.java
requireInRange(int)    → requireInRange_intTests.java
requireInRange(long)   → requireInRange_longTests.java
```



## 3. Package Declaration

### 3.1 Pattern

**RULE:** Package name matches the folder structure exactly, with class-under-test folder name matching folder case.

### 3.2 Standard Examples

```java
// For providerfactory/closeTests.java
package io.github.fortunen.kete.unittests.providerfactory;

// For route/acceptEventTests.java
package io.github.fortunen.kete.unittests.route;

// For utils/validationutils/requireNonNullTests.java
package io.github.fortunen.kete.unittests.utils.validationutils;

// For serializers/jsonserializer/serializeTests.java
package io.github.fortunen.kete.unittests.serializers.jsonserializer;

// For destinations/httpdestination/sendTests.java
package io.github.fortunen.kete.unittests.destinations.httpdestination;
```

### 3.3 Utility Class Package Convention

**RULE:** All utility test packages use lowercase subfolder names matching the convention:

```java
// For utils/retryutils/createRetryTests.java
package io.github.fortunen.kete.unittests.utils.retryutils;

// For utils/routeutils/createRouteTests.java
package io.github.fortunen.kete.unittests.utils.routeutils;

// For utils/matcherutils/createMatchersTests.java
package io.github.fortunen.kete.unittests.utils.matcherutils;

// For tlsmaterial/getKeyStoreAndTrustStoreSSLContextTests.java
package io.github.fortunen.kete.unittests.tlsmaterial;
```

**NOTE:** Always use lowercase for package names to maintain consistency across the codebase.




## 4. Imports

### 4.1 Static Imports (Always First)

**RULE:** Use static imports with wildcards for test utilities. Order: AssertJ → Mockito.

```java
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
```

### 4.2 Common Static Import Combinations

```java
// Minimum for simple tests
import static org.assertj.core.api.Assertions.assertThat;

// For exception testing
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

// For exception-free testing
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

// For exception type + message testing
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// For mocking
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;

// For matchers
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
```

### 4.3 Regular Imports

**RULE:** Standard imports follow static imports. Group by: project classes → external libraries → JDK.

**RULE:** Never use fully-qualified class names inline in code. Always use import statements. Write `new MqttClient(...)` not `new org.eclipse.paho.client.mqttv3.MqttClient(...)`. The only exception is when two classes share the same simple name from different packages and disambiguation is required.

```java
// Project imports
import io.github.fortunen.kete.ProviderFactory;
import io.github.fortunen.kete.utils.ValidationUtils;

// External library imports
import org.apache.commons.configuration2.MapConfiguration;
import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;

// JDK imports
import java.util.HashMap;
import java.util.Map;
```



## 5. Class Declaration

### 5.1 Class Visibility

**RULE:** Class visibility is MIXED. Both patterns exist:

```java
// Package-private (no modifier) - COMMON
class closeTests {

// Public - COMMON  
public class serializeTests {

public class requireNonNullTests {

public class acceptTests {
```

**OBSERVATION:** No clear pattern. Both are acceptable.

### 5.2 Class Name

**RULE:** Class name matches the file name exactly (camelCase starting lowercase + `Tests`).

```java
class closeTests { }
class constructorTests { }
public class serializeTests { }
public class requireNonNullTests { }
public class acceptTests { }
```

### 5.3 No Class Annotations

**RULE:** Test classes have NO annotations, except `@SuppressWarnings` where it is needed and `@Slf4j` on a `TestBase`. No `@ToString`, no `@DisplayName`, no `@TestInstance`.



## 6. Test Method Declaration

### 6.1 Visibility

**RULE:** Method visibility is MIXED. Both patterns exist:

```java
// Package-private (no modifier) - COMMON
@Test
void shouldShutdownEventExecutorOnClose() {

// Public - COMMON
@Test
public void shouldSerializeEventToJson() {
```

**OBSERVATION:** Package-private tends to appear in `providerfactory/` and `provider/`. Public tends to appear in `utils/`, `serializers/` and `destinations/`.

### 6.2 Method Naming Pattern

**RULE:** `should{ExpectedBehavior}[When{Condition}]`

### 6.3 Examples by Category

**Success Cases:**
```java
shouldCreateInstanceWithNoArgConstructor()
shouldInitializeContainersAfterConstruction()
shouldReturnValueWhenNotNull()
shouldParsePositiveInteger()
shouldMatchExactString()
shouldSetBasicConfiguration()
shouldSerializeEventToJson()
shouldAcceptWhenFiltersEmpty()
shouldSendEvent()
shouldShutdownEventExecutorOnClose()
```

**Failure/Edge Cases:**
```java
shouldThrowWhenConfigurationIsNull()
shouldThrowWhenUrlMissing()
shouldThrowWhenNameIsNull()
shouldThrowWhenNameIsEmpty()
shouldThrowWhenNameIsBlank()
shouldReturnEmptyForNull()
shouldReturnEmptyForEmptyString()
shouldReturnEmptyForBlankString()
shouldReturnEmptyForInvalidString()
shouldNotMatchDifferentString()
shouldRejectWhenAllMatchersReject()
shouldNotSendWhenEventTypeNull()
shouldNotSendWhenEventTypeEmpty()
shouldNotSendWhenEventBodyEmpty()
```

**Conditional Cases:**
```java
shouldInvertMatchWithNot()
shouldAllowMultipleCloseCalls()
shouldHandleEmptyPattern()
shouldHandleEmptyEventType()
shouldHandleEventHavingNullType()
shouldResizeThreadPoolWhenConfiguredDifferently()
shouldDisposeRouteOnInitializationFailure()
```



## 7. Test Method Structure (AAA Pattern)

### 7.1 Required Sections

**RULE:** Every test method MUST use AAA comments.

- Leave out a section that would be empty, for example `// arrange` when nothing has to be prepared, or `// act` when the test only looks at a constant.
- A section comment may say more after a dash: `// arrange - a certificate that has expired`.
- A test that walks through several steps, such as an outage and the recovery after it, may repeat `// act` and `// assert`.
- When several tests differ in one value only, they may call one private method that holds the three sections.

### 7.2 Standard Structure

```java
@Test
void shouldDoSomething() {

    // arrange

    var instance = new ClassUnderTest();
    var input = "test-input";

    // act

    var result = instance.methodUnderTest(input);

    // assert

    assertThat(result).isEqualTo("expected");
}
```

### 7.3 Whitespace Rules

| Location | Rule | Mandatory |
|----------|------|:---------:|
| After method opening brace `{` | ONE blank line |  |
| BEFORE `// arrange` comment | ONE blank line (the one after `{`) |  |
| AFTER `// arrange` comment | ONE blank line |  |
| BEFORE `// act` comment | ONE blank line |  |
| AFTER `// act` comment | ONE blank line |  |
| BEFORE `// assert` comment | ONE blank line |  |
| AFTER `// assert` comment | ONE blank line |  |
| Before method closing brace `}` | ZERO blank lines |  |

### 7.4 Visual Template (Copy This Exactly)

```java
@Test
public void shouldDescribeExpectedBehavior() {
                                           // ← blank line after {
    // arrange
                                           // ← blank line after // arrange
    var instance = new ClassUnderTest();
    var input = "test-input";
                                           // ← blank line before // act
    // act
                                           // ← blank line after // act
    var result = instance.methodUnderTest(input);
                                           // ← blank line before // assert
    // assert
                                           // ← blank line after // assert
    assertThat(result).isEqualTo("expected");
}                                          // ← NO blank line before }
```

### 7.5 Section Variations

**Without `// arrange`:**
```java
@Test
void shouldCreateInstanceWithNoArgConstructor() {

    // act

    var instance = new ClassUnderTest();

    // assert

    assertThat(instance.getItems()).isEmpty();
}
```

**Act + Assert Combined:**
```java
@Test
void shouldDisposeContainerOnClose() {

    // arrange

    var factory = new ProviderFactory();

    // act & assert

    assertThatCode(() -> factory.close()).doesNotThrowAnyException();
}
```

**Exceptions:**
```java
@Test
public void shouldThrowWhenUrlMissing() {

    // arrange

    var config = new HttpDestinationConfig();
    config.setConfiguration(new MapConfiguration(new HashMap<>()));

    // act

    var thrown = catchThrowable(() -> config.initialize());

    // assert

    assertThat(thrown)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("url is required");
}
```

### 7.6 Cleanup Section (Rare)

```java
@Test
void shouldCreateExecutor() {

    // act

    var executor = ExecutorUtils.createService();

    // assert

    assertThat(executor.isShutdown()).isFalse();

    // cleanup

    executor.shutdownNow();
}
```



## 8. Variable Declarations

### 8.1 Primary Pattern: `var`

**RULE:** Use `var` for ALL local variable declarations when type is inferrable.

```java
var factory = new ProviderFactory();
var destination = mock(Destination.class);
var config = new MapConfiguration(new HashMap<>());
var result = instance.methodUnderTest();
var thrown = catchThrowable(() -> { ... });
```

### 8.2 Explicit Type Exceptions

**RULE:** Use an explicit type only where `var` does not compile or would infer the wrong type:

```java
String value = null;                       // null
String[] items = { "a", "b" };             // array initializer
Closeable resource = () -> closed.set(true); // lambda
List<String> items = Collections.emptyList(); // empty generic value
```

### 8.3 Static Fields

**RULE:** Static fields use explicit types with `private static final`.

```java
private static final ObjectMapper MAPPER = new ObjectMapper();
private static final byte[] EMPTY_BYTES = new byte[0];
```



## 9. Assertions (AssertJ)

### 9.1 Basic Assertions

```java
// Not null
assertThat(result).isNotNull();

// Null
assertThat(result).isNull();

// Equality
assertThat(result).isEqualTo(expected);
assertThat(result).isNotEqualTo(unexpected);

// Same instance
assertThat(result).isSameAs(original);

// Boolean
assertThat(result).isTrue();
assertThat(result).isFalse();

// Empty collections/strings
assertThat(result).isEmpty();
assertThat(result).isNotEmpty();

// Size
assertThat(result).hasSize(5);
assertThat(result.length).isEqualTo(3);
```

### 9.2 String Assertions

```java
assertThat(result).isEqualTo("expected");
assertThat(result).startsWith("prefix");
assertThat(result).contains("substring");
assertThat(result.contains("text")).isTrue();
```

### 9.3 Collection Assertions

```java
assertThat(list).hasSize(3);
assertThat(array.length).isEqualTo(0);
assertThat(result).isNotNull();
assertThat(result.length).isEqualTo(0);
```

### 9.4 Optional Assertions

```java
assertThat(ValidationUtils.tryParseInt("123")).hasValue(123);
assertThat(ValidationUtils.tryParseInt("abc")).isEmpty();
```

### 9.5 Exception Assertions

**Pattern 1: `catchThrowable` + assert (MOST COMMON)**
```java
var thrown = catchThrowable(() -> {
    instance.methodThatThrows(badInput);
});

assertThat(thrown)
    .isInstanceOf(IllegalStateException.class)
    .hasMessage("expected message");
```

**Pattern 2: `assertThatThrownBy` (for concise exception + message)**
```java
assertThatThrownBy(() -> factory.onEvent(null))
    .isInstanceOf(IllegalStateException.class)
    .hasMessage("providerEvent is required");
```

**Pattern 3: `assertThatCode` for no-exception verification**

A test that only calls the method checks nothing a reader can see. Say what is expected:

```java
assertThatCode(() -> factory.close()).doesNotThrowAnyException();
```

Which part of the message to check: see [19.4](#194-exception-message-assertion).

### 9.6 No Compound Booleans

`assertThat(result.length > 0).isTrue()` only reports "expected true". `assertThat(result).isNotEmpty()` shows the value when it fails.



## 10. Mocking (Mockito)

### 10.1 Creating Mocks

**RULE:** Always use `mock()` method, never `@Mock` annotations.

```java
var session = mock(KeycloakSession.class);
var destination = mock(Destination.class);
var matcher = mock(Matcher.class);
```

### 10.2 Stubbing

```java
// Return value
when(session.realms()).thenReturn(realmProvider);
when(matcher.accept(anyString())).thenReturn(true);

// Several stubs
when(configuration.isEnabled()).thenReturn(true);
when(configuration.isMetricsEnabled()).thenReturn(true);

// Throw exception
doThrow(new RuntimeException("init failed")).when(route).initializeDestinations();
```

### 10.3 Verification

```java
// Verify called once
verify(destination).send(any(EventMessage.class));

// Verify called specific times
verify(destination, times(1)).send(any());
verify(mockTransaction, times(3)).addEvent(any(Event.class));

// Verify never called
verify(destination, never()).send(any(EventMessage.class));

// Verify with argument matcher
verify(destination, times(1)).send(argThat(m ->
    "eventId".equals(m.eventId()) &&
    "LOGIN".equals(m.eventType())));

verify(mockTransaction, times(1)).addEvent(ArgumentMatchers.argThat(arg ->
    arg != null && "test-id".equals(arg.getId())
));
```

### 10.4 Static Mocking

```java
try (var mockedUtils = mockStatic(KeycloakModelUtils.class)) {

    mockedUtils.when(() -> KeycloakModelUtils.runJobInTransaction(any(), any()))
        .thenAnswer(invocation -> null);

    // test code here

    mockedUtils.verify(() -> KeycloakModelUtils.runJobInTransaction(sessionFactory, factory));
}
```



## 11. Test Data Creation

### 11.1 Inline Object Creation

**RULE:** Create test data inline in the arrange section. No shared fixtures.

```java
// Simple objects
var event = new Event();
event.setType(EventType.LOGIN);
event.setRealmId("test-realm");

// Maps for configuration
var config = new MapConfiguration(Map.of(
    "url", "http://localhost:8080/events",
    "method", "POST"
));

// Or with HashMap for mutable maps
var map = new HashMap<String, Object>();
map.put(RetryUtils.ENABLED, true);
var config = new MapConfiguration(map);
```

### 11.2 Helper Methods

**RULE:** Private helper methods within test class for complex or repeated setup.

```java
private EventMessage createMessage(String eventId, String realm, String kind,
        String eventType, String contentType, byte[] eventBody,
        String resourceType, String operationType) {
    return new EventMessage(
        realm != null ? realm : "",
        eventId != null ? eventId : "",
        eventBody != null ? eventBody : EMPTY_BYTES,
        eventType != null ? eventType : "",
        contentType != null ? contentType : "",
        resourceType != null ? resourceType : "",
        kind,
        operationType != null ? operationType : "",
        Constants.SUCCESS);
}
```

### 11.3 Private Inner Classes

**RULE:** Use private static inner classes for test-specific types.

```java
private static class ComplexObject {
    String data;
    int number;

    ComplexObject(String data, int number) {
        this.data = data;
        this.number = number;
    }
}

private static class CustomCheckedException extends Exception {
    public CustomCheckedException(String message) {
        super(message);
    }
}

private static class TestJsonProcessingException extends JsonProcessingException {
    protected TestJsonProcessingException(String msg) {
        super(msg);
    }
}
```



## 12. Test Organization Within File

### 12.1 Logical Grouping

**RULE:** Group related tests. Use comment dividers for sections in large files.

```java
// =========================================================================
// ID
// =========================================================================

@Test
public void shouldHaveCorrectId() { ... }

// =========================================================================
// Header Constants
// =========================================================================

@Test
public void shouldHaveCorrectEventIdHeader() { ... }

@Test
public void shouldHaveCorrectEventTypeHeader() { ... }
```

### 12.2 Test Order

**PATTERN:** Happy path first, then edge cases, then error cases.

1. Basic success cases
2. Variations of success cases
3. Empty/null handling (returns default)
4. Error cases (throws exception)
5. Edge cases



## 13. Comments

**RULE:** A comment says what the code cannot: why something is done, or what unreadable data stands for. A comment that repeats the next line is removed.

| Comment | Allowed |
|------|---------|
| AAA section markers, `// act & assert`, `// cleanup` |  YES (REQUIRED) |
| Section marker with an explanation: `// assert - Jackson serializes null to "null"` |  YES |
| Section dividers in large files: `// =========` or `// region` |  YES |
| The reason: `// every pooled destination opens with a GET, so the number of requests before the event varies` |  YES |
| What data stands for: `// LOGOUT = LOG + OUT (3 characters) matches` |  YES |
| Steps of a long integration or end-to-end test: `// create the SNS topic` |  YES |
| A comment that repeats the code: `// create the keystore` above `createKeyStore()` |  NO |
| Javadoc |  NO, use `//` |
| TODO comments |  NO |



## 14. Exception Testing Patterns

### 14.1 Null Parameter Tests

```java
@Test
public void shouldThrowWhenNameNull() {

    // arrange

    var utils = new SomeUtils();

    // act

    var thrown = catchThrowable(() -> {
        utils.method(null, validParam);
    });

    // assert

    assertThat(thrown)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("name is required");
}
```

### 14.2 Empty/Blank String Tests

```java
@Test
public void shouldThrowWhenNameEmpty() {
    // ... 
    utils.method("", validParam);
    // ...
}

@Test
public void shouldThrowWhenNameBlank() {
    // ...
    utils.method("   ", validParam);
    // ...
}
```

### 14.3 Exception Message Verification

See [19.4](#194-exception-message-assertion).



## 15. Complete Test File Template

```java
package io.github.fortunen.kete.unittests.{category}.{classname};

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import io.github.fortunen.kete.{ClassUnderTest};

public class {methodName}Tests {

    @Test
    public void shouldSucceedWithValidInput() {

        // arrange

        var instance = new ClassUnderTest();
        var input = "valid-input";

        // act

        var result = instance.methodUnderTest(input);

        // assert

        assertThat(result).isEqualTo("expected");
    }

    @Test
    public void shouldThrowWhenInputNull() {

        // arrange

        var instance = new ClassUnderTest();

        // act

        var thrown = catchThrowable(() -> {
            instance.methodUnderTest(null);
        });

        // assert

        assertThat(thrown)
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("input is required");
    }

    @Test
    public void shouldReturnDefaultWhenInputEmpty() {

        // arrange

        var instance = new ClassUnderTest();

        // act

        var result = instance.methodUnderTest("");

        // assert

        assertThat(result).isEmpty();
    }
}
```



## 16. Anti-Patterns (NEVER USE)

| Anti-Pattern | Reason |
|--------------|--------|
| `@Mock` annotations | Use `mock()` method instead |
| `@InjectMocks` | Manual dependency injection |
| `@BeforeAll`, or a `static` instance that all tests change | One test can hide or cause the failure of another; see [18](#18-set-up-methods) |
| `@DisplayName` | Method name is self-documenting |
| `@ToString` on test class | Not needed |
| `@Nested` classes | One file per method |
| JUnit assertions | Use AssertJ |
| `assertThat(result).isNotNull()` as the only check | It passes for every wrong result; see [19.3](#193-assertion-completeness) |
| Checking that nothing happened while another thread is still working | The check runs too early and can never fail; see [19.6](#196-tests-that-can-fail) |
| Test fixtures / builders | Inline data creation |
| `@ParameterizedTest` | Separate explicit tests |
| Comments that repeat the code | See [13](#13-comments) |
| Testing constants/static fields | No utility - values are self-evident |
| Testing abstract classes directly | Test concrete implementations instead |
| Testing Lombok-generated constructors | Only test manually-written constructors with logic |
| Testing Lombok-generated getters/setters | Only test manually-written accessors with logic |
| Fully-qualified class names inline | Use import statements instead, unless two classes have the same name |
| Testcontainers `waitingFor()` with a `WaitStrategy` | Use SDK/HTTP/Socket readiness probes via Awaitility. Exception: HiveMQ and Pulsar in the outage tests, which open their port before they are ready and need the log message on slow CI runners |
| Setting `kete.enabled=true` in tests | `true` is the default; only set when testing `false` |
| Calling `.getMappedPort()` before `.start()` | Unstarted containers have no port mappings |
| `new ServerSocket(0)` for a port that is released and used again later | Docker or a reconnecting client can take it in between; use `PortUtils.findFreePort()` from `testutils/` |
| `new KafkaContainer(...)` | It can run its start script while Docker is still writing it (`Text file busy`); use `KafkaTestContainer` from `testutils/` |
| Readiness probes that ignore a lazy SDK result (e.g. `getPartitionIds()`) | Nothing is sent until the result is read, so the probe always passes; read it, e.g. with `.stream().toList()` |
| `toLowerCase()` / `toUpperCase()` without `Locale.ROOT` | It follows the language of the computer; `run-unit-tests.ps1 -Locale tr-TR` fails on it |
| Calling `destination.send()` without `destination.initialize()` first, in integration and end-to-end tests | Initialize sets up the connection and catches config errors early |



## 17. Checklist for New Test Files

- [ ] Package matches folder structure
- [ ] File name: `{methodName}Tests.java` or `{methodName}{Concern}Tests.java`
- [ ] Class name matches file name
- [ ] Static imports for AssertJ and Mockito
- [ ] Each test uses AAA comments
- [ ] Blank line after each section comment
- [ ] Use `var` for local variables
- [ ] Method name starts with `should`
- [ ] No `@BeforeAll` and no `static` instance shared by the tests
- [ ] No class-level annotations
- [ ] Use `catchThrowable` for exception testing
- [ ] Use `assertThat()` from AssertJ
- [ ] Use `mock()` not `@Mock`
- [ ] Test data created inline



## 18. Set-up Methods

Prefer to create what a test needs in its `// arrange` section. `@BeforeEach` and `@AfterEach` are right in unit tests in two cases:

- Every test in the file needs the same mocks. They are created again for each test, so nothing carries over.
- The test changes something shared by the whole JVM, such as the metrics registry, a logger or a class loader. `@AfterEach` puts it back even when the test fails. The same goes for a static cache: clear it before each test, otherwise a value that another test left there hides a fault.



## 19. Testing Philosophy & Quality Standards

### 19.1 Core Principles

Tests serve as **living documentation** of the system. They must:

1. **Document Behavior**: Tests can be read as a book when in doubt about what the code is supposed to do
2. **Protect Against Regression**: Guard the current system against future corruption if maintainers are not careful
3. **Ensure Quality**: Verify the correctness of the current system
4. **Provide Maximum Confidence**: Cover edge cases not just for coverage metrics, but for real-world confidence

### 19.2 Test Utility Requirements

**RULE:** Every test MUST have actual utility. No contrived scenarios.

| Requirement | Description |
|-------------|-------------|
| **Real-world scenarios** | Test realistic usage patterns, not artificial constructs |
| **Meaningful assertions** | Assert outcomes that matter to the system's behavior |
| **Edge case exploration** | Cover boundary conditions that could cause failures in production |
| **Failure mode testing** | Verify graceful handling of error conditions |

### 19.3 Assertion Completeness

**RULE:** Assert the FULL state of the outcome. Partial assertions are insufficient.

```java
//  BAD - Partial assertion
assertThat(result).isNotNull();

//  GOOD - Complete state verification
assertThat(result).isNotNull();
assertThat(result.getId()).isEqualTo("expected-id");
assertThat(result.getName()).isEqualTo("expected-name");
assertThat(result.isEnabled()).isTrue();
assertThat(result.getItems()).hasSize(3);
assertThat(result.getItems()).containsExactly("item1", "item2", "item3");
```

### 19.4 Exception Message Assertion

**RULE:** For a message that KETE writes, assert the exact type and the EXACT message. This documents the API contract.

```java
//  BAD - Only checking exception type
assertThat(thrown).isInstanceOf(IllegalStateException.class);

//  BAD - Partial message check
assertThat(thrown.getMessage()).contains("required");

//  GOOD - Exact message assertion
assertThat(thrown)
    .isInstanceOf(IllegalStateException.class)
    .hasMessage("url is required");
```

**Messages of Java or a library** change with their version and with the operating system (`The system cannot find the path specified` is Windows only). Assert the most specific type that is the same everywhere, and a part of the message only when it names the cause:

```java
assertThat(thrown).isInstanceOf(FileNotFoundException.class);
assertThat(thrown).hasMessageContaining("AWS_WEB_IDENTITY_TOKEN_FILE");
```

When KETE adds a library's text to its own, check KETE's part: `.hasMessageStartingWith("Malformed PEM content: ")`. Never settle for `Exception`, `Throwable` or `isNotNull()`.

A test that expects an error which makes no sense to a user is a sign of a bug, not something to write down.

### 19.5 AssertJ Expressiveness

**WHY AssertJ:** Chosen for its expressiveness (inspired by Shouldly in C#). Leverage the fluent API for clarity.

```java
// Leverage AssertJ's expressive assertions
assertThat(result)
    .isNotNull()
    .isInstanceOf(Configuration.class)
    .extracting(Configuration::isMetricsEnabled)
    .isEqualTo(false);

assertThat(routes)
    .hasSize(3)
    .extracting(Route::getName)
    .containsExactlyInAnyOrder("route-1", "route-2", "route-3");

assertThat(exception)
    .isInstanceOf(IllegalStateException.class)
    .hasMessage("bootstrap.servers is required")
    .hasNoCause();
```



### 19.6 Tests That Can Fail

**RULE:** Before you trust a new test, make the code wrong and see the test fail.

The usual trap is "nothing was sent" while another thread is still working. This passes even if the event is sent a moment later:

```java
//  BAD - runs before the other thread does
factory.accept(event);
verify(route, never()).send(any());

//  GOOD - the events are delivered on the calling thread, so the answer is final
factory.setEventExecutor(MoreExecutors.newDirectExecutorService());
factory.accept(event);
verify(route, never()).send(any());
```

`providerfactory/TestBase` sets this executor up. `run-mutation-tests.ps1` puts faults into the code and lists those that no unit test notices.



## 20. Serializer Testing Requirements

### 20.1 Round-Trip Verification

**RULE:** Serializer tests MUST parse the result to create a copy that is 100% compared to the input data.

```java
@Test
public void shouldSerializeAndDeserializeEventWithAllFields() {

    // arrange

    var serializer = new JsonSerializer();
    var event = new Event();
    event.setId("test-id");
    event.setType(EventType.LOGIN);
    event.setRealmId("test-realm");
    event.setUserId("test-user");
    event.setClientId("test-client");
    event.setSessionId("test-session");
    event.setIpAddress("192.168.1.1");
    event.setTime(1704067200000L);
    event.setDetails(Map.of("key1", "value1", "key2", "value2"));

    // act

    var serialized = serializer.serialize(event);

    // assert - Parse back and verify Complete equality

    var parsed = MAPPER.readTree(serialized);
    assertThat(parsed.get("id").asText()).isEqualTo("test-id");
    assertThat(parsed.get("type").asText()).isEqualTo("LOGIN");
    assertThat(parsed.get("realmId").asText()).isEqualTo("test-realm");
    assertThat(parsed.get("userId").asText()).isEqualTo("test-user");
    assertThat(parsed.get("clientId").asText()).isEqualTo("test-client");
    assertThat(parsed.get("sessionId").asText()).isEqualTo("test-session");
    assertThat(parsed.get("ipAddress").asText()).isEqualTo("192.168.1.1");
    assertThat(parsed.get("time").asLong()).isEqualTo(1704067200000L);
    assertThat(parsed.get("details").get("key1").asText()).isEqualTo("value1");
    assertThat(parsed.get("details").get("key2").asText()).isEqualTo("value2");
}
```

### 20.2 Edge Cases for Serializers

| Edge Case | Must Test |
|-----------|-----------|
| All fields populated |  |
| All fields null |  |
| Empty strings |  |
| Unicode characters |  |
| Special characters (newlines, tabs, quotes) |  |
| Very long strings |  |
| Nested structures |  |
| Null event/adminEvent object |  |



## 21. Destination Testing Requirements

### 21.1 Zero-IO Destination Unit Tests (CRITICAL)

**MANDATORY RULE:** Destination unit tests under `unittests/destinations/<destination>/` are **STRICTLY ZERO IO**. No containers, no servers, no server processes, no network connections, no Docker, no Testcontainers, no MockWebServer, no WireMock — nothing that performs any form of IO whatsoever.

**Why?** These tests validate message-building logic, header construction, template substitution, and payload encoding — all pure in-memory operations that do not need a live broker.

**How it works:**

1. Create the real `Destination` instance (e.g., `new NatsDestination()`)
2. Inject a **mock transport client** via the Lombok-generated setter (e.g., `destination.setConnection(mock(Connection.class))`)
3. Set fields directly to skip `doInitialize()` (which would attempt real IO); only `initializeTests` calls it, with the client library, its builder or its socket mocked
4. Mock the config to return `null` for content encoding/transfer encoding (unless testing those)
5. Call `send(message)` and verify the mock client received the correct API calls

**Test files per destination:**

```
unittests/destinations/<destination>/
    sendTests.java       ← tests send() → doSend() (message building, headers, template substitution, payload encoding)
    closeTests.java      ← tests close() → doClose() (verifies client cleanup on mocks)
    isHealthyTests.java  ← tests isHealthy()
    initializeTests.java ← tests doInitialize() with the client library mocked: how the client is built, the start-up check and its failures
```

**NEVER in these tests:**

- Start a container
- Open a socket or network connection
- Make an HTTP call
- Connect to a broker
- Use MockWebServer or WireMock
- Perform any operation that requires a running external process

**SCOPE:** This rule applies exclusively to tests under `package io.github.fortunen.kete.unittests.destinations`. Integration tests (`integrationtests/`) and E2E tests (`endtoendtests/`) are governed by the Integration & E2E Test Policy in section 21.2 below.

**Example (NatsDestination):**

```java
@Test
public void shouldSendMessageToSubject() throws Exception {

    // arrange

    var destination = new NatsDestination();
    var mockConnection = mock(Connection.class);
    destination.setConnection(mockConnection);
    destination.setSubject("test-subject");
    destination.setSubjectTemplated(false);
    destination.setCustomHeadersEntrySet(Set.of());

    var config = mock(NatsDestinationConfig.class);
    when(config.getContentEncoding()).thenReturn(null);
    when(config.getContentTransferEncoding()).thenReturn(null);
    destination.setConfig(config);

    var message = createMessage("test-event-id", "test-realm", Constants.EVENT, "LOGIN",
        "application/json", "{\"type\":\"LOGIN\"}".getBytes(StandardCharsets.UTF_8), null, null);

    // act

    destination.send(message);

    // assert

    verify(mockConnection).publish(eq("test-subject"), any(Headers.class), eq(message.eventBody()));
}
```

#### Unit Tests of the Destination Helper Classes

What a destination knows about its client library or protocol lives in `utils/XxxUtils`, and that is where it is tested: one test class per method under `unittests/utils/xxxutils/`, as for every other helper class. Mock the client library where a mock can show the mistake. Where it cannot (which bytes go out, which certificate is shown, what happens when the other side never answers), a test may talk to a small server in the same JVM on `127.0.0.1`. Containers and real services stay in the integration tests.

Look in `testutils/` before writing such a server:

| Helper | Stands in for |
|---|---|
| `RecordingHttpServer` | Any HTTP service, also with TLS and client certificates |
| `RecordingGrpcServer` | Any gRPC service |
| `RecordingWebSocketServer`, `FakeSocketioServer` | A WebSocket or Socket.IO server |
| `FakeKafka`, `FakeMqttServer`, `FakeNats`, `FakePostgresql`, `FakeSqlserver` | The broker or server, as far as logging in and a few answers |
| `FakeCloudTasks`, `RecordingAzureHttpClient` | Google Cloud Tasks and the Azure services |
| `SilentServer` | A server that accepts the connection and never answers |
| `TlsServer` | A server that accepts one TLS connection |

### 21.2 Integration & E2E Test Policy

**RULE:** Tests requiring containers or external services are **expensive**, so each destination has a small fixed set. Add one only for behaviour that a unit test cannot prove, such as a real login, a silent server or a broker outage, and list it here.

#### Integration Tests — 3 Per Destination

Each destination has **3 integration send tests** in a single `sendTests.java` file, with the exceptions listed below:

| Test | Purpose |
|------|---------|
| `shouldSend_NonTls` | Plain text connection (no TLS) |
| `shouldSend_Tls` | TLS — server auth only, client trusts server certificate |
| `shouldSend_mTls` | Mutual TLS — both client and server authenticate each other |

**File structure per destination:**

```
integrationtests/<destination>/
    TestBase.java        ← Container lifecycle, TLS/nginx helpers, configureDestination(), verification helpers
    sendTests.java       ← 3 tests: shouldSend_NonTls, shouldSend_Tls, shouldSend_mTls
    isHealthyTests.java  ← Broker-outage resilience test (for 11 of the destinations with a connection probe:
                            amqp091, mqtt3, mqtt5, nats, natsjetstream, postgresqlnotify,
                            postgresqlpgmq, pulsar, redispubsub, redisstream,
                            sqlserverservicebroker)
```

**No other integration test files** without a reason of this kind. The additions so far: Kafka, MQTT 3, MQTT 5 and SignalR have a container-free `initializeTests` that connects to a server that never answers (`SilentServer` from `testutils/`); Azure Event Hubs and Service Bus have only the plain test (the SDK manages TLS); SQL Server Service Broker has no mTLS test (SQL Server takes no client certificates) and adds tests for events that the server refuses or cannot deliver, because `SEND` itself reports neither; AMQP 1.0, PostgreSQL, Redis, SQL Server and WebSocket add two tests for hostname verification; AWS SQS adds one with a web identity token (LocalStack's STS); Azure Event Grid, Storage Queue and Web PubSub add one with a service that accepts the event and never answers (`MockWebServer`); Socket.IO adds one with several routes to one server; Redis Streams adds a cluster test; NATS adds `credentialsFileTests`; and ZeroMQ, whose `sendTests` covers its socket patterns (`PushPull`, `PublishSubscribe`, `PublishSubscribeWithEnvelope`, `CurveSecurity`, `ConnectMode`) instead of the TLS pair, because ZeroMQ uses CurveZMQ rather than TLS.

#### TLS Test Pattern (Emulator + Nginx)

```java
@Test
public void shouldSend_Tls() throws Exception {

    // arrange

    var tls = TlsMaterial.builder()
        .withEnabled(true)
        .withTrustStorePassword("changeit")
        .withKeyStorePassword("changeit")
        .withKeyPassword("changeit")
        .withServerHostNames(new String[] { "localhost", "127.0.0.1",
            "host.docker.internal", "kubernetes.docker.internal" })
        .build();

    startEmulatorOnNetwork();        // emulator on shared Docker network
    startNginxTlsProxy(tls, false);  // nginx with TLS in front of emulator
    createResources();               // create topic/queue/etc. via emulator API
    configureDestinationWithTls(tls); // point destination at nginx URL
    destination.initialize();

    var message = createMessage(...);

    // act

    destination.send(message);

    // assert - read back from emulator (plain HTTP) to verify delivery

    var received = readFromEmulator();
    assertThat(received).contains(expectedContent);
}
```

#### mTLS Test Pattern (Emulator + Nginx)

Same as TLS, but `startNginxTlsProxy(tls, true)` enables `ssl_verify_client on` in nginx, and `configureDestinationWithMtls(tls)` adds `tls.key-store.*` properties.

#### TLS Test Pattern (Native Broker TLS)

For brokers that natively support TLS (Redis, PostgreSQL, SQL Server, Kafka, MQTT, etc.), configure TLS directly on the broker container — no nginx needed:

```java
@Test
public void shouldSend_Tls() throws Exception {

    // arrange

    var tls = TlsMaterial.builder()
        .withEnabled(true)
        .withTrustStorePassword("changeit").withKeyStorePassword("changeit").withKeyPassword("changeit")
        .withServerHostNames(new String[] { "localhost", "127.0.0.1" })
        .build();

    startBrokerWithTls(tls);          // broker configured with server cert/key
    configureDestinationWithTls(tls); // point destination at broker's TLS port
    destination.initialize();

    // act + assert ...
}
```

#### Real Emulators Over Mocks

If an official emulator or emulator image exists for a destination system, integration and E2E tests **MUST** use it instead of MockWebServer.

| Destination | Emulator Image | Use MockWebServer? |
|---|---|---|
| Azure Storage Queue | `mcr.microsoft.com/azure-storage/azurite:3.37.0` | **No** — use Azurite |
| GCP Pub/Sub | `google/cloud-sdk:emulators` | **No** — use Pub/Sub emulator |
| HTTP Webhook | N/A (no emulator concept) | **Yes** — MockWebServer IS the target server |
| Redis | `redis:7-alpine` (pinned tags, never `latest`) | **No** — use real broker |
| PostgreSQL | `postgres:17-alpine` (`LISTEN`/`NOTIFY`), `ghcr.io/pgmq/pg18-pgmq:v1.13.2` (PGMQ) | **No** — use real server |
| SQL Server | `mcr.microsoft.com/mssql/server:2022-CU28-GDR1-ubuntu-22.04` (Developer edition: for development and testing only) | **No** — use real server |
| Kafka | `apache/kafka:3.8.0` | **No** — use real broker |
| MQTT | `hivemq/hivemq-ce:2024.3` (integration), `eclipse-mosquitto:2.0` (E2E) | **No** — use real broker |

**Why?** MockWebServer validates that your code sends HTTP requests matching your assumptions. A real emulator validates that those requests are actually understood and processed by the target system. Testing against mocks tests your fantasy; testing against emulators tests reality.

#### Nginx TLS Proxy for Emulators

Most emulators do not natively support TLS or mTLS. This is **not** a reason to skip TLS tests or fall back to MockWebServer. Instead, place an **nginx reverse proxy** (`nginx:1.27-alpine`) on a shared Docker network in front of the emulator:

```
┌──────────┐       TLS/mTLS       ┌───────────┐      plain HTTP      ┌────────────┐
│  Test /  │ ────────────────────► │   nginx   │ ──────────────────► │  Emulator  │
│  KETE    │   port 8443 (TLS)    │  :8443    │   emulator:PORT     │  :PORT     │
└──────────┘                      └───────────┘                      └────────────┘
```

**How it works:**

1. Emulator and nginx containers share a Docker `Network`
2. Nginx is configured with server certificate + key from `TlsMaterial`
3. For mTLS, nginx additionally requires client certificates (`ssl_verify_client on`)
4. Nginx proxies all requests to the emulator via plain HTTP using the Docker network alias
5. `shouldSend_NonTls` connects directly to the emulator (no nginx)
6. `shouldSend_Tls` and `shouldSend_mTls` connect through nginx

**Key distinction:** This approach is for emulators that **genuinely do not support TLS**. If a broker natively supports TLS (e.g., Mosquitto, Redis, Kafka), configure TLS on the broker itself — do not use nginx as a crutch to avoid figuring out the broker's TLS configuration.

#### Verification via Emulator APIs

After sending a message, **verify delivery by reading it back** from the emulator using its native API:

| Emulator | Verification Method |
|---|---|
| Azurite | `GET /{account}/{queue}/messages?peekonly=true` (SharedKey auth) |
| GCP Pub/Sub emulator | `POST /v1/projects/{project}/subscriptions/{sub}:pull` |
| Redis | `XRANGE` / `SUBSCRIBE` |
| PostgreSQL | `LISTEN` / `pgmq.read` |
| SQL Server | `SELECT` from the queue |
| Kafka | Consumer poll |

Do **NOT** rely on MockWebServer request recording to verify delivery. The test must prove the message actually arrived at and was accepted by the destination system.

#### E2E Tests — Exactly 1 Per Destination

Each destination has exactly **1 E2E test class** that verifies the full pipeline: Keycloak → KETE plugin → destination broker → message received. The additions are `RedisSentinelDestinationE2ETests`, `SerializersE2ETests`, `HttpDestinationOAuthE2ETests` (OAuth internal/external modes) and `MetricsE2ETests` (Keycloak `/metrics` exposure), which test cross-cutting features rather than a destination.

#### Reference Implementations

| Pattern | Reference |
|---|---|
| Emulator + nginx TLS proxy | `integrationtests/gcppubsubdestination/` (GCP Pub/Sub emulator) |
| Emulator + nginx TLS proxy | `integrationtests/gcpcloudtasksdestination/`, `integrationtests/grpcdestination/` |
| Native TLS on broker | `integrationtests/redispubsubdestination/`, `integrationtests/redisstreamdestination/` (Redis with native TLS) |
| Native TLS on server | `integrationtests/postgresqlnotifydestination/`, `integrationtests/postgresqlpgmqdestination/` (PostgreSQL with native TLS) |
| Native TLS on server, no mTLS | `integrationtests/sqlserverservicebrokerdestination/` (SQL Server with native TLS) |
| MockWebServer (target IS the server) | `integrationtests/httpdestination/` |



## 22. Edge Case Testing Requirements

### 22.1 Mandatory Edge Cases

Every method under test MUST have tests for:

| Category | Cases |
|----------|-------|
| **Null handling** | null input, null in collections, null nested objects |
| **Empty values** | empty string `""`, empty collections, empty arrays |
| **Blank values** | whitespace-only strings `"   "` |
| **Boundary values** | 0, -1, Integer.MAX_VALUE, Integer.MIN_VALUE |
| **Invalid formats** | malformed URLs, invalid JSON, unparseable numbers |
| **Concurrent access** | thread safety (where applicable) |
| **Resource exhaustion** | very large inputs, many items |

### 22.2 Example: Comprehensive Validation Testing

```java
// Test NULL
@Test
public void shouldThrowWhenValueNull() { ... }

// Test EMPTY
@Test
public void shouldThrowWhenValueEmpty() { ... }

// Test BLANK  
@Test
public void shouldThrowWhenValueBlank() { ... }

// Test VALID edge case
@Test
public void shouldAcceptSingleCharacterValue() { ... }

// Test BOUNDARY
@Test
public void shouldHandleMaxLengthValue() { ... }

// Test UNICODE
@Test
public void shouldHandleUnicodeCharacters() { ... }

// Test SPECIAL CHARS
@Test
public void shouldHandleSpecialCharacters() { ... }
```



## 23. Test as Documentation

### 23.1 Reading Tests Like a Book

Tests MUST be written so that a reader can understand the system's expected behavior without reading source code.

```java
@Test
public void shouldRejectEventWhenAllMatchersReject() {

    // arrange - with the default match mode (any), one accepting matcher would be enough

    var rejectMatcher1 = mock(Matcher.class);
    var rejectMatcher2 = mock(Matcher.class);
    when(rejectMatcher1.accept(anyString())).thenReturn(false);
    when(rejectMatcher2.accept(anyString())).thenReturn(false);

    var route = new Route();
    route.setEventMatchers(new Matcher[] { rejectMatcher1, rejectMatcher2 });

    // act

    var accepted = route.acceptEvent("LOGIN");

    // assert

    assertThat(accepted)
        .as("Event should be rejected when all matchers reject")
        .isFalse();
}
```

### 23.2 Test Naming as Documentation

Method names describe behavior, not implementation:

```java
//  BAD - Describes implementation
shouldCallValidateMethod()
shouldSetFieldToNull()

//  GOOD - Describes behavior
shouldRejectInvalidUrl()
shouldDefaultToTenSecondsWhenTimeoutNotSpecified()
shouldRetryThreeTimesBeforeFailingPermanently()
```



## 24. Regression Protection

### 24.1 Purpose

Tests exist to **protect against future corruption**. Every test should:

1. Verify a specific behavior that MUST NOT change
2. Fail loudly if a maintainer inadvertently breaks the contract
3. Provide clear error messages showing what was expected vs. what happened

### 24.2 Contract Verification

```java
@Test
public void shouldMaintainBackwardCompatibleDefaults() {

    // act

    var config = new Configuration();

    // assert - the documented defaults: changing them would break existing deployments

    assertThat(config.isMetricsEnabled())
        .as("Metrics must be disabled by default")
        .isFalse();

    assertThat(config.getRoutes())
        .as("Routes must default to empty array")
        .isEmpty();
}
```



## 25. Checklist for Comprehensive Tests

### 25.1 Per-Test Checklist

- [ ] Test has actual utility (not contrived)
- [ ] Blank line after method opening `{`
- [ ] `// arrange` with blank line before and after
- [ ] `// act` with blank line before and after
- [ ] `// assert` with blank line before and after
- [ ] No blank line before closing `}`
- [ ] Full state of outcome is asserted
- [ ] Exact messages of KETE's own exceptions are verified
- [ ] The test fails when the code is wrong
- [ ] AssertJ fluent API is leveraged for expressiveness

### 25.2 Per-Class Checklist

- [ ] Happy path tested
- [ ] Null inputs tested
- [ ] Empty inputs tested
- [ ] Blank string inputs tested (where applicable)
- [ ] Boundary values tested
- [ ] Error conditions tested with exact messages
- [ ] Tests read as documentation of expected behavior

### 25.3 Serializer-Specific Checklist

- [ ] Round-trip verification (serialize → parse → compare)
- [ ] All fields populated test
- [ ] All fields null test
- [ ] Unicode characters test
- [ ] Special characters test

### 25.4 Destination-Specific Checklist

- [ ] Configuration validation tests
- [ ] Unconnected/unreachable broker tests
- [ ] Connection failure handling tests
- [ ] HTTP: MockWebServer integration tests for full request/response verification
