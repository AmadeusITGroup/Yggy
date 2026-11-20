package com.amadeus.aud.libraries.models.core.db;

import com.amadeus.aud.libraries.yaml.models.DeprecatedStatus;
import com.networknt.schema.Schema;
import jakarta.annotation.Nullable;
import java.time.LocalDate;
import java.util.List;

/// A custom resource version with a compiled JSON Schema and field mappings.
public record CustomResourceDefinitionVersion(
    String name,
    @Nullable DeprecatedStatus deprecatedStatus,
    @Nullable String deprecatedMessage,
    @Nullable LocalDate deprecationBlockingFrom,
    Schema schema,
    List<FieldMapping> mappings) {}
