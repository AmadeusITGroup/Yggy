package com.amadeus.aud.libraries.engine.graph.services.storage.inmemory;

import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.DependencyInstancesRepository;
import com.amadeus.aud.libraries.engine.graph.models.Graph;
import com.amadeus.aud.libraries.engine.graph.models.GraphStatistics;
import com.amadeus.aud.libraries.models.core.db.ComponentInstance;
import com.amadeus.aud.libraries.models.core.db.DependencyInstance;
import java.util.HashMap;
import java.util.Map;

/// Computes [GraphStatistics] from a [Graph] and its associated [Version].
public final class GraphStatisticsComputer {

  private GraphStatisticsComputer() {}

  public static GraphStatistics compute(Graph graph, Version version) {
    Map<String, Long> scopeNbLink = new HashMap<>();
    Map<String, Long> scopeNbNode = new HashMap<>();

    for (ComponentInstance node : graph.getNodes().values()) {
      scopeNbNode.merge(node.getScope().getName(), 1L, Long::sum);
    }

    DependencyInstancesRepository depRepo = version.getDependencyInstancesRepository();

    for (com.amadeus.aud.libraries.engine.graph.models.Edge edge : graph.getEdges().values()) {
      String depId = edge.getDependencyInstance().id();
      DependencyInstance di = depRepo != null ? depRepo.get(depId) : null;
      String linkScopeName = di != null ? di.getScope().getName() : "unknown";
      scopeNbLink.merge(linkScopeName, 1L, Long::sum);
    }

    return new GraphStatistics(
        Map.copyOf(scopeNbLink),
        Map.copyOf(scopeNbNode),
        graph.getNodes().size(),
        graph.getEdges().size());
  }
}
