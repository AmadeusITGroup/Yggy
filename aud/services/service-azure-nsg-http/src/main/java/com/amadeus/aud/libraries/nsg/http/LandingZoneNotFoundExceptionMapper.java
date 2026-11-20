package com.amadeus.aud.libraries.nsg.http;

import static com.amadeus.aud.libraries.nsg.http.InvalidLandingZoneExceptionMapper.error;

import com.amadeus.aud.libraries.nsg.models.LandingZoneNotFound;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class LandingZoneNotFoundExceptionMapper implements ExceptionMapper<LandingZoneNotFound> {
  @Override
  public Response toResponse(LandingZoneNotFound exception) {
    return notFound(exception.getMessage());
  }

  private static Response notFound(String message) {
    return error(Response.Status.NOT_FOUND, message);
  }
}
