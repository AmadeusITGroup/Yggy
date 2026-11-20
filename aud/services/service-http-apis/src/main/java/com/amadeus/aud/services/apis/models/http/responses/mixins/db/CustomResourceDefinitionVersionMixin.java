package com.amadeus.aud.services.apis.models.http.responses.mixins.db;

import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.models.core.db.FieldMapping;
import com.amadeus.aud.libraries.yaml.models.DeprecatedStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.networknt.schema.Schema;
import io.quarkus.jackson.JacksonMixin;
import jakarta.annotation.Nullable;
import java.time.LocalDate;
import java.util.List;

@JsonPropertyOrder({
  CustomResourceDefinitionVersionMixin.JSON_PROPERTY_NAME,
  CustomResourceDefinitionVersionMixin.JSON_PROPERTY_DEPRECATED_STATUS,
  CustomResourceDefinitionVersionMixin.JSON_PROPERTY_DEPRECATED_MESSAGE,
  CustomResourceDefinitionVersionMixin.JSON_PROPERTY_DEPRECATION_BLOCKING_FROM,
  CustomResourceDefinitionVersionMixin.JSON_PROPERTY_SCHEMA,
  CustomResourceDefinitionVersionMixin.JSON_PROPERTY_MAPPINGS
})
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JacksonMixin(CustomResourceDefinitionVersion.class)
public interface CustomResourceDefinitionVersionMixin {
  String JSON_PROPERTY_NAME = "name";
  String JSON_PROPERTY_DEPRECATED_STATUS = "deprecated_status";
  String JSON_PROPERTY_DEPRECATED_MESSAGE = "deprecated_message";
  String JSON_PROPERTY_DEPRECATION_BLOCKING_FROM = "deprecation_blocking_from";
  String JSON_PROPERTY_SCHEMA = "schema";
  String JSON_PROPERTY_MAPPINGS = "mappings";

  @JsonProperty(JSON_PROPERTY_NAME)
  String name();

  @JsonProperty(JSON_PROPERTY_DEPRECATED_STATUS)
  @Nullable
  DeprecatedStatus deprecatedStatus();

  @JsonProperty(JSON_PROPERTY_DEPRECATED_MESSAGE)
  @Nullable
  String deprecatedMessage();

  @JsonProperty(JSON_PROPERTY_DEPRECATION_BLOCKING_FROM)
  @Nullable
  LocalDate deprecationBlockingFrom();

  @JsonProperty(JSON_PROPERTY_SCHEMA)
  @JsonInclude(JsonInclude.Include.ALWAYS)
  Schema schema();

  @JsonProperty(JSON_PROPERTY_MAPPINGS)
  @JsonInclude(JsonInclude.Include.ALWAYS)
  List<FieldMapping> mappings();
}
