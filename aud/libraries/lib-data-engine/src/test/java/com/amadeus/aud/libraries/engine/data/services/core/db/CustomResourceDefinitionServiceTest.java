package com.amadeus.aud.libraries.engine.data.services.core.db;

import static com.amadeus.aud.libraries.engine.data.services.core.db.CoreDbServiceTestFixture.metadata;
import static com.amadeus.aud.libraries.engine.data.services.core.db.base.BaseLogServiceTestSupport.configure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.repositories.core.AudDataRepository;
import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinition;
import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.models.core.db.FieldMapping;
import com.amadeus.aud.libraries.models.parsing.JsonSchemaHandler;
import com.amadeus.aud.libraries.models.parsing.JsonSchemaService;
import com.amadeus.aud.libraries.yaml.models.DeprecatedStatus;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionSpec;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.yaml.models.V1FieldMapping;
import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CustomResourceDefinitionServiceTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final JsonSchemaService SCHEMAS = new JsonSchemaHandler();

  @Test
  void preparesVersionsSchemasMappingsAndScopeRelationships() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    Map<String, Object> schema = Map.of("type", "object");
    LocalDate blockingFrom = LocalDate.of(2026, 12, 31);
    V1CustomResourceDefinitionVersion first =
        new V1CustomResourceDefinitionVersion()
            .name("v1")
            .schema(schema)
            .deprecatedStatus(DeprecatedStatus.ERROR)
            .deprecatedMessage("Use v2")
            .deprecationBlockingFrom(blockingFrom)
            .mappings(
                List.of(
                    new V1FieldMapping("/spec/component", "Component"),
                    new V1FieldMapping("/a~1b/~0key", "Namespace")));
    V1CustomResourceDefinitionVersion second =
        new V1CustomResourceDefinitionVersion()
            .name("v2")
            .schema(Map.of("type", "string"))
            .deprecatedStatus(null);
    V1CustomResourceDefinition raw =
        definition("test-crd", CoreDbServiceTestFixture.SCOPE_NAME, first, second);
    fixture.addData(V1CustomResourceDefinition.class, List.of(raw));
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(SCHEMAS));

    sut.init(fixture.version);

    CustomResourceDefinition prepared =
        fixture.version.getCustomResourceDefinitionsRepository().get("test-crd");
    assertThat(prepared).isNotNull();
    assertThat(prepared.getScope()).isSameAs(fixture.scope);
    assertThat(fixture.scope.getCustomResourceDefinitions()).containsExactly(prepared);
    assertThat(prepared.getReadableVersion()).isEqualTo(CoreDbServiceTestFixture.VERSION_NUMBER);
    assertThat(prepared.getVersions())
        .extracting(CustomResourceDefinitionVersion::name)
        .containsExactly("v1", "v2");
    CustomResourceDefinitionVersion version = prepared.getVersions().getFirst();
    assertThat(version.deprecatedStatus()).isEqualTo(DeprecatedStatus.ERROR);
    assertThat(version.deprecatedMessage()).isEqualTo("Use v2");
    assertThat(version.deprecationBlockingFrom()).isEqualTo(blockingFrom);
    assertThat(version.schema().getSchemaNode()).isEqualTo(MAPPER.valueToTree(schema));
    JsonNode resource =
        MAPPER.valueToTree(
            Map.of(
                "spec", Map.of("component", "component-id"),
                "a/b", Map.of("~key", "namespace-id")));
    assertThat(version.schema().validate(resource)).isEmpty();
    assertThat(version.mappings())
        .containsExactly(
            new FieldMapping(JsonPointer.compile("/spec/component"), "Component"),
            new FieldMapping(JsonPointer.compile("/a~1b/~0key"), "Namespace"));
    assertThat(resource.at(version.mappings().getFirst().path()).asText())
        .isEqualTo("component-id");
    assertThat(resource.at(version.mappings().get(1).path()).asText()).isEqualTo("namespace-id");
    CustomResourceDefinitionVersion secondVersion = prepared.getVersions().get(1);
    assertThat(secondVersion.deprecatedStatus()).isNull();
    assertThat(secondVersion.mappings()).isEmpty();
    assertThat(secondVersion.schema().validate(MAPPER.valueToTree("dummy"))).isEmpty();
    assertThat(secondVersion.schema().validate(MAPPER.valueToTree(42))).isNotEmpty();
    assertThat(prepared.getData()).isSameAs(raw);
    assertThat(first.getSchema()).isSameAs(schema);
    assertThat(first.getMappings().getFirst().path()).isEqualTo("/spec/component");
  }

  @Test
  void invokesTheInjectedCompilerOncePerVersionAndReusesTheResults() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    JsonSchemaService compiler = mock(JsonSchemaService.class);
    Map<String, Object> firstSchema = Map.of("type", "string");
    Map<String, Object> secondSchema = Map.of("type", "integer");
    Schema firstCompiled = SCHEMAS.compile(firstSchema);
    Schema secondCompiled = SCHEMAS.compile(secondSchema);
    when(compiler.compile(same(firstSchema))).thenReturn(firstCompiled);
    when(compiler.compile(same(secondSchema))).thenReturn(secondCompiled);
    fixture.addData(
        V1CustomResourceDefinition.class,
        List.of(
            definition(
                "test-crd",
                CoreDbServiceTestFixture.SCOPE_NAME,
                new V1CustomResourceDefinitionVersion().name("v1").schema(firstSchema),
                new V1CustomResourceDefinitionVersion().name("v2").schema(secondSchema))));
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(compiler));

    sut.init(fixture.version);
    CustomResourceDefinition prepared =
        fixture.version.getCustomResourceDefinitionsRepository().get("test-crd");
    assertThat(prepared).isNotNull();
    List<CustomResourceDefinitionVersion> versions = prepared.getVersions();

    assertThat(prepared.getVersions()).isSameAs(versions);
    assertThat(prepared.getVersions()).first().isSameAs(versions.getFirst());
    assertThat(prepared.getVersions().getFirst().schema()).isSameAs(firstCompiled);
    assertThat(prepared.getVersions().get(1).schema()).isSameAs(secondCompiled);
    verify(compiler).compile(same(firstSchema));
    verify(compiler).compile(same(secondSchema));
    verifyNoMoreInteractions(compiler);
  }

  @Test
  void preparesVersionsEvenWhenTheirScopeIsMissing() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    fixture.addData(
        V1CustomResourceDefinition.class,
        List.of(
            definition(
                "test-crd",
                "missing-scope",
                new V1CustomResourceDefinitionVersion()
                    .name("v1")
                    .schema(Map.of("type", "string")))));
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(SCHEMAS));

    sut.init(fixture.version);

    CustomResourceDefinition prepared =
        fixture.version.getCustomResourceDefinitionsRepository().get("test-crd");
    assertThat(prepared).isNotNull();
    assertThat(prepared.getScope()).isNull();
    assertThat(prepared.getVersions())
        .singleElement()
        .satisfies(version ->
            assertThat(version.schema().validate(MAPPER.valueToTree("dummy"))).isEmpty());
  }

  @Test
  void keepsPreparedMappingsIndependentOfTheRawList() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    List<V1FieldMapping> mappings =
        new ArrayList<>(List.of(new V1FieldMapping("/spec/component", "Component")));
    V1CustomResourceDefinitionVersion raw =
        new V1CustomResourceDefinitionVersion().name("v1").mappings(mappings);
    fixture.addData(
        V1CustomResourceDefinition.class,
        List.of(definition("test-crd", CoreDbServiceTestFixture.SCOPE_NAME, raw)));
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(SCHEMAS));

    sut.init(fixture.version);
    mappings.clear();

    CustomResourceDefinition definition =
        fixture.version.getCustomResourceDefinitionsRepository().get("test-crd");
    assertThat(definition).isNotNull();
    CustomResourceDefinitionVersion prepared = definition.getVersions().getFirst();
    assertThat(prepared.mappings())
        .containsExactly(new FieldMapping(JsonPointer.compile("/spec/component"), "Component"));
    assertThatThrownBy(() -> prepared.mappings().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void doesNotCompileWhenInitializationPrerequisitesAreMissing() {
    JsonSchemaService compiler = mock(JsonSchemaService.class);
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(compiler));
    Version withoutData = new Version();
    Version withoutScopes = new Version();
    withoutScopes.setAudDataRepository(new AudDataRepository());

    sut.init(withoutData);
    sut.init(withoutScopes);

    assertThat(withoutData.getCustomResourceDefinitionsRepository()).isNull();
    assertThat(withoutScopes.getCustomResourceDefinitionsRepository()).isNull();
    verifyNoInteractions(compiler);
  }

  @Test
  void createsAnEmptyRepositoryWhenNoDefinitionsExist() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    JsonSchemaService compiler = mock(JsonSchemaService.class);
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(compiler));

    sut.init(fixture.version);

    assertThat(fixture.version.getCustomResourceDefinitionsRepository().getData()).isEmpty();
    verifyNoInteractions(compiler);
  }

  @Test
  void preservesAnEmptyVersionListWithoutInvokingTheCompiler() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    JsonSchemaService compiler = mock(JsonSchemaService.class);
    fixture.addData(
        V1CustomResourceDefinition.class,
        List.of(definition("test-crd", CoreDbServiceTestFixture.SCOPE_NAME)));
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(compiler));

    sut.init(fixture.version);

    CustomResourceDefinition prepared =
        fixture.version.getCustomResourceDefinitionsRepository().get("test-crd");
    assertThat(prepared).isNotNull();
    assertThat(prepared.getVersions()).isEmpty();
    verifyNoInteractions(compiler);
  }

  @Test
  void propagatesCompilationFailuresWithoutPublishingTheDefinition() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    JsonSchemaService compiler = mock(JsonSchemaService.class);
    Map<String, Object> schema = Map.of("type", "object");
    SchemaException failure = new SchemaException("Compilation failed");
    when(compiler.compile(same(schema))).thenThrow(failure);
    fixture.addData(
        V1CustomResourceDefinition.class,
        List.of(
            definition(
                "test-crd",
                CoreDbServiceTestFixture.SCOPE_NAME,
                new V1CustomResourceDefinitionVersion().name("v1").schema(schema))));
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(compiler));

    assertThatThrownBy(() -> sut.init(fixture.version)).isSameAs(failure);
    assertThat(fixture.version.getCustomResourceDefinitionsRepository()).isNull();
    assertThat(fixture.scope.getCustomResourceDefinitions()).isNullOrEmpty();
  }

  @Test
  void propagatesInvalidPointerFailures() {
    CoreDbServiceTestFixture fixture = new CoreDbServiceTestFixture();
    JsonSchemaService compiler = mock(JsonSchemaService.class);
    fixture.addData(
        V1CustomResourceDefinition.class,
        List.of(
            definition(
                "test-crd",
                CoreDbServiceTestFixture.SCOPE_NAME,
                new V1CustomResourceDefinitionVersion()
                    .name("v1")
                    .mappings(List.of(new V1FieldMapping(".spec.component", "Component"))))));
    CustomResourceDefinitionService sut = configure(new CustomResourceDefinitionService(compiler));

    assertThatThrownBy(() -> sut.init(fixture.version))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("must start with '/'");
    verifyNoInteractions(compiler);
  }

  private static V1CustomResourceDefinition definition(
      String name, String scope, V1CustomResourceDefinitionVersion... versions) {
    return new V1CustomResourceDefinition(
        "v1",
        "CustomResourceDefinition",
        metadata(name, scope),
        new V1CustomResourceDefinitionSpec("Dummy", List.of(versions)));
  }
}
