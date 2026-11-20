package com.amadeus.aud.libraries.models.core.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.amadeus.aud.libraries.models.parsing.JsonSchemaHandler;
import com.amadeus.aud.libraries.models.parsing.JsonSchemaService;
import com.amadeus.aud.libraries.yaml.models.DeprecatedStatus;
import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CustomResourceDefinitionVersionTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final JsonSchemaService SCHEMAS = new JsonSchemaHandler();

  @Test
  void preservesSuppliedVersionMetadataAndMappings() {
    FieldMapping mapping = new FieldMapping(JsonPointer.compile("/spec/component"), "Component");
    List<FieldMapping> mappings = List.of(mapping);
    LocalDate blockingFrom = LocalDate.of(2026, 12, 31);
    Schema schema = SCHEMAS.compile(Map.of());
    CustomResourceDefinitionVersion version =
        new CustomResourceDefinitionVersion(
            "v1", DeprecatedStatus.ERROR, "Use v2", blockingFrom, schema, mappings);

    assertThat(version.name()).isEqualTo("v1");
    assertThat(version.deprecatedStatus()).isEqualTo(DeprecatedStatus.ERROR);
    assertThat(version.deprecatedMessage()).isEqualTo("Use v2");
    assertThat(version.deprecationBlockingFrom()).isEqualTo(blockingFrom);
    assertThat(version.schema()).isSameAs(schema);
    assertThat(version.mappings()).containsExactly(mapping);
  }

  @Test
  void preservesAbsentDeprecationMetadata() {
    CustomResourceDefinitionVersion version =
        new CustomResourceDefinitionVersion(
            "v1", null, null, null, SCHEMAS.compile(Map.of()), List.of());

    assertThat(version.deprecatedStatus()).isNull();
    assertThat(version.deprecatedMessage()).isNull();
    assertThat(version.deprecationBlockingFrom()).isNull();
    assertThat(version.mappings()).isEmpty();
  }

  @Test
  void validatesAgainstAnInlineDraft202012Schema() {
    Map<String, Object> schema =
        Map.of(
            "type",
            "object",
            "properties",
            Map.of("name", Map.of("type", "string", "minLength", 1)),
            "required",
            List.of("name"),
            "unevaluatedProperties",
            false);
    CustomResourceDefinitionVersion version = version(schema);
    JsonNode valid = MAPPER.valueToTree(Map.of("name", "tunnel"));
    JsonNode missingName = MAPPER.valueToTree(Map.of());
    JsonNode invalidType = MAPPER.valueToTree(Map.of("name", 42));
    JsonNode extraProperty = MAPPER.valueToTree(Map.of("name", "tunnel", "extra", true));

    assertThat(version.schema().validate(valid)).isEmpty();
    assertThat(version.schema().validate(missingName))
        .extracting(Error::getKeyword)
        .contains("required");
    assertThat(version.schema().validate(invalidType))
        .extracting(Error::getKeyword)
        .contains("type");
    assertThat(version.schema().validate(extraProperty))
        .extracting(Error::getKeyword)
        .contains("unevaluatedProperties");
  }

  @ParameterizedTest
  @MethodSource("validResourceMaps")
  void acceptsValidResourceMaps(Map<String, Object> resource) {
    CustomResourceDefinitionVersion version = version(resourceSchema());
    JsonNode input = MAPPER.valueToTree(resource);

    List<Error> errors = version.schema().validate(input);

    assertThat(errors).isEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidResourceMaps")
  void reportsInvalidResourceMaps(
      String description, Map<String, Object> resource, String expectedKeyword) {
    CustomResourceDefinitionVersion version = version(resourceSchema());
    JsonNode input = MAPPER.valueToTree(resource);

    List<Error> errors = version.schema().validate(input);

    assertThat(errors).as(description).extracting(Error::getKeyword).contains(expectedKeyword);
  }

  @Test
  void retainsTheSuppliedCompiledSchema() {
    Schema schema = SCHEMAS.compile(Map.of("type", "integer"));
    CustomResourceDefinitionVersion version =
        new CustomResourceDefinitionVersion("v1", null, null, null, schema, List.of());

    assertThat(version.schema()).isSameAs(schema);
    assertThat(version.schema().validate(MAPPER.valueToTree(42))).isEmpty();
    assertThat(version.schema().validate(MAPPER.valueToTree("dummy"))).isNotEmpty();
  }

  @Test
  void compilesSchemaIndependentlyOfLaterMapChanges() {
    Map<String, Object> schema = new HashMap<>(Map.of("type", "integer"));
    CustomResourceDefinitionVersion integerVersion = version(schema);

    schema.put("type", "string");
    CustomResourceDefinitionVersion stringVersion = version(schema);

    assertThat(integerVersion.schema().validate(MAPPER.valueToTree(42))).isEmpty();
    assertThat(integerVersion.schema().validate(MAPPER.valueToTree("dummy")))
        .extracting(Error::getKeyword)
        .contains("type");
    assertThat(stringVersion.schema().validate(MAPPER.valueToTree("dummy"))).isEmpty();
    assertThat(stringVersion.schema().validate(MAPPER.valueToTree(42)))
        .extracting(Error::getKeyword)
        .contains("type");
    assertThat(schema).containsExactlyEntriesOf(Map.of("type", "string"));
  }

  @Test
  void retainsAnEmptyCompiledSchemaWithoutChangingTheSource() {
    Map<String, Object> schema = Map.of();
    CustomResourceDefinitionVersion version = version(schema);

    assertThat(version.schema().validate(MAPPER.valueToTree(Map.of("anything", 42)))).isEmpty();
    assertThat(schema).isEmpty();
  }

  private static CustomResourceDefinitionVersion version(Map<String, Object> schema) {
    return new CustomResourceDefinitionVersion(
        "v1", null, null, null, SCHEMAS.compile(schema), List.of());
  }

  private static List<Map<String, Object>> validResourceMaps() {
    return List.of(
        Map.of("name", "dummy", "spec", Map.of("image", "example/service:1.0")),
        Map.of(
            "name",
            "dummy-service",
            "spec",
            Map.of(
                "image", "example/service:1.0", "replicas", 3, "ports", List.of(80, 443, 65535))));
  }

  private static List<Arguments> invalidResourceMaps() {
    return List.of(
        Arguments.of("empty resource", Map.of(), "required"),
        Arguments.of("missing spec", Map.of("name", "dummy"), "required"),
        Arguments.of("missing image", Map.of("name", "dummy", "spec", Map.of()), "required"),
        Arguments.of(
            "invalid name",
            Map.of("name", "Invalid Name", "spec", Map.of("image", "example/service:1.0")),
            "pattern"),
        Arguments.of(
            "empty image", Map.of("name", "dummy", "spec", Map.of("image", "")), "minLength"),
        Arguments.of(
            "string replicas",
            Map.of(
                "name", "dummy", "spec", Map.of("image", "example/service:1.0", "replicas", "3")),
            "type"),
        Arguments.of(
            "zero replicas",
            Map.of("name", "dummy", "spec", Map.of("image", "example/service:1.0", "replicas", 0)),
            "minimum"),
        Arguments.of(
            "out-of-range port",
            Map.of(
                "name",
                "dummy",
                "spec",
                Map.of("image", "example/service:1.0", "ports", List.of(65536))),
            "maximum"),
        Arguments.of(
            "string port",
            Map.of(
                "name",
                "dummy",
                "spec",
                Map.of("image", "example/service:1.0", "ports", List.of("443"))),
            "type"),
        Arguments.of(
            "unexpected nested property",
            Map.of(
                "name",
                "dummy",
                "spec",
                Map.of("image", "example/service:1.0", "unexpected", true)),
            "additionalProperties"),
        Arguments.of(
            "unexpected root property",
            Map.of(
                "name",
                "dummy",
                "spec",
                Map.of("image", "example/service:1.0"),
                "unexpected",
                true),
            "additionalProperties"));
  }

  private static Map<String, Object> resourceSchema() {
    return Map.of(
        "type",
        "object",
        "required",
        List.of("name", "spec"),
        "additionalProperties",
        false,
        "properties",
        Map.of(
            "name", Map.of("type", "string", "pattern", "^[a-z][a-z0-9-]*$"),
            "spec",
                Map.of(
                    "type",
                    "object",
                    "required",
                    List.of("image"),
                    "additionalProperties",
                    false,
                    "properties",
                    Map.of(
                        "image", Map.of("type", "string", "minLength", 1),
                        "replicas", Map.of("type", "integer", "minimum", 1),
                        "ports",
                            Map.of(
                                "type",
                                "array",
                                "items",
                                Map.of(
                                    "type", "integer",
                                    "minimum", 1,
                                    "maximum", 65535))))));
  }
}
