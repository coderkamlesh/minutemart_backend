# MinuteMart — Architecture Rules

## Architecture and Module Structure
- Maintain a single deployable Spring Boot modular monolith using Spring Modulith.
- Follow Simon Brown's Package by Component and Kamil Grzybek's domain-centric modularity: high cohesion, low coupling, explicit contracts and encapsulation.
- Base package: `com.minutemart.quickcommerce`.
- Preserve existing business modules; do not add modules, microservices or infrastructure without approval.
- Structure each module with `package-info.java`, `api/`, `events/` and `internal/` as needed.
- Use pragmatic layers inside `internal/`: `web`, `service`, `entity`, `repository`, `dto`, `enums`, `exception`, `listener`, `config`.
- Keep module-internal enums in `internal/enums/`, not in entity packages. Enums exposed through approved API or event contracts must stay within their corresponding named interface.
- Keep business rules in the owning module; encapsulate nontrivial invariants and state transitions in meaningful domain methods.
- Use narrow Java visibility, constructor injection (prefer Lombok `@RequiredArgsConstructor`, with `AccessLevel.PACKAGE` on package-private types; keep explicit constructors when deriving fields, using `@Qualifier`/`@Lazy`, or enforcing domain invariants) and immutable `record` DTOs. Avoid unnecessary interfaces, mappers and forced Clean Architecture or CQRS.
- Use Lombok `@Builder` selectively: apply it to large `record` DTOs/commands (5+ fields or multiple optional/same-type fields), skip it on small records (2–4 fields) to preserve compile-time safety, and never put class-level `@Builder` on JPA entities (if an entity ever needs a builder, annotate only an explicit validating constructor or static factory method).

## Low-Level Design and SOLID
- **SRP (Strict):** Keep each class and method focused on one cohesive responsibility and one reason to change. For new or directly modified code, extract distinct business logic, policies, or reused helpers into focused types; small configuration glue may stay in its configuration class, and unrelated legacy code should not be refactored unrequested.
- **LSP (Strict):** Subtypes and implementations must honor their contract's preconditions, postconditions, and invariants; never throw `UnsupportedOperationException`, return dummy nulls, or break caller expectations.
- **ISP (Strict):** Keep interfaces and module `api/` contracts small and client-focused; never force callers or implementations to depend on unused methods.
- **OCP (Pragmatic):** Introduce extension points (strategies, polymorphism, hooks) only when multiple concrete variants exist or a known variation point is required—never speculatively for a single use case.
- **DIP (Boundary-focused):** Invert dependencies behind domain-owned abstractions only at real boundaries (module `api/` contracts, external gateways/SDKs, pluggable policies); never wrap Spring Data repositories or ordinary internal services in 1:1 `Interface`/`Impl` or port-adapter boilerplate.
- When a design trade-off conflicts with simplicity or these architecture rules, explain the trade-off and wait for confirmation before applying it.

## Spring Modulith Boundaries
- Keep business modules CLOSED; declare explicit `@ApplicationModule(allowedDependencies = {...})`, using `{}` when no business dependencies are needed.
- Expose only intentional contracts through `@NamedInterface("api")` and `@NamedInterface("events")`.
- Declare exact dependencies such as `inventory::api`; avoid wildcard dependencies.
- Never annotate internal packages as modules or named interfaces, or access another module's internal types.
- Keep module dependencies acyclic, including event listeners and contract types. Never bypass boundaries or suppress violations.

## Module Communication
- Communicate only through approved module APIs or integration events; never use internal HTTP calls.
- Expose business operations, immutable commands/results and identifiers, never JPA entities, repositories or internal types.
- Use synchronous APIs for immediate results and asynchronous events for independent reactions and long-running workflows.
- Publish past-tense events representing completed facts; producers own event contracts and consumers own their reactions.
- Do not use events to disguise circular dependencies; keep REST controllers separate from module APIs.

