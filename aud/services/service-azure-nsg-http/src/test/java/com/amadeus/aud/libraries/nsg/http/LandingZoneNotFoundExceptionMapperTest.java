package com.amadeus.aud.libraries.nsg.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.amadeus.aud.libraries.nsg.models.LandingZoneNotFound;
import com.amadeus.aud.libraries.yaml.models.Error;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import org.junit.jupiter.api.Test;

class LandingZoneNotFoundExceptionMapperTest {
  @Test
  void nominal() {
    ExceptionMapper<LandingZoneNotFound> sut = new LandingZoneNotFoundExceptionMapper();

    Response result = sut.toResponse(new LandingZoneNotFound("hello"));

    assertThat(result)
        .isNotNull()
        .satisfies((Response response) -> {
          assertThat(response.getStatus()).isEqualTo(404);
          assertThat(response.getEntity())
              .isInstanceOf(com.amadeus.aud.libraries.yaml.models.Error.class)
              .satisfies((Object error) -> {
                assertThat(((com.amadeus.aud.libraries.yaml.models.Error) error).getCode())
                    .isEqualTo(404);
                assertThat(((Error) error).getMessage()).isEqualTo("Landing zone not found: hello");
              });
        });
  }
}
