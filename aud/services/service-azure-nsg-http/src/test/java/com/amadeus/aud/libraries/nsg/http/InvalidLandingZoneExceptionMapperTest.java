package com.amadeus.aud.libraries.nsg.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.amadeus.aud.libraries.nsg.models.InvalidLandingZone;
import com.amadeus.aud.libraries.yaml.models.Error;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import org.junit.jupiter.api.Test;

class InvalidLandingZoneExceptionMapperTest {
  @Test
  void nominal() {
    ExceptionMapper<InvalidLandingZone> sut = new InvalidLandingZoneExceptionMapper();

    Response result = sut.toResponse(new InvalidLandingZone("hello"));

    assertThat(result)
        .isNotNull()
        .satisfies((Response response) -> {
          assertThat(response.getStatus()).isEqualTo(400);
          assertThat(response.getEntity())
              .isInstanceOf(Error.class)
              .satisfies((Object error) -> {
                assertThat(((Error) error).getCode()).isEqualTo(400);
                assertThat(((Error) error).getMessage()).isEqualTo("Landing zone invalid: hello");
              });
        });
  }
}
