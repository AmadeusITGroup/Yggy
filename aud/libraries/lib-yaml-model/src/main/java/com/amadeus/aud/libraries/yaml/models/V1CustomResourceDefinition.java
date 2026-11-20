package com.amadeus.aud.libraries.yaml.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/// Definition of a custom resource kind and its versions, validated as API version v1.
@Schema(description = "Definition of a custom resource kind and its versions")
@JsonPropertyOrder({V1CustomResourceDefinition.JSON_PROPERTY_SPEC})
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record V1CustomResourceDefinition(
    @Pattern(regexp = "^v1$")
        @JsonProperty(value = BaseResource.JSON_PROPERTY_API_VERSION, required = true)
        String apiVersion,
    @JsonProperty(value = BaseResource.JSON_PROPERTY_KIND, required = true) String kind,
    @JsonProperty(value = BaseResource.JSON_PROPERTY_METADATA, required = true) V1Metadata metadata,
    @NotNull
        @Valid
        @Schema(required = true, description = "Specification of the custom resource definition")
        @JsonProperty(value = V1CustomResourceDefinition.JSON_PROPERTY_SPEC, required = true)
        @JsonInclude(JsonInclude.Include.ALWAYS)
        V1CustomResourceDefinitionSpec spec)
    implements BaseResource<V1CustomResourceDefinitionSpec> {
  public static final String JSON_PROPERTY_SPEC = "spec";
}
