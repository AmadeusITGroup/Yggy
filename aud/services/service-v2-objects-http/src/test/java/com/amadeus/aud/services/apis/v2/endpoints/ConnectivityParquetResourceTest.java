package com.amadeus.aud.services.apis.v2.endpoints;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.amadeus.aud.libraries.aud.AudService;
import com.amadeus.aud.libraries.common.Constants;
import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.v2.objects.service.ConnectivityParquetService;
import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.core.Response;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("ConnectivityParquetResource Unit Tests")
class ConnectivityParquetResourceTest {

  @Test
  @DisplayName("Should return the parquet content of the latest version")
  void returnsParquetContentOfLatestVersion() {
    // Arrange
    AudService audService = mock(AudService.class);
    ConnectivityParquetService parquetService = mock(ConnectivityParquetService.class);
    ConnectivityParquetResource sut = new ConnectivityParquetResource(audService, parquetService);
    Version version = mock(Version.class);
    byte[] bytes = "parquet-bytes".getBytes(StandardCharsets.UTF_8);
    when(audService.getVersionData(Constants.LATEST)).thenReturn(Uni.createFrom().item(version));
    when(parquetService.getParquetContent(version)).thenReturn(Uni.createFrom().item(bytes));

    // Act
    Response response = sut.getParquetFile().await().indefinitely();

    // Assert
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat((byte[]) response.getEntity()).isEqualTo(bytes);
    verify(parquetService).getParquetContent(version);
  }
}
