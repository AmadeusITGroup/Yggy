package com.amadeus.aud.libraries.yaml.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/// V1CustomResourceDefinition specification
@Schema(description = "CustomResourceDefinition specification")
@JsonPropertyOrder({
  BaseResource.JSON_PROPERTY_KIND,
  V1CustomResourceDefinitionSpec.JSON_PROPERTY_VERSIONS
})
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record V1CustomResourceDefinitionSpec(
    @NotNull
        @Schema(required = true, description = "Kind of the custom resource definition spec")
        @JsonProperty(value = BaseResource.JSON_PROPERTY_KIND, required = true)
        @JsonInclude(JsonInclude.Include.ALWAYS)
        @Pattern(
            regexp = "^[A-Z][a-z0-9]*(?:[A-Z][a-z0-9]*)*$",
            message = "kind must be PascalCase, such as 'SuperCharger'.")
        @Size(min = 3, max = 40, message = "kind must be between 3 and 40 characters long.")
        String kind,
    @NotNull
        @Schema(required = true, description = "Versions of the custom resource definition spec")
        @JsonProperty(
            value = V1CustomResourceDefinitionSpec.JSON_PROPERTY_VERSIONS,
            required = true)
        @JsonInclude(JsonInclude.Include.ALWAYS)
        @Size(min = 1)
        List<@Valid V1CustomResourceDefinitionVersion> versions) {
  public static final String JSON_PROPERTY_VERSIONS = "versions";
}
