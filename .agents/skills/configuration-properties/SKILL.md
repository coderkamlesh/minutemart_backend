---
name: configuration-properties
description: Use when reading, adding, changing, or reviewing application configuration, config values, settings, application.properties, application.yml, application.yaml, profile properties, environment variables, property binding, @Value, or @ConfigurationProperties. Also applies to requests like "property file se value read karo", "config ki value chahiye", "configuration bind karo", or "type-safe settings". Always use Spring Boot @ConfigurationProperties with typed values and startup validation.
---

# Type-Safe Configuration

- Always use `@ConfigurationProperties` for application settings, even for one value.
- Do not use `@Value`, `Environment.getProperty()`, system lookups, or manual file loading.
- Group related settings in a typed class or record; reuse existing holders where possible.
- Register the holder using the project's existing approach and inject it through constructors.
- Validate required values and allowed ranges at startup. Do not hide missing required settings behind defaults.
- Keep module settings in their module; only common settings belong in `shared.config`.
- Leave framework-managed settings to Spring Boot. Preserve existing keys and never log secrets.
