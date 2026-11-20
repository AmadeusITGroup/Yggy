package com.amadeus.aud.libraries.v2.objects.service;

import com.amadeus.aud.libraries.engine.data.configs.AudDataConfig;
import com.amadeus.aud.libraries.engine.data.models.core.internals.Version;
import com.amadeus.aud.libraries.engine.data.producers.VersionCacheKeyGenerator;
import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobAsyncClient;
import com.azure.storage.blob.BlobServiceAsyncClient;
import io.quarkus.cache.CacheResult;
import io.quarkus.logging.Log;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.InternalServerErrorException;

@ApplicationScoped
public class ConnectivityParquetService {

  private static final String PARQUET_BLOB_NAME = "latest_links.parquet";

  private final AudDataConfig audDataConfig;
  private final BlobServiceAsyncClient blobServiceAsyncClient;

  @Inject
  public ConnectivityParquetService(
      AudDataConfig audDataConfig, BlobServiceAsyncClient blobServiceAsyncClient) {
    this.audDataConfig = audDataConfig;
    this.blobServiceAsyncClient = blobServiceAsyncClient;
  }

  public Uni<byte[]> getParquetContent(Version version) {
    return Uni.createFrom()
        .item(() -> loadParquet(version))
        .runSubscriptionOn(Infrastructure.getDefaultWorkerPool());
  }

  // The version is only the cache key: the blob path is the same for every version.
  @CacheResult(cacheName = "connectivityParquet", keyGenerator = VersionCacheKeyGenerator.class)
  public byte[] loadParquet(Version version) {
    BlobAsyncClient blobClient = parquetBlobClient();
    try {
      BinaryData data = blobClient.downloadContent().block();
      if (data == null) {
        throw new IllegalStateException("No content returned for connectivity parquet");
      }
      byte[] bytes = data.toBytes();
      return bytes;
    } catch (Exception e) {
      Log.error("Failed to load connectivity parquet from storage", e);
      throw new InternalServerErrorException("Failed to load connectivity parquet", e);
    }
  }

  private BlobAsyncClient parquetBlobClient() {
    String container = audDataConfig.cloudStorage().versionContainerName();
    return blobServiceAsyncClient
        .getBlobContainerAsyncClient(container)
        .getBlobAsyncClient(PARQUET_BLOB_NAME);
  }
}
