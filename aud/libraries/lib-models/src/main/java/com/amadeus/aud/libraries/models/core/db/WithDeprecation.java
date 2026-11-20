package com.amadeus.aud.libraries.models.core.db;

import com.amadeus.aud.libraries.yaml.models.DeprecatedStatus;
import jakarta.annotation.Nullable;
import java.time.LocalDate;

/// Interface for entities that support deprecation.
///
/// Entities implementing this interface support deprecation status, migration messages, and an
/// optional last warning day before a deprecation with status [DeprecatedStatus#ERROR] blocks its
/// users.
///
/// The deprecation status can be:
///
/// - null - Not deprecated
/// - DeprecatedStatus.WARNING - Deprecated with warning (informational, not blocking)
/// - DeprecatedStatus.ERROR - Deprecated with error (blocking the merge of PR) after the optional
///   deprecated enforcement date
public interface WithDeprecation {

  /// Gets the deprecation status of this entity.
  ///
  /// @return the deprecation status enum (WARNING or ERROR), or null if not deprecated
  @Nullable
  DeprecatedStatus getDeprecatedStatus();

  /// Gets the deprecation message providing additional information about the deprecation.
  ///
  /// This message typically includes information about:
  ///
  /// - Replacement information (what to use instead)
  /// - Owner contact details
  /// - Migration guidance
  ///
  /// @return the deprecation message, or null if not set
  @Nullable
  String getDeprecatedMessage();

  /// Gets the last warning day for a deprecation with status [DeprecatedStatus#ERROR].
  ///
  /// On this date, users still get a future error and can migrate. They get an error starting the
  /// following day.
  ///
  /// Only valid when the deprecation status is [DeprecatedStatus#ERROR].
  ///
  /// @return the last warning day before blocking starts, or null if not set
  @Nullable
  LocalDate getDeprecationBlockingFrom();
}
