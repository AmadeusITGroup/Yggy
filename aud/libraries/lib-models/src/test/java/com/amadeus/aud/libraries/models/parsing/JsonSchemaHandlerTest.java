package com.amadeus.aud.libraries.models.parsing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class JsonSchemaHandlerTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private final JsonSchemaService sut = new JsonSchemaHandler();

  @Test
  void compilesSchemaForValidatingInstances() {
    Map<String, Object> schema =
        Map.of(
            "type",
            "object",
            "properties",
            Map.of("name", Map.of("type", "string")),
            "required",
            List.of("name"),
            "unevaluatedProperties",
            false);

    Schema compiled = sut.compile(schema);

    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("name", "dummy")))).isEmpty();
    assertThat(compiled.validate(MAPPER.valueToTree(Map.of())))
        .extracting(Error::getKeyword)
        .contains("required");
    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("name", 42))))
        .extracting(Error::getKeyword)
        .contains("type");
    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("name", "dummy", "extra", true))))
        .extracting(Error::getKeyword)
        .contains("unevaluatedProperties");
  }

  @Test
  void compilesInlineSchemaWithAnExplicitDraft202012Declaration() {
    Map<String, Object> schema =
        Map.of(
            "$schema",
            "https://json-schema.org/draft/2020-12/schema",
            "properties",
            Map.of("name", Map.of("type", "string", "minLength", 1)));

    Schema compiled = sut.compile(schema);

    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("name", "dummy")))).isEmpty();
    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("name", ""))))
        .extracting(Error::getKeyword)
        .contains("minLength");
  }

  @Test
  void compilesAnEmptySchema() {
    Schema compiled = sut.compile(Map.of());

    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("anything", 42)))).isEmpty();
    assertThat(compiled.validate(MAPPER.valueToTree(42))).isEmpty();
  }

  @Test
  void rejectsMinInsteadOfSilentlyIgnoringAnIntegerConstraint() {
    Map<String, Object> schema = Map.of("type", "integer", "min", 1);

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies((Error error) -> {
          assertThat(error.getMessage()).contains("min", "unknown");
          assertThat(error.getInstanceLocation()).isNotNull();
          assertThat(error.getEvaluationPath()).isNotNull();
          assertThat(error.getSchemaLocation()).isNotNull();
        });
    assertThatThrownBy(() -> sut.compile(schema))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("min")
        .hasMessageContaining("unknown");
  }

  @Test
  void acceptsAndEnforcesTheStandardMinimumKeyword() {
    Map<String, Object> schema = Map.of("type", "integer", "minimum", 1);

    List<Error> errors = sut.validate(schema);
    Schema compiled = sut.compile(schema);

    assertThat(errors).isEmpty();
    assertThat(compiled.validate(MAPPER.valueToTree(1))).isEmpty();
    assertThat(compiled.validate(MAPPER.valueToTree(0)))
        .extracting(Error::getKeyword)
        .contains("minimum");
  }

  @ParameterizedTest
  @ValueSource(strings = {"properties", "$defs", "definitions"})
  void rejectsUnknownKeywordsInNestedSchemas(String keyword) {
    Map<String, Object> schema =
        Map.of(keyword, Map.of("count", Map.of("type", "integer", "min", 1)));

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies(error -> assertThat(error.getMessage()).contains("min", "unknown"));
    assertThatThrownBy(() -> sut.compile(schema))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("min");
  }

  @ParameterizedTest
  @ValueSource(strings = {"const", "default", "enum", "examples"})
  void permitsUnknownKeywordNamesInsideLiteralData(String keyword) {
    Map<String, Object> literal = Map.of("min", 1, "x-custom-keyword", true);
    Object value =
        "enum".equals(keyword) || "examples".equals(keyword) ? List.of(literal) : literal;
    Map<String, Object> schema = Map.of(keyword, value);

    assertThat(sut.validate(schema)).isEmpty();
    assertThat(sut.compile(schema).getSchemaNode()).isEqualTo(MAPPER.valueToTree(schema));
  }

  @Test
  void permitsUnknownKeywordNamesAsOrdinaryPropertyNames() {
    Map<String, Object> schema =
        Map.of(
            "properties",
            Map.of(
                "min", Map.of("type", "integer"),
                "x-custom-keyword", Map.of("type", "boolean")));

    assertThat(sut.validate(schema)).isEmpty();
    assertThat(sut.compile(schema).getSchemaNode()).isEqualTo(MAPPER.valueToTree(schema));
  }

  @Test
  void compiledSchemaIsIndependentOfLaterMapChanges() {
    Map<String, Object> schema = new LinkedHashMap<>(Map.of("type", "integer"));

    Schema integers = sut.compile(schema);
    schema.put("type", "string");
    Schema strings = sut.compile(schema);

    assertThat(integers.validate(MAPPER.valueToTree(42))).isEmpty();
    assertThat(integers.validate(MAPPER.valueToTree("dummy"))).isNotEmpty();
    assertThat(strings.validate(MAPPER.valueToTree("dummy"))).isEmpty();
    assertThat(strings.validate(MAPPER.valueToTree(42))).isNotEmpty();
    assertThat(schema).containsExactlyEntriesOf(Map.of("type", "string"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"http://json-schema.org/draft-07/schema#", "https://example.invalid/dialect"})
  void compilationCannotChangeTheFixedDraft(String dialect) {
    Map<String, Object> schema = Map.of("$schema", dialect, "type", "object");

    assertThatThrownBy(() -> sut.compile(schema))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("Only Draft 2020-12 is supported");
  }

  @Test
  void rejectsReferencesBeforeCompilation() {
    Map<String, Object> schema = Map.of("$ref", "#/$defs/missing");

    assertThatThrownBy(() -> sut.compile(schema))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("references are not supported");
  }

  @Test
  void rejectsReferenceDuringValidationBeforeCompilation() {
    Map<String, Object> schema = Map.of("$ref", "#/$defs/missing");

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies((Error error) -> {
          assertThat(error.getKeyword()).isEqualTo("$ref");
          assertThat(error.getInstanceLocation().toString()).isEqualTo("/$ref");
          assertThat(error.getMessage()).contains("#/$defs/missing");
          assertThat(error.getMessage()).contains("references are not supported");
        });
  }

  @Test
  void rejectsEveryReferenceEvenWhenLocalAndExternalReferencesAreMixed() {
    Map<String, Object> schema =
        Map.of(
            "allOf",
            List.of(
                Map.of("$ref", "https://example.invalid/shared-schema"),
                Map.of("$ref", "#/$defs/missing")));

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .hasSize(2)
        .allSatisfy(
            error -> assertThat(error.getMessage()).contains("references are not supported"))
        .extracting(error -> error.getInstanceLocation().toString())
        .containsExactlyInAnyOrder("/allOf/0/$ref", "/allOf/1/$ref");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://example.invalid/shared-schema",
        "file:///nonexistent/shared-schema.json",
        "../shared-schema.json#/$defs/name"
      })
  void rejectsExternalReferencesWithoutFetchingTheirDocuments(String reference) {
    assertThat(sut.validate(Map.of("$ref", reference)))
        .singleElement()
        .satisfies(error -> assertThat(error.getMessage()).contains(reference, "not supported"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("validLocalReferenceSchemas")
  void rejectsEvenResolvableLocalReferences(String description, Map<String, Object> schema) {
    assertThat(sut.validate(schema))
        .as(description)
        .isNotEmpty()
        .allSatisfy(
            error -> assertThat(error.getMessage()).contains("references are not supported"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidLocalReferenceSchemas")
  void rejectsInvalidLocalReferences(
      String description, Map<String, Object> schema, String reference) {
    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .as(description)
        .isNotEmpty()
        .anySatisfy(error -> assertThat(error.getMessage()).contains(reference));
  }

  @Test
  void doesNotInterpretReferenceShapedLiteralValuesAsSchemas() {
    Map<String, Object> literal = Map.of("$ref", "#/$defs/missing");
    Map<String, Object> schema =
        Map.of("const", literal, "default", literal, "examples", List.of(literal));

    assertThat(sut.validate(schema)).isEmpty();
    assertThat(sut.compile(schema).getSchemaNode()).isEqualTo(MAPPER.valueToTree(schema));
  }

  @Test
  void permitsReferenceKeywordNamesAsOrdinaryPropertyNames() {
    Map<String, Object> schema =
        Map.of(
            "type",
            "object",
            "properties",
            Map.of(
                "$ref", Map.of("type", "string"),
                "$dynamicRef", Map.of("type", "string"),
                "$schema", Map.of("type", "string")));

    assertThat(sut.validate(schema)).isEmpty();
    assertThat(sut.compile(schema).getSchemaNode()).isEqualTo(MAPPER.valueToTree(schema));
  }

  @ParameterizedTest
  @ValueSource(strings = {"$ref", "$dynamicRef", "$recursiveRef"})
  void rejectsAllReferenceKeywordsDuringValidationAndCompilation(String keyword) {
    Map<String, Object> schema =
        Map.of("$defs", Map.of("name", Map.of("type", "string")), keyword, "#/$defs/name");

    assertThat(sut.validate(schema))
        .singleElement()
        .satisfies(error -> assertThat(error.getKeyword()).isEqualTo(keyword));
    assertThatThrownBy(() -> sut.compile(schema))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("references are not supported");
  }

  @Test
  void acceptsAnEmptySchema() {
    assertThat(sut.validate(Map.of())).isEmpty();
  }

  @Test
  void acceptsDraft202012SchemaWithoutChangingTheMap() {
    Map<String, Object> schema =
        Map.of(
            "$schema",
            "https://json-schema.org/draft/2020-12/schema",
            "type",
            "object",
            "$defs",
            Map.of("name", Map.of("type", "string", "minLength", 1)),
            "properties",
            Map.of("name", Map.of("type", "string", "minLength", 1)),
            "required",
            List.of("name"),
            "unevaluatedProperties",
            false);

    List<Error> errors = sut.validate(schema);

    assertThat(errors).isEmpty();
    assertThat(schema).hasSize(6).containsEntry("required", List.of("name"));
  }

  @Test
  void rejectsReferencedResourceSchemasWithoutResolvingThem() {
    Map<String, Object> schema = Map.of("$ref", "https://example.invalid/shared-schema");

    assertThat(sut.validate(schema))
        .singleElement()
        .satisfies(
            error -> assertThat(error.getMessage()).contains("references are not supported"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidSchemas")
  void reportsInvalidSchemaValues(String description, Map<String, Object> schema, String location) {
    List<Error> errors = sut.validate(schema);

    assertThat(errors).as(description).isNotEmpty();
    assertThat(errors)
        .anySatisfy(
            error -> assertThat(error.getInstanceLocation().toString()).isEqualTo(location));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"http://json-schema.org/draft-07/schema#", "https://example.invalid/dialect"})
  void rejectsDeclarationsThatChangeTheFixedDraft(String dialect) {
    List<Error> errors = sut.validate(Map.of("$schema", dialect, "type", "object"));

    assertThat(errors)
        .singleElement()
        .satisfies((Error error) -> {
          assertThat(error.getKeyword()).isEqualTo("$schema");
          assertThat(error.getInstanceLocation().toString()).isEqualTo("/$schema");
          assertThat(error.getEvaluationPath()).isNotNull();
          assertThat(error.getSchemaLocation()).isNotNull();
          assertThat(error.getMessage()).contains("Only Draft 2020-12 is supported");
        });
  }

  @Test
  void rejectsEmbeddedResourceDialectBeforeCompilation() {
    Map<String, Object> schema =
        Map.of(
            "properties",
            Map.of(
                "child",
                Map.of(
                    "$id", "https://example.invalid/child",
                    "$schema", "http://json-schema.org/draft-07/schema#",
                    "type", "object")));

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies((Error error) -> {
          assertThat(error.getKeyword()).isEqualTo("$schema");
          assertThat(error.getInstanceLocation().toString()).isEqualTo("/properties/child/$schema");
          assertThat(error.getMessage()).contains("Only Draft 2020-12 is supported");
        });
    assertThatThrownBy(() -> sut.compile(schema))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("Only Draft 2020-12 is supported");
  }

  @ParameterizedTest
  @ValueSource(strings = {"const", "default", "examples"})
  void permitsDialectDeclarationsInLiteralData(String keyword) {
    Map<String, Object> literal =
        Map.of(
            "$id", "https://example.invalid/literal",
            "$schema", "http://json-schema.org/draft-07/schema#");
    Object value = "examples".equals(keyword) ? List.of(literal) : literal;
    Map<String, Object> schema =
        Map.of(
            keyword,
            value,
            "properties",
            Map.of("child", Map.of("$id", "https://example.invalid/child", keyword, value)));

    assertThat(sut.validate(schema)).isEmpty();
    assertThat(sut.compile(schema).getSchemaNode()).isEqualTo(MAPPER.valueToTree(schema));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("nestedSchemaLocations")
  void enforcesTheFixedDialectInEveryNestedSchema(String location, Map<String, Object> schema) {
    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies((Error error) -> {
          assertThat(error.getKeyword()).isEqualTo("$schema");
          assertThat(error.getInstanceLocation().toString()).isEqualTo(location + "/$schema");
          assertThat(error.getMessage()).contains("Only Draft 2020-12 is supported");
        });
  }

  @Test
  void acceptsEmbeddedResourcesUsingTheFixedDialect() {
    Map<String, Object> schema =
        Map.of(
            "properties",
            Map.of(
                "child",
                Map.of(
                    "$id", "https://example.invalid/child",
                    "$schema", "https://json-schema.org/draft/2020-12/schema",
                    "type", "string")));

    assertThat(sut.validate(schema)).isEmpty();
    Schema compiled = sut.compile(schema);
    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("child", "dummy")))).isEmpty();
    assertThat(compiled.validate(MAPPER.valueToTree(Map.of("child", 42))))
        .extracting(Error::getKeyword)
        .contains("type");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "relative", "child.json"})
  void reportsInvalidRootResourceIdsDuringValidation(String id) {
    Map<String, Object> schema = Map.of("$id", id);

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies((Error error) -> {
          assertThat(error.getKeyword()).isEqualTo("id");
          assertThat(error.getInstanceLocation().toString()).isEqualTo("/$id");
          assertThat(error.getSchemaLocation()).isNotNull();
          assertThat(error.getMessage()).contains("is not a valid $id");
        });
  }

  @Test
  void reportsCompilationFailuresWithoutStructuredErrors() {
    Map<String, Object> schema = Map.of("multipleOf", Double.POSITIVE_INFINITY);

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies((Error error) -> {
          assertThat(error.getKeyword()).isEqualTo("compilation");
          assertThat(error.getInstanceLocation().toString()).isEmpty();
          assertThat(error.getEvaluationPath()).isNotNull();
          assertThat(error.getSchemaLocation()).isNotNull();
          assertThat(error.getInstanceNode()).isEqualTo(MAPPER.valueToTree(schema));
          assertThat(error.getMessage()).contains("Schema compilation failed", "Infinite or NaN");
        });
  }

  @Test
  void doesNotCompileSchemasWithMetaSchemaErrors() {
    Map<String, Object> schema = Map.of("$id", "relative", "minLength", -1);

    List<Error> errors = sut.validate(schema);

    assertThat(errors)
        .singleElement()
        .satisfies(
            error -> assertThat(error.getInstanceLocation().toString()).isEqualTo("/minLength"));
  }

  @Test
  void acceptsRelativeEmbeddedResourceIdsWithAnAbsoluteParent() {
    Map<String, Object> schema =
        Map.of(
            "$id",
            "https://example.invalid/root",
            "properties",
            Map.of("child", Map.of("$id", "child.json", "type", "string")));

    assertThat(sut.validate(schema)).isEmpty();
    assertThat(sut.compile(schema).validate(MAPPER.valueToTree(Map.of("child", "dummy"))))
        .isEmpty();
  }

  @Test
  void keepsValidationResultsIndependentBetweenCalls() {
    List<Error> invalid = sut.validate(Map.of("minLength", -1));
    List<Error> valid = sut.validate(Map.of("type", "string"));

    assertThat(invalid).isNotEmpty();
    assertThat(valid).isEmpty();
  }

  @Test
  void preservesUnderlyingErrorOriginsForTheCaller() {
    List<Error> errors = sut.validate(Map.of("properties", Map.of("name", 42)));
    List<String> locations = new ArrayList<>();
    for (Error error : errors) {
      locations.add(error.getSchemaLocation().toString());
    }

    assertThat(errors)
        .allSatisfy(error ->
            assertThat(error.getInstanceLocation().toString()).isEqualTo("/properties/name"));
    assertThat(locations).hasSizeGreaterThan(1).doesNotHaveDuplicates();
  }

  private static List<Arguments> invalidSchemas() {
    return List.of(
        Arguments.of("invalid type", Map.of("type", "dummy"), "/type"),
        Arguments.of("required is not an array", Map.of("required", "name"), "/required"),
        Arguments.of("negative length", Map.of("minLength", -1), "/minLength"),
        Arguments.of("invalid regular expression", Map.of("pattern", "["), "/pattern"),
        Arguments.of("non-textual dialect", Map.of("$schema", 42), "/$schema"),
        Arguments.of(
            "invalid nested schema",
            Map.of("properties", Map.of("name", Map.of("type", "dummy"))),
            "/properties/name/type"),
        Arguments.of(
            "Draft 7 tuple syntax is invalid in Draft 2020-12",
            Map.of("items", List.of(Map.of("type", "string"))),
            "/items"));
  }

  private static List<Arguments> nestedSchemaLocations() {
    Map<String, Object> child = Map.of("$schema", "http://json-schema.org/draft-07/schema#");
    List<Arguments> cases = new ArrayList<>();
    for (String keyword :
        List.of("$defs", "definitions", "properties", "patternProperties", "dependentSchemas")) {
      cases.add(Arguments.of("/" + keyword + "/child", Map.of(keyword, Map.of("child", child))));
    }
    for (String keyword : List.of("allOf", "anyOf", "oneOf", "prefixItems")) {
      cases.add(Arguments.of("/" + keyword + "/0", Map.of(keyword, List.of(child))));
    }
    for (String keyword :
        List.of(
            "items",
            "contains",
            "additionalProperties",
            "propertyNames",
            "unevaluatedItems",
            "unevaluatedProperties",
            "not",
            "if",
            "then",
            "else",
            "contentSchema")) {
      cases.add(Arguments.of("/" + keyword, Map.of(keyword, child)));
    }
    cases.add(
        Arguments.of(
            "/properties/parent/properties/child",
            Map.of("properties", Map.of("parent", Map.of("properties", Map.of("child", child))))));
    return cases;
  }

  private static List<Arguments> validLocalReferenceSchemas() {
    return List.of(
        Arguments.of("root reference", Map.of("$ref", "#")),
        Arguments.of(
            "definition",
            Map.of("$defs", Map.of("name", Map.of("type", "string")), "$ref", "#/$defs/name")),
        Arguments.of(
            "escaped pointer",
            Map.of("$defs", Map.of("a/b", Map.of("type", "string")), "$ref", "#/$defs/a~1b")),
        Arguments.of(
            "encoded pointer",
            Map.of("$defs", Map.of("name", Map.of("type", "string")), "$ref", "#/%24defs/name")),
        Arguments.of(
            "named anchor",
            Map.of(
                "$defs",
                Map.of("name", Map.of("$anchor", "name", "type", "string")),
                "$ref",
                "#name")),
        Arguments.of(
            "dynamic anchor",
            Map.of(
                "$defs",
                Map.of("name", Map.of("$dynamicAnchor", "name", "type", "string")),
                "$dynamicRef",
                "#name")),
        Arguments.of(
            "recursive definition",
            Map.of(
                "$defs",
                Map.of(
                    "node",
                    Map.of(
                        "type",
                        "object",
                        "properties",
                        Map.of("next", Map.of("$ref", "#/$defs/node")))),
                "$ref",
                "#/$defs/node")),
        Arguments.of(
            "embedded resource",
            Map.of(
                "$defs",
                Map.of(
                    "inner",
                    Map.of(
                        "$id", "https://example.invalid/inner",
                        "$defs", Map.of("name", Map.of("type", "string")),
                        "$ref", "#/$defs/name")))),
        Arguments.of(
            "URI-qualified local resource",
            Map.of(
                "$id", "https://example.invalid/root",
                "$defs", Map.of("name", Map.of("type", "string")),
                "$ref", "https://example.invalid/root#/$defs/name")),
        Arguments.of(
            "boolean target", Map.of("$defs", Map.of("never", false), "$ref", "#/$defs/never")));
  }

  private static List<Arguments> invalidLocalReferenceSchemas() {
    return List.of(
        Arguments.of(
            "nested reference",
            Map.of("properties", Map.of("name", Map.of("$ref", "#/$defs/missing"))),
            "#/$defs/missing"),
        Arguments.of("missing anchor", Map.of("$ref", "#missing"), "#missing"),
        Arguments.of("missing dynamic anchor", Map.of("$dynamicRef", "#missing"), "#missing"),
        Arguments.of(
            "non-schema target", Map.of("title", "not a schema", "$ref", "#/title"), "#/title"),
        Arguments.of(
            "embedded resource cannot use its parent's definitions",
            Map.of(
                "$defs",
                Map.of(
                    "name", Map.of("type", "string"),
                    "inner",
                        Map.of(
                            "$id", "https://example.invalid/inner",
                            "$ref", "#/$defs/name"))),
            "#/$defs/name"),
        Arguments.of(
            "URI-qualified missing local target",
            Map.of(
                "$id", "https://example.invalid/root",
                "$ref", "https://example.invalid/root#/$defs/missing"),
            "#/$defs/missing"),
        Arguments.of(
            "references to literal data are also prohibited",
            Map.of("const", Map.of("$ref", "#/$defs/missing"), "$ref", "#/const"),
            "#/const"));
  }
}
