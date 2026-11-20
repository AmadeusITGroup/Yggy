package com.amadeus.aud.services.apis.v2.endpoints;

import com.amadeus.aud.libraries.aud.AudService;
import com.amadeus.aud.libraries.common.Constants;
import com.amadeus.aud.libraries.v2.objects.service.ConnectivityParquetService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponses;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.eclipse.microprofile.openapi.annotations.tags.Tags;

@Path("")
public class ConnectivityParquetResource {

  private final AudService audService;
  private final ConnectivityParquetService connectivityParquetService;

  @Inject
  public ConnectivityParquetResource(
      AudService audService, ConnectivityParquetService connectivityParquetService) {
    this.audService = audService;
    this.connectivityParquetService = connectivityParquetService;
  }

  @GET
  @Path("v2/versions/latest/connectivity")
  @Operation(
      summary = "Connectivity parquet file for the latest version",
      description =
          "Returns the latest connectivity parquet file, served from a version-keyed cache.")
  @Tags(value = @Tag(name = "v2/Webui"))
  @APIResponses(
      value = {
        @APIResponse(responseCode = "200", description = "Connectivity parquet file content"),
        @APIResponse(responseCode = "500", description = "Failed to load parquet file")
      })
  public Uni<Response> getParquetFile() {
    return audService
        .getVersionData(Constants.LATEST)
        .onItem()
        .transformToUni(connectivityParquetService::getParquetContent)
        .onItem()
        .transform(bytes -> Response.ok(bytes, "application/vnd.apache.parquet").build());
  }
}