## Data Ownership
- Use PostgreSQL with module-owned schemas and tables; each business module owns a dedicated schema matching its module name (e.g., `identity`, `customer`), and only the owning module may access its operational data directly.
- Reserve the `public` schema for framework/infrastructure tables (`flyway_schema_history`, Spring Modulith's `event_publication`); never place business module tables in `public`.
- Explicitly declare `@Table(name = "...", schema = "<module>")` on every JPA entity and always schema-qualify all DDL statements (`<schema>.<table>`) in Flyway migrations.
- Use IDs across modules; prohibit cross-module JPA associations, foreign keys, SQL joins and direct repository access. Reporting exceptions require an ADR.
- Allow deliberate snapshots and event-driven projections with explicit consistency expectations.
- Manage schema changes through module-scoped Flyway migrations (`src/main/resources/db/migration/V<n>__<description>.sql`) with globally unique versions; create a module's schema via `CREATE SCHEMA IF NOT EXISTS <module>;` only when it introduces tables (no speculative empty schemas).
- Preserve deployed migrations, keep `spring.jpa.hibernate.ddl-auto: validate` enabled (never disable validation in shared `application.yaml`), and update `CHECK` constraints via a new migration whenever persisted enum values change.
- Enforce database constraints and concurrency invariants using explicit constraint/index names (`pk_`, `fk_`, `uq_`, `chk_`, `idx_`), intra-module FKs only, `UUID`, `BigDecimal`, explicit currency/units, and `TIMESTAMP WITH TIME ZONE` for `Instant`.

## Persistence and Reporting

- Use JPA for routine CRUD, entity lifecycle and simple queries. Use Spring's `NamedParameterJdbcTemplate` with named SQL parameters for complex reports, dashboard queries, aggregations and complex joins. Apply this rule to the query, not to every operation in its module.
- Do not introduce `JdbcClient`. Migrate existing `JdbcClient` usage, including writes and test fixtures, to `NamedParameterJdbcTemplate`. Preserve transaction boundaries, locking, row counts, result cardinality, null handling and ordering. Bind values by name; allowlist any dynamic SQL identifiers.
- Keep SQL in the owning module's internal repositories or query components. Map reporting results to immutable DTOs. Enforce authorization and resource scope. This policy does not permit cross-module SQL joins or direct reads of another module's tables. Prefer owner APIs or approved event-driven projections; reporting exceptions require an ADR.

## Transactions and Events
- Default to module-local use-case transactions; cross-module atomic writes require approval and an ADR.
- Prefer eventual consistency and explicit compensation for cross-module workflows; never hold database transactions open during remote calls.
- Use Spring Modulith's persistent Event Publication Registry and `@ApplicationModuleListener` where appropriate for reliable asynchronous processing.
- Make consumers idempotent; define retries, recovery and reconciliation. Never assume exactly-once delivery or global ordering.
- Do not introduce custom outbox/inbox infrastructure or brokers without a demonstrated need.

## Shared Module
- Configure `@Modulithic(sharedModules = "shared")`; `shared` is the only permitted OPEN module.
- Keep shared code minimal and business-neutral; it must not depend on business modules or own business data.
- Keep global exception handling generic; business-specific exceptions remain in their owning modules.
- Never move business logic or entities into shared to bypass module boundaries.

## Verification
- Run `ApplicationModules.of(QuickcommerceApplication.class).verify()` in CI; never weaken boundaries or disable tests to pass verification.
- Use module integration tests, business invariant tests and concurrency tests; add ArchUnit rules for constraints Modulith cannot enforce.
- Verify authorization and resource ownership; protect credentials and sensitive data.
- Inspect existing code and dependency versions before changes; verify version-sensitive APIs against official documentation.
- Keep changes focused, record significant architecture decisions in ADRs and report actual test results or unexecuted checks.

## External Documentation
- Resolve Spring documentation through Grounded Docs using the indexed versions: `spring-boot` 4.0.10 (project runs 4.0.8, same minor), `spring-framework` 7.0, `spring-data-jpa` 4.0, `spring-modulith` 2.0.8, `spring-security` 7.0.
- Never abort a lookup because the exact patch version is missing; use the nearest indexed version and state the mismatch.

## References
- [Simon Brown](https://simonbrown.je/modular-monolith/) · [Kamil Grzybek](https://github.com/kgrzybek/modular-monolith-with-ddd) · [Spring Modulith](https://docs.spring.io/spring-modulith/reference/)
