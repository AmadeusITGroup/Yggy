package com.amadeus.aud.libraries.models.core.db;

import com.amadeus.aud.libraries.models.core.db.base.AbstractBase;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import jakarta.persistence.Entity;
import jakarta.persistence.Transient;
import java.util.List;
import java.util.Objects;

@Entity
public class CustomResourceDefinition extends AbstractBase<V1CustomResourceDefinition> {
  @Transient private List<CustomResourceDefinitionVersion> versions;

  public CustomResourceDefinition(V1CustomResourceDefinition customResourceDefinition) {
    super(
        customResourceDefinition,
        Objects.requireNonNull(
                Objects.requireNonNull(
                        customResourceDefinition, "customResourceDefinition cannot be null")
                    .getMetadata(),
                "metadata cannot be null")
            .getName());
    Objects.requireNonNull(
        customResourceDefinition.getSpec(), "customResourceDefinition spec cannot be null");
    versions = List.of();
  }

  public CustomResourceDefinition() {
    super();
  }

  public String getKind() {
    return getData().getSpec().kind();
  }

  public List<CustomResourceDefinitionVersion> getVersions() {
    return versions;
  }

  public void setVersions(List<CustomResourceDefinitionVersion> versions) {
    this.versions = versions;
  }
}
