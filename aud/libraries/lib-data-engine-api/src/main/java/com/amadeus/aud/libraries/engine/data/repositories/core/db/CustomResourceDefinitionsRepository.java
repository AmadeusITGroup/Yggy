package com.amadeus.aud.libraries.engine.data.repositories.core.db;

import com.amadeus.aud.libraries.engine.data.repositories.base.ConcurrentRepository;
import com.amadeus.aud.libraries.models.core.db.CustomResourceDefinition;

public class CustomResourceDefinitionsRepository
    extends ConcurrentRepository<CustomResourceDefinition> {
  public CustomResourceDefinitionsRepository() {
    super();
  }
}
