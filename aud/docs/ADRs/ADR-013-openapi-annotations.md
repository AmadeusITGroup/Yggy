# ADR-013: Handwritten OpenAPI Annotations as the API Contract Source

- Status: Proposed
- Date: 2026-09-02
- Deciders: AUD Engineering Team
- Supersedes: None

## Context

After the migration from generated code from OpenAPI schema files, this ADR aligns the usage of the related annotations
inside both the Resource classes and the related DTO classes in order to use those annotations as the contract of the
APIs they describe.

## Problem / Forces

- Code generation is considered unreliable and tends to not cover corner cases well.
- However the contract is a mandate and must provide a consistent interface.

## Decision

Express the OpenAPI contract as handwritten MicroProfile OpenAPI annotations
(`org.eclipse.microprofile.openapi.annotations.*`) on the HTTP-owned DTOs and JAX-RS resource classes. Shared error
responses and shared parameters live once in a single `OpenApiConfiguration` class carrying `@OpenAPIDefinition`;
operations reference them via `@APIResponse(ref = "...")` and `@Parameter(ref = "...")`. The application root path can
be included in the OpenApiConfiguration (as we have it in aud/) or it can be left open (as we have it in yggy/),
depending on the requirements. Add @Schema annotations to the DTO classes at Class level to provide an explanatory
description as well as at field level (inline or at getter level); at field level both a description and the `required`
attribute (where applicable) should be added. The JAX-RS resource classes should be tagged with a @Tag at class level,
explicitly grouping the API Resources, including a proper name and description. Each operation should be annotated using
an @Operation annotation with an operationId, summary and description, and equipped with an exhaustive list of
@Parameter and @APIResponse annotations following the de-duplication rule outlined above.

## Note

Please ensure to use the proper MicroProfile OpenAPI annotations packaged inside
`org.eclipse.microprofile.openapi.annotations`. Do not confuse it with the deprecated annotations provided by
`io.swagger.v3.oas.annotations`.

## Examples

### Annotated DTO Class

Showing the class level description and inline field properties.

```java
@Schema(description = "Peering defines a connection between network peers.")
public class Peering extends TypeMeta {
  @JsonProperty("metadata")
  @Valid
  @Schema(required = true)
  private ObjectMeta metadata;
}
```

### Annotated REST Resource Class

Showing the usage of tagging the resource class as well as the usage of references both at `@Parameter` and at
`@APIResponse` level.

```java
@Tag(name = "Peerings", description = "Domain-scoped peering resources.")
public class PeeringResource {

  private final PeeringService service;

  @Inject
  public PeeringResource(PeeringService service) {
    this.service = service;
  }

  @GET
  @Operation(operationId = "listPeerings", summary = "List peerings in a domain")
  @Parameter(ref = "domain")
  @Parameter(ref = "label_selector")
  @Parameter(ref = "field_selector")
  @Parameter(ref = "limit")
  @Parameter(ref = "continue")
  @APIResponse(
      responseCode = "200",
      description = "Peerings returned successfully.",
      content =
          @Content(
              mediaType = MediaType.APPLICATION_JSON,
              schema = @Schema(implementation = PeeringList.class)))
  @APIResponse(responseCode = "401", ref = "Unauthorized")
  @APIResponse(responseCode = "403", ref = "Forbidden")
  @APIResponse(responseCode = "404", ref = "NotFound")
  @APIResponse(responseCode = "500", ref = "InternalServerError")
  public PeeringList list(
      @PathParam("domain") String domain,
      @QueryParam("label_selector") String labelSelector,
      @QueryParam("field_selector") String fieldSelector,
      @QueryParam("limit") Integer limit,
      @QueryParam("continue") String continueToken) {
    return service.findAll(domain, labelSelector, fieldSelector, limit, continueToken);
  }
}
```

## Rationale

- One source of truth: the generated `/openapi` document is produced from the same code that serves requests.
- Consistent with the existing SmallRye runtime.
- Shared `@Components` responses and parameters keep repeated definitions DRY and centrally maintained

## Consequences

Positive:

- The served document is authoritative.
- Error responses and common parameters defined once, referenced everywhere.

Negative / Risks:

- Reusable `@Parameter(ref=...)` only deduplicates against the JAX-RS-derived parameter when the component's `name`
  exactly matches the wire name (`@QueryParam`/`@PathParam` value). A mismatch produces a duplicate parameter — see
  Alternatives.

## Alternatives Considered

1. Keep external YAML + `openapi-generator` — rejected: reintroduces drift and generated sources (forbidden by the model
   module).
2. Swagger-core annotations — rejected: inconsistent with the SmallRye runtime already in use.
3. Inline per-method parameters (no `@Components` parameters) — rejected: heavy repetition of the six common parameters
   across every operation.
4. Use code generation from OpenAPI schema definitions — rejected: code generation is considered bad practice.

## Adopted Detail: reusable parameters

Key requirement discovered during implementation: each component parameter's `name` MUST equal the actual wire name
bound by JAX-RS (e.g. `label_selector`, not `LabelSelector`). SmallRye emits both a JAX-RS-derived parameter and the
referenced component, then merges them by `name` + `in`. When the names match, the two collapse into a single clean
`$ref`; when they differ, the operation ends up with a duplicated parameter. Verified for both query and path
parameters, and confirmed no duplicate parameters across all operations in the generated document.

## Implementation Plan

- [x] Annotate DTO schemas (metadata, resources, specs, list envelopes) with `@Schema`.
- [x] Annotate resource operations with `@Tag`, `@Operation`, `@APIResponse`, and `@Parameter(ref=...)`.
- [x] Represent PATCH bodies as free-form merge-patch objects (`type: object`) instead of the introspected `JsonNode`
  type.
- [x] Serve the document at `/openapi` and Swagger UI at `/openapi-ui`.

## Rollback Plan

Where more specific values or descriptions are required it is acceptable to produce duplications, in both cases,
parameters as well as responses.

## Metrics / Validation

- Success: build green; generated contract available at `/openapi` with no dangling `$ref`s and no duplicated
  parameters.
- Failure: missing schemas/operations, unresolved references, or duplicated parameters in the generated document.

## Open Issues

- None

## References

- Based upon MicroProfile OpenAPI 4.0; `quarkus-smallrye-openapi`

