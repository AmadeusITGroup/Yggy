package com.amadeus.aud.libraries.checks.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.amadeus.aud.libraries.checker.models.Details;
import com.amadeus.aud.libraries.checker.models.Level;
import com.amadeus.aud.libraries.checker.models.Message;
import com.amadeus.aud.libraries.models.parsing.JsonSchemaHandler;
import com.amadeus.aud.libraries.models.parsing.JsonSchemaService;
import com.amadeus.aud.libraries.models.parsing.YamlService;
import com.amadeus.aud.libraries.yaml.models.ModelElement;
import com.amadeus.aud.libraries.yaml.models.V1Component;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionSpec;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.yaml.models.V1Metadata;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ModelsAnnotationsSchemasTest {
  private final ModelsAnnotations sut = new ModelsAnnotations(new JsonSchemaHandler());

  @Test
  void reportsAnUnsupportedCrdApiVersionThroughRecordValidation() {
    V1CustomResourceDefinition source =
        definition(new V1CustomResourceDefinitionVersion().name("v1"));
    V1CustomResourceDefinition invalid =
        new V1CustomResourceDefinition("v2", source.kind(), source.metadata(), source.spec());

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(invalid)));

    assertThat(messages)
        .singleElement()
        .satisfies((Message message) -> {
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.message().toString()).contains("apiVersion", "v1");
          assertThat(message.details()).isNotNull();
          assertThat(message.links()).hasSize(1);
        });
  }

  @Test
  void reportsUnsupportedReferencesForEachVersionWithoutAbortingTheCheck() {
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionVersion()
                .name("v1")
                .schema(Map.of("$ref", "#/$defs/missing")),
            new V1CustomResourceDefinitionVersion().name("v2").schema(Map.of("$ref", "#missing")),
            new V1CustomResourceDefinitionVersion().name("v3").schema(Map.of("type", "object")));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .hasSize(2)
        .allSatisfy((Message message) -> {
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.level()).isEqualTo(Level.ERROR);
          assertThat(message.details()).isNotNull();
          assertThat(message.links()).hasSize(1);
        })
        .anySatisfy(message ->
            assertThat(message.message().toString()).contains("version 'v1'", "#/$defs/missing"))
        .anySatisfy(message ->
            assertThat(message.message().toString()).contains("version 'v2'", "#missing"))
        .noneSatisfy(message -> assertThat(message.message().toString()).contains("version 'v3'"));
  }

  @Test
  void reportsUnsupportedEmbeddedDialectsWithoutAbortingTheCheck() {
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionVersion()
                .name("v1")
                .schema(
                    Map.of(
                        "properties",
                        Map.of(
                            "child",
                            Map.of(
                                "$id", "https://example.invalid/child",
                                "$schema", "http://json-schema.org/draft-07/schema#",
                                "type", "object")))),
            new V1CustomResourceDefinitionVersion()
                .name("v2")
                .schema(
                    Map.of(
                        "properties",
                        Map.of(
                            "child",
                            Map.of(
                                "$id", "https://example.invalid/child",
                                "$schema", "https://example.invalid/dialect",
                                "type", "object")))),
            new V1CustomResourceDefinitionVersion().name("v3").schema(Map.of("type", "object")));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .hasSize(2)
        .allSatisfy((Message message) -> {
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.level()).isEqualTo(Level.ERROR);
          assertThat(message.message().toString())
              .contains("/properties/child/$schema", "Only Draft 2020-12 is supported");
        })
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v1'"))
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v2'"))
        .noneSatisfy(message -> assertThat(message.message().toString()).contains("version 'v3'"));
  }

  @Test
  void reportsCompilationFailuresForEachVersionWithoutAbortingTheCheck() throws IOException {
    V1CustomResourceDefinitionVersion overflowing =
        new YamlService()
            .getMapper()
            .readValue(
                """
                name: v2
                schema:
                  multipleOf: 1e309
                """,
                V1CustomResourceDefinitionVersion.class);
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionVersion().name("v1").schema(Map.of("$id", "relative")),
            overflowing,
            new V1CustomResourceDefinitionVersion().name("v3").schema(Map.of("type", "object")));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(overflowing.getSchema()).containsEntry("multipleOf", Double.POSITIVE_INFINITY);
    assertThat(messages)
        .hasSize(2)
        .allSatisfy((Message message) -> {
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.level()).isEqualTo(Level.ERROR);
          assertThat(message.details()).isNotNull();
          assertThat(message.links()).hasSize(1);
        })
        .anySatisfy(message ->
            assertThat(message.message().toString()).contains("version 'v1'", "/$id", "relative"))
        .anySatisfy(message ->
            assertThat(message.message().toString())
                .contains("version 'v2'", "Schema compilation failed", "Infinite or NaN"))
        .noneSatisfy(message -> assertThat(message.message().toString()).contains("version 'v3'"));
  }

  @Test
  void reportsUnknownKeywordsForEachVersionWithoutAbortingTheCheck() {
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionVersion()
                .name("v1")
                .schema(Map.of("type", "integer", "min", 1)),
            new V1CustomResourceDefinitionVersion()
                .name("v2")
                .schema(Map.of("type", "object", "x-custom-keyword", true)),
            new V1CustomResourceDefinitionVersion()
                .name("v3")
                .schema(Map.of("type", "integer", "minimum", 1)));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .hasSize(2)
        .allSatisfy((Message message) -> {
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.level()).isEqualTo(Level.ERROR);
          assertThat(message.message().toString()).contains("unknown").doesNotContain("null:");
        })
        .anySatisfy(
            message -> assertThat(message.message().toString()).contains("version 'v1'", "min"))
        .anySatisfy(message ->
            assertThat(message.message().toString()).contains("version 'v2'", "x-custom-keyword"))
        .noneSatisfy(message -> assertThat(message.message().toString()).contains("version 'v3'"));
  }

  @Test
  void delegatesSchemaValidationToTheInjectedService() {
    Map<String, Object> schema = Map.of("type", "dummy");
    V1CustomResourceDefinition definition =
        definition(new V1CustomResourceDefinitionVersion().name("v1").schema(schema));
    JsonSchemaService service = mock(JsonSchemaService.class);
    when(service.validate(schema)).thenReturn(List.of());
    ModelsAnnotations checker = new ModelsAnnotations(service);

    Collection<Message> messages =
        checker.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages).isEmpty();
    verify(service).validate(same(schema));
    verifyNoMoreInteractions(service);
  }

  @Test
  void reportsTtYamlSchemaErrorOnce() {
    V1CustomResourceDefinition definition = ttDefinition();

    Collection<Message> messages =
        sut.check("Application 1", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .singleElement()
        .satisfies((Message message) -> {
          assertThat(message.level()).isEqualTo(Level.ERROR);
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.message().toString())
              .contains("version 'v1'", "/properties/sushine", "null found");
        });
  }

  @Test
  void doesNotRepeatTtYamlErrorForOtherDefinitions() {
    List<ModelElement> definitions = new ArrayList<>();
    definitions.add(ttDefinition());
    for (int index = 0; index < 7; index++) {
      V1CustomResourceDefinition valid =
          definition(
              new V1CustomResourceDefinitionVersion().name("v1").schema(Map.of("type", "object")));
      valid.getMetadata().setName("valid-definition-" + index);
      valid.getMetadata().setScope("Application 1");
      definitions.add(valid);
    }

    Collection<Message> messages =
        sut.check("Application 1", Map.of(V1CustomResourceDefinition.class, definitions));

    assertThat(messages)
        .singleElement()
        .satisfies(
            message -> assertThat(message.message().toString()).contains("/properties/sushine"));
  }

  @Test
  void preservesErrorsForDifferentSchemaPaths() {
    Map<String, Object> properties = new LinkedHashMap<>();
    properties.put("first", null);
    properties.put("second", null);
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionVersion()
                .name("v1")
                .schema(Map.of("type", "object", "properties", properties)));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .hasSize(2)
        .anySatisfy(
            message -> assertThat(message.message().toString()).contains("/properties/first"))
        .anySatisfy(
            message -> assertThat(message.message().toString()).contains("/properties/second"));
  }

  @Test
  void preservesTheSameErrorForDifferentDefinitions() {
    V1CustomResourceDefinition first = ttDefinition();
    V1CustomResourceDefinition second = ttDefinition();
    second.getMetadata().setName("SecondTest");

    Collection<Message> messages =
        sut.check(
            "Application 1", Map.of(V1CustomResourceDefinition.class, List.of(first, second)));

    assertThat(messages)
        .extracting(Message::details)
        .containsExactly(
            new Details("Application 1", "CustomResourceDefinition", "Test"),
            new Details("Application 1", "CustomResourceDefinition", "SecondTest"));
  }

  @Test
  void preservesTheSameErrorForDifferentVersions() {
    V1CustomResourceDefinition source = ttDefinition();
    V1CustomResourceDefinitionVersion first = source.spec().versions().getFirst();
    V1CustomResourceDefinition definition =
        new V1CustomResourceDefinition(
            source.apiVersion(),
            source.kind(),
            source.metadata(),
            new V1CustomResourceDefinitionSpec(
                source.spec().kind(),
                List.of(
                    first,
                    new V1CustomResourceDefinitionVersion().name("v2").schema(first.getSchema()))));

    Collection<Message> messages =
        sut.check("Application 1", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .hasSize(2)
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v1'"))
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v2'"));
  }

  @Test
  void reportsDomainCheckId() {
    assertThat(sut.id()).isEqualTo("DOM00001");
  }

  @Test
  void acceptsEmptyDomainData() {
    assertThat(sut.check("Network", Map.of())).isEmpty();
  }

  @Test
  void acceptsOtherKindsWithValidAnnotations() {
    V1Component component =
        new V1Component()
            .apiVersion("v1")
            .metadata(new V1Metadata().name("dummy-component").scope("Network"));

    assertThat(sut.check("Network", Map.of(V1Component.class, List.of(component)))).isEmpty();
  }

  @Test
  void acceptsEmptyKindCollections() {
    assertThat(sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of()))).isEmpty();
  }

  @Test
  void annotationValidationRejectsDefinitionWithoutVersions() {
    V1CustomResourceDefinition definition = definition();

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .singleElement()
        .satisfies(message ->
            assertThat(message.message().toString()).contains("spec.versions", "size must be"));
  }

  @ParameterizedTest
  @MethodSource("validSchemas")
  void acceptsValidSchemas(Map<String, Object> schema) {
    V1CustomResourceDefinition definition =
        definition(new V1CustomResourceDefinitionVersion().name("v1").schema(schema));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages).isEmpty();
    assertThat(definition.getSpec().versions().getFirst().getSchema()).isEqualTo(schema);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidSchemas")
  void rejectsInvalidSchemas(String description, Map<String, Object> schema, String field) {
    V1CustomResourceDefinition definition =
        definition(new V1CustomResourceDefinitionVersion().name("v1").schema(schema));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages).as(description).isNotEmpty();
    assertThat(messages)
        .allSatisfy((Message message) -> {
          assertThat(message.level()).isEqualTo(Level.ERROR);
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.message().toString()).contains("version 'v1'");
          assertThat(message.details()).isNotNull();
          assertThat(message.links())
              .singleElement()
              .satisfies(link -> assertThat(link.getPath()).isEqualTo("/tmp/definitions.yaml:7"));
        });
    assertThat(messages)
        .anySatisfy(message -> assertThat(message.message().toString()).contains(field));
  }

  @Test
  void checksEveryVersionAfterAnInvalidSchema() {
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionVersion().name("v1").schema(Map.of("type", "dummy")),
            new V1CustomResourceDefinitionVersion().name("v2").schema(Map.of("minLength", -1)),
            new V1CustomResourceDefinitionVersion().name("v3").schema(Map.of("type", "object")));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v1'"))
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v2'"))
        .noneSatisfy(message -> assertThat(message.message().toString()).contains("version 'v3'"));
  }

  @Test
  void annotationValidationRejectsNullSchema() {
    V1CustomResourceDefinition definition =
        definition(new V1CustomResourceDefinitionVersion().name("v1").schema(null));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .singleElement()
        .satisfies((Message message) -> {
          assertThat(message.level()).isEqualTo(Level.ERROR);
          assertThat(message.code()).hasToString("DOM00001");
          assertThat(message.message()).hasToString("spec.versions[0].schema must not be null");
        });
  }

  @Test
  void doesNotValidateSchemasWhenAnnotationsFail() {
    JsonSchemaService service = mock(JsonSchemaService.class);
    ModelsAnnotations checker = new ModelsAnnotations(service);
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionVersion()
                .name("invalid-version")
                .schema(Map.of("type", "dummy")));

    Collection<Message> messages =
        checker.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .singleElement()
        .satisfies(
            message -> assertThat(message.message().toString()).contains("spec.versions[0].name"));
    verifyNoInteractions(service);
  }

  @Test
  void reportsMissingSpec() {
    V1CustomResourceDefinition source = definition();
    V1CustomResourceDefinition definition =
        new V1CustomResourceDefinition(source.apiVersion(), source.kind(), source.metadata(), null);

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .singleElement()
        .satisfies(message -> assertThat(message.message()).hasToString("spec must not be null"));
  }

  @Test
  void reportsMissingVersions() {
    V1CustomResourceDefinition definition =
        definition(new V1CustomResourceDefinitionSpec("Dummy", null));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .singleElement()
        .satisfies(
            message -> assertThat(message.message()).hasToString("spec.versions must not be null"));
  }

  @Test
  void reportsNullVersionAndContinuesChecking() {
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionSpec(
                "Dummy",
                Arrays.asList(
                    null,
                    new V1CustomResourceDefinitionVersion()
                        .name("v2")
                        .schema(Map.of("minLength", -1)))));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(definition)));

    assertThat(messages)
        .anySatisfy(message ->
            assertThat(message.message()).hasToString("spec.versions[0] must not be null"))
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v2'"));
  }

  @Test
  void checksAllDefinitionsInTheDomain() {
    V1CustomResourceDefinition first =
        definition(
            new V1CustomResourceDefinitionVersion().name("v1").schema(Map.of("type", "dummy")));
    V1CustomResourceDefinition second =
        definition(
            new V1CustomResourceDefinitionVersion().name("v2").schema(Map.of("minLength", -1)));

    Collection<Message> messages =
        sut.check("Network", Map.of(V1CustomResourceDefinition.class, List.of(first, second)));

    assertThat(messages)
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v1'"))
        .anySatisfy(message -> assertThat(message.message().toString()).contains("version 'v2'"));
  }

  private static List<Map<String, Object>> validSchemas() {
    return List.of(
        Map.of(),
        Map.of("type", "object"),
        Map.of(
            "type",
            "object",
            "properties",
            Map.of(
                "name", Map.of("type", "string", "minLength", 1),
                "enabled", Map.of("type", "boolean")),
            "required",
            List.of("name"),
            "additionalProperties",
            false),
        Map.of(
            "$schema", "https://json-schema.org/draft/2020-12/schema",
            "$defs", Map.of("name", Map.of("type", "string")),
            "properties", Map.of("name", Map.of("type", "string"))),
        Map.of("properties", Map.of("blocked", false)),
        Map.of("type", "object", "default", Map.of("x-custom-keyword", true)));
  }

  private static V1CustomResourceDefinition ttDefinition() {
    Map<String, Object> properties = new LinkedHashMap<>();
    properties.put("sushine", null);
    properties.put(
        "spec",
        Map.of(
            "type", "object",
            "properties",
                Map.of(
                    "color", Map.of("type", "string"),
                    "size", Map.of("type", "integer"),
                    "component_ref",
                        Map.of(
                            "description",
                            "Special object form to define references to other objects",
                            "type",
                            "object",
                            "properties",
                            Map.of(
                                "id", Map.of("type", "string"),
                                "kind", Map.of("type", "string", "enum", List.of("component")),
                                "version",
                                    Map.of(
                                        "description", "Default to v1 if unset.",
                                        "type", "string",
                                        "enum", List.of("v1"))),
                            "required",
                            List.of("kind", "id"))),
            "required", List.of("color", "size")));
    V1CustomResourceDefinition definition =
        definition(
            new V1CustomResourceDefinitionSpec(
                "SuperKind",
                List.of(
                    new V1CustomResourceDefinitionVersion()
                        .name("v1")
                        .schema(Map.of("type", "object", "properties", properties))
                        .mappings(List.of()))));
    definition.getMetadata().setName("Test");
    definition.getMetadata().setScope("Application 1");
    return definition;
  }

  private static List<Arguments> invalidSchemas() {
    return List.of(
        Arguments.of(
            "unknown keywords are rejected",
            Map.of("type", "object", "x-custom-keyword", true),
            "x-custom-keyword"),
        Arguments.of("invalid type", Map.of("type", "dummy"), "/type"),
        Arguments.of("required is not an array", Map.of("required", "name"), "/required"),
        Arguments.of(
            "invalid nested type",
            Map.of("properties", Map.of("name", Map.of("type", "dummy"))),
            "/properties/name/type"),
        Arguments.of(
            "property is not a schema",
            Map.of("properties", Map.of("name", 42)),
            "/properties/name"),
        Arguments.of("negative length", Map.of("minLength", -1), "/minLength"),
        Arguments.of("invalid regular expression", Map.of("pattern", "["), "/pattern"),
        Arguments.of("invalid dialect value", Map.of("$schema", 42), "/$schema"),
        Arguments.of(
            "custom dialect cannot override the fixed draft",
            Map.of("$schema", "https://example.invalid/dialect"),
            "Only Draft 2020-12 is supported"),
        Arguments.of(
            "older draft cannot override the fixed draft",
            Map.of("$schema", "http://json-schema.org/draft-07/schema#", "type", "object"),
            "Only Draft 2020-12 is supported"),
        Arguments.of(
            "tuple syntax is invalid in Draft 2020-12",
            Map.of("items", List.of(Map.of("type", "string"))),
            "/items"));
  }

  private static V1CustomResourceDefinition definition(
      V1CustomResourceDefinitionVersion... versions) {
    return definition(new V1CustomResourceDefinitionSpec("Dummy", List.of(versions)));
  }

  private static V1CustomResourceDefinition definition(V1CustomResourceDefinitionSpec spec) {
    V1Metadata metadata =
        new V1Metadata()
            .name("dummy-definitions")
            .scope("Network")
            .putLabelsItem(YamlService.LOCATION_LABEL, "/tmp/definitions.yaml:7");
    return new V1CustomResourceDefinition("v1", "CustomResourceDefinition", metadata, spec);
  }
}
