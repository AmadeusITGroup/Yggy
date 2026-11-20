package com.amadeus.aud.libraries.engine.graph.services.storage;

import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.repositories.core.db.DependencyInstancesRepository;
import com.amadeus.aud.libraries.models.core.db.DependencyInstance;
import com.amadeus.aud.libraries.models.core.db.Scope;
import jakarta.ws.rs.ServiceUnavailableException;
import java.util.HashMap;
import java.util.Map;

public final class DependencyInstanceLinkCounts {
  private DependencyInstanceLinkCounts() {}

  public static Map<String, Long> forScope(Version version, String scope) {
    DependencyInstancesRepository repository = version.getDependencyInstancesRepository();
    if (repository == null || repository.getData() == null) {
      throw new ServiceUnavailableException(
          "Dependency Instances repository is not ready for version: "
              + version.getVersionNumber());
    }

    Map<String, Long> counts = new HashMap<>();
    for (DependencyInstance dependencyInstance : repository.getData().values()) {
      Scope owner = dependencyInstance.getScope();
      if (owner != null && owner.getName().equalsIgnoreCase(scope)) {
        counts.put(dependencyInstance.id(), 0L);
      }
    }
    return counts;
  }
}
