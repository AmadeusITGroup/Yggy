package com.amadeus.aud.libraries.v2.objects.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.amadeus.aud.libraries.engine.data.configs.AudDataConfig;
import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobAsyncClient;
import com.azure.storage.blob.BlobContainerAsyncClient;
import com.azure.storage.blob.BlobServiceAsyncClient;
import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.InternalServerErrorException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

@DisplayName("ConnectivityParquetService Unit Tests")
class ConnectivityParquetServiceTest {

  private static final byte[] CONTENT = "parquet-bytes".getBytes(StandardCharsets.UTF_8);

  private BlobAsyncClient blobClient;
  private Version version;
  private ConnectivityParquetService sut;

  @BeforeEach
  void setUp() {
    AudDataConfig audDataConfig = mock(AudDataConfig.class);
    AudDataConfig.CloudStorageConfig cloudStorageConfig =
        mock(AudDataConfig.CloudStorageConfig.class);
    when(audDataConfig.cloudStorage()).thenReturn(cloudStorageConfig);
    when(cloudStorageConfig.versionContainerName()).thenReturn("aud-version");

    BlobServiceAsyncClient blobServiceAsyncClient = mock(BlobServiceAsyncClient.class);
    BlobContainerAsyncClient containerClient = mock(BlobContainerAsyncClient.class);
    blobClient = mock(BlobAsyncClient.class);

    when(blobServiceAsyncClient.getBlobContainerAsyncClient("aud-version"))
        .thenReturn(containerClient);
    when(containerClient.getBlobAsyncClient("latest_links.parquet")).thenReturn(blobClient);
    when(blobClient.downloadContent()).thenReturn(Mono.just(BinaryData.fromBytes(CONTENT)));

    version = mock(Version.class);
    sut = new ConnectivityParquetService(audDataConfig, blobServiceAsyncClient);
  }

  @Test
  @DisplayName("Should download the parquet content from the version container")
  void downloadsParquetContent() {
    // Act
    byte[] bytes = sut.getParquetContent(version).await().indefinitely();

    // Assert
    assertThat(bytes).isEqualTo(CONTENT);
  }

  @Test
  @DisplayName("Should throw InternalServerErrorException when the download fails")
  void throwsInternalServerErrorWhenStorageFails() {
    // Arrange
    when(blobClient.downloadContent())
        .thenReturn(Mono.error(new RuntimeException("Azure network error")));
    Uni<byte[]> result = sut.getParquetContent(version);

    // Act & Assert
    assertThatCode(() -> result.await().indefinitely())
        .isInstanceOf(InternalServerErrorException.class)
        .hasMessage("Failed to load connectivity parquet");
  }
}
