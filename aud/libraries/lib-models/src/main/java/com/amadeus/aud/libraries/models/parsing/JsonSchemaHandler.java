package com.amadeus.aud.libraries.models.parsing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaContext;
import com.networknt.schema.SchemaException;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.Specification;
import com.networknt.schema.SpecificationVersion;
import com.networknt.schema.dialect.Dialect;
import com.networknt.schema.keyword.DisallowUnknownKeywordFactory;
import com.networknt.schema.keyword.Keyword;
import com.networknt.schema.keyword.KeywordValidator;
import com.networknt.schema.path.NodePath;
import com.networknt.schema.path.PathType;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public final class JsonSchemaHandler implements JsonSchemaService {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final SpecificationVersion SCHEMA_VERSION = SpecificationVersion.DRAFT_2020_12;
  private static final String SCHEMA_DIALECT = SCHEMA_VERSION.getDialectId();
  private static final String DIALECT_MESSAGE =
      "Only Draft 2020-12 is supported; $schema must be " + SCHEMA_DIALECT;
  private static final List<String> REFERENCE_KEYWORDS =
      List.of("$ref", "$dynamicRef", "$recursiveRef");
  private static final String REFERENCE_POLICY_ID = "urn:yggy:json-schema:reference-free";
  private static final Schema META_SCHEMA = referenceFreeMetaSchema();
  private static final SchemaRegistry SCHEMA_REGISTRY = referenceFreeRegistry();

  @Override
  public List<Error> validate(Map<String, Object> schema) {
    JsonNode schemaNode = MAPPER.valueToTree(schema);
    List<Error> errors = new ArrayList<>();
    for (Error error :
        META_SCHEMA.validate(
            schemaNode,
            context -> context.executionConfig(config -> config.formatAssertionsEnabled(true)))) {
      if (("false".equals(error.getKeyword()) || "const".equals(error.getKeyword()))
          && REFERENCE_POLICY_ID.equals(error.getSchemaLocation().getAbsoluteIri().toString())) {
        NodePath location = error.getInstanceLocation();
        String keyword = location.getName(location.getNameCount() - 1);
        String message =
            "$schema".equals(keyword)
                ? DIALECT_MESSAGE
                : referenceMessage(keyword, error.getInstanceNode());
        errors.add(
            Error.builder()
                .keyword(keyword)
                .instanceLocation(location)
                .evaluationPath(error.getEvaluationPath())
                .schemaLocation(error.getSchemaLocation())
                .instanceNode(error.getInstanceNode())
                .schemaNode(error.getSchemaNode())
                .messageSupplier(() -> message)
                .build());
      } else {
        errors.add(error);
      }
    }
    if (errors.isEmpty()) {
      try {
        compile(schema);
      } catch (SchemaException exception) {
        List<Error> compilationErrors = exception.getErrors();
        if (compilationErrors.isEmpty()
            || compilationErrors.getFirst().getInstanceLocation() == null) {
          NodePath location = new NodePath(PathType.JSON_POINTER);
          errors.add(
              Error.builder()
                  .keyword("compilation")
                  .instanceLocation(location)
                  .evaluationPath(location)
                  .schemaLocation(SchemaLocation.of(REFERENCE_POLICY_ID))
                  .instanceNode(schemaNode)
                  .schemaNode(schemaNode)
                  .messageSupplier(() -> "Schema compilation failed: " + exception.getMessage())
                  .build());
        } else {
          errors.addAll(compilationErrors);
        }
      }
    }
    return errors;
  }

  @Override
  public Schema compile(Map<String, Object> schema) {
    Schema compiled = SCHEMA_REGISTRY.getSchema(MAPPER.valueToTree(schema));
    compiled.initializeValidators();
    return compiled;
  }

  private static Schema referenceFreeMetaSchema() {
    Map<String, Object> policyProperties = new LinkedHashMap<>();
    for (String keyword : REFERENCE_KEYWORDS) {
      policyProperties.put(keyword, false);
    }
    policyProperties.put("$schema", Map.of("const", SCHEMA_DIALECT));
    Map<String, Object> policy =
        Map.of(
            "$schema",
            SCHEMA_DIALECT,
            "$id",
            REFERENCE_POLICY_ID,
            "$dynamicAnchor",
            "meta",
            "allOf",
            List.of(Map.of("$ref", SCHEMA_DIALECT), Map.of("properties", policyProperties)));
    return registry(Specification.getDialect(SCHEMA_VERSION)).getSchema(MAPPER.valueToTree(policy));
  }

  private static SchemaRegistry referenceFreeRegistry() {
    Dialect.Builder builder =
        Dialect.builder(Specification.getDialect(SCHEMA_VERSION))
            .unknownKeywordFactory(DisallowUnknownKeywordFactory.getInstance());
    for (String keyword : REFERENCE_KEYWORDS) {
      builder.keyword(
          new Keyword() {
            @Override
            public String getValue() {
              return keyword;
            }

            @Override
            public KeywordValidator newValidator(
                SchemaLocation location, JsonNode node, Schema parent, SchemaContext context) {
              throw new SchemaException(referenceMessage(keyword, node));
            }
          });
    }
    return registry(builder.build());
  }

  private static SchemaRegistry registry(Dialect dialect) {
    return SchemaRegistry.withDefaultDialect(
        SCHEMA_VERSION,
        builder ->
            builder.dialectRegistry((String dialectId, SchemaRegistry _) -> {
              if (!SCHEMA_DIALECT.equals(dialectId)) {
                throw new SchemaException(DIALECT_MESSAGE);
              }
              return dialect;
            }));
  }

  private static String referenceMessage(String keyword, JsonNode value) {
    return "JSON Schema references are not supported; replace "
        + keyword
        + "="
        + value
        + " with an inline schema";
  }
}
