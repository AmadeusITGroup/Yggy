package com.amadeus.aud.services.apis.models.http.responses.mixins.db;

import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.Schema;
import io.quarkus.jackson.JacksonMixin;

@JacksonMixin(Schema.class)
public interface JsonSchemaMixin {
  @JsonValue
  JsonNode getSchemaNode();
}
