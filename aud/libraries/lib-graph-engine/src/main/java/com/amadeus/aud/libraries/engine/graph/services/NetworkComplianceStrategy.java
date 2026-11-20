package com.amadeus.aud.libraries.engine.graph.services;

import com.amadeus.aud.libraries.models.core.db.ComponentInstance;
import java.util.function.BiPredicate;

/// Strategy interface for determining whether network compliance verification is required for an
/// edge between two component instances. Network compliance covers firewall rules, NSGs, and
/// network policies.
///
/// This is distinct from scope-level governance (`Scope.governanceActivationLevel`), which controls
/// whether connection approvals are enforced for a scope.
///
/// The default strategy [#NONE] always returns `false`, which is the behavior used by the checker
/// CLI where network compliance is not relevant.
@FunctionalInterface
public interface NetworkComplianceStrategy
    extends BiPredicate<ComponentInstance, ComponentInstance> {

  /// Default strategy: network compliance is never required. Used by the checker CLI.
  NetworkComplianceStrategy NONE = (_, _) -> false;

  /// Determine whether network compliance verification is required for an edge between the given
  /// source and destination.
  ///
  /// @param source the source component instance
  /// @param destination the destination component instance
  /// @return `true` if network compliance is required for this edge
  boolean isNetworkComplianceRequired(ComponentInstance source, ComponentInstance destination);

  @Override
  default boolean test(ComponentInstance source, ComponentInstance destination) {
    return isNetworkComplianceRequired(source, destination);
  }
}
