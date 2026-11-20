package com.amadeus.aud.libraries.models.parsing;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import java.util.List;
import java.util.Map;

public interface JsonSchemaService {
  /// Validates a reference-free Draft 2020-12 schema without fetching external resources, then
  /// preflights compilation if there are no validation errors. Unknown keywords and other
  /// compilation failures are returned as validation errors.
  List<Error> validate(Map<String, Object> schema);

  /// Compiles a validated, reference-free Draft 2020-12 schema for reuse when validating instances.
  Schema compile(Map<String, Object> schema);
}
