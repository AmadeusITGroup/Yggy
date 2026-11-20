package com.amadeus.aud.libraries.yaml.models;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

@Schema(
    description =
        """
        Represent a mapping between a field and another kind. `path` is a json pointer like
        `/spec/component` valid according to RFC 6901.

        `kind` is a Kind

        Example: `path: /spec/component` with `kind: Component` says that the field of this CRD
        `/spec/component` must be a valid Component id, and references it.

        All ids being unique per kind, no version is required
        """)
public record V1FieldMapping(
    @NotNull
        @Pattern(
            regexp = "^(?:/(?:[^~/]|~[01])*)*$",
            message = "must be a JSON Pointer, e.g. /spec/component")
        String path,
    @NotNull
        @Pattern(
            regexp = "^[A-Z][a-z0-9]*(?:[A-Z][a-z0-9]*)*$",
            message = "kind must be PascalCase, such as SuperCharger.")
        @Size(min = 3, max = 40, message = "kind must be between 3 and 40 characters long.")
        String kind) {}
