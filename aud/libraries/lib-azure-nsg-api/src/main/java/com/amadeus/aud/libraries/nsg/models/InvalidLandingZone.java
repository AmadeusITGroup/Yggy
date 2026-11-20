package com.amadeus.aud.libraries.nsg.models;

public class InvalidLandingZone extends RuntimeException {
  public InvalidLandingZone(String landingZone) {
    super("Landing zone invalid: " + landingZone);
  }
}
