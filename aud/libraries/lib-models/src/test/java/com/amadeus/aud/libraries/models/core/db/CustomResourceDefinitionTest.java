package com.amadeus.aud.libraries.models.core.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amadeus.aud.libraries.models.parsing.JsonSchemaHandler;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionSpec;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.yaml.models.V1Metadata;
import com.fasterxml.jackson.databind.node.TextNode;
import jakarta.annotation.Nullable;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CustomResourceDefinitionTest {

  @Test
  void returnsKindAndPreparedVersions() {
    V1CustomResourceDefinitionSpec spec =
        new V1CustomResourceDefinitionSpec(
            "VpnTunnel",
            List.of(
                new V1CustomResourceDefinitionVersion().name("v1"),
                new V1CustomResourceDefinitionVersion().name("v2")));

    CustomResourceDefinition crd = createCrd("test-crd", spec);
    crd.setVersions(List.of(version("v1", Map.of()), version("v2", Map.of())));

    assertThat(crd.getKind()).isEqualTo("VpnTunnel");
    assertThat(crd.getVersions())
        .extracting(CustomResourceDefinitionVersion::name)
        .containsExactly("v1", "v2");
  }

  @Test
  void returnsTheAssignedPreparedVersionList() {
    V1CustomResourceDefinitionSpec spec =
        new V1CustomResourceDefinitionSpec(
            "VpnTunnel", List.of(new V1CustomResourceDefinitionVersion().name("v1")));
    CustomResourceDefinition crd = createCrd("test-crd", spec);
    List<CustomResourceDefinitionVersion> versions = List.of(version("v1", Map.of()));
    crd.setVersions(versions);

    assertThat(crd.getVersions()).isSameAs(versions);
    assertThat(crd.getVersions()).hasSize(1);
    assertThat(spec.versions()).hasSize(1);
  }

  @Test
  void returnsEmptyVersionList() {
    CustomResourceDefinition crd =
        createCrd("test-crd", new V1CustomResourceDefinitionSpec("VpnTunnel", List.of()));

    assertThat(crd.getVersions()).isEmpty();
  }

  @Test
  void retainsPreparedSchemasWithoutRecompiling() {
    V1CustomResourceDefinitionSpec spec =
        new V1CustomResourceDefinitionSpec(
            "VpnTunnel",
            List.of(
                new V1CustomResourceDefinitionVersion().name("v1").schema(Map.of("type", "string")),
                new V1CustomResourceDefinitionVersion()
                    .name("v2")
                    .schema(Map.of("type", "integer"))));
    CustomResourceDefinition crd = createCrd("test-crd", spec);
    CustomResourceDefinitionVersion first = version("v1", Map.of("type", "string"));
    CustomResourceDefinitionVersion second = version("v2", Map.of("type", "integer"));
    crd.setVersions(List.of(first, second));

    List<CustomResourceDefinitionVersion> versions = crd.getVersions();

    assertThat(versions.getFirst().schema().validate(TextNode.valueOf("value"))).isEmpty();
    assertThat(versions.get(1).schema().validate(TextNode.valueOf("value"))).isNotEmpty();
    assertThat(crd.getVersions()).containsExactly(first, second);
    assertThat(crd.getVersions()).first().isSameAs(first);
    assertThat(crd.getVersions().getFirst().schema()).isSameAs(first.schema());
  }

  @Test
  void replacesThePreparedVersionList() {
    CustomResourceDefinition crd =
        createCrd("test-crd", new V1CustomResourceDefinitionSpec("VpnTunnel", List.of()));
    CustomResourceDefinitionVersion first = version("v1", Map.of());
    CustomResourceDefinitionVersion second = version("v2", Map.of());
    List<CustomResourceDefinitionVersion> replacement = List.of(second);

    crd.setVersions(List.of(first));
    crd.setVersions(replacement);

    assertThat(crd.getVersions()).isSameAs(replacement).containsExactly(second);
  }

  @Test
  void doesNotCompileRawVersionsInTheEntityConstructor() {
    V1CustomResourceDefinitionVersion raw =
        new V1CustomResourceDefinitionVersion().name("v1").schema(Map.of("type", "dummy"));
    V1CustomResourceDefinitionSpec spec =
        new V1CustomResourceDefinitionSpec("VpnTunnel", List.of(raw));

    CustomResourceDefinition crd = createCrd("test-crd", spec);

    assertThat(crd.getVersions()).isEmpty();
    assertThat(crd.getData().getSpec().versions()).containsExactly(raw);
  }

  @Test
  void persistenceConstructorCanReceivePreparedVersions() {
    CustomResourceDefinition crd = new CustomResourceDefinition();
    List<CustomResourceDefinitionVersion> versions = List.of(version("v1", Map.of()));

    crd.setVersions(versions);

    assertThat(crd.getVersions()).isSameAs(versions);
  }

  private static CustomResourceDefinitionVersion version(String name, Map<String, Object> schema) {
    return new CustomResourceDefinitionVersion(
        name, null, null, null, new JsonSchemaHandler().compile(schema), List.of());
  }

  @Test
  void rejectsMissingSpec() {
    assertThatThrownBy(() -> createCrd("test-crd", null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void rejectsMissingDefinition() {
    assertThatThrownBy(() -> new CustomResourceDefinition(null))
        .isInstanceOf(NullPointerException.class);
  }

  private static CustomResourceDefinition createCrd(
      String name, @Nullable V1CustomResourceDefinitionSpec spec) {
    V1Metadata metadata = new V1Metadata();
    metadata.setName(name);
    metadata.setScope("Network");

    V1CustomResourceDefinition model =
        new V1CustomResourceDefinition("v1", "CustomResourceDefinition", metadata, spec);
    return new CustomResourceDefinition(model);
  }
}
