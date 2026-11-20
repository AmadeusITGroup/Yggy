package com.amadeus.aud.services.apis.models.http.responses.mixins.db;

import com.amadeus.aud.libraries.backend.models.AbstractBaseMixin;
import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinition;
import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.quarkus.jackson.JacksonMixin;
import java.util.List;

@JsonPropertyOrder({
  AbstractBaseMixin.JSON_PROPERTY_ID,
  AbstractBaseMixin.JSON_PROPERTY_NAME,
  AbstractBaseMixin.JSON_PROPERTY_TYPE,
  AbstractBaseMixin.JSON_PROPERTY_SCOPE,
  AbstractBaseMixin.JSON_PROPERTY_COMMENT,
  AbstractBaseMixin.JSON_PROPERTY_TAGS,
  AbstractBaseMixin.JSON_PROPERTY_PROVIDER_SPECIFIC,
  CustomResourceDefinitionMixin.JSON_PROPERTY_KIND,
  CustomResourceDefinitionMixin.JSON_PROPERTY_VERSIONS
})
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JacksonMixin(CustomResourceDefinition.class)
public interface CustomResourceDefinitionMixin
    extends AbstractBaseMixin<V1CustomResourceDefinition> {
  String JSON_PROPERTY_KIND = "kind";
  String JSON_PROPERTY_VERSIONS = "versions";

  @JsonProperty(JSON_PROPERTY_KIND)
  String getKind();

  @JsonProperty(JSON_PROPERTY_VERSIONS)
  List<CustomResourceDefinitionVersion> getVersions();
}
