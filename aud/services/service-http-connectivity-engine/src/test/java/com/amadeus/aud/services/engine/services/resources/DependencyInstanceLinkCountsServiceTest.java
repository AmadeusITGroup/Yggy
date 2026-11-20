package com.amadeus.aud.services.engine.services.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.amadeus.aud.libraries.engine.data.DataEngine;
import com.amadeus.aud.libraries.engine.graph.models.GraphStatistics;
import com.amadeus.aud.libraries.engine.graph.services.storage.GraphEngineService;
import com.amadeus.aud.libraries.engine.graph.services.storage.SimpleGraphVersion;
import com.amadeus.aud.services.engine.services.core.GraphCoreService;
import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.NotFoundException;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DependencyInstanceLinkCountsServiceTest {
  @Test
  void usesTheResolvedGraphVersionForScopedCounts() {
    GraphCoreService core = mock(GraphCoreService.class);
    GraphEngineService engine = mock(GraphEngineService.class);
    GraphResourceService sut = new GraphResourceService(core, engine, mock(DataEngine.class));
    when(core.getVersion("latest"))
        .thenReturn(
            new SimpleGraphVersion(
                "1.0.0", LocalDateTime.MIN, new GraphStatistics(Map.of(), Map.of(), 0L, 0L)));
    Map<String, Long> counts = Map.of("lz***dependency", 2L);
    when(engine.getDependencyInstanceLinkCounts("1.0.0", "owner"))
        .thenReturn(Uni.createFrom().item(counts));

    assertThat(sut.getDependencyInstanceLinkCounts("latest", "owner")).isEqualTo(counts);
  }

  @Test
  void rejectsUninitializedGraphVersions() {
    GraphCoreService core = mock(GraphCoreService.class);
    GraphEngineService engine = mock(GraphEngineService.class);
    GraphResourceService sut = new GraphResourceService(core, engine, mock(DataEngine.class));

    assertThatThrownBy(() -> sut.getDependencyInstanceLinkCounts("1.0.0", "owner"))
        .isInstanceOf(NotFoundException.class);
    verifyNoInteractions(engine);
  }
}
