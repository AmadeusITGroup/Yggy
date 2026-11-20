package com.amadeus.aud.libraries.models.core.db;

import com.fasterxml.jackson.core.JsonPointer;

public record FieldMapping(JsonPointer path, String kind) {}
