package com.amadeus.aud.libraries.models.core.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FieldMappingTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Test
  void exposesAJacksonPointerForLookingUpAField() {
    JsonPointer pointer = JsonPointer.compile("/spec/component");
    FieldMapping mapping = new FieldMapping(pointer, "Component");
    JsonNode resource = MAPPER.valueToTree(Map.of("spec", Map.of("component", "component-id")));

    assertThat(mapping.path()).isSameAs(pointer);
    assertThat(mapping.kind()).isEqualTo("Component");
    assertThat(resource.at(mapping.path()).asText()).isEqualTo("component-id");
  }

  @Test
  void supportsEscapedPointerSegments() {
    FieldMapping mapping = new FieldMapping(JsonPointer.compile("/a~1b/~0key"), "Component");
    JsonNode resource = MAPPER.valueToTree(Map.of("a/b", Map.of("~key", "component-id")));

    assertThat(resource.at(mapping.path()).asText()).isEqualTo("component-id");
  }

  @Test
  void supportsTheDocumentRootPointer() {
    FieldMapping mapping = new FieldMapping(JsonPointer.compile(""), "Component");
    JsonNode resource = MAPPER.valueToTree(Map.of("name", "component-id"));

    assertThat(resource.at(mapping.path())).isSameAs(resource);
  }
}
