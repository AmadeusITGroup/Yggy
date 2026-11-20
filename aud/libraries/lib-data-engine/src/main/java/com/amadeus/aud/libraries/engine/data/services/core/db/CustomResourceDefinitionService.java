package com.amadeus.aud.libraries.engine.data.services.core.db;

import com.amadeus.aud.libraries.common.LogExecutionTime;
import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.CustomResourceDefinitionsRepository;
import com.amadeus.aud.libraries.engine.data.services.core.db.base.BaseService;
import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinition;
import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.models.core.db.FieldMapping;
import com.amadeus.aud.libraries.models.core.db.Scope;
import com.amadeus.aud.libraries.models.parsing.JsonSchemaService;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.yaml.models.V1FieldMapping;
import com.fasterxml.jackson.core.JsonPointer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class CustomResourceDefinitionService
    extends BaseService<CustomResourceDefinition, V1CustomResourceDefinition> {
  private final JsonSchemaService jsonSchemaService;

  @Inject
  public CustomResourceDefinitionService(JsonSchemaService jsonSchemaService) {
    this.jsonSchemaService = jsonSchemaService;
  }

  @Override
  protected CustomResourceDefinitionsRepository getRepository(Version version) {
    CustomResourceDefinitionsRepository customResourceDefinitionsRepository =
        new CustomResourceDefinitionsRepository();
    version.setCustomResourceDefinitionsRepository(customResourceDefinitionsRepository);
    return customResourceDefinitionsRepository;
  }

  @LogExecutionTime
  public void init(Version version) {
    init(
        version,
        CustomResourceDefinition.class,
        V1CustomResourceDefinition.class,
        (CustomResourceDefinition customResourceDefinition, Scope scope) -> {
          initVersions(customResourceDefinition);
          if (scope == null) {
            return;
          }
          scope.addCustomResourceDefinition(customResourceDefinition);
        });
  }

  private void initVersions(CustomResourceDefinition definition) {
    List<CustomResourceDefinitionVersion> versions = new ArrayList<>();
    for (V1CustomResourceDefinitionVersion version : definition.getData().getSpec().versions()) {
      List<FieldMapping> mappings = new ArrayList<>();
      for (V1FieldMapping mapping : version.getMappings()) {
        mappings.add(new FieldMapping(JsonPointer.compile(mapping.path()), mapping.kind()));
      }
      versions.add(
          new CustomResourceDefinitionVersion(
              version.getName(),
              version.getDeprecatedStatus(),
              version.getDeprecatedMessage(),
              version.getDeprecationBlockingFrom(),
              jsonSchemaService.compile(version.getSchema()),
              List.copyOf(mappings)));
    }
    definition.setVersions(versions);
  }
}
