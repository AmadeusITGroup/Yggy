package com.amadeus.aud.services.apis.models.http.responses.mixins.db;

import com.amadeus.aud.libraries.models.core.db.FieldMapping;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.quarkus.jackson.JacksonMixin;

@JsonPropertyOrder({FieldMappingMixin.JSON_PROPERTY_PATH, FieldMappingMixin.JSON_PROPERTY_KIND})
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JacksonMixin(FieldMapping.class)
public interface FieldMappingMixin {
  String JSON_PROPERTY_PATH = "path";
  String JSON_PROPERTY_KIND = "kind";

  @JsonProperty(JSON_PROPERTY_PATH)
  @JsonInclude(JsonInclude.Include.ALWAYS)
  @JsonSerialize(using = ToStringSerializer.class)
  JsonPointer path();

  @JsonProperty(JSON_PROPERTY_KIND)
  String kind();
}
