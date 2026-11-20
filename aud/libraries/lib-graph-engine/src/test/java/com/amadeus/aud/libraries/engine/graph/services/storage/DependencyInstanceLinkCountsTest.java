package com.amadeus.aud.libraries.engine.graph.services.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.DependencyInstancesRepository;
import com.amadeus.aud.libraries.models.core.db.DependencyInstance;
import com.amadeus.aud.libraries.models.core.db.Scope;
import jakarta.ws.rs.ServiceUnavailableException;
import org.junit.jupiter.api.Test;

class DependencyInstanceLinkCountsTest {
  @Test
  void rejectsUnavailableDependencyInstanceData() {
    Version version = new Version();
    version.setVersionNumber("1.0.0");

    assertThatThrownBy(() -> DependencyInstanceLinkCounts.forScope(version, "owner"))
        .isInstanceOf(ServiceUnavailableException.class)
        .hasMessageContaining("1.0.0");

    DependencyInstancesRepository repository = new DependencyInstancesRepository();
    repository.setData(null);
    version.setDependencyInstancesRepository(repository);

    assertThatThrownBy(() -> DependencyInstanceLinkCounts.forScope(version, "owner"))
        .isInstanceOf(ServiceUnavailableException.class);
  }

  @Test
  void emptyRepositoriesAndUnownedInstancesProduceNoCounts() {
    Version version = new Version();
    DependencyInstancesRepository repository = new DependencyInstancesRepository();
    version.setDependencyInstancesRepository(repository);

    assertThat(DependencyInstanceLinkCounts.forScope(version, "owner")).isEmpty();

    DependencyInstance unowned = new DependencyInstance();
    unowned.setUniqueIdFrom("unowned");
    repository.put(unowned.id(), unowned);
    Scope other = new Scope();
    other.setName("other");
    DependencyInstance foreign = new DependencyInstance();
    foreign.setUniqueIdFrom("foreign");
    foreign.setScope(other);
    repository.put(foreign.id(), foreign);

    assertThat(DependencyInstanceLinkCounts.forScope(version, "owner")).isEmpty();
  }
}
