package com.amadeus.aud.libraries.engine.graph.services.storage.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.DependencyInstancesRepository;
import com.amadeus.aud.libraries.engine.graph.models.Edge;
import com.amadeus.aud.libraries.engine.graph.models.Graph;
import com.amadeus.aud.libraries.engine.graph.models.GraphBuilder;
import com.amadeus.aud.libraries.engine.graph.models.GraphStatistics;
import com.amadeus.aud.libraries.engine.graph.models.VersionData;
import com.amadeus.aud.libraries.engine.graph.services.GraphService;
import com.amadeus.aud.libraries.engine.graph.services.storage.postgres.GraphEntity;
import com.amadeus.aud.libraries.models.core.db.Component;
import com.amadeus.aud.libraries.models.core.db.ComponentInstance;
import com.amadeus.aud.libraries.models.core.db.DependencyInstance;
import com.amadeus.aud.libraries.models.core.db.Scope;
import com.amadeus.aud.libraries.models.core.db.Service;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.InvocationOnMock;

class GraphStatisticsComputerTest {
  @Test
  void countsIsolatedNodesWhenThereAreNoEdges() {
    GraphStatistics statistics = GraphStatisticsComputer.compute(isolatedGraph(), version());

    assertThat(statistics.scopeNbNode())
        .containsExactlyInAnyOrderEntriesOf(Map.of("scope-a", 2L, "scope-b", 1L));
    assertThat(statistics.globalNodesCount()).isEqualTo(3L);
    assertThat(statistics.scopeNbLink()).isEmpty();
    assertThat(statistics.globalLinksCount()).isZero();
  }

  @Test
  void countsConnectedAndIsolatedNodesOnceWithoutChangingLinkCounts() {
    Version version = version();
    DependencyInstance dependency = new DependencyInstance();
    dependency.setUniqueIdFrom("dependency");
    dependency.setName("dependency");
    Scope owner = new Scope();
    owner.setName("dependency-scope");
    dependency.setScope(owner);
    version.getDependencyInstancesRepository().put(dependency.id(), dependency);
    ComponentInstance source = node("source", "scope-a");
    ComponentInstance destination = node("destination", "scope-b");
    GraphBuilder builder = new GraphBuilder(version.getVersionNumber());
    builder.putNode(source.id(), source);
    builder.putNode(destination.id(), destination);
    builder.putNode("isolated-a", node("isolated-a", "scope-a"));
    builder.putNode("isolated-c", node("isolated-c", "scope-c"));
    Edge first = new Edge(source, destination, dependency, service("first"), true);
    Edge second = new Edge(source, destination, dependency, service("second"), false);
    builder.putEdge(first.getId(), first);
    builder.putEdge(second.getId(), second);

    GraphStatistics statistics = GraphStatisticsComputer.compute(builder.build(), version);

    assertThat(statistics.scopeNbNode())
        .containsExactlyInAnyOrderEntriesOf(Map.of("scope-a", 2L, "scope-b", 1L, "scope-c", 1L));
    assertThat(statistics.globalNodesCount()).isEqualTo(4L);
    assertThat(statistics.scopeNbLink())
        .containsExactlyInAnyOrderEntriesOf(Map.of("dependency-scope", 2L));
    assertThat(statistics.globalLinksCount()).isEqualTo(2L);
  }

  @Test
  void inMemorySnapshotsIncludeIsolatedNodesInScopeStatistics() {
    Version version = version();
    Graph graph = isolatedGraph();
    GraphService graphService = mock(GraphService.class);
    doAnswer(
            (InvocationOnMock invocation) -> {
              GraphBuilder builder = invocation.getArgument(0);
              for (ComponentInstance node : graph.getNodes().values()) {
                builder.putNode(node.id(), node);
              }
              return null;
            })
        .when(graphService)
        .populateGraphFromDependencies(any(GraphBuilder.class), eq(version));
    GraphDataMapper mapper = new GraphDataMapper(graphService, new InMemoryDeduplicationPool());

    VersionData snapshot = mapper.buildVersionData(version);

    assertThat(snapshot.nodes()).hasSize(3);
    assertThat(snapshot.statistics().scopeNbNode())
        .containsExactlyInAnyOrderEntriesOf(Map.of("scope-a", 2L, "scope-b", 1L));
    assertThat(snapshot.statistics().globalNodesCount()).isEqualTo(3L);
  }

  @Test
  void postgresSnapshotsStoreCompleteScopedNodeCounts() {
    GraphEntity snapshot = new GraphEntity();

    snapshot.computeAndApplyStatistics(isolatedGraph(), version());

    assertThat(snapshot.toStatistics().scopeNbNode())
        .containsExactlyInAnyOrderEntriesOf(Map.of("scope-a", 2L, "scope-b", 1L));
    assertThat(snapshot.toStatistics().globalNodesCount()).isEqualTo(3L);
  }

  private static Version version() {
    Version version = new Version();
    version.setVersionNumber("1.0.0");
    version.setDependencyInstancesRepository(new DependencyInstancesRepository());
    return version;
  }

  private static Graph isolatedGraph() {
    GraphBuilder builder = new GraphBuilder("1.0.0");
    builder.putNode("first", node("first", "scope-a"));
    builder.putNode("second", node("second", "scope-a"));
    builder.putNode("third", node("third", "scope-b"));
    return builder.build();
  }

  private static ComponentInstance node(String id, String scopeName) {
    Scope scope = new Scope();
    scope.setName(scopeName);
    ComponentInstance node = new ComponentInstance();
    node.setUniqueIdFrom(id);
    node.setName(id);
    node.setScope(scope);
    return node;
  }

  private static Service service(String name) {
    Component component = new Component();
    component.setName("component");
    Service service = new Service();
    service.setName(name);
    service.setComponent(component);
    return service;
  }
}
