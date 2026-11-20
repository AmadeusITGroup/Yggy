package com.amadeus.aud.libraries.yaml.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import java.util.Objects;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

// Shared deprecation properties for YAML model specifications.
public abstract class DeprecationSpec {
  public static final String JSON_PROPERTY_DEPRECATED_STATUS = "deprecatedStatus";
  public static final String JSON_PROPERTY_DEPRECATED_MESSAGE = "deprecatedMessage";
  public static final String JSON_PROPERTY_DEPRECATION_BLOCKING_FROM = "deprecation_blocking_from";

  @Nullable private DeprecatedStatus deprecatedStatus = DeprecatedStatus.NONE;
  @Nullable private String deprecatedMessage;
  @Nullable private java.time.LocalDate deprecationBlockingFrom;

  protected DeprecationSpec() {}

  public DeprecationSpec deprecatedStatus(@Nullable DeprecatedStatus deprecatedStatus) {
    this.deprecatedStatus = deprecatedStatus;
    return this;
  }

  /// Deprecation status of this element.
  ///
  /// @return the deprecation status, or null if not set
  @Valid
  @Schema(description = "Deprecation status of this element.")
  @JsonProperty(value = JSON_PROPERTY_DEPRECATED_STATUS)
  @JsonInclude(value = JsonInclude.Include.USE_DEFAULTS)
  public @Nullable DeprecatedStatus getDeprecatedStatus() {
    return deprecatedStatus;
  }

  @JsonProperty(value = JSON_PROPERTY_DEPRECATED_STATUS)
  @JsonInclude(value = JsonInclude.Include.USE_DEFAULTS)
  public void setDeprecatedStatus(@Nullable DeprecatedStatus deprecatedStatus) {
    this.deprecatedStatus = deprecatedStatus;
  }

  public DeprecationSpec deprecatedMessage(@Nullable String deprecatedMessage) {
    this.deprecatedMessage = deprecatedMessage;
    return this;
  }

  /// Additional information to help users migrate away from this deprecated element.
  ///
  /// @return the deprecation message, or null if not set
  @Schema(
      description =
          "Additional information to help users migrate away from this deprecated element.")
  @JsonProperty(value = JSON_PROPERTY_DEPRECATED_MESSAGE)
  @JsonInclude(value = JsonInclude.Include.USE_DEFAULTS)
  public @Nullable String getDeprecatedMessage() {
    return deprecatedMessage;
  }

  @JsonProperty(value = JSON_PROPERTY_DEPRECATED_MESSAGE)
  @JsonInclude(value = JsonInclude.Include.USE_DEFAULTS)
  public void setDeprecatedMessage(@Nullable String deprecatedMessage) {
    this.deprecatedMessage = deprecatedMessage;
  }

  public DeprecationSpec deprecationBlockingFrom(
      @Nullable java.time.LocalDate deprecationBlockingFrom) {
    this.deprecationBlockingFrom = deprecationBlockingFrom;
    return this;
  }

  /// Last warning day for a deprecation with status Error. Blocking starts the following day. Only
  /// valid when the deprecation status is `Error`.
  ///
  /// @return the last warning day, or null if not set
  @Valid
  @Schema(
      description =
          "Last warning day for a deprecation with status Error. Blocking starts the following day. Only valid when the deprecation status is Error.")
  @JsonProperty(value = JSON_PROPERTY_DEPRECATION_BLOCKING_FROM)
  @JsonInclude(value = JsonInclude.Include.USE_DEFAULTS)
  public @Nullable java.time.LocalDate getDeprecationBlockingFrom() {
    return deprecationBlockingFrom;
  }

  @JsonProperty(value = JSON_PROPERTY_DEPRECATION_BLOCKING_FROM)
  @JsonInclude(value = JsonInclude.Include.USE_DEFAULTS)
  public void setDeprecationBlockingFrom(@Nullable java.time.LocalDate deprecationBlockingFrom) {
    this.deprecationBlockingFrom = deprecationBlockingFrom;
  }

  protected final boolean hasSameDeprecationFields(DeprecationSpec other) {
    return Objects.equals(getDeprecatedStatus(), other.getDeprecatedStatus())
        && Objects.equals(getDeprecatedMessage(), other.getDeprecatedMessage())
        && Objects.equals(getDeprecationBlockingFrom(), other.getDeprecationBlockingFrom());
  }
}
