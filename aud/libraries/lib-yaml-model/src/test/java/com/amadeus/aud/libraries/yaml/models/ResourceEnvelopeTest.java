package com.amadeus.aud.libraries.yaml.models;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResourceEnvelopeTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Test
  void supportsOtherSpecTypesWithoutAnyRecordOverrides() {
    TypedResource resource = new TypedResource("v2", "TypedResource", metadata(), "value");

    String spec = resource.getSpec();

    assertThat(spec).isEqualTo("value").isEqualTo(resource.spec());
    assertThat(resource.getKind()).isEqualTo("TypedResource");
    assertThat(resource.getMetadata()).isSameAs(resource.metadata());
  }

  @Test
  void supportsRecordsWithoutASpec() throws IOException {
    EnvelopeOnly resource = new EnvelopeOnly("v2", "EnvelopeOnly", metadata());

    JsonNode serialized = MAPPER.readTree(MAPPER.writeValueAsString(resource));

    assertThat(resource.spec()).isNull();
    assertThat(resource.getSpec()).isNull();
    assertThat(resource.getMetadata()).isSameAs(resource.metadata());
    assertThat(serialized.has("spec")).isFalse();
  }

  @Test
  void preservesTheV1BeanAndFluentApiWithoutRecursiveSpecDelegation() {
    V1Metadata metadata = metadata();
    V1Base resource = new V1Base();

    assertThat(resource.apiVersion("v1").kind("Example").metadata(metadata)).isSameAs(resource);
    resource.setApiVersion("v1");
    resource.setKind("Namespace");
    resource.setMetadata(metadata);

    assertThat(resource.apiVersion()).isEqualTo(resource.getApiVersion()).isEqualTo("v1");
    assertThat(resource.kind()).isEqualTo(resource.getKind()).isEqualTo("Namespace");
    assertThat(resource.metadata()).isSameAs(resource.getMetadata()).isSameAs(metadata);
    assertThat(resource.spec()).isNull();
    assertThat(resource.getSpec()).isNull();
  }

  @Test
  void reflectsLegacySpecGettersAndSetterUpdates() {
    V1NamespaceSpec first = new V1NamespaceSpec();
    V1NamespaceSpec second = new V1NamespaceSpec();
    V1Namespace namespace =
        new V1Namespace().apiVersion("v1").kind("Namespace").metadata(metadata()).spec(first);
    BaseResource<?> resource = namespace;

    assertThat(resource.spec()).isSameAs(first);
    namespace.setSpec(second);
    assertThat(resource.spec()).isSameAs(second).isSameAs(resource.getSpec());
    namespace.setSpec(null);
    assertThat(resource.spec()).isNull();
    assertThat(resource.getSpec()).isNull();
  }

  @Test
  void roundTripsANamespaceWithoutASpec() throws IOException {
    V1Namespace namespace =
        new V1Namespace().apiVersion("v1").kind("Namespace").metadata(metadata());

    String json = MAPPER.writeValueAsString(namespace);
    V1Namespace restored = MAPPER.readValue(json, V1Namespace.class);

    assertThat(restored).isEqualTo(namespace);
    assertThat(restored.spec()).isNull();
    assertThat(restored.getSpec()).isNull();
    assertThat(MAPPER.readTree(json).has("spec")).isFalse();
  }

  @Test
  void roundTripsTheRegisteredV1CrdRecordWithInheritedGetters() throws IOException {
    V1CustomResourceDefinitionSpec spec =
        new V1CustomResourceDefinitionSpec(
            "Example", List.of(new V1CustomResourceDefinitionVersion().name("v1")));
    V1CustomResourceDefinition resource =
        new V1CustomResourceDefinition("v1", "CustomResourceDefinition", metadata(), spec);

    String json = MAPPER.writeValueAsString(resource);
    ModelElement restored = MAPPER.readValue(json, ModelElement.class);

    assertThat(V1CustomResourceDefinition.class.isRecord()).isTrue();
    assertThat(V1CustomResourceDefinitionSpec.class.isRecord()).isTrue();
    assertThat(resource.getApiVersion()).isEqualTo("v1");
    assertThat(resource.getSpec()).isSameAs(spec);
    assertThat(restored).isExactlyInstanceOf(V1CustomResourceDefinition.class).isEqualTo(resource);
    assertThat(V1CustomResourceDefinition.class.getDeclaredMethods())
        .extracting(Method::getName)
        .doesNotContain("getApiVersion", "getKind", "getMetadata", "getSpec");
  }

  private static V1Metadata metadata() {
    return new V1Metadata().name("example").scope("Network");
  }

  public record TypedResource(String apiVersion, String kind, V1Metadata metadata, String spec)
      implements BaseResource<String> {}

  public record EnvelopeOnly(String apiVersion, String kind, V1Metadata metadata)
      implements BaseResource<Void> {}
}
