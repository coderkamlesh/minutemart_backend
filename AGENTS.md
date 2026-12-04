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
- Use narrow Java visibility, constructor injection and immutable DTOs. Avoid unnecessary interfaces, mappers and forced Clean Architecture or CQRS.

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
- Use PostgreSQL with module-owned schemas and tables; only the owning module may access its operational data directly.
- Use IDs across modules; prohibit cross-module JPA associations, foreign keys, SQL joins and direct repository access. Reporting exceptions require an ADR.
- Allow deliberate snapshots and event-driven projections with explicit consistency expectations.
- Manage schema changes through Flyway with globally unique versions; preserve deployed migrations and use Hibernate schema validation.
- Enforce database constraints and concurrency invariants; use UUID, BigDecimal, explicit currency/units and Instant where applicable.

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

## Verification and Native Image
- Run `ApplicationModules.of(QuickcommerceApplication.class).verify()` in CI; never weaken boundaries or disable tests to pass verification.
- Use module integration tests, business invariant tests and concurrency tests; add ArchUnit rules for constraints Modulith cannot enforce.
- Preserve GraalVM Native Image/AOT compatibility; avoid unnecessary reflection and register only justified runtime hints.
- Verify authorization and resource ownership; protect credentials and sensitive data.
- Inspect existing code and dependency versions before changes; verify version-sensitive APIs against official documentation.
- Keep changes focused, record significant architecture decisions in ADRs and report actual test results or unexecuted checks.

## References
- [Simon Brown](https://simonbrown.je/modular-monolith/) · [Kamil Grzybek](https://github.com/kgrzybek/modular-monolith-with-ddd) · [Spring Modulith](https://docs.spring.io/spring-modulith/reference/)
