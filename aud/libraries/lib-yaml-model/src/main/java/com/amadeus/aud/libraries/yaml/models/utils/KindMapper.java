package com.amadeus.aud.libraries.yaml.models.utils;

import com.amadeus.aud.libraries.yaml.models.BaseResource;
import jakarta.annotation.Nullable;
import java.util.Map;

public interface KindMapper {
  Map<String, Class<? extends BaseResource<?>>> mappings();

  default @Nullable Class<? extends BaseResource<?>> getClass(String kind) {
    return mappings().get(kind);
  }
}
