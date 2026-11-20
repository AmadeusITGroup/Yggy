package com.amadeus.aud.libraries.nsg.http;

import com.amadeus.aud.libraries.nsg.models.InvalidLandingZone;
import com.amadeus.aud.libraries.yaml.models.Error;
import io.quarkus.logging.Log;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class InvalidLandingZoneExceptionMapper implements ExceptionMapper<InvalidLandingZone> {
  @Override
  public Response toResponse(InvalidLandingZone exception) {
    return badRequest(exception.getMessage());
  }

  private static Response badRequest(String message) {
    Log.infof("Bad request: %s", message);
    return error(Response.Status.BAD_REQUEST, message);
  }

  static Response error(Response.Status status, String message) {
    final Error error = new Error();
    error.setCode(status.getStatusCode());
    error.setMessage(message);
    return Response.status(status).entity(error).build();
  }
}
