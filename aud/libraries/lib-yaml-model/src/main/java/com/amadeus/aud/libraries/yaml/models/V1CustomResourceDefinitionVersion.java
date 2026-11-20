package com.amadeus.aud.libraries.yaml.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/// Version of the CustomResourceDefinition
@Schema(description = "Version of the CustomResourceDefinition")
@JsonPropertyOrder({
  V1CustomResourceDefinitionVersion.JSON_PROPERTY_NAME,
  V1CustomResourceDefinitionVersion.JSON_PROPERTY_DEPRECATED_STATUS,
  V1CustomResourceDefinitionVersion.JSON_PROPERTY_DEPRECATED_MESSAGE,
  V1CustomResourceDefinitionVersion.JSON_PROPERTY_DEPRECATION_BLOCKING_FROM,
  V1CustomResourceDefinitionVersion.JSON_PROPERTY_SCHEMA,
  V1CustomResourceDefinitionVersion.JSON_PROPERTY_MAPPINGS
})
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class V1CustomResourceDefinitionVersion extends DeprecationSpec {
  public static final String JSON_PROPERTY_NAME = "name";
  private String name;

  public static final String JSON_PROPERTY_SCHEMA = "schema";
  private Map<String, Object> schema = new LinkedHashMap<>();

  public static final String JSON_PROPERTY_MAPPINGS = "mappings";
  private List<V1FieldMapping> mappings = new ArrayList<>();

  public V1CustomResourceDefinitionVersion() {}

  public V1CustomResourceDefinitionVersion name(String name) {
    this.name = name;
    return this;
  }

  /// Name of the custom resource definition version
  ///
  /// @return name
  @NotNull
  @Schema(required = true, description = "Name of the custom resource definition version")
  @JsonProperty(value = JSON_PROPERTY_NAME, required = true)
  @JsonInclude(value = JsonInclude.Include.ALWAYS)
  @Pattern(regexp = "^v\\d+$", message = "name must be a version number such as v1 or v2.")
  public String getName() {
    return name;
  }

  @JsonProperty(value = JSON_PROPERTY_NAME, required = true)
  @JsonInclude(value = JsonInclude.Include.ALWAYS)
  public void setName(String name) {
    this.name = name;
  }

  @Override
  public V1CustomResourceDefinitionVersion deprecatedStatus(
      @Nullable DeprecatedStatus deprecatedStatus) {
    super.deprecatedStatus(deprecatedStatus);
    return this;
  }

  @Override
  public V1CustomResourceDefinitionVersion deprecatedMessage(@Nullable String deprecatedMessage) {
    super.deprecatedMessage(deprecatedMessage);
    return this;
  }

  @Override
  public V1CustomResourceDefinitionVersion deprecationBlockingFrom(
      @Nullable java.time.LocalDate deprecationBlockingFrom) {
    super.deprecationBlockingFrom(deprecationBlockingFrom);
    return this;
  }

  public V1CustomResourceDefinitionVersion schema(Map<String, Object> schema) {
    this.schema = schema;
    return this;
  }

  /// Schema of the custom resource definition version following the JSON schema spec
  /// [v2020-12](https://json-schema.org/specification). The schema may reference other AUD objects.
  ///
  /// @return schema
  @NotNull
  @Schema(
      required = true,
      description =
          "Schema of the custom resource definition version following the JSON schema spec [v2020-12](https://json-schema.org/specification). The schema may reference other AUD objects.")
  @JsonProperty(value = JSON_PROPERTY_SCHEMA, required = true)
  @JsonInclude(value = JsonInclude.Include.ALWAYS)
  public Map<String, Object> getSchema() {
    return schema;
  }

  @JsonProperty(value = JSON_PROPERTY_SCHEMA, required = true)
  @JsonInclude(value = JsonInclude.Include.ALWAYS)
  public void setSchema(Map<String, Object> schema) {
    this.schema = schema;
  }

  @NotNull
  @Schema(description = "Mappings/links between the fields of this custom resource and other kinds")
  @JsonProperty(value = JSON_PROPERTY_MAPPINGS)
  @JsonInclude(value = JsonInclude.Include.ALWAYS)
  public List<@NotNull @Valid V1FieldMapping> getMappings() {
    return mappings;
  }

  @JsonProperty(value = JSON_PROPERTY_MAPPINGS)
  @JsonInclude(value = JsonInclude.Include.ALWAYS)
  public V1CustomResourceDefinitionVersion mappings(List<V1FieldMapping> mappings) {
    this.mappings = mappings;
    return this;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    V1CustomResourceDefinitionVersion that = (V1CustomResourceDefinitionVersion) o;
    return Objects.equals(this.name, that.name)
        && hasSameDeprecationFields(that)
        && Objects.equals(this.schema, that.schema)
        && Objects.equals(this.mappings, that.mappings);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        name,
        getDeprecatedStatus(),
        getDeprecatedMessage(),
        getDeprecationBlockingFrom(),
        schema,
        mappings);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class V1CustomResourceDefinitionVersion {\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    deprecatedStatus: ")
        .append(toIndentedString(getDeprecatedStatus()))
        .append("\n");
    sb.append("    deprecatedMessage: ")
        .append(toIndentedString(getDeprecatedMessage()))
        .append("\n");
    sb.append("    deprecationBlockingFrom: ")
        .append(toIndentedString(getDeprecationBlockingFrom()))
        .append("\n");
    sb.append("    schema: ").append(toIndentedString(schema)).append("\n");
    sb.append("    mappings: ").append(toIndentedString(mappings)).append("\n");
    sb.append("}");
    return sb.toString();
  }

  private String toIndentedString(Object o) {
    return o == null ? "null" : o.toString().replace("\n", "\n    ");
  }
}
