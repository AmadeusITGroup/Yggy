package com.amadeus.aud.libraries.checks.domain;

import com.amadeus.aud.libraries.checker.models.Message;
import com.amadeus.aud.libraries.checker.types.DomainCheck;
import com.amadeus.aud.libraries.common.WithId;
import com.amadeus.aud.libraries.models.parsing.JsonSchemaService;
import com.amadeus.aud.libraries.yaml.models.BaseResource;
import com.amadeus.aud.libraries.yaml.models.ModelElement;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinition;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionSpec;
import com.amadeus.aud.libraries.yaml.models.V1CustomResourceDefinitionVersion;
import com.amadeus.aud.libraries.yaml.models.V1Metadata;
import com.networknt.schema.Error;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Singleton
public final class ModelsAnnotations implements DomainCheck, WithId {
  private static final CharSequence CODE = DomainNumbers.DOM00001.name();
  private final JsonSchemaService jsonSchemaService;

  @Inject
  public ModelsAnnotations(JsonSchemaService jsonSchemaService) {
    this.jsonSchemaService = jsonSchemaService;
  }

  @Override
  public String id() {
    return CODE.toString();
  }

  @Override
  public Collection<Message> check(
      CharSequence domain, Map<Class<? extends ModelElement>, List<ModelElement>> domainsData) {
    Collection<Message> messages = new ArrayList<>();

    try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
      Validator validator = factory.getValidator();

      for (List<ModelElement> elements : domainsData.values()) {
        for (ModelElement element : elements) {
          Collection<Message> elementMessages = new ArrayList<>();
          for (ConstraintViolation<ModelElement> violation :
              validator.validateProperty(element, "apiVersion")) {
            elementMessages.add(message("", element, violation));
          }
          for (ConstraintViolation<V1Metadata> violation :
              validator.validate(element.getMetadata())) {
            elementMessages.add(message("metadata.", element, violation));
          }

          if (element.getSpec() != null) {
            for (ConstraintViolation<Object> violation : validator.validate(element.getSpec())) {
              elementMessages.add(message("spec.", element, violation));
            }
          }
          if (element instanceof V1CustomResourceDefinition definition
              && elementMessages.isEmpty()) {
            checkSchemas(definition, elementMessages);
          }
          messages.addAll(elementMessages);
        }
      }
    }

    return messages;
  }

  private void checkSchemas(V1CustomResourceDefinition definition, Collection<Message> messages) {
    V1CustomResourceDefinitionSpec spec = definition.getSpec();
    if (spec == null) {
      messages.add(Message.errorWithDetails(CODE, "spec must not be null", definition));
      return;
    }
    List<V1CustomResourceDefinitionVersion> versions = spec.versions();
    for (int index = 0; index < versions.size(); index++) {
      V1CustomResourceDefinitionVersion version = versions.get(index);
      if (version == null) {
        messages.add(
            Message.errorWithDetails(
                CODE, "spec.versions[" + index + "] must not be null", definition));
        continue;
      }
      Map<String, Object> schema = version.getSchema();
      String prefix = "Invalid JSON Schema for version '" + version.getName() + "': ";
      List<Error> errors = jsonSchemaService.validate(schema);
      Set<String> reportedMessages = new HashSet<>();
      for (Error error : errors) {
        String message = prefix + error.getInstanceLocation() + ":\n" + error.getMessage();
        if (reportedMessages.add(message)) {
          messages.add(Message.errorWithDetails(CODE, message, definition));
        }
      }
    }
  }

  private static Message message(
      CharSequence prefix, ModelElement element, ConstraintViolation<?> violation) {
    String propertyPath = violation.getPropertyPath().toString();
    String message = violation.getMessage();
    return Message.errorWithDetails(
        CODE, prefix + propertyPath + " " + message, (BaseResource<?>) element);
  }
}
