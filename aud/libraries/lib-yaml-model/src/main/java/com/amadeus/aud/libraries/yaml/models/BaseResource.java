package com.amadeus.aud.libraries.yaml.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/// Resource envelope with record-style accessors and compatible JavaBean getters.
///
/// You should make the resource into a record (eg: V1CustomResourceDefinition).
///
/// JAvaBean getters are only kept for all old V1* classes.
@Schema(description = "Resource envelope without a fixed API version.")
@JsonPropertyOrder({
  BaseResource.JSON_PROPERTY_API_VERSION,
  BaseResource.JSON_PROPERTY_KIND,
  BaseResource.JSON_PROPERTY_METADATA
})
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public interface BaseResource<S> extends ModelElement {
  String JSON_PROPERTY_API_VERSION = "apiVersion";
  String JSON_PROPERTY_KIND = "kind";
  String JSON_PROPERTY_METADATA = "metadata";

  String apiVersion();

  String kind();

  V1Metadata metadata();

  default @Nullable S spec() {
    return null;
  }

  @NotNull
  @Schema(required = true, description = "Resource API version")
  @JsonProperty(value = JSON_PROPERTY_API_VERSION, required = true)
  @JsonInclude(JsonInclude.Include.ALWAYS)
  default String getApiVersion() {
    return apiVersion();
  }

  @NotNull
  @Schema(required = true, description = "Kind of resource.")
  @JsonProperty(value = JSON_PROPERTY_KIND, required = true)
  @JsonInclude(JsonInclude.Include.ALWAYS)
  default String getKind() {
    return kind();
  }

  @Override
  @NotNull
  @Valid
  @Schema(required = true, description = "Resource metadata.")
  @JsonProperty(value = JSON_PROPERTY_METADATA, required = true)
  @JsonInclude(JsonInclude.Include.ALWAYS)
  default V1Metadata getMetadata() {
    return metadata();
  }

  @Override
  @JsonInclude(JsonInclude.Include.NON_NULL)
  default @Nullable S getSpec() {
    return spec();
  }
}
