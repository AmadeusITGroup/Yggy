package com.amadeus.aud.libraries.yaml.models.utils;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JacksonInputMismatchTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Test
  void preservesTheOriginalDiagnosticWithoutAPath() {
    MismatchedInputException exception =
        MismatchedInputException.from(null, Integer.class, "Expected an integer");

    String message =
        JacksonPropertyUtils.inputMismatchMessage(exception, MAPPER.createObjectNode());

    assertThat(message).isEqualTo("Expected an integer");
  }

  @Test
  void includesNestedFieldsArrayIndexesAndEscapedPropertyNames() {
    MismatchedInputException exception =
        MismatchedInputException.from(null, Integer.class, "Expected an integer");
    exception.prependPath(Object.class, "limit~/value");
    exception.prependPath(Object.class, 0);
    exception.prependPath(Object.class, "versions");
    exception.prependPath(Object.class, "spec");
    JsonNode input =
        MAPPER.valueToTree(
            Map.of("spec", Map.of("versions", List.of(Map.of("limit~/value", "invalid")))));

    String message = JacksonPropertyUtils.inputMismatchMessage(exception, input);

    assertThat(message).isEqualTo("/spec/versions/0/limit~0~1value: Expected an integer");
  }

  @Test
  void distinguishesAnEmptyPropertyNameFromAnEmptyPath() {
    MismatchedInputException exception =
        MismatchedInputException.from(null, Integer.class, "Expected an integer");
    exception.prependPath(Object.class, "");

    String message =
        JacksonPropertyUtils.inputMismatchMessage(
            exception, MAPPER.valueToTree(Map.of("", "invalid")));

    assertThat(message).isEqualTo("/: Expected an integer");
  }

  @Test
  void reportsMissingFieldsWithoutCreatorTerminologyOrParameterIndexes() {
    MismatchedInputException exception =
        MismatchedInputException.from(
            null, Object.class, "Missing required creator property 'spec' (index 3)");
    exception.prependPath(Object.class, "spec");

    String message =
        JacksonPropertyUtils.inputMismatchMessage(exception, MAPPER.createObjectNode());

    assertThat(message).isEqualTo("Missing required field: `/spec`");
  }

  @Test
  void doesNotMistakeAnExplicitNullForAnAbsentField() {
    MismatchedInputException exception =
        MismatchedInputException.from(null, Integer.class, "Expected an integer");
    exception.prependPath(Object.class, "spec");
    JsonNode input = MAPPER.createObjectNode().putNull("spec");

    String message = JacksonPropertyUtils.inputMismatchMessage(exception, input);

    assertThat(message).isEqualTo("/spec: Expected an integer");
  }
}
