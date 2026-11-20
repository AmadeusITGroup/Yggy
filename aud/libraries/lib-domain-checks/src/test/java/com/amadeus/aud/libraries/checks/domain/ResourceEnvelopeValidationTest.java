package com.amadeus.aud.libraries.checks.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.amadeus.aud.libraries.yaml.models.BaseResource;
import com.amadeus.aud.libraries.yaml.models.V1Base;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionSpec;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.yaml.models.V1Metadata;
import com.amadeus.aud.libraries.yaml.models.V1Namespace;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ResourceEnvelopeValidationTest {
  @ParameterizedTest
  @ValueSource(strings = {"v2", "example.org/v1"})
  void preservesV1VersionValidationOnBuiltInResources(String version) {
    V1Base resource = new V1Base().apiVersion(version).kind("Namespace").metadata(metadata());

    assertThat(violationPaths(resource)).containsExactly("apiVersion");
  }

  @Test
  void acceptsANamespaceWithoutASpec() {
    V1Namespace namespace =
        new V1Namespace().apiVersion("v1").kind("Namespace").metadata(metadata());

    assertThat(violationPaths(namespace)).isEmpty();
    assertThat(namespace.spec()).isNull();
  }

  @Test
  void requiresTheCommonFieldsOnLegacyModels() {
    BaseResource<?> resource = new V1Base();

    assertThat(violationPaths(resource))
        .containsExactlyInAnyOrder("apiVersion", "kind", "metadata");
  }

  @Test
  void acceptsAV1CrdRecord() {
    V1CustomResourceDefinition resource =
        new V1CustomResourceDefinition(
            "v1", "CustomResourceDefinition", metadata(), definitionSpec());

    assertThat(violationPaths(resource)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"v2", "example.org/v1"})
  void enforcesV1OnTheCrdRecordComponent(String version) {
    V1CustomResourceDefinition resource =
        new V1CustomResourceDefinition(
            version, "CustomResourceDefinition", metadata(), definitionSpec());

    assertThat(violationPaths(resource)).containsExactly("apiVersion");
  }

  @Test
  void requiresTheCrdRecordSpec() {
    V1CustomResourceDefinition resource =
        new V1CustomResourceDefinition("v1", "CustomResourceDefinition", metadata(), null);

    assertThat(violationPaths(resource)).containsExactly("spec");
  }

  @Test
  void cascadesValidationThroughTheCrdRecordSpec() {
    V1CustomResourceDefinitionSpec spec = definitionSpec();
    spec.versions().getFirst().setName("invalid-version");
    V1CustomResourceDefinition resource =
        new V1CustomResourceDefinition("v1", "CustomResourceDefinition", metadata(), spec);

    assertThat(violationPaths(resource)).containsExactly("spec.versions[0].name");
  }

  @Test
  void preservesTheCrdKindConstraintOnTheSpecRecord() {
    V1CustomResourceDefinitionSpec spec =
        new V1CustomResourceDefinitionSpec("invalid-kind", definitionSpec().versions());
    V1CustomResourceDefinition resource =
        new V1CustomResourceDefinition("v1", "CustomResourceDefinition", metadata(), spec);

    assertThat(violationPaths(resource)).containsExactly("spec.kind");
  }

  @Test
  void requiresAtLeastOneVersionInTheSpecRecord() {
    V1CustomResourceDefinition resource =
        new V1CustomResourceDefinition(
            "v1",
            "CustomResourceDefinition",
            metadata(),
            new V1CustomResourceDefinitionSpec("Example", List.of()));

    assertThat(violationPaths(resource)).containsExactly("spec.versions");
  }

  private static V1CustomResourceDefinitionSpec definitionSpec() {
    return new V1CustomResourceDefinitionSpec(
        "Example", List.of(new V1CustomResourceDefinitionVersion().name("v1")));
  }

  private static Set<String> violationPaths(BaseResource<?> resource) {
    try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
      Set<String> paths = new HashSet<>();
      for (ConstraintViolation<?> violation : factory.getValidator().validate(resource)) {
        paths.add(violation.getPropertyPath().toString());
      }
      return paths;
    }
  }

  private static V1Metadata metadata() {
    return new V1Metadata().name("example").scope("Network");
  }
}
