package com.amadeus.aud.services.engine.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.amadeus.aud.libraries.engine.graph.services.storage.postgres.EdgeEntity;
import com.amadeus.aud.libraries.engine.graph.services.storage.postgres.NodeEntity;
import com.amadeus.aud.libraries.engine.graph.services.storage.postgres.PostgresEdgeRepository;
import com.amadeus.aud.libraries.yaml.models.StatisticsScope;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nullable;
import jakarta.enterprise.inject.Instance;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("integration")
class DependencyInstanceLinkCountsIT {
  @Test
  void groupedQueryCountsOnlySelectedInstancesWithinTheVersionRange() {
    try (SessionFactory factory =
            new Configuration()
                .addAnnotatedClass(EdgeEntity.class)
                .addAnnotatedClass(NodeEntity.class)
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:" + UUID.randomUUID())
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .setProperty("hibernate.cache.use_second_level_cache", "false")
                .buildSessionFactory();
        Session session = factory.openSession()) {
      session.beginTransaction();
      session.persist(edge("lz-a***same-name", 1, 3));
      session.persist(edge("lz-a***same-name", 2, null));
      session.persist(edge("lz-a***same-name", 4, null));
      session.persist(edge("lz-b***same-name", 1, 2));
      session.persist(edge("lz-b***same-name", 3, null));
      session.persist(edge("foreign", 1, null));
      session.flush();
      PostgresEdgeRepository repository =
          new PostgresEdgeRepository(instance(session), instance(mock(DataSource.class)));
      Set<String> selected = Set.of("lz-a***same-name", "lz-b***same-name", "unused");

      assertThat(repository.countByDependencyInstances(1, selected))
          .containsExactlyInAnyOrderEntriesOf(
              Map.of("lz-a***same-name", 1L, "lz-b***same-name", 1L));
      assertThat(repository.countByDependencyInstances(2, selected))
          .containsExactlyInAnyOrderEntriesOf(Map.of("lz-a***same-name", 2L));
      assertThat(repository.countByDependencyInstances(3, selected))
          .containsExactlyInAnyOrderEntriesOf(
              Map.of("lz-a***same-name", 1L, "lz-b***same-name", 1L));
      assertThat(repository.countByDependencyInstances(4, selected))
          .containsExactlyInAnyOrderEntriesOf(
              Map.of("lz-a***same-name", 2L, "lz-b***same-name", 1L));
      assertThat(repository.countByDependencyInstances(2, Set.of())).isEmpty();
      session.getTransaction().rollback();
    }
  }

  @Test
  void serializesScopedCountsWithFullIdsLongValuesAndZeros() throws Exception {
    StatisticsScope statistics =
        new StatisticsScope()
            .scope("owner")
            .dependencyInstanceLinkCounts(
                Map.of("lz-a***same-name", 3_000_000_000L, "lz-b***same-name", 0L));
    ObjectMapper mapper = new ObjectMapper();

    JsonNode json = mapper.readTree(mapper.writeValueAsString(statistics));

    assertThat(json.has("dependencyInstanceLinkCounts")).isFalse();
    assertThat(json.path("dependency_instance_link_counts").size()).isEqualTo(2);
    assertThat(json.path("dependency_instance_link_counts").path("lz-a***same-name").longValue())
        .isEqualTo(3_000_000_000L);
    assertThat(json.path("dependency_instance_link_counts").path("lz-b***same-name").longValue())
        .isZero();
    assertThat(mapper.readValue(mapper.writeValueAsString(statistics), StatisticsScope.class))
        .isEqualTo(statistics);
  }

  @Test
  void distinguishesEmptyScopedCountsFromUnrequestedCounts() throws Exception {
    ObjectMapper mapper = new ObjectMapper();
    StatisticsScope statistics = new StatisticsScope().scope("owner");

    JsonNode globalScope = mapper.readTree(mapper.writeValueAsString(statistics));
    statistics.setDependencyInstanceLinkCounts(Map.of());
    JsonNode scoped = mapper.readTree(mapper.writeValueAsString(statistics));

    assertThat(globalScope.has("dependency_instance_link_counts")).isFalse();
    assertThat(scoped.has("dependency_instance_link_counts")).isTrue();
    assertThat(scoped.path("dependency_instance_link_counts").isObject()).isTrue();
    assertThat(scoped.path("dependency_instance_link_counts").size()).isZero();
  }

  private static EdgeEntity edge(
      String dependencyInstanceId, int addedInVersionRank, @Nullable Integer removedInVersionRank) {
    EdgeEntity edge = new EdgeEntity();
    edge.setDependencyInstanceId(dependencyInstanceId);
    edge.setAddedInVersionRank(addedInVersionRank);
    edge.setRemovedInVersionRank(removedInVersionRank);
    return edge;
  }

  private static <T> Instance<T> instance(T value) {
    @SuppressWarnings("unchecked")
    Instance<T> instance = mock(Instance.class);
    when(instance.get()).thenReturn(value);
    return instance;
  }
}
